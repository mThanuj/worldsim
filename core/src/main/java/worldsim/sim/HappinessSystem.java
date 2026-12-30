package worldsim.sim;

import java.util.List;
import worldsim.people.HappinessModel;
import worldsim.people.Human;

/**
 * Daily: wellbeing, expectation and happiness from the need scores (spec 5.3). Weekly: approval of
 * the ruler follows happiness (spec 5.4).
 */
public final class HappinessSystem implements SimSystem {

    @Override
    public Cadence cadence() {
        return Cadence.DAILY;
    }

    @Override
    public void update(long day, List<Camp> camps) {
        boolean weekly = Cadence.WEEKLY.isDue(day);
        for (Camp camp : camps) {
            for (Human human : camp.population().humans()) {
                double wellbeing = HappinessModel.wellbeing(human.needs(), human.weights());
                double expectation = HappinessModel.nextExpectation(human.expectation(), wellbeing);
                human.setExpectation(expectation);
                human.setHappiness(HappinessModel.happiness(wellbeing, expectation));
                if (weekly) {
                    // No enemy-caused hardship exists yet, so all of happiness is attributed to the ruler.
                    human.setApproval(HappinessModel.nextApproval(human.approval(), human.happiness()));
                }
            }
        }
    }
}
