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
        return config(watch, fakeDir, null, List.of(), gameArgs);
    }

    private static DevLauncher.Config config(
            Path watch, Path fakeDir, Path settingsFile, List<String> extraJvmArgs, String... gameArgs) {
        List<String> jvmArgs = new java.util.ArrayList<>(List.of("-Dfake.dir=" + fakeDir));
        jvmArgs.addAll(extraJvmArgs);
        return new DevLauncher.Config(
                List.of(watch), fakeGameClasspath(), FakeGame.class.getName(), List.of(gameArgs), jvmArgs, settingsFile, 50, 150);
    }

    /** Runs the launcher on a thread; stop() and join() end it, and a failure inside it fails the test. */
    private static final class Running {
        private final DevLauncher launcher;
        private final Thread thread;
        private final AtomicReference<Throwable> failure = new AtomicReference<>();

        Running(DevLauncher.Config config) {
            launcher = new DevLauncher(config);
            thread = new Thread(() -> {
                try {
                    launcher.run();
                } catch (Exception | AssertionError e) {
                    failure.set(e);
                }
            });
            thread.start();
        }

        void finish() throws InterruptedException {
            launcher.stop();
            thread.join(15_000);
            assertThat(failure.get()).isNull();
            assertThat(thread.isAlive()).isFalse();
        }
    }

    private static String record(Path records, int run) throws IOException {
        return Files.readString(records.resolve("run-" + run + ".txt"));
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
        assertThat(config.settingsFile()).isNull();
    }

    @Test
    void theSettingsFileOptionIsParsed() {
        DevLauncher.Config config = DevLauncher.parse(new String[] {
            "--watch", "/a", "--classpath", "/c", "--settings", "/scripts/dev.properties"});
        assertThat(config.settingsFile()).isEqualTo(Path.of("/scripts/dev.properties"));
        assertThat(DevLauncher.usage()).contains("--settings");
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
        List<String> first = fresh.command(List.of(), false);
        List<String> restart = fresh.command(List.of(), true);
        assertThat(first).contains("-cp", FakeGame.class.getName(), "--seed", "3").doesNotContain("--resume");
        assertThat(restart).endsWith("--seed", "3", "--resume");
        DevLauncher already = new DevLauncher(config(dir, dir, "--resume"));
        assertThat(already.command(List.of(), true).stream().filter("--resume"::equals).count()).isEqualTo(1);
    }

    @Test
    void settingsArgumentsComeBeforeTheFixedGameArguments(@TempDir Path dir) {
        DevLauncher launcher = new DevLauncher(config(dir, dir, "--tag", "x"));
        assertThat(launcher.command(List.of("--seed", "5"), true)).endsWith("--seed", "5", "--tag", "x", "--resume");
    }

    @Test
    void aChangeToTheWatchedFilesRestartsTheGameWithResume(@TempDir Path dir) throws Exception {
        Path classes = Files.createDirectories(dir.resolve("classes"));
        Path records = Files.createDirectories(dir.resolve("records"));
        Files.writeString(classes.resolve("A.class"), "v1");
        Running running = new Running(config(classes, records, "--seed", "9"));
        try {
            waitFor(() -> Files.exists(records.resolve("run-1.txt")));
            assertThat(record(records, 1)).isEqualTo("--seed 9");
            Files.writeString(classes.resolve("A.class"), "version two");
            waitFor(() -> Files.exists(records.resolve("run-2.txt")));
            assertThat(record(records, 2)).isEqualTo("--seed 9 --resume");
            Thread.sleep(500);
            assertThat(Files.exists(records.resolve("run-3.txt"))).isFalse();
        } finally {
            running.finish();
        }
    }

    @Test
    void theSettingsFileIsReadOnEveryStartAndAChangeStartsAFreshWorld(@TempDir Path dir) throws Exception {
        Path classes = Files.createDirectories(dir.resolve("classes"));
        Path records = Files.createDirectories(dir.resolve("records"));
        Path settings = dir.resolve("dev.properties");
        Files.writeString(classes.resolve("A.class"), "v1");
        Files.writeString(settings, "seed=5\n");
        Running running = new Running(config(classes, records, settings, List.of(), "--tag", "x"));
        try {
            waitFor(() -> Files.exists(records.resolve("run-1.txt")));
            assertThat(record(records, 1)).isEqualTo("--seed 5 --tag x");

            Files.writeString(settings, "seed=8\n");
            waitFor(() -> Files.exists(records.resolve("run-2.txt")));
            assertThat(record(records, 2)).as("a settings change is a fresh start, not a resume").isEqualTo("--seed 8 --tag x");

            Files.writeString(classes.resolve("A.class"), "version two");
            waitFor(() -> Files.exists(records.resolve("run-3.txt")));
            assertThat(record(records, 3)).as("a code change keeps the settings and resumes").isEqualTo("--seed 8 --tag x --resume");
        } finally {
            running.finish();
        }
    }

    @Test
    void aBadSettingsFileLeavesTheRunningGameAloneUntilItIsFixed(@TempDir Path dir) throws Exception {
        Path classes = Files.createDirectories(dir.resolve("classes"));
        Path records = Files.createDirectories(dir.resolve("records"));
        Path settings = dir.resolve("dev.properties");
        Files.writeString(classes.resolve("A.class"), "v1");
        Files.writeString(settings, "seed=5\n");
        Running running = new Running(config(classes, records, settings, List.of(), "--tag", "x"));
        try {
            waitFor(() -> Files.exists(records.resolve("run-1.txt")));

            Files.writeString(settings, "seed=oops\n");
            Thread.sleep(800);
            assertThat(Files.exists(records.resolve("run-2.txt"))).as("a bad value must not restart the game").isFalse();

            Files.writeString(classes.resolve("A.class"), "version two");
            waitFor(() -> Files.exists(records.resolve("run-2.txt")));
            assertThat(record(records, 2)).as("a code change still reloads, with the last good settings").isEqualTo("--seed 5 --tag x --resume");

            Files.writeString(settings, "seed=11\n");
            waitFor(() -> Files.exists(records.resolve("run-3.txt")));
            assertThat(record(records, 3)).isEqualTo("--seed 11 --tag x");
        } finally {
            running.finish();
        }
    }

    @Test
    void startingWithABadSettingsFileWaitsForTheFix(@TempDir Path dir) throws Exception {
        Path classes = Files.createDirectories(dir.resolve("classes"));
        Path records = Files.createDirectories(dir.resolve("records"));
        Path settings = dir.resolve("dev.properties");
        Files.writeString(settings, "seed=oops\n");
        Running running = new Running(config(classes, records, settings, List.of(), "--tag", "x"));
        try {
            Thread.sleep(800);
            assertThat(Files.exists(records.resolve("run-1.txt"))).as("nothing starts with unusable settings").isFalse();
            Files.writeString(settings, "seed=3\n");
            waitFor(() -> Files.exists(records.resolve("run-1.txt")));
            assertThat(record(records, 1)).isEqualTo("--seed 3 --tag x");
        } finally {
            running.finish();
        }
    }

    @Test
    void closingTheWindowKeepsTheLoopAliveAndTheNextChangeReopensIt(@TempDir Path dir) throws Exception {
        Path classes = Files.createDirectories(dir.resolve("classes"));
        Path records = Files.createDirectories(dir.resolve("records"));
        Files.writeString(classes.resolve("A.class"), "v1");
        Running running = new Running(config(classes, records, null, List.of("-Dfake.exit=true")));
        try {
            waitFor(() -> Files.exists(records.resolve("run-1.txt")));
            Thread.sleep(600);
            assertThat(running.thread.isAlive()).as("the launcher outlives the closed window").isTrue();
            assertThat(Files.exists(records.resolve("run-2.txt"))).isFalse();
            Files.writeString(classes.resolve("A.class"), "version two");
            waitFor(() -> Files.exists(records.resolve("run-2.txt")));
            assertThat(record(records, 2)).isEqualTo("--resume");
        } finally {
            running.finish();
        }
    }
}
