package worldsim.economy;

/** The 14 goods of the design (spec 6.1). {@code foodValue} is the food units one unit feeds. */
public enum Good {
    LOGS(0),
    STONE(0),
    CLAY(0),
    ORE(0),
    GRAIN(1.0),
    FISH(1.2),
    PLANKS(0),
    BRICKS(0),
    IRON(0),
    FLOUR(0),
    BREAD(1.6),
    TOOLS(0),
    WEAPONS(0),
    FURNITURE(0);

    private final double foodValue;

    Good(double foodValue) {
        this.foodValue = foodValue;
    }

    public double foodValue() {
        return foodValue;
    }

    public boolean isEdible() {
        return foodValue > 0;
    }
}
