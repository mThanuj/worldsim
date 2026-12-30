package worldsim.sim;

import worldsim.people.HappinessModel;
import worldsim.people.Human;
import worldsim.people.Population;

/**
 * Rollups of a population (spec 5.6): means and the distribution of happiness and approval.
 * Unrest is driven by the miserable share, not by the mean.
 */
public record PopulationStats(
        int population,
        int households,
        double meanAge,
        double meanHappiness,
        double meanApproval,
        Distribution happiness,
        Distribution approval) {

    /** Shares of people who are content (at least 0.6), struggling (0.3 to 0.6) and miserable (below 0.3). */
    public record Distribution(double content, double struggling, double miserable) {

        static Distribution empty() {
            return new Distribution(0, 0, 0);
        }
    }

    public static PopulationStats of(Population population, long day) {
        int count = population.size();
        if (count == 0) {
            return new PopulationStats(0, 0, 0, 0, 0, Distribution.empty(), Distribution.empty());
        }
        double ageSum = 0;
        double happinessSum = 0;
        double approvalSum = 0;
        int[] happy = new int[3];
        int[] approving = new int[3];
        for (Human human : population.humans()) {
            ageSum += SimClock.ageYears(human.birthDay(), day);
            happinessSum += human.happiness();
            approvalSum += human.approval();
            happy[bucket(human.happiness())]++;
            approving[bucket(human.approval())]++;
        }
        return new PopulationStats(
                count,
                population.households().size(),
                ageSum / count,
                happinessSum / count,
                approvalSum / count,
                distribution(happy, count),
                distribution(approving, count));
    }

    private static int bucket(double value) {
        if (value >= HappinessModel.CONTENT_FROM) {
            return 0;
        }
        return value >= HappinessModel.MISERABLE_BELOW ? 1 : 2;
    }

    private static Distribution distribution(int[] counts, int total) {
        return new Distribution((double) counts[0] / total, (double) counts[1] / total, (double) counts[2] / total);
    }
}
