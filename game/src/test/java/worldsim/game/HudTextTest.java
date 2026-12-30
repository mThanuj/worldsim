package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

class HudTextTest {

    private static Snapshot snapshot(long day, int... populations) {
        CampSnapshot[] camps = new CampSnapshot[populations.length];
        for (int i = 0; i < camps.length; i++) {
            camps[i] = new CampSnapshot(i, "Camp" + i, i, populations[i], 12, 0.7, 0.7, 100, 1, 0, 0);
        }
        return new Snapshot(day, List.of(camps));
    }

    @Test
    void theDateStartsWithACapitalLetter() {
        assertThat(HudText.date(snapshot(100, 50))).isEqualTo("Year 1, month 4, day 11");
    }

    @Test
    void populationIsTheTotalOfAllCampsWithThousandsSeparators() {
        assertThat(HudText.population(snapshot(0, 500, 700, 300))).isEqualTo("Population 1,500");
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertThat(HudText.population(snapshot(0, 1200))).isEqualTo("Population 1,200");
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void speedsAndStatusReadNaturally() {
        assertThat(HudText.speed(Speed.X1)).isEqualTo("1x");
        assertThat(HudText.speed(Speed.X5)).isEqualTo("5x");
        assertThat(HudText.speed(Speed.MAX)).isEqualTo("Max");
        assertThat(HudText.status(true, Speed.X2)).isEqualTo("Paused");
        assertThat(HudText.status(false, Speed.X2)).isEqualTo("Running 2x");
        assertThat(HudText.status(false, Speed.MAX)).isEqualTo("Running Max");
    }
}
