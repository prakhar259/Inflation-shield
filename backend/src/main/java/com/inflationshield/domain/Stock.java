package com.inflationshield.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Stock holding valued as quantity x price. Quantity is a whole number of shares. */
@Entity
@DiscriminatorValue("STOCK")
public class Stock extends Asset {

    private String symbol;

    private long quantity;

    @Column(precision = 19, scale = 2)
    private BigDecimal price;

    protected Stock() {
        // for JPA
    }

    public Stock(String name, String symbol, long quantity, BigDecimal price) {
        super(name);
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("Symbol is required");
        }
        if (quantity < 0) {
            throw new IllegalArgumentException("Quantity cannot be negative");
        }
        this.symbol = symbol.toUpperCase();
        this.quantity = quantity;
        this.price = Money.money(Money.requirePositive(price, "Price"));
    }

    @Override
    public BigDecimal currentValue(LocalDate asOf) {
        return Money.money(price.multiply(BigDecimal.valueOf(quantity), Money.MATH));
    }

    /** Buys shares at the current price and returns the cost. */
    public BigDecimal buy(long shares) {
        if (shares <= 0) {
            throw new IllegalArgumentException("Shares to buy must be greater than zero");
        }
        quantity += shares;
        return Money.money(price.multiply(BigDecimal.valueOf(shares)));
    }

    /**
     * Sells shares at the current price.
     *
     * @return sale proceeds at currency scale
     * @throws IllegalArgumentException if more shares are requested than are held
     */
    public BigDecimal sell(long shares) {
        if (shares <= 0) {
            throw new IllegalArgumentException("Shares to sell must be greater than zero");
        }
        if (shares > quantity) {
            throw new IllegalArgumentException("Cannot sell " + shares + " shares of " + symbol
                    + "; only " + quantity + " held");
        }
        quantity -= shares;
        return Money.money(price.multiply(BigDecimal.valueOf(shares)));
    }

    public void updatePrice(BigDecimal newPrice) {
        this.price = Money.money(Money.requirePositive(newPrice, "Price"));
    }

    @Override
    public AssetType getType() {
        return AssetType.STOCK;
    }

    public String getSymbol() {
        return symbol;
    }

    public long getQuantity() {
        return quantity;
    }

    public BigDecimal getPrice() {
        return price;
    }
}
