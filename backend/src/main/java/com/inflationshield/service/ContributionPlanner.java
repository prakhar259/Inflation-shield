package com.inflationshield.service;

import com.inflationshield.domain.Allocation;
import com.inflationshield.domain.AllocationSplit;
import com.inflationshield.domain.Money;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Plans how new money enters the portfolio: monthly contributions and lump sums. */
@Service
public class ContributionPlanner {

    static final int LUMP_SUM_MONTHS = 12;

    /** One dated purchase of a lump-sum plan. */
    public record Installment(LocalDate date, AllocationSplit amounts) {
    }

    /**
     * Splits a monthly contribution by the investor's final mix. The parts add up exactly to the
     * contribution.
     */
    public AllocationSplit splitMonthly(BigDecimal contribution, Allocation finalMix) {
        Money.requirePositive(contribution, "Contribution");
        return finalMix.split(contribution);
    }

    /**
     * Lump-sum plan: the FD portion is invested on day one; the MF and stock portions are spread
     * evenly over 12 monthly installments starting on day one. Each installment is rounded down to
     * the cent and the last one absorbs the remainder, so the plan adds up exactly to {@code amount}.
     */
    public List<Installment> lumpSumPlan(BigDecimal amount, Allocation finalMix, LocalDate startDate) {
        Money.requirePositive(amount, "Lump sum");
        if (startDate == null) {
            throw new IllegalArgumentException("Start date is required");
        }
        AllocationSplit total = finalMix.split(amount);
        BigDecimal mfEach = monthlyShare(total.mutualFund());
        BigDecimal stockEach = monthlyShare(total.stock());

        List<Installment> plan = new ArrayList<>(LUMP_SUM_MONTHS);
        for (int month = 0; month < LUMP_SUM_MONTHS; month++) {
            boolean first = month == 0;
            boolean last = month == LUMP_SUM_MONTHS - 1;
            BigDecimal fd = first ? total.fixedDeposit() : Money.ZERO;
            BigDecimal mf = last ? remainder(total.mutualFund(), mfEach) : mfEach;
            BigDecimal stock = last ? remainder(total.stock(), stockEach) : stockEach;
            plan.add(new Installment(startDate.plusMonths(month), new AllocationSplit(fd, mf, stock)));
        }
        return plan;
    }

    private static BigDecimal monthlyShare(BigDecimal total) {
        return total.divide(BigDecimal.valueOf(LUMP_SUM_MONTHS), Money.MONEY_SCALE, RoundingMode.DOWN);
    }

    private static BigDecimal remainder(BigDecimal total, BigDecimal each) {
        return total.subtract(each.multiply(BigDecimal.valueOf(LUMP_SUM_MONTHS - 1)));
    }
}
