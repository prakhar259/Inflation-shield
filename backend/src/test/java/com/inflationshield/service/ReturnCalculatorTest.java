package com.inflationshield.service;

import com.inflationshield.domain.Allocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReturnCalculatorTest {

    private final ReturnCalculator calculator = new ReturnCalculator(ReturnAssumptions.defaults());

    @ParameterizedTest(name = "nominal {0}% at 8% inflation -> real {1}%")
    @CsvSource({
            "10, 1.85",   // 1.10 / 1.08 - 1 = 0.018518
            "8, 0.00",
            "7, -0.93",   // 1.07 / 1.08 - 1 = -0.009259
            "13, 4.63"    // 1.13 / 1.08 - 1 = 0.046296
    })
    void realReturnUsesFisherFormula(String nominal, String expected) {
        assertThat(calculator.realReturnPercent(new BigDecimal(nominal))).isEqualByComparingTo(expected);
    }

    @Test
    void realReturnWithCustomInflation() {
        // 1.12 / 1.05 - 1 = 0.066667
        assertThat(calculator.realReturnPercent(new BigDecimal("12"), new BigDecimal("5")))
                .isEqualByComparingTo("6.67");
    }

    @ParameterizedTest(name = "{0}/{1}/{2} -> nominal {3}%, real {4}%")
    @CsvSource({
            "15, 30, 55, 11.20, 2.96",
            "25, 35, 40, 10.45, 2.27",
            "55, 30, 15, 8.80, 0.74",
            "60, 30, 10, 8.50, 0.46",
            "100, 0, 0, 7.00, -0.93"
    })
    void blendedReturnsOfMixes(int fd, int mf, int stock, String nominal, String real) {
        Allocation mix = Allocation.of(fd, mf, stock);
        assertThat(calculator.expectedNominalReturnPercent(mix)).isEqualByComparingTo(nominal);
        assertThat(calculator.expectedRealReturnPercent(mix)).isEqualByComparingTo(real);
    }

    @Test
    void allFdDoesNotBeatInflationButAgeMixesDo() {
        assertThat(calculator.beatsInflation(Allocation.of(100, 0, 0))).isFalse();
        assertThat(calculator.beatsInflation(Allocation.of(55, 30, 15))).isTrue();
    }

    @Test
    void futureValueCompoundsExactly() {
        assertThat(calculator.futureValue(new BigDecimal("10000"), new BigDecimal("10"), 1, 2))
                .isEqualByComparingTo("12100.00");
        assertThat(calculator.futureValue(new BigDecimal("100000"), new BigDecimal("8"), 2, 2))
                .isEqualByComparingTo("108160.00");
        // 1000 * 1.01^12 = 1126.825030...
        assertThat(calculator.futureValue(new BigDecimal("1000"), new BigDecimal("12"), 12, 12))
                .isEqualByComparingTo("1126.83");
    }

    @Test
    void inflationAdjustedDeflates() {
        assertThat(calculator.inflationAdjusted(new BigDecimal("108000"), 1)).isEqualByComparingTo("100000.00");
        assertThat(calculator.inflationAdjusted(new BigDecimal("500"), 0)).isEqualByComparingTo("500.00");
    }

    @Test
    void projectionOfLumpSum() {
        List<ReturnCalculator.ProjectionPoint> points =
                calculator.project(new BigDecimal("100000"), BigDecimal.ZERO, Allocation.of(100, 0, 0), 2);

        assertThat(points).hasSize(3);
        assertThat(points.get(0).nominalValue()).isEqualByComparingTo("100000.00");
        assertThat(points.get(0).realValue()).isEqualByComparingTo("100000.00");
        assertThat(points.get(1).nominalValue()).isEqualByComparingTo("107000.00");
        assertThat(points.get(1).realValue()).isEqualByComparingTo("99074.07");   // 107000 / 1.08
        assertThat(points.get(2).nominalValue()).isEqualByComparingTo("114490.00");
        assertThat(points.get(2).realValue()).isEqualByComparingTo("98156.72");   // 114490 / 1.1664
    }

    @Test
    void projectionWithMonthlyContributions() {
        List<ReturnCalculator.ProjectionPoint> points =
                calculator.project(BigDecimal.ZERO, new BigDecimal("1000"), Allocation.of(0, 0, 100), 2);

        assertThat(points.get(1).nominalValue()).isEqualByComparingTo("12000.00");
        assertThat(points.get(2).nominalValue()).isEqualByComparingTo("25560.00"); // 12000 * 1.13 + 12000
        assertThat(points.get(2).contributed()).isEqualByComparingTo("24000.00");
    }

    @Test
    void projectionRejectsBadInput() {
        Allocation mix = Allocation.of(25, 35, 40);
        assertThatThrownBy(() -> calculator.project(BigDecimal.TEN, BigDecimal.ZERO, mix, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> calculator.project(new BigDecimal("-1"), BigDecimal.ZERO, mix, 5))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
