package com.inflationshield.service;

import com.inflationshield.account.UserAccount;
import com.inflationshield.domain.AllocationSplit;
import com.inflationshield.domain.AssetType;
import com.inflationshield.domain.Investor;
import com.inflationshield.dto.WorkRequestDtos.CreateAdvisoryRequest;
import com.inflationshield.dto.WorkRequestDtos.CreateRebalanceRequest;
import com.inflationshield.dto.WorkRequestDtos.WorkRequestDto;
import com.inflationshield.ecosystem.OrganizationType;
import com.inflationshield.repository.InvestorRepository;
import com.inflationshield.repository.OrganizationRepository;
import com.inflationshield.repository.UserAccountRepository;
import com.inflationshield.repository.WorkRequestRepository;
import com.inflationshield.workrequest.AdvisoryRequest;
import com.inflationshield.workrequest.RebalanceRequest;
import com.inflationshield.workrequest.WorkRequest;
import com.inflationshield.workrequest.WorkRequestStatus;
import com.inflationshield.workrequest.WorkRequestType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Creates and moves work requests through their lifecycle. The yearly rebalance flow is:
 * advisor creates a RebalanceRequest addressed to the investor; the investor approves; FD, SIP and
 * trade orders go to the bank, fund house and broker; each executes its order against the
 * portfolio; when the last order is resolved the rebalance completes.
 */
@Service
public class WorkRequestService {

    private static final List<WorkRequestStatus> OPEN = List.of(WorkRequestStatus.PENDING, WorkRequestStatus.APPROVED);

    private final WorkRequestRepository requests;
    private final InvestorRepository investors;
    private final UserAccountRepository accounts;
    private final OrganizationRepository organizations;
    private final CurrentUserService currentUser;
    private final PortfolioService portfolioService;
    private final RebalanceService rebalanceService;
    private final OrderService orderService;
    private final ExecutionService executionService;
    private final Clock clock;

    public WorkRequestService(WorkRequestRepository requests, InvestorRepository investors,
                              UserAccountRepository accounts, OrganizationRepository organizations,
                              CurrentUserService currentUser, PortfolioService portfolioService,
                              RebalanceService rebalanceService, OrderService orderService,
                              ExecutionService executionService, Clock clock) {
        this.requests = requests;
        this.investors = investors;
        this.accounts = accounts;
        this.organizations = organizations;
        this.currentUser = currentUser;
        this.portfolioService = portfolioService;
        this.rebalanceService = rebalanceService;
        this.orderService = orderService;
        this.executionService = executionService;
        this.clock = clock;
    }

    /**
     * Requests the logged-in user should see, newest first: investors see everything about their
     * portfolio, executors see their organization's queue, advisors see what they sent plus
     * questions sent to their organization, admins see recent requests in their scope.
     */
    @Transactional(readOnly = true)
    public List<WorkRequestDto> inbox() {
        UserAccount user = currentUser.current();
        List<WorkRequest> list = switch (user.getRole()) {
            case INVESTOR -> requests.findByPortfolioIdOrderByCreatedAtDescIdDesc(
                    portfolioService.portfolioOf(user.getInvestor()).getId());
            case ADVISOR -> merge(requests.findBySenderIdOrderByCreatedAtDescIdDesc(user.getId()),
                    requests.findByReceiverOrganizationIdOrderByCreatedAtDescIdDesc(user.getOrganization().getId()));
            case BANK_OFFICER, BROKER, FUND_MANAGER ->
                    requests.findByReceiverOrganizationIdOrderByCreatedAtDescIdDesc(user.getOrganization().getId());
            case SYSTEM_ADMIN -> requests.findTop200ByOrderByCreatedAtDescIdDesc();
            case ENTERPRISE_ADMIN -> requests.findTop200ByOrderByCreatedAtDescIdDesc().stream()
                    .filter(r -> r.getReceiverOrganization() != null
                            && Objects.equals(r.getReceiverOrganization().getEnterprise().getId(),
                            user.getEnterprise().getId()))
                    .toList();
        };
        return list.stream().map(r -> DtoMapper.workRequest(r, user)).toList();
    }

    /** One request, if the user can see it. */
    @Transactional(readOnly = true)
    public WorkRequestDto get(Long id) {
        UserAccount user = currentUser.current();
        WorkRequest r = find(id);
        if (!canSee(user, r)) {
            throw new NotFoundException("Work request " + id + " not found");
        }
        return DtoMapper.workRequest(r, user);
    }

    /** Child orders of a rebalance request. */
    @Transactional(readOnly = true)
    public List<WorkRequestDto> children(Long id) {
        UserAccount user = currentUser.current();
        WorkRequest parent = find(id);
        if (!canSee(user, parent)) {
            throw new NotFoundException("Work request " + id + " not found");
        }
        return requests.findByParentIdOrderByIdAsc(id).stream().map(r -> DtoMapper.workRequest(r, user)).toList();
    }

