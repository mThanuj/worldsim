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
