package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class NameGeneratorTest {

    @Test
    void namesAreUniqueCapitalisedAndNonTrivial() {
        NameGenerator names = new NameGenerator(RngStreams.stream(1, "names"));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String name = names.next();
            assertThat(name).hasSizeGreaterThanOrEqualTo(4);
            assertThat(Character.isUpperCase(name.charAt(0))).isTrue();
            assertThat(seen.add(name)).as("duplicate name %s", name).isTrue();
        }
    }

    @Test
    void sameStreamGivesSameNames() {
        NameGenerator a = new NameGenerator(RngStreams.stream(1, "names"));
        NameGenerator b = new NameGenerator(RngStreams.stream(1, "names"));
        for (int i = 0; i < 20; i++) {
            assertThat(a.next()).isEqualTo(b.next());
        }
    }
}