    /**
     * Advisor proposes a rebalance for one of their investors. Amounts are computed by
     * {@link RebalanceService}; the request goes to the investor for approval.
     *
     * @throws IllegalArgumentException if the portfolio is already on target
     * @throws IllegalStateException    if a rebalance is already open for this investor
     */
    @Transactional
    public WorkRequestDto createRebalance(CreateRebalanceRequest body) {
        UserAccount advisor = currentUser.current();
        Investor investor = advisedInvestor(advisor, body.investorId());
        PortfolioService.Snapshot s = portfolioService.snapshot(investor);
        if (requests.existsByPortfolioIdAndTypeAndStatusIn(s.portfolio().getId(), WorkRequestType.REBALANCE, OPEN)) {
            throw new IllegalStateException(investor.getFullName() + " already has an open rebalance request");
        }
        PortfolioService.RebalanceProposal proposal = portfolioService.proposeRebalance(s, body.contribution());
        RebalanceService.RebalancePlan plan = proposal.plan();
        if (allBelowMinimum(plan.deltas())) {
            throw new IllegalArgumentException("The portfolio is already on target; nothing to trade");
        }
        String message = body.message() == null || body.message().isBlank()
                ? defaultMessage(s, plan) : body.message().trim();
        RebalanceRequest request = new RebalanceRequest(advisor, s.portfolio(), plan.target(), plan.deltas(),
                proposal.contribution(), proposal.cashUsed(), s.drift(), plan.mode().name(), message,
                LocalDateTime.now(clock));
        request.routeTo(ownerOf(investor));
        return DtoMapper.workRequest(requests.save(request), advisor);
    }

    /** Investor asks their advisory organization a question. */
    @Transactional
    public WorkRequestDto createAdvisory(CreateAdvisoryRequest body) {
        UserAccount user = currentUser.current();
        Investor investor = currentUser.currentInvestor();
        AdvisoryRequest request = new AdvisoryRequest(user, portfolioService.portfolioOf(investor), body.question(),
                LocalDateTime.now(clock));
        request.routeTo(organizations.findFirstByTypeAndEnterpriseNetworkIdOrderByIdAsc(OrganizationType.ADVISORY,
                user.getNetwork().getId()).orElse(null));
        return DtoMapper.workRequest(requests.save(request), user);
    }

    /**
     * Investor approves a rebalance. FD, SIP and trade orders are created for the bank, fund house
     * and broker. If every amount is below the minimum order, the rebalance completes at once.
     */
    @Transactional
    public WorkRequestDto approve(Long id, String note) {
        UserAccount user = currentUser.current();
        WorkRequest r = find(id);
        if (!(r instanceof RebalanceRequest rebalance)) {
            throw new IllegalArgumentException("Only rebalance requests are approved; use complete for orders");
        }
        requireReceiverAccount(user, r);
        LocalDateTime now = LocalDateTime.now(clock);
        rebalance.approve(user, now);
        BigDecimal contribution = rebalance.getContribution();
        if (contribution != null && contribution.signum() > 0) {
            portfolioService.deposit(rebalance.getPortfolio(), contribution,
                    "Contribution with rebalance #" + rebalance.getId());
        }
        OrderService.Orders orders = orderService.createOrders(rebalance.getSender(), rebalance.getPortfolio(),
                rebalance.getDeltas(), rebalance, "Rebalance #" + rebalance.getId()
                        + (note == null || note.isBlank() ? "" : " - " + note.trim()));
        if (orders.requests().isEmpty()) {
            rebalance.complete(user, "Approved; no orders were large enough to execute", now);
            rebalance.getPortfolio().getInvestor().setLastRebalancedOn(now.toLocalDate());
        }
        return DtoMapper.workRequest(rebalance, user);
    }

    /** Rejects a pending request: the investor for a rebalance, the receiving organization otherwise. */
    @Transactional
    public WorkRequestDto reject(Long id, String note) {
        UserAccount user = currentUser.current();
        WorkRequest r = find(id);
        if (r.getType() == WorkRequestType.REBALANCE) {
            requireReceiverAccount(user, r);
        } else {
            requireReceiverOrganization(user, r);
        }
        r.reject(user, blankToNull(note), LocalDateTime.now(clock));
        resolveParent(r);
        return DtoMapper.workRequest(r, user);
    }

    /**
     * Completes a request handled by an organization. Orders are executed against the portfolio at
     * current prices; an advisory request needs the answer as the note.
     */
    @Transactional
    public WorkRequestDto complete(Long id, String note) {
        UserAccount user = currentUser.current();
        WorkRequest r = find(id);
        if (r.getType() == WorkRequestType.REBALANCE) {
            throw new IllegalArgumentException("A rebalance completes on its own when all its orders are done");
        }
        requireReceiverOrganization(user, r);
        if (r.getStatus() != WorkRequestStatus.PENDING) {
            throw new IllegalStateException("Request #" + id + " is already " + r.getStatus());
        }
        String resolution;
        if (r.getType() == WorkRequestType.ADVISORY) {
            if (note == null || note.isBlank()) {
                throw new IllegalArgumentException("Write an answer before completing the question");
            }
            resolution = note.trim();
        } else {
            String executed = executionService.execute(r);
            resolution = note == null || note.isBlank() ? executed : executed + ". " + note.trim();
        }
        r.complete(user, resolution, LocalDateTime.now(clock));
        resolveParent(r);
        return DtoMapper.workRequest(r, user);
    }

