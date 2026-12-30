package worldsim.sim;

/** How often a system runs: every day, every 7 days, or every 30 days (spec 3.2). */
public enum Cadence {
    DAILY(1),
    WEEKLY(7),
    MONTHLY(30);

    private final int days;

    Cadence(int days) {
        this.days = days;
    }

    public int days() {
        return days;
    }

    /** True if a system with this cadence runs on the given 0-based day: the last day of each period. */
    public boolean isDue(long day) {
        return (day + 1) % days == 0;
    }
}
