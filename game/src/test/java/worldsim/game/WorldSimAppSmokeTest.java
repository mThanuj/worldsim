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
