package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import worldsim.world.HexGrid;

class HexLayoutTest {

    private static final HexGrid GRID = new HexGrid(12, 9);
    private static final HexLayout LAYOUT = new HexLayout(GRID, 2.0);

    @Test
    void everyTileCentreMapsBackToItsTile() {
        for (int tile = 0; tile < GRID.size(); tile++) {
            assertThat(LAYOUT.tileAt(LAYOUT.centerX(tile), LAYOUT.centerY(tile))).as("tile %d", tile).isEqualTo(tile);
        }
    }

    @Test
    void pointsNearACentreStillMapToThatTile() {
        for (int tile = 0; tile < GRID.size(); tile++) {
            for (int k = 0; k < 6; k++) {
                double x = LAYOUT.centerX(tile) + 0.85 * LAYOUT.cornerOffsetX(k) * 0.8;
                double y = LAYOUT.centerY(tile) + 0.85 * LAYOUT.cornerOffsetY(k) * 0.8;
                assertThat(LAYOUT.tileAt(x, y)).as("tile %d corner %d", tile, k).isEqualTo(tile);
            }
        }
    }

    @Test
    void neighboursAreOneHexWidthApartAndRowsAreOneAndAHalfSizesApart() {
        int a = GRID.index(3, 4);
        int east = GRID.index(4, 4);
        assertThat(LAYOUT.centerX(east) - LAYOUT.centerX(a)).isCloseTo(LAYOUT.hexWidth(), within(1e-9));
        assertThat(LAYOUT.centerY(a) - LAYOUT.centerY(GRID.index(3, 5))).isCloseTo(1.5 * LAYOUT.size(), within(1e-9));
    }

    @Test
    void oddRowsAreShiftedHalfAHexToTheRight() {
        int even = GRID.index(3, 4);
        int odd = GRID.index(3, 5);
        assertThat(LAYOUT.centerX(odd) - LAYOUT.centerX(even)).isCloseTo(LAYOUT.hexWidth() / 2, within(1e-9));
    }

    @Test
    void rowZeroIsAtTheTop() {
        assertThat(LAYOUT.centerY(GRID.index(0, 0))).isGreaterThan(LAYOUT.centerY(GRID.index(0, 8)));
        assertThat(LAYOUT.centerY(GRID.index(0, 0))).isCloseTo(LAYOUT.worldHeight() - LAYOUT.size(), within(1e-9));
        assertThat(LAYOUT.centerY(GRID.index(0, 8))).isCloseTo(LAYOUT.size(), within(1e-9));
    }

    @Test
    void pointsOutsideTheMapGiveMinusOne() {
        assertThat(LAYOUT.tileAt(-5, 5)).isEqualTo(-1);
        assertThat(LAYOUT.tileAt(5, -5)).isEqualTo(-1);
        assertThat(LAYOUT.tileAt(LAYOUT.worldWidth() + 5, 5)).isEqualTo(-1);
        assertThat(LAYOUT.tileAt(5, LAYOUT.worldHeight() + 5)).isEqualTo(-1);
    }

    @Test
    void theWorldIsLargeEnoughToHoldEveryHex() {
        for (int tile = 0; tile < GRID.size(); tile++) {
            for (int k = 0; k < 6; k++) {
                assertThat(LAYOUT.centerX(tile) + LAYOUT.cornerOffsetX(k)).isBetween(-1e-9, LAYOUT.worldWidth() + 1e-9);
                assertThat(LAYOUT.centerY(tile) + LAYOUT.cornerOffsetY(k)).isBetween(-1e-9, LAYOUT.worldHeight() + 1e-9);
            }
        }
    }

    @Test
    void aNonPositiveSizeIsRejected() {
        assertThatThrownBy(() -> new HexLayout(GRID, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
