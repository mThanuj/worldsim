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
