package worldsim.game;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import worldsim.world.ResourceType;
import worldsim.world.Terrain;

/**
 * Colours and other look-and-feel values, read from a properties file (see {@code style.properties}
 * in the resources for every key). Colours are {@code rrggbb} hex and are returned as 0xRRGGBB.
 */
public final class Style {

    private static final String BUILT_IN = "/style.properties";

    private final Properties values;

    private Style(Properties values) {
        this.values = values;
    }

    /** The style shipped inside the game. */
    public static Style builtIn() {
        try (InputStream in = Style.class.getResourceAsStream(BUILT_IN)) {
            if (in == null) {
                throw new IllegalStateException("missing built-in resource " + BUILT_IN);
            }
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("cannot read the built-in style", e);
        }
    }

    /** Reads a style file from disk. */
    public static Style load(Path file) throws IOException {
        return parse(Files.readString(file, StandardCharsets.UTF_8));
    }

    public static Style parse(String text) {
        Properties properties = new Properties();
        try (Reader reader = new StringReader(text)) {
            properties.load(reader);
        } catch (IOException e) {
            throw new IllegalArgumentException("cannot parse style", e);
        }
        return new Style(properties);
    }

    public boolean has(String key) {
        return values.getProperty(key) != null;
    }

    /** The colour for a key as 0xRRGGBB; throws if the key is missing or is not six hex digits. */
    public int color(String key) {
        String text = values.getProperty(key);
        if (text == null) {
            throw new IllegalArgumentException("style has no value for '" + key + "'");
        }
        String trimmed = text.trim();
        if (!trimmed.matches("[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("style value for '" + key + "' is not rrggbb: '" + trimmed + "'");
        }
        return Integer.parseInt(trimmed, 16);
    }

    public int terrainColor(Terrain terrain) {
        return color("terrain." + terrain.name());
    }

    public int resourceColor(ResourceType type) {
        return color("resource." + type.name());
    }
}
