package worldsim.sim;

import java.util.List;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.people.Human;

/**
 * Daily: everyone able to work forages the province's wild land (spec 6.6, communal phase).
 * Output saturates smoothly toward the province's {@link ForageCapacity} as more labour is added.
 */
public final class ForagingSystem implements SimSystem {

    /** Food units one full-time forager would gather per day on unlimited land. */
    static final double BASE_YIELD = 2.0;

    @Override
    public Cadence cadence() {
        return Cadence.DAILY;
    }

    @Override
    public void update(long day, List<Camp> camps) {
        for (Camp camp : camps) {
            ForageCapacity capacity = camp.forage();
            if (capacity.total() <= 0) {
                continue;
            }
            double labour = 0;
            for (Human human : camp.population().humans()) {
                int age = SimClock.ageYears(human.birthDay(), day);
                labour += LifeStage.workCapacity(age) * (0.5 + 0.5 * human.health());
            }
            double food = capacity.total() * Math.tanh(labour * BASE_YIELD / capacity.total());
            double grainFood = food * capacity.grain() / capacity.total();
            double fishFood = food * capacity.fish() / capacity.total();
            camp.stockpile().add(Good.GRAIN, grainFood / Good.GRAIN.foodValue());
            camp.stockpile().add(Good.FISH, fishFood / Good.FISH.foodValue());
            camp.stockpile().trimFood(camp.environment().foodStorage());
        }
    }
}
