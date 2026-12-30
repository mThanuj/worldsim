package worldsim.server;

import java.io.EOFException;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import worldsim.net.ClockAction;
import worldsim.net.Message;
import worldsim.net.Message.NationInfo;
import worldsim.net.Mode;
import worldsim.net.Protocol;
import worldsim.net.ProtocolException;
import worldsim.net.Transport;
import worldsim.sim.Command;
import worldsim.sim.Simulation;
import worldsim.sim.SimulationRunner;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

/**
 * The server of one world: it alone runs the simulation. Clients connect through {@link Transport}s
 * (in memory for solo play, TCP otherwise), join as the leader of a nation or as spectators, receive
 * snapshots and send commands. Each connection has a reader thread and a writer thread; one more
 * thread broadcasts snapshots and heartbeats. Nothing a client sends can stop the server or any
 * other connection.
 */
public final class GameServer implements AutoCloseable {

    /**
     * What world to run and how.
     *
     * @param world       the world to generate
     * @param mode        solo (pause and speeds work) or multiplayer (fixed speed, no pause)
     * @param speed       the speed the clock starts at; in multiplayer it never changes
     * @param startPaused whether a solo world starts paused (multiplayer worlds never do)
     * @param password    the password players must give, or empty for none
     * @param startDay    the day to fast-forward to before accepting anyone (to resume a saved view)
     */
    public record Options(WorldGenConfig world, Mode mode, Speed speed, boolean startPaused, String password, long startDay) {

        public Options {
            if (mode == Mode.MULTIPLAYER && speed.isMax()) {
                throw new IllegalArgumentException("a multiplayer world needs a fixed speed of 1x, 2x or 5x");
            }
            if (startDay < 0) {
                throw new IllegalArgumentException("startDay must not be negative");
            }
            password = password == null ? "" : password;
        }

        /** A solo world: starts paused at 1x. */
        public static Options solo(WorldGenConfig world) {
            return new Options(world, Mode.SOLO, Speed.X1, true, "", 0);
        }

        /** A multiplayer world at a fixed speed, with an optional password. */
        public static Options multiplayer(WorldGenConfig world, Speed speed, String password) {
            return new Options(world, Mode.MULTIPLAYER, speed, false, password, 0);
        }
    }

    /**
     * Timing and size limits; tests shorten the times.
     *
     * @param snapshotIntervalMillis how often snapshots are offered to clients
     * @param pingIntervalMillis     how often clients are pinged
     * @param idleTimeoutMillis      a connection that sends nothing for this long is dropped
     * @param handshakeTimeoutMillis how long a new connection has to say hello and choose a nation
     * @param outboxCapacity         how many queued messages a client may fall behind by before it is dropped
     * @param maxConnections         the most connections at once, spectators included
     */
    public record Settings(
            long snapshotIntervalMillis,
            long pingIntervalMillis,
            long idleTimeoutMillis,
            long handshakeTimeoutMillis,
            int outboxCapacity,
            int maxConnections) {

        public static Settings defaults() {
            return new Settings(100, 5_000, 20_000, 10_000, 256, 32);
        }
    }

    /** Turns the bytes of a client's command into a {@link Command}. */
    @FunctionalInterface
    public interface CommandDecoder {

        /** Accepts nothing: M2.2 has no gameplay commands yet. */
        CommandDecoder NONE = (nation, sequence, type, payload) -> {
            throw new IllegalArgumentException("unknown command type " + type);
        };

        /**
         * The command for a type and payload. The nation and sequence come from the server (the
         * connection and the message), never from the payload. Throws {@link IllegalArgumentException}
         * with a reason a person can read if the type or payload is not valid.
         */
        Command decode(int nation, long sequence, int type, byte[] payload);
    }

    private final Options options;
    private final CommandDecoder decoder;
    private final Settings settings;
    private final CopyOnWriteArrayList<Connection> open = new CopyOnWriteArrayList<>();
    private final CopyOnWriteArrayList<Connection> joined = new CopyOnWriteArrayList<>();
    private volatile Consumer<String> log = line -> {};
    private volatile boolean closed;
    private World world;
    private SimulationRunner runner;
    private PlayerRegistry registry;
    private long worldFingerprint;
    private Thread broadcaster;

    public GameServer(Options options, CommandDecoder decoder, Settings settings) {
        this.options = options;
        this.decoder = decoder;
        this.settings = settings;
    }

    /** Where the server reports joins, leaves and refusals (one line each). Set it before {@link #start()}. */
    public void setLog(Consumer<String> log) {
        this.log = log;
    }

