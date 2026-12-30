package worldsim.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.world.ProvinceStats;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Terrain;

class ForageCapacityTest {

    @Test
    void capacityComesFromFarmlandForestAndFishTiles() {
        Terrain[] terrain = {Terrain.PLAINS, Terrain.FOREST, Terrain.COAST, Terrain.HILLS};
        ResourceDeposit[] deposits = {
            new ResourceDeposit(ResourceType.FERTILE_SOIL, 0.5, 0),
            new ResourceDeposit(ResourceType.TIMBER, 400, 0.5),
            new ResourceDeposit(ResourceType.FISH, 300, 0.4),
            new ResourceDeposit(ResourceType.STONE, 5000, 0)
        };
        ProvinceStats stats = ProvinceStats.compute(List.of(0, 1, 2, 3), terrain, deposits);

        ForageCapacity capacity = ForageCapacity.of(stats);

        assertThat(capacity.grain()).isCloseTo(1.6 * 0.5 + 0.9, within(1e-9));
        assertThat(capacity.fish()).isCloseTo(2.0, within(1e-9));
        assertThat(capacity.total()).isCloseTo(3.7, within(1e-9));
    }

    @Test
    void betterSoilFeedsMorePeople() {
        Terrain[] terrain = {Terrain.PLAINS};
        ProvinceStats poor = ProvinceStats.compute(
                List.of(0), terrain, new ResourceDeposit[] {new ResourceDeposit(ResourceType.FERTILE_SOIL, 0.5, 0)});
        ProvinceStats rich = ProvinceStats.compute(
                List.of(0), terrain, new ResourceDeposit[] {new ResourceDeposit(ResourceType.FERTILE_SOIL, 1.0, 0)});
        assertThat(ForageCapacity.of(rich).total()).isGreaterThan(ForageCapacity.of(poor).total());
    }

    @Test
    void noneHasNoCapacityAndNegativeValuesAreRejected() {
        assertThat(ForageCapacity.none().total()).isZero();
        assertThatThrownBy(() -> new ForageCapacity(-1, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
