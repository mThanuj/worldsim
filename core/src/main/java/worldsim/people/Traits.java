package worldsim.people;

import java.util.random.RandomGenerator;

/**
 * Personality traits, each in [0, 1].
 *
 * @param greed      cares about wealth and fairness
 * @param boldness   joins and escalates movements (used from the unrest milestone on)
 * @param conformity tolerates authority and values order
 */
public record Traits(double greed, double boldness, double conformity) {

    public Traits {
        check("greed", greed);
        check("boldness", boldness);
        check("conformity", conformity);
    }

    public static Traits random(RandomGenerator rng) {
        return new Traits(rng.nextDouble(), rng.nextDouble(), rng.nextDouble());
    }

    private static void check(String name, double value) {
        if (!(value >= 0.0 && value <= 1.0)) {
            throw new IllegalArgumentException(name + " must be within [0, 1], was " + value);
        }
    }
}
