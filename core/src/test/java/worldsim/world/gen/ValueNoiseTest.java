package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ValueNoiseTest {

    @Test
    void samplesStayWithinZeroAndOne() {
        ValueNoise noise = new ValueNoise(7);
        for (int i = 0; i < 2000; i++) {
            double x = i * 0.137 - 50;
            double y = i * 0.291 - 80;
            assertThat(noise.sample(x, y)).isBetween(0.0, 1.0);
            assertThat(noise.fractal(x, y, 5, 0.5)).isBetween(0.0, 1.0);
        }
    }

    @Test
    void sameSeedGivesSameValuesAndDifferentSeedDiffers() {
        assertThat(new ValueNoise(7).sample(3.3, 4.4)).isEqualTo(new ValueNoise(7).sample(3.3, 4.4));
        assertThat(new ValueNoise(7).sample(3.3, 4.4)).isNotEqualTo(new ValueNoise(8).sample(3.3, 4.4));
    }

    @Test
    void noiseIsSmooth() {
        ValueNoise noise = new ValueNoise(11);
        for (int i = 0; i < 500; i++) {
            double x = i * 0.31;
            double y = i * 0.17;
            assertThat(Math.abs(noise.sample(x + 0.001, y) - noise.sample(x, y))).isLessThan(0.01);
            assertThat(Math.abs(noise.sample(x, y + 0.001) - noise.sample(x, y))).isLessThan(0.01);
        }
    }

    @Test
    void valuesActuallyVary() {
        ValueNoise noise = new ValueNoise(3);
        double min = 1;
        double max = 0;
        for (int i = 0; i < 1000; i++) {
            double v = noise.fractal(i * 0.5, i * 0.25, 4, 0.5);
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        assertThat(max - min).isGreaterThan(0.2);
    }
}
