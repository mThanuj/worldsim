package worldsim.world.gen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.TreeSet;
import worldsim.world.HexGrid;
import worldsim.world.Province;
import worldsim.world.ProvinceStats;
import worldsim.world.ResourceDeposit;
import worldsim.world.Terrain;

/**
 * Splits the land into contiguous provinces. Seed tiles are spread out by "best candidate"
 * sampling, then every province grows outward over land in lock-step, so provinces never straddle
 * water. Each landmass is guaranteed at least one province.
 */
public final class ProvinceGenerator {

    static final int SEED_CANDIDATES = 12;
    static final int MIN_TILES_PER_PROVINCE = 4;
    /** Provinces whose coasts are at most this many tiles apart are linked by sea. */
    static final int SEA_LINK_DISTANCE = 8;

    private ProvinceGenerator() {}

    public static ProvinceLayout generate(
            WorldGenConfig config, HexGrid grid, Terrain[] terrain, ResourceDeposit[] deposits) {
        SplittableRandom rng = RngStreams.stream(config.seed(), "provinces");
        int[] landTiles = landTiles(terrain);
        if (landTiles.length == 0) {
            throw new IllegalArgumentException("the world has no land to divide into provinces");
        }

        List<Integer> seeds = chooseSeeds(config, grid, landTiles, rng);
        addSeedsForUnclaimedLandmasses(grid, terrain, seeds);
        int[] provinceOfTile = growProvinces(grid, terrain, seeds);

        int provinceCount = seeds.size();
        List<List<Integer>> tilesByProvince = new ArrayList<>();
        for (int p = 0; p < provinceCount; p++) {
            tilesByProvince.add(new ArrayList<>());
        }
        for (int tile = 0; tile < provinceOfTile.length; tile++) {
            if (provinceOfTile[tile] >= 0) {
                tilesByProvince.get(provinceOfTile[tile]).add(tile);
            }
        }

        List<TreeSet<Integer>> landNeighbors = landNeighbors(grid, provinceOfTile, provinceCount);
        List<TreeSet<Integer>> seaNeighbors = seaNeighbors(grid, terrain, tilesByProvince, landNeighbors);

        NameGenerator names = new NameGenerator(RngStreams.stream(config.seed(), "province-names"));
        List<Province> provinces = new ArrayList<>();
        for (int p = 0; p < provinceCount; p++) {
            List<Integer> tiles = tilesByProvince.get(p);
            provinces.add(new Province(
                    p,
                    names.next(),
                    tiles,
                    centerTile(grid, tiles),
                    ProvinceStats.compute(tiles, terrain, deposits),
                    new ArrayList<>(landNeighbors.get(p)),
                    new ArrayList<>(seaNeighbors.get(p))));
        }
        return new ProvinceLayout(provinceOfTile, provinces);
    }

    private static int[] landTiles(Terrain[] terrain) {
        return java.util.stream.IntStream.range(0, terrain.length)
                .filter(i -> terrain[i].isLand())
                .toArray();
    }

    /** Best-candidate sampling: each new seed is the farthest of a few random land tiles from existing seeds. */
    private static List<Integer> chooseSeeds(
            WorldGenConfig config, HexGrid grid, int[] landTiles, SplittableRandom rng) {
        int target = Math.max(1, Math.min(config.provinceCount(), landTiles.length / MIN_TILES_PER_PROVINCE));
        int[] nearestSeed = new int[grid.size()];
        Arrays.fill(nearestSeed, Integer.MAX_VALUE);
        List<Integer> seeds = new ArrayList<>();
        addSeed(grid, landTiles, nearestSeed, seeds, landTiles[rng.nextInt(landTiles.length)]);
        while (seeds.size() < target) {
            int best = -1;
            int bestDistance = 0;
            for (int c = 0; c < SEED_CANDIDATES; c++) {
                int candidate = landTiles[rng.nextInt(landTiles.length)];
                if (nearestSeed[candidate] > bestDistance) {
                    bestDistance = nearestSeed[candidate];
                    best = candidate;
                }
            }
            if (best >= 0) {
                addSeed(grid, landTiles, nearestSeed, seeds, best);
            }
        }
        return seeds;
    }

    private static void addSeed(HexGrid grid, int[] landTiles, int[] nearestSeed, List<Integer> seeds, int seed) {
        seeds.add(seed);
        for (int tile : landTiles) {
            nearestSeed[tile] = Math.min(nearestSeed[tile], grid.distance(tile, seed));
        }
    }

