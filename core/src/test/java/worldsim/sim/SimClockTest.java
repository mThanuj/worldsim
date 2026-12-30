package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SimClockTest {

    @Test
    void startsAtDayZeroAndAdvancesOneDayAtATime() {
        SimClock clock = new SimClock();
        assertThat(clock.day()).isZero();
        clock.advance();
        clock.advance();
        assertThat(clock.day()).isEqualTo(2);
    }

    @Test
    void calendarHasTwelveThirtyDayMonths() {
        assertThat(SimClock.DAYS_PER_YEAR).isEqualTo(360);
        assertThat(SimClock.year(359)).isZero();
        assertThat(SimClock.monthOfYear(359)).isEqualTo(11);
        assertThat(SimClock.dayOfMonth(359)).isEqualTo(29);
        assertThat(SimClock.year(360)).isEqualTo(1);
        assertThat(SimClock.monthOfYear(360)).isZero();
        assertThat(SimClock.dayOfMonth(360)).isZero();
        assertThat(SimClock.monthOfYear(400)).isEqualTo(1);
        assertThat(SimClock.dayOfMonth(400)).isEqualTo(10);
    }

    @Test
    void yearEndIsTheLastDayOfEachYear() {
        assertThat(SimClock.isYearEnd(0)).isFalse();
        assertThat(SimClock.isYearEnd(358)).isFalse();
        assertThat(SimClock.isYearEnd(359)).isTrue();
        assertThat(SimClock.isYearEnd(360)).isFalse();
        assertThat(SimClock.isYearEnd(719)).isTrue();
    }

    @Test
    void ageCountsWholeYearsAndWorksForPeopleBornBeforeTheGameStarted() {
        assertThat(SimClock.ageYears(0, 0)).isZero();
        assertThat(SimClock.ageYears(0, 359)).isZero();
        assertThat(SimClock.ageYears(0, 360)).isEqualTo(1);
        assertThat(SimClock.ageYears(-3 * 360 - 10, 0)).isEqualTo(3);
        assertThat(SimClock.ageYears(-3 * 360 - 10, 350)).isEqualTo(4);
    }

    @Test
    void describesTheDateWithOneBasedNumbers() {
        SimClock clock = new SimClock();
        assertThat(clock.describe()).isEqualTo("year 1, month 1, day 1");
        for (int i = 0; i < 400; i++) {
            clock.advance();
        }
        assertThat(clock.describe()).isEqualTo("year 2, month 2, day 11");
    }
}
