package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import worldsim.world.HexGrid;
import worldsim.world.Province;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class ProvinceBordersTest {

    private static final World WORLD = WorldGenerator.generate(new WorldGenConfig(7, 60, 40, 0.40, 10, 2, 3));
    private static final HexLayout LAYOUT = new HexLayout(WORLD.grid(), 1.0);

    private static Set<String> keys(float[] segments) {
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < segments.length; i += 4) {
            String a = String.format("%.3f,%.3f", segments[i], segments[i + 1]);
            String b = String.format("%.3f,%.3f", segments[i + 2], segments[i + 3]);
            keys.add(a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a);
        }
        return keys;
    }

    @Test
    void everySegmentIsOneSideLongAndEveryEdgeAppearsOnce() {
        float[] borders = ProvinceBorders.between(WORLD, LAYOUT);
        assertThat(borders.length % 4).isZero();
        assertThat(borders.length).isGreaterThan(0);
        for (int i = 0; i < borders.length; i += 4) {
            double length = Math.hypot(borders[i + 2] - borders[i], borders[i + 3] - borders[i + 1]);
            assertThat(length).isCloseTo(LAYOUT.size(), within(1e-4));
        }
        assertThat(keys(borders)).hasSize(borders.length / 4);
    }

    @Test
    void bordersExistOnlyBetweenTwoOwnedProvincesThatDiffer() {
        HexGrid grid = WORLD.grid();
        long expected = 0;
        for (int tile = 0; tile < grid.size(); tile++) {
            int a = WORLD.tile(tile).provinceId();
            for (int neighbor : grid.neighbors(tile)) {
                int b = WORLD.tile(neighbor).provinceId();
                if (tile < neighbor && a >= 0 && b >= 0 && a != b) {
                    expected++;
                }
            }
        }
        assertThat(ProvinceBorders.between(WORLD, LAYOUT).length / 4).isEqualTo((int) expected);
    }

    @Test
    void aSharedEdgeRunsBetweenTheCornersOfBothTiles() {
        HexGrid grid = WORLD.grid();
        for (int tile = 0; tile < grid.size(); tile++) {
            for (int neighbor : grid.neighbors(tile)) {
                int a = WORLD.tile(tile).provinceId();
                int b = WORLD.tile(neighbor).provinceId();
                if (tile < neighbor && a >= 0 && b >= 0 && a != b) {
                    float[] borders = ProvinceBorders.between(WORLD, LAYOUT);
                    double midX = (LAYOUT.centerX(tile) + LAYOUT.centerX(neighbor)) / 2;
                    double midY = (LAYOUT.centerY(tile) + LAYOUT.centerY(neighbor)) / 2;
                    boolean found = false;
                    for (int i = 0; i < borders.length; i += 4) {
                        double sx = (borders[i] + borders[i + 2]) / 2;
                        double sy = (borders[i + 1] + borders[i + 3]) / 2;
                        found |= Math.abs(sx - midX) < 1e-3 && Math.abs(sy - midY) < 1e-3;
                    }
                    assertThat(found).as("edge between %d and %d", tile, neighbor).isTrue();
                    return;
                }
            }
        }
    }

    @Test
    void aProvinceOutlineSurroundsExactlyItsTiles() {
        Province province = WORLD.province(WORLD.settlements().get(0).provinceId());
        float[] outline = ProvinceBorders.outline(WORLD, LAYOUT, province.id());
        assertThat(outline.length % 4).isZero();
        int perimeter = 0;
        HexGrid grid = WORLD.grid();
        Set<Integer> tiles = new HashSet<>(province.tiles());
        for (int tile : province.tiles()) {
            var around = grid.coord(tile).neighbors();
            for (var other : around) {
                if (!grid.inBounds(other.col(), other.row()) || !tiles.contains(grid.index(other))) {
                    perimeter++;
                }
            }
        }
        assertThat(outline.length / 4).isEqualTo(perimeter);
    }
}
