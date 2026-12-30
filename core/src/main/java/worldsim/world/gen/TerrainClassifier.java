package worldsim.world.gen;

import java.util.ArrayDeque;
import java.util.Arrays;
import worldsim.world.HexGrid;
import worldsim.world.Terrain;

/**
 * Turns relief and climate into terrain. Mountain, hill, desert and forest shares are set by rank
 * among land tiles (not by absolute thresholds), so every seed gets a similar mix of terrain.
 */
public final class TerrainClassifier {

    static final int MIN_ISLAND_TILES = 12;
    static final double MOUNTAIN_SHARE = 0.07;
    static final double HILL_SHARE = 0.15;
    static final double DESERT_SHARE = 0.10;
    static final double FOREST_SHARE = 0.38;
    static final float TUNDRA_TEMPERATURE = 0.28f;
    static final float DESERT_MIN_TEMPERATURE = 0.50f;

    private TerrainClassifier() {}

    public static Terrain[] classify(HexGrid grid, Heightmap heightmap, Climate climate) {
        int count = grid.size();
        boolean[] land = new boolean[count];
        for (int i = 0; i < count; i++) {
            land[i] = heightmap.isLand(i);
        }
        removeSmallIslands(grid, land);

        int landCount = 0;
        for (boolean isLand : land) {
            if (isLand) {
                landCount++;
            }
        }
        float[] reliefs = new float[landCount];
        float[] moistures = new float[landCount];
        int next = 0;
        for (int i = 0; i < count; i++) {
            if (land[i]) {
                reliefs[next] = heightmap.relief()[i];
                moistures[next] = climate.moisture()[i];
                next++;
            }
        }
        Arrays.sort(reliefs);
        Arrays.sort(moistures);
        float mountainFrom = quantile(reliefs, 1.0 - MOUNTAIN_SHARE);
        float hillFrom = quantile(reliefs, 1.0 - MOUNTAIN_SHARE - HILL_SHARE);
        float desertBelow = quantile(moistures, DESERT_SHARE);
        float forestFrom = quantile(moistures, 1.0 - FOREST_SHARE);

        Terrain[] terrain = new Terrain[count];
        for (int i = 0; i < count; i++) {
            if (!land[i]) {
                terrain[i] = Terrain.OCEAN;
                continue;
            }
            float relief = heightmap.relief()[i];
            float temperature = climate.temperature()[i];
            float moisture = climate.moisture()[i];
            if (relief >= mountainFrom) {
                terrain[i] = Terrain.MOUNTAINS;
            } else if (relief >= hillFrom) {
                terrain[i] = Terrain.HILLS;
            } else if (temperature < TUNDRA_TEMPERATURE) {
                terrain[i] = Terrain.TUNDRA;
            } else if (moisture <= desertBelow && temperature > DESERT_MIN_TEMPERATURE) {
                terrain[i] = Terrain.DESERT;
            } else if (moisture >= forestFrom) {
                terrain[i] = Terrain.FOREST;
            } else {
                terrain[i] = Terrain.PLAINS;
            }
        }
        markCoast(grid, terrain);
        return terrain;
    }

    /** Low land touching the ocean becomes COAST; high land (hills, mountains) keeps its terrain. */
    private static void markCoast(HexGrid grid, Terrain[] terrain) {
        Terrain[] original = terrain.clone();
        for (int i = 0; i < terrain.length; i++) {
            Terrain t = original[i];
            if (!t.isLand() || t == Terrain.HILLS || t == Terrain.MOUNTAINS) {
                continue;
            }
            for (int neighbor : grid.neighbors(i)) {
                if (original[neighbor] == Terrain.OCEAN) {
                    terrain[i] = Terrain.COAST;
                    break;
                }
            }
        }
    }

    /** Turns every land mass smaller than {@link #MIN_ISLAND_TILES} back into ocean. */
    private static void removeSmallIslands(HexGrid grid, boolean[] land) {
        boolean[] visited = new boolean[land.length];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        int[] members = new int[land.length];
        for (int start = 0; start < land.length; start++) {
            if (!land[start] || visited[start]) {
                continue;
            }
            int size = 0;
            visited[start] = true;
            queue.add(start);
            while (!queue.isEmpty()) {
                int tile = queue.poll();
                members[size++] = tile;
                for (int neighbor : grid.neighbors(tile)) {
                    if (land[neighbor] && !visited[neighbor]) {
                        visited[neighbor] = true;
                        queue.add(neighbor);
                    }
                }
            }
            if (size < MIN_ISLAND_TILES) {
                for (int m = 0; m < size; m++) {
                    land[members[m]] = false;
                }
            }
        }
    }

    private static float quantile(float[] sorted, double fraction) {
        if (sorted.length == 0) {
            return Float.POSITIVE_INFINITY;
        }
        int index = (int) Math.floor(fraction * sorted.length);
        return sorted[Math.max(0, Math.min(sorted.length - 1, index))];
    }
}
