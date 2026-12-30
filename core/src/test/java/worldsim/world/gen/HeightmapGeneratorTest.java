package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import worldsim.world.HexGrid;

class HeightmapGeneratorTest {

    private static Heightmap generate(WorldGenConfig config) {
        return HeightmapGenerator.generate(config, new HexGrid(config.width(), config.height()));
    }

    @Test
    void landShareMatchesTheConfiguredRatio() {
        WorldGenConfig config = new WorldGenConfig(5, 100, 60, 0.40, 30, 4, 5);
        Heightmap heightmap = generate(config);
        int land = 0;
        for (int i = 0; i < heightmap.elevation().length; i++) {
            if (heightmap.isLand(i)) {
                land++;
            }
        }
        assertThat(land / (double) heightmap.elevation().length).isCloseTo(0.40, within(0.01));
    }

    @Test
    void theMapBorderIsAlwaysOcean() {
        for (long seed = 1; seed <= 5; seed++) {
            WorldGenConfig config = new WorldGenConfig(seed, 80, 50, 0.40, 30, 4, 5);
            HexGrid grid = new HexGrid(config.width(), config.height());
            Heightmap heightmap = HeightmapGenerator.generate(config, grid);
            for (int i = 0; i < grid.size(); i++) {
                boolean border = grid.col(i) == 0
                        || grid.row(i) == 0
                        || grid.col(i) == grid.width() - 1
                        || grid.row(i) == grid.height() - 1;
                if (border) {
                    assertThat(heightmap.isLand(i)).as("seed %d tile %d", seed, i).isFalse();
                }
            }
        }
    }

    @Test
    void continentCountGrowsWithMapSizeWithinLimits() {
        assertThat(HeightmapGenerator.continentCount(new WorldGenConfig(1, 20, 20, 0.4, 5, 2, 0))).isEqualTo(2);
        assertThat(HeightmapGenerator.continentCount(WorldGenConfig.defaults(1))).isEqualTo(3);
        assertThat(HeightmapGenerator.continentCount(new WorldGenConfig(1, 600, 400, 0.4, 100, 8, 0))).isEqualTo(6);
    }

    @Test
    void sameSeedGivesSameHeightsAndDifferentSeedDiffers() {
        WorldGenConfig a = new WorldGenConfig(5, 60, 40, 0.40, 20, 2, 3);
        WorldGenConfig b = new WorldGenConfig(6, 60, 40, 0.40, 20, 2, 3);
        assertThat(generate(a).elevation()).isEqualTo(generate(a).elevation());
        assertThat(generate(a).elevation()).isNotEqualTo(generate(b).elevation());
    }
}
