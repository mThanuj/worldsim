package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class WorldGenConfigTest {

    @Test
    void defaultsMatchTheDesignSpec() {
        WorldGenConfig config = WorldGenConfig.defaults(42);
        assertThat(config.seed()).isEqualTo(42);
        assertThat(config.width()).isEqualTo(200);
        assertThat(config.height()).isEqualTo(120);
        assertThat(config.landRatio()).isEqualTo(0.40);
        assertThat(config.provinceCount()).isEqualTo(120);
        assertThat(config.foundingNations()).isEqualTo(8);
        assertThat(config.villageCount()).isEqualTo(30);
    }

    @Test
    void rejectsInvalidValues() {
        assertThatThrownBy(() -> new WorldGenConfig(1, 10, 100, 0.4, 20, 2, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("20x20");
        assertThatThrownBy(() -> new WorldGenConfig(1, 100, 100, 0.95, 20, 2, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("landRatio");
        assertThatThrownBy(() -> new WorldGenConfig(1, 100, 100, 0.4, 20, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("foundingNations");
        assertThatThrownBy(() -> new WorldGenConfig(1, 100, 100, 0.4, 3, 5, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("provinceCount");
        assertThatThrownBy(() -> new WorldGenConfig(1, 100, 100, 0.4, 20, 2, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("villageCount");
    }
}
