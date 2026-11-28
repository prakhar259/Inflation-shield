package com.inflationshield.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AllocationTest {

    @Test
    void rejectsMixThatDoesNotAddUpTo100() {
        assertThatThrownBy(() -> Allocation.of(50, 30, 30))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("100%");
    }

    @Test
    void rejectsNegativePart() {
        assertThatThrownBy(() -> Allocation.of(-10, 50, 60))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void saferOfPicksHigherFdPercent() {
        Allocation growth = Allocation.of(15, 30, 55);
        Allocation safe = Allocation.of(60, 30, 10);
        assertThat(Allocation.saferOf(growth, safe)).isEqualTo(safe);
        assertThat(Allocation.saferOf(safe, growth)).isEqualTo(safe);
    }

    @Test
    void saferOfKeepsFirstOnTie() {
        Allocation first = Allocation.of(40, 35, 25);
        Allocation second = Allocation.of(40, 30, 30);
        assertThat(Allocation.saferOf(first, second)).isSameAs(first);
    }

    @Test
    void splitAddsUpExactly() {
        AllocationSplit split = Allocation.of(15, 30, 55).split(new BigDecimal("1000.01"));
        assertThat(split.fixedDeposit()).isEqualByComparingTo("150.00");
        assertThat(split.mutualFund()).isEqualByComparingTo("300.00");
        assertThat(split.stock()).isEqualByComparingTo("550.01");
        assertThat(split.total()).isEqualByComparingTo("1000.01");
    }

    @Test
    void splitWithFractionalPercentsStillAddsUp() {
        Allocation mix = new Allocation(new BigDecimal("33.33"), new BigDecimal("33.33"), new BigDecimal("33.34"));
        AllocationSplit split = mix.split(new BigDecimal("99.99"));
        assertThat(split.total()).isEqualByComparingTo("99.99");
        assertThat(split.fixedDeposit().scale()).isEqualTo(2);
    }

    @Test
    void equalityIgnoresScale() {
        assertThat(Allocation.of(25, 35, 40))
                .isEqualTo(new Allocation(new BigDecimal("25.00"), new BigDecimal("35.0"), new BigDecimal("40")))
                .hasSameHashCodeAs(new Allocation(new BigDecimal("25.00"), new BigDecimal("35.0"), new BigDecimal("40")));
    }
}
