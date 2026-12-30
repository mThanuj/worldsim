package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import worldsim.net.Mode;
import worldsim.sim.Simulation;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class SessionTest {

    private static final WorldGenConfig CONFIG = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(5);
        }
    }

    @Test
    void aSoloSessionJoinsAsTheFirstNationOfTheWorldItBuilt() throws IOException {
        try (Session session = Session.solo(CONFIG, 0, Speed.X1, true)) {
            assertThat(session.client().nation()).isZero();
            assertThat(session.client().mode()).isEqualTo(Mode.SOLO);
            assertThat(session.client().isPaused()).isTrue();
            assertThat(session.client().snapshot().day()).isZero();
            assertThat(session.client().world().fingerprint()).isEqualTo(WorldGenerator.generate(CONFIG).fingerprint());
        }
    }

    @Test
    void aSoloSessionCanStartAtASavedDaySpeedAndPausedState() throws IOException {
        try (Session session = Session.solo(CONFIG, 25, Speed.X2, true)) {
            Snapshot seen = session.client().snapshot();
            Simulation direct = Simulation.create(WorldGenerator.generate(CONFIG));
            direct.runDays(25);
            assertThat(seen).isEqualTo(Snapshot.of(direct));
            assertThat(session.client().speed()).isEqualTo(Speed.X2);
            assertThat(session.client().isPaused()).isTrue();
        }
    }

    @Test
    void theClockButtonsReachTheServerAndComeBackInTheSnapshots() throws Exception {
        try (Session session = Session.solo(CONFIG, 0, Speed.X1, true)) {
            session.client().setSpeed(Speed.MAX);
            waitUntil(() -> session.client().snapshot().day() > 20 && !session.client().isPaused());
            session.client().pause();
            waitUntil(() -> session.client().isPaused());
        }
    }

    @Test
    void closingTheSessionDisconnectsTheClientAndStopsTheServer() throws IOException {
        Session session = Session.solo(CONFIG, 0, Speed.X1, false);
        session.close();
        assertThat(session.client().isConnected()).isFalse();
    }
}
