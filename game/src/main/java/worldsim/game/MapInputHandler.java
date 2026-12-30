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
