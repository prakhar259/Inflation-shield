package com.inflationshield.service;

import com.inflationshield.domain.Allocation;
import com.inflationshield.domain.Goal;
import com.inflationshield.domain.Investor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RiskProfilerTest {

    private final RiskProfiler profiler = new RiskProfiler();

    @ParameterizedTest(name = "age {0} -> {1}/{2}/{3}")
    @CsvSource({
            "0, 15, 30, 55",
            "34, 15, 30, 55",
            "35, 25, 35, 40",
            "49, 25, 35, 40",
            "50, 40, 35, 25",
            "64, 40, 35, 25",
            "65, 55, 30, 15",
            "90, 55, 30, 15"
    })
    void ageMixBands(int age, int fd, int mf, int stock) {
        assertThat(profiler.ageMix(age)).isEqualTo(Allocation.of(fd, mf, stock));
    }

    @ParameterizedTest(name = "{0} years -> {1}/{2}/{3}")
    @CsvSource({
            "25, 10, 30, 60",
            "10, 10, 30, 60",
            "9.99, 20, 40, 40",
            "5, 20, 40, 40",
            "4.99, 35, 40, 25",
            "3, 35, 40, 25",
            "2.99, 60, 30, 10",
            "0, 60, 30, 10"
    })
    void goalMixBands(String years, int fd, int mf, int stock) {
        assertThat(profiler.goalMix(new BigDecimal(years))).isEqualTo(Allocation.of(fd, mf, stock));
    }

    @Test
    void rejectsNegativeInputs() {
        assertThatThrownBy(() -> profiler.ageMix(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> profiler.goalMix(new BigDecimal("-0.5"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void youngInvestorWithNearGoalGetsGoalMix() {
        assertThat(profiler.finalMix(28, new BigDecimal("2"))).isEqualTo(Allocation.of(60, 30, 10));
    }

    @Test
    void olderInvestorWithFarGoalGetsAgeMix() {
        assertThat(profiler.finalMix(70, new BigDecimal("20"))).isEqualTo(Allocation.of(55, 30, 15));
    }

    @Test
    void recommendReturnsAllThreeMixes() {
        LocalDate today = LocalDate.of(2026, 6, 1);
        Investor investor = new Investor("Test Investor", LocalDate.of(1980, 1, 1)); // 46
        Goal education = new Goal(investor, "Education", new BigDecimal("2000000"), LocalDate.of(2032, 6, 1)); // 6 yrs

        RiskProfiler.Recommendation rec = profiler.recommend(investor, education, today);

        assertThat(rec.ageMix()).isEqualTo(Allocation.of(25, 35, 40));
        assertThat(rec.goalMix()).isEqualTo(Allocation.of(20, 40, 40));
        assertThat(rec.finalMix()).isEqualTo(Allocation.of(25, 35, 40));
    }
}
