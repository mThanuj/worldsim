package worldsim.sim;

import java.util.List;
import worldsim.economy.Stockpile;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Need;
import worldsim.people.Needs;

/**
 * Daily: everyone eats from the shared stockpile (pro rata when food is short), health reacts to
 * hunger, and every human's need scores are recomputed (spec 3.2 step 2, spec 5.2).
 */
public final class NeedsSystem implements SimSystem {

    /** Food satisfaction at or above this counts as fully fed. */
    static final double FULL_FOOD = 0.9;
    /** How fast health falls toward a lower target, per day. */
    static final double HEALTH_FALL_RATE = 0.03;
    /** How fast health recovers toward a higher target, per day. */
    static final double HEALTH_RISE_RATE = 0.01;
    /** Extra daily recovery rate at full healer coverage. */
    static final double HEALER_RISE_RATE = 0.02;
    /** Days over which grief for a lost family member fades. */
    static final double GRIEF_DAYS = 360.0;

    @Override
    public Cadence cadence() {
        return Cadence.DAILY;
    }

    @Override
    public void update(long day, List<Camp> camps) {
        for (Camp camp : camps) {
            updateCamp(day, camp);
        }
    }

    private void updateCamp(long day, Camp camp) {
        List<Human> humans = camp.population().humans();
        if (humans.isEmpty()) {
            return;
        }
        double demand = 0;
        for (Human human : humans) {
            demand += LifeStage.foodNeed(SimClock.ageYears(human.birthDay(), day));
        }
        Stockpile stockpile = camp.stockpile();
        double eaten = stockpile.consumeFood(demand);
        double satisfaction = demand <= 0 ? 1.0 : Math.min(1.0, eaten / demand);
        camp.setFoodSatisfaction(satisfaction);
        camp.ledger().recordFoodDay(satisfaction);

        CampEnvironment env = camp.environment();
        double housed = env.shelterCapacity() <= 0 ? 0.0 : Math.min(1.0, env.shelterCapacity() / humans.size());
        double shelter = env.shelterQuality() * housed;
        double community = 0.5 + 0.5 * env.amenityCoverage();

        for (Household household : camp.population().households()) {
            boolean hasAdult = false;
            for (Human member : household.members()) {
                hasAdult |= LifeStage.isAdult(SimClock.ageYears(member.birthDay(), day));
            }
            for (Human human : household.members()) {
                int age = SimClock.ageYears(human.birthDay(), day);
                updateHealth(human, age, satisfaction, env.healerCoverage());
                human.tickFamilyLoss();
                Needs needs = human.needs();
                needs.set(Need.FOOD, satisfaction);
                needs.set(Need.SHELTER, shelter);
                needs.set(Need.HEALTH, human.health());
                needs.set(Need.ORDER, env.orderLevel());
                needs.set(Need.JOB_SECURITY, 1.0); // everyone forages; jobs and unemployment arrive with buildings
                needs.set(Need.PEACE, env.peaceLevel());
                needs.set(Need.FAMILY, familyScore(human, hasAdult));
                needs.set(Need.COMMUNITY, community);
                needs.set(Need.RIGHTS, env.rightsLevel());
                needs.set(Need.FAIRNESS, env.fairnessLevel());
            }
        }
    }

    /**
     * Health moves toward a target set by how well fed the camp is: the age cap when fully fed,
     * and the cap times (satisfaction / 0.9) squared when short of food.
     */
    private static void updateHealth(Human human, int age, double satisfaction, double healerCoverage) {
        double target = LifeStage.healthCap(age);
        if (satisfaction < FULL_FOOD) {
            double ratio = satisfaction / FULL_FOOD;
            target *= ratio * ratio;
        }
        double health = human.health();
        double rate = target < health ? HEALTH_FALL_RATE : HEALTH_RISE_RATE + HEALER_RISE_RATE * healerCoverage;
        human.setHealth(health + rate * (target - health));
    }

    /** Family is full unless someone in the household died recently, and poor for a child with no adult at home. */
    private static double familyScore(Human human, boolean householdHasAdult) {
        double score = 1.0;
        if (human.daysSinceFamilyLoss() < GRIEF_DAYS) {
            score -= 0.5 * (1.0 - human.daysSinceFamilyLoss() / GRIEF_DAYS);
        }
        if (!householdHasAdult) {
            score = Math.min(score, 0.3);
        }
        return score;
    }
}
