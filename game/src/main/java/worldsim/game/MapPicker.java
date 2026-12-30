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
