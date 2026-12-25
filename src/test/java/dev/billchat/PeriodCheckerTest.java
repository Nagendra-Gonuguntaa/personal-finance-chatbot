package dev.billchat;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PeriodCheckerTest {

    private static final BillDetails PHONE =
            new BillDetails("Pebble Mobile", null, LocalDate.of(2026, 12, 5), LocalDate.of(2027, 1, 2));
    private final PeriodChecker checker = new PeriodChecker();

    @ParameterizedTest
    @ValueSource(strings = {"December", "in december 2026", "January", "2027", "", "this month", "last winter"})
    void acceptsTheMonthOfEitherDateAndPeriodsItCannotJudge(String period) {
        assertThat(checker.fits(period, PHONE)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"June", "last March", "December 2025", "January 2026", "2024"})
    void rejectsAnotherMonthOrYear(String period) {
        assertThat(checker.fits(period, PHONE)).isFalse();
    }

    @Test
    void acceptsAMissingPeriodAndRejectsAMonthWhenTheBillHasNoDates() {
        BillDetails noDates = new BillDetails("Ironwood Gym", null, null, null);
        assertThat(checker.fits(null, noDates)).isTrue();
        assertThat(checker.fits("June", noDates)).isFalse();
    }
}
