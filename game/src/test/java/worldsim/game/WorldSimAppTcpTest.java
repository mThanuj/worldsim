package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import worldsim.net.GameClient;
import worldsim.net.Mode;
import worldsim.net.Protocol;
import worldsim.net.TcpTransport;
import worldsim.server.DedicatedServer;
import worldsim.server.GameServer;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/** The window hosting and joining over real sockets; runs under Gradle, not in the sandboxed scratch runner. */
class WorldSimAppTcpTest {

    private static final WorldGenConfig SMALL = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);

    private static void waitUntil(BooleanSupplier condition) {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    private static String label(WorldSimApp app, String name) {
        Actor actor = app.hud() != null
                ? app.hud().stage().getRoot().findActor(name)
                : app.startScreen().stage().getRoot().findActor(name);
        return ((Label) actor).getText().toString();
    }

    private static GameClient guest(int port) {
        try {
            return GameClient.connect(TcpTransport.connect("127.0.0.1", port, 2000), "Gus", "", GameClient.FIRST_FREE);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static DedicatedServer server(String password) throws IOException {
        return DedicatedServer.start(GameServer.Options.multiplayer(SMALL, Speed.X5, password), 0, line -> { });
    }

    @Test
    void aHostingWindowRunsAFixedSpeedWorldShowsItsPlayersAndWritesNoViewState(@TempDir Path dir) throws Exception {
        Path state = dir.resolve("view-state.properties");
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(
                new String[] {"--host", "--port", "0", "--speed", "5", "--name", "Hosty", "--state", state.toString()}));
        String[] seen = new String[3];
        HeadlessHarness.run(app, 1280, 800, 6, listener -> {
            assertThat(app.client().mode()).isEqualTo(Mode.MULTIPLAYER);
            assertThat(app.client().speed()).isEqualTo(Speed.X5);
            assertThat(app.client().nation()).isZero();
            assertThat(app.session().port()).isGreaterThan(0);
            assertThat(app.hud().stage().getRoot().findActor("pause").isVisible()).isFalse();
            app.inputHandler().keyDown(com.badlogic.gdx.Input.Keys.SPACE);
            try (GameClient guest = guest(app.session().port())) {
                assertThat(guest.nation()).isEqualTo(1);
                waitUntil(() -> app.client().players().size() == 2);
                app.render();
                seen[0] = label(app, "you");
                seen[1] = label(app, "side");
            }
            waitUntil(() -> app.client().players().stream().noneMatch(player -> player.name().equals("Gus") && player.connected()));
            seen[2] = String.valueOf(app.client().isPaused());
        });
        assertThat(seen[0]).startsWith("You lead ");
        assertThat(seen[1]).contains("Hosting: others join at ").contains("Hosty - ").contains("Gus - ");
        assertThat(seen[2]).as("space does nothing in a multiplayer world").isEqualTo("false");
        assertThat(Files.exists(state)).as("only a solo world saves its view").isFalse();
    }

    @Test
    void aJoiningWindowWatchesTheWorldOfAnotherServerAndSaysSoWhenItEnds(@TempDir Path dir) throws Exception {
        Path state = dir.resolve("view-state.properties");
        DedicatedServer server = server("");
        try {
            WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {
                "--join", "127.0.0.1:" + server.port(), "--name", "Wanda", "--nation", "spectate", "--state", state.toString()}));
            String[] seen = new String[3];
            HeadlessHarness.run(app, 1280, 800, 6, listener -> {
                assertThat(app.client().nation()).isEqualTo(Protocol.SPECTATOR);
                assertThat(app.world().fingerprint()).isEqualTo(server.server().world().fingerprint());
                long day = app.client().snapshot().day();
                waitUntil(() -> app.client().snapshot().day() > day + 2);
                app.render();
                seen[0] = label(app, "you");
                server.close();
                waitUntil(() -> !app.client().isConnected());
                app.render();
                seen[1] = label(app, "side");
                seen[2] = String.valueOf(app.hud().stage().getRoot().findActor("pause").isVisible());
            });
            assertThat(seen[0]).isEqualTo("Watching");
            assertThat(seen[1]).startsWith("Disconnected: ");
            assertThat(seen[2]).isEqualTo("false");
            assertThat(Files.exists(state)).isFalse();
        } finally {
            server.close();
        }
    }

    @Test
    void joiningAServerThatRefusesFailsWithAReadableMessage(@TempDir Path dir) throws Exception {
        try (DedicatedServer server = server("secret")) {
            WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {
                "--join", "127.0.0.1:" + server.port(), "--password", "wrong", "--state", dir.resolve("s").toString()}));
            assertThatThrownBy(() -> HeadlessHarness.run(app, 2))
                    .isInstanceOf(AssertionError.class)
                    .hasMessageContaining("cannot join 127.0.0.1:" + server.port() + ": wrong password");
        }
    }

    @Test
    void hostingOnAPortThatIsTakenFailsWithAReadableMessage(@TempDir Path dir) throws Exception {
        try (DedicatedServer server = server("")) {
            WorldSimApp app = new WorldSimApp(LaunchOptions.parse(
                    new String[] {"--host", "--port", String.valueOf(server.port()), "--state", dir.resolve("s").toString()}));
            assertThatThrownBy(() -> HeadlessHarness.run(app, 2))
                    .isInstanceOf(AssertionError.class)
                    .hasMessageContaining("cannot host on port " + server.port());
        }
    }

    private static void type(WorldSimApp app, String field, String text) {
        ((com.badlogic.gdx.scenes.scene2d.ui.TextField) app.startScreen().stage().getRoot().findActor(field)).setText(text);
    }

    private static void click(WorldSimApp app, String name) {
        app.startScreen().stage().getRoot().findActor(name).fire(new com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent());
    }

    private static boolean renderedUntilInTheWorld(WorldSimApp app) {
        app.render();
        return app.client() != null;
    }

    @Test
    void hostingFromTheStartScreenEntersAHostedWorld(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--state", dir.resolve("s").toString()}));
        Object[] seen = new Object[3];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            type(app, "host-port", "0");
            click(app, "host");
            waitUntil(() -> renderedUntilInTheWorld(app));
            seen[0] = app.client().mode();
            seen[1] = app.session().port() > 0;
            seen[2] = app.startScreen();
        });
        assertThat(seen[0]).isEqualTo(Mode.MULTIPLAYER);
        assertThat(seen[1]).isEqualTo(true);
        assertThat(seen[2]).isNull();
    }

    @Test
    void joiningFromTheStartScreenShowsTheReasonWhenRefusedAndEntersTheWorldOnceItIsFixed(@TempDir Path dir) throws Exception {
        try (DedicatedServer server = server("secret")) {
            WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--state", dir.resolve("s").toString()}));
            String[] seen = new String[3];
            HeadlessHarness.run(app, 1280, 800, 3, listener -> {
                type(app, "join-address", "127.0.0.1:" + server.port());
                type(app, "join-password", "wrong");
                click(app, "join");
                waitUntil(() -> {
                    app.render();
                    return label(app, "status").startsWith("cannot join");
                });
                seen[0] = label(app, "status");
                seen[1] = String.valueOf(app.client() == null && app.startScreen() != null);
                type(app, "join-password", "secret");
                click(app, "join");
                waitUntil(() -> renderedUntilInTheWorld(app));
                seen[2] = String.valueOf(app.client().nation());
            });
            assertThat(seen[0]).isEqualTo("cannot join 127.0.0.1:" + server.port() + ": wrong password");
            assertThat(seen[1]).isEqualTo("true");
            assertThat(seen[2]).isEqualTo("0");
        }
    }
}
