package worldsim.server;

import java.io.IOException;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import worldsim.net.GameVersion;

/** Runs a dedicated multiplayer server until it is stopped with Ctrl-C. */
public final class ServerMain {

    private ServerMain() {}

    public static void main(String[] args) throws InterruptedException {
        ServerOptions options;
        try {
            options = ServerOptions.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            System.err.println(ServerOptions.usage());
            System.exit(2);
            return;
        }
        System.out.println(GameVersion.describe());
        if (options.help()) {
            System.out.println(ServerOptions.usage());
            return;
        }
        System.out.println("generating world (seed " + options.config().seed() + ")...");
        DedicatedServer running;
        try {
            running = DedicatedServer.start(options, line -> System.out.println(LocalTime.now().truncatedTo(ChronoUnit.SECONDS) + " " + line));
        } catch (IOException e) {
            System.err.println("error: cannot listen on port " + options.port() + ": " + e.getMessage());
            System.exit(1);
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(running::close));
        System.out.println("listening on port " + running.port() + ", " + options.speed().daysPerSecond()
                + " day(s) per second" + (options.password().isEmpty() ? "" : ", password required") + ". Ctrl-C stops.");
        Thread.currentThread().join();
    }
}
