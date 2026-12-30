package worldsim.server;

import java.util.ArrayDeque;
import worldsim.net.Message;

/**
 * What a connection's writer thread sends next. Ordinary messages are kept in order up to a limit;
 * snapshots are state, not events, so only the newest one is kept: a slow client skips old
 * snapshots instead of falling behind.
 */
final class Outbox {

    private final int capacity;
    private final ArrayDeque<Message> queue = new ArrayDeque<>();
    private Message.SnapshotMessage latestSnapshot;
    private boolean closed;

    Outbox(int capacity) {
        this.capacity = capacity;
    }

    /** Queues a message; false if the outbox is closed or already holds the most it will. */
    synchronized boolean offer(Message message) {
        if (closed || queue.size() >= capacity) {
            return false;
        }
        queue.add(message);
        notifyAll();
        return true;
    }

    /** Replaces any snapshot still waiting to be sent. */
    synchronized void offerSnapshot(Message.SnapshotMessage snapshot) {
        if (closed) {
            return;
        }
        latestSnapshot = snapshot;
        notifyAll();
    }

    /**
     * The next message: queued messages first, in order, then the newest snapshot. Waits if there
     * is nothing. After {@link #close()} it still returns what is left, then null.
     */
    synchronized Message take() throws InterruptedException {
        while (true) {
            if (!queue.isEmpty()) {
                return queue.poll();
            }
            if (latestSnapshot != null) {
                Message snapshot = latestSnapshot;
                latestSnapshot = null;
                return snapshot;
            }
            if (closed) {
                return null;
            }
            wait();
        }
    }

    synchronized void close() {
        closed = true;
        notifyAll();
    }
}
