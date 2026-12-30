package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.net.GameClient;
import worldsim.net.GameVersion;
import worldsim.net.Protocol;
import worldsim.sim.Speed;

class StartScreenTest {

    /** Builds the screen inside a headless application, runs the check against it and disposes it. */
    private interface Check {
        void run(StartScreen screen, List<StartRequest> requests);
    }

    private static void withScreen(LaunchOptions options, Check check) {
        List<StartRequest> requests = new ArrayList<>();
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                StartScreen screen = new StartScreen(Style.builtIn(), options, requests::add);
                screen.resize(1280, 800);
                check.run(screen, requests);
                screen.draw(0.016f);
                screen.dispose();
            }
        }, 2);
    }

    private static Actor actor(StartScreen screen, String name) {
        Actor actor = screen.stage().getRoot().findActor(name);
        assertThat(actor).as(name).isNotNull();
        return actor;
    }

    private static void click(StartScreen screen, String name) {
        actor(screen, name).fire(new ChangeListener.ChangeEvent());
    }

    /** Picks one of the toggle buttons, as a mouse click would. */
    private static void choose(StartScreen screen, String name) {
        ((TextButton) actor(screen, name)).setChecked(true);
    }

    private static void type(StartScreen screen, String field, String text) {
        ((TextField) actor(screen, field)).setText(text);
    }

    private static String status(StartScreen screen) {
        return ((Label) actor(screen, "status")).getText().toString();
    }

    @Test
    void theGameVersionIsShown() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) ->
                assertThat(((Label) actor(screen, "version")).getText().toString()).isEqualTo(GameVersion.describe()));
    }

    @Test
    void theFieldsStartWithTheCommandLineValues() {
        LaunchOptions options = LaunchOptions.parse(
                new String[] {"--name", "Ada", "--seed", "7", "--port", "6000", "--speed", "5", "--password", "pw", "--solo"});
        withScreen(options, (screen, requests) -> {
            assertThat(((TextField) actor(screen, "name")).getText()).isEqualTo("Ada");
            assertThat(((TextField) actor(screen, "seed")).getText()).isEqualTo("7");
            assertThat(((TextField) actor(screen, "host-port")).getText()).isEqualTo("6000");
            assertThat(((TextField) actor(screen, "host-password")).getText()).isEqualTo("pw");
            assertThat(((TextButton) actor(screen, "speed-5")).isChecked()).isTrue();
            assertThat(((TextButton) actor(screen, "speed-1")).isChecked()).isFalse();
            assertThat(((TextButton) actor(screen, "nation-auto")).isChecked()).isTrue();
        });
    }

    @Test
    void playingAloneHandsOverASoloRequest() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            type(screen, "name", "Ada");
            type(screen, "seed", "12");
            click(screen, "solo");
            assertThat(requests).hasSize(1);
            assertThat(requests.get(0).mode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
            assertThat(requests.get(0).seed()).isEqualTo(12);
            assertThat(requests.get(0).name()).isEqualTo("Ada");
        });
    }

    @Test
    void hostingHandsOverThePortSpeedAndPassword() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            type(screen, "host-port", "5555");
            type(screen, "host-password", "secret");
            choose(screen, "speed-2");
            click(screen, "host");
            assertThat(requests).hasSize(1);
            StartRequest request = requests.get(0);
            assertThat(request.mode()).isEqualTo(LaunchOptions.PlayMode.HOST);
            assertThat(request.port()).isEqualTo(5555);
            assertThat(request.password()).isEqualTo("secret");
            assertThat(request.speed()).isEqualTo(Speed.X2);
        });
    }

    @Test
    void joiningHandsOverTheAddressAndTheChosenNation() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            type(screen, "join-address", "10.0.0.7:4000");
            type(screen, "join-password", "pw");
            click(screen, "join");
            choose(screen, "nation-spectate");
            click(screen, "join");
            assertThat(requests).hasSize(2);
            assertThat(requests.get(0).nation()).isEqualTo(GameClient.FIRST_FREE);
            assertThat(requests.get(1).nation()).isEqualTo(Protocol.SPECTATOR);
            assertThat(requests.get(1).joinHost()).isEqualTo("10.0.0.7");
            assertThat(requests.get(1).port()).isEqualTo(4000);
            assertThat(requests.get(1).password()).isEqualTo("pw");
        });
    }

    @Test
    void aFormThatIsNotValidSaysWhatIsWrongAndHandsOverNothing() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            type(screen, "name", "");
            click(screen, "solo");
            assertThat(status(screen)).isEqualTo("Please type your name.");
            type(screen, "name", "Ada");
            click(screen, "join");
            assertThat(status(screen)).startsWith("Type the host's address");
            type(screen, "host-port", "x");
            click(screen, "host");
            assertThat(status(screen)).isEqualTo("The port must be a number from 0 to 65535.");
            assertThat(requests).isEmpty();
        });
    }

    @Test
    void whileBusyTheButtonsDoNothingAndStatusLinesCanBeShown() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            screen.setBusy(true);
            screen.showStatus("Joining...", false);
            click(screen, "solo");
            click(screen, "host");
            click(screen, "join");
            assertThat(requests).isEmpty();
            assertThat(status(screen)).isEqualTo("Joining...");
            screen.setBusy(false);
            click(screen, "solo");
            assertThat(requests).hasSize(1);
        });
    }
}
