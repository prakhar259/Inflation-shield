package com.inflationshield.domain;

import jakarta.persistence.CascadeType;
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

    /** Sum of all holdings' values on the given date. */
    public BigDecimal totalValue(LocalDate asOf) {
        return assets.stream()
                .map(a -> a.currentValue(asOf))
                .reduce(Money.ZERO, BigDecimal::add);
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
     * percent takes the remainder so the result always adds up to 100. Empty if the portfolio has
     * no value yet.
     */
    public Optional<Allocation> currentAllocation(LocalDate asOf) {
        BigDecimal total = totalValue(asOf);
        if (total.signum() == 0) {
            return Optional.empty();
        }
        BigDecimal fd = Money.percent(valueOf(AssetType.FIXED_DEPOSIT, asOf)
                .multiply(Money.HUNDRED).divide(total, Money.MATH));
        BigDecimal mf = Money.percent(valueOf(AssetType.MUTUAL_FUND, asOf)
                .multiply(Money.HUNDRED).divide(total, Money.MATH));
        return Optional.of(new Allocation(fd, mf, Money.HUNDRED.subtract(fd).subtract(mf)));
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
