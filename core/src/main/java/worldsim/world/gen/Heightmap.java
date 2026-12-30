package worldsim.world.gen;

/**
 * Per-tile elevation (which decides land versus ocean), per-tile relief (which decides hills and
 * mountains), and the sea level that splits ocean from land. All indexed like {@code HexGrid}.
 */
public record Heightmap(float[] elevation, float[] relief, float seaLevel) {

    public boolean isLand(int index) {
        return elevation[index] > seaLevel;
    }
}
