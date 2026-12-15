package com.inflationshield.service;

import com.inflationshield.account.UserAccount;
import com.inflationshield.domain.Allocation;
import com.inflationshield.domain.AllocationSplit;
import com.inflationshield.domain.Goal;
import com.inflationshield.domain.Investor;
import com.inflationshield.domain.Money;
import com.inflationshield.domain.PlannedInstallment;
import com.inflationshield.domain.Portfolio;
import com.inflationshield.domain.Transaction;
import com.inflationshield.dto.CommonDtos.AllocationDto;
import com.inflationshield.dto.CommonDtos.ReturnsDto;
import com.inflationshield.dto.CommonDtos.SplitDto;
import com.inflationshield.dto.PortfolioDtos.ContributionResponse;
import com.inflationshield.dto.PortfolioDtos.InstallmentDto;
import com.inflationshield.dto.PortfolioDtos.PortfolioResponse;
import com.inflationshield.dto.PortfolioDtos.ProjectionPointDto;
import com.inflationshield.dto.PortfolioDtos.ProjectionResponse;
import com.inflationshield.repository.GoalRepository;
import com.inflationshield.repository.PlannedInstallmentRepository;
import com.inflationshield.repository.PortfolioRepository;
import com.inflationshield.repository.TransactionRepository;
import com.inflationshield.repository.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** The investor's portfolio: valuation, target mix, contributions, lump sums and projections. */
@Service
public class PortfolioService {

    private static final Logger log = LoggerFactory.getLogger(PortfolioService.class);

    /** Age mix, goal mix (if a goal exists) and the final mix that drives the portfolio. */
    public record MixContext(int age, Allocation ageMix, Goal goal, Allocation goalMix, Allocation finalMix) {
    }

    /** A valued portfolio with its target and drift. */
    public record Snapshot(Investor investor, Portfolio portfolio, LocalDate asOf, AllocationSplit values,
                           Allocation actual, MixContext mix, BigDecimal drift, boolean needsRebalance,
                           BigDecimal cash, BigDecimal freeCash) {

        /** Holdings plus cash. */
        public BigDecimal totalValue() {
            return values.total().add(cash);
        }
    }

    private final PortfolioRepository portfolios;
    private final GoalRepository goals;
    private final TransactionRepository transactions;
    private final PlannedInstallmentRepository installments;
    private final UserAccountRepository accounts;
    private final RiskProfiler riskProfiler;
    private final ReturnCalculator returnCalculator;
    private final RebalanceService rebalanceService;
    private final ContributionPlanner contributionPlanner;
    private final OrderService orderService;
    private final CurrentUserService currentUser;
    private final Clock clock;

