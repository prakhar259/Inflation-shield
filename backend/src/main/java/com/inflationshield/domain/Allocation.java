package com.inflationshield.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Target or actual split of a portfolio across FD / MF / Stocks, as percents that sum to 100.
 * Immutable value object; embeddable so goals and rebalance requests can store it.
 */
@Embeddable
public class Allocation {

    @Column(name = "fd_percent", precision = 5, scale = 2)
    private BigDecimal fdPercent;

    @Column(name = "mf_percent", precision = 5, scale = 2)
    private BigDecimal mfPercent;

    @Column(name = "stock_percent", precision = 5, scale = 2)
    private BigDecimal stockPercent;

    protected Allocation() {
        // for JPA
    }

    public Allocation(BigDecimal fdPercent, BigDecimal mfPercent, BigDecimal stockPercent) {
        this.fdPercent = checkPart(fdPercent, "FD percent");
        this.mfPercent = checkPart(mfPercent, "MF percent");
        this.stockPercent = checkPart(stockPercent, "Stock percent");
        BigDecimal total = this.fdPercent.add(this.mfPercent).add(this.stockPercent);
        if (total.compareTo(Money.HUNDRED) != 0) {
            throw new IllegalArgumentException("Allocation must add up to 100%, got " + total + "%");
        }
    }

    /** Convenience factory for whole-number percents, e.g. {@code Allocation.of(15, 30, 55)}. */
    public static Allocation of(int fd, int mf, int stock) {
        return new Allocation(BigDecimal.valueOf(fd), BigDecimal.valueOf(mf), BigDecimal.valueOf(stock));
    }

    /**
     * Returns the more conservative of two allocations: the one with the higher FD percent.
     * On a tie the first argument wins.
     */
    public static Allocation saferOf(Allocation first, Allocation second) {
        Objects.requireNonNull(first, "first allocation");
        Objects.requireNonNull(second, "second allocation");
        return second.fdPercent.compareTo(first.fdPercent) > 0 ? second : first;
    }

    /**
     * Splits an amount by this allocation. FD and MF parts are rounded to currency scale and the
     * stock part takes the remainder, so the three parts always add up to exactly {@code amount}.
     */
    public AllocationSplit split(BigDecimal amount) {
        BigDecimal total = Money.money(Money.requireNonNegative(amount, "Amount"));
        BigDecimal fd = Money.percentOf(total, fdPercent);
        BigDecimal mf = Money.percentOf(total, mfPercent);
        BigDecimal stock = total.subtract(fd).subtract(mf);
        return new AllocationSplit(fd, mf, stock);
    }

    public BigDecimal percentFor(AssetType type) {
        return switch (type) {
            case FIXED_DEPOSIT -> fdPercent;
            case MUTUAL_FUND -> mfPercent;
            case STOCK -> stockPercent;
        };
    }

    public BigDecimal getFdPercent() {
        return fdPercent;
    }

    public BigDecimal getMfPercent() {
        return mfPercent;
    }

    public BigDecimal getStockPercent() {
        return stockPercent;
    }

    private static BigDecimal checkPart(BigDecimal value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " is required");
        }
        if (value.signum() < 0 || value.compareTo(Money.HUNDRED) > 0) {
            throw new IllegalArgumentException(name + " must be between 0 and 100");
        }
        return Money.percent(value);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Allocation other)) {
            return false;
        }
        return fdPercent.compareTo(other.fdPercent) == 0
                && mfPercent.compareTo(other.mfPercent) == 0
                && stockPercent.compareTo(other.stockPercent) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(fdPercent.stripTrailingZeros(), mfPercent.stripTrailingZeros(),
                stockPercent.stripTrailingZeros());
    }

    @Override
    public String toString() {
        return fdPercent.stripTrailingZeros().toPlainString() + "/"
                + mfPercent.stripTrailingZeros().toPlainString() + "/"
                + stockPercent.stripTrailingZeros().toPlainString();
    }
}
