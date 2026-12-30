package worldsim.world.gen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import worldsim.economy.ForageCapacity;
import worldsim.world.HexGrid;
import worldsim.world.Province;
import worldsim.world.ProvinceStats;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.Terrain;

/**
 * Chooses where founding nations and neutral villages start. Founders get fertile, resource-rich
 * provinces that are as far apart as possible; villages fill good provinces that remain.
 */
public final class StartPlacer {

    /** Wild food per day a province must offer so that a 50-person camp can live off it (about 42 are eaten daily). */
    static final double STRONG_MIN_FORAGE = 45.0;
    static final double BASIC_MIN_FORAGE = 30.0;
    /** A "strong" start has farmland, wood, stone and at least one ore tile (ore feeds the tool chain), and enough food. */
    static final int STRONG_MIN_FERTILE_TILES = 6;
    static final int STRONG_MIN_TIMBER_TILES = 3;
    static final int STRONG_MIN_STONE_TILES = 2;
    static final int STRONG_MIN_ORE_TILES = 1;
    /** A "basic" start has just enough farmland and wood to survive; used only when strong starts run out. */
    static final int BASIC_MIN_FERTILE_TILES = 5;
    static final int BASIC_MIN_TIMBER_TILES = 3;
    /** A village's home must be at least this many tiles from every founding nation's home. */
    static final int MIN_VILLAGE_DISTANCE_FROM_FOUNDER = 8;

    private StartPlacer() {}

    public static List<Settlement> place(
            WorldGenConfig config,
            HexGrid grid,
            Terrain[] terrain,
            ResourceDeposit[] deposits,
            List<Province> provinces) {
        int[] home = new int[provinces.size()];
        for (Province province : provinces) {
            home[province.id()] = homeTile(grid, terrain, deposits, province);
        }

        List<Integer> founderPool = founderPool(config, provinces, home);
        List<Integer> founders = farthestPoint(grid, home, founderPool, List.of(), config.foundingNations());

        List<Integer> villageCandidates = new ArrayList<>();
        for (Province province : bestFirst(provinces)) {
            int id = province.id();
            if (home[id] < 0 || founders.contains(id)) {
                continue;
            }
            boolean farEnough = true;
            for (int founder : founders) {
                if (grid.distance(home[id], home[founder]) < MIN_VILLAGE_DISTANCE_FROM_FOUNDER) {
                    farEnough = false;
                    break;
                }
            }
            if (farEnough) {
                villageCandidates.add(id);
            }
        }
        int villagePoolSize = Math.min(villageCandidates.size(), Math.max(config.villageCount(), (int) Math.ceil(villageCandidates.size() * 0.7)));
        List<Integer> villages =
                farthestPoint(grid, home, villageCandidates.subList(0, villagePoolSize), founders, config.villageCount());

        NameGenerator names = new NameGenerator(RngStreams.stream(config.seed(), "settlement-names"));
        List<Settlement> settlements = new ArrayList<>();
        for (int province : founders) {
            settlements.add(new Settlement(settlements.size(), names.next(), SettlementKind.FOUNDING, province, home[province]));
        }
        for (int province : villages) {
            settlements.add(new Settlement(settlements.size(), names.next(), SettlementKind.VILLAGE, province, home[province]));
        }
        return settlements;
    }

