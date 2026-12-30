package worldsim.sim;

import java.util.function.Consumer;

/** A command for tests: it records nothing itself but runs the given action when applied. */
record RecordingCommand(int nation, long sequence, Consumer<Simulation> action) implements Command {

    RecordingCommand(int nation, long sequence) {
        this(nation, sequence, simulation -> {});
    }

    @Override
    public void apply(Simulation simulation) {
        action.accept(simulation);
    }
}
