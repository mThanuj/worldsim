package worldsim.server;

import java.io.IOException;
import java.util.function.Consumer;
import worldsim.net.TcpAcceptor;

/** A multiplayer {@link GameServer} listening on a TCP port: what {@link ServerMain} runs, and what a hosting game app starts. */
public final class DedicatedServer implements AutoCloseable {

    private final GameServer server;
    private final TcpAcceptor acceptor;

    private DedicatedServer(GameServer server, TcpAcceptor acceptor) {
        this.server = server;
        this.acceptor = acceptor;
    }

    /**
     * Generates the world, starts the clock and begins accepting connections on the port. Throws
     * {@link IOException} if the port cannot be used.
     */
    public static DedicatedServer start(ServerOptions options, Consumer<String> log) throws IOException {
        return start(
                GameServer.Options.multiplayer(options.config(), options.speed(), options.password()),
                options.port(),
                log);
    }

    /** As {@link #start(ServerOptions, Consumer)}, with the world options given in full. */
    public static DedicatedServer start(GameServer.Options options, int port, Consumer<String> log) throws IOException {
        GameServer server = new GameServer(options, GameServer.CommandDecoder.NONE, GameServer.Settings.defaults());
        server.setLog(log);
        TcpAcceptor acceptor = new TcpAcceptor(port, server::accept);
        try {
            server.start();
        } catch (RuntimeException e) {
            acceptor.close();
            throw e;
        }
        acceptor.start();
        return new DedicatedServer(server, acceptor);
    }

    /** The port actually listening. */
    public int port() {
        return acceptor.port();
    }

    public GameServer server() {
        return server;
    }

    @Override
    public void close() {
        acceptor.close();
        server.close();
    }
}
