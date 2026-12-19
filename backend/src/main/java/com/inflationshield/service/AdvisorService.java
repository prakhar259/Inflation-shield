package com.inflationshield.service;

import com.inflationshield.account.UserAccount;
import com.inflationshield.domain.Investor;
import com.inflationshield.dto.CommonDtos.AllocationDto;
import com.inflationshield.dto.CommonDtos.SplitDto;
import com.inflationshield.dto.PortfolioDtos.PortfolioResponse;
import com.inflationshield.dto.WorkRequestDtos.ClientSummary;
import com.inflationshield.dto.WorkRequestDtos.RebalancePreview;
import com.inflationshield.repository.InvestorRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/** The advisor's client list, drift detection and rebalance previews. */
@Service
public class AdvisorService {

    private final InvestorRepository investors;
    private final CurrentUserService currentUser;
    private final PortfolioService portfolioService;
    private final WorkRequestService workRequestService;

    public AdvisorService(InvestorRepository investors, CurrentUserService currentUser,
                          PortfolioService portfolioService, WorkRequestService workRequestService) {
        this.investors = investors;
        this.currentUser = currentUser;
        this.portfolioService = portfolioService;
        this.workRequestService = workRequestService;
    }

    /** The advisor's investors with value, actual vs target mix and drift; drifted ones are flagged. */
    @Transactional(readOnly = true)
    public List<ClientSummary> clients() {
        UserAccount advisor = currentUser.current();
        return investors.findByAdvisorIdOrderByFullNameAsc(advisor.getId()).stream().map(investor -> {
            PortfolioService.Snapshot s = portfolioService.snapshot(investor);
            return new ClientSummary(investor.getId(), investor.getFullName(), s.mix().age(), s.totalValue(),
                    AllocationDto.of(s.actual()), AllocationDto.of(s.mix().finalMix()), s.drift(), s.needsRebalance(),
                    investor.getLastRebalancedOn(), workRequestService.hasOpenRebalance(s.portfolio().getId()));
        }).toList();
    }

    /** Full portfolio of one of the advisor's investors. */
    @Transactional(readOnly = true)
    public PortfolioResponse clientPortfolio(Long investorId) {
        return portfolioService.view(client(investorId));
    }

    /** The amounts a rebalance would trade, without creating anything. */
    @Transactional(readOnly = true)
    public RebalancePreview preview(Long investorId, BigDecimal contribution) {
        Investor investor = client(investorId);
        PortfolioService.Snapshot s = portfolioService.snapshot(investor);
        PortfolioService.RebalanceProposal proposal = portfolioService.proposeRebalance(s, contribution);
        RebalanceService.RebalancePlan plan = proposal.plan();
        return new RebalancePreview(investor.getId(), investor.getFullName(), AllocationDto.of(s.actual()),
                AllocationDto.of(plan.target()), SplitDto.of(plan.current()), SplitDto.of(plan.targetValues()),
                SplitDto.of(plan.deltas()), proposal.contribution(), proposal.cashUsed(), s.drift(),
                s.needsRebalance(), plan.mode().name(), proposal.notes());
    }

    private Investor client(Long investorId) {
        UserAccount advisor = currentUser.current();
        Investor investor = investors.findById(investorId)
                .orElseThrow(() -> new NotFoundException("Investor " + investorId + " not found"));
        if (investor.getAdvisor() == null || !Objects.equals(investor.getAdvisor().getId(), advisor.getId())) {
            throw new AccessDeniedException("You are not the advisor of this investor");
        }
        return investor;
    }
}
