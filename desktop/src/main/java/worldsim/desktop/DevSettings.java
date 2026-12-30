package worldsim.desktop;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.TreeSet;

/**
 * The settings of the dev loop, read from a properties file (see {@code scripts/dev.properties}) so
 * the loop can keep running while they change. Each setting becomes game arguments; the dev launcher
 * reads the file again on every start.
 */
public final class DevSettings {

    private final List<String> gameArgs;

    private DevSettings(List<String> gameArgs) {
        this.gameArgs = List.copyOf(gameArgs);
    }

    /** The command-line arguments these settings give the game, in a fixed order. */
    public List<String> gameArgs() {
        return gameArgs;
    }

    /**
     * Reads the settings. A missing file means no settings. Throws {@link IllegalArgumentException}
     * with a readable message for an unknown setting or a value that does not fit.
     */
    public static DevSettings load(Path file) {
        Properties properties = new Properties();
        if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                properties.load(reader);
            } catch (IOException e) {
                throw new IllegalArgumentException("cannot read the settings file: " + e.getMessage());
            }
        }
        for (String key : new TreeSet<>(properties.stringPropertyNames())) {
            if (!key.equals("seed")) {
                throw new IllegalArgumentException("unknown setting '" + key + "' (known: seed)");
            }
        }
        List<String> args = new ArrayList<>();
        String seed = properties.getProperty("seed");
        if (seed != null) {
            seed = seed.strip();
            try {
                Long.parseLong(seed);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("seed must be a whole number, got '" + seed + "'");
            }
            args.add("--seed");
            args.add(seed);
        }
        return new DevSettings(args);
    }
}
