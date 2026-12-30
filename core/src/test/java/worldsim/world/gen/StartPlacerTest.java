package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import worldsim.world.Province;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.Terrain;

class StartPlacerTest {

    private record Placement(GenFixture fixture, List<Province> provinces, List<Settlement> settlements) {}

    private static Placement place(WorldGenConfig config) {
        GenFixture fixture = GenFixture.of(config);
        ResourceDeposit[] deposits = ResourcePlacer.place(config, fixture.grid, fixture.terrain);
        ProvinceLayout layout = ProvinceGenerator.generate(config, fixture.grid, fixture.terrain, deposits);
        List<Settlement> settlements =
                StartPlacer.place(config, fixture.grid, fixture.terrain, deposits, layout.provinces());
        return new Placement(fixture, layout.provinces(), settlements);
    }

    private static List<Settlement> ofKind(Placement placement, SettlementKind kind) {
        return placement.settlements().stream().filter(s -> s.kind() == kind).toList();
    }

    @Test
    void placesTheRequestedNumberOfFoundersAndVillages() {
        for (long seed = 1; seed <= 5; seed++) {
            Placement placement = place(WorldGenConfig.defaults(seed));
            assertThat(ofKind(placement, SettlementKind.FOUNDING)).hasSize(8);
            assertThat(ofKind(placement, SettlementKind.VILLAGE)).hasSize(30);
            for (int i = 0; i < placement.settlements().size(); i++) {
                assertThat(placement.settlements().get(i).id()).isEqualTo(i);
            }
            assertThat(placement.settlements().subList(0, 8)).allMatch(s -> s.kind() == SettlementKind.FOUNDING);
        }
    }

    @Test
    void everySettlementHasItsOwnProvinceAndStartsOnPlains() {
        Placement placement = place(WorldGenConfig.defaults(1));
        Set<Integer> provinces = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (Settlement settlement : placement.settlements()) {
            assertThat(provinces.add(settlement.provinceId())).as("one settlement per province").isTrue();
            assertThat(names.add(settlement.name())).isTrue();
            assertThat(placement.provinces().get(settlement.provinceId()).tiles()).contains(settlement.homeTile());
            assertThat(placement.fixture().terrain[settlement.homeTile()]).isEqualTo(Terrain.PLAINS);
        }
    }

    @Test
    void foundersAreFarApartAndWellEndowed() {
        for (long seed = 1; seed <= 5; seed++) {
            Placement placement = place(WorldGenConfig.defaults(seed));
            List<Settlement> founders = ofKind(placement, SettlementKind.FOUNDING);
            for (int i = 0; i < founders.size(); i++) {
                for (int j = i + 1; j < founders.size(); j++) {
                    int distance = placement.fixture().grid.distance(founders.get(i).homeTile(), founders.get(j).homeTile());
                    assertThat(distance).as("seed %d founders %d and %d", seed, i, j).isGreaterThanOrEqualTo(15);
                }
                var stats = placement.provinces().get(founders.get(i).provinceId()).stats();
                assertThat(stats.tiles(ResourceType.FERTILE_SOIL)).isGreaterThanOrEqualTo(StartPlacer.BASIC_MIN_FERTILE_TILES);
                assertThat(stats.tiles(ResourceType.TIMBER)).isGreaterThanOrEqualTo(StartPlacer.BASIC_MIN_TIMBER_TILES);
            }
        }
    }

    @Test
    void villagesKeepTheirDistanceFromFounders() {
        Placement placement = place(WorldGenConfig.defaults(2));
        for (Settlement village : ofKind(placement, SettlementKind.VILLAGE)) {
            for (Settlement founder : ofKind(placement, SettlementKind.FOUNDING)) {
                assertThat(placement.fixture().grid.distance(village.homeTile(), founder.homeTile()))
                        .isGreaterThanOrEqualTo(StartPlacer.MIN_VILLAGE_DISTANCE_FROM_FOUNDER);
            }
        }
    }

    @Test
    void zeroVillagesIsAllowed() {
        Placement placement = place(new WorldGenConfig(3, 200, 120, 0.40, 120, 8, 0));
        assertThat(placement.settlements()).hasSize(8);
    }

    @Test
    void failsClearlyWhenTheWorldHasNoRoomForTheFounders() {
        WorldGenConfig crowded = new WorldGenConfig(1, 40, 24, 0.30, 1000, 1000, 0);
        assertThatThrownBy(() -> place(crowded))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("founding nations");
    }

    @Test
    void sameConfigGivesSameSettlements() {
        assertThat(place(WorldGenConfig.defaults(4)).settlements())
                .isEqualTo(place(WorldGenConfig.defaults(4)).settlements());
    }
}
