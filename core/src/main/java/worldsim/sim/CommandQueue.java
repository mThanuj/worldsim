package worldsim.sim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A thread-safe queue of commands waiting for the next tick. */
public final class CommandQueue {

    private static final Comparator<Command> ORDER =
            Comparator.comparingInt(Command::nation).thenComparingLong(Command::sequence);

    private final Object lock = new Object();
    private List<Command> pending = new ArrayList<>();

    /** Adds a command; callable from any thread. */
    public void submit(Command command) {
        synchronized (lock) {
            pending.add(command);
        }
    }

    /**
     * Removes and returns everything queued so far, ordered by nation and then sequence number
     * (commands with equal keys keep their submission order).
     */
    public List<Command> drain() {
        List<Command> taken;
        synchronized (lock) {
            taken = pending;
            pending = new ArrayList<>();
        }
        taken.sort(ORDER);
        return taken;
    }
}
