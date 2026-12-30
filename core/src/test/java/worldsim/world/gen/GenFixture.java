package worldsim.world.gen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import worldsim.world.HexGrid;
import worldsim.world.Terrain;

/** Runs the early generation stages for a config so stage tests can start from their inputs. */
final class GenFixture {

    final WorldGenConfig config;
    final HexGrid grid;
    final Heightmap heightmap;
    final Climate climate;
    final Terrain[] terrain;

    private GenFixture(WorldGenConfig config, HexGrid grid, Heightmap heightmap, Climate climate, Terrain[] terrain) {
        this.config = config;
        this.grid = grid;
        this.heightmap = heightmap;
        this.climate = climate;
        this.terrain = terrain;
    }

    static GenFixture of(WorldGenConfig config) {
        HexGrid grid = new HexGrid(config.width(), config.height());
        Heightmap heightmap = HeightmapGenerator.generate(config, grid);
        Climate climate = ClimateGenerator.generate(config, grid, heightmap);
        return new GenFixture(config, grid, heightmap, climate, TerrainClassifier.classify(grid, heightmap, climate));
    }

    static GenFixture defaults(long seed) {
        return of(WorldGenConfig.defaults(seed));
    }

    int landTiles() {
        int land = 0;
        for (Terrain t : terrain) {
            if (t.isLand()) {
                land++;
            }
        }
        return land;
    }

    /** Sizes of all connected land masses, largest first. */
    List<Integer> landmassSizes() {
        boolean[] visited = new boolean[grid.size()];
        List<Integer> sizes = new ArrayList<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int start = 0; start < grid.size(); start++) {
            if (!terrain[start].isLand() || visited[start]) {
                continue;
            }
            int size = 0;
            visited[start] = true;
            queue.add(start);
            while (!queue.isEmpty()) {
                int tile = queue.poll();
                size++;
                for (int neighbor : grid.neighbors(tile)) {
                    if (terrain[neighbor].isLand() && !visited[neighbor]) {
                        visited[neighbor] = true;
                        queue.add(neighbor);
                    }
                }
            }
            sizes.add(size);
        }
        sizes.sort(Comparator.reverseOrder());
        return sizes;
    }
}
