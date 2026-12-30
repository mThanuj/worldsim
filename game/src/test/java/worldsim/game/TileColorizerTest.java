package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.world.Province;
import worldsim.world.ResourceDeposit;
import worldsim.world.Terrain;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class TileColorizerTest {

    private static final World WORLD = WorldGenerator.generate(new WorldGenConfig(7, 60, 40, 0.40, 10, 2, 3));
    private static final Style STYLE = Style.builtIn();

    private static Snapshot campIn(int provinceId, double happiness) {
        return new Snapshot(0, List.of(new CampSnapshot(0, "Camp", provinceId, 50, 12, happiness, 0.5, 100, 1, 0, 0)));
    }

    private static int[] colors(MapMode mode, Snapshot snapshot) {
        return TileColorizer.colors(WORLD, mode, snapshot, STYLE);
    }

    @Test
    void thereIsOneColourPerTile() {
        for (MapMode mode : MapMode.values()) {
            assertThat(colors(mode, campIn(0, 0.5))).hasSize(WORLD.tileCount());
        }
    }

    @Test
    void terrainModeUsesThePaletteColourOfEachTerrain() {
        int[] colors = colors(MapMode.TERRAIN, campIn(0, 0.5));
        for (int i = 0; i < colors.length; i++) {
            assertThat(colors[i]).isEqualTo(STYLE.terrainColor(WORLD.tile(i).terrain()));
        }
    }

    @Test
    void provinceModeGivesEachProvinceItsOwnColourAndSaltWaterTheWaterColour() {
        int[] colors = colors(MapMode.PROVINCE, campIn(0, 0.5));
        for (int i = 0; i < colors.length; i++) {
            int province = WORLD.tile(i).provinceId();
            if (province < 0) {
                assertThat(colors[i]).isEqualTo(STYLE.color("map.water"));
            } else {
                assertThat(colors[i]).isEqualTo(TileColorizer.provinceColor(province));
            }
        }
    }

    @Test
    void provinceColoursAreDistinctForTheFirstHundredAndTwentyProvinces() {
        Set<Integer> seen = new HashSet<>();
        for (int id = 0; id < 120; id++) {
            assertThat(seen.add(TileColorizer.provinceColor(id))).as("province %d", id).isTrue();
        }
    }

    @Test
    void resourceModeShowsTheDepositColourAndBareLandAndWaterOtherwise() {
        int[] colors = colors(MapMode.RESOURCE, campIn(0, 0.5));
        boolean sawDeposit = false;
        for (int i = 0; i < colors.length; i++) {
            ResourceDeposit deposit = WORLD.tile(i).deposit();
            if (deposit != null) {
                assertThat(colors[i]).isEqualTo(STYLE.resourceColor(deposit.type()));
                sawDeposit = true;
            } else if (WORLD.tile(i).terrain().isLand()) {
                assertThat(colors[i]).isEqualTo(STYLE.color("map.landNoResource"));
            } else {
                assertThat(colors[i]).isEqualTo(STYLE.color("map.water"));
            }
        }
        assertThat(sawDeposit).isTrue();
    }

    @Test
    void happinessModeTintsOnlyTheProvincesWithACampFromRedToGreen() {
        Province province = WORLD.province(WORLD.settlements().get(0).provinceId());
        int low = TileColorizer.colors(WORLD, MapMode.HAPPINESS, campIn(province.id(), 0.0), STYLE)[province.tiles().get(0)];
        int high = TileColorizer.colors(WORLD, MapMode.HAPPINESS, campIn(province.id(), 1.0), STYLE)[province.tiles().get(0)];
        int middle = TileColorizer.colors(WORLD, MapMode.HAPPINESS, campIn(province.id(), 0.55), STYLE)[province.tiles().get(0)];
        assertThat(low).isEqualTo(STYLE.color("map.happinessLow"));
        assertThat(high).isEqualTo(STYLE.color("map.happinessHigh"));
        assertThat(middle).isNotIn(low, high);
        int[] colors = TileColorizer.colors(WORLD, MapMode.HAPPINESS, campIn(province.id(), 0.5), STYLE);
        for (int i = 0; i < colors.length; i++) {
            Terrain terrain = WORLD.tile(i).terrain();
            if (terrain == Terrain.OCEAN) {
                assertThat(colors[i]).isEqualTo(STYLE.color("map.water"));
            } else if (WORLD.tile(i).provinceId() != province.id()) {
                assertThat(colors[i]).isEqualTo(STYLE.color("map.neutral"));
            }
        }
    }

    @Test
    void blendMovesLinearlyBetweenTwoColours() {
        assertThat(TileColorizer.blend(0x000000, 0xffffff, 0.0)).isEqualTo(0x000000);
        assertThat(TileColorizer.blend(0x000000, 0xffffff, 1.0)).isEqualTo(0xffffff);
        assertThat(TileColorizer.blend(0xff0000, 0x0000ff, 0.5)).isEqualTo(0x800080);
    }

    @Test
    void hsvGivesThePrimariesAtTheirHues() {
        assertThat(TileColorizer.hsv(0, 1, 1)).isEqualTo(0xff0000);
        assertThat(TileColorizer.hsv(120, 1, 1)).isEqualTo(0x00ff00);
        assertThat(TileColorizer.hsv(240, 1, 1)).isEqualTo(0x0000ff);
        assertThat(TileColorizer.hsv(0, 0, 0.5)).isEqualTo(0x808080);
    }
}
