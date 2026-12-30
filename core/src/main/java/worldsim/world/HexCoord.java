package worldsim.world;

import java.util.List;

/**
 * A position on a pointy-top hex grid in "odd-r" offset coordinates: odd rows are shifted half a
 * hex to the right. A pure value type; it knows nothing about the bounds of any grid.
 */
public record HexCoord(int col, int row) {

    // Neighbour offsets as {dCol, dRow} in the fixed order E, NE, NW, W, SW, SE.
    private static final int[][] EVEN_ROW = {{1, 0}, {0, -1}, {-1, -1}, {-1, 0}, {-1, 1}, {0, 1}};
    private static final int[][] ODD_ROW = {{1, 0}, {1, -1}, {0, -1}, {-1, 0}, {0, 1}, {1, 1}};

    /** The six adjacent positions in a fixed order. They may lie outside any particular grid. */
    public List<HexCoord> neighbors() {
        int[][] offsets = (row & 1) == 0 ? EVEN_ROW : ODD_ROW;
        HexCoord[] result = new HexCoord[6];
        for (int i = 0; i < 6; i++) {
            result[i] = new HexCoord(col + offsets[i][0], row + offsets[i][1]);
        }
        return List.of(result);
    }

    /** Number of steps between two hexes: 0 for the same hex, 1 for neighbours. */
    public int distanceTo(HexCoord other) {
        int ax = cubeX();
        int az = row;
        int ay = -ax - az;
        int bx = other.cubeX();
        int bz = other.row;
        int by = -bx - bz;
        return (Math.abs(ax - bx) + Math.abs(ay - by) + Math.abs(az - bz)) / 2;
    }

    private int cubeX() {
        return col - (row - (row & 1)) / 2;
    }
}
