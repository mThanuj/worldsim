package worldsim.world.gen;

/** Seeded 2D value noise with smooth interpolation. Stateless after construction, so thread-safe. */
public final class ValueNoise {

    private final long seed;

    public ValueNoise(long seed) {
        this.seed = seed;
    }

    /** One octave of smooth noise at (x, y), in [0, 1]. */
    public double sample(double x, double y) {
        double fx = Math.floor(x);
        double fy = Math.floor(y);
        int x0 = (int) fx;
        int y0 = (int) fy;
        double tx = smooth(x - fx);
        double ty = smooth(y - fy);
        double top = lerp(lattice(x0, y0), lattice(x0 + 1, y0), tx);
        double bottom = lerp(lattice(x0, y0 + 1), lattice(x0 + 1, y0 + 1), tx);
        return lerp(top, bottom, ty);
    }

    /** Several octaves summed, each at twice the frequency and {@code persistence} times the weight; in [0, 1]. */
    public double fractal(double x, double y, int octaves, double persistence) {
        double sum = 0;
        double total = 0;
        double amplitude = 1;
        double frequency = 1;
        for (int octave = 0; octave < octaves; octave++) {
            sum += amplitude * sample(x * frequency + 37.0 * octave, y * frequency - 61.0 * octave);
            total += amplitude;
            amplitude *= persistence;
            frequency *= 2.0;
        }
        return sum / total;
    }

    private double lattice(int x, int y) {
        long h = RngStreams.mix(seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL));
        return (h >>> 11) * 0x1.0p-53;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
