package worldsim.tools;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import worldsim.world.HexGrid;
import worldsim.world.Province;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.Terrain;
import worldsim.world.World;

/** Builds the human-readable statistics summary printed by the headless runner. */
public final class WorldReport {

    private WorldReport() {}

    public static String build(World world, long generationMillis) {
        HexGrid grid = world.grid();
        StringBuilder out = new StringBuilder();
        line(out, "WorldSim world report");
        line(out, "  seed %d | %dx%d tiles | generated in %d ms", world.seed(), grid.width(), grid.height(), generationMillis);

        Map<Terrain, Integer> terrainTiles = new EnumMap<>(Terrain.class);
        Map<ResourceType, Integer> resourceTiles = new EnumMap<>(ResourceType.class);
        Map<ResourceType, Double> resourceAmounts = new EnumMap<>(ResourceType.class);
        for (int i = 0; i < world.tileCount(); i++) {
            terrainTiles.merge(world.tile(i).terrain(), 1, Integer::sum);
            ResourceDeposit deposit = world.tile(i).deposit();
            if (deposit != null) {
                resourceTiles.merge(deposit.type(), 1, Integer::sum);
                resourceAmounts.merge(deposit.type(), deposit.amount(), Double::sum);
            }
        }

        int land = world.tileCount() - terrainTiles.getOrDefault(Terrain.OCEAN, 0);
        List<Integer> landmasses = landmassSizes(world);
        line(out, "");
        line(out, "Land");
        line(out, "  land tiles: %,d of %,d (%.1f%%) | landmasses: %d (largest %,d tiles)",
                land, world.tileCount(), 100.0 * land / world.tileCount(), landmasses.size(),
                landmasses.isEmpty() ? 0 : landmasses.get(0));

        line(out, "");
        line(out, "Terrain");
        for (Terrain terrain : Terrain.values()) {
            int tiles = terrainTiles.getOrDefault(terrain, 0);
            line(out, "  %-10s %,7d  %5.1f%%", terrain, tiles, 100.0 * tiles / world.tileCount());
        }

        line(out, "");
        line(out, "Resources (farmland total is summed soil quality, 0.5-1.0 per tile)");
        for (ResourceType type : ResourceType.values()) {
            line(out, "  %-13s %,6d tiles  %,12.0f total",
                    type, resourceTiles.getOrDefault(type, 0), resourceAmounts.getOrDefault(type, 0.0));
        }

        appendProvinces(out, world);
        appendSettlements(out, world);
        return out.toString();
    }

    private static void appendProvinces(StringBuilder out, World world) {
        List<Province> provinces = world.provinces();
        int smallest = Integer.MAX_VALUE;
        int largest = 0;
        int total = 0;
        int landLinks = 0;
        int seaLinks = 0;
        int unlinked = 0;
        for (Province province : provinces) {
            int size = province.tiles().size();
            smallest = Math.min(smallest, size);
            largest = Math.max(largest, size);
            total += size;
            landLinks += province.landNeighbors().size();
            seaLinks += province.seaNeighbors().size();
            if (province.landNeighbors().isEmpty() && province.seaNeighbors().isEmpty()) {
                unlinked++;
            }
        }
        line(out, "");
        line(out, "Provinces");
        line(out, "  count: %d | tiles per province: min %d, avg %.1f, max %d",
                provinces.size(), provinces.isEmpty() ? 0 : smallest, provinces.isEmpty() ? 0.0 : (double) total / provinces.size(), largest);
        line(out, "  land links: %d | sea links: %d | provinces with no links: %d", landLinks / 2, seaLinks / 2, unlinked);
    }

    private static void appendSettlements(StringBuilder out, World world) {
        HexGrid grid = world.grid();
        List<Settlement> founders = new ArrayList<>();
        List<Settlement> villages = new ArrayList<>();
        for (Settlement settlement : world.settlements()) {
            (settlement.kind() == SettlementKind.FOUNDING ? founders : villages).add(settlement);
        }

        int nearestPair = Integer.MAX_VALUE;
        for (int i = 0; i < founders.size(); i++) {
            for (int j = i + 1; j < founders.size(); j++) {
                nearestPair = Math.min(nearestPair, grid.distance(founders.get(i).homeTile(), founders.get(j).homeTile()));
            }
        }
        line(out, "");
        line(out, "Settlements");
        line(out, "  founding nations: %d | nearest pair: %s", founders.size(),
                nearestPair == Integer.MAX_VALUE ? "n/a" : nearestPair + " tiles apart");
        for (Settlement founder : founders) {
            Province province = world.province(founder.provinceId());
            line(out, "  %2d. %-14s in %-14s home (%d,%d)  fertility %.2f  timber %d  stone %d  ore %d  clay %d  fish %d",
                    founder.id() + 1, founder.name(), province.name(),
                    grid.col(founder.homeTile()), grid.row(founder.homeTile()),
                    province.stats().fertility(),
                    province.stats().tiles(ResourceType.TIMBER), province.stats().tiles(ResourceType.STONE),
                    province.stats().tiles(ResourceType.ORE), province.stats().tiles(ResourceType.CLAY),
                    province.stats().tiles(ResourceType.FISH));
        }

        int nearestVillage = Integer.MAX_VALUE;
        for (Settlement village : villages) {
            for (Settlement founder : founders) {
                nearestVillage = Math.min(nearestVillage, grid.distance(village.homeTile(), founder.homeTile()));
            }
        }
        line(out, "  neutral villages: %d | nearest to a founding nation: %s", villages.size(),
                nearestVillage == Integer.MAX_VALUE ? "n/a" : nearestVillage + " tiles");
    }

    /** Sizes of all connected land masses, largest first. */
    private static List<Integer> landmassSizes(World world) {
        HexGrid grid = world.grid();
        boolean[] visited = new boolean[grid.size()];
        List<Integer> sizes = new ArrayList<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int start = 0; start < grid.size(); start++) {
            if (!world.tile(start).terrain().isLand() || visited[start]) {
                continue;
            }
            int size = 0;
            visited[start] = true;
            queue.add(start);
            while (!queue.isEmpty()) {
                int tile = queue.poll();
                size++;
                for (int neighbor : grid.neighbors(tile)) {
                    if (world.tile(neighbor).terrain().isLand() && !visited[neighbor]) {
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

    private static void line(StringBuilder out, String format, Object... args) {
        out.append(String.format(Locale.ROOT, format, args)).append('\n');
    }
}
