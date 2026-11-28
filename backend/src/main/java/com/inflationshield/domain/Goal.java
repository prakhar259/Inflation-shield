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
import java.time.temporal.ChronoUnit;

/** A savings target (house, education, retirement) with a date. */
@Entity
@Table(name = "goal")
public class Goal {

    private static final BigDecimal TWELVE = new BigDecimal("12");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "investor_id")
    private Investor investor;

    @Column(nullable = false)
    private String name;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal targetAmount;

    @Column(nullable = false)
    private LocalDate targetDate;

    protected Goal() {
        // for JPA
    }

    public Goal(Investor investor, String name, BigDecimal targetAmount, LocalDate targetDate) {
        if (investor == null) {
            throw new IllegalArgumentException("Investor is required");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Goal name is required");
        }
        if (targetDate == null) {
            throw new IllegalArgumentException("Target date is required");
        }
        this.investor = investor;
        this.name = name;
        this.targetAmount = Money.money(Money.requirePositive(targetAmount, "Target amount"));
        this.targetDate = targetDate;
    }

    /**
     * Years left until the target date, from whole months, to 2 decimal places. Zero once the date
     * has passed.
     */
    public BigDecimal yearsRemaining(LocalDate asOf) {
        long months = ChronoUnit.MONTHS.between(asOf, targetDate);
        if (months <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return BigDecimal.valueOf(months).divide(TWELVE, 2, Money.ROUNDING);
    }

    public Long getId() {
        return id;
    }

    public Investor getInvestor() {
        return investor;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getTargetAmount() {
        return targetAmount;
    }

    public LocalDate getTargetDate() {
        return targetDate;
    }
}
