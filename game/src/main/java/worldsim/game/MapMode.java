package worldsim.game;

/** What the map colours show. */
public enum MapMode {
    TERRAIN("Terrain"),
    PROVINCE("Provinces"),
    RESOURCE("Resources"),
    HAPPINESS("Happiness");

    private final String label;

    MapMode(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
