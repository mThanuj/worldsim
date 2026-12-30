package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class RngStreamsTest {

    private static long[] draw(SplittableRandom random) {
        return new long[] {random.nextLong(), random.nextLong(), random.nextLong()};
    }

    @Test
    void sameSeedAndNameGiveTheSameSequence() {
        assertThat(draw(RngStreams.stream(42, "terrain"))).containsExactly(draw(RngStreams.stream(42, "terrain")));
    }

    @Test
    void differentNamesGiveDifferentSequences() {
        assertThat(draw(RngStreams.stream(42, "terrain"))).isNotEqualTo(draw(RngStreams.stream(42, "resources")));
    }

    @Test
    void differentSeedsGiveDifferentSequences() {
        assertThat(draw(RngStreams.stream(1, "terrain"))).isNotEqualTo(draw(RngStreams.stream(2, "terrain")));
    }
}
