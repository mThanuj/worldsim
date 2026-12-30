package worldsim.net;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * The version of this build of the game. The build writes it into {@code worldsim-version.properties}
 * from {@code gameVersion} in {@code gradle.properties}; it is shown on the start screen and in the
 * server's first line. Whether two players can play together is decided by {@link Protocol#VERSION},
 * not by this number.
 */
public final class GameVersion {

    private static final String RESOURCE = "/worldsim-version.properties";
    private static final String UNKNOWN = "dev";
    private static final String CURRENT = read();

    private GameVersion() {}

    /** The game version, for example {@code "0.3.0"}; {@code "dev"} if the build did not supply one. */
    public static String current() {
        return CURRENT;
    }

    /** The version in words, for example {@code "WorldSim 0.3.0 (protocol 1)"}. */
    public static String describe() {
        return describe(CURRENT);
    }

    static String describe(String version) {
        return "WorldSim " + version + " (protocol " + Protocol.VERSION + ")";
    }

    /** The version if it is a real one; {@code "dev"} for a missing, blank or unfilled ({@code @version@}) value. */
    static String clean(String raw) {
        if (raw == null || raw.isBlank() || raw.startsWith("@")) {
            return UNKNOWN;
        }
        return raw.strip();
    }

    private static String read() {
        try (InputStream in = GameVersion.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                return UNKNOWN;
            }
            Properties properties = new Properties();
            properties.load(in);
            return clean(properties.getProperty("version"));
        } catch (IOException e) {
            return UNKNOWN;
        }
    }
}
