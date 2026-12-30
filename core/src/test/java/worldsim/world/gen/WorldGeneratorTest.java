package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import worldsim.world.Province;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.Terrain;
import worldsim.world.Tile;
import worldsim.world.World;

class WorldGeneratorTest {

    @Test
    void sameConfigGivesTheSameWorld() {
        World first = WorldGenerator.generate(WorldGenConfig.defaults(42));
        World second = WorldGenerator.generate(WorldGenConfig.defaults(42));
        assertThat(second.fingerprint()).isEqualTo(first.fingerprint());
    }

    @Test
    void differentSeedsGiveDifferentWorlds() {
        assertThat(WorldGenerator.generate(WorldGenConfig.defaults(1)).fingerprint())
                .isNotEqualTo(WorldGenerator.generate(WorldGenConfig.defaults(2)).fingerprint());
    }

    @Test
    void tilesAndProvincesAgreeWithEachOther() {
        World world = WorldGenerator.generate(WorldGenConfig.defaults(7));
        for (int i = 0; i < world.tileCount(); i++) {
            Tile tile = world.tile(i);
            assertThat(world.grid().index(tile.coord())).isEqualTo(i);
            if (tile.terrain().isLand()) {
                assertThat(tile.provinceId()).isBetween(0, world.provinces().size() - 1);
                assertThat(world.province(tile.provinceId()).tiles()).contains(i);
            } else {
                assertThat(tile.provinceId()).isEqualTo(-1);
                assertThat(tile.deposit()).isNull();
            }
        }
        int claimed = world.provinces().stream().mapToInt(p -> p.tiles().size()).sum();
        long land = java.util.stream.IntStream.range(0, world.tileCount())
                .filter(i -> world.tile(i).terrain().isLand())
                .count();
        assertThat(claimed).isEqualTo((int) land);
    }

    @Test
    void worldHasEveryTerrainAndEveryResource() {
        World world = WorldGenerator.generate(WorldGenConfig.defaults(7));
        Set<Terrain> terrains = EnumSet.noneOf(Terrain.class);
        Set<ResourceType> resources = EnumSet.noneOf(ResourceType.class);
        for (int i = 0; i < world.tileCount(); i++) {
            terrains.add(world.tile(i).terrain());
            if (world.tile(i).deposit() != null) {
                resources.add(world.tile(i).deposit().type());
            }
        }
        assertThat(terrains).containsExactlyInAnyOrder(Terrain.values());
        assertThat(resources).containsExactlyInAnyOrder(ResourceType.values());
    }

    @Test
    void defaultWorldMatchesTheSpecNumbers() {
        World world = WorldGenerator.generate(WorldGenConfig.defaults(7));
        long land = java.util.stream.IntStream.range(0, world.tileCount())
                .filter(i -> world.tile(i).terrain().isLand())
                .count();
        assertThat(land / (double) world.tileCount()).isCloseTo(0.40, within(0.02));
        assertThat(world.provinces().size()).isBetween(120, 130);
        assertThat(world.settlements()).hasSize(38);
    }

    @Test
    void settlementLookupFindsTheSettlementOfAProvince() {
        World world = WorldGenerator.generate(WorldGenConfig.defaults(7));
        Settlement first = world.settlements().get(0);
        assertThat(world.settlementIn(first.provinceId())).contains(first);
        Province empty = world.provinces().stream()
                .filter(p -> world.settlementIn(p.id()).isEmpty())
                .findFirst()
                .orElseThrow();
        assertThat(world.settlementIn(empty.id())).isEmpty();
    }

    @Test
    void generatedWorldCannotBeModified() {
        World world = WorldGenerator.generate(WorldGenConfig.defaults(7));
        assertThatThrownBy(() -> world.provinces().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> world.settlements().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
