package worldsim.net;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.function.Consumer;

/** Listens on a TCP port and hands every new connection to a callback, which must not block. */
public final class TcpAcceptor implements AutoCloseable {

    private final ServerSocket server;
    private final Consumer<Transport> onConnection;
    private Thread thread;

    /** Binds the port now ({@code 0} picks a free one; see {@link #port()}) but accepts only after {@link #start()}. */
    public TcpAcceptor(int port, Consumer<Transport> onConnection) throws IOException {
        this.server = new ServerSocket(port);
        this.onConnection = onConnection;
    }

    public int port() {
        return server.getLocalPort();
    }

    public synchronized void start() {
        if (thread != null) {
            throw new IllegalStateException("already started");
        }
        thread = new Thread(this::acceptLoop, "tcp-acceptor-" + port());
        thread.setDaemon(true);
        thread.start();
    }

    private void acceptLoop() {
        while (!server.isClosed()) {
            Socket socket;
            try {
                socket = server.accept();
            } catch (IOException e) {
                return; // closed, or the port is gone
            }
            try {
                onConnection.accept(new TcpTransport(socket));
            } catch (IOException | RuntimeException e) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // nothing more to do for this connection
                }
            }
        }
    }

    @Override
    public void close() {
        try {
            server.close();
        } catch (IOException ignored) {
            // closing is best effort
        }
    }
}
