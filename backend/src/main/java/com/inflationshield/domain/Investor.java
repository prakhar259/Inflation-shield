package com.inflationshield.domain;

import com.inflationshield.account.UserAccount;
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
import java.time.Period;

/** The person whose money is being invested. Owned by one INVESTOR account. */
@Entity
@Table(name = "investor")
public class Investor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false)
    private LocalDate dateOfBirth;

    @Column(precision = 19, scale = 2)
    private BigDecimal monthlyContribution = Money.ZERO;

    /** The ADVISOR account looking after this investor. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "advisor_id")
    private UserAccount advisor;

    private LocalDate lastRebalancedOn;

    protected Investor() {
        // for JPA
    }

    public Investor(String fullName, LocalDate dateOfBirth) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Investor name is required");
        }
        if (dateOfBirth == null) {
            throw new IllegalArgumentException("Date of birth is required");
        }
        if (dateOfBirth.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Date of birth cannot be in the future");
        }
        this.fullName = fullName;
        this.dateOfBirth = dateOfBirth;
    }

    /** Age in completed years on the given date. */
    public int ageOn(LocalDate date) {
        if (date.isBefore(dateOfBirth)) {
            throw new IllegalArgumentException("Date is before the investor's date of birth");
        }
        return Period.between(dateOfBirth, date).getYears();
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public BigDecimal getMonthlyContribution() {
        return monthlyContribution == null ? Money.ZERO : monthlyContribution;
    }

    public void setMonthlyContribution(BigDecimal monthlyContribution) {
        this.monthlyContribution = Money.money(Money.requireNonNegative(monthlyContribution, "Monthly contribution"));
    }

    public UserAccount getAdvisor() {
        return advisor;
    }

    public void setAdvisor(UserAccount advisor) {
        if (advisor != null && advisor.getRole() != com.inflationshield.account.Role.ADVISOR) {
            throw new IllegalArgumentException("Assigned advisor must have the ADVISOR role");
        }
        this.advisor = advisor;
    }

    public LocalDate getLastRebalancedOn() {
        return lastRebalancedOn;
    }

    public void setLastRebalancedOn(LocalDate lastRebalancedOn) {
        this.lastRebalancedOn = lastRebalancedOn;
    }
}
