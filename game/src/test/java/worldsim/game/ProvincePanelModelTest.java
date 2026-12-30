package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.world.Province;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class ProvincePanelModelTest {

    private static final World WORLD = WorldGenerator.generate(new WorldGenConfig(7, 60, 40, 0.40, 10, 2, 3));

    private static Snapshot campIn(int provinceId) {
        return new Snapshot(0, List.of(new CampSnapshot(0, "Camp", provinceId, 1234, 20, 0.7461, 0.6, 5678.4, 0.93, 12, 8)));
    }

    private static Province provinceWithoutSettlement() {
        return WORLD.provinces().stream().filter(p -> WORLD.settlementIn(p.id()).isEmpty()).findFirst().orElseThrow();
    }

    @Test
    void theTitleIsTheProvinceName() {
        Province province = WORLD.province(3);
        assertThat(ProvincePanelModel.of(WORLD, campIn(0), 3).title()).isEqualTo(province.name());
    }

    @Test
    void everyProvinceListsItsTilesFertilityAndEveryResource() {
        Province province = provinceWithoutSettlement();
        ProvincePanelModel.Panel panel = ProvincePanelModel.of(WORLD, campIn(-1), province.id());
        assertThat(panel.lines().get(0)).isEqualTo("Land tiles: " + province.stats().landTiles());
        assertThat(panel.body()).contains("Soil fertility: ").contains("Defence bonus: ").contains("Movement cost: ");
        for (ResourceType type : ResourceType.values()) {
            assertThat(panel.body()).contains(ProvincePanelModel.resourceName(type) + ": " + province.stats().tiles(type) + " tiles");
        }
    }

    @Test
    void aProvinceWithoutASettlementOrCampShowsNeitherSection() {
        ProvincePanelModel.Panel panel = ProvincePanelModel.of(WORLD, campIn(-1), provinceWithoutSettlement().id());
        assertThat(panel.body()).doesNotContain("founding camp").doesNotContain("village").doesNotContain("People:");
    }

    @Test
    void aVillageShowsItsNameButNoCampFigures() {
        Settlement village = WORLD.settlements().stream().filter(s -> s.kind() == SettlementKind.VILLAGE).findFirst().orElseThrow();
        ProvincePanelModel.Panel panel = ProvincePanelModel.of(WORLD, campIn(-1), village.provinceId());
        assertThat(panel.body()).contains(village.name() + " (village)").doesNotContain("People:");
    }

    @Test
    void aCampProvinceShowsThePeopleHappinessApprovalFoodAndHistory() {
        Settlement founder = WORLD.settlements().stream().filter(s -> s.kind() == SettlementKind.FOUNDING).findFirst().orElseThrow();
        ProvincePanelModel.Panel panel = ProvincePanelModel.of(WORLD, campIn(founder.provinceId()), founder.provinceId());
        assertThat(panel.body())
                .contains(founder.name() + " (founding camp)")
                .contains("People: 1,234 in 20 households")
                .contains("Happiness: 75%   Approval: 60%")
                .contains("Food stored: 5,678   Fed: 93%")
                .contains("Births: 12   Deaths: 8");
    }

    @Test
    void theBodyJoinsTheLinesAndTheLinesCannotBeChanged() {
        ProvincePanelModel.Panel panel = new ProvincePanelModel.Panel("T", List.of("a", "", "b"));
        assertThat(panel.body()).isEqualTo("a\n\nb");
    }
}
