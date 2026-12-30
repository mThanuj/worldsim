package worldsim.world;

/**
 * One map tile.
 *
 * @param coord      where it is
 * @param terrain    what it is made of
 * @param deposit    the resource on it, or null
 * @param provinceId owning province, or -1 for ocean
 */
public record Tile(HexCoord coord, Terrain terrain, ResourceDeposit deposit, int provinceId) {}
