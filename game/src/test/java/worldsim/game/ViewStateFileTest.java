package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import worldsim.sim.Speed;

class ViewStateFileTest {

    private static final ViewState STATE =
            new ViewState(42, 1234, Speed.X5, false, MapMode.HAPPINESS, 123.5, 67.25, 9.75, 17);

    @Test
    void aStateSurvivesAPropertiesRoundTrip() {
        assertThat(ViewState.fromProperties(STATE.toProperties())).contains(STATE);
    }

    @Test
    void aStateSurvivesBeingWrittenToAndReadFromAFile(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("nested").resolve("view-state.properties");
        ViewStateFile.save(file, STATE);
        assertThat(ViewStateFile.load(file)).contains(STATE);
    }

    @Test
    void savingAgainReplacesTheOldStateAndLeavesNoTemporaryFiles(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("view-state.properties");
        ViewStateFile.save(file, STATE);
        ViewState later = new ViewState(42, 9999, Speed.MAX, true, MapMode.TERRAIN, 1, 2, 3, -1);
        ViewStateFile.save(file, later);
        assertThat(ViewStateFile.load(file)).contains(later);
        try (var files = Files.list(dir)) {
            assertThat(files.map(p -> p.getFileName().toString())).containsExactly("view-state.properties");
        }
    }

    @Test
    void aMissingFileGivesNoState(@TempDir Path dir) {
        assertThat(ViewStateFile.load(dir.resolve("none.properties"))).isEmpty();
        assertThat(ViewStateFile.load(dir)).isEmpty();
    }

    @Test
    void garbageGivesNoState(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("view-state.properties");
        Files.writeString(file, "this is not\u0000 a properties file at all \\uZZZZ");
        assertThat(ViewStateFile.load(file)).isEmpty();
    }

    @Test
    void aMissingOrInvalidValueGivesNoState() {
        for (String key : new String[] {"seed", "day", "speed", "paused", "mode", "camera.x", "camera.y", "camera.zoom", "selected"}) {
            Properties missing = STATE.toProperties();
            missing.remove(key);
            assertThat(ViewState.fromProperties(missing)).as("missing %s", key).isEmpty();
        }
        assertThat(withValue("speed", "WARP")).isEmpty();
        assertThat(withValue("mode", "SPACE")).isEmpty();
        assertThat(withValue("paused", "maybe")).isEmpty();
        assertThat(withValue("day", "-1")).isEmpty();
        assertThat(withValue("day", "soon")).isEmpty();
        assertThat(withValue("camera.zoom", "0")).isEmpty();
        assertThat(withValue("camera.x", "NaN")).isEmpty();
        assertThat(withValue("selected", "-2")).isEmpty();
    }

    private static java.util.Optional<ViewState> withValue(String key, String value) {
        Properties properties = STATE.toProperties();
        properties.setProperty(key, value);
        return ViewState.fromProperties(properties);
    }
}
