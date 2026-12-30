package worldsim.sim;

/**
 * A change to the simulation asked for by a nation's ruler. Commands are the only way anything
 * outside the simulation changes it: they are queued from any thread and applied at the start of
 * the next tick, in a fixed order, so the same seed and the same command log give the same world.
 */
public interface Command {

    /** The nation (founding settlement id) the command acts for. The server sets it from the connection. */
    int nation();

    /** Orders the commands of one nation: lower first. */
    long sequence();

    /** Changes the simulation. Runs on the simulation thread, at the start of a tick. */
    void apply(Simulation simulation);
}
