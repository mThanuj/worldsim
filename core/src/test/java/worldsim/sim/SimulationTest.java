package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;

class SimulationTest {

    @Test
    void createsOneFiftyPersonCampForEveryFoundingNation() {
        World world = TestWorlds.standard(1);
        Simulation simulation = Simulation.create(world);
        List<Settlement> founders = world.settlements().stream()
                .filter(s -> s.kind() == SettlementKind.FOUNDING)
                .toList();

        assertThat(simulation.camps()).hasSize(8);
        for (int i = 0; i < founders.size(); i++) {
            Camp camp = simulation.camps().get(i);
            assertThat(camp.name()).isEqualTo(founders.get(i).name());
            assertThat(camp.provinceId()).isEqualTo(founders.get(i).provinceId());
            assertThat(camp.population().size()).isEqualTo(Simulation.FOUNDING_POPULATION);
            assertThat(camp.forage().total())
                    .isEqualTo(ForageCapacity.of(world.province(camp.provinceId()).stats()).total());
        }
    }

    @Test
    void everyCampStartsWithNinetyDaysOfFoodHundredLogsAndTwentyTools() {
        Simulation simulation = Simulation.create(TestWorlds.standard(1));
        for (Camp camp : simulation.camps()) {
            double demand = CampFixture.dailyDemand(camp.population(), 0);
            assertThat(camp.stockpile().foodValue()).isCloseTo(90 * demand, within(1e-6));
            assertThat(camp.stockpile().get(Good.LOGS)).isEqualTo(100);
            assertThat(camp.stockpile().get(Good.TOOLS)).isEqualTo(20);
        }
    }

    @Test
    void theSameWorldGivesTheSameHistory() {
        Simulation a = Simulation.create(TestWorlds.standard(4));
        Simulation b = Simulation.create(TestWorlds.standard(4));
        assertThat(a.fingerprint()).isEqualTo(b.fingerprint());
        a.runYears(3);
        b.runYears(3);
        assertThat(a.fingerprint()).isEqualTo(b.fingerprint());
    }

    @Test
    void differentWorldsAndDifferentDaysGiveDifferentFingerprints() {
        Simulation one = Simulation.create(TestWorlds.standard(4));
        Simulation other = Simulation.create(TestWorlds.standard(5));
        assertThat(one.fingerprint()).isNotEqualTo(other.fingerprint());
        long before = one.fingerprint();
        one.step();
        assertThat(one.fingerprint()).isNotEqualTo(before);
    }

    @Test
    void stepAdvancesTheClockOneDayAndEachYearFilesASummary() {
        Simulation simulation = Simulation.create(TestWorlds.standard(2));
        simulation.step();
        assertThat(simulation.clock().day()).isEqualTo(1);

        simulation.runDays(359);
        assertThat(simulation.clock().day()).isEqualTo(360);
        simulation.runYears(1);

        for (Camp camp : simulation.camps()) {
            List<YearSummary> history = camp.ledger().history();
            assertThat(history).hasSize(2);
            assertThat(history.get(0).year()).isEqualTo(1);
            assertThat(history.get(1).year()).isEqualTo(2);
            assertThat(history.get(1).population()).isEqualTo(camp.population().size());
            assertThat(history.get(1).households()).isEqualTo(camp.population().households().size());
        }
    }

    @Test
    void consistencyHoldsEveryMonthForTenYears() {
        Simulation simulation = Simulation.create(TestWorlds.standard(1));
        for (int month = 1; month <= 120; month++) {
            simulation.runDays(30);
            assertThat(SimInvariants.check(simulation)).as("month %d", month).isEmpty();
        }
    }

    @Test
    void aCampWithAbundantWildFoodGrowsAndStaysContent() {
        World world = TestWorlds.small();
        Camp camp = CampFixture.camp(8, new ForageCapacity(150, 50), 90);
        Simulation simulation = Simulation.of(world, List.of(camp));

        simulation.runYears(30);

        assertThat(camp.population().size()).isBetween(70, 130);
        YearSummary last = camp.ledger().history().get(29);
        assertThat(last.meanHappiness()).isGreaterThan(0.6);
        assertThat(last.averageFoodSatisfaction()).isGreaterThan(0.95);
        assertThat(SimInvariants.check(simulation)).isEmpty();
    }

    @Test
    void aCampWithNoFoodAtAllStarvesAndDiesOut() {
        World world = TestWorlds.small();
        Camp camp = CampFixture.camp(8, ForageCapacity.none(), 0);
        Simulation simulation = Simulation.of(world, List.of(camp));

        simulation.runYears(5);

        assertThat(camp.population().size()).isLessThanOrEqualTo(5);
        assertThat(camp.ledger().history().stream().mapToInt(YearSummary::starvationDeaths).sum()).isGreaterThan(30);
        assertThat(SimInvariants.check(simulation)).isEmpty();
    }

    @Test
    void everyFoundingCampOfTheDefaultWorldsSurvivesThirtyYears() {
        for (long seed = 1; seed <= 3; seed++) {
            Simulation simulation = Simulation.create(TestWorlds.standard(seed));
            simulation.runYears(30);
            assertThat(SimInvariants.check(simulation)).as("seed %d", seed).isEmpty();
            for (Camp camp : simulation.camps()) {
                assertThat(camp.population().size()).as("seed %d %s", seed, camp.name()).isBetween(10, 200);
                YearSummary last = camp.ledger().history().get(29);
                assertThat(last.meanHappiness()).as("seed %d %s", seed, camp.name()).isGreaterThan(0.55);
            }
        }
    }
}
