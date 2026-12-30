package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CommandQueueTest {

    @Test
    void anEmptyQueueDrainsNothing() {
        assertThat(new CommandQueue().drain()).isEmpty();
    }

    @Test
    void commandsComeOutByNationThenSequenceNotInSubmissionOrder() {
        CommandQueue queue = new CommandQueue();
        Command a = new RecordingCommand(2, 1);
        Command b = new RecordingCommand(0, 5);
        Command c = new RecordingCommand(2, 0);
        Command d = new RecordingCommand(0, 2);
        queue.submit(a);
        queue.submit(b);
        queue.submit(c);
        queue.submit(d);
        assertThat(queue.drain()).containsExactly(d, b, c, a);
    }

    @Test
    void commandsWithTheSameKeyKeepTheirSubmissionOrder() {
        CommandQueue queue = new CommandQueue();
        Command first = new RecordingCommand(1, 7);
        Command second = new RecordingCommand(1, 7);
        queue.submit(first);
        queue.submit(second);
        List<Command> drained = queue.drain();
        assertThat(drained.get(0)).isSameAs(first);
        assertThat(drained.get(1)).isSameAs(second);
    }

    @Test
    void drainingEmptiesTheQueue() {
        CommandQueue queue = new CommandQueue();
        queue.submit(new RecordingCommand(0, 0));
        assertThat(queue.drain()).hasSize(1);
        assertThat(queue.drain()).isEmpty();
    }

    @Test
    void commandsSubmittedFromManyThreadsAreAllDrainedExactlyOnce() throws InterruptedException {
        CommandQueue queue = new CommandQueue();
        List<Thread> threads = new ArrayList<>();
        for (int nation = 0; nation < 4; nation++) {
            int n = nation;
            Thread thread = new Thread(() -> {
                for (long seq = 0; seq < 250; seq++) {
                    queue.submit(new RecordingCommand(n, seq));
                }
            });
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join();
        }
        List<Command> drained = queue.drain();
        assertThat(drained).hasSize(1000);
        for (int i = 1; i < drained.size(); i++) {
            Command before = drained.get(i - 1);
            Command after = drained.get(i);
            assertThat(before.nation() < after.nation() || (before.nation() == after.nation() && before.sequence() < after.sequence()))
                    .as("position %d", i)
                    .isTrue();
        }
    }
}
