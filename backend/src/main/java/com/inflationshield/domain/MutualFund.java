package com.inflationshield.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Mutual fund holding valued as units x NAV. Units and NAV keep 4 decimal places. */
@Entity
@DiscriminatorValue("MF")
public class MutualFund extends Asset {

    private String schemeCode;

    @Column(precision = 19, scale = 4)
    private BigDecimal units;

    @Column(precision = 19, scale = 4)
    private BigDecimal nav;

    protected MutualFund() {
        // for JPA
    }

    public MutualFund(String name, String schemeCode, BigDecimal units, BigDecimal nav) {
        super(name);
        if (schemeCode == null || schemeCode.isBlank()) {
            throw new IllegalArgumentException("Scheme code is required");
        }
        this.schemeCode = schemeCode;
        this.units = units(Money.requireNonNegative(units, "Units"));
        this.nav = units(Money.requirePositive(nav, "NAV"));
    }

    @Override
    public BigDecimal currentValue(LocalDate asOf) {
        return Money.money(units.multiply(nav, Money.MATH));
    }

    /**
     * Buys units with the given amount at the current NAV.
     *
     * @return units allotted (4 decimal places, rounded down so the investor is never over-allotted)
     */
    public BigDecimal invest(BigDecimal amount) {
        Money.requirePositive(amount, "Investment amount");
        BigDecimal allotted = amount.divide(nav, Money.UNITS_SCALE, java.math.RoundingMode.DOWN);
        units = units.add(allotted);
        return allotted;
    }

    /**
     * Redeems units at the current NAV.
     *
     * @return redemption proceeds at currency scale
     * @throws IllegalArgumentException if more units are requested than are held
     */
    public BigDecimal redeem(BigDecimal unitsToRedeem) {
        Money.requirePositive(unitsToRedeem, "Units to redeem");
        if (unitsToRedeem.compareTo(units) > 0) {
            throw new IllegalArgumentException("Cannot redeem " + unitsToRedeem.toPlainString()
                    + " units of " + schemeCode + "; only " + units.toPlainString() + " held");
        }
        units = units.subtract(unitsToRedeem);
        return Money.money(unitsToRedeem.multiply(nav, Money.MATH));
    }

    public void updateNav(BigDecimal newNav) {
        this.nav = units(Money.requirePositive(newNav, "NAV"));
    }

    private static BigDecimal units(BigDecimal value) {
        return value.setScale(Money.UNITS_SCALE, Money.ROUNDING);
    }

    @Override
    public AssetType getType() {
        return AssetType.MUTUAL_FUND;
    }

    public String getSchemeCode() {
        return schemeCode;
    }

    public BigDecimal getUnits() {
        return units;
    }

    public BigDecimal getNav() {
        return nav;
    }
}
