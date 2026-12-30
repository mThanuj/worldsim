package worldsim.world;

import java.util.List;
import java.util.Optional;

/** A generated world: tiles, provinces and starting settlements. Read-only after generation. */
public final class World {

    private final long seed;
    private final HexGrid grid;
    private final Tile[] tiles;
    private final List<Province> provinces;
    private final List<Settlement> settlements;

    public World(long seed, HexGrid grid, Tile[] tiles, List<Province> provinces, List<Settlement> settlements) {
        if (tiles.length != grid.size()) {
            throw new IllegalArgumentException("expected " + grid.size() + " tiles but got " + tiles.length);
        }
        this.seed = seed;
        this.grid = grid;
        this.tiles = tiles.clone();
        this.provinces = List.copyOf(provinces);
        this.settlements = List.copyOf(settlements);
    }

    public long seed() {
        return seed;
    }

    public HexGrid grid() {
        return grid;
    }

    public int tileCount() {
        return tiles.length;
    }

    public Tile tile(int index) {
        return tiles[index];
    }

    public Tile tile(HexCoord coord) {
        return tiles[grid.index(coord)];
    }

    public List<Province> provinces() {
        return provinces;
    }

    public Province province(int id) {
        return provinces.get(id);
    }

    public List<Settlement> settlements() {
        return settlements;
    }

    public Optional<Settlement> settlementIn(int provinceId) {
        return settlements.stream().filter(s -> s.provinceId() == provinceId).findFirst();
    }

    /**
     * A 64-bit digest of everything generated (terrain, deposits, provinces, settlements). Equal
     * worlds have equal fingerprints, which makes determinism easy to test.
     */
    public long fingerprint() {
        long h = 0xcbf29ce484222325L;
        h = mixIn(h, seed);
        h = mixIn(h, grid.width());
        h = mixIn(h, grid.height());
        for (Tile tile : tiles) {
            h = mixIn(h, tile.terrain().ordinal());
            h = mixIn(h, tile.provinceId());
            ResourceDeposit deposit = tile.deposit();
            h = mixIn(h, deposit == null ? -1 : deposit.type().ordinal());
            h = mixIn(h, deposit == null ? 0 : Double.doubleToLongBits(deposit.amount()));
        }
        for (Province province : provinces) {
            h = mixIn(h, province.name().hashCode());
            h = mixIn(h, province.centerTile());
            for (int neighbor : province.landNeighbors()) {
                h = mixIn(h, neighbor);
            }
            for (int neighbor : province.seaNeighbors()) {
                h = mixIn(h, neighbor);
            }
        }
        for (Settlement settlement : settlements) {
            h = mixIn(h, settlement.name().hashCode());
            h = mixIn(h, settlement.kind().ordinal());
            h = mixIn(h, settlement.provinceId());
            h = mixIn(h, settlement.homeTile());
        }
        return h;
    }

    private static long mixIn(long hash, long value) {
        return (hash ^ value) * 0x100000001b3L;
    }
}
