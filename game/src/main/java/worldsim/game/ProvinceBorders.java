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
