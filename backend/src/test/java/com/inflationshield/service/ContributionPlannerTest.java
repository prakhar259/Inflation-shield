package com.inflationshield.service;

import com.inflationshield.domain.Allocation;
import com.inflationshield.domain.AllocationSplit;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContributionPlannerTest {

    private final ContributionPlanner planner = new ContributionPlanner();
    private final LocalDate start = LocalDate.of(2026, 1, 31);

    @Test
    void monthlyContributionIsSplitByFinalMix() {
        AllocationSplit split = planner.splitMonthly(new BigDecimal("10000"), Allocation.of(25, 35, 40));
        assertThat(split.fixedDeposit()).isEqualByComparingTo("2500.00");
        assertThat(split.mutualFund()).isEqualByComparingTo("3500.00");
        assertThat(split.stock()).isEqualByComparingTo("4000.00");
    }

    @Test
    void lumpSumPutsFdOnDayOneAndSpreadsTheRestOver12Months() {
        List<ContributionPlanner.Installment> plan =
                planner.lumpSumPlan(new BigDecimal("120000"), Allocation.of(25, 35, 40), start);

        assertThat(plan).hasSize(12);
        assertThat(plan.get(0).date()).isEqualTo(start);
        assertThat(plan.get(1).date()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(plan.get(0).amounts().fixedDeposit()).isEqualByComparingTo("30000.00");
        assertThat(plan.get(1).amounts().fixedDeposit()).isEqualByComparingTo("0.00");
        assertThat(plan).allSatisfy(i -> {
            assertThat(i.amounts().mutualFund()).isEqualByComparingTo("3500.00");
            assertThat(i.amounts().stock()).isEqualByComparingTo("4000.00");
        });
    }

    @Test
    void lumpSumRemainderGoesToLastInstallment() {
        List<ContributionPlanner.Installment> plan =
                planner.lumpSumPlan(new BigDecimal("100000"), Allocation.of(15, 30, 55), start);

        // stocks: 55000 / 12 = 4583.33 x 11, last = 4583.37
        assertThat(plan.get(0).amounts().stock()).isEqualByComparingTo("4583.33");
        assertThat(plan.get(11).amounts().stock()).isEqualByComparingTo("4583.37");
        BigDecimal total = plan.stream().map(i -> i.amounts().total()).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(total).isEqualByComparingTo("100000.00");
    }

    @Test
    void rejectsNonPositiveAmounts() {
        Allocation mix = Allocation.of(25, 35, 40);
        assertThatThrownBy(() -> planner.splitMonthly(BigDecimal.ZERO, mix)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> planner.lumpSumPlan(new BigDecimal("-5"), mix, start))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
