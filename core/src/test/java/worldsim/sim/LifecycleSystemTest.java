package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Population;
import worldsim.people.Sex;

class LifecycleSystemTest {

    /** Plenty of room and a healer, so disease and crowding stay out of the way. */
    private static final CampEnvironment SPACIOUS = new CampEnvironment(1_000_000, 1_000_000, 0.6, 1.0, 0.7, 0.0, 0.7, 1.0, 1.0);

    private static LifecycleSystem system(long seed) {
        return new LifecycleSystem(new SplittableRandom(seed));
    }

    private static Camp camp(Population population, double foodDays) {
        Camp base = CampFixture.camp(population, ForageCapacity.none(), foodDays);
        return new Camp(0, "Testville", 0, population, base.stockpile(), SPACIOUS, ForageCapacity.none());
    }

    @Test
    void runsMonthly() {
        assertThat(system(1).cadence()).isEqualTo(Cadence.MONTHLY);
    }

    @Test
    void mortalityIsHighForInfantsLowInYouthAndRisesSteeplyInOldAge() {
        assertThat(LifecycleSystem.annualMortality(0)).isGreaterThan(LifecycleSystem.annualMortality(2));
        assertThat(LifecycleSystem.annualMortality(2)).isGreaterThan(LifecycleSystem.annualMortality(10));
        assertThat(LifecycleSystem.annualMortality(30)).isLessThan(LifecycleSystem.annualMortality(60));
        assertThat(LifecycleSystem.annualMortality(60)).isLessThan(LifecycleSystem.annualMortality(80));
        assertThat(LifecycleSystem.annualMortality(90)).isCloseTo(0.438, within(0.01));
    }

    @Test
    void monthlyChanceMatchesTheYearlyChance() {
        double monthly = LifecycleSystem.monthlyFromAnnual(0.12);
        assertThat(monthly).isBetween(0.0100, 0.0110);
        assertThat(1 - Math.pow(1 - monthly, 12)).isCloseTo(0.12, within(1e-9));
        assertThat(LifecycleSystem.monthlyFromAnnual(5.0)).isCloseTo(1 - Math.pow(0.01, 1.0 / 12), within(1e-9));
    }

    @Test
    void oldPeopleDieAtTheExpectedMonthlyRate() {
        Camp camp = camp(CampFixture.adults(2000, 90), 100);
        system(7).deaths(0, camp);
        long deaths = camp.ledger().totalDeaths();
        assertThat(deaths).isBetween(55L, 130L);
        assertThat(camp.population().size()).isEqualTo(2000 - (int) deaths);
        assertThat(camp.ledger().history()).isEmpty();
    }

    @Test
    void hungryAndWeakPeopleDieOfStarvation() {
        Population population = CampFixture.adults(2000, 30);
        population.humans().forEach(h -> h.setHealth(0.1));
        Camp camp = camp(population, 0);
        camp.setFoodSatisfaction(0.2);

        system(7).deaths(0, camp);

        // 25% * (0.35 - 0.1) / 0.35 = 17.9% of 2000 people
        camp.closeYear(1, 0);
        assertThat(camp.ledger().history().get(0).starvationDeaths()).isBetween(280, 430);
    }

    @Test
    void wellFedWeakPeopleDoNotStarve() {
        Population population = CampFixture.adults(2000, 30);
        population.humans().forEach(h -> h.setHealth(0.1));
        Camp camp = camp(population, 100);
        camp.setFoodSatisfaction(1.0);

        system(7).deaths(0, camp);

        camp.closeYear(1, 0);
        assertThat(camp.ledger().history().get(0).starvationDeaths()).isZero();
    }