    /** Any landmass that received no seed gets one, so every land tile ends up in a province. */
    private static void addSeedsForUnclaimedLandmasses(HexGrid grid, Terrain[] terrain, List<Integer> seeds) {
        boolean[] hasSeed = new boolean[grid.size()];
        for (int seed : seeds) {
            hasSeed[seed] = true;
        }
        boolean[] visited = new boolean[grid.size()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        List<Integer> members = new ArrayList<>();
        for (int start = 0; start < grid.size(); start++) {
            if (!terrain[start].isLand() || visited[start]) {
                continue;
            }
            members.clear();
            boolean seeded = false;
            visited[start] = true;
            queue.add(start);
            while (!queue.isEmpty()) {
                int tile = queue.poll();
                members.add(tile);
                seeded |= hasSeed[tile];
                for (int neighbor : grid.neighbors(tile)) {
                    if (terrain[neighbor].isLand() && !visited[neighbor]) {
                        visited[neighbor] = true;
                        queue.add(neighbor);
                    }
                }
            }
            if (!seeded) {
                seeds.add(start); // the lowest-index tile of the landmass
            }
        }
    }

    /** Multi-source breadth-first growth: provinces claim land one ring at a time, in seed order. */
    private static int[] growProvinces(HexGrid grid, Terrain[] terrain, List<Integer> seeds) {
        int[] provinceOfTile = new int[grid.size()];
        Arrays.fill(provinceOfTile, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int p = 0; p < seeds.size(); p++) {
            provinceOfTile[seeds.get(p)] = p;
            queue.add(seeds.get(p));
        }
        while (!queue.isEmpty()) {
            int tile = queue.poll();
            for (int neighbor : grid.neighbors(tile)) {
                if (terrain[neighbor].isLand() && provinceOfTile[neighbor] < 0) {
                    provinceOfTile[neighbor] = provinceOfTile[tile];
                    queue.add(neighbor);
                }
            }
        }
        return provinceOfTile;
    }

    private static List<TreeSet<Integer>> landNeighbors(HexGrid grid, int[] provinceOfTile, int provinceCount) {
        List<TreeSet<Integer>> result = new ArrayList<>();
        for (int p = 0; p < provinceCount; p++) {
            result.add(new TreeSet<>());
        }
        for (int tile = 0; tile < provinceOfTile.length; tile++) {
            int province = provinceOfTile[tile];
            if (province < 0) {
                continue;
            }
            for (int neighbor : grid.neighbors(tile)) {
                int other = provinceOfTile[neighbor];
                if (other >= 0 && other != province) {
                    result.get(province).add(other);
                }
            }
        }
        return result;
    }

    private static List<TreeSet<Integer>> seaNeighbors(
            HexGrid grid, Terrain[] terrain, List<List<Integer>> tilesByProvince, List<TreeSet<Integer>> landNeighbors) {
        int provinceCount = tilesByProvince.size();
        List<List<Integer>> coastal = new ArrayList<>();
        for (List<Integer> tiles : tilesByProvince) {
            List<Integer> shore = new ArrayList<>();
            for (int tile : tiles) {
                for (int neighbor : grid.neighbors(tile)) {
                    if (terrain[neighbor] == Terrain.OCEAN) {
                        shore.add(tile);
                        break;
                    }
                }
            }
            coastal.add(shore);
        }
        List<TreeSet<Integer>> result = new ArrayList<>();
        for (int p = 0; p < provinceCount; p++) {
            result.add(new TreeSet<>());
        }
        for (int a = 0; a < provinceCount; a++) {
            for (int b = a + 1; b < provinceCount; b++) {
                if (landNeighbors.get(a).contains(b) || !shoresWithin(grid, coastal.get(a), coastal.get(b))) {
                    continue;
                }
                result.get(a).add(b);
                result.get(b).add(a);
            }
        }
        return result;
    }

    private static boolean shoresWithin(HexGrid grid, List<Integer> shoreA, List<Integer> shoreB) {
        for (int tileA : shoreA) {
            for (int tileB : shoreB) {
                if (grid.distance(tileA, tileB) <= SEA_LINK_DISTANCE) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The province tile nearest to the province's centroid (lowest index wins ties). */
    private static int centerTile(HexGrid grid, List<Integer> tiles) {
        double sumX = 0;
        double sumY = 0;
        for (int tile : tiles) {
            sumX += grid.centerX(tile);
            sumY += grid.centerY(tile);
        }
        double cx = sumX / tiles.size();
        double cy = sumY / tiles.size();
        int best = tiles.get(0);
        double bestDistance = Double.MAX_VALUE;
        for (int tile : tiles) {
            double dx = grid.centerX(tile) - cx;
            double dy = grid.centerY(tile) - cy;
            double distance = dx * dx + dy * dy;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = tile;
            }
        }
        return best;
    }
}
