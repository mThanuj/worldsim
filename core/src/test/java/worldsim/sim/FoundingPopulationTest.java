package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Population;
import worldsim.people.Sex;

class FoundingPopulationTest {

    @Test
    void createsExactlyTheRequestedNumberOfPeopleInRoughlyFourPerHousehold() {
        for (long seed = 1; seed <= 20; seed++) {
            Population population = FoundingPopulation.create(new SplittableRandom(seed), 50);
            assertThat(population.size()).isEqualTo(50);
            assertThat(population.households().size()).isBetween(9, 22);
            int members = population.households().stream().mapToInt(Household::size).sum();
            assertThat(members).isEqualTo(50);
        }
    }

    @Test
    void hasAdultsChildrenAndMarriedCouplesWhoShareAHousehold() {
        Population population = FoundingPopulation.create(new SplittableRandom(3), 50);
        int adults = 0;
        int children = 0;
        int couples = 0;
        for (Human human : population.humans()) {
            int age = SimClock.ageYears(human.birthDay(), 0);
            if (LifeStage.isAdult(age)) {
                adults++;
            } else {
                children++;
            }
            Human spouse = human.spouse();
            if (spouse != null) {
                assertThat(spouse.spouse()).isSameAs(human);
                assertThat(spouse.household()).isSameAs(human.household());
                assertThat(spouse.sex()).isNotEqualTo(human.sex());
                if (human.sex() == Sex.MALE) {
                    couples++;
                }
            }
        }
        assertThat(adults).isGreaterThan(20);
        assertThat(children).isGreaterThan(3);
        assertThat(couples).isGreaterThanOrEqualTo(3);
    }

    @Test
    void everyChildHasAnAdultInTheHousehold() {
        for (long seed = 1; seed <= 20; seed++) {
            Population population = FoundingPopulation.create(new SplittableRandom(seed), 50);
            for (Household household : population.households()) {
                boolean hasAdult = household.members().stream()
                        .anyMatch(m -> LifeStage.isAdult(SimClock.ageYears(m.birthDay(), 0)));
                assertThat(hasAdult).as("seed %d household %d", seed, household.id()).isTrue();
            }
        }
    }

    @Test
    void sameSeedGivesSamePeople() {
        Population a = FoundingPopulation.create(new SplittableRandom(8), 50);
        Population b = FoundingPopulation.create(new SplittableRandom(8), 50);
        for (int i = 0; i < 50; i++) {
            assertThat(a.humans().get(i).birthDay()).isEqualTo(b.humans().get(i).birthDay());
            assertThat(a.humans().get(i).traits()).isEqualTo(b.humans().get(i).traits());
            assertThat(a.humans().get(i).household().id()).isEqualTo(b.humans().get(i).household().id());
        }
    }

    @Test
    void rejectsPopulationsTooSmallToStart() {
        assertThatThrownBy(() -> FoundingPopulation.create(new SplittableRandom(1), 1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
