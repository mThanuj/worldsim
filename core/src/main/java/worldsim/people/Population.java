package worldsim.people;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * All living humans of one community and their households. Humans and households are kept in
 * ascending id order, which makes every iteration (and so every simulation outcome) deterministic.
 */
public final class Population {

    private final List<Human> humans = new ArrayList<>();
    private final List<Household> households = new ArrayList<>();
    private int nextHumanId;
    private int nextHouseholdId;

    public Household newHousehold() {
        Household household = new Household(nextHouseholdId++);
        households.add(household);
        return household;
    }

    public Human addHuman(Sex sex, long birthDay, Traits traits, Household household) {
        Human human = new Human(nextHumanId++, sex, birthDay, traits, household);
        household.add(human);
        humans.add(human);
        return human;
    }

    /** Moves a human to another household; the old household disappears if it becomes empty. */
    public void moveTo(Human human, Household target) {
        Household old = human.household();
        if (old == target) {
            return;
        }
        old.remove(human);
        if (old.size() == 0) {
            households.remove(old);
        }
        target.add(human);
        human.setHousehold(target);
    }

    /** Removes a dead human. The spouse becomes single; an emptied household disappears. */
    public void remove(Human human) {
        Household household = human.household();
        household.remove(human);
        if (household.size() == 0) {
            households.remove(household);
        }
        humans.remove(human);
        Human spouse = human.spouse();
        if (spouse != null) {
            spouse.clearSpouse();
            human.clearSpouse();
        }
    }

    /** Living humans in ascending id order. */
    public List<Human> humans() {
        return Collections.unmodifiableList(humans);
    }

    /** Households in ascending id order. */
    public List<Household> households() {
        return Collections.unmodifiableList(households);
    }

    public int size() {
        return humans.size();
    }
}
