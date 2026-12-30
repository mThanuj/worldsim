package worldsim.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class TerrainTest {

    @Test
    void symbolsAreUnique() {
        Set<Character> symbols = Arrays.stream(Terrain.values()).map(Terrain::symbol).collect(Collectors.toSet());
        assertThat(symbols).hasSize(Terrain.values().length);
    }

    @Test
    void onlyOceanIsWater() {
        for (Terrain terrain : Terrain.values()) {
            assertThat(terrain.isLand()).isEqualTo(terrain != Terrain.OCEAN);
        }
    }

    @Test
    void mountainsAreHarderToCrossAndDefendThanPlains() {
        assertThat(Terrain.MOUNTAINS.movementCost()).isGreaterThan(Terrain.PLAINS.movementCost());
        assertThat(Terrain.MOUNTAINS.defenseBonus()).isGreaterThan(Terrain.PLAINS.defenseBonus());
    }
}
