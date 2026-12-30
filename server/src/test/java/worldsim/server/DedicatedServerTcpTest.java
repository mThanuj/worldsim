package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import worldsim.net.GameClient;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Protocol;
import worldsim.net.RejectedException;
import worldsim.net.TcpTransport;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/** The whole stack over real sockets on the loopback interface; runs under Gradle, not in the sandboxed scratch runner. */
class DedicatedServerTcpTest {

    private static final WorldGenConfig CONFIG = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);

    private final List<String> log = new CopyOnWriteArrayList<>();
    private final List<GameClient> clients = new CopyOnWriteArrayList<>();
    private DedicatedServer running;

    @BeforeEach
    void start() throws IOException {
        running = DedicatedServer.start(new GameServer.Options(CONFIG, worldsim.net.Mode.MULTIPLAYER, Speed.X5, false, "pw", 0), 0, log::add);
    }

    @AfterEach
    void stop() {
        clients.forEach(GameClient::close);
        running.close();
    }

    private GameClient join(String name, String password, int choice) throws IOException {
        GameClient client = GameClient.connect(TcpTransport.connect("127.0.0.1", running.port(), 2000), name, password, choice);
        clients.add(client);
        return client;
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(10);
        }
    }

    @Test
    void aClientJoinsOverTcpAndSeesTheWorldAdvance() throws Exception {
        GameClient ada = join("Ada", "pw", GameClient.FIRST_FREE);
        assertThat(ada.nation()).isZero();
        assertThat(ada.world().fingerprint()).isEqualTo(running.server().world().fingerprint());
        long day = ada.snapshot().day();
        waitUntil(() -> ada.snapshot().day() > day + 3);
        assertThat(ada.speed()).isEqualTo(Speed.X5);
        assertThat(log).anyMatch(line -> line.contains("Ada") && line.contains("joined as nation 0"));
    }

    @Test
    void aWrongPasswordIsRefusedOverTcpWithItsReason() {
        assertThatThrownBy(() -> join("Ada", "nope", 0)).isInstanceOf(RejectedException.class).hasMessage("wrong password");
    }

    @Test
    void twoClientsSeeEachOtherAndADroppedSocketFreesTheConnectionButKeepsTheNation() throws Exception {
        GameClient ada = join("Ada", "pw", GameClient.FIRST_FREE);
        GameClient bo = join("Bo", "pw", GameClient.FIRST_FREE);
        waitUntil(() -> ada.players().size() == 2);
        assertThat(bo.nation()).isEqualTo(1);
        bo.close();
        waitUntil(() -> ada.players().contains(new PlayerInfo("Bo", 1, false)));
        GameClient back = join("Bo", "pw", GameClient.FIRST_FREE);
        assertThat(back.nation()).isEqualTo(1);
    }

    @Test
    void junkOnTheWireDropsOnlyThatConnection() throws Exception {
        GameClient ada = join("Ada", "pw", 0);
        Random random = new Random(7);
        for (int i = 0; i < 20; i++) {
            try (Socket raw = new Socket("127.0.0.1", running.port())) {
                byte[] junk = new byte[1 + random.nextInt(200)];
                random.nextBytes(junk);
                DataOutputStream out = new DataOutputStream(raw.getOutputStream());
                if (i % 2 == 0) {
                    out.writeInt(junk.length);
                }
                out.write(junk);
                out.flush();
            }
        }
        try (Socket raw = new Socket("127.0.0.1", running.port())) {
            DataOutputStream out = new DataOutputStream(raw.getOutputStream());
            out.writeInt(Protocol.MAX_FRAME_BYTES + 1);
            out.flush();
        }
        long day = ada.snapshot().day();
        waitUntil(() -> ada.snapshot().day() > day);
        assertThat(ada.isConnected()).isTrue();
        waitUntil(() -> running.server().connectionCount() == 1);
    }

    @Test
    void theServerPortIsReportedAndClosingStopsAcceptingConnections() throws Exception {
        int port = running.port();
        assertThat(port).isGreaterThan(0);
        running.close();
        assertThatThrownBy(() -> TcpTransport.connect("127.0.0.1", port, 500)).isInstanceOf(IOException.class);
    }
}
