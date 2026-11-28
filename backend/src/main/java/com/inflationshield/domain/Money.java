package com.inflationshield.domain;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Shared BigDecimal rules for all financial math.
 *
 * <p>Currency is rounded to {@link #MONEY_SCALE} places with HALF_UP. Intermediate results keep
 * {@link #MATH} precision (34 significant digits) and are only rounded at the end. Percent values
 * are passed around as percents (7.00 means 7%) and converted to fractions only here.
 */
public final class Money {

    public static final int MONEY_SCALE = 2;
    public static final int PERCENT_SCALE = 2;
    public static final int UNITS_SCALE = 4;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    public static final MathContext MATH = MathContext.DECIMAL128;

    public static final BigDecimal ZERO = money(BigDecimal.ZERO);
    public static final BigDecimal HUNDRED = new BigDecimal("100");

    private Money() {
    }

    /** Rounds a value to currency scale (2 places, HALF_UP). */
    public static BigDecimal money(BigDecimal value) {
        return value.setScale(MONEY_SCALE, ROUNDING);
    }

    /** Parses a currency amount from a string, e.g. "1250.00". */
    public static BigDecimal money(String value) {
        return money(new BigDecimal(value));
    }

    /** Rounds a percent value to 2 places, HALF_UP. */
    public static BigDecimal percent(BigDecimal value) {
        return value.setScale(PERCENT_SCALE, ROUNDING);
    }

    /** Converts a percent (7.00) to a fraction (0.07) without losing precision. */
    public static BigDecimal toFraction(BigDecimal percent) {
        return percent.divide(HUNDRED, MATH);
    }

    /** Converts a fraction (0.07) to a percent (7.00), rounded to 2 places. */
    public static BigDecimal toPercent(BigDecimal fraction) {
        return percent(fraction.multiply(HUNDRED, MATH));
    }

    /** Returns {@code percent}% of {@code amount}, rounded to currency scale. */
    public static BigDecimal percentOf(BigDecimal amount, BigDecimal percent) {
        return money(amount.multiply(toFraction(percent), MATH));
    }

    /**
     * Compound growth factor (1 + r/n)^periods, unrounded.
     *
     * @param annualRatePercent nominal annual rate as a percent
     * @param periodsPerYear    compounding periods per year (1, 2, 4, 12, ...)
     * @param periods           whole number of compounding periods elapsed
     */
    public static BigDecimal growthFactor(BigDecimal annualRatePercent, int periodsPerYear, int periods) {
        if (periodsPerYear <= 0) {
            throw new IllegalArgumentException("Compounding periods per year must be positive");
        }
        if (periods < 0) {
            throw new IllegalArgumentException("Number of periods cannot be negative");
        }
        BigDecimal ratePerPeriod = toFraction(annualRatePercent)
                .divide(BigDecimal.valueOf(periodsPerYear), MATH);
        return BigDecimal.ONE.add(ratePerPeriod, MATH).pow(periods, MATH);
    }

    /** Rejects null or negative amounts with a clear message. */
    public static BigDecimal requireNonNegative(BigDecimal value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " is required");
        }
        if (value.signum() < 0) {
            throw new IllegalArgumentException(name + " cannot be negative");
        }
        return value;
    }

    /** Rejects null, zero or negative amounts with a clear message. */
    public static BigDecimal requirePositive(BigDecimal value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " is required");
        }
        if (value.signum() <= 0) {
            throw new IllegalArgumentException(name + " must be greater than zero");
        }
        return value;
    }
}
