package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import worldsim.net.GameClient;
import worldsim.net.InMemoryTransport;
import worldsim.net.Message;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Mode;
import worldsim.net.Protocol;
import worldsim.sim.Command;
import worldsim.sim.Simulation;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

/** A real {@link GameServer} and real {@link GameClient}s joined by in-memory transports: no scripts. */
class EndToEndTest {

    private static final WorldGenConfig CONFIG = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);
    private static final GameServer.Settings FAST = new GameServer.Settings(20, 200, 5_000, 2_000, 64, 32);

    private record NoteCommand(int nation, long sequence, List<String> sink) implements Command {
        @Override
        public void apply(Simulation simulation) {
            sink.add("nation=" + nation + " sequence=" + sequence);
        }
    }

    private final List<String> applied = new CopyOnWriteArrayList<>();
    private final List<GameClient> clients = new CopyOnWriteArrayList<>();
    private GameServer server;

    private GameClient join(String name, int choice) throws IOException {
        InMemoryTransport.Pair pair = InMemoryTransport.pair(name, "server");
        server.accept(pair.second());
        GameClient client = GameClient.connect(pair.first(), name, "", choice);
        clients.add(client);
        return client;
    }

    private void startServer(GameServer.Options options) {
        server = new GameServer(
                options,
                (nation, sequence, type, payload) -> {
                    if (type != 1) {
                        throw new IllegalArgumentException("unknown command type " + type);
                    }
                    return new NoteCommand(nation, sequence, applied);
                },
                FAST);
        server.start();
    }

    @AfterEach
    void stop() {
        clients.forEach(GameClient::close);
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
    void aSoloPlayerRunsTheClockThroughTheServerAndSeesTheSameSimulationAsOneSteppedDirectly() throws Exception {
        startServer(GameServer.Options.solo(CONFIG));
        GameClient client = join("Ada", GameClient.FIRST_FREE);
        assertThat(client.mode()).isEqualTo(Mode.SOLO);
        assertThat(client.nation()).isZero();
        assertThat(client.world().fingerprint()).isEqualTo(WorldGenerator.generate(CONFIG).fingerprint());
        assertThat(client.isPaused()).isTrue();

        client.setSpeed(Speed.MAX);
        waitUntil(() -> client.snapshot().day() >= 60);
        client.pause();
        waitUntil(client::isPaused);
        Thread.sleep(150);
        Snapshot seen = client.snapshot();
        Simulation direct = Simulation.create(WorldGenerator.generate(CONFIG));
        direct.runDays((int) seen.day());
        assertThat(seen).isEqualTo(Snapshot.of(direct));
    }

    @Test
    void twoPlayersSeeEachOtherChatAndLeaveAndComeBackToTheirNation() throws Exception {
        startServer(GameServer.Options.multiplayer(CONFIG, Speed.X5, ""));
        GameClient ada = join("Ada", GameClient.FIRST_FREE);
        GameClient bo = join("Bo", GameClient.FIRST_FREE);
        assertThat(ada.nation()).isZero();
        assertThat(bo.nation()).isEqualTo(1);
        waitUntil(() -> ada.players().size() == 2 && bo.players().size() == 2);
        assertThat(ada.players()).containsExactly(new PlayerInfo("Ada", 0, true), new PlayerInfo("Bo", 1, true));

        ada.sendChat("hello");
        waitUntil(() -> !bo.drainChat().isEmpty());

        bo.close();
        waitUntil(() -> ada.players().stream().anyMatch(player -> player.name().equals("Bo") && !player.connected()));
        GameClient back = join("Bo", GameClient.FIRST_FREE);
        assertThat(back.nation()).isEqualTo(1);
        waitUntil(() -> ada.players().stream().allMatch(PlayerInfo::connected));
    }

    @Test
    void aMultiplayerWorldAdvancesForEveryoneAndRefusesTheClock() throws Exception {
        startServer(GameServer.Options.multiplayer(CONFIG, Speed.X5, ""));
        GameClient ada = join("Ada", 0);
        long start = ada.snapshot().day();
        waitUntil(() -> ada.snapshot().day() > start + 3);
        assertThat(ada.isPaused()).isFalse();
        assertThat(ada.speed()).isEqualTo(Speed.X5);
        ada.pause();
        waitUntil(() -> !ada.drainResults().isEmpty());
        long after = ada.snapshot().day();
        waitUntil(() -> ada.snapshot().day() > after);
    }

    @Test
    void aSpectatorWatchesAndAPlayerCommandReachesTheSimulationWithItsNation() throws Exception {
        startServer(GameServer.Options.multiplayer(CONFIG, Speed.X5, ""));
        GameClient ada = join("Ada", 1);
        GameClient watcher = join("Wanda", Protocol.SPECTATOR);
        assertThat(watcher.nation()).isEqualTo(Protocol.SPECTATOR);

        long sequence = ada.sendCommand(1, new byte[0]);
        waitUntil(() -> applied.size() == 1);
        assertThat(applied.get(0)).isEqualTo("nation=1 sequence=" + sequence);
        assertThat(ada.drainResults()).containsExactly(new Message.CommandResult(sequence, true, ""));

        watcher.sendCommand(1, new byte[0]);
        waitUntil(() -> !watcher.drainResults().isEmpty());
        assertThat(applied).hasSize(1);
    }

    @Test
    void aClientIsToldWhenTheServerStops() throws Exception {
        startServer(GameServer.Options.multiplayer(CONFIG, Speed.X5, ""));
        GameClient ada = join("Ada", 0);
        server.close();
        waitUntil(() -> !ada.isConnected());
        assertThat(ada.disconnectReason()).isNotEmpty();
    }
}
