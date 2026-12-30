package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Need;
import worldsim.people.Population;
import worldsim.people.Sex;

class NeedsSystemTest {

    private final NeedsSystem system = new NeedsSystem();

    @Test
    void runsEveryDay() {
        assertThat(system.cadence()).isEqualTo(Cadence.DAILY);
    }

    @Test
    void everyoneEatsWhenThereIsEnoughFood() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 10);
        double demand = CampFixture.dailyDemand(camp.population(), 0);
        double before = camp.stockpile().foodValue();

        system.update(0, List.of(camp));

        assertThat(camp.foodSatisfaction()).isEqualTo(1.0);
        assertThat(before - camp.stockpile().foodValue()).isCloseTo(demand, within(1e-9));
        for (Human human : camp.population().humans()) {
            assertThat(human.needs().get(Need.FOOD)).isEqualTo(1.0);
        }
    }

    @Test
    void shortFoodIsSharedEquallyAndEmptiesTheStore() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 0.5);

        system.update(0, List.of(camp));

        assertThat(camp.foodSatisfaction()).isCloseTo(0.5, within(1e-9));
        assertThat(camp.stockpile().foodValue()).isCloseTo(0.0, within(1e-9));
        for (Human human : camp.population().humans()) {
            assertThat(human.needs().get(Need.FOOD)).isCloseTo(0.5, within(1e-9));
        }
    }

    @Test
    void hungerPullsHealthDownFastButNeverBelowZero() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 0);
        for (long day = 0; day < 30; day++) {
            system.update(day, List.of(camp));
        }
        for (Human human : camp.population().humans()) {
            assertThat(human.health()).isBetween(0.0, 0.5);
            assertThat(human.needs().get(Need.HEALTH)).isEqualTo(human.health());
        }
    }

    @Test
    void fedPeopleRecoverUpToTheHealthCapOfTheirAge() {
        Population population = new Population();
        Household home = population.newHousehold();
        Human young = CampFixture.add(population, home, Sex.FEMALE, 30);
        Human old = CampFixture.add(population, home, Sex.MALE, 70);
        young.setHealth(0.2);
        old.setHealth(0.2);
        Camp camp = CampFixture.camp(population, ForageCapacity.none(), 600);

        for (long day = 0; day < 400; day++) {
            system.update(day, List.of(camp));
        }

        assertThat(young.health()).isGreaterThan(0.95);
        assertThat(old.health()).isBetween(0.70, 0.76);
    }

    @Test
    void aHealerSpeedsUpRecovery() {
        double without = healthAfterTenDays(0.0);
        double with = healthAfterTenDays(1.0);
        assertThat(with).isGreaterThan(without);
    }

    private double healthAfterTenDays(double healerCoverage) {
        Population population = CampFixture.adults(4, 30);
        population.humans().forEach(h -> h.setHealth(0.2));
        CampEnvironment env = new CampEnvironment(6000, 80, 0.6, healerCoverage, 0.7, 0.0, 0.7, 1.0, 1.0);
        Camp camp = new Camp(0, "Healed", 0, population, CampFixture.camp(population, ForageCapacity.none(), 100).stockpile(), env, ForageCapacity.none());
        for (long day = 0; day < 10; day++) {
            system.update(day, List.of(camp));
        }
        return population.humans().get(0).health();
    }

    @Test
    void shelterShrinksWhenTheCampIsCrowded() {
        Camp roomy = CampFixture.camp(1, ForageCapacity.none(), 10);
        system.update(0, List.of(roomy));
        assertThat(roomy.population().humans().get(0).needs().get(Need.SHELTER)).isCloseTo(0.6, within(1e-9));

        Population population = CampFixture.adults(50, 30);
        CampEnvironment crowded = new CampEnvironment(6000, 25, 0.6, 0.0, 0.7, 0.0, 0.7, 1.0, 1.0);
        Camp tight = new Camp(0, "Tight", 0, population, CampFixture.camp(population, ForageCapacity.none(), 10).stockpile(), crowded, ForageCapacity.none());
        system.update(0, List.of(tight));
        assertThat(population.humans().get(0).needs().get(Need.SHELTER)).isCloseTo(0.3, within(1e-9));
    }

    @Test
    void griefFromALostFamilyMemberFadesOverAYear() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 500);
        Human mourner = camp.population().humans().get(0);
        mourner.markFamilyLoss();

        system.update(0, List.of(camp));
        assertThat(mourner.needs().get(Need.FAMILY)).isCloseTo(1.0 - 0.5 * (1.0 - 1.0 / 360), within(1e-9));

        for (long day = 1; day < 180; day++) {
            system.update(day, List.of(camp));
        }
        assertThat(mourner.needs().get(Need.FAMILY)).isCloseTo(0.75, within(0.01));

        for (long day = 180; day < 400; day++) {
            system.update(day, List.of(camp));
        }
        assertThat(mourner.needs().get(Need.FAMILY)).isEqualTo(1.0);
    }

    @Test
    void childrenLeftWithoutAnAdultFeelAlone() {
        Population population = new Population();
        Household orphans = population.newHousehold();
        Human child = CampFixture.add(population, orphans, Sex.FEMALE, 6);
        Household family = population.newHousehold();
        Human adult = CampFixture.add(population, family, Sex.MALE, 30);
        Camp camp = CampFixture.camp(population, ForageCapacity.none(), 50);

        system.update(0, List.of(camp));

        assertThat(child.needs().get(Need.FAMILY)).isLessThanOrEqualTo(0.3);
        assertThat(adult.needs().get(Need.FAMILY)).isEqualTo(1.0);
    }

    @Test
    void theOtherNeedsComeFromTheCampEnvironment() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 10);
        system.update(0, List.of(camp));
        var needs = camp.population().humans().get(0).needs();
        assertThat(needs.get(Need.ORDER)).isEqualTo(0.7);
        assertThat(needs.get(Need.JOB_SECURITY)).isEqualTo(1.0);
        assertThat(needs.get(Need.PEACE)).isEqualTo(1.0);
        assertThat(needs.get(Need.COMMUNITY)).isEqualTo(0.5);
        assertThat(needs.get(Need.RIGHTS)).isEqualTo(0.7);
        assertThat(needs.get(Need.FAIRNESS)).isEqualTo(1.0);
    }

    @Test
    void anEmptyCampIsSkipped() {
        Population empty = new Population();
        Camp camp = CampFixture.camp(empty, ForageCapacity.none(), 0);
        camp.stockpile().add(Good.GRAIN, 5);
        system.update(0, List.of(camp));
        assertThat(camp.stockpile().get(Good.GRAIN)).isEqualTo(5);
    }
}
