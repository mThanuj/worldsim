package worldsim.desktop;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Runs the game as a child process and restarts it whenever something changes. Compiled classes
 * changing restarts it with {@code --resume}, so it lands where it was. The settings file changing
 * restarts it on a fresh world with the new settings. Closing the window does not end the loop: the
 * next change reopens it. Pair it with {@code gradlew -t :desktop:classes}, which recompiles on
 * every save (see {@code scripts/dev.sh}). It watches by polling fingerprints.
 */
public final class DevLauncher {

    /**
     * Settings of a dev launcher.
     *
     * @param watch        directories to watch (compiled classes and resources)
     * @param classpath    the classpath of the game process
     * @param mainClass    the game's main class
     * @param gameArgs     arguments passed to the game on every start
     * @param jvmArgs      JVM options for the game process
     * @param settingsFile a {@link DevSettings} file read on every start and watched, or null for none
     * @param pollMillis   how often the fingerprint is checked
     * @param quietMillis  how long the fingerprint must stay unchanged before restarting
     */
    public record Config(
            List<Path> watch,
            String classpath,
            String mainClass,
            List<String> gameArgs,
            List<String> jvmArgs,
            Path settingsFile,
            long pollMillis,
            long quietMillis) {

        public Config {
            watch = List.copyOf(watch);
            gameArgs = List.copyOf(gameArgs);
            jvmArgs = List.copyOf(jvmArgs);
        }
    }

    static final String RESUME = "--resume";
    private static final long STOP_WAIT_SECONDS = 4;

    private final Config config;
    private volatile boolean stopped;
    private Process child;
    private List<String> settingsArgs;

    public DevLauncher(Config config) {
        this.config = config;
    }

    public static String usage() {
        return """
                Usage: DevLauncher --watch <dirs> --classpath <cp> [options] [-- game options]
                  --watch <dirs>     directories to watch, separated by the path separator
                  --classpath <cp>   classpath of the game process
                  --settings <file>  settings file, read on every start; saving it restarts on a fresh world
                  --main <class>     game main class (default worldsim.desktop.Main)
                  --poll <ms>        how often to check for changes (default 400)
                  --quiet <ms>       how long files must stay unchanged before restarting (default 500)
                  --                 everything after is passed to the game on every start""";
    }

