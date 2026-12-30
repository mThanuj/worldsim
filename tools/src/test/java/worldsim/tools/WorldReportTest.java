package worldsim.tools;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class WorldReportTest {

    private static final World WORLD = WorldGenerator.generate(new WorldGenConfig(7, 60, 40, 0.40, 10, 2, 3));

    @Test
    void reportContainsEverySection() {
        String report = WorldReport.build(WORLD, 12);
        assertThat(report)
                .contains("seed 7 | 60x40 tiles | generated in 12 ms")
                .contains("Land", "Terrain", "Resources", "Provinces", "Settlements")
                .contains("OCEAN", "MOUNTAINS", "TIMBER", "FERTILE_SOIL")
                .contains("founding nations: 2")
                .contains("neutral villages: 3");
    }

    @Test
    void reportListsEveryFoundingNationByName() {
        String report = WorldReport.build(WORLD, 0);
        for (Settlement settlement : WORLD.settlements()) {
            if (settlement.kind() == SettlementKind.FOUNDING) {
                assertThat(report).contains(settlement.name());
            }
        }
    }

    @Test
    void reportStatesTheProvinceCount() {
        assertThat(WorldReport.build(WORLD, 0)).contains("count: " + WORLD.provinces().size());
    }

    @Test
    void reportDoesNotDependOnTheDefaultLocale() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.ROOT);
            String inRoot = WorldReport.build(WORLD, 5);
            Locale.setDefault(Locale.GERMANY);
            assertThat(WorldReport.build(WORLD, 5)).isEqualTo(inRoot);
        } finally {
            Locale.setDefault(original);
        }
    }
}
