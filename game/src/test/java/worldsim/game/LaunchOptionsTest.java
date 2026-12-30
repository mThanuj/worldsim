package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LaunchOptionsTest {

    @Test
    void defaultsAreSeedOneNoResumeAndNoSavedView() {
        LaunchOptions options = LaunchOptions.parse(new String[0]);
        assertThat(options.config().seed()).isEqualTo(1);
        assertThat(options.config().width()).isEqualTo(200);
        assertThat(options.resume()).isFalse();
        assertThat(options.statePath()).isNull();
        assertThat(options.stylePath()).isNull();
        assertThat(options.help()).isFalse();
    }

    @Test
    void theViewIsSavedOnlyWhenAskedFor() {
        assertThat(LaunchOptions.parse(new String[] {"--solo", "--seed", "3"}).statePath()).isNull();
        assertThat(LaunchOptions.parse(new String[] {"--resume"}).statePath()).isEqualTo(LaunchOptions.DEFAULT_STATE_PATH);
        assertThat(LaunchOptions.parse(new String[] {"--state", "/tmp/s.properties"}).statePath())
                .isEqualTo(Path.of("/tmp/s.properties"));
        assertThat(LaunchOptions.parse(new String[] {"--resume", "--state", "/tmp/s.properties"}).statePath())
                .isEqualTo(Path.of("/tmp/s.properties"));
        assertThat(LaunchOptions.usage()).contains("nothing is saved");
    }

    @Test
    void everyOptionIsParsed() {
        LaunchOptions options = LaunchOptions.parse(
                new String[] {"--seed", "42", "--resume", "--state", "/tmp/s.properties", "--style", "/tmp/style.properties"});
        assertThat(options.config().seed()).isEqualTo(42);
        assertThat(options.resume()).isTrue();
        assertThat(options.statePath()).isEqualTo(Path.of("/tmp/s.properties"));
        assertThat(options.stylePath()).isEqualTo(Path.of("/tmp/style.properties"));
    }

    @Test
    void helpIsRecognised() {
        assertThat(LaunchOptions.parse(new String[] {"--help"}).help()).isTrue();
        assertThat(LaunchOptions.parse(new String[] {"-h"}).help()).isTrue();
        assertThat(LaunchOptions.usage()).contains("--seed", "--resume", "--state", "--style");
    }

    @Test
    void badInputGivesAReadableMessage() {
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--zoom"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown option: --zoom");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--seed"}))
                .hasMessage("missing value for --seed");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--seed", "abc"}))
                .hasMessage("--seed expects a whole number, got 'abc'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--state"}))
                .hasMessage("missing value for --state");
    }

    @Test
    void withNothingSaidTheStartScreenShowsAndTheMultiplayerDefaultsAreReady() {
        LaunchOptions options = LaunchOptions.parse(new String[0]);
        assertThat(options.playMode()).isEqualTo(LaunchOptions.PlayMode.MENU);
        assertThat(options.port()).isEqualTo(worldsim.net.Protocol.DEFAULT_PORT);
        assertThat(options.speed()).isEqualTo(worldsim.sim.Speed.X1);
        assertThat(options.password()).isEmpty();
        assertThat(options.playerName()).isEqualTo("Player");
        assertThat(options.nation()).isEqualTo(worldsim.net.GameClient.FIRST_FREE);
    }

    @Test
    void hostingTakesAPortASpeedAndAPassword() {
        LaunchOptions options = LaunchOptions.parse(
                new String[] {"--host", "--port", "5000", "--speed", "5", "--password", "pw", "--name", "Ada", "--seed", "9"});
        assertThat(options.playMode()).isEqualTo(LaunchOptions.PlayMode.HOST);
        assertThat(options.port()).isEqualTo(5000);
        assertThat(options.speed()).isEqualTo(worldsim.sim.Speed.X5);
        assertThat(options.password()).isEqualTo("pw");
        assertThat(options.playerName()).isEqualTo("Ada");
        assertThat(options.config().seed()).isEqualTo(9);
    }

    @Test
    void joiningTakesAHostWithAnOptionalPortAndANationChoice() {
        LaunchOptions plain = LaunchOptions.parse(new String[] {"--join", "example.org"});
        assertThat(plain.playMode()).isEqualTo(LaunchOptions.PlayMode.JOIN);
        assertThat(plain.joinHost()).isEqualTo("example.org");
        assertThat(plain.port()).isEqualTo(worldsim.net.Protocol.DEFAULT_PORT);

        LaunchOptions withPort = LaunchOptions.parse(new String[] {"--join", "192.168.1.5:5000", "--nation", "3"});
        assertThat(withPort.joinHost()).isEqualTo("192.168.1.5");
        assertThat(withPort.port()).isEqualTo(5000);
        assertThat(withPort.nation()).isEqualTo(3);

        assertThat(LaunchOptions.parse(new String[] {"--join", "h", "--nation", "spectate"}).nation())
                .isEqualTo(worldsim.net.Protocol.SPECTATOR);
        assertThat(LaunchOptions.parse(new String[] {"--join", "h", "--nation", "auto"}).nation())
                .isEqualTo(worldsim.net.GameClient.FIRST_FREE);
    }

    @Test
    void conflictingOrMisplacedOptionsAreExplained() {
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--host", "--join", "h"}))
                .hasMessage("choose only one of --solo, --host and --join");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--solo", "--host"}))
                .hasMessage("choose only one of --solo, --host and --join");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--host", "--resume"}))
                .hasMessage("--resume works only for a solo world");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--join", ":5000"}))
                .hasMessage("--join expects host or host:port, got ':5000'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--join", "h:99999"}))
                .hasMessage("a port is a number from 0 to 65535, got '99999'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--speed", "max"}))
                .hasMessage("--speed must be 1, 2 or 5, got 'max'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--nation", "-2"}))
                .hasMessage("--nation expects a nation number, auto or spectate, got '-2'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--nation", "x"}))
                .hasMessageContaining("got 'x'");
        assertThat(LaunchOptions.usage()).contains("--host", "--join", "--port", "--speed", "--password", "--name", "--nation");
    }

    @Test
    void aSeedOrResumeOrSoloSkipsTheStartScreenButOtherOptionsDoNot() {
        assertThat(LaunchOptions.parse(new String[] {"--seed", "4"}).playMode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
        assertThat(LaunchOptions.parse(new String[] {"--resume"}).playMode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
        assertThat(LaunchOptions.parse(new String[] {"--solo"}).playMode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
        assertThat(LaunchOptions.parse(new String[] {"--name", "Ada", "--port", "5000", "--password", "x"}).playMode())
                .isEqualTo(LaunchOptions.PlayMode.MENU);
        assertThat(LaunchOptions.parse(new String[] {"--state", "/tmp/s", "--style", "/tmp/y"}).playMode())
                .isEqualTo(LaunchOptions.PlayMode.MENU);
    }

    @Test
    void anAddressIsAHostWithAnOptionalPort() {
        assertThat(LaunchOptions.parseAddress("example.org", 47200)).isEqualTo(new LaunchOptions.Address("example.org", 47200));
        assertThat(LaunchOptions.parseAddress(" 10.0.0.5:6000 ", 47200)).isEqualTo(new LaunchOptions.Address("10.0.0.5", 6000));
        assertThatThrownBy(() -> LaunchOptions.parseAddress("", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LaunchOptions.parseAddress("h:x", 1)).hasMessageContaining("got 'x'");
    }
}
