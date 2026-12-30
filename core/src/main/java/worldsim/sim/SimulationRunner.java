package worldsim.sim;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Runs a {@link Simulation} on its own thread at a chosen speed and publishes an immutable
 * {@link Snapshot} after every batch of steps. The simulation is touched only by the runner's
 * thread once {@link #start()} has been called (before that, only by {@link #advanceDays}).
 * Readers call {@link #snapshot()} from any thread.
 */
public final class SimulationRunner {

    /** At MAX speed the runner steps for about this long, then publishes and checks for commands. */
    static final long MAX_SLICE_NANOS = 8_000_000L;
    private static final long IDLE_SLEEP_MILLIS = 5;
    private static final long JOIN_MILLIS = 2_000;

    private final Simulation simulation;
    private final AtomicReference<Snapshot> latest;
    private final Pacer pacer = new Pacer();
    private volatile Speed speed = Speed.X1;
    private volatile boolean paused = true;
    private volatile boolean stopRequested;
    private Thread thread;

    /** Wraps the simulation, which starts paused at 1x. The initial snapshot is available at once. */
    public SimulationRunner(Simulation simulation) {
        this.simulation = simulation;
        this.latest = new AtomicReference<>(Snapshot.of(simulation));
    }

    public Snapshot snapshot() {
        return latest.get();
    }

    /** Queues a command for the simulation's next tick. Callable from any thread. */
    public void submit(Command command) {
        simulation.submit(command);
    }

    public Speed speed() {
        return speed;
    }

    public void setSpeed(Speed speed) {
        this.speed = speed;
    }

    public boolean isPaused() {
        return paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    /**
     * Steps the simulation on the calling thread and publishes once. Use it before {@link #start()},
     * for example to bring a new simulation to a saved day.
     */
    public void advanceDays(long days) {
        if (thread != null) {
            throw new IllegalStateException("the runner thread is already running");
        }
        for (long i = 0; i < days; i++) {
            simulation.step();
        }
        latest.set(Snapshot.of(simulation));
    }

    /** Starts the runner thread. */
    public synchronized void start() {
        if (thread != null) {
            throw new IllegalStateException("already started");
        }
        thread = new Thread(this::loop, "sim-runner");
        thread.setDaemon(true);
        thread.start();
    }

    /** Stops the runner thread and waits for it. Safe to call more than once. */
    public synchronized void stop() {
        stopRequested = true;
        if (thread != null) {
            try {
                thread.join(JOIN_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void loop() {
        while (!stopRequested) {
            if (paused) {
                pacer.reset();
                sleep();
                continue;
            }
            Speed current = speed;
            if (current.isMax()) {
                long end = System.nanoTime() + MAX_SLICE_NANOS;
                do {
                    simulation.step();
                } while (System.nanoTime() < end && !stopRequested && !paused);
                latest.set(Snapshot.of(simulation));
                continue;
            }
            int due = pacer.daysDue(current, System.nanoTime());
            if (due > 0) {
                for (int i = 0; i < due; i++) {
                    simulation.step();
                }
                latest.set(Snapshot.of(simulation));
            }
            sleep();
        }
    }

    private static void sleep() {
        try {
            Thread.sleep(IDLE_SLEEP_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
