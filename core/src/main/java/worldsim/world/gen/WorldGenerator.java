package worldsim.world.gen;

import java.util.List;
import worldsim.world.HexCoord;
import worldsim.world.HexGrid;
import worldsim.world.ResourceDeposit;
import worldsim.world.Settlement;
import worldsim.world.Terrain;
import worldsim.world.Tile;
import worldsim.world.World;

/** Runs the whole generation pipeline. The same config always produces the same world. */
public final class WorldGenerator {

    private WorldGenerator() {}

    public static World generate(WorldGenConfig config) {
        HexGrid grid = new HexGrid(config.width(), config.height());
        Heightmap heightmap = HeightmapGenerator.generate(config, grid);
        Climate climate = ClimateGenerator.generate(config, grid, heightmap);
        Terrain[] terrain = TerrainClassifier.classify(grid, heightmap, climate);
        ResourceDeposit[] deposits = ResourcePlacer.place(config, grid, terrain);
        ProvinceLayout layout = ProvinceGenerator.generate(config, grid, terrain, deposits);
        List<Settlement> settlements =
                StartPlacer.place(config, grid, terrain, deposits, layout.provinces());

        Tile[] tiles = new Tile[grid.size()];
        for (int i = 0; i < tiles.length; i++) {
            tiles[i] = new Tile(new HexCoord(grid.col(i), grid.row(i)), terrain[i], deposits[i], layout.provinceOfTile()[i]);
        }
        return new World(config.seed(), grid, tiles, layout.provinces(), settlements);
    }
}
