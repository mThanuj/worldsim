package worldsim.world.gen;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.SplittableRandom;
import worldsim.world.HexGrid;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Terrain;

/**
 * Puts at most one resource deposit on each land tile, following the terrain rules of the design
 * spec (section 4.2). Rivers do not exist yet, so clay sits on plains close to the sea instead.
 */
public final class ResourcePlacer {

    static final int CLAY_MAX_DISTANCE_FROM_OCEAN = 3;
    static final double CLAY_CHANCE = 0.30;
    static final double FISH_CHANCE = 0.85;
    static final double SOIL_FREQUENCY = 0.08;

    static final double TIMBER_AMOUNT = 400;
    static final double TIMBER_REGROWTH = 0.5;
    static final double FISH_AMOUNT = 300;
    static final double FISH_REGROWTH = 0.4;
    static final double STONE_AMOUNT = 5000;
    static final double CLAY_AMOUNT = 3000;
    static final double ORE_AMOUNT = 1500;

    private ResourcePlacer() {}

    /** Returns an array indexed like the grid; entries are null where a tile has no deposit. */
    public static ResourceDeposit[] place(WorldGenConfig config, HexGrid grid, Terrain[] terrain) {
        SplittableRandom rng = RngStreams.stream(config.seed(), "resources");
        ValueNoise soilNoise = new ValueNoise(RngStreams.stream(config.seed(), "soil").nextLong());
        int[] oceanDistance = distanceToOcean(grid, terrain);

        ResourceDeposit[] deposits = new ResourceDeposit[grid.size()];
        for (int i = 0; i < deposits.length; i++) {
            double roll = rng.nextDouble();
            double variation = 0.6 + 0.8 * rng.nextDouble();
            switch (terrain[i]) {
                case FOREST -> deposits[i] = new ResourceDeposit(ResourceType.TIMBER, TIMBER_AMOUNT * variation, TIMBER_REGROWTH);
                case COAST -> {
                    if (roll < FISH_CHANCE) {
                        deposits[i] = new ResourceDeposit(ResourceType.FISH, FISH_AMOUNT * variation, FISH_REGROWTH);
                    }
                }
                case HILLS -> deposits[i] = hillOrMountain(roll, variation, 0.15, 0.65);
                case MOUNTAINS -> deposits[i] = hillOrMountain(roll, variation, 0.30, 0.85);
                case PLAINS -> {
                    if (oceanDistance[i] <= CLAY_MAX_DISTANCE_FROM_OCEAN && roll < CLAY_CHANCE) {
                        deposits[i] = new ResourceDeposit(ResourceType.CLAY, CLAY_AMOUNT * variation, 0);
                    } else {
                        double field = soilNoise.fractal(
                                grid.centerX(i) * SOIL_FREQUENCY, grid.centerY(i) * SOIL_FREQUENCY, 3, 0.5);
                        double quality = 0.5 + 0.5 * Math.max(0.0, Math.min(1.0, (field - 0.25) / 0.5));
                        deposits[i] = new ResourceDeposit(ResourceType.FERTILE_SOIL, quality, 0);
                    }
                }
                default -> {
                    // OCEAN, DESERT and TUNDRA hold no resources.
                }
            }
        }
        return deposits;
    }

    /** Ore below {@code oreBelow}, stone below {@code stoneBelow}, otherwise bare rock. */
    private static ResourceDeposit hillOrMountain(double roll, double variation, double oreBelow, double stoneBelow) {
        if (roll < oreBelow) {
            return new ResourceDeposit(ResourceType.ORE, ORE_AMOUNT * variation, 0);
        }
        if (roll < stoneBelow) {
            return new ResourceDeposit(ResourceType.STONE, STONE_AMOUNT * variation, 0);
        }
        return null;
    }

    private static int[] distanceToOcean(HexGrid grid, Terrain[] terrain) {
        int[] distance = new int[grid.size()];
        Arrays.fill(distance, Integer.MAX_VALUE);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < distance.length; i++) {
            if (terrain[i] == Terrain.OCEAN) {
                distance[i] = 0;
                queue.add(i);
            }
        }
        while (!queue.isEmpty()) {
            int tile = queue.poll();
            for (int neighbor : grid.neighbors(tile)) {
                if (distance[neighbor] == Integer.MAX_VALUE) {
                    distance[neighbor] = distance[tile] + 1;
                    queue.add(neighbor);
                }
            }
        }
        return distance;
    }
}
