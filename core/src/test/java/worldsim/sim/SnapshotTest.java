package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SnapshotTest {

    private static Simulation simulation() {
        return Simulation.create(TestWorlds.small());
    }

    @Test
    void summarisesEveryCampOnDayZero() {
        Simulation simulation = simulation();
        Snapshot snapshot = Snapshot.of(simulation);
        assertThat(snapshot.day()).isZero();
        assertThat(snapshot.camps()).hasSize(simulation.camps().size());
        for (int i = 0; i < snapshot.camps().size(); i++) {
            Camp camp = simulation.camps().get(i);
            CampSnapshot summary = snapshot.camps().get(i);
            assertThat(summary.settlementId()).isEqualTo(camp.settlementId());
            assertThat(summary.name()).isEqualTo(camp.name());
            assertThat(summary.provinceId()).isEqualTo(camp.provinceId());
            assertThat(summary.population()).isEqualTo(Simulation.FOUNDING_POPULATION);
            assertThat(summary.households()).isEqualTo(camp.population().households().size());
            assertThat(summary.foodStored()).isEqualTo(camp.stockpile().foodValue());
            assertThat(summary.happiness()).isBetween(0.0, 1.0);
            assertThat(summary.approval()).isBetween(0.0, 1.0);
            assertThat(summary.births()).isZero();
            assertThat(summary.deaths()).isZero();
        }
    }

    @Test
    void followsTheSimulationAsItRuns() {
        Simulation simulation = simulation();
        simulation.runDays(100);
        Snapshot snapshot = Snapshot.of(simulation);
        assertThat(snapshot.day()).isEqualTo(100);
        assertThat(snapshot.date()).isEqualTo("year 1, month 4, day 11");
        for (int i = 0; i < snapshot.camps().size(); i++) {
            Camp camp = simulation.camps().get(i);
            assertThat(snapshot.camps().get(i).population()).isEqualTo(camp.population().size());
            assertThat(snapshot.camps().get(i).births()).isEqualTo(camp.ledger().totalBirths());
            assertThat(snapshot.camps().get(i).foodSatisfaction()).isEqualTo(camp.foodSatisfaction());
        }
    }

    @Test
    void totalPopulationAddsTheCamps() {
        Snapshot snapshot = Snapshot.of(simulation());
        assertThat(snapshot.totalPopulation()).isEqualTo(snapshot.camps().size() * Simulation.FOUNDING_POPULATION);
    }

    @Test
    void findsTheCampOfAProvince() {
        Snapshot snapshot = Snapshot.of(simulation());
        CampSnapshot first = snapshot.camps().get(0);
        assertThat(snapshot.campInProvince(first.provinceId())).contains(first);
        assertThat(snapshot.campInProvince(-1)).isEmpty();
    }

    @Test
    void aSnapshotIsNotAffectedByLaterSteps() {
        Simulation simulation = simulation();
        Snapshot before = Snapshot.of(simulation);
        simulation.runDays(200);
        assertThat(before.day()).isZero();
        assertThat(before.camps().get(0).population()).isEqualTo(Simulation.FOUNDING_POPULATION);
    }

    @Test
    void theCampListCannotBeChanged() {
        List<CampSnapshot> source = new ArrayList<>(Snapshot.of(simulation()).camps());
        Snapshot snapshot = new Snapshot(0, source);
        source.clear();
        assertThat(snapshot.camps()).isNotEmpty();
        assertThatThrownBy(() -> snapshot.camps().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void theDateOfADayNumberIsReadable() {
        assertThat(SimClock.describe(0)).isEqualTo("year 1, month 1, day 1");
        assertThat(SimClock.describe(360)).isEqualTo("year 2, month 1, day 1");
    }
}
