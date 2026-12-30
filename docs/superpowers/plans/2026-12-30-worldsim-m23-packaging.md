# M2.3: Packaging and Releases Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Anyone can download a zip from a GitHub Release, unzip it and play the game (macOS, Windows) or run a server (macOS, Windows, Linux) without installing Java.

**Architecture:** The build produces two self-contained downloads, each holding the project's jars and a trimmed Java runtime made by `jlink` from exactly the modules `jdeps` finds: the game as a `jpackage` app image (`WorldSim.app`, or `WorldSim/WorldSim.exe`), the server as a folder with a start script per system. Plain Gradle tasks in `gradle/packaging.gradle` (no plugins) build them for the system Gradle runs on and check them by running them. A GitHub Actions workflow runs those tasks on macOS, Windows and Linux machines when a version tag is pushed and attaches the zips to a GitHub Release. The game version lives in `gradle.properties`, reaches the code through a generated resource, and is shown on the start screen.

**Tech Stack:** Java 21 tools (`jdeps`, `jlink`, `jpackage`), Gradle 8.9 (script plugin in Groovy), GitHub Actions, JUnit 5.10.3, AssertJ 3.26.3.

**Spec:** `/Users/mullaguri.thanuj/projects/worldsim/docs/superpowers/specs/2026-12-30-worldsim-multiplayer.md` (section 9, "Packaging and releases (M2.3)").

## Global Constraints

- Java 21; Gradle via the wrapper (8.9); Gradle must run on a full JDK 21 or newer, because `jdeps`, `jlink` and `jpackage` come from it. Packaging uses only those JDK tools and the operating system's own `ditto` (macOS), `unzip` (Linux) and Ant (built into Gradle, Windows): no Gradle plugins and no other downloads.
- Spec section 9: `jlink` builds a trimmed Java runtime and `jpackage` wraps it with the game into a self-contained app: a `.app` (zipped) for macOS and a folder with an `.exe` (zipped) for Windows, plus a server zip with start scripts for each OS. Nobody needs Java installed.
- Spec section 9: `jpackage` cannot cross-compile, so each OS is built on its own machine. Gradle tasks `packageGame` and `packageServer` run on the current OS. A GitHub Actions workflow runs them on macOS and Windows (and the server also on Linux) when a version tag is pushed, and attaches the zips to a GitHub Release on the public repository.
- Spec section 9: the macOS app is not signed or notarized (that needs a paid Apple developer account), so a downloaded copy shows an "unidentified developer" warning; the readme documents opening it once. The same applies to Windows SmartScreen.
- Spec section 9: the game version (in `gradle.properties`) is shown on the start screen. Compatibility is decided by `PROTOCOL_VERSION`, not the game version.
- `core` never depends on `net`, `server` or libGDX; `net` and `server` never depend on libGDX. Nothing in this plan changes the simulation, the protocol (`Protocol.VERSION` stays 1) or world generation.
- An installed app never writes into its working directory (Task 1).
- No compiler warnings (`-Xlint:all` is on for every module).
- **Git rules for this repo:** work directly on `main`; no branches, no worktrees. The repo-local identity is `mthanuj` / `mullagurithanuj0@gmail.com` with signing off; never use the global identity and never add work settings, names or tools to code, docs, workflow files or commits. No AI attribution anywhere. Commit locally after each task once its verification output has been seen. **Push** after each task whose verification is complete, except Task 4 and Task 6, which have user checkpoints: commit locally, ask the user to run the checkpoint (one step at a time, every command written out in full in the message, then a plain-text question to reply Done or Not done), and push when they answer Done. Task 5 is pushed before its checkpoint, because a workflow can only run once it is on `main`.
- Every command handed to the user is written out in full, one code block each, with absolute paths. Run Gradle only through `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim` written with that literal wrapper path (the allowlisted path); never call a wrapper from another path or through a variable. When a manual step needs commands, end the message with a plain-text question and do not open a question dialog on top of the commands (it hides them).
- The executor cannot see a window and cannot run Windows. What Gradle and the smoke tests verified here (macOS, Apple silicon) and what awaits the user's run or the workflow's run is reported separately.
- Out of scope for M2.3 (do not build): installers (`.dmg`, `.msi`), app icons, code signing and notarization, automatic updates, an Intel Mac or Windows-on-ARM build, a Linux build of the game, anything that changes gameplay, protocol or world generation.

## How M2.3 interprets the spec

Deliberate choices, each reflected in the code, tests and checks below.

