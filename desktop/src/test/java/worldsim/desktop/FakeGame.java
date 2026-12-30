package worldsim.desktop;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/** A stand-in for the game in the dev launcher test: records its arguments, then waits to be stopped. */
public final class FakeGame {

    private FakeGame() {}

    public static void main(String[] args) throws IOException, InterruptedException {
        Path dir = Path.of(System.getProperty("fake.dir"));
        int run = 1;
        while (Files.exists(dir.resolve("run-" + run + ".txt"))) {
            run++;
        }
        // Write to a temporary name and move it into place, so a reader never sees a half-written record.
        Path temporary = dir.resolve("run-" + run + ".tmp");
        Files.writeString(temporary, String.join(" ", Arrays.asList(args)));
        Files.move(temporary, dir.resolve("run-" + run + ".txt"), StandardCopyOption.ATOMIC_MOVE);
        if (Boolean.getBoolean("fake.exit")) {
            return;
        }
        Thread.sleep(60_000);
    }
}
