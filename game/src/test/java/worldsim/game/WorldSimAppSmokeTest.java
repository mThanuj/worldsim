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