1. **A bug found first: Task 1.** Running a packaged app showed that the window saves its view state to `build/dev/view-state.properties` relative to the working directory, which for a double-clicked app is not the project (the `jpackage` launcher on macOS even resolves it differently from the JVM) and crashed the window within two seconds. The view state exists for hot reload, so it is now saved only when `--state` or `--resume` is given (`scripts/dev.sh` passes `--state`, so the dev loop is unchanged), and a view that cannot be saved is reported once on standard error and never stops the window.
2. **Version.** `gameVersion` in `gradle.properties` (`0.3.0` for this milestone) is written by the build into the generated resource `worldsim-version.properties` of the `net` module, because both the game and the server depend on `net`. `GameVersion` reads it; the start screen shows `WorldSim 0.3.0 (protocol 1)`; `--help` of the game and every start of the server print that line first (the smoke tests check it). A tag is `v<gameVersion>`, and the workflow refuses a tag that differs.
3. **The macOS bundle version.** `jpackage` refuses an app version that starts with `0`. A `0.x.y` game version is bundled as `1.x.y` (only the bundle's own metadata says so; the game still says `0.x.y`). From `1.0.0` on, the two are equal.
4. **Server download = jlink runtime + jars + scripts**, not a `jpackage` app: it has the same layout and the same test on macOS, Windows and Linux, and `ServerMain` is a console program. `start-server.sh` and `start-server.bat` run `runtime/bin/java -cp "lib/*" worldsim.server.ServerMain`.
5. **Game download = `jpackage --type app-image`**, zipped (macOS with `ditto`, which keeps the signature, permissions and links; Windows with Ant's zip). It is not an installer. `jpackage` ad-hoc signs the macOS app, which Apple silicon requires for any program to start; it is not notarized. `-XstartOnFirstThread` is passed on macOS only (the Windows JVM would refuse it).
6. **Runtime modules come from `jdeps`**, so a new dependency can never be left out silently: today `java.base`, `java.desktop` and `jdk.unsupported` for the game and `java.base` for the server.
7. **Checks that run in the build, and what they cannot see.** `smokeTestServerPackage` unzips the server zip, starts it on a free port, checks its first line and connects. `smokeTestGamePackage` unzips the game zip and runs the bundled Java on `--help` and on `--self-check` (a new option of the desktop launcher that loads the libGDX and LWJGL native libraries and asks GLFW for its version, without opening a window; it fails if the runtime lacks a module the window needs, such as `jdk.unsupported`), checks `-XstartOnFirstThread` is set on macOS only, and on macOS runs the app launcher and `codesign --verify`. None of this opens a window or runs on Windows here: the user opens the macOS app, and the workflow plus the user check Windows.
8. **Platforms.** The workflow builds the game on `macos-latest` (Apple silicon) and `windows-latest` (64-bit), and the server also on `ubuntu-latest`. Intel Macs are not covered (one more matrix row would add them; the readme says so). `packageGame` on Linux stops with a clear message.
9. **The workflow can be tried without publishing.** It runs for a pushed tag `v*`, and by hand (`workflow_dispatch`); only a tag run creates a release. `.gitattributes` keeps `*.sh` and `gradlew` on LF line endings, because a Windows build machine would otherwise check them out with CRLF.
10. **Instructions for opening an unsigned app** say "Open Anyway" in System Settings (the way on macOS 15 and later, where right-click and Open no longer bypasses the check) and give the `xattr -dr com.apple.quarantine` command; the spec's right-click wording is kept for older macOS. Action versions in the workflow (`@v4`) are the ones known to the author; the dry run in Task 5 is where a retired one would show.

## File Structure

All paths are relative to `/Users/mullaguri.thanuj/projects/worldsim`.

| File | Responsibility |
|---|---|
| `game/.../LaunchOptions.java`, `WorldSimApp.java` (changed) | The view state is saved only when asked for; a failed save never stops the window |
| `gradle.properties`, `net/build.gradle`, `net/src/main/resources/worldsim-version.properties`, `net/.../GameVersion.java` | The game version: set once, written into a resource by the build, read by the code |
| `game/.../StartScreen.java`, `desktop/.../Main.java`, `server/.../ServerMain.java` (changed) | Show the version on the start screen and as the first line of the program output; `--self-check` |
| `gradle/packaging.gradle`, `build.gradle` (changed) | `packageServer`, `packageGame`, the smoke tests and `printGameVersion` |
| `packaging/server/start-server.sh`, `start-server.bat`, `README.txt` | What goes into the server download besides the runtime and the jars |
| `packaging/release-notes.md`, `packaging/check-workflow.rb` | The text of every GitHub Release; a structure check of the workflow file |
| `.github/workflows/release.yml`, `.gitattributes` | Build, check and publish the downloads for a version tag; stable line endings |
| `README.md` | Downloading and playing, building the downloads, publishing a release |

(`...` stands for `src/main/java/worldsim/<package>`; tests are listed per task.)

## Checkpoints for the user

The executor stops at each of these, hands over every command in full, one step at a time, and says exactly what to look for. Nothing here can be checked by Gradle.

| # | After | What the user does | What you should see |
|---|---|---|---|
| 1 | Task 4 | Unzip the macOS download the way a download would arrive and open it (Task 4, Step 8) | The start screen shows "WorldSim 0.3.0 (protocol 1)"; Play alone opens the world and it runs; with the download marked as downloaded from the internet, macOS blocks it once and "Open Anyway" lets it start, exactly as the README says. |
| 2 | Task 5 | Download the artifact of the manual workflow run for Windows and run it on the Windows machine (Task 5, Step 8) | `WorldSim.exe` opens the start screen with the same version line; Play alone runs; hosting and joining from the Mac works; the Windows server zip starts with `start-server.bat`. |
| 3 | Task 6 | Approve the release, then download the macOS and Windows zips from the GitHub Releases page and start them (Task 6, Step 6) | Both start as in checkpoints 1 and 2, with Java not needed. |

---

### Task 1: An installed app never writes into its working directory

**Files:**
- Modify: `game/src/main/java/worldsim/game/LaunchOptions.java`, `game/src/main/java/worldsim/game/WorldSimApp.java`, `README.md` (one paragraph)
- Test: `game/src/test/java/worldsim/game/LaunchOptionsTest.java` (changed), `game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java` (changed: two new tests)

**Interfaces:**
- Consumes: `LaunchOptions.parse(String[])`, `LaunchOptions.DEFAULT_STATE_PATH` (`build/dev/view-state.properties`), `WorldSimApp.saveViewState()` and the test helper `HeadlessHarness.run(...)` from M2.1 and M2.2.
- Produces: `LaunchOptions.statePath()` is `null` unless `--state <file>` is given, or `--resume` is given alone (then it is `DEFAULT_STATE_PATH`); `null` means the view is not saved. `WorldSimApp.saveViewState()` does nothing when the path is `null`; when writing fails it prints one line to standard error (`cannot save the view to <file>: <reason> (carrying on without saving it)`), never tries again and never throws. `scripts/dev.sh` already passes `--state`, so hot reload is unchanged.

Why this comes first: the packaged app showed it. Started from a directory without `build/dev`, the window died two seconds after opening with `NoSuchFileException: ... view-state....tmp -> build/dev/view-state.properties`, because the saved view was always written to a path relative to the working directory, and for a double-clicked app that is neither the project nor writable.

- [ ] **Step 1: Write the failing tests**

`LaunchOptionsTest` now expects no state path by default and checks the three cases that give one. `WorldSimAppSmokeTest` gains two tests: a window started without `--state` saves nothing, and a window whose state file cannot be written (its parent is a regular file) keeps running.

**game/src/test/java/worldsim/game/LaunchOptionsTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LaunchOptionsTest {

    @Test
    void defaultsAreSeedOneNoResumeAndNoSavedView() {
        LaunchOptions options = LaunchOptions.parse(new String[0]);
        assertThat(options.config().seed()).isEqualTo(1);
        assertThat(options.config().width()).isEqualTo(200);
        assertThat(options.resume()).isFalse();
        assertThat(options.statePath()).isNull();
        assertThat(options.stylePath()).isNull();
        assertThat(options.help()).isFalse();
    }

    @Test
    void theViewIsSavedOnlyWhenAskedFor() {
        assertThat(LaunchOptions.parse(new String[] {"--solo", "--seed", "3"}).statePath()).isNull();
        assertThat(LaunchOptions.parse(new String[] {"--resume"}).statePath()).isEqualTo(LaunchOptions.DEFAULT_STATE_PATH);
        assertThat(LaunchOptions.parse(new String[] {"--state", "/tmp/s.properties"}).statePath())
                .isEqualTo(Path.of("/tmp/s.properties"));
        assertThat(LaunchOptions.parse(new String[] {"--resume", "--state", "/tmp/s.properties"}).statePath())
                .isEqualTo(Path.of("/tmp/s.properties"));
        assertThat(LaunchOptions.usage()).contains("nothing is saved");
    }

    @Test
    void everyOptionIsParsed() {
        LaunchOptions options = LaunchOptions.parse(
                new String[] {"--seed", "42", "--resume", "--state", "/tmp/s.properties", "--style", "/tmp/style.properties"});
        assertThat(options.config().seed()).isEqualTo(42);
        assertThat(options.resume()).isTrue();
        assertThat(options.statePath()).isEqualTo(Path.of("/tmp/s.properties"));
        assertThat(options.stylePath()).isEqualTo(Path.of("/tmp/style.properties"));
    }

    @Test
    void helpIsRecognised() {
        assertThat(LaunchOptions.parse(new String[] {"--help"}).help()).isTrue();
        assertThat(LaunchOptions.parse(new String[] {"-h"}).help()).isTrue();
        assertThat(LaunchOptions.usage()).contains("--seed", "--resume", "--state", "--style");
    }

    @Test
    void badInputGivesAReadableMessage() {
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--zoom"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown option: --zoom");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--seed"}))
                .hasMessage("missing value for --seed");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--seed", "abc"}))
                .hasMessage("--seed expects a whole number, got 'abc'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--state"}))
                .hasMessage("missing value for --state");
    }

    @Test
    void withNothingSaidTheStartScreenShowsAndTheMultiplayerDefaultsAreReady() {
        LaunchOptions options = LaunchOptions.parse(new String[0]);
        assertThat(options.playMode()).isEqualTo(LaunchOptions.PlayMode.MENU);
        assertThat(options.port()).isEqualTo(worldsim.net.Protocol.DEFAULT_PORT);
        assertThat(options.speed()).isEqualTo(worldsim.sim.Speed.X1);
        assertThat(options.password()).isEmpty();
        assertThat(options.playerName()).isEqualTo("Player");
        assertThat(options.nation()).isEqualTo(worldsim.net.GameClient.FIRST_FREE);
    }

    @Test
    void hostingTakesAPortASpeedAndAPassword() {
        LaunchOptions options = LaunchOptions.parse(
                new String[] {"--host", "--port", "5000", "--speed", "5", "--password", "pw", "--name", "Ada", "--seed", "9"});
        assertThat(options.playMode()).isEqualTo(LaunchOptions.PlayMode.HOST);
        assertThat(options.port()).isEqualTo(5000);
        assertThat(options.speed()).isEqualTo(worldsim.sim.Speed.X5);
        assertThat(options.password()).isEqualTo("pw");
        assertThat(options.playerName()).isEqualTo("Ada");
        assertThat(options.config().seed()).isEqualTo(9);
    }

    @Test
    void joiningTakesAHostWithAnOptionalPortAndANationChoice() {
        LaunchOptions plain = LaunchOptions.parse(new String[] {"--join", "example.org"});
        assertThat(plain.playMode()).isEqualTo(LaunchOptions.PlayMode.JOIN);
        assertThat(plain.joinHost()).isEqualTo("example.org");
        assertThat(plain.port()).isEqualTo(worldsim.net.Protocol.DEFAULT_PORT);

        LaunchOptions withPort = LaunchOptions.parse(new String[] {"--join", "192.168.1.5:5000", "--nation", "3"});
        assertThat(withPort.joinHost()).isEqualTo("192.168.1.5");
        assertThat(withPort.port()).isEqualTo(5000);
        assertThat(withPort.nation()).isEqualTo(3);

        assertThat(LaunchOptions.parse(new String[] {"--join", "h", "--nation", "spectate"}).nation())
                .isEqualTo(worldsim.net.Protocol.SPECTATOR);
        assertThat(LaunchOptions.parse(new String[] {"--join", "h", "--nation", "auto"}).nation())
                .isEqualTo(worldsim.net.GameClient.FIRST_FREE);
    }

    @Test
    void conflictingOrMisplacedOptionsAreExplained() {
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--host", "--join", "h"}))
                .hasMessage("choose only one of --solo, --host and --join");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--solo", "--host"}))
                .hasMessage("choose only one of --solo, --host and --join");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--host", "--resume"}))
                .hasMessage("--resume works only for a solo world");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--join", ":5000"}))
                .hasMessage("--join expects host or host:port, got ':5000'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--join", "h:99999"}))
                .hasMessage("a port is a number from 0 to 65535, got '99999'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--speed", "max"}))
                .hasMessage("--speed must be 1, 2 or 5, got 'max'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--nation", "-2"}))
                .hasMessage("--nation expects a nation number, auto or spectate, got '-2'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--nation", "x"}))
                .hasMessageContaining("got 'x'");
        assertThat(LaunchOptions.usage()).contains("--host", "--join", "--port", "--speed", "--password", "--name", "--nation");
    }

    @Test
    void aSeedOrResumeOrSoloSkipsTheStartScreenButOtherOptionsDoNot() {
        assertThat(LaunchOptions.parse(new String[] {"--seed", "4"}).playMode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
        assertThat(LaunchOptions.parse(new String[] {"--resume"}).playMode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
        assertThat(LaunchOptions.parse(new String[] {"--solo"}).playMode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
        assertThat(LaunchOptions.parse(new String[] {"--name", "Ada", "--port", "5000", "--password", "x"}).playMode())
                .isEqualTo(LaunchOptions.PlayMode.MENU);
        assertThat(LaunchOptions.parse(new String[] {"--state", "/tmp/s", "--style", "/tmp/y"}).playMode())
                .isEqualTo(LaunchOptions.PlayMode.MENU);
    }

    @Test
    void anAddressIsAHostWithAnOptionalPort() {
        assertThat(LaunchOptions.parseAddress("example.org", 47200)).isEqualTo(new LaunchOptions.Address("example.org", 47200));
        assertThat(LaunchOptions.parseAddress(" 10.0.0.5:6000 ", 47200)).isEqualTo(new LaunchOptions.Address("10.0.0.5", 6000));
        assertThatThrownBy(() -> LaunchOptions.parseAddress("", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LaunchOptions.parseAddress("h:x", 1)).hasMessageContaining("got 'x'");
    }
}
```

**game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import worldsim.world.Settlement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import worldsim.sim.Simulation;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class WorldSimAppSmokeTest {

    /** Default options, with the view state kept in a temporary directory so tests never write into the project. */
    private static LaunchOptions launch(Path dir) {
        return LaunchOptions.parse(new String[] {"--solo", "--state", dir.resolve("view-state.properties").toString()});
    }

    @Test
    void theAppCreatesRendersAndDisposesWithoutAWindow(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        HeadlessHarness.run(app, 5);
        assertThat(app.options().config().seed()).isEqualTo(1);
    }

    @Test
    void panZoomAndModeKeysWorkThroughTheRenderLoop(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        double[] zoom = new double[2];
        HeadlessHarness.run(app, 1280, 800, 8, listener -> {
            MapInputHandler input = app.inputHandler();
            zoom[0] = app.cameraModel().zoom();
            input.mouseMoved(640, 400);
            input.scrolled(0f, -3f);
            input.touchDown(600, 400, 0, 0);
            input.touchDragged(660, 430, 0);
            input.touchUp(660, 430, 0, 0);
            input.keyDown(Input.Keys.NUM_2);
            input.keyDown(Input.Keys.NUM_3);
            input.keyDown(Input.Keys.NUM_4);
            input.keyDown(Input.Keys.NUM_1);
            zoom[1] = app.cameraModel().zoom();
        });
        assertThat(zoom[1]).isGreaterThan(zoom[0]);
        assertThat(app.mode()).isEqualTo(MapMode.TERRAIN);
    }

    @Test
    void clickingACampSelectsItsProvinceAndEscapeClearsIt(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        int[] selected = new int[3];
        HeadlessHarness.run(app, 1280, 800, 4, listener -> {
            worldsim.world.Settlement settlement = app.world().settlements().get(0);
            CameraModel camera = app.cameraModel();
            camera.set(app.layout().centerX(settlement.homeTile()), app.layout().centerY(settlement.homeTile()), 12.0);
            MapInputHandler input = app.inputHandler();
            int sx = (int) Math.round(camera.screenX(app.layout().centerX(settlement.homeTile())));
            int sy = (int) Math.round(camera.screenY(app.layout().centerY(settlement.homeTile())));
            selected[0] = settlement.provinceId();
            input.touchDown(sx, sy, 0, 0);
            input.touchUp(sx, sy, 0, 0);
            selected[1] = app.selectedProvince();
            input.keyDown(Input.Keys.ESCAPE);
            selected[2] = app.selectedProvince();
        });
        assertThat(selected[1]).isEqualTo(selected[0]);
        assertThat(selected[2]).isEqualTo(-1);
    }

    @Test
    void selectingAProvinceShowsItsPanelAndTheModeButtonsSwitchTheMap(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        String[] seen = new String[3];
        HeadlessHarness.run(app, 1280, 800, 4, listener -> {
            Settlement settlement = app.world().settlements().get(0);
            CameraModel camera = app.cameraModel();
            camera.set(app.layout().centerX(settlement.homeTile()), app.layout().centerY(settlement.homeTile()), 12.0);
            int sx = (int) Math.round(camera.screenX(app.layout().centerX(settlement.homeTile())));
            int sy = (int) Math.round(camera.screenY(app.layout().centerY(settlement.homeTile())));
            app.inputHandler().touchDown(sx, sy, 0, 0);
            app.inputHandler().touchUp(sx, sy, 0, 0);
            app.hud().stage().getRoot().findActor("mode-HAPPINESS").fire(new ChangeListener.ChangeEvent());
            app.render();
            seen[0] = ((Label) app.hud().stage().getRoot().findActor("province-title")).getText().toString();
            seen[1] = app.world().province(settlement.provinceId()).name();
            seen[2] = app.mode().name();
        });
        assertThat(seen[0]).isEqualTo(seen[1]);
        assertThat(seen[2]).isEqualTo("HAPPINESS");
    }

    @Test
    void spaceTogglesThePausedFlag(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        boolean[] states = new boolean[2];
        HeadlessHarness.run(app, 1280, 800, 2, listener -> {
            states[0] = app.client().isPaused();
            app.inputHandler().keyDown(Input.Keys.SPACE);
            waitUntil(() -> !app.client().isPaused());
            states[1] = app.client().isPaused();
        });
        assertThat(states[0]).isTrue();
        assertThat(states[1]).isFalse();
    }

    @Test
    void theTopBarButtonsControlTheClockThroughTheServer(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        Object[] seen = new Object[3];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            app.hud().stage().getRoot().findActor("speed-X5").fire(new ChangeListener.ChangeEvent());
            waitUntil(() -> app.client().speed() == Speed.X5 && !app.client().isPaused());
            seen[0] = app.client().speed();
            seen[1] = app.client().isPaused();
            app.hud().stage().getRoot().findActor("pause").fire(new ChangeListener.ChangeEvent());
            waitUntil(() -> app.client().isPaused());
            seen[2] = app.client().isPaused();
        });
        assertThat(seen[0]).isEqualTo(Speed.X5);
        assertThat(seen[1]).isEqualTo(false);
        assertThat(seen[2]).isEqualTo(true);
    }

    @Test
    void reloadingTheStyleKeepsTheWindowWorking(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        HeadlessHarness.run(app, 1280, 800, 4, listener -> {
            app.inputHandler().keyDown(Input.Keys.F5);
            app.inputHandler().keyDown(Input.Keys.NUM_2);
        });
        assertThat(app.mode()).isEqualTo(MapMode.PROVINCE);
    }

    @Test
    void theViewStateIsSavedOnExit(@TempDir Path dir) {
        Path file = dir.resolve("view-state.properties");
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--seed", "5", "--state", file.toString()}));
        HeadlessHarness.run(app, 1280, 800, 3, listener -> app.inputHandler().keyDown(Input.Keys.NUM_3));
        ViewState state = ViewStateFile.load(file).orElseThrow();
        assertThat(state.seed()).isEqualTo(5);
        assertThat(state.mode()).isEqualTo(MapMode.RESOURCE);
        assertThat(state.paused()).isTrue();
        assertThat(state.selectedProvince()).isEqualTo(-1);
    }

    @Test
    void withoutAStateOptionTheWindowSavesNothingAndReadsNothing() {
        LaunchOptions options = LaunchOptions.parse(new String[] {"--solo"});
        assertThat(options.statePath()).isNull();
        WorldSimApp app = new WorldSimApp(options);
        HeadlessHarness.run(app, 1280, 800, 3, listener -> app.saveViewState());
        assertThat(app.client()).isNotNull();
    }

    @Test
    void aViewThatCannotBeSavedDoesNotStopTheWindow(@TempDir Path dir) throws IOException {
        Path blocker = Files.writeString(dir.resolve("not-a-directory"), "x");
        LaunchOptions options =
                LaunchOptions.parse(new String[] {"--solo", "--state", blocker.resolve("view-state.properties").toString()});
        WorldSimApp app = new WorldSimApp(options);
        HeadlessHarness.run(app, 1280, 800, 3, listener -> app.saveViewState());
        assertThat(blocker).hasContent("x");
    }

    @Test
    void resumingRestoresTheDayTheViewAndTheSelectionAndReproducesTheSameWorld(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("view-state.properties");
        ViewState saved = new ViewState(7, 400, Speed.X2, true, MapMode.PROVINCE, 150, 90, 9.0, 12);
        ViewStateFile.save(file, saved);
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--resume", "--state", file.toString()}));
        ViewState[] restored = new ViewState[1];
        Snapshot[] snapshot = new Snapshot[1];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            restored[0] = app.captureViewState();
            snapshot[0] = app.client().snapshot();
        });
        assertThat(restored[0].seed()).isEqualTo(7);
        assertThat(restored[0].day()).isEqualTo(400);
        assertThat(restored[0].speed()).isEqualTo(Speed.X2);
        assertThat(restored[0].paused()).isTrue();
        assertThat(restored[0].mode()).isEqualTo(MapMode.PROVINCE);
        assertThat(restored[0].selectedProvince()).isEqualTo(12);
        assertThat(restored[0].zoom()).isEqualTo(9.0);
        assertThat(restored[0].cameraX()).isEqualTo(150);
        Simulation fresh = Simulation.create(WorldGenerator.generate(WorldGenConfig.defaults(7)));
        fresh.runDays(400);
        assertThat(snapshot[0]).isEqualTo(Snapshot.of(fresh));
    }

    @Test
    void resumingWithoutAUsableStateStartsFresh(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("view-state.properties");
        Files.writeString(file, "garbage");
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--resume", "--seed", "3", "--state", file.toString()}));
        long[] day = new long[1];
        HeadlessHarness.run(app, 1280, 800, 2, listener -> day[0] = app.client().snapshot().day());
        assertThat(day[0]).isZero();
        assertThat(app.captureViewState().seed()).isEqualTo(3);
    }

    @Test
    void theWindowPlaysAsTheFirstNationThroughAClientThatIsClosedOnExit(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        HeadlessHarness.run(app, 1280, 800, 2, listener -> {
            assertThat(app.client().nation()).isZero();
            assertThat(app.client().mode()).isEqualTo(worldsim.net.Mode.SOLO);
            assertThat(app.client().isConnected()).isTrue();
        });
        assertThat(app.client().isConnected()).isFalse();
    }

    private static void waitUntil(java.util.function.BooleanSupplier condition) {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    @Test
    void withoutAChoiceTheStartScreenShowsFirstAndPlayingAloneEntersTheWorld(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--state", dir.resolve("view-state.properties").toString()}));
        boolean[] seen = new boolean[3];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            seen[0] = app.startScreen() != null && app.client() == null;
            app.startScreen().stage().getRoot().findActor("solo").fire(new ChangeListener.ChangeEvent());
            waitUntil(() -> {
                app.render();
                return app.client() != null;
            });
            seen[1] = app.startScreen() == null;
            seen[2] = app.client().mode() == worldsim.net.Mode.SOLO && app.client().nation() == 0;
        });
        assertThat(seen).containsExactly(true, true, true);
        assertThat(app.client().isConnected()).as("closed on exit").isFalse();
    }

    @Test
    void aFormThatIsNotValidShowsWhatIsWrongAndStartsNothing(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--state", dir.resolve("view-state.properties").toString()}));
        String[] status = new String[1];
        HeadlessHarness.run(app, 1280, 800, 2, listener -> {
            ((com.badlogic.gdx.scenes.scene2d.ui.TextField) app.startScreen().stage().getRoot().findActor("seed")).setText("not a number");
            app.startScreen().stage().getRoot().findActor("solo").fire(new ChangeListener.ChangeEvent());
            app.render();
            status[0] = ((Label) app.startScreen().stage().getRoot().findActor("status")).getText().toString();
        });
        assertThat(status[0]).isEqualTo("The world seed must be a whole number.");
        assertThat(app.client()).isNull();
    }

    @Test
    void closingTheWindowWhileOnTheStartScreenIsHarmless(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--state", dir.resolve("view-state.properties").toString()}));
        HeadlessHarness.run(app, 1280, 800, 2, listener -> app.render());
        assertThat(app.client()).isNull();
        assertThat(Files.exists(dir.resolve("view-state.properties"))).isFalse();
    }

    @Test
    void theHarnessReportsAnExceptionThrownWhileRendering() {
        ApplicationAdapter broken = new ApplicationAdapter() {
            @Override
            public void render() {
                throw new IllegalStateException("boom");
            }
        };
        assertThatThrownBy(() -> HeadlessHarness.run(broken, 3))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("boom");
    }

    @Test
    void theHappinessMapIsRecolouredAsDaysPass(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        HeadlessHarness.run(app, 1280, 800, 90, listener -> {
            app.inputHandler().keyDown(Input.Keys.NUM_4);
            app.client().setSpeed(Speed.MAX);
        });
        assertThat(app.mode()).isEqualTo(MapMode.HAPPINESS);
        assertThat(app.coloredDay()).isGreaterThan(0);
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: FAIL at `:game:test` with exactly four failed tests: `LaunchOptionsTest > defaultsAreSeedOneNoResumeAndNoSavedView`, `LaunchOptionsTest > theViewIsSavedOnlyWhenAskedFor`, `WorldSimAppSmokeTest > withoutAStateOptionTheWindowSavesNothingAndReadsNothing` and `WorldSimAppSmokeTest > aViewThatCannotBeSavedDoesNotStopTheWindow`.

- [ ] **Step 3: Implement**

Replace `LaunchOptions.java` (the changes: `statePath` may be `null`; `parse` starts with no state path and uses the default only for `--resume`; the usage text and the record's documentation say so):

**game/src/main/java/worldsim/game/LaunchOptions.java**

```java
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
```

Replace `WorldSimApp.java` (the changes: the saved view is read only when `--resume` has a path; `saveViewState()` returns at once without a path, and reports a failed save once instead of throwing; the unused `UncheckedIOException` import goes):

**game/src/main/java/worldsim/game/WorldSimApp.java**

```java
package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.ScreenUtils;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;
import worldsim.net.GameClient;
import worldsim.net.Mode;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;

/**
 * The viewer application: generates the world, runs the simulation and draws the map. The view
 * state is saved every {@link #SAVE_INTERVAL_SECONDS} seconds and on exit; started with
 * {@code --resume}, it re-simulates to the saved day and restores the view.
 */
public final class WorldSimApp extends ApplicationAdapter {

    /** How often the view state is written while the window is open. */
    static final float SAVE_INTERVAL_SECONDS = 2f;

    /** While the happiness map shows, its colours are recomputed at most this often (in seconds) as days pass. */
    static final float COLOR_REFRESH_SECONDS = 0.25f;

    private final LaunchOptions options;
    private float secondsSinceSave;
    private boolean viewStateUnsavable;
    private Style style;
    private World world;
    private Session session;
    private GameClient client;
    private HexLayout layout;
    private CameraModel cameraModel;
    private OrthographicCamera camera;
    private MapMesh mapMesh;
    private OverlayRenderer overlay;
    private Hud hud;
    private int selectedProvince = -1;
    private MapMode mode = MapMode.TERRAIN;
    private long coloredDay;
    private float secondsSinceColors;
    private MapInputHandler input;
    private LaunchOptions.PlayMode playing;
    private StartScreen startScreen;
    private boolean starterRunning;
    private volatile boolean disposed;
    private final AtomicReference<Started> starting = new AtomicReference<>();

    /** The outcome of starting a world from the start screen: a session, or the reason there is none. */
    private record Started(Session session, StartRequest request, String problem) {}

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void create() {
        style = loadStyle();
        if (options.playMode() == LaunchOptions.PlayMode.MENU) {
            startScreen = new StartScreen(style, options, this::startFromMenu);
            Gdx.input.setInputProcessor(startScreen.stage());
            return;
        }
        ViewState saved = options.resume() && options.statePath() != null
                ? ViewStateFile.load(options.statePath()).orElse(null)
                : null;
        StartRequest request = StartRequest.from(options);
        if (saved != null) {
            request = request.withSeed(saved.seed());
        }
        enterWorld(openSession(request, saved), request.mode(), saved);
    }

    /** Starts the world the player chose on the start screen, off the window thread: it can take seconds. */
    private void startFromMenu(StartRequest request) {
        if (starterRunning) {
            return;
        }
        starterRunning = true;
        startScreen.setBusy(true);
        startScreen.showStatus(request.mode() == LaunchOptions.PlayMode.JOIN ? "Joining..." : "Starting the world...", false);
        Thread starter = new Thread(() -> {
            Started result;
            try {
                result = new Started(openSession(request, null), request, "");
            } catch (SessionException e) {
                result = new Started(null, request, e.getMessage());
            }
            if (disposed && result.session() != null) {
                result.session().close();
                return;
            }
            starting.set(result);
        }, "world-starter");
        starter.setDaemon(true);
        starter.start();
    }

    /** Builds everything the window needs around a world that is ready: the map, the overlays, the panels and the input. */
    private void enterWorld(Session newSession, LaunchOptions.PlayMode playMode, ViewState saved) {
        session = newSession;
        playing = playMode;
        client = session.client();
        world = client.world();
        layout = new HexLayout(world.grid(), 1.0);
        cameraModel = new CameraModel(
                layout.worldWidth(), layout.worldHeight(), Math.max(1, Gdx.graphics.getWidth()), Math.max(1, Gdx.graphics.getHeight()));
        camera = new OrthographicCamera();
        mapMesh = new MapMesh(world.grid(), layout);
        overlay = new OverlayRenderer(world, layout, style);
        refreshColors();
        input = new MapInputHandler(cameraModel, new MapInputHandler.Listener() {
            @Override
            public void modeSelected(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }

            @Override
            public void clicked(int screenX, int screenY) {
                selectedProvince = MapPicker.provinceAt(world, layout, cameraModel, screenX, screenY);
            }

            @Override
            public void togglePause() {
                WorldSimApp.this.togglePause();
            }

            @Override
            public void reloadStyle() {
                style = loadStyle();
                overlay.setStyle(style);
                refreshColors();
                hud.dispose();
                hud = newHud();
                Gdx.input.setInputProcessor(new InputMultiplexer(hud.stage(), input));
            }

            @Override
            public void clearSelection() {
                selectedProvince = -1;
            }
        });
        hud = newHud();
        Gdx.input.setInputProcessor(new InputMultiplexer(hud.stage(), input));
        if (saved != null) {
            mode = saved.mode();
            selectedProvince = saved.selectedProvince() < world.provinces().size() ? saved.selectedProvince() : -1;
            cameraModel.set(saved.cameraX(), saved.cameraY(), saved.zoom());
            refreshColors();
        }
    }

    private Session openSession(StartRequest request, ViewState saved) {
        try {
            WorldGenConfig config = WorldGenConfig.defaults(request.seed());
            return switch (request.mode()) {
                case SOLO -> saved == null
                        ? Session.solo(config, 0, Speed.X1, true)
                        : Session.solo(config, saved.day(), saved.speed(), saved.paused());
                case HOST -> Session.host(config, request.speed(), request.password(), request.port(), request.name());
                case JOIN -> Session.join(request.joinHost(), request.port(), request.name(), request.password(), request.nation());
                case MENU -> throw new IllegalStateException("the start screen is not a way to play");
            };
        } catch (IOException e) {
            throw new SessionException(switch (request.mode()) {
                case SOLO, MENU -> "cannot start the world: " + e.getMessage();
                case HOST -> "cannot host on port " + request.port() + ": " + e.getMessage();
                case JOIN -> "cannot join " + request.joinHost() + ":" + request.port() + ": " + e.getMessage();
            }, e);
        }
    }

    /** The current view as a state that {@code --resume} can restore. */
    ViewState captureViewState() {
        return new ViewState(
                world.seed(), client.snapshot().day(), client.speed(), client.isPaused(), mode,
                cameraModel.centerX(), cameraModel.centerY(), cameraModel.zoom(), selectedProvince);
    }

    void saveViewState() {
        if (playing != LaunchOptions.PlayMode.SOLO || options.statePath() == null || viewStateUnsavable) {
            return; // only a solo world is restored, and only when the player asked for a saved view
        }
        try {
            ViewStateFile.save(options.statePath(), captureViewState());
        } catch (IOException e) {
            // A view that cannot be saved must never stop the window: say so once and go on.
            viewStateUnsavable = true;
            System.err.println("cannot save the view to " + options.statePath() + ": " + e.getMessage()
                    + " (carrying on without saving it)");
        }
    }

    private Hud newHud() {
        Hud created = new Hud(style, new Hud.Actions() {
            @Override
            public void togglePause() {
                WorldSimApp.this.togglePause();
            }

            @Override
            public void setSpeed(Speed speed) {
                client.setSpeed(speed);
            }

            @Override
            public void setMode(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }
        });
        created.setClockControlsVisible(client.mode() == Mode.SOLO);
        created.resize(cameraModel.viewWidth(), cameraModel.viewHeight());
        return created;
    }

    private void togglePause() {
        if (client.mode() != Mode.SOLO) {
            return; // the clock of a multiplayer world is fixed
        }
        if (client.isPaused()) {
            client.resume();
        } else {
            client.pause();
        }
    }

    private Style loadStyle() {
        if (options.stylePath() == null) {
            return Style.builtIn();
        }
        try {
            return Style.load(options.stylePath());
        } catch (IOException e) {
            throw new IllegalStateException("cannot read style file " + options.stylePath(), e);
        }
    }

    private void refreshColors() {
        Snapshot snapshot = client.snapshot();
        mapMesh.setColors(TileColorizer.colors(world, mode, snapshot, style));
        coloredDay = snapshot.day();
        secondsSinceColors = 0;
    }

    /** The happiness map depends on the simulation, so it is recomputed as days pass (not every frame: it touches every tile). */
    private void keepHappinessMapCurrent(Snapshot snapshot, float delta) {
        secondsSinceColors += delta;
        if (mode == MapMode.HAPPINESS && snapshot.day() != coloredDay && secondsSinceColors >= COLOR_REFRESH_SECONDS) {
            refreshColors();
        }
    }

    @Override
    public void resize(int width, int height) {
        if (width > 0 && height > 0) {
            if (startScreen != null) {
                startScreen.resize(width, height);
                return;
            }
            cameraModel.resize(width, height);
            hud.resize(width, height);
        }
    }

    @Override
    public void render() {
        int background = style.color("ui.background");
        ScreenUtils.clear(
                ((background >> 16) & 0xff) / 255f, ((background >> 8) & 0xff) / 255f, (background & 0xff) / 255f, 1f);
        if (startScreen != null) {
            renderStartScreen();
            return;
        }
        double zoom = cameraModel.zoom();
        camera.setToOrtho(false, (float) (cameraModel.viewWidth() / zoom), (float) (cameraModel.viewHeight() / zoom));
        camera.position.set((float) cameraModel.centerX(), (float) cameraModel.centerY(), 0f);
        camera.update();
        mapMesh.render(camera.combined);
        overlay.draw(camera, cameraModel, client.snapshot(), selectedProvince);
        Snapshot snapshot = client.snapshot();
        keepHappinessMapCurrent(snapshot, Gdx.graphics.getDeltaTime());
        ProvincePanelModel.Panel panel =
                selectedProvince < 0 ? null : ProvincePanelModel.of(world, snapshot, selectedProvince);
        hud.update(snapshot, client.isPaused(), client.speed(), mode, panel);
        hud.setSession(
                SessionText.you(client.nation(), client.nations()),
                SessionText.sidePanel(
                        client.mode() == Mode.MULTIPLAYER,
                        session.hostLine(),
                        client.disconnectReason(),
                        client.players(),
                        client.nations()));
        hud.draw(Gdx.graphics.getDeltaTime());
        secondsSinceSave += Gdx.graphics.getDeltaTime();
        if (secondsSinceSave >= SAVE_INTERVAL_SECONDS) {
            secondsSinceSave = 0;
            saveViewState();
        }
    }

    /** Draws the start screen, and moves on to the world once the one the player asked for is ready. */
    private void renderStartScreen() {
        Started result = starting.getAndSet(null);
        if (result != null) {
            starterRunning = false;
            if (result.session() != null) {
                startScreen.dispose();
                startScreen = null;
                enterWorld(result.session(), result.request().mode(), null);
                return;
            }
            startScreen.showStatus(result.problem(), true);
            startScreen.setBusy(false);
        }
        startScreen.draw(Gdx.graphics.getDeltaTime());
    }

    @Override
    public void dispose() {
        disposed = true;
        if (startScreen != null) {
            startScreen.dispose();
        }
        if (session == null) {
            return;
        }
        saveViewState();
        session.close();
        mapMesh.dispose();
        overlay.dispose();
        hud.dispose();
    }

    /** The input handler, for tests. */
    MapInputHandler inputHandler() {
        return input;
    }

    CameraModel cameraModel() {
        return cameraModel;
    }

    MapMode mode() {
        return mode;
    }

    long coloredDay() {
        return coloredDay;
    }

    GameClient client() {
        return client;
    }

    Session session() {
        return session;
    }

    /** The start screen while it is showing, else null. */
    StartScreen startScreen() {
        return startScreen;
    }

    World world() {
        return world;
    }

    HexLayout layout() {
        return layout;
    }

    int selectedProvince() {
        return selectedProvince;
    }

    Hud hud() {
        return hud;
    }
}
```

Replace `README.md` (the only change is the paragraph about the saved view in "Open the game"; Task 6 rewrites more of it):

**README.md**

````markdown
# WorldSim

A real-time world simulator written in Java, played alone or with friends (each human leads their
own nation). You lead a small founding group on a procedurally generated world: every human has
needs, buildings need real resources, and unhappy people can overthrow you. The full design is in
`docs/superpowers/specs/2026-12-30-worldsim-design.md`.

## Status

Milestone M2.2: the game runs as a server and clients. Play alone, host a world for friends or join
one, from a start screen or the command line, or run a dedicated server. The desktop viewer (map,
camps, time controls, province panel) sits on top of M2 (humans, households, needs, happiness and
lifecycle for the founding camps) with a hot-reload dev loop. There are no gameplay commands yet
(orders arrive with M4), so friends can watch the same world run, not yet change it.

## Build and test

Requires Java 21. The Gradle wrapper downloads Gradle itself.

```
./gradlew build
```

## Open the game

```
./gradlew :desktop:run
```

With no options the start screen opens: your name, then **Play alone** (with a world seed),
**Host a world** (port, speed, optional password) or **Join** (address, optional password, play as
the first free nation or just watch). To skip it, start with `--solo`, `--seed`, `--host` or
`--join`, for example `./gradlew :desktop:run --args="--seed 42"`.

Controls: drag to pan, scroll to zoom, click a province to open its panel, `1` terrain, `2`
province, `3` resource, `4` happiness map, `Space` pause or resume, `Esc` clear the selection, `F5`
reload `game/src/main/resources/style.properties` (colours and sizes) without restarting. The top
bar shows the date, population and the pause and speed buttons. Nothing is saved by default. With
`--state <file>` (or `--resume`, which uses `build/dev/view-state.properties`) the viewer saves where
you are every two seconds and on exit, and `--resume` restores it; the hot-reload loop works this way.

Options: `--seed`, `--solo`, `--host`, `--join`, `--port`, `--speed`, `--password`, `--name`,
`--nation`, `--resume`, `--state`, `--style`, `--help`. Only a solo world saves and resumes its view.

## Play with friends

One person hosts: press **Host a world** (or start with `--host --speed 2 --password secret`). The
side panel shows the address to give out, such as `192.168.1.5:47200`. Everyone else presses
**Join** and types it (or starts with `--join 192.168.1.5:47200 --name Ada`).

- Each player leads one of the eight founding nations; more people can watch. A name keeps its
  nation: leave and come back under the same name and it is yours again.
- A multiplayer world runs at the speed the host chose, with no pause. It ends when the host quits.
- Direct connections only: friends on the same network just work; over the internet the host's
  router must forward the port (47200 by default) to the host's computer, or use the dedicated
  server on a machine that is reachable. There is no encryption and no accounts: use it with
  friends, and set a password.

To run a world without a window (for example on another computer):

```
./gradlew :server:run --args="--seed 1 --speed 2 --password secret"
```

Options: `--seed`, `--port`, `--speed 1|2|5`, `--password`, `--help`. It logs joins and leaves and
stops with `Ctrl-C`.

To start several windows on one computer, build the launchers once with
`./gradlew :desktop:installDist` and run `desktop/build/install/desktop/bin/desktop` once per
window (the server is `server/build/install/server/bin/server`).

## Hot reload

```
scripts/dev.sh
```

Start it once and leave it running; `Ctrl-C` stops it. It recompiles on every save
(`gradlew -t :desktop:classes`) and relaunches the window when something changes:

- **Save a source file:** the window reopens where you were. The relaunch passes `--resume`: the
  world is rebuilt from the same seed, the simulation is re-run to the saved day, and the camera,
  speed, map mode and selected province come back as they were.
- **Save `scripts/dev.properties`:** the window reopens on a fresh world with the new settings (a
  `seed` for now). A bad value prints an error and leaves the current window alone.
- **Close the window:** the loop keeps running and reopens it on your next save.
- **Style only:** edit `game/src/main/resources/style.properties` and press `F5` in the window; no
  restart needed.

Arguments to `dev.sh` go to the game and win over the settings file, e.g. `scripts/dev.sh --seed 7`.

Everything it prints (compiler output, the `[dev]` lines and the game's own output) also goes to
`build/dev/dev.log`; the run before is kept as `build/dev/dev.previous.log`.

## Generate a world

```
./gradlew :tools:run --args="--seed 42 --map terrain"
```

Options: `--seed`, `--width`, `--height`, `--land`, `--provinces`, `--nations`, `--villages`,
`--map terrain|province|resource`, `--help`. The same seed always produces the same world.

## Run the founding camps

```
./gradlew :tools:simrun --args="--seed 1 --years 60"
```

Prints a year-by-year population table across the founding camps (population range, births,
deaths, starvation, happiness, misery share, approval, food satisfaction), a final summary per
camp, and an invariant check. The same seed and year count always give the same report.

## Layout

- `core`: the simulation (pure Java, no libGDX). World generation (`world`), humans and
  households (`people`), goods and foraging (`economy`), and the daily systems (`sim`).
- `game`: the libGDX viewer (start screen, map mesh, input, panels, view state). It reads only from a
  `GameClient`. Depends on `core`, `net` and `server`; none of them depend on it.
- `desktop`: the LWJGL3 launcher (`worldsim.desktop.Main`) and the hot-reload launcher
  (`worldsim.desktop.DevLauncher`).
- `net`: the messages between clients and the server, their binary codec, and the in-memory and
  TCP transports, plus `GameClient`. Depends on `core`.
- `server`: `GameServer` (owns the simulation, the nation slots and the clock), `DedicatedServer`
  and `ServerMain`. Depends on `core` and `net`.
- `tools`: headless runners (`worldsim.tools.WorldGenMain` and `worldsim.tools.SimMain`).
````

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: `BUILD SUCCESSFUL`; the four tests of Step 2 `PASSED` with everything before them.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 483 tests `PASSED` in total (480 before this task), none failed or skipped, no compiler warnings.

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add game README.md
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Save the view only when asked for, and never let a failed save stop the window"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 2: The game version

**Files:**
- Modify: `gradle.properties`, `net/build.gradle`, `game/src/main/java/worldsim/game/StartScreen.java`, `desktop/src/main/java/worldsim/desktop/Main.java`, `server/src/main/java/worldsim/server/ServerMain.java`
- Create: `net/src/main/resources/worldsim-version.properties`, `net/src/main/java/worldsim/net/GameVersion.java`
- Test: `net/src/test/java/worldsim/net/GameVersionTest.java`, `game/src/test/java/worldsim/game/StartScreenTest.java` (changed: one new test)

**Interfaces:**
- Consumes: `Protocol.VERSION` (net); `StartScreen` and its test helper `withScreen(...)` (game).
- Produces: `gameVersion=0.3.0` in `gradle.properties` (a project property in every build file). The build writes it into the resource `worldsim-version.properties` of `net` (token `@version@`) and passes it to the `net` tests as the system property `worldsim.gameVersion`. `GameVersion.current()` is that version (`"dev"` if the resource is missing, blank or unfilled), `GameVersion.describe()` is `"WorldSim 0.3.0 (protocol 1)"`. The start screen has a label named `version` with that text. `desktop` `Main` prints the line before the usage text for `--help`, and `ServerMain` prints it as the first line of every run (the smoke tests in Tasks 3 and 4 check it).

- [ ] **Step 1: Write the failing tests**

`GameVersionTest` checks that the build put the version of `gradle.properties` into the resource, how the version is described, and that a missing, blank or unfilled value reads as `dev`. `StartScreenTest` gains a test that the start screen shows the description.

**net/src/test/java/worldsim/net/GameVersionTest.java**

```java
package worldsim.net;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GameVersionTest {

    @Test
    void theBuildPutsTheVersionFromGradlePropertiesIntoTheResource() {
        String expected = System.getProperty("worldsim.gameVersion");
        assertThat(expected).as("system property set by net/build.gradle").matches("\\d+\\.\\d+\\.\\d+");
        assertThat(GameVersion.current()).isEqualTo(expected);
    }

    @Test
    void theVersionIsDescribedTogetherWithTheProtocol() {
        assertThat(GameVersion.describe("1.2.3")).isEqualTo("WorldSim 1.2.3 (protocol " + Protocol.VERSION + ")");
        assertThat(GameVersion.describe()).isEqualTo(GameVersion.describe(GameVersion.current()));
    }

    @Test
    void aMissingBlankOrUnfilledVersionIsCalledDev() {
        assertThat(GameVersion.clean(null)).isEqualTo("dev");
        assertThat(GameVersion.clean("  ")).isEqualTo("dev");
        assertThat(GameVersion.clean("@version@")).isEqualTo("dev");
        assertThat(GameVersion.clean(" 0.3.0 ")).isEqualTo("0.3.0");
    }
}
```

**game/src/test/java/worldsim/game/StartScreenTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.net.GameClient;
import worldsim.net.GameVersion;
import worldsim.net.Protocol;
import worldsim.sim.Speed;

class StartScreenTest {

    /** Builds the screen inside a headless application, runs the check against it and disposes it. */
    private interface Check {
        void run(StartScreen screen, List<StartRequest> requests);
    }

    private static void withScreen(LaunchOptions options, Check check) {
        List<StartRequest> requests = new ArrayList<>();
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                StartScreen screen = new StartScreen(Style.builtIn(), options, requests::add);
                screen.resize(1280, 800);
                check.run(screen, requests);
                screen.draw(0.016f);
                screen.dispose();
            }
        }, 2);
    }

    private static Actor actor(StartScreen screen, String name) {
        Actor actor = screen.stage().getRoot().findActor(name);
        assertThat(actor).as(name).isNotNull();
        return actor;
    }

    private static void click(StartScreen screen, String name) {
        actor(screen, name).fire(new ChangeListener.ChangeEvent());
    }

    /** Picks one of the toggle buttons, as a mouse click would. */
    private static void choose(StartScreen screen, String name) {
        ((TextButton) actor(screen, name)).setChecked(true);
    }

    private static void type(StartScreen screen, String field, String text) {
        ((TextField) actor(screen, field)).setText(text);
    }

    private static String status(StartScreen screen) {
        return ((Label) actor(screen, "status")).getText().toString();
    }

    @Test
    void theGameVersionIsShown() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) ->
                assertThat(((Label) actor(screen, "version")).getText().toString()).isEqualTo(GameVersion.describe()));
    }

    @Test
    void theFieldsStartWithTheCommandLineValues() {
        LaunchOptions options = LaunchOptions.parse(
                new String[] {"--name", "Ada", "--seed", "7", "--port", "6000", "--speed", "5", "--password", "pw", "--solo"});
        withScreen(options, (screen, requests) -> {
            assertThat(((TextField) actor(screen, "name")).getText()).isEqualTo("Ada");
            assertThat(((TextField) actor(screen, "seed")).getText()).isEqualTo("7");
            assertThat(((TextField) actor(screen, "host-port")).getText()).isEqualTo("6000");
            assertThat(((TextField) actor(screen, "host-password")).getText()).isEqualTo("pw");
            assertThat(((TextButton) actor(screen, "speed-5")).isChecked()).isTrue();
            assertThat(((TextButton) actor(screen, "speed-1")).isChecked()).isFalse();
            assertThat(((TextButton) actor(screen, "nation-auto")).isChecked()).isTrue();
        });
    }

    @Test
    void playingAloneHandsOverASoloRequest() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            type(screen, "name", "Ada");
            type(screen, "seed", "12");
            click(screen, "solo");
            assertThat(requests).hasSize(1);
            assertThat(requests.get(0).mode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
            assertThat(requests.get(0).seed()).isEqualTo(12);
            assertThat(requests.get(0).name()).isEqualTo("Ada");
        });
    }

    @Test
    void hostingHandsOverThePortSpeedAndPassword() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            type(screen, "host-port", "5555");
            type(screen, "host-password", "secret");
            choose(screen, "speed-2");
            click(screen, "host");
            assertThat(requests).hasSize(1);
            StartRequest request = requests.get(0);
            assertThat(request.mode()).isEqualTo(LaunchOptions.PlayMode.HOST);
            assertThat(request.port()).isEqualTo(5555);
            assertThat(request.password()).isEqualTo("secret");
            assertThat(request.speed()).isEqualTo(Speed.X2);
        });
    }

    @Test
    void joiningHandsOverTheAddressAndTheChosenNation() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            type(screen, "join-address", "10.0.0.7:4000");
            type(screen, "join-password", "pw");
            click(screen, "join");
            choose(screen, "nation-spectate");
            click(screen, "join");
            assertThat(requests).hasSize(2);
            assertThat(requests.get(0).nation()).isEqualTo(GameClient.FIRST_FREE);
            assertThat(requests.get(1).nation()).isEqualTo(Protocol.SPECTATOR);
            assertThat(requests.get(1).joinHost()).isEqualTo("10.0.0.7");
            assertThat(requests.get(1).port()).isEqualTo(4000);
            assertThat(requests.get(1).password()).isEqualTo("pw");
        });
    }

    @Test
    void aFormThatIsNotValidSaysWhatIsWrongAndHandsOverNothing() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            type(screen, "name", "");
            click(screen, "solo");
            assertThat(status(screen)).isEqualTo("Please type your name.");
            type(screen, "name", "Ada");
            click(screen, "join");
            assertThat(status(screen)).startsWith("Type the host's address");
            type(screen, "host-port", "x");
            click(screen, "host");
            assertThat(status(screen)).isEqualTo("The port must be a number from 0 to 65535.");
            assertThat(requests).isEmpty();
        });
    }

    @Test
    void whileBusyTheButtonsDoNothingAndStatusLinesCanBeShown() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            screen.setBusy(true);
            screen.showStatus("Joining...", false);
            click(screen, "solo");
            click(screen, "host");
            click(screen, "join");
            assertThat(requests).isEmpty();
            assertThat(status(screen)).isEqualTo("Joining...");
            screen.setBusy(false);
            click(screen, "solo");
            assertThat(requests).hasSize(1);
        });
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :net:test :game:test`

Expected: FAIL at `:net:compileTestJava` with `cannot find symbol` for `GameVersion`.

- [ ] **Step 3: Implement**

The version is set once, here:

**gradle.properties**

```properties
# libGDX version used by the game and desktop modules.
gdxVersion=1.13.1

# The version of the game. It is shown on the start screen, named in every download, and a release is
# tagged v<gameVersion> (for example v0.3.0). Compatibility between players is decided by
# Protocol.VERSION, not by this number.
gameVersion=0.3.0
```

`net` writes it into a resource and hands it to its tests (a token filter, so nothing else in the file is touched):

**net/build.gradle**

```groovy
plugins {
    id 'java-library'
}

description = 'Messages, the binary codec and the transports (in-memory and TCP) between game clients and the server.'

dependencies {
    api project(':core')
}

processResources {
    // worldsim-version.properties says which version of the game this build is.
    filesMatching('worldsim-version.properties') {
        filter(org.apache.tools.ant.filters.ReplaceTokens, tokens: [version: gameVersion])
    }
    inputs.property('gameVersion', gameVersion)
}

tasks.named('test') {
    // GameVersionTest checks that the build put the version in the resource.
    systemProperty 'worldsim.gameVersion', gameVersion
}
```

**net/src/main/resources/worldsim-version.properties**

```properties
# Filled in by the build from gameVersion in gradle.properties (see net/build.gradle).
version=@version@
```

**net/src/main/java/worldsim/net/GameVersion.java**

```java
package worldsim.net;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * The version of this build of the game. The build writes it into {@code worldsim-version.properties}
 * from {@code gameVersion} in {@code gradle.properties}; it is shown on the start screen and in the
 * server's first line. Whether two players can play together is decided by {@link Protocol#VERSION},
 * not by this number.
 */
public final class GameVersion {

    private static final String RESOURCE = "/worldsim-version.properties";
    private static final String UNKNOWN = "dev";
    private static final String CURRENT = read();

    private GameVersion() {}

    /** The game version, for example {@code "0.3.0"}; {@code "dev"} if the build did not supply one. */
    public static String current() {
        return CURRENT;
    }

    /** The version in words, for example {@code "WorldSim 0.3.0 (protocol 1)"}. */
    public static String describe() {
        return describe(CURRENT);
    }

    static String describe(String version) {
        return "WorldSim " + version + " (protocol " + Protocol.VERSION + ")";
    }

    /** The version if it is a real one; {@code "dev"} for a missing, blank or unfilled ({@code @version@}) value. */
    static String clean(String raw) {
        if (raw == null || raw.isBlank() || raw.startsWith("@")) {
            return UNKNOWN;
        }
        return raw.strip();
    }

    private static String read() {
        try (InputStream in = GameVersion.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                return UNKNOWN;
            }
            Properties properties = new Properties();
            properties.load(in);
            return clean(properties.getProperty("version"));
        } catch (IOException e) {
            return UNKNOWN;
        }
    }
}
```

The start screen, the desktop launcher's `--help` and the server print it (replace each file; the changes are one label, one import and one line of output):

**game/src/main/java/worldsim/game/StartScreen.java**

```java
package worldsim.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import java.util.function.Consumer;
import worldsim.net.GameClient;
import worldsim.net.GameVersion;
import worldsim.net.Protocol;
import worldsim.sim.Speed;

/**
 * The first screen when the game is started without saying how to play: a name, then play alone,
 * host a world for friends, or join a friend's. It checks the form and hands a {@link StartRequest}
 * to its listener; everything it says about problems is in plain words.
 */
final class StartScreen {

    private static final float FIELD_WIDTH = 300f;
    private static final float PAD = 8f;

    private final Stage stage = new Stage(new ScreenViewport());
    private final Skin skin;
    private final TextField nameField;
    private final TextField seedField;
    private final TextField hostPortField;
    private final TextField hostPasswordField;
    private final TextField joinAddressField;
    private final TextField joinPasswordField;
    private final TextButton[] speedButtons = new TextButton[3];
    private final TextButton firstFreeButton;
    private final TextButton watchButton;
    private final TextButton soloButton;
    private final TextButton hostButton;
    private final TextButton joinButton;
    private final Label statusLabel;
    private final Color normalColor;
    private final Color accentColor;
    private final Color errorColor = new Color(1f, 0.55f, 0.5f, 1f);
    private boolean busy;

    /**
     * @param defaults the values the fields start with (from the command line)
     * @param listener called with a valid request when the player presses one of the three buttons
     */
    StartScreen(Style style, LaunchOptions defaults, Consumer<StartRequest> listener) {
        skin = UiSkin.create(style);
        normalColor = UiSkin.color(style.color("ui.text"), 1f);
        accentColor = UiSkin.color(style.color("ui.accent"), 1f);
        nameField = field("name", defaults.playerName());
        seedField = field("seed", String.valueOf(defaults.config().seed()));
        hostPortField = field("host-port", String.valueOf(defaults.port()));
        hostPasswordField = field("host-password", defaults.password());
        joinAddressField = field("join-address", defaults.joinHost().isEmpty() ? "" : defaults.joinHost() + ":" + defaults.port());
        joinPasswordField = field("join-password", defaults.password());

        ButtonGroup<TextButton> speeds = new ButtonGroup<>();
        Speed[] choices = {Speed.X1, Speed.X2, Speed.X5};
        for (int i = 0; i < choices.length; i++) {
            speedButtons[i] = button(HudText.speed(choices[i]), "speed-" + choices[i].daysPerSecond());
            speeds.add(speedButtons[i]);
            speedButtons[i].setChecked(choices[i] == defaults.speed());
        }
        if (speeds.getChecked() == null) {
            speedButtons[0].setChecked(true);
        }
        ButtonGroup<TextButton> nations = new ButtonGroup<>();
        firstFreeButton = button("First free nation", "nation-auto");
        watchButton = button("Just watch", "nation-spectate");
        nations.add(firstFreeButton);
        nations.add(watchButton);
        (defaults.nation() == Protocol.SPECTATOR ? watchButton : firstFreeButton).setChecked(true);

        soloButton = button("Play alone", "solo");
        soloButton.addListener(clicked(() -> submit(StartRequest.solo(nameField.getText(), seedField.getText()), listener)));
        hostButton = button("Host a world", "host");
        hostButton.addListener(clicked(() -> submit(
                StartRequest.host(nameField.getText(), seedField.getText(), hostPortField.getText(), chosenSpeed(), hostPasswordField.getText()),
                listener)));
        joinButton = button("Join", "join");
        joinButton.addListener(clicked(() -> submit(
                StartRequest.join(nameField.getText(), joinAddressField.getText(), joinPasswordField.getText(), chosenNation()), listener)));

        statusLabel = new Label("", skin);
        statusLabel.setName("status");
        statusLabel.setWrap(true);

        Table form = new Table(skin);
        form.setBackground("panel");
        form.pad(PAD * 3);
        Label versionLabel = new Label(GameVersion.describe(), skin);
        versionLabel.setName("version");
        form.add(new Label("WorldSim", skin)).colspan(2).left().row();
        form.add(versionLabel).colspan(2).left().padBottom(PAD * 2).row();
        row(form, "Your name", nameField);
        heading(form, "Play alone");
        row(form, "World seed", seedField);
        form.add(soloButton).colspan(2).left().padTop(PAD).row();
        heading(form, "Host a world for friends");
        row(form, "Port", hostPortField);
        Table speedRow = new Table();
        for (TextButton speedButton : speedButtons) {
            speedRow.add(speedButton).padRight(PAD).width(56f);
        }
        form.add(new Label("Days per second", skin)).left().padRight(PAD * 2);
        form.add(speedRow).left().row();
        row(form, "Password (optional)", hostPasswordField);
        form.add(hostButton).colspan(2).left().padTop(PAD).row();
        heading(form, "Join a friend's world");
        row(form, "Address", joinAddressField);
        row(form, "Password", joinPasswordField);
        Table nationRow = new Table();
        nationRow.add(firstFreeButton).padRight(PAD);
        nationRow.add(watchButton);
        form.add(new Label("Play as", skin)).left().padRight(PAD * 2);
        form.add(nationRow).left().row();
        form.add(joinButton).colspan(2).left().padTop(PAD).row();
        form.add(statusLabel).colspan(2).left().width(FIELD_WIDTH + 150f).padTop(PAD * 2);

        Table root = new Table();
        root.setFillParent(true);
        root.add(form);
        stage.addActor(root);
    }

    private TextField field(String name, String text) {
        TextField field = new TextField(text, skin);
        field.setName(name);
        return field;
    }

    private TextButton button(String text, String name) {
        TextButton button = new TextButton(text, skin);
        button.setName(name);
        button.setProgrammaticChangeEvents(false);
        return button;
    }

    private void row(Table form, String label, TextField field) {
        form.add(new Label(label, skin)).left().padRight(PAD * 2).padTop(PAD / 2);
        form.add(field).width(FIELD_WIDTH).left().padTop(PAD / 2).row();
    }

    private void heading(Table form, String text) {
        Label heading = new Label(text, skin);
        heading.setColor(accentColor);
        form.add(heading).colspan(2).left().padTop(PAD * 2).row();
    }

    private static ChangeListener clicked(Runnable action) {
        return new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                action.run();
            }
        };
    }

    private Speed chosenSpeed() {
        if (speedButtons[2].isChecked()) {
            return Speed.X5;
        }
        return speedButtons[1].isChecked() ? Speed.X2 : Speed.X1;
    }

    private int chosenNation() {
        return watchButton.isChecked() ? Protocol.SPECTATOR : GameClient.FIRST_FREE;
    }

    private void submit(StartRequest.Outcome outcome, Consumer<StartRequest> listener) {
        if (busy) {
            return;
        }
        if (outcome.ok()) {
            listener.accept(outcome.request());
        } else {
            showStatus(outcome.problem(), true);
        }
    }

    /** Shows a line under the form, in the warning colour if it is an error. */
    void showStatus(String text, boolean error) {
        statusLabel.setText(text);
        statusLabel.setColor(error ? errorColor : normalColor);
    }

    /** While a world is starting or a join is in progress the three buttons do nothing. */
    void setBusy(boolean busy) {
        this.busy = busy;
        soloButton.setDisabled(busy);
        hostButton.setDisabled(busy);
        joinButton.setDisabled(busy);
    }

    Stage stage() {
        return stage;
    }

    void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    void draw(float delta) {
        stage.act(delta);
        stage.draw();
    }

    void dispose() {
        stage.dispose();
        skin.dispose();
    }
}
```

**desktop/src/main/java/worldsim/desktop/Main.java**

```java
package worldsim.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import worldsim.game.LaunchOptions;
import worldsim.game.SessionException;
import worldsim.game.WorldSimApp;
import worldsim.net.GameVersion;

/** Opens the viewer window. */
public final class Main {

    private Main() {}

    public static void main(String[] args) {
        LaunchOptions options;
        try {
            options = LaunchOptions.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            System.err.println(LaunchOptions.usage());
            System.exit(2);
            return;
        }
        if (options.help()) {
            System.out.println(GameVersion.describe());
            System.out.println(LaunchOptions.usage());
            return;
        }
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("WorldSim");
        config.setWindowedMode(1280, 800);
        config.useVsync(true);
        config.setForegroundFPS(60);
        try {
            new Lwjgl3Application(new WorldSimApp(options), config);
        } catch (RuntimeException e) {
            SessionException failure = sessionFailure(e);
            if (failure == null) {
                throw e;
            }
            System.err.println("error: " + failure.getMessage());
            System.exit(1);
        }
    }

    /** The readable failure inside an exception that the window library may have wrapped, or null. */
    private static SessionException sessionFailure(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SessionException session) {
                return session;
            }
        }
        return null;
    }
}
```

**server/src/main/java/worldsim/server/ServerMain.java**

```java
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
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; the three `GameVersionTest` tests and the new `StartScreenTest` test `PASSED`; 487 tests `PASSED` in total (483 before this task), no compiler warnings.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:run --args=--help`

Expected: the first line is `WorldSim 0.3.0 (protocol 1)`, followed by `Usage: worldsim-server [options]` and the options.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run --args=--help`

Expected: the first line is `WorldSim 0.3.0 (protocol 1)`, followed by `Usage: worldsim [options]`.

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add gradle.properties net game desktop server
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the game version: set in gradle.properties, shown on the start screen"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 3: The server download

**Files:**
- Modify: `build.gradle` (applies the new script)
- Create: `gradle/packaging.gradle`, `packaging/server/start-server.sh`, `packaging/server/start-server.bat`, `packaging/server/README.txt`

**Interfaces:**
- Consumes: `:server:installDist` (its `server/build/install/server/lib/*.jar`), `gameVersion` (Task 2) and the `GameVersion` banner as the server's first line.
- Produces: root Gradle tasks `printGameVersion` (prints `gameVersion`), `serverRuntime` (a `jlink` runtime of the modules `jdeps` finds for the server jars, in `build/package/work/server-runtime`), `assembleServer` (the folder `build/package/work/server/worldsim-server-<version>-<os>-<arch>` with `lib/`, `runtime/`, the two start scripts and the README), `packageServer` (the zip `build/package/worldsim-server-<version>-<os>-<arch>.zip`, where `<os>` is `macos`, `windows` or `linux` and `<arch>` is `arm64` or `x64`) and `smokeTestServerPackage` (unzips it, starts the server on port 0 and speed 5, waits up to 90 seconds for `listening on port <n>`, checks the first line is the version banner, opens a TCP connection to that port, then stops the server and everything it started). Script-level helpers (`run`, `unzip`, `buildRuntime`, `jdkTool`, `hostOs`-based names) that Task 4 reuses.

This task has no unit test: its test is the smoke task, which runs the real result. Its red state is the task not existing.

- [ ] **Step 1: Add the files that go into the download**

`start-server.sh` and `start-server.bat` start the server with the runtime next to them. `README.txt` is the server's own short manual.

**packaging/server/start-server.sh**

```bash
#!/bin/sh
# Starts the WorldSim server with the Java runtime that came in this folder. Options: see --help.
DIR="$(cd "$(dirname "$0")" && pwd)"
exec "$DIR/runtime/bin/java" -cp "$DIR/lib/*" worldsim.server.ServerMain "$@"
```

**packaging/server/start-server.bat**

```bat
@echo off
rem Starts the WorldSim server with the Java runtime that came in this folder. Options: see --help.
"%~dp0runtime\bin\java.exe" -cp "%~dp0lib\*" worldsim.server.ServerMain %*
```

**packaging/server/README.txt**

```text
WorldSim server
===============

A world for friends to join. Nothing else needs to be installed: Java is included in the "runtime"
folder.

Start it
  macOS or Linux:  ./start-server.sh --seed 1 --speed 5
  Windows:         start-server.bat --seed 1 --speed 5

  --seed <n>        world seed (default 1)
  --port <n>        TCP port to listen on (default 47200)
  --speed <1|2|5>   days per second, fixed for the whole game (default 1)
  --password <text> players must give this password (default: none)
  --help            show this help

The server prints "listening on port 47200" when it is ready, logs every join and leave, and stops
with Ctrl-C. A world lives only while the server runs.

Let friends in
  Players type your address in the game's "Join a friend's world" box (address:port, for example
  192.168.1.20:47200). On the same network use the computer's local address. Over the internet,
  forward TCP port 47200 on your router to this computer and allow it in the firewall. The
  connection is not encrypted; use a password to keep strangers out.

If macOS says the files cannot be opened because the developer cannot be verified (they were
downloaded from the internet), run this once in the folder, then start the server again:
  xattr -dr com.apple.quarantine .
```

Make the shell script executable (git records the mode, and the zip keeps it):

```bash
chmod +x /Users/mullaguri.thanuj/projects/worldsim/packaging/server/start-server.sh
```

- [ ] **Step 2: Run the task to verify it does not exist yet**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim packageServer`

Expected: FAIL with `Task 'packageServer' not found in root project 'worldsim' and its subprojects.`

- [ ] **Step 3: Implement**

The script is a Gradle script plugin: ordinary Groovy, JDK tools and the `Zip` and `Sync` task types, with no plugin to download. Two details come from trying it: `jlink` writes some files read-only, so they are made writable (otherwise a second build that changes anything fails with `Could not copy file`); and a stale or half-built output is never reused, because the folders are replaced.

**gradle/packaging.gradle**

```groovy
// Self-contained downloads: the server (and, in the next task, the game) together with a trimmed
// Java runtime, so that nobody needs Java installed.
//
// jlink and jpackage cannot cross-compile, so run these on the operating system you are packaging
// for (the release workflow does that on macOS, Windows and Linux):
//
//   gradlew packageServer           -> build/package/worldsim-server-<version>-<os>-<arch>.zip
//   gradlew smokeTestServerPackage  -> unzips that file, starts its server and connects to it
//
// Gradle must run on a full JDK 21 or newer (jdeps and jlink come from it). No Gradle plugins are used.

apply plugin: 'base'

def hostOs = System.getProperty('os.name').toLowerCase()
def operatingSystem = hostOs.contains('mac') ? 'macos' : hostOs.contains('win') ? 'windows' : 'linux'
def hostCpu = System.getProperty('os.arch').toLowerCase()
def cpu = hostCpu in ['aarch64', 'arm64'] ? 'arm64' : hostCpu in ['amd64', 'x86_64', 'x64'] ? 'x64' : hostCpu
def platform = "${operatingSystem}-${cpu}"
def isWindows = operatingSystem == 'windows'

def packageRoot = layout.buildDirectory.dir('package')
def workRoot = layout.buildDirectory.dir('package/work')

// A tool of the JDK that runs Gradle.
def jdkTool = { String name ->
    def tool = new File(System.getProperty('java.home'), "bin/${name}${isWindows ? '.exe' : ''}")
    if (!tool.exists()) {
        throw new GradleException("${name} not found in ${System.getProperty('java.home')}: run Gradle with a full JDK 21 (not a JRE)")
    }
    return tool.absolutePath
}

// Runs a command, returns what it printed (errors included) and fails with that text if it fails.
def run = { List<String> command ->
    def process = new ProcessBuilder(command).redirectErrorStream(true).start()
    def output = process.inputStream.text
    def code = process.waitFor()
    if (code != 0) {
        throw new GradleException("${command[0]} failed with exit code ${code}:\n${output}")
    }
    return output
}

def unzip = { File zip, File destination ->
    destination.deleteDir()
    destination.mkdirs()
    if (operatingSystem == 'macos') {
        run(['ditto', '-x', '-k', zip.absolutePath, destination.absolutePath])
    } else if (isWindows) {
        run(['tar', '-xf', zip.absolutePath, '-C', destination.absolutePath])
    } else {
        run(['unzip', '-q', zip.absolutePath, '-d', destination.absolutePath])
    }
}

// A trimmed Java runtime holding just the modules that the jars in libDir need (found with jdeps).
// Returns the module list.
def buildRuntime = { File libDir, File output ->
    def jars = libDir.listFiles({ File f -> f.name.endsWith('.jar') } as FileFilter).sort { it.name }*.absolutePath
    if (jars.isEmpty()) {
        throw new GradleException("no jars in ${libDir}")
    }
    def printed = run([jdkTool('jdeps'), '--multi-release', '21', '--ignore-missing-deps', '--print-module-deps'] + jars)
    def modules = printed.readLines().findAll { !it.isBlank() }.last().trim()
    output.deleteDir()
    run([jdkTool('jlink'), '--add-modules', modules, '--strip-debug', '--no-man-pages', '--no-header-files',
         '--compress=zip-6', '--output', output.absolutePath])
    // jlink copies some files read-only; a later copy over them (after any change) would fail.
    output.eachFileRecurse { it.setWritable(true, true) }
    return modules
}

tasks.register('printGameVersion') {
    group = 'help'
    description = 'Prints gameVersion from gradle.properties (the release workflow compares it with the tag).'
    doLast {
        println gameVersion
    }
}

// ---- The server -------------------------------------------------------------------------------

def serverBaseName = "worldsim-server-${gameVersion}-${platform}"
def serverLib = project(':server').layout.buildDirectory.dir('install/server/lib')

def serverRuntime = tasks.register('serverRuntime') {
    group = 'distribution'
    description = 'Builds the trimmed Java runtime for the server.'
    dependsOn ':server:installDist'
    inputs.dir(serverLib)
    def output = workRoot.map { it.dir('server-runtime') }
    outputs.dir(output)
    doLast {
        def modules = buildRuntime(serverLib.get().asFile, output.get().asFile)
        logger.lifecycle("server runtime modules: ${modules}")
    }
}

def assembleServer = tasks.register('assembleServer', Sync) {
    group = 'distribution'
    description = 'Lays out the server folder: jars, runtime and start scripts.'
    dependsOn ':server:installDist', serverRuntime
    into workRoot.map { it.dir("server/${serverBaseName}") }
    from(serverLib) { into 'lib' }
    from(serverRuntime) { into 'runtime' }
    from('packaging/server') {
        include 'start-server.*'
        filePermissions { unix('rwxr-xr-x') }
    }
    from('packaging/server') { exclude 'start-server.*' }
}

tasks.register('packageServer', Zip) {
    group = 'distribution'
    description = 'The server with its own Java runtime, zipped: build/package/worldsim-server-<version>-<os>-<arch>.zip.'
    dependsOn assembleServer
    archiveFileName = "${serverBaseName}.zip"
    destinationDirectory = packageRoot
    from(workRoot.map { it.dir('server') })
}

tasks.register('smokeTestServerPackage') {
    group = 'verification'
    description = 'Unzips the packaged server, starts it on a free port, and connects to it.'
    dependsOn 'packageServer'
    doLast {
        def folder = workRoot.get().dir('smoke-server').asFile
        unzip(packageRoot.get().file("${serverBaseName}.zip").asFile, folder)
        def script = new File(folder, "${serverBaseName}/start-server.${isWindows ? 'bat' : 'sh'}").absolutePath
        def command = (isWindows ? ['cmd', '/c', script] : [script]) + ['--port', '0', '--speed', '5']
        def process = new ProcessBuilder(command).redirectErrorStream(true).start()
        def lines = java.util.Collections.synchronizedList([])
        Thread.start { process.inputStream.eachLine { lines << it } }
        try {
            def port = null
            def deadline = System.nanoTime() + 90_000_000_000L
            while (port == null && process.isAlive() && System.nanoTime() < deadline) {
                for (String line : new ArrayList<String>(lines)) {
                    def found = (line =~ /listening on port (\d+)/)
                    if (found) {
                        port = found[0][1] as int
                    }
                }
                if (port == null) {
                    sleep(200)
                }
            }
            def seen = new ArrayList<String>(lines).join('\n')
            if (port == null) {
                throw new GradleException("the packaged server did not report a port:\n${seen}")
            }
            def banner = lines[0]
            if (!(banner ==~ /WorldSim ${java.util.regex.Pattern.quote(gameVersion)} \(protocol \d+\)/)) {
                throw new GradleException("the packaged server's first line is '${banner}', expected the version ${gameVersion}")
            }
            new Socket('127.0.0.1', port).withCloseable { }
            logger.lifecycle("packaged server OK: ${banner}; accepted a connection on port ${port}")
        } finally {
            process.descendants().forEach { it.destroy() }
            process.destroy()
            if (!process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly()
            }
        }
    }
}
```

Apply it from the root build file (replace `build.gradle`; the only change is the last two lines):

**build.gradle**

```groovy
subprojects {
    apply plugin: 'java'

    repositories {
        mavenCentral()
    }

    dependencies {
        testImplementation platform('org.junit:junit-bom:5.10.3')
        testImplementation 'org.junit.jupiter:junit-jupiter'
        testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
        testImplementation 'org.assertj:assertj-core:3.26.3'
    }

    tasks.withType(JavaCompile).configureEach {
        options.release = 21
        options.encoding = 'UTF-8'
        options.compilerArgs << '-Xlint:all'
    }

    tasks.withType(Test).configureEach {
        useJUnitPlatform()
        testLogging {
            events 'passed', 'skipped', 'failed'
            exceptionFormat = 'full'
        }
    }
}

// Self-contained downloads (server and game) with their own Java runtime.
apply from: "$rootDir/gradle/packaging.gradle"
```

- [ ] **Step 4: Run the smoke test**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim smokeTestServerPackage`

Expected: `BUILD SUCCESSFUL`, with these lines among the output (the port differs):

```
server runtime modules: java.base
packaged server OK: WorldSim 0.3.0 (protocol 1); accepted a connection on port 53580
```

Run: `zipinfo /Users/mullaguri.thanuj/projects/worldsim/build/package/worldsim-server-0.3.0-macos-arm64.zip | grep -E "start-server.sh|runtime/bin/java$"`

Expected: both lines start with `-rwxr-xr-x` (the scripts and the runtime keep their executable permission inside the zip). On another system the file name has that system and processor instead of `macos-arm64`.

- [ ] **Step 5: Check that the check can fail**

Break the start script, run the smoke test, then put the script back:

```bash
sed -i.bak 's#/lib/\*#/libx/*#' /Users/mullaguri.thanuj/projects/worldsim/packaging/server/start-server.sh
```

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim smokeTestServerPackage`

Expected: FAIL with `the packaged server did not report a port:` followed by the Java error about the missing class `worldsim.server.ServerMain`.

```bash
mv /Users/mullaguri.thanuj/projects/worldsim/packaging/server/start-server.sh.bak /Users/mullaguri.thanuj/projects/worldsim/packaging/server/start-server.sh
```

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim smokeTestServerPackage`

Expected: `BUILD SUCCESSFUL` and the `packaged server OK` line again. Run `grep -c libx /Users/mullaguri.thanuj/projects/worldsim/packaging/server/start-server.sh`: it prints `0` (the script is back as it was).

- [ ] **Step 6: Run the whole build**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 487 tests `PASSED` (unchanged), no compiler warnings.

- [ ] **Step 7: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add build.gradle gradle packaging
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Build the server download with its own Java runtime and check it by running it"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 4: The game download

**Files:**
- Modify: `gradle/packaging.gradle` (adds the game), `desktop/src/main/java/worldsim/desktop/Main.java` (adds `--self-check`)

**Interfaces:**
- Consumes: the helpers and tasks of Task 3 in `gradle/packaging.gradle`; `:desktop:installDist` (`desktop/build/install/desktop/lib/*.jar`, which include the libGDX and LWJGL jars with their natives for every system); `GameVersion` (Task 2).
- Produces: `Main --self-check` (as the only argument): loads the libGDX natives (`GdxNativesLoader.load()`), calls `GLFW.glfwGetVersionString()` (which loads the LWJGL natives and its memory access), prints `WorldSim 0.3.0 (protocol 1): natives load, GLFW <version>` and exits 0; on a missing module or native library it prints `self-check failed: <error>` and a stack trace and exits 1. Root Gradle tasks `gameRuntime` (a `jlink` runtime for the desktop jars), `assembleGame` (`jpackage --type app-image`, name `WorldSim`, bundle version `bundleVersion`, main jar `desktop.jar`, main class `worldsim.desktop.Main`, `-XstartOnFirstThread` on macOS only; result `build/package/work/game/WorldSim.app` or `.../game/WorldSim/`), `packageGame` (`build/package/worldsim-<version>-<os>-<arch>.zip`; macOS: `ditto`, Windows: Ant zip; Linux: stops with `the game app is built for macOS and Windows; on Linux package the server (packageServer)`) and `smokeTestGamePackage` (unzips and checks the layout, `--help` and `--self-check` with the bundled runtime, the `-XstartOnFirstThread` setting, and on macOS the launcher and `codesign --verify --deep --strict`).

The `--self-check` option exists because `--help` returns before any window code loads, so it cannot notice a runtime that lacks a module. It needs no screen, so the workflow can run it.

- [ ] **Step 1: Run the task to verify it does not exist yet**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim smokeTestGamePackage`

Expected: FAIL with `Task 'smokeTestGamePackage' not found in root project 'worldsim' and its subprojects.`

- [ ] **Step 2: Implement**

Replace `Main.java` (the changes: the class comment, `--self-check` handled first, and `selfCheck()`):

**desktop/src/main/java/worldsim/desktop/Main.java**

```java
package worldsim.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.utils.GdxNativesLoader;
import org.lwjgl.glfw.GLFW;
import worldsim.game.LaunchOptions;
import worldsim.game.SessionException;
import worldsim.game.WorldSimApp;
import worldsim.net.GameVersion;

/**
 * Opens the viewer window. {@code --self-check} (on its own) opens nothing: it only loads what a window
 * needs, so that a packaged app can be checked on a machine without a screen.
 */
public final class Main {

    private Main() {}

    public static void main(String[] args) {
        if (args.length == 1 && args[0].equals("--self-check")) {
            System.exit(selfCheck());
            return;
        }
        LaunchOptions options;
        try {
            options = LaunchOptions.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            System.err.println(LaunchOptions.usage());
            System.exit(2);
            return;
        }
        if (options.help()) {
            System.out.println(GameVersion.describe());
            System.out.println(LaunchOptions.usage());
            return;
        }
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("WorldSim");
        config.setWindowedMode(1280, 800);
        config.useVsync(true);
        config.setForegroundFPS(60);
        try {
            new Lwjgl3Application(new WorldSimApp(options), config);
        } catch (RuntimeException e) {
            SessionException failure = sessionFailure(e);
            if (failure == null) {
                throw e;
            }
            System.err.println("error: " + failure.getMessage());
            System.exit(1);
        }
    }

    /**
     * Loads the libGDX and LWJGL native libraries and asks GLFW for its version, without opening a window.
     * A Java runtime that lacks a module the window needs, or a package that lacks the natives for this
     * system, fails here. Returns the exit code: 0 if everything loaded.
     */
    static int selfCheck() {
        try {
            GdxNativesLoader.load();
            String glfw = GLFW.glfwGetVersionString();
            System.out.println(GameVersion.describe() + ": natives load, GLFW " + glfw);
            return 0;
        } catch (Exception | LinkageError problem) {
            System.err.println("self-check failed: " + problem);
            problem.printStackTrace();
            return 1;
        }
    }

    /** The readable failure inside an exception that the window library may have wrapped, or null. */
    private static SessionException sessionFailure(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SessionException session) {
                return session;
            }
        }
        return null;
    }
}
```

Replace `gradle/packaging.gradle` (the changes: the header comment, and the whole game section at the end):

**gradle/packaging.gradle**

```groovy
// Self-contained downloads: the game and the server, each together with a trimmed Java runtime, so
// that nobody needs Java installed.
//
// jlink and jpackage cannot cross-compile, so run these on the operating system you are packaging
// for (the release workflow does that on macOS, Windows and Linux):
//
//   gradlew packageServer           -> build/package/worldsim-server-<version>-<os>-<arch>.zip
//   gradlew smokeTestServerPackage  -> unzips that file, starts its server and connects to it
//   gradlew packageGame             -> build/package/worldsim-<version>-<os>-<arch>.zip  (macOS, Windows)
//   gradlew smokeTestGamePackage    -> unzips that file and checks the app, its runtime and its natives
//
// Gradle must run on a full JDK 21 or newer (jdeps and jlink come from it). No Gradle plugins are used.

apply plugin: 'base'

def hostOs = System.getProperty('os.name').toLowerCase()
def operatingSystem = hostOs.contains('mac') ? 'macos' : hostOs.contains('win') ? 'windows' : 'linux'
def hostCpu = System.getProperty('os.arch').toLowerCase()
def cpu = hostCpu in ['aarch64', 'arm64'] ? 'arm64' : hostCpu in ['amd64', 'x86_64', 'x64'] ? 'x64' : hostCpu
def platform = "${operatingSystem}-${cpu}"
def isWindows = operatingSystem == 'windows'

def packageRoot = layout.buildDirectory.dir('package')
def workRoot = layout.buildDirectory.dir('package/work')

// A tool of the JDK that runs Gradle.
def jdkTool = { String name ->
    def tool = new File(System.getProperty('java.home'), "bin/${name}${isWindows ? '.exe' : ''}")
    if (!tool.exists()) {
        throw new GradleException("${name} not found in ${System.getProperty('java.home')}: run Gradle with a full JDK 21 (not a JRE)")
    }
    return tool.absolutePath
}

// Runs a command, returns what it printed (errors included) and fails with that text if it fails.
def run = { List<String> command ->
    def process = new ProcessBuilder(command).redirectErrorStream(true).start()
    def output = process.inputStream.text
    def code = process.waitFor()
    if (code != 0) {
        throw new GradleException("${command[0]} failed with exit code ${code}:\n${output}")
    }
    return output
}

def unzip = { File zip, File destination ->
    destination.deleteDir()
    destination.mkdirs()
    if (operatingSystem == 'macos') {
        run(['ditto', '-x', '-k', zip.absolutePath, destination.absolutePath])
    } else if (isWindows) {
        run(['tar', '-xf', zip.absolutePath, '-C', destination.absolutePath])
    } else {
        run(['unzip', '-q', zip.absolutePath, '-d', destination.absolutePath])
    }
}

// A trimmed Java runtime holding just the modules that the jars in libDir need (found with jdeps).
// Returns the module list.
def buildRuntime = { File libDir, File output ->
    def jars = libDir.listFiles({ File f -> f.name.endsWith('.jar') } as FileFilter).sort { it.name }*.absolutePath
    if (jars.isEmpty()) {
        throw new GradleException("no jars in ${libDir}")
    }
    def printed = run([jdkTool('jdeps'), '--multi-release', '21', '--ignore-missing-deps', '--print-module-deps'] + jars)
    def modules = printed.readLines().findAll { !it.isBlank() }.last().trim()
    output.deleteDir()
    run([jdkTool('jlink'), '--add-modules', modules, '--strip-debug', '--no-man-pages', '--no-header-files',
         '--compress=zip-6', '--output', output.absolutePath])
    // jlink copies some files read-only; a later copy over them (after any change) would fail.
    output.eachFileRecurse { it.setWritable(true, true) }
    return modules
}

tasks.register('printGameVersion') {
    group = 'help'
    description = 'Prints gameVersion from gradle.properties (the release workflow compares it with the tag).'
    doLast {
        println gameVersion
    }
}

// ---- The server -------------------------------------------------------------------------------

def serverBaseName = "worldsim-server-${gameVersion}-${platform}"
def serverLib = project(':server').layout.buildDirectory.dir('install/server/lib')

def serverRuntime = tasks.register('serverRuntime') {
    group = 'distribution'
    description = 'Builds the trimmed Java runtime for the server.'
    dependsOn ':server:installDist'
    inputs.dir(serverLib)
    def output = workRoot.map { it.dir('server-runtime') }
    outputs.dir(output)
    doLast {
        def modules = buildRuntime(serverLib.get().asFile, output.get().asFile)
        logger.lifecycle("server runtime modules: ${modules}")
    }
}

def assembleServer = tasks.register('assembleServer', Sync) {
    group = 'distribution'
    description = 'Lays out the server folder: jars, runtime and start scripts.'
    dependsOn ':server:installDist', serverRuntime
    into workRoot.map { it.dir("server/${serverBaseName}") }
    from(serverLib) { into 'lib' }
    from(serverRuntime) { into 'runtime' }
    from('packaging/server') {
        include 'start-server.*'
        filePermissions { unix('rwxr-xr-x') }
    }
    from('packaging/server') { exclude 'start-server.*' }
}

tasks.register('packageServer', Zip) {
    group = 'distribution'
    description = 'The server with its own Java runtime, zipped: build/package/worldsim-server-<version>-<os>-<arch>.zip.'
    dependsOn assembleServer
    archiveFileName = "${serverBaseName}.zip"
    destinationDirectory = packageRoot
    from(workRoot.map { it.dir('server') })
}

tasks.register('smokeTestServerPackage') {
    group = 'verification'
    description = 'Unzips the packaged server, starts it on a free port, and connects to it.'
    dependsOn 'packageServer'
    doLast {
        def folder = workRoot.get().dir('smoke-server').asFile
        unzip(packageRoot.get().file("${serverBaseName}.zip").asFile, folder)
        def script = new File(folder, "${serverBaseName}/start-server.${isWindows ? 'bat' : 'sh'}").absolutePath
        def command = (isWindows ? ['cmd', '/c', script] : [script]) + ['--port', '0', '--speed', '5']
        def process = new ProcessBuilder(command).redirectErrorStream(true).start()
        def lines = java.util.Collections.synchronizedList([])
        Thread.start { process.inputStream.eachLine { lines << it } }
        try {
            def port = null
            def deadline = System.nanoTime() + 90_000_000_000L
            while (port == null && process.isAlive() && System.nanoTime() < deadline) {
                for (String line : new ArrayList<String>(lines)) {
                    def found = (line =~ /listening on port (\d+)/)
                    if (found) {
                        port = found[0][1] as int
                    }
                }
                if (port == null) {
                    sleep(200)
                }
            }
            def seen = new ArrayList<String>(lines).join('\n')
            if (port == null) {
                throw new GradleException("the packaged server did not report a port:\n${seen}")
            }
            def banner = lines[0]
            if (!(banner ==~ /WorldSim ${java.util.regex.Pattern.quote(gameVersion)} \(protocol \d+\)/)) {
                throw new GradleException("the packaged server's first line is '${banner}', expected the version ${gameVersion}")
            }
            new Socket('127.0.0.1', port).withCloseable { }
            logger.lifecycle("packaged server OK: ${banner}; accepted a connection on port ${port}")
        } finally {
            process.descendants().forEach { it.destroy() }
            process.destroy()
            if (!process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly()
            }
        }
    }
}

// ---- The game ---------------------------------------------------------------------------------

def gameBaseName = "worldsim-${gameVersion}-${platform}"
def gameLib = project(':desktop').layout.buildDirectory.dir('install/desktop/lib')
// jpackage needs an app version whose first number is above zero (macOS refuses 0.3.0), so the
// bundle of version 0.3.0 says 1.3.0. Only the bundle's own metadata differs; the game still says 0.3.0.
def bundleVersion = gameVersion.startsWith('0.') ? '1.' + gameVersion.substring(2) : gameVersion

def requireGamePlatform = {
    if (operatingSystem == 'linux') {
        throw new GradleException('the game app is built for macOS and Windows; on Linux package the server (packageServer)')
    }
}

def gameRuntime = tasks.register('gameRuntime') {
    group = 'distribution'
    description = 'Builds the trimmed Java runtime for the game.'
    dependsOn ':desktop:installDist'
    inputs.dir(gameLib)
    def output = workRoot.map { it.dir('game-runtime') }
    outputs.dir(output)
    doLast {
        requireGamePlatform()
        def modules = buildRuntime(gameLib.get().asFile, output.get().asFile)
        logger.lifecycle("game runtime modules: ${modules}")
    }
}

def assembleGame = tasks.register('assembleGame') {
    group = 'distribution'
    description = 'Wraps the game jars and the runtime into a native app (jpackage app image).'
    dependsOn ':desktop:installDist', gameRuntime
    inputs.dir(gameLib)
    inputs.files(gameRuntime)
    inputs.property('bundleVersion', bundleVersion)
    def output = workRoot.map { it.dir('game') }
    outputs.dir(output)
    doLast {
        requireGamePlatform()
        def destination = output.get().asFile
        destination.deleteDir()
        destination.mkdirs()
        def command = [jdkTool('jpackage'), '--type', 'app-image', '--name', 'WorldSim',
                       '--app-version', bundleVersion, '--description', 'WorldSim', '--vendor', 'WorldSim',
                       '--input', gameLib.get().asFile.absolutePath, '--main-jar', 'desktop.jar',
                       '--main-class', 'worldsim.desktop.Main',
                       '--runtime-image', gameRuntime.get().outputs.files.singleFile.absolutePath,
                       '--dest', destination.absolutePath]
        if (operatingSystem == 'macos') {
            // LWJGL on macOS must run its window on the first thread (the same flag the run task passes).
            command += ['--java-options', '-XstartOnFirstThread', '--mac-package-identifier', 'io.github.mthanuj.worldsim']
        }
        run(command)
    }
}

tasks.register('packageGame') {
    group = 'distribution'
    description = 'The game as a native app with its own Java runtime, zipped: build/package/worldsim-<version>-<os>-<arch>.zip.'
    dependsOn assembleGame
    def zip = packageRoot.map { it.file("${gameBaseName}.zip") }
    inputs.files(assembleGame)
    outputs.file(zip)
    doLast {
        requireGamePlatform()
        def image = workRoot.get().dir('game').asFile
        def target = zip.get().asFile
        target.delete()
        target.parentFile.mkdirs()
        if (operatingSystem == 'macos') {
            // ditto keeps the app bundle's signature, permissions and links intact (zip does not).
            run(['ditto', '-c', '-k', '--keepParent', new File(image, 'WorldSim.app').absolutePath, target.absolutePath])
        } else {
            ant.zip(destfile: target.absolutePath, basedir: image.absolutePath)
        }
        logger.lifecycle("packaged ${target}")
    }
}

tasks.register('smokeTestGamePackage') {
    group = 'verification'
    description = 'Unzips the packaged game and checks the app, its runtime, its version and (macOS) its signature.'
    dependsOn 'packageGame'
    doLast {
        def folder = workRoot.get().dir('smoke-game').asFile
        unzip(packageRoot.get().file("${gameBaseName}.zip").asFile, folder)
        def macos = operatingSystem == 'macos'
        def appRoot = macos ? new File(folder, 'WorldSim.app/Contents') : new File(folder, 'WorldSim')
        def jars = new File(appRoot, 'app')
        def java = macos ? new File(appRoot, 'runtime/Contents/Home/bin/java') : new File(appRoot, 'runtime/bin/java.exe')
        def launcher = macos ? new File(appRoot, 'MacOS/WorldSim') : new File(appRoot, 'WorldSim.exe')
        [jars, java, launcher, new File(jars, 'WorldSim.cfg')].each {
            if (!it.exists()) {
                throw new GradleException("the packaged game is missing ${it}")
            }
        }
        def banner = ~/WorldSim ${java.util.regex.Pattern.quote(gameVersion)} \(protocol \d+\)/
        def checkHelp = { String what, List<String> command ->
            def lines = run(command).readLines()
            if (!(lines[0] ==~ banner) || !lines.any { it.startsWith('Usage: worldsim') }) {
                throw new GradleException("${what} printed '${lines[0]}' instead of the ${gameVersion} banner and usage")
            }
        }
        def classpath = jars.absolutePath + File.separator + '*'
        checkHelp('the bundled runtime', [java.absolutePath, '-cp', classpath, 'worldsim.desktop.Main', '--help'])
        // --self-check loads the native libraries a window needs: it fails if jlink left out a module of
        // the Java runtime that they use, or if the package lacks the natives for this system.
        def selfCheck = run([java.absolutePath, '-cp', classpath, 'worldsim.desktop.Main', '--self-check']).trim()
        if (!(selfCheck ==~ /(?s)WorldSim .*: natives load, GLFW .*/)) {
            throw new GradleException("the bundled runtime's self-check printed: ${selfCheck}")
        }
        def startOnFirstThread = new File(jars, 'WorldSim.cfg').text.contains('-XstartOnFirstThread')
        if (startOnFirstThread != macos) {
            throw new GradleException("-XstartOnFirstThread must be set on macOS only (macOS: ${macos}, in WorldSim.cfg: ${startOnFirstThread})")
        }
        if (macos) {
            checkHelp('the app launcher', [launcher.absolutePath, '--help'])
            run([launcher.absolutePath, '--self-check'])
            run(['codesign', '--verify', '--deep', '--strict', new File(folder, 'WorldSim.app').absolutePath])
        }
        logger.lifecycle("packaged game OK: ${gameVersion} on ${platform}")
    }
}
```

- [ ] **Step 3: Try the self-check**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run --args=--self-check`

Expected: `BUILD SUCCESSFUL` and the line `WorldSim 0.3.0 (protocol 1): natives load, GLFW 3.4.0 Cocoa NSGL Null EGL OSMesa monotonic dynamic` (the text after `GLFW` depends on the system; on Windows it ends differently).

- [ ] **Step 4: Run the smoke tests**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim smokeTestGamePackage smokeTestServerPackage`

Expected: `BUILD SUCCESSFUL`, with these lines among the output:

```
game runtime modules: java.base,java.desktop,jdk.unsupported
packaged /Users/mullaguri.thanuj/projects/worldsim/build/package/worldsim-0.3.0-macos-arm64.zip
packaged game OK: 0.3.0 on macos-arm64
packaged server OK: WorldSim 0.3.0 (protocol 1); accepted a connection on port 53761
```

Run: `ls -l /Users/mullaguri.thanuj/projects/worldsim/build/package/*.zip`

Expected: two files, about 44 MB (game) and 17 MB (server).

- [ ] **Step 5: Check that the self-check can fail**

Build the game runtime without the module `jdk.unsupported` (LWJGL needs `sun.misc.Unsafe`), starting from a clean package folder:

```bash
sed -i.bak "s/'--add-modules', modules,/'--add-modules', modules.replace(',jdk.unsupported', ''),/" /Users/mullaguri.thanuj/projects/worldsim/gradle/packaging.gradle
rm -rf /Users/mullaguri.thanuj/projects/worldsim/build/package/work/game-runtime /Users/mullaguri.thanuj/projects/worldsim/build/package/work/game /Users/mullaguri.thanuj/projects/worldsim/build/package/worldsim-0.3.0-macos-arm64.zip
```

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim smokeTestGamePackage`

Expected: FAIL; the output contains `self-check failed: java.lang.NoClassDefFoundError: sun/misc/Unsafe`.

```bash
mv /Users/mullaguri.thanuj/projects/worldsim/gradle/packaging.gradle.bak /Users/mullaguri.thanuj/projects/worldsim/gradle/packaging.gradle
rm -rf /Users/mullaguri.thanuj/projects/worldsim/build/package/work/game-runtime /Users/mullaguri.thanuj/projects/worldsim/build/package/work/game /Users/mullaguri.thanuj/projects/worldsim/build/package/worldsim-0.3.0-macos-arm64.zip
```

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim smokeTestGamePackage`

Expected: `BUILD SUCCESSFUL` and `packaged game OK: 0.3.0 on macos-arm64` again. Run `grep -c "replace(',jdk.unsupported'" /Users/mullaguri.thanuj/projects/worldsim/gradle/packaging.gradle`: it prints `0`.

- [ ] **Step 6: Check that the packaged app survives a start outside the project**

This is the Task 1 bug, checked on the real app: start it from the root directory (where there is no `build/dev`), let it run 12 seconds (longer than the two-second save interval), and stop it.

```bash
rm -f /tmp/worldsim-app.log /tmp/worldsim-app.pid
(cd / && /Users/mullaguri.thanuj/projects/worldsim/build/package/work/smoke-game/WorldSim.app/Contents/MacOS/WorldSim --solo --seed 1 > /tmp/worldsim-app.log 2>&1 & echo $! > /tmp/worldsim-app.pid)
sleep 12
kill -0 "$(cat /tmp/worldsim-app.pid)" && echo "still running after 12 s" && kill "$(cat /tmp/worldsim-app.pid)"
cat /tmp/worldsim-app.log
```

Expected: `still running after 12 s` and an empty log (no exception). (This starts a window for 12 seconds; it is the executor's own process, stopped by its id.)

- [ ] **Step 7: Run the whole build and commit**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 487 tests `PASSED` (unchanged), no compiler warnings.

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add gradle desktop
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Build the game download with jpackage and check it by running it"
```

- [ ] **Step 8: Checkpoint 1 (the user opens the macOS app, one step at a time)**

Hand over these commands in full, one step per message, each followed by a plain-text question to answer Done or Not done.

Step A: unzip the download as it is, and open it like a double-click:

```bash
rm -rf /tmp/worldsim-try && mkdir /tmp/worldsim-try
ditto -x -k /Users/mullaguri.thanuj/projects/worldsim/build/package/worldsim-0.3.0-macos-arm64.zip /tmp/worldsim-try
open /tmp/worldsim-try/WorldSim.app
```

Expected: the start screen opens with `WorldSim 0.3.0 (protocol 1)` under the title; "Play alone" opens the world and it runs (Space, then the date advances); closing the window ends the app.

Step B: the same, marked as downloaded from the internet, which is what a friend's browser does:

```bash
rm -rf /tmp/worldsim-try2 && mkdir /tmp/worldsim-try2
ditto -x -k /Users/mullaguri.thanuj/projects/worldsim/build/package/worldsim-0.3.0-macos-arm64.zip /tmp/worldsim-try2
xattr -w com.apple.quarantine "0081;$(printf %x $(date +%s));Safari;" /tmp/worldsim-try2/WorldSim.app
open /tmp/worldsim-try2/WorldSim.app
```

Expected: macOS refuses to open it once (an "Apple could not verify" or "cannot be opened" message). Then System Settings, Privacy & Security, "Open Anyway" next to WorldSim, and the app starts as in Step A, exactly as `README.md` (Task 6) and the release notes (Task 5) say. If macOS does not block it at all, say so; that is fine.

Step C: tidy up:

```bash
rm -rf /tmp/worldsim-try /tmp/worldsim-try2
```

If Not done, ask what is wrong and debug before Task 5. On Done: `git -C /Users/mullaguri.thanuj/projects/worldsim push origin main`.

---

### Task 5: The release workflow

**Files:**
- Modify: `gradle/packaging.gradle` (a Windows-safe `unzip`)
- Create: `.github/workflows/release.yml`, `.gitattributes`, `packaging/release-notes.md`, `packaging/check-workflow.rb`

**Interfaces:**
- Consumes: `printGameVersion`, `smokeTestGamePackage`, `smokeTestServerPackage` (Tasks 3 and 4); the build outputs `build/package/*.zip`.
- Produces: the workflow `Release` with the jobs `test` (on Linux: the tag equals `v<gameVersion>` when a tag started the run; `./gradlew cleanTest build`), `package` (needs `test`; a matrix of `macos-latest`: game and server, `windows-latest`: game and server, `ubuntu-latest`: server only; runs the smoke tasks, which build the zips first; uploads `build/package/*.zip` as the artifact `downloads-<os>`) and `release` (only for a tag `v*`; needs `package`; permission `contents: write`; `gh release create <tag> downloads/*.zip --verify-tag --title "WorldSim <version>" --notes-file packaging/release-notes.md`). Triggers: a pushed tag `v*`, and `workflow_dispatch` (a manual run builds and checks everything and publishes nothing). `.gitattributes` fixes the line endings of `*.sh` and `gradlew` at LF. `packaging/check-workflow.rb` is a structure check (`ruby packaging/check-workflow.rb`) of that file. The Windows branch of `unzip` in `gradle/packaging.gradle` uses Ant's `unzip`, because the `tar` that a bash step finds first on a Windows build machine is GNU tar, which cannot read zip files.

A workflow only runs on GitHub, so this task's test is twofold: the structure check here, and a real run (the dry run, Step 7) before any tag is pushed.

- [ ] **Step 1: Write the check**

**packaging/check-workflow.rb**

```ruby
# Checks the structure of .github/workflows/release.yml (GitHub's own check only happens after a push).
# Run it from anywhere: ruby packaging/check-workflow.rb
require "yaml"

file = File.expand_path("../.github/workflows/release.yml", __dir__)
abort("#{file} does not exist") unless File.file?(file)
workflow = YAML.load_file(file)
jobs = workflow["jobs"]

abort("jobs must be test, package, release; got #{jobs.keys}") unless jobs.keys == %w[test package release]
abort("package must need test") unless jobs["package"]["needs"] == "test"
abort("release must need package") unless jobs["release"]["needs"] == "package"
abort("release needs the permission contents: write") unless jobs["release"]["permissions"]["contents"] == "write"
abort("release must run only for tags") unless jobs["release"]["if"].to_s.include?("refs/tags/v")

triggers = workflow[true] || workflow["on"] # YAML reads the key "on" as true
abort("triggers must be push and workflow_dispatch; got #{triggers.keys}") unless triggers.keys.sort == %w[push workflow_dispatch]
abort("the push trigger must be the tags v*") unless triggers["push"]["tags"] == ["v*"]

systems = jobs["package"]["strategy"]["matrix"]["include"].map { |row| row["os"] }
abort("the matrix must be macOS, Windows and Linux; got #{systems}") unless systems == %w[macos-latest windows-latest ubuntu-latest]

puts "workflow OK: jobs #{jobs.keys.join(', ')}; packages on #{systems.join(', ')}"
```

- [ ] **Step 2: Run the check to verify it fails**

Run: `ruby /Users/mullaguri.thanuj/projects/worldsim/packaging/check-workflow.rb`

Expected: FAIL with `.github/workflows/release.yml does not exist` (the message names the full path).

- [ ] **Step 3: Implement**

**.gitattributes**

```text
# Shell scripts must keep LF line endings on every platform: git on a Windows machine would otherwise
# check them out with CRLF, and "./gradlew" (run under bash on the Windows build machine) would fail.
*.sh text eol=lf
gradlew text eol=lf
```

**.github/workflows/release.yml**

```yaml
name: Release

# Builds the downloads (the game for macOS and Windows, the server for macOS, Windows and Linux),
# each with its own Java runtime, and checks every one by running it.
#
# - Push a tag such as v0.3.0 (it must equal gameVersion in gradle.properties): after the build, a
#   GitHub Release with that tag is created and the zips are attached to it.
# - Run it by hand (Actions tab, "Run workflow"): the same build, but nothing is published; the zips
#   are kept as artifacts of the run, to try before tagging.

on:
  push:
    tags:
      - 'v*'
  workflow_dispatch:

permissions:
  contents: read

jobs:
  test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
      - uses: gradle/actions/setup-gradle@v4
      - name: The tag matches the game version
        if: startsWith(github.ref, 'refs/tags/v')
        run: |
          version="$(./gradlew -q printGameVersion)"
          if [ "v${version}" != "${GITHUB_REF_NAME}" ]; then
            echo "The tag ${GITHUB_REF_NAME} does not match gameVersion ${version} in gradle.properties." >&2
            exit 1
          fi
      - name: Build and test everything
        run: ./gradlew cleanTest build --console=plain

  package:
    needs: test
    strategy:
      fail-fast: false
      matrix:
        include:
          # macos-latest is an Apple silicon (arm64) machine: its app does not run on Intel Macs.
          - os: macos-latest
            tasks: smokeTestGamePackage smokeTestServerPackage
          - os: windows-latest
            tasks: smokeTestGamePackage smokeTestServerPackage
          - os: ubuntu-latest
            tasks: smokeTestServerPackage
    runs-on: ${{ matrix.os }}
    defaults:
      run:
        shell: bash
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
      - uses: gradle/actions/setup-gradle@v4
      - name: Package and check
        run: ./gradlew ${{ matrix.tasks }} --console=plain
      - uses: actions/upload-artifact@v4
        with:
          name: downloads-${{ matrix.os }}
          path: build/package/*.zip
          if-no-files-found: error

  release:
    if: startsWith(github.ref, 'refs/tags/v')
    needs: package
    runs-on: ubuntu-latest
    permissions:
      contents: write
    steps:
      - uses: actions/checkout@v4
      - uses: actions/download-artifact@v4
        with:
          pattern: downloads-*
          path: downloads
          merge-multiple: true
      - name: Create the release
        env:
          GH_TOKEN: ${{ github.token }}
        run: |
          ls -l downloads
          gh release create "${GITHUB_REF_NAME}" downloads/*.zip \
            --verify-tag \
            --title "WorldSim ${GITHUB_REF_NAME#v}" \
            --notes-file packaging/release-notes.md
```

**packaging/release-notes.md**

```markdown
Download the game for your computer and start it. Nothing else needs to be installed: Java is included.
Everyone in one game must use the same version of WorldSim.

| You have | Download |
|---|---|
| A Mac with Apple silicon (M1 or newer) | `worldsim-<version>-macos-arm64.zip` |
| Windows (64-bit) | `worldsim-<version>-windows-x64.zip` |
| To host a world 24 hours a day (no window) | `worldsim-server-<version>-<system>.zip` for macOS, Windows or Linux |

These downloads are not signed, so the first start needs one extra step.

**macOS:** unzip, then double-click `WorldSim`. If macOS says it cannot verify the app, open
System Settings, then Privacy & Security, scroll down and choose "Open Anyway" next to WorldSim (on
older macOS: right-click the app and choose Open). Or run this once in Terminal, from the folder
that holds the app: `xattr -dr com.apple.quarantine WorldSim.app`

**Windows:** unzip, then double-click `WorldSim.exe` inside the `WorldSim` folder. If Windows
SmartScreen says it protected your PC, choose "More info", then "Run anyway".

Playing with friends: choose "Host a world for friends" on the start screen and send your friends
the address it shows, or run the server download and give them its address. Connections are direct
and not encrypted; port 47200 must be reachable (see the README).
```

Replace `gradle/packaging.gradle` (the only change is the Windows branch of `unzip`):

**gradle/packaging.gradle**

```groovy
// Self-contained downloads: the game and the server, each together with a trimmed Java runtime, so
// that nobody needs Java installed.
//
// jlink and jpackage cannot cross-compile, so run these on the operating system you are packaging
// for (the release workflow does that on macOS, Windows and Linux):
//
//   gradlew packageServer           -> build/package/worldsim-server-<version>-<os>-<arch>.zip
//   gradlew smokeTestServerPackage  -> unzips that file, starts its server and connects to it
//   gradlew packageGame             -> build/package/worldsim-<version>-<os>-<arch>.zip  (macOS, Windows)
//   gradlew smokeTestGamePackage    -> unzips that file and checks the app, its runtime and its natives
//
// Gradle must run on a full JDK 21 or newer (jdeps and jlink come from it). No Gradle plugins are used.

apply plugin: 'base'

def hostOs = System.getProperty('os.name').toLowerCase()
def operatingSystem = hostOs.contains('mac') ? 'macos' : hostOs.contains('win') ? 'windows' : 'linux'
def hostCpu = System.getProperty('os.arch').toLowerCase()
def cpu = hostCpu in ['aarch64', 'arm64'] ? 'arm64' : hostCpu in ['amd64', 'x86_64', 'x64'] ? 'x64' : hostCpu
def platform = "${operatingSystem}-${cpu}"
def isWindows = operatingSystem == 'windows'

def packageRoot = layout.buildDirectory.dir('package')
def workRoot = layout.buildDirectory.dir('package/work')

// A tool of the JDK that runs Gradle.
def jdkTool = { String name ->
    def tool = new File(System.getProperty('java.home'), "bin/${name}${isWindows ? '.exe' : ''}")
    if (!tool.exists()) {
        throw new GradleException("${name} not found in ${System.getProperty('java.home')}: run Gradle with a full JDK 21 (not a JRE)")
    }
    return tool.absolutePath
}

// Runs a command, returns what it printed (errors included) and fails with that text if it fails.
def run = { List<String> command ->
    def process = new ProcessBuilder(command).redirectErrorStream(true).start()
    def output = process.inputStream.text
    def code = process.waitFor()
    if (code != 0) {
        throw new GradleException("${command[0]} failed with exit code ${code}:\n${output}")
    }
    return output
}

def unzip = { File zip, File destination ->
    destination.deleteDir()
    destination.mkdirs()
    if (operatingSystem == 'macos') {
        run(['ditto', '-x', '-k', zip.absolutePath, destination.absolutePath])
    } else if (isWindows) {
        // Ant's own unzip: the "tar" that bash finds first on a Windows build machine cannot read zip files.
        ant.unzip(src: zip.absolutePath, dest: destination.absolutePath)
    } else {
        run(['unzip', '-q', zip.absolutePath, '-d', destination.absolutePath])
    }
}

// A trimmed Java runtime holding just the modules that the jars in libDir need (found with jdeps).
// Returns the module list.
def buildRuntime = { File libDir, File output ->
    def jars = libDir.listFiles({ File f -> f.name.endsWith('.jar') } as FileFilter).sort { it.name }*.absolutePath
    if (jars.isEmpty()) {
        throw new GradleException("no jars in ${libDir}")
    }
    def printed = run([jdkTool('jdeps'), '--multi-release', '21', '--ignore-missing-deps', '--print-module-deps'] + jars)
    def modules = printed.readLines().findAll { !it.isBlank() }.last().trim()
    output.deleteDir()
    run([jdkTool('jlink'), '--add-modules', modules, '--strip-debug', '--no-man-pages', '--no-header-files',
         '--compress=zip-6', '--output', output.absolutePath])
    // jlink copies some files read-only; a later copy over them (after any change) would fail.
    output.eachFileRecurse { it.setWritable(true, true) }
    return modules
}

tasks.register('printGameVersion') {
    group = 'help'
    description = 'Prints gameVersion from gradle.properties (the release workflow compares it with the tag).'
    doLast {
        println gameVersion
    }
}

// ---- The server -------------------------------------------------------------------------------

def serverBaseName = "worldsim-server-${gameVersion}-${platform}"
def serverLib = project(':server').layout.buildDirectory.dir('install/server/lib')

def serverRuntime = tasks.register('serverRuntime') {
    group = 'distribution'
    description = 'Builds the trimmed Java runtime for the server.'
    dependsOn ':server:installDist'
    inputs.dir(serverLib)
    def output = workRoot.map { it.dir('server-runtime') }
    outputs.dir(output)
    doLast {
        def modules = buildRuntime(serverLib.get().asFile, output.get().asFile)
        logger.lifecycle("server runtime modules: ${modules}")
    }
}

def assembleServer = tasks.register('assembleServer', Sync) {
    group = 'distribution'
    description = 'Lays out the server folder: jars, runtime and start scripts.'
    dependsOn ':server:installDist', serverRuntime
    into workRoot.map { it.dir("server/${serverBaseName}") }
    from(serverLib) { into 'lib' }
    from(serverRuntime) { into 'runtime' }
    from('packaging/server') {
        include 'start-server.*'
        filePermissions { unix('rwxr-xr-x') }
    }
    from('packaging/server') { exclude 'start-server.*' }
}

tasks.register('packageServer', Zip) {
    group = 'distribution'
    description = 'The server with its own Java runtime, zipped: build/package/worldsim-server-<version>-<os>-<arch>.zip.'
    dependsOn assembleServer
    archiveFileName = "${serverBaseName}.zip"
    destinationDirectory = packageRoot
    from(workRoot.map { it.dir('server') })
}

tasks.register('smokeTestServerPackage') {
    group = 'verification'
    description = 'Unzips the packaged server, starts it on a free port, and connects to it.'
    dependsOn 'packageServer'
    doLast {
        def folder = workRoot.get().dir('smoke-server').asFile
        unzip(packageRoot.get().file("${serverBaseName}.zip").asFile, folder)
        def script = new File(folder, "${serverBaseName}/start-server.${isWindows ? 'bat' : 'sh'}").absolutePath
        def command = (isWindows ? ['cmd', '/c', script] : [script]) + ['--port', '0', '--speed', '5']
        def process = new ProcessBuilder(command).redirectErrorStream(true).start()
        def lines = java.util.Collections.synchronizedList([])
        Thread.start { process.inputStream.eachLine { lines << it } }
        try {
            def port = null
            def deadline = System.nanoTime() + 90_000_000_000L
            while (port == null && process.isAlive() && System.nanoTime() < deadline) {
                for (String line : new ArrayList<String>(lines)) {
                    def found = (line =~ /listening on port (\d+)/)
                    if (found) {
                        port = found[0][1] as int
                    }
                }
                if (port == null) {
                    sleep(200)
                }
            }
            def seen = new ArrayList<String>(lines).join('\n')
            if (port == null) {
                throw new GradleException("the packaged server did not report a port:\n${seen}")
            }
            def banner = lines[0]
            if (!(banner ==~ /WorldSim ${java.util.regex.Pattern.quote(gameVersion)} \(protocol \d+\)/)) {
                throw new GradleException("the packaged server's first line is '${banner}', expected the version ${gameVersion}")
            }
            new Socket('127.0.0.1', port).withCloseable { }
            logger.lifecycle("packaged server OK: ${banner}; accepted a connection on port ${port}")
        } finally {
            process.descendants().forEach { it.destroy() }
            process.destroy()
            if (!process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly()
            }
        }
    }
}

// ---- The game ---------------------------------------------------------------------------------

def gameBaseName = "worldsim-${gameVersion}-${platform}"
def gameLib = project(':desktop').layout.buildDirectory.dir('install/desktop/lib')
// jpackage needs an app version whose first number is above zero (macOS refuses 0.3.0), so the
// bundle of version 0.3.0 says 1.3.0. Only the bundle's own metadata differs; the game still says 0.3.0.
def bundleVersion = gameVersion.startsWith('0.') ? '1.' + gameVersion.substring(2) : gameVersion

def requireGamePlatform = {
    if (operatingSystem == 'linux') {
        throw new GradleException('the game app is built for macOS and Windows; on Linux package the server (packageServer)')
    }
}

def gameRuntime = tasks.register('gameRuntime') {
    group = 'distribution'
    description = 'Builds the trimmed Java runtime for the game.'
    dependsOn ':desktop:installDist'
    inputs.dir(gameLib)
    def output = workRoot.map { it.dir('game-runtime') }
    outputs.dir(output)
    doLast {
        requireGamePlatform()
        def modules = buildRuntime(gameLib.get().asFile, output.get().asFile)
        logger.lifecycle("game runtime modules: ${modules}")
    }
}

def assembleGame = tasks.register('assembleGame') {
    group = 'distribution'
    description = 'Wraps the game jars and the runtime into a native app (jpackage app image).'
    dependsOn ':desktop:installDist', gameRuntime
    inputs.dir(gameLib)
    inputs.files(gameRuntime)
    inputs.property('bundleVersion', bundleVersion)
    def output = workRoot.map { it.dir('game') }
    outputs.dir(output)
    doLast {
        requireGamePlatform()
        def destination = output.get().asFile
        destination.deleteDir()
        destination.mkdirs()
        def command = [jdkTool('jpackage'), '--type', 'app-image', '--name', 'WorldSim',
                       '--app-version', bundleVersion, '--description', 'WorldSim', '--vendor', 'WorldSim',
                       '--input', gameLib.get().asFile.absolutePath, '--main-jar', 'desktop.jar',
                       '--main-class', 'worldsim.desktop.Main',
                       '--runtime-image', gameRuntime.get().outputs.files.singleFile.absolutePath,
                       '--dest', destination.absolutePath]
        if (operatingSystem == 'macos') {
            // LWJGL on macOS must run its window on the first thread (the same flag the run task passes).
            command += ['--java-options', '-XstartOnFirstThread', '--mac-package-identifier', 'io.github.mthanuj.worldsim']
        }
        run(command)
    }
}

tasks.register('packageGame') {
    group = 'distribution'
    description = 'The game as a native app with its own Java runtime, zipped: build/package/worldsim-<version>-<os>-<arch>.zip.'
    dependsOn assembleGame
    def zip = packageRoot.map { it.file("${gameBaseName}.zip") }
    inputs.files(assembleGame)
    outputs.file(zip)
    doLast {
        requireGamePlatform()
        def image = workRoot.get().dir('game').asFile
        def target = zip.get().asFile
        target.delete()
        target.parentFile.mkdirs()
        if (operatingSystem == 'macos') {
            // ditto keeps the app bundle's signature, permissions and links intact (zip does not).
            run(['ditto', '-c', '-k', '--keepParent', new File(image, 'WorldSim.app').absolutePath, target.absolutePath])
        } else {
            ant.zip(destfile: target.absolutePath, basedir: image.absolutePath)
        }
        logger.lifecycle("packaged ${target}")
    }
}

tasks.register('smokeTestGamePackage') {
    group = 'verification'
    description = 'Unzips the packaged game and checks the app, its runtime, its version and (macOS) its signature.'
    dependsOn 'packageGame'
    doLast {
        def folder = workRoot.get().dir('smoke-game').asFile
        unzip(packageRoot.get().file("${gameBaseName}.zip").asFile, folder)
        def macos = operatingSystem == 'macos'
        def appRoot = macos ? new File(folder, 'WorldSim.app/Contents') : new File(folder, 'WorldSim')
        def jars = new File(appRoot, 'app')
        def java = macos ? new File(appRoot, 'runtime/Contents/Home/bin/java') : new File(appRoot, 'runtime/bin/java.exe')
        def launcher = macos ? new File(appRoot, 'MacOS/WorldSim') : new File(appRoot, 'WorldSim.exe')
        [jars, java, launcher, new File(jars, 'WorldSim.cfg')].each {
            if (!it.exists()) {
                throw new GradleException("the packaged game is missing ${it}")
            }
        }
        def banner = ~/WorldSim ${java.util.regex.Pattern.quote(gameVersion)} \(protocol \d+\)/
        def checkHelp = { String what, List<String> command ->
            def lines = run(command).readLines()
            if (!(lines[0] ==~ banner) || !lines.any { it.startsWith('Usage: worldsim') }) {
                throw new GradleException("${what} printed '${lines[0]}' instead of the ${gameVersion} banner and usage")
            }
        }
        def classpath = jars.absolutePath + File.separator + '*'
        checkHelp('the bundled runtime', [java.absolutePath, '-cp', classpath, 'worldsim.desktop.Main', '--help'])
        // --self-check loads the native libraries a window needs: it fails if jlink left out a module of
        // the Java runtime that they use, or if the package lacks the natives for this system.
        def selfCheck = run([java.absolutePath, '-cp', classpath, 'worldsim.desktop.Main', '--self-check']).trim()
        if (!(selfCheck ==~ /(?s)WorldSim .*: natives load, GLFW .*/)) {
            throw new GradleException("the bundled runtime's self-check printed: ${selfCheck}")
        }
        def startOnFirstThread = new File(jars, 'WorldSim.cfg').text.contains('-XstartOnFirstThread')
        if (startOnFirstThread != macos) {
            throw new GradleException("-XstartOnFirstThread must be set on macOS only (macOS: ${macos}, in WorldSim.cfg: ${startOnFirstThread})")
        }
        if (macos) {
            checkHelp('the app launcher', [launcher.absolutePath, '--help'])
            run([launcher.absolutePath, '--self-check'])
            run(['codesign', '--verify', '--deep', '--strict', new File(folder, 'WorldSim.app').absolutePath])
        }
        logger.lifecycle("packaged game OK: ${gameVersion} on ${platform}")
    }
}
```

- [ ] **Step 4: Run the check and the builds**

Run: `ruby /Users/mullaguri.thanuj/projects/worldsim/packaging/check-workflow.rb`

Expected: `workflow OK: jobs test, package, release; packages on macos-latest, windows-latest, ubuntu-latest`

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim printGameVersion -q`

