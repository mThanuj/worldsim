# M2.2: Client and Server Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the game multiplayer: several people lead their own nations in one real-time world, hosted from the game window or from a headless server program, with solo play going through the very same client and server code.

**Architecture:** `core` gains `Command` and `CommandQueue`; the simulation applies queued commands, ordered by nation and sequence, at the start of every tick. A new `net` module holds the messages, a hand-written binary codec, two transports (in-memory and TCP) and `GameClient`. A new `server` module holds `GameServer` (the authoritative simulation, player slots, clock modes), the dedicated `ServerMain` and its options. The viewer in `game` stops owning a `SimulationRunner` and reads a `GameClient` instead, created by a `Session` (solo, host or join) that a new start screen or the command line chooses.

**Tech Stack:** Java 21, Gradle 8.9 (wrapper), libGDX 1.13.1 (viewer only), JUnit 5.10.3, AssertJ 3.26.3. `net` and `server` use only the JDK and `core`.

**Spec:** `/Users/mullaguri.thanuj/projects/worldsim/docs/superpowers/specs/2026-12-30-worldsim-multiplayer.md` (it amends sections 1, 2, 3.1, 3.3, 15 and 16 of `/Users/mullaguri.thanuj/projects/worldsim/docs/superpowers/specs/2026-12-30-worldsim-design.md`). Packaging into downloadable apps is M2.3 and has its own plan.

## Global Constraints

- Java 21; Gradle via the wrapper (8.9); modules `core`, `tools`, `net`, `server`, `game`, `desktop`; base package `worldsim` (`worldsim.sim` in `core`, `worldsim.net`, `worldsim.server`, `worldsim.game`, `worldsim.desktop`).
- `core` never depends on `net`, `server` or libGDX. `net` and `server` never depend on libGDX. `net` depends only on `core` and the JDK; the codec is hand-written on `DataInputStream` and `DataOutputStream`, with no libraries, and every message has a round-trip test.
- Only the server runs the simulation. Clients send commands and receive snapshots; the world itself is never sent: a client regenerates it from the `WorldGenConfig` and compares `World.fingerprint()` with the server's.
- Protocol: `PROTOCOL_VERSION` is `1`; default port `47200`; a declared frame length above 1 MB drops the connection; player names are 1 to 24 characters; chat text is at most 200 characters; at most 8 players (the 8 founding nations) plus spectators, 32 connections in total (default); snapshots at most about 10 a second (default); `Ping` every 5 seconds and a connection that is silent for 20 seconds is closed (defaults).
- Authority: the nation a command applies to comes from the connection, never from the message; a spectator's commands are rejected; malformed input closes that one connection and can never throw out of its reader thread into the server.
- Clock: solo keeps pause and the speeds 1x, 2x, 5x and max; a multiplayer world runs at one fixed speed (1, 2 or 5 days per second) chosen when the server starts, with no pause, and refuses clock commands.
- Determinism: the same seed and the same ordered command log give the same world. Commands queued during a tick are applied at the start of the next tick, ordered by nation id and then sequence number, before any system runs.
- Solo play goes through the same path as multiplayer, over the in-memory transport (messages still go through the codec).
- No compiler warnings (`-Xlint:all` is on for every module).
- **Git rules for this repo:** work directly on `main`; no branches, no worktrees. The repo-local identity is `mthanuj` / `mullagurithanuj0@gmail.com` with signing off; never use the global identity and never add work settings, names or tools to code, docs or commits. No AI attribution anywhere. Commit locally after each task once its verification output has been seen. **Push** after each task whose verification is complete, except tasks with a user checkpoint (8, 9, 10, 11): commit locally, ask the user to run the checkpoint (one step at a time, then a Done or Not done question), and push when they answer Done.
- Every command handed to the user uses absolute paths. Run Gradle only through `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim` written with that literal wrapper path (the allowlisted path); never call a wrapper from another path or through a variable.
- The executor cannot see the window (no screen capture) and its own sandbox blocks Java sockets, so a window is only ever confirmed by the user at a checkpoint, and socket tests (classes named `*TcpTest`) are only ever run by Gradle. What Gradle verified and what awaits the user's run are reported separately.
- Out of scope for M2.2 (do not build): real gameplay commands (they arrive with M4; this plan builds the path and tests it with a test command), saving worlds, accounts, encryption, NAT traversal or a relay, a server browser, a chat window, packaging and releases (M2.3), any change to the simulation rules or to world generation.

## How M2.2 interprets the spec

Deliberate choices, each reflected in the code and tests below.

1. **Message class names.** The spec's `Snapshot`, `Command` and `ClockCommand` messages are `Message.SnapshotMessage`, `Message.CommandMessage` and `Message.ClockMessage`, so they cannot be confused with `core`'s `Snapshot` and `Command`. A `CommandMessage` carries a sequence number, a type id and a byte payload; the server turns it into a `Command` with a `GameServer.CommandDecoder`. M2.2 ships only `CommandDecoder.NONE`, which refuses every type: gameplay commands arrive with M4, and the tests use a test decoder.
2. **`GameClient` is built from a `Transport`.** The spec sketches `GameClient.solo(config)` and `GameClient.connect(host, port, name, password)`. The client only needs an open `Transport` (`GameClient.connect(transport, name, password, nationChoice)`), so tests and the viewer share one path; the viewer's `Session` (in `game`) builds the transport: solo starts a `GameServer` in the process and connects over `InMemoryTransport`; host does the same and also opens a `TcpAcceptor`; join opens a `TcpTransport`. `myNation()` is `nation()`.
3. **The host's own client shares the server's world.** An in-process client may pass the server's already built `World` to `GameClient.connect`; it is used only if its fingerprint equals the one the server announces, so a hosting window does not generate the world twice.
4. **No chat window.** `Chat` is part of the protocol and `GameClient` has `sendChat` and `drainChat`, and the server relays it with the sender added, all tested; the spec's list of what the window shows has no chat panel and "chat history" is out of scope, so the window does not show chat yet.
5. **Names.** A solo player is named `You`; the default name when none is given is `Player`. A name that reconnects gets its nation back; a connected name cannot be taken by a second connection.
6. **Spectators** use the nation id `-1` (`Protocol.SPECTATOR`); `--nation spectate` and the start screen's "Just watch" button choose it, and `--nation auto` (the default) takes the first free nation.
7. **Solo clock messages** are accepted and forwarded to the runner; in a multiplayer world the server answers `CommandResult(accepted=false, "the clock is fixed in a multiplayer world")`. The window hides the pause and speed buttons in multiplayer and ignores the Space key there; the spec's "replaced by the fixed speed" is the top bar's status text, which already reads "Running 5x" (for example) while the clock runs.
8. **Hot reload keeps working.** `--resume` becomes the `startDay` of the solo `GameServer`, which fast-forwards before it accepts the client, exactly as the runner did before. The view state is saved only in solo play. `scripts/dev.sh` passes `--solo` (unless the user passes `--solo`, `--host` or `--join`) so a reload never opens the start screen.
9. **`server` is both a library and an application.** `server/build.gradle` applies `java-library` and `application` (main class `worldsim.server.ServerMain`) so that `game` can depend on it and `:server:run` and `:server:installDist` work.
10. **Socket tests are Gradle-only.** Tests that need real sockets live in classes named `*TcpTest`; the executor's own sandbox cannot open Java sockets, so they are verified only by the Gradle runs below.
11. **No `SnapshotPublisher`, no relay of the world, no encryption.** Joining is direct host and port; traffic is not encrypted (the readme says so).

## File Structure

All paths are relative to `/Users/mullaguri.thanuj/projects/worldsim`.

| File | Responsibility |
|---|---|
| `settings.gradle`, `net/build.gradle`, `server/build.gradle`, `game/build.gradle`, `desktop/build.gradle` | The two new modules and the new module dependencies |
| `core/.../sim/Command.java`, `AppliedCommand.java`, `CommandQueue.java`, `Simulation.java` (changed), `SimulationRunner.java` (changed) | Commands as the only way to change the simulation from outside, applied at the start of a tick and logged |
| `net/.../Protocol.java`, `Mode.java`, `ClockAction.java`, `ProtocolException.java`, `Message.java`, `Codec.java` | Constants, the message types and their binary encoding |
| `net/.../Transport.java`, `InMemoryTransport.java`, `TcpTransport.java`, `TcpAcceptor.java` | Whole messages over a pair of in-process queues or a TCP socket |
| `net/.../GameClient.java`, `RejectedException.java` | The client side of the protocol: handshake, latest snapshot, players, commands |
| `server/.../Outbox.java`, `PlayerRegistry.java` | A bounded per-connection queue that coalesces snapshots; nation slots, names and reconnecting |
| `server/.../GameServer.java` | The authoritative server: world, runner, handshake, slots, clock modes, commands, snapshots, heartbeat |
| `server/.../ServerOptions.java`, `DedicatedServer.java`, `ServerMain.java` | The dedicated server's command line, its TCP listener and its `main` |
| `game/.../Session.java`, `SessionException.java`, `LocalAddresses.java`, `SessionText.java` | Solo, host and join sessions; readable failures; the addresses a host can share; the words about who is playing |
| `game/.../LaunchOptions.java`, `StartRequest.java`, `StartScreen.java`, `UiSkin.java` | Command-line options (play mode, port, speed, password, name, nation) and the start screen |
| `game/.../WorldSimApp.java`, `Hud.java` | The window reads a `GameClient`; the top bar says who you lead; a side panel lists the players; clock controls hide in multiplayer |
| `desktop/.../Main.java`, `scripts/dev.sh` | Readable startup failures; the dev loop starts a solo session |
| `README.md` | How to open the game, play with friends and run a dedicated server |

(`...` stands for `src/main/java/worldsim/<package>` or `src/test/java/worldsim/<package>`; tests are listed per task.)

## Checkpoints for the user

The executor stops at each of these, hands over absolute-path commands one step at a time and says exactly what to look for. Nothing here can be checked by Gradle.

| # | After | Command | What you should see |
|---|---|---|---|
| 1 | Task 8 | `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run --args="--seed 1"`, then `/Users/mullaguri.thanuj/projects/worldsim/scripts/dev.sh` | The viewer works exactly as before multiplayer: the world with eight camps, the top bar (paused at start, date, 1x 2x 5x Max, population), Space or Play advances the date, a province panel opens on a click, keys 1 to 4 change the map. With `dev.sh`, saving any `.java` file under `game/src` reopens the window at the same day, speed, mode, camera and selection. |
| 2 | Task 9 | `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:installDist`, then `/Users/mullaguri.thanuj/projects/worldsim/desktop/build/install/desktop/bin/desktop --host --seed 1 --speed 5 --name Ada` and, in a second terminal, `/Users/mullaguri.thanuj/projects/worldsim/desktop/build/install/desktop/bin/desktop --join 127.0.0.1 --name Bo`; then the dedicated server `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:run --args="--seed 1 --speed 5"` with a third window joined | Two windows in one world: the same date within about a second, no Pause or speed buttons, "You lead ..." in each top bar with different nations, a side panel listing "Ada" and "Bo" (and, in Ada's window, a line with the address to share). Closing Ada's window makes Bo's side panel say "Disconnected: ...". With the dedicated server, a joined window shows the world running and the server terminal logs the join. |
| 3 | Task 10 | `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run` | A start screen with three parts: Play alone, Host a world for friends, Join a friend's world. Play alone opens the viewer; Host opens it with the address line; Join with a wrong address shows a readable problem in the screen and does not close it. |
| 4 | Task 11 | the dedicated server, then `/Users/mullaguri.thanuj/projects/worldsim/desktop/build/install/desktop/bin/desktop --join 127.0.0.1 --name Cy --nation spectate`, then closing and reopening a player | A spectator's top bar says "Watching" and the world runs; a player who closes the window and joins again with the same name gets the same nation back. |

---

### Task 1: Commands in the simulation

**Files:**
- Modify: `core/src/main/java/worldsim/sim/Simulation.java` (a command queue, `submit` and `commandLog`; `step()` applies queued commands first), `core/src/main/java/worldsim/sim/SimulationRunner.java` (`submit`)
- Create: `core/src/main/java/worldsim/sim/Command.java`, `core/src/main/java/worldsim/sim/AppliedCommand.java`, `core/src/main/java/worldsim/sim/CommandQueue.java`
- Test: `core/src/test/java/worldsim/sim/RecordingCommand.java`, `core/src/test/java/worldsim/sim/CommandQueueTest.java`, `core/src/test/java/worldsim/sim/SimulationCommandTest.java`

**Interfaces:**
- Consumes: `Simulation.step()`, `Simulation.create(World)`, `SimulationRunner` from M2 and M2.1.
- Produces: `interface Command { int nation(); long sequence(); void apply(Simulation simulation); }` (the nation and sequence are set by the server; `apply` runs on the simulation thread). `record AppliedCommand(long day, Command command)`. `final class CommandQueue` with `void submit(Command)` (any thread) and `List<Command> drain()` (returns everything queued, sorted by nation and then sequence, stable for equal keys, and empties the queue). `Simulation.submit(Command)` (any thread), `Simulation.commandLog()` (an unmodifiable list of `AppliedCommand`, read only on the stepping thread or after it stopped), `SimulationRunner.submit(Command)`. A command submitted during day `d` is applied at the start of the step that ends day `d`, before any system runs.

- [ ] **Step 1: Write the failing tests**

`RecordingCommand` is a test command that appends its nation and sequence to a list when applied; the other two classes test the queue's ordering and thread safety and the simulation's use of it, including that the same commands give the same world fingerprint.

**core/src/test/java/worldsim/sim/RecordingCommand.java**

```java
package worldsim.sim;

import java.util.function.Consumer;

/** A command for tests: it records nothing itself but runs the given action when applied. */
record RecordingCommand(int nation, long sequence, Consumer<Simulation> action) implements Command {

    RecordingCommand(int nation, long sequence) {
        this(nation, sequence, simulation -> {});
    }

    @Override
    public void apply(Simulation simulation) {
        action.accept(simulation);
    }
}
```

**core/src/test/java/worldsim/sim/CommandQueueTest.java**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CommandQueueTest {

    @Test
    void anEmptyQueueDrainsNothing() {
        assertThat(new CommandQueue().drain()).isEmpty();
    }

    @Test
    void commandsComeOutByNationThenSequenceNotInSubmissionOrder() {
        CommandQueue queue = new CommandQueue();
        Command a = new RecordingCommand(2, 1);
        Command b = new RecordingCommand(0, 5);
        Command c = new RecordingCommand(2, 0);
        Command d = new RecordingCommand(0, 2);
        queue.submit(a);
        queue.submit(b);
        queue.submit(c);
        queue.submit(d);
        assertThat(queue.drain()).containsExactly(d, b, c, a);
    }

    @Test
    void commandsWithTheSameKeyKeepTheirSubmissionOrder() {
        CommandQueue queue = new CommandQueue();
        Command first = new RecordingCommand(1, 7);
        Command second = new RecordingCommand(1, 7);
        queue.submit(first);
        queue.submit(second);
        List<Command> drained = queue.drain();
        assertThat(drained.get(0)).isSameAs(first);
        assertThat(drained.get(1)).isSameAs(second);
    }

    @Test
    void drainingEmptiesTheQueue() {
        CommandQueue queue = new CommandQueue();
        queue.submit(new RecordingCommand(0, 0));
        assertThat(queue.drain()).hasSize(1);
        assertThat(queue.drain()).isEmpty();
    }

    @Test
    void commandsSubmittedFromManyThreadsAreAllDrainedExactlyOnce() throws InterruptedException {
        CommandQueue queue = new CommandQueue();
        List<Thread> threads = new ArrayList<>();
        for (int nation = 0; nation < 4; nation++) {
            int n = nation;
            Thread thread = new Thread(() -> {
                for (long seq = 0; seq < 250; seq++) {
                    queue.submit(new RecordingCommand(n, seq));
                }
            });
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join();
        }
        List<Command> drained = queue.drain();
        assertThat(drained).hasSize(1000);
        for (int i = 1; i < drained.size(); i++) {
            Command before = drained.get(i - 1);
            Command after = drained.get(i);
            assertThat(before.nation() < after.nation() || (before.nation() == after.nation() && before.sequence() < after.sequence()))
                    .as("position %d", i)
                    .isTrue();
        }
    }
}
```

**core/src/test/java/worldsim/sim/SimulationCommandTest.java**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import worldsim.economy.Good;
import worldsim.world.World;

class SimulationCommandTest {

    private static final World WORLD = TestWorlds.small();

    private static double grainOf(Simulation simulation, int nation) {
        return simulation.camps().stream()
                .filter(camp -> camp.settlementId() == nation)
                .findFirst()
                .orElseThrow()
                .stockpile()
                .get(Good.GRAIN);
    }

    private static RecordingCommand addGrain(int nation, long sequence, double amount) {
        return new RecordingCommand(nation, sequence, simulation -> simulation.camps().stream()
                .filter(camp -> camp.settlementId() == nation)
                .findFirst()
                .orElseThrow()
                .stockpile()
                .add(Good.GRAIN, amount));
    }

    @Test
    void aSubmittedCommandIsAppliedAtTheStartOfTheNextStepAndNotBefore() {
        Simulation simulation = Simulation.create(WORLD);
        AtomicLong appliedOnDay = new AtomicLong(-1);
        simulation.submit(new RecordingCommand(0, 0, s -> appliedOnDay.set(s.clock().day())));
        assertThat(appliedOnDay.get()).as("submitting does not apply").isEqualTo(-1);
        simulation.runDays(3);
        assertThat(appliedOnDay.get()).isEqualTo(0);
        simulation.submit(new RecordingCommand(0, 1, s -> appliedOnDay.set(s.clock().day())));
        simulation.step();
        assertThat(appliedOnDay.get()).isEqualTo(3);
    }

    @Test
    void theLogRecordsEveryCommandWithTheDayItWasApplied() {
        Simulation simulation = Simulation.create(WORLD);
        Command first = new RecordingCommand(0, 0);
        Command second = new RecordingCommand(1, 0);
        simulation.submit(first);
        simulation.step();
        simulation.step();
        simulation.submit(second);
        simulation.step();
        assertThat(simulation.commandLog())
                .containsExactly(new AppliedCommand(0, first), new AppliedCommand(2, second));
    }

    @Test
    void commandsInOneTickRunInNationThenSequenceOrder() {
        Simulation simulation = Simulation.create(WORLD);
        List<String> order = new ArrayList<>();
        simulation.submit(new RecordingCommand(1, 0, s -> order.add("n1s0")));
        simulation.submit(new RecordingCommand(0, 1, s -> order.add("n0s1")));
        simulation.submit(new RecordingCommand(0, 0, s -> order.add("n0s0")));
        simulation.step();
        assertThat(order).containsExactly("n0s0", "n0s1", "n1s0");
    }

    @Test
    void aCommandChangesTheStateTheSystemsThenSeeInTheSameTick() {
        Simulation plain = Simulation.create(WORLD);
        Simulation commanded = Simulation.create(WORLD);
        commanded.submit(addGrain(0, 0, 1000));
        plain.step();
        commanded.step();
        assertThat(grainOf(commanded, 0)).isGreaterThan(grainOf(plain, 0) + 900);
    }

    @Test
    void theSameCommandsAtTheSameDaysGiveTheSameFingerprintWhateverTheSubmissionOrder() {
        Simulation a = Simulation.create(WORLD);
        Simulation b = Simulation.create(WORLD);
        a.runDays(10);
        b.runDays(10);
        a.submit(addGrain(0, 0, 50));
        a.submit(addGrain(1, 0, 70));
        b.submit(addGrain(1, 0, 70));
        b.submit(addGrain(0, 0, 50));
        a.runDays(20);
        b.runDays(20);
        assertThat(a.fingerprint()).isEqualTo(b.fingerprint());
        Simulation without = Simulation.create(WORLD);
        without.runDays(30);
        assertThat(a.fingerprint()).isNotEqualTo(without.fingerprint());
    }

    @Test
    void aRunningRunnerAppliesCommandsSubmittedFromAnotherThread() throws InterruptedException {
        Simulation simulation = Simulation.create(WORLD);
        SimulationRunner runner = new SimulationRunner(simulation);
        AtomicLong appliedOnDay = new AtomicLong(-1);
        runner.setSpeed(Speed.MAX);
        runner.setPaused(false);
        runner.start();
        try {
            runner.submit(new RecordingCommand(0, 0, s -> appliedOnDay.set(s.clock().day())));
            waitUntil(() -> appliedOnDay.get() >= 0);
        } finally {
            runner.stop();
        }
        assertThat(simulation.commandLog()).hasSize(1);
        assertThat(simulation.commandLog().get(0).day()).isEqualTo(appliedOnDay.get());
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(5);
        }
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.CommandQueueTest' --tests 'worldsim.sim.SimulationCommandTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Command`, `CommandQueue` and `AppliedCommand`.

- [ ] **Step 3: Implement**

**core/src/main/java/worldsim/sim/Command.java**

```java
package worldsim.sim;

/**
 * A change to the simulation asked for by a nation's ruler. Commands are the only way anything
 * outside the simulation changes it: they are queued from any thread and applied at the start of
 * the next tick, in a fixed order, so the same seed and the same command log give the same world.
 */
public interface Command {

    /** The nation (founding settlement id) the command acts for. The server sets it from the connection. */
    int nation();

    /** Orders the commands of one nation: lower first. */
    long sequence();

    /** Changes the simulation. Runs on the simulation thread, at the start of a tick. */
    void apply(Simulation simulation);
}
```

**core/src/main/java/worldsim/sim/AppliedCommand.java**

```java
package worldsim.sim;

/**
 * One entry of the command log.
 *
 * @param day     the tick (day number) at whose start the command was applied
 * @param command the command
 */
public record AppliedCommand(long day, Command command) {}
```

**core/src/main/java/worldsim/sim/CommandQueue.java**

```java
package worldsim.sim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A thread-safe queue of commands waiting for the next tick. */
public final class CommandQueue {

    private static final Comparator<Command> ORDER =
            Comparator.comparingInt(Command::nation).thenComparingLong(Command::sequence);

    private final Object lock = new Object();
    private List<Command> pending = new ArrayList<>();

    /** Adds a command; callable from any thread. */
    public void submit(Command command) {
        synchronized (lock) {
            pending.add(command);
        }
    }

    /**
     * Removes and returns everything queued so far, ordered by nation and then sequence number
     * (commands with equal keys keep their submission order).
     */
    public List<Command> drain() {
        List<Command> taken;
        synchronized (lock) {
            taken = pending;
            pending = new ArrayList<>();
        }
        taken.sort(ORDER);
        return taken;
    }
}
```

Replace `Simulation.java` (the changes are the two new fields, `submit`, `commandLog` and the loop at the start of `step()`):

**core/src/main/java/worldsim/sim/Simulation.java**

```java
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
```

Replace `SimulationRunner.java` (the only change is `submit`):

**core/src/main/java/worldsim/sim/SimulationRunner.java**

```java
package worldsim.sim;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Runs a {@link Simulation} on its own thread at a chosen speed and publishes an immutable
 * {@link Snapshot} after every batch of steps. The simulation is touched only by the runner's
 * thread once {@link #start()} has been called (before that, only by {@link #advanceDays}).
 * Readers call {@link #snapshot()} from any thread.
 */
public final class SimulationRunner {

    /** At MAX speed the runner steps for about this long, then publishes and checks for commands. */
    static final long MAX_SLICE_NANOS = 8_000_000L;
    private static final long IDLE_SLEEP_MILLIS = 5;
    private static final long JOIN_MILLIS = 2_000;

    private final Simulation simulation;
    private final AtomicReference<Snapshot> latest;
    private final Pacer pacer = new Pacer();
    private volatile Speed speed = Speed.X1;
    private volatile boolean paused = true;
    private volatile boolean stopRequested;
    private Thread thread;

    /** Wraps the simulation, which starts paused at 1x. The initial snapshot is available at once. */
    public SimulationRunner(Simulation simulation) {
        this.simulation = simulation;
        this.latest = new AtomicReference<>(Snapshot.of(simulation));
    }

    public Snapshot snapshot() {
        return latest.get();
    }

    /** Queues a command for the simulation's next tick. Callable from any thread. */
    public void submit(Command command) {
        simulation.submit(command);
    }

    public Speed speed() {
        return speed;
    }

    public void setSpeed(Speed speed) {
        this.speed = speed;
    }

    public boolean isPaused() {
        return paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    /**
     * Steps the simulation on the calling thread and publishes once. Use it before {@link #start()},
     * for example to bring a new simulation to a saved day.
     */
    public void advanceDays(long days) {
        if (thread != null) {
            throw new IllegalStateException("the runner thread is already running");
        }
        for (long i = 0; i < days; i++) {
            simulation.step();
        }
        latest.set(Snapshot.of(simulation));
    }

    /** Starts the runner thread. */
    public synchronized void start() {
        if (thread != null) {
            throw new IllegalStateException("already started");
        }
        thread = new Thread(this::loop, "sim-runner");
        thread.setDaemon(true);
        thread.start();
    }

    /** Stops the runner thread and waits for it. Safe to call more than once. */
    public synchronized void stop() {
        stopRequested = true;
        if (thread != null) {
            try {
                thread.join(JOIN_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void loop() {
        while (!stopRequested) {
            if (paused) {
                pacer.reset();
                sleep();
                continue;
            }
            Speed current = speed;
            if (current.isMax()) {
                long end = System.nanoTime() + MAX_SLICE_NANOS;
                do {
                    simulation.step();
                } while (System.nanoTime() < end && !stopRequested && !paused);
                latest.set(Snapshot.of(simulation));
                continue;
            }
            int due = pacer.daysDue(current, System.nanoTime());
            if (due > 0) {
                for (int i = 0; i < due; i++) {
                    simulation.step();
                }
                latest.set(Snapshot.of(simulation));
            }
            sleep();
        }
    }

    private static void sleep() {
        try {
            Thread.sleep(IDLE_SLEEP_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.CommandQueueTest' --tests 'worldsim.sim.SimulationCommandTest'`

Expected: `BUILD SUCCESSFUL`; the `CommandQueueTest` and `SimulationCommandTest` tests `PASSED`.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 332 tests `PASSED` in total (321 before this task), none failed or skipped, no compiler warnings.

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Apply queued commands at the start of each tick"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

This push also publishes the local commit before it (`Write the dev loop's output to build/dev/dev.log`) and this plan's own commit.

---

### Task 2: The net module: messages and the binary codec

**Files:**
- Modify: `settings.gradle`
- Create: `net/build.gradle`
- Create: `net/src/main/java/worldsim/net/Protocol.java`, `Mode.java`, `ClockAction.java`, `ProtocolException.java`, `Message.java`, `Codec.java`
- Test: `net/src/test/java/worldsim/net/CodecTest.java`

**Interfaces:**
- Consumes: `Snapshot`, `CampSnapshot` and `Speed` from core; `WorldGenConfig` from M1.
- Produces: `Protocol` constants (`VERSION = 1`, `DEFAULT_PORT = 47200`, `MAX_FRAME_BYTES = 1 << 20`, `MAX_NAME_CHARS = 24`, `MAX_PASSWORD_CHARS = 64`, `MAX_TEXT_CHARS = 200`, `MAX_PAYLOAD_BYTES = 65536`, `MAX_LIST_ENTRIES = 256`, `SPECTATOR = -1`). `enum Mode { SOLO, MULTIPLAYER }`, `enum ClockAction { PAUSE, RESUME, SET_SPEED }`. `ProtocolException extends IOException`. `sealed interface Message` with the records `Hello(int protocolVersion, String playerName, String password)`, `Welcome(WorldGenConfig config, long worldFingerprint, Mode mode, Speed fixedSpeed, long day, List<NationInfo> nations)`, `Rejected(String reason)`, `ChooseNation(int nation)`, `Joined(int nation)`, `SnapshotMessage(Snapshot snapshot, boolean paused, Speed speed)`, `Players(List<PlayerInfo> players)`, `CommandMessage(long sequence, int type, byte[] payload)`, `CommandResult(long sequence, boolean accepted, String reason)`, `ClockMessage(long sequence, ClockAction action, Speed speed)`, `Chat(String sender, String text)`, `Ping(long token)`, `Pong(long token)`, and the helper records `NationInfo(int nation, String name, String holder)` and `PlayerInfo(String name, int nation, boolean connected)`. `Codec.encode(Message): byte[]` and `Codec.decode(byte[]): Message` (throws `ProtocolException` for truncated, oversized, unknown or inconsistent input; it never throws anything else).

- [ ] **Step 1: Add the module**

`net` uses the `java-library` plugin and exposes `core` to the modules that depend on it.

**settings.gradle**

```groovy
rootProject.name = 'worldsim'

include 'core', 'tools', 'net', 'game', 'desktop'
```

**net/build.gradle**

```groovy
plugins {
    id 'java-library'
}

description = 'Messages, the binary codec and the transports (in-memory and TCP) between game clients and the server.'

dependencies {
    api project(':core')
}
```

- [ ] **Step 2: Write the failing test**

`CodecTest` round-trips a sample of every message type (a test fails if a message type has no sample), rejects empty, unknown, truncated and over-long input and trailing bytes, checks the limits on names, text and lists and the validity of enum values and world configs, and fuzzes the decoder with random and damaged bytes to prove that only `ProtocolException` ever comes out.

**net/src/test/java/worldsim/net/CodecTest.java**

```java
package worldsim.net;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

class CodecTest {

    private static final Snapshot SNAPSHOT = new Snapshot(
            412,
            List.of(
                    new CampSnapshot(0, "Varnis", 17, 61, 18, 0.71, 0.66, 1234.5, 0.98, 14, 9),
                    new CampSnapshot(1, "Eastmoor", 40, 48, 15, 0.64, 0.58, 20.25, 0.81, 6, 12)));

    static Stream<Message> samples() {
        return Stream.of(
                new Message.Hello(Protocol.VERSION, "Ada", "secret"),
                new Message.Hello(Protocol.VERSION, "Ada", ""),
                new Message.Welcome(
                        WorldGenConfig.defaults(42),
                        -7_654_321L,
                        Mode.MULTIPLAYER,
                        Speed.X2,
                        99,
                        List.of(new NationInfo(0, "Varnis", ""), new NationInfo(1, "Eastmoor", "Ada"))),
                new Message.Rejected("the server is full"),
                new Message.ChooseNation(3),
                new Message.ChooseNation(Protocol.SPECTATOR),
                new Message.Joined(5),
                new Message.SnapshotMessage(SNAPSHOT, false, Speed.MAX),
                new Message.SnapshotMessage(new Snapshot(0, List.of()), true, Speed.X1),
                new Message.Players(List.of(new PlayerInfo("Ada", 1, true), new PlayerInfo("Bo", Protocol.SPECTATOR, false))),
                new Message.CommandMessage(9, 3, new byte[] {1, 2, 3, -128, 127}),
                new Message.CommandMessage(10, 0, new byte[0]),
                new Message.CommandResult(9, true, ""),
                new Message.CommandResult(10, false, "unknown command type 77"),
                new Message.ClockMessage(4, ClockAction.SET_SPEED, Speed.X5),
                new Message.ClockMessage(5, ClockAction.PAUSE, Speed.X1),
                new Message.Chat("Ada", "hello \u00e9\u4e16\u754c"),
                new Message.Ping(123_456_789_012L),
                new Message.Pong(-1L));
    }

    @ParameterizedTest
    @MethodSource("samples")
    void everyMessageSurvivesARoundTrip(Message message) throws ProtocolException {
        assertThat(Codec.decode(Codec.encode(message))).isEqualTo(message);
    }

    @Test
    void theSamplesCoverEveryMessageType() {
        List<Class<?>> covered = samples().map(Object::getClass).distinct().toList();
        assertThat(Message.class.getPermittedSubclasses()).containsExactlyInAnyOrderElementsOf(covered);
    }

    @Test
    void emptyAndUnknownInputIsRejectedWithAReadableReason() {
        assertThatThrownBy(() -> Codec.decode(new byte[0])).isInstanceOf(ProtocolException.class).hasMessage("truncated message");
        assertThatThrownBy(() -> Codec.decode(new byte[] {99})).isInstanceOf(ProtocolException.class).hasMessage("unknown message type 99");
        assertThatThrownBy(() -> Codec.decode(new byte[] {0})).isInstanceOf(ProtocolException.class).hasMessage("unknown message type 0");
    }

    @Test
    void everyTruncatedPrefixOfAMessageIsRejected() {
        samples().forEach(message -> {
            byte[] bytes = Codec.encode(message);
            for (int length = 0; length < bytes.length; length++) {
                byte[] prefix = Arrays.copyOf(bytes, length);
                assertThatThrownBy(() -> Codec.decode(prefix)).as("%s cut to %d bytes", message, length).isInstanceOf(ProtocolException.class);
            }
        });
    }

    @Test
    void extraBytesAfterAMessageAreRejected() {
        byte[] bytes = Codec.encode(new Message.Ping(1));
        byte[] longer = Arrays.copyOf(bytes, bytes.length + 1);
        assertThatThrownBy(() -> Codec.decode(longer)).isInstanceOf(ProtocolException.class).hasMessage("unexpected extra bytes after the message");
    }

    @Test
    void overLongFieldsAreRefusedWhenEncoding() {
        assertThatThrownBy(() -> Codec.encode(new Message.Hello(1, "x".repeat(Protocol.MAX_NAME_CHARS + 1), "")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Codec.encode(new Message.Chat("Ada", "x".repeat(Protocol.MAX_TEXT_CHARS + 1))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Codec.encode(new Message.CommandMessage(1, 1, new byte[Protocol.MAX_PAYLOAD_BYTES + 1])))
                .isInstanceOf(IllegalArgumentException.class);
        List<PlayerInfo> many = java.util.stream.IntStream.range(0, Protocol.MAX_LIST_ENTRIES + 1)
                .mapToObj(i -> new PlayerInfo("p" + i, 0, true))
                .toList();
        assertThatThrownBy(() -> Codec.encode(new Message.Players(many))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void overLongFieldsAreRejectedWhenDecoding() throws IOException {
        byte[] longName = bytes(out -> {
            out.writeByte(1);
            out.writeInt(Protocol.VERSION);
            out.writeUTF("x".repeat(Protocol.MAX_NAME_CHARS + 1));
            out.writeUTF("");
        });
        assertThatThrownBy(() -> Codec.decode(longName)).isInstanceOf(ProtocolException.class).hasMessageContaining("over the limit");

        byte[] hugeList = bytes(out -> {
            out.writeByte(7);
            out.writeInt(Integer.MAX_VALUE);
        });
        assertThatThrownBy(() -> Codec.decode(hugeList)).isInstanceOf(ProtocolException.class).hasMessageContaining("out of range");

        byte[] negativeList = bytes(out -> {
            out.writeByte(7);
            out.writeInt(-1);
        });
        assertThatThrownBy(() -> Codec.decode(negativeList)).isInstanceOf(ProtocolException.class);

        byte[] hugePayload = bytes(out -> {
            out.writeByte(8);
            out.writeLong(1);
            out.writeInt(1);
            out.writeInt(Integer.MAX_VALUE);
        });
        assertThatThrownBy(() -> Codec.decode(hugePayload)).isInstanceOf(ProtocolException.class).hasMessageContaining("out of range");
    }

    @Test
    void unknownEnumValuesAndInvalidWorldConfigsAreRejected() throws IOException {
        byte[] badSpeed = bytes(out -> {
            out.writeByte(10);
            out.writeLong(1);
            out.writeByte(0);
            out.writeByte(9);
        });
        assertThatThrownBy(() -> Codec.decode(badSpeed)).isInstanceOf(ProtocolException.class).hasMessage("unknown speed 9");

        byte[] badConfig = bytes(out -> {
            out.writeByte(2);
            out.writeLong(1);
            out.writeInt(200);
            out.writeInt(120);
            out.writeDouble(0.99);
            out.writeInt(120);
            out.writeInt(8);
            out.writeInt(30);
        });
        assertThatThrownBy(() -> Codec.decode(badConfig)).isInstanceOf(ProtocolException.class).hasMessageContaining("invalid world config");
    }

    @Test
    void randomAndDamagedInputNeverThrowAnythingButProtocolException() {
        Random random = new Random(20261230);
        for (int i = 0; i < 3000; i++) {
            byte[] noise = new byte[random.nextInt(80)];
            random.nextBytes(noise);
            decodeOrReject(noise);
        }
        List<byte[]> valid = samples().map(Codec::encode).toList();
        for (int i = 0; i < 6000; i++) {
            byte[] damaged = valid.get(random.nextInt(valid.size())).clone();
            if (damaged.length > 0) {
                damaged[random.nextInt(damaged.length)] = (byte) random.nextInt(256);
            }
            decodeOrReject(damaged);
        }
    }

    private static void decodeOrReject(byte[] input) {
        try {
            Codec.decode(input);
        } catch (ProtocolException expected) {
            // fine: a clean rejection
        }
    }

    @Test
    void aCommandMessageDoesNotShareItsPayloadArray() {
        byte[] payload = {1, 2, 3};
        Message.CommandMessage message = new Message.CommandMessage(1, 1, payload);
        payload[0] = 99;
        assertThat(message.payload()).containsExactly(1, 2, 3);
        message.payload()[1] = 99;
        assertThat(message.payload()).containsExactly(1, 2, 3);
        assertThat(message).isEqualTo(new Message.CommandMessage(1, 1, new byte[] {1, 2, 3}));
        assertThat(message.hashCode()).isEqualTo(new Message.CommandMessage(1, 1, new byte[] {1, 2, 3}).hashCode());
    }

    @FunctionalInterface
    private interface Writer {
        void write(DataOutputStream out) throws IOException;
    }

    private static byte[] bytes(Writer writer) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            writer.write(out);
        }
        return bytes.toByteArray();
    }
}
```

- [ ] **Step 3: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :net:test`

Expected: FAIL at `:net:compileTestJava` with `package worldsim.net does not exist` or `cannot find symbol` for `Codec` and `Message`.

- [ ] **Step 4: Implement**

**net/src/main/java/worldsim/net/Protocol.java**

```java
package worldsim.net;

/** Constants of the wire protocol. */
public final class Protocol {

    /** Bumped whenever any message changes. A client and a server with different versions refuse each other. */
    public static final int VERSION = 1;

    public static final int DEFAULT_PORT = 47200;

    /** The largest frame a transport accepts, in bytes. */
    public static final int MAX_FRAME_BYTES = 1 << 20;

    public static final int MAX_NAME_CHARS = 24;
    public static final int MAX_PASSWORD_CHARS = 64;
    /** The longest chat line or rejection reason, in characters. */
    public static final int MAX_TEXT_CHARS = 200;
    public static final int MAX_PAYLOAD_BYTES = 65_536;
    /** The most entries any list in a message may hold. */
    public static final int MAX_LIST_ENTRIES = 256;

    /** The nation number that means "no nation": watching only. */
    public static final int SPECTATOR = -1;

    private Protocol() {}
}
```

**net/src/main/java/worldsim/net/Mode.java**

```java
package worldsim.net;

/** How a server runs its clock. */
public enum Mode {
    /** One local player: pause and the speeds work, as in the single-player game. */
    SOLO,
    /** Several players: one fixed speed, no pause. */
    MULTIPLAYER
}
```

**net/src/main/java/worldsim/net/ClockAction.java**

```java
package worldsim.net;

/** What a {@link Message.ClockMessage} asks the server's clock to do. */
public enum ClockAction {
    PAUSE,
    RESUME,
    SET_SPEED
}
```

**net/src/main/java/worldsim/net/ProtocolException.java**

```java
package worldsim.net;

import java.io.IOException;

/** A message that cannot be understood: truncated, oversized, unknown or invalid. The connection is not usable after it. */
public final class ProtocolException extends IOException {

    private static final long serialVersionUID = 1L;

    public ProtocolException(String message) {
        super(message);
    }
}
```

**net/src/main/java/worldsim/net/Message.java**

```java
package worldsim.net;

import java.util.Arrays;
import java.util.List;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/** Everything a client and a server say to each other. See {@link Codec} for the bytes. */
public sealed interface Message {

    /**
     * One nation as listed in the welcome.
     *
     * @param nation the founding nation number
     * @param name   its display name
     * @param holder the name of the player who leads it, or an empty string if it is free
     */
    record NationInfo(int nation, String name, String holder) {}

    /**
     * One person connected to or known by the server.
     *
     * @param name      the player's name
     * @param nation    the nation they lead, or {@link Protocol#SPECTATOR}
     * @param connected whether they are connected now
     */
    record PlayerInfo(String name, int nation, boolean connected) {}

    /** The client's first message. */
    record Hello(int protocolVersion, String playerName, String password) implements Message {}

    /**
     * The server accepts the client so far.
     *
     * @param config           the world to generate (generation is deterministic)
     * @param worldFingerprint the fingerprint the generated world must have
     * @param mode             how the clock runs
     * @param fixedSpeed       the speed of a multiplayer world (solo: the current speed)
     * @param day              the current day
     * @param nations          the founding nations and who leads them
     */
    record Welcome(
            WorldGenConfig config,
            long worldFingerprint,
            Mode mode,
            Speed fixedSpeed,
            long day,
            List<NationInfo> nations)
            implements Message {

        public Welcome {
            nations = List.copyOf(nations);
        }
    }

    /** The server refuses; the reason is for a person to read. */
    record Rejected(String reason) implements Message {}

    /** The client picks a nation, or {@link Protocol#SPECTATOR}. */
    record ChooseNation(int nation) implements Message {}

    /** The server confirms the nation the client leads, or {@link Protocol#SPECTATOR}. */
    record Joined(int nation) implements Message {}

    /** The state of the world, with the clock state that goes with it. */
    record SnapshotMessage(Snapshot snapshot, boolean paused, Speed speed) implements Message {}

    /** Who is in the world; sent on every change. */
    record Players(List<PlayerInfo> players) implements Message {

        public Players {
            players = List.copyOf(players);
        }
    }

    /** A command from the client. The server decides what the type and payload mean. */
    record CommandMessage(long sequence, int type, byte[] payload) implements Message {

        public CommandMessage {
            payload = payload.clone();
        }

        @Override
        public byte[] payload() {
            return payload.clone();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof CommandMessage that
                    && sequence == that.sequence
                    && type == that.type
                    && Arrays.equals(payload, that.payload);
        }

        @Override
        public int hashCode() {
            return 31 * (31 * Long.hashCode(sequence) + type) + Arrays.hashCode(payload);
        }

        @Override
        public String toString() {
            return "CommandMessage[sequence=" + sequence + ", type=" + type + ", payload=" + payload.length + " bytes]";
        }
    }

    /** The server's answer to a command or a clock request. */
    record CommandResult(long sequence, boolean accepted, String reason) implements Message {}

    /** A request to the clock; the server accepts it only in solo mode. */
    record ClockMessage(long sequence, ClockAction action, Speed speed) implements Message {}

    /** A chat line. From a client the sender is ignored; the server fills it in. */
    record Chat(String sender, String text) implements Message {}

    record Ping(long token) implements Message {}

    record Pong(long token) implements Message {}
}
```

**net/src/main/java/worldsim/net/Codec.java**

```java
package worldsim.net;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/**
 * Turns {@link Message}s into bytes and back. A message is one type byte followed by its fields,
 * written with {@link DataOutputStream} (big-endian numbers, modified UTF-8 strings). Decoding never
 * throws anything but {@link ProtocolException}, whatever the input: lengths, counts and enum
 * values are checked before they are used.
 */
public final class Codec {

    private static final int HELLO = 1;
    private static final int WELCOME = 2;
    private static final int REJECTED = 3;
    private static final int CHOOSE_NATION = 4;
    private static final int JOINED = 5;
    private static final int SNAPSHOT = 6;
    private static final int PLAYERS = 7;
    private static final int COMMAND = 8;
    private static final int COMMAND_RESULT = 9;
    private static final int CLOCK = 10;
    private static final int CHAT = 11;
    private static final int PING = 12;
    private static final int PONG = 13;

    private Codec() {}

    /** The bytes of a message. Throws {@link IllegalArgumentException} if a field is over its limit. */
    public static byte[] encode(Message message) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            write(out, message);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** The message in the bytes. Throws {@link ProtocolException} if they are not exactly one valid message. */
    public static Message decode(byte[] bytes) throws ProtocolException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            Message message = read(in);
            if (in.available() > 0) {
                throw new ProtocolException("unexpected extra bytes after the message");
            }
            return message;
        } catch (EOFException e) {
            throw new ProtocolException("truncated message");
        } catch (IOException e) {
            if (e instanceof ProtocolException protocol) {
                throw protocol;
            }
            throw new ProtocolException("unreadable message: " + e.getMessage());
        } catch (RuntimeException e) {
            throw new ProtocolException("invalid message: " + e.getMessage());
        }
    }

    // ---- writing

    private static void write(DataOutputStream out, Message message) throws IOException {
        switch (message) {
            case Message.Hello m -> {
                out.writeByte(HELLO);
                out.writeInt(m.protocolVersion());
                writeText(out, m.playerName(), Protocol.MAX_NAME_CHARS);
                writeText(out, m.password(), Protocol.MAX_PASSWORD_CHARS);
            }
            case Message.Welcome m -> {
                out.writeByte(WELCOME);
                writeConfig(out, m.config());
                out.writeLong(m.worldFingerprint());
                out.writeByte(m.mode().ordinal());
                out.writeByte(m.fixedSpeed().ordinal());
                out.writeLong(m.day());
                writeCount(out, m.nations().size());
                for (NationInfo nation : m.nations()) {
                    out.writeInt(nation.nation());
                    writeText(out, nation.name(), Protocol.MAX_NAME_CHARS);
                    writeText(out, nation.holder(), Protocol.MAX_NAME_CHARS);
                }
            }
            case Message.Rejected m -> {
                out.writeByte(REJECTED);
                writeText(out, m.reason(), Protocol.MAX_TEXT_CHARS);
            }
            case Message.ChooseNation m -> {
                out.writeByte(CHOOSE_NATION);
                out.writeInt(m.nation());
            }
            case Message.Joined m -> {
                out.writeByte(JOINED);
                out.writeInt(m.nation());
            }
            case Message.SnapshotMessage m -> {
                out.writeByte(SNAPSHOT);
                writeSnapshot(out, m.snapshot());
                out.writeBoolean(m.paused());
                out.writeByte(m.speed().ordinal());
            }
            case Message.Players m -> {
                out.writeByte(PLAYERS);
                writeCount(out, m.players().size());
                for (PlayerInfo player : m.players()) {
                    writeText(out, player.name(), Protocol.MAX_NAME_CHARS);
                    out.writeInt(player.nation());
                    out.writeBoolean(player.connected());
                }
            }
            case Message.CommandMessage m -> {
                out.writeByte(COMMAND);
                out.writeLong(m.sequence());
                out.writeInt(m.type());
                byte[] payload = m.payload();
                if (payload.length > Protocol.MAX_PAYLOAD_BYTES) {
                    throw new IllegalArgumentException("command payload of " + payload.length + " bytes is over the limit");
                }
                out.writeInt(payload.length);
                out.write(payload);
            }
            case Message.CommandResult m -> {
                out.writeByte(COMMAND_RESULT);
                out.writeLong(m.sequence());
                out.writeBoolean(m.accepted());
                writeText(out, m.reason(), Protocol.MAX_TEXT_CHARS);
            }
            case Message.ClockMessage m -> {
                out.writeByte(CLOCK);
                out.writeLong(m.sequence());
                out.writeByte(m.action().ordinal());
                out.writeByte(m.speed().ordinal());
            }
            case Message.Chat m -> {
                out.writeByte(CHAT);
                writeText(out, m.sender(), Protocol.MAX_NAME_CHARS);
                writeText(out, m.text(), Protocol.MAX_TEXT_CHARS);
            }
            case Message.Ping m -> {
                out.writeByte(PING);
                out.writeLong(m.token());
            }
            case Message.Pong m -> {
                out.writeByte(PONG);
                out.writeLong(m.token());
            }
        }
    }

    private static void writeText(DataOutputStream out, String text, int maxChars) throws IOException {
        if (text.length() > maxChars) {
            throw new IllegalArgumentException("text of " + text.length() + " characters is over the limit of " + maxChars);
        }
        out.writeUTF(text);
    }

    private static void writeCount(DataOutputStream out, int count) throws IOException {
        if (count > Protocol.MAX_LIST_ENTRIES) {
            throw new IllegalArgumentException("list of " + count + " entries is over the limit of " + Protocol.MAX_LIST_ENTRIES);
        }
        out.writeInt(count);
    }

    private static void writeConfig(DataOutputStream out, WorldGenConfig config) throws IOException {
        out.writeLong(config.seed());
        out.writeInt(config.width());
        out.writeInt(config.height());
        out.writeDouble(config.landRatio());
        out.writeInt(config.provinceCount());
        out.writeInt(config.foundingNations());
        out.writeInt(config.villageCount());
    }

    private static void writeSnapshot(DataOutputStream out, Snapshot snapshot) throws IOException {
        out.writeLong(snapshot.day());
        writeCount(out, snapshot.camps().size());
        for (CampSnapshot camp : snapshot.camps()) {
            out.writeInt(camp.settlementId());
            writeText(out, camp.name(), Protocol.MAX_NAME_CHARS);
            out.writeInt(camp.provinceId());
            out.writeInt(camp.population());
            out.writeInt(camp.households());
            out.writeDouble(camp.happiness());
            out.writeDouble(camp.approval());
            out.writeDouble(camp.foodStored());
            out.writeDouble(camp.foodSatisfaction());
            out.writeLong(camp.births());
            out.writeLong(camp.deaths());
        }
    }

    // ---- reading

    private static Message read(DataInputStream in) throws IOException {
        int type = in.readUnsignedByte();
        return switch (type) {
            case HELLO -> new Message.Hello(in.readInt(), readText(in, Protocol.MAX_NAME_CHARS), readText(in, Protocol.MAX_PASSWORD_CHARS));
            case WELCOME -> {
                WorldGenConfig config = readConfig(in);
                long fingerprint = in.readLong();
                Mode mode = readEnum(in, Mode.values(), "mode");
                Speed speed = readEnum(in, Speed.values(), "speed");
                long day = in.readLong();
                int count = readCount(in);
                List<NationInfo> nations = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    nations.add(new NationInfo(in.readInt(), readText(in, Protocol.MAX_NAME_CHARS), readText(in, Protocol.MAX_NAME_CHARS)));
                }
                yield new Message.Welcome(config, fingerprint, mode, speed, day, nations);
            }
            case REJECTED -> new Message.Rejected(readText(in, Protocol.MAX_TEXT_CHARS));
            case CHOOSE_NATION -> new Message.ChooseNation(in.readInt());
            case JOINED -> new Message.Joined(in.readInt());
            case SNAPSHOT -> new Message.SnapshotMessage(readSnapshot(in), in.readBoolean(), readEnum(in, Speed.values(), "speed"));
            case PLAYERS -> {
                int count = readCount(in);
                List<PlayerInfo> players = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    players.add(new PlayerInfo(readText(in, Protocol.MAX_NAME_CHARS), in.readInt(), in.readBoolean()));
                }
                yield new Message.Players(players);
            }
            case COMMAND -> {
                long sequence = in.readLong();
                int commandType = in.readInt();
                int length = in.readInt();
                if (length < 0 || length > Protocol.MAX_PAYLOAD_BYTES) {
                    throw new ProtocolException("command payload length " + length + " is out of range");
                }
                byte[] payload = new byte[length];
                in.readFully(payload);
                yield new Message.CommandMessage(sequence, commandType, payload);
            }
            case COMMAND_RESULT -> new Message.CommandResult(in.readLong(), in.readBoolean(), readText(in, Protocol.MAX_TEXT_CHARS));
            case CLOCK -> new Message.ClockMessage(
                    in.readLong(), readEnum(in, ClockAction.values(), "clock action"), readEnum(in, Speed.values(), "speed"));
            case CHAT -> new Message.Chat(readText(in, Protocol.MAX_NAME_CHARS), readText(in, Protocol.MAX_TEXT_CHARS));
            case PING -> new Message.Ping(in.readLong());
            case PONG -> new Message.Pong(in.readLong());
            default -> throw new ProtocolException("unknown message type " + type);
        };
    }

    private static String readText(DataInputStream in, int maxChars) throws IOException {
        String text = in.readUTF();
        if (text.length() > maxChars) {
            throw new ProtocolException("text of " + text.length() + " characters is over the limit of " + maxChars);
        }
        return text;
    }

    private static int readCount(DataInputStream in) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > Protocol.MAX_LIST_ENTRIES) {
            throw new ProtocolException("list of " + count + " entries is out of range");
        }
        return count;
    }

    private static <E extends Enum<E>> E readEnum(DataInputStream in, E[] values, String what) throws IOException {
        int ordinal = in.readUnsignedByte();
        if (ordinal >= values.length) {
            throw new ProtocolException("unknown " + what + " " + ordinal);
        }
        return values[ordinal];
    }

    private static WorldGenConfig readConfig(DataInputStream in) throws IOException {
        try {
            return new WorldGenConfig(
                    in.readLong(), in.readInt(), in.readInt(), in.readDouble(), in.readInt(), in.readInt(), in.readInt());
        } catch (IllegalArgumentException e) {
            throw new ProtocolException("invalid world config: " + e.getMessage());
        }
    }

    private static Snapshot readSnapshot(DataInputStream in) throws IOException {
        long day = in.readLong();
        int count = readCount(in);
        List<CampSnapshot> camps = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            camps.add(new CampSnapshot(
                    in.readInt(),
                    readText(in, Protocol.MAX_NAME_CHARS),
                    in.readInt(),
                    in.readInt(),
                    in.readInt(),
                    in.readDouble(),
                    in.readDouble(),
                    in.readDouble(),
                    in.readDouble(),
                    in.readLong(),
                    in.readLong()));
        }
        return new Snapshot(day, camps);
    }
}
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :net:test`

Expected: `BUILD SUCCESSFUL`; all `CodecTest` tests `PASSED`.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 360 tests `PASSED` in total (332 before this task), no compiler warnings.

- [ ] **Step 6: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add settings.gradle net
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the net module with the messages and their binary codec"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 3: Transports

**Files:**
- Create: `net/src/main/java/worldsim/net/Transport.java`, `InMemoryTransport.java`, `TcpTransport.java`, `TcpAcceptor.java`
- Test: `net/src/test/java/worldsim/net/InMemoryTransportTest.java`, `net/src/test/java/worldsim/net/TcpTransportTcpTest.java`

**Interfaces:**
- Consumes: `Message`, `Codec`, `Protocol.MAX_FRAME_BYTES` from Task 2.
- Produces: `interface Transport extends AutoCloseable` with `void send(Message) throws IOException`, `Message receive() throws IOException` (blocks; messages sent before the other end closed are still delivered, after them it throws `EOFException`; a message that cannot be understood throws `ProtocolException`), `Message receive(long timeoutMillis) throws IOException` (throws `SocketTimeoutException` when nothing arrives in time; on TCP a timeout is fatal, so the caller closes), `boolean isOpen()`, `String describe()`, `void close()` (closes both directions, releases a blocked reader, safe to repeat). `InMemoryTransport.pair(String firstName, String secondName)` returning `record Pair(Transport first, Transport second)`: two connected ends in one process; every message is encoded and decoded on the way. `TcpTransport(Socket)` and `TcpTransport.connect(String host, int port, int timeoutMillis)`: messages as a 4-byte length plus the payload; a length above `MAX_FRAME_BYTES` or below 1 is rejected without reading the frame. `TcpAcceptor(int port, Consumer<Transport> onConnection)` with `start()`, `port()` (the real port when 0 was asked for) and `close()`.

- [ ] **Step 1: Write the failing tests**

`InMemoryTransportTest` runs without sockets. `TcpTransportTcpTest` opens real loopback sockets, which the executor's sandbox forbids, so it runs only under Gradle (it checks that messages travel both ways and in order, that closing one end gives the other an end of stream, timeouts, that an oversized or empty frame length and a frame that is not a message are rejected, and that the acceptor hands every connection to its callback).

**net/src/test/java/worldsim/net/InMemoryTransportTest.java**

```java
package worldsim.net;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.EOFException;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class InMemoryTransportTest {

    @Test
    void whatOneEndSendsTheOtherReceivesInBothDirections() throws IOException {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("client", "server");
        pair.first().send(new Message.Ping(1));
        pair.first().send(new Message.Ping(2));
        pair.second().send(new Message.Pong(3));
        assertThat(pair.second().receive()).isEqualTo(new Message.Ping(1));
        assertThat(pair.second().receive()).isEqualTo(new Message.Ping(2));
        assertThat(pair.first().receive()).isEqualTo(new Message.Pong(3));
        assertThat(pair.first().describe()).isEqualTo("client");
    }

    @Test
    void messagesSentBeforeTheCloseAreStillDeliveredAndThenTheReaderSeesTheEnd() throws IOException {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("a", "b");
        pair.first().send(new Message.Rejected("no room"));
        pair.first().close();
        assertThat(pair.second().receive()).isEqualTo(new Message.Rejected("no room"));
        assertThatThrownBy(() -> pair.second().receive()).isInstanceOf(EOFException.class);
        assertThatThrownBy(() -> pair.second().receive()).as("the end is permanent").isInstanceOf(EOFException.class);
    }

    @Test
    void sendingOnAClosedOrAbandonedConnectionFails() {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("a", "b");
        pair.second().close();
        assertThat(pair.first().isOpen()).isFalse();
        assertThatThrownBy(() -> pair.first().send(new Message.Ping(1))).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> pair.second().send(new Message.Ping(1))).isInstanceOf(IOException.class);
    }

    @Test
    void receiveWithATimeoutGivesUpWhenNothingArrives() throws IOException {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("a", "b");
        assertThatThrownBy(() -> pair.first().receive(30)).isInstanceOf(SocketTimeoutException.class);
        pair.second().send(new Message.Ping(5));
        assertThat(pair.first().receive(1000)).isEqualTo(new Message.Ping(5));
    }

    @Test
    void closingReleasesAReaderThatIsWaiting() throws InterruptedException {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("a", "b");
        AtomicReference<Throwable> seen = new AtomicReference<>();
        Thread reader = new Thread(() -> {
            try {
                pair.first().receive();
            } catch (IOException e) {
                seen.set(e);
            }
        });
        reader.start();
        Thread.sleep(50);
        pair.first().close();
        reader.join(5000);
        assertThat(reader.isAlive()).isFalse();
        assertThat(seen.get()).isInstanceOf(EOFException.class);
    }

    @Test
    void messagesTravelAsEncodedBytesSoAnOverlongFieldIsRefusedAtTheSender() {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("a", "b");
        assertThatThrownBy(() -> pair.first().send(new Message.Chat("a", "x".repeat(Protocol.MAX_TEXT_CHARS + 1))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void closingTwiceIsHarmless() {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("a", "b");
        pair.first().close();
        pair.first().close();
        assertThat(pair.first().isOpen()).isFalse();
    }
}
```

**net/src/test/java/worldsim/net/TcpTransportTcpTest.java**

```java
package worldsim.net;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Needs real sockets (on the loopback interface), so it runs under Gradle, not in the sandboxed scratch runner. */
class TcpTransportTcpTest {

    private TcpAcceptor acceptor;
    private final BlockingQueue<Transport> accepted = new LinkedBlockingQueue<>();

    @BeforeEach
    void listen() throws IOException {
        acceptor = new TcpAcceptor(0, accepted::add);
        acceptor.start();
    }

    @AfterEach
    void stop() {
        acceptor.close();
        accepted.forEach(Transport::close);
    }

    private Transport serverEnd() throws InterruptedException {
        Transport transport = accepted.poll(5, TimeUnit.SECONDS);
        assertThat(transport).as("a connection arrives").isNotNull();
        return transport;
    }

    @Test
    void aFreePortIsPickedAndMessagesTravelBothWays() throws Exception {
        assertThat(acceptor.port()).isGreaterThan(0);
        try (TcpTransport client = TcpTransport.connect("127.0.0.1", acceptor.port(), 2000)) {
            Transport server = serverEnd();
            client.send(new Message.Hello(Protocol.VERSION, "Ada", ""));
            assertThat(server.receive(5000)).isEqualTo(new Message.Hello(Protocol.VERSION, "Ada", ""));
            server.send(new Message.Welcome(
                    worldsim.world.gen.WorldGenConfig.defaults(1), 5, Mode.SOLO, worldsim.sim.Speed.X1, 0, List.of()));
            assertThat(client.receive(5000)).isInstanceOf(Message.Welcome.class);
            assertThat(server.describe()).contains("127.0.0.1");
        }
    }

    @Test
    void manyMessagesArriveInOrder() throws Exception {
        try (TcpTransport client = TcpTransport.connect("127.0.0.1", acceptor.port(), 2000)) {
            Transport server = serverEnd();
            for (long i = 0; i < 500; i++) {
                client.send(new Message.Ping(i));
            }
            for (long i = 0; i < 500; i++) {
                assertThat(server.receive(5000)).isEqualTo(new Message.Ping(i));
            }
        }
    }

    @Test
    void closingOneEndGivesTheOtherAnEndOfStream() throws Exception {
        TcpTransport client = TcpTransport.connect("127.0.0.1", acceptor.port(), 2000);
        Transport server = serverEnd();
        client.send(new Message.Ping(1));
        client.close();
        assertThat(server.receive(5000)).isEqualTo(new Message.Ping(1));
        assertThatThrownBy(() -> server.receive(5000)).isInstanceOf(EOFException.class);
        assertThat(client.isOpen()).isFalse();
    }

    @Test
    void receiveWithATimeoutGivesUpWhenNothingArrives() throws Exception {
        TcpTransport client = TcpTransport.connect("127.0.0.1", acceptor.port(), 2000);
        Transport server = serverEnd();
        assertThatThrownBy(() -> server.receive(100)).isInstanceOf(SocketTimeoutException.class);
        assertThat(client.isOpen()).isTrue();
        client.close();
    }

    @Test
    void anOversizedOrEmptyFrameLengthIsRejectedWithoutReadingIt() throws Exception {
        try (Socket raw = new Socket("127.0.0.1", acceptor.port())) {
            Transport server = serverEnd();
            DataOutputStream out = new DataOutputStream(raw.getOutputStream());
            out.writeInt(Protocol.MAX_FRAME_BYTES + 1);
            out.flush();
            assertThatThrownBy(() -> server.receive(5000)).isInstanceOf(ProtocolException.class).hasMessageContaining("out of range");
        }
        try (Socket raw = new Socket("127.0.0.1", acceptor.port())) {
            Transport server = serverEnd();
            DataOutputStream out = new DataOutputStream(raw.getOutputStream());
            out.writeInt(0);
            out.flush();
            assertThatThrownBy(() -> server.receive(5000)).isInstanceOf(ProtocolException.class);
        }
    }

    @Test
    void aFrameThatIsNotAMessageIsRejected() throws Exception {
        try (Socket raw = new Socket("127.0.0.1", acceptor.port())) {
            Transport server = serverEnd();
            DataOutputStream out = new DataOutputStream(raw.getOutputStream());
            out.writeInt(3);
            out.write(new byte[] {99, 1, 2});
            out.flush();
            assertThatThrownBy(() -> server.receive(5000)).isInstanceOf(ProtocolException.class).hasMessageContaining("unknown message type");
        }
    }

    @Test
    void everyConnectionIsHandedToTheCallbackAndClosingStopsAccepting() throws Exception {
        List<TcpTransport> clients = List.of(
                TcpTransport.connect("127.0.0.1", acceptor.port(), 2000),
                TcpTransport.connect("127.0.0.1", acceptor.port(), 2000),
                TcpTransport.connect("127.0.0.1", acceptor.port(), 2000));
        for (int i = 0; i < 3; i++) {
            serverEnd();
        }
        clients.forEach(TcpTransport::close);
        int port = acceptor.port();
        acceptor.close();
        assertThatThrownBy(() -> TcpTransport.connect("127.0.0.1", port, 500)).isInstanceOf(ConnectException.class);
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :net:test`

Expected: FAIL at `:net:compileTestJava` with `cannot find symbol` for `InMemoryTransport`, `TcpTransport` and `TcpAcceptor`.

- [ ] **Step 3: Implement**

**net/src/main/java/worldsim/net/Transport.java**

```java
package worldsim.net;

import java.io.IOException;

/**
 * A duplex channel of whole {@link Message}s between two ends. Sending is safe from several
 * threads; receiving is meant for one reader thread.
 */
public interface Transport extends AutoCloseable {

    /** Sends a message. Throws {@link IOException} if the transport is closed or broken. */
    void send(Message message) throws IOException;

    /**
     * Waits for the next message. Messages sent before the other end closed are still delivered;
     * after them this throws {@link java.io.EOFException}. A message that cannot be understood throws
     * {@link ProtocolException}.
     */
    Message receive() throws IOException;

    /**
     * Like {@link #receive()}, but throws {@link java.net.SocketTimeoutException} if nothing arrives
     * within the time. On a TCP transport a timeout may leave the stream mid-message: treat it as
     * fatal and close the transport.
     */
    Message receive(long timeoutMillis) throws IOException;

    boolean isOpen();

    /** Who is at the other end, for logs. */
    String describe();

    /** Closes both directions; a reader blocked in {@code receive} is released. Safe to call more than once. */
    @Override
    void close();
}
```

**net/src/main/java/worldsim/net/InMemoryTransport.java**

```java
package worldsim.net;

import java.io.EOFException;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One end of a connection inside this process, used for solo play and in tests. Messages still go
 * through the {@link Codec}, so it behaves like a real connection without sockets.
 */
public final class InMemoryTransport implements Transport {

    /** Both ends of a connection. */
    public record Pair(Transport first, Transport second) {}

    private static final byte[] CLOSED = new byte[0];

    private final String name;
    private final BlockingQueue<byte[]> inbound = new LinkedBlockingQueue<>();
    private final AtomicBoolean open = new AtomicBoolean(true);
    private InMemoryTransport peer;

    private InMemoryTransport(String name) {
        this.name = name;
    }

    /** Creates two connected ends; what one sends, the other receives. */
    public static Pair pair(String firstName, String secondName) {
        InMemoryTransport first = new InMemoryTransport(firstName);
        InMemoryTransport second = new InMemoryTransport(secondName);
        first.peer = second;
        second.peer = first;
        return new Pair(first, second);
    }

    @Override
    public void send(Message message) throws IOException {
        byte[] bytes = Codec.encode(message);
        if (bytes.length > Protocol.MAX_FRAME_BYTES) {
            throw new IOException("message of " + bytes.length + " bytes is over the frame limit");
        }
        if (!open.get() || !peer.open.get()) {
            throw new IOException("the connection is closed");
        }
        peer.inbound.add(bytes);
    }

    @Override
    public Message receive() throws IOException {
        return receive(0);
    }

    @Override
    public Message receive(long timeoutMillis) throws IOException {
        byte[] bytes;
        try {
            bytes = timeoutMillis <= 0 ? inbound.take() : inbound.poll(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("interrupted while waiting for a message");
        }
        if (bytes == null) {
            throw new SocketTimeoutException("no message within " + timeoutMillis + " ms");
        }
        if (bytes == CLOSED) {
            inbound.add(CLOSED);
            throw new EOFException("the connection is closed");
        }
        return Codec.decode(bytes);
    }

    @Override
    public boolean isOpen() {
        return open.get() && peer.open.get();
    }

    @Override
    public String describe() {
        return name;
    }

    @Override
    public void close() {
        if (open.getAndSet(false)) {
            inbound.add(CLOSED);
            peer.inbound.add(CLOSED);
        }
    }
}
```

**net/src/main/java/worldsim/net/TcpTransport.java**

```java
package worldsim.net;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** A connection over one TCP socket. Each message is a 4-byte length and then that many bytes of {@link Codec} output. */
public final class TcpTransport implements Transport {

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final Object sendLock = new Object();
    private final String description;

    public TcpTransport(Socket socket) throws IOException {
        this.socket = socket;
        socket.setTcpNoDelay(true);
        this.in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        this.out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        this.description = String.valueOf(socket.getRemoteSocketAddress());
    }

    /** Connects to a server; throws {@link IOException} if it cannot be reached within the time. */
    public static TcpTransport connect(String host, int port, int timeoutMillis) throws IOException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port), timeoutMillis);
            return new TcpTransport(socket);
        } catch (IOException e) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // the connect failure is the interesting one
            }
            throw e;
        }
    }

    @Override
    public void send(Message message) throws IOException {
        byte[] bytes = Codec.encode(message);
        if (bytes.length > Protocol.MAX_FRAME_BYTES) {
            throw new IOException("message of " + bytes.length + " bytes is over the frame limit");
        }
        synchronized (sendLock) {
            out.writeInt(bytes.length);
            out.write(bytes);
            out.flush();
        }
    }

    @Override
    public Message receive() throws IOException {
        return receive(0);
    }

    @Override
    public Message receive(long timeoutMillis) throws IOException {
        socket.setSoTimeout((int) Math.max(0, Math.min(timeoutMillis, Integer.MAX_VALUE)));
        int length;
        try {
            length = in.readInt();
        } catch (EOFException e) {
            throw new EOFException("the connection is closed");
        }
        if (length < 1 || length > Protocol.MAX_FRAME_BYTES) {
            throw new ProtocolException("frame length " + length + " is out of range");
        }
        byte[] frame = new byte[length];
        in.readFully(frame);
        return Codec.decode(frame);
    }

    @Override
    public boolean isOpen() {
        return !socket.isClosed();
    }

    @Override
    public String describe() {
        return description;
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // closing is best effort
        }
    }
}
```

**net/src/main/java/worldsim/net/TcpAcceptor.java**

```java
package worldsim.net;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.function.Consumer;

/** Listens on a TCP port and hands every new connection to a callback, which must not block. */
public final class TcpAcceptor implements AutoCloseable {

    private final ServerSocket server;
    private final Consumer<Transport> onConnection;
    private Thread thread;

    /** Binds the port now ({@code 0} picks a free one; see {@link #port()}) but accepts only after {@link #start()}. */
    public TcpAcceptor(int port, Consumer<Transport> onConnection) throws IOException {
        this.server = new ServerSocket(port);
        this.onConnection = onConnection;
    }

    public int port() {
        return server.getLocalPort();
    }

    public synchronized void start() {
        if (thread != null) {
            throw new IllegalStateException("already started");
        }
        thread = new Thread(this::acceptLoop, "tcp-acceptor-" + port());
        thread.setDaemon(true);
        thread.start();
    }

    private void acceptLoop() {
        while (!server.isClosed()) {
            Socket socket;
            try {
                socket = server.accept();
            } catch (IOException e) {
                return; // closed, or the port is gone
            }
            try {
                onConnection.accept(new TcpTransport(socket));
            } catch (IOException | RuntimeException e) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // nothing more to do for this connection
                }
            }
        }
    }

    @Override
    public void close() {
        try {
            server.close();
        } catch (IOException ignored) {
            // closing is best effort
        }
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :net:test`

Expected: `BUILD SUCCESSFUL`; the `InMemoryTransportTest` and `TcpTransportTcpTest` tests `PASSED`.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 374 tests `PASSED` in total (360 before this task), no compiler warnings.

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add net
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add in-memory and TCP transports"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 4: The server module, the outbox and the player slots

**Files:**
- Modify: `settings.gradle`
- Create: `server/build.gradle`
- Create: `server/src/main/java/worldsim/server/Outbox.java`, `server/src/main/java/worldsim/server/PlayerRegistry.java`
- Test: `server/src/test/java/worldsim/server/OutboxTest.java`, `server/src/test/java/worldsim/server/PlayerRegistryTest.java`

**Interfaces:**
- Consumes: `Message`, `Message.NationInfo`, `Message.PlayerInfo`, `Message.SnapshotMessage`, `Protocol` from Task 2.
- Produces (package-private, used by `GameServer` in Task 5): `Outbox(int capacity)` with `synchronized boolean offer(Message)` (false when the queue is full: the caller drops the connection), `offerSnapshot(Message.SnapshotMessage)` (replaces a snapshot that is still queued, so a slow client gets only the latest; snapshots are never refused), `Message take() throws InterruptedException` (queued messages first, then the snapshot; null once closed and empty) and `close()`. `PlayerRegistry(List<NationInfo> nations)` with `static String problemWithName(String)` (null when fine), `String connect(String name)` (null, or the reason a connected name cannot be used again), `disconnect(String)`, `int nationOf(String)` (the nation the name leads, or `Protocol.SPECTATOR`), `Choice choose(String name, int requested)` (`record Choice(boolean ok, int nation, String reason)`: the nation the name already holds whatever it asks for, else the requested nation if it is free, else a refusal naming its leader; spectating is always allowed), `nations()` (all nations with their holders) and `players()` (leaders in nation order, then connected spectators).

- [ ] **Step 1: Add the module**

`server` applies `java-library` so that `game` can use it; it exposes `core` and `net`. (Task 7 adds the `application` plugin.)

**settings.gradle**

```groovy
rootProject.name = 'worldsim'

include 'core', 'tools', 'net', 'server', 'game', 'desktop'
```

**server/build.gradle**

```groovy
plugins {
    id 'java-library'
}

description = 'The game server: owns the simulation, the player slots and the clock. Runs in the game app or on its own.'

dependencies {
    api project(':core')
    api project(':net')
}
```

- [ ] **Step 2: Write the failing tests**

**server/src/test/java/worldsim/server/OutboxTest.java**

```java
package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import worldsim.net.Message;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

class OutboxTest {

    private static Message.SnapshotMessage snapshot(long day) {
        return new Message.SnapshotMessage(new Snapshot(day, List.of()), false, Speed.X1);
    }

    @Test
    void ordinaryMessagesComeOutInOrder() throws InterruptedException {
        Outbox outbox = new Outbox(10);
        assertThat(outbox.offer(new Message.Ping(1))).isTrue();
        assertThat(outbox.offer(new Message.Ping(2))).isTrue();
        assertThat(outbox.take()).isEqualTo(new Message.Ping(1));
        assertThat(outbox.take()).isEqualTo(new Message.Ping(2));
    }

    @Test
    void onlyTheNewestSnapshotIsKept() throws InterruptedException {
        Outbox outbox = new Outbox(10);
        outbox.offerSnapshot(snapshot(1));
        outbox.offerSnapshot(snapshot(2));
        outbox.offerSnapshot(snapshot(3));
        assertThat(outbox.take()).isEqualTo(snapshot(3));
        outbox.close();
        assertThat(outbox.take()).as("the older ones were dropped").isNull();
    }

    @Test
    void queuedMessagesGoBeforeTheSnapshot() throws InterruptedException {
        Outbox outbox = new Outbox(10);
        outbox.offerSnapshot(snapshot(1));
        outbox.offer(new Message.Ping(7));
        assertThat(outbox.take()).isEqualTo(new Message.Ping(7));
        assertThat(outbox.take()).isEqualTo(snapshot(1));
    }

    @Test
    void anOutboxThatIsFullRefusesMoreMessagesButStillTakesSnapshots() throws InterruptedException {
        Outbox outbox = new Outbox(2);
        assertThat(outbox.offer(new Message.Ping(1))).isTrue();
        assertThat(outbox.offer(new Message.Ping(2))).isTrue();
        assertThat(outbox.offer(new Message.Ping(3))).isFalse();
        outbox.offerSnapshot(snapshot(5));
        assertThat(outbox.take()).isEqualTo(new Message.Ping(1));
    }

    @Test
    void afterTheCloseTheRestIsStillDeliveredThenNull() throws InterruptedException {
        Outbox outbox = new Outbox(10);
        outbox.offer(new Message.Rejected("bye"));
        outbox.close();
        assertThat(outbox.offer(new Message.Ping(1))).as("closed outboxes accept nothing").isFalse();
        assertThat(outbox.take()).isEqualTo(new Message.Rejected("bye"));
        assertThat(outbox.take()).isNull();
    }

    @Test
    void takeWaitsForAMessageAndTheCloseReleasesAWaitingTaker() throws InterruptedException {
        Outbox outbox = new Outbox(10);
        AtomicReference<Message> got = new AtomicReference<>();
        Thread taker = new Thread(() -> {
            try {
                got.set(outbox.take());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        taker.start();
        Thread.sleep(50);
        assertThat(taker.isAlive()).isTrue();
        outbox.offer(new Message.Ping(9));
        taker.join(5000);
        assertThat(got.get()).isEqualTo(new Message.Ping(9));

        AtomicReference<Boolean> released = new AtomicReference<>(false);
        Thread waiting = new Thread(() -> {
            try {
                released.set(outbox.take() == null);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        waiting.start();
        Thread.sleep(50);
        outbox.close();
        waiting.join(5000);
        assertThat(released.get()).isTrue();
    }
}
```

**server/src/test/java/worldsim/server/PlayerRegistryTest.java**

```java
package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Protocol;

class PlayerRegistryTest {

    private static PlayerRegistry registry() {
        return new PlayerRegistry(List.of(new NationInfo(0, "Varnis", ""), new NationInfo(1, "Eastmoor", ""), new NationInfo(2, "Garanfell", "")));
    }

    @Test
    void aFreeNationCanBeTakenAndThenShowsItsHolder() {
        PlayerRegistry registry = registry();
        assertThat(registry.connect("Ada")).isNull();
        PlayerRegistry.Choice choice = registry.choose("Ada", 1);
        assertThat(choice.ok()).isTrue();
        assertThat(choice.nation()).isEqualTo(1);
        assertThat(registry.nations()).containsExactly(
                new NationInfo(0, "Varnis", ""), new NationInfo(1, "Eastmoor", "Ada"), new NationInfo(2, "Garanfell", ""));
        assertThat(registry.nationOf("Ada")).isEqualTo(1);
    }

    @Test
    void aNationLedBySomeoneElseIsRefusedWithTheirName() {
        PlayerRegistry registry = registry();
        registry.connect("Ada");
        registry.connect("Bo");
        registry.choose("Ada", 1);
        PlayerRegistry.Choice choice = registry.choose("Bo", 1);
        assertThat(choice.ok()).isFalse();
        assertThat(choice.reason()).isEqualTo("Eastmoor is already led by Ada");
    }

    @Test
    void anUnknownNationIsRefused() {
        PlayerRegistry registry = registry();
        registry.connect("Ada");
        assertThat(registry.choose("Ada", 9).reason()).isEqualTo("there is no nation 9");
        assertThat(registry.choose("Ada", -5).ok()).isFalse();
    }

    @Test
    void spectatingTakesNoNation() {
        PlayerRegistry registry = registry();
        registry.connect("Ada");
        PlayerRegistry.Choice choice = registry.choose("Ada", Protocol.SPECTATOR);
        assertThat(choice.ok()).isTrue();
        assertThat(choice.nation()).isEqualTo(Protocol.SPECTATOR);
        assertThat(registry.nations()).allMatch(nation -> nation.holder().isEmpty());
    }

    @Test
    void aNameKeepsItsNationAcrossAReconnectAndGetsItBackWhateverItAsks() {
        PlayerRegistry registry = registry();
        registry.connect("Ada");
        registry.choose("Ada", 2);
        registry.disconnect("Ada");
        assertThat(registry.nations().get(2).holder()).as("the nation stays held").isEqualTo("Ada");
        assertThat(registry.connect("Ada")).isNull();
        assertThat(registry.choose("Ada", 0).nation()).isEqualTo(2);
        assertThat(registry.choose("Ada", Protocol.SPECTATOR).nation()).isEqualTo(2);
    }

    @Test
    void aConnectedNameCannotBeUsedTwiceButCanOnceItDisconnects() {
        PlayerRegistry registry = registry();
        assertThat(registry.connect("Ada")).isNull();
        assertThat(registry.connect("Ada")).isEqualTo("the name 'Ada' is already connected");
        registry.disconnect("Ada");
        assertThat(registry.connect("Ada")).isNull();
    }

    @Test
    void thePlayerListShowsLeadersInNationOrderThenConnectedSpectators() {
        PlayerRegistry registry = registry();
        registry.connect("Cy");
        registry.connect("Ada");
        registry.connect("Bo");
        registry.connect("Zed");
        registry.choose("Cy", 0);
        registry.choose("Ada", 2);
        registry.choose("Bo", Protocol.SPECTATOR);
        registry.choose("Zed", Protocol.SPECTATOR);
        registry.disconnect("Cy");
        registry.disconnect("Zed");
        assertThat(registry.players()).containsExactly(
                new PlayerInfo("Cy", 0, false), new PlayerInfo("Ada", 2, true), new PlayerInfo("Bo", Protocol.SPECTATOR, true));
    }

    @Test
    void namesAreCheckedForLengthSpacesAndControlCharacters() {
        assertThat(PlayerRegistry.problemWithName("Ada")).isNull();
        assertThat(PlayerRegistry.problemWithName("Ada Lovelace")).isNull();
        assertThat(PlayerRegistry.problemWithName("")).isNotNull();
        assertThat(PlayerRegistry.problemWithName("   ")).isNotNull();
        assertThat(PlayerRegistry.problemWithName(" Ada")).isNotNull();
        assertThat(PlayerRegistry.problemWithName("Ada ")).isNotNull();
        assertThat(PlayerRegistry.problemWithName("x".repeat(Protocol.MAX_NAME_CHARS))).isNull();
        assertThat(PlayerRegistry.problemWithName("x".repeat(Protocol.MAX_NAME_CHARS + 1))).contains("at most 24");
        assertThat(PlayerRegistry.problemWithName("Ada\nBo")).isNotNull();
    }
}
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:test`

Expected: FAIL at `:server:compileTestJava` with `cannot find symbol` for `Outbox` and `PlayerRegistry`.

- [ ] **Step 4: Implement**

**server/src/main/java/worldsim/server/Outbox.java**

```java
package worldsim.server;

import java.util.ArrayDeque;
import worldsim.net.Message;

/**
 * What a connection's writer thread sends next. Ordinary messages are kept in order up to a limit;
 * snapshots are state, not events, so only the newest one is kept: a slow client skips old
 * snapshots instead of falling behind.
 */
final class Outbox {

    private final int capacity;
    private final ArrayDeque<Message> queue = new ArrayDeque<>();
    private Message.SnapshotMessage latestSnapshot;
    private boolean closed;

    Outbox(int capacity) {
        this.capacity = capacity;
    }

    /** Queues a message; false if the outbox is closed or already holds the most it will. */
    synchronized boolean offer(Message message) {
        if (closed || queue.size() >= capacity) {
            return false;
        }
        queue.add(message);
        notifyAll();
        return true;
    }

    /** Replaces any snapshot still waiting to be sent. */
    synchronized void offerSnapshot(Message.SnapshotMessage snapshot) {
        if (closed) {
            return;
        }
        latestSnapshot = snapshot;
        notifyAll();
    }

    /**
     * The next message: queued messages first, in order, then the newest snapshot. Waits if there
     * is nothing. After {@link #close()} it still returns what is left, then null.
     */
    synchronized Message take() throws InterruptedException {
        while (true) {
            if (!queue.isEmpty()) {
                return queue.poll();
            }
            if (latestSnapshot != null) {
                Message snapshot = latestSnapshot;
                latestSnapshot = null;
                return snapshot;
            }
            if (closed) {
                return null;
            }
            wait();
        }
    }

    synchronized void close() {
        closed = true;
        notifyAll();
    }
}
```

**server/src/main/java/worldsim/server/PlayerRegistry.java**

```java
package worldsim.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Protocol;

/**
 * Who leads which nation. A name that takes a nation keeps it until the server stops, so it gets
 * the same nation back when it reconnects. Spectators are remembered only while connected.
 */
final class PlayerRegistry {

    /** The outcome of choosing a nation. */
    record Choice(boolean ok, int nation, String reason) {

        static Choice joined(int nation) {
            return new Choice(true, nation, "");
        }

        static Choice refused(String reason) {
            return new Choice(false, Protocol.SPECTATOR, reason);
        }
    }

    private final Map<Integer, String> nationNames = new HashMap<>();
    private final List<Integer> nationIds = new ArrayList<>();
    private final Map<Integer, String> holders = new HashMap<>();
    private final Set<String> connected = new HashSet<>();

    /** Creates a registry for the given nations (id and display name), all free. */
    PlayerRegistry(List<NationInfo> nations) {
        for (NationInfo nation : nations) {
            nationIds.add(nation.nation());
            nationNames.put(nation.nation(), nation.name());
        }
    }

    /** Why a name cannot be used, or null if it can. */
    static String problemWithName(String name) {
        if (name.isBlank() || !name.equals(name.strip())) {
            return "please give a name without spaces at the start or end";
        }
        if (name.length() > Protocol.MAX_NAME_CHARS) {
            return "the name can have at most " + Protocol.MAX_NAME_CHARS + " characters";
        }
        for (int i = 0; i < name.length(); i++) {
            if (Character.isISOControl(name.charAt(i))) {
                return "the name has a character that cannot be shown";
            }
        }
        return null;
    }

    /** Marks a name as connected. Returns why not (it is already connected), or null on success. */
    synchronized String connect(String name) {
        if (!connected.add(name)) {
            return "the name '" + name + "' is already connected";
        }
        return null;
    }

    synchronized void disconnect(String name) {
        connected.remove(name);
    }

    /** The nation a name leads, or {@link Protocol#SPECTATOR}. */
    synchronized int nationOf(String name) {
        for (Map.Entry<Integer, String> entry : holders.entrySet()) {
            if (entry.getValue().equals(name)) {
                return entry.getKey();
            }
        }
        return Protocol.SPECTATOR;
    }

    /**
     * Applies a player's choice. A name that already leads a nation gets that nation back whatever
     * it asks for; otherwise it takes the nation if it is free, or spectates.
     */
    synchronized Choice choose(String name, int requested) {
        int held = nationOf(name);
        if (held != Protocol.SPECTATOR) {
            return Choice.joined(held);
        }
        if (requested == Protocol.SPECTATOR) {
            return Choice.joined(Protocol.SPECTATOR);
        }
        if (!nationNames.containsKey(requested)) {
            return Choice.refused("there is no nation " + requested);
        }
        String holder = holders.get(requested);
        if (holder != null) {
            return Choice.refused(nationNames.get(requested) + " is already led by " + holder);
        }
        holders.put(requested, name);
        return Choice.joined(requested);
    }

    /** All nations with their holders (empty text if free), in nation order. */
    synchronized List<NationInfo> nations() {
        List<NationInfo> list = new ArrayList<>();
        for (int id : nationIds) {
            list.add(new NationInfo(id, nationNames.get(id), holders.getOrDefault(id, "")));
        }
        return list;
    }

    /** Nation leaders (connected or not) in nation order, then connected spectators by name. */
    synchronized List<PlayerInfo> players() {
        List<PlayerInfo> list = new ArrayList<>();
        for (int id : nationIds) {
            String holder = holders.get(id);
            if (holder != null) {
                list.add(new PlayerInfo(holder, id, connected.contains(holder)));
            }
        }
        for (String name : new TreeSet<>(connected)) {
            if (!holders.containsValue(name)) {
                list.add(new PlayerInfo(name, Protocol.SPECTATOR, true));
            }
        }
        return list;
    }
}
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:test`

Expected: `BUILD SUCCESSFUL`; the `OutboxTest` and `PlayerRegistryTest` tests `PASSED`.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 388 tests `PASSED` in total (374 before this task), no compiler warnings.

- [ ] **Step 6: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add settings.gradle server
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the server module with a bounded outbox and player slots"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 5: The game server

**Files:**
- Create: `server/src/main/java/worldsim/server/GameServer.java`
- Test: `server/src/test/java/worldsim/server/TestPlayer.java`, `server/src/test/java/worldsim/server/GameServerTest.java`

**Interfaces:**
- Consumes: `Transport`, `InMemoryTransport`, `Message`, `Protocol`, `Mode` (net); `Outbox`, `PlayerRegistry` (Task 4); `Command`, `SimulationRunner`, `Snapshot`, `Speed` (core); `WorldGenerator`, `WorldGenConfig`, `World.fingerprint()` (M1).
- Produces: `final class GameServer implements AutoCloseable` with `GameServer(Options, CommandDecoder, Settings)`, `setLog(Consumer<String>)` (before `start`), `start()` (generates the world, fast-forwards to `startDay`, starts the clock and the broadcaster), `accept(Transport)` (hands over a new connection; returns at once, the handshake runs on its own threads), `world()`, `snapshot()`, `mode()`, `connectionCount()` and `close()` (ends every connection and the threads). `record Options(WorldGenConfig world, Mode mode, Speed speed, boolean startPaused, String password, long startDay)` with `Options.solo(world)` (solo, 1x, paused) and `Options.multiplayer(world, speed, password)`; a multiplayer world refuses `Speed.MAX`. `record Settings(long snapshotIntervalMillis, long pingIntervalMillis, long idleTimeoutMillis, long handshakeTimeoutMillis, int outboxCapacity, int maxConnections)` with `Settings.defaults()` of 100, 5000, 20000, 10000, 256 and 32. `interface CommandDecoder { Command decode(int nation, long sequence, int type, byte[] payload); CommandDecoder NONE; }` (throws `IllegalArgumentException` with a readable reason to refuse). Test helper `TestPlayer` (a scripted client on an in-memory transport).
- Behaviour: a connection says `Hello` (anything else is refused); the server answers `Welcome` or `Rejected` (wrong protocol version, a bad or connected name, a wrong password, a full server); then `ChooseNation`, answered `Joined` or `Rejected`; then snapshots stream (`SnapshotMessage`, coalesced) and `Players` is sent to everyone on every change. A connection that does not finish the handshake in time, is silent for too long, sends a message only a server sends, or falls too far behind is closed, and nothing else is affected. `ClockMessage` is forwarded to the runner in a solo world and refused in a multiplayer world; `CommandMessage` is decoded with the connection's nation and sequence and queued, or answered with `CommandResult(accepted=false, reason)`; a spectator's commands are refused; `Chat` is relayed with the sender's name.

- [ ] **Step 1: Write the failing tests**

`TestPlayer` speaks the protocol by hand so that the server tests do not depend on `GameClient` (which comes in Task 6). `GameServerTest` covers the handshake and every refusal, slots and reconnecting, spectators, snapshots advancing without anyone asking, solo and multiplayer clocks, a saved start day, the player list, chat, commands (built with the connection's nation and applied on the simulation thread), the heartbeat and the timeouts, a full server, closing and the log.

**server/src/test/java/worldsim/server/TestPlayer.java**

```java
package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import worldsim.net.InMemoryTransport;
import worldsim.net.Message;
import worldsim.net.Protocol;
import worldsim.net.Transport;

/** A scripted client end for server tests: talks raw messages over an in-memory transport. */
final class TestPlayer implements AutoCloseable {

    static final long WAIT_MILLIS = 8_000;

    final Transport transport;
    Message.Welcome welcome;
    int nation = Protocol.SPECTATOR;

    private TestPlayer(Transport transport) {
        this.transport = transport;
    }

    /** Connects without saying anything. */
    static TestPlayer connect(GameServer server) {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("test-player", "server-side");
        server.accept(pair.second());
        return new TestPlayer(pair.first());
    }

    /** Connects, says hello, and takes the nation (or spectates); fails the test if the server refuses. */
    static TestPlayer join(GameServer server, String name, int nationChoice) throws IOException {
        return join(server, name, "", nationChoice);
    }

    static TestPlayer join(GameServer server, String name, String password, int nationChoice) throws IOException {
        TestPlayer player = connect(server);
        player.send(new Message.Hello(Protocol.VERSION, name, password));
        player.welcome = player.next(Message.Welcome.class);
        player.send(new Message.ChooseNation(nationChoice));
        player.nation = player.next(Message.Joined.class).nation();
        return player;
    }

    void send(Message message) throws IOException {
        transport.send(message);
    }

    /** The next message of the given type; other messages are skipped (pings are answered). Fails if the server refuses. */
    <T extends Message> T next(Class<T> type) throws IOException {
        while (true) {
            Message message = transport.receive(WAIT_MILLIS);
            if (type.isInstance(message)) {
                return type.cast(message);
            }
            if (message instanceof Message.Ping ping) {
                transport.send(new Message.Pong(ping.token()));
            } else if (message instanceof Message.Rejected rejected) {
                throw new AssertionError("the server refused: " + rejected.reason());
            }
        }
    }

    /** The reason of the refusal that comes next (skipping nothing else). */
    String refusal() throws IOException {
        Message message = transport.receive(WAIT_MILLIS);
        assertThat(message).isInstanceOf(Message.Rejected.class);
        return ((Message.Rejected) message).reason();
    }

    /** True once the server has closed this connection (all queued messages read). */
    boolean endsWithin(long millis) {
        long deadline = System.nanoTime() + millis * 1_000_000;
        while (System.nanoTime() < deadline) {
            try {
                transport.receive(50);
            } catch (java.io.EOFException e) {
                return true;
            } catch (java.net.SocketTimeoutException e) {
                // nothing yet
            } catch (IOException e) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void close() {
        transport.close();
    }
}
```

**server/src/test/java/worldsim/server/GameServerTest.java**

```java
package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import worldsim.net.ClockAction;
import worldsim.net.Message;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Mode;
import worldsim.net.Protocol;
import worldsim.sim.Command;
import worldsim.sim.Simulation;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class GameServerTest {

    private static final WorldGenConfig CONFIG = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);
    private static final GameServer.Settings FAST = new GameServer.Settings(20, 200, 5_000, 600, 64, 32);

    /** A command for tests: notes what it was given when the simulation applies it. */
    private record NoteCommand(int nation, long sequence, byte[] payload, List<String> sink) implements Command {
        @Override
        public void apply(Simulation simulation) {
            sink.add("nation=" + nation + " sequence=" + sequence + " bytes=" + payload.length + " day=" + simulation.clock().day());
        }
    }

    private final List<String> applied = new CopyOnWriteArrayList<>();
    private final List<String> log = new CopyOnWriteArrayList<>();
    private GameServer server;

    private final GameServer.CommandDecoder noteDecoder = (nation, sequence, type, payload) -> {
        if (type != 1) {
            throw new IllegalArgumentException("unknown command type " + type);
        }
        return new NoteCommand(nation, sequence, payload, applied);
    };

    private GameServer start(GameServer.Options options, GameServer.Settings settings) {
        server = new GameServer(options, noteDecoder, settings);
        server.setLog(log::add);
        server.start();
        return server;
    }

    private GameServer multiplayer(String password) {
        return start(GameServer.Options.multiplayer(CONFIG, Speed.X5, password), FAST);
    }

    @AfterEach
    void stop() {
        if (server != null) {
            server.close();
        }
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(10);
        }
    }

    @Test
    void theWelcomeCarriesTheWorldConfigItsFingerprintTheModeAndTheNations() throws IOException {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", Protocol.SPECTATOR)) {
            Message.Welcome welcome = ada.welcome;
            assertThat(welcome.config()).isEqualTo(CONFIG);
            assertThat(welcome.worldFingerprint()).isEqualTo(WorldGenerator.generate(CONFIG).fingerprint());
            assertThat(welcome.mode()).isEqualTo(Mode.MULTIPLAYER);
            assertThat(welcome.fixedSpeed()).isEqualTo(Speed.X5);
            assertThat(welcome.nations()).extracting(NationInfo::nation).containsExactly(0, 1);
            assertThat(welcome.nations()).allMatch(nation -> !nation.name().isEmpty() && nation.holder().isEmpty());
        }
    }

    @Test
    void aClientFromADifferentProtocolVersionIsToldBothVersions() throws IOException {
        multiplayer("");
        try (TestPlayer old = TestPlayer.connect(server)) {
            old.send(new Message.Hello(Protocol.VERSION + 1, "Ada", ""));
            assertThat(old.refusal()).contains("protocol version " + Protocol.VERSION).contains("" + (Protocol.VERSION + 1));
            assertThat(old.endsWithin(2000)).isTrue();
        }
    }

    @Test
    void theFirstMessageMustBeAHello() throws IOException {
        multiplayer("");
        try (TestPlayer player = TestPlayer.connect(server)) {
            player.send(new Message.Chat("x", "hi"));
            assertThat(player.refusal()).isEqualTo("the first message must be a hello");
        }
    }

    @Test
    void aPasswordIsCheckedWhenTheServerHasOne() throws IOException {
        multiplayer("letmein");
        try (TestPlayer wrong = TestPlayer.connect(server)) {
            wrong.send(new Message.Hello(Protocol.VERSION, "Ada", "nope"));
            assertThat(wrong.refusal()).isEqualTo("wrong password");
        }
        try (TestPlayer right = TestPlayer.join(server, "Ada", "letmein", 0)) {
            assertThat(right.nation).isEqualTo(0);
        }
    }

    @Test
    void aServerWithoutAPasswordIgnoresWhatTheClientSends() throws IOException {
        multiplayer("");
        try (TestPlayer player = TestPlayer.join(server, "Ada", "whatever", 0)) {
            assertThat(player.nation).isEqualTo(0);
        }
    }

    @Test
    void badNamesAndNamesAlreadyConnectedAreRefused() throws IOException {
        multiplayer("");
        try (TestPlayer blank = TestPlayer.connect(server)) {
            blank.send(new Message.Hello(Protocol.VERSION, " ", ""));
            assertThat(blank.refusal()).contains("name");
        }
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0);
                TestPlayer second = TestPlayer.connect(server)) {
            second.send(new Message.Hello(Protocol.VERSION, "Ada", ""));
            assertThat(second.refusal()).isEqualTo("the name 'Ada' is already connected");
            assertThat(ada.transport.isOpen()).isTrue();
        }
    }

    @Test
    void aNationLedBySomeoneElseIsRefusedAndAFreeOneIsGiven() throws IOException {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0);
                TestPlayer bo = TestPlayer.connect(server)) {
            bo.send(new Message.Hello(Protocol.VERSION, "Bo", ""));
            Message.Welcome welcome = bo.next(Message.Welcome.class);
            assertThat(welcome.nations().get(0).holder()).isEqualTo("Ada");
            bo.send(new Message.ChooseNation(0));
            assertThat(bo.refusal()).contains("already led by Ada");
            assertThat(ada.nation).isZero();
        }
        try (TestPlayer bo = TestPlayer.join(server, "Bo", 1)) {
            assertThat(bo.nation).isEqualTo(1);
        }
    }

    @Test
    void aSpectatorSeesTheWorldButCannotGiveCommands() throws IOException {
        multiplayer("");
        try (TestPlayer watcher = TestPlayer.join(server, "Wanda", Protocol.SPECTATOR)) {
            assertThat(watcher.nation).isEqualTo(Protocol.SPECTATOR);
            assertThat(watcher.next(Message.SnapshotMessage.class).snapshot().camps()).hasSize(2);
            watcher.send(new Message.CommandMessage(1, 1, new byte[0]));
            Message.CommandResult result = watcher.next(Message.CommandResult.class);
            assertThat(result.accepted()).isFalse();
            assertThat(result.reason()).isEqualTo("spectators cannot give commands");
        }
        assertThat(applied).isEmpty();
    }

    @Test
    void snapshotsStartAtOnceAndAdvanceInAMultiplayerWorldWithoutAnyoneAskingForIt() throws IOException {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            Message.SnapshotMessage first = ada.next(Message.SnapshotMessage.class);
            assertThat(first.paused()).isFalse();
            assertThat(first.speed()).isEqualTo(Speed.X5);
            long day = first.snapshot().day();
            Message.SnapshotMessage later;
            do {
                later = ada.next(Message.SnapshotMessage.class);
            } while (later.snapshot().day() <= day + 2);
            assertThat(later.snapshot().day()).isGreaterThan(day);
        }
    }

    @Test
    void aSoloWorldStartsPausedAndTheClockMessagesWork() throws Exception {
        start(GameServer.Options.solo(CONFIG), FAST);
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            Message.SnapshotMessage first = ada.next(Message.SnapshotMessage.class);
            assertThat(first.paused()).isTrue();
            assertThat(first.snapshot().day()).isZero();

            ada.send(new Message.ClockMessage(1, ClockAction.SET_SPEED, Speed.MAX));
            assertThat(ada.next(Message.CommandResult.class)).isEqualTo(new Message.CommandResult(1, true, ""));
            Message.SnapshotMessage running;
            do {
                running = ada.next(Message.SnapshotMessage.class);
            } while (running.paused() || running.snapshot().day() < 30);
            assertThat(running.speed()).isEqualTo(Speed.MAX);

            ada.send(new Message.ClockMessage(2, ClockAction.PAUSE, Speed.X1));
            assertThat(ada.next(Message.CommandResult.class).accepted()).isTrue();
            Message.SnapshotMessage paused;
            do {
                paused = ada.next(Message.SnapshotMessage.class);
            } while (!paused.paused());
            Thread.sleep(150);
            long frozen = server.snapshot().day();
            Thread.sleep(150);
            assertThat(server.snapshot().day()).isEqualTo(frozen);

            ada.send(new Message.ClockMessage(3, ClockAction.RESUME, Speed.X1));
            assertThat(ada.next(Message.CommandResult.class).accepted()).isTrue();
            waitUntil(() -> server.snapshot().day() > frozen);
        }
    }

    @Test
    void aMultiplayerWorldRefusesClockMessagesAndKeepsItsSpeed() throws IOException {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            ada.send(new Message.ClockMessage(7, ClockAction.PAUSE, Speed.X1));
            Message.CommandResult result = ada.next(Message.CommandResult.class);
            assertThat(result.sequence()).isEqualTo(7);
            assertThat(result.accepted()).isFalse();
            assertThat(result.reason()).isEqualTo("the clock is fixed in a multiplayer world");
            assertThat(ada.next(Message.SnapshotMessage.class).paused()).isFalse();
        }
    }

    @Test
    void aWorldCanStartAtASavedDayAndSpeedAndPaused() throws IOException {
        start(new GameServer.Options(CONFIG, Mode.SOLO, Speed.X2, true, "", 40), FAST);
        assertThat(server.snapshot().day()).isEqualTo(40);
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            Message.SnapshotMessage first = ada.next(Message.SnapshotMessage.class);
            assertThat(first.snapshot().day()).isEqualTo(40);
            assertThat(first.paused()).isTrue();
            assertThat(first.speed()).isEqualTo(Speed.X2);
        }
        Simulation direct = Simulation.create(WorldGenerator.generate(CONFIG));
        direct.runDays(40);
        assertThat(server.snapshot()).isEqualTo(worldsim.sim.Snapshot.of(direct));
    }

    @Test
    void theOptionsRefuseAMaxSpeedMultiplayerWorld() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> GameServer.Options.multiplayer(CONFIG, Speed.MAX, ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void thePlayerListTracksJoinsAndLeavesAndANameGetsItsNationBack() throws Exception {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            TestPlayer bo = TestPlayer.join(server, "Bo", 1);
            Message.Players both;
            do {
                both = ada.next(Message.Players.class);
            } while (both.players().size() < 2);
            assertThat(both.players()).containsExactly(new PlayerInfo("Ada", 0, true), new PlayerInfo("Bo", 1, true));

            bo.close();
            Message.Players afterLeaving;
            do {
                afterLeaving = ada.next(Message.Players.class);
            } while (afterLeaving.players().stream().anyMatch(PlayerInfo::connected) && afterLeaving.players().get(1).connected());
            assertThat(afterLeaving.players()).containsExactly(new PlayerInfo("Ada", 0, true), new PlayerInfo("Bo", 1, false));

            try (TestPlayer back = TestPlayer.join(server, "Bo", 0)) {
                assertThat(back.nation).as("Bo asks for nation 0 but gets back nation 1").isEqualTo(1);
            }
        }
    }

    @Test
    void chatIsRelayedWithTheSendersNameToEveryoneAndBlankLinesAreIgnored() throws IOException {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0);
                TestPlayer bo = TestPlayer.join(server, "Bo", 1)) {
            ada.send(new Message.Chat("someone else", "   "));
            ada.send(new Message.Chat("someone else", "  hello all  "));
            assertThat(bo.next(Message.Chat.class)).isEqualTo(new Message.Chat("Ada", "hello all"));
            assertThat(ada.next(Message.Chat.class)).isEqualTo(new Message.Chat("Ada", "hello all"));
        }
    }

    @Test
    void commandsAreBuiltWithTheNationOfTheConnectionAndAppliedOnTheSimulationThread() throws Exception {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 1)) {
            ada.send(new Message.CommandMessage(41, 1, new byte[] {1, 2, 3}));
            Message.CommandResult result = ada.next(Message.CommandResult.class);
            assertThat(result).isEqualTo(new Message.CommandResult(41, true, ""));
            waitUntil(() -> applied.size() == 1);
            assertThat(applied.get(0)).startsWith("nation=1 sequence=41 bytes=3 day=");
        }
    }

    @Test
    void anUnknownCommandTypeIsRefusedWithAReasonAndTheConnectionStaysOpen() throws IOException {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            ada.send(new Message.CommandMessage(5, 99, new byte[0]));
            Message.CommandResult result = ada.next(Message.CommandResult.class);
            assertThat(result.accepted()).isFalse();
            assertThat(result.reason()).isEqualTo("unknown command type 99");
            ada.send(new Message.Ping(3));
            assertThat(ada.next(Message.Pong.class)).isEqualTo(new Message.Pong(3));
        }
        assertThat(applied).isEmpty();
    }

    @Test
    void aConnectionThatNeverFinishesTheHandshakeIsDropped() {
        multiplayer("");
        try (TestPlayer silent = TestPlayer.connect(server)) {
            assertThat(silent.endsWithin(4000)).isTrue();
        }
    }

    @Test
    void aJoinedConnectionThatSaysNothingForTooLongIsDropped() throws Exception {
        start(GameServer.Options.multiplayer(CONFIG, Speed.X1, ""), new GameServer.Settings(20, 100_000, 400, 600, 64, 32));
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            assertThat(ada.endsWithin(4000)).isTrue();
        }
        waitUntil(() -> server.connectionCount() == 0);
    }

    @Test
    void theServerPingsAndAClientThatAnswersStaysConnected() throws Exception {
        start(GameServer.Options.multiplayer(CONFIG, Speed.X1, ""), new GameServer.Settings(20, 100, 700, 600, 64, 32));
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            int pings = 0;
            long until = System.nanoTime() + 2_500_000_000L;
            while (System.nanoTime() < until) {
                Message message = ada.transport.receive(2_000);
                if (message instanceof Message.Ping ping) {
                    pings++;
                    ada.send(new Message.Pong(ping.token()));
                }
            }
            assertThat(pings).isGreaterThan(5);
            assertThat(ada.transport.isOpen()).isTrue();
        }
    }

    @Test
    void aMessageThatOnlyAServerSendsDropsThatConnectionAndNoOtherOne() throws Exception {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0);
                TestPlayer bo = TestPlayer.join(server, "Bo", 1)) {
            bo.send(new Message.Joined(0));
            assertThat(bo.endsWithin(4000)).isTrue();
            assertThat(ada.transport.isOpen()).isTrue();
            long day = ada.next(Message.SnapshotMessage.class).snapshot().day();
            assertThat(ada.next(Message.SnapshotMessage.class).snapshot().day()).isGreaterThanOrEqualTo(day);
        }
    }

    @Test
    void aFullServerRefusesNewConnections() throws IOException {
        start(GameServer.Options.multiplayer(CONFIG, Speed.X1, ""), new GameServer.Settings(20, 200, 5_000, 600, 64, 2));
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0);
                TestPlayer bo = TestPlayer.join(server, "Bo", 1);
                TestPlayer late = TestPlayer.connect(server)) {
            assertThat(late.refusal()).isEqualTo("the server is full");
            assertThat(ada.transport.isOpen() && bo.transport.isOpen()).isTrue();
        }
    }

    @Test
    void closingTheServerEndsEveryConnectionAndAcceptsNoMore() throws Exception {
        multiplayer("");
        TestPlayer ada = TestPlayer.join(server, "Ada", 0);
        server.close();
        assertThat(ada.endsWithin(4000)).isTrue();
        TestPlayer late = TestPlayer.connect(server);
        assertThat(late.endsWithin(2000)).isTrue();
        ada.close();
        late.close();
    }

    @Test
    void theLogNamesJoinsAndLeaves() throws Exception {
        multiplayer("");
        try (TestPlayer ada = TestPlayer.join(server, "Ada", 0)) {
            assertThat(ada.nation).isZero();
        }
        waitUntil(() -> log.stream().anyMatch(line -> line.contains("Ada") && line.contains("disconnected")));
        assertThat(log).anyMatch(line -> line.contains("Ada") && line.contains("joined as nation 0"));
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:test --tests 'worldsim.server.GameServerTest'`

Expected: FAIL at `:server:compileTestJava` with `cannot find symbol` for `GameServer`.

- [ ] **Step 3: Implement**

**server/src/main/java/worldsim/server/GameServer.java**

```java
package worldsim.server;

import java.io.EOFException;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import worldsim.net.ClockAction;
import worldsim.net.Message;
import worldsim.net.Message.NationInfo;
import worldsim.net.Mode;
import worldsim.net.Protocol;
import worldsim.net.ProtocolException;
import worldsim.net.Transport;
import worldsim.sim.Command;
import worldsim.sim.Simulation;
import worldsim.sim.SimulationRunner;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

/**
 * The server of one world: it alone runs the simulation. Clients connect through {@link Transport}s
 * (in memory for solo play, TCP otherwise), join as the leader of a nation or as spectators, receive
 * snapshots and send commands. Each connection has a reader thread and a writer thread; one more
 * thread broadcasts snapshots and heartbeats. Nothing a client sends can stop the server or any
 * other connection.
 */
public final class GameServer implements AutoCloseable {

    /**
     * What world to run and how.
     *
     * @param world       the world to generate
     * @param mode        solo (pause and speeds work) or multiplayer (fixed speed, no pause)
     * @param speed       the speed the clock starts at; in multiplayer it never changes
     * @param startPaused whether a solo world starts paused (multiplayer worlds never do)
     * @param password    the password players must give, or empty for none
     * @param startDay    the day to fast-forward to before accepting anyone (to resume a saved view)
     */
    public record Options(WorldGenConfig world, Mode mode, Speed speed, boolean startPaused, String password, long startDay) {

        public Options {
            if (mode == Mode.MULTIPLAYER && speed.isMax()) {
                throw new IllegalArgumentException("a multiplayer world needs a fixed speed of 1x, 2x or 5x");
            }
            if (startDay < 0) {
                throw new IllegalArgumentException("startDay must not be negative");
            }
            password = password == null ? "" : password;
        }

        /** A solo world: starts paused at 1x. */
        public static Options solo(WorldGenConfig world) {
            return new Options(world, Mode.SOLO, Speed.X1, true, "", 0);
        }

        /** A multiplayer world at a fixed speed, with an optional password. */
        public static Options multiplayer(WorldGenConfig world, Speed speed, String password) {
            return new Options(world, Mode.MULTIPLAYER, speed, false, password, 0);
        }
    }

    /**
     * Timing and size limits; tests shorten the times.
     *
     * @param snapshotIntervalMillis how often snapshots are offered to clients
     * @param pingIntervalMillis     how often clients are pinged
     * @param idleTimeoutMillis      a connection that sends nothing for this long is dropped
     * @param handshakeTimeoutMillis how long a new connection has to say hello and choose a nation
     * @param outboxCapacity         how many queued messages a client may fall behind by before it is dropped
     * @param maxConnections         the most connections at once, spectators included
     */
    public record Settings(
            long snapshotIntervalMillis,
            long pingIntervalMillis,
            long idleTimeoutMillis,
            long handshakeTimeoutMillis,
            int outboxCapacity,
            int maxConnections) {

        public static Settings defaults() {
            return new Settings(100, 5_000, 20_000, 10_000, 256, 32);
        }
    }

    /** Turns the bytes of a client's command into a {@link Command}. */
    @FunctionalInterface
    public interface CommandDecoder {

        /** Accepts nothing: M2.2 has no gameplay commands yet. */
        CommandDecoder NONE = (nation, sequence, type, payload) -> {
            throw new IllegalArgumentException("unknown command type " + type);
        };

        /**
         * The command for a type and payload. The nation and sequence come from the server (the
         * connection and the message), never from the payload. Throws {@link IllegalArgumentException}
         * with a reason a person can read if the type or payload is not valid.
         */
        Command decode(int nation, long sequence, int type, byte[] payload);
    }

    private final Options options;
    private final CommandDecoder decoder;
    private final Settings settings;
    private final CopyOnWriteArrayList<Connection> open = new CopyOnWriteArrayList<>();
    private final CopyOnWriteArrayList<Connection> joined = new CopyOnWriteArrayList<>();
    private volatile Consumer<String> log = line -> {};
    private volatile boolean closed;
    private World world;
    private SimulationRunner runner;
    private PlayerRegistry registry;
    private long worldFingerprint;
    private Thread broadcaster;

    public GameServer(Options options, CommandDecoder decoder, Settings settings) {
        this.options = options;
        this.decoder = decoder;
        this.settings = settings;
    }

    /** Where the server reports joins, leaves and refusals (one line each). Set it before {@link #start()}. */
    public void setLog(Consumer<String> log) {
        this.log = log;
    }

    /** Generates the world, fast-forwards it to the start day and starts the clock and the broadcaster. */
    public synchronized void start() {
        if (runner != null) {
            throw new IllegalStateException("already started");
        }
        world = WorldGenerator.generate(options.world());
        worldFingerprint = world.fingerprint();
        Simulation simulation = Simulation.create(world);
        SimulationRunner created = new SimulationRunner(simulation);
        created.advanceDays(options.startDay());
        created.setSpeed(options.speed());
        created.setPaused(options.mode() == Mode.SOLO && options.startPaused());
        List<NationInfo> nations = world.settlements().stream()
                .filter(settlement -> settlement.kind() == SettlementKind.FOUNDING)
                .map((Settlement settlement) -> new NationInfo(settlement.id(), settlement.name(), ""))
                .toList();
        registry = new PlayerRegistry(nations);
        created.start();
        runner = created;
        broadcaster = new Thread(this::broadcastLoop, "server-broadcaster");
        broadcaster.setDaemon(true);
        broadcaster.start();
    }

    public World world() {
        return world;
    }

    public Snapshot snapshot() {
        return runner.snapshot();
    }

    public Mode mode() {
        return options.mode();
    }

    /** How many connections are open now (including ones still saying hello). */
    public int connectionCount() {
        return open.size();
    }

    /** Takes over a new connection: it gets its own threads, and this method returns at once. */
    public void accept(Transport transport) {
        if (runner == null || closed) {
            transport.close();
            return;
        }
        Connection connection = new Connection(transport);
        open.add(connection);
        Thread thread = new Thread(connection::run, "server-connection");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        for (Connection connection : open) {
            connection.transport.close();
        }
        if (broadcaster != null) {
            broadcaster.interrupt();
            try {
                broadcaster.join(2_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (runner != null) {
            runner.stop();
        }
    }

    private Message.SnapshotMessage snapshotMessage(Snapshot snapshot, boolean paused, Speed speed) {
        return new Message.SnapshotMessage(snapshot, paused, speed);
    }

    private void broadcast(Message message) {
        for (Connection connection : joined) {
            if (!connection.outbox.offer(message)) {
                connection.drop("it fell too far behind");
            }
        }
    }

    private void broadcastLoop() {
        long lastPing = System.nanoTime();
        while (!closed) {
            try {
                Thread.sleep(settings.snapshotIntervalMillis());
            } catch (InterruptedException e) {
                return;
            }
            Snapshot snapshot = runner.snapshot();
            boolean paused = runner.isPaused();
            Speed speed = runner.speed();
            for (Connection connection : joined) {
                connection.offerSnapshotIfChanged(snapshot, paused, speed);
            }
            long now = System.nanoTime();
            if ((now - lastPing) / 1_000_000 >= settings.pingIntervalMillis()) {
                lastPing = now;
                broadcast(new Message.Ping(now));
            }
        }
    }

    /** A reason to refuse a connection, shown to the person at the other end. */
    private static final class Refusal extends Exception {
        private static final long serialVersionUID = 1L;

        Refusal(String reason) {
            super(reason);
        }
    }

    private final class Connection {
        final Transport transport;
        final Outbox outbox = new Outbox(settings.outboxCapacity());
        private String name;
        private boolean registered;
        private int nation = Protocol.SPECTATOR;
        private long lastDay = -1;
        private boolean lastPaused;
        private Speed lastSpeed;

        Connection(Transport transport) {
            this.transport = transport;
        }

        void drop(String why) {
            log.accept("dropping " + describe() + ": " + why);
            transport.close();
        }

        private String describe() {
            return name == null ? transport.describe() : name + " (" + transport.describe() + ")";
        }

        void offerSnapshotIfChanged(Snapshot snapshot, boolean paused, Speed speed) {
            if (snapshot.day() != lastDay || paused != lastPaused || speed != lastSpeed) {
                lastDay = snapshot.day();
                lastPaused = paused;
                lastSpeed = speed;
                outbox.offerSnapshot(snapshotMessage(snapshot, paused, speed));
            }
        }

        void run() {
            String ending = "disconnected";
            try {
                if (open.size() > settings.maxConnections()) {
                    throw new Refusal("the server is full");
                }
                handshake();
                serve();
            } catch (Refusal refusal) {
                ending = "refused: " + refusal.getMessage();
                try {
                    transport.send(new Message.Rejected(refusal.getMessage()));
                } catch (IOException ignored) {
                    // the client is already gone
                }
            } catch (SocketTimeoutException e) {
                ending = "no message in time";
            } catch (EOFException e) {
                ending = "disconnected";
            } catch (ProtocolException e) {
                ending = "bad message: " + e.getMessage();
            } catch (IOException e) {
                ending = String.valueOf(e.getMessage());
            } catch (RuntimeException e) {
                ending = "internal error: " + e;
            } finally {
                finish(ending);
            }
        }

        private void handshake() throws IOException, Refusal {
            Message first = transport.receive(settings.handshakeTimeoutMillis());
            if (!(first instanceof Message.Hello hello)) {
                throw new Refusal("the first message must be a hello");
            }
            if (hello.protocolVersion() != Protocol.VERSION) {
                throw new Refusal("this server speaks protocol version " + Protocol.VERSION + " but your game speaks "
                        + hello.protocolVersion() + "; use the same version of the game");
            }
            String problem = PlayerRegistry.problemWithName(hello.playerName());
            if (problem != null) {
                throw new Refusal(problem);
            }
            if (!options.password().isEmpty() && !options.password().equals(hello.password())) {
                throw new Refusal("wrong password");
            }
            String taken = registry.connect(hello.playerName());
            if (taken != null) {
                throw new Refusal(taken);
            }
            name = hello.playerName();
            registered = true;
            transport.send(new Message.Welcome(
                    options.world(), worldFingerprint, options.mode(), runner.speed(), runner.snapshot().day(), registry.nations()));
            Message choice = transport.receive(settings.handshakeTimeoutMillis());
            if (!(choice instanceof Message.ChooseNation chosen)) {
                throw new Refusal("expected a choice of nation after the welcome");
            }
            PlayerRegistry.Choice result = registry.choose(name, chosen.nation());
            if (!result.ok()) {
                throw new Refusal(result.reason());
            }
            nation = result.nation();
        }

        private void serve() throws IOException {
            Thread writer = new Thread(this::writeLoop, "server-writer");
            writer.setDaemon(true);
            writer.start();
            outbox.offer(new Message.Joined(nation));
            outbox.offerSnapshot(snapshotMessage(runner.snapshot(), runner.isPaused(), runner.speed()));
            joined.add(this);
            log.accept(describe() + " joined as " + (nation == Protocol.SPECTATOR ? "a spectator" : "nation " + nation));
            broadcast(new Message.Players(registry.players()));
            while (!closed) {
                handle(transport.receive(settings.idleTimeoutMillis()));
            }
        }

        private void writeLoop() {
            try {
                Message message;
                while ((message = outbox.take()) != null) {
                    transport.send(message);
                }
            } catch (IOException e) {
                transport.close();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        private void handle(Message message) throws IOException {
            switch (message) {
                case Message.Ping ping -> reply(new Message.Pong(ping.token()));
                case Message.Pong ignored -> { }
                case Message.Chat chat -> {
                    String text = chat.text().strip();
                    if (!text.isEmpty()) {
                        broadcast(new Message.Chat(name, text));
                    }
                }
                case Message.ClockMessage clock -> reply(applyClock(clock));
                case Message.CommandMessage command -> reply(submit(command));
                default -> throw new ProtocolException("unexpected " + message.getClass().getSimpleName() + " from a joined client");
            }
        }

        private void reply(Message message) {
            if (!outbox.offer(message)) {
                drop("it fell too far behind");
            }
        }

        private Message applyClock(Message.ClockMessage clock) {
            if (options.mode() != Mode.SOLO) {
                return new Message.CommandResult(clock.sequence(), false, "the clock is fixed in a multiplayer world");
            }
            switch (clock.action()) {
                case PAUSE -> runner.setPaused(true);
                case RESUME -> runner.setPaused(false);
                case SET_SPEED -> {
                    runner.setSpeed(clock.speed());
                    runner.setPaused(false);
                }
                default -> throw new IllegalStateException("unhandled " + ClockAction.class.getSimpleName());
            }
            return new Message.CommandResult(clock.sequence(), true, "");
        }

        private Message submit(Message.CommandMessage message) {
            if (nation == Protocol.SPECTATOR) {
                return new Message.CommandResult(message.sequence(), false, "spectators cannot give commands");
            }
            try {
                Command command = decoder.decode(nation, message.sequence(), message.type(), message.payload());
                runner.submit(command);
                return new Message.CommandResult(message.sequence(), true, "");
            } catch (IllegalArgumentException e) {
                return new Message.CommandResult(message.sequence(), false, String.valueOf(e.getMessage()));
            }
        }

        private void finish(String ending) {
            boolean wasJoined = joined.remove(this);
            outbox.close();
            transport.close();
            open.remove(this);
            if (registered) {
                registry.disconnect(name);
            }
            log.accept(describe() + " " + ending);
            if (wasJoined) {
                broadcast(new Message.Players(registry.players()));
            }
        }
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:test`

Expected: `BUILD SUCCESSFUL`; the `GameServerTest`, `OutboxTest` and `PlayerRegistryTest` tests `PASSED`.

Run the server tests four more times, because they use threads and must not be flaky: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:cleanTest :server:test` (repeat it four times).

Expected: `BUILD SUCCESSFUL` every time.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 412 tests `PASSED` in total (388 before this task), no compiler warnings.

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add server
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add GameServer: handshake, nation slots, clock modes, commands and snapshots"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 6: The game client

**Files:**
- Create: `net/src/main/java/worldsim/net/GameClient.java`, `net/src/main/java/worldsim/net/RejectedException.java`
- Test: `net/src/test/java/worldsim/net/GameClientTest.java`, `server/src/test/java/worldsim/server/EndToEndTest.java`

**Interfaces:**
- Consumes: `Transport`, `Message`, `Protocol`, `Mode` (net); `WorldGenerator`, `World.fingerprint()` (M1); `Snapshot`, `Speed` (core). The end-to-end test also uses `GameServer` (Task 5).
- Produces: `final class GameClient implements AutoCloseable`. Joining: `static GameClient connect(Transport, String playerName, String password, int nationChoice) throws IOException`, the same with a `Timeouts` (`record Timeouts(long handshakeMillis, long idleMillis)`, `Timeouts.defaults()`) and with a prebuilt `World` (used only when its fingerprint equals the server's). `nationChoice` is a nation number, `Protocol.SPECTATOR` or `GameClient.FIRST_FREE` (-2). On any failure the transport is closed and an `IOException` says why (`RejectedException extends IOException` when the server refused, with the server's reason). Reading: `World world()`, `Snapshot snapshot()` (the latest), `boolean isPaused()`, `Speed speed()`, `Mode mode()`, `int nation()` (`Protocol.SPECTATOR` when watching), `List<NationInfo> nations()`, `List<PlayerInfo> players()`, `boolean isConnected()`, `String disconnectReason()` (empty while connected), `List<Message.Chat> drainChat()`, `List<Message.CommandResult> drainResults()`. Acting: `long sendCommand(int type, byte[] payload)` (returns the sequence number), `void sendChat(String)`, `void pause()`, `void resume()`, `void setSpeed(Speed)`, `void close()`. After the server goes away the calls do not throw; `isConnected()` is false and `disconnectReason()` says why.

- [ ] **Step 1: Write the failing tests**

`GameClientTest` runs a scripted server on an in-memory transport (the handshake in every order it can go wrong, a different world, silence and hang-ups, the latest snapshot being kept, commands and chat leaving with growing sequence numbers). `EndToEndTest` runs the real `GameServer` and real clients: a solo player sees exactly the simulation that is stepped directly, two players see each other, chat, leave and come back to their nation, a multiplayer world advances and refuses the clock, a spectator watches, and a client is told when the server stops.

**net/src/test/java/worldsim/net/GameClientTest.java**

```java
package worldsim.net;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.EOFException;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

/** Tests the client against a server played by the test itself, so every message is scripted. */
class GameClientTest {

    private static final WorldGenConfig CONFIG = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);
    private static final long FINGERPRINT = WorldGenerator.generate(CONFIG).fingerprint();
    private static final GameClient.Timeouts QUICK = new GameClient.Timeouts(1500, 5000);

    private ExecutorService executor;
    private InMemoryTransport.Pair pair;
    private Transport server;

    @BeforeEach
    void setUp() {
        executor = Executors.newCachedThreadPool();
        pair = InMemoryTransport.pair("client", "server");
        server = pair.second();
    }

    @AfterEach
    void tearDown() {
        pair.first().close();
        pair.second().close();
        executor.shutdownNow();
    }

    private static Snapshot snapshotOf(long day) {
        return new Snapshot(day, List.of(new CampSnapshot(0, "Varnis", 3, 50, 12, 0.7, 0.6, 100, 1, 0, 0)));
    }

    private static Message.SnapshotMessage snapshotMessage(long day) {
        return new Message.SnapshotMessage(snapshotOf(day), false, Speed.X2);
    }

    private static Message.Welcome welcome(long fingerprint, NationInfo... nations) {
        return new Message.Welcome(CONFIG, fingerprint, Mode.MULTIPLAYER, Speed.X2, 5, List.of(nations));
    }

    private Future<GameClient> connecting(String name, int choice) {
        return executor.submit(() -> GameClient.connect(pair.first(), name, "pw", choice, QUICK));
    }

    private GameClient finishHandshake(Future<GameClient> future, Message.Welcome welcome, int joinedNation) throws Exception {
        Message hello = server.receive(5000);
        assertThat(hello).isEqualTo(new Message.Hello(Protocol.VERSION, "Ada", "pw"));
        server.send(welcome);
        assertThat(server.receive(5000)).isEqualTo(new Message.ChooseNation(joinedNation));
        server.send(new Message.Joined(joinedNation));
        server.send(snapshotMessage(5));
        return future.get(5, TimeUnit.SECONDS);
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(5);
        }
    }

    private static final NationInfo FREE0 = new NationInfo(0, "Varnis", "");
    private static final NationInfo FREE1 = new NationInfo(1, "Eastmoor", "");

    @Test
    void joiningRebuildsTheSameWorldTakesTheChosenNationAndWaitsForTheFirstSnapshot() throws Exception {
        Future<GameClient> future = connecting("Ada", 1);
        GameClient client = finishHandshake(future, welcome(FINGERPRINT, FREE0, FREE1), 1);
        assertThat(client.world().fingerprint()).isEqualTo(FINGERPRINT);
        assertThat(client.nation()).isEqualTo(1);
        assertThat(client.mode()).isEqualTo(Mode.MULTIPLAYER);
        assertThat(client.snapshot()).isEqualTo(snapshotOf(5));
        assertThat(client.speed()).isEqualTo(Speed.X2);
        assertThat(client.isPaused()).isFalse();
        assertThat(client.nations()).containsExactly(FREE0, FREE1);
        assertThat(client.isConnected()).isTrue();
        client.close();
    }

    @Test
    void theChoiceSentIsTheOneAskedForOrTheFirstFreeOrTheOneAlreadyHeld() throws Exception {
        // first free: nation 0 is led by someone else, so nation 1 is chosen
        Future<GameClient> future = connecting("Ada", GameClient.FIRST_FREE);
        server.receive(5000);
        server.send(welcome(FINGERPRINT, new NationInfo(0, "Varnis", "Zed"), FREE1));
        assertThat(server.receive(5000)).isEqualTo(new Message.ChooseNation(1));
        server.send(new Message.Joined(1));
        server.send(snapshotMessage(1));
        future.get(5, TimeUnit.SECONDS).close();
    }

    @Test
    void aNameThatAlreadyLeadsANationAsksForItAndWithNoFreeNationTheClientSpectates() throws Exception {
        Future<GameClient> mine = connecting("Ada", GameClient.FIRST_FREE);
        server.receive(5000);
        server.send(welcome(FINGERPRINT, FREE0, new NationInfo(1, "Eastmoor", "Ada")));
        assertThat(server.receive(5000)).isEqualTo(new Message.ChooseNation(1));
        server.send(new Message.Joined(1));
        server.send(snapshotMessage(1));
        mine.get(5, TimeUnit.SECONDS).close();

        pair = InMemoryTransport.pair("client", "server");
        server = pair.second();
        Future<GameClient> none = connecting("Bo", GameClient.FIRST_FREE);
        server.receive(5000);
        server.send(welcome(FINGERPRINT, new NationInfo(0, "Varnis", "Ada"), new NationInfo(1, "Eastmoor", "Cy")));
        assertThat(server.receive(5000)).isEqualTo(new Message.ChooseNation(Protocol.SPECTATOR));
        server.send(new Message.Joined(Protocol.SPECTATOR));
        server.send(snapshotMessage(1));
        GameClient watcher = none.get(5, TimeUnit.SECONDS);
        assertThat(watcher.nation()).isEqualTo(Protocol.SPECTATOR);
        watcher.close();
    }

    @Test
    void aRefusalAtHelloOrAtTheNationChoiceSurfacesItsReason() throws Exception {
        Future<GameClient> atHello = connecting("Ada", 0);
        server.receive(5000);
        server.send(new Message.Rejected("wrong password"));
        assertThatThrownBy(() -> atHello.get(5, TimeUnit.SECONDS))
                .hasCauseInstanceOf(RejectedException.class)
                .hasRootCauseMessage("wrong password");

        pair = InMemoryTransport.pair("client", "server");
        server = pair.second();
        Future<GameClient> atChoice = connecting("Ada", 0);
        server.receive(5000);
        server.send(welcome(FINGERPRINT, FREE0, FREE1));
        server.receive(5000);
        server.send(new Message.Rejected("Varnis is already led by Zed"));
        assertThatThrownBy(() -> atChoice.get(5, TimeUnit.SECONDS))
                .hasCauseInstanceOf(RejectedException.class)
                .hasRootCauseMessage("Varnis is already led by Zed");
        assertThat(pair.first().isOpen()).as("a failed join closes the transport").isFalse();
    }

    @Test
    void aWorldThatDoesNotMatchTheServersFingerprintIsRefusedWithAClearMessage() throws Exception {
        Future<GameClient> future = connecting("Ada", 0);
        server.receive(5000);
        server.send(welcome(FINGERPRINT + 1, FREE0, FREE1));
        assertThatThrownBy(() -> future.get(5, TimeUnit.SECONDS))
                .hasCauseInstanceOf(IOException.class)
                .hasRootCauseMessage("this copy of the game builds a different world than the server's; use the same version of the game as the server");
        assertThat(pair.first().isOpen()).isFalse();
    }

    @Test
    void aWorldBuiltBeforehandIsUsedIfItsFingerprintMatchesAndRefusedIfItDoesNot() throws Exception {
        World prebuilt = WorldGenerator.generate(CONFIG);
        Future<GameClient> matching = executor.submit(() -> GameClient.connect(pair.first(), "Ada", "pw", 0, QUICK, prebuilt));
        GameClient client = finishHandshake(matching, welcome(FINGERPRINT, FREE0, FREE1), 0);
        assertThat(client.world()).isSameAs(prebuilt);
        client.close();

        pair = InMemoryTransport.pair("client", "server");
        server = pair.second();
        World other = WorldGenerator.generate(new WorldGenConfig(4, 60, 40, 0.40, 10, 2, 0));
        Future<GameClient> wrong = executor.submit(() -> GameClient.connect(pair.first(), "Ada", "pw", 0, QUICK, other));
        server.receive(5000);
        server.send(welcome(FINGERPRINT, FREE0, FREE1));
        assertThatThrownBy(() -> wrong.get(5, TimeUnit.SECONDS))
                .hasCauseInstanceOf(IOException.class)
                .hasRootCauseMessage("this copy of the game builds a different world than the server's; use the same version of the game as the server");
    }

    @Test
    void aServerThatSaysNothingOrHangsUpMidwayFailsTheJoinInsteadOfHanging() throws Exception {
        Future<GameClient> silent = connecting("Ada", 0);
        server.receive(5000);
        assertThatThrownBy(() -> silent.get(10, TimeUnit.SECONDS)).hasCauseInstanceOf(SocketTimeoutException.class);

        pair = InMemoryTransport.pair("client", "server");
        server = pair.second();
        Future<GameClient> hangsUp = connecting("Ada", 0);
        server.receive(5000);
        server.close();
        assertThatThrownBy(() -> hangsUp.get(5, TimeUnit.SECONDS)).hasCauseInstanceOf(EOFException.class);
    }

    @Test
    void aServerThatSendsTheWrongMessageIsRefused() throws Exception {
        Future<GameClient> future = connecting("Ada", 0);
        server.receive(5000);
        server.send(new Message.Pong(1));
        assertThatThrownBy(() -> future.get(5, TimeUnit.SECONDS)).hasCauseInstanceOf(ProtocolException.class);
    }

    @Test
    void joiningFailsIfNoSnapshotFollowsTheJoin() throws Exception {
        Future<GameClient> future = connecting("Ada", 0);
        server.receive(5000);
        server.send(welcome(FINGERPRINT, FREE0, FREE1));
        server.receive(5000);
        server.send(new Message.Joined(0));
        assertThatThrownBy(() -> future.get(10, TimeUnit.SECONDS))
                .hasCauseInstanceOf(IOException.class)
                .hasRootCauseMessage("the server sent no snapshot of the world");
    }

    @Test
    void laterSnapshotsPlayersChatAndResultsAreKeptAndPingsAreAnswered() throws Exception {
        GameClient client = finishHandshake(connecting("Ada", 0), welcome(FINGERPRINT, FREE0, FREE1), 0);
        server.send(new Message.SnapshotMessage(snapshotOf(9), true, Speed.X1));
        waitUntil(() -> client.snapshot().day() == 9);
        assertThat(client.isPaused()).isTrue();
        assertThat(client.speed()).isEqualTo(Speed.X1);

        server.send(new Message.Players(List.of(new PlayerInfo("Ada", 0, true))));
        waitUntil(() -> client.players().size() == 1);
        assertThat(client.players()).containsExactly(new PlayerInfo("Ada", 0, true));

        server.send(new Message.Chat("Bo", "hi"));
        server.send(new Message.Chat("Bo", "there"));
        server.send(new Message.CommandResult(3, false, "nope"));
        waitUntil(() -> client.snapshot().day() == 9);
        Thread.sleep(100);
        assertThat(client.drainChat()).containsExactly(new Message.Chat("Bo", "hi"), new Message.Chat("Bo", "there"));
        assertThat(client.drainChat()).isEmpty();
        assertThat(client.drainResults()).containsExactly(new Message.CommandResult(3, false, "nope"));

        server.send(new Message.Ping(77));
        assertThat(server.receive(5000)).isEqualTo(new Message.Pong(77));
        client.close();
    }

    @Test
    void commandsChatAndClockRequestsAreSentWithGrowingSequenceNumbers() throws Exception {
        GameClient client = finishHandshake(connecting("Ada", 0), welcome(FINGERPRINT, FREE0, FREE1), 0);
        long first = client.sendCommand(4, new byte[] {9, 8});
        client.sendChat("hello");
        client.pause();
        client.resume();
        client.setSpeed(Speed.X5);
        assertThat(first).isEqualTo(1);
        assertThat(server.receive(5000)).isEqualTo(new Message.CommandMessage(1, 4, new byte[] {9, 8}));
        assertThat(server.receive(5000)).isEqualTo(new Message.Chat("", "hello"));
        assertThat(server.receive(5000)).isEqualTo(new Message.ClockMessage(2, ClockAction.PAUSE, Speed.X1));
        assertThat(server.receive(5000)).isEqualTo(new Message.ClockMessage(3, ClockAction.RESUME, Speed.X1));
        assertThat(server.receive(5000)).isEqualTo(new Message.ClockMessage(4, ClockAction.SET_SPEED, Speed.X5));
        client.close();
    }

    @Test
    void whenTheServerGoesAwayTheClientSaysSoAndLaterCallsDoNotThrow() throws Exception {
        GameClient client = finishHandshake(connecting("Ada", 0), welcome(FINGERPRINT, FREE0, FREE1), 0);
        server.close();
        waitUntil(() -> !client.isConnected());
        assertThat(client.disconnectReason()).isNotEmpty();
        client.sendChat("anyone?");
        client.pause();
        assertThat(client.sendCommand(1, new byte[0])).isPositive();
        assertThat(client.snapshot().day()).isEqualTo(5);
    }

    @Test
    void closingTheClientClosesTheTransport() throws Exception {
        GameClient client = finishHandshake(connecting("Ada", 0), welcome(FINGERPRINT, FREE0, FREE1), 0);
        client.close();
        assertThat(client.isConnected()).isFalse();
        assertThat(pair.first().isOpen()).isFalse();
    }
}
```

**server/src/test/java/worldsim/server/EndToEndTest.java**

```java
package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import worldsim.net.GameClient;
import worldsim.net.InMemoryTransport;
import worldsim.net.Message;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Mode;
import worldsim.net.Protocol;
import worldsim.sim.Command;
import worldsim.sim.Simulation;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

/** A real {@link GameServer} and real {@link GameClient}s joined by in-memory transports: no scripts. */
class EndToEndTest {

    private static final WorldGenConfig CONFIG = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);
    private static final GameServer.Settings FAST = new GameServer.Settings(20, 200, 5_000, 2_000, 64, 32);

    private record NoteCommand(int nation, long sequence, List<String> sink) implements Command {
        @Override
        public void apply(Simulation simulation) {
            sink.add("nation=" + nation + " sequence=" + sequence);
        }
    }

    private final List<String> applied = new CopyOnWriteArrayList<>();
    private final List<GameClient> clients = new CopyOnWriteArrayList<>();
    private GameServer server;

    private GameClient join(String name, int choice) throws IOException {
        InMemoryTransport.Pair pair = InMemoryTransport.pair(name, "server");
        server.accept(pair.second());
        GameClient client = GameClient.connect(pair.first(), name, "", choice);
        clients.add(client);
        return client;
    }

    private void startServer(GameServer.Options options) {
        server = new GameServer(
                options,
                (nation, sequence, type, payload) -> {
                    if (type != 1) {
                        throw new IllegalArgumentException("unknown command type " + type);
                    }
                    return new NoteCommand(nation, sequence, applied);
                },
                FAST);
        server.start();
    }

    @AfterEach
    void stop() {
        clients.forEach(GameClient::close);
        if (server != null) {
            server.close();
        }
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(10);
        }
    }

    @Test
    void aSoloPlayerRunsTheClockThroughTheServerAndSeesTheSameSimulationAsOneSteppedDirectly() throws Exception {
        startServer(GameServer.Options.solo(CONFIG));
        GameClient client = join("Ada", GameClient.FIRST_FREE);
        assertThat(client.mode()).isEqualTo(Mode.SOLO);
        assertThat(client.nation()).isZero();
        assertThat(client.world().fingerprint()).isEqualTo(WorldGenerator.generate(CONFIG).fingerprint());
        assertThat(client.isPaused()).isTrue();

        client.setSpeed(Speed.MAX);
        waitUntil(() -> client.snapshot().day() >= 60);
        client.pause();
        waitUntil(client::isPaused);
        Thread.sleep(150);
        Snapshot seen = client.snapshot();
        Simulation direct = Simulation.create(WorldGenerator.generate(CONFIG));
        direct.runDays((int) seen.day());
        assertThat(seen).isEqualTo(Snapshot.of(direct));
    }

    @Test
    void twoPlayersSeeEachOtherChatAndLeaveAndComeBackToTheirNation() throws Exception {
        startServer(GameServer.Options.multiplayer(CONFIG, Speed.X5, ""));
        GameClient ada = join("Ada", GameClient.FIRST_FREE);
        GameClient bo = join("Bo", GameClient.FIRST_FREE);
        assertThat(ada.nation()).isZero();
        assertThat(bo.nation()).isEqualTo(1);
        waitUntil(() -> ada.players().size() == 2 && bo.players().size() == 2);
        assertThat(ada.players()).containsExactly(new PlayerInfo("Ada", 0, true), new PlayerInfo("Bo", 1, true));

        ada.sendChat("hello");
        waitUntil(() -> !bo.drainChat().isEmpty());

        bo.close();
        waitUntil(() -> ada.players().stream().anyMatch(player -> player.name().equals("Bo") && !player.connected()));
        GameClient back = join("Bo", GameClient.FIRST_FREE);
        assertThat(back.nation()).isEqualTo(1);
        waitUntil(() -> ada.players().stream().allMatch(PlayerInfo::connected));
    }

    @Test
    void aMultiplayerWorldAdvancesForEveryoneAndRefusesTheClock() throws Exception {
        startServer(GameServer.Options.multiplayer(CONFIG, Speed.X5, ""));
        GameClient ada = join("Ada", 0);
        long start = ada.snapshot().day();
        waitUntil(() -> ada.snapshot().day() > start + 3);
        assertThat(ada.isPaused()).isFalse();
        assertThat(ada.speed()).isEqualTo(Speed.X5);
        ada.pause();
        waitUntil(() -> !ada.drainResults().isEmpty());
        long after = ada.snapshot().day();
        waitUntil(() -> ada.snapshot().day() > after);
    }

    @Test
    void aSpectatorWatchesAndAPlayerCommandReachesTheSimulationWithItsNation() throws Exception {
        startServer(GameServer.Options.multiplayer(CONFIG, Speed.X5, ""));
        GameClient ada = join("Ada", 1);
        GameClient watcher = join("Wanda", Protocol.SPECTATOR);
        assertThat(watcher.nation()).isEqualTo(Protocol.SPECTATOR);

        long sequence = ada.sendCommand(1, new byte[0]);
        waitUntil(() -> applied.size() == 1);
        assertThat(applied.get(0)).isEqualTo("nation=1 sequence=" + sequence);
        assertThat(ada.drainResults()).containsExactly(new Message.CommandResult(sequence, true, ""));

        watcher.sendCommand(1, new byte[0]);
        waitUntil(() -> !watcher.drainResults().isEmpty());
        assertThat(applied).hasSize(1);
    }

    @Test
    void aClientIsToldWhenTheServerStops() throws Exception {
        startServer(GameServer.Options.multiplayer(CONFIG, Speed.X5, ""));
        GameClient ada = join("Ada", 0);
        server.close();
        waitUntil(() -> !ada.isConnected());
        assertThat(ada.disconnectReason()).isNotEmpty();
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :net:test --tests 'worldsim.net.GameClientTest'`

Expected: FAIL at `:net:compileTestJava` with `cannot find symbol` for `GameClient` and `RejectedException`.

- [ ] **Step 3: Implement**

**net/src/main/java/worldsim/net/RejectedException.java**

```java
package worldsim.net;

import java.io.IOException;

/** The server refused the client; {@link #getMessage()} is a reason a person can read. */
public final class RejectedException extends IOException {

    private static final long serialVersionUID = 1L;

    public RejectedException(String reason) {
        super(reason);
    }
}
```

**net/src/main/java/worldsim/net/GameClient.java**

```java
package worldsim.net;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.World;
import worldsim.world.gen.WorldGenerator;

/**
 * One player's connection to a {@code GameServer}, whether it is in this process or far away.
 * {@link #connect} performs the handshake, rebuilds the world from the server's config and checks it
 * is the same world; after that a reader thread keeps the latest snapshot and the player list up to
 * date. The window reads from here and never from simulation state. Methods that send never throw:
 * a broken connection shows up as {@link #isConnected()} turning false.
 */
public final class GameClient implements AutoCloseable {

    /** Pass as the nation choice to take the nation this name already leads, else the first free one, else spectate. */
    public static final int FIRST_FREE = -2;

    private static final int KEPT_MESSAGES = 500;

    /**
     * Waiting limits.
     *
     * @param handshakeMillis how long each step of joining may take
     * @param idleMillis      how long the server may be silent before the connection is given up on
     */
    public record Timeouts(long handshakeMillis, long idleMillis) {

        public static Timeouts defaults() {
            return new Timeouts(10_000, 30_000);
        }
    }

    private final Transport transport;
    private final World world;
    private final Message.Welcome welcome;
    private final int nation;
    private final Timeouts timeouts;
    private final AtomicLong sequence = new AtomicLong(1);
    private final CountDownLatch firstSnapshot = new CountDownLatch(1);
    private final ArrayDeque<Message.Chat> chat = new ArrayDeque<>();
    private final ArrayDeque<Message.CommandResult> results = new ArrayDeque<>();
    private volatile Message.SnapshotMessage latest;
    private volatile List<PlayerInfo> players = List.of();
    private volatile boolean connected = true;
    private volatile String disconnectReason = "";

    private GameClient(Transport transport, World world, Message.Welcome welcome, int nation, Timeouts timeouts) {
        this.transport = transport;
        this.world = world;
        this.welcome = welcome;
        this.nation = nation;
        this.timeouts = timeouts;
    }

    /** Joins with the default timeouts; see {@link #connect(Transport, String, String, int, Timeouts)}. */
    public static GameClient connect(Transport transport, String playerName, String password, int nationChoice)
            throws IOException {
        return connect(transport, playerName, password, nationChoice, Timeouts.defaults());
    }

    /**
     * Joins a server over an open transport. On any failure the transport is closed and an
     * {@link IOException} says why ({@link RejectedException} when the server refused).
     *
     * @param nationChoice a nation number, {@link Protocol#SPECTATOR}, or {@link #FIRST_FREE}
     */
    public static GameClient connect(
            Transport transport, String playerName, String password, int nationChoice, Timeouts timeouts)
            throws IOException {
        return connect(transport, playerName, password, nationChoice, timeouts, null);
    }

    /**
     * As {@link #connect(Transport, String, String, int, Timeouts)}, but a client in the same
     * process as the server may pass the server's own world instead of generating it again. It is
     * used only if its fingerprint is the one the server announces.
     */
    public static GameClient connect(
            Transport transport, String playerName, String password, int nationChoice, Timeouts timeouts, World prebuilt)
            throws IOException {
        try {
            transport.send(new Message.Hello(Protocol.VERSION, playerName, password));
            Message.Welcome welcome = expectWelcome(transport.receive(timeouts.handshakeMillis()));
            World world = prebuilt != null ? prebuilt : WorldGenerator.generate(welcome.config());
            if (world.fingerprint() != welcome.worldFingerprint()) {
                throw new IOException("this copy of the game builds a different world than the server's; "
                        + "use the same version of the game as the server");
            }
            transport.send(new Message.ChooseNation(pick(welcome, playerName, nationChoice)));
            Message answer = transport.receive(timeouts.handshakeMillis());
            if (answer instanceof Message.Rejected rejected) {
                throw new RejectedException(rejected.reason());
            }
            if (!(answer instanceof Message.Joined joined)) {
                throw new ProtocolException("expected the server to confirm the nation");
            }
            GameClient client = new GameClient(transport, world, welcome, joined.nation(), timeouts);
            client.startReader();
            if (!client.firstSnapshot.await(timeouts.handshakeMillis(), TimeUnit.MILLISECONDS)) {
                throw new IOException("the server sent no snapshot of the world");
            }
            return client;
        } catch (IOException | RuntimeException | InterruptedException e) {
            transport.close();
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted while joining");
            }
            if (e instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw (IOException) e;
        }
    }

    private static Message.Welcome expectWelcome(Message message) throws IOException {
        if (message instanceof Message.Rejected rejected) {
            throw new RejectedException(rejected.reason());
        }
        if (message instanceof Message.Welcome welcome) {
            return welcome;
        }
        throw new ProtocolException("expected a welcome from the server");
    }

    private static int pick(Message.Welcome welcome, String playerName, int choice) {
        if (choice != FIRST_FREE) {
            return choice;
        }
        for (NationInfo nation : welcome.nations()) {
            if (nation.holder().equals(playerName)) {
                return nation.nation();
            }
        }
        for (NationInfo nation : welcome.nations()) {
            if (nation.holder().isEmpty()) {
                return nation.nation();
            }
        }
        return Protocol.SPECTATOR;
    }

    private void startReader() {
        Thread reader = new Thread(this::readLoop, "game-client-reader");
        reader.setDaemon(true);
        reader.start();
    }

    private void readLoop() {
        try {
            while (connected) {
                handle(transport.receive(timeouts.idleMillis()));
            }
        } catch (IOException e) {
            disconnect(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private void handle(Message message) {
        switch (message) {
            case Message.SnapshotMessage snapshot -> {
                latest = snapshot;
                firstSnapshot.countDown();
            }
            case Message.Players list -> players = list.players();
            case Message.Chat line -> keep(chat, line);
            case Message.CommandResult result -> keep(results, result);
            case Message.Ping ping -> send(new Message.Pong(ping.token()));
            case Message.Rejected rejected -> disconnect(rejected.reason());
            default -> { }
        }
    }

    private static <T> void keep(ArrayDeque<T> queue, T item) {
        synchronized (queue) {
            if (queue.size() >= KEPT_MESSAGES) {
                queue.poll();
            }
            queue.add(item);
        }
    }

    private static <T> List<T> drain(ArrayDeque<T> queue) {
        synchronized (queue) {
            List<T> taken = new ArrayList<>(queue);
            queue.clear();
            return taken;
        }
    }

    private void disconnect(String reason) {
        if (connected) {
            disconnectReason = reason;
            connected = false;
        }
        transport.close();
    }

    private void send(Message message) {
        if (!connected) {
            return;
        }
        try {
            transport.send(message);
        } catch (IOException e) {
            disconnect(e.getMessage() == null ? "the connection broke" : e.getMessage());
        }
    }

    // ---- what the window reads

    /** The world, rebuilt locally from the server's config; the same for every player. */
    public World world() {
        return world;
    }

    /** The newest snapshot the server sent. */
    public Snapshot snapshot() {
        return latest.snapshot();
    }

    /** Whether the server's clock is paused (always false in a multiplayer world). */
    public boolean isPaused() {
        return latest.paused();
    }

    /** The speed the server's clock runs at. */
    public Speed speed() {
        return latest.speed();
    }

    public Mode mode() {
        return welcome.mode();
    }

    /** The nation this player leads, or {@link Protocol#SPECTATOR}. */
    public int nation() {
        return nation;
    }

    /** The founding nations as they were when this player joined. */
    public List<NationInfo> nations() {
        return welcome.nations();
    }

    /** Who is in the world now. */
    public List<PlayerInfo> players() {
        return players;
    }

    public boolean isConnected() {
        return connected;
    }

    /** Why the connection ended, or an empty string while it is up. */
    public String disconnectReason() {
        return disconnectReason;
    }

    /** Chat lines received since the last call. */
    public List<Message.Chat> drainChat() {
        return drain(chat);
    }

    /** Answers to commands and clock requests received since the last call. */
    public List<Message.CommandResult> drainResults() {
        return drain(results);
    }

    // ---- what the window asks for

    /** Sends a command; returns its sequence number, which the matching {@link Message.CommandResult} carries. */
    public long sendCommand(int type, byte[] payload) {
        long number = sequence.getAndIncrement();
        send(new Message.CommandMessage(number, type, payload));
        return number;
    }

    public void sendChat(String text) {
        send(new Message.Chat("", text));
    }

    /** Solo worlds only; a multiplayer server answers with a refusal. */
    public void pause() {
        send(new Message.ClockMessage(sequence.getAndIncrement(), ClockAction.PAUSE, Speed.X1));
    }

    public void resume() {
        send(new Message.ClockMessage(sequence.getAndIncrement(), ClockAction.RESUME, Speed.X1));
    }

    /** Sets the speed and resumes. */
    public void setSpeed(Speed speed) {
        send(new Message.ClockMessage(sequence.getAndIncrement(), ClockAction.SET_SPEED, speed));
    }

    @Override
    public void close() {
        connected = false;
        transport.close();
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :net:test :server:test`

Expected: `BUILD SUCCESSFUL`; the `GameClientTest` and `EndToEndTest` tests `PASSED` with everything before them.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 430 tests `PASSED` in total (412 before this task), no compiler warnings.

- [ ] **Step 5: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add net server
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add GameClient and test it against the real server"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 7: The dedicated server

**Files:**
- Modify: `server/build.gradle` (adds the `application` plugin and the main class)
- Create: `server/src/main/java/worldsim/server/ServerOptions.java`, `server/src/main/java/worldsim/server/DedicatedServer.java`, `server/src/main/java/worldsim/server/ServerMain.java`
- Test: `server/src/test/java/worldsim/server/ServerOptionsTest.java`, `server/src/test/java/worldsim/server/DedicatedServerTcpTest.java`

**Interfaces:**
- Consumes: `GameServer`, `GameServer.Options.multiplayer`, `GameServer.CommandDecoder.NONE`, `GameServer.Settings.defaults()` (Task 5); `TcpAcceptor`, `TcpTransport`, `GameClient` (net).
- Produces: `record ServerOptions(WorldGenConfig config, int port, Speed speed, String password, boolean help)` with `static ServerOptions parse(String[] args)` (throws `IllegalArgumentException` with a readable message) and `static String usage()`; options `--seed <n>`, `--port <n>` (default 47200; 0 picks a free port), `--speed <1|2|5>` (default 1), `--password <text>`, `--help`. `final class DedicatedServer implements AutoCloseable` with `static DedicatedServer start(ServerOptions, Consumer<String> log) throws IOException`, `static DedicatedServer start(GameServer.Options, int port, Consumer<String> log) throws IOException` (what the hosting window uses in Task 9), `int port()`, `GameServer server()` and `close()`. `ServerMain.main` prints usage for `--help` or a bad option (exit code 2), logs joins, leaves and refusals with the time, and stops on Ctrl-C.

- [ ] **Step 1: Make `server` an application**

`server` keeps `java-library` (so `game` can depend on it) and adds `application` so that `:server:run` and `:server:installDist` work.

**server/build.gradle**

```groovy
plugins {
    id 'application'
    id 'java-library'
}

description = 'The game server: owns the simulation, the player slots and the clock. Runs in the game app or on its own.'

dependencies {
    api project(':core')
    api project(':net')
}

application {
    mainClass = 'worldsim.server.ServerMain'
}
```

- [ ] **Step 2: Write the failing tests**

`ServerOptionsTest` needs no sockets. `DedicatedServerTcpTest` starts a real server on a free port and joins with real `TcpTransport`s: a client sees the world advance, a wrong password is refused with its reason, two clients see each other and a dropped socket frees the connection but keeps the nation, junk bytes drop only that connection, and closing stops accepting.

**server/src/test/java/worldsim/server/ServerOptionsTest.java**

```java
package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import worldsim.net.Protocol;
import worldsim.sim.Speed;

class ServerOptionsTest {

    @Test
    void theDefaultsAreSeedOneTheDefaultPortAndOneDayPerSecondWithNoPassword() {
        ServerOptions options = ServerOptions.parse(new String[0]);
        assertThat(options.config().seed()).isEqualTo(1);
        assertThat(options.port()).isEqualTo(Protocol.DEFAULT_PORT);
        assertThat(options.speed()).isEqualTo(Speed.X1);
        assertThat(options.password()).isEmpty();
        assertThat(options.help()).isFalse();
    }

    @Test
    void everyOptionIsRead() {
        ServerOptions options = ServerOptions.parse(new String[] {"--seed", "42", "--port", "5000", "--speed", "5", "--password", "pw"});
        assertThat(options.config().seed()).isEqualTo(42);
        assertThat(options.port()).isEqualTo(5000);
        assertThat(options.speed()).isEqualTo(Speed.X5);
        assertThat(options.password()).isEqualTo("pw");
        assertThat(ServerOptions.parse(new String[] {"--speed", "2"}).speed()).isEqualTo(Speed.X2);
        assertThat(ServerOptions.parse(new String[] {"--port", "0"}).port()).isZero();
    }

    @Test
    void helpIsRecognised() {
        assertThat(ServerOptions.parse(new String[] {"--help"}).help()).isTrue();
        assertThat(ServerOptions.usage()).contains("--seed", "--port", "--speed", "--password", "47200");
    }

    @Test
    void badInputGivesAReadableMessage() {
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--speed", "9"})).hasMessage("--speed must be 1, 2 or 5, got '9'");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--speed", "max"})).hasMessage("--speed must be 1, 2 or 5, got 'max'");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--port", "70000"}))
                .hasMessage("--port expects a number from 0 to 65535, got '70000'");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--port", "abc"})).hasMessageContaining("got 'abc'");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--seed", "x"})).hasMessage("--seed expects a whole number, got 'x'");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--seed"})).hasMessage("missing value for --seed");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--bogus"})).hasMessage("unknown option: --bogus");
        assertThatThrownBy(() -> ServerOptions.parse(new String[] {"--password", "x".repeat(65)})).hasMessageContaining("at most 64");
    }
}
```

**server/src/test/java/worldsim/server/DedicatedServerTcpTest.java**

```java
package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import worldsim.net.GameClient;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Protocol;
import worldsim.net.RejectedException;
import worldsim.net.TcpTransport;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/** The whole stack over real sockets on the loopback interface; runs under Gradle, not in the sandboxed scratch runner. */
class DedicatedServerTcpTest {

    private static final WorldGenConfig CONFIG = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);

    private final List<String> log = new CopyOnWriteArrayList<>();
    private final List<GameClient> clients = new CopyOnWriteArrayList<>();
    private DedicatedServer running;

    @BeforeEach
    void start() throws IOException {
        running = DedicatedServer.start(new GameServer.Options(CONFIG, worldsim.net.Mode.MULTIPLAYER, Speed.X5, false, "pw", 0), 0, log::add);
    }

    @AfterEach
    void stop() {
        clients.forEach(GameClient::close);
        running.close();
    }

    private GameClient join(String name, String password, int choice) throws IOException {
        GameClient client = GameClient.connect(TcpTransport.connect("127.0.0.1", running.port(), 2000), name, password, choice);
        clients.add(client);
        return client;
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(10);
        }
    }

    @Test
    void aClientJoinsOverTcpAndSeesTheWorldAdvance() throws Exception {
        GameClient ada = join("Ada", "pw", GameClient.FIRST_FREE);
        assertThat(ada.nation()).isZero();
        assertThat(ada.world().fingerprint()).isEqualTo(running.server().world().fingerprint());
        long day = ada.snapshot().day();
        waitUntil(() -> ada.snapshot().day() > day + 3);
        assertThat(ada.speed()).isEqualTo(Speed.X5);
        assertThat(log).anyMatch(line -> line.contains("Ada") && line.contains("joined as nation 0"));
    }

    @Test
    void aWrongPasswordIsRefusedOverTcpWithItsReason() {
        assertThatThrownBy(() -> join("Ada", "nope", 0)).isInstanceOf(RejectedException.class).hasMessage("wrong password");
    }

    @Test
    void twoClientsSeeEachOtherAndADroppedSocketFreesTheConnectionButKeepsTheNation() throws Exception {
        GameClient ada = join("Ada", "pw", GameClient.FIRST_FREE);
        GameClient bo = join("Bo", "pw", GameClient.FIRST_FREE);
        waitUntil(() -> ada.players().size() == 2);
        assertThat(bo.nation()).isEqualTo(1);
        bo.close();
        waitUntil(() -> ada.players().contains(new PlayerInfo("Bo", 1, false)));
        GameClient back = join("Bo", "pw", GameClient.FIRST_FREE);
        assertThat(back.nation()).isEqualTo(1);
    }

    @Test
    void junkOnTheWireDropsOnlyThatConnection() throws Exception {
        GameClient ada = join("Ada", "pw", 0);
        Random random = new Random(7);
        for (int i = 0; i < 20; i++) {
            try (Socket raw = new Socket("127.0.0.1", running.port())) {
                byte[] junk = new byte[1 + random.nextInt(200)];
                random.nextBytes(junk);
                DataOutputStream out = new DataOutputStream(raw.getOutputStream());
                if (i % 2 == 0) {
                    out.writeInt(junk.length);
                }
                out.write(junk);
                out.flush();
            }
        }
        try (Socket raw = new Socket("127.0.0.1", running.port())) {
            DataOutputStream out = new DataOutputStream(raw.getOutputStream());
            out.writeInt(Protocol.MAX_FRAME_BYTES + 1);
            out.flush();
        }
        long day = ada.snapshot().day();
        waitUntil(() -> ada.snapshot().day() > day);
        assertThat(ada.isConnected()).isTrue();
        waitUntil(() -> running.server().connectionCount() == 1);
    }

    @Test
    void theServerPortIsReportedAndClosingStopsAcceptingConnections() throws Exception {
        int port = running.port();
        assertThat(port).isGreaterThan(0);
        running.close();
        assertThatThrownBy(() -> TcpTransport.connect("127.0.0.1", port, 500)).isInstanceOf(IOException.class);
    }
}
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:test --tests 'worldsim.server.ServerOptionsTest' --tests 'worldsim.server.DedicatedServerTcpTest'`

Expected: FAIL at `:server:compileTestJava` with `cannot find symbol` for `ServerOptions` and `DedicatedServer`.

- [ ] **Step 4: Implement**

**server/src/main/java/worldsim/server/ServerOptions.java**

```java
package worldsim.server;

import worldsim.net.Protocol;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/**
 * Parsed command line of the dedicated server.
 *
 * @param config   the world to run
 * @param port     the TCP port to listen on (0 picks a free one)
 * @param speed    the fixed speed of the world
 * @param password the password players must give, or empty for none
 * @param help     true if usage was requested
 */
public record ServerOptions(WorldGenConfig config, int port, Speed speed, String password, boolean help) {

    public static String usage() {
        return """
                Usage: worldsim-server [options]
                  --seed <n>        world seed (default 1)
                  --port <n>        TCP port to listen on (default %d)
                  --speed <1|2|5>   days per second, fixed for the whole game (default 1)
                  --password <text> players must give this password (default: none)
                  --help            show this help""".formatted(Protocol.DEFAULT_PORT);
    }

    /** Parses the arguments; throws {@link IllegalArgumentException} with a readable message if they are invalid. */
    public static ServerOptions parse(String[] args) {
        long seed = 1;
        int port = Protocol.DEFAULT_PORT;
        Speed speed = Speed.X1;
        String password = "";
        boolean help = false;
        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            switch (option) {
                case "--help", "-h" -> help = true;
                case "--seed" -> seed = parseLong(option, valueAfter(args, ++i, option));
                case "--port" -> port = parsePort(valueAfter(args, ++i, option));
                case "--speed" -> speed = parseSpeed(valueAfter(args, ++i, option));
                case "--password" -> password = valueAfter(args, ++i, option);
                default -> throw new IllegalArgumentException("unknown option: " + option);
            }
        }
        if (password.length() > Protocol.MAX_PASSWORD_CHARS) {
            throw new IllegalArgumentException("--password can have at most " + Protocol.MAX_PASSWORD_CHARS + " characters");
        }
        return new ServerOptions(WorldGenConfig.defaults(seed), port, speed, password, help);
    }

    private static String valueAfter(String[] args, int index, String option) {
        if (index >= args.length) {
            throw new IllegalArgumentException("missing value for " + option);
        }
        return args[index];
    }

    private static long parseLong(String option, String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " expects a whole number, got '" + text + "'");
        }
    }

    private static int parsePort(String text) {
        try {
            int port = Integer.parseInt(text);
            if (port < 0 || port > 65_535) {
                throw new NumberFormatException();
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("--port expects a number from 0 to 65535, got '" + text + "'");
        }
    }

    private static Speed parseSpeed(String text) {
        return switch (text) {
            case "1" -> Speed.X1;
            case "2" -> Speed.X2;
            case "5" -> Speed.X5;
            default -> throw new IllegalArgumentException("--speed must be 1, 2 or 5, got '" + text + "'");
        };
    }
}
```

**server/src/main/java/worldsim/server/DedicatedServer.java**

```java
package worldsim.server;

import java.io.IOException;
import java.util.function.Consumer;
import worldsim.net.TcpAcceptor;

/** A multiplayer {@link GameServer} listening on a TCP port: what {@link ServerMain} runs, and what a hosting game app starts. */
public final class DedicatedServer implements AutoCloseable {

    private final GameServer server;
    private final TcpAcceptor acceptor;

    private DedicatedServer(GameServer server, TcpAcceptor acceptor) {
        this.server = server;
        this.acceptor = acceptor;
    }

    /**
     * Generates the world, starts the clock and begins accepting connections on the port. Throws
     * {@link IOException} if the port cannot be used.
     */
    public static DedicatedServer start(ServerOptions options, Consumer<String> log) throws IOException {
        return start(
                GameServer.Options.multiplayer(options.config(), options.speed(), options.password()),
                options.port(),
                log);
    }

    /** As {@link #start(ServerOptions, Consumer)}, with the world options given in full. */
    public static DedicatedServer start(GameServer.Options options, int port, Consumer<String> log) throws IOException {
        GameServer server = new GameServer(options, GameServer.CommandDecoder.NONE, GameServer.Settings.defaults());
        server.setLog(log);
        TcpAcceptor acceptor = new TcpAcceptor(port, server::accept);
        try {
            server.start();
        } catch (RuntimeException e) {
            acceptor.close();
            throw e;
        }
        acceptor.start();
        return new DedicatedServer(server, acceptor);
    }

    /** The port actually listening. */
    public int port() {
        return acceptor.port();
    }

    public GameServer server() {
        return server;
    }

    @Override
    public void close() {
        acceptor.close();
        server.close();
    }
}
```

**server/src/main/java/worldsim/server/ServerMain.java**

```java
package worldsim.server;

import java.io.IOException;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

/** Runs a dedicated multiplayer server until it is stopped with Ctrl-C. */
public final class ServerMain {

    private ServerMain() {}

    public static void main(String[] args) throws InterruptedException {
        ServerOptions options;
        try {
            options = ServerOptions.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            System.err.println(ServerOptions.usage());
            System.exit(2);
            return;
        }
        if (options.help()) {
            System.out.println(ServerOptions.usage());
            return;
        }
        System.out.println("generating world (seed " + options.config().seed() + ")...");
        DedicatedServer running;
        try {
            running = DedicatedServer.start(options, line -> System.out.println(LocalTime.now().truncatedTo(ChronoUnit.SECONDS) + " " + line));
        } catch (IOException e) {
            System.err.println("error: cannot listen on port " + options.port() + ": " + e.getMessage());
            System.exit(1);
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(running::close));
        System.out.println("listening on port " + running.port() + ", " + options.speed().daysPerSecond()
                + " day(s) per second" + (options.password().isEmpty() ? "" : ", password required") + ". Ctrl-C stops.");
        Thread.currentThread().join();
    }
}
```

- [ ] **Step 5: Run the tests and the program**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:test`

Expected: `BUILD SUCCESSFUL`; the `ServerOptionsTest` and `DedicatedServerTcpTest` tests `PASSED` with everything before them.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:run --args=--help`

Expected: `BUILD SUCCESSFUL` and the usage text: `Usage: worldsim-server [options]` followed by the five options `--seed`, `--port`, `--speed`, `--password` and `--help`; no server starts.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 439 tests `PASSED` in total (430 before this task), no compiler warnings.

- [ ] **Step 6: Commit and push**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add server
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the dedicated server and its command line"
git -C /Users/mullaguri.thanuj/projects/worldsim push origin main
```

---

### Task 8: The viewer reads a game client

**Files:**
- Modify: `game/build.gradle` (`game` depends on `net` and `server`), `desktop/build.gradle` (the dev launcher watches `net` and `server` too), `game/src/main/java/worldsim/game/WorldSimApp.java` (reads a `GameClient` instead of a `SimulationRunner`)
- Create: `game/src/main/java/worldsim/game/Session.java`
- Test: `game/src/test/java/worldsim/game/SessionTest.java`, `game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java` (changed: it reads `client()` instead of `runner()` and gains one test)

**Interfaces:**
- Consumes: `GameClient`, `InMemoryTransport`, `Mode` (net); `GameServer`, `GameServer.Options`, `GameServer.Settings`, `GameServer.CommandDecoder.NONE` (server); `Speed`, `Snapshot` (core).
- Produces: `final class Session implements AutoCloseable` (package-private) with `static Session solo(WorldGenConfig config, long startDay, Speed speed, boolean paused) throws IOException` (starts a solo `GameServer` in this process, which fast-forwards to `startDay` before the player joins as `Session.SOLO_NAME` = `"You"` over an in-memory transport, using the server's own `World`), `GameClient client()` and `close()` (closes the client, then stops the server). `WorldSimApp.client()` replaces `WorldSimApp.runner()`. The window's behaviour is unchanged: it pauses, resumes and sets speeds through the client, reads snapshots from it and closes the session when it is disposed.

- [ ] **Step 1: Wire the modules**

`game` now needs `net` and `server`; the dev launcher must watch their class directories as well, otherwise a change in them would not restart the window.

**game/build.gradle**

```groovy
plugins {
    id 'java-library'
}

description = 'libGDX viewer: map renderer, panels and input. Depends on core, net and server; none of them depend on this.'

dependencies {
    api project(':core')
    api project(':net')
    api project(':server')
    api "com.badlogicgames.gdx:gdx:${gdxVersion}"
    testImplementation "com.badlogicgames.gdx:gdx-backend-headless:${gdxVersion}"
    testRuntimeOnly "com.badlogicgames.gdx:gdx-platform:${gdxVersion}:natives-desktop"
}
```

**desktop/build.gradle**

```groovy
plugins {
    id 'application'
}

description = 'Desktop launcher (LWJGL3) for macOS and Windows, and the dev launcher used for hot reload.'

dependencies {
    implementation project(':game')
    implementation "com.badlogicgames.gdx:gdx-backend-lwjgl3:${gdxVersion}"
    runtimeOnly "com.badlogicgames.gdx:gdx-platform:${gdxVersion}:natives-desktop"
}

application {
    mainClass = 'worldsim.desktop.Main'
    // LWJGL3 on macOS must run its window on the first thread.
    if (System.getProperty('os.name').toLowerCase().contains('mac')) {
        applicationDefaultJvmArgs = ['-XstartOnFirstThread']
    }
}

tasks.register('devClasspath') {
    group = 'application'
    description = 'Prints the class directories to watch and the classpath for the dev launcher (used by scripts/dev.sh).'
    doLast {
        def projects = [project(':core'), project(':net'), project(':server'), project(':game'), project]
        def watch = []
        projects.each { p ->
            watch.addAll(p.sourceSets.main.output.classesDirs.files)
            if (p.sourceSets.main.output.resourcesDir) {
                watch.add(p.sourceSets.main.output.resourcesDir)
            }
        }
        // Third-party jars only: the game's own code comes from the watched class directories.
        def jars = sourceSets.main.runtimeClasspath.files.findAll { it.name.endsWith('.jar') && !it.path.contains('/build/libs/') }
        def sep = File.pathSeparator
        println 'WATCH=' + watch.collect { it.absolutePath }.join(sep)
        println 'CLASSPATH=' + (watch + jars).collect { it.absolutePath }.join(sep)
    }
}
```

- [ ] **Step 2: Write the failing tests**

`SessionTest` checks that a solo session joins as the first nation of the world it built, can start at a saved day, speed and paused state, that the clock buttons reach the server and come back in the snapshots, and that closing disconnects the client and stops the server. `WorldSimAppSmokeTest` is the M2.1 smoke test ported to the client, plus one new test that the window plays as the first nation through a client that is closed on exit.

**game/src/test/java/worldsim/game/SessionTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import worldsim.net.Mode;
import worldsim.sim.Simulation;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class SessionTest {

    private static final WorldGenConfig CONFIG = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(5);
        }
    }

    @Test
    void aSoloSessionJoinsAsTheFirstNationOfTheWorldItBuilt() throws IOException {
        try (Session session = Session.solo(CONFIG, 0, Speed.X1, true)) {
            assertThat(session.client().nation()).isZero();
            assertThat(session.client().mode()).isEqualTo(Mode.SOLO);
            assertThat(session.client().isPaused()).isTrue();
            assertThat(session.client().snapshot().day()).isZero();
            assertThat(session.client().world().fingerprint()).isEqualTo(WorldGenerator.generate(CONFIG).fingerprint());
        }
    }

    @Test
    void aSoloSessionCanStartAtASavedDaySpeedAndPausedState() throws IOException {
        try (Session session = Session.solo(CONFIG, 25, Speed.X2, true)) {
            Snapshot seen = session.client().snapshot();
            Simulation direct = Simulation.create(WorldGenerator.generate(CONFIG));
            direct.runDays(25);
            assertThat(seen).isEqualTo(Snapshot.of(direct));
            assertThat(session.client().speed()).isEqualTo(Speed.X2);
            assertThat(session.client().isPaused()).isTrue();
        }
    }

    @Test
    void theClockButtonsReachTheServerAndComeBackInTheSnapshots() throws Exception {
        try (Session session = Session.solo(CONFIG, 0, Speed.X1, true)) {
            session.client().setSpeed(Speed.MAX);
            waitUntil(() -> session.client().snapshot().day() > 20 && !session.client().isPaused());
            session.client().pause();
            waitUntil(() -> session.client().isPaused());
        }
    }

    @Test
    void closingTheSessionDisconnectsTheClientAndStopsTheServer() throws IOException {
        Session session = Session.solo(CONFIG, 0, Speed.X1, false);
        session.close();
        assertThat(session.client().isConnected()).isFalse();
    }
}
```

**game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import worldsim.world.Settlement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import worldsim.sim.Simulation;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class WorldSimAppSmokeTest {

    /** Default options, with the view state kept in a temporary directory so tests never write into the project. */
    private static LaunchOptions launch(Path dir) {
        return LaunchOptions.parse(new String[] {"--state", dir.resolve("view-state.properties").toString()});
    }

    @Test
    void theAppCreatesRendersAndDisposesWithoutAWindow(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        HeadlessHarness.run(app, 5);
        assertThat(app.options().config().seed()).isEqualTo(1);
    }

    @Test
    void panZoomAndModeKeysWorkThroughTheRenderLoop(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        double[] zoom = new double[2];
        HeadlessHarness.run(app, 1280, 800, 8, listener -> {
            MapInputHandler input = app.inputHandler();
            zoom[0] = app.cameraModel().zoom();
            input.mouseMoved(640, 400);
            input.scrolled(0f, -3f);
            input.touchDown(600, 400, 0, 0);
            input.touchDragged(660, 430, 0);
            input.touchUp(660, 430, 0, 0);
            input.keyDown(Input.Keys.NUM_2);
            input.keyDown(Input.Keys.NUM_3);
            input.keyDown(Input.Keys.NUM_4);
            input.keyDown(Input.Keys.NUM_1);
            zoom[1] = app.cameraModel().zoom();
        });
        assertThat(zoom[1]).isGreaterThan(zoom[0]);
        assertThat(app.mode()).isEqualTo(MapMode.TERRAIN);
    }

    @Test
    void clickingACampSelectsItsProvinceAndEscapeClearsIt(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        int[] selected = new int[3];
        HeadlessHarness.run(app, 1280, 800, 4, listener -> {
            worldsim.world.Settlement settlement = app.world().settlements().get(0);
            CameraModel camera = app.cameraModel();
            camera.set(app.layout().centerX(settlement.homeTile()), app.layout().centerY(settlement.homeTile()), 12.0);
            MapInputHandler input = app.inputHandler();
            int sx = (int) Math.round(camera.screenX(app.layout().centerX(settlement.homeTile())));
            int sy = (int) Math.round(camera.screenY(app.layout().centerY(settlement.homeTile())));
            selected[0] = settlement.provinceId();
            input.touchDown(sx, sy, 0, 0);
            input.touchUp(sx, sy, 0, 0);
            selected[1] = app.selectedProvince();
            input.keyDown(Input.Keys.ESCAPE);
            selected[2] = app.selectedProvince();
        });
        assertThat(selected[1]).isEqualTo(selected[0]);
        assertThat(selected[2]).isEqualTo(-1);
    }

    @Test
    void selectingAProvinceShowsItsPanelAndTheModeButtonsSwitchTheMap(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        String[] seen = new String[3];
        HeadlessHarness.run(app, 1280, 800, 4, listener -> {
            Settlement settlement = app.world().settlements().get(0);
            CameraModel camera = app.cameraModel();
            camera.set(app.layout().centerX(settlement.homeTile()), app.layout().centerY(settlement.homeTile()), 12.0);
            int sx = (int) Math.round(camera.screenX(app.layout().centerX(settlement.homeTile())));
            int sy = (int) Math.round(camera.screenY(app.layout().centerY(settlement.homeTile())));
            app.inputHandler().touchDown(sx, sy, 0, 0);
            app.inputHandler().touchUp(sx, sy, 0, 0);
            app.hud().stage().getRoot().findActor("mode-HAPPINESS").fire(new ChangeListener.ChangeEvent());
            app.render();
            seen[0] = ((Label) app.hud().stage().getRoot().findActor("province-title")).getText().toString();
            seen[1] = app.world().province(settlement.provinceId()).name();
            seen[2] = app.mode().name();
        });
        assertThat(seen[0]).isEqualTo(seen[1]);
        assertThat(seen[2]).isEqualTo("HAPPINESS");
    }

    @Test
    void spaceTogglesThePausedFlag(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        boolean[] states = new boolean[2];
        HeadlessHarness.run(app, 1280, 800, 2, listener -> {
            states[0] = app.client().isPaused();
            app.inputHandler().keyDown(Input.Keys.SPACE);
            waitUntil(() -> !app.client().isPaused());
            states[1] = app.client().isPaused();
        });
        assertThat(states[0]).isTrue();
        assertThat(states[1]).isFalse();
    }

    @Test
    void theTopBarButtonsControlTheClockThroughTheServer(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        Object[] seen = new Object[3];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            app.hud().stage().getRoot().findActor("speed-X5").fire(new ChangeListener.ChangeEvent());
            waitUntil(() -> app.client().speed() == Speed.X5 && !app.client().isPaused());
            seen[0] = app.client().speed();
            seen[1] = app.client().isPaused();
            app.hud().stage().getRoot().findActor("pause").fire(new ChangeListener.ChangeEvent());
            waitUntil(() -> app.client().isPaused());
            seen[2] = app.client().isPaused();
        });
        assertThat(seen[0]).isEqualTo(Speed.X5);
        assertThat(seen[1]).isEqualTo(false);
        assertThat(seen[2]).isEqualTo(true);
    }

    @Test
    void reloadingTheStyleKeepsTheWindowWorking(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        HeadlessHarness.run(app, 1280, 800, 4, listener -> {
            app.inputHandler().keyDown(Input.Keys.F5);
            app.inputHandler().keyDown(Input.Keys.NUM_2);
        });
        assertThat(app.mode()).isEqualTo(MapMode.PROVINCE);
    }

    @Test
    void theViewStateIsSavedOnExit(@TempDir Path dir) {
        Path file = dir.resolve("view-state.properties");
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--seed", "5", "--state", file.toString()}));
        HeadlessHarness.run(app, 1280, 800, 3, listener -> app.inputHandler().keyDown(Input.Keys.NUM_3));
        ViewState state = ViewStateFile.load(file).orElseThrow();
        assertThat(state.seed()).isEqualTo(5);
        assertThat(state.mode()).isEqualTo(MapMode.RESOURCE);
        assertThat(state.paused()).isTrue();
        assertThat(state.selectedProvince()).isEqualTo(-1);
    }

    @Test
    void resumingRestoresTheDayTheViewAndTheSelectionAndReproducesTheSameWorld(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("view-state.properties");
        ViewState saved = new ViewState(7, 400, Speed.X2, true, MapMode.PROVINCE, 150, 90, 9.0, 12);
        ViewStateFile.save(file, saved);
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--resume", "--state", file.toString()}));
        ViewState[] restored = new ViewState[1];
        Snapshot[] snapshot = new Snapshot[1];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            restored[0] = app.captureViewState();
            snapshot[0] = app.client().snapshot();
        });
        assertThat(restored[0].seed()).isEqualTo(7);
        assertThat(restored[0].day()).isEqualTo(400);
        assertThat(restored[0].speed()).isEqualTo(Speed.X2);
        assertThat(restored[0].paused()).isTrue();
        assertThat(restored[0].mode()).isEqualTo(MapMode.PROVINCE);
        assertThat(restored[0].selectedProvince()).isEqualTo(12);
        assertThat(restored[0].zoom()).isEqualTo(9.0);
        assertThat(restored[0].cameraX()).isEqualTo(150);
        Simulation fresh = Simulation.create(WorldGenerator.generate(WorldGenConfig.defaults(7)));
        fresh.runDays(400);
        assertThat(snapshot[0]).isEqualTo(Snapshot.of(fresh));
    }

    @Test
    void resumingWithoutAUsableStateStartsFresh(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("view-state.properties");
        Files.writeString(file, "garbage");
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--resume", "--seed", "3", "--state", file.toString()}));
        long[] day = new long[1];
        HeadlessHarness.run(app, 1280, 800, 2, listener -> day[0] = app.client().snapshot().day());
        assertThat(day[0]).isZero();
        assertThat(app.captureViewState().seed()).isEqualTo(3);
    }

    @Test
    void theWindowPlaysAsTheFirstNationThroughAClientThatIsClosedOnExit(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        HeadlessHarness.run(app, 1280, 800, 2, listener -> {
            assertThat(app.client().nation()).isZero();
            assertThat(app.client().mode()).isEqualTo(worldsim.net.Mode.SOLO);
            assertThat(app.client().isConnected()).isTrue();
        });
        assertThat(app.client().isConnected()).isFalse();
    }

    private static void waitUntil(java.util.function.BooleanSupplier condition) {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    @Test
    void theHarnessReportsAnExceptionThrownWhileRendering() {
        ApplicationAdapter broken = new ApplicationAdapter() {
            @Override
            public void render() {
                throw new IllegalStateException("boom");
            }
        };
        assertThatThrownBy(() -> HeadlessHarness.run(broken, 3))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("boom");
    }

    @Test
    void theHappinessMapIsRecolouredAsDaysPass(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        HeadlessHarness.run(app, 1280, 800, 90, listener -> {
            app.inputHandler().keyDown(Input.Keys.NUM_4);
            app.client().setSpeed(Speed.MAX);
        });
        assertThat(app.mode()).isEqualTo(MapMode.HAPPINESS);
        assertThat(app.coloredDay()).isGreaterThan(0);
    }
}
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test --tests 'worldsim.game.SessionTest' --tests 'worldsim.game.WorldSimAppSmokeTest'`

Expected: FAIL at `:game:compileTestJava` with `cannot find symbol` for `Session` and for the method `client()` of `WorldSimApp`.

- [ ] **Step 4: Implement**

**game/src/main/java/worldsim/game/Session.java**

```java
package worldsim.game;

import java.io.IOException;
import worldsim.net.GameClient;
import worldsim.net.InMemoryTransport;
import worldsim.net.Mode;
import worldsim.server.GameServer;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/**
 * One way of playing: the {@link GameClient} the window reads from, plus whatever runs the world
 * behind it. Solo play runs a {@link GameServer} inside this process and joins it over an
 * in-memory connection, so the window has the same code path whether the world is local or not.
 */
final class Session implements AutoCloseable {

    /** The name a solo player joins under. */
    static final String SOLO_NAME = "You";

    /** Quick snapshots, so the buttons feel immediate; nothing here needs heartbeats or many connections. */
    private static final GameServer.Settings SOLO_SETTINGS = new GameServer.Settings(20, 5_000, 20_000, 10_000, 256, 4);

    private final GameClient client;
    private final AutoCloseable backing;

    private Session(GameClient client, AutoCloseable backing) {
        this.client = client;
        this.backing = backing;
    }

    /**
     * A solo world. The server fast-forwards to {@code startDay} before the player joins, so a
     * resumed view sees the saved day at once.
     */
    static Session solo(WorldGenConfig config, long startDay, Speed speed, boolean paused) throws IOException {
        GameServer server = new GameServer(
                new GameServer.Options(config, Mode.SOLO, speed, paused, "", startDay),
                GameServer.CommandDecoder.NONE,
                SOLO_SETTINGS);
        server.start();
        try {
            InMemoryTransport.Pair pair = InMemoryTransport.pair(SOLO_NAME, "local server");
            server.accept(pair.second());
            GameClient client = GameClient.connect(
                    pair.first(), SOLO_NAME, "", GameClient.FIRST_FREE, GameClient.Timeouts.defaults(), server.world());
            return new Session(client, server);
        } catch (IOException | RuntimeException e) {
            server.close();
            throw e;
        }
    }

    GameClient client() {
        return client;
    }

    @Override
    public void close() {
        client.close();
        try {
            backing.close();
        } catch (Exception e) {
            throw new IllegalStateException("could not stop the world cleanly", e);
        }
    }
}
```

Replace `WorldSimApp.java` (the changes: the runner becomes a session and a client; the clock buttons and Space go through `togglePause()` and the client; everything drawn reads `client.snapshot()`; `dispose` closes the session; the accessor `runner()` becomes `client()`):

**game/src/main/java/worldsim/game/WorldSimApp.java**

```java
package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.ScreenUtils;
import java.io.IOException;
import java.io.UncheckedIOException;
import worldsim.net.GameClient;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;

/**
 * The viewer application: generates the world, runs the simulation and draws the map. The view
 * state is saved every {@link #SAVE_INTERVAL_SECONDS} seconds and on exit; started with
 * {@code --resume}, it re-simulates to the saved day and restores the view.
 */
public final class WorldSimApp extends ApplicationAdapter {

    /** How often the view state is written while the window is open. */
    static final float SAVE_INTERVAL_SECONDS = 2f;

    /** While the happiness map shows, its colours are recomputed at most this often (in seconds) as days pass. */
    static final float COLOR_REFRESH_SECONDS = 0.25f;

    private final LaunchOptions options;
    private float secondsSinceSave;
    private Style style;
    private World world;
    private Session session;
    private GameClient client;
    private HexLayout layout;
    private CameraModel cameraModel;
    private OrthographicCamera camera;
    private MapMesh mapMesh;
    private OverlayRenderer overlay;
    private Hud hud;
    private int selectedProvince = -1;
    private MapMode mode = MapMode.TERRAIN;
    private long coloredDay;
    private float secondsSinceColors;
    private MapInputHandler input;

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void create() {
        style = loadStyle();
        ViewState saved = options.resume() ? ViewStateFile.load(options.statePath()).orElse(null) : null;
        WorldGenConfig config = saved == null ? options.config() : WorldGenConfig.defaults(saved.seed());
        try {
            session = saved == null
                    ? Session.solo(config, 0, Speed.X1, true)
                    : Session.solo(config, saved.day(), saved.speed(), saved.paused());
        } catch (IOException e) {
            throw new UncheckedIOException("cannot start the world", e);
        }
        client = session.client();
        world = client.world();
        layout = new HexLayout(world.grid(), 1.0);
        cameraModel = new CameraModel(
                layout.worldWidth(), layout.worldHeight(), Math.max(1, Gdx.graphics.getWidth()), Math.max(1, Gdx.graphics.getHeight()));
        camera = new OrthographicCamera();
        mapMesh = new MapMesh(world.grid(), layout);
        overlay = new OverlayRenderer(world, layout, style);
        refreshColors();
        input = new MapInputHandler(cameraModel, new MapInputHandler.Listener() {
            @Override
            public void modeSelected(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }

            @Override
            public void clicked(int screenX, int screenY) {
                selectedProvince = MapPicker.provinceAt(world, layout, cameraModel, screenX, screenY);
            }

            @Override
            public void togglePause() {
                WorldSimApp.this.togglePause();
            }

            @Override
            public void reloadStyle() {
                style = loadStyle();
                overlay.setStyle(style);
                refreshColors();
                hud.dispose();
                hud = newHud();
                Gdx.input.setInputProcessor(new InputMultiplexer(hud.stage(), input));
            }

            @Override
            public void clearSelection() {
                selectedProvince = -1;
            }
        });
        hud = newHud();
        Gdx.input.setInputProcessor(new InputMultiplexer(hud.stage(), input));
        if (saved != null) {
            mode = saved.mode();
            selectedProvince = saved.selectedProvince() < world.provinces().size() ? saved.selectedProvince() : -1;
            cameraModel.set(saved.cameraX(), saved.cameraY(), saved.zoom());
            refreshColors();
        }
    }

    /** The current view as a state that {@code --resume} can restore. */
    ViewState captureViewState() {
        return new ViewState(
                world.seed(), client.snapshot().day(), client.speed(), client.isPaused(), mode,
                cameraModel.centerX(), cameraModel.centerY(), cameraModel.zoom(), selectedProvince);
    }

    void saveViewState() {
        try {
            ViewStateFile.save(options.statePath(), captureViewState());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Hud newHud() {
        Hud created = new Hud(style, new Hud.Actions() {
            @Override
            public void togglePause() {
                WorldSimApp.this.togglePause();
            }

            @Override
            public void setSpeed(Speed speed) {
                client.setSpeed(speed);
            }

            @Override
            public void setMode(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }
        });
        created.resize(cameraModel.viewWidth(), cameraModel.viewHeight());
        return created;
    }

    private void togglePause() {
        if (client.isPaused()) {
            client.resume();
        } else {
            client.pause();
        }
    }

    private Style loadStyle() {
        if (options.stylePath() == null) {
            return Style.builtIn();
        }
        try {
            return Style.load(options.stylePath());
        } catch (IOException e) {
            throw new IllegalStateException("cannot read style file " + options.stylePath(), e);
        }
    }

    private void refreshColors() {
        Snapshot snapshot = client.snapshot();
        mapMesh.setColors(TileColorizer.colors(world, mode, snapshot, style));
        coloredDay = snapshot.day();
        secondsSinceColors = 0;
    }

    /** The happiness map depends on the simulation, so it is recomputed as days pass (not every frame: it touches every tile). */
    private void keepHappinessMapCurrent(Snapshot snapshot, float delta) {
        secondsSinceColors += delta;
        if (mode == MapMode.HAPPINESS && snapshot.day() != coloredDay && secondsSinceColors >= COLOR_REFRESH_SECONDS) {
            refreshColors();
        }
    }

    @Override
    public void resize(int width, int height) {
        if (width > 0 && height > 0) {
            cameraModel.resize(width, height);
            hud.resize(width, height);
        }
    }

    @Override
    public void render() {
        int background = style.color("ui.background");
        ScreenUtils.clear(
                ((background >> 16) & 0xff) / 255f, ((background >> 8) & 0xff) / 255f, (background & 0xff) / 255f, 1f);
        double zoom = cameraModel.zoom();
        camera.setToOrtho(false, (float) (cameraModel.viewWidth() / zoom), (float) (cameraModel.viewHeight() / zoom));
        camera.position.set((float) cameraModel.centerX(), (float) cameraModel.centerY(), 0f);
        camera.update();
        mapMesh.render(camera.combined);
        overlay.draw(camera, cameraModel, client.snapshot(), selectedProvince);
        Snapshot snapshot = client.snapshot();
        keepHappinessMapCurrent(snapshot, Gdx.graphics.getDeltaTime());
        ProvincePanelModel.Panel panel =
                selectedProvince < 0 ? null : ProvincePanelModel.of(world, snapshot, selectedProvince);
        hud.update(snapshot, client.isPaused(), client.speed(), mode, panel);
        hud.draw(Gdx.graphics.getDeltaTime());
        secondsSinceSave += Gdx.graphics.getDeltaTime();
        if (secondsSinceSave >= SAVE_INTERVAL_SECONDS) {
            secondsSinceSave = 0;
            saveViewState();
        }
    }

    @Override
    public void dispose() {
        saveViewState();
        session.close();
        mapMesh.dispose();
        overlay.dispose();
        hud.dispose();
    }

    /** The input handler, for tests. */
    MapInputHandler inputHandler() {
        return input;
    }

    CameraModel cameraModel() {
        return cameraModel;
    }

    MapMode mode() {
        return mode;
    }

    long coloredDay() {
        return coloredDay;
    }

    GameClient client() {
        return client;
    }

    World world() {
        return world;
    }

    HexLayout layout() {
        return layout;
    }

    int selectedProvince() {
        return selectedProvince;
    }

    Hud hud() {
        return hud;
    }
}
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: `BUILD SUCCESSFUL`; the `SessionTest` and `WorldSimAppSmokeTest` tests `PASSED` with everything before them.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 444 tests `PASSED` in total (439 before this task), no compiler warnings.

- [ ] **Step 6: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add game desktop
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Run the viewer on a game client through a solo session"
```

- [ ] **Step 7: Checkpoint 1 (the user runs it)**

Ask the user to run `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run --args="--seed 1"` and report what they see (see the checkpoint table: the viewer must look and behave as before). One question: Done or Not done. Then, as a second step with its own question, ask them to run `/Users/mullaguri.thanuj/projects/worldsim/scripts/dev.sh`, wait for the window, press Space, save any `.java` file under `game/src`, and confirm that the window reopens at the same day, speed, map mode, camera and selection. If Not done, ask what is wrong and debug before Task 9. On Done for both: `git -C /Users/mullaguri.thanuj/projects/worldsim push origin main`.

---

### Task 9: Host and join, with a player list

**Files:**
- Modify: `game/src/main/java/worldsim/game/LaunchOptions.java`, `game/src/main/java/worldsim/game/Session.java`, `game/src/main/java/worldsim/game/Hud.java`, `game/src/main/java/worldsim/game/WorldSimApp.java`, `desktop/src/main/java/worldsim/desktop/Main.java`
- Create: `game/src/main/java/worldsim/game/SessionException.java`, `game/src/main/java/worldsim/game/LocalAddresses.java`, `game/src/main/java/worldsim/game/SessionText.java`
- Test: `game/src/test/java/worldsim/game/LaunchOptionsTest.java` (changed), `game/src/test/java/worldsim/game/HudTest.java` (changed), `game/src/test/java/worldsim/game/SessionTextTest.java`, `game/src/test/java/worldsim/game/LocalAddressesTest.java`, `game/src/test/java/worldsim/game/SessionTcpTest.java`, `game/src/test/java/worldsim/game/WorldSimAppTcpTest.java`

**Interfaces:**
- Consumes: `Session.solo`, `GameClient`, `WorldSimApp` from Task 8; `DedicatedServer.start(GameServer.Options, int, Consumer<String>)` (Task 7); `TcpTransport.connect` (Task 3).
- Produces: `LaunchOptions` gains `PlayMode playMode` (`SOLO`, `HOST`, `JOIN`; the start screen's `MENU` comes in Task 10), `int port`, `Speed speed`, `String password`, `String joinHost`, `String playerName` and `int nation`, with the options `--solo`, `--host`, `--join <host[:port]>`, `--port <n>`, `--speed <1|2|5>`, `--password <text>`, `--name <text>` (default `Player`) and `--nation <n|auto|spectate>`; combining a mode with another one, or `--resume` with anything but solo, is explained. `Session.host(WorldGenConfig, Speed, String password, int port, String playerName)` (starts a `DedicatedServer` and plays through an in-memory connection), `Session.join(String host, int port, String playerName, String password, int nation)`, `String hostLine()` ("Hosting: others join at 192.168.1.20:47200") and `int port()`; a failure to start, host or join is an `IOException` from the session and `WorldSimApp` turns it into a `SessionException` (unchecked) whose message is for a person: `cannot start the world: ...`, `cannot host on port N: ...` or `cannot join host:port: ...`, each ending with the reason (the server's own words when it refused, such as a wrong password). `LocalAddresses.ipv4()` (the machine's non-loopback IPv4 addresses). `SessionText.you(int nation, List<NationInfo>)` ("You lead Varnis" or "Watching") and `SessionText.sidePanel(...)` (a "Disconnected: ..." notice first, then in a multiplayer world the host line and the list of players with their nations, "(away)" for those not connected). `Hud.setClockControlsVisible(boolean)` and `Hud.setSession(String you, String sideText)` (a label in the top bar, and a side panel that is hidden when its text is empty). `Main` prints `error: <message>` and exits with code 1 for a `SessionException`, wherever the window library has wrapped it.
- Behaviour: in a multiplayer world the pause and speed buttons are hidden and Space does nothing; the view state is saved only in solo play.

- [ ] **Step 1: Write the failing tests**

`LaunchOptionsTest`, `HudTest` and the new pure tests need no sockets. `SessionTcpTest` runs a host and a guest through real sockets (they share one world, see each other come and go, the guest is disconnected when the host closes, and a wrong password, nothing listening and a port in use are each explained). `WorldSimAppTcpTest` runs whole windows against the headless backend: a hosting window runs a fixed-speed world, lists its players and writes no view state; a joining window watches another server's world and says so when it ends; and refusals fail with a readable message.

**game/src/test/java/worldsim/game/LaunchOptionsTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LaunchOptionsTest {

    @Test
    void defaultsAreSeedOneNoResumeAndTheDefaultStatePath() {
        LaunchOptions options = LaunchOptions.parse(new String[0]);
        assertThat(options.config().seed()).isEqualTo(1);
        assertThat(options.config().width()).isEqualTo(200);
        assertThat(options.resume()).isFalse();
        assertThat(options.statePath()).isEqualTo(LaunchOptions.DEFAULT_STATE_PATH);
        assertThat(options.stylePath()).isNull();
        assertThat(options.help()).isFalse();
    }

    @Test
    void everyOptionIsParsed() {
        LaunchOptions options = LaunchOptions.parse(
                new String[] {"--seed", "42", "--resume", "--state", "/tmp/s.properties", "--style", "/tmp/style.properties"});
        assertThat(options.config().seed()).isEqualTo(42);
        assertThat(options.resume()).isTrue();
        assertThat(options.statePath()).isEqualTo(Path.of("/tmp/s.properties"));
        assertThat(options.stylePath()).isEqualTo(Path.of("/tmp/style.properties"));
    }

    @Test
    void helpIsRecognised() {
        assertThat(LaunchOptions.parse(new String[] {"--help"}).help()).isTrue();
        assertThat(LaunchOptions.parse(new String[] {"-h"}).help()).isTrue();
        assertThat(LaunchOptions.usage()).contains("--seed", "--resume", "--state", "--style");
    }

    @Test
    void badInputGivesAReadableMessage() {
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--zoom"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown option: --zoom");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--seed"}))
                .hasMessage("missing value for --seed");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--seed", "abc"}))
                .hasMessage("--seed expects a whole number, got 'abc'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--state"}))
                .hasMessage("missing value for --state");
    }

    @Test
    void theDefaultIsSoloWithTheMultiplayerDefaultsReady() {
        LaunchOptions options = LaunchOptions.parse(new String[0]);
        assertThat(options.playMode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
        assertThat(options.port()).isEqualTo(worldsim.net.Protocol.DEFAULT_PORT);
        assertThat(options.speed()).isEqualTo(worldsim.sim.Speed.X1);
        assertThat(options.password()).isEmpty();
        assertThat(options.playerName()).isEqualTo("Player");
        assertThat(options.nation()).isEqualTo(worldsim.net.GameClient.FIRST_FREE);
    }

    @Test
    void hostingTakesAPortASpeedAndAPassword() {
        LaunchOptions options = LaunchOptions.parse(
                new String[] {"--host", "--port", "5000", "--speed", "5", "--password", "pw", "--name", "Ada", "--seed", "9"});
        assertThat(options.playMode()).isEqualTo(LaunchOptions.PlayMode.HOST);
        assertThat(options.port()).isEqualTo(5000);
        assertThat(options.speed()).isEqualTo(worldsim.sim.Speed.X5);
        assertThat(options.password()).isEqualTo("pw");
        assertThat(options.playerName()).isEqualTo("Ada");
        assertThat(options.config().seed()).isEqualTo(9);
    }

    @Test
    void joiningTakesAHostWithAnOptionalPortAndANationChoice() {
        LaunchOptions plain = LaunchOptions.parse(new String[] {"--join", "example.org"});
        assertThat(plain.playMode()).isEqualTo(LaunchOptions.PlayMode.JOIN);
        assertThat(plain.joinHost()).isEqualTo("example.org");
        assertThat(plain.port()).isEqualTo(worldsim.net.Protocol.DEFAULT_PORT);

        LaunchOptions withPort = LaunchOptions.parse(new String[] {"--join", "192.168.1.5:5000", "--nation", "3"});
        assertThat(withPort.joinHost()).isEqualTo("192.168.1.5");
        assertThat(withPort.port()).isEqualTo(5000);
        assertThat(withPort.nation()).isEqualTo(3);

        assertThat(LaunchOptions.parse(new String[] {"--join", "h", "--nation", "spectate"}).nation())
                .isEqualTo(worldsim.net.Protocol.SPECTATOR);
        assertThat(LaunchOptions.parse(new String[] {"--join", "h", "--nation", "auto"}).nation())
                .isEqualTo(worldsim.net.GameClient.FIRST_FREE);
    }

    @Test
    void conflictingOrMisplacedOptionsAreExplained() {
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--host", "--join", "h"}))
                .hasMessage("choose only one of --solo, --host and --join");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--solo", "--host"}))
                .hasMessage("choose only one of --solo, --host and --join");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--host", "--resume"}))
                .hasMessage("--resume works only for a solo world");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--join", ":5000"}))
                .hasMessage("--join expects host or host:port, got ':5000'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--join", "h:99999"}))
                .hasMessage("a port is a number from 0 to 65535, got '99999'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--speed", "max"}))
                .hasMessage("--speed must be 1, 2 or 5, got 'max'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--nation", "-2"}))
                .hasMessage("--nation expects a nation number, auto or spectate, got '-2'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--nation", "x"}))
                .hasMessageContaining("got 'x'");
        assertThat(LaunchOptions.usage()).contains("--host", "--join", "--port", "--speed", "--password", "--name", "--nation");
    }
}
```

**game/src/test/java/worldsim/game/HudTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

class HudTest {

    private static final Snapshot SNAPSHOT =
            new Snapshot(100, List.of(new CampSnapshot(0, "A", 0, 60, 12, 0.7, 0.7, 100, 1, 0, 0)));

    private static void click(Actor actor) {
        actor.fire(new ChangeListener.ChangeEvent());
    }

    private static String text(Hud hud, String name) {
        Actor actor = hud.stage().getRoot().findActor(name);
        return actor instanceof Label label ? label.getText().toString() : ((TextButton) actor).getText().toString();
    }

    @Test
    void theTopBarShowsTheDateStatusAndPopulation() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {}

                    @Override
                    public void setSpeed(Speed speed) {}

                    @Override
                    public void setMode(MapMode mode) {}
                });
                hud.resize(1280, 800);
                hud.update(SNAPSHOT, true, Speed.X1, MapMode.TERRAIN, null);
                assertThat(text(hud, "date")).isEqualTo("Year 1, month 4, day 11");
                assertThat(text(hud, "status")).isEqualTo("Paused");
                assertThat(text(hud, "population")).isEqualTo("Population 60");
                assertThat(text(hud, "pause")).isEqualTo("Play");
                hud.update(SNAPSHOT, false, Speed.X5, MapMode.RESOURCE, null);
                assertThat(text(hud, "status")).isEqualTo("Running 5x");
                assertThat(text(hud, "pause")).isEqualTo("Pause");
                assertThat(((TextButton) hud.stage().getRoot().findActor("speed-X5")).isChecked()).isTrue();
                assertThat(((TextButton) hud.stage().getRoot().findActor("speed-X1")).isChecked()).isFalse();
                assertThat(((TextButton) hud.stage().getRoot().findActor("mode-RESOURCE")).isChecked()).isTrue();
                assertThat(((TextButton) hud.stage().getRoot().findActor("mode-TERRAIN")).isChecked()).isFalse();
                hud.draw(0.016f);
                hud.dispose();
            }
        }, 1);
    }

    @Test
    void theProvincePanelAppearsOnlyWhileAProvinceIsSelected() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {}

                    @Override
                    public void setSpeed(Speed speed) {}

                    @Override
                    public void setMode(MapMode mode) {}
                });
                hud.resize(1280, 800);
                Actor title = hud.stage().getRoot().findActor("province-title");
                hud.update(SNAPSHOT, true, Speed.X1, MapMode.TERRAIN, null);
                assertThat(title.getParent().isVisible()).isFalse();
                hud.update(SNAPSHOT, true, Speed.X1, MapMode.TERRAIN,
                        new ProvincePanelModel.Panel("Eastmoor", List.of("Land tiles: 80", "Fishing: 5 tiles")));
                assertThat(title.getParent().isVisible()).isTrue();
                assertThat(text(hud, "province-title")).isEqualTo("Eastmoor");
                assertThat(text(hud, "province-body")).isEqualTo("Land tiles: 80\nFishing: 5 tiles");
                hud.draw(0.016f);
                hud.dispose();
            }
        }, 1);
    }

    @Test
    void theButtonsCallTheActions() {
        List<String> calls = new ArrayList<>();
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {
                        calls.add("pause");
                    }

                    @Override
                    public void setSpeed(Speed speed) {
                        calls.add("speed " + speed);
                    }

                    @Override
                    public void setMode(MapMode mode) {
                        calls.add("mode " + mode);
                    }
                });
                click(hud.stage().getRoot().findActor("pause"));
                click(hud.stage().getRoot().findActor("speed-X2"));
                click(hud.stage().getRoot().findActor("speed-MAX"));
                click(hud.stage().getRoot().findActor("mode-HAPPINESS"));
                hud.dispose();
            }
        }, 1);
        assertThat(calls).containsExactly("pause", "speed X2", "speed MAX", "mode HAPPINESS");
    }

    @Test
    void theClockControlsCanBeHiddenAndTheSessionWordsAreShownOrHidden() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {}

                    @Override
                    public void setSpeed(Speed speed) {}

                    @Override
                    public void setMode(MapMode mode) {}
                });
                hud.resize(1280, 800);
                Actor pause = hud.stage().getRoot().findActor("pause");
                Actor speed = hud.stage().getRoot().findActor("speed-X5");
                assertThat(pause.isVisible() && speed.isVisible()).isTrue();
                hud.setClockControlsVisible(false);
                assertThat(pause.isVisible() || speed.isVisible()).isFalse();
                hud.setClockControlsVisible(true);
                assertThat(pause.isVisible() && speed.isVisible()).isTrue();

                Actor sideLabel = hud.stage().getRoot().findActor("side");
                assertThat(sideLabel.getParent().isVisible()).as("hidden until there is something to say").isFalse();
                hud.setSession("You lead Varnis", "Players\n  Ada - Varnis");
                assertThat(text(hud, "you")).isEqualTo("You lead Varnis");
                assertThat(text(hud, "side")).isEqualTo("Players\n  Ada - Varnis");
                assertThat(sideLabel.getParent().isVisible()).isTrue();
                hud.setSession("Watching", "");
                assertThat(sideLabel.getParent().isVisible()).isFalse();
                hud.draw(0.016f);
                hud.dispose();
            }
        }, 2);
    }
}
```

**game/src/test/java/worldsim/game/SessionTextTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Protocol;

class SessionTextTest {

    private static final List<NationInfo> NATIONS = List.of(new NationInfo(0, "Varnis", "Ada"), new NationInfo(1, "Eastmoor", "Bo"));

    @Test
    void thePlayerSeesWhichNationTheyLeadOrThatTheyAreWatching() {
        assertThat(SessionText.you(1, NATIONS)).isEqualTo("You lead Eastmoor");
        assertThat(SessionText.you(Protocol.SPECTATOR, NATIONS)).isEqualTo("Watching");
        assertThat(SessionText.you(7, NATIONS)).isEqualTo("You lead nation 7");
    }

    @Test
    void aSoloWorldHasNoSidePanel() {
        assertThat(SessionText.sidePanel(false, "", "", List.of(new PlayerInfo("You", 0, true)), NATIONS)).isEmpty();
    }

    @Test
    void aMultiplayerWorldListsEveryoneWithTheirNationAndWhoIsAway() {
        List<PlayerInfo> players = List.of(
                new PlayerInfo("Ada", 0, true), new PlayerInfo("Bo", 1, false), new PlayerInfo("Wanda", Protocol.SPECTATOR, true));
        assertThat(SessionText.sidePanel(true, "", "", players, NATIONS)).isEqualTo(String.join(
                "\n", "Players", "  Ada - Varnis", "  Bo - Eastmoor (away)", "  Wanda - watching"));
    }

    @Test
    void aHostSeesHowOthersCanJoinAndANoticeComesFirstWhenTheConnectionEnds() {
        String text = SessionText.sidePanel(
                true, "Hosting: others join at 192.168.1.5:47200", "the connection is closed", List.of(new PlayerInfo("Ada", 0, true)), NATIONS);
        assertThat(text).isEqualTo(String.join(
                "\n", "Disconnected: the connection is closed", "Hosting: others join at 192.168.1.5:47200", "Players", "  Ada - Varnis"));
    }
}
```

**game/src/test/java/worldsim/game/LocalAddressesTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LocalAddressesTest {

    @Test
    void everyAddressIsAnIpv4AddressAndNoneIsALoopbackOrLinkLocalOne() {
        // The list may be empty (no network); whatever is there must be usable by another computer.
        for (String address : LocalAddresses.ipv4()) {
            assertThat(address).matches("\\d{1,3}(\\.\\d{1,3}){3}");
            assertThat(address).doesNotStartWith("127.").doesNotStartWith("169.254.");
        }
    }
}
```

**game/src/test/java/worldsim/game/SessionTcpTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.ConnectException;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import worldsim.net.GameClient;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Mode;
import worldsim.net.RejectedException;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/** Hosting and joining over real sockets on the loopback interface; runs under Gradle, not in the sandboxed scratch runner. */
class SessionTcpTest {

    private static final WorldGenConfig CONFIG = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            Thread.sleep(10);
        }
    }

    @Test
    void aHostAndAGuestShareOneWorldAndSeeEachOtherComeAndGo() throws Exception {
        try (Session host = Session.host(CONFIG, Speed.X5, "pw", 0, "Hosty")) {
            assertThat(host.port()).isGreaterThan(0);
            assertThat(host.hostLine()).startsWith("Hosting: others join at ").endsWith(":" + host.port());
            assertThat(host.client().mode()).isEqualTo(Mode.MULTIPLAYER);
            assertThat(host.client().nation()).isZero();

            Session guest = Session.join("127.0.0.1", host.port(), "Gus", "pw", GameClient.FIRST_FREE);
            assertThat(guest.client().nation()).isEqualTo(1);
            assertThat(guest.client().world().fingerprint()).isEqualTo(host.client().world().fingerprint());
            waitUntil(() -> host.client().players().size() == 2 && guest.client().players().size() == 2);
            long day = guest.client().snapshot().day();
            waitUntil(() -> guest.client().snapshot().day() > day + 2);

            guest.close();
            waitUntil(() -> host.client().players().contains(new PlayerInfo("Gus", 1, false)));
        }
    }

    @Test
    void closingTheHostEndsTheGuestsConnection() throws Exception {
        Session host = Session.host(CONFIG, Speed.X5, "", 0, "Hosty");
        Session guest = Session.join("127.0.0.1", host.port(), "Gus", "", GameClient.FIRST_FREE);
        host.close();
        waitUntil(() -> !guest.client().isConnected());
        assertThat(guest.client().disconnectReason()).isNotEmpty();
        guest.close();
    }

    @Test
    void aWrongPasswordNothingListeningAndAPortInUseAreAllExplained() throws Exception {
        try (Session host = Session.host(CONFIG, Speed.X5, "pw", 0, "Hosty")) {
            assertThatThrownBy(() -> Session.join("127.0.0.1", host.port(), "Gus", "nope", GameClient.FIRST_FREE))
                    .isInstanceOf(RejectedException.class)
                    .hasMessage("wrong password");
            assertThatThrownBy(() -> Session.host(CONFIG, Speed.X5, "", host.port(), "Other")).isInstanceOf(IOException.class);
        }
        assertThatThrownBy(() -> Session.join("127.0.0.1", 1, "Gus", "", GameClient.FIRST_FREE)).isInstanceOf(ConnectException.class);
    }
}
```

**game/src/test/java/worldsim/game/WorldSimAppTcpTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import worldsim.net.GameClient;
import worldsim.net.Mode;
import worldsim.net.Protocol;
import worldsim.net.TcpTransport;
import worldsim.server.DedicatedServer;
import worldsim.server.GameServer;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/** The window hosting and joining over real sockets; runs under Gradle, not in the sandboxed scratch runner. */
class WorldSimAppTcpTest {

    private static final WorldGenConfig SMALL = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);

    private static void waitUntil(BooleanSupplier condition) {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    private static String label(WorldSimApp app, String name) {
        Actor actor = app.hud().stage().getRoot().findActor(name);
        return ((Label) actor).getText().toString();
    }

    private static GameClient guest(int port) {
        try {
            return GameClient.connect(TcpTransport.connect("127.0.0.1", port, 2000), "Gus", "", GameClient.FIRST_FREE);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static DedicatedServer server(String password) throws IOException {
        return DedicatedServer.start(GameServer.Options.multiplayer(SMALL, Speed.X5, password), 0, line -> { });
    }

    @Test
    void aHostingWindowRunsAFixedSpeedWorldShowsItsPlayersAndWritesNoViewState(@TempDir Path dir) throws Exception {
        Path state = dir.resolve("view-state.properties");
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(
                new String[] {"--host", "--port", "0", "--speed", "5", "--name", "Hosty", "--state", state.toString()}));
        String[] seen = new String[3];
        HeadlessHarness.run(app, 1280, 800, 6, listener -> {
            assertThat(app.client().mode()).isEqualTo(Mode.MULTIPLAYER);
            assertThat(app.client().speed()).isEqualTo(Speed.X5);
            assertThat(app.client().nation()).isZero();
            assertThat(app.session().port()).isGreaterThan(0);
            assertThat(app.hud().stage().getRoot().findActor("pause").isVisible()).isFalse();
            app.inputHandler().keyDown(com.badlogic.gdx.Input.Keys.SPACE);
            try (GameClient guest = guest(app.session().port())) {
                assertThat(guest.nation()).isEqualTo(1);
                waitUntil(() -> app.client().players().size() == 2);
                app.render();
                seen[0] = label(app, "you");
                seen[1] = label(app, "side");
            }
            waitUntil(() -> app.client().players().stream().noneMatch(player -> player.name().equals("Gus") && player.connected()));
            seen[2] = String.valueOf(app.client().isPaused());
        });
        assertThat(seen[0]).startsWith("You lead ");
        assertThat(seen[1]).contains("Hosting: others join at ").contains("Hosty - ").contains("Gus - ");
        assertThat(seen[2]).as("space does nothing in a multiplayer world").isEqualTo("false");
        assertThat(Files.exists(state)).as("only a solo world saves its view").isFalse();
    }

    @Test
    void aJoiningWindowWatchesTheWorldOfAnotherServerAndSaysSoWhenItEnds(@TempDir Path dir) throws Exception {
        Path state = dir.resolve("view-state.properties");
        DedicatedServer server = server("");
        try {
            WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {
                "--join", "127.0.0.1:" + server.port(), "--name", "Wanda", "--nation", "spectate", "--state", state.toString()}));
            String[] seen = new String[3];
            HeadlessHarness.run(app, 1280, 800, 6, listener -> {
                assertThat(app.client().nation()).isEqualTo(Protocol.SPECTATOR);
                assertThat(app.world().fingerprint()).isEqualTo(server.server().world().fingerprint());
                long day = app.client().snapshot().day();
                waitUntil(() -> app.client().snapshot().day() > day + 2);
                app.render();
                seen[0] = label(app, "you");
                server.close();
                waitUntil(() -> !app.client().isConnected());
                app.render();
                seen[1] = label(app, "side");
                seen[2] = String.valueOf(app.hud().stage().getRoot().findActor("pause").isVisible());
            });
            assertThat(seen[0]).isEqualTo("Watching");
            assertThat(seen[1]).startsWith("Disconnected: ");
            assertThat(seen[2]).isEqualTo("false");
            assertThat(Files.exists(state)).isFalse();
        } finally {
            server.close();
        }
    }

    @Test
    void joiningAServerThatRefusesFailsWithAReadableMessage(@TempDir Path dir) throws Exception {
        try (DedicatedServer server = server("secret")) {
            WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {
                "--join", "127.0.0.1:" + server.port(), "--password", "wrong", "--state", dir.resolve("s").toString()}));
            assertThatThrownBy(() -> HeadlessHarness.run(app, 2))
                    .isInstanceOf(AssertionError.class)
                    .hasMessageContaining("cannot join 127.0.0.1:" + server.port() + ": wrong password");
        }
    }

    @Test
    void hostingOnAPortThatIsTakenFailsWithAReadableMessage(@TempDir Path dir) throws Exception {
        try (DedicatedServer server = server("")) {
            WorldSimApp app = new WorldSimApp(LaunchOptions.parse(
                    new String[] {"--host", "--port", String.valueOf(server.port()), "--state", dir.resolve("s").toString()}));
            assertThatThrownBy(() -> HeadlessHarness.run(app, 2))
                    .isInstanceOf(AssertionError.class)
                    .hasMessageContaining("cannot host on port " + server.port());
        }
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: FAIL at `:game:compileTestJava` with `cannot find symbol` for `SessionText`, `LocalAddresses`, `SessionException`, `Session.host`, `Hud.setSession` and the new `LaunchOptions` accessors.

- [ ] **Step 3: Implement**

**game/src/main/java/worldsim/game/SessionException.java**

```java
package worldsim.game;

/** The world could not be started or joined; the message is for the person at the keyboard. */
public final class SessionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public SessionException(String message, Throwable cause) {
        super(message, cause);
    }
}
```

**game/src/main/java/worldsim/game/LocalAddresses.java**

```java
package worldsim.game;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The addresses other computers on the same network can use to reach this one. */
final class LocalAddresses {

    private LocalAddresses() {}

    /** IPv4 addresses of the network interfaces that are up, private-network addresses first; empty if none can be found. */
    static List<String> ipv4() {
        List<String> privateOnes = new ArrayList<>();
        List<String> others = new ArrayList<>();
        try {
            for (NetworkInterface network : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!network.isUp() || network.isLoopback() || network.isVirtual()) {
                    continue;
                }
                for (InetAddress address : Collections.list(network.getInetAddresses())) {
                    if (address instanceof Inet4Address && !address.isLoopbackAddress() && !address.isLinkLocalAddress()) {
                        (address.isSiteLocalAddress() ? privateOnes : others).add(address.getHostAddress());
                    }
                }
            }
        } catch (SocketException e) {
            return List.of();
        }
        privateOnes.addAll(others);
        return privateOnes;
    }
}
```

**game/src/main/java/worldsim/game/SessionText.java**

```java
package worldsim.game;

import java.util.ArrayList;
import java.util.List;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Protocol;

/** The words about who is playing, for the top bar and the side panel. Pure, so it can be tested without a window. */
final class SessionText {

    private SessionText() {}

    /** "You lead Varnis", or "Watching" for a spectator. */
    static String you(int nation, List<NationInfo> nations) {
        if (nation == Protocol.SPECTATOR) {
            return "Watching";
        }
        return "You lead " + nationName(nation, nations);
    }

    /**
     * The text of the side panel: a notice if the connection ended, in a multiplayer world how to
     * join (when hosting) and the list of players. Empty when there is nothing to say (solo play).
     */
    static String sidePanel(
            boolean multiplayer, String hostLine, String disconnectReason, List<PlayerInfo> players, List<NationInfo> nations) {
        List<String> lines = new ArrayList<>();
        if (!disconnectReason.isEmpty()) {
            lines.add("Disconnected: " + disconnectReason);
        }
        if (multiplayer) {
            if (!hostLine.isEmpty()) {
                lines.add(hostLine);
            }
            lines.add("Players");
            for (PlayerInfo player : players) {
                String role = player.nation() == Protocol.SPECTATOR ? "watching" : nationName(player.nation(), nations);
                lines.add("  " + player.name() + " - " + role + (player.connected() ? "" : " (away)"));
            }
        }
        return String.join("\n", lines);
    }

    private static String nationName(int nation, List<NationInfo> nations) {
        for (NationInfo info : nations) {
            if (info.nation() == nation) {
                return info.name();
            }
        }
        return "nation " + nation;
    }
}
```

Replace `LaunchOptions.java`:

**game/src/main/java/worldsim/game/LaunchOptions.java**

```java
package worldsim.game;

import java.nio.file.Path;
import worldsim.net.GameClient;
import worldsim.net.Protocol;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/**
 * Parsed command-line options of the viewer.
 *
 * @param config     the world to generate and simulate (solo and host)
 * @param resume     true to restore the saved view state (and re-simulate to its day) on start; solo only
 * @param statePath  where the view state is saved and loaded (solo only)
 * @param stylePath  a style file to read instead of the built-in one (and to reload on F5), or null
 * @param help       true if usage was requested instead of opening the window
 * @param playMode   play alone, host a world for others, or join someone else's world
 * @param port       the port to host on, or the port of the server to join
 * @param speed      the fixed speed of a hosted world
 * @param password   the password a hosted world asks for, or the one to give when joining; empty for none
 * @param joinHost   the server to join (join only)
 * @param playerName the name other players see
 * @param nation     the nation to lead: a number, {@link Protocol#SPECTATOR} or {@link GameClient#FIRST_FREE}
 */
public record LaunchOptions(
        WorldGenConfig config,
        boolean resume,
        Path statePath,
        Path stylePath,
        boolean help,
        PlayMode playMode,
        int port,
        Speed speed,
        String password,
        String joinHost,
        String playerName,
        int nation) {

    /** How the window gets its world. */
    public enum PlayMode {
        SOLO,
        HOST,
        JOIN
    }

    public static final Path DEFAULT_STATE_PATH = Path.of("build", "dev", "view-state.properties");
    public static final String DEFAULT_PLAYER_NAME = "Player";

    public static String usage() {
        return """
                Usage: worldsim [options]
                  --seed <n>        world seed (default 1)
                  --solo            play alone (the default)
                  --host            host a world for others to join (see --port, --speed, --password)
                  --join <address>  join a world: host or host:port (see --name, --nation, --password)
                  --port <n>        port to host on (default %d)
                  --speed <1|2|5>   days per second of a hosted world, fixed for the whole game (default 1)
                  --password <text> password a hosted world asks for, or the one to give when joining
                  --name <text>     your name as other players see it (default %s)
                  --nation <n|auto|spectate>  the nation to lead when joining (default auto: the first free one)
                  --resume          restore the saved view and continue where it left off (solo only)
                  --state <file>    view state file (default build/dev/view-state.properties)
                  --style <file>    style file to use and reload with F5 (default: built-in)
                  --help            show this help""".formatted(Protocol.DEFAULT_PORT, DEFAULT_PLAYER_NAME);
    }

    /** Parses the arguments; throws {@link IllegalArgumentException} with a readable message if they are invalid. */
    public static LaunchOptions parse(String[] args) {
        long seed = 1;
        boolean resume = false;
        Path state = DEFAULT_STATE_PATH;
        Path style = null;
        boolean help = false;
        PlayMode playMode = null;
        int port = Protocol.DEFAULT_PORT;
        Speed speed = Speed.X1;
        String password = "";
        String joinHost = "";
        String name = DEFAULT_PLAYER_NAME;
        int nation = GameClient.FIRST_FREE;
        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            switch (option) {
                case "--help", "-h" -> help = true;
                case "--resume" -> resume = true;
                case "--seed" -> seed = parseLong(option, valueAfter(args, ++i, option));
                case "--state" -> state = Path.of(valueAfter(args, ++i, option));
                case "--style" -> style = Path.of(valueAfter(args, ++i, option));
                case "--solo" -> playMode = chooseMode(playMode, PlayMode.SOLO);
                case "--host" -> playMode = chooseMode(playMode, PlayMode.HOST);
                case "--join" -> {
                    playMode = chooseMode(playMode, PlayMode.JOIN);
                    String address = valueAfter(args, ++i, option);
                    int colon = address.lastIndexOf(':');
                    if (colon < 0) {
                        joinHost = address;
                    } else {
                        joinHost = address.substring(0, colon);
                        port = parsePort(address.substring(colon + 1));
                    }
                    if (joinHost.isBlank()) {
                        throw new IllegalArgumentException("--join expects host or host:port, got '" + address + "'");
                    }
                }
                case "--port" -> port = parsePort(valueAfter(args, ++i, option));
                case "--speed" -> speed = parseSpeed(valueAfter(args, ++i, option));
                case "--password" -> password = valueAfter(args, ++i, option);
                case "--name" -> name = valueAfter(args, ++i, option);
                case "--nation" -> nation = parseNation(valueAfter(args, ++i, option));
                default -> throw new IllegalArgumentException("unknown option: " + option);
            }
        }
        PlayMode mode = playMode == null ? PlayMode.SOLO : playMode;
        if (resume && mode != PlayMode.SOLO) {
            throw new IllegalArgumentException("--resume works only for a solo world");
        }
        return new LaunchOptions(
                WorldGenConfig.defaults(seed), resume, state, style, help, mode, port, speed, password, joinHost, name, nation);
    }

    private static PlayMode chooseMode(PlayMode current, PlayMode wanted) {
        if (current != null && current != wanted) {
            throw new IllegalArgumentException("choose only one of --solo, --host and --join");
        }
        return wanted;
    }

    private static String valueAfter(String[] args, int index, String option) {
        if (index >= args.length) {
            throw new IllegalArgumentException("missing value for " + option);
        }
        return args[index];
    }

    private static long parseLong(String option, String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " expects a whole number, got '" + text + "'");
        }
    }

    private static int parsePort(String text) {
        try {
            int port = Integer.parseInt(text);
            if (port < 0 || port > 65_535) {
                throw new NumberFormatException();
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("a port is a number from 0 to 65535, got '" + text + "'");
        }
    }

    private static Speed parseSpeed(String text) {
        return switch (text) {
            case "1" -> Speed.X1;
            case "2" -> Speed.X2;
            case "5" -> Speed.X5;
            default -> throw new IllegalArgumentException("--speed must be 1, 2 or 5, got '" + text + "'");
        };
    }

    private static int parseNation(String text) {
        switch (text) {
            case "auto":
                return GameClient.FIRST_FREE;
            case "spectate":
                return Protocol.SPECTATOR;
            default:
                try {
                    int nation = Integer.parseInt(text);
                    if (nation < 0) {
                        throw new NumberFormatException();
                    }
                    return nation;
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("--nation expects a nation number, auto or spectate, got '" + text + "'");
                }
        }
    }
}
```

Replace `Session.java` (adds `host`, `join`, `hostLine` and `port`; `solo` is unchanged):

**game/src/main/java/worldsim/game/Session.java**

```java
package worldsim.game;

import java.io.IOException;
import java.util.List;
import worldsim.net.GameClient;
import worldsim.net.InMemoryTransport;
import worldsim.net.Mode;
import worldsim.net.TcpTransport;
import worldsim.server.DedicatedServer;
import worldsim.server.GameServer;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/**
 * One way of playing: the {@link GameClient} the window reads from, plus whatever runs the world
 * behind it. Solo play runs a {@link GameServer} inside this process and joins it over an
 * in-memory connection, so the window has the same code path whether the world is local or not.
 */
final class Session implements AutoCloseable {

    /** The name a solo player joins under. */
    static final String SOLO_NAME = "You";

    /** Quick snapshots, so the buttons feel immediate; nothing here needs heartbeats or many connections. */
    private static final GameServer.Settings SOLO_SETTINGS = new GameServer.Settings(20, 5_000, 20_000, 10_000, 256, 4);

    private static final int CONNECT_TIMEOUT_MILLIS = 5_000;

    private final GameClient client;
    private final AutoCloseable backing;
    private final String hostLine;
    private final int port;

    private Session(GameClient client, AutoCloseable backing, String hostLine, int port) {
        this.client = client;
        this.backing = backing;
        this.hostLine = hostLine;
        this.port = port;
    }

    /**
     * A solo world. The server fast-forwards to {@code startDay} before the player joins, so a
     * resumed view sees the saved day at once.
     */
    static Session solo(WorldGenConfig config, long startDay, Speed speed, boolean paused) throws IOException {
        GameServer server = new GameServer(
                new GameServer.Options(config, Mode.SOLO, speed, paused, "", startDay),
                GameServer.CommandDecoder.NONE,
                SOLO_SETTINGS);
        server.start();
        try {
            InMemoryTransport.Pair pair = InMemoryTransport.pair(SOLO_NAME, "local server");
            server.accept(pair.second());
            GameClient client = GameClient.connect(
                    pair.first(), SOLO_NAME, "", GameClient.FIRST_FREE, GameClient.Timeouts.defaults(), server.world());
            return new Session(client, server, "", -1);
        } catch (IOException | RuntimeException e) {
            server.close();
            throw e;
        }
    }

    /**
     * A multiplayer world hosted by this process, open to other players on the port (0 picks a free
     * one). The host plays through an in-memory connection and leads the first free nation.
     */
    static Session host(WorldGenConfig config, Speed speed, String password, int port, String playerName) throws IOException {
        DedicatedServer dedicated = DedicatedServer.start(
                GameServer.Options.multiplayer(config, speed, password), port, line -> System.out.println("[server] " + line));
        try {
            InMemoryTransport.Pair pair = InMemoryTransport.pair(playerName, "local server");
            dedicated.server().accept(pair.second());
            GameClient client = GameClient.connect(
                    pair.first(), playerName, password, GameClient.FIRST_FREE, GameClient.Timeouts.defaults(), dedicated.server().world());
            return new Session(client, dedicated, hostLine(dedicated.port()), dedicated.port());
        } catch (IOException | RuntimeException e) {
            dedicated.close();
            throw e;
        }
    }

    /** Joins a world hosted elsewhere. Throws {@link IOException} with a readable reason if it cannot. */
    static Session join(String host, int port, String playerName, String password, int nation) throws IOException {
        TcpTransport transport = TcpTransport.connect(host, port, CONNECT_TIMEOUT_MILLIS);
        GameClient client = GameClient.connect(transport, playerName, password, nation);
        return new Session(client, () -> { }, "", -1);
    }

    private static String hostLine(int port) {
        List<String> addresses = LocalAddresses.ipv4();
        String where = addresses.isEmpty() ? "this computer's address" : addresses.get(0);
        return "Hosting: others join at " + where + ":" + port;
    }

    GameClient client() {
        return client;
    }

    /** A line telling the host how others can join, or an empty string if this session is not hosting. */
    String hostLine() {
        return hostLine;
    }

    /** The port a hosted world listens on, or -1. */
    int port() {
        return port;
    }

    @Override
    public void close() {
        client.close();
        try {
            backing.close();
        } catch (Exception e) {
            throw new IllegalStateException("could not stop the world cleanly", e);
        }
    }
}
```

Replace `Hud.java` (adds the "you" label in the top bar, the side panel, `setClockControlsVisible` and `setSession`):

**game/src/main/java/worldsim/game/Hud.java**

```java
package worldsim.game;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import java.util.EnumMap;
import java.util.Map;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

/**
 * The user interface drawn over the map: a top bar with the date, pause, speed and population, a
 * province panel on the right (shown while a province is selected) and the map mode buttons.
 */
public final class Hud {

    /** What the buttons do. */
    public interface Actions {
        void togglePause();

        void setSpeed(Speed speed);

        void setMode(MapMode mode);
    }

    private static final float PAD = 8f;
    private static final float PANEL_WIDTH = 340f;

    private final Stage stage = new Stage(new ScreenViewport());
    private final Skin skin;
    private final Label dateLabel;
    private final Label statusLabel;
    private final Label populationLabel;
    private final Label youLabel;
    private final Table sidePanel;
    private final Label sideLabel;
    private final TextButton pauseButton;
    private final Map<Speed, TextButton> speedButtons = new EnumMap<>(Speed.class);
    private final Map<MapMode, TextButton> modeButtons = new EnumMap<>(MapMode.class);
    private final Table provincePanel;
    private final Label provinceTitle;
    private final Label provinceBody;

    public Hud(Style style, Actions actions) {
        skin = UiSkin.create(style);
        dateLabel = new Label("", skin);
        dateLabel.setName("date");
        statusLabel = new Label("", skin);
        statusLabel.setName("status");
        populationLabel = new Label("", skin);
        populationLabel.setName("population");
        youLabel = new Label("", skin);
        youLabel.setName("you");
        sideLabel = new Label("", skin);
        sideLabel.setName("side");
        sidePanel = new Table(skin);
        sidePanel.setBackground("panel");
        sidePanel.pad(PAD);
        sidePanel.add(sideLabel).left();
        sidePanel.setVisible(false);

        pauseButton = button("Pause", "pause");
        pauseButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                actions.togglePause();
            }
        });

        Table bar = new Table(skin);
        bar.setBackground("panel");
        bar.pad(PAD);
        bar.add(dateLabel).left().width(260f);
        bar.add(statusLabel).left().width(150f);
        bar.add(pauseButton).padRight(PAD).width(90f);
        for (Speed speed : Speed.values()) {
            TextButton speedButton = button(HudText.speed(speed), "speed-" + speed.name());
            speedButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    actions.setSpeed(speed);
                }
            });
            speedButtons.put(speed, speedButton);
            bar.add(speedButton).padRight(PAD / 2).width(56f);
        }
        bar.add(youLabel).padLeft(PAD * 2).left();
        bar.add().expandX();
        bar.add(populationLabel).right();

        provinceTitle = new Label("", skin);
        provinceTitle.setName("province-title");
        provinceBody = new Label("", skin);
        provinceBody.setName("province-body");
        provincePanel = new Table(skin);
        provincePanel.setBackground("panel");
        provincePanel.pad(PAD);
        provincePanel.add(provinceTitle).left().padBottom(PAD).row();
        provincePanel.add(provinceBody).left();
        provincePanel.setVisible(false);

        Table modes = new Table(skin);
        for (MapMode mode : MapMode.values()) {
            TextButton modeButton = button(mode.label(), "mode-" + mode.name());
            modeButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    actions.setMode(mode);
                }
            });
            modeButtons.put(mode, modeButton);
            modes.add(modeButton).padRight(PAD / 2).width(110f);
        }

        Table root = new Table();
        root.setFillParent(true);
        root.top();
        root.add(bar).growX().colspan(2);
        root.row();
        root.add(sidePanel).top().left().pad(PAD).expand();
        root.add(provincePanel).top().right().width(PANEL_WIDTH).pad(PAD).expandY();
        root.row();
        root.add(modes).left().colspan(2).pad(PAD);
        stage.addActor(root);
    }

    private TextButton button(String text, String name) {
        TextButton button = new TextButton(text, skin);
        button.setName(name);
        button.setProgrammaticChangeEvents(false);
        return button;
    }

    public Stage stage() {
        return stage;
    }

    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    /**
     * Refreshes every label and button state from the latest simulation state.
     *
     * @param panel what to show about the selected province, or null if none is selected
     */
    public void update(Snapshot snapshot, boolean paused, Speed speed, MapMode mode, ProvincePanelModel.Panel panel) {
        dateLabel.setText(HudText.date(snapshot));
        statusLabel.setText(HudText.status(paused, speed));
        populationLabel.setText(HudText.population(snapshot));
        pauseButton.setText(paused ? "Play" : "Pause");
        for (Map.Entry<Speed, TextButton> entry : speedButtons.entrySet()) {
            entry.getValue().setChecked(entry.getKey() == speed);
        }
        for (Map.Entry<MapMode, TextButton> entry : modeButtons.entrySet()) {
            entry.getValue().setChecked(entry.getKey() == mode);
        }
        provincePanel.setVisible(panel != null);
        if (panel != null) {
            provinceTitle.setText(panel.title());
            provinceBody.setText(panel.body());
        }
    }

    /** Shows or hides the pause and speed buttons (a multiplayer world has a fixed speed). */
    public void setClockControlsVisible(boolean visible) {
        pauseButton.setVisible(visible);
        for (TextButton speedButton : speedButtons.values()) {
            speedButton.setVisible(visible);
        }
    }

    /**
     * Sets the words about who is playing.
     *
     * @param you       what the top bar says about this player (for example "You lead Varnis")
     * @param sideText  the side panel's text; the panel is hidden when it is empty
     */
    public void setSession(String you, String sideText) {
        youLabel.setText(you);
        sideLabel.setText(sideText);
        sidePanel.setVisible(!sideText.isEmpty());
    }

    public void draw(float delta) {
        stage.act(delta);
        stage.draw();
    }

    public void dispose() {
        stage.dispose();
        skin.dispose();
    }
}
```

Replace `WorldSimApp.java` (opens the session for the chosen play mode, wraps failures in `SessionException`, hides the clock controls and ignores Space in multiplayer, feeds the top bar and side panel each frame, saves the view state only in solo play):

**game/src/main/java/worldsim/game/WorldSimApp.java**

```java
package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.ScreenUtils;
import java.io.IOException;
import java.io.UncheckedIOException;
import worldsim.net.GameClient;
import worldsim.net.Mode;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;

/**
 * The viewer application: generates the world, runs the simulation and draws the map. The view
 * state is saved every {@link #SAVE_INTERVAL_SECONDS} seconds and on exit; started with
 * {@code --resume}, it re-simulates to the saved day and restores the view.
 */
public final class WorldSimApp extends ApplicationAdapter {

    /** How often the view state is written while the window is open. */
    static final float SAVE_INTERVAL_SECONDS = 2f;

    /** While the happiness map shows, its colours are recomputed at most this often (in seconds) as days pass. */
    static final float COLOR_REFRESH_SECONDS = 0.25f;

    private final LaunchOptions options;
    private float secondsSinceSave;
    private Style style;
    private World world;
    private Session session;
    private GameClient client;
    private HexLayout layout;
    private CameraModel cameraModel;
    private OrthographicCamera camera;
    private MapMesh mapMesh;
    private OverlayRenderer overlay;
    private Hud hud;
    private int selectedProvince = -1;
    private MapMode mode = MapMode.TERRAIN;
    private long coloredDay;
    private float secondsSinceColors;
    private MapInputHandler input;

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void create() {
        style = loadStyle();
        ViewState saved = options.resume() ? ViewStateFile.load(options.statePath()).orElse(null) : null;
        WorldGenConfig config = saved == null ? options.config() : WorldGenConfig.defaults(saved.seed());
        session = openSession(config, saved);
        client = session.client();
        world = client.world();
        layout = new HexLayout(world.grid(), 1.0);
        cameraModel = new CameraModel(
                layout.worldWidth(), layout.worldHeight(), Math.max(1, Gdx.graphics.getWidth()), Math.max(1, Gdx.graphics.getHeight()));
        camera = new OrthographicCamera();
        mapMesh = new MapMesh(world.grid(), layout);
        overlay = new OverlayRenderer(world, layout, style);
        refreshColors();
        input = new MapInputHandler(cameraModel, new MapInputHandler.Listener() {
            @Override
            public void modeSelected(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }

            @Override
            public void clicked(int screenX, int screenY) {
                selectedProvince = MapPicker.provinceAt(world, layout, cameraModel, screenX, screenY);
            }

            @Override
            public void togglePause() {
                WorldSimApp.this.togglePause();
            }

            @Override
            public void reloadStyle() {
                style = loadStyle();
                overlay.setStyle(style);
                refreshColors();
                hud.dispose();
                hud = newHud();
                Gdx.input.setInputProcessor(new InputMultiplexer(hud.stage(), input));
            }

            @Override
            public void clearSelection() {
                selectedProvince = -1;
            }
        });
        hud = newHud();
        Gdx.input.setInputProcessor(new InputMultiplexer(hud.stage(), input));
        if (saved != null) {
            mode = saved.mode();
            selectedProvince = saved.selectedProvince() < world.provinces().size() ? saved.selectedProvince() : -1;
            cameraModel.set(saved.cameraX(), saved.cameraY(), saved.zoom());
            refreshColors();
        }
    }

    private Session openSession(WorldGenConfig config, ViewState saved) {
        try {
            return switch (options.playMode()) {
                case SOLO -> saved == null
                        ? Session.solo(config, 0, Speed.X1, true)
                        : Session.solo(config, saved.day(), saved.speed(), saved.paused());
                case HOST -> Session.host(config, options.speed(), options.password(), options.port(), options.playerName());
                case JOIN -> Session.join(options.joinHost(), options.port(), options.playerName(), options.password(), options.nation());
            };
        } catch (IOException e) {
            String where = options.joinHost() + ":" + options.port();
            throw new SessionException(switch (options.playMode()) {
                case SOLO -> "cannot start the world: " + e.getMessage();
                case HOST -> "cannot host on port " + options.port() + ": " + e.getMessage();
                case JOIN -> "cannot join " + where + ": " + e.getMessage();
            }, e);
        }
    }

    /** The current view as a state that {@code --resume} can restore. */
    ViewState captureViewState() {
        return new ViewState(
                world.seed(), client.snapshot().day(), client.speed(), client.isPaused(), mode,
                cameraModel.centerX(), cameraModel.centerY(), cameraModel.zoom(), selectedProvince);
    }

    void saveViewState() {
        if (options.playMode() != LaunchOptions.PlayMode.SOLO) {
            return; // the saved view restores a solo world only
        }
        try {
            ViewStateFile.save(options.statePath(), captureViewState());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Hud newHud() {
        Hud created = new Hud(style, new Hud.Actions() {
            @Override
            public void togglePause() {
                WorldSimApp.this.togglePause();
            }

            @Override
            public void setSpeed(Speed speed) {
                client.setSpeed(speed);
            }

            @Override
            public void setMode(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }
        });
        created.setClockControlsVisible(client.mode() == Mode.SOLO);
        created.resize(cameraModel.viewWidth(), cameraModel.viewHeight());
        return created;
    }

    private void togglePause() {
        if (client.mode() != Mode.SOLO) {
            return; // the clock of a multiplayer world is fixed
        }
        if (client.isPaused()) {
            client.resume();
        } else {
            client.pause();
        }
    }

    private Style loadStyle() {
        if (options.stylePath() == null) {
            return Style.builtIn();
        }
        try {
            return Style.load(options.stylePath());
        } catch (IOException e) {
            throw new IllegalStateException("cannot read style file " + options.stylePath(), e);
        }
    }

    private void refreshColors() {
        Snapshot snapshot = client.snapshot();
        mapMesh.setColors(TileColorizer.colors(world, mode, snapshot, style));
        coloredDay = snapshot.day();
        secondsSinceColors = 0;
    }

    /** The happiness map depends on the simulation, so it is recomputed as days pass (not every frame: it touches every tile). */
    private void keepHappinessMapCurrent(Snapshot snapshot, float delta) {
        secondsSinceColors += delta;
        if (mode == MapMode.HAPPINESS && snapshot.day() != coloredDay && secondsSinceColors >= COLOR_REFRESH_SECONDS) {
            refreshColors();
        }
    }

    @Override
    public void resize(int width, int height) {
        if (width > 0 && height > 0) {
            cameraModel.resize(width, height);
            hud.resize(width, height);
        }
    }

    @Override
    public void render() {
        int background = style.color("ui.background");
        ScreenUtils.clear(
                ((background >> 16) & 0xff) / 255f, ((background >> 8) & 0xff) / 255f, (background & 0xff) / 255f, 1f);
        double zoom = cameraModel.zoom();
        camera.setToOrtho(false, (float) (cameraModel.viewWidth() / zoom), (float) (cameraModel.viewHeight() / zoom));
        camera.position.set((float) cameraModel.centerX(), (float) cameraModel.centerY(), 0f);
        camera.update();
        mapMesh.render(camera.combined);
        overlay.draw(camera, cameraModel, client.snapshot(), selectedProvince);
        Snapshot snapshot = client.snapshot();
        keepHappinessMapCurrent(snapshot, Gdx.graphics.getDeltaTime());
        ProvincePanelModel.Panel panel =
                selectedProvince < 0 ? null : ProvincePanelModel.of(world, snapshot, selectedProvince);
        hud.update(snapshot, client.isPaused(), client.speed(), mode, panel);
        hud.setSession(
                SessionText.you(client.nation(), client.nations()),
                SessionText.sidePanel(
                        client.mode() == Mode.MULTIPLAYER,
                        session.hostLine(),
                        client.disconnectReason(),
                        client.players(),
                        client.nations()));
        hud.draw(Gdx.graphics.getDeltaTime());
        secondsSinceSave += Gdx.graphics.getDeltaTime();
        if (secondsSinceSave >= SAVE_INTERVAL_SECONDS) {
            secondsSinceSave = 0;
            saveViewState();
        }
    }

    @Override
    public void dispose() {
        saveViewState();
        session.close();
        mapMesh.dispose();
        overlay.dispose();
        hud.dispose();
    }

    /** The input handler, for tests. */
    MapInputHandler inputHandler() {
        return input;
    }

    CameraModel cameraModel() {
        return cameraModel;
    }

    MapMode mode() {
        return mode;
    }

    long coloredDay() {
        return coloredDay;
    }

    GameClient client() {
        return client;
    }

    Session session() {
        return session;
    }

    World world() {
        return world;
    }

    HexLayout layout() {
        return layout;
    }

    int selectedProvince() {
        return selectedProvince;
    }

    Hud hud() {
        return hud;
    }
}
```

Replace `Main.java` (prints a readable error for a `SessionException`):

**desktop/src/main/java/worldsim/desktop/Main.java**

```java
package worldsim.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import worldsim.game.LaunchOptions;
import worldsim.game.SessionException;
import worldsim.game.WorldSimApp;

/** Opens the viewer window. */
public final class Main {

    private Main() {}

    public static void main(String[] args) {
        LaunchOptions options;
        try {
            options = LaunchOptions.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            System.err.println(LaunchOptions.usage());
            System.exit(2);
            return;
        }
        if (options.help()) {
            System.out.println(LaunchOptions.usage());
            return;
        }
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("WorldSim");
        config.setWindowedMode(1280, 800);
        config.useVsync(true);
        config.setForegroundFPS(60);
        try {
            new Lwjgl3Application(new WorldSimApp(options), config);
        } catch (RuntimeException e) {
            SessionException failure = sessionFailure(e);
            if (failure == null) {
                throw e;
            }
            System.err.println("error: " + failure.getMessage());
            System.exit(1);
        }
    }

    /** The readable failure inside an exception that the window library may have wrapped, or null. */
    private static SessionException sessionFailure(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SessionException session) {
                return session;
            }
        }
        return null;
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: `BUILD SUCCESSFUL`; the new and changed tests `PASSED` with everything before them. Repeat `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:cleanTest :game:test` four more times (the socket tests use threads): `BUILD SUCCESSFUL` every time.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 461 tests `PASSED` in total (444 before this task), no compiler warnings.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run --args="--help"`

Expected: the usage text with the new options (`--solo`, `--host`, `--join`, `--port`, `--speed`, `--password`, `--name`, `--nation`) and no window.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add game desktop
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Host and join worlds from the command line, with a player list"
```

- [ ] **Step 6: Checkpoint 2 (the user runs it, one step at a time)**

Step A: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:installDist`, then ask Done or Not done (it builds the program that two windows can run side by side). Step B: ask the user to run `/Users/mullaguri.thanuj/projects/worldsim/desktop/build/install/desktop/bin/desktop --host --seed 1 --speed 5 --name Ada` in one terminal and `/Users/mullaguri.thanuj/projects/worldsim/desktop/build/install/desktop/bin/desktop --join 127.0.0.1 --name Bo` in another, and to check the table row for checkpoint 2 (same date in both windows, no Pause or speed buttons, "You lead ..." with different nations, the player list in both windows, the address line in Ada's, and that closing Ada's window makes Bo's side panel say "Disconnected: ..."); then Done or Not done. Step C: ask them to stop both windows, run `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:run --args="--seed 1 --speed 5"` in one terminal and the `--join 127.0.0.1 --name Bo` window in another, and check that the world runs and that the server terminal logs the join; then Done or Not done. If Not done, ask what is wrong and debug before Task 10. On Done for all three: `git -C /Users/mullaguri.thanuj/projects/worldsim push origin main`.

---

### Task 10: The start screen

**Files:**
- Modify: `game/src/main/java/worldsim/game/LaunchOptions.java` (adds `PlayMode.MENU`, the default when nothing chooses a mode; `Address` and `parseAddress`), `game/src/main/java/worldsim/game/UiSkin.java` (a text field style), `game/src/main/java/worldsim/game/WorldSimApp.java` (shows the start screen first when the mode is `MENU`), `scripts/dev.sh` (passes `--solo`)
- Create: `game/src/main/java/worldsim/game/StartRequest.java`, `game/src/main/java/worldsim/game/StartScreen.java`
- Test: `game/src/test/java/worldsim/game/LaunchOptionsTest.java` (changed), `game/src/test/java/worldsim/game/StartRequestTest.java`, `game/src/test/java/worldsim/game/StartScreenTest.java`, `game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java` (changed: its launches add `--solo`; new menu tests), `game/src/test/java/worldsim/game/WorldSimAppTcpTest.java` (changed: two new menu flows)

**Interfaces:**
- Consumes: `LaunchOptions`, `Session.solo`, `Session.host`, `Session.join`, `SessionException` (Tasks 8 and 9); `Style` (M2.1).
- Produces: `LaunchOptions.PlayMode.MENU` (chosen when none of `--solo`, `--host`, `--join`, `--seed` or `--resume` is given). `record StartRequest(LaunchOptions.PlayMode mode, long seed, int port, Speed speed, String password, String joinHost, String name, int nation)` (package-private; what the window starts a session with) with `static Outcome solo(String name, String seed)`, `host(String name, String seed, String port, Speed speed, String password)`, `join(String name, String address, String password, int nation)` (each an `Outcome(StartRequest request, String problem)`: either a request or a problem in plain words), `static StartRequest from(LaunchOptions)` and `withSeed(long)`. `final class StartScreen` with the three forms: fields `name`, `seed`, `host-port`, `host-password`, `join-address`, `join-password`; buttons Play alone, Host a world, Join, the speed buttons 1x 2x 5x and the nation choice ("First free nation" or "Just watch"); `showStatus(String text, boolean error)`, `setBusy(boolean)` (clicks are ignored while busy), `stage()`, `resize`, `draw` and `dispose`. The window starts the chosen session on a background thread, shows "Starting..." meanwhile, and on a `SessionException` puts its message on the start screen (so a wrong address or password can be fixed without restarting).
- Behaviour: `scripts/dev.sh` adds `--solo` to the game arguments unless the user passed `--solo`, `--host` or `--join`, so every hot reload goes straight back into the world.

- [ ] **Step 1: Write the failing tests**

`StartRequestTest` and `StartScreenTest` check validation in plain words, the values handed over by each button, the defaults taken from the command line, and that a busy screen ignores clicks. The smoke tests now launch with `--solo` and gain menu flows (the start screen shows first and Play alone enters the world; an invalid form shows its problem and starts nothing; closing the window on the start screen is harmless). The socket tests gain hosting from the start screen and joining from it (a refusal is shown on the screen; once the problem is fixed the window enters the world).

**game/src/test/java/worldsim/game/LaunchOptionsTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LaunchOptionsTest {

    @Test
    void defaultsAreSeedOneNoResumeAndTheDefaultStatePath() {
        LaunchOptions options = LaunchOptions.parse(new String[0]);
        assertThat(options.config().seed()).isEqualTo(1);
        assertThat(options.config().width()).isEqualTo(200);
        assertThat(options.resume()).isFalse();
        assertThat(options.statePath()).isEqualTo(LaunchOptions.DEFAULT_STATE_PATH);
        assertThat(options.stylePath()).isNull();
        assertThat(options.help()).isFalse();
    }

    @Test
    void everyOptionIsParsed() {
        LaunchOptions options = LaunchOptions.parse(
                new String[] {"--seed", "42", "--resume", "--state", "/tmp/s.properties", "--style", "/tmp/style.properties"});
        assertThat(options.config().seed()).isEqualTo(42);
        assertThat(options.resume()).isTrue();
        assertThat(options.statePath()).isEqualTo(Path.of("/tmp/s.properties"));
        assertThat(options.stylePath()).isEqualTo(Path.of("/tmp/style.properties"));
    }

    @Test
    void helpIsRecognised() {
        assertThat(LaunchOptions.parse(new String[] {"--help"}).help()).isTrue();
        assertThat(LaunchOptions.parse(new String[] {"-h"}).help()).isTrue();
        assertThat(LaunchOptions.usage()).contains("--seed", "--resume", "--state", "--style");
    }

    @Test
    void badInputGivesAReadableMessage() {
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--zoom"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown option: --zoom");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--seed"}))
                .hasMessage("missing value for --seed");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--seed", "abc"}))
                .hasMessage("--seed expects a whole number, got 'abc'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--state"}))
                .hasMessage("missing value for --state");
    }

    @Test
    void withNothingSaidTheStartScreenShowsAndTheMultiplayerDefaultsAreReady() {
        LaunchOptions options = LaunchOptions.parse(new String[0]);
        assertThat(options.playMode()).isEqualTo(LaunchOptions.PlayMode.MENU);
        assertThat(options.port()).isEqualTo(worldsim.net.Protocol.DEFAULT_PORT);
        assertThat(options.speed()).isEqualTo(worldsim.sim.Speed.X1);
        assertThat(options.password()).isEmpty();
        assertThat(options.playerName()).isEqualTo("Player");
        assertThat(options.nation()).isEqualTo(worldsim.net.GameClient.FIRST_FREE);
    }

    @Test
    void hostingTakesAPortASpeedAndAPassword() {
        LaunchOptions options = LaunchOptions.parse(
                new String[] {"--host", "--port", "5000", "--speed", "5", "--password", "pw", "--name", "Ada", "--seed", "9"});
        assertThat(options.playMode()).isEqualTo(LaunchOptions.PlayMode.HOST);
        assertThat(options.port()).isEqualTo(5000);
        assertThat(options.speed()).isEqualTo(worldsim.sim.Speed.X5);
        assertThat(options.password()).isEqualTo("pw");
        assertThat(options.playerName()).isEqualTo("Ada");
        assertThat(options.config().seed()).isEqualTo(9);
    }

    @Test
    void joiningTakesAHostWithAnOptionalPortAndANationChoice() {
        LaunchOptions plain = LaunchOptions.parse(new String[] {"--join", "example.org"});
        assertThat(plain.playMode()).isEqualTo(LaunchOptions.PlayMode.JOIN);
        assertThat(plain.joinHost()).isEqualTo("example.org");
        assertThat(plain.port()).isEqualTo(worldsim.net.Protocol.DEFAULT_PORT);

        LaunchOptions withPort = LaunchOptions.parse(new String[] {"--join", "192.168.1.5:5000", "--nation", "3"});
        assertThat(withPort.joinHost()).isEqualTo("192.168.1.5");
        assertThat(withPort.port()).isEqualTo(5000);
        assertThat(withPort.nation()).isEqualTo(3);

        assertThat(LaunchOptions.parse(new String[] {"--join", "h", "--nation", "spectate"}).nation())
                .isEqualTo(worldsim.net.Protocol.SPECTATOR);
        assertThat(LaunchOptions.parse(new String[] {"--join", "h", "--nation", "auto"}).nation())
                .isEqualTo(worldsim.net.GameClient.FIRST_FREE);
    }

    @Test
    void conflictingOrMisplacedOptionsAreExplained() {
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--host", "--join", "h"}))
                .hasMessage("choose only one of --solo, --host and --join");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--solo", "--host"}))
                .hasMessage("choose only one of --solo, --host and --join");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--host", "--resume"}))
                .hasMessage("--resume works only for a solo world");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--join", ":5000"}))
                .hasMessage("--join expects host or host:port, got ':5000'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--join", "h:99999"}))
                .hasMessage("a port is a number from 0 to 65535, got '99999'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--speed", "max"}))
                .hasMessage("--speed must be 1, 2 or 5, got 'max'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--nation", "-2"}))
                .hasMessage("--nation expects a nation number, auto or spectate, got '-2'");
        assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--nation", "x"}))
                .hasMessageContaining("got 'x'");
        assertThat(LaunchOptions.usage()).contains("--host", "--join", "--port", "--speed", "--password", "--name", "--nation");
    }

    @Test
    void aSeedOrResumeOrSoloSkipsTheStartScreenButOtherOptionsDoNot() {
        assertThat(LaunchOptions.parse(new String[] {"--seed", "4"}).playMode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
        assertThat(LaunchOptions.parse(new String[] {"--resume"}).playMode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
        assertThat(LaunchOptions.parse(new String[] {"--solo"}).playMode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
        assertThat(LaunchOptions.parse(new String[] {"--name", "Ada", "--port", "5000", "--password", "x"}).playMode())
                .isEqualTo(LaunchOptions.PlayMode.MENU);
        assertThat(LaunchOptions.parse(new String[] {"--state", "/tmp/s", "--style", "/tmp/y"}).playMode())
                .isEqualTo(LaunchOptions.PlayMode.MENU);
    }

    @Test
    void anAddressIsAHostWithAnOptionalPort() {
        assertThat(LaunchOptions.parseAddress("example.org", 47200)).isEqualTo(new LaunchOptions.Address("example.org", 47200));
        assertThat(LaunchOptions.parseAddress(" 10.0.0.5:6000 ", 47200)).isEqualTo(new LaunchOptions.Address("10.0.0.5", 6000));
        assertThatThrownBy(() -> LaunchOptions.parseAddress("", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LaunchOptions.parseAddress("h:x", 1)).hasMessageContaining("got 'x'");
    }
}
```

**game/src/test/java/worldsim/game/StartRequestTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import worldsim.net.GameClient;
import worldsim.net.Protocol;
import worldsim.sim.Speed;

class StartRequestTest {

    @Test
    void aSoloRequestNeedsANameAndAWholeNumberSeed() {
        StartRequest.Outcome ok = StartRequest.solo("  Ada ", " 42 ");
        assertThat(ok.ok()).isTrue();
        assertThat(ok.request()).isEqualTo(new StartRequest(
                LaunchOptions.PlayMode.SOLO, 42, Protocol.DEFAULT_PORT, Speed.X1, "", "", "Ada", GameClient.FIRST_FREE));
        assertThat(StartRequest.solo("", "1").problem()).isEqualTo("Please type your name.");
        assertThat(StartRequest.solo("   ", "1").ok()).isFalse();
        assertThat(StartRequest.solo("x".repeat(25), "1").problem()).isEqualTo("The name can have at most 24 characters.");
        assertThat(StartRequest.solo("Ada", "abc").problem()).isEqualTo("The world seed must be a whole number.");
        assertThat(StartRequest.solo("Ada", "").ok()).isFalse();
        assertThat(StartRequest.solo("Ada", "-7").request().seed()).isEqualTo(-7);
    }

    @Test
    void aHostRequestCarriesTheSeedPortSpeedAndPassword() {
        StartRequest request = StartRequest.host("Ada", "5", "6000", Speed.X5, "pw").request();
        assertThat(request).isEqualTo(new StartRequest(
                LaunchOptions.PlayMode.HOST, 5, 6000, Speed.X5, "pw", "", "Ada", GameClient.FIRST_FREE));
        assertThat(StartRequest.host("Ada", "5", "", Speed.X2, "").request().port()).as("a blank port means the default").isEqualTo(Protocol.DEFAULT_PORT);
        assertThat(StartRequest.host("Ada", "5", "0", Speed.X1, "").request().port()).isZero();
    }

    @Test
    void badHostFormsAreExplained() {
        assertThat(StartRequest.host("Ada", "5", "70000", Speed.X1, "").problem()).isEqualTo("The port must be a number from 0 to 65535.");
        assertThat(StartRequest.host("Ada", "5", "port", Speed.X1, "").problem()).isEqualTo("The port must be a number from 0 to 65535.");
        assertThat(StartRequest.host("Ada", "x", "6000", Speed.X1, "").problem()).isEqualTo("The world seed must be a whole number.");
        assertThat(StartRequest.host("", "5", "6000", Speed.X1, "").problem()).isEqualTo("Please type your name.");
        assertThat(StartRequest.host("Ada", "5", "6000", Speed.X1, "p".repeat(65)).problem()).contains("at most 64");
    }

    @Test
    void aJoinRequestSplitsTheAddressAndKeepsTheNationChoice() {
        StartRequest request = StartRequest.join("Bo", " 192.168.1.5:5000 ", "pw", Protocol.SPECTATOR).request();
        assertThat(request.mode()).isEqualTo(LaunchOptions.PlayMode.JOIN);
        assertThat(request.joinHost()).isEqualTo("192.168.1.5");
        assertThat(request.port()).isEqualTo(5000);
        assertThat(request.password()).isEqualTo("pw");
        assertThat(request.nation()).isEqualTo(Protocol.SPECTATOR);
        assertThat(request.name()).isEqualTo("Bo");
        assertThat(StartRequest.join("Bo", "example.org", "", GameClient.FIRST_FREE).request().port()).isEqualTo(Protocol.DEFAULT_PORT);
    }

    @Test
    void badJoinFormsAreExplained() {
        assertThat(StartRequest.join("Bo", "", "", GameClient.FIRST_FREE).problem()).startsWith("Type the host's address");
        assertThat(StartRequest.join("Bo", ":5000", "", GameClient.FIRST_FREE).ok()).isFalse();
        assertThat(StartRequest.join("Bo", "host:99999", "", GameClient.FIRST_FREE).ok()).isFalse();
        assertThat(StartRequest.join("", "host", "", GameClient.FIRST_FREE).problem()).isEqualTo("Please type your name.");
    }

    @Test
    void theCommandLineBecomesTheSameKindOfRequest() {
        LaunchOptions options = LaunchOptions.parse(new String[] {"--join", "h:5000", "--name", "Cy", "--nation", "2", "--password", "p"});
        assertThat(StartRequest.from(options)).isEqualTo(new StartRequest(
                LaunchOptions.PlayMode.JOIN, 1, 5000, Speed.X1, "p", "h", "Cy", 2));
        assertThat(StartRequest.from(options).withSeed(9).seed()).isEqualTo(9);
    }
}
```

**game/src/test/java/worldsim/game/StartScreenTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.net.GameClient;
import worldsim.net.Protocol;
import worldsim.sim.Speed;

class StartScreenTest {

    /** Builds the screen inside a headless application, runs the check against it and disposes it. */
    private interface Check {
        void run(StartScreen screen, List<StartRequest> requests);
    }

    private static void withScreen(LaunchOptions options, Check check) {
        List<StartRequest> requests = new ArrayList<>();
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                StartScreen screen = new StartScreen(Style.builtIn(), options, requests::add);
                screen.resize(1280, 800);
                check.run(screen, requests);
                screen.draw(0.016f);
                screen.dispose();
            }
        }, 2);
    }

    private static Actor actor(StartScreen screen, String name) {
        Actor actor = screen.stage().getRoot().findActor(name);
        assertThat(actor).as(name).isNotNull();
        return actor;
    }

    private static void click(StartScreen screen, String name) {
        actor(screen, name).fire(new ChangeListener.ChangeEvent());
    }

    /** Picks one of the toggle buttons, as a mouse click would. */
    private static void choose(StartScreen screen, String name) {
        ((TextButton) actor(screen, name)).setChecked(true);
    }

    private static void type(StartScreen screen, String field, String text) {
        ((TextField) actor(screen, field)).setText(text);
    }

    private static String status(StartScreen screen) {
        return ((Label) actor(screen, "status")).getText().toString();
    }

    @Test
    void theFieldsStartWithTheCommandLineValues() {
        LaunchOptions options = LaunchOptions.parse(
                new String[] {"--name", "Ada", "--seed", "7", "--port", "6000", "--speed", "5", "--password", "pw", "--solo"});
        withScreen(options, (screen, requests) -> {
            assertThat(((TextField) actor(screen, "name")).getText()).isEqualTo("Ada");
            assertThat(((TextField) actor(screen, "seed")).getText()).isEqualTo("7");
            assertThat(((TextField) actor(screen, "host-port")).getText()).isEqualTo("6000");
            assertThat(((TextField) actor(screen, "host-password")).getText()).isEqualTo("pw");
            assertThat(((TextButton) actor(screen, "speed-5")).isChecked()).isTrue();
            assertThat(((TextButton) actor(screen, "speed-1")).isChecked()).isFalse();
            assertThat(((TextButton) actor(screen, "nation-auto")).isChecked()).isTrue();
        });
    }

    @Test
    void playingAloneHandsOverASoloRequest() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            type(screen, "name", "Ada");
            type(screen, "seed", "12");
            click(screen, "solo");
            assertThat(requests).hasSize(1);
            assertThat(requests.get(0).mode()).isEqualTo(LaunchOptions.PlayMode.SOLO);
            assertThat(requests.get(0).seed()).isEqualTo(12);
            assertThat(requests.get(0).name()).isEqualTo("Ada");
        });
    }

    @Test
    void hostingHandsOverThePortSpeedAndPassword() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            type(screen, "host-port", "5555");
            type(screen, "host-password", "secret");
            choose(screen, "speed-2");
            click(screen, "host");
            assertThat(requests).hasSize(1);
            StartRequest request = requests.get(0);
            assertThat(request.mode()).isEqualTo(LaunchOptions.PlayMode.HOST);
            assertThat(request.port()).isEqualTo(5555);
            assertThat(request.password()).isEqualTo("secret");
            assertThat(request.speed()).isEqualTo(Speed.X2);
        });
    }

    @Test
    void joiningHandsOverTheAddressAndTheChosenNation() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            type(screen, "join-address", "10.0.0.7:4000");
            type(screen, "join-password", "pw");
            click(screen, "join");
            choose(screen, "nation-spectate");
            click(screen, "join");
            assertThat(requests).hasSize(2);
            assertThat(requests.get(0).nation()).isEqualTo(GameClient.FIRST_FREE);
            assertThat(requests.get(1).nation()).isEqualTo(Protocol.SPECTATOR);
            assertThat(requests.get(1).joinHost()).isEqualTo("10.0.0.7");
            assertThat(requests.get(1).port()).isEqualTo(4000);
            assertThat(requests.get(1).password()).isEqualTo("pw");
        });
    }

    @Test
    void aFormThatIsNotValidSaysWhatIsWrongAndHandsOverNothing() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            type(screen, "name", "");
            click(screen, "solo");
            assertThat(status(screen)).isEqualTo("Please type your name.");
            type(screen, "name", "Ada");
            click(screen, "join");
            assertThat(status(screen)).startsWith("Type the host's address");
            type(screen, "host-port", "x");
            click(screen, "host");
            assertThat(status(screen)).isEqualTo("The port must be a number from 0 to 65535.");
            assertThat(requests).isEmpty();
        });
    }

    @Test
    void whileBusyTheButtonsDoNothingAndStatusLinesCanBeShown() {
        withScreen(LaunchOptions.parse(new String[0]), (screen, requests) -> {
            screen.setBusy(true);
            screen.showStatus("Joining...", false);
            click(screen, "solo");
            click(screen, "host");
            click(screen, "join");
            assertThat(requests).isEmpty();
            assertThat(status(screen)).isEqualTo("Joining...");
            screen.setBusy(false);
            click(screen, "solo");
            assertThat(requests).hasSize(1);
        });
    }
}
```

**game/src/test/java/worldsim/game/WorldSimAppSmokeTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import worldsim.world.Settlement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import worldsim.sim.Simulation;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class WorldSimAppSmokeTest {

    /** Default options, with the view state kept in a temporary directory so tests never write into the project. */
    private static LaunchOptions launch(Path dir) {
        return LaunchOptions.parse(new String[] {"--solo", "--state", dir.resolve("view-state.properties").toString()});
    }

    @Test
    void theAppCreatesRendersAndDisposesWithoutAWindow(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        HeadlessHarness.run(app, 5);
        assertThat(app.options().config().seed()).isEqualTo(1);
    }

    @Test
    void panZoomAndModeKeysWorkThroughTheRenderLoop(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        double[] zoom = new double[2];
        HeadlessHarness.run(app, 1280, 800, 8, listener -> {
            MapInputHandler input = app.inputHandler();
            zoom[0] = app.cameraModel().zoom();
            input.mouseMoved(640, 400);
            input.scrolled(0f, -3f);
            input.touchDown(600, 400, 0, 0);
            input.touchDragged(660, 430, 0);
            input.touchUp(660, 430, 0, 0);
            input.keyDown(Input.Keys.NUM_2);
            input.keyDown(Input.Keys.NUM_3);
            input.keyDown(Input.Keys.NUM_4);
            input.keyDown(Input.Keys.NUM_1);
            zoom[1] = app.cameraModel().zoom();
        });
        assertThat(zoom[1]).isGreaterThan(zoom[0]);
        assertThat(app.mode()).isEqualTo(MapMode.TERRAIN);
    }

    @Test
    void clickingACampSelectsItsProvinceAndEscapeClearsIt(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        int[] selected = new int[3];
        HeadlessHarness.run(app, 1280, 800, 4, listener -> {
            worldsim.world.Settlement settlement = app.world().settlements().get(0);
            CameraModel camera = app.cameraModel();
            camera.set(app.layout().centerX(settlement.homeTile()), app.layout().centerY(settlement.homeTile()), 12.0);
            MapInputHandler input = app.inputHandler();
            int sx = (int) Math.round(camera.screenX(app.layout().centerX(settlement.homeTile())));
            int sy = (int) Math.round(camera.screenY(app.layout().centerY(settlement.homeTile())));
            selected[0] = settlement.provinceId();
            input.touchDown(sx, sy, 0, 0);
            input.touchUp(sx, sy, 0, 0);
            selected[1] = app.selectedProvince();
            input.keyDown(Input.Keys.ESCAPE);
            selected[2] = app.selectedProvince();
        });
        assertThat(selected[1]).isEqualTo(selected[0]);
        assertThat(selected[2]).isEqualTo(-1);
    }

    @Test
    void selectingAProvinceShowsItsPanelAndTheModeButtonsSwitchTheMap(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        String[] seen = new String[3];
        HeadlessHarness.run(app, 1280, 800, 4, listener -> {
            Settlement settlement = app.world().settlements().get(0);
            CameraModel camera = app.cameraModel();
            camera.set(app.layout().centerX(settlement.homeTile()), app.layout().centerY(settlement.homeTile()), 12.0);
            int sx = (int) Math.round(camera.screenX(app.layout().centerX(settlement.homeTile())));
            int sy = (int) Math.round(camera.screenY(app.layout().centerY(settlement.homeTile())));
            app.inputHandler().touchDown(sx, sy, 0, 0);
            app.inputHandler().touchUp(sx, sy, 0, 0);
            app.hud().stage().getRoot().findActor("mode-HAPPINESS").fire(new ChangeListener.ChangeEvent());
            app.render();
            seen[0] = ((Label) app.hud().stage().getRoot().findActor("province-title")).getText().toString();
            seen[1] = app.world().province(settlement.provinceId()).name();
            seen[2] = app.mode().name();
        });
        assertThat(seen[0]).isEqualTo(seen[1]);
        assertThat(seen[2]).isEqualTo("HAPPINESS");
    }

    @Test
    void spaceTogglesThePausedFlag(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        boolean[] states = new boolean[2];
        HeadlessHarness.run(app, 1280, 800, 2, listener -> {
            states[0] = app.client().isPaused();
            app.inputHandler().keyDown(Input.Keys.SPACE);
            waitUntil(() -> !app.client().isPaused());
            states[1] = app.client().isPaused();
        });
        assertThat(states[0]).isTrue();
        assertThat(states[1]).isFalse();
    }

    @Test
    void theTopBarButtonsControlTheClockThroughTheServer(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        Object[] seen = new Object[3];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            app.hud().stage().getRoot().findActor("speed-X5").fire(new ChangeListener.ChangeEvent());
            waitUntil(() -> app.client().speed() == Speed.X5 && !app.client().isPaused());
            seen[0] = app.client().speed();
            seen[1] = app.client().isPaused();
            app.hud().stage().getRoot().findActor("pause").fire(new ChangeListener.ChangeEvent());
            waitUntil(() -> app.client().isPaused());
            seen[2] = app.client().isPaused();
        });
        assertThat(seen[0]).isEqualTo(Speed.X5);
        assertThat(seen[1]).isEqualTo(false);
        assertThat(seen[2]).isEqualTo(true);
    }

    @Test
    void reloadingTheStyleKeepsTheWindowWorking(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        HeadlessHarness.run(app, 1280, 800, 4, listener -> {
            app.inputHandler().keyDown(Input.Keys.F5);
            app.inputHandler().keyDown(Input.Keys.NUM_2);
        });
        assertThat(app.mode()).isEqualTo(MapMode.PROVINCE);
    }

    @Test
    void theViewStateIsSavedOnExit(@TempDir Path dir) {
        Path file = dir.resolve("view-state.properties");
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--seed", "5", "--state", file.toString()}));
        HeadlessHarness.run(app, 1280, 800, 3, listener -> app.inputHandler().keyDown(Input.Keys.NUM_3));
        ViewState state = ViewStateFile.load(file).orElseThrow();
        assertThat(state.seed()).isEqualTo(5);
        assertThat(state.mode()).isEqualTo(MapMode.RESOURCE);
        assertThat(state.paused()).isTrue();
        assertThat(state.selectedProvince()).isEqualTo(-1);
    }

    @Test
    void resumingRestoresTheDayTheViewAndTheSelectionAndReproducesTheSameWorld(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("view-state.properties");
        ViewState saved = new ViewState(7, 400, Speed.X2, true, MapMode.PROVINCE, 150, 90, 9.0, 12);
        ViewStateFile.save(file, saved);
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--resume", "--state", file.toString()}));
        ViewState[] restored = new ViewState[1];
        Snapshot[] snapshot = new Snapshot[1];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            restored[0] = app.captureViewState();
            snapshot[0] = app.client().snapshot();
        });
        assertThat(restored[0].seed()).isEqualTo(7);
        assertThat(restored[0].day()).isEqualTo(400);
        assertThat(restored[0].speed()).isEqualTo(Speed.X2);
        assertThat(restored[0].paused()).isTrue();
        assertThat(restored[0].mode()).isEqualTo(MapMode.PROVINCE);
        assertThat(restored[0].selectedProvince()).isEqualTo(12);
        assertThat(restored[0].zoom()).isEqualTo(9.0);
        assertThat(restored[0].cameraX()).isEqualTo(150);
        Simulation fresh = Simulation.create(WorldGenerator.generate(WorldGenConfig.defaults(7)));
        fresh.runDays(400);
        assertThat(snapshot[0]).isEqualTo(Snapshot.of(fresh));
    }

    @Test
    void resumingWithoutAUsableStateStartsFresh(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("view-state.properties");
        Files.writeString(file, "garbage");
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--resume", "--seed", "3", "--state", file.toString()}));
        long[] day = new long[1];
        HeadlessHarness.run(app, 1280, 800, 2, listener -> day[0] = app.client().snapshot().day());
        assertThat(day[0]).isZero();
        assertThat(app.captureViewState().seed()).isEqualTo(3);
    }

    @Test
    void theWindowPlaysAsTheFirstNationThroughAClientThatIsClosedOnExit(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        HeadlessHarness.run(app, 1280, 800, 2, listener -> {
            assertThat(app.client().nation()).isZero();
            assertThat(app.client().mode()).isEqualTo(worldsim.net.Mode.SOLO);
            assertThat(app.client().isConnected()).isTrue();
        });
        assertThat(app.client().isConnected()).isFalse();
    }

    private static void waitUntil(java.util.function.BooleanSupplier condition) {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    @Test
    void withoutAChoiceTheStartScreenShowsFirstAndPlayingAloneEntersTheWorld(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--state", dir.resolve("view-state.properties").toString()}));
        boolean[] seen = new boolean[3];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            seen[0] = app.startScreen() != null && app.client() == null;
            app.startScreen().stage().getRoot().findActor("solo").fire(new ChangeListener.ChangeEvent());
            waitUntil(() -> {
                app.render();
                return app.client() != null;
            });
            seen[1] = app.startScreen() == null;
            seen[2] = app.client().mode() == worldsim.net.Mode.SOLO && app.client().nation() == 0;
        });
        assertThat(seen).containsExactly(true, true, true);
        assertThat(app.client().isConnected()).as("closed on exit").isFalse();
    }

    @Test
    void aFormThatIsNotValidShowsWhatIsWrongAndStartsNothing(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--state", dir.resolve("view-state.properties").toString()}));
        String[] status = new String[1];
        HeadlessHarness.run(app, 1280, 800, 2, listener -> {
            ((com.badlogic.gdx.scenes.scene2d.ui.TextField) app.startScreen().stage().getRoot().findActor("seed")).setText("not a number");
            app.startScreen().stage().getRoot().findActor("solo").fire(new ChangeListener.ChangeEvent());
            app.render();
            status[0] = ((Label) app.startScreen().stage().getRoot().findActor("status")).getText().toString();
        });
        assertThat(status[0]).isEqualTo("The world seed must be a whole number.");
        assertThat(app.client()).isNull();
    }

    @Test
    void closingTheWindowWhileOnTheStartScreenIsHarmless(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--state", dir.resolve("view-state.properties").toString()}));
        HeadlessHarness.run(app, 1280, 800, 2, listener -> app.render());
        assertThat(app.client()).isNull();
        assertThat(Files.exists(dir.resolve("view-state.properties"))).isFalse();
    }

    @Test
    void theHarnessReportsAnExceptionThrownWhileRendering() {
        ApplicationAdapter broken = new ApplicationAdapter() {
            @Override
            public void render() {
                throw new IllegalStateException("boom");
            }
        };
        assertThatThrownBy(() -> HeadlessHarness.run(broken, 3))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("boom");
    }

    @Test
    void theHappinessMapIsRecolouredAsDaysPass(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(launch(dir));
        HeadlessHarness.run(app, 1280, 800, 90, listener -> {
            app.inputHandler().keyDown(Input.Keys.NUM_4);
            app.client().setSpeed(Speed.MAX);
        });
        assertThat(app.mode()).isEqualTo(MapMode.HAPPINESS);
        assertThat(app.coloredDay()).isGreaterThan(0);
    }
}
```

**game/src/test/java/worldsim/game/WorldSimAppTcpTest.java**

```java
package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import worldsim.net.GameClient;
import worldsim.net.Mode;
import worldsim.net.Protocol;
import worldsim.net.TcpTransport;
import worldsim.server.DedicatedServer;
import worldsim.server.GameServer;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/** The window hosting and joining over real sockets; runs under Gradle, not in the sandboxed scratch runner. */
class WorldSimAppTcpTest {

    private static final WorldGenConfig SMALL = new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0);

    private static void waitUntil(BooleanSupplier condition) {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting").isLessThan(deadline);
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    private static String label(WorldSimApp app, String name) {
        Actor actor = app.hud() != null
                ? app.hud().stage().getRoot().findActor(name)
                : app.startScreen().stage().getRoot().findActor(name);
        return ((Label) actor).getText().toString();
    }

    private static GameClient guest(int port) {
        try {
            return GameClient.connect(TcpTransport.connect("127.0.0.1", port, 2000), "Gus", "", GameClient.FIRST_FREE);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static DedicatedServer server(String password) throws IOException {
        return DedicatedServer.start(GameServer.Options.multiplayer(SMALL, Speed.X5, password), 0, line -> { });
    }

    @Test
    void aHostingWindowRunsAFixedSpeedWorldShowsItsPlayersAndWritesNoViewState(@TempDir Path dir) throws Exception {
        Path state = dir.resolve("view-state.properties");
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(
                new String[] {"--host", "--port", "0", "--speed", "5", "--name", "Hosty", "--state", state.toString()}));
        String[] seen = new String[3];
        HeadlessHarness.run(app, 1280, 800, 6, listener -> {
            assertThat(app.client().mode()).isEqualTo(Mode.MULTIPLAYER);
            assertThat(app.client().speed()).isEqualTo(Speed.X5);
            assertThat(app.client().nation()).isZero();
            assertThat(app.session().port()).isGreaterThan(0);
            assertThat(app.hud().stage().getRoot().findActor("pause").isVisible()).isFalse();
            app.inputHandler().keyDown(com.badlogic.gdx.Input.Keys.SPACE);
            try (GameClient guest = guest(app.session().port())) {
                assertThat(guest.nation()).isEqualTo(1);
                waitUntil(() -> app.client().players().size() == 2);
                app.render();
                seen[0] = label(app, "you");
                seen[1] = label(app, "side");
            }
            waitUntil(() -> app.client().players().stream().noneMatch(player -> player.name().equals("Gus") && player.connected()));
            seen[2] = String.valueOf(app.client().isPaused());
        });
        assertThat(seen[0]).startsWith("You lead ");
        assertThat(seen[1]).contains("Hosting: others join at ").contains("Hosty - ").contains("Gus - ");
        assertThat(seen[2]).as("space does nothing in a multiplayer world").isEqualTo("false");
        assertThat(Files.exists(state)).as("only a solo world saves its view").isFalse();
    }

    @Test
    void aJoiningWindowWatchesTheWorldOfAnotherServerAndSaysSoWhenItEnds(@TempDir Path dir) throws Exception {
        Path state = dir.resolve("view-state.properties");
        DedicatedServer server = server("");
        try {
            WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {
                "--join", "127.0.0.1:" + server.port(), "--name", "Wanda", "--nation", "spectate", "--state", state.toString()}));
            String[] seen = new String[3];
            HeadlessHarness.run(app, 1280, 800, 6, listener -> {
                assertThat(app.client().nation()).isEqualTo(Protocol.SPECTATOR);
                assertThat(app.world().fingerprint()).isEqualTo(server.server().world().fingerprint());
                long day = app.client().snapshot().day();
                waitUntil(() -> app.client().snapshot().day() > day + 2);
                app.render();
                seen[0] = label(app, "you");
                server.close();
                waitUntil(() -> !app.client().isConnected());
                app.render();
                seen[1] = label(app, "side");
                seen[2] = String.valueOf(app.hud().stage().getRoot().findActor("pause").isVisible());
            });
            assertThat(seen[0]).isEqualTo("Watching");
            assertThat(seen[1]).startsWith("Disconnected: ");
            assertThat(seen[2]).isEqualTo("false");
            assertThat(Files.exists(state)).isFalse();
        } finally {
            server.close();
        }
    }

    @Test
    void joiningAServerThatRefusesFailsWithAReadableMessage(@TempDir Path dir) throws Exception {
        try (DedicatedServer server = server("secret")) {
            WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {
                "--join", "127.0.0.1:" + server.port(), "--password", "wrong", "--state", dir.resolve("s").toString()}));
            assertThatThrownBy(() -> HeadlessHarness.run(app, 2))
                    .isInstanceOf(AssertionError.class)
                    .hasMessageContaining("cannot join 127.0.0.1:" + server.port() + ": wrong password");
        }
    }

    @Test
    void hostingOnAPortThatIsTakenFailsWithAReadableMessage(@TempDir Path dir) throws Exception {
        try (DedicatedServer server = server("")) {
            WorldSimApp app = new WorldSimApp(LaunchOptions.parse(
                    new String[] {"--host", "--port", String.valueOf(server.port()), "--state", dir.resolve("s").toString()}));
            assertThatThrownBy(() -> HeadlessHarness.run(app, 2))
                    .isInstanceOf(AssertionError.class)
                    .hasMessageContaining("cannot host on port " + server.port());
        }
    }

    private static void type(WorldSimApp app, String field, String text) {
        ((com.badlogic.gdx.scenes.scene2d.ui.TextField) app.startScreen().stage().getRoot().findActor(field)).setText(text);
    }

    private static void click(WorldSimApp app, String name) {
        app.startScreen().stage().getRoot().findActor(name).fire(new com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent());
    }

    private static boolean renderedUntilInTheWorld(WorldSimApp app) {
        app.render();
        return app.client() != null;
    }

    @Test
    void hostingFromTheStartScreenEntersAHostedWorld(@TempDir Path dir) {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--state", dir.resolve("s").toString()}));
        Object[] seen = new Object[3];
        HeadlessHarness.run(app, 1280, 800, 3, listener -> {
            type(app, "host-port", "0");
            click(app, "host");
            waitUntil(() -> renderedUntilInTheWorld(app));
            seen[0] = app.client().mode();
            seen[1] = app.session().port() > 0;
            seen[2] = app.startScreen();
        });
        assertThat(seen[0]).isEqualTo(Mode.MULTIPLAYER);
        assertThat(seen[1]).isEqualTo(true);
        assertThat(seen[2]).isNull();
    }

    @Test
    void joiningFromTheStartScreenShowsTheReasonWhenRefusedAndEntersTheWorldOnceItIsFixed(@TempDir Path dir) throws Exception {
        try (DedicatedServer server = server("secret")) {
            WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[] {"--state", dir.resolve("s").toString()}));
            String[] seen = new String[3];
            HeadlessHarness.run(app, 1280, 800, 3, listener -> {
                type(app, "join-address", "127.0.0.1:" + server.port());
                type(app, "join-password", "wrong");
                click(app, "join");
                waitUntil(() -> {
                    app.render();
                    return label(app, "status").startsWith("cannot join");
                });
                seen[0] = label(app, "status");
                seen[1] = String.valueOf(app.client() == null && app.startScreen() != null);
                type(app, "join-password", "secret");
                click(app, "join");
                waitUntil(() -> renderedUntilInTheWorld(app));
                seen[2] = String.valueOf(app.client().nation());
            });
            assertThat(seen[0]).isEqualTo("cannot join 127.0.0.1:" + server.port() + ": wrong password");
            assertThat(seen[1]).isEqualTo("true");
            assertThat(seen[2]).isEqualTo("0");
        }
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: FAIL at `:game:compileTestJava` with `cannot find symbol` for `StartRequest`, `StartScreen`, `PlayMode.MENU`, `LaunchOptions.parseAddress` and `WorldSimApp.startScreen()`.

- [ ] **Step 3: Implement**

**game/src/main/java/worldsim/game/StartRequest.java**

```java
package worldsim.game;

import worldsim.net.GameClient;
import worldsim.net.Protocol;
import worldsim.sim.Speed;

/**
 * What the player asked for, from the start screen or the command line: which way to play and the
 * details it needs.
 *
 * @param mode     solo, host or join (never the menu)
 * @param seed     the world seed (solo and host)
 * @param port     the port to host on, or the port of the server to join
 * @param speed    the fixed speed of a hosted world
 * @param password the password to ask for (host) or give (join); empty for none
 * @param joinHost the server to join
 * @param name     the player's name
 * @param nation   the nation to lead: a number, {@link Protocol#SPECTATOR} or {@link GameClient#FIRST_FREE}
 */
record StartRequest(
        LaunchOptions.PlayMode mode, long seed, int port, Speed speed, String password, String joinHost, String name, int nation) {

    /** Either a request or the reason the form cannot be used yet, in words for the player. */
    record Outcome(StartRequest request, String problem) {

        static Outcome of(StartRequest request) {
            return new Outcome(request, "");
        }

        static Outcome refused(String problem) {
            return new Outcome(null, problem);
        }

        boolean ok() {
            return request != null;
        }
    }

    /** The request the command line describes. {@code options} must not ask for the menu. */
    static StartRequest from(LaunchOptions options) {
        return new StartRequest(
                options.playMode(),
                options.config().seed(),
                options.port(),
                options.speed(),
                options.password(),
                options.joinHost(),
                options.playerName(),
                options.nation());
    }

    StartRequest withSeed(long newSeed) {
        return new StartRequest(mode, newSeed, port, speed, password, joinHost, name, nation);
    }

    static Outcome solo(String name, String seed) {
        String nameProblem = problemWithName(name);
        if (nameProblem != null) {
            return Outcome.refused(nameProblem);
        }
        Long parsedSeed = parseSeed(seed);
        if (parsedSeed == null) {
            return Outcome.refused("The world seed must be a whole number.");
        }
        return Outcome.of(new StartRequest(
                LaunchOptions.PlayMode.SOLO, parsedSeed, Protocol.DEFAULT_PORT, Speed.X1, "", "", name.strip(), GameClient.FIRST_FREE));
    }

    static Outcome host(String name, String seed, String port, Speed speed, String password) {
        String nameProblem = problemWithName(name);
        if (nameProblem != null) {
            return Outcome.refused(nameProblem);
        }
        Long parsedSeed = parseSeed(seed);
        if (parsedSeed == null) {
            return Outcome.refused("The world seed must be a whole number.");
        }
        int parsedPort = Protocol.DEFAULT_PORT;
        if (!port.isBlank()) {
            try {
                parsedPort = Integer.parseInt(port.strip());
                if (parsedPort < 0 || parsedPort > 65_535) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException e) {
                return Outcome.refused("The port must be a number from 0 to 65535.");
            }
        }
        if (password.length() > Protocol.MAX_PASSWORD_CHARS) {
            return Outcome.refused("The password can have at most " + Protocol.MAX_PASSWORD_CHARS + " characters.");
        }
        return Outcome.of(new StartRequest(
                LaunchOptions.PlayMode.HOST, parsedSeed, parsedPort, speed, password, "", name.strip(), GameClient.FIRST_FREE));
    }

    static Outcome join(String name, String address, String password, int nation) {
        String nameProblem = problemWithName(name);
        if (nameProblem != null) {
            return Outcome.refused(nameProblem);
        }
        LaunchOptions.Address parsed;
        try {
            parsed = LaunchOptions.parseAddress(address, Protocol.DEFAULT_PORT);
        } catch (IllegalArgumentException e) {
            return Outcome.refused("Type the host's address, like 192.168.1.5 or 192.168.1.5:" + Protocol.DEFAULT_PORT + ".");
        }
        if (password.length() > Protocol.MAX_PASSWORD_CHARS) {
            return Outcome.refused("The password can have at most " + Protocol.MAX_PASSWORD_CHARS + " characters.");
        }
        return Outcome.of(new StartRequest(
                LaunchOptions.PlayMode.JOIN, 1, parsed.port(), Speed.X1, password, parsed.host(), name.strip(), nation));
    }

    private static String problemWithName(String name) {
        if (name.isBlank()) {
            return "Please type your name.";
        }
        if (name.strip().length() > Protocol.MAX_NAME_CHARS) {
            return "The name can have at most " + Protocol.MAX_NAME_CHARS + " characters.";
        }
        return null;
    }

    private static Long parseSeed(String text) {
        try {
            return Long.parseLong(text.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
```

**game/src/main/java/worldsim/game/StartScreen.java**

```java
package worldsim.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import java.util.function.Consumer;
import worldsim.net.GameClient;
import worldsim.net.Protocol;
import worldsim.sim.Speed;

/**
 * The first screen when the game is started without saying how to play: a name, then play alone,
 * host a world for friends, or join a friend's. It checks the form and hands a {@link StartRequest}
 * to its listener; everything it says about problems is in plain words.
 */
final class StartScreen {

    private static final float FIELD_WIDTH = 300f;
    private static final float PAD = 8f;

    private final Stage stage = new Stage(new ScreenViewport());
    private final Skin skin;
    private final TextField nameField;
    private final TextField seedField;
    private final TextField hostPortField;
    private final TextField hostPasswordField;
    private final TextField joinAddressField;
    private final TextField joinPasswordField;
    private final TextButton[] speedButtons = new TextButton[3];
    private final TextButton firstFreeButton;
    private final TextButton watchButton;
    private final TextButton soloButton;
    private final TextButton hostButton;
    private final TextButton joinButton;
    private final Label statusLabel;
    private final Color normalColor;
    private final Color accentColor;
    private final Color errorColor = new Color(1f, 0.55f, 0.5f, 1f);
    private boolean busy;

    /**
     * @param defaults the values the fields start with (from the command line)
     * @param listener called with a valid request when the player presses one of the three buttons
     */
    StartScreen(Style style, LaunchOptions defaults, Consumer<StartRequest> listener) {
        skin = UiSkin.create(style);
        normalColor = UiSkin.color(style.color("ui.text"), 1f);
        accentColor = UiSkin.color(style.color("ui.accent"), 1f);
        nameField = field("name", defaults.playerName());
        seedField = field("seed", String.valueOf(defaults.config().seed()));
        hostPortField = field("host-port", String.valueOf(defaults.port()));
        hostPasswordField = field("host-password", defaults.password());
        joinAddressField = field("join-address", defaults.joinHost().isEmpty() ? "" : defaults.joinHost() + ":" + defaults.port());
        joinPasswordField = field("join-password", defaults.password());

        ButtonGroup<TextButton> speeds = new ButtonGroup<>();
        Speed[] choices = {Speed.X1, Speed.X2, Speed.X5};
        for (int i = 0; i < choices.length; i++) {
            speedButtons[i] = button(HudText.speed(choices[i]), "speed-" + choices[i].daysPerSecond());
            speeds.add(speedButtons[i]);
            speedButtons[i].setChecked(choices[i] == defaults.speed());
        }
        if (speeds.getChecked() == null) {
            speedButtons[0].setChecked(true);
        }
        ButtonGroup<TextButton> nations = new ButtonGroup<>();
        firstFreeButton = button("First free nation", "nation-auto");
        watchButton = button("Just watch", "nation-spectate");
        nations.add(firstFreeButton);
        nations.add(watchButton);
        (defaults.nation() == Protocol.SPECTATOR ? watchButton : firstFreeButton).setChecked(true);

        soloButton = button("Play alone", "solo");
        soloButton.addListener(clicked(() -> submit(StartRequest.solo(nameField.getText(), seedField.getText()), listener)));
        hostButton = button("Host a world", "host");
        hostButton.addListener(clicked(() -> submit(
                StartRequest.host(nameField.getText(), seedField.getText(), hostPortField.getText(), chosenSpeed(), hostPasswordField.getText()),
                listener)));
        joinButton = button("Join", "join");
        joinButton.addListener(clicked(() -> submit(
                StartRequest.join(nameField.getText(), joinAddressField.getText(), joinPasswordField.getText(), chosenNation()), listener)));

        statusLabel = new Label("", skin);
        statusLabel.setName("status");
        statusLabel.setWrap(true);

        Table form = new Table(skin);
        form.setBackground("panel");
        form.pad(PAD * 3);
        form.add(new Label("WorldSim", skin)).colspan(2).left().padBottom(PAD * 2).row();
        row(form, "Your name", nameField);
        heading(form, "Play alone");
        row(form, "World seed", seedField);
        form.add(soloButton).colspan(2).left().padTop(PAD).row();
        heading(form, "Host a world for friends");
        row(form, "Port", hostPortField);
        Table speedRow = new Table();
        for (TextButton speedButton : speedButtons) {
            speedRow.add(speedButton).padRight(PAD).width(56f);
        }
        form.add(new Label("Days per second", skin)).left().padRight(PAD * 2);
        form.add(speedRow).left().row();
        row(form, "Password (optional)", hostPasswordField);
        form.add(hostButton).colspan(2).left().padTop(PAD).row();
        heading(form, "Join a friend's world");
        row(form, "Address", joinAddressField);
        row(form, "Password", joinPasswordField);
        Table nationRow = new Table();
        nationRow.add(firstFreeButton).padRight(PAD);
        nationRow.add(watchButton);
        form.add(new Label("Play as", skin)).left().padRight(PAD * 2);
        form.add(nationRow).left().row();
        form.add(joinButton).colspan(2).left().padTop(PAD).row();
        form.add(statusLabel).colspan(2).left().width(FIELD_WIDTH + 150f).padTop(PAD * 2);

        Table root = new Table();
        root.setFillParent(true);
        root.add(form);
        stage.addActor(root);
    }

    private TextField field(String name, String text) {
        TextField field = new TextField(text, skin);
        field.setName(name);
        return field;
    }

    private TextButton button(String text, String name) {
        TextButton button = new TextButton(text, skin);
        button.setName(name);
        button.setProgrammaticChangeEvents(false);
        return button;
    }

    private void row(Table form, String label, TextField field) {
        form.add(new Label(label, skin)).left().padRight(PAD * 2).padTop(PAD / 2);
        form.add(field).width(FIELD_WIDTH).left().padTop(PAD / 2).row();
    }

    private void heading(Table form, String text) {
        Label heading = new Label(text, skin);
        heading.setColor(accentColor);
        form.add(heading).colspan(2).left().padTop(PAD * 2).row();
    }

    private static ChangeListener clicked(Runnable action) {
        return new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                action.run();
            }
        };
    }

    private Speed chosenSpeed() {
        if (speedButtons[2].isChecked()) {
            return Speed.X5;
        }
        return speedButtons[1].isChecked() ? Speed.X2 : Speed.X1;
    }

    private int chosenNation() {
        return watchButton.isChecked() ? Protocol.SPECTATOR : GameClient.FIRST_FREE;
    }

    private void submit(StartRequest.Outcome outcome, Consumer<StartRequest> listener) {
        if (busy) {
            return;
        }
        if (outcome.ok()) {
            listener.accept(outcome.request());
        } else {
            showStatus(outcome.problem(), true);
        }
    }

    /** Shows a line under the form, in the warning colour if it is an error. */
    void showStatus(String text, boolean error) {
        statusLabel.setText(text);
        statusLabel.setColor(error ? errorColor : normalColor);
    }

    /** While a world is starting or a join is in progress the three buttons do nothing. */
    void setBusy(boolean busy) {
        this.busy = busy;
        soloButton.setDisabled(busy);
        hostButton.setDisabled(busy);
        joinButton.setDisabled(busy);
    }

    Stage stage() {
        return stage;
    }

    void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    void draw(float delta) {
        stage.act(delta);
        stage.draw();
    }

    void dispose() {
        stage.dispose();
        skin.dispose();
    }
}
```

Replace `UiSkin.java` (the only change is the text field style):

**game/src/main/java/worldsim/game/UiSkin.java**

```java
package worldsim.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;

/**
 * Builds the scene2d skin in code from the libGDX default font and solid colours, so the viewer
 * needs no asset files. The skin owns its font and texture; disposing the skin disposes both.
 */
public final class UiSkin {

    private static final float FONT_SCALE = 1.15f;
    private static final float PANEL_ALPHA = 0.92f;

    private UiSkin() {}

    public static Skin create(Style style) {
        Skin skin = new Skin();
        BitmapFont font = new BitmapFont();
        font.getData().setScale(FONT_SCALE);
        skin.add("default-font", font, BitmapFont.class);

        Pixmap pixel = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixel.setColor(Color.WHITE);
        pixel.fill();
        skin.add("white", new Texture(pixel));
        pixel.dispose();

        Color text = color(style.color("ui.text"), 1f);
        skin.add("default", new Label.LabelStyle(font, text));
        skin.add("panel", skin.newDrawable("white", color(style.color("ui.panel"), PANEL_ALPHA)), Drawable.class);

        TextButton.TextButtonStyle button = new TextButton.TextButtonStyle();
        button.font = font;
        button.fontColor = text;
        button.up = skin.newDrawable("white", color(style.color("ui.button"), 1f));
        button.down = skin.newDrawable("white", color(style.color("ui.accent"), 1f));
        button.checked = skin.newDrawable("white", color(style.color("ui.buttonActive"), 1f));
        button.over = skin.newDrawable("white", color(style.color("ui.button"), 1f).lerp(Color.WHITE, 0.15f));
        skin.add("default", button);

        TextField.TextFieldStyle field = new TextField.TextFieldStyle();
        field.font = font;
        field.fontColor = text;
        field.cursor = skin.newDrawable("white", text);
        field.selection = skin.newDrawable("white", color(style.color("ui.accent"), 0.6f));
        field.background = skin.newDrawable("white", color(style.color("ui.background"), 1f));
        skin.add("default", field);
        return skin;
    }

    static Color color(int rgb, float alpha) {
        return new Color(((rgb >> 16) & 0xff) / 255f, ((rgb >> 8) & 0xff) / 255f, (rgb & 0xff) / 255f, alpha);
    }
}
```

Replace `LaunchOptions.java` (adds `PlayMode.MENU`, makes it the default, and adds `Address` and `parseAddress`):

**game/src/main/java/worldsim/game/LaunchOptions.java**

```java
package worldsim.game;

import java.nio.file.Path;
import worldsim.net.GameClient;
import worldsim.net.Protocol;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/**
 * Parsed command-line options of the viewer.
 *
 * @param config     the world to generate and simulate (solo and host)
 * @param resume     true to restore the saved view state (and re-simulate to its day) on start; solo only
 * @param statePath  where the view state is saved and loaded (solo only)
 * @param stylePath  a style file to read instead of the built-in one (and to reload on F5), or null
 * @param help       true if usage was requested instead of opening the window
 * @param playMode   the start screen, play alone, host a world for others, or join someone else's world
 * @param port       the port to host on, or the port of the server to join
 * @param speed      the fixed speed of a hosted world
 * @param password   the password a hosted world asks for, or the one to give when joining; empty for none
 * @param joinHost   the server to join (join only)
 * @param playerName the name other players see
 * @param nation     the nation to lead: a number, {@link Protocol#SPECTATOR} or {@link GameClient#FIRST_FREE}
 */
public record LaunchOptions(
        WorldGenConfig config,
        boolean resume,
        Path statePath,
        Path stylePath,
        boolean help,
        PlayMode playMode,
        int port,
        Speed speed,
        String password,
        String joinHost,
        String playerName,
        int nation) {

    /** How the window gets its world. MENU shows the start screen and lets the player choose. */
    public enum PlayMode {
        MENU,
        SOLO,
        HOST,
        JOIN
    }

    public static final Path DEFAULT_STATE_PATH = Path.of("build", "dev", "view-state.properties");
    public static final String DEFAULT_PLAYER_NAME = "Player";

    public static String usage() {
        return """
                Usage: worldsim [options]
                  --seed <n>        world seed (default 1)
                  --solo            play alone, without the start screen (so do --seed and --resume)
                  --host            host a world for others to join (see --port, --speed, --password)
                  --join <address>  join a world: host or host:port (see --name, --nation, --password)
                  --port <n>        port to host on (default %d)
                  --speed <1|2|5>   days per second of a hosted world, fixed for the whole game (default 1)
                  --password <text> password a hosted world asks for, or the one to give when joining
                  --name <text>     your name as other players see it (default %s)
                  --nation <n|auto|spectate>  the nation to lead when joining (default auto: the first free one)
                  --resume          restore the saved view and continue where it left off (solo only)
                  --state <file>    view state file (default build/dev/view-state.properties)
                  --style <file>    style file to use and reload with F5 (default: built-in)
                  --help            show this help""".formatted(Protocol.DEFAULT_PORT, DEFAULT_PLAYER_NAME);
    }

    /** Parses the arguments; throws {@link IllegalArgumentException} with a readable message if they are invalid. */
    public static LaunchOptions parse(String[] args) {
        long seed = 1;
        boolean resume = false;
        Path state = DEFAULT_STATE_PATH;
        Path style = null;
        boolean help = false;
        PlayMode playMode = null;
        boolean soloImplied = false;
        int port = Protocol.DEFAULT_PORT;
        Speed speed = Speed.X1;
        String password = "";
        String joinHost = "";
        String name = DEFAULT_PLAYER_NAME;
        int nation = GameClient.FIRST_FREE;
        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            switch (option) {
                case "--help", "-h" -> help = true;
                case "--resume" -> {
                    resume = true;
                    soloImplied = true;
                }
                case "--seed" -> {
                    seed = parseLong(option, valueAfter(args, ++i, option));
                    soloImplied = true;
                }
                case "--state" -> state = Path.of(valueAfter(args, ++i, option));
                case "--style" -> style = Path.of(valueAfter(args, ++i, option));
                case "--solo" -> playMode = chooseMode(playMode, PlayMode.SOLO);
                case "--host" -> playMode = chooseMode(playMode, PlayMode.HOST);
                case "--join" -> {
                    playMode = chooseMode(playMode, PlayMode.JOIN);
                    Address address = parseAddress(valueAfter(args, ++i, option), port);
                    joinHost = address.host();
                    port = address.port();
                }
                case "--port" -> port = parsePort(valueAfter(args, ++i, option));
                case "--speed" -> speed = parseSpeed(valueAfter(args, ++i, option));
                case "--password" -> password = valueAfter(args, ++i, option);
                case "--name" -> name = valueAfter(args, ++i, option);
                case "--nation" -> nation = parseNation(valueAfter(args, ++i, option));
                default -> throw new IllegalArgumentException("unknown option: " + option);
            }
        }
        PlayMode mode = playMode != null ? playMode : soloImplied ? PlayMode.SOLO : PlayMode.MENU;
        if (resume && mode != PlayMode.SOLO) {
            throw new IllegalArgumentException("--resume works only for a solo world");
        }
        return new LaunchOptions(
                WorldGenConfig.defaults(seed), resume, state, style, help, mode, port, speed, password, joinHost, name, nation);
    }

    /** A host and the port to use with it. */
    record Address(String host, int port) {}

    /**
     * Reads {@code host} or {@code host:port}; a missing port is {@code defaultPort}. Throws
     * {@link IllegalArgumentException} with a readable message if there is no host or the port is not valid.
     */
    static Address parseAddress(String text, int defaultPort) {
        String address = text.strip();
        int colon = address.lastIndexOf(':');
        String host = colon < 0 ? address : address.substring(0, colon);
        int port = colon < 0 ? defaultPort : parsePort(address.substring(colon + 1));
        if (host.isBlank()) {
            throw new IllegalArgumentException("--join expects host or host:port, got '" + text + "'");
        }
        return new Address(host, port);
    }

    private static PlayMode chooseMode(PlayMode current, PlayMode wanted) {
        if (current != null && current != wanted) {
            throw new IllegalArgumentException("choose only one of --solo, --host and --join");
        }
        return wanted;
    }

    private static String valueAfter(String[] args, int index, String option) {
        if (index >= args.length) {
            throw new IllegalArgumentException("missing value for " + option);
        }
        return args[index];
    }

    private static long parseLong(String option, String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " expects a whole number, got '" + text + "'");
        }
    }

    private static int parsePort(String text) {
        try {
            int port = Integer.parseInt(text);
            if (port < 0 || port > 65_535) {
                throw new NumberFormatException();
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("a port is a number from 0 to 65535, got '" + text + "'");
        }
    }

    private static Speed parseSpeed(String text) {
        return switch (text) {
            case "1" -> Speed.X1;
            case "2" -> Speed.X2;
            case "5" -> Speed.X5;
            default -> throw new IllegalArgumentException("--speed must be 1, 2 or 5, got '" + text + "'");
        };
    }

    private static int parseNation(String text) {
        switch (text) {
            case "auto":
                return GameClient.FIRST_FREE;
            case "spectate":
                return Protocol.SPECTATOR;
            default:
                try {
                    int nation = Integer.parseInt(text);
                    if (nation < 0) {
                        throw new NumberFormatException();
                    }
                    return nation;
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("--nation expects a nation number, auto or spectate, got '" + text + "'");
                }
        }
    }
}
```

Replace `WorldSimApp.java` (`create()` shows the start screen or enters the world; `startFromMenu` opens the session on a background thread; the start screen is drawn and resized like the HUD and disposed with the app):

**game/src/main/java/worldsim/game/WorldSimApp.java**

```java
package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.ScreenUtils;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.atomic.AtomicReference;
import worldsim.net.GameClient;
import worldsim.net.Mode;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;

/**
 * The viewer application: generates the world, runs the simulation and draws the map. The view
 * state is saved every {@link #SAVE_INTERVAL_SECONDS} seconds and on exit; started with
 * {@code --resume}, it re-simulates to the saved day and restores the view.
 */
public final class WorldSimApp extends ApplicationAdapter {

    /** How often the view state is written while the window is open. */
    static final float SAVE_INTERVAL_SECONDS = 2f;

    /** While the happiness map shows, its colours are recomputed at most this often (in seconds) as days pass. */
    static final float COLOR_REFRESH_SECONDS = 0.25f;

    private final LaunchOptions options;
    private float secondsSinceSave;
    private Style style;
    private World world;
    private Session session;
    private GameClient client;
    private HexLayout layout;
    private CameraModel cameraModel;
    private OrthographicCamera camera;
    private MapMesh mapMesh;
    private OverlayRenderer overlay;
    private Hud hud;
    private int selectedProvince = -1;
    private MapMode mode = MapMode.TERRAIN;
    private long coloredDay;
    private float secondsSinceColors;
    private MapInputHandler input;
    private LaunchOptions.PlayMode playing;
    private StartScreen startScreen;
    private boolean starterRunning;
    private volatile boolean disposed;
    private final AtomicReference<Started> starting = new AtomicReference<>();

    /** The outcome of starting a world from the start screen: a session, or the reason there is none. */
    private record Started(Session session, StartRequest request, String problem) {}

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void create() {
        style = loadStyle();
        if (options.playMode() == LaunchOptions.PlayMode.MENU) {
            startScreen = new StartScreen(style, options, this::startFromMenu);
            Gdx.input.setInputProcessor(startScreen.stage());
            return;
        }
        ViewState saved = options.resume() ? ViewStateFile.load(options.statePath()).orElse(null) : null;
        StartRequest request = StartRequest.from(options);
        if (saved != null) {
            request = request.withSeed(saved.seed());
        }
        enterWorld(openSession(request, saved), request.mode(), saved);
    }

    /** Starts the world the player chose on the start screen, off the window thread: it can take seconds. */
    private void startFromMenu(StartRequest request) {
        if (starterRunning) {
            return;
        }
        starterRunning = true;
        startScreen.setBusy(true);
        startScreen.showStatus(request.mode() == LaunchOptions.PlayMode.JOIN ? "Joining..." : "Starting the world...", false);
        Thread starter = new Thread(() -> {
            Started result;
            try {
                result = new Started(openSession(request, null), request, "");
            } catch (SessionException e) {
                result = new Started(null, request, e.getMessage());
            }
            if (disposed && result.session() != null) {
                result.session().close();
                return;
            }
            starting.set(result);
        }, "world-starter");
        starter.setDaemon(true);
        starter.start();
    }

    /** Builds everything the window needs around a world that is ready: the map, the overlays, the panels and the input. */
    private void enterWorld(Session newSession, LaunchOptions.PlayMode playMode, ViewState saved) {
        session = newSession;
        playing = playMode;
        client = session.client();
        world = client.world();
        layout = new HexLayout(world.grid(), 1.0);
        cameraModel = new CameraModel(
                layout.worldWidth(), layout.worldHeight(), Math.max(1, Gdx.graphics.getWidth()), Math.max(1, Gdx.graphics.getHeight()));
        camera = new OrthographicCamera();
        mapMesh = new MapMesh(world.grid(), layout);
        overlay = new OverlayRenderer(world, layout, style);
        refreshColors();
        input = new MapInputHandler(cameraModel, new MapInputHandler.Listener() {
            @Override
            public void modeSelected(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }

            @Override
            public void clicked(int screenX, int screenY) {
                selectedProvince = MapPicker.provinceAt(world, layout, cameraModel, screenX, screenY);
            }

            @Override
            public void togglePause() {
                WorldSimApp.this.togglePause();
            }

            @Override
            public void reloadStyle() {
                style = loadStyle();
                overlay.setStyle(style);
                refreshColors();
                hud.dispose();
                hud = newHud();
                Gdx.input.setInputProcessor(new InputMultiplexer(hud.stage(), input));
            }

            @Override
            public void clearSelection() {
                selectedProvince = -1;
            }
        });
        hud = newHud();
        Gdx.input.setInputProcessor(new InputMultiplexer(hud.stage(), input));
        if (saved != null) {
            mode = saved.mode();
            selectedProvince = saved.selectedProvince() < world.provinces().size() ? saved.selectedProvince() : -1;
            cameraModel.set(saved.cameraX(), saved.cameraY(), saved.zoom());
            refreshColors();
        }
    }

    private Session openSession(StartRequest request, ViewState saved) {
        try {
            WorldGenConfig config = WorldGenConfig.defaults(request.seed());
            return switch (request.mode()) {
                case SOLO -> saved == null
                        ? Session.solo(config, 0, Speed.X1, true)
                        : Session.solo(config, saved.day(), saved.speed(), saved.paused());
                case HOST -> Session.host(config, request.speed(), request.password(), request.port(), request.name());
                case JOIN -> Session.join(request.joinHost(), request.port(), request.name(), request.password(), request.nation());
                case MENU -> throw new IllegalStateException("the start screen is not a way to play");
            };
        } catch (IOException e) {
            throw new SessionException(switch (request.mode()) {
                case SOLO, MENU -> "cannot start the world: " + e.getMessage();
                case HOST -> "cannot host on port " + request.port() + ": " + e.getMessage();
                case JOIN -> "cannot join " + request.joinHost() + ":" + request.port() + ": " + e.getMessage();
            }, e);
        }
    }

    /** The current view as a state that {@code --resume} can restore. */
    ViewState captureViewState() {
        return new ViewState(
                world.seed(), client.snapshot().day(), client.speed(), client.isPaused(), mode,
                cameraModel.centerX(), cameraModel.centerY(), cameraModel.zoom(), selectedProvince);
    }

    void saveViewState() {
        if (playing != LaunchOptions.PlayMode.SOLO) {
            return; // the saved view restores a solo world only
        }
        try {
            ViewStateFile.save(options.statePath(), captureViewState());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Hud newHud() {
        Hud created = new Hud(style, new Hud.Actions() {
            @Override
            public void togglePause() {
                WorldSimApp.this.togglePause();
            }

            @Override
            public void setSpeed(Speed speed) {
                client.setSpeed(speed);
            }

            @Override
            public void setMode(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }
        });
        created.setClockControlsVisible(client.mode() == Mode.SOLO);
        created.resize(cameraModel.viewWidth(), cameraModel.viewHeight());
        return created;
    }

    private void togglePause() {
        if (client.mode() != Mode.SOLO) {
            return; // the clock of a multiplayer world is fixed
        }
        if (client.isPaused()) {
            client.resume();
        } else {
            client.pause();
        }
    }

    private Style loadStyle() {
        if (options.stylePath() == null) {
            return Style.builtIn();
        }
        try {
            return Style.load(options.stylePath());
        } catch (IOException e) {
            throw new IllegalStateException("cannot read style file " + options.stylePath(), e);
        }
    }

    private void refreshColors() {
        Snapshot snapshot = client.snapshot();
        mapMesh.setColors(TileColorizer.colors(world, mode, snapshot, style));
        coloredDay = snapshot.day();
        secondsSinceColors = 0;
    }

    /** The happiness map depends on the simulation, so it is recomputed as days pass (not every frame: it touches every tile). */
    private void keepHappinessMapCurrent(Snapshot snapshot, float delta) {
        secondsSinceColors += delta;
        if (mode == MapMode.HAPPINESS && snapshot.day() != coloredDay && secondsSinceColors >= COLOR_REFRESH_SECONDS) {
            refreshColors();
        }
    }

    @Override
    public void resize(int width, int height) {
        if (width > 0 && height > 0) {
            if (startScreen != null) {
                startScreen.resize(width, height);
                return;
            }
            cameraModel.resize(width, height);
            hud.resize(width, height);
        }
    }

    @Override
    public void render() {
        int background = style.color("ui.background");
        ScreenUtils.clear(
                ((background >> 16) & 0xff) / 255f, ((background >> 8) & 0xff) / 255f, (background & 0xff) / 255f, 1f);
        if (startScreen != null) {
            renderStartScreen();
            return;
        }
        double zoom = cameraModel.zoom();
        camera.setToOrtho(false, (float) (cameraModel.viewWidth() / zoom), (float) (cameraModel.viewHeight() / zoom));
        camera.position.set((float) cameraModel.centerX(), (float) cameraModel.centerY(), 0f);
        camera.update();
        mapMesh.render(camera.combined);
        overlay.draw(camera, cameraModel, client.snapshot(), selectedProvince);
        Snapshot snapshot = client.snapshot();
        keepHappinessMapCurrent(snapshot, Gdx.graphics.getDeltaTime());
        ProvincePanelModel.Panel panel =
                selectedProvince < 0 ? null : ProvincePanelModel.of(world, snapshot, selectedProvince);
        hud.update(snapshot, client.isPaused(), client.speed(), mode, panel);
        hud.setSession(
                SessionText.you(client.nation(), client.nations()),
                SessionText.sidePanel(
                        client.mode() == Mode.MULTIPLAYER,
                        session.hostLine(),
                        client.disconnectReason(),
                        client.players(),
                        client.nations()));
        hud.draw(Gdx.graphics.getDeltaTime());
        secondsSinceSave += Gdx.graphics.getDeltaTime();
        if (secondsSinceSave >= SAVE_INTERVAL_SECONDS) {
            secondsSinceSave = 0;
            saveViewState();
        }
    }

    /** Draws the start screen, and moves on to the world once the one the player asked for is ready. */
    private void renderStartScreen() {
        Started result = starting.getAndSet(null);
        if (result != null) {
            starterRunning = false;
            if (result.session() != null) {
                startScreen.dispose();
                startScreen = null;
                enterWorld(result.session(), result.request().mode(), null);
                return;
            }
            startScreen.showStatus(result.problem(), true);
            startScreen.setBusy(false);
        }
        startScreen.draw(Gdx.graphics.getDeltaTime());
    }

    @Override
    public void dispose() {
        disposed = true;
        if (startScreen != null) {
            startScreen.dispose();
        }
        if (session == null) {
            return;
        }
        saveViewState();
        session.close();
        mapMesh.dispose();
        overlay.dispose();
        hud.dispose();
    }

    /** The input handler, for tests. */
    MapInputHandler inputHandler() {
        return input;
    }

    CameraModel cameraModel() {
        return cameraModel;
    }

    MapMode mode() {
        return mode;
    }

    long coloredDay() {
        return coloredDay;
    }

    GameClient client() {
        return client;
    }

    Session session() {
        return session;
    }

    /** The start screen while it is showing, else null. */
    StartScreen startScreen() {
        return startScreen;
    }

    World world() {
        return world;
    }

    HexLayout layout() {
        return layout;
    }

    int selectedProvince() {
        return selectedProvince;
    }

    Hud hud() {
        return hud;
    }
}
```

Replace `scripts/dev.sh` (the only change is the `--solo` default described above; it stays executable, run `chmod +x /Users/mullaguri.thanuj/projects/worldsim/scripts/dev.sh` if the mode was lost):

**scripts/dev.sh**

```bash
#!/usr/bin/env bash
# Development loop with hot reload. Start it once and leave it running; stop it with Ctrl-C.
#   - Save a source file: it recompiles and the window reopens where you were.
#   - Save scripts/dev.properties (the seed): the window reopens on a fresh world.
#   - Close the window: the loop keeps running and reopens it on your next save.
#   - Everything it prints is also written to build/dev/dev.log (the run before is dev.previous.log).
# Optional arguments go to the game and override the settings file, e.g.: scripts/dev.sh --seed 7
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GRADLE="$ROOT/gradlew"

# Everything below (compiler output, the launcher's [dev] lines and the game's own output) goes to the
# screen and to build/dev/dev.log. The previous run's log is kept as dev.previous.log. The logger
# ignores Ctrl-C so the last lines are written before it ends.
LOG="$ROOT/build/dev/dev.log"
mkdir -p "$ROOT/build/dev"
if [ -f "$LOG" ]; then mv -f "$LOG" "$ROOT/build/dev/dev.previous.log"; fi
exec > >(trap '' INT; exec tee -a "$LOG") 2>&1
echo "[dev] started $(date '+%Y-%m-%d %H:%M:%S'); logging to $LOG"

echo "[dev] compiling..."
"$GRADLE" -p "$ROOT" -q :desktop:classes
INFO="$("$GRADLE" -p "$ROOT" -q :desktop:devClasspath)"
WATCH="$(printf '%s\n' "$INFO" | sed -n 's/^WATCH=//p')"
CLASSPATH_VALUE="$(printf '%s\n' "$INFO" | sed -n 's/^CLASSPATH=//p')"

echo "[dev] recompiling on every save in the background; edit scripts/dev.properties to change the seed"
"$GRADLE" -p "$ROOT" -q --console=plain -t :desktop:classes &
COMPILER_PID=$!
trap 'kill "$COMPILER_PID" 2>/dev/null || true' EXIT

# The start screen is for people who start the game by hand. The dev loop goes straight into a solo
# world unless you pass --solo, --host or --join yourself.
MODE_ARG=(--solo)
for argument in "$@"; do
  case "$argument" in
    --solo|--host|--join) MODE_ARG=() ;;
  esac
done

java -cp "$CLASSPATH_VALUE" worldsim.desktop.DevLauncher \
  --watch "$WATCH" --classpath "$CLASSPATH_VALUE" \
  --settings "$ROOT/scripts/dev.properties" -- \
  --state "$ROOT/build/dev/view-state.properties" \
  --style "$ROOT/game/src/main/resources/style.properties" \
  ${MODE_ARG[@]+"${MODE_ARG[@]}"} \
  "$@"
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:test`

Expected: `BUILD SUCCESSFUL`; the new and changed tests `PASSED` with everything before them. Repeat `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :game:cleanTest :game:test` four more times: `BUILD SUCCESSFUL` every time.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 480 tests `PASSED` in total (461 before this task), no compiler warnings.

Run: `bash -n /Users/mullaguri.thanuj/projects/worldsim/scripts/dev.sh`

Expected: no output (the script parses).

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add game scripts
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the start screen"
```

- [ ] **Step 6: Checkpoint 3 (the user runs it, one step at a time)**

Step A: ask the user to run `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run` and check the table row for checkpoint 3: the start screen with its three parts; Play alone with a seed opens the world; closing the window ends the command. Done or Not done. Step B: run it again and use Host a world (speed 5), check the address line, then close; run it again and Join `127.0.0.1` while another host window is open, with a wrong port first (a readable problem on the start screen, which stays open) and then the right one. Done or Not done. Step C: with `/Users/mullaguri.thanuj/projects/worldsim/scripts/dev.sh` still running from checkpoint 1, save any `.java` file under `game/src` and confirm that the window comes back in the world, not on the start screen. Done or Not done. If Not done, ask what is wrong and debug before Task 11. On Done for all steps: `git -C /Users/mullaguri.thanuj/projects/worldsim push origin main`.

---

### Task 11: Documentation and the final checks

**Files:**
- Modify: `README.md`, `docs/superpowers/specs/2026-12-30-worldsim-multiplayer.md` (its status line)

**Interfaces:**
- Consumes: everything above.
- Produces: the readme explains how to open the game (start screen), play with friends (host and join, the address to share, the firewall and the router, no encryption), run a dedicated server (`:server:run`, `:server:installDist`) and open two windows on one Mac (`:desktop:installDist`); the layout section lists `net` and `server`.

- [ ] **Step 1: Update the readme**

Replace `README.md`:

**README.md**

````markdown
# WorldSim

A real-time world simulator written in Java, played alone or with friends (each human leads their
own nation). You lead a small founding group on a procedurally generated world: every human has
needs, buildings need real resources, and unhappy people can overthrow you. The full design is in
`docs/superpowers/specs/2026-12-30-worldsim-design.md`.

## Status

Milestone M2.2: the game runs as a server and clients. Play alone, host a world for friends or join
one, from a start screen or the command line, or run a dedicated server. The desktop viewer (map,
camps, time controls, province panel) sits on top of M2 (humans, households, needs, happiness and
lifecycle for the founding camps) with a hot-reload dev loop. There are no gameplay commands yet
(orders arrive with M4), so friends can watch the same world run, not yet change it.

## Build and test

Requires Java 21. The Gradle wrapper downloads Gradle itself.

```
./gradlew build
```

## Open the game

```
./gradlew :desktop:run
```

With no options the start screen opens: your name, then **Play alone** (with a world seed),
**Host a world** (port, speed, optional password) or **Join** (address, optional password, play as
the first free nation or just watch). To skip it, start with `--solo`, `--seed`, `--host` or
`--join`, for example `./gradlew :desktop:run --args="--seed 42"`.

Controls: drag to pan, scroll to zoom, click a province to open its panel, `1` terrain, `2`
province, `3` resource, `4` happiness map, `Space` pause or resume, `Esc` clear the selection, `F5`
reload `game/src/main/resources/style.properties` (colours and sizes) without restarting. The top
bar shows the date, population and the pause and speed buttons. The viewer saves where you are to
`build/dev/view-state.properties` every two seconds and on exit.

Options: `--seed`, `--solo`, `--host`, `--join`, `--port`, `--speed`, `--password`, `--name`,
`--nation`, `--resume`, `--state`, `--style`, `--help`. Only a solo world saves and resumes its view.

## Play with friends

One person hosts: press **Host a world** (or start with `--host --speed 2 --password secret`). The
side panel shows the address to give out, such as `192.168.1.5:47200`. Everyone else presses
**Join** and types it (or starts with `--join 192.168.1.5:47200 --name Ada`).

- Each player leads one of the eight founding nations; more people can watch. A name keeps its
  nation: leave and come back under the same name and it is yours again.
- A multiplayer world runs at the speed the host chose, with no pause. It ends when the host quits.
- Direct connections only: friends on the same network just work; over the internet the host's
  router must forward the port (47200 by default) to the host's computer, or use the dedicated
  server on a machine that is reachable. There is no encryption and no accounts: use it with
  friends, and set a password.

To run a world without a window (for example on another computer):

```
./gradlew :server:run --args="--seed 1 --speed 2 --password secret"
```

Options: `--seed`, `--port`, `--speed 1|2|5`, `--password`, `--help`. It logs joins and leaves and
stops with `Ctrl-C`.

To start several windows on one computer, build the launchers once with
`./gradlew :desktop:installDist` and run `desktop/build/install/desktop/bin/desktop` once per
window (the server is `server/build/install/server/bin/server`).

## Hot reload

```
scripts/dev.sh
```

Start it once and leave it running; `Ctrl-C` stops it. It recompiles on every save
(`gradlew -t :desktop:classes`) and relaunches the window when something changes:

- **Save a source file:** the window reopens where you were. The relaunch passes `--resume`: the
  world is rebuilt from the same seed, the simulation is re-run to the saved day, and the camera,
  speed, map mode and selected province come back as they were.
- **Save `scripts/dev.properties`:** the window reopens on a fresh world with the new settings (a
  `seed` for now). A bad value prints an error and leaves the current window alone.
- **Close the window:** the loop keeps running and reopens it on your next save.
- **Style only:** edit `game/src/main/resources/style.properties` and press `F5` in the window; no
  restart needed.

Arguments to `dev.sh` go to the game and win over the settings file, e.g. `scripts/dev.sh --seed 7`.

Everything it prints (compiler output, the `[dev]` lines and the game's own output) also goes to
`build/dev/dev.log`; the run before is kept as `build/dev/dev.previous.log`.

## Generate a world

```
./gradlew :tools:run --args="--seed 42 --map terrain"
```

Options: `--seed`, `--width`, `--height`, `--land`, `--provinces`, `--nations`, `--villages`,
`--map terrain|province|resource`, `--help`. The same seed always produces the same world.

## Run the founding camps

```
./gradlew :tools:simrun --args="--seed 1 --years 60"
```

Prints a year-by-year population table across the founding camps (population range, births,
deaths, starvation, happiness, misery share, approval, food satisfaction), a final summary per
camp, and an invariant check. The same seed and year count always give the same report.

## Layout

- `core`: the simulation (pure Java, no libGDX). World generation (`world`), humans and
  households (`people`), goods and foraging (`economy`), and the daily systems (`sim`).
- `game`: the libGDX viewer (start screen, map mesh, input, panels, view state). It reads only from a
  `GameClient`. Depends on `core`, `net` and `server`; none of them depend on it.
- `desktop`: the LWJGL3 launcher (`worldsim.desktop.Main`) and the hot-reload launcher
  (`worldsim.desktop.DevLauncher`).
- `net`: the messages between clients and the server, their binary codec, and the in-memory and
  TCP transports, plus `GameClient`. Depends on `core`.
- `server`: `GameServer` (owns the simulation, the nation slots and the clock), `DedicatedServer`
  and `ServerMain`. Depends on `core` and `net`.
- `tools`: headless runners (`worldsim.tools.WorldGenMain` and `worldsim.tools.SimMain`).
````

- [ ] **Step 2: Mark the spec as implemented**

In `/Users/mullaguri.thanuj/projects/worldsim/docs/superpowers/specs/2026-12-30-worldsim-multiplayer.md` replace the status line

```markdown
- **Status:** Design approved in brainstorm 2026-12-30; awaiting spec review. Numbers marked
  *default* are starting values, not fixed requirements.
```

with

```markdown
- **Status:** Approved 2026-12-30. M2.2 (client and server) is implemented; M2.3 (packaging) is next.
  Numbers marked *default* are starting values, not fixed requirements.
```

- [ ] **Step 3: Run the final checks**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim cleanTest build`

Expected: `BUILD SUCCESSFUL`; 480 tests `PASSED` in total (480 before this task, none failed or skipped), no compiler warnings.

Run: `grep -rln "com.badlogic" /Users/mullaguri.thanuj/projects/worldsim/core/src /Users/mullaguri.thanuj/projects/worldsim/net/src /Users/mullaguri.thanuj/projects/worldsim/server/src`

Expected: no output (none of `core`, `net` and `server` uses libGDX).

Run: `grep -rln "worldsim.net\|worldsim.server" /Users/mullaguri.thanuj/projects/worldsim/core/src`

Expected: no output (`core` does not know about the network).

Run: `grep -n "project(" /Users/mullaguri.thanuj/projects/worldsim/core/build.gradle /Users/mullaguri.thanuj/projects/worldsim/net/build.gradle /Users/mullaguri.thanuj/projects/worldsim/server/build.gradle`

Expected: `core` has none; `net` depends only on `:core`; `server` depends on `:core` and `:net`.

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:run --args=--help` and `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:run --args=--help`

Expected: each prints its usage text and starts nothing.

Run: `git -C /Users/mullaguri.thanuj/projects/worldsim status --short`

Expected: only `README.md` and the spec are modified.

- [ ] **Step 4: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add README.md docs
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Document playing with friends and the dedicated server"
```

- [ ] **Step 5: Checkpoint 4 (the user runs it, one step at a time)**

Step A: ask the user to start the dedicated server (`/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :server:run --args="--seed 1 --speed 5"`), join with `/Users/mullaguri.thanuj/projects/worldsim/desktop/build/install/desktop/bin/desktop --join 127.0.0.1 --name Cy --nation spectate` (run `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :desktop:installDist` first if the program is older than Task 10) and check that the top bar says "Watching" and the world runs. Done or Not done. Step B: ask them to join as `--name Ada`, note the nation in the top bar, close that window, join again as `Ada` and confirm that the nation is the same and the server terminal logs both joins. Done or Not done. If Not done, ask what is wrong and debug. On Done for both: `git -C /Users/mullaguri.thanuj/projects/worldsim push origin main`, then report the milestone as complete (what Gradle verified here, and what the user confirmed at each checkpoint).
