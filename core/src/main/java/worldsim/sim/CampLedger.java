package worldsim.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Counts births, deaths and marriages for a camp, and keeps one {@link YearSummary} per finished year. */
public final class CampLedger {

    private final List<YearSummary> history = new ArrayList<>();
    private int births;
    private int naturalDeaths;
    private int starvationDeaths;
    private int marriages;
    private double foodSatisfactionSum;
    private int foodSatisfactionDays;
    private long totalBirths;
    private long totalDeaths;

    public void recordBirth() {
        births++;
        totalBirths++;
    }

    public void recordDeath(DeathCause cause) {
        if (cause == DeathCause.STARVATION) {
            starvationDeaths++;
        } else {
            naturalDeaths++;
        }
        totalDeaths++;
    }

    public void recordMarriage() {
        marriages++;
    }

    public void recordFoodDay(double satisfaction) {
        foodSatisfactionSum += satisfaction;
        foodSatisfactionDays++;
    }

    public long totalBirths() {
        return totalBirths;
    }

    public long totalDeaths() {
        return totalDeaths;
    }

    public List<YearSummary> history() {
        return Collections.unmodifiableList(history);
    }

    /** Files this year's summary and resets the yearly counters. */
    void closeYear(int year, PopulationStats stats, double foodStock) {
        double averageFood = foodSatisfactionDays == 0 ? 1.0 : foodSatisfactionSum / foodSatisfactionDays;
        history.add(new YearSummary(
                year,
                stats.population(),
                stats.households(),
                births,
                naturalDeaths,
                starvationDeaths,
                marriages,
                foodStock,
                averageFood,
                stats.meanHappiness(),
                stats.meanApproval(),
                stats.happiness().content(),
                stats.happiness().struggling(),
                stats.happiness().miserable()));
        births = 0;
        naturalDeaths = 0;
        starvationDeaths = 0;
        marriages = 0;
        foodSatisfactionSum = 0;
        foodSatisfactionDays = 0;
    }
}
