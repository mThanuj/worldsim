package worldsim.net;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.World;
import worldsim.world.gen.WorldGenerator;

/**
 * One player's connection to a {@code GameServer}, whether it is in this process or far away.
 * {@link #connect} performs the handshake, rebuilds the world from the server's config and checks it
 * is the same world; after that a reader thread keeps the latest snapshot and the player list up to
 * date. The window reads from here and never from simulation state. Methods that send never throw:
 * a broken connection shows up as {@link #isConnected()} turning false.
 */
public final class GameClient implements AutoCloseable {

    /** Pass as the nation choice to take the nation this name already leads, else the first free one, else spectate. */
    public static final int FIRST_FREE = -2;

    private static final int KEPT_MESSAGES = 500;

    /**
     * Waiting limits.
     *
     * @param handshakeMillis how long each step of joining may take
     * @param idleMillis      how long the server may be silent before the connection is given up on
     */
    public record Timeouts(long handshakeMillis, long idleMillis) {

        public static Timeouts defaults() {
            return new Timeouts(10_000, 30_000);
        }
    }

    private final Transport transport;
    private final World world;
    private final Message.Welcome welcome;
    private final int nation;
    private final Timeouts timeouts;
    private final AtomicLong sequence = new AtomicLong(1);
    private final CountDownLatch firstSnapshot = new CountDownLatch(1);
    private final ArrayDeque<Message.Chat> chat = new ArrayDeque<>();
    private final ArrayDeque<Message.CommandResult> results = new ArrayDeque<>();
    private volatile Message.SnapshotMessage latest;
    private volatile List<PlayerInfo> players = List.of();
    private volatile boolean connected = true;
    private volatile String disconnectReason = "";

    private GameClient(Transport transport, World world, Message.Welcome welcome, int nation, Timeouts timeouts) {
        this.transport = transport;
        this.world = world;
        this.welcome = welcome;
        this.nation = nation;
        this.timeouts = timeouts;
    }

    /** Joins with the default timeouts; see {@link #connect(Transport, String, String, int, Timeouts)}. */
    public static GameClient connect(Transport transport, String playerName, String password, int nationChoice)
            throws IOException {
        return connect(transport, playerName, password, nationChoice, Timeouts.defaults());
    }

    /**
     * Joins a server over an open transport. On any failure the transport is closed and an
     * {@link IOException} says why ({@link RejectedException} when the server refused).
     *
     * @param nationChoice a nation number, {@link Protocol#SPECTATOR}, or {@link #FIRST_FREE}
     */
    public static GameClient connect(
            Transport transport, String playerName, String password, int nationChoice, Timeouts timeouts)
            throws IOException {
        return connect(transport, playerName, password, nationChoice, timeouts, null);
    }

    /**
     * As {@link #connect(Transport, String, String, int, Timeouts)}, but a client in the same
     * process as the server may pass the server's own world instead of generating it again. It is
     * used only if its fingerprint is the one the server announces.
     */
    public static GameClient connect(
            Transport transport, String playerName, String password, int nationChoice, Timeouts timeouts, World prebuilt)
            throws IOException {
        try {
            transport.send(new Message.Hello(Protocol.VERSION, playerName, password));
            Message.Welcome welcome = expectWelcome(transport.receive(timeouts.handshakeMillis()));
            World world = prebuilt != null ? prebuilt : WorldGenerator.generate(welcome.config());
            if (world.fingerprint() != welcome.worldFingerprint()) {
                throw new IOException("this copy of the game builds a different world than the server's; "
                        + "use the same version of the game as the server");
            }
            transport.send(new Message.ChooseNation(pick(welcome, playerName, nationChoice)));
            Message answer = transport.receive(timeouts.handshakeMillis());
            if (answer instanceof Message.Rejected rejected) {
                throw new RejectedException(rejected.reason());
            }
            if (!(answer instanceof Message.Joined joined)) {
                throw new ProtocolException("expected the server to confirm the nation");
            }
            GameClient client = new GameClient(transport, world, welcome, joined.nation(), timeouts);
            client.startReader();
            if (!client.firstSnapshot.await(timeouts.handshakeMillis(), TimeUnit.MILLISECONDS)) {
                throw new IOException("the server sent no snapshot of the world");
            }
            return client;
        } catch (IOException | RuntimeException | InterruptedException e) {
            transport.close();
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted while joining");
            }
            if (e instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw (IOException) e;
        }
    }

