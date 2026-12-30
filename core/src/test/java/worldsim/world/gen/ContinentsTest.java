package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ContinentsTest {

    @Test
    void defaultWorldsUsuallyHaveSeveralContinents() {
        int worldsWithSeveral = 0;
        for (long seed = 1; seed <= 10; seed++) {
            long continents = GenFixture.defaults(seed).landmassSizes().stream().filter(size -> size >= 300).count();
            if (continents >= 2) {
                worldsWithSeveral++;
            }
        }
        assertThat(worldsWithSeveral).isGreaterThanOrEqualTo(7);
    }

    @Test
    void reliefVariesAcrossTheMapAndDoesNotFollowTheContinentDomes() {
        GenFixture fixture = GenFixture.defaults(3);
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (float value : fixture.heightmap.relief()) {
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        assertThat(max - min).isGreaterThan(0.3f);
        assertThat(fixture.heightmap.relief()).isNotEqualTo(fixture.heightmap.elevation());
    }
}
