package org.ias.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GmfCalculatorTest {

    @ParameterizedTest
    @CsvSource({
            "150000, 600",
            "45000, 180",
            "1000, 4",
            "1500, 6",
            "1250, 5",
            "1001, 4",
            "1124, 4",
            "1125, 5",
            "3000000, 12000"
    })
    void calculatesFourPerThousandRoundedHalfUp(long amount, long expected) {
        assertThat(GmfCalculator.calculate(amount)).isEqualTo(expected);
    }
}