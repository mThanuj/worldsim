package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Terrain;

class ResourcePlacerTest {

    private static ResourceDeposit[] place(GenFixture fixture) {
        return ResourcePlacer.place(fixture.config, fixture.grid, fixture.terrain);
    }

    @Test
    void depositsFollowTheTerrainRules() {
        GenFixture fixture = GenFixture.defaults(1);
        ResourceDeposit[] deposits = place(fixture);
        for (int i = 0; i < deposits.length; i++) {
            Terrain terrain = fixture.terrain[i];
            ResourceDeposit deposit = deposits[i];
            switch (terrain) {
                case OCEAN, DESERT, TUNDRA -> assertThat(deposit).as("tile %d %s", i, terrain).isNull();
                case FOREST -> assertThat(deposit.type()).isEqualTo(ResourceType.TIMBER);
                case COAST -> {
                    if (deposit != null) {
                        assertThat(deposit.type()).isEqualTo(ResourceType.FISH);
                    }
                }
                case HILLS, MOUNTAINS -> {
                    if (deposit != null) {
                        assertThat(deposit.type()).isIn(ResourceType.STONE, ResourceType.ORE);
                    }
                }
                case PLAINS -> assertThat(deposit.type()).isIn(ResourceType.CLAY, ResourceType.FERTILE_SOIL);
            }
        }
    }

    @Test
    void everyResourceTypeAppears() {
        Map<ResourceType, Integer> counts = new EnumMap<>(ResourceType.class);
        for (ResourceDeposit deposit : place(GenFixture.defaults(1))) {
            if (deposit != null) {
                counts.merge(deposit.type(), 1, Integer::sum);
            }
        }
        for (ResourceType type : ResourceType.values()) {
            assertThat(counts.getOrDefault(type, 0)).as(type.name()).isGreaterThan(0);
        }
    }

    @Test
    void renewableAndFiniteDepositsAreMarkedCorrectly() {
        for (ResourceDeposit deposit : place(GenFixture.defaults(1))) {
            if (deposit == null) {
                continue;
            }
            boolean shouldRegrow = deposit.type() == ResourceType.TIMBER || deposit.type() == ResourceType.FISH;
            assertThat(deposit.isRenewable()).as(deposit.type().name()).isEqualTo(shouldRegrow);
            if (deposit.type() == ResourceType.FERTILE_SOIL) {
                assertThat(deposit.amount()).isBetween(0.5, 1.0);
            } else {
                assertThat(deposit.amount()).isGreaterThan(100.0);
            }
        }
    }

    @Test
    void clayOnlyAppearsNearTheOcean() {
        GenFixture fixture = GenFixture.defaults(1);
        ResourceDeposit[] deposits = place(fixture);
        for (int i = 0; i < deposits.length; i++) {
            if (deposits[i] == null || deposits[i].type() != ResourceType.CLAY) {
                continue;
            }
            boolean nearOcean = false;
            for (int j = 0; j < deposits.length && !nearOcean; j++) {
                nearOcean = fixture.terrain[j] == Terrain.OCEAN
                        && fixture.grid.distance(i, j) <= ResourcePlacer.CLAY_MAX_DISTANCE_FROM_OCEAN;
            }
            assertThat(nearOcean).as("clay tile %d", i).isTrue();
        }
    }

    @Test
    void sameConfigGivesSameDeposits() {
        assertThat(place(GenFixture.defaults(6))).isEqualTo(place(GenFixture.defaults(6)));
    }
}
