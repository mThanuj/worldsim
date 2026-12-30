package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CadenceTest {

    @Test
    void dailySystemsRunEveryDay() {
        for (long day = 0; day < 100; day++) {
            assertThat(Cadence.DAILY.isDue(day)).isTrue();
        }
    }

    @Test
    void weeklySystemsRunOnTheLastDayOfEachSevenDayWeek() {
        assertThat(Cadence.WEEKLY.days()).isEqualTo(7);
        for (long day = 0; day < 6; day++) {
            assertThat(Cadence.WEEKLY.isDue(day)).as("day %d", day).isFalse();
        }
        assertThat(Cadence.WEEKLY.isDue(6)).isTrue();
        assertThat(Cadence.WEEKLY.isDue(7)).isFalse();
        assertThat(Cadence.WEEKLY.isDue(13)).isTrue();
    }

    @Test
    void monthlySystemsRunOnTheLastDayOfEachThirtyDayMonth() {
        assertThat(Cadence.MONTHLY.days()).isEqualTo(30);
        assertThat(Cadence.MONTHLY.isDue(0)).isFalse();
        assertThat(Cadence.MONTHLY.isDue(28)).isFalse();
        assertThat(Cadence.MONTHLY.isDue(29)).isTrue();
        assertThat(Cadence.MONTHLY.isDue(30)).isFalse();
        assertThat(Cadence.MONTHLY.isDue(59)).isTrue();
    }

    @Test
    void aYearHasTwelveMonthlyRuns() {
        int runs = 0;
        for (long day = 0; day < SimClock.DAYS_PER_YEAR; day++) {
            if (Cadence.MONTHLY.isDue(day)) {
                runs++;
            }
        }
        assertThat(runs).isEqualTo(12);
    }
}
