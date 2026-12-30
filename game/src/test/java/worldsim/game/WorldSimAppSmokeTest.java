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
