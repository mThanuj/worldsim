package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class LifeStageTest {

    @Test
    void childrenEatLessThanAdults() {
        assertThat(LifeStage.foodNeed(0)).isEqualTo(0.5);
        assertThat(LifeStage.foodNeed(4)).isEqualTo(0.5);
        assertThat(LifeStage.foodNeed(5)).isEqualTo(0.75);
        assertThat(LifeStage.foodNeed(11)).isEqualTo(0.75);
        assertThat(LifeStage.foodNeed(12)).isEqualTo(1.0);
        assertThat(LifeStage.foodNeed(80)).isEqualTo(1.0);
    }

    @Test
    void workCapacityRisesWithAgeAndFallsInOldAge() {
        assertThat(LifeStage.workCapacity(11)).isZero();
        assertThat(LifeStage.workCapacity(12)).isEqualTo(0.5);
        assertThat(LifeStage.workCapacity(15)).isEqualTo(0.5);
        assertThat(LifeStage.workCapacity(16)).isEqualTo(1.0);
        assertThat(LifeStage.workCapacity(59)).isEqualTo(1.0);
        assertThat(LifeStage.workCapacity(60)).isEqualTo(0.5);
    }

    @Test
    void adulthoodStartsAtSixteen() {
        assertThat(LifeStage.isAdult(15)).isFalse();
        assertThat(LifeStage.isAdult(16)).isTrue();
    }

    @Test
    void healthCapFallsAfterFiftyAndBottomsOutAtThirtyPercent() {
        assertThat(LifeStage.healthCap(30)).isEqualTo(1.0);
        assertThat(LifeStage.healthCap(50)).isEqualTo(1.0);
        assertThat(LifeStage.healthCap(70)).isCloseTo(1.0 - 0.012 * 20, within(1e-12));
        assertThat(LifeStage.healthCap(120)).isEqualTo(0.3);
    }
}
