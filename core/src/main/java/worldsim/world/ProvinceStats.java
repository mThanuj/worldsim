package worldsim.world;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Figures derived from the tiles of one province.
 *
 * @param landTiles       number of tiles in the province
 * @param fertility       sum of farmland quality ratings divided by tile count, in [0, 1]
 * @param defenseBonus    mean terrain defence bonus (used by battles later)
 * @param movementCost    mean terrain movement cost (used by army travel time later)
 * @param resourceTiles   number of tiles holding each resource type
 * @param resourceAmounts total amount of each resource type (farmland counts quality, not units)
 */
public record ProvinceStats(
        int landTiles,
        double fertility,
        double defenseBonus,
        double movementCost,
        Map<ResourceType, Integer> resourceTiles,
        Map<ResourceType, Double> resourceAmounts) {

    public int tiles(ResourceType type) {
        return resourceTiles.getOrDefault(type, 0);
    }

    public double amount(ResourceType type) {
        return resourceAmounts.getOrDefault(type, 0.0);
    }

    /** Computes the stats for the given tile indices. */
    public static ProvinceStats compute(List<Integer> tileIndices, Terrain[] terrain, ResourceDeposit[] deposits) {
        EnumMap<ResourceType, Integer> tiles = new EnumMap<>(ResourceType.class);
        EnumMap<ResourceType, Double> amounts = new EnumMap<>(ResourceType.class);
        double defense = 0;
        double movement = 0;
        double soil = 0;
        for (int index : tileIndices) {
            defense += terrain[index].defenseBonus();
            movement += terrain[index].movementCost();
            ResourceDeposit deposit = deposits[index];
            if (deposit != null) {
                tiles.merge(deposit.type(), 1, Integer::sum);
                amounts.merge(deposit.type(), deposit.amount(), Double::sum);
                if (deposit.type() == ResourceType.FERTILE_SOIL) {
                    soil += deposit.amount();
                }
            }
        }
        int count = Math.max(1, tileIndices.size());
        return new ProvinceStats(
                tileIndices.size(),
                soil / count,
                defense / count,
                movement / count,
                Collections.unmodifiableMap(tiles),
                Collections.unmodifiableMap(amounts));
    }
}
