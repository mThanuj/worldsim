package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.ConnectException;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import worldsim.net.GameClient;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Mode;
import worldsim.net.RejectedException;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/** Hosting and joining over real sockets on the loopback interface; runs under Gradle, not in the sandboxed scratch runner. */
class SessionTcpTest {

    private static final WorldGenConfig CONFIG = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(10);
        }
    }

    @Test
    void aHostAndAGuestShareOneWorldAndSeeEachOtherComeAndGo() throws Exception {
        try (Session host = Session.host(CONFIG, Speed.X5, "pw", 0, "Hosty")) {
            assertThat(host.port()).isGreaterThan(0);
            assertThat(host.hostLine()).startsWith("Hosting: others join at ").endsWith(":" + host.port());
            assertThat(host.client().mode()).isEqualTo(Mode.MULTIPLAYER);
            assertThat(host.client().nation()).isZero();

            Session guest = Session.join("127.0.0.1", host.port(), "Gus", "pw", GameClient.FIRST_FREE);
            assertThat(guest.client().nation()).isEqualTo(1);
            assertThat(guest.client().world().fingerprint()).isEqualTo(host.client().world().fingerprint());
            waitUntil(() -> host.client().players().size() == 2 && guest.client().players().size() == 2);
            long day = guest.client().snapshot().day();
            waitUntil(() -> guest.client().snapshot().day() > day + 2);

            guest.close();
            waitUntil(() -> host.client().players().contains(new PlayerInfo("Gus", 1, false)));
        }
    }

    @Test
    void closingTheHostEndsTheGuestsConnection() throws Exception {
        Session host = Session.host(CONFIG, Speed.X5, "", 0, "Hosty");
        Session guest = Session.join("127.0.0.1", host.port(), "Gus", "", GameClient.FIRST_FREE);
        host.close();
        waitUntil(() -> !guest.client().isConnected());
        assertThat(guest.client().disconnectReason()).isNotEmpty();
        guest.close();
    }

    @Test
    void aWrongPasswordNothingListeningAndAPortInUseAreAllExplained() throws Exception {
        try (Session host = Session.host(CONFIG, Speed.X5, "pw", 0, "Hosty")) {
            assertThatThrownBy(() -> Session.join("127.0.0.1", host.port(), "Gus", "nope", GameClient.FIRST_FREE))
                    .isInstanceOf(RejectedException.class)
                    .hasMessage("wrong password");
            assertThatThrownBy(() -> Session.host(CONFIG, Speed.X5, "", host.port(), "Other")).isInstanceOf(IOException.class);
        }
        assertThatThrownBy(() -> Session.join("127.0.0.1", 1, "Gus", "", GameClient.FIRST_FREE)).isInstanceOf(ConnectException.class);
    }
}
