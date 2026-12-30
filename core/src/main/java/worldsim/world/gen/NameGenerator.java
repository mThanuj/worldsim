package worldsim.world.gen;

import java.util.HashSet;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Makes pronounceable place names such as "Kelmoor" or "Varanstead", unique per instance. */
public final class NameGenerator {

    private static final String[] STARTS = {
        "Al", "Ber", "Cor", "Dun", "El", "Fal", "Gar", "Hal", "Is", "Jor", "Kel", "Lor", "Mar",
        "Nor", "Os", "Per", "Quil", "Ran", "Sol", "Tar", "Ul", "Var", "Wen", "Yor", "Zan"
    };
    private static final String[] MIDDLES = {
        "", "", "", "a", "e", "i", "o", "u", "an", "en", "in", "on", "ar", "or", "el", "ad"
    };
    private static final String[] ENDS = {
        "dale", "moor", "wick", "ford", "haven", "mont", "vale", "stead", "reach", "fell", "mere",
        "burg", "ton", "by", "holm"
    };
    private static final int RETRIES = 50;

    private final RandomGenerator rng;
    private final Set<String> used = new HashSet<>();

    public NameGenerator(RandomGenerator rng) {
        this.rng = rng;
    }

    public String next() {
        for (int attempt = 0; attempt < RETRIES; attempt++) {
            String name = STARTS[rng.nextInt(STARTS.length)]
                    + MIDDLES[rng.nextInt(MIDDLES.length)]
                    + ENDS[rng.nextInt(ENDS.length)];
            if (used.add(name)) {
                return name;
            }
        }
        // Practically unreachable; keeps names unique even if the pool is exhausted.
        String base = STARTS[rng.nextInt(STARTS.length)] + ENDS[rng.nextInt(ENDS.length)];
        int suffix = 2;
        while (!used.add(base + " " + suffix)) {
            suffix++;
        }
        return base + " " + suffix;
    }
}
