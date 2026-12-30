package worldsim.tools;

import worldsim.world.World;
import worldsim.world.gen.WorldGenerator;

/** Headless runner: generates a world from a seed and prints a statistics report and optional ASCII map. */
public final class WorldGenMain {

    private WorldGenMain() {}

    public static void main(String[] args) {
        CliOptions options;
        try {
            options = CliOptions.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            System.err.println();
            System.err.println(CliOptions.usage());
            System.exit(2);
            return;
        }
        if (options.help()) {
            System.out.println(CliOptions.usage());
            return;
        }

        World world;
        long started = System.nanoTime();
        try {
            world = WorldGenerator.generate(options.config());
        } catch (IllegalArgumentException e) {
            System.err.println("error: could not generate a world: " + e.getMessage());
            System.exit(1);
            return;
        }
        long millis = (System.nanoTime() - started) / 1_000_000;

        System.out.println(WorldReport.build(world, millis));
        if (options.mapMode() != null) {
            System.out.println(AsciiMapRenderer.legend(options.mapMode()));
            System.out.println();
            System.out.println(AsciiMapRenderer.render(world, options.mapMode()));
        }
    }
}
