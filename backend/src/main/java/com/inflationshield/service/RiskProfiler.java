package com.inflationshield.service;

import com.inflationshield.domain.Allocation;
import com.inflationshield.domain.Goal;
import com.inflationshield.domain.Investor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Turns an investor's age and goal horizon into a target FD / MF / Stock mix. */
@Service
public class RiskProfiler {

    private static final BigDecimal TEN = BigDecimal.TEN;
    private static final BigDecimal FIVE = new BigDecimal("5");
    private static final BigDecimal THREE = new BigDecimal("3");

    /** Age mix, goal mix and final mix side by side, for the goal allocation endpoint. */
    public record Recommendation(Allocation ageMix, Allocation goalMix, Allocation finalMix) {
    }

    /**
     * Mix by age band: under 35 = 15/30/55; 35-49 = 25/35/40; 50-64 = 40/35/25; 65+ = 55/30/15.
     *
     * @throws IllegalArgumentException if age is negative
     */
    public Allocation ageMix(int age) {
        if (age < 0) {
            throw new IllegalArgumentException("Age cannot be negative");
        }
        if (age < 35) {
            return Allocation.of(15, 30, 55);
        }
        if (age < 50) {
            return Allocation.of(25, 35, 40);
        }
        if (age < 65) {
            return Allocation.of(40, 35, 25);
        }
        return Allocation.of(55, 30, 15);
    }

    /**
     * Mix by years left to the goal: 10+ = 10/30/60; 5 to under 10 = 20/40/40;
     * 3 to under 5 = 35/40/25; under 3 = 60/30/10.
     *
     * @throws IllegalArgumentException if years is null or negative
     */
    public Allocation goalMix(BigDecimal yearsRemaining) {
        if (yearsRemaining == null || yearsRemaining.signum() < 0) {
            throw new IllegalArgumentException("Years remaining must be zero or more");
        }
        if (yearsRemaining.compareTo(TEN) >= 0) {
            return Allocation.of(10, 30, 60);
        }
        if (yearsRemaining.compareTo(FIVE) >= 0) {
            return Allocation.of(20, 40, 40);
        }
        if (yearsRemaining.compareTo(THREE) >= 0) {
            return Allocation.of(35, 40, 25);
        }
        return Allocation.of(60, 30, 10);
    }

    /** Final mix: whichever of the age mix and goal mix holds more in FDs. */
    public Allocation finalMix(int age, BigDecimal yearsRemaining) {
        return Allocation.saferOf(ageMix(age), goalMix(yearsRemaining));
    }

    /** All three mixes for an investor's goal on the given date. */
    public Recommendation recommend(Investor investor, Goal goal, LocalDate asOf) {
        Allocation age = ageMix(investor.ageOn(asOf));
        Allocation horizon = goalMix(goal.yearsRemaining(asOf));
        return new Recommendation(age, horizon, Allocation.saferOf(age, horizon));
    }
}
