package worldsim.sim;

/**
 * One camp's figures for one completed year. Population, households, stock and the happiness
 * figures are measured on the last day of the year; the rest cover the whole year.
 */
public record YearSummary(
        int year,
        int population,
        int households,
        int births,
        int naturalDeaths,
        int starvationDeaths,
        int marriages,
        double foodStock,
        double averageFoodSatisfaction,
        double meanHappiness,
        double meanApproval,
        double contentShare,
        double strugglingShare,
        double miserableShare) {}
