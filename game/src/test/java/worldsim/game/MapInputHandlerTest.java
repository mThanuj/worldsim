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
