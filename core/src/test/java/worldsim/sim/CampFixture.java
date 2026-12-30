package worldsim.sim;

import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.economy.Stockpile;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Population;
import worldsim.people.Sex;
import worldsim.people.Traits;
import worldsim.world.gen.RngStreams;

/** Builds camps for system tests. */
final class CampFixture {

    static final Traits NEUTRAL = new Traits(0.5, 0.5, 0.5);

    private CampFixture() {}

    /** A 50-person founding camp with the given wild food and a store of {@code foodDays} days of food. */
    static Camp camp(long seed, ForageCapacity forage, double foodDays) {
        Population population = FoundingPopulation.create(RngStreams.stream(seed, "fixture"), 50);
        return camp(population, forage, foodDays);
    }

    static Camp camp(Population population, ForageCapacity forage, double foodDays) {
        Stockpile stockpile = new Stockpile();
        stockpile.add(Good.GRAIN, dailyDemand(population, 0) * foodDays);
        return new Camp(0, "Testville", 0, population, stockpile, CampEnvironment.founding(), forage);
    }

    /** Food units the population eats per day on the given day. */
    static double dailyDemand(Population population, long day) {
        double demand = 0;
        for (Human human : population.humans()) {
            demand += LifeStage.foodNeed(SimClock.ageYears(human.birthDay(), day));
        }
        return demand;
    }

    /** Adds a human of the given age (on day 0) to the household. */
    static Human add(Population population, Household household, Sex sex, int age) {
        return population.addHuman(sex, -((long) age * SimClock.DAYS_PER_YEAR), NEUTRAL, household);
    }

    /** A population of {@code count} unrelated adults of the given age, one household each. */
    static Population adults(int count, int age) {
        Population population = new Population();
        for (int i = 0; i < count; i++) {
            add(population, population.newHousehold(), i % 2 == 0 ? Sex.FEMALE : Sex.MALE, age);
        }
        return population;
    }
}
