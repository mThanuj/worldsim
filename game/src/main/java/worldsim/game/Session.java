package worldsim.game;

import java.io.IOException;
import java.util.List;
import worldsim.net.GameClient;
import worldsim.net.InMemoryTransport;
import worldsim.net.Mode;
import worldsim.net.TcpTransport;
import worldsim.server.DedicatedServer;
import worldsim.server.GameServer;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/**
 * One way of playing: the {@link GameClient} the window reads from, plus whatever runs the world
 * behind it. Solo play runs a {@link GameServer} inside this process and joins it over an
 * in-memory connection, so the window has the same code path whether the world is local or not.
 */
final class Session implements AutoCloseable {

    /** The name a solo player joins under. */
    static final String SOLO_NAME = "You";

    /** Quick snapshots, so the buttons feel immediate; nothing here needs heartbeats or many connections. */
    private static final GameServer.Settings SOLO_SETTINGS = new GameServer.Settings(20, 5_000, 20_000, 10_000, 256, 4);

    private static final int CONNECT_TIMEOUT_MILLIS = 5_000;

    private final GameClient client;
    private final AutoCloseable backing;
    private final String hostLine;
    private final int port;

    private Session(GameClient client, AutoCloseable backing, String hostLine, int port) {
        this.client = client;
        this.backing = backing;
        this.hostLine = hostLine;
        this.port = port;
    }

    /**
     * A solo world. The server fast-forwards to {@code startDay} before the player joins, so a
     * resumed view sees the saved day at once.
     */
    static Session solo(WorldGenConfig config, long startDay, Speed speed, boolean paused) throws IOException {
        GameServer server = new GameServer(
                new GameServer.Options(config, Mode.SOLO, speed, paused, "", startDay),
                GameServer.CommandDecoder.NONE,
                SOLO_SETTINGS);
        server.start();
        try {
            InMemoryTransport.Pair pair = InMemoryTransport.pair(SOLO_NAME, "local server");
            server.accept(pair.second());
            GameClient client = GameClient.connect(
                    pair.first(), SOLO_NAME, "", GameClient.FIRST_FREE, GameClient.Timeouts.defaults(), server.world());
            return new Session(client, server, "", -1);
        } catch (IOException | RuntimeException e) {
            server.close();
            throw e;
        }
    }

    /**
     * A multiplayer world hosted by this process, open to other players on the port (0 picks a free
     * one). The host plays through an in-memory connection and leads the first free nation.
     */
    static Session host(WorldGenConfig config, Speed speed, String password, int port, String playerName) throws IOException {
        DedicatedServer dedicated = DedicatedServer.start(
                GameServer.Options.multiplayer(config, speed, password), port, line -> System.out.println("[server] " + line));
        try {
            InMemoryTransport.Pair pair = InMemoryTransport.pair(playerName, "local server");
            dedicated.server().accept(pair.second());
            GameClient client = GameClient.connect(
                    pair.first(), playerName, password, GameClient.FIRST_FREE, GameClient.Timeouts.defaults(), dedicated.server().world());
            return new Session(client, dedicated, hostLine(dedicated.port()), dedicated.port());
        } catch (IOException | RuntimeException e) {
            dedicated.close();
            throw e;
        }
    }

    /** Joins a world hosted elsewhere. Throws {@link IOException} with a readable reason if it cannot. */
    static Session join(String host, int port, String playerName, String password, int nation) throws IOException {
        TcpTransport transport = TcpTransport.connect(host, port, CONNECT_TIMEOUT_MILLIS);
        GameClient client = GameClient.connect(transport, playerName, password, nation);
        return new Session(client, () -> { }, "", -1);
    }

    private static String hostLine(int port) {
        List<String> addresses = LocalAddresses.ipv4();
        String where = addresses.isEmpty() ? "this computer's address" : addresses.get(0);
        return "Hosting: others join at " + where + ":" + port;
    }

    GameClient client() {
        return client;
    }

    /** A line telling the host how others can join, or an empty string if this session is not hosting. */
    String hostLine() {
        return hostLine;
    }

    /** The port a hosted world listens on, or -1. */
    int port() {
        return port;
    }

    @Override
    public void close() {
        client.close();
        try {
            backing.close();
        } catch (Exception e) {
            throw new IllegalStateException("could not stop the world cleanly", e);
        }
    }
}
