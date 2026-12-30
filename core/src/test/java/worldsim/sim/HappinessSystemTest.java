package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.people.HappinessModel;
import worldsim.people.Human;
import worldsim.people.Need;
import worldsim.people.Population;

class HappinessSystemTest {

    private final NeedsSystem needs = new NeedsSystem();
    private final HappinessSystem system = new HappinessSystem();

    private static double meanHappiness(Camp camp) {
        return camp.population().humans().stream().mapToDouble(Human::happiness).average().orElse(0);
    }

    @Test
    void runsEveryDay() {
        assertThat(system.cadence()).isEqualTo(Cadence.DAILY);
    }

    @Test
    void expectationAndHappinessFollowTheSpecFormulas() {
        Population population = CampFixture.adults(1, 30);
        Human human = population.humans().get(0);
        human.needs().set(Need.FOOD, 0.8);
        Camp camp = CampFixture.camp(population, ForageCapacity.none(), 0);
        double wellbeing = HappinessModel.wellbeing(human.needs(), human.weights());
        double expectation = HappinessModel.nextExpectation(human.expectation(), wellbeing);

        system.update(0, List.of(camp));

        assertThat(human.expectation()).isCloseTo(expectation, within(1e-12));
        assertThat(human.happiness()).isCloseTo(HappinessModel.happiness(wellbeing, expectation), within(1e-12));
    }

    @Test
    void approvalOnlyMovesOnTheWeeklyTick() {
        Population population = CampFixture.adults(1, 30);
        Human human = population.humans().get(0);
        Camp camp = CampFixture.camp(population, ForageCapacity.none(), 0);
        double start = human.approval();

        system.update(0, List.of(camp));
        assertThat(human.approval()).isEqualTo(start);

        system.update(6, List.of(camp));
        assertThat(human.approval()).isCloseTo(HappinessModel.nextApproval(start, human.happiness()), within(1e-12));
    }

    @Test
    void aSettledWellFedCampIsContent() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 600);
        for (long day = 0; day < 500; day++) {
            needs.update(day, List.of(camp));
            system.update(day, List.of(camp));
        }
        assertThat(meanHappiness(camp)).isBetween(0.70, 0.85);
        for (Human human : camp.population().humans()) {
            assertThat(human.happiness()).isBetween(0.6, 0.9);
            assertThat(human.approval()).isBetween(0.6, 0.9);
        }
    }

    @Test
    void aSuddenCutHurtsMoreThanNeverHavingHadIt() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 600);
        for (long day = 0; day < 400; day++) {
            needs.update(day, List.of(camp));
            system.update(day, List.of(camp));
        }
        double settled = meanHappiness(camp);

        camp.stockpile().remove(Good.GRAIN, camp.stockpile().get(Good.GRAIN));
        for (long day = 400; day < 410; day++) {
            needs.update(day, List.of(camp));
            system.update(day, List.of(camp));
        }

        assertThat(meanHappiness(camp)).isLessThan(settled - 0.1);
    }

    @Test
    void aHungryCampIsLessHappyThanAFedOne() {
        Camp fed = CampFixture.camp(1, ForageCapacity.none(), 600);
        Camp hungry = CampFixture.camp(1, ForageCapacity.none(), 0);
        for (long day = 0; day < 60; day++) {
            needs.update(day, List.of(fed, hungry));
            system.update(day, List.of(fed, hungry));
        }
        assertThat(meanHappiness(fed)).isGreaterThan(meanHappiness(hungry) + 0.15);
    }
}
