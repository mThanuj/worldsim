package worldsim.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class WorldTest {

    @Test
    void rejectsATileArrayThatDoesNotMatchTheGrid() {
        assertThatThrownBy(() -> new World(1, new HexGrid(20, 20), new Tile[5], List.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("400");
    }

    @Test
    void depositsRejectNegativeAmounts() {
        assertThatThrownBy(() -> new ResourceDeposit(ResourceType.STONE, -1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new ResourceDeposit(ResourceType.TIMBER, 10, 0.5).isRenewable()).isTrue();
        assertThat(new ResourceDeposit(ResourceType.STONE, 10, 0).isRenewable()).isFalse();
    }
}
