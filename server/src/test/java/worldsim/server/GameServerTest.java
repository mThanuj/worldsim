package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import worldsim.net.ClockAction;
import worldsim.net.Message;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Mode;
import worldsim.net.Protocol;
import worldsim.sim.Command;
import worldsim.sim.Simulation;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class GameServerTest {

    private static final WorldGenConfig CONFIG = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);
    private static final GameServer.Settings FAST = new GameServer.Settings(20, 200, 5_000, 600, 64, 32);

    /** A command for tests: notes what it was given when the simulation applies it. */
    private record NoteCommand(int nation, long sequence, byte[] payload, List<String> sink) implements Command {
        @Override
        public void apply(Simulation simulation) {
            sink.add("nation=" + nation + " sequence=" + sequence + " bytes=" + payload.length + " day=" + simulation.clock().day());
        }
    }

    private final List<String> applied = new CopyOnWriteArrayList<>();
    private final List<String> log = new CopyOnWriteArrayList<>();
    private GameServer server;

    private final GameServer.CommandDecoder noteDecoder = (nation, sequence, type, payload) -> {
        if (type != 1) {
            throw new IllegalArgumentException("unknown command type " + type);
        }
        return new NoteCommand(nation, sequence, payload, applied);
    };

    private GameServer start(GameServer.Options options, GameServer.Settings settings) {
        server = new GameServer(options, noteDecoder, settings);
        server.setLog(log::add);
        server.start();
        return server;
    }

    private GameServer multiplayer(String password) {
        return start(GameServer.Options.multiplayer(CONFIG, Speed.X5, password), FAST);
    }

    @AfterEach
    void stop() {
        if (server != null) {
            server.close();
        }
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(10);
        }
    }

    @Test
    void theWelcomeCarriesTheWorldConfigItsFingerprintTheModeAndTheNations() throws IOException {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", Protocol.SPECTATOR)) {
            Message.Welcome welcome = ada.welcome;
            assertThat(welcome.config()).isEqualTo(CONFIG);
            assertThat(welcome.worldFingerprint()).isEqualTo(WorldGenerator.generate(CONFIG).fingerprint());
            assertThat(welcome.mode()).isEqualTo(Mode.MULTIPLAYER);
            assertThat(welcome.fixedSpeed()).isEqualTo(Speed.X5);
            assertThat(welcome.nations()).extracting(NationInfo::nation).containsExactly(0, 1);
            assertThat(welcome.nations()).allMatch(nation -> !nation.name().isEmpty() && nation.holder().isEmpty());
        }
    }

    @Test
    void aClientFromADifferentProtocolVersionIsToldBothVersions() throws IOException {
        multiplayer("");
        try (TestPlayer old = TestPlayer.connect(server)) {
            old.send(new Message.Hello(Protocol.VERSION + 1, "Ada", ""));
            assertThat(old.refusal()).contains("protocol version " + Protocol.VERSION).contains("" + (Protocol.VERSION + 1));
            assertThat(old.endsWithin(2000)).isTrue();
        }
    }

    @Test
    void theFirstMessageMustBeAHello() throws IOException {
        multiplayer("");
        try (TestPlayer player = TestPlayer.connect(server)) {
            player.send(new Message.Chat("x", "hi"));
            assertThat(player.refusal()).isEqualTo("the first message must be a hello");
        }
    }

    @Test
    void aPasswordIsCheckedWhenTheServerHasOne() throws IOException {
        multiplayer("letmein");
        try (TestPlayer wrong = TestPlayer.connect(server)) {
            wrong.send(new Message.Hello(Protocol.VERSION, "Ada", "nope"));
            assertThat(wrong.refusal()).isEqualTo("wrong password");
        }
        try (TestPlayer right = TestPlayer.join(server, "Ada", "letmein", 0)) {
            assertThat(right.nation).isEqualTo(0);
        }
    }

    @Test
    void aServerWithoutAPasswordIgnoresWhatTheClientSends() throws IOException {
        multiplayer("");
        try (TestPlayer player = TestPlayer.join(server, "Ada", "whatever", 0)) {
            assertThat(player.nation).isEqualTo(0);
        }
    }

    @Test
    void badNamesAndNamesAlreadyConnectedAreRefused() throws IOException {
        multiplayer("");
        try (TestPlayer blank = TestPlayer.connect(server)) {
            blank.send(new Message.Hello(Protocol.VERSION, " ", ""));
            assertThat(blank.refusal()).contains("name");
        }
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0);
                TestPlayer second = TestPlayer.connect(server)) {
            second.send(new Message.Hello(Protocol.VERSION, "Ada", ""));
            assertThat(second.refusal()).isEqualTo("the name 'Ada' is already connected");
            assertThat(ada.transport.isOpen()).isTrue();
        }
    }

    @Test
    void aNationLedBySomeoneElseIsRefusedAndAFreeOneIsGiven() throws IOException {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0);
                TestPlayer bo = TestPlayer.connect(server)) {
            bo.send(new Message.Hello(Protocol.VERSION, "Bo", ""));
            Message.Welcome welcome = bo.next(Message.Welcome.class);
            assertThat(welcome.nations().get(0).holder()).isEqualTo("Ada");
            bo.send(new Message.ChooseNation(0));
            assertThat(bo.refusal()).contains("already led by Ada");
            assertThat(ada.nation).isZero();
        }
        try (TestPlayer bo = TestPlayer.join(server, "Bo", 1)) {
            assertThat(bo.nation).isEqualTo(1);
        }
    }

    @Test
    void aSpectatorSeesTheWorldButCannotGiveCommands() throws IOException {
        multiplayer("");
        try (TestPlayer watcher = TestPlayer.join(server, "Wanda", Protocol.SPECTATOR)) {
            assertThat(watcher.nation).isEqualTo(Protocol.SPECTATOR);
            assertThat(watcher.next(Message.SnapshotMessage.class).snapshot().camps()).hasSize(2);
            watcher.send(new Message.CommandMessage(1, 1, new byte[0]));
            Message.CommandResult result = watcher.next(Message.CommandResult.class);
            assertThat(result.accepted()).isFalse();
            assertThat(result.reason()).isEqualTo("spectators cannot give commands");
        }
        assertThat(applied).isEmpty();
    }

    @Test
    void snapshotsStartAtOnceAndAdvanceInAMultiplayerWorldWithoutAnyoneAskingForIt() throws IOException {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            Message.SnapshotMessage first = ada.next(Message.SnapshotMessage.class);
            assertThat(first.paused()).isFalse();
            assertThat(first.speed()).isEqualTo(Speed.X5);
            long day = first.snapshot().day();
            Message.SnapshotMessage later;
            do {
                later = ada.next(Message.SnapshotMessage.class);
            } while (later.snapshot().day() <= day + 2);
            assertThat(later.snapshot().day()).isGreaterThan(day);
        }
    }

    @Test
    void aSoloWorldStartsPausedAndTheClockMessagesWork() throws Exception {
        start(GameServer.Options.solo(CONFIG), FAST);
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            Message.SnapshotMessage first = ada.next(Message.SnapshotMessage.class);
            assertThat(first.paused()).isTrue();
            assertThat(first.snapshot().day()).isZero();

            ada.send(new Message.ClockMessage(1, ClockAction.SET_SPEED, Speed.MAX));
            assertThat(ada.next(Message.CommandResult.class)).isEqualTo(new Message.CommandResult(1, true, ""));
            Message.SnapshotMessage running;
            do {
                running = ada.next(Message.SnapshotMessage.class);
            } while (running.paused() || running.snapshot().day() < 30);
            assertThat(running.speed()).isEqualTo(Speed.MAX);

            ada.send(new Message.ClockMessage(2, ClockAction.PAUSE, Speed.X1));
            assertThat(ada.next(Message.CommandResult.class).accepted()).isTrue();
            Message.SnapshotMessage paused;
            do {
                paused = ada.next(Message.SnapshotMessage.class);
            } while (!paused.paused());
            Thread.sleep(150);
            long frozen = server.snapshot().day();
            Thread.sleep(150);
            assertThat(server.snapshot().day()).isEqualTo(frozen);

            ada.send(new Message.ClockMessage(3, ClockAction.RESUME, Speed.X1));
            assertThat(ada.next(Message.CommandResult.class).accepted()).isTrue();
            waitUntil(() -> server.snapshot().day() > frozen);
        }
    }

    @Test
    void aMultiplayerWorldRefusesClockMessagesAndKeepsItsSpeed() throws IOException {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            ada.send(new Message.ClockMessage(7, ClockAction.PAUSE, Speed.X1));
            Message.CommandResult result = ada.next(Message.CommandResult.class);
            assertThat(result.sequence()).isEqualTo(7);
            assertThat(result.accepted()).isFalse();
            assertThat(result.reason()).isEqualTo("the clock is fixed in a multiplayer world");
            assertThat(ada.next(Message.SnapshotMessage.class).paused()).isFalse();
        }
    }

    @Test
    void aWorldCanStartAtASavedDayAndSpeedAndPaused() throws IOException {
        start(new GameServer.Options(CONFIG, Mode.SOLO, Speed.X2, true, "", 40), FAST);
        assertThat(server.snapshot().day()).isEqualTo(40);
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            Message.SnapshotMessage first = ada.next(Message.SnapshotMessage.class);
            assertThat(first.snapshot().day()).isEqualTo(40);
            assertThat(first.paused()).isTrue();
            assertThat(first.speed()).isEqualTo(Speed.X2);
        }
        Simulation direct = Simulation.create(WorldGenerator.generate(CONFIG));
        direct.runDays(40);
        assertThat(server.snapshot()).isEqualTo(worldsim.sim.Snapshot.of(direct));
    }

    @Test
    void theOptionsRefuseAMaxSpeedMultiplayerWorld() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> GameServer.Options.multiplayer(CONFIG, Speed.MAX, ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void thePlayerListTracksJoinsAndLeavesAndANameGetsItsNationBack() throws Exception {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            TestPlayer bo = TestPlayer.join(server, "Bo", 1);
            Message.Players both;
            do {
                both = ada.next(Message.Players.class);
            } while (both.players().size() < 2);
            assertThat(both.players()).containsExactly(new PlayerInfo("Ada", 0, true), new PlayerInfo("Bo", 1, true));

            bo.close();
            Message.Players afterLeaving;
            do {
                afterLeaving = ada.next(Message.Players.class);
            } while (afterLeaving.players().stream().anyMatch(PlayerInfo::connected) && afterLeaving.players().get(1).connected());
            assertThat(afterLeaving.players()).containsExactly(new PlayerInfo("Ada", 0, true), new PlayerInfo("Bo", 1, false));

            try (TestPlayer back = TestPlayer.join(server, "Bo", 0)) {
                assertThat(back.nation).as("Bo asks for nation 0 but gets back nation 1").isEqualTo(1);
            }
        }
    }

    @Test
    void chatIsRelayedWithTheSendersNameToEveryoneAndBlankLinesAreIgnored() throws IOException {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0);
                TestPlayer bo = TestPlayer.join(server, "Bo", 1)) {
            ada.send(new Message.Chat("someone else", "   "));
            ada.send(new Message.Chat("someone else", "  hello all  "));
            assertThat(bo.next(Message.Chat.class)).isEqualTo(new Message.Chat("Ada", "hello all"));
            assertThat(ada.next(Message.Chat.class)).isEqualTo(new Message.Chat("Ada", "hello all"));
        }
    }

    @Test
    void commandsAreBuiltWithTheNationOfTheConnectionAndAppliedOnTheSimulationThread() throws Exception {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 1)) {
            ada.send(new Message.CommandMessage(41, 1, new byte[] {1, 2, 3}));
            Message.CommandResult result = ada.next(Message.CommandResult.class);
            assertThat(result).isEqualTo(new Message.CommandResult(41, true, ""));
            waitUntil(() -> applied.size() == 1);
            assertThat(applied.get(0)).startsWith("nation=1 sequence=41 bytes=3 day=");
        }
    }

    @Test
    void anUnknownCommandTypeIsRefusedWithAReasonAndTheConnectionStaysOpen() throws IOException {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            ada.send(new Message.CommandMessage(5, 99, new byte[0]));
            Message.CommandResult result = ada.next(Message.CommandResult.class);
            assertThat(result.accepted()).isFalse();
            assertThat(result.reason()).isEqualTo("unknown command type 99");
            ada.send(new Message.Ping(3));
            assertThat(ada.next(Message.Pong.class)).isEqualTo(new Message.Pong(3));
        }
        assertThat(applied).isEmpty();
    }

    @Test
    void aConnectionThatNeverFinishesTheHandshakeIsDropped() {
        multiplayer("");
        try (TestPlayer silent = TestPlayer.connect(server)) {
            assertThat(silent.endsWithin(4000)).isTrue();
        }
    }

    @Test
    void aJoinedConnectionThatSaysNothingForTooLongIsDropped() throws Exception {
        start(GameServer.Options.multiplayer(CONFIG, Speed.X1, ""), new GameServer.Settings(20, 100_000, 400, 600, 64, 32));
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            assertThat(ada.endsWithin(4000)).isTrue();
        }
        waitUntil(() -> server.connectionCount() == 0);
    }

    @Test
    void theServerPingsAndAClientThatAnswersStaysConnected() throws Exception {
        start(GameServer.Options.multiplayer(CONFIG, Speed.X1, ""), new GameServer.Settings(20, 100, 700, 600, 64, 32));
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            int pings = 0;
            long until = System.nanoTime() + 2_500_000_000L;
            while (System.nanoTime() < until) {
                Message message = ada.transport.receive(2_000);
                if (message instanceof Message.Ping ping) {
                    pings++;
                    ada.send(new Message.Pong(ping.token()));
                }
            }
            assertThat(pings).isGreaterThan(5);
            assertThat(ada.transport.isOpen()).isTrue();
        }
    }

    @Test
    void aMessageThatOnlyAServerSendsDropsThatConnectionAndNoOtherOne() throws Exception {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0);
                TestPlayer bo = TestPlayer.join(server, "Bo", 1)) {
            bo.send(new Message.Joined(0));
            assertThat(bo.endsWithin(4000)).isTrue();
            assertThat(ada.transport.isOpen()).isTrue();
            long day = ada.next(Message.SnapshotMessage.class).snapshot().day();
            assertThat(ada.next(Message.SnapshotMessage.class).snapshot().day()).isGreaterThanOrEqualTo(day);
        }
    }

    @Test
    void aFullServerRefusesNewConnections() throws IOException {
        start(GameServer.Options.multiplayer(CONFIG, Speed.X1, ""), new GameServer.Settings(20, 200, 5_000, 600, 64, 2));
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0);
                TestPlayer bo = TestPlayer.join(server, "Bo", 1);
                TestPlayer late = TestPlayer.connect(server)) {
            assertThat(late.refusal()).isEqualTo("the server is full");
            assertThat(ada.transport.isOpen() && bo.transport.isOpen()).isTrue();
        }
    }

    @Test
    void closingTheServerEndsEveryConnectionAndAcceptsNoMore() throws Exception {
        multiplayer("");
        TestPlayer ada = TestPlayer.join(server, "Ada", 0);
        server.close();
        assertThat(ada.endsWithin(4000)).isTrue();
        TestPlayer late = TestPlayer.connect(server);
        assertThat(late.endsWithin(2000)).isTrue();
        ada.close();
        late.close();
    }

    @Test
    void theLogNamesJoinsAndLeaves() throws Exception {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            assertThat(ada.nation).isZero();
        }
        waitUntil(() -> log.stream().anyMatch(line -> line.contains("Ada") && line.contains("disconnected")));
        assertThat(log).anyMatch(line -> line.contains("Ada") && line.contains("joined as nation 0"));
    }
}
