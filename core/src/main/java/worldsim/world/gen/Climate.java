package worldsim.world.gen;

/** Per-tile temperature and moisture, both roughly in [0, 1]. Indexed like {@code HexGrid}. */
public record Climate(float[] temperature, float[] moisture) {}
