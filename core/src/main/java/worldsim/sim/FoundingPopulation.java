package worldsim.sim;

import java.util.random.RandomGenerator;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Population;
import worldsim.people.Sex;
import worldsim.people.Traits;

/**
 * Creates the people a founding nation starts with: mostly couples with up to three children,
 * plus some single adults, about one household for every four people.
 */
public final class FoundingPopulation {

    private FoundingPopulation() {}

    public static Population create(RandomGenerator rng, int size) {
        if (size < 2) {
            throw new IllegalArgumentException("a founding population needs at least 2 people, was " + size);
        }
        Population population = new Population();
        int remaining = size;
        while (remaining > 0) {
            double roll = rng.nextDouble();
            if (remaining >= 2 && roll < 0.70) {
                remaining -= family(population, rng, remaining);
            } else if (remaining >= 2 && roll < 0.85) {
                remaining -= twoAdults(population, rng);
            } else {
                remaining -= single(population, rng);
            }
        }
        return population;
    }

    private static int family(Population population, RandomGenerator rng, int remaining) {
        int children = rng.nextInt(Math.min(3, remaining - 2) + 1);
        int manAge = 20 + rng.nextInt(21);
        int womanAge = Math.max(18, Math.min(40, manAge - 4 + rng.nextInt(9)));
        Household household = population.newHousehold();
        Human man = add(population, rng, Sex.MALE, manAge, household);
        Human woman = add(population, rng, Sex.FEMALE, womanAge, household);
        man.marry(woman);
        for (int c = 0; c < children; c++) {
            int age = rng.nextInt(Math.max(1, Math.min(15, womanAge - 15)));
            add(population, rng, randomSex(rng), age, household);
        }
        return 2 + children;
    }

    private static int twoAdults(Population population, RandomGenerator rng) {
        Household household = population.newHousehold();
        add(population, rng, randomSex(rng), 18 + rng.nextInt(28), household);
        add(population, rng, randomSex(rng), 18 + rng.nextInt(28), household);
        return 2;
    }

    private static int single(Population population, RandomGenerator rng) {
        Household household = population.newHousehold();
        int age = rng.nextDouble() < 0.08 ? 56 + rng.nextInt(15) : 18 + rng.nextInt(38);
        add(population, rng, randomSex(rng), age, household);
        return 1;
    }

    private static Human add(Population population, RandomGenerator rng, Sex sex, int age, Household household) {
        long birthDay = -((long) age * SimClock.DAYS_PER_YEAR) - rng.nextInt(SimClock.DAYS_PER_YEAR);
        return population.addHuman(sex, birthDay, Traits.random(rng), household);
    }

    private static Sex randomSex(RandomGenerator rng) {
        return rng.nextBoolean() ? Sex.FEMALE : Sex.MALE;
    }
}