    @Test
    void aDeathMarksGriefInTheRestOfTheHousehold() {
        Population population = new Population();
        for (int h = 0; h < 400; h++) {
            Household household = population.newHousehold();
            for (int m = 0; m < 3; m++) {
                CampFixture.add(population, household, m % 2 == 0 ? Sex.FEMALE : Sex.MALE, 85);
            }
        }
        Camp camp = camp(population, 100);

        system(3).deaths(0, camp);

        int mourning = 0;
        for (Household household : population.households()) {
            boolean lostSomeone = household.size() < 3;
            for (Human member : household.members()) {
                if (lostSomeone) {
                    assertThat(member.daysSinceFamilyLoss()).isZero();
                    mourning++;
                } else {
                    assertThat(member.daysSinceFamilyLoss()).isEqualTo(Human.NO_RECENT_LOSS);
                }
            }
        }
        assertThat(mourning).as("some households lost someone and mourn").isGreaterThan(0);
    }

    @Test
    void orphanedChildrenMoveInWithTheSmallestHouseholdThatHasAnAdult() {
        Population population = new Population();
        Household big = population.newHousehold();
        CampFixture.add(population, big, Sex.FEMALE, 30);
        CampFixture.add(population, big, Sex.MALE, 32);
        CampFixture.add(population, big, Sex.FEMALE, 5);
        Household small = population.newHousehold();
        CampFixture.add(population, small, Sex.MALE, 40);
        Household orphans = population.newHousehold();
        Human a = CampFixture.add(population, orphans, Sex.FEMALE, 4);
        Human b = CampFixture.add(population, orphans, Sex.MALE, 7);

        LifecycleSystem.adoptOrphans(0, population);

        assertThat(a.household()).isSameAs(small);
        assertThat(b.household()).isSameAs(small);
        assertThat(small.size()).isEqualTo(3);
        assertThat(population.households()).containsExactly(big, small);
    }

    @Test
    void orphansWithNobodyToTakeThemInStayWhereTheyAre() {
        Population population = new Population();
        Household orphans = population.newHousehold();
        Human child = CampFixture.add(population, orphans, Sex.FEMALE, 4);

        LifecycleSystem.adoptOrphans(0, population);

        assertThat(child.household()).isSameAs(orphans);
    }

    @Test
    void singlesOfSimilarAgeFromDifferentHouseholdsMarry() {
        Population population = new Population();
        for (int i = 0; i < 300; i++) {
            CampFixture.add(population, population.newHousehold(), Sex.MALE, 30);
            CampFixture.add(population, population.newHousehold(), Sex.FEMALE, 28);
        }
        Camp camp = camp(population, 100);

        system(5).marriages(0, camp);

        camp.closeYear(1, 0);
        int marriages = camp.ledger().history().get(0).marriages();
        assertThat(marriages).isBetween(15, 50);
        int married = 0;
        for (Human human : population.humans()) {
            Human spouse = human.spouse();
            if (spouse != null) {
                married++;
                assertThat(spouse.spouse()).isSameAs(human);
                assertThat(spouse.household()).isSameAs(human.household());
                assertThat(spouse.sex()).isNotEqualTo(human.sex());
            }
        }
        assertThat(married).isEqualTo(2 * marriages);
        assertThat(population.size()).isEqualTo(600);
        assertThat(population.households()).hasSize(600 - marriages);
    }

    @Test
    void tooYoungOrTooOldPeopleDoNotMarry() {
        Population population = new Population();
        for (int i = 0; i < 300; i++) {
            CampFixture.add(population, population.newHousehold(), Sex.MALE, 17);
            CampFixture.add(population, population.newHousehold(), Sex.FEMALE, 60);
        }
        Camp camp = camp(population, 100);
        system(5).marriages(0, camp);
        camp.closeYear(1, 0);
        assertThat(camp.ledger().history().get(0).marriages()).isZero();
    }

    @Test
    void aCrowdedHouseholdDoesNotTakeInTheNewCouple() {
        Population population = new Population();
        List<Human> men = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            Household crowded = population.newHousehold();
            men.add(CampFixture.add(population, crowded, Sex.MALE, 28));
            for (int c = 0; c < 5; c++) {
                CampFixture.add(population, crowded, Sex.FEMALE, 6);
            }
            CampFixture.add(population, population.newHousehold(), Sex.FEMALE, 27);
        }
        Camp camp = camp(population, 100);

