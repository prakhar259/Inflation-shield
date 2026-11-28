package com.inflationshield.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Fixed deposit valued with A = P(1 + r/n)^(nt).
 *
 * <p>Interest is credited per completed compounding period, so the value only steps up at the end
 * of each period and never grows past maturity.
 */
@Entity
@DiscriminatorValue("FD")
public class FixedDeposit extends Asset {

    @Column(precision = 19, scale = 2)
    private BigDecimal principal;

    @Column(precision = 5, scale = 2)
    private BigDecimal annualRatePercent;

    private int compoundingPerYear;

    private LocalDate startDate;

    private int tenureMonths;

    protected FixedDeposit() {
        // for JPA
    }

    public FixedDeposit(String name, BigDecimal principal, BigDecimal annualRatePercent,
                        int compoundingPerYear, LocalDate startDate, int tenureMonths) {
        super(name);
        this.principal = Money.money(Money.requirePositive(principal, "Principal"));
        this.annualRatePercent = Money.percent(Money.requireNonNegative(annualRatePercent, "Interest rate"));
        if (compoundingPerYear <= 0 || 12 % compoundingPerYear != 0) {
            throw new IllegalArgumentException("Compounding per year must be 1, 2, 3, 4, 6 or 12");
        }
        if (startDate == null) {
            throw new IllegalArgumentException("Start date is required");
        }
        if (tenureMonths <= 0) {
            throw new IllegalArgumentException("Tenure must be at least one month");
        }
        this.compoundingPerYear = compoundingPerYear;
        this.startDate = startDate;
        this.tenureMonths = tenureMonths;
    }

    @Override
    public BigDecimal currentValue(LocalDate asOf) {
        LocalDate end = asOf.isAfter(getMaturityDate()) ? getMaturityDate() : asOf;
        long monthsElapsed = end.isBefore(startDate) ? 0 : ChronoUnit.MONTHS.between(startDate, end);
        int monthsPerPeriod = 12 / compoundingPerYear;
        int periods = (int) (monthsElapsed / monthsPerPeriod);
        return valueAfterPeriods(periods);
    }

    /** Value at maturity. */
    public BigDecimal maturityValue() {
        return valueAfterPeriods(tenureMonths / (12 / compoundingPerYear));
    }

    private BigDecimal valueAfterPeriods(int periods) {
        return Money.money(principal.multiply(
                Money.growthFactor(annualRatePercent, compoundingPerYear, periods), Money.MATH));
    }

    public LocalDate getMaturityDate() {
        return startDate.plusMonths(tenureMonths);
    }

    @Override
    public AssetType getType() {
        return AssetType.FIXED_DEPOSIT;
    }

    public BigDecimal getPrincipal() {
        return principal;
    }

    public BigDecimal getAnnualRatePercent() {
        return annualRatePercent;
    }

    public int getCompoundingPerYear() {
        return compoundingPerYear;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public int getTenureMonths() {
        return tenureMonths;
    }
}
