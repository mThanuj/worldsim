package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.people.Household;
import worldsim.people.Population;
import worldsim.people.Sex;

class ForagingSystemTest {

    private final ForagingSystem system = new ForagingSystem();

    private double foodGathered(Population population, ForageCapacity capacity) {
        Camp camp = CampFixture.camp(population, capacity, 0);
        system.update(0, List.of(camp));
        return camp.stockpile().foodValue();
    }

    @Test
    void runsEveryDay() {
        assertThat(system.cadence()).isEqualTo(Cadence.DAILY);
    }

    @Test
    void outputFollowsTheSaturationFormulaAndSplitsIntoGrainAndFish() {
        Camp camp = CampFixture.camp(CampFixture.adults(10, 30), new ForageCapacity(40, 10), 0);

        system.update(0, List.of(camp));

        double food = 50 * Math.tanh(10 * ForagingSystem.BASE_YIELD / 50);
        assertThat(camp.stockpile().get(Good.GRAIN)).isCloseTo(food * 0.8, within(1e-9));
        assertThat(camp.stockpile().get(Good.FISH)).isCloseTo(food * 0.2 / 1.2, within(1e-9));
        assertThat(camp.stockpile().foodValue()).isCloseTo(food, within(1e-9));
    }

    @Test
    void moreWorkersGatherMoreButWithDiminishingReturns() {
        ForageCapacity land = new ForageCapacity(40, 10);
        double ten = foodGathered(CampFixture.adults(10, 30), land);
        double twenty = foodGathered(CampFixture.adults(20, 30), land);
        double thirty = foodGathered(CampFixture.adults(30, 30), land);
        assertThat(twenty).isGreaterThan(ten);
        assertThat(thirty).isGreaterThan(twenty);
        assertThat(twenty - ten).isGreaterThan(thirty - twenty);
        assertThat(twenty).isLessThan(2 * ten);
        assertThat(thirty).isLessThan(50.0);
    }

    @Test
    void childrenDoNotWorkAndTheOldWorkHalf() {
        ForageCapacity land = new ForageCapacity(40, 10);
        assertThat(foodGathered(CampFixture.adults(10, 8), land)).isZero();
        double elders = foodGathered(CampFixture.adults(10, 70), land);
        assertThat(elders).isCloseTo(50 * Math.tanh(5 * ForagingSystem.BASE_YIELD / 50), within(1e-9));
    }

    @Test
    void weakPeopleWorkLess() {
        Population weak = CampFixture.adults(10, 30);
        weak.humans().forEach(h -> h.setHealth(0.0));
        assertThat(foodGathered(weak, new ForageCapacity(40, 10)))
                .isCloseTo(50 * Math.tanh(5 * ForagingSystem.BASE_YIELD / 50), within(1e-9));
    }

    @Test
    void landWithoutFoodGivesNothing() {
        assertThat(foodGathered(CampFixture.adults(10, 30), ForageCapacity.none())).isZero();
    }

    @Test
    void foodBeyondTheStorageLimitIsLost() {
        Population population = new Population();
        Household home = population.newHousehold();
        for (int i = 0; i < 30; i++) {
            CampFixture.add(population, home, Sex.MALE, 30);
        }
        Camp camp = CampFixture.camp(population, new ForageCapacity(150, 50), 0);
        for (long day = 0; day < 400; day++) {
            system.update(day, List.of(camp));
        }
        assertThat(camp.stockpile().foodValue()).isCloseTo(camp.environment().foodStorage(), within(1e-6));
    }
}
