package worldsim.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import worldsim.world.gen.WorldGenConfig;

class CliOptionsTest {

    @Test
    void noArgumentsGivesTheDefaultWorldWithSeedOne() {
        CliOptions options = CliOptions.parse(new String[] {});
        assertThat(options.config()).isEqualTo(WorldGenConfig.defaults(1));
        assertThat(options.mapMode()).isNull();
        assertThat(options.help()).isFalse();
    }

    @Test
    void parsesEveryOption() {
        CliOptions options = CliOptions.parse(new String[] {
            "--seed", "99", "--width", "120", "--height", "80", "--land", "0.5",
            "--provinces", "40", "--nations", "4", "--villages", "10", "--map", "Province"
        });
        assertThat(options.config()).isEqualTo(new WorldGenConfig(99, 120, 80, 0.5, 40, 4, 10));
        assertThat(options.mapMode()).isEqualTo(AsciiMapRenderer.Mode.PROVINCE);
    }

    @Test
    void helpShortCircuits() {
        assertThat(CliOptions.parse(new String[] {"--help"}).help()).isTrue();
        assertThat(CliOptions.usage()).contains("--seed", "--map");
    }

    @Test
    void rejectsBadInputWithAReadableMessage() {
        assertThatThrownBy(() -> CliOptions.parse(new String[] {"--bogus"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown option: --bogus");
        assertThatThrownBy(() -> CliOptions.parse(new String[] {"--seed"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("missing value for --seed");
        assertThatThrownBy(() -> CliOptions.parse(new String[] {"--seed", "abc"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("--seed expects a whole number, got 'abc'");
        assertThatThrownBy(() -> CliOptions.parse(new String[] {"--map", "heat"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown map mode 'heat'");
        assertThatThrownBy(() -> CliOptions.parse(new String[] {"--land", "5"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("landRatio");
    }
}
