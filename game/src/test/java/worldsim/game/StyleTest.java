package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import worldsim.world.ResourceType;
import worldsim.world.Terrain;

class StyleTest {

    @Test
    void coloursAreParsedAsRrggbb() {
        Style style = Style.parse("a=ff8000\nb = 00ff7f \n# comment\n");
        assertThat(style.color("a")).isEqualTo(0xff8000);
        assertThat(style.color("b")).isEqualTo(0x00ff7f);
        assertThat(style.has("a")).isTrue();
        assertThat(style.has("c")).isFalse();
    }

    @Test
    void aMissingOrMalformedColourNamesTheKey() {
        Style style = Style.parse("bad=12345\nworse=gggggg\n");
        assertThatThrownBy(() -> style.color("nope")).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("'nope'");
        assertThatThrownBy(() -> style.color("bad")).hasMessageContaining("'bad'").hasMessageContaining("12345");
        assertThatThrownBy(() -> style.color("worse")).hasMessageContaining("gggggg");
    }

    @Test
    void theBuiltInStyleColoursEveryTerrainAndEveryResource() {
        Style style = Style.builtIn();
        for (Terrain terrain : Terrain.values()) {
            assertThat(style.has("terrain." + terrain.name())).as("terrain.%s", terrain).isTrue();
            assertThat(style.terrainColor(terrain)).isBetween(0, 0xffffff);
        }
        for (ResourceType type : ResourceType.values()) {
            assertThat(style.has("resource." + type.name())).as("resource.%s", type).isTrue();
        }
    }

    @Test
    void terrainColoursAreAllDifferent() {
        Style style = Style.builtIn();
        Set<Integer> seen = new HashSet<>();
        Arrays.stream(Terrain.values()).forEach(t -> assertThat(seen.add(style.terrainColor(t))).as(t.name()).isTrue());
    }

    @Test
    void theBuiltInStyleHasEveryKeyTheViewerReads() {
        Style style = Style.builtIn();
        for (String key : new String[] {
            "map.water", "map.landNoResource", "map.neutral", "map.happinessLow", "map.happinessHigh",
            "overlay.provinceBorder", "overlay.selection", "overlay.marker", "overlay.markerText",
            "ui.background", "ui.panel", "ui.text", "ui.accent", "ui.button", "ui.buttonActive"}) {
            assertThat(style.color(key)).as(key).isBetween(0, 0xffffff);
        }
    }

    @Test
    void aStyleFileOnDiskCanBeLoadedAndReloadedAfterAnEdit(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("style.properties");
        Files.writeString(file, "map.water=000001\n");
        assertThat(Style.load(file).color("map.water")).isEqualTo(1);
        Files.writeString(file, "map.water=000002\n");
        assertThat(Style.load(file).color("map.water")).isEqualTo(2);
    }

    @Test
    void loadingAMissingFileFails(@TempDir Path dir) {
        assertThatThrownBy(() -> Style.load(dir.resolve("missing.properties"))).isInstanceOf(IOException.class);
    }
}
