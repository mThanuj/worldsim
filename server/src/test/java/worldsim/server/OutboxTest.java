package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import worldsim.net.Message;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

class OutboxTest {

    private static Message.SnapshotMessage snapshot(long day) {
        return new Message.SnapshotMessage(new Snapshot(day, List.of()), false, Speed.X1);
    }

    @Test
    void ordinaryMessagesComeOutInOrder() throws InterruptedException {
        Outbox outbox = new Outbox(10);
        assertThat(outbox.offer(new Message.Ping(1))).isTrue();
        assertThat(outbox.offer(new Message.Ping(2))).isTrue();
        assertThat(outbox.take()).isEqualTo(new Message.Ping(1));
        assertThat(outbox.take()).isEqualTo(new Message.Ping(2));
    }

    @Test
    void onlyTheNewestSnapshotIsKept() throws InterruptedException {
        Outbox outbox = new Outbox(10);
        outbox.offerSnapshot(snapshot(1));
        outbox.offerSnapshot(snapshot(2));
        outbox.offerSnapshot(snapshot(3));
        assertThat(outbox.take()).isEqualTo(snapshot(3));
        outbox.close();
        assertThat(outbox.take()).as("the older ones were dropped").isNull();
    }

    @Test
    void queuedMessagesGoBeforeTheSnapshot() throws InterruptedException {
        Outbox outbox = new Outbox(10);
        outbox.offerSnapshot(snapshot(1));
        outbox.offer(new Message.Ping(7));
        assertThat(outbox.take()).isEqualTo(new Message.Ping(7));
        assertThat(outbox.take()).isEqualTo(snapshot(1));
    }

    @Test
    void anOutboxThatIsFullRefusesMoreMessagesButStillTakesSnapshots() throws InterruptedException {
        Outbox outbox = new Outbox(2);
        assertThat(outbox.offer(new Message.Ping(1))).isTrue();
        assertThat(outbox.offer(new Message.Ping(2))).isTrue();
        assertThat(outbox.offer(new Message.Ping(3))).isFalse();
        outbox.offerSnapshot(snapshot(5));
        assertThat(outbox.take()).isEqualTo(new Message.Ping(1));
    }

    @Test
    void afterTheCloseTheRestIsStillDeliveredThenNull() throws InterruptedException {
        Outbox outbox = new Outbox(10);
        outbox.offer(new Message.Rejected("bye"));
        outbox.close();
        assertThat(outbox.offer(new Message.Ping(1))).as("closed outboxes accept nothing").isFalse();
        assertThat(outbox.take()).isEqualTo(new Message.Rejected("bye"));
        assertThat(outbox.take()).isNull();
    }

    @Test
    void takeWaitsForAMessageAndTheCloseReleasesAWaitingTaker() throws InterruptedException {
        Outbox outbox = new Outbox(10);
        AtomicReference<Message> got = new AtomicReference<>();
        Thread taker = new Thread(() -> {
            try {
                got.set(outbox.take());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        taker.start();
        Thread.sleep(50);
        assertThat(taker.isAlive()).isTrue();
        outbox.offer(new Message.Ping(9));
        taker.join(5000);
        assertThat(got.get()).isEqualTo(new Message.Ping(9));

        AtomicReference<Boolean> released = new AtomicReference<>(false);
        Thread waiting = new Thread(() -> {
            try {
                released.set(outbox.take() == null);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        waiting.start();
        Thread.sleep(50);
        outbox.close();
        waiting.join(5000);
        assertThat(released.get()).isTrue();
    }
}
