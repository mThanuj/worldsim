package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import worldsim.economy.ForageCapacity;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;
import org.junit.jupiter.api.Test;

class StartPlacerForageTest {

    @Test
    void everyFoundingNationStartsWhereWildFoodCanFeedItsCamp() {
        int strong = 0;
        int founders = 0;
        for (long seed = 1; seed <= 5; seed++) {
            World world = WorldGenerator.generate(WorldGenConfig.defaults(seed));
            for (Settlement settlement : world.settlements()) {
                if (settlement.kind() != SettlementKind.FOUNDING) {
                    continue;
                }
                double forage = ForageCapacity.of(world.province(settlement.provinceId()).stats()).total();
                assertThat(forage).as("seed %d %s", seed, settlement.name()).isGreaterThanOrEqualTo(StartPlacer.BASIC_MIN_FORAGE);
                founders++;
                if (forage >= StartPlacer.STRONG_MIN_FORAGE) {
                    strong++;
                }
            }
        }
        assertThat(founders).isEqualTo(40);
        assertThat(strong).as("most founders have a strong, well-fed start").isGreaterThanOrEqualTo(36);
    }
}