    private static Message.Welcome expectWelcome(Message message) throws IOException {
        if (message instanceof Message.Rejected rejected) {
            throw new RejectedException(rejected.reason());
        }
        if (message instanceof Message.Welcome welcome) {
            return welcome;
        }
        throw new ProtocolException("expected a welcome from the server");
    }

    private static int pick(Message.Welcome welcome, String playerName, int choice) {
        if (choice != FIRST_FREE) {
            return choice;
        }
        for (NationInfo nation : welcome.nations()) {
            if (nation.holder().equals(playerName)) {
                return nation.nation();
            }
        }
        for (NationInfo nation : welcome.nations()) {
            if (nation.holder().isEmpty()) {
                return nation.nation();
            }
        }
        return Protocol.SPECTATOR;
    }

    private void startReader() {
        Thread reader = new Thread(this::readLoop, "game-client-reader");
        reader.setDaemon(true);
        reader.start();
    }

    private void readLoop() {
        try {
            while (connected) {
                handle(transport.receive(timeouts.idleMillis()));
            }
        } catch (IOException e) {
            disconnect(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private void handle(Message message) {
        switch (message) {
            case Message.SnapshotMessage snapshot -> {
                latest = snapshot;
                firstSnapshot.countDown();
            }
            case Message.Players list -> players = list.players();
            case Message.Chat line -> keep(chat, line);
            case Message.CommandResult result -> keep(results, result);
            case Message.Ping ping -> send(new Message.Pong(ping.token()));
            case Message.Rejected rejected -> disconnect(rejected.reason());
            default -> { }
        }
    }

    private static <T> void keep(ArrayDeque<T> queue, T item) {
        synchronized (queue) {
            if (queue.size() >= KEPT_MESSAGES) {
                queue.poll();
            }
            queue.add(item);
        }
    }

    private static <T> List<T> drain(ArrayDeque<T> queue) {
        synchronized (queue) {
            List<T> taken = new ArrayList<>(queue);
            queue.clear();
            return taken;
        }
    }

    private void disconnect(String reason) {
        if (connected) {
            disconnectReason = reason;
            connected = false;
        }
        transport.close();
    }

    private void send(Message message) {
        if (!connected) {
            return;
        }
        try {
            transport.send(message);
        } catch (IOException e) {
            disconnect(e.getMessage() == null ? "the connection broke" : e.getMessage());
        }
    }

    // ---- what the window reads

    /** The world, rebuilt locally from the server's config; the same for every player. */
    public World world() {
        return world;
    }

    /** The newest snapshot the server sent. */
    public Snapshot snapshot() {
        return latest.snapshot();
    }

    /** Whether the server's clock is paused (always false in a multiplayer world). */
    public boolean isPaused() {
        return latest.paused();
    }

    /** The speed the server's clock runs at. */
    public Speed speed() {
        return latest.speed();
    }

    public Mode mode() {
        return welcome.mode();
    }

    /** The nation this player leads, or {@link Protocol#SPECTATOR}. */
    public int nation() {
        return nation;
    }

    /** The founding nations as they were when this player joined. */
    public List<NationInfo> nations() {
        return welcome.nations();
    }

    /** Who is in the world now. */
    public List<PlayerInfo> players() {
        return players;
    }

    public boolean isConnected() {
        return connected;
    }

    /** Why the connection ended, or an empty string while it is up. */
    public String disconnectReason() {
        return disconnectReason;
    }

    /** Chat lines received since the last call. */
    public List<Message.Chat> drainChat() {
        return drain(chat);
    }

    /** Answers to commands and clock requests received since the last call. */
    public List<Message.CommandResult> drainResults() {
        return drain(results);
    }

    // ---- what the window asks for

    /** Sends a command; returns its sequence number, which the matching {@link Message.CommandResult} carries. */
    public long sendCommand(int type, byte[] payload) {
        long number = sequence.getAndIncrement();
        send(new Message.CommandMessage(number, type, payload));
        return number;
    }

    public void sendChat(String text) {
        send(new Message.Chat("", text));
    }

    /** Solo worlds only; a multiplayer server answers with a refusal. */
    public void pause() {
        send(new Message.ClockMessage(sequence.getAndIncrement(), ClockAction.PAUSE, Speed.X1));
    }

    public void resume() {
        send(new Message.ClockMessage(sequence.getAndIncrement(), ClockAction.RESUME, Speed.X1));
    }

    /** Sets the speed and resumes. */
    public void setSpeed(Speed speed) {
        send(new Message.ClockMessage(sequence.getAndIncrement(), ClockAction.SET_SPEED, speed));
    }

    @Override
    public void close() {
        connected = false;
        transport.close();
    }
}
