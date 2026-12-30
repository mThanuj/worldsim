package worldsim.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class StockpileTest {

    @Test
    void thereAreFourteenGoodsAndOnlyGrainFishAndBreadAreEdible() {
        assertThat(Good.values()).hasSize(14);
        assertThat(Arrays.stream(Good.values()).filter(Good::isEdible))
                .containsExactly(Good.GRAIN, Good.FISH, Good.BREAD);
    }

    @Test
    void addAndRemoveNeverGoBelowZero() {
        Stockpile stock = new Stockpile();
        stock.add(Good.LOGS, 10);
        assertThat(stock.get(Good.LOGS)).isEqualTo(10);
        assertThat(stock.remove(Good.LOGS, 4)).isEqualTo(4);
        assertThat(stock.remove(Good.LOGS, 100)).isEqualTo(6);
        assertThat(stock.get(Good.LOGS)).isZero();
        assertThat(stock.remove(Good.STONE, 5)).isZero();
    }

    @Test
    void rejectsNegativeAmounts() {
        Stockpile stock = new Stockpile();
        assertThatThrownBy(() -> stock.add(Good.LOGS, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> stock.remove(Good.LOGS, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void foodValueCountsOnlyEdibleGoodsByTheirFoodValue() {
        Stockpile stock = new Stockpile();
        stock.add(Good.GRAIN, 10);
        stock.add(Good.FISH, 10);
        stock.add(Good.LOGS, 500);
        assertThat(stock.foodValue()).isCloseTo(10 + 12, within(1e-9));
    }

    @Test
    void eatingUsesGrainFirstThenFish() {
        Stockpile stock = new Stockpile();
        stock.add(Good.GRAIN, 10);
        stock.add(Good.FISH, 10);
        assertThat(stock.consumeFood(15)).isCloseTo(15, within(1e-9));
        assertThat(stock.get(Good.GRAIN)).isZero();
        assertThat(stock.get(Good.FISH)).isCloseTo(10 - 5 / 1.2, within(1e-9));
    }

    @Test
    void eatingMoreThanThereIsReturnsOnlyWhatWasEaten() {
        Stockpile stock = new Stockpile();
        stock.add(Good.GRAIN, 4);
        assertThat(stock.consumeFood(10)).isCloseTo(4, within(1e-9));
        assertThat(stock.foodValue()).isZero();
        assertThat(stock.consumeFood(10)).isZero();
    }

    @Test
    void trimFoodKeepsTheSameShareOfEveryEdibleGoodAndLeavesOtherGoodsAlone() {
        Stockpile stock = new Stockpile();
        stock.add(Good.GRAIN, 10);
        stock.add(Good.FISH, 10);
        stock.add(Good.LOGS, 7);
        double wasted = stock.trimFood(11);
        assertThat(stock.foodValue()).isCloseTo(11, within(1e-9));
        assertThat(wasted).isCloseTo(11, within(1e-9));
        assertThat(stock.get(Good.GRAIN)).isCloseTo(5, within(1e-9));
        assertThat(stock.get(Good.LOGS)).isEqualTo(7);
        assertThat(stock.trimFood(100)).isZero();
    }
}
