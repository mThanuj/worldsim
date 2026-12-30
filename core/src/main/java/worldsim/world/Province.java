package worldsim.world;

import java.util.List;

/**
 * A contiguous group of land tiles; the unit for population, stockpiles, construction and armies.
 *
 * @param id            index of this province in {@code World.provinces()}
 * @param name          generated display name
 * @param tiles         indices of its tiles, ascending
 * @param centerTile    the tile nearest its centroid
 * @param stats         derived figures (fertility, resources, terrain costs)
 * @param landNeighbors ids of provinces that share a tile edge, ascending
 * @param seaNeighbors  ids of provinces reachable across a short stretch of sea (not land neighbours), ascending
 */
public record Province(
        int id,
        String name,
        List<Integer> tiles,
        int centerTile,
        ProvinceStats stats,
        List<Integer> landNeighbors,
        List<Integer> seaNeighbors) {

    public Province {
        tiles = List.copyOf(tiles);
        landNeighbors = List.copyOf(landNeighbors);
        seaNeighbors = List.copyOf(seaNeighbors);
    }
}
