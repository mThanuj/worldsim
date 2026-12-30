package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Sex;

class SimInvariantsTest {

    private static Simulation simulationOf(Camp camp) {
        return Simulation.of(TestWorlds.small(), List.of(camp));
    }

    @Test
    void aFreshCampIsConsistent() {
        Camp camp = CampFixture.camp(1, new ForageCapacity(30, 10), 90);
        assertThat(SimInvariants.check(simulationOf(camp))).isEmpty();
    }

    @Test
    void detectsBirthsAndDeathsThatDoNotMatchThePopulation() {
        Camp camp = CampFixture.camp(1, new ForageCapacity(30, 10), 90);
        camp.ledger().recordBirth();
        assertThat(SimInvariants.check(simulationOf(camp)))
                .anyMatch(problem -> problem.contains("population accounting is off"));
    }

    @Test
    void detectsSpousesWhoLiveInDifferentHouseholds() {
        Camp camp = CampFixture.camp(1, new ForageCapacity(30, 10), 90);
        Household other = camp.population().newHousehold();
        Human wanderer = CampFixture.add(camp.population(), other, Sex.FEMALE, 30);
        Human husband = camp.population().humans().get(0);
        husband.marry(wanderer);
        camp.ledger().recordBirth();

        assertThat(SimInvariants.check(simulationOf(camp)))
                .anyMatch(problem -> problem.contains("different households"));
    }

    @Test
    void detectsOneSidedSpouseLinks() {
        Camp camp = CampFixture.camp(1, new ForageCapacity(30, 10), 90);
        Human a = camp.population().humans().get(0);
        Human b = camp.population().humans().get(1);
        Human c = camp.population().humans().get(2);
        a.marry(b);
        c.marry(a);

        assertThat(SimInvariants.check(simulationOf(camp))).anyMatch(problem -> problem.contains("not mutual"));
    }
}