    /** Generates the world, fast-forwards it to the start day and starts the clock and the broadcaster. */
    public synchronized void start() {
        if (runner != null) {
            throw new IllegalStateException("already started");
        }
        world = WorldGenerator.generate(options.world());
        worldFingerprint = world.fingerprint();
        Simulation simulation = Simulation.create(world);
        SimulationRunner created = new SimulationRunner(simulation);
        created.advanceDays(options.startDay());
        created.setSpeed(options.speed());
        created.setPaused(options.mode() == Mode.SOLO && options.startPaused());
        List<NationInfo> nations = world.settlements().stream()
                .filter(settlement -> settlement.kind() == SettlementKind.FOUNDING)
                .map((Settlement settlement) -> new NationInfo(settlement.id(), settlement.name(), ""))
                .toList();
        registry = new PlayerRegistry(nations);
        created.start();
        runner = created;
        broadcaster = new Thread(this::broadcastLoop, "server-broadcaster");
        broadcaster.setDaemon(true);
        broadcaster.start();
    }

    public World world() {
        return world;
    }

    public Snapshot snapshot() {
        return runner.snapshot();
    }

    public Mode mode() {
        return options.mode();
    }

    /** How many connections are open now (including ones still saying hello). */
    public int connectionCount() {
        return open.size();
    }

