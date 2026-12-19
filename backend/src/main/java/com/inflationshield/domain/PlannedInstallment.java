package com.inflationshield.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One month of a lump-sum plan, turned into work requests when it falls due. */
@Entity
@Table(name = "planned_installment")
public class PlannedInstallment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "portfolio_id")
    private Portfolio portfolio;

    @Column(nullable = false)
    private LocalDate dueDate;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal fdAmount;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal mfAmount;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal stockAmount;

    private boolean executed;

    protected PlannedInstallment() {
        // for JPA
    }

    public PlannedInstallment(Portfolio portfolio, LocalDate dueDate, AllocationSplit amounts) {
        this.portfolio = portfolio;
        this.dueDate = dueDate;
        this.fdAmount = amounts.fixedDeposit();
        this.mfAmount = amounts.mutualFund();
        this.stockAmount = amounts.stock();
    }

    public AllocationSplit amounts() {
        return new AllocationSplit(fdAmount, mfAmount, stockAmount);
    }

    public void markExecuted() {
        if (executed) {
            throw new IllegalStateException("Installment already executed");
        }
        executed = true;
    }

    public Long getId() {
        return id;
    }

    public Portfolio getPortfolio() {
        return portfolio;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public boolean isExecuted() {
        return executed;
    }
}
