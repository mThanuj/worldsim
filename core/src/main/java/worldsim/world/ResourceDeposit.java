package worldsim.world;

/**
 * A resource on one tile.
 *
 * @param type           what the deposit is
 * @param amount         units available now (for FERTILE_SOIL: the quality rating in [0.5, 1.0])
 * @param regrowthPerDay units regained per day; 0 for finite deposits and for farmland
 */
public record ResourceDeposit(ResourceType type, double amount, double regrowthPerDay) {

    public ResourceDeposit {
        if (type == null) {
            throw new IllegalArgumentException("type is required");
        }
        if (amount < 0 || regrowthPerDay < 0) {
            throw new IllegalArgumentException("amount and regrowthPerDay must not be negative");
        }
    }

    public boolean isRenewable() {
        return regrowthPerDay > 0;
    }
}
