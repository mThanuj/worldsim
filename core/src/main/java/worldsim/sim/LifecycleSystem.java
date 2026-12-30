package worldsim.sim;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Population;
import worldsim.people.Sex;
import worldsim.people.Traits;

/**
 * Monthly: illness and death, orphans taken in, marriages, births (spec 5.5). Migration needs
 * more than one settlement and arrives with the wanderers milestone.
 */
public final class LifecycleSystem implements SimSystem {

    static final double DISEASE_CHANCE = 0.02;
    /** Health below this makes a hungry person likely to die. */
    static final double STARVATION_HEALTH = 0.35;
    static final double MARRIAGE_CHANCE = 0.10;
    static final double BIRTH_CHANCE = 0.030;
    /** Days of food in the granary below which people postpone having children. */
    static final int SAFE_GRANARY_DAYS = 60;
    static final int MARRIAGE_MIN_AGE = 18;
    static final int MARRIAGE_MAX_AGE_GAP = 10;
    static final int FERTILE_FROM = 16;
    static final int FERTILE_UNTIL = 40;
    /** A married couple starts a new household instead of joining one this big. */
    static final int HOUSEHOLD_JOIN_LIMIT = 6;

    private final RandomGenerator rng;

    public LifecycleSystem(RandomGenerator rng) {
        this.rng = rng;
    }

    @Override
    public Cadence cadence() {
        return Cadence.MONTHLY;
    }

    @Override
    public void update(long day, List<Camp> camps) {
        for (Camp camp : camps) {
            deaths(day, camp);
            adoptOrphans(day, camp.population());
            marriages(day, camp);
            births(day, camp);
        }
    }

    /** Chance of dying in a year, by age and before the health adjustment. */
    static double annualMortality(int age) {
        double infant = age == 0 ? 0.12 : age < 5 ? 0.03 : 0.0;
        return 0.008 + 0.00012 * Math.exp(age / 11.0) + infant;
    }

    /** Converts a yearly chance into the equivalent monthly chance. */
    static double monthlyFromAnnual(double annual) {
        return 1.0 - Math.pow(1.0 - Math.min(0.99, annual), 1.0 / SimClock.MONTHS_PER_YEAR);
    }

    void deaths(long day, Camp camp) {
        Population population = camp.population();
        double capacity = camp.environment().shelterCapacity();
        double crowding = capacity <= 0 ? 0.0 : population.size() / capacity;
        double diseaseChance = DISEASE_CHANCE
                * (1.0 + 2.0 * Math.max(0.0, crowding - 0.8))
                * (1.0 - 0.7 * camp.environment().healerCoverage());
        boolean hungry = camp.foodSatisfaction() < 0.9;
        for (Human human : new ArrayList<>(population.humans())) {
            if (rng.nextDouble() < diseaseChance) {
                human.setHealth(human.health() - (0.15 + 0.20 * rng.nextDouble()));
            }
            int age = SimClock.ageYears(human.birthDay(), day);
            double natural = monthlyFromAnnual(annualMortality(age) * (1.0 + 2.5 * (1.0 - human.health())));
            double starvation = hungry && human.health() < STARVATION_HEALTH
                    ? 0.25 * (STARVATION_HEALTH - human.health()) / STARVATION_HEALTH
                    : 0.0;
            double roll = rng.nextDouble();
            if (roll < starvation) {
                die(camp, human, DeathCause.STARVATION);
            } else if (roll < starvation + (1.0 - starvation) * natural) {
                die(camp, human, DeathCause.NATURAL);
            }
        }
    }

    private static void die(Camp camp, Human human, DeathCause cause) {
        for (Human member : human.household().members()) {
            if (member != human) {
                member.markFamilyLoss();
            }
        }
        camp.population().remove(human);
        camp.ledger().recordDeath(cause);
    }

