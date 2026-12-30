package worldsim.sim;

/**
 * An immutable summary of one camp on one day, for display.
 *
 * @param settlementId   the founding settlement the camp belongs to
 * @param name           the camp's name
 * @param provinceId     the province it lives in
 * @param population     people alive
 * @param households     households
 * @param happiness      mean happiness in [0, 1]
 * @param approval       mean approval of the ruler in [0, 1]
 * @param foodStored     food units in the stockpile
 * @param foodSatisfaction share of yesterday's food demand that was met, in [0, 1]
 * @param births         births since the camp began
 * @param deaths         deaths since the camp began
 */
public record CampSnapshot(
        int settlementId,
        String name,
        int provinceId,
        int population,
        int households,
        double happiness,
        double approval,
        double foodStored,
        double foodSatisfaction,
        long births,
        long deaths) {}
