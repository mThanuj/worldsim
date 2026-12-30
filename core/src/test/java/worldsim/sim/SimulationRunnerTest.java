package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import worldsim.world.World;

class SimulationRunnerTest {

    private static final World WORLD = TestWorlds.small();

    private static Simulation fresh() {
        return Simulation.create(WORLD);
    }

    private static Snapshot after(long days) {
        Simulation simulation = fresh();
        simulation.runDays((int) days);
        return Snapshot.of(simulation);
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(5);
        }
    }

    @Test
    void startsPausedAtOneTimesWithTheInitialSnapshot() {
        SimulationRunner runner = new SimulationRunner(fresh());
        assertThat(runner.isPaused()).isTrue();
        assertThat(runner.speed()).isEqualTo(Speed.X1);
        assertThat(runner.snapshot()).isEqualTo(after(0));
    }

    @Test
    void advanceDaysStepsOnTheCallingThreadAndPublishesTheResult() {
        SimulationRunner runner = new SimulationRunner(fresh());
        runner.advanceDays(45);
        assertThat(runner.snapshot()).isEqualTo(after(45));
    }

    @Test
    void aPausedRunnerDoesNotAdvance() throws InterruptedException {
        SimulationRunner runner = new SimulationRunner(fresh());
        runner.setSpeed(Speed.MAX);
        runner.start();
        try {
            Thread.sleep(150);
            assertThat(runner.snapshot().day()).isZero();
        } finally {
            runner.stop();
        }
    }

    @Test
    void atMaxSpeedItRunsAndEverySnapshotMatchesTheSimulationOnThatDay() throws InterruptedException {
        SimulationRunner runner = new SimulationRunner(fresh());
        runner.setSpeed(Speed.MAX);
        runner.setPaused(false);
        runner.start();
        try {
            waitUntil(() -> runner.snapshot().day() >= 60);
            runner.setPaused(true);
            Thread.sleep(50);
            Snapshot paused = runner.snapshot();
            assertThat(paused).isEqualTo(after(paused.day()));
            Thread.sleep(100);
            assertThat(runner.snapshot().day()).isEqualTo(paused.day());
        } finally {
            runner.stop();
        }
    }

    @Test
    void resumingAfterAdvanceDaysContinuesFromThatDay() throws InterruptedException {
        SimulationRunner runner = new SimulationRunner(fresh());
        runner.advanceDays(30);
        runner.setSpeed(Speed.MAX);
        runner.setPaused(false);
        runner.start();
        try {
            waitUntil(() -> runner.snapshot().day() >= 90);
        } finally {
            runner.stop();
        }
        Snapshot last = runner.snapshot();
        assertThat(last).isEqualTo(after(last.day()));
    }

    @Test
    void startTwiceFailsAndStopIsSafeToRepeat() {
        SimulationRunner runner = new SimulationRunner(fresh());
        runner.start();
        assertThatThrownBy(runner::start).isInstanceOf(IllegalStateException.class);
        runner.stop();
        runner.stop();
        assertThatThrownBy(() -> runner.advanceDays(1)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void stoppingABusyRunnerReturns() throws InterruptedException {
        SimulationRunner runner = new SimulationRunner(fresh());
        runner.setSpeed(Speed.MAX);
        runner.setPaused(false);
        runner.start();
        Thread.sleep(50);
        long started = System.nanoTime();
        runner.stop();
        assertThat(System.nanoTime() - started).isLessThan(1_500_000_000L);
    }
}
