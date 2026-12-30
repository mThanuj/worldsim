package worldsim.tools;

import java.util.Locale;
import worldsim.world.gen.WorldGenConfig;

/**
 * Parsed command-line options of the world generator runner.
 *
 * @param config  the world to generate
 * @param mapMode which ASCII map to print after the report, or null for none
 * @param help    true if usage was requested instead of generating a world
 */
public record CliOptions(WorldGenConfig config, AsciiMapRenderer.Mode mapMode, boolean help) {

    public static String usage() {
        return """
                Usage: worldgen [options]
                  --seed <n>        world seed (default 1)
                  --width <n>       map width in tiles (default 200)
                  --height <n>      map height in tiles (default 120)
                  --land <ratio>    share of land, 0.15 to 0.80 (default 0.40)
                  --provinces <n>   target number of provinces (default 120)
                  --nations <n>     founding nations (default 8)
                  --villages <n>    neutral villages (default 30)
                  --map <mode>      also print an ASCII map: terrain, province or resource
                  --help            show this help""";
    }

    /** Parses the arguments; throws {@link IllegalArgumentException} with a readable message if they are invalid. */
    public static CliOptions parse(String[] args) {
        WorldGenConfig defaults = WorldGenConfig.defaults(1);
        long seed = defaults.seed();
        int width = defaults.width();
        int height = defaults.height();
        double land = defaults.landRatio();
        int provinces = defaults.provinceCount();
        int nations = defaults.foundingNations();
        int villages = defaults.villageCount();
        AsciiMapRenderer.Mode mapMode = null;
        boolean help = false;

        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            switch (option) {
                case "--help", "-h" -> help = true;
                case "--seed" -> seed = parseLong(option, valueAfter(args, ++i, option));
                case "--width" -> width = parseInt(option, valueAfter(args, ++i, option));
                case "--height" -> height = parseInt(option, valueAfter(args, ++i, option));
                case "--land" -> land = parseDouble(option, valueAfter(args, ++i, option));
                case "--provinces" -> provinces = parseInt(option, valueAfter(args, ++i, option));
                case "--nations" -> nations = parseInt(option, valueAfter(args, ++i, option));
                case "--villages" -> villages = parseInt(option, valueAfter(args, ++i, option));
                case "--map" -> mapMode = parseMode(valueAfter(args, ++i, option));
                default -> throw new IllegalArgumentException("unknown option: " + option);
            }
        }
        if (help) {
            return new CliOptions(defaults, null, true);
        }
        return new CliOptions(new WorldGenConfig(seed, width, height, land, provinces, nations, villages), mapMode, false);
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

    private static int parseInt(String option, String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " expects a whole number, got '" + text + "'");
        }
    }

    private static double parseDouble(String option, String text) {
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " expects a number, got '" + text + "'");
        }
    }

    private static AsciiMapRenderer.Mode parseMode(String text) {
        try {
            return AsciiMapRenderer.Mode.valueOf(text.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("unknown map mode '" + text + "' (use terrain, province or resource)");
        }
    }
}