    public PortfolioService(PortfolioRepository portfolios, GoalRepository goals, TransactionRepository transactions,
                            PlannedInstallmentRepository installments, UserAccountRepository accounts,
                            RiskProfiler riskProfiler, ReturnCalculator returnCalculator,
                            RebalanceService rebalanceService, ContributionPlanner contributionPlanner,
                            OrderService orderService, CurrentUserService currentUser, Clock clock) {
        this.portfolios = portfolios;
        this.goals = goals;
        this.transactions = transactions;
        this.installments = installments;
        this.accounts = accounts;
        this.riskProfiler = riskProfiler;
        this.returnCalculator = returnCalculator;
        this.rebalanceService = rebalanceService;
        this.contributionPlanner = contributionPlanner;
        this.orderService = orderService;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    /**
     * The mix for an investor today: the safer of the age mix and the goal mix of their primary
     * goal (the nearest goal that has not passed; the nearest overall if all have passed). With no
     * goals, the age mix alone.
     */
    public MixContext mixFor(Investor investor, LocalDate asOf) {
        int age = investor.ageOn(asOf);
        Allocation ageMix = riskProfiler.ageMix(age);
        Optional<Goal> goal = primaryGoal(investor, asOf);
        if (goal.isEmpty()) {
            return new MixContext(age, ageMix, null, null, ageMix);
        }
        Allocation goalMix = riskProfiler.goalMix(goal.get().yearsRemaining(asOf));
        return new MixContext(age, ageMix, goal.get(), goalMix, Allocation.saferOf(ageMix, goalMix));
    }

    /** The goal that drives the target mix, if any. */
    public Optional<Goal> primaryGoal(Investor investor, LocalDate asOf) {
        List<Goal> list = goals.findByInvestorIdOrderByTargetDateAsc(investor.getId());
        return list.stream().filter(g -> g.getTargetDate().isAfter(asOf)).findFirst()
                .or(() -> list.stream().max(Comparator.comparing(Goal::getTargetDate)));
    }

    /** Values a portfolio and compares it with its target. */
    public Snapshot snapshot(Investor investor) {
        LocalDate today = LocalDate.now(clock);
        Portfolio portfolio = portfolioOf(investor);
        MixContext mix = mixFor(investor, today);
        Allocation actual = portfolio.currentAllocation(today).orElse(null);
        BigDecimal drift = rebalanceService.drift(actual, mix.finalMix());
        return new Snapshot(investor, portfolio, today, portfolio.valueSplit(today), actual, mix, drift,
                rebalanceService.needsRebalance(drift), portfolio.getCashBalance(), freeCash(portfolio));
    }

    /** A rebalance plan plus where its new money comes from. */
    public record RebalanceProposal(RebalanceService.RebalancePlan plan, BigDecimal contribution,
                                    BigDecimal cashUsed) {

        /** The plan's notes, plus one about free cash if any is invested. */
        public List<String> notes() {
            List<String> notes = new ArrayList<>(plan.notes());
            if (cashUsed.signum() > 0) {
                notes.add("Invests " + cashUsed.toPlainString() + " of free cash already in the portfolio.");
            }
            return notes;
        }
    }

    /**
     * Plans a rebalance of a valued portfolio. New money is the contribution (if any) plus the
     * portfolio's free cash, so leftovers from earlier orders get invested too.
     */
    public RebalanceProposal proposeRebalance(Snapshot s, BigDecimal contribution) {
        BigDecimal added = Money.money(contribution == null ? BigDecimal.ZERO : contribution);
        Money.requireNonNegative(added, "Contribution");
        BigDecimal cashUsed = s.freeCash();
        return new RebalanceProposal(rebalanceService.plan(s.values(), s.mix().finalMix(), added.add(cashUsed)),
                added, cashUsed);
    }

    /**
     * Cash that is not yet promised to anything: the cash balance minus open buy and FD orders and
     * lump-sum installments still to be sent. Never negative.
     */
    public BigDecimal freeCash(Portfolio portfolio) {
        BigDecimal pendingInstallments = installments.findByPortfolioIdOrderByDueDateAsc(portfolio.getId()).stream()
                .filter(i -> !i.isExecuted())
                .map(i -> i.amounts().total())
                .reduce(Money.ZERO, BigDecimal::add);
        BigDecimal free = portfolio.getCashBalance().subtract(pendingInstallments)
                .subtract(orderService.reservedForOpenOrders(portfolio));
        return free.signum() < 0 ? Money.ZERO : Money.money(free);
    }

    public Portfolio portfolioOf(Investor investor) {
        return portfolios.findByInvestorId(investor.getId())
                .orElseThrow(() -> new NotFoundException("No portfolio for investor " + investor.getFullName()));
    }

    /** Holdings, values, actual vs target mix, real returns and recent history of the logged-in investor. */
    @Transactional(readOnly = true)
    public PortfolioResponse currentPortfolio() {
        return view(currentUser.currentInvestor());
    }

    /** Full portfolio view of one investor. */
    @Transactional(readOnly = true)
    public PortfolioResponse view(Investor investor) {
        Snapshot s = snapshot(investor);
        Portfolio p = s.portfolio();
        ReturnsDto actualReturns = s.actual() == null ? null : returns(s.actual());
        return new PortfolioResponse(investor.getId(), investor.getFullName(), s.mix().age(), s.asOf(),
                s.totalValue(), s.values().total(), s.cash(), s.freeCash(), SplitDto.of(s.values()),
                AllocationDto.of(s.actual()),
                AllocationDto.of(s.mix().ageMix()), AllocationDto.of(s.mix().goalMix()),
                AllocationDto.of(s.mix().finalMix()), s.mix().goal() == null ? null : s.mix().goal().getName(),
                returns(s.mix().finalMix()), actualReturns, returnCalculator.getAssumptions().inflation(),
                s.drift(), s.needsRebalance(), investor.getMonthlyContribution(),
                investor.getAdvisor() == null ? null : investor.getAdvisor().getFullName(),
                p.getAssets().stream().map(a -> DtoMapper.holding(a, s.asOf())).toList(),
                transactions.findTop20ByPortfolioIdOrderByOccurredAtDescIdDesc(p.getId()).stream()
                        .map(DtoMapper::transaction).toList());
    }

    /** Expected nominal and real return of a mix under the configured assumptions. */
    public ReturnsDto returns(Allocation mix) {
        return new ReturnsDto(returnCalculator.expectedNominalReturnPercent(mix),
                returnCalculator.expectedRealReturnPercent(mix), returnCalculator.beatsInflation(mix));
    }

    /**
     * Year-by-year projection of the logged-in investor's portfolio at their final mix.
     *
     * @param monthly monthly contribution to assume; null uses the investor's saved amount
     */
    @Transactional(readOnly = true)
    public ProjectionResponse projection(int years, BigDecimal monthly) {
        Investor investor = currentUser.currentInvestor();
        Snapshot s = snapshot(investor);
        BigDecimal contribution = monthly == null ? investor.getMonthlyContribution() : Money.money(monthly);
        List<ProjectionPointDto> points = returnCalculator
                .project(s.totalValue(), contribution, s.mix().finalMix(), years).stream()
                .map(p -> new ProjectionPointDto(p.year(), p.contributed(), p.nominalValue(), p.realValue()))
                .toList();
        return new ProjectionResponse(years, s.totalValue(), contribution, AllocationDto.of(s.mix().finalMix()),
                returns(s.mix().finalMix()), returnCalculator.getAssumptions().inflation(), points);
    }

    /**
     * Invests a monthly contribution: splits it by the final mix and sends FD, SIP and trade orders
     * to the bank, fund house and broker.
     */
    @Transactional
    public ContributionResponse contribute(BigDecimal amount) {
        UserAccount account = currentUser.current();
        Investor investor = currentUser.currentInvestor();
        Snapshot s = snapshot(investor);
        AllocationSplit split = contributionPlanner.splitMonthly(amount, s.mix().finalMix());
        deposit(s.portfolio(), split.total(), "Monthly contribution split " + s.mix().finalMix());
        OrderService.Orders orders = orderService.createOrders(account, s.portfolio(), split, null,
                "Monthly contribution");
        return new ContributionResponse(SplitDto.of(split), AllocationDto.of(s.mix().finalMix()),
                orders.requests().stream().map(r -> DtoMapper.workRequest(r, account)).toList(), orders.notes());
    }

    /** Adds new money to a portfolio's cash and logs it as a contribution. */
    public void deposit(Portfolio portfolio, BigDecimal amount, String description) {
        portfolio.deposit(amount);
        transactions.save(new Transaction(portfolio, Transaction.Type.CONTRIBUTION, null, Money.money(amount),
                description, LocalDateTime.now(clock)));
    }

    /** Saves the amount the investor plans to add every month (used by projections). */
    @Transactional
    public BigDecimal setMonthlyContribution(BigDecimal amount) {
        Investor investor = currentUser.currentInvestor();
        investor.setMonthlyContribution(amount);
        return investor.getMonthlyContribution();
    }

    /**
     * Plans a lump sum: FD part on day one, MF and stock parts over 12 monthly installments. The
     * first installment is sent at once; the rest are sent by the daily scheduler when due.
     */
    @Transactional
    public List<InstallmentDto> investLumpSum(BigDecimal amount) {
        Investor investor = currentUser.currentInvestor();
        Snapshot s = snapshot(investor);
        List<PlannedInstallment> planned = new ArrayList<>();
        for (ContributionPlanner.Installment i : contributionPlanner.lumpSumPlan(amount, s.mix().finalMix(), s.asOf())) {
            planned.add(new PlannedInstallment(s.portfolio(), i.date(), i.amounts()));
        }
        BigDecimal total = planned.stream().map(i -> i.amounts().total()).reduce(Money.ZERO, BigDecimal::add);
        deposit(s.portfolio(), total, "Lump sum, invested over " + planned.size() + " installments");
        installments.saveAll(planned);
        executeDue(planned, s.asOf());
        return lumpSumPlan();
    }

    /** All lump-sum installments of the logged-in investor. */
    @Transactional(readOnly = true)
    public List<InstallmentDto> lumpSumPlan() {
        Portfolio p = portfolioOf(currentUser.currentInvestor());
        return installments.findByPortfolioIdOrderByDueDateAsc(p.getId()).stream()
                .map(i -> new InstallmentDto(i.getId(), i.getDueDate(), SplitDto.of(i.amounts()), i.isExecuted()))
                .toList();
    }

    /** Sends orders for every installment that has fallen due. Runs daily at 06:00. */
    @Scheduled(cron = "0 0 6 * * *")
    @Transactional
    public void executeDueInstallments() {
        LocalDate today = LocalDate.now(clock);
        executeDue(installments.findByExecutedFalseAndDueDateLessThanEqual(today), today);
    }

    private void executeDue(List<PlannedInstallment> list, LocalDate today) {
        for (PlannedInstallment i : list) {
            if (i.isExecuted() || i.getDueDate().isAfter(today)) {
                continue;
            }
            Portfolio p = i.getPortfolio();
            UserAccount owner = accounts.findByInvestorId(p.getInvestor().getId())
                    .orElseThrow(() -> new IllegalStateException("Investor has no account"));
            // The money was deposited when the lump sum was planned; this only sends the orders.
            orderService.createOrders(owner, p, i.amounts(), null, "Lump sum installment due " + i.getDueDate());
            i.markExecuted();
            log.info("Sent lump sum installment {} for portfolio {}", i.getId(), p.getId());
        }
    }
}
