package worldsim.tools;

import java.util.List;
import java.util.Locale;
import worldsim.sim.Camp;
import worldsim.sim.SimInvariants;
import worldsim.sim.Simulation;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

/** Headless runner: generates a world, runs the founding camps for N years and prints the population curve. */
public final class SimMain {

    public static final int DEFAULT_YEARS = 60;

    private SimMain() {}

    /** Builds the report for the given seed and number of years. Pure: the same inputs give the same text. */
    public static String run(long seed, int years) {
        World world = WorldGenerator.generate(WorldGenConfig.defaults(seed));
        Simulation simulation = Simulation.create(world);
        simulation.runYears(years);

        StringBuilder out = new StringBuilder();
        out.append(String.format(Locale.ROOT, "seed %d | %d years | start %s%n%n", seed, years, "founding camps"));
        out.append(PopulationCurve.build(simulation, years));
        out.append('\n');
        out.append("Final camps\n");
        for (Camp camp : simulation.camps()) {
            var last = camp.ledger().history().get(camp.ledger().history().size() - 1);
            out.append(String.format(Locale.ROOT,
                    "  %-14s pop %4d  households %3d  food store %8.0f  wild food/day %6.1f  happy %.2f  approval %.2f%n",
                    camp.name(), camp.population().size(), camp.population().households().size(),
                    last.foodStock(), camp.forage().total(), last.meanHappiness(), last.meanApproval()));
        }
        List<String> problems = SimInvariants.check(simulation);
        out.append('\n');
        if (problems.isEmpty()) {
            out.append("Invariants: ok\n");
        } else {
            out.append("Invariants: ").append(problems.size()).append(" problem(s)\n");
            problems.forEach(p -> out.append("  ").append(p).append('\n'));
        }
        return out.toString();
    }

    public static void main(String[] args) {
        long seed = 1;
        int years = DEFAULT_YEARS;
        try {
            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "--seed" -> seed = Long.parseLong(args[++i]);
                    case "--years" -> years = Integer.parseInt(args[++i]);
                    case "--help", "-h" -> {
                        System.out.println("Usage: simrun [--seed <n>] [--years <n>]   (defaults: seed 1, 60 years)");
                        return;
                    }
                    default -> throw new IllegalArgumentException("unknown option: " + args[i]);
                }
            }
        } catch (RuntimeException e) {
            System.err.println("error: " + e.getMessage());
            System.exit(2);
            return;
        }
        if (years < 1) {
            System.err.println("error: --years must be at least 1");
            System.exit(2);
            return;
        }
        System.out.print(run(seed, years));
    }
}