Expected: `0.3.0`

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim smokeTestGamePackage smokeTestServerPackage`

Expected: `BUILD SUCCESSFUL` with `packaged game OK` and `packaged server OK` (the macOS branch of `unzip` is unchanged; this proves the edit broke nothing here).

Run: `git -C /Users/mullaguri.thanuj/projects/worldsim ls-files --eol gradlew packaging/server/start-server.sh`

Expected: both lines show `i/lf` (stored with LF line endings) and `attr/text eol=lf` (the new `.gitattributes` applies to them).

- [ ] **Step 5: Commit and push**

The workflow has to be on `main` before GitHub can run it, so this task is pushed before its checkpoint. Pushing runs nothing: the triggers are a tag and a manual start.

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add .gitattributes .github gradle packaging
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the release workflow: build, check and publish the downloads for a version tag"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

- [ ] **Step 6: Run the workflow by hand (the dry run)**

Run: `GH_HOST=github.com gh workflow run release.yml -R mThanuj/worldsim --ref main`

Run: `GH_HOST=github.com gh run list -R mThanuj/worldsim --workflow release.yml --limit 1`

Note the run id in the first column, then watch it (it takes several minutes):

Run: `GH_HOST=github.com gh run watch <run id> -R mThanuj/worldsim --exit-status`

Expected: exit code 0; the jobs `test`, `package (macos-latest)`, `package (windows-latest)` and `package (ubuntu-latest)` succeed and `release` is skipped (this was not a tag).

If a job fails, read why with `GH_HOST=github.com gh run view <run id> -R mThanuj/worldsim --log-failed`, fix the cause in the repository (a small commit with a message that says what failed), push, and run again; report what changed. Likely causes are a retired action version, a Linux-only test difference in `cleanTest build` (the tests have so far only run on macOS), and Windows details of `gradle/packaging.gradle` that could not be tried here.

Then download what the run produced and look at it:

Run: `rm -rf /tmp/worldsim-ci && GH_HOST=github.com gh run download <run id> -R mThanuj/worldsim -D /tmp/worldsim-ci && ls -l /tmp/worldsim-ci/*`

Expected: five zips in three folders: `downloads-macos-latest` (the macOS game and server), `downloads-windows-latest` (the Windows game and server) and `downloads-ubuntu-latest` (the Linux server), named `worldsim-0.3.0-macos-arm64.zip`, `worldsim-server-0.3.0-macos-arm64.zip`, `worldsim-0.3.0-windows-x64.zip`, `worldsim-server-0.3.0-windows-x64.zip` and `worldsim-server-0.3.0-linux-x64.zip`.

- [ ] **Step 7: Check the downloaded Linux server here**

The Linux and Windows builds cannot run on this Mac; their smoke tests already ran on the build machines. What can be looked at here is each zip's contents:

Run: `unzip -l /tmp/worldsim-ci/downloads-windows-latest/worldsim-0.3.0-windows-x64.zip | grep -E "WorldSim.exe|runtime/bin/java.exe|app/WorldSim.cfg"`

Expected: three lines: `WorldSim/WorldSim.exe`, `WorldSim/runtime/bin/java.exe` and `WorldSim/app/WorldSim.cfg`.

Run: `unzip -l /tmp/worldsim-ci/downloads-ubuntu-latest/worldsim-server-0.3.0-linux-x64.zip | grep -E "start-server|runtime/bin/java$"`

Expected: `start-server.sh`, `start-server.bat` and `runtime/bin/java` inside the folder `worldsim-server-0.3.0-linux-x64`.

- [ ] **Step 8: Checkpoint 2 (the user tries Windows, one step at a time)**

The user has the Windows machine. Hand over these instructions in full, one step per message, each followed by a plain-text question to answer Done or Not done.

Step A: on the page `https://github.com/mThanuj/worldsim/actions`, open the latest run of "Release", scroll to "Artifacts" and download `downloads-windows-latest` (a zip of the two zips). On the Windows machine unzip it, then unzip `worldsim-0.3.0-windows-x64.zip` and open the `WorldSim` folder. (If SmartScreen blocks `WorldSim.exe`: "More info", then "Run anyway".) Double-click `WorldSim.exe`. Expected: the start screen with `WorldSim 0.3.0 (protocol 1)`; "Play alone" opens the world and it runs. Ideally this machine has no Java on its path; if it has, that is fine, the app uses its own.

Step B: on the Mac, host with `/Users/mullaguri.thanuj/projects/worldsim/desktop/build/install/desktop/bin/desktop --host --seed 1 --speed 5 --name Ada` (build it first with `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:installDist`), and on the Windows machine join with "Join a friend's world", the Mac's address shown in the host window's side panel, and the name `Bo`. Expected: both see the same world; the player list shows both. (Both machines must be on the same network.)

Step C: unzip `worldsim-server-0.3.0-windows-x64.zip` on the Windows machine, open a Command Prompt in the unzipped folder and run `start-server.bat --seed 1 --speed 5`. Expected: it prints `WorldSim 0.3.0 (protocol 1)` and `listening on port 47200`; stop it with Ctrl-C.

If Not done, ask what is wrong, fix it (the workflow file, `gradle/packaging.gradle` or the scripts), push, and run the dry run again before Task 6.

---

### Task 6: Documentation and the first release

**Files:**
- Modify: `README.md`, `docs/superpowers/specs/2026-12-30-worldsim-multiplayer.md` (its status line and section 9)

**Interfaces:**
- Consumes: everything above.
- Produces: the README explains downloading and opening the apps, building the downloads, and publishing a release (version, dry run, tag); the layout section lists `gradle/packaging.gradle`, `packaging/` and the workflow; the spec says what was built.

- [ ] **Step 1: Update the readme**

Replace `README.md`:

**README.md**

````markdown
# WorldSim

A real-time world simulator written in Java, played alone or with friends (each human leads their
own nation). You lead a small founding group on a procedurally generated world: every human has
needs, buildings need real resources, and unhappy people can overthrow you. The full design is in
`docs/superpowers/specs/2026-12-30-worldsim-design.md`.

## Status

Milestone M2.3: the game can be downloaded and played without installing Java. It runs as a server
and clients: play alone, host a world for friends or join one, from a start screen or the command
line, or run a dedicated server. The desktop viewer (map,
camps, time controls, province panel) sits on top of M2 (humans, households, needs, happiness and
lifecycle for the founding camps) with a hot-reload dev loop. There are no gameplay commands yet
(orders arrive with M4), so friends can watch the same world run, not yet change it.

## Download and play

Every release has downloads on the [Releases page](https://github.com/mThanuj/worldsim/releases).
Each one carries its own Java runtime, so nothing else needs to be installed:

| You have | Download |
|---|---|
| A Mac with Apple silicon (M1 or newer) | `worldsim-<version>-macos-arm64.zip` |
| Windows (64-bit) | `worldsim-<version>-windows-x64.zip` |
| To host a world without a window | `worldsim-server-<version>-<system>.zip` for macOS, Windows or Linux |

Unzip it and start `WorldSim` (macOS) or `WorldSim.exe` (inside the `WorldSim` folder, Windows). The
apps are not signed (that needs paid developer accounts), so the first start needs one extra step:

- **macOS:** if it says the app cannot be verified, open System Settings, Privacy & Security, scroll
  down and choose "Open Anyway" next to WorldSim (older macOS: right-click the app and choose
  Open). Or run `xattr -dr com.apple.quarantine WorldSim.app` once in the folder that holds the app.
- **Windows:** if SmartScreen says it protected your PC, choose "More info", then "Run anyway".

The start screen shows the game version. Players in one game must use the same version (the
connection says so if they do not). The server download has a `start-server.sh` and a
`start-server.bat`; its `README.txt` explains the options and how friends connect.

## Build and test

Requires Java 21. The Gradle wrapper downloads Gradle itself.

```
./gradlew build
```

## Build the downloads and make a release

The downloads are built with the JDK's own `jlink` and `jpackage` (no extra Gradle plugins). They
cannot be built for another system, so run each on the system it is for, with Gradle running on a
full JDK 21:

```
./gradlew packageServer          # build/package/worldsim-server-<version>-<system>.zip
./gradlew packageGame            # build/package/worldsim-<version>-<system>.zip (macOS and Windows)
./gradlew smokeTestServerPackage # unzips the server, starts it and connects to it
./gradlew smokeTestGamePackage   # unzips the app and checks its runtime, natives, version and signature
```

The checks start the server, and load the window's native libraries with `--self-check`, but they
cannot open a window: that is for you to try. The version is `gameVersion` in `gradle.properties`.

To publish a release:

1. Set `gameVersion` in `gradle.properties` (for example `0.3.1`), run `./gradlew cleanTest build`,
   commit and push to `main`.
2. Optional dry run: `gh workflow run release.yml` (or Actions, "Release", "Run workflow"). It builds
   and checks all the downloads on macOS, Windows and Linux machines of GitHub and keeps them as
   artifacts of the run, without publishing anything.
3. Push a tag with the same version: `git tag v0.3.1 && git push origin v0.3.1`. The workflow
   `.github/workflows/release.yml` builds and checks the downloads, then creates the GitHub Release
   for the tag with the zips attached and the instructions of `packaging/release-notes.md`. It stops
   if the tag and `gameVersion` differ.

The macOS download is for Apple silicon only. To also cover Intel Macs, add a macOS Intel runner as
another row of the workflow's matrix.

## Open the game

```
./gradlew :desktop:run
```

With no options the start screen opens: your name, then **Play alone** (with a world seed),
**Host a world** (port, speed, optional password) or **Join** (address, optional password, play as
the first free nation or just watch). To skip it, start with `--solo`, `--seed`, `--host` or
`--join`, for example `./gradlew :desktop:run --args="--seed 42"`.

Controls: drag to pan, scroll to zoom, click a province to open its panel, `1` terrain, `2`
province, `3` resource, `4` happiness map, `Space` pause or resume, `Esc` clear the selection, `F5`
reload `game/src/main/resources/style.properties` (colours and sizes) without restarting. The top
bar shows the date, population and the pause and speed buttons. Nothing is saved by default. With
`--state <file>` (or `--resume`, which uses `build/dev/view-state.properties`) the viewer saves where
you are every two seconds and on exit, and `--resume` restores it; the hot-reload loop works this way.

Options: `--seed`, `--solo`, `--host`, `--join`, `--port`, `--speed`, `--password`, `--name`,
`--nation`, `--resume`, `--state`, `--style`, `--help`. Only a solo world saves and resumes its view.

## Play with friends

One person hosts: press **Host a world** (or start with `--host --speed 2 --password secret`). The
side panel shows the address to give out, such as `192.168.1.5:47200`. Everyone else presses
**Join** and types it (or starts with `--join 192.168.1.5:47200 --name Ada`).

- Each player leads one of the eight founding nations; more people can watch. A name keeps its
  nation: leave and come back under the same name and it is yours again.
- A multiplayer world runs at the speed the host chose, with no pause. It ends when the host quits.
- Direct connections only: friends on the same network just work; over the internet the host's
  router must forward the port (47200 by default) to the host's computer, or use the dedicated
  server on a machine that is reachable. There is no encryption and no accounts: use it with
  friends, and set a password.

To run a world without a window (for example on another computer):

```
./gradlew :server:run --args="--seed 1 --speed 2 --password secret"
```

Options: `--seed`, `--port`, `--speed 1|2|5`, `--password`, `--help`. It logs joins and leaves and
stops with `Ctrl-C`.

To start several windows on one computer, build the launchers once with
`./gradlew :desktop:installDist` and run `desktop/build/install/desktop/bin/desktop` once per
window (the server is `server/build/install/server/bin/server`).

## Hot reload

```
scripts/dev.sh
```

Start it once and leave it running; `Ctrl-C` stops it. It recompiles on every save
(`gradlew -t :desktop:classes`) and relaunches the window when something changes:

- **Save a source file:** the window reopens where you were. The relaunch passes `--resume`: the
  world is rebuilt from the same seed, the simulation is re-run to the saved day, and the camera,
  speed, map mode and selected province come back as they were.
- **Save `scripts/dev.properties`:** the window reopens on a fresh world with the new settings (a
  `seed` for now). A bad value prints an error and leaves the current window alone.
- **Close the window:** the loop keeps running and reopens it on your next save.
- **Style only:** edit `game/src/main/resources/style.properties` and press `F5` in the window; no
  restart needed.

Arguments to `dev.sh` go to the game and win over the settings file, e.g. `scripts/dev.sh --seed 7`.

Everything it prints (compiler output, the `[dev]` lines and the game's own output) also goes to
`build/dev/dev.log`; the run before is kept as `build/dev/dev.previous.log`.

## Generate a world

```
./gradlew :tools:run --args="--seed 42 --map terrain"
```

Options: `--seed`, `--width`, `--height`, `--land`, `--provinces`, `--nations`, `--villages`,
`--map terrain|province|resource`, `--help`. The same seed always produces the same world.

## Run the founding camps

```
./gradlew :tools:simrun --args="--seed 1 --years 60"
```

Prints a year-by-year population table across the founding camps (population range, births,
deaths, starvation, happiness, misery share, approval, food satisfaction), a final summary per
camp, and an invariant check. The same seed and year count always give the same report.

## Layout

- `core`: the simulation (pure Java, no libGDX). World generation (`world`), humans and
  households (`people`), goods and foraging (`economy`), and the daily systems (`sim`).
- `game`: the libGDX viewer (start screen, map mesh, input, panels, view state). It reads only from a
  `GameClient`. Depends on `core`, `net` and `server`; none of them depend on it.
- `desktop`: the LWJGL3 launcher (`worldsim.desktop.Main`) and the hot-reload launcher
  (`worldsim.desktop.DevLauncher`).
- `net`: the messages between clients and the server, their binary codec, and the in-memory and
  TCP transports, plus `GameClient`. Depends on `core`.
- `server`: `GameServer` (owns the simulation, the nation slots and the clock), `DedicatedServer`
  and `ServerMain`. Depends on `core` and `net`.
- `tools`: headless runners (`worldsim.tools.WorldGenMain` and `worldsim.tools.SimMain`).
- `gradle/packaging.gradle` and `packaging/`: the tasks that build the downloads, and the files that
  go into the server download and the release notes.
- `.github/workflows/release.yml`: builds, checks and publishes the downloads for a version tag.
````

- [ ] **Step 2: Update the spec**

In `/Users/mullaguri.thanuj/projects/worldsim/docs/superpowers/specs/2026-12-30-worldsim-multiplayer.md` replace the status line

```markdown
- **Status:** Approved 2026-12-30. M2.2 (client and server) is implemented; M2.3 (packaging) is next.
  Numbers marked *default* are starting values, not fixed requirements.
```

with

```markdown
- **Status:** Approved 2026-12-30. M2.2 (client and server) and M2.3 (packaging and releases) are
  implemented. Numbers marked *default* are starting values, not fixed requirements.
```

and after the last bullet of section 9 (the one that ends "not the game version.") add

```markdown
- **As built (M2.3):** the game download is for Apple silicon Macs and 64-bit Windows (Intel Macs
  would need one more row in the release workflow); the server download also exists for Linux. On
  macOS 15 and later a downloaded app is opened once with System Settings, Privacy & Security,
  "Open Anyway" (right-click and Open no longer bypasses the check there). A manual run of the
  workflow builds and checks everything without publishing.
```

- [ ] **Step 3: Run the final checks**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 487 tests `PASSED` in total (487 before this task, none failed or skipped), no compiler warnings.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim smokeTestGamePackage smokeTestServerPackage`

Expected: `BUILD SUCCESSFUL` with `packaged game OK` and `packaged server OK`.

Run: `ruby /Users/mullaguri.thanuj/projects/worldsim/packaging/check-workflow.rb`

Expected: `workflow OK: ...`

Run: `git -C /Users/mullaguri.thanuj/projects/worldsim status --short`

Expected: only `README.md` and the spec are modified (plus anything the user left uncommitted before this milestone, which is not this plan's to touch).

- [ ] **Step 4: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add README.md docs
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Document downloading, building the downloads and publishing a release"
```

- [ ] **Step 5: Push the documentation**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

- [ ] **Step 6: Checkpoint 3 (the first real release; the user decides)**

A tag publishes a public release, so ask first, in plain text: "Publish version 0.3.0 now? It creates the tag `v0.3.0` on `main` and a public GitHub Release with the five downloads." Wait for a yes. Then:

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim tag v0.3.0
git -C /Users/mullaguri.thanuj/projects/worldsim push origin v0.3.0
```

Watch the run that the tag started:

Run: `GH_HOST=github.com gh run list -R mThanuj/worldsim --workflow release.yml --limit 1`

Run: `GH_HOST=github.com gh run watch <run id> -R mThanuj/worldsim --exit-status`

Expected: exit code 0 with all four jobs and `release` successful.

Run: `GH_HOST=github.com gh release view v0.3.0 -R mThanuj/worldsim --json assets --jq '.assets[].name'`

Expected: five names: `worldsim-0.3.0-macos-arm64.zip`, `worldsim-0.3.0-windows-x64.zip`, `worldsim-server-0.3.0-linux-x64.zip`, `worldsim-server-0.3.0-macos-arm64.zip` and `worldsim-server-0.3.0-windows-x64.zip`.

Then hand over, in full and one step at a time: the Releases page `https://github.com/mThanuj/worldsim/releases`, and ask the user to download the macOS zip in the browser on the Mac, unzip it by double-clicking, open `WorldSim` (the "Open Anyway" step of the README), and to do the same with the Windows zip on the Windows machine, ideally on a computer that has no Java. Expected: both start as in checkpoints 1 and 2. If something is wrong, fix it, bump `gameVersion` to `0.3.1`, and publish a new tag after another dry run; never move a published tag.

If the user declines to publish now, stop here: everything is pushed, and the readme describes how to publish later.
