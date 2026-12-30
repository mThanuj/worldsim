package worldsim.sim;

/** How fast the simulation runs when it is not paused: days of simulated time per real second. */
public enum Speed {
    X1(1),
    X2(2),
    X5(5),
    /** As fast as the simulation can step. */
    MAX(0);

    private final int daysPerSecond;

    Speed(int daysPerSecond) {
        this.daysPerSecond = daysPerSecond;
    }

    /** Days per real second; 0 for {@link #MAX}, which is not paced. */
    public int daysPerSecond() {
        return daysPerSecond;
    }

    public boolean isMax() {
        return this == MAX;
    }
}
