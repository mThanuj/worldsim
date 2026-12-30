package worldsim.world.gen;

import java.util.SplittableRandom;

/**
 * Derives independent, reproducible random streams from the world seed. Each generation stage asks
 * for its own named stream, so adding randomness to one stage never shifts another stage's results.
 */
public final class RngStreams {

    private RngStreams() {}

    public static SplittableRandom stream(long worldSeed, String name) {
        long state = mix(worldSeed);
        for (int i = 0; i < name.length(); i++) {
            state = mix(state ^ name.charAt(i));
        }
        return new SplittableRandom(state);
    }

    /** SplitMix64 finalizer: a fast, well-distributed 64-bit mixing function. */
    public static long mix(long z) {
        z += 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
