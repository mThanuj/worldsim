package worldsim.people;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class TraitsTest {

    @Test
    void valuesMustBeWithinZeroAndOne() {
        assertThat(new Traits(0, 0.5, 1).conformity()).isEqualTo(1.0);
        assertThatThrownBy(() -> new Traits(-0.1, 0.5, 0.5)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("greed");
        assertThatThrownBy(() -> new Traits(0.5, 1.1, 0.5)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("boldness");
        assertThatThrownBy(() -> new Traits(0.5, 0.5, Double.NaN)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("conformity");
    }

    @Test
    void randomTraitsAreValidAndReproducible() {
        assertThat(Traits.random(new SplittableRandom(5))).isEqualTo(Traits.random(new SplittableRandom(5)));
        SplittableRandom rng = new SplittableRandom(9);
        for (int i = 0; i < 100; i++) {
            Traits traits = Traits.random(rng);
            assertThat(traits.greed()).isBetween(0.0, 1.0);
            assertThat(traits.boldness()).isBetween(0.0, 1.0);
            assertThat(traits.conformity()).isBetween(0.0, 1.0);
        }
    }
}
