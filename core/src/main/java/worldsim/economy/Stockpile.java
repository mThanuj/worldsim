package worldsim.economy;

import java.util.EnumMap;
import java.util.Map;

/** A store of goods. Amounts never go negative. */
public final class Stockpile {

    private final Map<Good, Double> amounts = new EnumMap<>(Good.class);

    public double get(Good good) {
        return amounts.getOrDefault(good, 0.0);
    }

    public void add(Good good, double amount) {
        if (amount < 0 || Double.isNaN(amount)) {
            throw new IllegalArgumentException("cannot add a negative amount: " + amount);
        }
        amounts.merge(good, amount, Double::sum);
    }

    /** Removes up to {@code amount} and returns how much was actually removed. */
    public double remove(Good good, double amount) {
        if (amount < 0 || Double.isNaN(amount)) {
            throw new IllegalArgumentException("cannot remove a negative amount: " + amount);
        }
        double removed = Math.min(amount, get(good));
        amounts.put(good, get(good) - removed);
        return removed;
    }

    /** Total food units available across all edible goods. */
    public double foodValue() {
        double total = 0;
        for (Good good : Good.values()) {
            if (good.isEdible()) {
                total += get(good) * good.foodValue();
            }
        }
        return total;
    }

    /**
     * Eats up to {@code foodUnits}, using edible goods in enum order (grain, fish, bread), and
     * returns the food units actually eaten.
     */
    public double consumeFood(double foodUnits) {
        double remaining = foodUnits;
        for (Good good : Good.values()) {
            if (remaining <= 0) {
                break;
            }
            if (!good.isEdible()) {
                continue;
            }
            double availableUnits = get(good) * good.foodValue();
            double eaten = Math.min(remaining, availableUnits);
            if (eaten > 0) {
                amounts.put(good, Math.max(0.0, get(good) - eaten / good.foodValue()));
                remaining -= eaten;
            }
        }
        return foodUnits - remaining;
    }

    /**
     * Throws away food beyond {@code maxFoodUnits}, shrinking every edible good by the same share,
     * and returns the food units wasted.
     */
    public double trimFood(double maxFoodUnits) {
        double total = foodValue();
        if (total <= maxFoodUnits) {
            return 0.0;
        }
        double keep = Math.max(0.0, maxFoodUnits) / total;
        for (Good good : Good.values()) {
            if (good.isEdible()) {
                amounts.put(good, get(good) * keep);
            }
        }
        return total - foodValue();
    }
}
