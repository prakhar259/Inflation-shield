package com.inflationshield.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** All holdings of one investor. */
@Entity
@Table(name = "portfolio")
public class Portfolio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "investor_id", unique = true)
    private Investor investor;

    @OneToMany(mappedBy = "portfolio", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Asset> assets = new ArrayList<>();

    /**
     * Money held in the portfolio but not invested: contributions waiting for their orders, sale
     * proceeds, and leftovers from whole-share buys.
     */
    @Column(name = "cash_balance", precision = 19, scale = 2)
    private BigDecimal cashBalance = Money.ZERO;

    protected Portfolio() {
        // for JPA
    }

    public Portfolio(Investor investor) {
        if (investor == null) {
            throw new IllegalArgumentException("Investor is required");
        }
        this.investor = investor;
    }

    public void addAsset(Asset asset) {
        if (asset == null) {
            throw new IllegalArgumentException("Asset is required");
        }
        asset.setPortfolio(this);
        assets.add(asset);
    }

    public void removeAsset(Asset asset) {
        if (assets.remove(asset)) {
            asset.setPortfolio(null);
        }
    }

    /** Uninvested money. Null-safe for rows created before the column existed. */
    public BigDecimal getCashBalance() {
        return cashBalance == null ? Money.ZERO : cashBalance;
    }

    /** Adds money to the cash balance (a contribution or sale proceeds). */
    public void deposit(BigDecimal amount) {
        Money.requireNonNegative(amount, "Deposit");
        cashBalance = Money.money(getCashBalance().add(amount));
    }

    /**
     * Takes money out of the cash balance to pay for a purchase.
     *
     * @throws IllegalArgumentException if the cash balance is smaller than the amount
     */
    public void withdrawCash(BigDecimal amount) {
        Money.requireNonNegative(amount, "Withdrawal");
        BigDecimal needed = Money.money(amount);
        if (needed.compareTo(getCashBalance()) > 0) {
            throw new IllegalArgumentException("Not enough cash in the portfolio: " + getCashBalance().toPlainString()
                    + " available, " + needed.toPlainString() + " needed. If this order is part of a rebalance, "
                    + "execute its sell orders first.");
        }
        cashBalance = getCashBalance().subtract(needed);
    }

    /** Sum of all holdings' values on the given date, without cash. */
    public BigDecimal investedValue(LocalDate asOf) {
        return assets.stream()
                .map(a -> a.currentValue(asOf))
                .reduce(Money.ZERO, BigDecimal::add);
    }

    /** Holdings plus cash on the given date. */
    public BigDecimal totalValue(LocalDate asOf) {
        return investedValue(asOf).add(getCashBalance());
    }

    /** Sum of the values of holdings of one asset type. */
    public BigDecimal valueOf(AssetType type, LocalDate asOf) {
        return assets.stream()
                .filter(a -> a.getType() == type)
                .map(a -> a.currentValue(asOf))
                .reduce(Money.ZERO, BigDecimal::add);
    }

    /** Current values split by asset type. */
    public AllocationSplit valueSplit(LocalDate asOf) {
        return new AllocationSplit(
                valueOf(AssetType.FIXED_DEPOSIT, asOf),
                valueOf(AssetType.MUTUAL_FUND, asOf),
                valueOf(AssetType.STOCK, asOf));
    }

    /**
     * Actual weights of the portfolio. FD and MF percents are rounded to 2 places and the stock
     * percent takes the remainder so the result always adds up to 100. Cash is left out. Empty if
     * nothing is invested yet.
     */
    public Optional<Allocation> currentAllocation(LocalDate asOf) {
        BigDecimal total = investedValue(asOf);
        if (total.signum() == 0) {
            return Optional.empty();
        }
        BigDecimal fd = Money.percent(valueOf(AssetType.FIXED_DEPOSIT, asOf)
                .multiply(Money.HUNDRED).divide(total, Money.MATH));
        BigDecimal mf = Money.percent(valueOf(AssetType.MUTUAL_FUND, asOf)
                .multiply(Money.HUNDRED).divide(total, Money.MATH));
        return Optional.of(new Allocation(fd, mf, Money.HUNDRED.subtract(fd).subtract(mf)));
    }

    public Optional<Stock> findStock(String symbol) {
        return assets.stream()
                .filter(a -> a instanceof Stock s && s.getSymbol().equalsIgnoreCase(symbol))
                .map(Stock.class::cast)
                .findFirst();
    }

    public Optional<MutualFund> findFund(String schemeCode) {
        return assets.stream()
                .filter(a -> a instanceof MutualFund f && f.getSchemeCode().equalsIgnoreCase(schemeCode))
                .map(MutualFund.class::cast)
                .findFirst();
    }

    public List<Stock> getStocks() {
        return assets.stream().filter(Stock.class::isInstance).map(Stock.class::cast).toList();
    }

    public List<MutualFund> getFunds() {
        return assets.stream().filter(MutualFund.class::isInstance).map(MutualFund.class::cast).toList();
    }

    public Long getId() {
        return id;
    }

    public Investor getInvestor() {
        return investor;
    }

    public List<Asset> getAssets() {
        return Collections.unmodifiableList(assets);
    }
}
