package worldsim.tools;

import java.util.List;
import java.util.Locale;
import worldsim.sim.Camp;
import worldsim.sim.Simulation;
import worldsim.sim.YearSummary;

/** Turns a finished simulation into a year-by-year table across all founding camps. */
public final class PopulationCurve {

    private PopulationCurve() {}

    public static String build(Simulation simulation, int years) {
        List<Camp> camps = simulation.camps();
        StringBuilder out = new StringBuilder();
        out.append(String.format(Locale.ROOT, "Population curve: %d founding camps, %d years%n%n", camps.size(), years));
        out.append(String.format(Locale.ROOT, "%4s  %6s  %11s  %6s  %6s  %7s  %7s  %6s  %9s  %7s%n",
                "Year", "Pop", "Min..Max", "Births", "Deaths", "Starved", "Happy", "Misery", "Approval", "FoodSat"));
        for (int year = 0; year < years; year++) {
            int total = 0;
            int min = Integer.MAX_VALUE;
            int max = 0;
            int births = 0;
            int deaths = 0;
            int starved = 0;
            double happy = 0;
            double miserable = 0;
            double approval = 0;
            double food = 0;
            int counted = 0;
            for (Camp camp : camps) {
                if (camp.ledger().history().size() <= year) {
                    continue;
                }
                YearSummary s = camp.ledger().history().get(year);
                counted++;
                total += s.population();
                min = Math.min(min, s.population());
                max = Math.max(max, s.population());
                births += s.births();
                deaths += s.naturalDeaths() + s.starvationDeaths();
                starved += s.starvationDeaths();
                happy += s.meanHappiness() * s.population();
                miserable += s.miserableShare() * s.population();
                approval += s.meanApproval() * s.population();
                food += s.averageFoodSatisfaction();
            }
            if (counted == 0) {
                break;
            }
            double weight = Math.max(1, total);
            out.append(String.format(Locale.ROOT, "%4d  %6d  %11s  %6d  %6d  %7d  %7.2f  %6.2f  %9.2f  %7.2f%n",
                    year + 1, total, min + ".." + max, births, deaths, starved,
                    happy / weight, miserable / weight, approval / weight, food / counted));
        }
        return out.toString();
    }
}
