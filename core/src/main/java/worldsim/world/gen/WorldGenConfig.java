package worldsim.world.gen;

/**
 * Everything that determines a generated world. The same config always yields the same world.
 *
 * @param seed             master seed; every generation stage derives its own RNG stream from it
 * @param width            map width in tiles
 * @param height           map height in tiles
 * @param landRatio        target share of tiles that are land (before tiny islands are removed)
 * @param provinceCount    target number of provinces (extra ones are added for unreachable islands)
 * @param foundingNations  number of founding nations (the player plus the AI rivals)
 * @param villageCount     number of neutral villages (fewer are placed if there is no room)
 */
public record WorldGenConfig(
        long seed,
        int width,
        int height,
        double landRatio,
        int provinceCount,
        int foundingNations,
        int villageCount) {

    public WorldGenConfig {
        if (width < 20 || height < 20) {
            throw new IllegalArgumentException("map must be at least 20x20, was " + width + "x" + height);
        }
        if (landRatio < 0.15 || landRatio > 0.80) {
            throw new IllegalArgumentException("landRatio must be within [0.15, 0.80], was " + landRatio);
        }
        if (foundingNations < 1) {
            throw new IllegalArgumentException("foundingNations must be at least 1, was " + foundingNations);
        }
        if (provinceCount < foundingNations) {
            throw new IllegalArgumentException(
                    "provinceCount (" + provinceCount + ") must be at least foundingNations (" + foundingNations + ")");
        }
        if (villageCount < 0) {
            throw new IllegalArgumentException("villageCount must not be negative, was " + villageCount);
        }
    }

    /** The default game world: 200x120 tiles, 40% land, about 120 provinces, 8 nations, 30 villages. */
    public static WorldGenConfig defaults(long seed) {
        return new WorldGenConfig(seed, 200, 120, 0.40, 120, 8, 30);
    }
}
