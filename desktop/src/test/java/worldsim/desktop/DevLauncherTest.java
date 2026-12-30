package worldsim.desktop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DevLauncherTest {

    /** The location FakeGame was loaded from: works under Gradle and under a custom test class loader alike. */
    private static String fakeGameClasspath() {
        try {
            return Path.of(FakeGame.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        } catch (java.net.URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static DevLauncher.Config config(Path watch, Path fakeDir, String... gameArgs) {
        return new DevLauncher.Config(
                List.of(watch), fakeGameClasspath(), FakeGame.class.getName(), List.of(gameArgs),
                List.of("-Dfake.dir=" + fakeDir), 50, 150);
    }

    private static void waitFor(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(25);
        }
    }

    @Test
    void parsesTheCommandLine() {
        String sep = File.pathSeparator;
        DevLauncher.Config config = DevLauncher.parse(new String[] {
            "--watch", "/a" + sep + "/b", "--classpath", "/x.jar" + sep + "/y", "--main", "my.Main", "--poll", "100",
            "--quiet", "250", "--", "--seed", "3", "--state", "/s"});
        assertThat(config.watch()).containsExactly(Path.of("/a"), Path.of("/b"));
        assertThat(config.classpath()).isEqualTo("/x.jar" + sep + "/y");
        assertThat(config.mainClass()).isEqualTo("my.Main");
        assertThat(config.pollMillis()).isEqualTo(100);
        assertThat(config.quietMillis()).isEqualTo(250);
        assertThat(config.gameArgs()).containsExactly("--seed", "3", "--state", "/s");
    }

    @Test
    void theDefaultsAreTheDesktopMainAndSensiblePolling() {
        DevLauncher.Config config = DevLauncher.parse(new String[] {"--watch", "/a", "--classpath", "/c"});
        assertThat(config.mainClass()).isEqualTo("worldsim.desktop.Main");
        assertThat(config.pollMillis()).isEqualTo(400);
        assertThat(config.quietMillis()).isEqualTo(500);
        assertThat(config.gameArgs()).isEmpty();
    }

    @Test
    void badInputGivesAReadableMessage() {
        assertThatThrownBy(() -> DevLauncher.parse(new String[] {"--classpath", "/c"})).hasMessage("--watch is required");
        assertThatThrownBy(() -> DevLauncher.parse(new String[] {"--watch", "/a"})).hasMessage("--classpath is required");
        assertThatThrownBy(() -> DevLauncher.parse(new String[] {"--zoom"})).hasMessage("unknown option: --zoom");
        assertThatThrownBy(() -> DevLauncher.parse(new String[] {"--watch"})).hasMessage("missing value for --watch");
        assertThatThrownBy(() -> DevLauncher.parse(new String[] {"--watch", "/a", "--classpath", "/c", "--poll", "0"}))
                .hasMessage("--poll expects a positive number of milliseconds, got '0'");
        assertThat(DevLauncher.usage()).contains("--watch", "--classpath", "--quiet");
    }

    @Test
    void theGameCommandAddsResumeOnlyOnRestartsAndOnlyOnce(@TempDir Path dir) {
        DevLauncher fresh = new DevLauncher(config(dir, dir, "--seed", "3"));
        List<String> first = fresh.command(false);
        List<String> restart = fresh.command(true);
        assertThat(first).contains("-cp", FakeGame.class.getName(), "--seed", "3").doesNotContain("--resume");
        assertThat(restart).endsWith("--seed", "3", "--resume");
        DevLauncher already = new DevLauncher(config(dir, dir, "--resume"));
        assertThat(already.command(true).stream().filter("--resume"::equals).count()).isEqualTo(1);
    }

    @Test
    void aChangeToTheWatchedFilesRestartsTheGameWithResume(@TempDir Path dir) throws Exception {
        Path classes = Files.createDirectories(dir.resolve("classes"));
        Path records = Files.createDirectories(dir.resolve("records"));
        Files.writeString(classes.resolve("A.class"), "v1");
        DevLauncher launcher = new DevLauncher(config(classes, records, "--seed", "9"));
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread thread = new Thread(() -> {
            try {
                launcher.run();
            } catch (Exception | AssertionError e) {
                failure.set(e);
            }
        });
        thread.start();
        try {
            waitFor(() -> Files.exists(records.resolve("run-1.txt")));
            assertThat(Files.readString(records.resolve("run-1.txt"))).isEqualTo("--seed 9");
            Files.writeString(classes.resolve("A.class"), "version two");
            waitFor(() -> Files.exists(records.resolve("run-2.txt")));
            assertThat(Files.readString(records.resolve("run-2.txt"))).isEqualTo("--seed 9 --resume");
            Thread.sleep(500);
            assertThat(Files.exists(records.resolve("run-3.txt"))).isFalse();
        } finally {
            launcher.stop();
            thread.join(15_000);
        }
        assertThat(failure.get()).isNull();
        assertThat(thread.isAlive()).isFalse();
    }

    @Test
    void closingTheWindowStopsTheLauncher(@TempDir Path dir) throws Exception {
        Path records = Files.createDirectories(dir.resolve("records"));
        DevLauncher.Config exiting = new DevLauncher.Config(
                List.of(dir.resolve("classes")), fakeGameClasspath(), FakeGame.class.getName(), List.of(),
                List.of("-Dfake.dir=" + records, "-Dfake.exit=true"), 50, 150);
        DevLauncher launcher = new DevLauncher(exiting);
        Thread thread = new Thread(() -> {
            try {
                launcher.run();
            } catch (IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        });
        thread.start();
        thread.join(15_000);
        assertThat(thread.isAlive()).isFalse();
        assertThat(Files.exists(records.resolve("run-1.txt"))).isTrue();
    }
}
