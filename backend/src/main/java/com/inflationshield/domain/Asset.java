package com.inflationshield.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A holding in a portfolio. Each subclass knows how to value itself. */
@Entity
@Table(name = "asset")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "asset_kind")
public abstract class Asset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "portfolio_id")
    private Portfolio portfolio;

    protected Asset() {
        // for JPA
    }

    protected Asset(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Asset name is required");
        }
        this.name = name;
    }

    /** Market or accrued value of this holding on the given date, at currency scale. */
    public abstract BigDecimal currentValue(LocalDate asOf);

    public abstract AssetType getType();

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Portfolio getPortfolio() {
        return portfolio;
    }

    void setPortfolio(Portfolio portfolio) {
        this.portfolio = portfolio;
    }
}
