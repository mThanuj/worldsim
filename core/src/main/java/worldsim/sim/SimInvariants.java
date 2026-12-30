package worldsim.sim;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import worldsim.economy.Good;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Need;

/**
 * Consistency checks that must hold at all times (spec 13). Returns a list of violations; an
 * empty list means the simulation is consistent.
 */
public final class SimInvariants {

    private SimInvariants() {}

    public static List<String> check(Simulation simulation) {
        List<String> problems = new ArrayList<>();
        for (Camp camp : simulation.camps()) {
            checkCamp(camp, problems);
        }
        return problems;
    }

    private static void checkCamp(Camp camp, List<String> problems) {
        String who = camp.name() + ": ";
        List<Human> humans = camp.population().humans();

        Set<Integer> ids = new HashSet<>();
        int previousId = -1;
        for (Human human : humans) {
            if (human.id() <= previousId) {
                problems.add(who + "humans are not in ascending id order at " + human.id());
            }
            previousId = human.id();
            ids.add(human.id());
            if (human.household() == null || !human.household().members().contains(human)) {
                problems.add(who + "human " + human.id() + " is not a member of its own household");
            }
            checkHuman(who, human, problems);
        }
        if (ids.size() != humans.size()) {
            problems.add(who + "duplicate human ids");
        }

        int members = 0;
        for (Household household : camp.population().households()) {
            members += household.size();
            if (household.size() == 0) {
                problems.add(who + "household " + household.id() + " is empty");
            }
            for (Human member : household.members()) {
                if (member.household() != household) {
                    problems.add(who + "human " + member.id() + " listed in household " + household.id()
                            + " but points elsewhere");
                }
            }
        }
        if (members != humans.size()) {
            problems.add(who + "households hold " + members + " people but the population is " + humans.size());
        }

        for (Good good : Good.values()) {
            double amount = camp.stockpile().get(good);
            if (!(amount >= 0.0) || Double.isInfinite(amount)) {
                problems.add(who + "stockpile of " + good + " is " + amount);
            }
        }
        if (!(camp.foodSatisfaction() >= 0.0 && camp.foodSatisfaction() <= 1.0)) {
            problems.add(who + "food satisfaction out of range: " + camp.foodSatisfaction());
        }

        long expected = camp.startingPopulation() + camp.ledger().totalBirths() - camp.ledger().totalDeaths();
        if (expected != humans.size()) {
            problems.add(who + "population accounting is off: start " + camp.startingPopulation() + " + births "
                    + camp.ledger().totalBirths() + " - deaths " + camp.ledger().totalDeaths() + " = " + expected
                    + " but there are " + humans.size());
        }
    }

    private static void checkHuman(String who, Human human, List<String> problems) {
        Human spouse = human.spouse();
        if (spouse != null) {
            if (spouse.spouse() != human) {
                problems.add(who + "spouse link of " + human.id() + " is not mutual");
            }
            if (spouse.household() != human.household()) {
                problems.add(who + "spouses " + human.id() + " and " + spouse.id() + " live in different households");
            }
        }
        double[] values = {human.health(), human.expectation(), human.happiness(), human.approval()};
        for (double value : values) {
            if (!(value >= 0.0 && value <= 1.0)) {
                problems.add(who + "human " + human.id() + " has a value outside [0, 1]: " + value);
            }
        }
        for (Need need : Need.values()) {
            double score = human.needs().get(need);
            if (!(score >= 0.0 && score <= 1.0)) {
                problems.add(who + "human " + human.id() + " need " + need + " is " + score);
            }
        }
    }
}
