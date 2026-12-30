package worldsim.sim;

import java.util.List;
import java.util.Optional;

/**
 * An immutable picture of the simulation on one day. The simulation thread publishes one after
 * each step; readers (the window) use it without ever touching live simulation state.
 *
 * @param day   the number of days simulated so far (the clock's day)
 * @param camps one summary per camp, in settlement order
 */
public record Snapshot(long day, List<CampSnapshot> camps) {

    public Snapshot {
        camps = List.copyOf(camps);
    }

    /** Summarises the simulation as it is now. Call only from the thread that steps it. */
    public static Snapshot of(Simulation simulation) {
        long day = simulation.clock().day();
        return new Snapshot(day, simulation.camps().stream().map(camp -> campSnapshot(camp, day)).toList());
    }

    private static CampSnapshot campSnapshot(Camp camp, long day) {
        PopulationStats stats = PopulationStats.of(camp.population(), day);
        return new CampSnapshot(
                camp.settlementId(),
                camp.name(),
                camp.provinceId(),
                stats.population(),
                stats.households(),
                stats.meanHappiness(),
                stats.meanApproval(),
                camp.stockpile().foodValue(),
                camp.foodSatisfaction(),
                camp.ledger().totalBirths(),
                camp.ledger().totalDeaths());
    }

    public int totalPopulation() {
        return camps.stream().mapToInt(CampSnapshot::population).sum();
    }

    /** A readable date such as "year 2, month 3, day 15". */
    public String date() {
        return SimClock.describe(day);
    }

    /** The camp living in the province, if there is one. */
    public Optional<CampSnapshot> campInProvince(int provinceId) {
        return camps.stream().filter(camp -> camp.provinceId() == provinceId).findFirst();
    }
}
