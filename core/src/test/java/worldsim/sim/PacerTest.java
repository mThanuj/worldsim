package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PacerTest {

    private static final long SECOND = 1_000_000_000L;

    @Test
    void theFirstCallOnlyStartsTheClock() {
        Pacer pacer = new Pacer();
        assertThat(pacer.daysDue(Speed.X1, 5 * SECOND)).isZero();
    }

    @Test
    void oneDayPerSecondAtOneTimesSpeed() {
        Pacer pacer = new Pacer();
        pacer.daysDue(Speed.X1, 0);
        assertThat(pacer.daysDue(Speed.X1, SECOND)).isEqualTo(1);
        assertThat(pacer.daysDue(Speed.X1, 3 * SECOND)).isEqualTo(2);
    }

    @Test
    void fastSpeedsStepMoreDaysPerSecond() {
        Pacer two = new Pacer();
        two.daysDue(Speed.X2, 0);
        assertThat(two.daysDue(Speed.X2, SECOND)).isEqualTo(2);
        Pacer five = new Pacer();
        five.daysDue(Speed.X5, 0);
        assertThat(five.daysDue(Speed.X5, 2 * SECOND)).isEqualTo(10);
    }

    @Test
    void fractionsAreKeptSoSlowSpeedsAverageOut() {
        Pacer pacer = new Pacer();
        pacer.daysDue(Speed.X1, 0);
        int total = 0;
        for (int i = 1; i <= 10; i++) {
            total += pacer.daysDue(Speed.X1, i * SECOND / 4);
        }
        assertThat(total).isEqualTo(2); // 2.5 seconds elapsed: two whole days, half a day carried
    }

    @Test
    void aLongStallIsCappedInsteadOfReplayed() {
        Pacer pacer = new Pacer();
        pacer.daysDue(Speed.X1, 0);
        assertThat(pacer.daysDue(Speed.X1, 3600 * SECOND)).isEqualTo(Pacer.MAX_BATCH);
        assertThat(pacer.daysDue(Speed.X1, 3600 * SECOND)).isZero();
    }

    @Test
    void resetForgetsTheTimeAndTheFractions() {
        Pacer pacer = new Pacer();
        pacer.daysDue(Speed.X1, 0);
        pacer.daysDue(Speed.X1, SECOND / 2);
        pacer.reset();
        assertThat(pacer.daysDue(Speed.X1, 100 * SECOND)).isZero();
        assertThat(pacer.daysDue(Speed.X1, 100 * SECOND + SECOND / 2)).isZero();
    }

    @Test
    void maxSpeedIsNotPaced() {
        assertThatThrownBy(() -> new Pacer().daysDue(Speed.MAX, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(Speed.MAX.isMax()).isTrue();
        assertThat(Speed.X5.daysPerSecond()).isEqualTo(5);
    }
}