        system(2).marriages(0, camp);

        int couples = 0;
        for (Human man : men) {
            if (man.spouse() != null) {
                couples++;
                assertThat(man.household().size()).isEqualTo(2);
                assertThat(man.household()).isSameAs(man.spouse().household());
            }
        }
        assertThat(couples).isGreaterThan(0);
    }

    private static Population couples(int count, int womanAge) {
        Population population = new Population();
        for (int i = 0; i < count; i++) {
            Household home = population.newHousehold();
            Human wife = CampFixture.add(population, home, Sex.FEMALE, womanAge);
            Human husband = CampFixture.add(population, home, Sex.MALE, womanAge + 2);
            husband.marry(wife);
        }
        return population;
    }

    private static int birthsFor(Population population, double foodDays, double satisfaction, long seed) {
        Camp camp = camp(population, foodDays);
        camp.setFoodSatisfaction(satisfaction);
        system(seed).births(0, camp);
        camp.closeYear(1, 0);
        return camp.ledger().history().get(0).births();
    }

    @Test
    void marriedFertileWomenHaveBabiesInTheirOwnHousehold() {
        Population population = couples(400, 25);
        Camp camp = camp(population, 100);
        camp.setFoodSatisfaction(1.0);

        system(11).births(0, camp);

        // 400 * 0.03 * (0.6 + 0.4 * 0.75) = 10.8 expected
        int births = (int) camp.ledger().totalBirths();
        assertThat(births).isBetween(3, 22);
        assertThat(population.size()).isEqualTo(800 + births);
        int newborns = 0;
        for (Human human : population.humans()) {
            if (SimClock.ageYears(human.birthDay(), 0) == 0 && human.id() >= 800) {
                newborns++;
                assertThat(human.household().members()).anyMatch(m -> m.sex() == Sex.FEMALE && m.spouse() != null);
            }
        }
        assertThat(newborns).isEqualTo(births);
    }

    @Test
    void noBabiesInAFamineOrWithAnEmptyGranary() {
        assertThat(birthsFor(couples(400, 25), 100, 0.4, 11)).isZero();
        assertThat(birthsFor(couples(400, 25), 0, 1.0, 11)).isZero();
    }

    @Test
    void olderWomenAreLessFertileAndWomenPastFortyHaveNoBabies() {
        int young = birthsFor(couples(1500, 25), 100, 1.0, 4);
        int older = birthsFor(couples(1500, 38), 100, 1.0, 4);
        int past = birthsFor(couples(1500, 41), 100, 1.0, 4);
        assertThat(young).isGreaterThan((int) (older * 1.4));
        assertThat(older).isGreaterThan(0);
        assertThat(past).isZero();
    }

    @Test
    void unmarriedWomenHaveNoBabies() {
        Population population = CampFixture.adults(1000, 25);
        assertThat(birthsFor(population, 100, 1.0, 4)).isZero();
    }

    @Test
    void theWholeMonthlyStepKeepsPopulationAccountingConsistent() {
        Camp camp = camp(couples(100, 25), 100);
        camp.setFoodSatisfaction(1.0);
        LifecycleSystem lifecycle = system(21);
        for (int month = 1; month <= 24; month++) {
            lifecycle.update(month * 30L - 1, List.of(camp));
        }
        long expected = camp.startingPopulation() + camp.ledger().totalBirths() - camp.ledger().totalDeaths();
        assertThat(camp.population().size()).isEqualTo((int) expected);
        Map<Integer, Integer> seen = new HashMap<>();
        camp.population().humans().forEach(h -> seen.merge(h.id(), 1, Integer::sum));
        assertThat(seen.values()).allMatch(count -> count == 1);
    }
}
