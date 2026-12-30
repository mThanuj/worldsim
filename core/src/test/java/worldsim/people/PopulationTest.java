package worldsim.people;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PopulationTest {

    private static final Traits TRAITS = new Traits(0.5, 0.5, 0.5);

    private final Population population = new Population();

    @Test
    void humansAndHouseholdsGetAscendingIds() {
        Household first = population.newHousehold();
        Household second = population.newHousehold();
        Human a = population.addHuman(Sex.FEMALE, -3600, TRAITS, first);
        Human b = population.addHuman(Sex.MALE, -3600, TRAITS, second);
        assertThat(first.id()).isZero();
        assertThat(second.id()).isEqualTo(1);
        assertThat(a.id()).isZero();
        assertThat(b.id()).isEqualTo(1);
        assertThat(population.humans()).containsExactly(a, b);
        assertThat(population.size()).isEqualTo(2);
        assertThat(a.household()).isSameAs(first);
        assertThat(first.members()).containsExactly(a);
    }

    @Test
    void movingEmptiesAndRemovesTheOldHousehold() {
        Household home = population.newHousehold();
        Household other = population.newHousehold();
        Human a = population.addHuman(Sex.FEMALE, 0, TRAITS, home);
        Human b = population.addHuman(Sex.MALE, 0, TRAITS, other);

        population.moveTo(a, other);

        assertThat(a.household()).isSameAs(other);
        assertThat(other.members()).containsExactly(b, a);
        assertThat(population.households()).containsExactly(other);
        population.moveTo(a, other);
        assertThat(other.size()).isEqualTo(2);
    }

    @Test
    void removingSomeoneFreesTheirSpouseAndTheirHousehold() {
        Household home = population.newHousehold();
        Human wife = population.addHuman(Sex.FEMALE, 0, TRAITS, home);
        Human husband = population.addHuman(Sex.MALE, 0, TRAITS, home);
        husband.marry(wife);
        assertThat(wife.spouse()).isSameAs(husband);

        population.remove(husband);

        assertThat(wife.spouse()).isNull();
        assertThat(population.humans()).containsExactly(wife);
        assertThat(home.members()).containsExactly(wife);

        population.remove(wife);
        assertThat(population.households()).isEmpty();
        assertThat(population.size()).isZero();
    }

    @Test
    void theExposedListsCannotBeModified() {
        Household home = population.newHousehold();
        Human human = population.addHuman(Sex.FEMALE, 0, TRAITS, home);
        assertThatThrownBy(() -> population.humans().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> population.households().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> home.members().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(human.id()).isZero();
    }

    @Test
    void humanValuesAreClampedAndGriefCountsDays() {
        Human human = population.addHuman(Sex.MALE, 0, TRAITS, population.newHousehold());
        human.setHealth(2.0);
        human.setHappiness(-1.0);
        human.setApproval(5.0);
        human.setExpectation(-3.0);
        assertThat(human.health()).isEqualTo(1.0);
        assertThat(human.happiness()).isZero();
        assertThat(human.approval()).isEqualTo(1.0);
        assertThat(human.expectation()).isZero();

        assertThat(human.daysSinceFamilyLoss()).isEqualTo(Human.NO_RECENT_LOSS);
        human.tickFamilyLoss();
        assertThat(human.daysSinceFamilyLoss()).isEqualTo(Human.NO_RECENT_LOSS);
        human.markFamilyLoss();
        human.tickFamilyLoss();
        human.tickFamilyLoss();
        assertThat(human.daysSinceFamilyLoss()).isEqualTo(2);
    }

    @Test
    void everyHumanHasWeightsForTheirTraits() {
        Human human = population.addHuman(Sex.MALE, 0, new Traits(0.2, 0.9, 0.8), population.newHousehold());
        assertThat(human.weights()).containsExactly(HappinessModel.weights(new Traits(0.2, 0.9, 0.8)));
    }
}