    /**
     * The best tier of provinces that has enough members for every founder: strong starts, else
     * basic starts, else any province with a home tile. Spacing, not score, picks among them. Both
     * named tiers require enough wild food to feed a founding camp.
     */
    private static List<Integer> founderPool(WorldGenConfig config, List<Province> provinces, int[] home) {
        List<Integer> strong = new ArrayList<>();
        List<Integer> basic = new ArrayList<>();
        List<Integer> any = new ArrayList<>();
        for (Province province : bestFirst(provinces)) {
            if (home[province.id()] < 0) {
                continue;
            }
            any.add(province.id());
            ProvinceStats stats = province.stats();
            double forage = ForageCapacity.of(stats).total();
            if (stats.tiles(ResourceType.FERTILE_SOIL) >= BASIC_MIN_FERTILE_TILES
                    && stats.tiles(ResourceType.TIMBER) >= BASIC_MIN_TIMBER_TILES
                    && forage >= BASIC_MIN_FORAGE) {
                basic.add(province.id());
                if (forage >= STRONG_MIN_FORAGE
                        && stats.tiles(ResourceType.FERTILE_SOIL) >= STRONG_MIN_FERTILE_TILES
                        && stats.tiles(ResourceType.STONE) >= STRONG_MIN_STONE_TILES
                        && stats.tiles(ResourceType.ORE) >= STRONG_MIN_ORE_TILES
                        && stats.tiles(ResourceType.TIMBER) >= STRONG_MIN_TIMBER_TILES) {
                    strong.add(province.id());
                }
            }
        }
        int needed = config.foundingNations();
        List<Integer> candidates = strong.size() >= needed ? strong : basic.size() >= needed ? basic : any;
        if (candidates.size() < needed) {
            throw new IllegalArgumentException("the world has room for only " + candidates.size()
                    + " founding nations but " + needed + " were requested");
        }
        return candidates;
    }

    /** Provinces sorted by start score, highest first (ties by id). */
    private static List<Province> bestFirst(List<Province> provinces) {
        List<Province> ranked = new ArrayList<>(provinces);
        ranked.sort(Comparator.comparingDouble((Province p) -> -startScore(p.stats())).thenComparingInt(Province::id));
        return ranked;
    }

    /** 0..1 rating of how good a province is to start in: farmland, wood, stone, ore, clay and fish. */
    static double startScore(ProvinceStats stats) {
        return 0.35 * Math.min(stats.tiles(ResourceType.FERTILE_SOIL), 20) / 20.0
                + 0.25 * Math.min(stats.tiles(ResourceType.TIMBER), 15) / 15.0
                + 0.15 * Math.min(stats.tiles(ResourceType.STONE), 10) / 10.0
                + 0.10 * Math.min(stats.tiles(ResourceType.ORE), 5) / 5.0
                + 0.05 * Math.min(stats.tiles(ResourceType.CLAY), 5) / 5.0
                + 0.10 * Math.min(stats.tiles(ResourceType.FISH), 5) / 5.0;
    }

    /**
     * Picks up to {@code count} provinces from {@code pool} (ordered best first). Each pick is the
     * one whose home is farthest from every home already placed; ties keep the better-ranked province.
     */
    private static List<Integer> farthestPoint(
            HexGrid grid, int[] home, List<Integer> pool, List<Integer> alreadyPlaced, int count) {
        List<Integer> placed = new ArrayList<>(alreadyPlaced);
        List<Integer> remaining = new ArrayList<>(pool);
        List<Integer> picked = new ArrayList<>();
        while (picked.size() < count && !remaining.isEmpty()) {
            int bestIndex = 0;
            int bestDistance = -1;
            for (int r = 0; r < remaining.size(); r++) {
                int distance = Integer.MAX_VALUE;
                for (int other : placed) {
                    distance = Math.min(distance, grid.distance(home[remaining.get(r)], home[other]));
                }
                if (distance > bestDistance) {
                    bestDistance = distance;
                    bestIndex = r;
                }
            }
            int chosen = remaining.remove(bestIndex);
            picked.add(chosen);
            placed.add(chosen);
        }
        return picked;
    }

    /** The farmland tile nearest the province centre, else any plains tile, else -1. */
    private static int homeTile(HexGrid grid, Terrain[] terrain, ResourceDeposit[] deposits, Province province) {
        int bestFarmland = -1;
        int bestPlains = -1;
        for (int tile : province.tiles()) {
            if (terrain[tile] != Terrain.PLAINS) {
                continue;
            }
            int distance = grid.distance(tile, province.centerTile());
            boolean farmland = deposits[tile] != null && deposits[tile].type() == ResourceType.FERTILE_SOIL;
            if (farmland && (bestFarmland < 0 || distance < grid.distance(bestFarmland, province.centerTile()))) {
                bestFarmland = tile;
            }
            if (bestPlains < 0 || distance < grid.distance(bestPlains, province.centerTile())) {
                bestPlains = tile;
            }
        }
        return bestFarmland >= 0 ? bestFarmland : bestPlains;
    }
}
