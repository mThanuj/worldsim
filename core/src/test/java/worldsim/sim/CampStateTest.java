package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.people.Population;
import worldsim.people.Sex;

class CampStateTest {

    @Test
    void foundingEnvironmentIsTentsAtPeaceWithModerateRights() {
        CampEnvironment env = CampEnvironment.founding();
        assertThat(env.foodStorage()).isEqualTo(6000);
        assertThat(env.shelterCapacity()).isEqualTo(80);
        assertThat(env.shelterQuality()).isEqualTo(0.6);
        assertThat(env.healerCoverage()).isZero();
        assertThat(env.amenityCoverage()).isZero();
        assertThat(env.peaceLevel()).isEqualTo(1.0);
        assertThat(env.fairnessLevel()).isEqualTo(1.0);
    }

    @Test
    void populationStatsSplitPeopleIntoContentStrugglingAndMiserable() {
        Population population = CampFixture.adults(5, 30);
        double[] happiness = {0.9, 0.7, 0.5, 0.4, 0.1};
        for (int i = 0; i < 5; i++) {
            population.humans().get(i).setHappiness(happiness[i]);
            population.humans().get(i).setApproval(0.65);
        }

        PopulationStats stats = PopulationStats.of(population, 0);

        assertThat(stats.population()).isEqualTo(5);
        assertThat(stats.households()).isEqualTo(5);
        assertThat(stats.meanAge()).isEqualTo(30.0);
        assertThat(stats.meanHappiness()).isCloseTo(0.52, within(1e-9));
        assertThat(stats.meanApproval()).isCloseTo(0.65, within(1e-9));
        assertThat(stats.happiness().content()).isCloseTo(0.4, within(1e-9));
        assertThat(stats.happiness().struggling()).isCloseTo(0.4, within(1e-9));
        assertThat(stats.happiness().miserable()).isCloseTo(0.2, within(1e-9));
        assertThat(stats.approval().content()).isEqualTo(1.0);
    }

    @Test
    void anEmptyPopulationHasZeroStats() {
        PopulationStats stats = PopulationStats.of(new Population(), 0);
        assertThat(stats.population()).isZero();
        assertThat(stats.meanHappiness()).isZero();
        assertThat(stats.happiness().content()).isZero();
    }

    @Test
    void theLedgerCountsEventsAndFilesOneSummaryPerYear() {
        Camp camp = CampFixture.camp(1, new ForageCapacity(30, 10), 90);
        camp.ledger().recordBirth();
        camp.ledger().recordBirth();
        camp.ledger().recordDeath(DeathCause.NATURAL);
        camp.ledger().recordDeath(DeathCause.STARVATION);
        camp.ledger().recordMarriage();
        camp.ledger().recordFoodDay(1.0);
        camp.ledger().recordFoodDay(0.5);

        camp.closeYear(1, 359);

        YearSummary first = camp.ledger().history().get(0);
        assertThat(first.year()).isEqualTo(1);
        assertThat(first.population()).isEqualTo(50);
        assertThat(first.births()).isEqualTo(2);
        assertThat(first.naturalDeaths()).isEqualTo(1);
        assertThat(first.starvationDeaths()).isEqualTo(1);
        assertThat(first.marriages()).isEqualTo(1);
        assertThat(first.averageFoodSatisfaction()).isCloseTo(0.75, within(1e-9));
        assertThat(first.foodStock()).isGreaterThan(0);

        camp.closeYear(2, 719);

        YearSummary second = camp.ledger().history().get(1);
        assertThat(second.births()).isZero();
        assertThat(second.naturalDeaths()).isZero();
        assertThat(second.averageFoodSatisfaction()).isEqualTo(1.0);
        assertThat(camp.ledger().totalBirths()).isEqualTo(2);
        assertThat(camp.ledger().totalDeaths()).isEqualTo(2);
    }

    @Test
    void aCampRemembersItsStartingPopulationAndClampsFoodSatisfaction() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 0);
        assertThat(camp.startingPopulation()).isEqualTo(50);
        camp.setFoodSatisfaction(3.0);
        assertThat(camp.foodSatisfaction()).isEqualTo(1.0);
        camp.setFoodSatisfaction(-1.0);
        assertThat(camp.foodSatisfaction()).isZero();
        assertThat(camp.stockpile().get(Good.GRAIN)).isZero();
        assertThat(CampFixture.add(camp.population(), camp.population().newHousehold(), Sex.MALE, 30).id()).isEqualTo(50);
        assertThat(camp.startingPopulation()).isEqualTo(50);
    }
}
