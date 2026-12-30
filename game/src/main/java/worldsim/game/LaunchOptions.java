package worldsim.game;

import java.nio.file.Path;
import worldsim.net.GameClient;
import worldsim.net.Protocol;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/**
 * Parsed command-line options of the viewer.
 *
 * @param config     the world to generate and simulate (solo and host)
 * @param resume     true to restore the saved view state (and re-simulate to its day) on start; solo only
 * @param statePath  where the view state is saved and loaded (solo only), or null to save nothing; set by
 *                   {@code --state}, or by {@code --resume} alone to {@link #DEFAULT_STATE_PATH}
 * @param stylePath  a style file to read instead of the built-in one (and to reload on F5), or null
 * @param help       true if usage was requested instead of opening the window
 * @param playMode   the start screen, play alone, host a world for others, or join someone else's world
 * @param port       the port to host on, or the port of the server to join
 * @param speed      the fixed speed of a hosted world
 * @param password   the password a hosted world asks for, or the one to give when joining; empty for none
 * @param joinHost   the server to join (join only)
 * @param playerName the name other players see
 * @param nation     the nation to lead: a number, {@link Protocol#SPECTATOR} or {@link GameClient#FIRST_FREE}
 */
public record LaunchOptions(
        WorldGenConfig config,
        boolean resume,
        Path statePath,
        Path stylePath,
        boolean help,
        PlayMode playMode,
        int port,
        Speed speed,
        String password,
        String joinHost,
        String playerName,
        int nation) {

    /** How the window gets its world. MENU shows the start screen and lets the player choose. */
    public enum PlayMode {
        MENU,
        SOLO,
        HOST,
        JOIN
    }

    public static final Path DEFAULT_STATE_PATH = Path.of("build", "dev", "view-state.properties");
    public static final String DEFAULT_PLAYER_NAME = "Player";

    public static String usage() {
        return """
                Usage: worldsim [options]
                  --seed <n>        world seed (default 1)
                  --solo            play alone, without the start screen (so do --seed and --resume)
                  --host            host a world for others to join (see --port, --speed, --password)
                  --join <address>  join a world: host or host:port (see --name, --nation, --password)
                  --port <n>        port to host on (default %d)
                  --speed <1|2|5>   days per second of a hosted world, fixed for the whole game (default 1)
                  --password <text> password a hosted world asks for, or the one to give when joining
                  --name <text>     your name as other players see it (default %s)
                  --nation <n|auto|spectate>  the nation to lead when joining (default auto: the first free one)
                  --resume          restore the saved view and continue where it left off (solo only)
                  --state <file>    save the view here as you play, for --resume (default with --resume: build/dev/view-state.properties;
                                    without --state or --resume nothing is saved)
                  --style <file>    style file to use and reload with F5 (default: built-in)
                  --help            show this help""".formatted(Protocol.DEFAULT_PORT, DEFAULT_PLAYER_NAME);
    }

    /** Parses the arguments; throws {@link IllegalArgumentException} with a readable message if they are invalid. */
    public static LaunchOptions parse(String[] args) {
        long seed = 1;
        boolean resume = false;
        Path state = null;
        Path style = null;
        boolean help = false;
        PlayMode playMode = null;
        boolean soloImplied = false;
        int port = Protocol.DEFAULT_PORT;
        Speed speed = Speed.X1;
        String password = "";
        String joinHost = "";
        String name = DEFAULT_PLAYER_NAME;
        int nation = GameClient.FIRST_FREE;
        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            switch (option) {
                case "--help", "-h" -> help = true;
                case "--resume" -> {
                    resume = true;
                    soloImplied = true;
                }
                case "--seed" -> {
                    seed = parseLong(option, valueAfter(args, ++i, option));
                    soloImplied = true;
                }
                case "--state" -> state = Path.of(valueAfter(args, ++i, option));
                case "--style" -> style = Path.of(valueAfter(args, ++i, option));
                case "--solo" -> playMode = chooseMode(playMode, PlayMode.SOLO);
                case "--host" -> playMode = chooseMode(playMode, PlayMode.HOST);
                case "--join" -> {
                    playMode = chooseMode(playMode, PlayMode.JOIN);
                    Address address = parseAddress(valueAfter(args, ++i, option), port);
                    joinHost = address.host();
                    port = address.port();
                }
                case "--port" -> port = parsePort(valueAfter(args, ++i, option));
                case "--speed" -> speed = parseSpeed(valueAfter(args, ++i, option));
                case "--password" -> password = valueAfter(args, ++i, option);
                case "--name" -> name = valueAfter(args, ++i, option);
                case "--nation" -> nation = parseNation(valueAfter(args, ++i, option));
                default -> throw new IllegalArgumentException("unknown option: " + option);
            }
        }
        PlayMode mode = playMode != null ? playMode : soloImplied ? PlayMode.SOLO : PlayMode.MENU;
        if (resume && mode != PlayMode.SOLO) {
            throw new IllegalArgumentException("--resume works only for a solo world");
        }
        if (state == null && resume) {
            state = DEFAULT_STATE_PATH;
        }
        return new LaunchOptions(
                WorldGenConfig.defaults(seed), resume, state, style, help, mode, port, speed, password, joinHost, name, nation);
    }

    /** A host and the port to use with it. */
    record Address(String host, int port) {}

    /**
     * Reads {@code host} or {@code host:port}; a missing port is {@code defaultPort}. Throws
     * {@link IllegalArgumentException} with a readable message if there is no host or the port is not valid.
     */
    static Address parseAddress(String text, int defaultPort) {
        String address = text.strip();
        int colon = address.lastIndexOf(':');
        String host = colon < 0 ? address : address.substring(0, colon);
        int port = colon < 0 ? defaultPort : parsePort(address.substring(colon + 1));
        if (host.isBlank()) {
            throw new IllegalArgumentException("--join expects host or host:port, got '" + text + "'");
        }
        return new Address(host, port);
    }

    private static PlayMode chooseMode(PlayMode current, PlayMode wanted) {
        if (current != null && current != wanted) {
            throw new IllegalArgumentException("choose only one of --solo, --host and --join");
        }
        return wanted;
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
            throw new IllegalArgumentException("a port is a number from 0 to 65535, got '" + text + "'");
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

    private static int parseNation(String text) {
        switch (text) {
            case "auto":
                return GameClient.FIRST_FREE;
            case "spectate":
                return Protocol.SPECTATOR;
            default:
                try {
                    int nation = Integer.parseInt(text);
                    if (nation < 0) {
                        throw new NumberFormatException();
                    }
                    return nation;
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("--nation expects a nation number, auto or spectate, got '" + text + "'");
                }
        }
    }
}
