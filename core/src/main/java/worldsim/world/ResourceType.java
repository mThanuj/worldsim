package worldsim.world;

/** Raw resources that sit on map tiles. Goods and recipes arrive in a later milestone. */
public enum ResourceType {
    TIMBER('T'),
    STONE('S'),
    CLAY('C'),
    ORE('O'),
    /** Farmland. The deposit's {@code amount} is the soil quality rating in [0.5, 1.0], not a quantity. */
    FERTILE_SOIL('G'),
    FISH('F');

    private final char symbol;

    ResourceType(char symbol) {
        this.symbol = symbol;
    }

    /** One-character symbol used by ASCII resource maps. */
    public char symbol() {
        return symbol;
    }
}
