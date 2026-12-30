package worldsim.people;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class HappinessModelTest {

    private static final double[] BASE = HappinessModel.weights(new Traits(0.5, 0.5, 0.5));

    @Test
    void neutralTraitsGiveTheSpecBaseWeights() {
        assertThat(BASE[0]).isCloseTo(0.40, within(1e-12));
        assertThat(BASE[1]).isCloseTo(0.25, within(1e-12));
        assertThat(BASE[2]).isCloseTo(0.20, within(1e-12));
        assertThat(BASE[3]).isCloseTo(0.15, within(1e-12));
    }

    @Test
    void traitsShiftWeightsButTheyAlwaysSumToOne() {
        for (double conformity : new double[] {0, 0.5, 1}) {
            for (double greed : new double[] {0, 0.5, 1}) {
                double[] weights = HappinessModel.weights(new Traits(greed, 0.5, conformity));
                assertThat(Arrays.stream(weights).sum()).isCloseTo(1.0, within(1e-12));
                for (double weight : weights) {
                    assertThat(weight).isPositive();
                }
            }
        }
        assertThat(HappinessModel.weights(new Traits(0.5, 0.5, 1.0))[1]).isGreaterThan(BASE[1]);
        assertThat(HappinessModel.weights(new Traits(1.0, 0.5, 0.5))[3]).isGreaterThan(BASE[3]);
    }

    @Test
    void fullyMetNeedsGiveFullWellbeingAndNothingMetGivesZero() {
        Needs needs = new Needs();
        assertThat(HappinessModel.wellbeing(needs, BASE)).isCloseTo(1.0, within(1e-12));
        for (Need need : Need.values()) {
            needs.set(need, 0.0);
        }
        assertThat(HappinessModel.wellbeing(needs, BASE)).isZero();
    }

    @Test
    void higherLayersCountOnlyAsMuchAsTheLayersBeneathThemAreMet() {
        Needs hungry = new Needs();
        hungry.set(Need.FOOD, 0.5);
        hungry.set(Need.SHELTER, 0.5);
        hungry.set(Need.HEALTH, 0.5);
        // S = 0.5: 0.40*0.5 + 0.25*1*0.5 + 0.20*1*0.5 + 0.15*1*0.5
        assertThat(HappinessModel.wellbeing(hungry, BASE)).isCloseTo(0.5, within(1e-12));

        Needs lawless = new Needs();
        lawless.set(Need.ORDER, 0.5);
        lawless.set(Need.JOB_SECURITY, 0.5);
        lawless.set(Need.PEACE, 0.5);
        // Sa = 0.5: 0.40 + 0.25*0.5*1 + 0.20*1*0.5 + 0.15*1*0.5
        assertThat(HappinessModel.wellbeing(lawless, BASE)).isCloseTo(0.4 + 0.125 + 0.1 + 0.075, within(1e-12));
    }

    @Test
    void expectationDriftsTowardWellbeingByOnePercentPerDay() {
        assertThat(HappinessModel.nextExpectation(0.5, 1.0)).isCloseTo(0.505, within(1e-12));
        assertThat(HappinessModel.nextExpectation(0.8, 0.8)).isEqualTo(0.8);
    }

    @Test
    void happinessRewardsImprovementAndPunishesCuts() {
        assertThat(HappinessModel.happiness(0.8, 0.6)).isCloseTo(0.9, within(1e-12));
        assertThat(HappinessModel.happiness(0.6, 0.8)).isCloseTo(0.5, within(1e-12));
        assertThat(HappinessModel.happiness(0.7, 0.7)).isCloseTo(0.7, within(1e-12));
        assertThat(HappinessModel.happiness(0.95, 0.2)).isEqualTo(1.0);
        assertThat(HappinessModel.happiness(0.1, 0.9)).isZero();
    }

    @Test
    void approvalMovesFivePercentTowardHappinessEachWeek() {
        assertThat(HappinessModel.nextApproval(0.5, 1.0)).isCloseTo(0.525, within(1e-12));
        assertThat(HappinessModel.nextApproval(0.5, 0.0)).isCloseTo(0.475, within(1e-12));
    }

    @Test
    void contentAndMiserableThresholdsMatchTheSpec() {
        assertThat(HappinessModel.CONTENT_FROM).isEqualTo(0.6);
        assertThat(HappinessModel.MISERABLE_BELOW).isEqualTo(0.3);
    }
}
