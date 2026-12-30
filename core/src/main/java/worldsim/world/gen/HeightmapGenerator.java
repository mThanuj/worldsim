package worldsim.world.gen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import worldsim.world.HexGrid;

/**
 * Builds elevation from a few seeded "continent centres" (each a smooth dome), roughened by
 * layered noise and pushed below sea level toward the map edge. The sea level is chosen so that
 * exactly {@code landRatio} of the tiles end up above it. A separate relief noise field, independent
 * of the domes, decides where hills and mountains rise, so ranges are not confined to continent cores.
 */
public final class HeightmapGenerator {

    static final double NOISE_FREQUENCY = 0.045;
    static final double RELIEF_FREQUENCY = 0.07;
    static final double NOISE_WEIGHT = 0.35;
    static final double DOME_WEIGHT = 1.0;
    /** Dome radius relative to the radius that would give each continent its share of the land. */
    static final double RADIUS_SCALE = 2.0;
    static final double EDGE_FALLOFF_START = 0.65;
    static final double EDGE_FALLOFF_STRENGTH = 0.9;
    static final int CENTER_CANDIDATES = 60;

    private HeightmapGenerator() {}

    /** Roughly one continent per 52 tiles of map "diameter" (3 on the default map), between 2 and 6. */
    static int continentCount(WorldGenConfig config) {
        int count = (int) Math.round(Math.sqrt((double) config.width() * config.height()) / 52.0);
        return Math.max(2, Math.min(6, count));
    }

    public static Heightmap generate(WorldGenConfig config, HexGrid grid) {
        ValueNoise noise = new ValueNoise(RngStreams.stream(config.seed(), "heightmap").nextLong());
        ValueNoise reliefNoise = new ValueNoise(RngStreams.stream(config.seed(), "relief").nextLong());
        List<double[]> domes = continentDomes(config, grid);
        int count = grid.size();
        float[] elevation = new float[count];
        float[] relief = new float[count];
        for (int i = 0; i < count; i++) {
            double x = grid.centerX(i);
            double y = grid.centerY(i);
            double rough = noise.fractal(x * NOISE_FREQUENCY, y * NOISE_FREQUENCY, 5, 0.5);
            relief[i] = (float) reliefNoise.fractal(x * RELIEF_FREQUENCY, y * RELIEF_FREQUENCY, 4, 0.55);
            double dome = 0;
            for (double[] centre : domes) {
                double distance = Math.hypot(x - centre[0], y - centre[1]) / centre[2];
                dome = Math.max(dome, 1.0 - smoothstep(0.1, 1.0, distance));
            }
            double nx = 2.0 * grid.col(i) / (grid.width() - 1) - 1.0;
            double ny = 2.0 * grid.row(i) / (grid.height() - 1) - 1.0;
            double edge = Math.max(Math.abs(nx), Math.abs(ny));
            elevation[i] = (float) (NOISE_WEIGHT * rough
                    + DOME_WEIGHT * dome
                    - EDGE_FALLOFF_STRENGTH * smoothstep(EDGE_FALLOFF_START, 1.0, edge));
        }
        float[] sorted = elevation.clone();
        Arrays.sort(sorted);
        int oceanTiles = (int) Math.round((1.0 - config.landRatio()) * count);
        float seaLevel = sorted[Math.min(oceanTiles, count - 1)];
        return new Heightmap(elevation, relief, seaLevel);
    }

    /** Continent centres as {x, y, radius} in planar tile units, spread out by best-candidate sampling. */
    private static List<double[]> continentDomes(WorldGenConfig config, HexGrid grid) {
        SplittableRandom rng = RngStreams.stream(config.seed(), "continents");
        int count = continentCount(config);
        double width = grid.width();
        double height = grid.centerY(grid.size() - 1);
        double baseRadius = Math.sqrt(config.landRatio() * width * height / count / Math.PI) * RADIUS_SCALE;
        List<double[]> domes = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            double bestX = 0;
            double bestY = 0;
            double bestSpacing = -1;
            for (int c = 0; c < CENTER_CANDIDATES; c++) {
                double x = width * (0.12 + 0.76 * rng.nextDouble());
                double y = height * (0.12 + 0.76 * rng.nextDouble());
                double spacing = Double.MAX_VALUE;
                for (double[] other : domes) {
                    spacing = Math.min(spacing, Math.hypot(x - other[0], y - other[1]));
                }
                if (spacing > bestSpacing) {
                    bestSpacing = spacing;
                    bestX = x;
                    bestY = y;
                }
            }
            domes.add(new double[] {bestX, bestY, baseRadius * (0.85 + 0.30 * rng.nextDouble())});
        }
        return domes;
    }

    static double smoothstep(double edge0, double edge1, double x) {
        double t = Math.max(0.0, Math.min(1.0, (x - edge0) / (edge1 - edge0)));
        return t * t * (3 - 2 * t);
    }
}
