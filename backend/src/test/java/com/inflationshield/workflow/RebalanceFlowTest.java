package com.inflationshield.workflow;

import com.inflationshield.domain.Investor;
import com.inflationshield.dto.PortfolioDtos.PortfolioResponse;
import com.inflationshield.dto.WorkRequestDtos.ClientSummary;
import com.inflationshield.dto.WorkRequestDtos.CreateRebalanceRequest;
import com.inflationshield.dto.WorkRequestDtos.WorkRequestDto;
import com.inflationshield.repository.UserAccountRepository;
import com.inflationshield.service.AdvisorService;
import com.inflationshield.service.PortfolioService;
import com.inflationshield.service.WorkRequestService;
import com.inflationshield.workrequest.WorkRequestStatus;
import com.inflationshield.workrequest.WorkRequestType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The yearly rebalance flow end to end against the seeded demo data. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RebalanceFlowTest {

    @Autowired
    private UserDetailsService userDetailsService;
    @Autowired
    private UserAccountRepository accounts;
    @Autowired
    private WorkRequestService workRequests;
    @Autowired
    private AdvisorService advisorService;
    @Autowired
    private PortfolioService portfolioService;

    private void loginAs(String username) {
        UserDetails user = userDetailsService.loadUserByUsername(username);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    private Investor asha() {
        return accounts.findByUsername("investor").orElseThrow().getInvestor();
    }

    @Test
    void advisorSeesDriftedClient() {
        loginAs("advisor");
        List<ClientSummary> clients = advisorService.clients();
        assertThat(clients).extracting(ClientSummary::name).contains("Asha Verma", "Rajesh Iyer");
        ClientSummary asha = clients.stream().filter(c -> c.name().equals("Asha Verma")).findFirst().orElseThrow();
        assertThat(asha.needsRebalance()).isTrue();
        assertThat(asha.target().fdPercent()).isEqualByComparingTo("20");
    }

    @Test
    void fullRebalanceFlowMovesPortfolioToTarget() {
        Long investorId = asha().getId();
        loginAs("investor");
        BigDecimal totalBefore = portfolioService.currentPortfolio().totalValue();

        loginAs("advisor");
        WorkRequestDto rebalance = workRequests.createRebalance(new CreateRebalanceRequest(investorId, null, null));
        assertThat(rebalance.status()).isEqualTo(WorkRequestStatus.PENDING);
        assertThat(rebalance.canApprove()).isFalse();
        assertThatThrownBy(() -> workRequests.createRebalance(new CreateRebalanceRequest(investorId, null, null)))
                .isInstanceOf(IllegalStateException.class);

        loginAs("investor");
        WorkRequestDto mine = workRequests.inbox().stream().filter(r -> r.id().equals(rebalance.id())).findFirst()
                .orElseThrow();
        assertThat(mine.canApprove()).isTrue();
        WorkRequestDto approved = workRequests.approve(rebalance.id(), "Go ahead");
        assertThat(approved.status()).isEqualTo(WorkRequestStatus.APPROVED);

        List<WorkRequestDto> orders = workRequests.children(rebalance.id());
        assertThat(orders).isNotEmpty();
        assertThat(orders).allMatch(o -> o.status() == WorkRequestStatus.PENDING);

        Map<WorkRequestType, String> executorByType = Map.of(
                WorkRequestType.FD_OPEN, "banker",
                WorkRequestType.SIP, "fundmanager",
                WorkRequestType.TRADE_ORDER, "broker");
        for (WorkRequestDto order : orders) {
            loginAs(executorByType.get(order.type()));
            WorkRequestDto done = workRequests.complete(order.id(), null);
            assertThat(done.status()).isEqualTo(WorkRequestStatus.COMPLETED);
        }

        loginAs("investor");
        assertThat(workRequests.get(rebalance.id()).status()).isEqualTo(WorkRequestStatus.COMPLETED);
        PortfolioResponse after = portfolioService.currentPortfolio();
        // Whole shares and FD/MF rounding leave a small residual, far below the 5-point threshold.
        assertThat(after.driftPercent()).isLessThan(new BigDecimal("2.00"));
        assertThat(after.needsRebalance()).isFalse();
        assertThat(after.recentTransactions()).isNotEmpty();
        // Money only moves between holdings and cash: whole-share leftovers stay in the portfolio.
        assertThat(after.cashBalance()).isPositive();
        assertThat(after.totalValue().subtract(totalBefore).abs()).isLessThanOrEqualTo(new BigDecimal("0.10"));
        assertThat(after.totalValue()).isEqualByComparingTo(after.investedValue().add(after.cashBalance()));

        // The next rebalance invests that leftover cash.
        loginAs("advisor");
        assertThat(advisorService.preview(investorId, null).cashUsed()).isEqualByComparingTo(after.freeCash());
    }

    @Test
    void buyOrderCannotRunBeforeTheSellsThatFundIt() {
        Long investorId = asha().getId();
        loginAs("advisor");
        WorkRequestDto rebalance = workRequests.createRebalance(new CreateRebalanceRequest(investorId, null, null));
        loginAs("investor");
        workRequests.approve(rebalance.id(), null);

        List<WorkRequestDto> orders = workRequests.children(rebalance.id());
        int firstBuy = 0;
        while (isSell(orders.get(firstBuy))) {
            firstBuy++;
        }
        assertThat(firstBuy).as("sell orders come first").isPositive();
        assertThat(orders.subList(firstBuy, orders.size())).noneMatch(RebalanceFlowTest::isSell);

        WorkRequestDto buy = orders.get(firstBuy);
        loginAs(buy.type() == WorkRequestType.TRADE_ORDER ? "broker" : "fundmanager");
        assertThatThrownBy(() -> workRequests.complete(buy.id(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Not enough cash");
    }

    private static boolean isSell(WorkRequestDto order) {
        String side = order.details().get("side");
        return "SELL".equals(side) || "REDEEM".equals(side);
    }

    @Test
    void executedContributionKeepsEveryDollar() {
        loginAs("investor");
        BigDecimal totalBefore = portfolioService.currentPortfolio().totalValue();
        var response = portfolioService.contribute(new BigDecimal("15000"));
        PortfolioResponse waiting = portfolioService.currentPortfolio();
        assertThat(waiting.cashBalance()).isEqualByComparingTo("15000.00");
        assertThat(waiting.freeCash()).isEqualByComparingTo("0.00");

        for (WorkRequestDto order : response.requests()) {
            loginAs(switch (order.type()) {
                case FD_OPEN -> "banker";
                case SIP -> "fundmanager";
                default -> "broker";
            });
            workRequests.complete(order.id(), null);
        }
        loginAs("investor");
        PortfolioResponse after = portfolioService.currentPortfolio();
        assertThat(after.cashBalance()).isGreaterThanOrEqualTo(BigDecimal.ZERO).isLessThan(new BigDecimal("15000"));
        assertThat(after.totalValue().subtract(totalBefore.add(new BigDecimal("15000"))).abs())
                .isLessThanOrEqualTo(new BigDecimal("0.10"));
        assertThat(after.freeCash()).isEqualByComparingTo(after.cashBalance());
    }

    @Test
    void wrongRolesCannotActOnRequests() {
        Long investorId = asha().getId();
        loginAs("advisor");
        WorkRequestDto rebalance = workRequests.createRebalance(new CreateRebalanceRequest(investorId, null, null));

        loginAs("investor2");
        assertThatThrownBy(() -> workRequests.approve(rebalance.id(), null)).isInstanceOf(AccessDeniedException.class);

        loginAs("investor");
        workRequests.approve(rebalance.id(), null);
        WorkRequestDto order = workRequests.children(rebalance.id()).get(0);
        String wrongExecutor = order.type() == WorkRequestType.TRADE_ORDER ? "banker" : "broker";

        loginAs(wrongExecutor);
        assertThatThrownBy(() -> workRequests.complete(order.id(), null)).isInstanceOf(AccessDeniedException.class);
        loginAs("investor");
        assertThatThrownBy(() -> workRequests.complete(order.id(), null)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void rejectedOrderStillLetsRebalanceFinish() {
        Long investorId = asha().getId();
        loginAs("advisor");
        WorkRequestDto rebalance = workRequests.createRebalance(new CreateRebalanceRequest(investorId, null, null));
        loginAs("investor");
        workRequests.approve(rebalance.id(), null);

        for (WorkRequestDto order : workRequests.children(rebalance.id())) {
            loginAs(switch (order.type()) {
                case FD_OPEN -> "banker";
                case SIP -> "fundmanager";
                default -> "broker";
            });
            workRequests.reject(order.id(), "Market closed");
        }
        loginAs("investor");
        WorkRequestDto parent = workRequests.get(rebalance.id());
        assertThat(parent.status()).isEqualTo(WorkRequestStatus.COMPLETED);
        assertThat(parent.resolutionNote()).startsWith("0 of");
    }

    @Test
    void monthlyContributionCreatesOrdersSplitByFinalMix() {
        loginAs("investor");
        var response = portfolioService.contribute(new BigDecimal("15000"));
        assertThat(response.split().fixedDeposit()).isEqualByComparingTo("3000.00");
        assertThat(response.split().mutualFund()).isEqualByComparingTo("6000.00");
        assertThat(response.split().stock()).isEqualByComparingTo("6000.00");
        assertThat(response.requests()).extracting(WorkRequestDto::type)
                .contains(WorkRequestType.FD_OPEN, WorkRequestType.SIP, WorkRequestType.TRADE_ORDER);
    }

    @Test
    void advisoryQuestionIsAnsweredByAdvisor() {
        loginAs("advisor");
        WorkRequestDto question = workRequests.inbox().stream()
                .filter(r -> r.type() == WorkRequestType.ADVISORY && r.status() == WorkRequestStatus.PENDING)
                .findFirst().orElseThrow();
        assertThat(question.canComplete()).isTrue();
        assertThatThrownBy(() -> workRequests.complete(question.id(), " "))
                .isInstanceOf(IllegalArgumentException.class);
        WorkRequestDto answered = workRequests.complete(question.id(), "Yes, raise it to 18,000.");
        assertThat(answered.details()).containsEntry("answer", "Yes, raise it to 18,000.");
    }
}
