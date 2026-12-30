package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import worldsim.economy.Good;
import worldsim.world.World;

class SimulationCommandTest {

    private static final World WORLD = TestWorlds.small();

    private static double grainOf(Simulation simulation, int nation) {
        return simulation.camps().stream()
                .filter(camp -> camp.settlementId() == nation)
                .findFirst()
                .orElseThrow()
                .stockpile()
                .get(Good.GRAIN);
    }

    private static RecordingCommand addGrain(int nation, long sequence, double amount) {
        return new RecordingCommand(nation, sequence, simulation -> simulation.camps().stream()
                .filter(camp -> camp.settlementId() == nation)
                .findFirst()
                .orElseThrow()
                .stockpile()
                .add(Good.GRAIN, amount));
    }

    @Test
    void aSubmittedCommandIsAppliedAtTheStartOfTheNextStepAndNotBefore() {
        Simulation simulation = Simulation.create(WORLD);
        AtomicLong appliedOnDay = new AtomicLong(-1);
        simulation.submit(new RecordingCommand(0, 0, s -> appliedOnDay.set(s.clock().day())));
        assertThat(appliedOnDay.get()).as("submitting does not apply").isEqualTo(-1);
        simulation.runDays(3);
        assertThat(appliedOnDay.get()).isEqualTo(0);
        simulation.submit(new RecordingCommand(0, 1, s -> appliedOnDay.set(s.clock().day())));
        simulation.step();
        assertThat(appliedOnDay.get()).isEqualTo(3);
    }

    @Test
    void theLogRecordsEveryCommandWithTheDayItWasApplied() {
        Simulation simulation = Simulation.create(WORLD);
        Command first = new RecordingCommand(0, 0);
        Command second = new RecordingCommand(1, 0);
        simulation.submit(first);
        simulation.step();
        simulation.step();
        simulation.submit(second);
        simulation.step();
        assertThat(simulation.commandLog())
                .containsExactly(new AppliedCommand(0, first), new AppliedCommand(2, second));
    }

    @Test
    void commandsInOneTickRunInNationThenSequenceOrder() {
        Simulation simulation = Simulation.create(WORLD);
        List<String> order = new ArrayList<>();
        simulation.submit(new RecordingCommand(1, 0, s -> order.add("n1s0")));
        simulation.submit(new RecordingCommand(0, 1, s -> order.add("n0s1")));
        simulation.submit(new RecordingCommand(0, 0, s -> order.add("n0s0")));
        simulation.step();
        assertThat(order).containsExactly("n0s0", "n0s1", "n1s0");
    }

    @Test
    void aCommandChangesTheStateTheSystemsThenSeeInTheSameTick() {
        Simulation plain = Simulation.create(WORLD);
        Simulation commanded = Simulation.create(WORLD);
        commanded.submit(addGrain(0, 0, 1000));
        plain.step();
        commanded.step();
        assertThat(grainOf(commanded, 0)).isGreaterThan(grainOf(plain, 0) + 900);
    }

    @Test
    void theSameCommandsAtTheSameDaysGiveTheSameFingerprintWhateverTheSubmissionOrder() {
        Simulation a = Simulation.create(WORLD);
        Simulation b = Simulation.create(WORLD);
        a.runDays(10);
        b.runDays(10);
        a.submit(addGrain(0, 0, 50));
        a.submit(addGrain(1, 0, 70));
        b.submit(addGrain(1, 0, 70));
        b.submit(addGrain(0, 0, 50));
        a.runDays(20);
        b.runDays(20);
        assertThat(a.fingerprint()).isEqualTo(b.fingerprint());
        Simulation without = Simulation.create(WORLD);
        without.runDays(30);
        assertThat(a.fingerprint()).isNotEqualTo(without.fingerprint());
    }

    @Test
    void aRunningRunnerAppliesCommandsSubmittedFromAnotherThread() throws InterruptedException {
        Simulation simulation = Simulation.create(WORLD);
        SimulationRunner runner = new SimulationRunner(simulation);
        AtomicLong appliedOnDay = new AtomicLong(-1);
        runner.setSpeed(Speed.MAX);
        runner.setPaused(false);
        runner.start();
        try {
            runner.submit(new RecordingCommand(0, 0, s -> appliedOnDay.set(s.clock().day())));
            waitUntil(() -> appliedOnDay.get() >= 0);
        } finally {
            runner.stop();
        }
        assertThat(simulation.commandLog()).hasSize(1);
        assertThat(simulation.commandLog().get(0).day()).isEqualTo(appliedOnDay.get());
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(5);
        }
    }
}
