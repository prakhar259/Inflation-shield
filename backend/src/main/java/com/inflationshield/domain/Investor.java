package com.inflationshield.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.Period;

/** The person whose money is being invested. Linked to a UserAccount in build step 2. */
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
}
