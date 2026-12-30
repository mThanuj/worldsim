package worldsim.net;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.EOFException;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

/** Tests the client against a server played by the test itself, so every message is scripted. */
class GameClientTest {

    private static final WorldGenConfig CONFIG = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);
    private static final long FINGERPRINT = WorldGenerator.generate(CONFIG).fingerprint();
    private static final GameClient.Timeouts QUICK = new GameClient.Timeouts(1500, 5000);

    private ExecutorService executor;
    private InMemoryTransport.Pair pair;
    private Transport server;

    @BeforeEach
    void setUp() {
        executor = Executors.newCachedThreadPool();
        pair = InMemoryTransport.pair("client", "server");
        server = pair.second();
    }

    @AfterEach
    void tearDown() {
        pair.first().close();
        pair.second().close();
        executor.shutdownNow();
    }

    private static Snapshot snapshotOf(long day) {
        return new Snapshot(day, List.of(new CampSnapshot(0, "Varnis", 3, 50, 12, 0.7, 0.6, 100, 1, 0, 0)));
    }

    private static Message.SnapshotMessage snapshotMessage(long day) {
        return new Message.SnapshotMessage(snapshotOf(day), false, Speed.X2);
    }

    private static Message.Welcome welcome(long fingerprint, NationInfo... nations) {
        return new Message.Welcome(CONFIG, fingerprint, Mode.MULTIPLAYER, Speed.X2, 5, List.of(nations));
    }

    private Future<GameClient> connecting(String name, int choice) {
        return executor.submit(() -> GameClient.connect(pair.first(), name, "pw", choice, QUICK));
    }

    private GameClient finishHandshake(Future<GameClient> future, Message.Welcome welcome, int joinedNation) throws Exception {
        Message hello = server.receive(5000);
        assertThat(hello).isEqualTo(new Message.Hello(Protocol.VERSION, "Ada", "pw"));
        server.send(welcome);
        assertThat(server.receive(5000)).isEqualTo(new Message.ChooseNation(joinedNation));
        server.send(new Message.Joined(joinedNation));
        server.send(snapshotMessage(5));
        return future.get(5, TimeUnit.SECONDS);
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(5);
        }
    }

    private static final NationInfo FREE0 = new NationInfo(0, "Varnis", "");
    private static final NationInfo FREE1 = new NationInfo(1, "Eastmoor", "");

    @Test
    void joiningRebuildsTheSameWorldTakesTheChosenNationAndWaitsForTheFirstSnapshot() throws Exception {
        Future<GameClient> future = connecting("Ada", 1);
        GameClient client = finishHandshake(future, welcome(FINGERPRINT, FREE0, FREE1), 1);
        assertThat(client.world().fingerprint()).isEqualTo(FINGERPRINT);
        assertThat(client.nation()).isEqualTo(1);
        assertThat(client.mode()).isEqualTo(Mode.MULTIPLAYER);
        assertThat(client.snapshot()).isEqualTo(snapshotOf(5));
        assertThat(client.speed()).isEqualTo(Speed.X2);
        assertThat(client.isPaused()).isFalse();
        assertThat(client.nations()).containsExactly(FREE0, FREE1);
        assertThat(client.isConnected()).isTrue();
        client.close();
    }

    @Test
    void theChoiceSentIsTheOneAskedForOrTheFirstFreeOrTheOneAlreadyHeld() throws Exception {
        // first free: nation 0 is led by someone else, so nation 1 is chosen
        Future<GameClient> future = connecting("Ada", GameClient.FIRST_FREE);
        server.receive(5000);
        server.send(welcome(FINGERPRINT, new NationInfo(0, "Varnis", "Zed"), FREE1));
        assertThat(server.receive(5000)).isEqualTo(new Message.ChooseNation(1));
        server.send(new Message.Joined(1));
        server.send(snapshotMessage(1));
        future.get(5, TimeUnit.SECONDS).close();
    }

    @Test
    void aNameThatAlreadyLeadsANationAsksForItAndWithNoFreeNationTheClientSpectates() throws Exception {
        Future<GameClient> mine = connecting("Ada", GameClient.FIRST_FREE);
        server.receive(5000);
        server.send(welcome(FINGERPRINT, FREE0, new NationInfo(1, "Eastmoor", "Ada")));
        assertThat(server.receive(5000)).isEqualTo(new Message.ChooseNation(1));
        server.send(new Message.Joined(1));
        server.send(snapshotMessage(1));
        mine.get(5, TimeUnit.SECONDS).close();

        pair = InMemoryTransport.pair("client", "server");
        server = pair.second();
        Future<GameClient> none = connecting("Bo", GameClient.FIRST_FREE);
        server.receive(5000);
        server.send(welcome(FINGERPRINT, new NationInfo(0, "Varnis", "Ada"), new NationInfo(1, "Eastmoor", "Cy")));
        assertThat(server.receive(5000)).isEqualTo(new Message.ChooseNation(Protocol.SPECTATOR));
        server.send(new Message.Joined(Protocol.SPECTATOR));
        server.send(snapshotMessage(1));
        GameClient watcher = none.get(5, TimeUnit.SECONDS);
        assertThat(watcher.nation()).isEqualTo(Protocol.SPECTATOR);
        watcher.close();
    }

    @Test
    void aRefusalAtHelloOrAtTheNationChoiceSurfacesItsReason() throws Exception {
        Future<GameClient> atHello = connecting("Ada", 0);
        server.receive(5000);
        server.send(new Message.Rejected("wrong password"));
        assertThatThrownBy(() -> atHello.get(5, TimeUnit.SECONDS))
                .hasCauseInstanceOf(RejectedException.class)
                .hasRootCauseMessage("wrong password");

        pair = InMemoryTransport.pair("client", "server");
        server = pair.second();
        Future<GameClient> atChoice = connecting("Ada", 0);
        server.receive(5000);
        server.send(welcome(FINGERPRINT, FREE0, FREE1));
        server.receive(5000);
        server.send(new Message.Rejected("Varnis is already led by Zed"));
        assertThatThrownBy(() -> atChoice.get(5, TimeUnit.SECONDS))
                .hasCauseInstanceOf(RejectedException.class)
                .hasRootCauseMessage("Varnis is already led by Zed");
        assertThat(pair.first().isOpen()).as("a failed join closes the transport").isFalse();
    }

    @Test
    void aWorldThatDoesNotMatchTheServersFingerprintIsRefusedWithAClearMessage() throws Exception {
        Future<GameClient> future = connecting("Ada", 0);
        server.receive(5000);
        server.send(welcome(FINGERPRINT + 1, FREE0, FREE1));
        assertThatThrownBy(() -> future.get(5, TimeUnit.SECONDS))
                .hasCauseInstanceOf(IOException.class)
                .hasRootCauseMessage("this copy of the game builds a different world than the server's; use the same version of the game as the server");
        assertThat(pair.first().isOpen()).isFalse();
    }

    @Test
    void aWorldBuiltBeforehandIsUsedIfItsFingerprintMatchesAndRefusedIfItDoesNot() throws Exception {
        World prebuilt = WorldGenerator.generate(CONFIG);
        Future<GameClient> matching = executor.submit(() -> GameClient.connect(pair.first(), "Ada", "pw", 0, QUICK, prebuilt));
        GameClient client = finishHandshake(matching, welcome(FINGERPRINT, FREE0, FREE1), 0);
        assertThat(client.world()).isSameAs(prebuilt);
        client.close();

        pair = InMemoryTransport.pair("client", "server");
        server = pair.second();
        World other = WorldGenerator.generate(new WorldGenConfig(4, 60, 40, 0.40, 10, 2, 0));
        Future<GameClient> wrong = executor.submit(() -> GameClient.connect(pair.first(), "Ada", "pw", 0, QUICK, other));
        server.receive(5000);
        server.send(welcome(FINGERPRINT, FREE0, FREE1));
        assertThatThrownBy(() -> wrong.get(5, TimeUnit.SECONDS))
                .hasCauseInstanceOf(IOException.class)
                .hasRootCauseMessage("this copy of the game builds a different world than the server's; use the same version of the game as the server");
    }

    @Test
    void aServerThatSaysNothingOrHangsUpMidwayFailsTheJoinInsteadOfHanging() throws Exception {
        Future<GameClient> silent = connecting("Ada", 0);
        server.receive(5000);
        assertThatThrownBy(() -> silent.get(10, TimeUnit.SECONDS)).hasCauseInstanceOf(SocketTimeoutException.class);

        pair = InMemoryTransport.pair("client", "server");
        server = pair.second();
        Future<GameClient> hangsUp = connecting("Ada", 0);
        server.receive(5000);
        server.close();
        assertThatThrownBy(() -> hangsUp.get(5, TimeUnit.SECONDS)).hasCauseInstanceOf(EOFException.class);
    }

    @Test
    void aServerThatSendsTheWrongMessageIsRefused() throws Exception {
        Future<GameClient> future = connecting("Ada", 0);
        server.receive(5000);
        server.send(new Message.Pong(1));
        assertThatThrownBy(() -> future.get(5, TimeUnit.SECONDS)).hasCauseInstanceOf(ProtocolException.class);
    }

    @Test
    void joiningFailsIfNoSnapshotFollowsTheJoin() throws Exception {
        Future<GameClient> future = connecting("Ada", 0);
        server.receive(5000);
        server.send(welcome(FINGERPRINT, FREE0, FREE1));
        server.receive(5000);
        server.send(new Message.Joined(0));
        assertThatThrownBy(() -> future.get(10, TimeUnit.SECONDS))
                .hasCauseInstanceOf(IOException.class)
                .hasRootCauseMessage("the server sent no snapshot of the world");
    }

    @Test
    void laterSnapshotsPlayersChatAndResultsAreKeptAndPingsAreAnswered() throws Exception {
        GameClient client = finishHandshake(connecting("Ada", 0), welcome(FINGERPRINT, FREE0, FREE1), 0);
        server.send(new Message.SnapshotMessage(snapshotOf(9), true, Speed.X1));
        waitUntil(() -> client.snapshot().day() == 9);
        assertThat(client.isPaused()).isTrue();
        assertThat(client.speed()).isEqualTo(Speed.X1);

        server.send(new Message.Players(List.of(new PlayerInfo("Ada", 0, true))));
        waitUntil(() -> client.players().size() == 1);
        assertThat(client.players()).containsExactly(new PlayerInfo("Ada", 0, true));

        server.send(new Message.Chat("Bo", "hi"));
        server.send(new Message.Chat("Bo", "there"));
        server.send(new Message.CommandResult(3, false, "nope"));
        waitUntil(() -> client.snapshot().day() == 9);
        Thread.sleep(100);
        assertThat(client.drainChat()).containsExactly(new Message.Chat("Bo", "hi"), new Message.Chat("Bo", "there"));
        assertThat(client.drainChat()).isEmpty();
        assertThat(client.drainResults()).containsExactly(new Message.CommandResult(3, false, "nope"));

        server.send(new Message.Ping(77));
        assertThat(server.receive(5000)).isEqualTo(new Message.Pong(77));
        client.close();
    }

    @Test
    void commandsChatAndClockRequestsAreSentWithGrowingSequenceNumbers() throws Exception {
        GameClient client = finishHandshake(connecting("Ada", 0), welcome(FINGERPRINT, FREE0, FREE1), 0);
        long first = client.sendCommand(4, new byte[] {9, 8});
        client.sendChat("hello");
        client.pause();
        client.resume();
        client.setSpeed(Speed.X5);
        assertThat(first).isEqualTo(1);
        assertThat(server.receive(5000)).isEqualTo(new Message.CommandMessage(1, 4, new byte[] {9, 8}));
        assertThat(server.receive(5000)).isEqualTo(new Message.Chat("", "hello"));
        assertThat(server.receive(5000)).isEqualTo(new Message.ClockMessage(2, ClockAction.PAUSE, Speed.X1));
        assertThat(server.receive(5000)).isEqualTo(new Message.ClockMessage(3, ClockAction.RESUME, Speed.X1));
        assertThat(server.receive(5000)).isEqualTo(new Message.ClockMessage(4, ClockAction.SET_SPEED, Speed.X5));
        client.close();
    }

    @Test
    void whenTheServerGoesAwayTheClientSaysSoAndLaterCallsDoNotThrow() throws Exception {
        GameClient client = finishHandshake(connecting("Ada", 0), welcome(FINGERPRINT, FREE0, FREE1), 0);
        server.close();
        waitUntil(() -> !client.isConnected());
        assertThat(client.disconnectReason()).isNotEmpty();
        client.sendChat("anyone?");
        client.pause();
        assertThat(client.sendCommand(1, new byte[0])).isPositive();
        assertThat(client.snapshot().day()).isEqualTo(5);
    }

    @Test
    void closingTheClientClosesTheTransport() throws Exception {
        GameClient client = finishHandshake(connecting("Ada", 0), welcome(FINGERPRINT, FREE0, FREE1), 0);
        client.close();
        assertThat(client.isConnected()).isFalse();
        assertThat(pair.first().isOpen()).isFalse();
    }
}
