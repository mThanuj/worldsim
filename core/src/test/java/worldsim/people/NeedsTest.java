package worldsim.people;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class NeedsTest {

    @Test
    void tenNeedsAreSpreadOverTheFourLayers() {
        assertThat(Need.values()).hasSize(10);
        assertThat(Arrays.stream(Need.values()).filter(n -> n.layer() == Layer.SURVIVAL)).hasSize(3);
        assertThat(Arrays.stream(Need.values()).filter(n -> n.layer() == Layer.SAFETY)).hasSize(3);
        assertThat(Arrays.stream(Need.values()).filter(n -> n.layer() == Layer.BELONGING)).hasSize(2);
        assertThat(Arrays.stream(Need.values()).filter(n -> n.layer() == Layer.FREEDOM)).hasSize(2);
    }

    @Test
    void everyNeedStartsFullyMetAndScoresAreClamped() {
        Needs needs = new Needs();
        for (Need need : Need.values()) {
            assertThat(needs.get(need)).isEqualTo(1.0);
        }
        needs.set(Need.FOOD, -0.5);
        needs.set(Need.SHELTER, 7.0);
        assertThat(needs.get(Need.FOOD)).isZero();
        assertThat(needs.get(Need.SHELTER)).isEqualTo(1.0);
    }

    @Test
    void layerScoreIsTheMeanOfItsNeeds() {
        Needs needs = new Needs();
        needs.set(Need.FOOD, 0.3);
        needs.set(Need.SHELTER, 0.6);
        needs.set(Need.HEALTH, 0.9);
        assertThat(needs.layer(Layer.SURVIVAL)).isCloseTo(0.6, within(1e-9));
        assertThat(needs.layer(Layer.SAFETY)).isEqualTo(1.0);
    }

    @Test
    void theGrievanceIsTheWorstNeedInTheWeakestLayer() {
        Needs needs = new Needs();
        needs.set(Need.FOOD, 0.5);
        needs.set(Need.SHELTER, 0.1);
        needs.set(Need.HEALTH, 0.9);
        assertThat(needs.weakestLayer()).isEqualTo(Layer.SURVIVAL);
        assertThat(needs.topGrievance()).isEqualTo(Need.SHELTER);

        Needs oppressed = new Needs();
        oppressed.set(Need.FOOD, 0.5);
        oppressed.set(Need.RIGHTS, 0.0);
        assertThat(oppressed.weakestLayer()).isEqualTo(Layer.FREEDOM);
        assertThat(oppressed.topGrievance()).isEqualTo(Need.RIGHTS);
    }

    @Test
    void tiesGoToTheLowerLayerAndTheEarlierNeed() {
        Needs content = new Needs();
        assertThat(content.weakestLayer()).isEqualTo(Layer.SURVIVAL);
        assertThat(content.topGrievance()).isEqualTo(Need.FOOD);
    }
}
