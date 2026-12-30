package worldsim.world.gen;

import worldsim.world.HexGrid;

/** Temperature falls toward the poles and with relief (high ground is cold); moisture is smooth noise. */
public final class ClimateGenerator {

    static final double TEMPERATURE_NOISE_FREQUENCY = 0.05;
    static final double MOISTURE_FREQUENCY = 0.06;

    private ClimateGenerator() {}

    public static Climate generate(WorldGenConfig config, HexGrid grid, Heightmap heightmap) {
        ValueNoise temperatureNoise =
                new ValueNoise(RngStreams.stream(config.seed(), "temperature").nextLong());
        ValueNoise moistureNoise = new ValueNoise(RngStreams.stream(config.seed(), "moisture").nextLong());
        int count = grid.size();
        float[] temperature = new float[count];
        float[] moisture = new float[count];
        for (int i = 0; i < count; i++) {
            double x = grid.centerX(i);
            double y = grid.centerY(i);
            double latitude = Math.abs(2.0 * grid.row(i) / (grid.height() - 1) - 1.0); // 0 equator .. 1 pole
            double jitter = temperatureNoise.fractal(
                            x * TEMPERATURE_NOISE_FREQUENCY, y * TEMPERATURE_NOISE_FREQUENCY, 3, 0.5)
                    - 0.5;
            double altitude = heightmap.isLand(i)
                    ? Math.max(0.0, Math.min(1.0, (heightmap.relief()[i] - 0.35) / 0.45))
                    : 0.0;
            temperature[i] = (float) (1.0 - 0.85 * latitude + 0.3 * jitter - 0.35 * altitude);
            moisture[i] = (float) moistureNoise.fractal(x * MOISTURE_FREQUENCY, y * MOISTURE_FREQUENCY, 4, 0.5);
        }
        return new Climate(temperature, moisture);
    }
}
