package worldsim.desktop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DevSettingsTest {

    @Test
    void theSeedBecomesAGameArgument(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("dev.properties");
        Files.writeString(file, "seed=42\n");
        assertThat(DevSettings.load(file).gameArgs()).containsExactly("--seed", "42");
    }

    @Test
    void aMissingFileOrAnEmptyOneMeansNoArguments(@TempDir Path dir) throws IOException {
        assertThat(DevSettings.load(dir.resolve("missing.properties")).gameArgs()).isEmpty();
        Path empty = dir.resolve("empty.properties");
        Files.writeString(empty, "");
        assertThat(DevSettings.load(empty).gameArgs()).isEmpty();
    }

    @Test
    void commentsBlankLinesAndSurroundingSpacesAreIgnored(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("dev.properties");
        Files.writeString(file, "# the world\n\n  seed = 7  \n! another comment\n");
        assertThat(DevSettings.load(file).gameArgs()).containsExactly("--seed", "7");
    }

    @Test
    void anUnknownSettingNamesItselfAndTheKnownOnes(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("dev.properties");
        Files.writeString(file, "sead=1\n");
        assertThatThrownBy(() -> DevSettings.load(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown setting 'sead' (known: seed)");
    }

    @Test
    void aSeedThatIsNotAWholeNumberIsRejectedWithItsValue(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("dev.properties");
        Files.writeString(file, "seed=abc\n");
        assertThatThrownBy(() -> DevSettings.load(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("seed must be a whole number, got 'abc'");
        Files.writeString(file, "seed=\n");
        assertThatThrownBy(() -> DevSettings.load(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("seed must be a whole number, got ''");
    }

    @Test
    void aNegativeSeedIsAllowedBecauseTheGameAcceptsAnyLong(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("dev.properties");
        Files.writeString(file, "seed=-5\n");
        assertThat(DevSettings.load(file).gameArgs()).containsExactly("--seed", "-5");
    }
}
