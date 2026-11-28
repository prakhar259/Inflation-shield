package com.inflationshield.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Immutable history entry for any money movement in a portfolio. */
@Entity
@Table(name = "portfolio_transaction") // "transaction" is reserved in some databases
public class Transaction {

    public enum Type { CONTRIBUTION, BUY, SELL, FD_OPEN, FD_MATURE, REBALANCE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "portfolio_id")
    private Portfolio portfolio;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type;

    @Enumerated(EnumType.STRING)
    private AssetType assetType;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal amount;

    private String description;

    @Column(nullable = false)
    private LocalDateTime occurredAt;

    protected Transaction() {
        // for JPA
    }

    public Transaction(Portfolio portfolio, Type type, AssetType assetType, BigDecimal amount,
                       String description, LocalDateTime occurredAt) {
        if (portfolio == null || type == null || occurredAt == null) {
            throw new IllegalArgumentException("Portfolio, type and time are required");
        }
        this.portfolio = portfolio;
        this.type = type;
        this.assetType = assetType;
        this.amount = Money.money(Money.requireNonNegative(amount, "Amount"));
        this.description = description;
        this.occurredAt = occurredAt;
    }

    public Long getId() {
        return id;
    }

    public Portfolio getPortfolio() {
        return portfolio;
    }

    public Type getType() {
        return type;
    }

    public AssetType getAssetType() {
        return assetType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getDescription() {
        return description;
    }

    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }
}
