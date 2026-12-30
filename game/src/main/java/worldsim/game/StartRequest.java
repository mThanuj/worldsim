package worldsim.game;

import worldsim.net.GameClient;
import worldsim.net.Protocol;
import worldsim.sim.Speed;

/**
 * What the player asked for, from the start screen or the command line: which way to play and the
 * details it needs.
 *
 * @param mode     solo, host or join (never the menu)
 * @param seed     the world seed (solo and host)
 * @param port     the port to host on, or the port of the server to join
 * @param speed    the fixed speed of a hosted world
 * @param password the password to ask for (host) or give (join); empty for none
 * @param joinHost the server to join
 * @param name     the player's name
 * @param nation   the nation to lead: a number, {@link Protocol#SPECTATOR} or {@link GameClient#FIRST_FREE}
 */
record StartRequest(
        LaunchOptions.PlayMode mode, long seed, int port, Speed speed, String password, String joinHost, String name, int nation) {

    /** Either a request or the reason the form cannot be used yet, in words for the player. */
    record Outcome(StartRequest request, String problem) {

        static Outcome of(StartRequest request) {
            return new Outcome(request, "");
        }

        static Outcome refused(String problem) {
            return new Outcome(null, problem);
        }

        boolean ok() {
            return request != null;
        }
    }

    /** The request the command line describes. {@code options} must not ask for the menu. */
    static StartRequest from(LaunchOptions options) {
        return new StartRequest(
                options.playMode(),
                options.config().seed(),
                options.port(),
                options.speed(),
                options.password(),
                options.joinHost(),
                options.playerName(),
                options.nation());
    }

    StartRequest withSeed(long newSeed) {
        return new StartRequest(mode, newSeed, port, speed, password, joinHost, name, nation);
    }

    static Outcome solo(String name, String seed) {
        String nameProblem = problemWithName(name);
        if (nameProblem != null) {
            return Outcome.refused(nameProblem);
        }
        Long parsedSeed = parseSeed(seed);
        if (parsedSeed == null) {
            return Outcome.refused("The world seed must be a whole number.");
        }
        return Outcome.of(new StartRequest(
                LaunchOptions.PlayMode.SOLO, parsedSeed, Protocol.DEFAULT_PORT, Speed.X1, "", "", name.strip(), GameClient.FIRST_FREE));
    }

    static Outcome host(String name, String seed, String port, Speed speed, String password) {
        String nameProblem = problemWithName(name);
        if (nameProblem != null) {
            return Outcome.refused(nameProblem);
        }
        Long parsedSeed = parseSeed(seed);
        if (parsedSeed == null) {
            return Outcome.refused("The world seed must be a whole number.");
        }
        int parsedPort = Protocol.DEFAULT_PORT;
        if (!port.isBlank()) {
            try {
                parsedPort = Integer.parseInt(port.strip());
                if (parsedPort < 0 || parsedPort > 65_535) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException e) {
                return Outcome.refused("The port must be a number from 0 to 65535.");
            }
        }
        if (password.length() > Protocol.MAX_PASSWORD_CHARS) {
            return Outcome.refused("The password can have at most " + Protocol.MAX_PASSWORD_CHARS + " characters.");
        }
        return Outcome.of(new StartRequest(
                LaunchOptions.PlayMode.HOST, parsedSeed, parsedPort, speed, password, "", name.strip(), GameClient.FIRST_FREE));
    }

    static Outcome join(String name, String address, String password, int nation) {
        String nameProblem = problemWithName(name);
        if (nameProblem != null) {
            return Outcome.refused(nameProblem);
        }
        LaunchOptions.Address parsed;
        try {
            parsed = LaunchOptions.parseAddress(address, Protocol.DEFAULT_PORT);
        } catch (IllegalArgumentException e) {
            return Outcome.refused("Type the host's address, like 192.168.1.5 or 192.168.1.5:" + Protocol.DEFAULT_PORT + ".");
        }
        if (password.length() > Protocol.MAX_PASSWORD_CHARS) {
            return Outcome.refused("The password can have at most " + Protocol.MAX_PASSWORD_CHARS + " characters.");
        }
        return Outcome.of(new StartRequest(
                LaunchOptions.PlayMode.JOIN, 1, parsed.port(), Speed.X1, password, parsed.host(), name.strip(), nation));
    }

    private static String problemWithName(String name) {
        if (name.isBlank()) {
            return "Please type your name.";
        }
        if (name.strip().length() > Protocol.MAX_NAME_CHARS) {
            return "The name can have at most " + Protocol.MAX_NAME_CHARS + " characters.";
        }
        return null;
    }

    private static Long parseSeed(String text) {
        try {
            return Long.parseLong(text.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
