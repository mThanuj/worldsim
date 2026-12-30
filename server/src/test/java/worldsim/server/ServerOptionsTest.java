package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import worldsim.net.Protocol;
import worldsim.sim.Speed;

class ServerOptionsTest {

    @Test
    void theDefaultsAreSeedOneTheDefaultPortAndOneDayPerSecondWithNoPassword() {
        ServerOptions options = ServerOptions.parse(new String[0]);
        assertThat(options.config().seed()).isEqualTo(1);
        assertThat(options.port()).isEqualTo(Protocol.DEFAULT_PORT);
        assertThat(options.speed()).isEqualTo(Speed.X1);
        assertThat(options.password()).isEmpty();
        assertThat(options.help()).isFalse();
    }

    @Test
    void everyOptionIsRead() {
        ServerOptions options = ServerOptions.parse(new String[] {"--seed", "42", "--port", "5000", "--speed", "5", "--password", "pw"});
        assertThat(options.config().seed()).isEqualTo(42);
        assertThat(options.port()).isEqualTo(5000);
        assertThat(options.speed()).isEqualTo(Speed.X5);
        assertThat(options.password()).isEqualTo("pw");
        assertThat(ServerOptions.parse(new String[] {"--speed", "2"}).speed()).isEqualTo(Speed.X2);
        assertThat(ServerOptions.parse(new String[] {"--port", "0"}).port()).isZero();
    }

    @Test
    void helpIsRecognised() {
        assertThat(ServerOptions.parse(new String[] {"--help"}).help()).isTrue();
        assertThat(ServerOptions.usage()).contains("--seed", "--port", "--speed", "--password", "47200");
    }

    @Test
    void badInputGivesAReadableMessage() {
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--speed", "9"})).hasMessage("--speed must be 1, 2 or 5, got '9'");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--speed", "max"})).hasMessage("--speed must be 1, 2 or 5, got 'max'");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--port", "70000"}))
                .hasMessage("--port expects a number from 0 to 65535, got '70000'");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--port", "abc"})).hasMessageContaining("got 'abc'");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--seed", "x"})).hasMessage("--seed expects a whole number, got 'x'");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--seed"})).hasMessage("missing value for --seed");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--bogus"})).hasMessage("unknown option: --bogus");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--password", "x".repeat(65)})).hasMessageContaining("at most 64");
    }
}
