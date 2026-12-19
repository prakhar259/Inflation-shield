package com.inflationshield.service;

import com.inflationshield.config.RebalanceProperties;
import com.inflationshield.domain.Allocation;
import com.inflationshield.domain.AllocationSplit;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RebalanceServiceTest {

    private final RebalanceService service = new RebalanceService(RebalanceProperties.defaults());

    private static AllocationSplit split(String fd, String mf, String stock) {
        return new AllocationSplit(new BigDecimal(fd), new BigDecimal(mf), new BigDecimal(stock));
    }

    @Test
    void driftIsLargestGapInPoints() {
        Allocation actual = new Allocation(new BigDecimal("21.05"), new BigDecimal("50.30"), new BigDecimal("28.65"));
        assertThat(service.drift(actual, Allocation.of(20, 40, 40))).isEqualByComparingTo("11.35");
        assertThat(service.needsRebalance(new BigDecimal("11.35"))).isTrue();
        assertThat(service.needsRebalance(new BigDecimal("4.99"))).isFalse();
        assertThat(service.drift(null, Allocation.of(20, 40, 40))).isEqualByComparingTo("0");
    }

    @Test
    void fullRebalanceRestoresTargetExactly() {
        // 1,000,000 at 10/60/30, target 25/35/40
        RebalanceService.RebalancePlan plan =
                service.plan(split("100000", "600000", "300000"), Allocation.of(25, 35, 40), BigDecimal.ZERO);

        assertThat(plan.mode()).isEqualTo(RebalanceService.Mode.FULL_REBALANCE);
        assertThat(plan.deltas().fixedDeposit()).isEqualByComparingTo("150000.00");
        assertThat(plan.deltas().mutualFund()).isEqualByComparingTo("-250000.00");
        assertThat(plan.deltas().stock()).isEqualByComparingTo("100000.00");
        assertThat(plan.deltas().total()).isEqualByComparingTo("0");
        assertThat(plan.targetValues().fixedDeposit()).isEqualByComparingTo("250000.00");
    }

    @Test
    void fullRebalanceWithContributionSumsToContribution() {
        RebalanceService.RebalancePlan plan =
                service.plan(split("200000", "500000", "400000"), Allocation.of(40, 35, 25), new BigDecimal("100000"));
        assertThat(plan.deltas().total()).isEqualByComparingTo("100000.00");
        assertThat(plan.targetValues().fixedDeposit()).isEqualByComparingTo("480000.00"); // 40% of 1.2M
    }

    @Test
    void fdSurplusIsNeverSold() {
        // FD 50% but target only 20%: keep the FD, balance MF:Stock 40:40 over the remaining 500,000
        RebalanceService.RebalancePlan plan =
                service.plan(split("500000", "100000", "400000"), Allocation.of(20, 40, 40), BigDecimal.ZERO);

        assertThat(plan.deltas().fixedDeposit()).isEqualByComparingTo("0");
        assertThat(plan.deltas().mutualFund()).isEqualByComparingTo("150000.00");
        assertThat(plan.deltas().stock()).isEqualByComparingTo("-150000.00");
        assertThat(plan.notes()).anyMatch(n -> n.contains("locked"));
    }

    @Test
    void smallPortfolioSendsNewMoneyToUnderweightAssetsWithoutSelling() {
        // 100,000 at 10/50/40 with target 20/40/40, adding 10,000: new total 110,000
        // ideal 22,000 / 44,000 / 44,000 -> shortfalls FD 12,000, MF 0, Stock 4,000 (total 16,000)
        RebalanceService.RebalancePlan plan =
                service.plan(split("10000", "50000", "40000"), Allocation.of(20, 40, 40), new BigDecimal("10000"));

        assertThat(plan.mode()).isEqualTo(RebalanceService.Mode.CONTRIBUTION_ONLY);
        assertThat(plan.deltas().fixedDeposit()).isEqualByComparingTo("7500.00");
        assertThat(plan.deltas().mutualFund()).isEqualByComparingTo("0");
        assertThat(plan.deltas().stock()).isEqualByComparingTo("2500.00");
        assertThat(plan.deltas().mutualFund().signum()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void smallPortfolioWithMoreMoneyThanShortfallSplitsTheRestByMix() {
        // shortfall 16,000 from the case above; 26,000 new money leaves 10,000 split 20/40/40
        RebalanceService.RebalancePlan plan =
                service.plan(split("10000", "50000", "40000"), Allocation.of(20, 40, 40), new BigDecimal("26000"));
        assertThat(plan.deltas().total()).isEqualByComparingTo("26000.00");
        assertThat(plan.deltas().mutualFund().signum()).isGreaterThanOrEqualTo(0);
        assertThat(plan.deltas().stock().signum()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void emptyPortfolioWithoutMoneyCannotBeRebalanced() {
        assertThatThrownBy(() -> service.plan(split("0", "0", "0"), Allocation.of(20, 40, 40), BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void distributeAddsUpExactlyAndGivesRemainderToLargest() {
        Map<String, BigDecimal> weights = new LinkedHashMap<>();
        weights.put("A", new BigDecimal("1"));
        weights.put("B", new BigDecimal("1"));
        weights.put("C", new BigDecimal("2"));
        Map<String, BigDecimal> parts = RebalanceService.distribute(new BigDecimal("100.01"), weights);
        assertThat(parts.get("A")).isEqualByComparingTo("25.00");
        assertThat(parts.get("B")).isEqualByComparingTo("25.00");
        assertThat(parts.get("C")).isEqualByComparingTo("50.01");
    }
}
