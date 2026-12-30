package worldsim.sim;

import java.util.List;

/** One step of the daily simulation. Systems run in a fixed order; each declares how often it is due. */
public interface SimSystem {

    Cadence cadence();

    /** Runs the system for all camps on the given 0-based day. Called only when the cadence is due. */
    void update(long day, List<Camp> camps);
}
