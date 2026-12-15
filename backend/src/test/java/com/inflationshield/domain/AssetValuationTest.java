package com.inflationshield.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AssetValuationTest {

    private static final LocalDate START = LocalDate.of(2024, 1, 1);

    private FixedDeposit quarterlyFd() {
        // 100,000 at 8% compounded quarterly (2% per quarter) for 24 months
        return new FixedDeposit("Bank FD", new BigDecimal("100000"), new BigDecimal("8"), 4, START, 24);
    }

    @Test
    void fdHasPrincipalBeforeFirstPeriodCompletes() {
        assertThat(quarterlyFd().currentValue(LocalDate.of(2024, 3, 31))).isEqualByComparingTo("100000.00");
    }

    @Test
    void fdHasPrincipalBeforeStartDate() {
        assertThat(quarterlyFd().currentValue(LocalDate.of(2023, 6, 1))).isEqualByComparingTo("100000.00");
    }

    @Test
    void fdCompoundsPerCompletedQuarter() {
        // 100000 * 1.02^2
        assertThat(quarterlyFd().currentValue(LocalDate.of(2024, 7, 1))).isEqualByComparingTo("104040.00");
    }

    @Test
    void fdStopsGrowingAtMaturity() {
        // 100000 * 1.02^8 = 117165.9381
        FixedDeposit fd = quarterlyFd();
        assertThat(fd.maturityValue()).isEqualByComparingTo("117165.94");
        assertThat(fd.currentValue(LocalDate.of(2030, 1, 1))).isEqualByComparingTo("117165.94");
        assertThat(fd.getMaturityDate()).isEqualTo(LocalDate.of(2026, 1, 1));
    }

    @Test
    void fdRejectsUnsupportedCompounding() {
        assertThatThrownBy(() -> new FixedDeposit("x", BigDecimal.TEN, BigDecimal.ONE, 5, START, 12))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void mutualFundValueIsUnitsTimesNavRoundedHalfUp() {
        MutualFund mf = new MutualFund("Index Fund", "IDX01", new BigDecimal("100.5"), new BigDecimal("20.25"));
        // 100.5 * 20.25 = 2035.125
        assertThat(mf.currentValue(START)).isEqualByComparingTo("2035.13");
    }

    @Test
    void mutualFundRedeemReducesUnits() {
        MutualFund mf = new MutualFund("Index Fund", "IDX01", new BigDecimal("100.5"), new BigDecimal("20.25"));
        assertThat(mf.redeem(new BigDecimal("50"))).isEqualByComparingTo("1012.50");
        assertThat(mf.getUnits()).isEqualByComparingTo("50.5");
    }

    @Test
    void mutualFundCannotRedeemMoreThanHeld() {
        MutualFund mf = new MutualFund("Index Fund", "IDX01", new BigDecimal("100.5"), new BigDecimal("20.25"));
        assertThatThrownBy(() -> mf.redeem(new BigDecimal("200")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only 100.5000 held");
        assertThat(mf.getUnits()).isEqualByComparingTo("100.5");
    }

    @Test
    void mutualFundInvestAllotsUnitsRoundedDown() {
        MutualFund mf = new MutualFund("Index Fund", "IDX01", BigDecimal.ZERO, new BigDecimal("30"));
        assertThat(mf.invest(new BigDecimal("1000"))).isEqualByComparingTo("33.3333");
    }

    @Test
    void stockValueIsQuantityTimesPrice() {
        Stock stock = new Stock("Acme Corp", "acme", 10, new BigDecimal("1500.50"));
        assertThat(stock.currentValue(START)).isEqualByComparingTo("15005.00");
        assertThat(stock.getSymbol()).isEqualTo("ACME");
    }

    @Test
    void stockCannotSellMoreThanHeld() {
        Stock stock = new Stock("Acme Corp", "ACME", 10, new BigDecimal("1500.50"));
        assertThatThrownBy(() -> stock.sell(11)).isInstanceOf(IllegalArgumentException.class);
        assertThat(stock.sell(4)).isEqualByComparingTo("6002.00");
        assertThat(stock.getQuantity()).isEqualTo(6);
    }

    @Test
    void cashCountsInTotalButNotInAllocation() {
        Portfolio portfolio = new Portfolio(new Investor("Test Investor", LocalDate.of(1990, 5, 1)));
        assertThat(portfolio.getCashBalance()).isEqualByComparingTo("0.00");
        portfolio.deposit(new BigDecimal("500.255"));
        assertThat(portfolio.getCashBalance()).isEqualByComparingTo("500.26");

        portfolio.addAsset(new MutualFund("MF", "S1", new BigDecimal("100"), new BigDecimal("10")));
        portfolio.addAsset(new Stock("Stock", "ABC", 10, new BigDecimal("100")));
        assertThat(portfolio.investedValue(START)).isEqualByComparingTo("2000.00");
        assertThat(portfolio.totalValue(START)).isEqualByComparingTo("2500.26");
        assertThat(portfolio.currentAllocation(START).orElseThrow().getMfPercent()).isEqualByComparingTo("50.00");

        portfolio.withdrawCash(new BigDecimal("500.00"));
        assertThat(portfolio.getCashBalance()).isEqualByComparingTo("0.26");
        assertThatThrownBy(() -> portfolio.withdrawCash(new BigDecimal("0.27")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Not enough cash");
        assertThatThrownBy(() -> portfolio.deposit(new BigDecimal("-1"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void portfolioTotalsAndActualAllocation() {
        Portfolio portfolio = new Portfolio(new Investor("Test Investor", LocalDate.of(1990, 5, 1)));
        assertThat(portfolio.currentAllocation(START)).isEmpty();

        portfolio.addAsset(new FixedDeposit("FD", new BigDecimal("1000"), new BigDecimal("7"), 4, START, 12));
        portfolio.addAsset(new MutualFund("MF", "S1", new BigDecimal("100"), new BigDecimal("10")));
        portfolio.addAsset(new Stock("Stock", "ABC", 10, new BigDecimal("100")));

        assertThat(portfolio.totalValue(START)).isEqualByComparingTo("3000.00");
        Allocation actual = portfolio.currentAllocation(START).orElseThrow();
        assertThat(actual.getFdPercent()).isEqualByComparingTo("33.33");
        assertThat(actual.getMfPercent()).isEqualByComparingTo("33.33");
        assertThat(actual.getStockPercent()).isEqualByComparingTo("33.34");
    }

    @Test
    void investorAgeAndGoalHorizon() {
        Investor investor = new Investor("Test Investor", LocalDate.of(1990, 5, 1));
        assertThat(investor.ageOn(LocalDate.of(2026, 4, 30))).isEqualTo(35);
        assertThat(investor.ageOn(LocalDate.of(2026, 5, 1))).isEqualTo(36);

        LocalDate today = LocalDate.of(2026, 1, 15);
        Goal house = new Goal(investor, "House", new BigDecimal("5000000"), LocalDate.of(2031, 1, 14));
        assertThat(house.yearsRemaining(today)).isEqualByComparingTo("4.92"); // 59 months
        Goal past = new Goal(investor, "Car", new BigDecimal("1"), LocalDate.of(2020, 1, 1));
        assertThat(past.yearsRemaining(today)).isEqualByComparingTo("0");
    }
}
