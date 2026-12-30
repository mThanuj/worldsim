package worldsim.net;

import java.io.EOFException;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One end of a connection inside this process, used for solo play and in tests. Messages still go
 * through the {@link Codec}, so it behaves like a real connection without sockets.
 */
public final class InMemoryTransport implements Transport {

    /** Both ends of a connection. */
    public record Pair(Transport first, Transport second) {}

    private static final byte[] CLOSED = new byte[0];

    private final String name;
    private final BlockingQueue<byte[]> inbound = new LinkedBlockingQueue<>();
    private final AtomicBoolean open = new AtomicBoolean(true);
    private InMemoryTransport peer;

    private InMemoryTransport(String name) {
        this.name = name;
    }

    /** Creates two connected ends; what one sends, the other receives. */
    public static Pair pair(String firstName, String secondName) {
        InMemoryTransport first = new InMemoryTransport(firstName);
        InMemoryTransport second = new InMemoryTransport(secondName);
        first.peer = second;
        second.peer = first;
        return new Pair(first, second);
    }

    @Override
    public void send(Message message) throws IOException {
        byte[] bytes = Codec.encode(message);
        if (bytes.length > Protocol.MAX_FRAME_BYTES) {
            throw new IOException("message of " + bytes.length + " bytes is over the frame limit");
        }
        if (!open.get() || !peer.open.get()) {
            throw new IOException("the connection is closed");
        }
        peer.inbound.add(bytes);
    }

    @Override
    public Message receive() throws IOException {
        return receive(0);
    }

    @Override
    public Message receive(long timeoutMillis) throws IOException {
        byte[] bytes;
        try {
            bytes = timeoutMillis <= 0 ? inbound.take() : inbound.poll(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("interrupted while waiting for a message");
        }
        if (bytes == null) {
            throw new SocketTimeoutException("no message within " + timeoutMillis + " ms");
        }
        if (bytes == CLOSED) {
            inbound.add(CLOSED);
            throw new EOFException("the connection is closed");
        }
        return Codec.decode(bytes);
    }

    @Override
    public boolean isOpen() {
        return open.get() && peer.open.get();
    }

    @Override
    public String describe() {
        return name;
    }

    @Override
    public void close() {
        if (open.getAndSet(false)) {
            inbound.add(CLOSED);
            peer.inbound.add(CLOSED);
        }
    }
}
