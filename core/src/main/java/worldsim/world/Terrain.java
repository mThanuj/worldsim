package worldsim.world;

/** What a tile is made of. Coast is low land next to the ocean; there are no rivers or lakes yet. */
public enum Terrain {
    OCEAN('~', false, 0.0, 0.0),
    COAST(',', true, 0.0, 1.0),
    PLAINS('.', true, 0.0, 1.0),
    FOREST('f', true, 0.10, 1.5),
    HILLS('h', true, 0.20, 2.0),
    MOUNTAINS('^', true, 0.40, 3.0),
    DESERT('d', true, 0.0, 1.5),
    TUNDRA('t', true, 0.0, 1.5);

    private final char symbol;
    private final boolean land;
    private final double defenseBonus;
    private final double movementCost;

    Terrain(char symbol, boolean land, double defenseBonus, double movementCost) {
        this.symbol = symbol;
        this.land = land;
        this.defenseBonus = defenseBonus;
        this.movementCost = movementCost;
    }

    /** One-character symbol used by ASCII map dumps. */
    public char symbol() {
        return symbol;
    }

    public boolean isLand() {
        return land;
    }

    /** Defender bonus (0 = none) used later by battles. */
    public double defenseBonus() {
        return defenseBonus;
    }

    /** Relative cost of an army crossing this tile (1 = plains) used later for travel time. */
    public double movementCost() {
        return movementCost;
    }
}
