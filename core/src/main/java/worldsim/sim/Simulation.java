package worldsim.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.economy.Stockpile;
import worldsim.people.Human;
import worldsim.people.Population;
import worldsim.world.Province;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;
import worldsim.world.gen.RngStreams;

/**
 * Runs the daily simulation of every founding camp: systems in a fixed order, one tick per day.
 * The same world seed always produces the same history.
 */
public final class Simulation {

    public static final int FOUNDING_POPULATION = 50;
    public static final int STARTING_FOOD_DAYS = 90;
    public static final double STARTING_LOGS = 100;
    public static final double STARTING_TOOLS = 20;

    private final World world;
    private final SimClock clock = new SimClock();
    private final List<Camp> camps;
    private final List<SimSystem> systems;
    private final CommandQueue commands = new CommandQueue();
    private final List<AppliedCommand> commandLog = new ArrayList<>();

    private Simulation(World world, List<Camp> camps, List<SimSystem> systems) {
        this.world = world;
        this.camps = List.copyOf(camps);
        this.systems = List.copyOf(systems);
    }

    /** Creates a camp of {@value #FOUNDING_POPULATION} people for every founding nation of the world. */
    public static Simulation create(World world) {
        RandomGenerator foundingRng = RngStreams.stream(world.seed(), "founding-population");
        List<Camp> camps = new ArrayList<>();
        for (Settlement settlement : world.settlements()) {
            if (settlement.kind() != SettlementKind.FOUNDING) {
                continue;
            }
            Province province = world.province(settlement.provinceId());
            Population population = FoundingPopulation.create(foundingRng, FOUNDING_POPULATION);
            camps.add(new Camp(
                    settlement.id(),
                    settlement.name(),
                    province.id(),
                    population,
                    startingCache(population),
                    CampEnvironment.founding(),
                    ForageCapacity.of(province.stats())));
        }
        return of(world, camps);
    }

    /** Creates a simulation over hand-made camps (used by tests and scenarios). */
    public static Simulation of(World world, List<Camp> camps) {
        List<SimSystem> systems = List.of(
                new NeedsSystem(),
                new ForagingSystem(),
                new HappinessSystem(),
                new LifecycleSystem(RngStreams.stream(world.seed(), "lifecycle")));
        return new Simulation(world, camps, systems);
    }

    /** The founding cache: 90 days of food, 100 logs and 20 tools. */
    static Stockpile startingCache(Population population) {
        double perDay = 0;
        for (Human human : population.humans()) {
            perDay += LifeStage.foodNeed(SimClock.ageYears(human.birthDay(), 0));
        }
        Stockpile cache = new Stockpile();
        cache.add(Good.GRAIN, perDay * STARTING_FOOD_DAYS / Good.GRAIN.foodValue());
        cache.add(Good.LOGS, STARTING_LOGS);
        cache.add(Good.TOOLS, STARTING_TOOLS);
        return cache;
    }

    public World world() {
        return world;
    }

    public SimClock clock() {
        return clock;
    }

    public List<Camp> camps() {
        return Collections.unmodifiableList(camps);
    }

    /** Queues a command to be applied at the start of the next tick. Callable from any thread. */
    public void submit(Command command) {
        commands.submit(command);
    }

    /**
     * Every command applied so far, with the day it was applied, in order. Read it only from the
     * thread that steps the simulation, or after that thread has stopped.
     */
    public List<AppliedCommand> commandLog() {
        return Collections.unmodifiableList(commandLog);
    }

    /** Advances the world by one day: first the queued commands, then the systems. */
    public void step() {
        long day = clock.day();
        for (Command command : commands.drain()) {
            command.apply(this);
            commandLog.add(new AppliedCommand(day, command));
        }
        for (SimSystem system : systems) {
            if (system.cadence().isDue(day)) {
                system.update(day, camps);
            }
        }
        if (SimClock.isYearEnd(day)) {
            for (Camp camp : camps) {
                camp.closeYear(SimClock.year(day) + 1, day);
            }
        }
        clock.advance();
    }

    public void runDays(int days) {
        for (int i = 0; i < days; i++) {
            step();
        }
    }

    public void runYears(int years) {
        runDays(years * SimClock.DAYS_PER_YEAR);
    }

    /** A 64-bit digest of the whole simulation state; equal histories give equal fingerprints. */
    public long fingerprint() {
        long h = 0xcbf29ce484222325L;
        h = mixIn(h, clock.day());
        for (Camp camp : camps) {
            h = mixIn(h, camp.settlementId());
            h = mixIn(h, Double.doubleToLongBits(camp.foodSatisfaction()));
            for (Good good : Good.values()) {
                h = mixIn(h, Double.doubleToLongBits(camp.stockpile().get(good)));
            }
            h = mixIn(h, camp.ledger().totalBirths());
            h = mixIn(h, camp.ledger().totalDeaths());
            for (Human human : camp.population().humans()) {
                h = mixIn(h, human.id());
                h = mixIn(h, human.birthDay());
                h = mixIn(h, human.household().id());
                h = mixIn(h, human.spouse() == null ? -1 : human.spouse().id());
                h = mixIn(h, Double.doubleToLongBits(human.health()));
                h = mixIn(h, Double.doubleToLongBits(human.happiness()));
                h = mixIn(h, Double.doubleToLongBits(human.approval()));
            }
        }
        return h;
    }

    private static long mixIn(long hash, long value) {
        return (hash ^ value) * 0x100000001b3L;
    }
}
