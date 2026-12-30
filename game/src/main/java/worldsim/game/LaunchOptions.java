package worldsim.game;

import java.nio.file.Path;
import worldsim.world.gen.WorldGenConfig;

/**
 * Parsed command-line options of the viewer.
 *
 * @param config    the world to generate and simulate
 * @param resume    true to restore the saved view state (and re-simulate to its day) on start
 * @param statePath where the view state is saved and loaded
 * @param stylePath a style file to read instead of the built-in one (and to reload on F5), or null
 * @param help      true if usage was requested instead of opening the window
 */
public record LaunchOptions(WorldGenConfig config, boolean resume, Path statePath, Path stylePath, boolean help) {

    public static final Path DEFAULT_STATE_PATH = Path.of("build", "dev", "view-state.properties");

    public static String usage() {
        return """
                Usage: worldsim [options]
                  --seed <n>      world seed (default 1)
                  --resume        restore the saved view state and continue where it left off
                  --state <file>  view state file (default build/dev/view-state.properties)
                  --style <file>  style file to use and reload with F5 (default: built-in)
                  --help          show this help""";
    }

    /** Parses the arguments; throws {@link IllegalArgumentException} with a readable message if they are invalid. */
    public static LaunchOptions parse(String[] args) {
        long seed = 1;
        boolean resume = false;
        Path state = DEFAULT_STATE_PATH;
        Path style = null;
        boolean help = false;
        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            switch (option) {
                case "--help", "-h" -> help = true;
                case "--resume" -> resume = true;
                case "--seed" -> seed = parseLong(option, valueAfter(args, ++i, option));
                case "--state" -> state = Path.of(valueAfter(args, ++i, option));
                case "--style" -> style = Path.of(valueAfter(args, ++i, option));
                default -> throw new IllegalArgumentException("unknown option: " + option);
            }
        }
        return new LaunchOptions(WorldGenConfig.defaults(seed), resume, state, style, help);
    }

    private static String valueAfter(String[] args, int index, String option) {
        if (index >= args.length) {
            throw new IllegalArgumentException("missing value for " + option);
        }
        return args[index];
    }

    private static long parseLong(String option, String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " expects a whole number, got '" + text + "'");
        }
    }
}