    /** The sender withdraws a request nobody has acted on yet. */
    @Transactional
    public WorkRequestDto cancel(Long id, String note) {
        UserAccount user = currentUser.current();
        WorkRequest r = find(id);
        if (!Objects.equals(r.getSender().getId(), user.getId())) {
            throw new AccessDeniedException("Only the sender can cancel this request");
        }
        if (r.getStatus() != WorkRequestStatus.PENDING) {
            throw new IllegalStateException("Request #" + id + " is already " + r.getStatus());
        }
        r.cancel(user, blankToNull(note), LocalDateTime.now(clock));
        return DtoMapper.workRequest(r, user);
    }

    /** Completes an approved rebalance once none of its orders is still open. */
    private void resolveParent(WorkRequest child) {
        WorkRequest parent = child.getParent();
        if (parent == null || parent.getStatus() != WorkRequestStatus.APPROVED) {
            return;
        }
        List<WorkRequest> children = requests.findByParentIdOrderByIdAsc(parent.getId());
        if (children.stream().anyMatch(c -> c.getStatus().isOpen())) {
            return;
        }
        long done = children.stream().filter(c -> c.getStatus() == WorkRequestStatus.COMPLETED).count();
        LocalDateTime now = LocalDateTime.now(clock);
        parent.complete(null, done + " of " + children.size() + " orders executed", now);
        parent.getPortfolio().getInvestor().setLastRebalancedOn(now.toLocalDate());
    }

    private Investor advisedInvestor(UserAccount advisor, Long investorId) {
        Investor investor = investors.findById(investorId)
                .orElseThrow(() -> new NotFoundException("Investor " + investorId + " not found"));
        if (investor.getAdvisor() == null || !Objects.equals(investor.getAdvisor().getId(), advisor.getId())) {
            throw new AccessDeniedException("You are not the advisor of this investor");
        }
        return investor;
    }

    private UserAccount ownerOf(Investor investor) {
        return accounts.findByInvestorId(investor.getId())
                .orElseThrow(() -> new IllegalStateException("Investor has no account"));
    }

    private WorkRequest find(Long id) {
        return requests.findById(id).orElseThrow(() -> new NotFoundException("Work request " + id + " not found"));
    }

    private boolean canSee(UserAccount user, WorkRequest r) {
        return switch (user.getRole()) {
            case SYSTEM_ADMIN -> true;
            case INVESTOR -> r.getPortfolio() != null
                    && Objects.equals(r.getPortfolio().getInvestor().getId(), user.getInvestor().getId());
            case ENTERPRISE_ADMIN -> r.getReceiverOrganization() != null
                    && Objects.equals(r.getReceiverOrganization().getEnterprise().getId(), user.getEnterprise().getId());
            default -> Objects.equals(r.getSender().getId(), user.getId())
                    || (r.getReceiverOrganization() != null
                    && Objects.equals(r.getReceiverOrganization().getId(), user.getOrganization().getId()));
        };
    }

    private static void requireReceiverAccount(UserAccount user, WorkRequest r) {
        if (r.getReceiverAccount() == null || !Objects.equals(r.getReceiverAccount().getId(), user.getId())) {
            throw new AccessDeniedException("This request is not addressed to you");
        }
    }

    private static void requireReceiverOrganization(UserAccount user, WorkRequest r) {
        if (user.getRole() != r.getType().getHandlerRole() || r.getReceiverOrganization() == null
                || user.getOrganization() == null
                || !Objects.equals(r.getReceiverOrganization().getId(), user.getOrganization().getId())) {
            throw new AccessDeniedException("This request is not in your organization's queue");
        }
    }

    private boolean allBelowMinimum(AllocationSplit deltas) {
        for (AssetType type : AssetType.values()) {
            if (deltas.amountFor(type).abs().compareTo(rebalanceService.getProperties().minOrder()) >= 0) {
                return false;
            }
        }
        return true;
    }

    private static String defaultMessage(PortfolioService.Snapshot s, RebalanceService.RebalancePlan plan) {
        String reason = s.actual() == null ? "Initial allocation"
                : "Drift of " + s.drift().toPlainString() + " points from target " + s.mix().finalMix();
        String notes = plan.notes().isEmpty() ? "" : " " + String.join(" ", plan.notes());
        return reason + "." + notes;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static List<WorkRequest> merge(List<WorkRequest> a, List<WorkRequest> b) {
        Map<Long, WorkRequest> byId = new LinkedHashMap<>();
        Stream.concat(a.stream(), b.stream()).forEach(r -> byId.putIfAbsent(r.getId(), r));
        return byId.values().stream()
                .sorted(Comparator.comparing(WorkRequest::getCreatedAt).thenComparing(WorkRequest::getId).reversed())
                .toList();
    }

    /** Used by the advisor dashboard. */
    public boolean hasOpenRebalance(Long portfolioId) {
        return requests.existsByPortfolioIdAndTypeAndStatusIn(portfolioId, WorkRequestType.REBALANCE, OPEN);
    }
}
