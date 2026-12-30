package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import worldsim.world.Terrain;

class TerrainClassifierTest {

    private static Map<Terrain, Integer> count(Terrain[] terrain) {
        Map<Terrain, Integer> counts = new EnumMap<>(Terrain.class);
        for (Terrain t : terrain) {
            counts.merge(t, 1, Integer::sum);
        }
        return counts;
    }

    @Test
    void everyTerrainTypeAppearsAcrossSeeds() {
        Map<Terrain, Integer> total = new EnumMap<>(Terrain.class);
        for (long seed = 1; seed <= 5; seed++) {
            count(GenFixture.defaults(seed).terrain).forEach((t, n) -> total.merge(t, n, Integer::sum));
        }
        for (Terrain t : Terrain.values()) {
            assertThat(total.getOrDefault(t, 0)).as(t.name()).isGreaterThan(0);
        }
    }

    @Test
    void mountainAndHillSharesFollowTheConfiguredRanks() {
        for (long seed = 1; seed <= 3; seed++) {
            GenFixture fixture = GenFixture.defaults(seed);
            Map<Terrain, Integer> counts = count(fixture.terrain);
            double land = fixture.landTiles();
            assertThat(counts.get(Terrain.MOUNTAINS) / land)
                    .isCloseTo(TerrainClassifier.MOUNTAIN_SHARE, within(0.01));
            assertThat(counts.get(Terrain.HILLS) / land).isCloseTo(TerrainClassifier.HILL_SHARE, within(0.01));
        }
    }

    @Test
    void landShareStaysCloseToTheConfiguredRatio() {
        GenFixture fixture = GenFixture.defaults(2);
        assertThat(fixture.landTiles() / (double) fixture.grid.size()).isCloseTo(0.40, within(0.02));
    }

    @Test
    void noLandMassIsSmallerThanTheIslandMinimum() {
        for (long seed = 1; seed <= 5; seed++) {
            assertThat(GenFixture.defaults(seed).landmassSizes())
                    .allMatch(size -> size >= TerrainClassifier.MIN_ISLAND_TILES);
        }
    }

    @Test
    void lowLandNextToTheOceanIsCoast() {
        GenFixture fixture = GenFixture.defaults(4);
        for (int i = 0; i < fixture.grid.size(); i++) {
            Terrain t = fixture.terrain[i];
            if (!t.isLand()) {
                continue;
            }
            boolean touchesOcean = false;
            for (int neighbor : fixture.grid.neighbors(i)) {
                touchesOcean |= fixture.terrain[neighbor] == Terrain.OCEAN;
            }
            if (touchesOcean) {
                assertThat(t).isIn(Terrain.COAST, Terrain.HILLS, Terrain.MOUNTAINS);
            } else {
                assertThat(t).isNotEqualTo(Terrain.COAST);
            }
        }
    }

    @Test
    void sameConfigGivesSameTerrain() {
        assertThat(GenFixture.defaults(9).terrain).isEqualTo(GenFixture.defaults(9).terrain);
    }
}