    /** Parses the command line; throws {@link IllegalArgumentException} with a readable message if it is invalid. */
    public static Config parse(String[] args) {
        List<Path> watch = new ArrayList<>();
        String classpath = null;
        String mainClass = "worldsim.desktop.Main";
        Path settingsFile = null;
        long poll = 400;
        long quiet = 500;
        List<String> gameArgs = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            switch (option) {
                case "--watch" -> {
                    for (String dir : valueAfter(args, ++i, option).split(java.io.File.pathSeparator)) {
                        if (!dir.isBlank()) {
                            watch.add(Path.of(dir));
                        }
                    }
                }
                case "--classpath" -> classpath = valueAfter(args, ++i, option);
                case "--main" -> mainClass = valueAfter(args, ++i, option);
                case "--settings" -> settingsFile = Path.of(valueAfter(args, ++i, option));
                case "--poll" -> poll = parseMillis(option, valueAfter(args, ++i, option));
                case "--quiet" -> quiet = parseMillis(option, valueAfter(args, ++i, option));
                case "--" -> {
                    for (int rest = i + 1; rest < args.length; rest++) {
                        gameArgs.add(args[rest]);
                    }
                    i = args.length;
                }
                default -> throw new IllegalArgumentException("unknown option: " + option);
            }
        }
        if (watch.isEmpty()) {
            throw new IllegalArgumentException("--watch is required");
        }
        if (classpath == null || classpath.isBlank()) {
            throw new IllegalArgumentException("--classpath is required");
        }
        return new Config(watch, classpath, mainClass, gameArgs, defaultJvmArgs(), settingsFile, poll, quiet);
    }

    private static List<String> defaultJvmArgs() {
        return System.getProperty("os.name").toLowerCase().contains("mac") ? List.of("-XstartOnFirstThread") : List.of();
    }

    private static String valueAfter(String[] args, int index, String option) {
        if (index >= args.length) {
            throw new IllegalArgumentException("missing value for " + option);
        }
        return args[index];
    }

    private static long parseMillis(String option, String text) {
        try {
            long value = Long.parseLong(text);
            if (value < 1) {
                throw new NumberFormatException();
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " expects a positive number of milliseconds, got '" + text + "'");
        }
    }

    /**
     * The command that starts the game: the settings' arguments, then the fixed ones (so a fixed
     * argument wins over a setting); {@code resume} adds {@code --resume} unless it is already there.
     */
    List<String> command(List<String> settings, boolean resume) {
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.addAll(config.jvmArgs());
        command.add("-cp");
        command.add(config.classpath());
        command.add(config.mainClass());
        command.addAll(settings);
        command.addAll(config.gameArgs());
        if (resume && !config.gameArgs().contains(RESUME)) {
            command.add(RESUME);
        }
        return command;
    }

    /** Runs until {@link #stop()} is called (or the process is interrupted). Closing the window does not end it. */
    public void run() throws InterruptedException, IOException {
        List<Path> settingsWatch = config.settingsFile() == null ? List.of() : List.of(config.settingsFile());
        ChangeDebouncer classes = new ChangeDebouncer(config.quietMillis(), DirectorySignature.of(config.watch()));
        ChangeDebouncer settings = new ChangeDebouncer(config.quietMillis(), DirectorySignature.of(settingsWatch));
        settingsArgs = readSettings();
        if (settingsArgs != null) {
            start(false);
        } else {
            System.out.println("[dev] not starting until the settings file is fixed");
        }
        while (!stopped) {
            Thread.sleep(config.pollMillis());
            if (child != null && !child.isAlive()) {
                int code = child.exitValue();
                child = null;
                System.out.println(code == 0
                        ? "[dev] the window was closed; save a change to reopen it (Ctrl-C stops)"
                        : "[dev] the game exited with code " + code + "; waiting for a change");
            }
            long now = System.currentTimeMillis();
            boolean settingsChanged = settings.shouldRestart(DirectorySignature.of(settingsWatch), now);
            boolean classesChanged = classes.shouldRestart(DirectorySignature.of(config.watch()), now);
            if (settingsChanged) {
                List<String> loaded = readSettings();
                if (loaded == null) {
                    System.out.println("[dev] keeping the current window; fix the settings file and save again");
                } else {
                    settingsArgs = loaded;
                    System.out.println("[dev] settings changed; starting a fresh world");
                    stopChild();
                    start(false);
                }
            } else if (classesChanged) {
                List<String> loaded = readSettings();
                if (loaded != null) {
                    settingsArgs = loaded;
                }
                if (settingsArgs == null) {
                    System.out.println("[dev] change detected, but the settings file is unusable; not starting");
                } else {
                    System.out.println("[dev] change detected; restarting");
                    stopChild();
                    start(true);
                }
            }
        }
        stopChild();
    }

    /** The settings' game arguments, or null (after printing why) if the file cannot be used. */
    private List<String> readSettings() {
        if (config.settingsFile() == null) {
            return List.of();
        }
        try {
            return DevSettings.load(config.settingsFile()).gameArgs();
        } catch (IllegalArgumentException e) {
            System.out.println("[dev] " + config.settingsFile().getFileName() + ": " + e.getMessage());
            return null;
        }
    }

    /** Asks {@link #run()} to finish; the game process is stopped. */
    public void stop() {
        stopped = true;
    }

    private void start(boolean resume) throws IOException {
        List<String> command = command(settingsArgs, resume);
        System.out.println("[dev] starting: " + String.join(" ", command));
        child = new ProcessBuilder(command).inheritIO().start();
    }

    private void stopChild() throws InterruptedException {
        if (child == null) {
            return;
        }
        child.destroy();
        if (!child.waitFor(STOP_WAIT_SECONDS, TimeUnit.SECONDS)) {
            child.destroyForcibly();
            child.waitFor();
        }
        child = null;
    }

    public static void main(String[] args) throws Exception {
        Config config;
        try {
            config = parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            System.err.println(usage());
            System.exit(2);
            return;
        }
        DevLauncher launcher = new DevLauncher(config);
        Runtime.getRuntime().addShutdownHook(new Thread(launcher::stop));
        launcher.run();
    }
}
