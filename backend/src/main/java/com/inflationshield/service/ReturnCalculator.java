package com.inflationshield.service;

import com.inflationshield.domain.Allocation;
import com.inflationshield.domain.AssetType;
import com.inflationshield.domain.Money;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Real-return and projection math. All inputs and outputs are BigDecimal percents or money. */
@Service
public class ReturnCalculator {

    private static final BigDecimal MONTHS_PER_YEAR = new BigDecimal("12");

    private final ReturnAssumptions assumptions;

    public ReturnCalculator(ReturnAssumptions assumptions) {
        this.assumptions = assumptions;
    }

    /** One year of a projection. */
    public record ProjectionPoint(int year, BigDecimal contributed, BigDecimal nominalValue,
                                  BigDecimal realValue) {
    }

    public ReturnAssumptions getAssumptions() {
        return assumptions;
    }

    /**
     * Real return = (1 + nominal) / (1 + inflation) - 1.
     *
     * @param nominalPercent   nominal return, e.g. 10.00
     * @param inflationPercent inflation, e.g. 8.00
     * @return real return as a percent, 2 places
     */
    public BigDecimal realReturnPercent(BigDecimal nominalPercent, BigDecimal inflationPercent) {
        if (nominalPercent == null) {
            throw new IllegalArgumentException("Nominal return is required");
        }
        Money.requireNonNegative(inflationPercent, "Inflation");
        BigDecimal growth = BigDecimal.ONE.add(Money.toFraction(nominalPercent));
        BigDecimal inflation = BigDecimal.ONE.add(Money.toFraction(inflationPercent));
        return Money.toPercent(growth.divide(inflation, Money.MATH).subtract(BigDecimal.ONE));
    }

    /** Real return against the configured inflation rate. */
    public BigDecimal realReturnPercent(BigDecimal nominalPercent) {
        return realReturnPercent(nominalPercent, assumptions.inflation());
    }

    /** Weighted assumed nominal return of a mix, e.g. 15/30/55 gives 11.20%. */
    public BigDecimal expectedNominalReturnPercent(Allocation mix) {
        BigDecimal weighted = BigDecimal.ZERO;
        for (AssetType type : AssetType.values()) {
            weighted = weighted.add(mix.percentFor(type).multiply(assumptions.rateFor(type)));
        }
        return Money.percent(weighted.divide(Money.HUNDRED, Money.MATH));
    }

    /** Assumed real return of a mix after the configured inflation. */
    public BigDecimal expectedRealReturnPercent(Allocation mix) {
        return realReturnPercent(expectedNominalReturnPercent(mix));
    }

    /** True if the mix is expected to grow faster than inflation. */
    public boolean beatsInflation(Allocation mix) {
        return expectedRealReturnPercent(mix).signum() > 0;
    }

    /**
     * Compound value A = P(1 + r/n)^(n*t) for a whole number of periods.
     *
     * @param principal         starting amount
     * @param annualRatePercent nominal annual rate as a percent
     * @param periodsPerYear    n
     * @param periods           n * t, a whole number
     */
    public BigDecimal futureValue(BigDecimal principal, BigDecimal annualRatePercent,
                                  int periodsPerYear, int periods) {
        Money.requireNonNegative(principal, "Principal");
        return Money.money(principal.multiply(
                Money.growthFactor(annualRatePercent, periodsPerYear, periods), Money.MATH));
    }

    /** Today's purchasing power of an amount received after the given years of inflation. */
    public BigDecimal inflationAdjusted(BigDecimal amount, int years) {
        if (years < 0) {
            throw new IllegalArgumentException("Years cannot be negative");
        }
        BigDecimal deflator = Money.growthFactor(assumptions.inflation(), 1, years);
        return Money.money(amount.divide(deflator, Money.MATH));
    }

    /**
     * Year-by-year projection of a portfolio held at a fixed mix.
     *
     * <p>Each asset bucket grows once a year at its assumed rate. A year's contributions
     * (12 x monthly) are split by the mix and added at the end of that year, so they earn nothing
     * in the year they are paid in (a conservative simplification). Real values deflate the nominal
     * value by the configured inflation. Year 0 is the starting point.
     *
     * @param initialAmount       amount invested today
     * @param monthlyContribution amount added every month (may be zero)
     * @param mix                 the mix held throughout (rebalanced yearly)
     * @param years               1 to 60
     */
    public List<ProjectionPoint> project(BigDecimal initialAmount, BigDecimal monthlyContribution,
                                         Allocation mix, int years) {
        Money.requireNonNegative(initialAmount, "Initial amount");
        Money.requireNonNegative(monthlyContribution, "Monthly contribution");
        if (mix == null) {
            throw new IllegalArgumentException("Allocation is required");
        }
        if (years < 1 || years > 60) {
            throw new IllegalArgumentException("Years must be between 1 and 60");
        }

        BigDecimal yearlyContribution = monthlyContribution.multiply(MONTHS_PER_YEAR);
        Map<AssetType, BigDecimal> buckets = new EnumMap<>(AssetType.class);
        for (AssetType type : AssetType.values()) {
            buckets.put(type, initialAmount.multiply(Money.toFraction(mix.percentFor(type)), Money.MATH));
        }

        List<ProjectionPoint> points = new ArrayList<>();
        BigDecimal contributed = initialAmount;
        points.add(point(0, contributed, initialAmount));

        for (int year = 1; year <= years; year++) {
            BigDecimal total = BigDecimal.ZERO;
            for (AssetType type : AssetType.values()) {
                BigDecimal grown = buckets.get(type)
                        .multiply(BigDecimal.ONE.add(Money.toFraction(assumptions.rateFor(type))), Money.MATH)
                        .add(yearlyContribution.multiply(Money.toFraction(mix.percentFor(type)), Money.MATH));
                buckets.put(type, grown);
                total = total.add(grown);
            }
            contributed = contributed.add(yearlyContribution);
            points.add(point(year, contributed, total));
        }
        return points;
    }

    private ProjectionPoint point(int year, BigDecimal contributed, BigDecimal nominal) {
        BigDecimal deflator = Money.growthFactor(assumptions.inflation(), 1, year);
        return new ProjectionPoint(year, Money.money(contributed), Money.money(nominal),
                Money.money(nominal.divide(deflator, Money.MATH)));
    }
}
