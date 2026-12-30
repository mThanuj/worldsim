package worldsim.world;

import java.util.Arrays;

/**
 * A rectangular hex grid of {@code width x height} tiles. Tiles are addressed by a flat index
 * ({@code row * width + col}); neighbour lists are precomputed once.
 */
public final class HexGrid {

    private static final double ROW_SPACING = Math.sqrt(3.0) / 2.0;

    private final int width;
    private final int height;
    private final int[][] neighbors;

    public HexGrid(int width, int height) {
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException("grid must be at least 1x1, was " + width + "x" + height);
        }
        this.width = width;
        this.height = height;
        this.neighbors = new int[width * height][];
        for (int i = 0; i < neighbors.length; i++) {
            int[] found = new int[6];
            int count = 0;
            for (HexCoord around : coord(i).neighbors()) {
                if (inBounds(around.col(), around.row())) {
                    found[count++] = index(around.col(), around.row());
                }
            }
            neighbors[i] = Arrays.copyOf(found, count);
        }
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int size() {
        return width * height;
    }

    public boolean inBounds(int col, int row) {
        return col >= 0 && col < width && row >= 0 && row < height;
    }

    public int index(int col, int row) {
        if (!inBounds(col, row)) {
            throw new IllegalArgumentException("(" + col + "," + row + ") is outside " + width + "x" + height);
        }
        return row * width + col;
    }

    public int index(HexCoord coord) {
        return index(coord.col(), coord.row());
    }

    public HexCoord coord(int index) {
        return new HexCoord(col(index), row(index));
    }

    public int col(int index) {
        return index % width;
    }

    public int row(int index) {
        return index / width;
    }

    /** In-bounds neighbour indices in a fixed order. The array is shared: do not modify it. */
    public int[] neighbors(int index) {
        return neighbors[index];
    }

    public int distance(int a, int b) {
        return coord(a).distanceTo(coord(b));
    }

    /** Planar x of the tile centre (odd rows shifted half a tile), for sampling smooth noise. */
    public double centerX(int index) {
        return col(index) + 0.5 * (row(index) & 1);
    }

    /** Planar y of the tile centre, with rows spaced so that all hex centres are equidistant. */
    public double centerY(int index) {
        return row(index) * ROW_SPACING;
    }
}
