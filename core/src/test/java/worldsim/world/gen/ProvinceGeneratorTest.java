package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import worldsim.world.Province;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;

class ProvinceGeneratorTest {

    private static ProvinceLayout generate(GenFixture fixture) {
        ResourceDeposit[] deposits = ResourcePlacer.place(fixture.config, fixture.grid, fixture.terrain);
        return ProvinceGenerator.generate(fixture.config, fixture.grid, fixture.terrain, deposits);
    }

    @Test
    void everyLandTileBelongsToExactlyOneProvinceAndOceanToNone() {
        GenFixture fixture = GenFixture.defaults(1);
        ProvinceLayout layout = generate(fixture);
        int claimed = 0;
        for (Province province : layout.provinces()) {
            claimed += province.tiles().size();
            for (int tile : province.tiles()) {
                assertThat(layout.provinceOfTile()[tile]).isEqualTo(province.id());
            }
        }
        assertThat(claimed).isEqualTo(fixture.landTiles());
        for (int i = 0; i < fixture.grid.size(); i++) {
            assertThat(layout.provinceOfTile()[i] >= 0).isEqualTo(fixture.terrain[i].isLand());
        }
    }

    @Test
    void provinceCountIsTheTargetPlusOneForEachLandmassWithoutASeed() {
        for (long seed = 1; seed <= 3; seed++) {
            GenFixture fixture = GenFixture.defaults(seed);
            int count = generate(fixture).provinces().size();
            assertThat(count).isBetween(fixture.config.provinceCount(),
                    fixture.config.provinceCount() + fixture.landmassSizes().size());
        }
    }

    @Test
    void provincesAreContiguousAndReasonablySized() {
        GenFixture fixture = GenFixture.defaults(2);
        ProvinceLayout layout = generate(fixture);
        double average = fixture.landTiles() / (double) layout.provinces().size();
        for (Province province : layout.provinces()) {
            assertThat(province.tiles()).isNotEmpty().isSorted();
            assertThat(reachableWithin(fixture, layout, province)).as(province.name()).isEqualTo(province.tiles().size());
            assertThat((double) province.tiles().size()).isLessThan(4 * average);
            assertThat(province.tiles()).contains(province.centerTile());
        }
    }

    private static int reachableWithin(GenFixture fixture, ProvinceLayout layout, Province province) {
        Set<Integer> seen = new HashSet<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen.add(province.tiles().get(0));
        queue.add(province.tiles().get(0));
        while (!queue.isEmpty()) {
            int tile = queue.poll();
            for (int neighbor : fixture.grid.neighbors(tile)) {
                if (layout.provinceOfTile()[neighbor] == province.id() && seen.add(neighbor)) {
                    queue.add(neighbor);
                }
            }
        }
        return seen.size();
    }

    @Test
    void idsFollowListOrderAndNamesAreUnique() {
        List<Province> provinces = generate(GenFixture.defaults(1)).provinces();
        Set<String> names = new HashSet<>();
        for (int i = 0; i < provinces.size(); i++) {
            assertThat(provinces.get(i).id()).isEqualTo(i);
            assertThat(names.add(provinces.get(i).name())).isTrue();
        }
    }

    @Test
    void landNeighboursReallyTouchAndAreSymmetric() {
        GenFixture fixture = GenFixture.defaults(1);
        ProvinceLayout layout = generate(fixture);
        for (Province province : layout.provinces()) {
            assertThat(province.landNeighbors()).doesNotContain(province.id()).isSorted();
            for (int otherId : province.landNeighbors()) {
                Province other = layout.provinces().get(otherId);
                assertThat(other.landNeighbors()).contains(province.id());
                boolean touch = false;
                for (int tile : province.tiles()) {
                    for (int neighbor : fixture.grid.neighbors(tile)) {
                        touch |= layout.provinceOfTile()[neighbor] == otherId;
                    }
                }
                assertThat(touch).as("%s and %s", province.name(), other.name()).isTrue();
            }
        }
    }

    @Test
    void seaLinksAreSymmetricAndNeverDuplicateLandLinks() {
        ProvinceLayout layout = generate(GenFixture.defaults(1));
        int links = 0;
        for (Province province : layout.provinces()) {
            assertThat(province.seaNeighbors()).doesNotContain(province.id());
            for (int otherId : province.seaNeighbors()) {
                assertThat(province.landNeighbors()).doesNotContain(otherId);
                assertThat(layout.provinces().get(otherId).seaNeighbors()).contains(province.id());
                links++;
            }
        }
        assertThat(links).as("a default world has some sea links").isGreaterThan(0);
    }

    @Test
    void provinceStatsAddUpToTheWholeWorld() {
        GenFixture fixture = GenFixture.defaults(1);
        ResourceDeposit[] deposits = ResourcePlacer.place(fixture.config, fixture.grid, fixture.terrain);
        ProvinceLayout layout = ProvinceGenerator.generate(fixture.config, fixture.grid, fixture.terrain, deposits);
        Map<ResourceType, Integer> fromProvinces = new EnumMap<>(ResourceType.class);
        for (Province province : layout.provinces()) {
            assertThat(province.stats().landTiles()).isEqualTo(province.tiles().size());
            assertThat(province.stats().fertility()).isBetween(0.0, 1.0);
            assertThat(province.stats().movementCost()).isBetween(1.0, 3.0);
            for (ResourceType type : ResourceType.values()) {
                fromProvinces.merge(type, province.stats().tiles(type), Integer::sum);
            }
        }
        Map<ResourceType, Integer> fromTiles = new EnumMap<>(ResourceType.class);
        for (ResourceDeposit deposit : deposits) {
            if (deposit != null) {
                fromTiles.merge(deposit.type(), 1, Integer::sum);
            }
        }
        for (ResourceType type : ResourceType.values()) {
            assertThat(fromProvinces.getOrDefault(type, 0)).as(type.name()).isEqualTo(fromTiles.getOrDefault(type, 0));
        }
    }

    @Test
    void sameConfigGivesSameProvinces() {
        assertThat(generate(GenFixture.defaults(5)).provinces()).isEqualTo(generate(GenFixture.defaults(5)).provinces());
    }
}
