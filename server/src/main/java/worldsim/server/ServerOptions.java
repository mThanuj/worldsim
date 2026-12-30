package worldsim.server;

import worldsim.net.Protocol;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/**
 * Parsed command line of the dedicated server.
 *
 * @param config   the world to run
 * @param port     the TCP port to listen on (0 picks a free one)
 * @param speed    the fixed speed of the world
 * @param password the password players must give, or empty for none
 * @param help     true if usage was requested
 */
public record ServerOptions(WorldGenConfig config, int port, Speed speed, String password, boolean help) {

    public static String usage() {
        return """
                Usage: worldsim-server [options]
                  --seed <n>        world seed (default 1)
                  --port <n>        TCP port to listen on (default %d)
                  --speed <1|2|5>   days per second, fixed for the whole game (default 1)
                  --password <text> players must give this password (default: none)
                  --help            show this help""".formatted(Protocol.DEFAULT_PORT);
    }

    /** Parses the arguments; throws {@link IllegalArgumentException} with a readable message if they are invalid. */
    public static ServerOptions parse(String[] args) {
        long seed = 1;
        int port = Protocol.DEFAULT_PORT;
        Speed speed = Speed.X1;
        String password = "";
        boolean help = false;
        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            switch (option) {
                case "--help", "-h" -> help = true;
                case "--seed" -> seed = parseLong(option, valueAfter(args, ++i, option));
                case "--port" -> port = parsePort(valueAfter(args, ++i, option));
                case "--speed" -> speed = parseSpeed(valueAfter(args, ++i, option));
                case "--password" -> password = valueAfter(args, ++i, option);
                default -> throw new IllegalArgumentException("unknown option: " + option);
            }
        }
        if (password.length() > Protocol.MAX_PASSWORD_CHARS) {
            throw new IllegalArgumentException("--password can have at most " + Protocol.MAX_PASSWORD_CHARS + " characters");
        }
        return new ServerOptions(WorldGenConfig.defaults(seed), port, speed, password, help);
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

    private static int parsePort(String text) {
        try {
            int port = Integer.parseInt(text);
            if (port < 0 || port > 65_535) {
                throw new NumberFormatException();
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("--port expects a number from 0 to 65535, got '" + text + "'");
        }
    }

    private static Speed parseSpeed(String text) {
        return switch (text) {
            case "1" -> Speed.X1;
            case "2" -> Speed.X2;
            case "5" -> Speed.X5;
            default -> throw new IllegalArgumentException("--speed must be 1, 2 or 5, got '" + text + "'");
        };
    }
}
