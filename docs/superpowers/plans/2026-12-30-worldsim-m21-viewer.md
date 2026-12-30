# M2.1: Viewer and Hot Reload Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Open a desktop window that shows the generated world and the eight founding camps running live (pan, zoom, four map modes, time controls, a province panel), and relaunch it on every code change while keeping the player's place.

**Architecture:** `core` gains `Snapshot` (an immutable summary of the simulation) and `SimulationRunner` (runs the simulation on its own thread at a chosen speed and publishes snapshots). A new `game` module holds everything libGDX: hex layout, camera model, style file, tile colours, map mesh, overlays, scene2d panels, input and view-state save and restore; its logic that needs no OpenGL is plain Java and unit tested, and the rest runs in tests against a headless libGDX backend with a stub GL. A new `desktop` module holds the LWJGL3 launcher and the `DevLauncher` that restarts the game when compiled classes change.

**Tech Stack:** Java 21, Gradle 8.9 (wrapper), libGDX 1.13.1 (LWJGL3 backend, headless backend in tests), JUnit 5.10.3, AssertJ 3.26.3.

**Spec:** `/Users/mullaguri.thanuj/projects/worldsim/docs/superpowers/specs/2026-12-30-worldsim-viewer.md` (it amends sections 3.1, 12 and 15 of `/Users/mullaguri.thanuj/projects/worldsim/docs/superpowers/specs/2026-12-30-worldsim-design.md`).

## Global Constraints

- Java 21; Gradle via the wrapper (8.9); modules `core`, `tools`, `game`, `desktop`; base package `worldsim` (`worldsim.sim` in `core`, `worldsim.game` in `game`, `worldsim.desktop` in `desktop`).
- libGDX 1.13.1, set once as `gdxVersion` in `gradle.properties`; LWJGL3 backend for the window. On macOS the game JVM needs `-XstartOnFirstThread`; the Gradle run task and the dev launcher both pass it, and it is omitted elsewhere.
- `core` never depends on libGDX. The window reads only immutable `Snapshot`s and the immutable `World`; it never touches live simulation state.
- Determinism (spec section 4 of the viewer spec): the snapshots the runner publishes at a given day are identical for every run and every speed, and match `Simulation` stepped directly.
- The skin is built in code from the libGDX default font and solid colours: no asset downloads. Colours come from the style file `game/src/main/resources/style.properties`.
- No compiler warnings (`-Xlint:all` is on for every module).
- **Git rules for this repo:** work directly on `main`; no branches, no worktrees. The repo-local identity is `mthanuj` / `mullagurithanuj0@gmail.com` with signing off; never use the global identity and never add work settings, names or tools to code, docs or commits. No AI attribution anywhere. Commit locally after each task once its verification output has been seen. **Push** after each task whose verification is complete, except tasks with a user checkpoint (1, 7, 9, 10, 12): commit locally, ask the user to run the checkpoint (one step, then a Done or Not done question), and push when they answer Done.
- Every command handed to the user uses absolute paths. Run Gradle only through `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim` (the allowlisted wrapper path); never call a wrapper from another path.
- The executor cannot see the window (no screen capture), so a window is only ever confirmed by the user at a checkpoint. What Gradle verified and what awaits the user's run are reported separately.
- Out of scope for M2.1 (do not build): orders and construction panels, charts, an event log, a human inspector, saving games, sound, any change to the simulation rules or to world generation.

## How M2.1 interprets the spec

Deliberate choices, each reflected in the code and tests below.

1. **No `SnapshotPublisher` class.** The viewer spec lists one; the runner holds the latest `Snapshot` in an `AtomicReference` itself, which is all a publisher would do.
2. **No `TerrainPalette` class.** `Style` reads every colour (terrain, resource, map, overlay and UI) from `style.properties`; `Style.terrainColor(Terrain)` is the palette. `StyleTest` fails if any `Terrain` constant has no colour, so adding terrain types in M2.5 cannot be forgotten.
3. **Debounce 500 ms, polling 400 ms.** The dev launcher fingerprints the compiled class directories (path, size, modification time) by polling instead of using the JDK file watcher, which is slow and coarse on macOS and behaves differently on Windows. A restart happens once the fingerprint has been unchanged for 500 ms.
4. **The view state saves the seed, not the world size.** The viewer only runs the default 200 by 120 world; there is no size option yet. When one is added, the view state gets width and height with it.
5. **Resume re-simulates from day 0** to the saved day, on the calling thread, before the runner thread starts. The saved seed wins over `--seed`.
6. **Closing the window ends the dev loop** (child exit code 0). A crash (non-zero exit) keeps the loop running and waits for the next change.
7. **Camp markers show the population only.** The spec says "number and population"; a circle with the people count is the number the player needs on the map, and the camp's name and details are in the province panel. A name label can be added later without touching anything else.
8. **Map colours use the M1/M2 tile model** (`Tile.terrain()` and `Tile.resource()`). M2.5 changes the tile model; its plan updates `TileColorizer` and `style.properties` then.

## File Structure

All paths are relative to `/Users/mullaguri.thanuj/projects/worldsim`.

| File | Responsibility |
|---|---|
| `settings.gradle`, `gradle.properties`, `game/build.gradle`, `desktop/build.gradle` | The two new modules, the libGDX version, the desktop run task and the `devClasspath` task |
| `core/.../sim/SimClock.java` (changed), `CampSnapshot.java`, `Snapshot.java` | A readable date for any day; the immutable summary of a camp and of the whole simulation |
| `core/.../sim/Speed.java`, `Pacer.java`, `SimulationRunner.java` | Speeds, real time to whole days, and the simulation thread with its published snapshot |
| `game/.../LaunchOptions.java`, `WorldSimApp.java` | Command-line options; the libGDX application that ties everything together |
| `game/.../HexLayout.java`, `CameraModel.java`, `MapPicker.java` | World coordinates of hexes, the pan and zoom camera, and finding what is under the mouse |
| `game/.../Style.java`, `game/src/main/resources/style.properties` | Every colour and look-and-feel value, reloadable with F5 |
| `game/.../MapMode.java`, `TileColorizer.java`, `MapMesh.java` | The four map modes, the colour of each tile, and the cached map mesh |
| `game/.../MapInputHandler.java` | Mouse and keyboard to camera movement and viewer actions |
| `game/.../ProvinceBorders.java`, `OverlayRenderer.java` | Border and outline segments; drawing borders, the selection and the camp markers |
| `game/.../HudText.java`, `UiSkin.java`, `Hud.java`, `ProvincePanelModel.java` | Top bar words, the in-code skin, the scene2d top bar, mode buttons and province panel, and the panel text |
| `game/.../ViewState.java`, `ViewStateFile.java` | What is saved to put the window back where it was, and its safe file handling |
| `desktop/.../Main.java` | The window launcher |
| `desktop/.../DirectorySignature.java`, `ChangeDebouncer.java`, `DevLauncher.java`, `scripts/dev.sh` | The hot-reload loop |
| `README.md` | How to open the viewer and use hot reload |

(`...` stands for `src/main/java/worldsim` or `src/test/java/worldsim`.)

## Checkpoints for the user

The executor stops at each of these, hands over one absolute-path command and says exactly what to look for. Nothing here can be checked by Gradle.

| # | After | Command | What you should see |
|---|---|---|---|
| 1 | Task 1 | `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run` | A 1280 by 800 window titled "WorldSim" with a dark blue background. Closing it ends the command. |
| 2 | Task 7 | `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run --args="--seed 1"` | The whole world as hexes: blue sea, greens, browns, white snow. Drag pans, scroll zooms around the pointer, keys 1 to 4 change the colouring. |
| 3 | Task 9 | same | A top bar (date, Paused, Pause, 1x 2x 5x Max, population), province borders, a marker with a number on each of eight camps. Press Space or Play: the date advances about one day a second, Max is much faster, the numbers change over time. Clicking a province outlines it. In happiness mode (key 4) the tinted provinces change colour as the camps' happiness changes. |
| 4 | Task 10 | same | Clicking a province opens a panel on the right (tiles, resources, and for camp provinces the people, happiness, approval and food). Buttons at the bottom left switch the map mode. |
| 5 | Task 12 | `/Users/mullaguri.thanuj/projects/worldsim/scripts/dev.sh --seed 1` | The window opens. Let it run a few days, pan somewhere, then edit a colour in `game/src/main/resources/style.properties` and press F5 (colours change at once), then save any `.java` file under `game/src`: the window closes and reopens within a few seconds at the same day, speed, map mode, camera and selection. Closing the window ends the command. |

---

### Task 1: Modules, launch options and an empty window

**Files:**
- Modify: `settings.gradle`
- Create: `gradle.properties`, `game/build.gradle`, `desktop/build.gradle`
- Create: `game/src/main/java/worldsim/game/LaunchOptions.java`, `game/src/main/java/worldsim/game/WorldSimApp.java`, `desktop/src/main/java/worldsim/desktop/Main.java`
- Test: `game/src/test/java/worldsim/game/LaunchOptionsTest.java`, `game/src/test/java/worldsim/game/HeadlessHarness.java`, `game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java`

**Interfaces:**
- Consumes: `WorldGenConfig.defaults(long seed)` from M1 (`worldsim.world.gen`).
- Produces: `record LaunchOptions(WorldGenConfig config, boolean resume, Path statePath, Path stylePath, boolean help)` with `static LaunchOptions parse(String[] args)` (throws `IllegalArgumentException` with a readable message), `static String usage()` and `DEFAULT_STATE_PATH` (`build/dev/view-state.properties`); options `--seed <n>`, `--resume`, `--state <file>`, `--style <file>`, `--help`. `WorldSimApp(LaunchOptions)` extending `ApplicationAdapter`, with `options()`. Test helper `HeadlessHarness.run(ApplicationListener, int frames)` and `run(listener, width, height, frames, Consumer<ApplicationListener> duringFrames)`: runs a listener on libGDX's headless backend with a stub GL, and rethrows anything the listener throws as an `AssertionError`.

- [ ] **Step 1: Add the modules**

`game` uses the `java-library` plugin so that `core` and libGDX are visible to modules that depend on it. `desktop` uses `application`; its `run` task is the way to open the window. The first Gradle run downloads libGDX from Maven Central.

**`settings.gradle`**

```groovy
rootProject.name = 'worldsim'

include 'core', 'tools', 'game', 'desktop'
```

**`gradle.properties`**

```properties
# libGDX version used by the game and desktop modules.
gdxVersion=1.13.1
```

**`game/build.gradle`**

```groovy
plugins {
    id 'java-library'
}

description = 'libGDX viewer: map renderer, panels and input. Depends on core; core never depends on this.'

dependencies {
    api project(':core')
    api "com.badlogicgames.gdx:gdx:${gdxVersion}"
    testImplementation "com.badlogicgames.gdx:gdx-backend-headless:${gdxVersion}"
    testRuntimeOnly "com.badlogicgames.gdx:gdx-platform:${gdxVersion}:natives-desktop"
}
```

**`desktop/build.gradle`**

```groovy
plugins {
    id 'application'
}

description = 'Desktop launcher (LWJGL3) for macOS and Windows, and the dev launcher used for hot reload.'

dependencies {
    implementation project(':game')
    implementation "com.badlogicgames.gdx:gdx-backend-lwjgl3:${gdxVersion}"
    runtimeOnly "com.badlogicgames.gdx:gdx-platform:${gdxVersion}:natives-desktop"
}

application {
    mainClass = 'worldsim.desktop.Main'
    // LWJGL3 on macOS must run its window on the first thread.
    if (System.getProperty('os.name').toLowerCase().contains('mac')) {
        applicationDefaultJvmArgs = ['-XstartOnFirstThread']
    }
}
```

- [ ] **Step 2: Write the failing tests**

**`game/src/test/java/worldsim/game/LaunchOptionsTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LaunchOptionsTest {

    @Test
    void defaultsAreSeedOneNoResumeAndTheDefaultStatePath() {
        LaunchOptions options = LaunchOptions.parse(new String[0]);
        assertThat(options.config().seed()).isEqualTo(1);
        assertThat(options.config().width()).isEqualTo(200);
        assertThat(options.resume()).isFalse();
        assertThat(options.statePath()).isEqualTo(LaunchOptions.DEFAULT_STATE_PATH);
        assertThat(options.stylePath()).isNull();
        assertThat(options.help()).isFalse();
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
}
```

**`game/src/test/java/worldsim/game/HeadlessHarness.java`**

```java
package worldsim.game;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.headless.HeadlessApplication;
import com.badlogic.gdx.backends.headless.HeadlessApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import java.lang.reflect.Proxy;
import java.nio.IntBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Runs a libGDX {@link ApplicationListener} without a window: the headless backend supplies the
 * application, files and a mock input, and a stub GL accepts every call (shaders "compile").
 * Nothing is drawn, but every code path of create, resize and render runs for real, so crashes
 * and logic errors show up in tests. It cannot tell whether the picture looks right.
 */
final class HeadlessHarness {

    private HeadlessHarness() {}

    /** A GL that does nothing, except that shader compile and link checks report success. */
    static GL20 stubGl() {
        return (GL20) Proxy.newProxyInstance(
                HeadlessHarness.class.getClassLoader(), new Class<?>[] {GL20.class, GL30.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "glCreateShader", "glCreateProgram", "glGenBuffer", "glGenTexture", "glGenFramebuffer" -> {
                            return 1;
                        }
                        case "glGetShaderiv" -> {
                            if ((int) args[1] == GL20.GL_COMPILE_STATUS) {
                                ((IntBuffer) args[2]).put(0, 1);
                            }
                            return null;
                        }
                        case "glGetProgramiv" -> {
                            if ((int) args[1] == GL20.GL_LINK_STATUS) {
                                ((IntBuffer) args[2]).put(0, 1);
                            }
                            return null;
                        }
                        case "glGetString" -> {
                            return "stub";
                        }
                        default -> {
                        }
                    }
                    Class<?> type = method.getReturnType();
                    if (type == int.class) {
                        return 0;
                    }
                    if (type == boolean.class) {
                        return false;
                    }
                    if (type == float.class) {
                        return 0f;
                    }
                    if (type == String.class) {
                        return "";
                    }
                    return null;
                });
    }

    /**
     * Creates the listener, resizes it to {@code width} x {@code height}, renders {@code frames}
     * frames, runs {@code duringFrames} once before the first frame (on the render thread, for
     * example to inject input), then disposes it. Any exception thrown inside is rethrown here.
     */
    static void run(ApplicationListener listener, int width, int height, int frames, Consumer<ApplicationListener> duringFrames) {
        CountDownLatch done = new CountDownLatch(1);
        Throwable[] failure = new Throwable[1];
        ApplicationListener wrapper = new ApplicationListener() {
            private int rendered;

            @Override
            public void create() {
                try {
                    GL20 gl = stubGl();
                    Gdx.gl = gl;
                    Gdx.gl20 = gl;
                    listener.create();
                    listener.resize(width, height);
                } catch (Throwable t) {
                    fail(t);
                }
            }

            @Override
            public void resize(int w, int h) {}

            @Override
            public void render() {
                if (done.getCount() == 0) {
                    return;
                }
                try {
                    if (rendered == 0) {
                        duringFrames.accept(listener);
                    }
                    listener.render();
                    if (++rendered >= frames) {
                        listener.dispose();
                        done.countDown();
                    }
                } catch (Throwable t) {
                    fail(t);
                }
            }

            private void fail(Throwable t) {
                failure[0] = t;
                done.countDown();
            }

            @Override
            public void pause() {}

            @Override
            public void resume() {}

            @Override
            public void dispose() {}
        };
        HeadlessApplication application = new HeadlessApplication(wrapper, new HeadlessApplicationConfiguration());
        try {
            if (!done.await(30, TimeUnit.SECONDS)) {
                throw new IllegalStateException("the headless run did not finish in 30 seconds");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } finally {
            application.exit();
        }
        if (failure[0] != null) {
            throw new AssertionError("headless run failed: " + failure[0], failure[0]);
        }
    }

    static void run(ApplicationListener listener, int frames) {
        run(listener, 1280, 800, frames, l -> {});
    }
}
```

**`game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.ApplicationAdapter;
import org.junit.jupiter.api.Test;

class WorldSimAppSmokeTest {

    @Test
    void theAppCreatesRendersAndDisposesWithoutAWindow() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        HeadlessHarness.run(app, 5);
        assertThat(app.options().config().seed()).isEqualTo(1);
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
}
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:compileTestJava`

Expected: FAIL at `:game:compileTestJava` with `cannot find symbol` for `LaunchOptions` and `WorldSimApp`.

- [ ] **Step 4: Implement**

**`game/src/main/java/worldsim/game/LaunchOptions.java`**

```java
package worldsim.game;

import java.nio.file.Path;
import worldsim.world.gen.WorldGenConfig;

/**
 * Parsed command-line options of the viewer.
 *
 * @param config    the world to generate and simulate
 * @param resume    true to restore the saved view state (and re-simulate to its day) on start
 * @param statePath where the view state is saved and loaded
 * @param stylePath a style file to read instead of the built-in one (and to reload on F5), or null
 * @param help      true if usage was requested instead of opening the window
 */
public record LaunchOptions(WorldGenConfig config, boolean resume, Path statePath, Path stylePath, boolean help) {

    public static final Path DEFAULT_STATE_PATH = Path.of("build", "dev", "view-state.properties");

    public static String usage() {
        return """
                Usage: worldsim [options]
                  --seed <n>      world seed (default 1)
                  --resume        restore the saved view state and continue where it left off
                  --state <file>  view state file (default build/dev/view-state.properties)
                  --style <file>  style file to use and reload with F5 (default: built-in)
                  --help          show this help""";
    }

    /** Parses the arguments; throws {@link IllegalArgumentException} with a readable message if they are invalid. */
    public static LaunchOptions parse(String[] args) {
        long seed = 1;
        boolean resume = false;
        Path state = DEFAULT_STATE_PATH;
        Path style = null;
        boolean help = false;
        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            switch (option) {
                case "--help", "-h" -> help = true;
                case "--resume" -> resume = true;
                case "--seed" -> seed = parseLong(option, valueAfter(args, ++i, option));
                case "--state" -> state = Path.of(valueAfter(args, ++i, option));
                case "--style" -> style = Path.of(valueAfter(args, ++i, option));
                default -> throw new IllegalArgumentException("unknown option: " + option);
            }
        }
        return new LaunchOptions(WorldGenConfig.defaults(seed), resume, state, style, help);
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
}
```

**`game/src/main/java/worldsim/game/WorldSimApp.java`**

```java
package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.utils.ScreenUtils;

/** The viewer application. For now it only clears the window; later tasks add the map and panels. */
public final class WorldSimApp extends ApplicationAdapter {

    private final LaunchOptions options;

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void render() {
        ScreenUtils.clear(0.08f, 0.10f, 0.16f, 1f);
    }
}
```

**`desktop/src/main/java/worldsim/desktop/Main.java`**

```java
package worldsim.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import worldsim.game.LaunchOptions;
import worldsim.game.WorldSimApp;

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
            System.out.println(LaunchOptions.usage());
            return;
        }
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("WorldSim");
        config.setWindowedMode(1280, 800);
        config.useVsync(true);
        config.setForegroundFPS(60);
        new Lwjgl3Application(new WorldSimApp(options), config);
    }
}
```

- [ ] **Step 5: Run the whole build**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 4 `LaunchOptionsTest` and 2 `WorldSimAppSmokeTest` tests `PASSED`; 199 tests `PASSED` in total (core 176, tools 17, game 6), none failed or skipped, no compiler warnings.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run --args="--help"`

Expected: the usage text (`Usage: worldsim [options]` and the five options) and no window.

- [ ] **Step 6: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add settings.gradle gradle.properties game desktop
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the game and desktop modules with an empty window"
```

- [ ] **Step 7: Checkpoint 1 (the user runs it)**

Ask the user to run `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run` and report what they see. Expected: a 1280 by 800 window titled "WorldSim" with a dark blue background; closing it ends the command with `BUILD SUCCESSFUL`. Ask one question: Done or Not done. If Not done, stop and debug before any other task (the platform setup is the foundation of everything below). On Done: `git -C /Users/mullaguri.thanuj/projects/worldsim push origin main`.

---

### Task 2: Snapshots

**Files:**
- Modify: `core/src/main/java/worldsim/sim/SimClock.java` (adds the static `describe(long day)`; the instance `describe()` now calls it)
- Create: `core/src/main/java/worldsim/sim/CampSnapshot.java`, `core/src/main/java/worldsim/sim/Snapshot.java`
- Test: `core/src/test/java/worldsim/sim/SnapshotTest.java`

