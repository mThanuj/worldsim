package worldsim.sim;

import worldsim.economy.ForageCapacity;
import worldsim.economy.Stockpile;
import worldsim.people.Population;

/** One community living communally in a province: its people, shared stockpile and surroundings. */
public final class Camp {

    private final int settlementId;
    private final String name;
    private final int provinceId;
    private final Population population;
    private final Stockpile stockpile;
    private final CampEnvironment environment;
    private final ForageCapacity forage;
    private final CampLedger ledger = new CampLedger();
    private final int startingPopulation;
    private double foodSatisfaction = 1.0;

    public Camp(
            int settlementId,
            String name,
            int provinceId,
            Population population,
            Stockpile stockpile,
            CampEnvironment environment,
            ForageCapacity forage) {
        this.settlementId = settlementId;
        this.name = name;
        this.provinceId = provinceId;
        this.population = population;
        this.stockpile = stockpile;
        this.environment = environment;
        this.forage = forage;
        this.startingPopulation = population.size();
    }

    public int settlementId() {
        return settlementId;
    }

    public String name() {
        return name;
    }

    public int provinceId() {
        return provinceId;
    }

    public Population population() {
        return population;
    }

    public Stockpile stockpile() {
        return stockpile;
    }

    public CampEnvironment environment() {
        return environment;
    }

    public ForageCapacity forage() {
        return forage;
    }

    public CampLedger ledger() {
        return ledger;
    }

    /** Population when the camp was created; used to check birth and death accounting. */
    public int startingPopulation() {
        return startingPopulation;
    }

    /** Share of yesterday's food demand that was met, in [0, 1]. */
    public double foodSatisfaction() {
        return foodSatisfaction;
    }

    public void setFoodSatisfaction(double value) {
        foodSatisfaction = Math.max(0.0, Math.min(1.0, value));
    }

    /** Files the summary of the year that ends on {@code day}; {@code year} is 1-based. */
    void closeYear(int year, long day) {
        ledger.closeYear(year, PopulationStats.of(population, day), stockpile.foodValue());
    }
}