    /** Children left without an adult move in with the smallest household that has one. */
    static void adoptOrphans(long day, Population population) {
        for (Household household : new ArrayList<>(population.households())) {
            if (hasAdult(household, day)) {
                continue;
            }
            Household target = null;
            for (Household candidate : population.households()) {
                if (candidate != household
                        && hasAdult(candidate, day)
                        && (target == null || candidate.size() < target.size())) {
                    target = candidate;
                }
            }
            if (target != null) {
                for (Human child : new ArrayList<>(household.members())) {
                    population.moveTo(child, target);
                }
            }
        }
    }

    private static boolean hasAdult(Household household, long day) {
        for (Human member : household.members()) {
            if (LifeStage.isAdult(SimClock.ageYears(member.birthDay(), day))) {
                return true;
            }
        }
        return false;
    }

    void marriages(long day, Camp camp) {
        Population population = camp.population();
        List<Human> men = new ArrayList<>();
        List<Human> women = new ArrayList<>();
        for (Human human : population.humans()) {
            int age = SimClock.ageYears(human.birthDay(), day);
            if (human.spouse() != null || age < MARRIAGE_MIN_AGE) {
                continue;
            }
            if (human.sex() == Sex.MALE && age <= 60) {
                men.add(human);
            } else if (human.sex() == Sex.FEMALE && age <= 45) {
                women.add(human);
            }
        }
        for (Human man : men) {
            if (rng.nextDouble() >= MARRIAGE_CHANCE) {
                continue;
            }
            int manAge = SimClock.ageYears(man.birthDay(), day);
            List<Human> candidates = new ArrayList<>();
            for (Human woman : women) {
                int gap = Math.abs(manAge - SimClock.ageYears(woman.birthDay(), day));
                if (gap <= MARRIAGE_MAX_AGE_GAP && woman.household() != man.household()) {
                    candidates.add(woman);
                }
            }
            if (candidates.isEmpty()) {
                continue;
            }
            Human woman = candidates.get(rng.nextInt(candidates.size()));
            women.remove(woman);
            marry(population, man, woman);
            camp.ledger().recordMarriage();
        }
    }

    /** Births fall as food satisfaction drops from 0.9 to 0.5. */
    private static double satisfactionFactor(Camp camp) {
        return Math.max(0.0, Math.min(1.0, (camp.foodSatisfaction() - 0.5) / 0.4));
    }

    /** People hold off having children when the granary holds less than {@value #SAFE_GRANARY_DAYS} days of food. */
    private static double granaryFactor(long day, Camp camp) {
        double demand = 0;
        for (Human human : camp.population().humans()) {
            demand += LifeStage.foodNeed(SimClock.ageYears(human.birthDay(), day));
        }
        if (demand <= 0) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, camp.stockpile().foodValue() / demand / SAFE_GRANARY_DAYS));
    }

    private static void marry(Population population, Human man, Human woman) {
        man.marry(woman);
        if (man.household().size() >= HOUSEHOLD_JOIN_LIMIT) {
            Household home = population.newHousehold();
            population.moveTo(man, home);
            population.moveTo(woman, home);
        } else {
            population.moveTo(woman, man.household());
        }
    }

    void births(long day, Camp camp) {
        double foodFactor = Math.min(satisfactionFactor(camp), granaryFactor(day, camp));
        for (Human woman : new ArrayList<>(camp.population().humans())) {
            if (woman.sex() != Sex.FEMALE || woman.spouse() == null) {
                continue;
            }
            int age = SimClock.ageYears(woman.birthDay(), day);
            if (age < FERTILE_FROM || age > FERTILE_UNTIL) {
                continue;
            }
            double chance = BIRTH_CHANCE * foodFactor * (0.6 + 0.4 * woman.happiness()) * (age > 35 ? 0.5 : 1.0);
            if (rng.nextDouble() < chance) {
                Sex sex = rng.nextBoolean() ? Sex.FEMALE : Sex.MALE;
                camp.population().addHuman(sex, day, Traits.random(rng), woman.household());
                camp.ledger().recordBirth();
            }
        }
    }
}
