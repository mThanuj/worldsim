package worldsim.economy;

import worldsim.world.ProvinceStats;
import worldsim.world.ResourceType;

/**
 * How much food a province's wild land can sustainably yield per day to unlimited foragers
 * (food units per day), split into grain-like foods (plants, game, berries) and fish. Wild
 * foraging is a flow limit; it is not depleted in this milestone.
 */
public record ForageCapacity(double grain, double fish) {

    /** Food per day per unit of soil quality on farmland tiles (quality is 0.5 to 1.0). */
    static final double GRAIN_PER_SOIL_QUALITY = 1.6;
    /** Food per day from each forest tile (nuts, berries, game). */
    static final double GRAIN_PER_FOREST_TILE = 0.9;
    /** Food per day from each tile with fish. */
    static final double FISH_PER_FISH_TILE = 2.0;

    public ForageCapacity {
        if (grain < 0 || fish < 0) {
            throw new IllegalArgumentException("capacity must not be negative");
        }
    }

    public static ForageCapacity none() {
        return new ForageCapacity(0, 0);
    }

    public double total() {
        return grain + fish;
    }

    /** The capacity of a province, from the farmland, forest and fish tiles counted in its stats. */
    public static ForageCapacity of(ProvinceStats stats) {
        double grain = GRAIN_PER_SOIL_QUALITY * stats.amount(ResourceType.FERTILE_SOIL)
                + GRAIN_PER_FOREST_TILE * stats.tiles(ResourceType.TIMBER);
        double fish = FISH_PER_FISH_TILE * stats.tiles(ResourceType.FISH);
        return new ForageCapacity(grain, fish);
    }
}
