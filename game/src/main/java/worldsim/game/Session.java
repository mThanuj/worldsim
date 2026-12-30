package worldsim.game;

import java.io.IOException;
import worldsim.net.GameClient;
import worldsim.net.InMemoryTransport;
import worldsim.net.Mode;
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

    private final GameClient client;
    private final AutoCloseable backing;

    private Session(GameClient client, AutoCloseable backing) {
        this.client = client;
        this.backing = backing;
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
            return new Session(client, server);
        } catch (IOException | RuntimeException e) {
            server.close();
            throw e;
        }
    }

    GameClient client() {
        return client;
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
