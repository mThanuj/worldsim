package worldsim.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class HexCoordTest {

    @Test
    void distanceToSelfIsZero() {
        assertThat(new HexCoord(5, 7).distanceTo(new HexCoord(5, 7))).isZero();
    }

    @Test
    void knownDistances() {
        HexCoord origin = new HexCoord(0, 0);
        assertThat(origin.distanceTo(new HexCoord(3, 0))).isEqualTo(3);
        assertThat(origin.distanceTo(new HexCoord(0, 2))).isEqualTo(2);
        assertThat(origin.distanceTo(new HexCoord(1, 1))).isEqualTo(2);
        assertThat(new HexCoord(2, 3).distanceTo(new HexCoord(6, 3))).isEqualTo(4);
    }

    @Test
    void sixDistinctNeighboursEachOneStepAwayOnEvenAndOddRows() {
        for (HexCoord start : List.of(new HexCoord(4, 4), new HexCoord(4, 5))) {
            List<HexCoord> neighbors = start.neighbors();
            assertThat(neighbors).hasSize(6).doesNotHaveDuplicates();
            for (HexCoord neighbor : neighbors) {
                assertThat(start.distanceTo(neighbor)).isEqualTo(1);
            }
        }
    }

    @Test
    void neighbourRelationAndDistanceAreSymmetric() {
        for (int col = 0; col < 6; col++) {
            for (int row = 0; row < 6; row++) {
                HexCoord a = new HexCoord(col, row);
                for (HexCoord b : a.neighbors()) {
                    assertThat(b.neighbors()).contains(a);
                    assertThat(b.distanceTo(a)).isEqualTo(a.distanceTo(b));
                }
            }
        }
    }
}