**Interfaces:**
- Consumes: `Simulation.create(World)`, `Simulation.camps()`, `Simulation.clock()`, and the `Camp` accessors from M2; `World.settlement(int)` and `World.province(int)`.
- Produces: `SimClock.describe(long day)` giving `"year 2, month 3, day 15"` (1-based). `record CampSnapshot(int settlementId, String name, int provinceId, int population, int households, double happiness, double approval, double foodStored, double foodSatisfaction, long births, long deaths)`. `record Snapshot(long day, List<CampSnapshot> camps)` (list is copied and immutable) with `static Snapshot of(Simulation)`, `int totalPopulation()`, `String date()` and `Optional<CampSnapshot> campInProvince(int provinceId)`.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/sim/SnapshotTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SnapshotTest {

    private static Simulation simulation() {
        return Simulation.create(TestWorlds.small());
    }

    @Test
    void summarisesEveryCampOnDayZero() {
        Simulation simulation = simulation();
        Snapshot snapshot = Snapshot.of(simulation);
        assertThat(snapshot.day()).isZero();
        assertThat(snapshot.camps()).hasSize(simulation.camps().size());
        for (int i = 0; i < snapshot.camps().size(); i++) {
            Camp camp = simulation.camps().get(i);
            CampSnapshot summary = snapshot.camps().get(i);
            assertThat(summary.settlementId()).isEqualTo(camp.settlementId());
            assertThat(summary.name()).isEqualTo(camp.name());
            assertThat(summary.provinceId()).isEqualTo(camp.provinceId());
            assertThat(summary.population()).isEqualTo(Simulation.FOUNDING_POPULATION);
            assertThat(summary.households()).isEqualTo(camp.population().households().size());
            assertThat(summary.foodStored()).isEqualTo(camp.stockpile().foodValue());
            assertThat(summary.happiness()).isBetween(0.0, 1.0);
            assertThat(summary.approval()).isBetween(0.0, 1.0);
            assertThat(summary.births()).isZero();
            assertThat(summary.deaths()).isZero();
        }
    }

    @Test
    void followsTheSimulationAsItRuns() {
        Simulation simulation = simulation();
        simulation.runDays(100);
        Snapshot snapshot = Snapshot.of(simulation);
        assertThat(snapshot.day()).isEqualTo(100);
        assertThat(snapshot.date()).isEqualTo("year 1, month 4, day 11");
        for (int i = 0; i < snapshot.camps().size(); i++) {
            Camp camp = simulation.camps().get(i);
            assertThat(snapshot.camps().get(i).population()).isEqualTo(camp.population().size());
            assertThat(snapshot.camps().get(i).births()).isEqualTo(camp.ledger().totalBirths());
            assertThat(snapshot.camps().get(i).foodSatisfaction()).isEqualTo(camp.foodSatisfaction());
        }
    }

    @Test
    void totalPopulationAddsTheCamps() {
        Snapshot snapshot = Snapshot.of(simulation());
        assertThat(snapshot.totalPopulation()).isEqualTo(snapshot.camps().size() * Simulation.FOUNDING_POPULATION);
    }

    @Test
    void findsTheCampOfAProvince() {
        Snapshot snapshot = Snapshot.of(simulation());
        CampSnapshot first = snapshot.camps().get(0);
        assertThat(snapshot.campInProvince(first.provinceId())).contains(first);
        assertThat(snapshot.campInProvince(-1)).isEmpty();
    }

    @Test
    void aSnapshotIsNotAffectedByLaterSteps() {
        Simulation simulation = simulation();
        Snapshot before = Snapshot.of(simulation);
        simulation.runDays(200);
        assertThat(before.day()).isZero();
        assertThat(before.camps().get(0).population()).isEqualTo(Simulation.FOUNDING_POPULATION);
    }

    @Test
    void theCampListCannotBeChanged() {
        List<CampSnapshot> source = new ArrayList<>(Snapshot.of(simulation()).camps());
        Snapshot snapshot = new Snapshot(0, source);
        source.clear();
        assertThat(snapshot.camps()).isNotEmpty();
        assertThatThrownBy(() -> snapshot.camps().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void theDateOfADayNumberIsReadable() {
        assertThat(SimClock.describe(0)).isEqualTo("year 1, month 1, day 1");
        assertThat(SimClock.describe(360)).isEqualTo("year 2, month 1, day 1");
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.SnapshotTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Snapshot` and `CampSnapshot`.

- [ ] **Step 3: Implement**

Replace `SimClock.java` (the only change is the new static `describe(long)`):

**`core/src/main/java/worldsim/sim/SimClock.java`**

```java
package worldsim.sim;

/** The game calendar: 1 tick is 1 day, 30 days make a month, 12 months make a 360-day year. */
public final class SimClock {

    public static final int DAYS_PER_MONTH = 30;
    public static final int MONTHS_PER_YEAR = 12;
    public static final int DAYS_PER_YEAR = DAYS_PER_MONTH * MONTHS_PER_YEAR;

    private long day;

    /** The current 0-based day number. */
    public long day() {
        return day;
    }

    public void advance() {
        day++;
    }

    /** 0-based year of the given day. */
    public static int year(long day) {
        return (int) Math.floorDiv(day, (long) DAYS_PER_YEAR);
    }

    /** 0-based month within the year, 0 to 11. */
    public static int monthOfYear(long day) {
        return (int) (Math.floorMod(day, (long) DAYS_PER_YEAR) / DAYS_PER_MONTH);
    }

    /** 0-based day within the month, 0 to 29. */
    public static int dayOfMonth(long day) {
        return (int) (Math.floorMod(day, (long) DAYS_PER_MONTH));
    }

    /** True if the given day is the last day of a year. */
    public static boolean isYearEnd(long day) {
        return Math.floorMod(day + 1, (long) DAYS_PER_YEAR) == 0;
    }

    /** Whole years lived by someone born on {@code birthDay}, as of {@code today}. */
    public static int ageYears(long birthDay, long today) {
        return (int) Math.floorDiv(today - birthDay, (long) DAYS_PER_YEAR);
    }

    /** A readable date such as "year 2, month 3, day 15" (1-based). */
    public String describe() {
        return describe(day);
    }

    /** The readable date of a day number, as in {@link #describe()}. */
    public static String describe(long day) {
        return "year " + (year(day) + 1) + ", month " + (monthOfYear(day) + 1) + ", day " + (dayOfMonth(day) + 1);
    }
}
```

**`core/src/main/java/worldsim/sim/CampSnapshot.java`**

```java
package worldsim.sim;

/**
 * An immutable summary of one camp on one day, for display.
 *
 * @param settlementId   the founding settlement the camp belongs to
 * @param name           the camp's name
 * @param provinceId     the province it lives in
 * @param population     people alive
 * @param households     households
 * @param happiness      mean happiness in [0, 1]
 * @param approval       mean approval of the ruler in [0, 1]
 * @param foodStored     food units in the stockpile
 * @param foodSatisfaction share of yesterday's food demand that was met, in [0, 1]
 * @param births         births since the camp began
 * @param deaths         deaths since the camp began
 */
public record CampSnapshot(
        int settlementId,
        String name,
        int provinceId,
        int population,
        int households,
        double happiness,
        double approval,
        double foodStored,
        double foodSatisfaction,
        long births,
        long deaths) {}
```

**`core/src/main/java/worldsim/sim/Snapshot.java`**

```java
package worldsim.sim;

import java.util.List;
import java.util.Optional;

/**
 * An immutable picture of the simulation on one day. The simulation thread publishes one after
 * each step; readers (the window) use it without ever touching live simulation state.
 *
 * @param day   the number of days simulated so far (the clock's day)
 * @param camps one summary per camp, in settlement order
 */
public record Snapshot(long day, List<CampSnapshot> camps) {

    public Snapshot {
        camps = List.copyOf(camps);
    }

    /** Summarises the simulation as it is now. Call only from the thread that steps it. */
    public static Snapshot of(Simulation simulation) {
        long day = simulation.clock().day();
        return new Snapshot(day, simulation.camps().stream().map(camp -> campSnapshot(camp, day)).toList());
    }

    private static CampSnapshot campSnapshot(Camp camp, long day) {
        PopulationStats stats = PopulationStats.of(camp.population(), day);
        return new CampSnapshot(
                camp.settlementId(),
                camp.name(),
                camp.provinceId(),
                stats.population(),
                stats.households(),
                stats.meanHappiness(),
                stats.meanApproval(),
                camp.stockpile().foodValue(),
                camp.foodSatisfaction(),
                camp.ledger().totalBirths(),
                camp.ledger().totalDeaths());
    }

    public int totalPopulation() {
        return camps.stream().mapToInt(CampSnapshot::population).sum();
    }

    /** A readable date such as "year 2, month 3, day 15". */
    public String date() {
        return SimClock.describe(day);
    }

    /** The camp living in the province, if there is one. */
    public Optional<CampSnapshot> campInProvince(int provinceId) {
        return camps.stream().filter(camp -> camp.provinceId() == provinceId).findFirst();
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test`

Expected: `BUILD SUCCESSFUL`; 7 `SnapshotTest` tests `PASSED` and all earlier core tests still pass (core 183 in total).

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add immutable snapshots of the simulation"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 3: Speed, pacing and the simulation runner

**Files:**
- Create: `core/src/main/java/worldsim/sim/Speed.java`, `core/src/main/java/worldsim/sim/Pacer.java`, `core/src/main/java/worldsim/sim/SimulationRunner.java`
- Test: `core/src/test/java/worldsim/sim/PacerTest.java`, `core/src/test/java/worldsim/sim/SimulationRunnerTest.java`

**Interfaces:**
- Consumes: `Simulation.step()`, `Snapshot.of(Simulation)` (Task 2).
- Produces: `enum Speed { X1, X2, X5, MAX }` with `int daysPerSecond()` (0 for MAX) and `boolean isMax()`. `Pacer` with `int daysDue(Speed, long nowNanos)` (the first call returns 0; fractions carry over; never more than `MAX_BATCH` = 20; throws for MAX) and `reset()`. `SimulationRunner(Simulation)`: starts paused at X1; `snapshot()` (any thread), `speed()`, `setSpeed(Speed)`, `isPaused()`, `setPaused(boolean)`, `advanceDays(long)` (calling thread, only before `start()`), `start()` and `stop()` (idempotent; the thread steps for at most 8 ms at MAX before publishing).

- [ ] **Step 1: Write the failing tests**

**`core/src/test/java/worldsim/sim/PacerTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PacerTest {

    private static final long SECOND = 1_000_000_000L;

    @Test
    void theFirstCallOnlyStartsTheClock() {
        Pacer pacer = new Pacer();
        assertThat(pacer.daysDue(Speed.X1, 5 * SECOND)).isZero();
    }

    @Test
    void oneDayPerSecondAtOneTimesSpeed() {
        Pacer pacer = new Pacer();
        pacer.daysDue(Speed.X1, 0);
        assertThat(pacer.daysDue(Speed.X1, SECOND)).isEqualTo(1);
        assertThat(pacer.daysDue(Speed.X1, 3 * SECOND)).isEqualTo(2);
    }

    @Test
    void fastSpeedsStepMoreDaysPerSecond() {
        Pacer two = new Pacer();
        two.daysDue(Speed.X2, 0);
        assertThat(two.daysDue(Speed.X2, SECOND)).isEqualTo(2);
        Pacer five = new Pacer();
        five.daysDue(Speed.X5, 0);
        assertThat(five.daysDue(Speed.X5, 2 * SECOND)).isEqualTo(10);
    }

    @Test
    void fractionsAreKeptSoSlowSpeedsAverageOut() {
        Pacer pacer = new Pacer();
        pacer.daysDue(Speed.X1, 0);
        int total = 0;
        for (int i = 1; i <= 10; i++) {
            total += pacer.daysDue(Speed.X1, i * SECOND / 4);
        }
        assertThat(total).isEqualTo(2); // 2.5 seconds elapsed: two whole days, half a day carried
    }

    @Test
    void aLongStallIsCappedInsteadOfReplayed() {
        Pacer pacer = new Pacer();
        pacer.daysDue(Speed.X1, 0);
        assertThat(pacer.daysDue(Speed.X1, 3600 * SECOND)).isEqualTo(Pacer.MAX_BATCH);
        assertThat(pacer.daysDue(Speed.X1, 3600 * SECOND)).isZero();
    }

    @Test
    void resetForgetsTheTimeAndTheFractions() {
        Pacer pacer = new Pacer();
        pacer.daysDue(Speed.X1, 0);
        pacer.daysDue(Speed.X1, SECOND / 2);
        pacer.reset();
        assertThat(pacer.daysDue(Speed.X1, 100 * SECOND)).isZero();
        assertThat(pacer.daysDue(Speed.X1, 100 * SECOND + SECOND / 2)).isZero();
    }

    @Test
    void maxSpeedIsNotPaced() {
        assertThatThrownBy(() -> new Pacer().daysDue(Speed.MAX, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(Speed.MAX.isMax()).isTrue();
        assertThat(Speed.X5.daysPerSecond()).isEqualTo(5);
    }
}
```

**`core/src/test/java/worldsim/sim/SimulationRunnerTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import worldsim.world.World;

class SimulationRunnerTest {

    private static final World WORLD = TestWorlds.small();

    private static Simulation fresh() {
        return Simulation.create(WORLD);
    }

    private static Snapshot after(long days) {
        Simulation simulation = fresh();
        simulation.runDays((int) days);
        return Snapshot.of(simulation);
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(5);
        }
    }

    @Test
    void startsPausedAtOneTimesWithTheInitialSnapshot() {
        SimulationRunner runner = new SimulationRunner(fresh());
        assertThat(runner.isPaused()).isTrue();
        assertThat(runner.speed()).isEqualTo(Speed.X1);
        assertThat(runner.snapshot()).isEqualTo(after(0));
    }

    @Test
    void advanceDaysStepsOnTheCallingThreadAndPublishesTheResult() {
        SimulationRunner runner = new SimulationRunner(fresh());
        runner.advanceDays(45);
        assertThat(runner.snapshot()).isEqualTo(after(45));
    }

    @Test
    void aPausedRunnerDoesNotAdvance() throws InterruptedException {
        SimulationRunner runner = new SimulationRunner(fresh());
        runner.setSpeed(Speed.MAX);
        runner.start();
        try {
            Thread.sleep(150);
            assertThat(runner.snapshot().day()).isZero();
        } finally {
            runner.stop();
        }
    }

    @Test
    void atMaxSpeedItRunsAndEverySnapshotMatchesTheSimulationOnThatDay() throws InterruptedException {
        SimulationRunner runner = new SimulationRunner(fresh());
        runner.setSpeed(Speed.MAX);
        runner.setPaused(false);
        runner.start();
        try {
            waitUntil(() -> runner.snapshot().day() >= 60);
            runner.setPaused(true);
            Thread.sleep(50);
            Snapshot paused = runner.snapshot();
            assertThat(paused).isEqualTo(after(paused.day()));
            Thread.sleep(100);
            assertThat(runner.snapshot().day()).isEqualTo(paused.day());
        } finally {
            runner.stop();
        }
    }

    @Test
    void resumingAfterAdvanceDaysContinuesFromThatDay() throws InterruptedException {
        SimulationRunner runner = new SimulationRunner(fresh());
        runner.advanceDays(30);
        runner.setSpeed(Speed.MAX);
        runner.setPaused(false);
        runner.start();
        try {
            waitUntil(() -> runner.snapshot().day() >= 90);
        } finally {
            runner.stop();
        }
        Snapshot last = runner.snapshot();
        assertThat(last).isEqualTo(after(last.day()));
    }

    @Test
    void startTwiceFailsAndStopIsSafeToRepeat() {
        SimulationRunner runner = new SimulationRunner(fresh());
        runner.start();
        assertThatThrownBy(runner::start).isInstanceOf(IllegalStateException.class);
        runner.stop();
        runner.stop();
        assertThatThrownBy(() -> runner.advanceDays(1)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void stoppingABusyRunnerReturns() throws InterruptedException {
        SimulationRunner runner = new SimulationRunner(fresh());
        runner.setSpeed(Speed.MAX);
        runner.setPaused(false);
        runner.start();
        Thread.sleep(50);
        long started = System.nanoTime();
        runner.stop();
        assertThat(System.nanoTime() - started).isLessThan(1_500_000_000L);
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.PacerTest' --tests 'worldsim.sim.SimulationRunnerTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Speed`, `Pacer` and `SimulationRunner`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/sim/Speed.java`**

```java
package worldsim.sim;

/** How fast the simulation runs when it is not paused: days of simulated time per real second. */
public enum Speed {
    X1(1),
    X2(2),
    X5(5),
    /** As fast as the simulation can step. */
    MAX(0);

    private final int daysPerSecond;

    Speed(int daysPerSecond) {
        this.daysPerSecond = daysPerSecond;
    }

    /** Days per real second; 0 for {@link #MAX}, which is not paced. */
    public int daysPerSecond() {
        return daysPerSecond;
    }

    public boolean isMax() {
        return this == MAX;
    }
}
```

**`core/src/main/java/worldsim/sim/Pacer.java`**

```java
package worldsim.sim;

/**
 * Turns real elapsed time into whole days of simulated time at a fixed speed. It keeps the
 * fractions, so slow speeds average out exactly, and it never asks for a burst of more than
 * {@link #MAX_BATCH} days (after a stall, the lost days are dropped instead of replayed).
 */
public final class Pacer {

    static final int MAX_BATCH = 20;
    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    private boolean started;
    private long lastNanos;
    private double carryDays;

    /** Days to step now. The first call only records the time and returns 0. Not valid for {@link Speed#MAX}. */
    public int daysDue(Speed speed, long nowNanos) {
        if (speed.isMax()) {
            throw new IllegalArgumentException("MAX speed is not paced");
        }
        if (!started) {
            started = true;
            lastNanos = nowNanos;
            return 0;
        }
        carryDays += (nowNanos - lastNanos) / NANOS_PER_SECOND * speed.daysPerSecond();
        lastNanos = nowNanos;
        int whole = (int) carryDays;
        carryDays -= whole;
        return Math.min(whole, MAX_BATCH);
    }

    /** Forgets the time and the fractions, for example after a pause. */
    public void reset() {
        started = false;
        carryDays = 0;
    }
}
```

**`core/src/main/java/worldsim/sim/SimulationRunner.java`**

```java
package worldsim.sim;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Runs a {@link Simulation} on its own thread at a chosen speed and publishes an immutable
 * {@link Snapshot} after every batch of steps. The simulation is touched only by the runner's
 * thread once {@link #start()} has been called (before that, only by {@link #advanceDays}).
 * Readers call {@link #snapshot()} from any thread.
 */
public final class SimulationRunner {

    /** At MAX speed the runner steps for about this long, then publishes and checks for commands. */
    static final long MAX_SLICE_NANOS = 8_000_000L;
    private static final long IDLE_SLEEP_MILLIS = 5;
    private static final long JOIN_MILLIS = 2_000;

    private final Simulation simulation;
    private final AtomicReference<Snapshot> latest;
    private final Pacer pacer = new Pacer();
    private volatile Speed speed = Speed.X1;
    private volatile boolean paused = true;
    private volatile boolean stopRequested;
    private Thread thread;

    /** Wraps the simulation, which starts paused at 1x. The initial snapshot is available at once. */
    public SimulationRunner(Simulation simulation) {
        this.simulation = simulation;
        this.latest = new AtomicReference<>(Snapshot.of(simulation));
    }

    public Snapshot snapshot() {
        return latest.get();
    }

    public Speed speed() {
        return speed;
    }

    public void setSpeed(Speed speed) {
        this.speed = speed;
    }

    public boolean isPaused() {
        return paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    /**
     * Steps the simulation on the calling thread and publishes once. Use it before {@link #start()},
     * for example to bring a new simulation to a saved day.
     */
    public void advanceDays(long days) {
        if (thread != null) {
            throw new IllegalStateException("the runner thread is already running");
        }
        for (long i = 0; i < days; i++) {
            simulation.step();
        }
        latest.set(Snapshot.of(simulation));
    }

    /** Starts the runner thread. */
    public synchronized void start() {
        if (thread != null) {
            throw new IllegalStateException("already started");
        }
        thread = new Thread(this::loop, "sim-runner");
        thread.setDaemon(true);
        thread.start();
    }

    /** Stops the runner thread and waits for it. Safe to call more than once. */
    public synchronized void stop() {
        stopRequested = true;
        if (thread != null) {
            try {
                thread.join(JOIN_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void loop() {
        while (!stopRequested) {
            if (paused) {
                pacer.reset();
                sleep();
                continue;
            }
            Speed current = speed;
            if (current.isMax()) {
                long end = System.nanoTime() + MAX_SLICE_NANOS;
                do {
                    simulation.step();
                } while (System.nanoTime() < end && !stopRequested && !paused);
                latest.set(Snapshot.of(simulation));
                continue;
            }
            int due = pacer.daysDue(current, System.nanoTime());
            if (due > 0) {
                for (int i = 0; i < due; i++) {
                    simulation.step();
                }
                latest.set(Snapshot.of(simulation));
            }
            sleep();
        }
    }

    private static void sleep() {
        try {
            Thread.sleep(IDLE_SLEEP_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test`

Expected: `BUILD SUCCESSFUL`; 7 `PacerTest` and 7 `SimulationRunnerTest` tests `PASSED`, including the runner-matches-direct-stepping determinism test; core 197 in total.

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add speeds, pacing and the simulation runner"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 4: Hex layout and camera model

**Files:**
- Create: `game/src/main/java/worldsim/game/HexLayout.java`, `game/src/main/java/worldsim/game/CameraModel.java`
- Test: `game/src/test/java/worldsim/game/HexLayoutTest.java`, `game/src/test/java/worldsim/game/CameraModelTest.java`

**Interfaces:**
- Consumes: `HexGrid` (`width()`, `height()`, `coord(int)`, `index(HexCoord)`) from M1.
- Produces: `HexLayout(HexGrid grid, double size)`: pointy-top hexes, odd rows shifted right, world y pointing up with row 0 at the top; `size()`, `hexWidth()`, `worldWidth()`, `worldHeight()`, `centerX(int tile)`, `centerY(int tile)`, `cornerOffsetX(int k)`, `cornerOffsetY(int k)` (k = 0 to 5, from the upper right corner clockwise), `int tileAt(double x, double y)` (-1 outside the map). `CameraModel(double worldWidth, double worldHeight, int viewWidth, int viewHeight)`: `fitZoom()`, `centerX()`, `centerY()`, `zoom()`, `viewWidth()`, `viewHeight()`, `resize(int, int)`, `set(double centerX, double centerY, double zoom)`, `worldX(double screenX)`, `worldY(double screenY)`, `panByPixels(double dx, double dy)`, `zoomAt(double screenX, double screenY, double factor)`. Screen y points down, world y points up; the view is clamped to the world and the point under the pointer stays put while zooming.

- [ ] **Step 1: Write the failing tests**

**`game/src/test/java/worldsim/game/HexLayoutTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import worldsim.world.HexGrid;

class HexLayoutTest {

    private static final HexGrid GRID = new HexGrid(12, 9);
    private static final HexLayout LAYOUT = new HexLayout(GRID, 2.0);

    @Test
    void everyTileCentreMapsBackToItsTile() {
        for (int tile = 0; tile < GRID.size(); tile++) {
            assertThat(LAYOUT.tileAt(LAYOUT.centerX(tile), LAYOUT.centerY(tile))).as("tile %d", tile).isEqualTo(tile);
        }
    }

    @Test
    void pointsNearACentreStillMapToThatTile() {
        for (int tile = 0; tile < GRID.size(); tile++) {
            for (int k = 0; k < 6; k++) {
                double x = LAYOUT.centerX(tile) + 0.85 * LAYOUT.cornerOffsetX(k) * 0.8;
                double y = LAYOUT.centerY(tile) + 0.85 * LAYOUT.cornerOffsetY(k) * 0.8;
                assertThat(LAYOUT.tileAt(x, y)).as("tile %d corner %d", tile, k).isEqualTo(tile);
            }
        }
    }

    @Test
    void neighboursAreOneHexWidthApartAndRowsAreOneAndAHalfSizesApart() {
        int a = GRID.index(3, 4);
        int east = GRID.index(4, 4);
        assertThat(LAYOUT.centerX(east) - LAYOUT.centerX(a)).isCloseTo(LAYOUT.hexWidth(), within(1e-9));
        assertThat(LAYOUT.centerY(a) - LAYOUT.centerY(GRID.index(3, 5))).isCloseTo(1.5 * LAYOUT.size(), within(1e-9));
    }

    @Test
    void oddRowsAreShiftedHalfAHexToTheRight() {
        int even = GRID.index(3, 4);
        int odd = GRID.index(3, 5);
        assertThat(LAYOUT.centerX(odd) - LAYOUT.centerX(even)).isCloseTo(LAYOUT.hexWidth() / 2, within(1e-9));
    }

    @Test
    void rowZeroIsAtTheTop() {
        assertThat(LAYOUT.centerY(GRID.index(0, 0))).isGreaterThan(LAYOUT.centerY(GRID.index(0, 8)));
        assertThat(LAYOUT.centerY(GRID.index(0, 0))).isCloseTo(LAYOUT.worldHeight() - LAYOUT.size(), within(1e-9));
        assertThat(LAYOUT.centerY(GRID.index(0, 8))).isCloseTo(LAYOUT.size(), within(1e-9));
    }

    @Test
    void pointsOutsideTheMapGiveMinusOne() {
        assertThat(LAYOUT.tileAt(-5, 5)).isEqualTo(-1);
        assertThat(LAYOUT.tileAt(5, -5)).isEqualTo(-1);
        assertThat(LAYOUT.tileAt(LAYOUT.worldWidth() + 5, 5)).isEqualTo(-1);
        assertThat(LAYOUT.tileAt(5, LAYOUT.worldHeight() + 5)).isEqualTo(-1);
    }

    @Test
    void theWorldIsLargeEnoughToHoldEveryHex() {
        for (int tile = 0; tile < GRID.size(); tile++) {
            for (int k = 0; k < 6; k++) {
                assertThat(LAYOUT.centerX(tile) + LAYOUT.cornerOffsetX(k)).isBetween(-1e-9, LAYOUT.worldWidth() + 1e-9);
                assertThat(LAYOUT.centerY(tile) + LAYOUT.cornerOffsetY(k)).isBetween(-1e-9, LAYOUT.worldHeight() + 1e-9);
            }
        }
    }

    @Test
    void aNonPositiveSizeIsRejected() {
        assertThatThrownBy(() -> new HexLayout(GRID, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
```

**`game/src/test/java/worldsim/game/CameraModelTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class CameraModelTest {

    private static CameraModel camera() {
        return new CameraModel(400, 200, 800, 600);
    }

    @Test
    void startsFittingTheWholeWorldCentred() {
        CameraModel camera = camera();
        assertThat(camera.zoom()).isCloseTo(camera.fitZoom(), within(1e-12));
        assertThat(camera.centerX()).isEqualTo(200);
        assertThat(camera.centerY()).isEqualTo(100);
        assertThat(camera.worldX(0)).isLessThan(0);
        assertThat(camera.worldX(800)).isGreaterThan(400);
    }

    @Test
    void screenAndWorldPointsRoundTrip() {
        CameraModel camera = camera();
        camera.set(150, 90, 6.0);
        assertThat(camera.worldX(400)).isCloseTo(camera.centerX(), within(1e-9));
        assertThat(camera.worldY(300)).isCloseTo(camera.centerY(), within(1e-9));
        assertThat(camera.worldX(500) - camera.worldX(400)).isCloseTo(100 / 6.0, within(1e-9));
        assertThat(camera.worldY(200) - camera.worldY(300)).isCloseTo(100 / 6.0, within(1e-9));
    }

    @Test
    void zoomingKeepsThePointUnderTheCursorFixed() {
        CameraModel camera = camera();
        camera.set(200, 100, 4.0);
        double wx = camera.worldX(250);
        double wy = camera.worldY(420);
        camera.zoomAt(250, 420, 1.5);
        assertThat(camera.zoom()).isCloseTo(6.0, within(1e-9));
        assertThat(camera.worldX(250)).isCloseTo(wx, within(1e-9));
        assertThat(camera.worldY(420)).isCloseTo(wy, within(1e-9));
    }

    @Test
    void zoomIsLimitedBetweenFitAndTheMaximum() {
        CameraModel camera = camera();
        camera.zoomAt(400, 300, 0.001);
        assertThat(camera.zoom()).isCloseTo(camera.fitZoom(), within(1e-12));
        camera.zoomAt(400, 300, 1e9);
        assertThat(camera.zoom()).isEqualTo(80.0);
    }

    @Test
    void draggingMovesTheContentWithThePointer() {
        CameraModel camera = camera();
        camera.set(200, 100, 6.0);
        camera.panByPixels(60, -30);
        assertThat(camera.centerX()).isCloseTo(200 - 10, within(1e-9));
        assertThat(camera.centerY()).isCloseTo(100 - 5, within(1e-9));
    }

    @Test
    void theViewNeverLeavesTheWorld() {
        CameraModel camera = camera();
        camera.set(200, 100, 6.0);
        camera.panByPixels(100000, 100000);
        assertThat(camera.worldX(0)).isGreaterThanOrEqualTo(-1e-9);
        assertThat(camera.worldY(0)).isLessThanOrEqualTo(200 + 1e-9);
        camera.panByPixels(-1000000, -1000000);
        assertThat(camera.worldX(800)).isLessThanOrEqualTo(400 + 1e-9);
        assertThat(camera.worldY(600)).isGreaterThanOrEqualTo(-1e-9);
    }

    @Test
    void resizingKeepsTheViewInsideTheWorld() {
        CameraModel camera = camera();
        camera.set(380, 190, 6.0);
        camera.resize(1600, 1200);
        assertThat(camera.worldX(1600)).isLessThanOrEqualTo(400 + 1e-9);
        assertThat(camera.viewWidth()).isEqualTo(1600);
        assertThat(camera.zoom()).isGreaterThanOrEqualTo(camera.fitZoom());
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:compileTestJava`

Expected: FAIL with `cannot find symbol` for `HexLayout` and `CameraModel`.

- [ ] **Step 3: Implement**

**`game/src/main/java/worldsim/game/HexLayout.java`**

```java
package worldsim.game;

import worldsim.world.HexGrid;

/**
 * Where hexes are in the world as the viewer draws it: pointy-top hexes, odd rows shifted half a
 * hex to the right (as in {@link HexGrid}), row 0 at the top. World units are such that a hex's
 * corner is {@code size} from its centre; the world spans x from 0 to {@link #worldWidth()} and y
 * from 0 (bottom) to {@link #worldHeight()} (top), with y pointing up as in libGDX.
 */
public final class HexLayout {

    private static final double SQRT3 = Math.sqrt(3.0);

    private final HexGrid grid;
    private final double size;

    public HexLayout(HexGrid grid, double size) {
        if (size <= 0) {
            throw new IllegalArgumentException("size must be positive, was " + size);
        }
        this.grid = grid;
        this.size = size;
    }

    public double size() {
        return size;
    }

    /** Width of one hex, flat side to flat side. */
    public double hexWidth() {
        return SQRT3 * size;
    }

    public double worldWidth() {
        return hexWidth() * (grid.width() + 0.5);
    }

    public double worldHeight() {
        return 1.5 * size * (grid.height() - 1) + 2 * size;
    }

    public double centerX(int tile) {
        return hexWidth() * (grid.col(tile) + 0.5 * (grid.row(tile) & 1) + 0.5);
    }

    public double centerY(int tile) {
        return 1.5 * size * (grid.height() - 1 - grid.row(tile)) + size;
    }

    /** X offset from a hex's centre to its corner {@code k} (0 to 5, counter-clockwise from the upper right). */
    public double cornerOffsetX(int k) {
        return size * Math.cos(Math.toRadians(30 + 60 * k));
    }

    /** Y offset from a hex's centre to its corner {@code k}, y up. */
    public double cornerOffsetY(int k) {
        return size * Math.sin(Math.toRadians(30 + 60 * k));
    }

    /** The tile under a world point, or -1 if the point is outside the map. */
    public int tileAt(double x, double y) {
        double px = x - hexWidth() / 2;
        double py = (worldHeight() - y) - size;
        double q = (SQRT3 / 3 * px - py / 3) / size;
        double r = (2.0 / 3 * py) / size;
        double cubeX = q;
        double cubeZ = r;
        double cubeY = -cubeX - cubeZ;
        long rx = Math.round(cubeX);
        long ry = Math.round(cubeY);
        long rz = Math.round(cubeZ);
        double dx = Math.abs(rx - cubeX);
        double dy = Math.abs(ry - cubeY);
        double dz = Math.abs(rz - cubeZ);
        if (dx > dy && dx > dz) {
            rx = -ry - rz;
        } else if (dy > dz) {
            ry = -rx - rz;
        } else {
            rz = -rx - ry;
        }
        long row = rz;
        long col = rx + (rz - (rz & 1)) / 2;
        if (col < 0 || col >= grid.width() || row < 0 || row >= grid.height()) {
            return -1;
        }
        return grid.index((int) col, (int) row);
    }
}
```

**`game/src/main/java/worldsim/game/CameraModel.java`**

```java
package worldsim.game;

/**
 * The map camera as plain numbers: a world point at the centre of the view and a zoom in pixels
 * per world unit. Screen coordinates have y pointing down (as libGDX input does); world y points
 * up. The view never leaves the world: if the world is smaller than the view in one direction,
 * it is centred in that direction.
 */
public final class CameraModel {

    private static final double MAX_ZOOM = 80.0;
    private static final double FIT_SLACK = 0.95;

    private final double worldWidth;
    private final double worldHeight;
    private int viewWidth;
    private int viewHeight;
    private double centerX;
    private double centerY;
    private double zoom;

    public CameraModel(double worldWidth, double worldHeight, int viewWidth, int viewHeight) {
        this.worldWidth = worldWidth;
        this.worldHeight = worldHeight;
        this.viewWidth = viewWidth;
        this.viewHeight = viewHeight;
        this.centerX = worldWidth / 2;
        this.centerY = worldHeight / 2;
        this.zoom = fitZoom();
        clamp();
    }

    /** The zoom at which the whole world just fits in the view. */
    public double fitZoom() {
        return FIT_SLACK * Math.min(viewWidth / worldWidth, viewHeight / worldHeight);
    }

    public double centerX() {
        return centerX;
    }

    public double centerY() {
        return centerY;
    }

    /** Pixels per world unit. */
    public double zoom() {
        return zoom;
    }

    public int viewWidth() {
        return viewWidth;
    }

    public int viewHeight() {
        return viewHeight;
    }

    public void resize(int viewWidth, int viewHeight) {
        this.viewWidth = viewWidth;
        this.viewHeight = viewHeight;
        clamp();
    }

    public void set(double centerX, double centerY, double zoom) {
        this.centerX = centerX;
        this.centerY = centerY;
        this.zoom = Math.max(fitZoom(), Math.min(MAX_ZOOM, zoom));
        clamp();
    }

    /** The world x under a screen x. */
    public double worldX(double screenX) {
        return centerX + (screenX - viewWidth / 2.0) / zoom;
    }

    /** The world y under a screen y (screen y points down). */
    public double worldY(double screenY) {
        return centerY - (screenY - viewHeight / 2.0) / zoom;
    }

    /** Drags the map by a screen movement: the content follows the pointer. */
    public void panByPixels(double dx, double dy) {
        centerX -= dx / zoom;
        centerY += dy / zoom;
        clamp();
    }

    /** Multiplies the zoom by {@code factor}, keeping the world point under the screen position fixed. */
    public void zoomAt(double screenX, double screenY, double factor) {
        double anchorX = worldX(screenX);
        double anchorY = worldY(screenY);
        zoom = Math.max(fitZoom(), Math.min(MAX_ZOOM, zoom * factor));
        centerX = anchorX - (screenX - viewWidth / 2.0) / zoom;
        centerY = anchorY + (screenY - viewHeight / 2.0) / zoom;
        clamp();
    }

    private void clamp() {
        zoom = Math.max(fitZoom(), Math.min(MAX_ZOOM, zoom));
        double halfWidth = viewWidth / (2 * zoom);
        double halfHeight = viewHeight / (2 * zoom);
        centerX = worldWidth <= 2 * halfWidth ? worldWidth / 2 : Math.max(halfWidth, Math.min(worldWidth - halfWidth, centerX));
        centerY = worldHeight <= 2 * halfHeight ? worldHeight / 2 : Math.max(halfHeight, Math.min(worldHeight - halfHeight, centerY));
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: `BUILD SUCCESSFUL`; 8 `HexLayoutTest` and 7 `CameraModelTest` tests `PASSED`, plus the earlier game tests.

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add game
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the hex layout and the camera model"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 5: The style file

**Files:**
- Create: `game/src/main/java/worldsim/game/Style.java`, `game/src/main/resources/style.properties`
- Test: `game/src/test/java/worldsim/game/StyleTest.java`

**Interfaces:**
- Consumes: `Terrain` and `ResourceType` enums from M1.
- Produces: `Style.builtIn()` (the bundled `style.properties`), `Style.load(Path)` (throws `IOException`), `Style.parse(String)`, `boolean has(String key)`, `int color(String key)` (0xRRGGBB; throws `IllegalArgumentException` naming the key if it is missing or not `rrggbb`), `int terrainColor(Terrain)` (key `terrain.<NAME>`), `int resourceColor(ResourceType)` (key `resource.<NAME>`). Other keys in the file: `map.*` (province, happiness, grey), `overlay.*` (border, selection, marker, marker text) and `ui.*` (panel, button, text).

- [ ] **Step 1: Write the failing test**

**`game/src/test/java/worldsim/game/StyleTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import worldsim.world.ResourceType;
import worldsim.world.Terrain;

class StyleTest {

    @Test
    void coloursAreParsedAsRrggbb() {
        Style style = Style.parse("a=ff8000\nb = 00ff7f \n# comment\n");
        assertThat(style.color("a")).isEqualTo(0xff8000);
        assertThat(style.color("b")).isEqualTo(0x00ff7f);
        assertThat(style.has("a")).isTrue();
        assertThat(style.has("c")).isFalse();
    }

    @Test
    void aMissingOrMalformedColourNamesTheKey() {
        Style style = Style.parse("bad=12345\nworse=gggggg\n");
        assertThatThrownBy(() -> style.color("nope")).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("'nope'");
        assertThatThrownBy(() -> style.color("bad")).hasMessageContaining("'bad'").hasMessageContaining("12345");
        assertThatThrownBy(() -> style.color("worse")).hasMessageContaining("gggggg");
    }

    @Test
    void theBuiltInStyleColoursEveryTerrainAndEveryResource() {
        Style style = Style.builtIn();
        for (Terrain terrain : Terrain.values()) {
            assertThat(style.has("terrain." + terrain.name())).as("terrain.%s", terrain).isTrue();
            assertThat(style.terrainColor(terrain)).isBetween(0, 0xffffff);
        }
        for (ResourceType type : ResourceType.values()) {
            assertThat(style.has("resource." + type.name())).as("resource.%s", type).isTrue();
        }
    }

    @Test
    void terrainColoursAreAllDifferent() {
        Style style = Style.builtIn();
        Set<Integer> seen = new HashSet<>();
        Arrays.stream(Terrain.values()).forEach(t -> assertThat(seen.add(style.terrainColor(t))).as(t.name()).isTrue());
    }

    @Test
    void theBuiltInStyleHasEveryKeyTheViewerReads() {
        Style style = Style.builtIn();
        for (String key : new String[] {
            "map.water", "map.landNoResource", "map.neutral", "map.happinessLow", "map.happinessHigh",
            "overlay.provinceBorder", "overlay.selection", "overlay.marker", "overlay.markerText",
            "ui.background", "ui.panel", "ui.text", "ui.accent", "ui.button", "ui.buttonActive"}) {
            assertThat(style.color(key)).as(key).isBetween(0, 0xffffff);
        }
    }

    @Test
    void aStyleFileOnDiskCanBeLoadedAndReloadedAfterAnEdit(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("style.properties");
        Files.writeString(file, "map.water=000001\n");
        assertThat(Style.load(file).color("map.water")).isEqualTo(1);
        Files.writeString(file, "map.water=000002\n");
        assertThat(Style.load(file).color("map.water")).isEqualTo(2);
    }

    @Test
    void loadingAMissingFileFails(@TempDir Path dir) {
        assertThatThrownBy(() -> Style.load(dir.resolve("missing.properties"))).isInstanceOf(IOException.class);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:compileTestJava`

Expected: FAIL with `cannot find symbol` for `Style`.

- [ ] **Step 3: Implement**

**`game/src/main/java/worldsim/game/Style.java`**

```java
package worldsim.game;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import worldsim.world.ResourceType;
import worldsim.world.Terrain;

/**
 * Colours and other look-and-feel values, read from a properties file (see {@code style.properties}
 * in the resources for every key). Colours are {@code rrggbb} hex and are returned as 0xRRGGBB.
 */
public final class Style {

    private static final String BUILT_IN = "/style.properties";

    private final Properties values;

    private Style(Properties values) {
        this.values = values;
    }

    /** The style shipped inside the game. */
    public static Style builtIn() {
        try (InputStream in = Style.class.getResourceAsStream(BUILT_IN)) {
            if (in == null) {
                throw new IllegalStateException("missing built-in resource " + BUILT_IN);
            }
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("cannot read the built-in style", e);
        }
    }

    /** Reads a style file from disk. */
    public static Style load(Path file) throws IOException {
        return parse(Files.readString(file, StandardCharsets.UTF_8));
    }

    public static Style parse(String text) {
        Properties properties = new Properties();
        try (Reader reader = new StringReader(text)) {
            properties.load(reader);
        } catch (IOException e) {
            throw new IllegalArgumentException("cannot parse style", e);
        }
        return new Style(properties);
    }

    public boolean has(String key) {
        return values.getProperty(key) != null;
    }

    /** The colour for a key as 0xRRGGBB; throws if the key is missing or is not six hex digits. */
    public int color(String key) {
        String text = values.getProperty(key);
        if (text == null) {
            throw new IllegalArgumentException("style has no value for '" + key + "'");
        }
        String trimmed = text.trim();
        if (!trimmed.matches("[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("style value for '" + key + "' is not rrggbb: '" + trimmed + "'");
        }
        return Integer.parseInt(trimmed, 16);
    }

    public int terrainColor(Terrain terrain) {
        return color("terrain." + terrain.name());
    }

    public int resourceColor(ResourceType type) {
        return color("resource." + type.name());
    }
}
```

**`game/src/main/resources/style.properties`**

```properties
# WorldSim viewer style. Colours are rrggbb hex. Press F5 in the window to reload this file when
# it was started with --style pointing at it.

# Terrain colours: one line for every terrain type.
terrain.OCEAN=1b3f66
terrain.COAST=e6d9a2
terrain.PLAINS=8cc152
terrain.FOREST=2f7a3b
terrain.HILLS=b09a6a
terrain.MOUNTAINS=8c8c96
terrain.DESERT=e8c46a
terrain.TUNDRA=cdd8d6

# Resource map colours: one line for every resource type.
resource.TIMBER=1f6b2e
resource.STONE=7d7d82
resource.CLAY=b8622a
resource.ORE=b03a2e
resource.FERTILE_SOIL=d9b92e
resource.FISH=3fa7d6

# Map colours used by several modes.
map.water=14304d
map.landNoResource=3a4a3a
map.neutral=6b6b6b
map.happinessLow=c0392b
map.happinessHigh=2ecc71

# Overlays.
overlay.provinceBorder=101418
overlay.selection=ffe14d
overlay.marker=f4f4f4
overlay.markerText=101418

# Window and panels.
ui.background=15181f
ui.panel=222733
ui.text=e8ecf1
ui.accent=4da3ff
ui.button=2f3645
ui.buttonActive=3e7bd6
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: `BUILD SUCCESSFUL`; 7 `StyleTest` tests `PASSED`, including the one that fails when a `Terrain` or `ResourceType` constant has no colour.

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add game
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the style file and its reader"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 6: Map modes and tile colours

**Files:**
- Create: `game/src/main/java/worldsim/game/MapMode.java`, `game/src/main/java/worldsim/game/TileColorizer.java`
- Test: `game/src/test/java/worldsim/game/TileColorizerTest.java`

**Interfaces:**
- Consumes: `World` (`grid()`, `tiles()`, `provinces()`), `Tile` (`terrain()`, `resource()`, `provinceId()`), `Snapshot.campInProvince(int)` (Task 2), `Style` (Task 5).
- Produces: `enum MapMode { TERRAIN, PROVINCE, RESOURCE, HAPPINESS }` with `String label()`. `TileColorizer.colors(World, MapMode, Snapshot, Style)` returning one 0xRRGGBB colour per tile index: TERRAIN uses `Style.terrainColor`; PROVINCE gives each province a stable, well-separated colour; RESOURCE shows the tile's resource (terrain colour where there is none); HAPPINESS tints provinces that hold a camp from red (at 0.30 or less) to green (at 0.80 or more) by mean happiness and paints the rest grey.

- [ ] **Step 1: Write the failing test**

**`game/src/test/java/worldsim/game/TileColorizerTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.world.Province;
import worldsim.world.ResourceDeposit;
import worldsim.world.Terrain;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class TileColorizerTest {

    private static final World WORLD = WorldGenerator.generate(new WorldGenConfig(7, 60, 40, 0.40, 10, 2, 3));
    private static final Style STYLE = Style.builtIn();

    private static Snapshot campIn(int provinceId, double happiness) {
        return new Snapshot(0, List.of(new CampSnapshot(0, "Camp", provinceId, 50, 12, happiness, 0.5, 100, 1, 0, 0)));
    }

    private static int[] colors(MapMode mode, Snapshot snapshot) {
        return TileColorizer.colors(WORLD, mode, snapshot, STYLE);
    }

    @Test
    void thereIsOneColourPerTile() {
        for (MapMode mode : MapMode.values()) {
            assertThat(colors(mode, campIn(0, 0.5))).hasSize(WORLD.tileCount());
        }
    }

    @Test
    void terrainModeUsesThePaletteColourOfEachTerrain() {
        int[] colors = colors(MapMode.TERRAIN, campIn(0, 0.5));
        for (int i = 0; i < colors.length; i++) {
            assertThat(colors[i]).isEqualTo(STYLE.terrainColor(WORLD.tile(i).terrain()));
        }
    }

    @Test
    void provinceModeGivesEachProvinceItsOwnColourAndSaltWaterTheWaterColour() {
        int[] colors = colors(MapMode.PROVINCE, campIn(0, 0.5));
        for (int i = 0; i < colors.length; i++) {
            int province = WORLD.tile(i).provinceId();
            if (province < 0) {
                assertThat(colors[i]).isEqualTo(STYLE.color("map.water"));
            } else {
                assertThat(colors[i]).isEqualTo(TileColorizer.provinceColor(province));
            }
        }
    }

    @Test
    void provinceColoursAreDistinctForTheFirstHundredAndTwentyProvinces() {
        Set<Integer> seen = new HashSet<>();
        for (int id = 0; id < 120; id++) {
            assertThat(seen.add(TileColorizer.provinceColor(id))).as("province %d", id).isTrue();
        }
    }

    @Test
    void resourceModeShowsTheDepositColourAndBareLandAndWaterOtherwise() {
        int[] colors = colors(MapMode.RESOURCE, campIn(0, 0.5));
        boolean sawDeposit = false;
        for (int i = 0; i < colors.length; i++) {
            ResourceDeposit deposit = WORLD.tile(i).deposit();
            if (deposit != null) {
                assertThat(colors[i]).isEqualTo(STYLE.resourceColor(deposit.type()));
                sawDeposit = true;
            } else if (WORLD.tile(i).terrain().isLand()) {
                assertThat(colors[i]).isEqualTo(STYLE.color("map.landNoResource"));
            } else {
                assertThat(colors[i]).isEqualTo(STYLE.color("map.water"));
            }
        }
        assertThat(sawDeposit).isTrue();
    }

    @Test
    void happinessModeTintsOnlyTheProvincesWithACampFromRedToGreen() {
        Province province = WORLD.province(WORLD.settlements().get(0).provinceId());
        int low = TileColorizer.colors(WORLD, MapMode.HAPPINESS, campIn(province.id(), 0.0), STYLE)[province.tiles().get(0)];
        int high = TileColorizer.colors(WORLD, MapMode.HAPPINESS, campIn(province.id(), 1.0), STYLE)[province.tiles().get(0)];
        int middle = TileColorizer.colors(WORLD, MapMode.HAPPINESS, campIn(province.id(), 0.55), STYLE)[province.tiles().get(0)];
        assertThat(low).isEqualTo(STYLE.color("map.happinessLow"));
        assertThat(high).isEqualTo(STYLE.color("map.happinessHigh"));
        assertThat(middle).isNotIn(low, high);
        int[] colors = TileColorizer.colors(WORLD, MapMode.HAPPINESS, campIn(province.id(), 0.5), STYLE);
        for (int i = 0; i < colors.length; i++) {
            Terrain terrain = WORLD.tile(i).terrain();
            if (terrain == Terrain.OCEAN) {
                assertThat(colors[i]).isEqualTo(STYLE.color("map.water"));
            } else if (WORLD.tile(i).provinceId() != province.id()) {
                assertThat(colors[i]).isEqualTo(STYLE.color("map.neutral"));
            }
        }
    }

    @Test
    void blendMovesLinearlyBetweenTwoColours() {
        assertThat(TileColorizer.blend(0x000000, 0xffffff, 0.0)).isEqualTo(0x000000);
        assertThat(TileColorizer.blend(0x000000, 0xffffff, 1.0)).isEqualTo(0xffffff);
        assertThat(TileColorizer.blend(0xff0000, 0x0000ff, 0.5)).isEqualTo(0x800080);
    }

    @Test
    void hsvGivesThePrimariesAtTheirHues() {
        assertThat(TileColorizer.hsv(0, 1, 1)).isEqualTo(0xff0000);
        assertThat(TileColorizer.hsv(120, 1, 1)).isEqualTo(0x00ff00);
        assertThat(TileColorizer.hsv(240, 1, 1)).isEqualTo(0x0000ff);
        assertThat(TileColorizer.hsv(0, 0, 0.5)).isEqualTo(0x808080);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:compileTestJava`

Expected: FAIL with `cannot find symbol` for `MapMode` and `TileColorizer`.

- [ ] **Step 3: Implement**

**`game/src/main/java/worldsim/game/MapMode.java`**

```java
package worldsim.game;

/** What the map colours show. */
public enum MapMode {
    TERRAIN("Terrain"),
    PROVINCE("Provinces"),
    RESOURCE("Resources"),
    HAPPINESS("Happiness");

    private final String label;

    MapMode(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
```

**`game/src/main/java/worldsim/game/TileColorizer.java`**

```java
package worldsim.game;

import java.util.Optional;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.world.ResourceDeposit;
import worldsim.world.Terrain;
import worldsim.world.Tile;
import worldsim.world.World;

/** Works out the colour of every tile for a map mode. Pure: no drawing, no OpenGL. */
public final class TileColorizer {

    /** Mean happiness at or below this is drawn fully "low"; at or above {@link #HAPPY_AT} fully "high". */
    static final double UNHAPPY_AT = 0.30;
    static final double HAPPY_AT = 0.80;
    private static final double GOLDEN_ANGLE_DEGREES = 137.508;

    private TileColorizer() {}

    /** One 0xRRGGBB colour per tile, indexed like the world's grid. */
    public static int[] colors(World world, MapMode mode, Snapshot snapshot, Style style) {
        int[] colors = new int[world.tileCount()];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = color(world.tile(i), mode, snapshot, style);
        }
        return colors;
    }

    private static int color(Tile tile, MapMode mode, Snapshot snapshot, Style style) {
        return switch (mode) {
            case TERRAIN -> style.terrainColor(tile.terrain());
            case PROVINCE -> tile.provinceId() < 0 ? style.color("map.water") : provinceColor(tile.provinceId());
            case RESOURCE -> resourceColor(tile, style);
            case HAPPINESS -> happinessColor(tile, snapshot, style);
        };
    }

    private static int resourceColor(Tile tile, Style style) {
        ResourceDeposit deposit = tile.deposit();
        if (deposit != null) {
            return style.resourceColor(deposit.type());
        }
        return tile.terrain().isLand() ? style.color("map.landNoResource") : style.color("map.water");
    }

    private static int happinessColor(Tile tile, Snapshot snapshot, Style style) {
        if (tile.terrain() == Terrain.OCEAN) {
            return style.color("map.water");
        }
        Optional<CampSnapshot> camp = tile.provinceId() < 0 ? Optional.empty() : snapshot.campInProvince(tile.provinceId());
        if (camp.isEmpty()) {
            return style.color("map.neutral");
        }
        double t = (camp.get().happiness() - UNHAPPY_AT) / (HAPPY_AT - UNHAPPY_AT);
        return blend(style.color("map.happinessLow"), style.color("map.happinessHigh"), Math.max(0.0, Math.min(1.0, t)));
    }

    /** A distinct, fairly light colour per province id, spread around the hue circle by the golden angle. */
    static int provinceColor(int provinceId) {
        double hue = (provinceId * GOLDEN_ANGLE_DEGREES) % 360.0;
        double value = 0.78 + 0.14 * ((provinceId * 7) % 5) / 4.0;
        return hsv(hue, 0.50, value);
    }

    /** Linear blend of two 0xRRGGBB colours; t = 0 gives {@code a}, t = 1 gives {@code b}. */
    static int blend(int a, int b, double t) {
        int red = (int) Math.round(((a >> 16) & 0xff) * (1 - t) + ((b >> 16) & 0xff) * t);
        int green = (int) Math.round(((a >> 8) & 0xff) * (1 - t) + ((b >> 8) & 0xff) * t);
        int blue = (int) Math.round((a & 0xff) * (1 - t) + (b & 0xff) * t);
        return (red << 16) | (green << 8) | blue;
    }

    static int hsv(double hueDegrees, double saturation, double value) {
        double c = value * saturation;
        double x = c * (1 - Math.abs((hueDegrees / 60.0) % 2 - 1));
        double m = value - c;
        double r;
        double g;
        double b;
        int sector = (int) (hueDegrees / 60.0) % 6;
        switch (sector) {
            case 0 -> {
                r = c;
                g = x;
                b = 0;
            }
            case 1 -> {
                r = x;
                g = c;
                b = 0;
            }
            case 2 -> {
                r = 0;
                g = c;
                b = x;
            }
            case 3 -> {
                r = 0;
                g = x;
                b = c;
            }
            case 4 -> {
                r = x;
                g = 0;
                b = c;
            }
            default -> {
                r = c;
                g = 0;
                b = x;
            }
        }
        return ((int) Math.round((r + m) * 255) << 16) | ((int) Math.round((g + m) * 255) << 8) | (int) Math.round((b + m) * 255);
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: `BUILD SUCCESSFUL`; 8 `TileColorizerTest` tests `PASSED`.

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add game
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add map modes and tile colours"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 7: The map in the window

**Files:**
- Create: `game/src/main/java/worldsim/game/MapMesh.java`, `game/src/main/java/worldsim/game/MapInputHandler.java`
- Modify: `game/src/main/java/worldsim/game/WorldSimApp.java` (now generates the world, runs the simulation and draws the map)
- Test: `game/src/test/java/worldsim/game/MapMeshTest.java`, `game/src/test/java/worldsim/game/MapInputHandlerTest.java`; Modify: `game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java`

**Interfaces:**
- Consumes: `HexLayout`, `CameraModel` (Task 4), `Style` (Task 5), `MapMode`, `TileColorizer` (Task 6), `SimulationRunner` (Task 3), `WorldGenerator`.
- Produces: `MapMesh(HexGrid, HexLayout)`: the tiles as cached triangle meshes in chunks of 4,500 tiles with a small custom shader; `setColors(int[])` rewrites vertex colours only, `render(Matrix4 projection)`, `chunkCount()`, `dispose()`. `MapInputHandler(CameraModel, Listener)` with `interface Listener { void modeSelected(MapMode); void clicked(int screenX, int screenY); void togglePause(); void reloadStyle(); void clearSelection(); }`: drag with any button pans, scroll zooms by 1.2 per notch at the pointer, a press and release within 4 pixels is a click, keys 1 to 4 pick the mode, Space toggles pause, F5 reloads the style, Esc clears the selection. `WorldSimApp` now builds the world from `options.config()`, runs a `SimulationRunner` (started at once, paused), colours the map, and accepts input; it exposes package-private accessors for tests (`inputHandler()`, `cameraModel()`, `mode()`, `runner()`, `world()`, `layout()`).

- [ ] **Step 1: Write the failing tests**

**`game/src/test/java/worldsim/game/MapMeshTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Matrix4;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import worldsim.world.HexGrid;

class MapMeshTest {

    private static final HexGrid GRID = new HexGrid(100, 60);

    @Test
    void theMapIsSplitIntoChunksThatFitAMesh() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                MapMesh mesh = new MapMesh(GRID, new HexLayout(GRID, 1.0));
                assertThat(mesh.chunkCount()).isEqualTo((6000 + MapMesh.TILES_PER_CHUNK - 1) / MapMesh.TILES_PER_CHUNK);
                mesh.dispose();
            }
        }, 1);
    }

    @Test
    void settingColoursPaintsEveryVertexOfEveryTile() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                MapMesh mesh = new MapMesh(GRID, new HexLayout(GRID, 1.0));
                int[] colors = new int[GRID.size()];
                Arrays.setAll(colors, i -> (i * 2654435) & 0xffffff);
                mesh.setColors(colors);
                for (int tile = 0; tile < GRID.size(); tile += 37) {
                    int rgb = colors[tile];
                    float expected = Color.toFloatBits((rgb >> 16) & 0xff, (rgb >> 8) & 0xff, rgb & 0xff, 255);
                    assertThat(mesh.colorBits(tile)).as("tile %d", tile).isEqualTo(expected);
                }
                mesh.render(new Matrix4());
                mesh.dispose();
            }
        }, 1);
    }

    @Test
    void aWrongNumberOfColoursIsRejected() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                MapMesh mesh = new MapMesh(GRID, new HexLayout(GRID, 1.0));
                assertThatThrownBy(() -> mesh.setColors(new int[5])).isInstanceOf(IllegalArgumentException.class);
                mesh.dispose();
            }
        }, 1);
    }
}
```

**`game/src/test/java/worldsim/game/MapInputHandlerTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.badlogic.gdx.Input;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MapInputHandlerTest {

    private final List<String> events = new ArrayList<>();
    private final CameraModel camera = new CameraModel(400, 200, 800, 600);
    private final MapInputHandler handler = new MapInputHandler(camera, new MapInputHandler.Listener() {
        @Override
        public void modeSelected(MapMode mode) {
            events.add("mode " + mode);
        }

        @Override
        public void clicked(int screenX, int screenY) {
            events.add("click " + screenX + "," + screenY);
        }

        @Override
        public void togglePause() {
            events.add("pause");
        }

        @Override
        public void reloadStyle() {
            events.add("reload");
        }

        @Override
        public void clearSelection() {
            events.add("clear");
        }
    });

    @Test
    void aPressAndReleaseThatBarelyMovesIsAClick() {
        handler.touchDown(100, 100, 0, 0);
        handler.touchDragged(102, 101, 0);
        handler.touchUp(102, 101, 0, 0);
        assertThat(events).containsExactly("click 102,101");
    }

    @Test
    void draggingFarPansTheCameraAndIsNotAClick() {
        camera.set(200, 100, 6.0);
        double before = camera.centerX();
        handler.touchDown(100, 100, 0, 0);
        handler.touchDragged(130, 100, 0);
        handler.touchDragged(160, 100, 0);
        handler.touchUp(160, 100, 0, 0);
        assertThat(events).isEmpty();
        assertThat(camera.centerX()).isCloseTo(before - 60 / 6.0, within(1e-9));
    }

    @Test
    void theFirstMovePastTheSlopCountsFromTheLastPointerPositionNotThePress() {
        camera.set(200, 100, 6.0);
        double before = camera.centerX();
        handler.touchDown(100, 100, 0, 0);
        handler.touchDragged(110, 100, 0);
        assertThat(camera.centerX()).isCloseTo(before - 10 / 6.0, within(1e-9));
    }

    @Test
    void scrollingUpZoomsInAtThePointer() {
        camera.set(200, 100, 4.0);
        handler.mouseMoved(250, 420);
        double wx = camera.worldX(250);
        handler.scrolled(0f, -1f);
        assertThat(camera.zoom()).isCloseTo(4.0 * MapInputHandler.ZOOM_PER_NOTCH, within(1e-9));
        assertThat(camera.worldX(250)).isCloseTo(wx, within(1e-9));
        handler.scrolled(0f, 1f);
        assertThat(camera.zoom()).isCloseTo(4.0, within(1e-9));
    }

    @Test
    void keysChooseModesPauseReloadAndClear() {
        handler.keyDown(Input.Keys.NUM_1);
        handler.keyDown(Input.Keys.NUM_2);
        handler.keyDown(Input.Keys.NUM_3);
        handler.keyDown(Input.Keys.NUM_4);
        handler.keyDown(Input.Keys.SPACE);
        handler.keyDown(Input.Keys.F5);
        handler.keyDown(Input.Keys.ESCAPE);
        assertThat(events).containsExactly(
                "mode TERRAIN", "mode PROVINCE", "mode RESOURCE", "mode HAPPINESS", "pause", "reload", "clear");
        assertThat(handler.keyDown(Input.Keys.Q)).isFalse();
    }
}
```

Replace `WorldSimAppSmokeTest.java`:

**`game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Input;
import org.junit.jupiter.api.Test;

class WorldSimAppSmokeTest {

    @Test
    void theAppCreatesRendersAndDisposesWithoutAWindow() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        HeadlessHarness.run(app, 5);
        assertThat(app.options().config().seed()).isEqualTo(1);
    }

    @Test
    void panZoomAndModeKeysWorkThroughTheRenderLoop() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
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
    void spaceTogglesThePausedFlag() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        boolean[] states = new boolean[2];
        HeadlessHarness.run(app, 1280, 800, 2, listener -> {
            states[0] = app.runner().isPaused();
            app.inputHandler().keyDown(Input.Keys.SPACE);
            states[1] = app.runner().isPaused();
        });
        assertThat(states[0]).isTrue();
        assertThat(states[1]).isFalse();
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
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:compileTestJava`

Expected: FAIL with `cannot find symbol` for `MapMesh`, `MapInputHandler` and the new `WorldSimApp` accessors.

- [ ] **Step 3: Implement**

**`game/src/main/java/worldsim/game/MapMesh.java`**

```java
package worldsim.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import worldsim.world.HexGrid;

/**
 * Every hex of the map as filled triangles in a few cached meshes (a mesh holds at most about
 * 65,000 vertices, so the tiles are split into chunks). Drawing is one call per chunk; changing the
 * colours rewrites the vertex colours only.
 */
public final class MapMesh {

    static final int TILES_PER_CHUNK = 4_500;
    private static final int VERTICES_PER_TILE = 7;
    private static final int INDICES_PER_TILE = 18;
    /** x, y, z and a packed colour. */
    private static final int FLOATS_PER_VERTEX = 4;
    private static final int COLOR_OFFSET = 3;

    private static final String VERTEX_SHADER = """
            attribute vec4 a_position;
            attribute vec4 a_color;
            uniform mat4 u_projTrans;
            varying vec4 v_color;
            void main() {
                v_color = a_color;
                v_color.a = v_color.a * (255.0 / 254.0);
                gl_Position = u_projTrans * a_position;
            }
            """;
    private static final String FRAGMENT_SHADER = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec4 v_color;
            void main() {
                gl_FragColor = v_color;
            }
            """;

    private final int tileCount;
    private final Mesh[] meshes;
    private final float[][] vertices;
    private final ShaderProgram shader;

    public MapMesh(HexGrid grid, HexLayout layout) {
        this.tileCount = grid.size();
        int chunks = (tileCount + TILES_PER_CHUNK - 1) / TILES_PER_CHUNK;
        this.meshes = new Mesh[chunks];
        this.vertices = new float[chunks][];
        for (int chunk = 0; chunk < chunks; chunk++) {
            int first = chunk * TILES_PER_CHUNK;
            int tiles = Math.min(TILES_PER_CHUNK, tileCount - first);
            vertices[chunk] = new float[tiles * VERTICES_PER_TILE * FLOATS_PER_VERTEX];
            short[] indices = new short[tiles * INDICES_PER_TILE];
            for (int t = 0; t < tiles; t++) {
                writeTile(vertices[chunk], indices, t, layout, first + t);
            }
            Mesh mesh = new Mesh(
                    true, vertices[chunk].length / FLOATS_PER_VERTEX, indices.length,
                    VertexAttribute.Position(), VertexAttribute.ColorPacked());
            mesh.setIndices(indices);
            mesh.setVertices(vertices[chunk]);
            meshes[chunk] = mesh;
        }
        this.shader = new ShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER);
        if (!shader.isCompiled()) {
            throw new IllegalStateException("map shader failed to compile: " + shader.getLog());
        }
    }

    private static void writeTile(float[] vertices, short[] indices, int local, HexLayout layout, int tile) {
        int base = local * VERTICES_PER_TILE;
        double cx = layout.centerX(tile);
        double cy = layout.centerY(tile);
        put(vertices, base, cx, cy);
        for (int k = 0; k < 6; k++) {
            put(vertices, base + 1 + k, cx + layout.cornerOffsetX(k), cy + layout.cornerOffsetY(k));
        }
        int at = local * INDICES_PER_TILE;
        for (int k = 0; k < 6; k++) {
            indices[at++] = (short) base;
            indices[at++] = (short) (base + 1 + k);
            indices[at++] = (short) (base + 1 + (k + 1) % 6);
        }
    }

    private static void put(float[] vertices, int vertex, double x, double y) {
        int at = vertex * FLOATS_PER_VERTEX;
        vertices[at] = (float) x;
        vertices[at + 1] = (float) y;
        vertices[at + 2] = 0f;
    }

    /** Paints every tile; {@code colors} holds one 0xRRGGBB per tile. */
    public void setColors(int[] colors) {
        if (colors.length != tileCount) {
            throw new IllegalArgumentException("expected " + tileCount + " colours but got " + colors.length);
        }
        for (int chunk = 0; chunk < meshes.length; chunk++) {
            float[] chunkVertices = vertices[chunk];
            int first = chunk * TILES_PER_CHUNK;
            int tiles = chunkVertices.length / (VERTICES_PER_TILE * FLOATS_PER_VERTEX);
            for (int t = 0; t < tiles; t++) {
                int rgb = colors[first + t];
                float packed = Color.toFloatBits((rgb >> 16) & 0xff, (rgb >> 8) & 0xff, rgb & 0xff, 255);
                int base = t * VERTICES_PER_TILE;
                for (int v = 0; v < VERTICES_PER_TILE; v++) {
                    chunkVertices[(base + v) * FLOATS_PER_VERTEX + COLOR_OFFSET] = packed;
                }
            }
            meshes[chunk].setVertices(chunkVertices);
        }
    }

    public void render(Matrix4 projection) {
        shader.bind();
        shader.setUniformMatrix("u_projTrans", projection);
        for (Mesh mesh : meshes) {
            mesh.render(shader, GL20.GL_TRIANGLES);
        }
    }

    public int chunkCount() {
        return meshes.length;
    }

    /** The packed colour stored for a tile, for tests. */
    float colorBits(int tile) {
        int chunk = tile / TILES_PER_CHUNK;
        int local = tile % TILES_PER_CHUNK;
        return vertices[chunk][(local * VERTICES_PER_TILE) * FLOATS_PER_VERTEX + COLOR_OFFSET];
    }

    public void dispose() {
        for (Mesh mesh : meshes) {
            mesh.dispose();
        }
        shader.dispose();
    }
}
```

**`game/src/main/java/worldsim/game/MapInputHandler.java`**

```java
package worldsim.game;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;

/**
 * Turns mouse and key events into camera movement and viewer actions. Drag with any button to pan,
 * scroll to zoom at the pointer, a press-and-release that barely moves is a click, number keys 1 to
 * 4 pick the map mode, space pauses, F5 reloads the style and escape clears the selection.
 */
public final class MapInputHandler extends InputAdapter {

    /** What the viewer does in response to input. */
    public interface Listener {
        void modeSelected(MapMode mode);

        /** A click at a screen position (y pointing down). */
        void clicked(int screenX, int screenY);

        void togglePause();

        void reloadStyle();

        void clearSelection();
    }

    /** A press that moves less than this many pixels before release is a click, not a drag. */
    static final int CLICK_SLOP_PIXELS = 4;
    /** Each scroll notch multiplies the zoom by this factor (or divides, the other way). */
    static final double ZOOM_PER_NOTCH = 1.2;

    private final CameraModel camera;
    private final Listener listener;
    private int lastX;
    private int lastY;
    private int pressX;
    private int pressY;
    private boolean dragged;

    public MapInputHandler(CameraModel camera, Listener listener) {
        this.camera = camera;
        this.listener = listener;
    }

    @Override
    public boolean touchDown(int screenX, int screenY, int pointer, int button) {
        lastX = screenX;
        lastY = screenY;
        pressX = screenX;
        pressY = screenY;
        dragged = false;
        return true;
    }

    @Override
    public boolean touchDragged(int screenX, int screenY, int pointer) {
        if (Math.abs(screenX - pressX) > CLICK_SLOP_PIXELS || Math.abs(screenY - pressY) > CLICK_SLOP_PIXELS) {
            dragged = true;
        }
        if (dragged) {
            camera.panByPixels(screenX - lastX, screenY - lastY);
        }
        lastX = screenX;
        lastY = screenY;
        return true;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        if (!dragged) {
            listener.clicked(screenX, screenY);
        }
        dragged = false;
        return true;
    }

    @Override
    public boolean mouseMoved(int screenX, int screenY) {
        lastX = screenX;
        lastY = screenY;
        return false;
    }

    @Override
    public boolean scrolled(float amountX, float amountY) {
        camera.zoomAt(lastX, lastY, Math.pow(ZOOM_PER_NOTCH, -amountY));
        return true;
    }

    @Override
    public boolean keyDown(int keycode) {
        switch (keycode) {
            case Input.Keys.NUM_1 -> listener.modeSelected(MapMode.TERRAIN);
            case Input.Keys.NUM_2 -> listener.modeSelected(MapMode.PROVINCE);
            case Input.Keys.NUM_3 -> listener.modeSelected(MapMode.RESOURCE);
            case Input.Keys.NUM_4 -> listener.modeSelected(MapMode.HAPPINESS);
            case Input.Keys.SPACE -> listener.togglePause();
            case Input.Keys.F5 -> listener.reloadStyle();
            case Input.Keys.ESCAPE -> listener.clearSelection();
            default -> {
                return false;
            }
        }
        return true;
    }
}
```

Replace `WorldSimApp.java`:

**`game/src/main/java/worldsim/game/WorldSimApp.java`**

```java
package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.ScreenUtils;
import java.io.IOException;
import worldsim.sim.Simulation;
import worldsim.sim.SimulationRunner;
import worldsim.world.World;
import worldsim.world.gen.WorldGenerator;

/** The viewer application: generates the world, runs the simulation and draws the map. */
public final class WorldSimApp extends ApplicationAdapter {

    private final LaunchOptions options;
    private Style style;
    private World world;
    private SimulationRunner runner;
    private HexLayout layout;
    private CameraModel cameraModel;
    private OrthographicCamera camera;
    private MapMesh mapMesh;
    private MapMode mode = MapMode.TERRAIN;
    private MapInputHandler input;

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void create() {
        style = loadStyle();
        world = WorldGenerator.generate(options.config());
        runner = new SimulationRunner(Simulation.create(world));
        runner.start();
        layout = new HexLayout(world.grid(), 1.0);
        cameraModel = new CameraModel(
                layout.worldWidth(), layout.worldHeight(), Math.max(1, Gdx.graphics.getWidth()), Math.max(1, Gdx.graphics.getHeight()));
        camera = new OrthographicCamera();
        mapMesh = new MapMesh(world.grid(), layout);
        refreshColors();
        input = new MapInputHandler(cameraModel, new MapInputHandler.Listener() {
            @Override
            public void modeSelected(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }

            @Override
            public void clicked(int screenX, int screenY) {}

            @Override
            public void togglePause() {
                runner.setPaused(!runner.isPaused());
            }

            @Override
            public void reloadStyle() {
                style = loadStyle();
                refreshColors();
            }

            @Override
            public void clearSelection() {}
        });
        Gdx.input.setInputProcessor(input);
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
        mapMesh.setColors(TileColorizer.colors(world, mode, runner.snapshot(), style));
    }

    @Override
    public void resize(int width, int height) {
        if (width > 0 && height > 0) {
            cameraModel.resize(width, height);
        }
    }

    @Override
    public void render() {
        int background = style.color("ui.background");
        ScreenUtils.clear(
                ((background >> 16) & 0xff) / 255f, ((background >> 8) & 0xff) / 255f, (background & 0xff) / 255f, 1f);
        double zoom = cameraModel.zoom();
        camera.setToOrtho(false, (float) (cameraModel.viewWidth() / zoom), (float) (cameraModel.viewHeight() / zoom));
        camera.position.set((float) cameraModel.centerX(), (float) cameraModel.centerY(), 0f);
        camera.update();
        mapMesh.render(camera.combined);
    }

    @Override
    public void dispose() {
        runner.stop();
        mapMesh.dispose();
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

    SimulationRunner runner() {
        return runner;
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: `BUILD SUCCESSFUL`; 3 `MapMeshTest`, 5 `MapInputHandlerTest` and 4 `WorldSimAppSmokeTest` tests `PASSED` (the smoke tests run the real `create`, `resize`, `render` and `dispose` against the stub GL, with a full-size world).

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 260 tests `PASSED` in total, no compiler warnings.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add game
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Draw the world map with pan, zoom and map modes"
```

- [ ] **Step 6: Checkpoint 2 (the user runs it)**

Ask the user to run `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run --args="--seed 1"` and report what they see (see the checkpoint table). One question: Done or Not done. If Not done, ask what is wrong (blank, wrong colours, cannot pan, crash text) and debug before Task 8. On Done: `git -C /Users/mullaguri.thanuj/projects/worldsim push origin main`.

---

### Task 8: Borders, picking and camp markers

**Files:**
- Create: `game/src/main/java/worldsim/game/ProvinceBorders.java`, `game/src/main/java/worldsim/game/MapPicker.java`, `game/src/main/java/worldsim/game/OverlayRenderer.java`
- Modify: `game/src/main/java/worldsim/game/CameraModel.java` (adds `screenX` and `screenY`), `game/src/main/java/worldsim/game/WorldSimApp.java` (selection and overlays)
- Test: `game/src/test/java/worldsim/game/ProvinceBordersTest.java`, `game/src/test/java/worldsim/game/MapPickerTest.java`; Modify: `game/src/test/java/worldsim/game/CameraModelTest.java`, `game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java`

**Interfaces:**
- Consumes: Tasks 4 to 7; `World.province(int)`, `World.settlement(int)`, `World.settlements()`, `Snapshot.camps()`.
- Produces: `CameraModel.screenX(double worldX)` and `screenY(double worldY)` (inverse of `worldX`/`worldY`). `ProvinceBorders.between(World, HexLayout)`: every edge between two provinces (or a province and the sea) as `x1, y1, x2, y2` groups in one `float[]`; `outline(World, HexLayout, int provinceId)`: the outer edge of one province. `MapPicker.tileAt(HexLayout, CameraModel, int screenX, int screenY)` and `provinceAt(World, HexLayout, CameraModel, int, int)` (-1 when nothing is there). `OverlayRenderer(World, HexLayout, Style)`: `draw(OrthographicCamera, CameraModel, Snapshot, int selectedProvince)` draws borders, the selection outline and a marker with the population above each camp's home tile, with constant pixel sizes at any zoom; `setStyle(Style)`, `font()`, `dispose()`. The app selects a province on click (Esc clears).

- [ ] **Step 1: Write the failing tests**

**`game/src/test/java/worldsim/game/ProvinceBordersTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import worldsim.world.HexGrid;
import worldsim.world.Province;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class ProvinceBordersTest {

    private static final World WORLD = WorldGenerator.generate(new WorldGenConfig(7, 60, 40, 0.40, 10, 2, 3));
    private static final HexLayout LAYOUT = new HexLayout(WORLD.grid(), 1.0);

    private static Set<String> keys(float[] segments) {
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < segments.length; i += 4) {
            String a = String.format("%.3f,%.3f", segments[i], segments[i + 1]);
            String b = String.format("%.3f,%.3f", segments[i + 2], segments[i + 3]);
            keys.add(a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a);
        }
        return keys;
    }

    @Test
    void everySegmentIsOneSideLongAndEveryEdgeAppearsOnce() {
        float[] borders = ProvinceBorders.between(WORLD, LAYOUT);
        assertThat(borders.length % 4).isZero();
        assertThat(borders.length).isGreaterThan(0);
        for (int i = 0; i < borders.length; i += 4) {
            double length = Math.hypot(borders[i + 2] - borders[i], borders[i + 3] - borders[i + 1]);
            assertThat(length).isCloseTo(LAYOUT.size(), within(1e-4));
        }
        assertThat(keys(borders)).hasSize(borders.length / 4);
    }

    @Test
    void bordersExistOnlyBetweenTwoOwnedProvincesThatDiffer() {
        HexGrid grid = WORLD.grid();
        long expected = 0;
        for (int tile = 0; tile < grid.size(); tile++) {
            int a = WORLD.tile(tile).provinceId();
            for (int neighbor : grid.neighbors(tile)) {
                int b = WORLD.tile(neighbor).provinceId();
                if (tile < neighbor && a >= 0 && b >= 0 && a != b) {
                    expected++;
                }
            }
        }
        assertThat(ProvinceBorders.between(WORLD, LAYOUT).length / 4).isEqualTo((int) expected);
    }

    @Test
    void aSharedEdgeRunsBetweenTheCornersOfBothTiles() {
        HexGrid grid = WORLD.grid();
        for (int tile = 0; tile < grid.size(); tile++) {
            for (int neighbor : grid.neighbors(tile)) {
                int a = WORLD.tile(tile).provinceId();
                int b = WORLD.tile(neighbor).provinceId();
                if (tile < neighbor && a >= 0 && b >= 0 && a != b) {
                    float[] borders = ProvinceBorders.between(WORLD, LAYOUT);
                    double midX = (LAYOUT.centerX(tile) + LAYOUT.centerX(neighbor)) / 2;
                    double midY = (LAYOUT.centerY(tile) + LAYOUT.centerY(neighbor)) / 2;
                    boolean found = false;
                    for (int i = 0; i < borders.length; i += 4) {
                        double sx = (borders[i] + borders[i + 2]) / 2;
                        double sy = (borders[i + 1] + borders[i + 3]) / 2;
                        found |= Math.abs(sx - midX) < 1e-3 && Math.abs(sy - midY) < 1e-3;
                    }
                    assertThat(found).as("edge between %d and %d", tile, neighbor).isTrue();
                    return;
                }
            }
        }
    }

    @Test
    void aProvinceOutlineSurroundsExactlyItsTiles() {
        Province province = WORLD.province(WORLD.settlements().get(0).provinceId());
        float[] outline = ProvinceBorders.outline(WORLD, LAYOUT, province.id());
        assertThat(outline.length % 4).isZero();
        int perimeter = 0;
        HexGrid grid = WORLD.grid();
        Set<Integer> tiles = new HashSet<>(province.tiles());
        for (int tile : province.tiles()) {
            var around = grid.coord(tile).neighbors();
            for (var other : around) {
                if (!grid.inBounds(other.col(), other.row()) || !tiles.contains(grid.index(other))) {
                    perimeter++;
                }
            }
        }
        assertThat(outline.length / 4).isEqualTo(perimeter);
    }
}
```

**`game/src/test/java/worldsim/game/MapPickerTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import worldsim.world.Settlement;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class MapPickerTest {

    private static final World WORLD = WorldGenerator.generate(new WorldGenConfig(7, 60, 40, 0.40, 10, 2, 3));
    private static final HexLayout LAYOUT = new HexLayout(WORLD.grid(), 1.0);

    private static CameraModel camera() {
        CameraModel camera = new CameraModel(LAYOUT.worldWidth(), LAYOUT.worldHeight(), 1000, 700);
        camera.set(LAYOUT.worldWidth() / 2, LAYOUT.worldHeight() / 2, camera.fitZoom() * 1.5);
        return camera;
    }

    @Test
    void aClickOnATilesCentrePicksThatTileAndItsProvince() {
        CameraModel camera = camera();
        for (int tile = 0; tile < WORLD.tileCount(); tile += 11) {
            int sx = (int) Math.round(camera.screenX(LAYOUT.centerX(tile)));
            int sy = (int) Math.round(camera.screenY(LAYOUT.centerY(tile)));
            if (sx < 0 || sy < 0 || sx >= 1000 || sy >= 700) {
                continue;
            }
            assertThat(MapPicker.tileAt(LAYOUT, camera, sx, sy)).as("tile %d", tile).isEqualTo(tile);
            assertThat(MapPicker.provinceAt(WORLD, LAYOUT, camera, sx, sy)).isEqualTo(WORLD.tile(tile).provinceId());
        }
    }

    @Test
    void aSettlementHomePicksItsProvince() {
        CameraModel camera = camera();
        Settlement settlement = WORLD.settlements().get(0);
        int sx = (int) Math.round(camera.screenX(LAYOUT.centerX(settlement.homeTile())));
        int sy = (int) Math.round(camera.screenY(LAYOUT.centerY(settlement.homeTile())));
        assertThat(MapPicker.provinceAt(WORLD, LAYOUT, camera, sx, sy)).isEqualTo(settlement.provinceId());
    }

    @Test
    void outsideTheMapAndOverSaltWaterThereIsNoProvince() {
        CameraModel camera = new CameraModel(LAYOUT.worldWidth(), LAYOUT.worldHeight(), 1000, 700);
        assertThat(MapPicker.provinceAt(WORLD, LAYOUT, camera, 0, 0)).isEqualTo(-1);
        int ocean = -1;
        for (int i = 0; i < WORLD.tileCount() && ocean < 0; i++) {
            if (WORLD.tile(i).provinceId() < 0) {
                ocean = i;
            }
        }
        int sx = (int) Math.round(camera.screenX(LAYOUT.centerX(ocean)));
        int sy = (int) Math.round(camera.screenY(LAYOUT.centerY(ocean)));
        assertThat(MapPicker.provinceAt(WORLD, LAYOUT, camera, sx, sy)).isEqualTo(-1);
    }
}
```

Replace `CameraModelTest.java` (adds the screen-coordinate tests):

**`game/src/test/java/worldsim/game/CameraModelTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class CameraModelTest {

    private static CameraModel camera() {
        return new CameraModel(400, 200, 800, 600);
    }

    @Test
    void startsFittingTheWholeWorldCentred() {
        CameraModel camera = camera();
        assertThat(camera.zoom()).isCloseTo(camera.fitZoom(), within(1e-12));
        assertThat(camera.centerX()).isEqualTo(200);
        assertThat(camera.centerY()).isEqualTo(100);
        assertThat(camera.worldX(0)).isLessThan(0);
        assertThat(camera.worldX(800)).isGreaterThan(400);
    }

    @Test
    void screenAndWorldPointsRoundTrip() {
        CameraModel camera = camera();
        camera.set(150, 90, 6.0);
        assertThat(camera.worldX(400)).isCloseTo(camera.centerX(), within(1e-9));
        assertThat(camera.worldY(300)).isCloseTo(camera.centerY(), within(1e-9));
        assertThat(camera.worldX(500) - camera.worldX(400)).isCloseTo(100 / 6.0, within(1e-9));
        assertThat(camera.worldY(200) - camera.worldY(300)).isCloseTo(100 / 6.0, within(1e-9));
    }

    @Test
    void worldPointsMapToScreenPointsAndBack() {
        CameraModel camera = camera();
        camera.set(150, 90, 6.0);
        for (double sx : new double[] {0, 123.5, 400, 799}) {
            assertThat(camera.screenX(camera.worldX(sx))).isCloseTo(sx, within(1e-9));
        }
        for (double sy : new double[] {0, 77.25, 300, 599}) {
            assertThat(camera.screenY(camera.worldY(sy))).isCloseTo(sy, within(1e-9));
        }
        assertThat(camera.screenX(camera.centerX())).isCloseTo(400, within(1e-9));
        assertThat(camera.screenY(camera.centerY())).isCloseTo(300, within(1e-9));
    }

    @Test
    void zoomingKeepsThePointUnderTheCursorFixed() {
        CameraModel camera = camera();
        camera.set(200, 100, 4.0);
        double wx = camera.worldX(250);
        double wy = camera.worldY(420);
        camera.zoomAt(250, 420, 1.5);
        assertThat(camera.zoom()).isCloseTo(6.0, within(1e-9));
        assertThat(camera.worldX(250)).isCloseTo(wx, within(1e-9));
        assertThat(camera.worldY(420)).isCloseTo(wy, within(1e-9));
    }

    @Test
    void zoomIsLimitedBetweenFitAndTheMaximum() {
        CameraModel camera = camera();
        camera.zoomAt(400, 300, 0.001);
        assertThat(camera.zoom()).isCloseTo(camera.fitZoom(), within(1e-12));
        camera.zoomAt(400, 300, 1e9);
        assertThat(camera.zoom()).isEqualTo(80.0);
    }

    @Test
    void draggingMovesTheContentWithThePointer() {
        CameraModel camera = camera();
        camera.set(200, 100, 6.0);
        camera.panByPixels(60, -30);
        assertThat(camera.centerX()).isCloseTo(200 - 10, within(1e-9));
        assertThat(camera.centerY()).isCloseTo(100 - 5, within(1e-9));
    }

    @Test
    void theViewNeverLeavesTheWorld() {
        CameraModel camera = camera();
        camera.set(200, 100, 6.0);
        camera.panByPixels(100000, 100000);
        assertThat(camera.worldX(0)).isGreaterThanOrEqualTo(-1e-9);
        assertThat(camera.worldY(0)).isLessThanOrEqualTo(200 + 1e-9);
        camera.panByPixels(-1000000, -1000000);
        assertThat(camera.worldX(800)).isLessThanOrEqualTo(400 + 1e-9);
        assertThat(camera.worldY(600)).isGreaterThanOrEqualTo(-1e-9);
    }

    @Test
    void resizingKeepsTheViewInsideTheWorld() {
        CameraModel camera = camera();
        camera.set(380, 190, 6.0);
        camera.resize(1600, 1200);
        assertThat(camera.worldX(1600)).isLessThanOrEqualTo(400 + 1e-9);
        assertThat(camera.viewWidth()).isEqualTo(1600);
        assertThat(camera.zoom()).isGreaterThanOrEqualTo(camera.fitZoom());
    }
}
```

Replace `WorldSimAppSmokeTest.java`:

**`game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Input;
import org.junit.jupiter.api.Test;

class WorldSimAppSmokeTest {

    @Test
    void theAppCreatesRendersAndDisposesWithoutAWindow() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        HeadlessHarness.run(app, 5);
        assertThat(app.options().config().seed()).isEqualTo(1);
    }

    @Test
    void panZoomAndModeKeysWorkThroughTheRenderLoop() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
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
    void clickingACampSelectsItsProvinceAndEscapeClearsIt() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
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
    void spaceTogglesThePausedFlag() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        boolean[] states = new boolean[2];
        HeadlessHarness.run(app, 1280, 800, 2, listener -> {
            states[0] = app.runner().isPaused();
            app.inputHandler().keyDown(Input.Keys.SPACE);
            states[1] = app.runner().isPaused();
        });
        assertThat(states[0]).isTrue();
        assertThat(states[1]).isFalse();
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
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:compileTestJava`

Expected: FAIL with `cannot find symbol` for `ProvinceBorders`, `MapPicker`, `CameraModel.screenX` and the new app accessors.

- [ ] **Step 3: Implement**

Replace `CameraModel.java` (adds `screenX` and `screenY`):

**`game/src/main/java/worldsim/game/CameraModel.java`**

```java
package worldsim.game;

/**
 * The map camera as plain numbers: a world point at the centre of the view and a zoom in pixels
 * per world unit. Screen coordinates have y pointing down (as libGDX input does); world y points
 * up. The view never leaves the world: if the world is smaller than the view in one direction,
 * it is centred in that direction.
 */
public final class CameraModel {

    private static final double MAX_ZOOM = 80.0;
    private static final double FIT_SLACK = 0.95;

    private final double worldWidth;
    private final double worldHeight;
    private int viewWidth;
    private int viewHeight;
    private double centerX;
    private double centerY;
    private double zoom;

    public CameraModel(double worldWidth, double worldHeight, int viewWidth, int viewHeight) {
        this.worldWidth = worldWidth;
        this.worldHeight = worldHeight;
        this.viewWidth = viewWidth;
        this.viewHeight = viewHeight;
        this.centerX = worldWidth / 2;
        this.centerY = worldHeight / 2;
        this.zoom = fitZoom();
        clamp();
    }

    /** The zoom at which the whole world just fits in the view. */
    public double fitZoom() {
        return FIT_SLACK * Math.min(viewWidth / worldWidth, viewHeight / worldHeight);
    }

    public double centerX() {
        return centerX;
    }

    public double centerY() {
        return centerY;
    }

    /** Pixels per world unit. */
    public double zoom() {
        return zoom;
    }

    public int viewWidth() {
        return viewWidth;
    }

    public int viewHeight() {
        return viewHeight;
    }

    public void resize(int viewWidth, int viewHeight) {
        this.viewWidth = viewWidth;
        this.viewHeight = viewHeight;
        clamp();
    }

    public void set(double centerX, double centerY, double zoom) {
        this.centerX = centerX;
        this.centerY = centerY;
        this.zoom = Math.max(fitZoom(), Math.min(MAX_ZOOM, zoom));
        clamp();
    }

    /** The world x under a screen x. */
    public double worldX(double screenX) {
        return centerX + (screenX - viewWidth / 2.0) / zoom;
    }

    /** The world y under a screen y (screen y points down). */
    public double worldY(double screenY) {
        return centerY - (screenY - viewHeight / 2.0) / zoom;
    }

    /** The screen x of a world x (the inverse of {@link #worldX}). */
    public double screenX(double worldX) {
        return (worldX - centerX) * zoom + viewWidth / 2.0;
    }

    /** The screen y (pointing down) of a world y (the inverse of {@link #worldY}). */
    public double screenY(double worldY) {
        return (centerY - worldY) * zoom + viewHeight / 2.0;
    }

    /** Drags the map by a screen movement: the content follows the pointer. */
    public void panByPixels(double dx, double dy) {
        centerX -= dx / zoom;
        centerY += dy / zoom;
        clamp();
    }

    /** Multiplies the zoom by {@code factor}, keeping the world point under the screen position fixed. */
    public void zoomAt(double screenX, double screenY, double factor) {
        double anchorX = worldX(screenX);
        double anchorY = worldY(screenY);
        zoom = Math.max(fitZoom(), Math.min(MAX_ZOOM, zoom * factor));
        centerX = anchorX - (screenX - viewWidth / 2.0) / zoom;
        centerY = anchorY + (screenY - viewHeight / 2.0) / zoom;
        clamp();
    }

    private void clamp() {
        zoom = Math.max(fitZoom(), Math.min(MAX_ZOOM, zoom));
        double halfWidth = viewWidth / (2 * zoom);
        double halfHeight = viewHeight / (2 * zoom);
        centerX = worldWidth <= 2 * halfWidth ? worldWidth / 2 : Math.max(halfWidth, Math.min(worldWidth - halfWidth, centerX));
        centerY = worldHeight <= 2 * halfHeight ? worldHeight / 2 : Math.max(halfHeight, Math.min(worldHeight - halfHeight, centerY));
    }
}
```

**`game/src/main/java/worldsim/game/ProvinceBorders.java`**

```java
package worldsim.game;

import java.util.Arrays;
import java.util.List;
import worldsim.world.HexCoord;
import worldsim.world.HexGrid;
import worldsim.world.World;

/**
 * Line segments along province borders, in world units, as {@code x1, y1, x2, y2} groups in one
 * array. Corner {@code k} of a hex lies between the neighbours in directions {@code k - 1} and
 * {@code k} (directions in the order of {@link HexCoord#neighbors()}), so the edge shared with the
 * neighbour in direction {@code d} runs from corner {@code (d + 5) % 6} to corner {@code d}.
 */
public final class ProvinceBorders {

    private ProvinceBorders() {}

    /** Every edge between two tiles that belong to different provinces (each edge once). */
    public static float[] between(World world, HexLayout layout) {
        HexGrid grid = world.grid();
        float[] out = new float[0];
        int used = 0;
        for (int tile = 0; tile < grid.size(); tile++) {
            int province = world.tile(tile).provinceId();
            if (province < 0) {
                continue;
            }
            List<HexCoord> around = grid.coord(tile).neighbors();
            for (int d = 0; d < 6; d++) {
                HexCoord other = around.get(d);
                if (!grid.inBounds(other.col(), other.row())) {
                    continue;
                }
                int neighbor = grid.index(other);
                int neighborProvince = world.tile(neighbor).provinceId();
                if (neighborProvince >= 0 && neighborProvince != province && tile < neighbor) {
                    out = ensure(out, used + 4);
                    used = putEdge(out, used, layout, tile, d);
                }
            }
        }
        return Arrays.copyOf(out, used);
    }

    /** Every edge of the province's tiles whose neighbour is not in the province (or is off the map). */
    public static float[] outline(World world, HexLayout layout, int provinceId) {
        HexGrid grid = world.grid();
        float[] out = new float[0];
        int used = 0;
        for (int tile : world.province(provinceId).tiles()) {
            List<HexCoord> around = grid.coord(tile).neighbors();
            for (int d = 0; d < 6; d++) {
                HexCoord other = around.get(d);
                boolean inside = grid.inBounds(other.col(), other.row())
                        && world.tile(grid.index(other)).provinceId() == provinceId;
                if (!inside) {
                    out = ensure(out, used + 4);
                    used = putEdge(out, used, layout, tile, d);
                }
            }
        }
        return Arrays.copyOf(out, used);
    }

    private static float[] ensure(float[] array, int needed) {
        return needed <= array.length ? array : Arrays.copyOf(array, Math.max(needed, array.length * 2 + 64));
    }

    private static int putEdge(float[] out, int at, HexLayout layout, int tile, int direction) {
        int from = (direction + 5) % 6;
        double cx = layout.centerX(tile);
        double cy = layout.centerY(tile);
        out[at] = (float) (cx + layout.cornerOffsetX(from));
        out[at + 1] = (float) (cy + layout.cornerOffsetY(from));
        out[at + 2] = (float) (cx + layout.cornerOffsetX(direction));
        out[at + 3] = (float) (cy + layout.cornerOffsetY(direction));
        return at + 4;
    }
}
```

**`game/src/main/java/worldsim/game/MapPicker.java`**

```java
package worldsim.game;

import worldsim.world.World;

/** Finds what is under a screen position. */
public final class MapPicker {

    private MapPicker() {}

    /** The tile under a screen position (y pointing down), or -1 if it is outside the map. */
    public static int tileAt(HexLayout layout, CameraModel camera, int screenX, int screenY) {
        return layout.tileAt(camera.worldX(screenX), camera.worldY(screenY));
    }

    /** The province under a screen position, or -1 over salt water or outside the map. */
    public static int provinceAt(World world, HexLayout layout, CameraModel camera, int screenX, int screenY) {
        int tile = tileAt(layout, camera, screenX, screenY);
        return tile < 0 ? -1 : world.tile(tile).provinceId();
    }
}
```

**`game/src/main/java/worldsim/game/OverlayRenderer.java`**

```java
package worldsim.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;

/**
 * Draws what sits on top of the map: province borders, the selected province's outline and a
 * marker with the population for every founding camp. Line widths and marker sizes are constant in
 * screen pixels, whatever the zoom.
 */
public final class OverlayRenderer {

    private static final float BORDER_PIXELS = 1.2f;
    private static final float OUTLINE_PIXELS = 3.0f;
    private static final float MARKER_RADIUS_PIXELS = 9f;
    private static final float MARKER_CORE_PIXELS = 5.5f;
    private static final float LABEL_GAP_PIXELS = 22f;

    private final World world;
    private final HexLayout layout;
    private final float[] borders;
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont font = new BitmapFont();
    private final GlyphLayout glyphs = new GlyphLayout();
    private Style style;
    private int outlinedProvince = -1;
    private float[] outline = new float[0];

    public OverlayRenderer(World world, HexLayout layout, Style style) {
        this.world = world;
        this.layout = layout;
        this.style = style;
        this.borders = ProvinceBorders.between(world, layout);
    }

    public void setStyle(Style style) {
        this.style = style;
    }

    /** The font used for labels, so the user interface can share it. */
    public BitmapFont font() {
        return font;
    }

    public void draw(OrthographicCamera camera, CameraModel view, Snapshot snapshot, int selectedProvince) {
        if (selectedProvince != outlinedProvince) {
            outlinedProvince = selectedProvince;
            outline = selectedProvince < 0 ? new float[0] : ProvinceBorders.outline(world, layout, selectedProvince);
        }
        float pixel = (float) (1.0 / view.zoom());
        shapes.setProjectionMatrix(camera.combined);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(toColor(style.color("overlay.provinceBorder")));
        lines(borders, BORDER_PIXELS * pixel);
        shapes.setColor(toColor(style.color("overlay.selection")));
        lines(outline, OUTLINE_PIXELS * pixel);
        for (CampSnapshot camp : snapshot.camps()) {
            int home = homeTile(camp.settlementId());
            if (home < 0) {
                continue;
            }
            float x = (float) layout.centerX(home);
            float y = (float) layout.centerY(home);
            shapes.setColor(toColor(style.color("overlay.marker")));
            shapes.circle(x, y, MARKER_RADIUS_PIXELS * pixel, 16);
            shapes.setColor(toColor(style.color("overlay.markerText")));
            shapes.circle(x, y, MARKER_CORE_PIXELS * pixel, 16);
        }
        shapes.end();

        batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0, 0, view.viewWidth(), view.viewHeight()));
        batch.begin();
        for (CampSnapshot camp : snapshot.camps()) {
            int home = homeTile(camp.settlementId());
            if (home < 0) {
                continue;
            }
            double screenX = view.screenX(layout.centerX(home));
            double screenY = view.screenY(layout.centerY(home));
            if (screenX < -50 || screenX > view.viewWidth() + 50 || screenY < -50 || screenY > view.viewHeight() + 50) {
                continue;
            }
            float baseline = (float) (view.viewHeight() - screenY) + LABEL_GAP_PIXELS;
            glyphs.setText(font, Integer.toString(camp.population()));
            float left = (float) screenX - glyphs.width / 2;
            font.setColor(toColor(style.color("overlay.markerText")));
            font.draw(batch, glyphs, left + 1, baseline - 1);
            font.setColor(toColor(style.color("overlay.marker")));
            font.draw(batch, glyphs, left, baseline);
        }
        batch.end();
    }

    private void lines(float[] segments, float width) {
        for (int i = 0; i + 3 < segments.length; i += 4) {
            shapes.rectLine(segments[i], segments[i + 1], segments[i + 2], segments[i + 3], width);
        }
    }

    private int homeTile(int settlementId) {
        for (Settlement settlement : world.settlements()) {
            if (settlement.id() == settlementId && settlement.kind() == SettlementKind.FOUNDING) {
                return settlement.homeTile();
            }
        }
        return -1;
    }

    private static Color toColor(int rgb) {
        return new Color(((rgb >> 16) & 0xff) / 255f, ((rgb >> 8) & 0xff) / 255f, (rgb & 0xff) / 255f, 1f);
    }

    public void dispose() {
        shapes.dispose();
        batch.dispose();
        font.dispose();
    }
}
```

Replace `WorldSimApp.java`:

**`game/src/main/java/worldsim/game/WorldSimApp.java`**

```java
package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.ScreenUtils;
import java.io.IOException;
import worldsim.sim.Simulation;
import worldsim.sim.SimulationRunner;
import worldsim.world.World;
import worldsim.world.gen.WorldGenerator;

/** The viewer application: generates the world, runs the simulation and draws the map. */
public final class WorldSimApp extends ApplicationAdapter {

    private final LaunchOptions options;
    private Style style;
    private World world;
    private SimulationRunner runner;
    private HexLayout layout;
    private CameraModel cameraModel;
    private OrthographicCamera camera;
    private MapMesh mapMesh;
    private OverlayRenderer overlay;
    private int selectedProvince = -1;
    private MapMode mode = MapMode.TERRAIN;
    private MapInputHandler input;

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void create() {
        style = loadStyle();
        world = WorldGenerator.generate(options.config());
        runner = new SimulationRunner(Simulation.create(world));
        runner.start();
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
                runner.setPaused(!runner.isPaused());
            }

            @Override
            public void reloadStyle() {
                style = loadStyle();
                overlay.setStyle(style);
                refreshColors();
            }

            @Override
            public void clearSelection() {
                selectedProvince = -1;
            }
        });
        Gdx.input.setInputProcessor(input);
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
        mapMesh.setColors(TileColorizer.colors(world, mode, runner.snapshot(), style));
    }

    @Override
    public void resize(int width, int height) {
        if (width > 0 && height > 0) {
            cameraModel.resize(width, height);
        }
    }

    @Override
    public void render() {
        int background = style.color("ui.background");
        ScreenUtils.clear(
                ((background >> 16) & 0xff) / 255f, ((background >> 8) & 0xff) / 255f, (background & 0xff) / 255f, 1f);
        double zoom = cameraModel.zoom();
        camera.setToOrtho(false, (float) (cameraModel.viewWidth() / zoom), (float) (cameraModel.viewHeight() / zoom));
        camera.position.set((float) cameraModel.centerX(), (float) cameraModel.centerY(), 0f);
        camera.update();
        mapMesh.render(camera.combined);
        overlay.draw(camera, cameraModel, runner.snapshot(), selectedProvince);
    }

    @Override
    public void dispose() {
        runner.stop();
        mapMesh.dispose();
        overlay.dispose();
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

    SimulationRunner runner() {
        return runner;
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
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: `BUILD SUCCESSFUL`; 4 `ProvinceBordersTest`, 3 `MapPickerTest`, 8 `CameraModelTest` and 5 `WorldSimAppSmokeTest` tests `PASSED`.

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add game
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add province borders, picking and camp markers"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

(Nothing in this task is a checkpoint: borders and markers are first looked at in checkpoint 3, together with the top bar that lets the camps run.)

---

### Task 9: Top bar and time controls

**Files:**
- Create: `game/src/main/java/worldsim/game/HudText.java`, `game/src/main/java/worldsim/game/UiSkin.java`, `game/src/main/java/worldsim/game/Hud.java`
- Modify: `game/src/main/java/worldsim/game/WorldSimApp.java` (input multiplexer, HUD updates, F5 rebuilds the HUD)
- Test: `game/src/test/java/worldsim/game/HudTextTest.java`, `game/src/test/java/worldsim/game/HudTest.java`; Modify: `game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java`

**Interfaces:**
- Consumes: `Snapshot` (Task 2), `Speed`, `SimulationRunner` (Task 3), `Style` (Task 5), `MapMode` (Task 6).
- Produces: `HudText.date(Snapshot)` (`"Year 2, month 3, day 15"`), `population(Snapshot)` (`"Population 400"` with thousands separators, locale independent), `speed(Speed)` (`"1x"`, `"2x"`, `"5x"`, `"Max"`), `status(boolean paused, Speed)` (`"Paused"` or `"Running 2x"`). `UiSkin.create(Style)`: a scene2d `Skin` built in code. `Hud(Style, Hud.Actions)` with `interface Actions { void togglePause(); void setSpeed(Speed); }` (Task 10 adds `setMode(MapMode)`): `stage()`, `resize(int, int)`, `update(Snapshot, boolean paused, Speed)`, `draw(float delta)`, `dispose()`; actors are named (`date`, `status`, `population`, `pause`, `speed-X1` to `speed-MAX`) so tests can find them. The window input is `InputMultiplexer(hud.stage(), input)`: the HUD sees events first. Because the clock can now run, `WorldSimApp` also keeps the happiness map current: while that mode shows, its colours are recomputed when the simulated day has changed, at most every `COLOR_REFRESH_SECONDS` = 0.25 seconds (package-private `coloredDay()` lets a test see it).

- [ ] **Step 1: Write the failing tests**

**`game/src/test/java/worldsim/game/HudTextTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

class HudTextTest {

    private static Snapshot snapshot(long day, int... populations) {
        CampSnapshot[] camps = new CampSnapshot[populations.length];
        for (int i = 0; i < camps.length; i++) {
            camps[i] = new CampSnapshot(i, "Camp" + i, i, populations[i], 12, 0.7, 0.7, 100, 1, 0, 0);
        }
        return new Snapshot(day, List.of(camps));
    }

    @Test
    void theDateStartsWithACapitalLetter() {
        assertThat(HudText.date(snapshot(100, 50))).isEqualTo("Year 1, month 4, day 11");
    }

    @Test
    void populationIsTheTotalOfAllCampsWithThousandsSeparators() {
        assertThat(HudText.population(snapshot(0, 500, 700, 300))).isEqualTo("Population 1,500");
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertThat(HudText.population(snapshot(0, 1200))).isEqualTo("Population 1,200");
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void speedsAndStatusReadNaturally() {
        assertThat(HudText.speed(Speed.X1)).isEqualTo("1x");
        assertThat(HudText.speed(Speed.X5)).isEqualTo("5x");
        assertThat(HudText.speed(Speed.MAX)).isEqualTo("Max");
        assertThat(HudText.status(true, Speed.X2)).isEqualTo("Paused");
        assertThat(HudText.status(false, Speed.X2)).isEqualTo("Running 2x");
        assertThat(HudText.status(false, Speed.MAX)).isEqualTo("Running Max");
    }
}
```

**`game/src/test/java/worldsim/game/HudTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

class HudTest {

    private static final Snapshot SNAPSHOT =
            new Snapshot(100, List.of(new CampSnapshot(0, "A", 0, 60, 12, 0.7, 0.7, 100, 1, 0, 0)));

    private static void click(Actor actor) {
        actor.fire(new ChangeListener.ChangeEvent());
    }

    private static String text(Hud hud, String name) {
        Actor actor = hud.stage().getRoot().findActor(name);
        return actor instanceof Label label ? label.getText().toString() : ((TextButton) actor).getText().toString();
    }

    @Test
    void theTopBarShowsTheDateStatusAndPopulation() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {}

                    @Override
                    public void setSpeed(Speed speed) {}
                });
                hud.resize(1280, 800);
                hud.update(SNAPSHOT, true, Speed.X1);
                assertThat(text(hud, "date")).isEqualTo("Year 1, month 4, day 11");
                assertThat(text(hud, "status")).isEqualTo("Paused");
                assertThat(text(hud, "population")).isEqualTo("Population 60");
                assertThat(text(hud, "pause")).isEqualTo("Play");
                hud.update(SNAPSHOT, false, Speed.X5);
                assertThat(text(hud, "status")).isEqualTo("Running 5x");
                assertThat(text(hud, "pause")).isEqualTo("Pause");
                assertThat(((TextButton) hud.stage().getRoot().findActor("speed-X5")).isChecked()).isTrue();
                assertThat(((TextButton) hud.stage().getRoot().findActor("speed-X1")).isChecked()).isFalse();
                hud.draw(0.016f);
                hud.dispose();
            }
        }, 1);
    }

    @Test
    void theButtonsCallTheActions() {
        List<String> calls = new ArrayList<>();
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {
                        calls.add("pause");
                    }

                    @Override
                    public void setSpeed(Speed speed) {
                        calls.add("speed " + speed);
                    }
                });
                click(hud.stage().getRoot().findActor("pause"));
                click(hud.stage().getRoot().findActor("speed-X2"));
                click(hud.stage().getRoot().findActor("speed-MAX"));
                hud.dispose();
            }
        }, 1);
        assertThat(calls).containsExactly("pause", "speed X2", "speed MAX");
    }
}
```

Replace `WorldSimAppSmokeTest.java`:

**`game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import org.junit.jupiter.api.Test;
import worldsim.sim.Speed;

class WorldSimAppSmokeTest {

    @Test
    void theAppCreatesRendersAndDisposesWithoutAWindow() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        HeadlessHarness.run(app, 5);
        assertThat(app.options().config().seed()).isEqualTo(1);
    }

    @Test
    void panZoomAndModeKeysWorkThroughTheRenderLoop() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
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
    void clickingACampSelectsItsProvinceAndEscapeClearsIt() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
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
    void spaceTogglesThePausedFlag() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        boolean[] states = new boolean[2];
        HeadlessHarness.run(app, 1280, 800, 2, listener -> {
            states[0] = app.runner().isPaused();
            app.inputHandler().keyDown(Input.Keys.SPACE);
            states[1] = app.runner().isPaused();
        });
        assertThat(states[0]).isTrue();
        assertThat(states[1]).isFalse();
    }

    @Test
    void theTopBarButtonsControlTheRunner() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        Object[] seen = new Object[3];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            app.hud().stage().getRoot().findActor("speed-X5").fire(new ChangeListener.ChangeEvent());
            seen[0] = app.runner().speed();
            seen[1] = app.runner().isPaused();
            app.hud().stage().getRoot().findActor("pause").fire(new ChangeListener.ChangeEvent());
            seen[2] = app.runner().isPaused();
        });
        assertThat(seen[0]).isEqualTo(Speed.X5);
        assertThat(seen[1]).isEqualTo(false);
        assertThat(seen[2]).isEqualTo(true);
    }

    @Test
    void reloadingTheStyleKeepsTheWindowWorking() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        HeadlessHarness.run(app, 1280, 800, 4, listener -> {
            app.inputHandler().keyDown(Input.Keys.F5);
            app.inputHandler().keyDown(Input.Keys.NUM_2);
        });
        assertThat(app.mode()).isEqualTo(MapMode.PROVINCE);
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
    void theHappinessMapIsRecolouredAsDaysPass() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        HeadlessHarness.run(app, 1280, 800, 90, listener -> {
            app.inputHandler().keyDown(Input.Keys.NUM_4);
            app.runner().setSpeed(Speed.MAX);
            app.runner().setPaused(false);
        });
        assertThat(app.mode()).isEqualTo(MapMode.HAPPINESS);
        assertThat(app.coloredDay()).isGreaterThan(0);
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:compileTestJava`

Expected: FAIL with `cannot find symbol` for `HudText`, `Hud` and the new app accessors.

- [ ] **Step 3: Implement**

**`game/src/main/java/worldsim/game/HudText.java`**

```java
package worldsim.game;

import java.util.Locale;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

/** The words shown in the top bar. Pure, so it can be tested without a window. */
public final class HudText {

    private HudText() {}

    public static String date(Snapshot snapshot) {
        String date = snapshot.date();
        return Character.toUpperCase(date.charAt(0)) + date.substring(1);
    }

    public static String population(Snapshot snapshot) {
        return String.format(Locale.ROOT, "Population %,d", snapshot.totalPopulation());
    }

    public static String speed(Speed speed) {
        return speed.isMax() ? "Max" : speed.daysPerSecond() + "x";
    }

    public static String status(boolean paused, Speed speed) {
        return paused ? "Paused" : "Running " + speed(speed);
    }
}
```

**`game/src/main/java/worldsim/game/UiSkin.java`**

```java
package worldsim.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;

/**
 * Builds the scene2d skin in code from the libGDX default font and solid colours, so the viewer
 * needs no asset files. The skin owns its font and texture; disposing the skin disposes both.
 */
public final class UiSkin {

    private static final float FONT_SCALE = 1.15f;
    private static final float PANEL_ALPHA = 0.92f;

    private UiSkin() {}

    public static Skin create(Style style) {
        Skin skin = new Skin();
        BitmapFont font = new BitmapFont();
        font.getData().setScale(FONT_SCALE);
        skin.add("default-font", font, BitmapFont.class);

        Pixmap pixel = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixel.setColor(Color.WHITE);
        pixel.fill();
        skin.add("white", new Texture(pixel));
        pixel.dispose();

        Color text = color(style.color("ui.text"), 1f);
        skin.add("default", new Label.LabelStyle(font, text));
        skin.add("panel", skin.newDrawable("white", color(style.color("ui.panel"), PANEL_ALPHA)), Drawable.class);

        TextButton.TextButtonStyle button = new TextButton.TextButtonStyle();
        button.font = font;
        button.fontColor = text;
        button.up = skin.newDrawable("white", color(style.color("ui.button"), 1f));
        button.down = skin.newDrawable("white", color(style.color("ui.accent"), 1f));
        button.checked = skin.newDrawable("white", color(style.color("ui.buttonActive"), 1f));
        button.over = skin.newDrawable("white", color(style.color("ui.button"), 1f).lerp(Color.WHITE, 0.15f));
        skin.add("default", button);
        return skin;
    }

    static Color color(int rgb, float alpha) {
        return new Color(((rgb >> 16) & 0xff) / 255f, ((rgb >> 8) & 0xff) / 255f, (rgb & 0xff) / 255f, alpha);
    }
}
```

**`game/src/main/java/worldsim/game/Hud.java`**

```java
package worldsim.game;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import java.util.EnumMap;
import java.util.Map;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

/** The user interface drawn over the map: a top bar with the date, pause, speed and population. */
public final class Hud {

    /** What the buttons do. */
    public interface Actions {
        void togglePause();

        void setSpeed(Speed speed);
    }

    private static final float PAD = 8f;

    private final Stage stage = new Stage(new ScreenViewport());
    private final Skin skin;
    private final Label dateLabel;
    private final Label statusLabel;
    private final Label populationLabel;
    private final TextButton pauseButton;
    private final Map<Speed, TextButton> speedButtons = new EnumMap<>(Speed.class);

    public Hud(Style style, Actions actions) {
        skin = UiSkin.create(style);
        dateLabel = new Label("", skin);
        dateLabel.setName("date");
        statusLabel = new Label("", skin);
        statusLabel.setName("status");
        populationLabel = new Label("", skin);
        populationLabel.setName("population");

        pauseButton = button("Pause", "pause");
        pauseButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                actions.togglePause();
            }
        });

        Table bar = new Table(skin);
        bar.setBackground("panel");
        bar.pad(PAD);
        bar.add(dateLabel).left().width(260f);
        bar.add(statusLabel).left().width(150f);
        bar.add(pauseButton).padRight(PAD).width(90f);
        for (Speed speed : Speed.values()) {
            TextButton speedButton = button(HudText.speed(speed), "speed-" + speed.name());
            speedButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    actions.setSpeed(speed);
                }
            });
            speedButtons.put(speed, speedButton);
            bar.add(speedButton).padRight(PAD / 2).width(56f);
        }
        bar.add().expandX();
        bar.add(populationLabel).right();

        Table root = new Table();
        root.setFillParent(true);
        root.top();
        root.add(bar).growX();
        root.row();
        root.add().expand();
        stage.addActor(root);
    }

    private TextButton button(String text, String name) {
        TextButton button = new TextButton(text, skin);
        button.setName(name);
        button.setProgrammaticChangeEvents(false);
        return button;
    }

    public Stage stage() {
        return stage;
    }

    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    /** Refreshes every label and button state from the latest simulation state. */
    public void update(Snapshot snapshot, boolean paused, Speed speed) {
        dateLabel.setText(HudText.date(snapshot));
        statusLabel.setText(HudText.status(paused, speed));
        populationLabel.setText(HudText.population(snapshot));
        pauseButton.setText(paused ? "Play" : "Pause");
        for (Map.Entry<Speed, TextButton> entry : speedButtons.entrySet()) {
            entry.getValue().setChecked(entry.getKey() == speed);
        }
    }

    public void draw(float delta) {
        stage.act(delta);
        stage.draw();
    }

    public void dispose() {
        stage.dispose();
        skin.dispose();
    }
}
```

Replace `WorldSimApp.java`:

**`game/src/main/java/worldsim/game/WorldSimApp.java`**

```java
package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.ScreenUtils;
import java.io.IOException;
import worldsim.sim.Simulation;
import worldsim.sim.SimulationRunner;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.World;
import worldsim.world.gen.WorldGenerator;

/** The viewer application: generates the world, runs the simulation and draws the map. */
public final class WorldSimApp extends ApplicationAdapter {

    /** While the happiness map shows, its colours are recomputed at most this often (in seconds) as days pass. */
    static final float COLOR_REFRESH_SECONDS = 0.25f;

    private final LaunchOptions options;
    private Style style;
    private World world;
    private SimulationRunner runner;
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

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void create() {
        style = loadStyle();
        world = WorldGenerator.generate(options.config());
        runner = new SimulationRunner(Simulation.create(world));
        runner.start();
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
                runner.setPaused(!runner.isPaused());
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
    }

    private Hud newHud() {
        Hud created = new Hud(style, new Hud.Actions() {
            @Override
            public void togglePause() {
                runner.setPaused(!runner.isPaused());
            }

            @Override
            public void setSpeed(Speed speed) {
                runner.setSpeed(speed);
                runner.setPaused(false);
            }
        });
        created.resize(cameraModel.viewWidth(), cameraModel.viewHeight());
        return created;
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
        Snapshot snapshot = runner.snapshot();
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
            cameraModel.resize(width, height);
            hud.resize(width, height);
        }
    }

    @Override
    public void render() {
        int background = style.color("ui.background");
        ScreenUtils.clear(
                ((background >> 16) & 0xff) / 255f, ((background >> 8) & 0xff) / 255f, (background & 0xff) / 255f, 1f);
        double zoom = cameraModel.zoom();
        camera.setToOrtho(false, (float) (cameraModel.viewWidth() / zoom), (float) (cameraModel.viewHeight() / zoom));
        camera.position.set((float) cameraModel.centerX(), (float) cameraModel.centerY(), 0f);
        camera.update();
        mapMesh.render(camera.combined);
        overlay.draw(camera, cameraModel, runner.snapshot(), selectedProvince);
        Snapshot snapshot = runner.snapshot();
        keepHappinessMapCurrent(snapshot, Gdx.graphics.getDeltaTime());
        hud.update(snapshot, runner.isPaused(), runner.speed());
        hud.draw(Gdx.graphics.getDeltaTime());
    }

    @Override
    public void dispose() {
        runner.stop();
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

    SimulationRunner runner() {
        return runner;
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

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: `BUILD SUCCESSFUL`; 3 `HudTextTest`, 2 `HudTest` and 8 `WorldSimAppSmokeTest` tests `PASSED`.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 277 tests `PASSED` in total, no compiler warnings.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add game
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the top bar with date, pause, speed and population"
```

- [ ] **Step 6: Checkpoint 3 (the user runs it)**

Ask the user to run `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run --args="--seed 1"` and report what they see (see the checkpoint table: top bar, borders, eight camp markers, Space or Play starts the clock, Max is fast, clicking outlines a province, happiness mode recolours as time passes). One question: Done or Not done. If Not done, ask what is wrong and debug before Task 10. On Done: `git -C /Users/mullaguri.thanuj/projects/worldsim push origin main`.

---

### Task 10: Province panel and map mode buttons

**Files:**
- Create: `game/src/main/java/worldsim/game/ProvincePanelModel.java`
- Modify: `game/src/main/java/worldsim/game/Hud.java` (panel and mode buttons), `game/src/main/java/worldsim/game/WorldSimApp.java`
- Test: `game/src/test/java/worldsim/game/ProvincePanelModelTest.java`; Modify: `game/src/test/java/worldsim/game/HudTest.java`, `game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java`

**Interfaces:**
- Consumes: Task 9's `Hud`; `World.province(int)`, `Province.name()`, `Province.stats()` (`landTiles()`, `fertility()`, `defenseBonus()`, `movementCost()`, `tiles(ResourceType)`), `World.settlementIn(int)`, `Snapshot.campInProvince(int)`.
- Produces: `ProvincePanelModel.of(World, Snapshot, int provinceId)` returning `Panel(String title, List<String> lines)` with `body()` (lines joined by newlines): land tiles, soil fertility, defence bonus and movement cost, tiles per resource, and for a province with a settlement its name and kind, and for one with a camp the people and households, happiness and approval, food stored and the fed share, births and deaths. `Hud.update(Snapshot, boolean paused, Speed, MapMode, ProvincePanelModel.Panel panel)` (null panel hides it); mode buttons `mode-TERRAIN` to `mode-HAPPINESS` at the bottom left call `Actions.setMode`, and the current mode's button shows as selected; the panel sits at the right, 340 pixels wide.

- [ ] **Step 1: Write the failing tests**

**`game/src/test/java/worldsim/game/ProvincePanelModelTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.world.Province;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class ProvincePanelModelTest {

    private static final World WORLD = WorldGenerator.generate(new WorldGenConfig(7, 60, 40, 0.40, 10, 2, 3));

    private static Snapshot campIn(int provinceId) {
        return new Snapshot(0, List.of(new CampSnapshot(0, "Camp", provinceId, 1234, 20, 0.7461, 0.6, 5678.4, 0.93, 12, 8)));
    }

    private static Province provinceWithoutSettlement() {
        return WORLD.provinces().stream().filter(p -> WORLD.settlementIn(p.id()).isEmpty()).findFirst().orElseThrow();
    }

    @Test
    void theTitleIsTheProvinceName() {
        Province province = WORLD.province(3);
        assertThat(ProvincePanelModel.of(WORLD, campIn(0), 3).title()).isEqualTo(province.name());
    }

    @Test
    void everyProvinceListsItsTilesFertilityAndEveryResource() {
        Province province = provinceWithoutSettlement();
        ProvincePanelModel.Panel panel = ProvincePanelModel.of(WORLD, campIn(-1), province.id());
        assertThat(panel.lines().get(0)).isEqualTo("Land tiles: " + province.stats().landTiles());
        assertThat(panel.body()).contains("Soil fertility: ").contains("Defence bonus: ").contains("Movement cost: ");
        for (ResourceType type : ResourceType.values()) {
            assertThat(panel.body()).contains(ProvincePanelModel.resourceName(type) + ": " + province.stats().tiles(type) + " tiles");
        }
    }

    @Test
    void aProvinceWithoutASettlementOrCampShowsNeitherSection() {
        ProvincePanelModel.Panel panel = ProvincePanelModel.of(WORLD, campIn(-1), provinceWithoutSettlement().id());
        assertThat(panel.body()).doesNotContain("founding camp").doesNotContain("village").doesNotContain("People:");
    }

    @Test
    void aVillageShowsItsNameButNoCampFigures() {
        Settlement village = WORLD.settlements().stream().filter(s -> s.kind() == SettlementKind.VILLAGE).findFirst().orElseThrow();
        ProvincePanelModel.Panel panel = ProvincePanelModel.of(WORLD, campIn(-1), village.provinceId());
        assertThat(panel.body()).contains(village.name() + " (village)").doesNotContain("People:");
    }

    @Test
    void aCampProvinceShowsThePeopleHappinessApprovalFoodAndHistory() {
        Settlement founder = WORLD.settlements().stream().filter(s -> s.kind() == SettlementKind.FOUNDING).findFirst().orElseThrow();
        ProvincePanelModel.Panel panel = ProvincePanelModel.of(WORLD, campIn(founder.provinceId()), founder.provinceId());
        assertThat(panel.body())
                .contains(founder.name() + " (founding camp)")
                .contains("People: 1,234 in 20 households")
                .contains("Happiness: 75%   Approval: 60%")
                .contains("Food stored: 5,678   Fed: 93%")
                .contains("Births: 12   Deaths: 8");
    }

    @Test
    void theBodyJoinsTheLinesAndTheLinesCannotBeChanged() {
        ProvincePanelModel.Panel panel = new ProvincePanelModel.Panel("T", List.of("a", "", "b"));
        assertThat(panel.body()).isEqualTo("a\n\nb");
    }
}
```

Replace `HudTest.java`:

**`game/src/test/java/worldsim/game/HudTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

class HudTest {

    private static final Snapshot SNAPSHOT =
            new Snapshot(100, List.of(new CampSnapshot(0, "A", 0, 60, 12, 0.7, 0.7, 100, 1, 0, 0)));

    private static void click(Actor actor) {
        actor.fire(new ChangeListener.ChangeEvent());
    }

    private static String text(Hud hud, String name) {
        Actor actor = hud.stage().getRoot().findActor(name);
        return actor instanceof Label label ? label.getText().toString() : ((TextButton) actor).getText().toString();
    }

    @Test
    void theTopBarShowsTheDateStatusAndPopulation() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {}

                    @Override
                    public void setSpeed(Speed speed) {}

                    @Override
                    public void setMode(MapMode mode) {}
                });
                hud.resize(1280, 800);
                hud.update(SNAPSHOT, true, Speed.X1, MapMode.TERRAIN, null);
                assertThat(text(hud, "date")).isEqualTo("Year 1, month 4, day 11");
                assertThat(text(hud, "status")).isEqualTo("Paused");
                assertThat(text(hud, "population")).isEqualTo("Population 60");
                assertThat(text(hud, "pause")).isEqualTo("Play");
                hud.update(SNAPSHOT, false, Speed.X5, MapMode.RESOURCE, null);
                assertThat(text(hud, "status")).isEqualTo("Running 5x");
                assertThat(text(hud, "pause")).isEqualTo("Pause");
                assertThat(((TextButton) hud.stage().getRoot().findActor("speed-X5")).isChecked()).isTrue();
                assertThat(((TextButton) hud.stage().getRoot().findActor("speed-X1")).isChecked()).isFalse();
                assertThat(((TextButton) hud.stage().getRoot().findActor("mode-RESOURCE")).isChecked()).isTrue();
                assertThat(((TextButton) hud.stage().getRoot().findActor("mode-TERRAIN")).isChecked()).isFalse();
                hud.draw(0.016f);
                hud.dispose();
            }
        }, 1);
    }

    @Test
    void theProvincePanelAppearsOnlyWhileAProvinceIsSelected() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {}

                    @Override
                    public void setSpeed(Speed speed) {}

                    @Override
                    public void setMode(MapMode mode) {}
                });
                hud.resize(1280, 800);
                Actor title = hud.stage().getRoot().findActor("province-title");
                hud.update(SNAPSHOT, true, Speed.X1, MapMode.TERRAIN, null);
                assertThat(title.getParent().isVisible()).isFalse();
                hud.update(SNAPSHOT, true, Speed.X1, MapMode.TERRAIN,
                        new ProvincePanelModel.Panel("Eastmoor", List.of("Land tiles: 80", "Fishing: 5 tiles")));
                assertThat(title.getParent().isVisible()).isTrue();
                assertThat(text(hud, "province-title")).isEqualTo("Eastmoor");
                assertThat(text(hud, "province-body")).isEqualTo("Land tiles: 80\nFishing: 5 tiles");
                hud.draw(0.016f);
                hud.dispose();
            }
        }, 1);
    }

    @Test
    void theButtonsCallTheActions() {
        List<String> calls = new ArrayList<>();
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {
                        calls.add("pause");
                    }

                    @Override
                    public void setSpeed(Speed speed) {
                        calls.add("speed " + speed);
                    }

                    @Override
                    public void setMode(MapMode mode) {
                        calls.add("mode " + mode);
                    }
                });
                click(hud.stage().getRoot().findActor("pause"));
                click(hud.stage().getRoot().findActor("speed-X2"));
                click(hud.stage().getRoot().findActor("speed-MAX"));
                click(hud.stage().getRoot().findActor("mode-HAPPINESS"));
                hud.dispose();
            }
        }, 1);
        assertThat(calls).containsExactly("pause", "speed X2", "speed MAX", "mode HAPPINESS");
    }
}
```

Replace `WorldSimAppSmokeTest.java`:

**`game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import worldsim.world.Settlement;
import org.junit.jupiter.api.Test;
import worldsim.sim.Speed;

class WorldSimAppSmokeTest {

    @Test
    void theAppCreatesRendersAndDisposesWithoutAWindow() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        HeadlessHarness.run(app, 5);
        assertThat(app.options().config().seed()).isEqualTo(1);
    }

    @Test
    void panZoomAndModeKeysWorkThroughTheRenderLoop() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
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
    void clickingACampSelectsItsProvinceAndEscapeClearsIt() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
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
    void selectingAProvinceShowsItsPanelAndTheModeButtonsSwitchTheMap() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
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
    void spaceTogglesThePausedFlag() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        boolean[] states = new boolean[2];
        HeadlessHarness.run(app, 1280, 800, 2, listener -> {
            states[0] = app.runner().isPaused();
            app.inputHandler().keyDown(Input.Keys.SPACE);
            states[1] = app.runner().isPaused();
        });
        assertThat(states[0]).isTrue();
        assertThat(states[1]).isFalse();
    }

    @Test
    void theTopBarButtonsControlTheRunner() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        Object[] seen = new Object[3];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            app.hud().stage().getRoot().findActor("speed-X5").fire(new ChangeListener.ChangeEvent());
            seen[0] = app.runner().speed();
            seen[1] = app.runner().isPaused();
            app.hud().stage().getRoot().findActor("pause").fire(new ChangeListener.ChangeEvent());
            seen[2] = app.runner().isPaused();
        });
        assertThat(seen[0]).isEqualTo(Speed.X5);
        assertThat(seen[1]).isEqualTo(false);
        assertThat(seen[2]).isEqualTo(true);
    }

    @Test
    void reloadingTheStyleKeepsTheWindowWorking() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        HeadlessHarness.run(app, 1280, 800, 4, listener -> {
            app.inputHandler().keyDown(Input.Keys.F5);
            app.inputHandler().keyDown(Input.Keys.NUM_2);
        });
        assertThat(app.mode()).isEqualTo(MapMode.PROVINCE);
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
    void theHappinessMapIsRecolouredAsDaysPass() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        HeadlessHarness.run(app, 1280, 800, 90, listener -> {
            app.inputHandler().keyDown(Input.Keys.NUM_4);
            app.runner().setSpeed(Speed.MAX);
            app.runner().setPaused(false);
        });
        assertThat(app.mode()).isEqualTo(MapMode.HAPPINESS);
        assertThat(app.coloredDay()).isGreaterThan(0);
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:compileTestJava`

Expected: FAIL with `cannot find symbol` for `ProvincePanelModel` and the new `Hud.update` signature.

- [ ] **Step 3: Implement**

**`game/src/main/java/worldsim/game/ProvincePanelModel.java`**

```java
package worldsim.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.world.Province;
import worldsim.world.ProvinceStats;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;

/** The text of the province panel: what the player sees about a selected province. Pure. */
public final class ProvincePanelModel {

    /** A panel: a title and one line per fact; an empty string is a gap. */
    public record Panel(String title, List<String> lines) {

        public Panel {
            lines = List.copyOf(lines);
        }

        public String body() {
            return String.join("\n", lines);
        }
    }

    private ProvincePanelModel() {}

    public static Panel of(World world, Snapshot snapshot, int provinceId) {
        Province province = world.province(provinceId);
        ProvinceStats stats = province.stats();
        List<String> lines = new ArrayList<>();
        lines.add("Land tiles: " + stats.landTiles());
        lines.add(String.format(Locale.ROOT, "Soil fertility: %.2f", stats.fertility()));
        lines.add(String.format(Locale.ROOT, "Defence bonus: %.2f   Movement cost: %.2f", stats.defenseBonus(), stats.movementCost()));
        for (ResourceType type : ResourceType.values()) {
            lines.add(String.format(Locale.ROOT, "%s: %d tiles", resourceName(type), stats.tiles(type)));
        }
        world.settlementIn(provinceId).ifPresent(settlement -> {
            lines.add("");
            lines.add(settlementLine(settlement));
        });
        snapshot.campInProvince(provinceId).ifPresent(camp -> {
            lines.addAll(campLines(camp));
        });
        return new Panel(province.name(), lines);
    }

    static String resourceName(ResourceType type) {
        return switch (type) {
            case TIMBER -> "Timber";
            case STONE -> "Stone";
            case CLAY -> "Clay";
            case ORE -> "Ore";
            case FERTILE_SOIL -> "Farmland";
            case FISH -> "Fishing";
        };
    }

    private static String settlementLine(Settlement settlement) {
        String kind = settlement.kind() == SettlementKind.FOUNDING ? "founding camp" : "village";
        return settlement.name() + " (" + kind + ")";
    }

    private static List<String> campLines(CampSnapshot camp) {
        List<String> lines = new ArrayList<>();
        lines.add(String.format(Locale.ROOT, "People: %,d in %d households", camp.population(), camp.households()));
        lines.add(String.format(Locale.ROOT, "Happiness: %.0f%%   Approval: %.0f%%", camp.happiness() * 100, camp.approval() * 100));
        lines.add(String.format(Locale.ROOT, "Food stored: %,.0f   Fed: %.0f%%", camp.foodStored(), camp.foodSatisfaction() * 100));
        lines.add(String.format(Locale.ROOT, "Births: %,d   Deaths: %,d", camp.births(), camp.deaths()));
        return lines;
    }
}
```

Replace `Hud.java`:

**`game/src/main/java/worldsim/game/Hud.java`**

```java
package worldsim.game;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import java.util.EnumMap;
import java.util.Map;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

/**
 * The user interface drawn over the map: a top bar with the date, pause, speed and population, a
 * province panel on the right (shown while a province is selected) and the map mode buttons.
 */
public final class Hud {

    /** What the buttons do. */
    public interface Actions {
        void togglePause();

        void setSpeed(Speed speed);

        void setMode(MapMode mode);
    }

    private static final float PAD = 8f;
    private static final float PANEL_WIDTH = 340f;

    private final Stage stage = new Stage(new ScreenViewport());
    private final Skin skin;
    private final Label dateLabel;
    private final Label statusLabel;
    private final Label populationLabel;
    private final TextButton pauseButton;
    private final Map<Speed, TextButton> speedButtons = new EnumMap<>(Speed.class);
    private final Map<MapMode, TextButton> modeButtons = new EnumMap<>(MapMode.class);
    private final Table provincePanel;
    private final Label provinceTitle;
    private final Label provinceBody;

    public Hud(Style style, Actions actions) {
        skin = UiSkin.create(style);
        dateLabel = new Label("", skin);
        dateLabel.setName("date");
        statusLabel = new Label("", skin);
        statusLabel.setName("status");
        populationLabel = new Label("", skin);
        populationLabel.setName("population");

        pauseButton = button("Pause", "pause");
        pauseButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                actions.togglePause();
            }
        });

        Table bar = new Table(skin);
        bar.setBackground("panel");
        bar.pad(PAD);
        bar.add(dateLabel).left().width(260f);
        bar.add(statusLabel).left().width(150f);
        bar.add(pauseButton).padRight(PAD).width(90f);
        for (Speed speed : Speed.values()) {
            TextButton speedButton = button(HudText.speed(speed), "speed-" + speed.name());
            speedButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    actions.setSpeed(speed);
                }
            });
            speedButtons.put(speed, speedButton);
            bar.add(speedButton).padRight(PAD / 2).width(56f);
        }
        bar.add().expandX();
        bar.add(populationLabel).right();

        provinceTitle = new Label("", skin);
        provinceTitle.setName("province-title");
        provinceBody = new Label("", skin);
        provinceBody.setName("province-body");
        provincePanel = new Table(skin);
        provincePanel.setBackground("panel");
        provincePanel.pad(PAD);
        provincePanel.add(provinceTitle).left().padBottom(PAD).row();
        provincePanel.add(provinceBody).left();
        provincePanel.setVisible(false);

        Table modes = new Table(skin);
        for (MapMode mode : MapMode.values()) {
            TextButton modeButton = button(mode.label(), "mode-" + mode.name());
            modeButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    actions.setMode(mode);
                }
            });
            modeButtons.put(mode, modeButton);
            modes.add(modeButton).padRight(PAD / 2).width(110f);
        }

        Table root = new Table();
        root.setFillParent(true);
        root.top();
        root.add(bar).growX().colspan(2);
        root.row();
        root.add().expand();
        root.add(provincePanel).top().right().width(PANEL_WIDTH).pad(PAD).expandY();
        root.row();
        root.add(modes).left().colspan(2).pad(PAD);
        stage.addActor(root);
    }

    private TextButton button(String text, String name) {
        TextButton button = new TextButton(text, skin);
        button.setName(name);
        button.setProgrammaticChangeEvents(false);
        return button;
    }

    public Stage stage() {
        return stage;
    }

    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    /**
     * Refreshes every label and button state from the latest simulation state.
     *
     * @param panel what to show about the selected province, or null if none is selected
     */
    public void update(Snapshot snapshot, boolean paused, Speed speed, MapMode mode, ProvincePanelModel.Panel panel) {
        dateLabel.setText(HudText.date(snapshot));
        statusLabel.setText(HudText.status(paused, speed));
        populationLabel.setText(HudText.population(snapshot));
        pauseButton.setText(paused ? "Play" : "Pause");
        for (Map.Entry<Speed, TextButton> entry : speedButtons.entrySet()) {
            entry.getValue().setChecked(entry.getKey() == speed);
        }
        for (Map.Entry<MapMode, TextButton> entry : modeButtons.entrySet()) {
            entry.getValue().setChecked(entry.getKey() == mode);
        }
        provincePanel.setVisible(panel != null);
        if (panel != null) {
            provinceTitle.setText(panel.title());
            provinceBody.setText(panel.body());
        }
    }

    public void draw(float delta) {
        stage.act(delta);
        stage.draw();
    }

    public void dispose() {
        stage.dispose();
        skin.dispose();
    }
}
```

Replace `WorldSimApp.java`:

**`game/src/main/java/worldsim/game/WorldSimApp.java`**

```java
package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.ScreenUtils;
import java.io.IOException;
import worldsim.sim.Simulation;
import worldsim.sim.SimulationRunner;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.World;
import worldsim.world.gen.WorldGenerator;

/** The viewer application: generates the world, runs the simulation and draws the map. */
public final class WorldSimApp extends ApplicationAdapter {

    /** While the happiness map shows, its colours are recomputed at most this often (in seconds) as days pass. */
    static final float COLOR_REFRESH_SECONDS = 0.25f;

    private final LaunchOptions options;
    private Style style;
    private World world;
    private SimulationRunner runner;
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

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void create() {
        style = loadStyle();
        world = WorldGenerator.generate(options.config());
        runner = new SimulationRunner(Simulation.create(world));
        runner.start();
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
                runner.setPaused(!runner.isPaused());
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
    }

    private Hud newHud() {
        Hud created = new Hud(style, new Hud.Actions() {
            @Override
            public void togglePause() {
                runner.setPaused(!runner.isPaused());
            }

            @Override
            public void setSpeed(Speed speed) {
                runner.setSpeed(speed);
                runner.setPaused(false);
            }

            @Override
            public void setMode(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }
        });
        created.resize(cameraModel.viewWidth(), cameraModel.viewHeight());
        return created;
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
        Snapshot snapshot = runner.snapshot();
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
            cameraModel.resize(width, height);
            hud.resize(width, height);
        }
    }

    @Override
    public void render() {
        int background = style.color("ui.background");
        ScreenUtils.clear(
                ((background >> 16) & 0xff) / 255f, ((background >> 8) & 0xff) / 255f, (background & 0xff) / 255f, 1f);
        double zoom = cameraModel.zoom();
        camera.setToOrtho(false, (float) (cameraModel.viewWidth() / zoom), (float) (cameraModel.viewHeight() / zoom));
        camera.position.set((float) cameraModel.centerX(), (float) cameraModel.centerY(), 0f);
        camera.update();
        mapMesh.render(camera.combined);
        overlay.draw(camera, cameraModel, runner.snapshot(), selectedProvince);
        Snapshot snapshot = runner.snapshot();
        keepHappinessMapCurrent(snapshot, Gdx.graphics.getDeltaTime());
        ProvincePanelModel.Panel panel =
                selectedProvince < 0 ? null : ProvincePanelModel.of(world, snapshot, selectedProvince);
        hud.update(snapshot, runner.isPaused(), runner.speed(), mode, panel);
        hud.draw(Gdx.graphics.getDeltaTime());
    }

    @Override
    public void dispose() {
        runner.stop();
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

    SimulationRunner runner() {
        return runner;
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

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: `BUILD SUCCESSFUL`; 6 `ProvincePanelModelTest`, 3 `HudTest` and 9 `WorldSimAppSmokeTest` tests `PASSED`.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 285 tests `PASSED` in total, no compiler warnings.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add game
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the province panel and the map mode buttons"
```

- [ ] **Step 6: Checkpoint 4 (the user runs it)**

Ask the user to run `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run --args="--seed 1"` and report what they see (see the checkpoint table: clicking a province opens the panel on the right, the mode buttons at the bottom left work, clicking a camp province shows its people, happiness, approval and food, and those numbers change while the clock runs). One question: Done or Not done. If Not done, ask what is wrong and debug before Task 11. On Done: `git -C /Users/mullaguri.thanuj/projects/worldsim push origin main`.

---

### Task 11: View state and resume

**Files:**
- Create: `game/src/main/java/worldsim/game/ViewState.java`, `game/src/main/java/worldsim/game/ViewStateFile.java`
- Modify: `game/src/main/java/worldsim/game/WorldSimApp.java`
- Test: `game/src/test/java/worldsim/game/ViewStateFileTest.java`; Modify: `game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java`

**Interfaces:**
- Consumes: Tasks 3, 4 and 7 to 10; `LaunchOptions.resume()`, `statePath()` (Task 1).
- Produces: `record ViewState(long seed, long day, Speed speed, boolean paused, MapMode mode, double cameraX, double cameraY, double zoom, int selectedProvince)` with `Properties toProperties()` and `static Optional<ViewState> fromProperties(Properties)` (empty when a key is missing or malformed). `ViewStateFile.save(Path, ViewState)` (writes a temporary file, then moves it into place, so a reader never sees half a file; creates parent directories) and `ViewStateFile.load(Path)` (empty if the file is missing, unreadable or invalid; never throws). `WorldSimApp`: saves every `SAVE_INTERVAL_SECONDS` = 2 seconds and on `dispose()`; with `--resume` and a valid file it generates the world from the **saved** seed, advances a headless simulation to the saved day (`runner.advanceDays`) before starting the runner, then restores speed, paused flag, map mode, camera and selection; a missing or garbage file means a normal fresh start. Package-private `captureViewState()` and `saveViewState()` for tests.

- [ ] **Step 1: Write the failing tests**

**`game/src/test/java/worldsim/game/ViewStateFileTest.java`**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import worldsim.sim.Speed;

class ViewStateFileTest {

    private static final ViewState STATE =
            new ViewState(42, 1234, Speed.X5, false, MapMode.HAPPINESS, 123.5, 67.25, 9.75, 17);

    @Test
    void aStateSurvivesAPropertiesRoundTrip() {
        assertThat(ViewState.fromProperties(STATE.toProperties())).contains(STATE);
    }

    @Test
    void aStateSurvivesBeingWrittenToAndReadFromAFile(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("nested").resolve("view-state.properties");
        ViewStateFile.save(file, STATE);
        assertThat(ViewStateFile.load(file)).contains(STATE);
    }

    @Test
    void savingAgainReplacesTheOldStateAndLeavesNoTemporaryFiles(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("view-state.properties");
        ViewStateFile.save(file, STATE);
        ViewState later = new ViewState(42, 9999, Speed.MAX, true, MapMode.TERRAIN, 1, 2, 3, -1);
        ViewStateFile.save(file, later);
        assertThat(ViewStateFile.load(file)).contains(later);
        try (var files = Files.list(dir)) {
            assertThat(files.map(p -> p.getFileName().toString())).containsExactly("view-state.properties");
        }
    }

    @Test
    void aMissingFileGivesNoState(@TempDir Path dir) {
        assertThat(ViewStateFile.load(dir.resolve("none.properties"))).isEmpty();
        assertThat(ViewStateFile.load(dir)).isEmpty();
    }

    @Test
    void garbageGivesNoState(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("view-state.properties");
        Files.writeString(file, "this is not\u0000 a properties file at all \\uZZZZ");
        assertThat(ViewStateFile.load(file)).isEmpty();
    }

    @Test
    void aMissingOrInvalidValueGivesNoState() {
        for (String key : new String[] {"seed", "day", "speed", "paused", "mode", "camera.x", "camera.y", "camera.zoom", "selected"}) {
            Properties missing = STATE.toProperties();
            missing.remove(key);
            assertThat(ViewState.fromProperties(missing)).as("missing %s", key).isEmpty();
        }
        assertThat(withValue("speed", "WARP")).isEmpty();
        assertThat(withValue("mode", "SPACE")).isEmpty();
        assertThat(withValue("paused", "maybe")).isEmpty();
        assertThat(withValue("day", "-1")).isEmpty();
        assertThat(withValue("day", "soon")).isEmpty();
        assertThat(withValue("camera.zoom", "0")).isEmpty();
        assertThat(withValue("camera.x", "NaN")).isEmpty();
        assertThat(withValue("selected", "-2")).isEmpty();
    }

    private static java.util.Optional<ViewState> withValue(String key, String value) {
        Properties properties = STATE.toProperties();
        properties.setProperty(key, value);
        return ViewState.fromProperties(properties);
    }
}
```

Replace `WorldSimAppSmokeTest.java` (every smoke test now uses a temporary state file, so tests never write into `build/dev`):

**`game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java`**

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
        return LaunchOptions.parse(new String[] {"--state", dir.resolve("view-state.properties").toString()});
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
            states[0] = app.runner().isPaused();
            app.inputHandler().keyDown(Input.Keys.SPACE);
            states[1] = app.runner().isPaused();
        });
        assertThat(states[0]).isTrue();
        assertThat(states[1]).isFalse();
    }

    @Test
    void theTopBarButtonsControlTheRunner(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        Object[] seen = new Object[3];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            app.hud().stage().getRoot().findActor("speed-X5").fire(new ChangeListener.ChangeEvent());
            seen[0] = app.runner().speed();
            seen[1] = app.runner().isPaused();
            app.hud().stage().getRoot().findActor("pause").fire(new ChangeListener.ChangeEvent());
            seen[2] = app.runner().isPaused();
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
    void resumingRestoresTheDayTheViewAndTheSelectionAndReproducesTheSameWorld(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("view-state.properties");
        ViewState saved = new ViewState(7, 400, Speed.X2, true, MapMode.PROVINCE, 150, 90, 9.0, 12);
        ViewStateFile.save(file, saved);
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--resume", "--state", file.toString()}));
        ViewState[] restored = new ViewState[1];
        Snapshot[] snapshot = new Snapshot[1];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            restored[0] = app.captureViewState();
            snapshot[0] = app.runner().snapshot();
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
        HeadlessHarness.run(app, 1280, 800, 2, listener -> day[0] = app.runner().snapshot().day());
        assertThat(day[0]).isZero();
        assertThat(app.captureViewState().seed()).isEqualTo(3);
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
            app.runner().setSpeed(Speed.MAX);
            app.runner().setPaused(false);
        });
        assertThat(app.mode()).isEqualTo(MapMode.HAPPINESS);
        assertThat(app.coloredDay()).isGreaterThan(0);
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:compileTestJava`

Expected: FAIL with `cannot find symbol` for `ViewState`, `ViewStateFile` and `captureViewState`.

- [ ] **Step 3: Implement**

**`game/src/main/java/worldsim/game/ViewState.java`**

```java
package worldsim.game;

import java.util.Properties;
import java.util.Optional;
import worldsim.sim.Speed;

/**
 * Everything needed to put the window back where it was: which world, how far the simulation had
 * got, and how the view looked. Saved by the viewer and read back with {@code --resume}.
 *
 * @param seed             world seed
 * @param day              simulated days so far
 * @param speed            the chosen speed
 * @param paused           whether the simulation was paused
 * @param mode             the map mode
 * @param cameraX          world x at the centre of the view
 * @param cameraY          world y at the centre of the view
 * @param zoom             pixels per world unit
 * @param selectedProvince the selected province, or -1
 */
public record ViewState(
        long seed,
        long day,
        Speed speed,
        boolean paused,
        MapMode mode,
        double cameraX,
        double cameraY,
        double zoom,
        int selectedProvince) {

    public Properties toProperties() {
        Properties properties = new Properties();
        properties.setProperty("seed", Long.toString(seed));
        properties.setProperty("day", Long.toString(day));
        properties.setProperty("speed", speed.name());
        properties.setProperty("paused", Boolean.toString(paused));
        properties.setProperty("mode", mode.name());
        properties.setProperty("camera.x", Double.toString(cameraX));
        properties.setProperty("camera.y", Double.toString(cameraY));
        properties.setProperty("camera.zoom", Double.toString(zoom));
        properties.setProperty("selected", Integer.toString(selectedProvince));
        return properties;
    }

    /** Reads a state back; empty if any value is missing, malformed or out of range. */
    public static Optional<ViewState> fromProperties(Properties properties) {
        try {
            long seed = Long.parseLong(required(properties, "seed"));
            long day = Long.parseLong(required(properties, "day"));
            Speed speed = Speed.valueOf(required(properties, "speed"));
            boolean paused = parseBoolean(required(properties, "paused"));
            MapMode mode = MapMode.valueOf(required(properties, "mode"));
            double x = Double.parseDouble(required(properties, "camera.x"));
            double y = Double.parseDouble(required(properties, "camera.y"));
            double zoom = Double.parseDouble(required(properties, "camera.zoom"));
            int selected = Integer.parseInt(required(properties, "selected"));
            boolean sane = day >= 0 && zoom > 0 && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(zoom) && selected >= -1;
            return sane ? Optional.of(new ViewState(seed, day, speed, paused, mode, x, y, zoom, selected)) : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null) {
            throw new IllegalArgumentException("missing " + key);
        }
        return value.trim();
    }

    private static boolean parseBoolean(String text) {
        if (text.equals("true")) {
            return true;
        }
        if (text.equals("false")) {
            return false;
        }
        throw new IllegalArgumentException("not a boolean: " + text);
    }
}
```

**`game/src/main/java/worldsim/game/ViewStateFile.java`**

```java
package worldsim.game;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.Properties;

/** Saving and loading a {@link ViewState} as a properties file. */
public final class ViewStateFile {

    private ViewStateFile() {}

    /** Writes the state by writing a temporary file next to the target and moving it into place. */
    public static void save(Path file, ViewState state) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "view-state", ".tmp");
        try (OutputStream out = Files.newOutputStream(temporary)) {
            state.toProperties().store(out, "WorldSim view state");
        }
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Reads the state; empty if the file is missing, unreadable or not a valid state. Never throws. */
    public static Optional<ViewState> load(Path file) {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            properties.load(in);
        } catch (IOException | IllegalArgumentException e) {
            return Optional.empty();
        }
        return ViewState.fromProperties(properties);
    }
}
```

Replace `WorldSimApp.java`:

**`game/src/main/java/worldsim/game/WorldSimApp.java`**

```java
package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.ScreenUtils;
import java.io.IOException;
import java.io.UncheckedIOException;
import worldsim.sim.Simulation;
import worldsim.sim.SimulationRunner;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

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
    private Style style;
    private World world;
    private SimulationRunner runner;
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

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void create() {
        style = loadStyle();
        ViewState saved = options.resume() ? ViewStateFile.load(options.statePath()).orElse(null) : null;
        WorldGenConfig config = saved == null ? options.config() : WorldGenConfig.defaults(saved.seed());
        world = WorldGenerator.generate(config);
        runner = new SimulationRunner(Simulation.create(world));
        if (saved != null) {
            runner.advanceDays(saved.day());
            runner.setSpeed(saved.speed());
            runner.setPaused(saved.paused());
        }
        runner.start();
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
                runner.setPaused(!runner.isPaused());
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

    /** The current view as a state that {@code --resume} can restore. */
    ViewState captureViewState() {
        return new ViewState(
                world.seed(), runner.snapshot().day(), runner.speed(), runner.isPaused(), mode,
                cameraModel.centerX(), cameraModel.centerY(), cameraModel.zoom(), selectedProvince);
    }

    void saveViewState() {
        try {
            ViewStateFile.save(options.statePath(), captureViewState());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Hud newHud() {
        Hud created = new Hud(style, new Hud.Actions() {
            @Override
            public void togglePause() {
                runner.setPaused(!runner.isPaused());
            }

            @Override
            public void setSpeed(Speed speed) {
                runner.setSpeed(speed);
                runner.setPaused(false);
            }

            @Override
            public void setMode(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }
        });
        created.resize(cameraModel.viewWidth(), cameraModel.viewHeight());
        return created;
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
        Snapshot snapshot = runner.snapshot();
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
            cameraModel.resize(width, height);
            hud.resize(width, height);
        }
    }

    @Override
    public void render() {
        int background = style.color("ui.background");
        ScreenUtils.clear(
                ((background >> 16) & 0xff) / 255f, ((background >> 8) & 0xff) / 255f, (background & 0xff) / 255f, 1f);
        double zoom = cameraModel.zoom();
        camera.setToOrtho(false, (float) (cameraModel.viewWidth() / zoom), (float) (cameraModel.viewHeight() / zoom));
        camera.position.set((float) cameraModel.centerX(), (float) cameraModel.centerY(), 0f);
        camera.update();
        mapMesh.render(camera.combined);
        overlay.draw(camera, cameraModel, runner.snapshot(), selectedProvince);
        Snapshot snapshot = runner.snapshot();
        keepHappinessMapCurrent(snapshot, Gdx.graphics.getDeltaTime());
        ProvincePanelModel.Panel panel =
                selectedProvince < 0 ? null : ProvincePanelModel.of(world, snapshot, selectedProvince);
        hud.update(snapshot, runner.isPaused(), runner.speed(), mode, panel);
        hud.draw(Gdx.graphics.getDeltaTime());
        secondsSinceSave += Gdx.graphics.getDeltaTime();
        if (secondsSinceSave >= SAVE_INTERVAL_SECONDS) {
            secondsSinceSave = 0;
            saveViewState();
        }
    }

    @Override
    public void dispose() {
        saveViewState();
        runner.stop();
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

    SimulationRunner runner() {
        return runner;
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

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: `BUILD SUCCESSFUL`; 6 `ViewStateFileTest` and 12 `WorldSimAppSmokeTest` tests `PASSED`, including: the state is saved on exit; a resumed app has the saved day, view and selection and reproduces the same simulation snapshot as the original; a garbage state file gives a fresh start.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`, then `ls /Users/mullaguri.thanuj/projects/worldsim/build/dev`

Expected: `BUILD SUCCESSFUL`, 294 tests `PASSED` in total; `ls` reports that `build/dev` does not exist (the tests wrote nothing into the project).

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add game
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Save the view state and resume from it"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 12: Hot reload

**Files:**
- Create: `desktop/src/main/java/worldsim/desktop/DirectorySignature.java`, `desktop/src/main/java/worldsim/desktop/ChangeDebouncer.java`, `desktop/src/main/java/worldsim/desktop/DevLauncher.java`, `scripts/dev.sh`
- Modify: `desktop/build.gradle` (adds the `devClasspath` task)
- Test: `desktop/src/test/java/worldsim/desktop/DirectorySignatureTest.java`, `desktop/src/test/java/worldsim/desktop/ChangeDebouncerTest.java`, `desktop/src/test/java/worldsim/desktop/FakeGame.java` (a stand-in game for the launcher test), `desktop/src/test/java/worldsim/desktop/DevLauncherTest.java`

**Interfaces:**
- Consumes: `LaunchOptions` options `--resume`, `--state`, `--style` (Task 1), the view state (Task 11), `Main` (Task 1).
- Produces: `DirectorySignature.of(List<Path>)`: a long fingerprint of the path, size and modification time of every file under the directories (missing directories count as empty). `ChangeDebouncer(long quietMillis, long initialSignature)` with `boolean shouldRestart(long signature, long nowMillis)`: true exactly once per change, after the fingerprint has stayed the same for `quietMillis`. `DevLauncher`: `parse(String[])` into `Config(List<Path> watch, String classpath, String mainClass, List<String> gameArgs, List<String> jvmArgs, long pollMillis, long quietMillis)` (options `--watch`, `--classpath`, `--main`, `--poll` 400, `--quiet` 500 and `-- <game options>`), `run()` (starts the game as a child JVM, with `-XstartOnFirstThread` on macOS; on a settled change stops it and starts it again with `--resume` added; if the game exits with code 0 the launcher ends; a crash waits for the next change), `stop()`. The Gradle task `:desktop:devClasspath` prints `WATCH=` (class and resource directories of `core`, `game` and `desktop`) and `CLASSPATH=` (those plus the third-party jars). `scripts/dev.sh [game options]` compiles, runs `gradlew -t :desktop:classes` in the background and runs the launcher; Ctrl-C stops both.

- [ ] **Step 1: Write the failing tests**

**`desktop/src/test/java/worldsim/desktop/DirectorySignatureTest.java`**

```java
package worldsim.desktop;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DirectorySignatureTest {

    @Test
    void anUnchangedDirectoryHasAStableSignatureAndMissingDirectoriesCountAsEmpty(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("A.class"), "a");
        List<Path> roots = List.of(dir, dir.resolve("missing"));
        assertThat(DirectorySignature.of(roots)).isEqualTo(DirectorySignature.of(roots));
        assertThat(DirectorySignature.of(List.of(dir.resolve("missing")))).isEqualTo(DirectorySignature.of(List.of()));
    }

    @Test
    void addingAFileChangesTheSignatureEvenInASubdirectory(@TempDir Path dir) throws IOException {
        Files.createDirectories(dir.resolve("pkg"));
        long before = DirectorySignature.of(List.of(dir));
        Files.writeString(dir.resolve("pkg").resolve("B.class"), "b");
        assertThat(DirectorySignature.of(List.of(dir))).isNotEqualTo(before);
    }

    @Test
    void rewritingAFileChangesTheSignature(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("A.class");
        Files.writeString(file, "one");
        long before = DirectorySignature.of(List.of(dir));
        Files.writeString(file, "three");
        assertThat(DirectorySignature.of(List.of(dir))).isNotEqualTo(before);
    }

    @Test
    void touchingAFileWithoutChangingItsSizeStillChangesTheSignature(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("A.class");
        Files.writeString(file, "same");
        Files.setLastModifiedTime(file, FileTime.fromMillis(1_000_000));
        long before = DirectorySignature.of(List.of(dir));
        Files.setLastModifiedTime(file, FileTime.fromMillis(2_000_000));
        assertThat(DirectorySignature.of(List.of(dir))).isNotEqualTo(before);
    }

    @Test
    void removingAFileChangesTheSignature(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("A.class");
        Files.writeString(file, "a");
        long before = DirectorySignature.of(List.of(dir));
        Files.delete(file);
        assertThat(DirectorySignature.of(List.of(dir))).isNotEqualTo(before);
    }
}
```

**`desktop/src/test/java/worldsim/desktop/ChangeDebouncerTest.java`**

```java
package worldsim.desktop;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ChangeDebouncerTest {

    @Test
    void nothingChangedMeansNoRestart() {
        ChangeDebouncer debouncer = new ChangeDebouncer(500, 7);
        assertThat(debouncer.shouldRestart(7, 0)).isFalse();
        assertThat(debouncer.shouldRestart(7, 10_000)).isFalse();
    }

    @Test
    void aChangeRestartsOnlyAfterTheFilesHaveBeenQuietForTheWholePeriod() {
        ChangeDebouncer debouncer = new ChangeDebouncer(500, 1);
        assertThat(debouncer.shouldRestart(2, 1000)).isFalse();
        assertThat(debouncer.shouldRestart(2, 1400)).isFalse();
        assertThat(debouncer.shouldRestart(2, 1500)).isTrue();
        assertThat(debouncer.shouldRestart(2, 1600)).isFalse();
    }

    @Test
    void aBurstOfChangesCausesOneRestartAfterTheLastOne() {
        ChangeDebouncer debouncer = new ChangeDebouncer(500, 1);
        assertThat(debouncer.shouldRestart(2, 1000)).isFalse();
        assertThat(debouncer.shouldRestart(3, 1300)).isFalse();
        assertThat(debouncer.shouldRestart(4, 1600)).isFalse();
        assertThat(debouncer.shouldRestart(4, 2000)).isFalse();
        assertThat(debouncer.shouldRestart(4, 2100)).isTrue();
        assertThat(debouncer.shouldRestart(4, 2200)).isFalse();
    }

    @Test
    void aLaterChangeRestartsAgain() {
        ChangeDebouncer debouncer = new ChangeDebouncer(100, 1);
        debouncer.shouldRestart(2, 0);
        assertThat(debouncer.shouldRestart(2, 100)).isTrue();
        debouncer.shouldRestart(3, 5000);
        assertThat(debouncer.shouldRestart(3, 5100)).isTrue();
    }
}
```

**`desktop/src/test/java/worldsim/desktop/FakeGame.java`**

```java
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
```

**`desktop/src/test/java/worldsim/desktop/DevLauncherTest.java`**

```java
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
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:compileTestJava`

Expected: FAIL with `cannot find symbol` for `DirectorySignature`, `ChangeDebouncer` and `DevLauncher`.

- [ ] **Step 3: Implement**

**`desktop/src/main/java/worldsim/desktop/DirectorySignature.java`**

```java
package worldsim.desktop;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * A fingerprint of every file under some directories: path, size and modification time. When any
 * file is added, removed or rewritten the fingerprint changes. Comparing fingerprints by polling is
 * simple and works the same on macOS and Windows, where the JDK's file watcher is slow or coarse.
 */
public final class DirectorySignature {

    private DirectorySignature() {}

    /** The fingerprint of the directories; directories that do not exist count as empty. */
    public static long of(List<Path> roots) {
        long hash = 1125899906842597L;
        for (Path root : roots) {
            if (!Files.isDirectory(root)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile).sorted()::iterator) {
                    hash = 31 * hash + file.toString().hashCode();
                    try {
                        hash = 31 * hash + Files.size(file);
                        hash = 31 * hash + Files.getLastModifiedTime(file).toMillis();
                    } catch (IOException e) {
                        hash = 31 * hash + 1; // the file vanished while we looked: that is a change too
                    }
                }
            } catch (IOException e) {
                hash = 31 * hash + 2;
            }
        }
        return hash;
    }
}
```

**`desktop/src/main/java/worldsim/desktop/ChangeDebouncer.java`**

```java
package worldsim.desktop;

/**
 * Turns a stream of "something changed" observations into one "restart now" decision: the
 * fingerprint must stay the same for a quiet period after its last change, so a build that writes
 * many files in a burst causes one restart, after it has finished.
 */
public final class ChangeDebouncer {

    private final long quietMillis;
    private long lastSignature;
    private boolean pending;
    private long lastChangeAt;

    /** Starts from the fingerprint of the files as they are now (no change pending). */
    public ChangeDebouncer(long quietMillis, long initialSignature) {
        this.quietMillis = quietMillis;
        this.lastSignature = initialSignature;
    }

    /** Feeds the current fingerprint and time; returns true exactly once per settled change. */
    public boolean shouldRestart(long signature, long nowMillis) {
        if (signature != lastSignature) {
            lastSignature = signature;
            lastChangeAt = nowMillis;
            pending = true;
            return false;
        }
        if (pending && nowMillis - lastChangeAt >= quietMillis) {
            pending = false;
            return true;
        }
        return false;
    }
}
```

**`desktop/src/main/java/worldsim/desktop/DevLauncher.java`**

```java
package worldsim.desktop;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Runs the game as a child process and restarts it, resuming where it was, whenever the compiled
 * classes change. Pair it with {@code gradlew -t :desktop:classes}, which recompiles on every save
 * (see {@code scripts/dev.sh}). It watches by polling a fingerprint of the class directories.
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
     * @param pollMillis   how often the fingerprint is checked
     * @param quietMillis  how long the fingerprint must stay unchanged before restarting
     */
    public record Config(
            List<Path> watch,
            String classpath,
            String mainClass,
            List<String> gameArgs,
            List<String> jvmArgs,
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

    public DevLauncher(Config config) {
        this.config = config;
    }

    public static String usage() {
        return """
                Usage: DevLauncher --watch <dirs> --classpath <cp> [options] [-- game options]
                  --watch <dirs>     directories to watch, separated by the path separator
                  --classpath <cp>   classpath of the game process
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
        return new Config(watch, classpath, mainClass, gameArgs, defaultJvmArgs(), poll, quiet);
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

    /** The command that starts the game; {@code resume} adds {@code --resume} unless it is already there. */
    List<String> command(boolean resume) {
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.addAll(config.jvmArgs());
        command.add("-cp");
        command.add(config.classpath());
        command.add(config.mainClass());
        command.addAll(config.gameArgs());
        if (resume && !config.gameArgs().contains(RESUME)) {
            command.add(RESUME);
        }
        return command;
    }

    /** Runs until the game is closed by the user or {@link #stop()} is called. */
    public void run() throws InterruptedException, IOException {
        ChangeDebouncer debouncer = new ChangeDebouncer(config.quietMillis(), DirectorySignature.of(config.watch()));
        start(false);
        while (!stopped) {
            Thread.sleep(config.pollMillis());
            if (child != null && !child.isAlive()) {
                int code = child.exitValue();
                child = null;
                if (code == 0) {
                    System.out.println("[dev] the window was closed; stopping");
                    return;
                }
                System.out.println("[dev] the game exited with code " + code + "; waiting for a change");
            }
            if (debouncer.shouldRestart(DirectorySignature.of(config.watch()), System.currentTimeMillis())) {
                System.out.println("[dev] change detected; restarting");
                stopChild();
                start(true);
            }
        }
        stopChild();
    }

    /** Asks {@link #run()} to finish; the game process is stopped. */
    public void stop() {
        stopped = true;
    }

    private void start(boolean resume) throws IOException {
        List<String> command = command(resume);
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
```

Replace `desktop/build.gradle`:

**`desktop/build.gradle`**

```groovy
plugins {
    id 'application'
}

description = 'Desktop launcher (LWJGL3) for macOS and Windows, and the dev launcher used for hot reload.'

dependencies {
    implementation project(':game')
    implementation "com.badlogicgames.gdx:gdx-backend-lwjgl3:${gdxVersion}"
    runtimeOnly "com.badlogicgames.gdx:gdx-platform:${gdxVersion}:natives-desktop"
}

application {
    mainClass = 'worldsim.desktop.Main'
    // LWJGL3 on macOS must run its window on the first thread.
    if (System.getProperty('os.name').toLowerCase().contains('mac')) {
        applicationDefaultJvmArgs = ['-XstartOnFirstThread']
    }
}

tasks.register('devClasspath') {
    group = 'application'
    description = 'Prints the class directories to watch and the classpath for the dev launcher (used by scripts/dev.sh).'
    doLast {
        def projects = [project(':core'), project(':game'), project]
        def watch = []
        projects.each { p ->
            watch.addAll(p.sourceSets.main.output.classesDirs.files)
            if (p.sourceSets.main.output.resourcesDir) {
                watch.add(p.sourceSets.main.output.resourcesDir)
            }
        }
        // Third-party jars only: the game's own code comes from the watched class directories.
        def jars = sourceSets.main.runtimeClasspath.files.findAll { it.name.endsWith('.jar') && !it.path.contains('/build/libs/') }
        def sep = File.pathSeparator
        println 'WATCH=' + watch.collect { it.absolutePath }.join(sep)
        println 'CLASSPATH=' + (watch + jars).collect { it.absolutePath }.join(sep)
    }
}
```

Create `scripts/dev.sh` and make it executable:

**`scripts/dev.sh`**

```bash
#!/usr/bin/env bash
# Development loop with hot reload: recompiles on every save and relaunches the window,
# resuming where it was. Stop it with Ctrl-C. Extra arguments go to the game, e.g.:
#   scripts/dev.sh --seed 7
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GRADLE="$ROOT/gradlew"

echo "[dev] compiling..."
"$GRADLE" -p "$ROOT" -q :desktop:classes
INFO="$("$GRADLE" -p "$ROOT" -q :desktop:devClasspath)"
WATCH="$(printf '%s\n' "$INFO" | sed -n 's/^WATCH=//p')"
CLASSPATH_VALUE="$(printf '%s\n' "$INFO" | sed -n 's/^CLASSPATH=//p')"

echo "[dev] recompiling on every save in the background"
"$GRADLE" -p "$ROOT" -q --console=plain -t :desktop:classes &
COMPILER_PID=$!
trap 'kill "$COMPILER_PID" 2>/dev/null || true' EXIT

java -cp "$CLASSPATH_VALUE" worldsim.desktop.DevLauncher \
  --watch "$WATCH" --classpath "$CLASSPATH_VALUE" -- \
  --state "$ROOT/build/dev/view-state.properties" \
  --style "$ROOT/game/src/main/resources/style.properties" \
  "$@"
```

```bash
chmod +x /Users/mullaguri.thanuj/projects/worldsim/scripts/dev.sh
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:test`

Expected: `BUILD SUCCESSFUL`; 5 `DirectorySignatureTest`, 4 `ChangeDebouncerTest` and 6 `DevLauncherTest` tests `PASSED`. The launcher test starts real child JVMs and checks that a changed file restarts the child with `--resume` exactly once.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 309 tests `PASSED` in total, no compiler warnings.

- [ ] **Step 5: Check the real classpath without a window**

```bash
/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q :desktop:devClasspath > /tmp/worldsim-devcp.txt
WATCH="$(sed -n 's/^WATCH=//p' /tmp/worldsim-devcp.txt)"
CP="$(sed -n 's/^CLASSPATH=//p' /tmp/worldsim-devcp.txt)"
java -cp "$CP" worldsim.desktop.DevLauncher --watch "$WATCH" --classpath "$CP" -- --help
rm /tmp/worldsim-devcp.txt
bash -n /Users/mullaguri.thanuj/projects/worldsim/scripts/dev.sh && echo "dev.sh syntax ok"
```

Expected: the line `[dev] starting: ...java -XstartOnFirstThread -cp ... worldsim.desktop.Main --help` (the flag only on macOS), then the game's usage text, then `[dev] the window was closed; stopping`, and `dev.sh syntax ok`. This runs the real `Main` with the real classpath and `DevLauncher` end to end except for the window.

- [ ] **Step 6: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add desktop scripts
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the hot-reload dev launcher and script"
```

- [ ] **Step 7: Checkpoint 5 (the user runs it)**

Ask the user to run `/Users/mullaguri.thanuj/projects/worldsim/scripts/dev.sh --seed 1`, let the clock run a few days, pan somewhere and click a province, then (a) edit a colour in `game/src/main/resources/style.properties` and press F5: colours change at once with no restart; (b) save any `.java` file under `game/src` (adding a blank line is enough): after a few seconds the window closes and reopens at the same day, speed, map mode, camera and selection. Closing the window ends the command. One question: Done or Not done. If Not done, ask for the terminal output and debug. On Done: `git -C /Users/mullaguri.thanuj/projects/worldsim push origin main`.

---

### Task 13: Readme and final verification

**Files:**
- Modify: `README.md`

**Interfaces:**
- Consumes: everything above.
- Produces: a documented, verified M2.1 on `main`.

- [ ] **Step 1: Update the readme**

Replace `README.md`:

**`README.md`**

````markdown
# WorldSim

A single-player, real-time world simulator written in Java. You lead a small founding group on a
procedurally generated world: every human has needs, buildings need real resources, and unhappy
people can overthrow you. The full design is in
`docs/superpowers/specs/2026-12-30-worldsim-design.md`.

## Status

Milestone M2.1: a desktop viewer (map, camps, time controls, province panel) on top of M2 (humans,
households, needs, happiness and lifecycle for the founding camps) with a hot-reload dev loop.

## Build and test

Requires Java 21. The Gradle wrapper downloads Gradle itself.

```
./gradlew build
```

## Open the viewer

```
./gradlew :desktop:run --args="--seed 42"
```

Controls: drag to pan, scroll to zoom, click a province to open its panel, `1` terrain, `2`
province, `3` resource, `4` happiness map, `Space` pause or resume, `Esc` clear the selection, `F5`
reload `game/src/main/resources/style.properties` (colours and sizes) without restarting. The top
bar shows the date, population and the pause and speed buttons. The viewer saves where you are to
`build/dev/view-state.properties` every two seconds and on exit.

Options: `--seed`, `--resume`, `--state`, `--style`, `--help`.

## Hot reload

```
scripts/dev.sh --seed 42
```

Recompiles on every save (`gradlew -t :desktop:classes`) and relaunches the window when the
compiled classes change. The relaunch passes `--resume`: the world is rebuilt from the same seed,
the simulation is re-run to the saved day, and the camera, speed, map mode and selected province
come back as they were. Closing the window stops the loop. Style-only changes do not need a
restart: edit `style.properties` and press `F5`.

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
- `game`: the libGDX viewer (map mesh, input, panels, view state). Depends on `core`; `core`
  never depends on it.
- `desktop`: the LWJGL3 launcher (`worldsim.desktop.Main`) and the hot-reload launcher
  (`worldsim.desktop.DevLauncher`).
- `tools`: headless runners (`worldsim.tools.WorldGenMain` and `worldsim.tools.SimMain`).
````

- [ ] **Step 2: Full build**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 309 tests `PASSED` (core 197, tools 17, game 80, desktop 15), none failed or skipped, no compiler warnings.

- [ ] **Step 3: M1 and M2 are untouched**

```bash
/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q --console=plain :tools:simrun --args="--seed 1 --years 5" | tail -3
grep -rl "badlogic" /Users/mullaguri.thanuj/projects/worldsim/core/src /Users/mullaguri.thanuj/projects/worldsim/tools/src || echo "no libGDX in core or tools"
git -C /Users/mullaguri.thanuj/projects/worldsim diff --stat a9b6a5d HEAD -- core/src/main | tail -8
```

Expected: the report ends with `Invariants: ok`; the second command prints `no libGDX in core or tools`; the diff stat against `a9b6a5d` (the end of M2) for `core/src/main` lists only the new `CampSnapshot`, `Snapshot`, `Speed`, `Pacer`, `SimulationRunner` and the small change in `SimClock`.

- [ ] **Step 4: Window-free launch checks**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run --args="--help"`

Expected: the usage text, no window, `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add README.md
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Document the viewer and the hot-reload loop"
git -C /Users/mullaguri.thanuj/projects/worldsim status --short
git -C /Users/mullaguri.thanuj/projects/worldsim log --oneline -15
git -C /Users/mullaguri.thanuj/projects/worldsim branch -a
```

Expected: `status` is empty, the log shows one commit per task above the spec commits, `branch -a` shows only `* main`. Then `git -C /Users/mullaguri.thanuj/projects/worldsim push origin main` and confirm `git -C /Users/mullaguri.thanuj/projects/worldsim status -sb` shows `main...origin/main` with no ahead or behind count.

- [ ] **Step 6: Report**

Report what Gradle verified (the test counts and commands above, with the output seen) separately from what the user confirmed at checkpoints 1 to 5. State plainly anything not checked: the window was never seen by the executor.

## Known limits recorded for later milestones

- The window is verified by headless stub-GL tests and by the user's own runs; colour choices and layout are judged by eye at the checkpoints, not by tests.
- Resume re-simulates from day 0, so a very late day takes longer to come back; a change to simulation or world-generation code changes what the saved day looks like (the camera is restored regardless).
- Only the default world size is supported; the view state does not store a size yet.
- `TileColorizer` and `style.properties` use the M1 tile model; M2.5 (tile model v2) must add colours for its new terrain types (the style completeness test fails until it does) and update the resource colouring.
- Tile colours are cached in the map mesh. They are recomputed on a mode change, on F5 and, in happiness mode only, at most every 0.25 seconds when the simulated day has changed; the other modes do not depend on the simulation.