    /** Takes over a new connection: it gets its own threads, and this method returns at once. */
    public void accept(Transport transport) {
        if (runner == null || closed) {
            transport.close();
            return;
        }
        Connection connection = new Connection(transport);
        open.add(connection);
        Thread thread = new Thread(connection::run, "server-connection");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        for (Connection connection : open) {
            connection.transport.close();
        }
        if (broadcaster != null) {
            broadcaster.interrupt();
            try {
                broadcaster.join(2_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (runner != null) {
            runner.stop();
        }
    }

    private Message.SnapshotMessage snapshotMessage(Snapshot snapshot, boolean paused, Speed speed) {
        return new Message.SnapshotMessage(snapshot, paused, speed);
    }

    private void broadcast(Message message) {
        for (Connection connection : joined) {
            if (!connection.outbox.offer(message)) {
                connection.drop("it fell too far behind");
            }
        }
    }

    private void broadcastLoop() {
        long lastPing = System.nanoTime();
        while (!closed) {
            try {
                Thread.sleep(settings.snapshotIntervalMillis());
            } catch (InterruptedException e) {
                return;
            }
            Snapshot snapshot = runner.snapshot();
            boolean paused = runner.isPaused();
            Speed speed = runner.speed();
            for (Connection connection : joined) {
                connection.offerSnapshotIfChanged(snapshot, paused, speed);
            }
            long now = System.nanoTime();
            if ((now - lastPing) / 1_000_000 >= settings.pingIntervalMillis()) {
                lastPing = now;
                broadcast(new Message.Ping(now));
            }
        }
    }

    /** A reason to refuse a connection, shown to the person at the other end. */
    private static final class Refusal extends Exception {
        private static final long serialVersionUID = 1L;

        Refusal(String reason) {
            super(reason);
        }
    }

    private final class Connection {
        final Transport transport;
        final Outbox outbox = new Outbox(settings.outboxCapacity());
        private String name;
        private boolean registered;
        private int nation = Protocol.SPECTATOR;
        private long lastDay = -1;
        private boolean lastPaused;
        private Speed lastSpeed;

        Connection(Transport transport) {
            this.transport = transport;
        }

        void drop(String why) {
            log.accept("dropping " + describe() + ": " + why);
            transport.close();
        }

        private String describe() {
            return name == null ? transport.describe() : name + " (" + transport.describe() + ")";
        }

        void offerSnapshotIfChanged(Snapshot snapshot, boolean paused, Speed speed) {
            if (snapshot.day() != lastDay || paused != lastPaused || speed != lastSpeed) {
                lastDay = snapshot.day();
                lastPaused = paused;
                lastSpeed = speed;
                outbox.offerSnapshot(snapshotMessage(snapshot, paused, speed));
            }
        }

        void run() {
            String ending = "disconnected";
            try {
                if (open.size() > settings.maxConnections()) {
                    throw new Refusal("the server is full");
                }
                handshake();
                serve();
            } catch (Refusal refusal) {
                ending = "refused: " + refusal.getMessage();
                try {
                    transport.send(new Message.Rejected(refusal.getMessage()));
                } catch (IOException ignored) {
                    // the client is already gone
                }
            } catch (SocketTimeoutException e) {
                ending = "no message in time";
            } catch (EOFException e) {
                ending = "disconnected";
            } catch (ProtocolException e) {
                ending = "bad message: " + e.getMessage();
            } catch (IOException e) {
                ending = String.valueOf(e.getMessage());
            } catch (RuntimeException e) {
                ending = "internal error: " + e;
            } finally {
                finish(ending);
            }
        }

        private void handshake() throws IOException, Refusal {
            Message first = transport.receive(settings.handshakeTimeoutMillis());
            if (!(first instanceof Message.Hello hello)) {
                throw new Refusal("the first message must be a hello");
            }
            if (hello.protocolVersion() != Protocol.VERSION) {
                throw new Refusal("this server speaks protocol version " + Protocol.VERSION + " but your game speaks "
                        + hello.protocolVersion() + "; use the same version of the game");
            }
            String problem = PlayerRegistry.problemWithName(hello.playerName());
            if (problem != null) {
                throw new Refusal(problem);
            }
            if (!options.password().isEmpty() && !options.password().equals(hello.password())) {
                throw new Refusal("wrong password");
            }
            String taken = registry.connect(hello.playerName());
            if (taken != null) {
                throw new Refusal(taken);
            }
            name = hello.playerName();
            registered = true;
            transport.send(new Message.Welcome(
                    options.world(), worldFingerprint, options.mode(), runner.speed(), runner.snapshot().day(), registry.nations()));
            Message choice = transport.receive(settings.handshakeTimeoutMillis());
            if (!(choice instanceof Message.ChooseNation chosen)) {
                throw new Refusal("expected a choice of nation after the welcome");
            }
            PlayerRegistry.Choice result = registry.choose(name, chosen.nation());
            if (!result.ok()) {
                throw new Refusal(result.reason());
            }
            nation = result.nation();
        }

        private void serve() throws IOException {
            Thread writer = new Thread(this::writeLoop, "server-writer");
            writer.setDaemon(true);
            writer.start();
            outbox.offer(new Message.Joined(nation));
            outbox.offerSnapshot(snapshotMessage(runner.snapshot(), runner.isPaused(), runner.speed()));
            joined.add(this);
            log.accept(describe() + " joined as " + (nation == Protocol.SPECTATOR ? "a spectator" : "nation " + nation));
            broadcast(new Message.Players(registry.players()));
            while (!closed) {
                handle(transport.receive(settings.idleTimeoutMillis()));
            }
        }

        private void writeLoop() {
            try {
                Message message;
                while ((message = outbox.take()) != null) {
                    transport.send(message);
                }
            } catch (IOException e) {
                transport.close();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        private void handle(Message message) throws IOException {
            switch (message) {
                case Message.Ping ping -> reply(new Message.Pong(ping.token()));
                case Message.Pong ignored -> { }
                case Message.Chat chat -> {
                    String text = chat.text().strip();
                    if (!text.isEmpty()) {
                        broadcast(new Message.Chat(name, text));
                    }
                }
                case Message.ClockMessage clock -> reply(applyClock(clock));
                case Message.CommandMessage command -> reply(submit(command));
                default -> throw new ProtocolException("unexpected " + message.getClass().getSimpleName() + " from a joined client");
            }
        }

        private void reply(Message message) {
            if (!outbox.offer(message)) {
                drop("it fell too far behind");
            }
        }

        private Message applyClock(Message.ClockMessage clock) {
            if (options.mode() != Mode.SOLO) {
                return new Message.CommandResult(clock.sequence(), false, "the clock is fixed in a multiplayer world");
            }
            switch (clock.action()) {
                case PAUSE -> runner.setPaused(true);
                case RESUME -> runner.setPaused(false);
                case SET_SPEED -> {
                    runner.setSpeed(clock.speed());
                    runner.setPaused(false);
                }
                default -> throw new IllegalStateException("unhandled " + ClockAction.class.getSimpleName());
            }
            return new Message.CommandResult(clock.sequence(), true, "");
        }

        private Message submit(Message.CommandMessage message) {
            if (nation == Protocol.SPECTATOR) {
                return new Message.CommandResult(message.sequence(), false, "spectators cannot give commands");
            }
            try {
                Command command = decoder.decode(nation, message.sequence(), message.type(), message.payload());
                runner.submit(command);
                return new Message.CommandResult(message.sequence(), true, "");
            } catch (IllegalArgumentException e) {
                return new Message.CommandResult(message.sequence(), false, String.valueOf(e.getMessage()));
            }
        }

        private void finish(String ending) {
            boolean wasJoined = joined.remove(this);
            outbox.close();
            transport.close();
            open.remove(this);
            if (registered) {
                registry.disconnect(name);
            }
            log.accept(describe() + " " + ending);
            if (wasJoined) {
                broadcast(new Message.Players(registry.players()));
            }
        }
    }
}
