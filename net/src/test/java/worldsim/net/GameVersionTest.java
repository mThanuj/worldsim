package worldsim.net;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GameVersionTest {

    @Test
    void theBuildPutsTheVersionFromGradlePropertiesIntoTheResource() {
        String expected = System.getProperty("worldsim.gameVersion");
        assertThat(expected).as("system property set by net/build.gradle").matches("\\d+\\.\\d+\\.\\d+");
        assertThat(GameVersion.current()).isEqualTo(expected);
    }

    @Test
    void theVersionIsDescribedTogetherWithTheProtocol() {
        assertThat(GameVersion.describe("1.2.3")).isEqualTo("WorldSim 1.2.3 (protocol " + Protocol.VERSION + ")");
        assertThat(GameVersion.describe()).isEqualTo(GameVersion.describe(GameVersion.current()));
    }

    @Test
    void aMissingBlankOrUnfilledVersionIsCalledDev() {
        assertThat(GameVersion.clean(null)).isEqualTo("dev");
        assertThat(GameVersion.clean("  ")).isEqualTo("dev");
        assertThat(GameVersion.clean("@version@")).isEqualTo("dev");
        assertThat(GameVersion.clean(" 0.3.0 ")).isEqualTo("0.3.0");
    }
}
