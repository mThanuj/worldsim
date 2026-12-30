package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ClimateGeneratorTest {

    @Test
    void polesAreColderThanTheEquator() {
        GenFixture fixture = GenFixture.defaults(3);
        int height = fixture.grid.height();
        double pole = 0;
        double equator = 0;
        int poleCount = 0;
        int equatorCount = 0;
        for (int i = 0; i < fixture.grid.size(); i++) {
            int row = fixture.grid.row(i);
            if (row < height / 10 || row >= height - height / 10) {
                pole += fixture.climate.temperature()[i];
                poleCount++;
            } else if (Math.abs(row - height / 2) < height / 10) {
                equator += fixture.climate.temperature()[i];
                equatorCount++;
            }
        }
        assertThat(equator / equatorCount).isGreaterThan(pole / poleCount + 0.3);
    }

    @Test
    void moistureStaysWithinZeroAndOne() {
        Climate climate = GenFixture.defaults(3).climate;
        for (float moisture : climate.moisture()) {
            assertThat(moisture).isBetween(0.0f, 1.0f);
        }
    }

    @Test
    void sameConfigGivesSameClimate() {
        assertThat(GenFixture.defaults(3).climate.temperature())
                .isEqualTo(GenFixture.defaults(3).climate.temperature());
    }
}
