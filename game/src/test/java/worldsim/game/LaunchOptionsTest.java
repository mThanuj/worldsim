package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LaunchOptionsTest {

    @Test
    void defaultsAreSeedOneNoResumeAndTheDefaultStatePath() {
        LaunchOptions options = LaunchOptions.parse(new String[0]);
        assertThat(options.config().seed()).isEqualTo(1);
        assertThat(options.config().width()).isEqualTo(200);
        assertThat(options.resume()).isFalse();
        assertThat(options.statePath()).isEqualTo(LaunchOptions.DEFAULT_STATE_PATH);
        assertThat(options.stylePath()).isNull();
        assertThat(options.help()).isFalse();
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
}
