package worldsim.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class HexGridTest {

    private final HexGrid grid = new HexGrid(7, 5);

    @Test
    void sizeAndIndexRoundTrip() {
        assertThat(grid.size()).isEqualTo(35);
        for (int i = 0; i < grid.size(); i++) {
            assertThat(grid.index(grid.coord(i))).isEqualTo(i);
            assertThat(grid.index(grid.col(i), grid.row(i))).isEqualTo(i);
        }
    }

    @Test
    void neighbourCountsDependOnPosition() {
        assertThat(grid.neighbors(grid.index(0, 0))).hasSize(2); // corner on an even row
        assertThat(grid.neighbors(grid.index(0, 1))).hasSize(5); // left edge on an odd row
        assertThat(grid.neighbors(grid.index(3, 2))).hasSize(6); // interior
    }

    @Test
    void neighboursAreInBoundsSymmetricAndOneStepAway() {
        for (int i = 0; i < grid.size(); i++) {
            for (int n : grid.neighbors(i)) {
                assertThat(n).isBetween(0, grid.size() - 1);
                assertThat(grid.distance(i, n)).isEqualTo(1);
                assertThat(grid.neighbors(n)).contains(i);
            }
        }
    }

    @Test
    void outOfBoundsAccessIsRejected() {
        assertThat(grid.inBounds(6, 4)).isTrue();
        assertThat(grid.inBounds(7, 0)).isFalse();
        assertThatThrownBy(() -> grid.index(-1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HexGrid(0, 3)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void oddRowsAreShiftedHalfATileRight() {
        assertThat(grid.centerX(grid.index(2, 0))).isEqualTo(2.0);
        assertThat(grid.centerX(grid.index(2, 1))).isEqualTo(2.5);
        assertThat(grid.centerY(grid.index(0, 2))).isEqualTo(2 * Math.sqrt(3.0) / 2.0);
    }
}
