package worldsim.sim;

/**
 * Turns real elapsed time into whole days of simulated time at a fixed speed. It keeps the
 * fractions, so slow speeds average out exactly, and it never asks for a burst of more than
 * {@link #MAX_BATCH} days (after a stall, the lost days are dropped instead of replayed).
 */
public final class Pacer {

    static final int MAX_BATCH = 20;
    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    private boolean started;
    private long lastNanos;
    private double carryDays;

    /** Days to step now. The first call only records the time and returns 0. Not valid for {@link Speed#MAX}. */
    public int daysDue(Speed speed, long nowNanos) {
        if (speed.isMax()) {
            throw new IllegalArgumentException("MAX speed is not paced");
        }
        if (!started) {
            started = true;
            lastNanos = nowNanos;
            return 0;
        }
        carryDays += (nowNanos - lastNanos) / NANOS_PER_SECOND * speed.daysPerSecond();
        lastNanos = nowNanos;
        int whole = (int) carryDays;
        carryDays -= whole;
        return Math.min(whole, MAX_BATCH);
    }

    /** Forgets the time and the fractions, for example after a pause. */
    public void reset() {
        started = false;
        carryDays = 0;
    }
}
