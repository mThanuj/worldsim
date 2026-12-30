package worldsim.net;

import java.io.IOException;

/**
 * A duplex channel of whole {@link Message}s between two ends. Sending is safe from several
 * threads; receiving is meant for one reader thread.
 */
public interface Transport extends AutoCloseable {

    /** Sends a message. Throws {@link IOException} if the transport is closed or broken. */
    void send(Message message) throws IOException;

    /**
     * Waits for the next message. Messages sent before the other end closed are still delivered;
     * after them this throws {@link java.io.EOFException}. A message that cannot be understood throws
     * {@link ProtocolException}.
     */
    Message receive() throws IOException;

    /**
     * Like {@link #receive()}, but throws {@link java.net.SocketTimeoutException} if nothing arrives
     * within the time. On a TCP transport a timeout may leave the stream mid-message: treat it as
     * fatal and close the transport.
     */
    Message receive(long timeoutMillis) throws IOException;

    boolean isOpen();

    /** Who is at the other end, for logs. */
    String describe();

    /** Closes both directions; a reader blocked in {@code receive} is released. Safe to call more than once. */
    @Override
    void close();
}
