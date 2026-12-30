# M2: Humans, Households, Needs and Lifecycle Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Simulate every human of a 50-person founding camp individually (needs, health, happiness, approval, households, births, deaths, marriage, orphans) on the shared food supply, and print a headless population curve across all eight founding nations.

**Architecture:** A `people` package holds the human model (needs ladder, traits, happiness formulas, humans, households, population). An `economy` package holds the goods, the shared stockpile and the wild-food capacity of a province. A `sim` package holds the calendar, the camp state, four systems (needs, foraging, happiness, lifecycle), the `Simulation` that runs them in fixed order, and an invariant checker. A `tools` runner prints the population curve. Everything is deterministic from the world seed.

**Tech Stack:** Java 21, Gradle 8.9 (wrapper), JUnit 5.10.3, AssertJ 3.26.3. No new dependencies.

**Spec:** `/Users/mullaguri.thanuj/projects/worldsim/docs/superpowers/specs/2026-12-30-worldsim-design.md` (sections 3.2 to 3.4, 5, 6.6 and 15 govern this plan).

## Global Constraints

- Java 21; Gradle via the wrapper; modules `core` and `tools` only; base package `worldsim`.
- `core` stays pure Java with no runtime dependencies. Tests use JUnit 5 and AssertJ.
- Determinism (spec 3.4): randomness only from `RngStreams` derived from the world seed; no wall-clock time; humans and households are iterated in ascending id order; systems run in a fixed order.
- A day is the tick (spec 3.2). The calendar is 12 months of 30 days, a 360-day year. Daily systems run every day, weekly systems on the last day of each 7-day week, monthly systems on the last day of each 30-day month.
- Starting camp (spec 4.2 step 6, reduced to what M2 uses): 50 people, a shared stockpile of 90 days of grain, 100 logs and 20 tools. Logs and tools are not consumed until M3.
- Terminology: a ruled polity is a **Nation**; a discontented group is a **Movement**; "faction" is not used in code.
- **Git rules for this repo:** work directly on `main`; no branches, no worktrees. The repo-local identity is `mthanuj` / `mullagurithanuj0@gmail.com` with signing off; never use the global identity and never add work settings, names or tools to code, docs or commits. No AI attribution anywhere. Commit locally after each task once its verification output has been seen. Push only after the user approves this plan.
- Every command handed to the user uses absolute paths. Run Gradle only through `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim` (the allowlisted wrapper path); never call a wrapper from another path.
- Out of scope for M2 (do not build): buildings, construction, hand-gathering of logs and stone (deferred to M3, when they have a use), markets and money, wanderers, neutral villages, migration, unrest and movements, diplomacy, UI, save and load. Neutral villages are not simulated at all.

## How M2 interprets the spec

These are deliberate choices, each reflected in the code and tests below.

1. **Spec numbers are used where the spec gives them**: the happiness weights (0.40, 0.25, 0.20, 0.15), the expectation drift (0.01 a day), the happiness formula, the approval step (0.05 a week) and the 0.6 and 0.3 thresholds. Spoilage (M3) and migration (M5) are not built in M2.
2. **Spec numbers the spec leaves open are tuned defaults.** These include the health model, the mortality curve, birth and marriage chances, the starvation rule, the food demand per age, and the wild-food yields. They were tuned by hand against a 30-seed sweep over 60 years (no extinctions, no invariant failures, camp sizes 14 to 137). Their stability claim covers those seeds only; the sweep is repeated in the verification task.
3. **Food comes from foraging, not farms.** Each province offers a wild-food capacity (grain-like food from farmland and forest, fish from fish tiles). Foragers add output that saturates smoothly toward that capacity. Farms and fisheries are buildings and arrive in M3.
4. **Starvation** comes in two steps. Health falls while people are short of food; people with low health who are hungry may die of starvation in the monthly step.
5. **Founder placement changes in M1 code.** The start placer now requires enough wild food (at least 30 food a day for a basic start, at least 45 for a strong one). Without this, some founding camps cannot feed themselves at all. Task 14 replaces the M1 file.
6. **Known limit: the lower happiness tail is not exercised yet.** With these defaults, no one falls below happiness 0.3 in a normal run, so the miserable share stays at zero. Unrest (M7) depends on that tail, so its tuning is owed then. This is recorded, not hidden.

## File Structure

All paths are relative to `/Users/mullaguri.thanuj/projects/worldsim`.

| File | Responsibility |
|---|---|
| `core/.../people/Layer.java`, `Need.java`, `Needs.java` | The ten needs, their four layers, and the scores with layer means and the grievance |
| `core/.../people/Sex.java`, `Traits.java` | Sex and personality traits |
| `core/.../people/HappinessModel.java` | The happiness, expectation and approval formulas as pure functions |
| `core/.../people/Human.java`, `Household.java`, `Population.java` | One person, a household, and the living population of a camp |
| `core/.../sim/Cadence.java`, `SimClock.java`, `LifeStage.java` | Daily, weekly and monthly timing; the calendar; age rules |
| `core/.../economy/Good.java`, `Stockpile.java`, `ForageCapacity.java` | The goods, the shared food store, and a province's wild-food capacity |
| `core/.../sim/FoundingPopulation.java` | Creates a camp's people as couples, singles and children |
| `core/.../sim/DeathCause.java`, `YearSummary.java`, `PopulationStats.java`, `CampEnvironment.java`, `CampLedger.java`, `Camp.java` | Camp state, yearly records and population rollups |
| `core/.../sim/SimSystem.java`, `NeedsSystem.java`, `ForagingSystem.java`, `HappinessSystem.java`, `LifecycleSystem.java` | The four daily, weekly and monthly systems |
| `core/.../sim/Simulation.java`, `SimInvariants.java` | Runs the systems in order and checks the state is consistent |
| `core/.../world/gen/StartPlacer.java` | M1 file, changed: founders must have enough wild food |
| `tools/.../PopulationCurve.java`, `SimMain.java` | The population curve table and the headless runner |
| `tools/build.gradle`, `README.md` | The `simrun` Gradle task and the updated readme |

(`...` stands for `src/main/java/worldsim` or `src/test/java/worldsim`.)

---

### Task 1: The needs ladder

**Files:**
- Create: `core/src/main/java/worldsim/people/Layer.java`, `core/src/main/java/worldsim/people/Need.java`, `core/src/main/java/worldsim/people/Needs.java`
- Test: `core/src/test/java/worldsim/people/NeedsTest.java`

**Interfaces:**
- Consumes: nothing.
- Produces: `enum Layer { SURVIVAL, SAFETY, BELONGING, FREEDOM }`; `enum Need` with `Layer layer()` (ten needs: FOOD, SHELTER, HEALTH; ORDER, JOB_SECURITY, PEACE; FAMILY, COMMUNITY; RIGHTS, FAIRNESS); `Needs` with `double get(Need)`, `void set(Need, double)` (clamped to [0, 1]), `double layer(Layer)` (mean), `Layer weakestLayer()`, `Need topGrievance()`. A new `Needs` starts with every score at 1.0.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/people/NeedsTest.java`**

```java
package worldsim.people;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class NeedsTest {

    @Test
    void tenNeedsAreSpreadOverTheFourLayers() {
        assertThat(Need.values()).hasSize(10);
        assertThat(Arrays.stream(Need.values()).filter(n -> n.layer() == Layer.SURVIVAL)).hasSize(3);
        assertThat(Arrays.stream(Need.values()).filter(n -> n.layer() == Layer.SAFETY)).hasSize(3);
        assertThat(Arrays.stream(Need.values()).filter(n -> n.layer() == Layer.BELONGING)).hasSize(2);
        assertThat(Arrays.stream(Need.values()).filter(n -> n.layer() == Layer.FREEDOM)).hasSize(2);
    }

    @Test
    void everyNeedStartsFullyMetAndScoresAreClamped() {
        Needs needs = new Needs();
        for (Need need : Need.values()) {
            assertThat(needs.get(need)).isEqualTo(1.0);
        }
        needs.set(Need.FOOD, -0.5);
        needs.set(Need.SHELTER, 7.0);
        assertThat(needs.get(Need.FOOD)).isZero();
        assertThat(needs.get(Need.SHELTER)).isEqualTo(1.0);
    }

    @Test
    void layerScoreIsTheMeanOfItsNeeds() {
        Needs needs = new Needs();
        needs.set(Need.FOOD, 0.3);
        needs.set(Need.SHELTER, 0.6);
        needs.set(Need.HEALTH, 0.9);
        assertThat(needs.layer(Layer.SURVIVAL)).isCloseTo(0.6, within(1e-9));
        assertThat(needs.layer(Layer.SAFETY)).isEqualTo(1.0);
    }

    @Test
    void theGrievanceIsTheWorstNeedInTheWeakestLayer() {
        Needs needs = new Needs();
        needs.set(Need.FOOD, 0.5);
        needs.set(Need.SHELTER, 0.1);
        needs.set(Need.HEALTH, 0.9);
        assertThat(needs.weakestLayer()).isEqualTo(Layer.SURVIVAL);
        assertThat(needs.topGrievance()).isEqualTo(Need.SHELTER);

        Needs oppressed = new Needs();
        oppressed.set(Need.FOOD, 0.5);
        oppressed.set(Need.RIGHTS, 0.0);
        assertThat(oppressed.weakestLayer()).isEqualTo(Layer.FREEDOM);
        assertThat(oppressed.topGrievance()).isEqualTo(Need.RIGHTS);
    }

    @Test
    void tiesGoToTheLowerLayerAndTheEarlierNeed() {
        Needs content = new Needs();
        assertThat(content.weakestLayer()).isEqualTo(Layer.SURVIVAL);
        assertThat(content.topGrievance()).isEqualTo(Need.FOOD);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.people.NeedsTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Layer`, `Need` and `Needs`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/people/Layer.java`**

```java
package worldsim.people;

/** The four layers of the needs ladder (spec 5.2). Lower layers gate the happiness of higher ones. */
public enum Layer {
    SURVIVAL,
    SAFETY,
    BELONGING,
    FREEDOM
}
```

**`core/src/main/java/worldsim/people/Need.java`**

```java
package worldsim.people;

/** The ten needs of the ladder (spec 5.2). Each is scored in [0, 1] per human, recomputed daily. */
public enum Need {
    FOOD(Layer.SURVIVAL),
    SHELTER(Layer.SURVIVAL),
    HEALTH(Layer.SURVIVAL),
    ORDER(Layer.SAFETY),
    JOB_SECURITY(Layer.SAFETY),
    PEACE(Layer.SAFETY),
    FAMILY(Layer.BELONGING),
    COMMUNITY(Layer.BELONGING),
    RIGHTS(Layer.FREEDOM),
    FAIRNESS(Layer.FREEDOM);

    private final Layer layer;

    Need(Layer layer) {
        this.layer = layer;
    }

    public Layer layer() {
        return layer;
    }
}
```

**`core/src/main/java/worldsim/people/Needs.java`**

```java
package worldsim.people;

import java.util.Arrays;

/** One human's need scores. Every score starts at 1.0 and is clamped to [0, 1]. */
public final class Needs {

    private static final Need[] ALL = Need.values();
    private static final Layer[] LAYERS = Layer.values();
    private static final int[][] NEEDS_BY_LAYER = new int[LAYERS.length][];

    static {
        for (Layer layer : LAYERS) {
            NEEDS_BY_LAYER[layer.ordinal()] =
                    Arrays.stream(ALL).filter(n -> n.layer() == layer).mapToInt(Need::ordinal).toArray();
        }
    }

    private final double[] scores = new double[ALL.length];

    public Needs() {
        Arrays.fill(scores, 1.0);
    }

    public double get(Need need) {
        return scores[need.ordinal()];
    }

    public void set(Need need, double score) {
        scores[need.ordinal()] = Math.max(0.0, Math.min(1.0, score));
    }

    /** Layer score: the mean of the scores of the needs in that layer. */
    public double layer(Layer layer) {
        int[] members = NEEDS_BY_LAYER[layer.ordinal()];
        double sum = 0;
        for (int index : members) {
            sum += scores[index];
        }
        return sum / members.length;
    }

    /** The layer with the lowest score (the earlier layer wins ties). */
    public Layer weakestLayer() {
        Layer weakest = LAYERS[0];
        double lowest = layer(weakest);
        for (int i = 1; i < LAYERS.length; i++) {
            double score = layer(LAYERS[i]);
            if (score < lowest) {
                lowest = score;
                weakest = LAYERS[i];
            }
        }
        return weakest;
    }

    /** The grievance (spec 5.4): the lowest-scoring need within the lowest-scoring layer. */
    public Need topGrievance() {
        int[] members = NEEDS_BY_LAYER[weakestLayer().ordinal()];
        int worst = members[0];
        for (int index : members) {
            if (scores[index] < scores[worst]) {
                worst = index;
            }
        }
        return ALL[worst];
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.people.NeedsTest'`

Expected: `BUILD SUCCESSFUL`; 5 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the needs ladder and layer scores"
```

---

### Task 2: Sex and personality traits

**Files:**
- Create: `core/src/main/java/worldsim/people/Sex.java`, `core/src/main/java/worldsim/people/Traits.java`
- Test: `core/src/test/java/worldsim/people/TraitsTest.java`

**Interfaces:**
- Consumes: nothing.
- Produces: `enum Sex { FEMALE, MALE }`; `record Traits(double greed, double boldness, double conformity)` with each value in [0, 1] (otherwise `IllegalArgumentException` naming the trait) and `static Traits random(RandomGenerator rng)`.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/people/TraitsTest.java`**

```java
package worldsim.people;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class TraitsTest {

    @Test
    void valuesMustBeWithinZeroAndOne() {
        assertThat(new Traits(0, 0.5, 1).conformity()).isEqualTo(1.0);
        assertThatThrownBy(() -> new Traits(-0.1, 0.5, 0.5)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("greed");
        assertThatThrownBy(() -> new Traits(0.5, 1.1, 0.5)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("boldness");
        assertThatThrownBy(() -> new Traits(0.5, 0.5, Double.NaN)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("conformity");
    }

    @Test
    void randomTraitsAreValidAndReproducible() {
        assertThat(Traits.random(new SplittableRandom(5))).isEqualTo(Traits.random(new SplittableRandom(5)));
        SplittableRandom rng = new SplittableRandom(9);
        for (int i = 0; i < 100; i++) {
            Traits traits = Traits.random(rng);
            assertThat(traits.greed()).isBetween(0.0, 1.0);
            assertThat(traits.boldness()).isBetween(0.0, 1.0);
            assertThat(traits.conformity()).isBetween(0.0, 1.0);
        }
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.people.TraitsTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Traits`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/people/Sex.java`**

```java
package worldsim.people;

public enum Sex {
    FEMALE,
    MALE
}
```

**`core/src/main/java/worldsim/people/Traits.java`**

```java
package worldsim.people;

import java.util.random.RandomGenerator;

/**
 * Personality traits, each in [0, 1].
 *
 * @param greed      cares about wealth and fairness
 * @param boldness   joins and escalates movements (used from the unrest milestone on)
 * @param conformity tolerates authority and values order
 */
public record Traits(double greed, double boldness, double conformity) {

    public Traits {
        check("greed", greed);
        check("boldness", boldness);
        check("conformity", conformity);
    }

    public static Traits random(RandomGenerator rng) {
        return new Traits(rng.nextDouble(), rng.nextDouble(), rng.nextDouble());
    }

    private static void check(String name, double value) {
        if (!(value >= 0.0 && value <= 1.0)) {
            throw new IllegalArgumentException(name + " must be within [0, 1], was " + value);
        }
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.people.TraitsTest'`

Expected: `BUILD SUCCESSFUL`; 2 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add sex and personality traits"
```

---

### Task 3: The happiness model

**Files:**
- Create: `core/src/main/java/worldsim/people/HappinessModel.java`
- Test: `core/src/test/java/worldsim/people/HappinessModelTest.java`

**Interfaces:**
- Consumes: `Needs`, `Layer`, `Traits` (Tasks 1 and 2).
- Produces: `HappinessModel` with constants `EXPECTATION_RATE = 0.01`, `EXPECTATION_GAIN = 0.5`, `APPROVAL_RATE = 0.05`, `CONTENT_FROM = 0.6`, `MISERABLE_BELOW = 0.3`; static `double[] weights(Traits)` (survival, safety, belonging, freedom; sums to 1), `double wellbeing(Needs, double[])`, `double nextExpectation(double expectation, double wellbeing)`, `double happiness(double wellbeing, double expectation)`, `double nextApproval(double approval, double attributedHappiness)`.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/people/HappinessModelTest.java`**

```java
package worldsim.people;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class HappinessModelTest {

    private static final double[] BASE = HappinessModel.weights(new Traits(0.5, 0.5, 0.5));

    @Test
    void neutralTraitsGiveTheSpecBaseWeights() {
        assertThat(BASE[0]).isCloseTo(0.40, within(1e-12));
        assertThat(BASE[1]).isCloseTo(0.25, within(1e-12));
        assertThat(BASE[2]).isCloseTo(0.20, within(1e-12));
        assertThat(BASE[3]).isCloseTo(0.15, within(1e-12));
    }

    @Test
    void traitsShiftWeightsButTheyAlwaysSumToOne() {
        for (double conformity : new double[] {0, 0.5, 1}) {
            for (double greed : new double[] {0, 0.5, 1}) {
                double[] weights = HappinessModel.weights(new Traits(greed, 0.5, conformity));
                assertThat(Arrays.stream(weights).sum()).isCloseTo(1.0, within(1e-12));
                for (double weight : weights) {
                    assertThat(weight).isPositive();
                }
            }
        }
        assertThat(HappinessModel.weights(new Traits(0.5, 0.5, 1.0))[1]).isGreaterThan(BASE[1]);
        assertThat(HappinessModel.weights(new Traits(1.0, 0.5, 0.5))[3]).isGreaterThan(BASE[3]);
    }

    @Test
    void fullyMetNeedsGiveFullWellbeingAndNothingMetGivesZero() {
        Needs needs = new Needs();
        assertThat(HappinessModel.wellbeing(needs, BASE)).isCloseTo(1.0, within(1e-12));
        for (Need need : Need.values()) {
            needs.set(need, 0.0);
        }
        assertThat(HappinessModel.wellbeing(needs, BASE)).isZero();
    }

    @Test
    void higherLayersCountOnlyAsMuchAsTheLayersBeneathThemAreMet() {
        Needs hungry = new Needs();
        hungry.set(Need.FOOD, 0.5);
        hungry.set(Need.SHELTER, 0.5);
        hungry.set(Need.HEALTH, 0.5);
        // S = 0.5: 0.40*0.5 + 0.25*1*0.5 + 0.20*1*0.5 + 0.15*1*0.5
        assertThat(HappinessModel.wellbeing(hungry, BASE)).isCloseTo(0.5, within(1e-12));

        Needs lawless = new Needs();
        lawless.set(Need.ORDER, 0.5);
        lawless.set(Need.JOB_SECURITY, 0.5);
        lawless.set(Need.PEACE, 0.5);
        // Sa = 0.5: 0.40 + 0.25*0.5*1 + 0.20*1*0.5 + 0.15*1*0.5
        assertThat(HappinessModel.wellbeing(lawless, BASE)).isCloseTo(0.4 + 0.125 + 0.1 + 0.075, within(1e-12));
    }

    @Test
    void expectationDriftsTowardWellbeingByOnePercentPerDay() {
        assertThat(HappinessModel.nextExpectation(0.5, 1.0)).isCloseTo(0.505, within(1e-12));
        assertThat(HappinessModel.nextExpectation(0.8, 0.8)).isEqualTo(0.8);
    }

    @Test
    void happinessRewardsImprovementAndPunishesCuts() {
        assertThat(HappinessModel.happiness(0.8, 0.6)).isCloseTo(0.9, within(1e-12));
        assertThat(HappinessModel.happiness(0.6, 0.8)).isCloseTo(0.5, within(1e-12));
        assertThat(HappinessModel.happiness(0.7, 0.7)).isCloseTo(0.7, within(1e-12));
        assertThat(HappinessModel.happiness(0.95, 0.2)).isEqualTo(1.0);
        assertThat(HappinessModel.happiness(0.1, 0.9)).isZero();
    }

    @Test
    void approvalMovesFivePercentTowardHappinessEachWeek() {
        assertThat(HappinessModel.nextApproval(0.5, 1.0)).isCloseTo(0.525, within(1e-12));
        assertThat(HappinessModel.nextApproval(0.5, 0.0)).isCloseTo(0.475, within(1e-12));
    }

    @Test
    void contentAndMiserableThresholdsMatchTheSpec() {
        assertThat(HappinessModel.CONTENT_FROM).isEqualTo(0.6);
        assertThat(HappinessModel.MISERABLE_BELOW).isEqualTo(0.3);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.people.HappinessModelTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `HappinessModel`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/people/HappinessModel.java`**

```java
package worldsim.people;

/**
 * The happiness formulas of spec 5.3 and 5.4 as pure functions. Layer weights are indexed by
 * {@link Layer#ordinal()}: survival, safety, belonging, freedom.
 */
public final class HappinessModel {

    public static final double EXPECTATION_RATE = 0.01;
    public static final double EXPECTATION_GAIN = 0.5;
    public static final double APPROVAL_RATE = 0.05;
    /** Happiness at or above this counts as "content". */
    public static final double CONTENT_FROM = 0.6;
    /** Happiness below this counts as "miserable". */
    public static final double MISERABLE_BELOW = 0.3;

    private static final double BASE_SURVIVAL = 0.40;
    private static final double BASE_SAFETY = 0.25;
    private static final double BASE_BELONGING = 0.20;
    private static final double BASE_FREEDOM = 0.15;

    private HappinessModel() {}

    /**
     * Layer weights for one human: the base weights 0.40 / 0.25 / 0.20 / 0.15, with conformity
     * shifting weight toward safety (order) and greed toward freedom (fairness), renormalised to
     * sum to 1.
     */
    public static double[] weights(Traits traits) {
        double survival = BASE_SURVIVAL;
        double safety = BASE_SAFETY + 0.10 * (traits.conformity() - 0.5);
        double belonging = BASE_BELONGING;
        double freedom = BASE_FREEDOM + 0.08 * (traits.greed() - 0.5);
        double total = survival + safety + belonging + freedom;
        return new double[] {survival / total, safety / total, belonging / total, freedom / total};
    }

    /** Wellbeing W: higher layers count only as much as the layers beneath them are met. */
    public static double wellbeing(Needs needs, double[] weights) {
        double s = needs.layer(Layer.SURVIVAL);
        double sa = needs.layer(Layer.SAFETY);
        double b = needs.layer(Layer.BELONGING);
        double f = needs.layer(Layer.FREEDOM);
        double g1 = s;
        double g2 = Math.min(s, sa);
        double g3 = Math.min(g2, b);
        return weights[0] * s + weights[1] * sa * g1 + weights[2] * b * g2 + weights[3] * f * g3;
    }

    /** Expectation drifts toward wellbeing: E + 0.01 * (W - E). */
    public static double nextExpectation(double expectation, double wellbeing) {
        return expectation + EXPECTATION_RATE * (wellbeing - expectation);
    }

    /** Happiness H = clamp(W + 0.5 * (W - E), 0, 1). */
    public static double happiness(double wellbeing, double expectation) {
        double h = wellbeing + EXPECTATION_GAIN * (wellbeing - expectation);
        return Math.max(0.0, Math.min(1.0, h));
    }

    /** Weekly approval step: A + 0.05 * (H - A). */
    public static double nextApproval(double approval, double attributedHappiness) {
        return approval + APPROVAL_RATE * (attributedHappiness - approval);
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.people.HappinessModelTest'`

Expected: `BUILD SUCCESSFUL`; 8 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the happiness, expectation and approval formulas"
```

---

### Task 4: Humans, households and the population

**Files:**
- Create: `core/src/main/java/worldsim/people/Human.java`, `core/src/main/java/worldsim/people/Household.java`, `core/src/main/java/worldsim/people/Population.java`
- Test: `core/src/test/java/worldsim/people/PopulationTest.java`

**Interfaces:**
- Consumes: `Sex`, `Traits`, `Needs`, `HappinessModel.weights` (Tasks 1 to 3).
- Produces:
  - `Human`: `id()`, `sex()`, `birthDay()` (negative for people born before the game), `traits()`, `weights()` (shared array), `needs()`, `household()`, `spouse()` (null if single), `health()`, `expectation()`, `happiness()`, `approval()`, `daysSinceFamilyLoss()`; setters `setHealth`, `setExpectation`, `setHappiness`, `setApproval` (all clamped to [0, 1]); `markFamilyLoss()`, `tickFamilyLoss()`, `marry(Human)`; constant `NO_RECENT_LOSS`. Created only through `Population.addHuman`.
  - `Household`: `id()`, `members()` (unmodifiable, in join order), `size()`.
  - `Population`: `newHousehold()`, `addHuman(Sex, long birthDay, Traits, Household)`, `moveTo(Human, Household)`, `remove(Human)` (clears the spouse link; drops empty households), `humans()` and `households()` (unmodifiable, ascending id), `size()`.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/people/PopulationTest.java`**

```java
package worldsim.people;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PopulationTest {

    private static final Traits TRAITS = new Traits(0.5, 0.5, 0.5);

    private final Population population = new Population();

    @Test
    void humansAndHouseholdsGetAscendingIds() {
        Household first = population.newHousehold();
        Household second = population.newHousehold();
        Human a = population.addHuman(Sex.FEMALE, -3600, TRAITS, first);
        Human b = population.addHuman(Sex.MALE, -3600, TRAITS, second);
        assertThat(first.id()).isZero();
        assertThat(second.id()).isEqualTo(1);
        assertThat(a.id()).isZero();
        assertThat(b.id()).isEqualTo(1);
        assertThat(population.humans()).containsExactly(a, b);
        assertThat(population.size()).isEqualTo(2);
        assertThat(a.household()).isSameAs(first);
        assertThat(first.members()).containsExactly(a);
    }

    @Test
    void movingEmptiesAndRemovesTheOldHousehold() {
        Household home = population.newHousehold();
        Household other = population.newHousehold();
        Human a = population.addHuman(Sex.FEMALE, 0, TRAITS, home);
        Human b = population.addHuman(Sex.MALE, 0, TRAITS, other);

        population.moveTo(a, other);

        assertThat(a.household()).isSameAs(other);
        assertThat(other.members()).containsExactly(b, a);
        assertThat(population.households()).containsExactly(other);
        population.moveTo(a, other);
        assertThat(other.size()).isEqualTo(2);
    }

    @Test
    void removingSomeoneFreesTheirSpouseAndTheirHousehold() {
        Household home = population.newHousehold();
        Human wife = population.addHuman(Sex.FEMALE, 0, TRAITS, home);
        Human husband = population.addHuman(Sex.MALE, 0, TRAITS, home);
        husband.marry(wife);
        assertThat(wife.spouse()).isSameAs(husband);

        population.remove(husband);

        assertThat(wife.spouse()).isNull();
        assertThat(population.humans()).containsExactly(wife);
        assertThat(home.members()).containsExactly(wife);

        population.remove(wife);
        assertThat(population.households()).isEmpty();
        assertThat(population.size()).isZero();
    }

    @Test
    void theExposedListsCannotBeModified() {
        Household home = population.newHousehold();
        Human human = population.addHuman(Sex.FEMALE, 0, TRAITS, home);
        assertThatThrownBy(() -> population.humans().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> population.households().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> home.members().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(human.id()).isZero();
    }

    @Test
    void humanValuesAreClampedAndGriefCountsDays() {
        Human human = population.addHuman(Sex.MALE, 0, TRAITS, population.newHousehold());
        human.setHealth(2.0);
        human.setHappiness(-1.0);
        human.setApproval(5.0);
        human.setExpectation(-3.0);
        assertThat(human.health()).isEqualTo(1.0);
        assertThat(human.happiness()).isZero();
        assertThat(human.approval()).isEqualTo(1.0);
        assertThat(human.expectation()).isZero();

        assertThat(human.daysSinceFamilyLoss()).isEqualTo(Human.NO_RECENT_LOSS);
        human.tickFamilyLoss();
        assertThat(human.daysSinceFamilyLoss()).isEqualTo(Human.NO_RECENT_LOSS);
        human.markFamilyLoss();
        human.tickFamilyLoss();
        human.tickFamilyLoss();
        assertThat(human.daysSinceFamilyLoss()).isEqualTo(2);
    }

    @Test
    void everyHumanHasWeightsForTheirTraits() {
        Human human = population.addHuman(Sex.MALE, 0, new Traits(0.2, 0.9, 0.8), population.newHousehold());
        assertThat(human.weights()).containsExactly(HappinessModel.weights(new Traits(0.2, 0.9, 0.8)));
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.people.PopulationTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Population` and `Household`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/people/Household.java`**

```java
package worldsim.people;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A family unit sharing a home. Membership is changed only through {@link Population}. */
public final class Household {

    private final int id;
    private final List<Human> members = new ArrayList<>();

    Household(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    /** Members in the order they joined. */
    public List<Human> members() {
        return Collections.unmodifiableList(members);
    }

    public int size() {
        return members.size();
    }

    void add(Human human) {
        members.add(human);
    }

    void remove(Human human) {
        members.remove(human);
    }
}
```

**`core/src/main/java/worldsim/people/Human.java`**

```java
package worldsim.people;

/** One simulated person. Created and removed only through {@link Population}. */
public final class Human {

    /** Value of {@link #daysSinceFamilyLoss()} meaning "no recent loss". */
    public static final int NO_RECENT_LOSS = 1_000_000;

    private static final double INITIAL_EXPECTATION = 0.75;
    private static final double INITIAL_APPROVAL = 0.70;

    private final int id;
    private final Sex sex;
    private final long birthDay;
    private final Traits traits;
    private final double[] weights;
    private final Needs needs = new Needs();

    private Household household;
    private Human spouse;
    private double health = 1.0;
    private double expectation = INITIAL_EXPECTATION;
    private double happiness = INITIAL_EXPECTATION;
    private double approval = INITIAL_APPROVAL;
    private int daysSinceFamilyLoss = NO_RECENT_LOSS;

    Human(int id, Sex sex, long birthDay, Traits traits, Household household) {
        this.id = id;
        this.sex = sex;
        this.birthDay = birthDay;
        this.traits = traits;
        this.weights = HappinessModel.weights(traits);
        this.household = household;
    }

    public int id() {
        return id;
    }

    public Sex sex() {
        return sex;
    }

    /** Day number of birth; negative for people born before the game started. */
    public long birthDay() {
        return birthDay;
    }

    public Traits traits() {
        return traits;
    }

    /** Layer weights for this human's traits. The array is shared: do not modify it. */
    public double[] weights() {
        return weights;
    }

    public Needs needs() {
        return needs;
    }

    public Household household() {
        return household;
    }

    /** The spouse, or null if single or widowed. */
    public Human spouse() {
        return spouse;
    }

    public double health() {
        return health;
    }

    public double expectation() {
        return expectation;
    }

    public double happiness() {
        return happiness;
    }

    public double approval() {
        return approval;
    }

    public int daysSinceFamilyLoss() {
        return daysSinceFamilyLoss;
    }

    public void setHealth(double value) {
        health = clamp(value);
    }

    public void setExpectation(double value) {
        expectation = clamp(value);
    }

    public void setHappiness(double value) {
        happiness = clamp(value);
    }

    public void setApproval(double value) {
        approval = clamp(value);
    }

    /** Records a death in the household today. */
    public void markFamilyLoss() {
        daysSinceFamilyLoss = 0;
    }

    /** Advances the "days since a family loss" counter by one day. */
    public void tickFamilyLoss() {
        if (daysSinceFamilyLoss < NO_RECENT_LOSS) {
            daysSinceFamilyLoss++;
        }
    }

    /** Makes the two humans spouses of each other. */
    public void marry(Human other) {
        this.spouse = other;
        other.spouse = this;
    }

    void setHousehold(Household household) {
        this.household = household;
    }

    void clearSpouse() {
        this.spouse = null;
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
```

**`core/src/main/java/worldsim/people/Population.java`**

```java
package worldsim.people;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * All living humans of one community and their households. Humans and households are kept in
 * ascending id order, which makes every iteration (and so every simulation outcome) deterministic.
 */
public final class Population {

    private final List<Human> humans = new ArrayList<>();
    private final List<Household> households = new ArrayList<>();
    private int nextHumanId;
    private int nextHouseholdId;

    public Household newHousehold() {
        Household household = new Household(nextHouseholdId++);
        households.add(household);
        return household;
    }

    public Human addHuman(Sex sex, long birthDay, Traits traits, Household household) {
        Human human = new Human(nextHumanId++, sex, birthDay, traits, household);
        household.add(human);
        humans.add(human);
        return human;
    }

    /** Moves a human to another household; the old household disappears if it becomes empty. */
    public void moveTo(Human human, Household target) {
        Household old = human.household();
        if (old == target) {
            return;
        }
        old.remove(human);
        if (old.size() == 0) {
            households.remove(old);
        }
        target.add(human);
        human.setHousehold(target);
    }

    /** Removes a dead human. The spouse becomes single; an emptied household disappears. */
    public void remove(Human human) {
        Household household = human.household();
        household.remove(human);
        if (household.size() == 0) {
            households.remove(household);
        }
        humans.remove(human);
        Human spouse = human.spouse();
        if (spouse != null) {
            spouse.clearSpouse();
            human.clearSpouse();
        }
    }

    /** Living humans in ascending id order. */
    public List<Human> humans() {
        return Collections.unmodifiableList(humans);
    }

    /** Households in ascending id order. */
    public List<Household> households() {
        return Collections.unmodifiableList(households);
    }

    public int size() {
        return humans.size();
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.people.PopulationTest'`

Expected: `BUILD SUCCESSFUL`; 6 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add humans, households and the population"
```

---

### Task 5: The calendar, timing and age rules

**Files:**
- Create: `core/src/main/java/worldsim/sim/Cadence.java`, `core/src/main/java/worldsim/sim/SimClock.java`, `core/src/main/java/worldsim/sim/LifeStage.java`
- Test: `core/src/test/java/worldsim/sim/CadenceTest.java`, `core/src/test/java/worldsim/sim/SimClockTest.java`, `core/src/test/java/worldsim/sim/LifeStageTest.java`

**Interfaces:**
- Consumes: nothing.
- Produces:
  - `enum Cadence { DAILY(1), WEEKLY(7), MONTHLY(30) }` with `int days()` and `boolean isDue(long day)` (true on the last day of each period, 0-based day numbering).
  - `SimClock` with `long day()`, `advance()`, `describe()`; static `year(long)`, `monthOfYear(long)`, `dayOfMonth(long)`, `isYearEnd(long)`, `ageYears(long birthDay, long today)`; constants `DAYS_PER_MONTH = 30`, `MONTHS_PER_YEAR = 12`, `DAYS_PER_YEAR = 360`.
  - `LifeStage` with `ADULT_AGE = 16`; `isAdult(int)`, `foodNeed(int)` (0.5 under 5, 0.75 under 12, else 1.0), `workCapacity(int)` (0 under 12, 0.5 at 12 to 15 and from 60, else 1.0), `healthCap(int)` (1.0 to age 50, then falling 0.012 a year, never below 0.3).

- [ ] **Step 1: Write the failing tests**

**`core/src/test/java/worldsim/sim/CadenceTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CadenceTest {

    @Test
    void dailySystemsRunEveryDay() {
        for (long day = 0; day < 100; day++) {
            assertThat(Cadence.DAILY.isDue(day)).isTrue();
        }
    }

    @Test
    void weeklySystemsRunOnTheLastDayOfEachSevenDayWeek() {
        assertThat(Cadence.WEEKLY.days()).isEqualTo(7);
        for (long day = 0; day < 6; day++) {
            assertThat(Cadence.WEEKLY.isDue(day)).as("day %d", day).isFalse();
        }
        assertThat(Cadence.WEEKLY.isDue(6)).isTrue();
        assertThat(Cadence.WEEKLY.isDue(7)).isFalse();
        assertThat(Cadence.WEEKLY.isDue(13)).isTrue();
    }

    @Test
    void monthlySystemsRunOnTheLastDayOfEachThirtyDayMonth() {
        assertThat(Cadence.MONTHLY.days()).isEqualTo(30);
        assertThat(Cadence.MONTHLY.isDue(0)).isFalse();
        assertThat(Cadence.MONTHLY.isDue(28)).isFalse();
        assertThat(Cadence.MONTHLY.isDue(29)).isTrue();
        assertThat(Cadence.MONTHLY.isDue(30)).isFalse();
        assertThat(Cadence.MONTHLY.isDue(59)).isTrue();
    }

    @Test
    void aYearHasTwelveMonthlyRuns() {
        int runs = 0;
        for (long day = 0; day < SimClock.DAYS_PER_YEAR; day++) {
            if (Cadence.MONTHLY.isDue(day)) {
                runs++;
            }
        }
        assertThat(runs).isEqualTo(12);
    }
}
```

**`core/src/test/java/worldsim/sim/SimClockTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SimClockTest {

    @Test
    void startsAtDayZeroAndAdvancesOneDayAtATime() {
        SimClock clock = new SimClock();
        assertThat(clock.day()).isZero();
        clock.advance();
        clock.advance();
        assertThat(clock.day()).isEqualTo(2);
    }

    @Test
    void calendarHasTwelveThirtyDayMonths() {
        assertThat(SimClock.DAYS_PER_YEAR).isEqualTo(360);
        assertThat(SimClock.year(359)).isZero();
        assertThat(SimClock.monthOfYear(359)).isEqualTo(11);
        assertThat(SimClock.dayOfMonth(359)).isEqualTo(29);
        assertThat(SimClock.year(360)).isEqualTo(1);
        assertThat(SimClock.monthOfYear(360)).isZero();
        assertThat(SimClock.dayOfMonth(360)).isZero();
        assertThat(SimClock.monthOfYear(400)).isEqualTo(1);
        assertThat(SimClock.dayOfMonth(400)).isEqualTo(10);
    }

    @Test
    void yearEndIsTheLastDayOfEachYear() {
        assertThat(SimClock.isYearEnd(0)).isFalse();
        assertThat(SimClock.isYearEnd(358)).isFalse();
        assertThat(SimClock.isYearEnd(359)).isTrue();
        assertThat(SimClock.isYearEnd(360)).isFalse();
        assertThat(SimClock.isYearEnd(719)).isTrue();
    }

    @Test
    void ageCountsWholeYearsAndWorksForPeopleBornBeforeTheGameStarted() {
        assertThat(SimClock.ageYears(0, 0)).isZero();
        assertThat(SimClock.ageYears(0, 359)).isZero();
        assertThat(SimClock.ageYears(0, 360)).isEqualTo(1);
        assertThat(SimClock.ageYears(-3 * 360 - 10, 0)).isEqualTo(3);
        assertThat(SimClock.ageYears(-3 * 360 - 10, 350)).isEqualTo(4);
    }

    @Test
    void describesTheDateWithOneBasedNumbers() {
        SimClock clock = new SimClock();
        assertThat(clock.describe()).isEqualTo("year 1, month 1, day 1");
        for (int i = 0; i < 400; i++) {
            clock.advance();
        }
        assertThat(clock.describe()).isEqualTo("year 2, month 2, day 11");
    }
}
```

**`core/src/test/java/worldsim/sim/LifeStageTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class LifeStageTest {

    @Test
    void childrenEatLessThanAdults() {
        assertThat(LifeStage.foodNeed(0)).isEqualTo(0.5);
        assertThat(LifeStage.foodNeed(4)).isEqualTo(0.5);
        assertThat(LifeStage.foodNeed(5)).isEqualTo(0.75);
        assertThat(LifeStage.foodNeed(11)).isEqualTo(0.75);
        assertThat(LifeStage.foodNeed(12)).isEqualTo(1.0);
        assertThat(LifeStage.foodNeed(80)).isEqualTo(1.0);
    }

    @Test
    void workCapacityRisesWithAgeAndFallsInOldAge() {
        assertThat(LifeStage.workCapacity(11)).isZero();
        assertThat(LifeStage.workCapacity(12)).isEqualTo(0.5);
        assertThat(LifeStage.workCapacity(15)).isEqualTo(0.5);
        assertThat(LifeStage.workCapacity(16)).isEqualTo(1.0);
        assertThat(LifeStage.workCapacity(59)).isEqualTo(1.0);
        assertThat(LifeStage.workCapacity(60)).isEqualTo(0.5);
    }

    @Test
    void adulthoodStartsAtSixteen() {
        assertThat(LifeStage.isAdult(15)).isFalse();
        assertThat(LifeStage.isAdult(16)).isTrue();
    }

    @Test
    void healthCapFallsAfterFiftyAndBottomsOutAtThirtyPercent() {
        assertThat(LifeStage.healthCap(30)).isEqualTo(1.0);
        assertThat(LifeStage.healthCap(50)).isEqualTo(1.0);
        assertThat(LifeStage.healthCap(70)).isCloseTo(1.0 - 0.012 * 20, within(1e-12));
        assertThat(LifeStage.healthCap(120)).isEqualTo(0.3);
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.*Test'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Cadence`, `SimClock` and `LifeStage`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/sim/Cadence.java`**

```java
package worldsim.sim;

/** How often a system runs: every day, every 7 days, or every 30 days (spec 3.2). */
public enum Cadence {
    DAILY(1),
    WEEKLY(7),
    MONTHLY(30);

    private final int days;

    Cadence(int days) {
        this.days = days;
    }

    public int days() {
        return days;
    }

    /** True if a system with this cadence runs on the given 0-based day: the last day of each period. */
    public boolean isDue(long day) {
        return (day + 1) % days == 0;
    }
}
```

**`core/src/main/java/worldsim/sim/SimClock.java`**

```java
package worldsim.sim;

/** The game calendar: 1 tick is 1 day, 30 days make a month, 12 months make a 360-day year. */
public final class SimClock {

    public static final int DAYS_PER_MONTH = 30;
    public static final int MONTHS_PER_YEAR = 12;
    public static final int DAYS_PER_YEAR = DAYS_PER_MONTH * MONTHS_PER_YEAR;

    private long day;

    /** The current 0-based day number. */
    public long day() {
        return day;
    }

    public void advance() {
        day++;
    }

    /** 0-based year of the given day. */
    public static int year(long day) {
        return (int) Math.floorDiv(day, (long) DAYS_PER_YEAR);
    }

    /** 0-based month within the year, 0 to 11. */
    public static int monthOfYear(long day) {
        return (int) (Math.floorMod(day, (long) DAYS_PER_YEAR) / DAYS_PER_MONTH);
    }

    /** 0-based day within the month, 0 to 29. */
    public static int dayOfMonth(long day) {
        return (int) (Math.floorMod(day, (long) DAYS_PER_MONTH));
    }

    /** True if the given day is the last day of a year. */
    public static boolean isYearEnd(long day) {
        return Math.floorMod(day + 1, (long) DAYS_PER_YEAR) == 0;
    }

    /** Whole years lived by someone born on {@code birthDay}, as of {@code today}. */
    public static int ageYears(long birthDay, long today) {
        return (int) Math.floorDiv(today - birthDay, (long) DAYS_PER_YEAR);
    }

    /** A readable date such as "year 2, month 3, day 15" (1-based). */
    public String describe() {
        return "year " + (year(day) + 1) + ", month " + (monthOfYear(day) + 1) + ", day " + (dayOfMonth(day) + 1);
    }
}
```

**`core/src/main/java/worldsim/sim/LifeStage.java`**

```java
package worldsim.sim;

/** Age-dependent rules: how much people eat, how much they can work, and how frail they are. */
public final class LifeStage {

    public static final int ADULT_AGE = 16;

    private LifeStage() {}

    public static boolean isAdult(int age) {
        return age >= ADULT_AGE;
    }

    /** Food units a person of this age eats per day (the "normal" ration). */
    public static double foodNeed(int age) {
        if (age < 5) {
            return 0.5;
        }
        return age < 12 ? 0.75 : 1.0;
    }

    /** Share of a full worker's effort this age can give: children and the old work less. */
    public static double workCapacity(int age) {
        if (age < 12) {
            return 0.0;
        }
        if (age < ADULT_AGE) {
            return 0.5;
        }
        return age < 60 ? 1.0 : 0.5;
    }

    /** The best health this age can reach: 1.0 until 50, then falling by 0.012 a year to 0.3. */
    public static double healthCap(int age) {
        return Math.max(0.3, 1.0 - 0.012 * Math.max(0, age - 50));
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.*Test'`

Expected: `BUILD SUCCESSFUL`; 4 + 5 + 4 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the calendar, cadences and age rules"
```

---

### Task 6: Goods, the food store and wild-food capacity

**Files:**
- Create: `core/src/main/java/worldsim/economy/Good.java`, `core/src/main/java/worldsim/economy/Stockpile.java`, `core/src/main/java/worldsim/economy/ForageCapacity.java`
- Test: `core/src/test/java/worldsim/economy/StockpileTest.java`, `core/src/test/java/worldsim/economy/ForageCapacityTest.java`

**Interfaces:**
- Consumes: `ProvinceStats`, `ResourceType` (M1).
- Produces:
  - `enum Good` (14 goods; `double foodValue()`, `boolean isEdible()`; GRAIN 1.0, FISH 1.2, BREAD 1.6, all others not edible).
  - `Stockpile`: `double get(Good)`, `add(Good, double)`, `double remove(Good, double)` (returns amount removed), `double foodValue()`, `double consumeFood(double foodUnits)` (returns food eaten; grain first, then fish, then bread), `double trimFood(double maxFoodUnits)` (throws away food above the limit in the same proportion, returns food wasted). Negative amounts are rejected.
  - `record ForageCapacity(double grain, double fish)` (negative values rejected), `static none()`, `double total()`, `static ForageCapacity of(ProvinceStats)` (grain = 1.6 × farmland quality + 0.9 × forest tiles; fish = 2.0 × fish tiles).

- [ ] **Step 1: Write the failing tests**

**`core/src/test/java/worldsim/economy/StockpileTest.java`**

```java
package worldsim.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class StockpileTest {

    @Test
    void thereAreFourteenGoodsAndOnlyGrainFishAndBreadAreEdible() {
        assertThat(Good.values()).hasSize(14);
        assertThat(Arrays.stream(Good.values()).filter(Good::isEdible))
                .containsExactly(Good.GRAIN, Good.FISH, Good.BREAD);
    }

    @Test
    void addAndRemoveNeverGoBelowZero() {
        Stockpile stock = new Stockpile();
        stock.add(Good.LOGS, 10);
        assertThat(stock.get(Good.LOGS)).isEqualTo(10);
        assertThat(stock.remove(Good.LOGS, 4)).isEqualTo(4);
        assertThat(stock.remove(Good.LOGS, 100)).isEqualTo(6);
        assertThat(stock.get(Good.LOGS)).isZero();
        assertThat(stock.remove(Good.STONE, 5)).isZero();
    }

    @Test
    void rejectsNegativeAmounts() {
        Stockpile stock = new Stockpile();
        assertThatThrownBy(() -> stock.add(Good.LOGS, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> stock.remove(Good.LOGS, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void foodValueCountsOnlyEdibleGoodsByTheirFoodValue() {
        Stockpile stock = new Stockpile();
        stock.add(Good.GRAIN, 10);
        stock.add(Good.FISH, 10);
        stock.add(Good.LOGS, 500);
        assertThat(stock.foodValue()).isCloseTo(10 + 12, within(1e-9));
    }

    @Test
    void eatingUsesGrainFirstThenFish() {
        Stockpile stock = new Stockpile();
        stock.add(Good.GRAIN, 10);
        stock.add(Good.FISH, 10);
        assertThat(stock.consumeFood(15)).isCloseTo(15, within(1e-9));
        assertThat(stock.get(Good.GRAIN)).isZero();
        assertThat(stock.get(Good.FISH)).isCloseTo(10 - 5 / 1.2, within(1e-9));
    }

    @Test
    void eatingMoreThanThereIsReturnsOnlyWhatWasEaten() {
        Stockpile stock = new Stockpile();
        stock.add(Good.GRAIN, 4);
        assertThat(stock.consumeFood(10)).isCloseTo(4, within(1e-9));
        assertThat(stock.foodValue()).isZero();
        assertThat(stock.consumeFood(10)).isZero();
    }

    @Test
    void trimFoodKeepsTheSameShareOfEveryEdibleGoodAndLeavesOtherGoodsAlone() {
        Stockpile stock = new Stockpile();
        stock.add(Good.GRAIN, 10);
        stock.add(Good.FISH, 10);
        stock.add(Good.LOGS, 7);
        double wasted = stock.trimFood(11);
        assertThat(stock.foodValue()).isCloseTo(11, within(1e-9));
        assertThat(wasted).isCloseTo(11, within(1e-9));
        assertThat(stock.get(Good.GRAIN)).isCloseTo(5, within(1e-9));
        assertThat(stock.get(Good.LOGS)).isEqualTo(7);
        assertThat(stock.trimFood(100)).isZero();
    }
}
```

**`core/src/test/java/worldsim/economy/ForageCapacityTest.java`**

```java
package worldsim.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.world.ProvinceStats;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Terrain;

class ForageCapacityTest {

    @Test
    void capacityComesFromFarmlandForestAndFishTiles() {
        Terrain[] terrain = {Terrain.PLAINS, Terrain.FOREST, Terrain.COAST, Terrain.HILLS};
        ResourceDeposit[] deposits = {
            new ResourceDeposit(ResourceType.FERTILE_SOIL, 0.5, 0),
            new ResourceDeposit(ResourceType.TIMBER, 400, 0.5),
            new ResourceDeposit(ResourceType.FISH, 300, 0.4),
            new ResourceDeposit(ResourceType.STONE, 5000, 0)
        };
        ProvinceStats stats = ProvinceStats.compute(List.of(0, 1, 2, 3), terrain, deposits);

        ForageCapacity capacity = ForageCapacity.of(stats);

        assertThat(capacity.grain()).isCloseTo(1.6 * 0.5 + 0.9, within(1e-9));
        assertThat(capacity.fish()).isCloseTo(2.0, within(1e-9));
        assertThat(capacity.total()).isCloseTo(3.7, within(1e-9));
    }

    @Test
    void betterSoilFeedsMorePeople() {
        Terrain[] terrain = {Terrain.PLAINS};
        ProvinceStats poor = ProvinceStats.compute(
                List.of(0), terrain, new ResourceDeposit[] {new ResourceDeposit(ResourceType.FERTILE_SOIL, 0.5, 0)});
        ProvinceStats rich = ProvinceStats.compute(
                List.of(0), terrain, new ResourceDeposit[] {new ResourceDeposit(ResourceType.FERTILE_SOIL, 1.0, 0)});
        assertThat(ForageCapacity.of(rich).total()).isGreaterThan(ForageCapacity.of(poor).total());
    }

    @Test
    void noneHasNoCapacityAndNegativeValuesAreRejected() {
        assertThat(ForageCapacity.none().total()).isZero();
        assertThatThrownBy(() -> new ForageCapacity(-1, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.economy.*Test'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Good`, `Stockpile` and `ForageCapacity`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/economy/Good.java`**

```java
package worldsim.economy;

/** The 14 goods of the design (spec 6.1). {@code foodValue} is the food units one unit feeds. */
public enum Good {
    LOGS(0),
    STONE(0),
    CLAY(0),
    ORE(0),
    GRAIN(1.0),
    FISH(1.2),
    PLANKS(0),
    BRICKS(0),
    IRON(0),
    FLOUR(0),
    BREAD(1.6),
    TOOLS(0),
    WEAPONS(0),
    FURNITURE(0);

    private final double foodValue;

    Good(double foodValue) {
        this.foodValue = foodValue;
    }

    public double foodValue() {
        return foodValue;
    }

    public boolean isEdible() {
        return foodValue > 0;
    }
}
```

**`core/src/main/java/worldsim/economy/Stockpile.java`**

```java
package worldsim.economy;

import java.util.EnumMap;
import java.util.Map;

/** A store of goods. Amounts never go negative. */
public final class Stockpile {

    private final Map<Good, Double> amounts = new EnumMap<>(Good.class);

    public double get(Good good) {
        return amounts.getOrDefault(good, 0.0);
    }

    public void add(Good good, double amount) {
        if (amount < 0 || Double.isNaN(amount)) {
            throw new IllegalArgumentException("cannot add a negative amount: " + amount);
        }
        amounts.merge(good, amount, Double::sum);
    }

    /** Removes up to {@code amount} and returns how much was actually removed. */
    public double remove(Good good, double amount) {
        if (amount < 0 || Double.isNaN(amount)) {
            throw new IllegalArgumentException("cannot remove a negative amount: " + amount);
        }
        double removed = Math.min(amount, get(good));
        amounts.put(good, get(good) - removed);
        return removed;
    }

    /** Total food units available across all edible goods. */
    public double foodValue() {
        double total = 0;
        for (Good good : Good.values()) {
            if (good.isEdible()) {
                total += get(good) * good.foodValue();
            }
        }
        return total;
    }

    /**
     * Eats up to {@code foodUnits}, using edible goods in enum order (grain, fish, bread), and
     * returns the food units actually eaten.
     */
    public double consumeFood(double foodUnits) {
        double remaining = foodUnits;
        for (Good good : Good.values()) {
            if (remaining <= 0) {
                break;
            }
            if (!good.isEdible()) {
                continue;
            }
            double availableUnits = get(good) * good.foodValue();
            double eaten = Math.min(remaining, availableUnits);
            if (eaten > 0) {
                amounts.put(good, Math.max(0.0, get(good) - eaten / good.foodValue()));
                remaining -= eaten;
            }
        }
        return foodUnits - remaining;
    }

    /**
     * Throws away food beyond {@code maxFoodUnits}, shrinking every edible good by the same share,
     * and returns the food units wasted.
     */
    public double trimFood(double maxFoodUnits) {
        double total = foodValue();
        if (total <= maxFoodUnits) {
            return 0.0;
        }
        double keep = Math.max(0.0, maxFoodUnits) / total;
        for (Good good : Good.values()) {
            if (good.isEdible()) {
                amounts.put(good, get(good) * keep);
            }
        }
        return total - foodValue();
    }
}
```

**`core/src/main/java/worldsim/economy/ForageCapacity.java`**

```java
package worldsim.economy;

import worldsim.world.ProvinceStats;
import worldsim.world.ResourceType;

/**
 * How much food a province's wild land can sustainably yield per day to unlimited foragers
 * (food units per day), split into grain-like foods (plants, game, berries) and fish. Wild
 * foraging is a flow limit; it is not depleted in this milestone.
 */
public record ForageCapacity(double grain, double fish) {

    /** Food per day per unit of soil quality on farmland tiles (quality is 0.5 to 1.0). */
    static final double GRAIN_PER_SOIL_QUALITY = 1.6;
    /** Food per day from each forest tile (nuts, berries, game). */
    static final double GRAIN_PER_FOREST_TILE = 0.9;
    /** Food per day from each tile with fish. */
    static final double FISH_PER_FISH_TILE = 2.0;

    public ForageCapacity {
        if (grain < 0 || fish < 0) {
            throw new IllegalArgumentException("capacity must not be negative");
        }
    }

    public static ForageCapacity none() {
        return new ForageCapacity(0, 0);
    }

    public double total() {
        return grain + fish;
    }

    /** The capacity of a province, from the farmland, forest and fish tiles counted in its stats. */
    public static ForageCapacity of(ProvinceStats stats) {
        double grain = GRAIN_PER_SOIL_QUALITY * stats.amount(ResourceType.FERTILE_SOIL)
                + GRAIN_PER_FOREST_TILE * stats.tiles(ResourceType.TIMBER);
        double fish = FISH_PER_FISH_TILE * stats.tiles(ResourceType.FISH);
        return new ForageCapacity(grain, fish);
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.economy.*Test'`

Expected: `BUILD SUCCESSFUL`; 7 + 3 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add goods, the food store and wild-food capacity"
```

---

### Task 7: Creating the founding population

**Files:**
- Create: `core/src/main/java/worldsim/sim/FoundingPopulation.java`
- Test: `core/src/test/java/worldsim/sim/FoundingPopulationTest.java`

**Interfaces:**
- Consumes: `Population`, `Household`, `Human`, `Sex`, `Traits`, `SimClock`, `LifeStage` (Tasks 4 and 5).
- Produces: `FoundingPopulation.create(RandomGenerator rng, int size)` returns a `Population` of exactly `size` people (at least 2): about 70% of households are couples with up to three children, 15% are two unrelated adults, and the rest are single adults (8% of them elderly). Each child has an adult in the household. Throws `IllegalArgumentException` below 2 people.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/sim/FoundingPopulationTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Population;
import worldsim.people.Sex;

class FoundingPopulationTest {

    @Test
    void createsExactlyTheRequestedNumberOfPeopleInRoughlyFourPerHousehold() {
        for (long seed = 1; seed <= 20; seed++) {
            Population population = FoundingPopulation.create(new SplittableRandom(seed), 50);
            assertThat(population.size()).isEqualTo(50);
            assertThat(population.households().size()).isBetween(9, 22);
            int members = population.households().stream().mapToInt(Household::size).sum();
            assertThat(members).isEqualTo(50);
        }
    }

    @Test
    void hasAdultsChildrenAndMarriedCouplesWhoShareAHousehold() {
        Population population = FoundingPopulation.create(new SplittableRandom(3), 50);
        int adults = 0;
        int children = 0;
        int couples = 0;
        for (Human human : population.humans()) {
            int age = SimClock.ageYears(human.birthDay(), 0);
            if (LifeStage.isAdult(age)) {
                adults++;
            } else {
                children++;
            }
            Human spouse = human.spouse();
            if (spouse != null) {
                assertThat(spouse.spouse()).isSameAs(human);
                assertThat(spouse.household()).isSameAs(human.household());
                assertThat(spouse.sex()).isNotEqualTo(human.sex());
                if (human.sex() == Sex.MALE) {
                    couples++;
                }
            }
        }
        assertThat(adults).isGreaterThan(20);
        assertThat(children).isGreaterThan(3);
        assertThat(couples).isGreaterThanOrEqualTo(3);
    }

    @Test
    void everyChildHasAnAdultInTheHousehold() {
        for (long seed = 1; seed <= 20; seed++) {
            Population population = FoundingPopulation.create(new SplittableRandom(seed), 50);
            for (Household household : population.households()) {
                boolean hasAdult = household.members().stream()
                        .anyMatch(m -> LifeStage.isAdult(SimClock.ageYears(m.birthDay(), 0)));
                assertThat(hasAdult).as("seed %d household %d", seed, household.id()).isTrue();
            }
        }
    }

    @Test
    void sameSeedGivesSamePeople() {
        Population a = FoundingPopulation.create(new SplittableRandom(8), 50);
        Population b = FoundingPopulation.create(new SplittableRandom(8), 50);
        for (int i = 0; i < 50; i++) {
            assertThat(a.humans().get(i).birthDay()).isEqualTo(b.humans().get(i).birthDay());
            assertThat(a.humans().get(i).traits()).isEqualTo(b.humans().get(i).traits());
            assertThat(a.humans().get(i).household().id()).isEqualTo(b.humans().get(i).household().id());
        }
    }

    @Test
    void rejectsPopulationsTooSmallToStart() {
        assertThatThrownBy(() -> FoundingPopulation.create(new SplittableRandom(1), 1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.FoundingPopulationTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `FoundingPopulation`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/sim/FoundingPopulation.java`**

```java
package worldsim.sim;

import java.util.random.RandomGenerator;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Population;
import worldsim.people.Sex;
import worldsim.people.Traits;

/**
 * Creates the people a founding nation starts with: mostly couples with up to three children,
 * plus some single adults, about one household for every four people.
 */
public final class FoundingPopulation {

    private FoundingPopulation() {}

    public static Population create(RandomGenerator rng, int size) {
        if (size < 2) {
            throw new IllegalArgumentException("a founding population needs at least 2 people, was " + size);
        }
        Population population = new Population();
        int remaining = size;
        while (remaining > 0) {
            double roll = rng.nextDouble();
            if (remaining >= 2 && roll < 0.70) {
                remaining -= family(population, rng, remaining);
            } else if (remaining >= 2 && roll < 0.85) {
                remaining -= twoAdults(population, rng);
            } else {
                remaining -= single(population, rng);
            }
        }
        return population;
    }

    private static int family(Population population, RandomGenerator rng, int remaining) {
        int children = rng.nextInt(Math.min(3, remaining - 2) + 1);
        int manAge = 20 + rng.nextInt(21);
        int womanAge = Math.max(18, Math.min(40, manAge - 4 + rng.nextInt(9)));
        Household household = population.newHousehold();
        Human man = add(population, rng, Sex.MALE, manAge, household);
        Human woman = add(population, rng, Sex.FEMALE, womanAge, household);
        man.marry(woman);
        for (int c = 0; c < children; c++) {
            int age = rng.nextInt(Math.max(1, Math.min(15, womanAge - 15)));
            add(population, rng, randomSex(rng), age, household);
        }
        return 2 + children;
    }

    private static int twoAdults(Population population, RandomGenerator rng) {
        Household household = population.newHousehold();
        add(population, rng, randomSex(rng), 18 + rng.nextInt(28), household);
        add(population, rng, randomSex(rng), 18 + rng.nextInt(28), household);
        return 2;
    }

    private static int single(Population population, RandomGenerator rng) {
        Household household = population.newHousehold();
        int age = rng.nextDouble() < 0.08 ? 56 + rng.nextInt(15) : 18 + rng.nextInt(38);
        add(population, rng, randomSex(rng), age, household);
        return 1;
    }

    private static Human add(Population population, RandomGenerator rng, Sex sex, int age, Household household) {
        long birthDay = -((long) age * SimClock.DAYS_PER_YEAR) - rng.nextInt(SimClock.DAYS_PER_YEAR);
        return population.addHuman(sex, birthDay, Traits.random(rng), household);
    }

    private static Sex randomSex(RandomGenerator rng) {
        return rng.nextBoolean() ? Sex.FEMALE : Sex.MALE;
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.FoundingPopulationTest'`

Expected: `BUILD SUCCESSFUL`; 5 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the founding population generator"
```

---

### Task 8: Camp state, yearly records and rollups

**Files:**
- Create: `core/src/main/java/worldsim/sim/DeathCause.java`, `core/src/main/java/worldsim/sim/YearSummary.java`, `core/src/main/java/worldsim/sim/PopulationStats.java`, `core/src/main/java/worldsim/sim/CampEnvironment.java`, `core/src/main/java/worldsim/sim/CampLedger.java`, `core/src/main/java/worldsim/sim/Camp.java`
- Test helper: `core/src/test/java/worldsim/sim/CampFixture.java`
- Test: `core/src/test/java/worldsim/sim/CampStateTest.java`

**Interfaces:**
- Consumes: `Population`, `Human`, `HappinessModel`, `Stockpile`, `ForageCapacity`, `FoundingPopulation`, `SimClock`, `LifeStage` (Tasks 3, 4, 5, 6 and 7).
- Produces:
  - `enum DeathCause { NATURAL, STARVATION }`.
  - `record YearSummary(int year, int population, int households, int births, int naturalDeaths, int starvationDeaths, int marriages, double foodStock, double averageFoodSatisfaction, double meanHappiness, double meanApproval, double contentShare, double strugglingShare, double miserableShare)`.
  - `record PopulationStats(...)` with `static of(Population, long day)`; nested `record Distribution(content, struggling, miserable)`.
  - `record CampEnvironment(double foodStorage, double shelterCapacity, double shelterQuality, double healerCoverage, double orderLevel, double amenityCoverage, double rightsLevel, double fairnessLevel, double peaceLevel)` with `static founding()`.
  - `CampLedger`: `recordBirth()`, `recordDeath(DeathCause)`, `recordMarriage()`, `recordFoodDay(double)`, `totalBirths()`, `totalDeaths()`, `history()`; package-private `closeYear(int year, PopulationStats, double foodStock)`.
  - `Camp(int settlementId, String name, int provinceId, Population, Stockpile, CampEnvironment, ForageCapacity)` with accessors `settlementId()`, `name()`, `provinceId()`, `population()`, `stockpile()`, `environment()`, `forage()`, `ledger()`, `startingPopulation()`, `foodSatisfaction()`, `setFoodSatisfaction(double)` (clamped); package-private `closeYear(int year, long day)`.
  - Test helper `CampFixture`: `NEUTRAL`, `camp(long seed, ForageCapacity, double foodDays)`, `camp(Population, ForageCapacity, double foodDays)`, `dailyDemand(Population, long day)`, `add(Population, Household, Sex, int age)`, `adults(int count, int age)`.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/sim/CampStateTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.people.Population;
import worldsim.people.Sex;

class CampStateTest {

    @Test
    void foundingEnvironmentIsTentsAtPeaceWithModerateRights() {
        CampEnvironment env = CampEnvironment.founding();
        assertThat(env.foodStorage()).isEqualTo(6000);
        assertThat(env.shelterCapacity()).isEqualTo(80);
        assertThat(env.shelterQuality()).isEqualTo(0.6);
        assertThat(env.healerCoverage()).isZero();
        assertThat(env.amenityCoverage()).isZero();
        assertThat(env.peaceLevel()).isEqualTo(1.0);
        assertThat(env.fairnessLevel()).isEqualTo(1.0);
    }

    @Test
    void populationStatsSplitPeopleIntoContentStrugglingAndMiserable() {
        Population population = CampFixture.adults(5, 30);
        double[] happiness = {0.9, 0.7, 0.5, 0.4, 0.1};
        for (int i = 0; i < 5; i++) {
            population.humans().get(i).setHappiness(happiness[i]);
            population.humans().get(i).setApproval(0.65);
        }

        PopulationStats stats = PopulationStats.of(population, 0);

        assertThat(stats.population()).isEqualTo(5);
        assertThat(stats.households()).isEqualTo(5);
        assertThat(stats.meanAge()).isEqualTo(30.0);
        assertThat(stats.meanHappiness()).isCloseTo(0.52, within(1e-9));
        assertThat(stats.meanApproval()).isCloseTo(0.65, within(1e-9));
        assertThat(stats.happiness().content()).isCloseTo(0.4, within(1e-9));
        assertThat(stats.happiness().struggling()).isCloseTo(0.4, within(1e-9));
        assertThat(stats.happiness().miserable()).isCloseTo(0.2, within(1e-9));
        assertThat(stats.approval().content()).isEqualTo(1.0);
    }

    @Test
    void anEmptyPopulationHasZeroStats() {
        PopulationStats stats = PopulationStats.of(new Population(), 0);
        assertThat(stats.population()).isZero();
        assertThat(stats.meanHappiness()).isZero();
        assertThat(stats.happiness().content()).isZero();
    }

    @Test
    void theLedgerCountsEventsAndFilesOneSummaryPerYear() {
        Camp camp = CampFixture.camp(1, new ForageCapacity(30, 10), 90);
        camp.ledger().recordBirth();
        camp.ledger().recordBirth();
        camp.ledger().recordDeath(DeathCause.NATURAL);
        camp.ledger().recordDeath(DeathCause.STARVATION);
        camp.ledger().recordMarriage();
        camp.ledger().recordFoodDay(1.0);
        camp.ledger().recordFoodDay(0.5);

        camp.closeYear(1, 359);

        YearSummary first = camp.ledger().history().get(0);
        assertThat(first.year()).isEqualTo(1);
        assertThat(first.population()).isEqualTo(50);
        assertThat(first.births()).isEqualTo(2);
        assertThat(first.naturalDeaths()).isEqualTo(1);
        assertThat(first.starvationDeaths()).isEqualTo(1);
        assertThat(first.marriages()).isEqualTo(1);
        assertThat(first.averageFoodSatisfaction()).isCloseTo(0.75, within(1e-9));
        assertThat(first.foodStock()).isGreaterThan(0);

        camp.closeYear(2, 719);

        YearSummary second = camp.ledger().history().get(1);
        assertThat(second.births()).isZero();
        assertThat(second.naturalDeaths()).isZero();
        assertThat(second.averageFoodSatisfaction()).isEqualTo(1.0);
        assertThat(camp.ledger().totalBirths()).isEqualTo(2);
        assertThat(camp.ledger().totalDeaths()).isEqualTo(2);
    }

    @Test
    void aCampRemembersItsStartingPopulationAndClampsFoodSatisfaction() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 0);
        assertThat(camp.startingPopulation()).isEqualTo(50);
        camp.setFoodSatisfaction(3.0);
        assertThat(camp.foodSatisfaction()).isEqualTo(1.0);
        camp.setFoodSatisfaction(-1.0);
        assertThat(camp.foodSatisfaction()).isZero();
        assertThat(camp.stockpile().get(Good.GRAIN)).isZero();
        assertThat(CampFixture.add(camp.population(), camp.population().newHousehold(), Sex.MALE, 30).id()).isEqualTo(50);
        assertThat(camp.startingPopulation()).isEqualTo(50);
    }
}
```

**`core/src/test/java/worldsim/sim/CampFixture.java`**

```java
package worldsim.sim;

import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.economy.Stockpile;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Population;
import worldsim.people.Sex;
import worldsim.people.Traits;
import worldsim.world.gen.RngStreams;

/** Builds camps for system tests. */
final class CampFixture {

    static final Traits NEUTRAL = new Traits(0.5, 0.5, 0.5);

    private CampFixture() {}

    /** A 50-person founding camp with the given wild food and a store of {@code foodDays} days of food. */
    static Camp camp(long seed, ForageCapacity forage, double foodDays) {
        Population population = FoundingPopulation.create(RngStreams.stream(seed, "fixture"), 50);
        return camp(population, forage, foodDays);
    }

    static Camp camp(Population population, ForageCapacity forage, double foodDays) {
        Stockpile stockpile = new Stockpile();
        stockpile.add(Good.GRAIN, dailyDemand(population, 0) * foodDays);
        return new Camp(0, "Testville", 0, population, stockpile, CampEnvironment.founding(), forage);
    }

    /** Food units the population eats per day on the given day. */
    static double dailyDemand(Population population, long day) {
        double demand = 0;
        for (Human human : population.humans()) {
            demand += LifeStage.foodNeed(SimClock.ageYears(human.birthDay(), day));
        }
        return demand;
    }

    /** Adds a human of the given age (on day 0) to the household. */
    static Human add(Population population, Household household, Sex sex, int age) {
        return population.addHuman(sex, -((long) age * SimClock.DAYS_PER_YEAR), NEUTRAL, household);
    }

    /** A population of {@code count} unrelated adults of the given age, one household each. */
    static Population adults(int count, int age) {
        Population population = new Population();
        for (int i = 0; i < count; i++) {
            add(population, population.newHousehold(), i % 2 == 0 ? Sex.FEMALE : Sex.MALE, age);
        }
        return population;
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.CampStateTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Camp`, `CampLedger`, `CampEnvironment` and `PopulationStats`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/sim/DeathCause.java`**

```java
package worldsim.sim;

public enum DeathCause {
    /** Old age and illness. */
    NATURAL,
    /** Hunger-driven frailty while the camp is short of food. */
    STARVATION
}
```

**`core/src/main/java/worldsim/sim/YearSummary.java`**

```java
package worldsim.sim;

/**
 * One camp's figures for one completed year. Population, households, stock and the happiness
 * figures are measured on the last day of the year; the rest cover the whole year.
 */
public record YearSummary(
        int year,
        int population,
        int households,
        int births,
        int naturalDeaths,
        int starvationDeaths,
        int marriages,
        double foodStock,
        double averageFoodSatisfaction,
        double meanHappiness,
        double meanApproval,
        double contentShare,
        double strugglingShare,
        double miserableShare) {}
```

**`core/src/main/java/worldsim/sim/PopulationStats.java`**

```java
package worldsim.sim;

import worldsim.people.HappinessModel;
import worldsim.people.Human;
import worldsim.people.Population;

/**
 * Rollups of a population (spec 5.6): means and the distribution of happiness and approval.
 * Unrest is driven by the miserable share, not by the mean.
 */
public record PopulationStats(
        int population,
        int households,
        double meanAge,
        double meanHappiness,
        double meanApproval,
        Distribution happiness,
        Distribution approval) {

    /** Shares of people who are content (at least 0.6), struggling (0.3 to 0.6) and miserable (below 0.3). */
    public record Distribution(double content, double struggling, double miserable) {

        static Distribution empty() {
            return new Distribution(0, 0, 0);
        }
    }

    public static PopulationStats of(Population population, long day) {
        int count = population.size();
        if (count == 0) {
            return new PopulationStats(0, 0, 0, 0, 0, Distribution.empty(), Distribution.empty());
        }
        double ageSum = 0;
        double happinessSum = 0;
        double approvalSum = 0;
        int[] happy = new int[3];
        int[] approving = new int[3];
        for (Human human : population.humans()) {
            ageSum += SimClock.ageYears(human.birthDay(), day);
            happinessSum += human.happiness();
            approvalSum += human.approval();
            happy[bucket(human.happiness())]++;
            approving[bucket(human.approval())]++;
        }
        return new PopulationStats(
                count,
                population.households().size(),
                ageSum / count,
                happinessSum / count,
                approvalSum / count,
                distribution(happy, count),
                distribution(approving, count));
    }

    private static int bucket(double value) {
        if (value >= HappinessModel.CONTENT_FROM) {
            return 0;
        }
        return value >= HappinessModel.MISERABLE_BELOW ? 1 : 2;
    }

    private static Distribution distribution(int[] counts, int total) {
        return new Distribution((double) counts[0] / total, (double) counts[1] / total, (double) counts[2] / total);
    }
}
```

**`core/src/main/java/worldsim/sim/CampEnvironment.java`**

```java
package worldsim.sim;

/**
 * The surroundings that decide a camp's need scores, each in [0, 1] except shelter capacity.
 * Later milestones derive these from buildings, laws and war; in the founding camp they are
 * fixed values.
 *
 * @param foodStorage     food units the camp can store; anything beyond is lost
 * @param shelterCapacity number of people the camp's shelter can hold
 * @param shelterQuality  comfort of that shelter
 * @param healerCoverage  share of people reached by healers
 * @param orderLevel      law and order
 * @param amenityCoverage share of people reached by taverns and similar amenities
 * @param rightsLevel     freedom granted by the rights law
 * @param fairnessLevel   fairness of taxes and inequality
 * @param peaceLevel      absence of war and occupation
 */
public record CampEnvironment(
        double foodStorage,
        double shelterCapacity,
        double shelterQuality,
        double healerCoverage,
        double orderLevel,
        double amenityCoverage,
        double rightsLevel,
        double fairnessLevel,
        double peaceLevel) {

    /**
     * A fresh founding camp: room to store 6,000 food units, tents for 80 people, no healer or
     * amenities, moderate rights, no tax, at peace.
     */
    public static CampEnvironment founding() {
        return new CampEnvironment(6000, 80, 0.6, 0.0, 0.7, 0.0, 0.7, 1.0, 1.0);
    }
}
```

**`core/src/main/java/worldsim/sim/CampLedger.java`**

```java
package worldsim.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Counts births, deaths and marriages for a camp, and keeps one {@link YearSummary} per finished year. */
public final class CampLedger {

    private final List<YearSummary> history = new ArrayList<>();
    private int births;
    private int naturalDeaths;
    private int starvationDeaths;
    private int marriages;
    private double foodSatisfactionSum;
    private int foodSatisfactionDays;
    private long totalBirths;
    private long totalDeaths;

    public void recordBirth() {
        births++;
        totalBirths++;
    }

    public void recordDeath(DeathCause cause) {
        if (cause == DeathCause.STARVATION) {
            starvationDeaths++;
        } else {
            naturalDeaths++;
        }
        totalDeaths++;
    }

    public void recordMarriage() {
        marriages++;
    }

    public void recordFoodDay(double satisfaction) {
        foodSatisfactionSum += satisfaction;
        foodSatisfactionDays++;
    }

    public long totalBirths() {
        return totalBirths;
    }

    public long totalDeaths() {
        return totalDeaths;
    }

    public List<YearSummary> history() {
        return Collections.unmodifiableList(history);
    }

    /** Files this year's summary and resets the yearly counters. */
    void closeYear(int year, PopulationStats stats, double foodStock) {
        double averageFood = foodSatisfactionDays == 0 ? 1.0 : foodSatisfactionSum / foodSatisfactionDays;
        history.add(new YearSummary(
                year,
                stats.population(),
                stats.households(),
                births,
                naturalDeaths,
                starvationDeaths,
                marriages,
                foodStock,
                averageFood,
                stats.meanHappiness(),
                stats.meanApproval(),
                stats.happiness().content(),
                stats.happiness().struggling(),
                stats.happiness().miserable()));
        births = 0;
        naturalDeaths = 0;
        starvationDeaths = 0;
        marriages = 0;
        foodSatisfactionSum = 0;
        foodSatisfactionDays = 0;
    }
}
```

**`core/src/main/java/worldsim/sim/Camp.java`**

```java
package worldsim.sim;

import worldsim.economy.ForageCapacity;
import worldsim.economy.Stockpile;
import worldsim.people.Population;

/** One community living communally in a province: its people, shared stockpile and surroundings. */
public final class Camp {

    private final int settlementId;
    private final String name;
    private final int provinceId;
    private final Population population;
    private final Stockpile stockpile;
    private final CampEnvironment environment;
    private final ForageCapacity forage;
    private final CampLedger ledger = new CampLedger();
    private final int startingPopulation;
    private double foodSatisfaction = 1.0;

    public Camp(
            int settlementId,
            String name,
            int provinceId,
            Population population,
            Stockpile stockpile,
            CampEnvironment environment,
            ForageCapacity forage) {
        this.settlementId = settlementId;
        this.name = name;
        this.provinceId = provinceId;
        this.population = population;
        this.stockpile = stockpile;
        this.environment = environment;
        this.forage = forage;
        this.startingPopulation = population.size();
    }

    public int settlementId() {
        return settlementId;
    }

    public String name() {
        return name;
    }

    public int provinceId() {
        return provinceId;
    }

    public Population population() {
        return population;
    }

    public Stockpile stockpile() {
        return stockpile;
    }

    public CampEnvironment environment() {
        return environment;
    }

    public ForageCapacity forage() {
        return forage;
    }

    public CampLedger ledger() {
        return ledger;
    }

    /** Population when the camp was created; used to check birth and death accounting. */
    public int startingPopulation() {
        return startingPopulation;
    }

    /** Share of yesterday's food demand that was met, in [0, 1]. */
    public double foodSatisfaction() {
        return foodSatisfaction;
    }

    public void setFoodSatisfaction(double value) {
        foodSatisfaction = Math.max(0.0, Math.min(1.0, value));
    }

    /** Files the summary of the year that ends on {@code day}; {@code year} is 1-based. */
    void closeYear(int year, long day) {
        ledger.closeYear(year, PopulationStats.of(population, day), stockpile.foodValue());
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.CampStateTest'`

Expected: `BUILD SUCCESSFUL`; 5 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add camp state, yearly records and population rollups"
```

---

### Task 9: The needs system

**Files:**
- Create: `core/src/main/java/worldsim/sim/SimSystem.java`, `core/src/main/java/worldsim/sim/NeedsSystem.java`
- Test: `core/src/test/java/worldsim/sim/NeedsSystemTest.java`

**Interfaces:**
- Consumes: `Camp`, `CampEnvironment`, `Needs`, `Need`, `Stockpile`, `LifeStage`, `SimClock`, `Household`, `Human` (Tasks 1, 4, 5, 6 and 8).
- Produces:
  - `interface SimSystem { Cadence cadence(); void update(long day, List<Camp> camps); }`.
  - `NeedsSystem implements SimSystem` (daily). Everyone eats from the camp's stockpile, sharing the shortfall equally. Health moves toward a target: the age cap when fully fed (at or above 0.9), and the cap times the square of (satisfaction / 0.9) when short. Need scores are then set from the camp state: food from satisfaction, shelter from the shelter quality times the share housed, health from the human, order and peace and rights and fairness from the environment, community from amenity coverage, family from recent loss (grief fades over 360 days) and whether the household has an adult.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/sim/NeedsSystemTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Need;
import worldsim.people.Population;
import worldsim.people.Sex;

class NeedsSystemTest {

    private final NeedsSystem system = new NeedsSystem();

    @Test
    void runsEveryDay() {
        assertThat(system.cadence()).isEqualTo(Cadence.DAILY);
    }

    @Test
    void everyoneEatsWhenThereIsEnoughFood() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 10);
        double demand = CampFixture.dailyDemand(camp.population(), 0);
        double before = camp.stockpile().foodValue();

        system.update(0, List.of(camp));

        assertThat(camp.foodSatisfaction()).isEqualTo(1.0);
        assertThat(before - camp.stockpile().foodValue()).isCloseTo(demand, within(1e-9));
        for (Human human : camp.population().humans()) {
            assertThat(human.needs().get(Need.FOOD)).isEqualTo(1.0);
        }
    }

    @Test
    void shortFoodIsSharedEquallyAndEmptiesTheStore() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 0.5);

        system.update(0, List.of(camp));

        assertThat(camp.foodSatisfaction()).isCloseTo(0.5, within(1e-9));
        assertThat(camp.stockpile().foodValue()).isCloseTo(0.0, within(1e-9));
        for (Human human : camp.population().humans()) {
            assertThat(human.needs().get(Need.FOOD)).isCloseTo(0.5, within(1e-9));
        }
    }

    @Test
    void hungerPullsHealthDownFastButNeverBelowZero() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 0);
        for (long day = 0; day < 30; day++) {
            system.update(day, List.of(camp));
        }
        for (Human human : camp.population().humans()) {
            assertThat(human.health()).isBetween(0.0, 0.5);
            assertThat(human.needs().get(Need.HEALTH)).isEqualTo(human.health());
        }
    }

    @Test
    void fedPeopleRecoverUpToTheHealthCapOfTheirAge() {
        Population population = new Population();
        Household home = population.newHousehold();
        Human young = CampFixture.add(population, home, Sex.FEMALE, 30);
        Human old = CampFixture.add(population, home, Sex.MALE, 70);
        young.setHealth(0.2);
        old.setHealth(0.2);
        Camp camp = CampFixture.camp(population, ForageCapacity.none(), 600);

        for (long day = 0; day < 400; day++) {
            system.update(day, List.of(camp));
        }

        assertThat(young.health()).isGreaterThan(0.95);
        assertThat(old.health()).isBetween(0.70, 0.76);
    }

    @Test
    void aHealerSpeedsUpRecovery() {
        double without = healthAfterTenDays(0.0);
        double with = healthAfterTenDays(1.0);
        assertThat(with).isGreaterThan(without);
    }

    private double healthAfterTenDays(double healerCoverage) {
        Population population = CampFixture.adults(4, 30);
        population.humans().forEach(h -> h.setHealth(0.2));
        CampEnvironment env = new CampEnvironment(6000, 80, 0.6, healerCoverage, 0.7, 0.0, 0.7, 1.0, 1.0);
        Camp camp = new Camp(0, "Healed", 0, population, CampFixture.camp(population, ForageCapacity.none(), 100).stockpile(), env, ForageCapacity.none());
        for (long day = 0; day < 10; day++) {
            system.update(day, List.of(camp));
        }
        return population.humans().get(0).health();
    }

    @Test
    void shelterShrinksWhenTheCampIsCrowded() {
        Camp roomy = CampFixture.camp(1, ForageCapacity.none(), 10);
        system.update(0, List.of(roomy));
        assertThat(roomy.population().humans().get(0).needs().get(Need.SHELTER)).isCloseTo(0.6, within(1e-9));

        Population population = CampFixture.adults(50, 30);
        CampEnvironment crowded = new CampEnvironment(6000, 25, 0.6, 0.0, 0.7, 0.0, 0.7, 1.0, 1.0);
        Camp tight = new Camp(0, "Tight", 0, population, CampFixture.camp(population, ForageCapacity.none(), 10).stockpile(), crowded, ForageCapacity.none());
        system.update(0, List.of(tight));
        assertThat(population.humans().get(0).needs().get(Need.SHELTER)).isCloseTo(0.3, within(1e-9));
    }

    @Test
    void griefFromALostFamilyMemberFadesOverAYear() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 500);
        Human mourner = camp.population().humans().get(0);
        mourner.markFamilyLoss();

        system.update(0, List.of(camp));
        assertThat(mourner.needs().get(Need.FAMILY)).isCloseTo(1.0 - 0.5 * (1.0 - 1.0 / 360), within(1e-9));

        for (long day = 1; day < 180; day++) {
            system.update(day, List.of(camp));
        }
        assertThat(mourner.needs().get(Need.FAMILY)).isCloseTo(0.75, within(0.01));

        for (long day = 180; day < 400; day++) {
            system.update(day, List.of(camp));
        }
        assertThat(mourner.needs().get(Need.FAMILY)).isEqualTo(1.0);
    }

    @Test
    void childrenLeftWithoutAnAdultFeelAlone() {
        Population population = new Population();
        Household orphans = population.newHousehold();
        Human child = CampFixture.add(population, orphans, Sex.FEMALE, 6);
        Household family = population.newHousehold();
        Human adult = CampFixture.add(population, family, Sex.MALE, 30);
        Camp camp = CampFixture.camp(population, ForageCapacity.none(), 50);

        system.update(0, List.of(camp));

        assertThat(child.needs().get(Need.FAMILY)).isLessThanOrEqualTo(0.3);
        assertThat(adult.needs().get(Need.FAMILY)).isEqualTo(1.0);
    }

    @Test
    void theOtherNeedsComeFromTheCampEnvironment() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 10);
        system.update(0, List.of(camp));
        var needs = camp.population().humans().get(0).needs();
        assertThat(needs.get(Need.ORDER)).isEqualTo(0.7);
        assertThat(needs.get(Need.JOB_SECURITY)).isEqualTo(1.0);
        assertThat(needs.get(Need.PEACE)).isEqualTo(1.0);
        assertThat(needs.get(Need.COMMUNITY)).isEqualTo(0.5);
        assertThat(needs.get(Need.RIGHTS)).isEqualTo(0.7);
        assertThat(needs.get(Need.FAIRNESS)).isEqualTo(1.0);
    }

    @Test
    void anEmptyCampIsSkipped() {
        Population empty = new Population();
        Camp camp = CampFixture.camp(empty, ForageCapacity.none(), 0);
        camp.stockpile().add(Good.GRAIN, 5);
        system.update(0, List.of(camp));
        assertThat(camp.stockpile().get(Good.GRAIN)).isEqualTo(5);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.NeedsSystemTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `NeedsSystem`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/sim/SimSystem.java`**

```java
package worldsim.sim;

import java.util.List;

/** One step of the daily simulation. Systems run in a fixed order; each declares how often it is due. */
public interface SimSystem {

    Cadence cadence();

    /** Runs the system for all camps on the given 0-based day. Called only when the cadence is due. */
    void update(long day, List<Camp> camps);
}
```

**`core/src/main/java/worldsim/sim/NeedsSystem.java`**

```java
package worldsim.sim;

import java.util.List;
import worldsim.economy.Stockpile;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Need;
import worldsim.people.Needs;

/**
 * Daily: everyone eats from the shared stockpile (pro rata when food is short), health reacts to
 * hunger, and every human's need scores are recomputed (spec 3.2 step 2, spec 5.2).
 */
public final class NeedsSystem implements SimSystem {

    /** Food satisfaction at or above this counts as fully fed. */
    static final double FULL_FOOD = 0.9;
    /** How fast health falls toward a lower target, per day. */
    static final double HEALTH_FALL_RATE = 0.03;
    /** How fast health recovers toward a higher target, per day. */
    static final double HEALTH_RISE_RATE = 0.01;
    /** Extra daily recovery rate at full healer coverage. */
    static final double HEALER_RISE_RATE = 0.02;
    /** Days over which grief for a lost family member fades. */
    static final double GRIEF_DAYS = 360.0;

    @Override
    public Cadence cadence() {
        return Cadence.DAILY;
    }

    @Override
    public void update(long day, List<Camp> camps) {
        for (Camp camp : camps) {
            updateCamp(day, camp);
        }
    }

    private void updateCamp(long day, Camp camp) {
        List<Human> humans = camp.population().humans();
        if (humans.isEmpty()) {
            return;
        }
        double demand = 0;
        for (Human human : humans) {
            demand += LifeStage.foodNeed(SimClock.ageYears(human.birthDay(), day));
        }
        Stockpile stockpile = camp.stockpile();
        double eaten = stockpile.consumeFood(demand);
        double satisfaction = demand <= 0 ? 1.0 : Math.min(1.0, eaten / demand);
        camp.setFoodSatisfaction(satisfaction);
        camp.ledger().recordFoodDay(satisfaction);

        CampEnvironment env = camp.environment();
        double housed = env.shelterCapacity() <= 0 ? 0.0 : Math.min(1.0, env.shelterCapacity() / humans.size());
        double shelter = env.shelterQuality() * housed;
        double community = 0.5 + 0.5 * env.amenityCoverage();

        for (Household household : camp.population().households()) {
            boolean hasAdult = false;
            for (Human member : household.members()) {
                hasAdult |= LifeStage.isAdult(SimClock.ageYears(member.birthDay(), day));
            }
            for (Human human : household.members()) {
                int age = SimClock.ageYears(human.birthDay(), day);
                updateHealth(human, age, satisfaction, env.healerCoverage());
                human.tickFamilyLoss();
                Needs needs = human.needs();
                needs.set(Need.FOOD, satisfaction);
                needs.set(Need.SHELTER, shelter);
                needs.set(Need.HEALTH, human.health());
                needs.set(Need.ORDER, env.orderLevel());
                needs.set(Need.JOB_SECURITY, 1.0); // everyone forages; jobs and unemployment arrive with buildings
                needs.set(Need.PEACE, env.peaceLevel());
                needs.set(Need.FAMILY, familyScore(human, hasAdult));
                needs.set(Need.COMMUNITY, community);
                needs.set(Need.RIGHTS, env.rightsLevel());
                needs.set(Need.FAIRNESS, env.fairnessLevel());
            }
        }
    }

    /**
     * Health moves toward a target set by how well fed the camp is: the age cap when fully fed,
     * and the cap times (satisfaction / 0.9) squared when short of food.
     */
    private static void updateHealth(Human human, int age, double satisfaction, double healerCoverage) {
        double target = LifeStage.healthCap(age);
        if (satisfaction < FULL_FOOD) {
            double ratio = satisfaction / FULL_FOOD;
            target *= ratio * ratio;
        }
        double health = human.health();
        double rate = target < health ? HEALTH_FALL_RATE : HEALTH_RISE_RATE + HEALER_RISE_RATE * healerCoverage;
        human.setHealth(health + rate * (target - health));
    }

    /** Family is full unless someone in the household died recently, and poor for a child with no adult at home. */
    private static double familyScore(Human human, boolean householdHasAdult) {
        double score = 1.0;
        if (human.daysSinceFamilyLoss() < GRIEF_DAYS) {
            score -= 0.5 * (1.0 - human.daysSinceFamilyLoss() / GRIEF_DAYS);
        }
        if (!householdHasAdult) {
            score = Math.min(score, 0.3);
        }
        return score;
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.NeedsSystemTest'`

Expected: `BUILD SUCCESSFUL`; 11 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the needs system: eating, health and need scores"
```

---

### Task 10: The foraging system

**Files:**
- Create: `core/src/main/java/worldsim/sim/ForagingSystem.java`
- Test: `core/src/test/java/worldsim/sim/ForagingSystemTest.java`

**Interfaces:**
- Consumes: `SimSystem`, `Camp`, `ForageCapacity`, `Good`, `Stockpile`, `LifeStage`, `SimClock` (Tasks 5, 6, 8 and 9).
- Produces: `ForagingSystem implements SimSystem` (daily). Labour is the sum over people of work capacity × (0.5 + 0.5 × health). Food gathered = capacity × tanh(labour × 2.0 / capacity), split between grain and fish in the province's proportions, added to the stockpile; then food above the camp's storage limit is trimmed. Package-private constant `BASE_YIELD = 2.0`.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/sim/ForagingSystemTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.people.Household;
import worldsim.people.Population;
import worldsim.people.Sex;

class ForagingSystemTest {

    private final ForagingSystem system = new ForagingSystem();

    private double foodGathered(Population population, ForageCapacity capacity) {
        Camp camp = CampFixture.camp(population, capacity, 0);
        system.update(0, List.of(camp));
        return camp.stockpile().foodValue();
    }

    @Test
    void runsEveryDay() {
        assertThat(system.cadence()).isEqualTo(Cadence.DAILY);
    }

    @Test
    void outputFollowsTheSaturationFormulaAndSplitsIntoGrainAndFish() {
        Camp camp = CampFixture.camp(CampFixture.adults(10, 30), new ForageCapacity(40, 10), 0);

        system.update(0, List.of(camp));

        double food = 50 * Math.tanh(10 * ForagingSystem.BASE_YIELD / 50);
        assertThat(camp.stockpile().get(Good.GRAIN)).isCloseTo(food * 0.8, within(1e-9));
        assertThat(camp.stockpile().get(Good.FISH)).isCloseTo(food * 0.2 / 1.2, within(1e-9));
        assertThat(camp.stockpile().foodValue()).isCloseTo(food, within(1e-9));
    }

    @Test
    void moreWorkersGatherMoreButWithDiminishingReturns() {
        ForageCapacity land = new ForageCapacity(40, 10);
        double ten = foodGathered(CampFixture.adults(10, 30), land);
        double twenty = foodGathered(CampFixture.adults(20, 30), land);
        double thirty = foodGathered(CampFixture.adults(30, 30), land);
        assertThat(twenty).isGreaterThan(ten);
        assertThat(thirty).isGreaterThan(twenty);
        assertThat(twenty - ten).isGreaterThan(thirty - twenty);
        assertThat(twenty).isLessThan(2 * ten);
        assertThat(thirty).isLessThan(50.0);
    }

    @Test
    void childrenDoNotWorkAndTheOldWorkHalf() {
        ForageCapacity land = new ForageCapacity(40, 10);
        assertThat(foodGathered(CampFixture.adults(10, 8), land)).isZero();
        double elders = foodGathered(CampFixture.adults(10, 70), land);
        assertThat(elders).isCloseTo(50 * Math.tanh(5 * ForagingSystem.BASE_YIELD / 50), within(1e-9));
    }

    @Test
    void weakPeopleWorkLess() {
        Population weak = CampFixture.adults(10, 30);
        weak.humans().forEach(h -> h.setHealth(0.0));
        assertThat(foodGathered(weak, new ForageCapacity(40, 10)))
                .isCloseTo(50 * Math.tanh(5 * ForagingSystem.BASE_YIELD / 50), within(1e-9));
    }

    @Test
    void landWithoutFoodGivesNothing() {
        assertThat(foodGathered(CampFixture.adults(10, 30), ForageCapacity.none())).isZero();
    }

    @Test
    void foodBeyondTheStorageLimitIsLost() {
        Population population = new Population();
        Household home = population.newHousehold();
        for (int i = 0; i < 30; i++) {
            CampFixture.add(population, home, Sex.MALE, 30);
        }
        Camp camp = CampFixture.camp(population, new ForageCapacity(150, 50), 0);
        for (long day = 0; day < 400; day++) {
            system.update(day, List.of(camp));
        }
        assertThat(camp.stockpile().foodValue()).isCloseTo(camp.environment().foodStorage(), within(1e-6));
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.ForagingSystemTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `ForagingSystem`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/sim/ForagingSystem.java`**

```java
package worldsim.sim;

import java.util.List;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.people.Human;

/**
 * Daily: everyone able to work forages the province's wild land (spec 6.6, communal phase).
 * Output saturates smoothly toward the province's {@link ForageCapacity} as more labour is added.
 */
public final class ForagingSystem implements SimSystem {

    /** Food units one full-time forager would gather per day on unlimited land. */
    static final double BASE_YIELD = 2.0;

    @Override
    public Cadence cadence() {
        return Cadence.DAILY;
    }

    @Override
    public void update(long day, List<Camp> camps) {
        for (Camp camp : camps) {
            ForageCapacity capacity = camp.forage();
            if (capacity.total() <= 0) {
                continue;
            }
            double labour = 0;
            for (Human human : camp.population().humans()) {
                int age = SimClock.ageYears(human.birthDay(), day);
                labour += LifeStage.workCapacity(age) * (0.5 + 0.5 * human.health());
            }
            double food = capacity.total() * Math.tanh(labour * BASE_YIELD / capacity.total());
            double grainFood = food * capacity.grain() / capacity.total();
            double fishFood = food * capacity.fish() / capacity.total();
            camp.stockpile().add(Good.GRAIN, grainFood / Good.GRAIN.foodValue());
            camp.stockpile().add(Good.FISH, fishFood / Good.FISH.foodValue());
            camp.stockpile().trimFood(camp.environment().foodStorage());
        }
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.ForagingSystemTest'`

Expected: `BUILD SUCCESSFUL`; 7 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the foraging system"
```

---

### Task 11: The happiness system

**Files:**
- Create: `core/src/main/java/worldsim/sim/HappinessSystem.java`
- Test: `core/src/test/java/worldsim/sim/HappinessSystemTest.java`

**Interfaces:**
- Consumes: `SimSystem`, `HappinessModel`, `Human`, `Camp` (Tasks 3, 4, 8 and 9).
- Produces: `HappinessSystem implements SimSystem` (daily). Each human's wellbeing, expectation and happiness are updated by the spec formulas. Approval moves toward happiness on the weekly tick only (the whole of happiness is attributed to the ruler, as no enemy hardship exists yet).

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/sim/HappinessSystemTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.people.HappinessModel;
import worldsim.people.Human;
import worldsim.people.Need;
import worldsim.people.Population;

class HappinessSystemTest {

    private final NeedsSystem needs = new NeedsSystem();
    private final HappinessSystem system = new HappinessSystem();

    private static double meanHappiness(Camp camp) {
        return camp.population().humans().stream().mapToDouble(Human::happiness).average().orElse(0);
    }

    @Test
    void runsEveryDay() {
        assertThat(system.cadence()).isEqualTo(Cadence.DAILY);
    }

    @Test
    void expectationAndHappinessFollowTheSpecFormulas() {
        Population population = CampFixture.adults(1, 30);
        Human human = population.humans().get(0);
        human.needs().set(Need.FOOD, 0.8);
        Camp camp = CampFixture.camp(population, ForageCapacity.none(), 0);
        double wellbeing = HappinessModel.wellbeing(human.needs(), human.weights());
        double expectation = HappinessModel.nextExpectation(human.expectation(), wellbeing);

        system.update(0, List.of(camp));

        assertThat(human.expectation()).isCloseTo(expectation, within(1e-12));
        assertThat(human.happiness()).isCloseTo(HappinessModel.happiness(wellbeing, expectation), within(1e-12));
    }

    @Test
    void approvalOnlyMovesOnTheWeeklyTick() {
        Population population = CampFixture.adults(1, 30);
        Human human = population.humans().get(0);
        Camp camp = CampFixture.camp(population, ForageCapacity.none(), 0);
        double start = human.approval();

        system.update(0, List.of(camp));
        assertThat(human.approval()).isEqualTo(start);

        system.update(6, List.of(camp));
        assertThat(human.approval()).isCloseTo(HappinessModel.nextApproval(start, human.happiness()), within(1e-12));
    }

    @Test
    void aSettledWellFedCampIsContent() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 600);
        for (long day = 0; day < 500; day++) {
            needs.update(day, List.of(camp));
            system.update(day, List.of(camp));
        }
        assertThat(meanHappiness(camp)).isBetween(0.70, 0.85);
        for (Human human : camp.population().humans()) {
            assertThat(human.happiness()).isBetween(0.6, 0.9);
            assertThat(human.approval()).isBetween(0.6, 0.9);
        }
    }

    @Test
    void aSuddenCutHurtsMoreThanNeverHavingHadIt() {
        Camp camp = CampFixture.camp(1, ForageCapacity.none(), 600);
        for (long day = 0; day < 400; day++) {
            needs.update(day, List.of(camp));
            system.update(day, List.of(camp));
        }
        double settled = meanHappiness(camp);

        camp.stockpile().remove(Good.GRAIN, camp.stockpile().get(Good.GRAIN));
        for (long day = 400; day < 410; day++) {
            needs.update(day, List.of(camp));
            system.update(day, List.of(camp));
        }

        assertThat(meanHappiness(camp)).isLessThan(settled - 0.1);
    }

    @Test
    void aHungryCampIsLessHappyThanAFedOne() {
        Camp fed = CampFixture.camp(1, ForageCapacity.none(), 600);
        Camp hungry = CampFixture.camp(1, ForageCapacity.none(), 0);
        for (long day = 0; day < 60; day++) {
            needs.update(day, List.of(fed, hungry));
            system.update(day, List.of(fed, hungry));
        }
        assertThat(meanHappiness(fed)).isGreaterThan(meanHappiness(hungry) + 0.15);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.HappinessSystemTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `HappinessSystem`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/sim/HappinessSystem.java`**

```java
package worldsim.sim;

import java.util.List;
import worldsim.people.HappinessModel;
import worldsim.people.Human;

/**
 * Daily: wellbeing, expectation and happiness from the need scores (spec 5.3). Weekly: approval of
 * the ruler follows happiness (spec 5.4).
 */
public final class HappinessSystem implements SimSystem {

    @Override
    public Cadence cadence() {
        return Cadence.DAILY;
    }

    @Override
    public void update(long day, List<Camp> camps) {
        boolean weekly = Cadence.WEEKLY.isDue(day);
        for (Camp camp : camps) {
            for (Human human : camp.population().humans()) {
                double wellbeing = HappinessModel.wellbeing(human.needs(), human.weights());
                double expectation = HappinessModel.nextExpectation(human.expectation(), wellbeing);
                human.setExpectation(expectation);
                human.setHappiness(HappinessModel.happiness(wellbeing, expectation));
                if (weekly) {
                    // No enemy-caused hardship exists yet, so all of happiness is attributed to the ruler.
                    human.setApproval(HappinessModel.nextApproval(human.approval(), human.happiness()));
                }
            }
        }
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.HappinessSystemTest'`

Expected: `BUILD SUCCESSFUL`; 6 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the happiness and approval system"
```

---

### Task 12: The lifecycle system

**Files:**
- Create: `core/src/main/java/worldsim/sim/LifecycleSystem.java`
- Test: `core/src/test/java/worldsim/sim/LifecycleSystemTest.java`

**Interfaces:**
- Consumes: `SimSystem`, `Camp`, `Population`, `Household`, `Human`, `Sex`, `Traits`, `CampLedger`, `DeathCause`, `LifeStage`, `SimClock`, `ForageCapacity` (Tasks 2, 4, 5, 6, 8 and 9).
- Produces: `LifecycleSystem(RandomGenerator rng) implements SimSystem` (monthly). Each month, per camp: illness and death (mortality by age, raised by poor health, crowding and hunger; a starvation death for hungry people with low health); orphans join the smallest household that has an adult; marriages between singles of similar age from different households (a couple starts a new household when the man's is full); births to fertile married women, gated by food satisfaction and by the granary holding at least 60 days of food. Package-private: `deaths`, `adoptOrphans` (static), `marriages`, `births`; public static `annualMortality(int age)` and `monthlyFromAnnual(double)`.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/sim/LifecycleSystemTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Population;
import worldsim.people.Sex;

class LifecycleSystemTest {

    /** Plenty of room and a healer, so disease and crowding stay out of the way. */
    private static final CampEnvironment SPACIOUS = new CampEnvironment(1_000_000, 1_000_000, 0.6, 1.0, 0.7, 0.0, 0.7, 1.0, 1.0);

    private static LifecycleSystem system(long seed) {
        return new LifecycleSystem(new SplittableRandom(seed));
    }

    private static Camp camp(Population population, double foodDays) {
        Camp base = CampFixture.camp(population, ForageCapacity.none(), foodDays);
        return new Camp(0, "Testville", 0, population, base.stockpile(), SPACIOUS, ForageCapacity.none());
    }

    @Test
    void runsMonthly() {
        assertThat(system(1).cadence()).isEqualTo(Cadence.MONTHLY);
    }

    @Test
    void mortalityIsHighForInfantsLowInYouthAndRisesSteeplyInOldAge() {
        assertThat(LifecycleSystem.annualMortality(0)).isGreaterThan(LifecycleSystem.annualMortality(2));
        assertThat(LifecycleSystem.annualMortality(2)).isGreaterThan(LifecycleSystem.annualMortality(10));
        assertThat(LifecycleSystem.annualMortality(30)).isLessThan(LifecycleSystem.annualMortality(60));
        assertThat(LifecycleSystem.annualMortality(60)).isLessThan(LifecycleSystem.annualMortality(80));
        assertThat(LifecycleSystem.annualMortality(90)).isCloseTo(0.438, within(0.01));
    }

    @Test
    void monthlyChanceMatchesTheYearlyChance() {
        double monthly = LifecycleSystem.monthlyFromAnnual(0.12);
        assertThat(monthly).isBetween(0.0100, 0.0110);
        assertThat(1 - Math.pow(1 - monthly, 12)).isCloseTo(0.12, within(1e-9));
        assertThat(LifecycleSystem.monthlyFromAnnual(5.0)).isCloseTo(1 - Math.pow(0.01, 1.0 / 12), within(1e-9));
    }

    @Test
    void oldPeopleDieAtTheExpectedMonthlyRate() {
        Camp camp = camp(CampFixture.adults(2000, 90), 100);
        system(7).deaths(0, camp);
        long deaths = camp.ledger().totalDeaths();
        assertThat(deaths).isBetween(55L, 130L);
        assertThat(camp.population().size()).isEqualTo(2000 - (int) deaths);
        assertThat(camp.ledger().history()).isEmpty();
    }

    @Test
    void hungryAndWeakPeopleDieOfStarvation() {
        Population population = CampFixture.adults(2000, 30);
        population.humans().forEach(h -> h.setHealth(0.1));
        Camp camp = camp(population, 0);
        camp.setFoodSatisfaction(0.2);

        system(7).deaths(0, camp);

        // 25% * (0.35 - 0.1) / 0.35 = 17.9% of 2000 people
        camp.closeYear(1, 0);
        assertThat(camp.ledger().history().get(0).starvationDeaths()).isBetween(280, 430);
    }

    @Test
    void wellFedWeakPeopleDoNotStarve() {
        Population population = CampFixture.adults(2000, 30);
        population.humans().forEach(h -> h.setHealth(0.1));
        Camp camp = camp(population, 100);
        camp.setFoodSatisfaction(1.0);

        system(7).deaths(0, camp);

        camp.closeYear(1, 0);
        assertThat(camp.ledger().history().get(0).starvationDeaths()).isZero();
    }

    @Test
    void aDeathMarksGriefInTheRestOfTheHousehold() {
        Population population = new Population();
        for (int h = 0; h < 400; h++) {
            Household household = population.newHousehold();
            for (int m = 0; m < 3; m++) {
                CampFixture.add(population, household, m % 2 == 0 ? Sex.FEMALE : Sex.MALE, 85);
            }
        }
        Camp camp = camp(population, 100);

        system(3).deaths(0, camp);

        int mourning = 0;
        for (Household household : population.households()) {
            boolean lostSomeone = household.size() < 3;
            for (Human member : household.members()) {
                if (lostSomeone) {
                    assertThat(member.daysSinceFamilyLoss()).isZero();
                    mourning++;
                } else {
                    assertThat(member.daysSinceFamilyLoss()).isEqualTo(Human.NO_RECENT_LOSS);
                }
            }
        }
        assertThat(mourning).as("some households lost someone and mourn").isGreaterThan(0);
    }

    @Test
    void orphanedChildrenMoveInWithTheSmallestHouseholdThatHasAnAdult() {
        Population population = new Population();
        Household big = population.newHousehold();
        CampFixture.add(population, big, Sex.FEMALE, 30);
        CampFixture.add(population, big, Sex.MALE, 32);
        CampFixture.add(population, big, Sex.FEMALE, 5);
        Household small = population.newHousehold();
        CampFixture.add(population, small, Sex.MALE, 40);
        Household orphans = population.newHousehold();
        Human a = CampFixture.add(population, orphans, Sex.FEMALE, 4);
        Human b = CampFixture.add(population, orphans, Sex.MALE, 7);

        LifecycleSystem.adoptOrphans(0, population);

        assertThat(a.household()).isSameAs(small);
        assertThat(b.household()).isSameAs(small);
        assertThat(small.size()).isEqualTo(3);
        assertThat(population.households()).containsExactly(big, small);
    }

    @Test
    void orphansWithNobodyToTakeThemInStayWhereTheyAre() {
        Population population = new Population();
        Household orphans = population.newHousehold();
        Human child = CampFixture.add(population, orphans, Sex.FEMALE, 4);

        LifecycleSystem.adoptOrphans(0, population);

        assertThat(child.household()).isSameAs(orphans);
    }

    @Test
    void singlesOfSimilarAgeFromDifferentHouseholdsMarry() {
        Population population = new Population();
        for (int i = 0; i < 300; i++) {
            CampFixture.add(population, population.newHousehold(), Sex.MALE, 30);
            CampFixture.add(population, population.newHousehold(), Sex.FEMALE, 28);
        }
        Camp camp = camp(population, 100);

        system(5).marriages(0, camp);

        camp.closeYear(1, 0);
        int marriages = camp.ledger().history().get(0).marriages();
        assertThat(marriages).isBetween(15, 50);
        int married = 0;
        for (Human human : population.humans()) {
            Human spouse = human.spouse();
            if (spouse != null) {
                married++;
                assertThat(spouse.spouse()).isSameAs(human);
                assertThat(spouse.household()).isSameAs(human.household());
                assertThat(spouse.sex()).isNotEqualTo(human.sex());
            }
        }
        assertThat(married).isEqualTo(2 * marriages);
        assertThat(population.size()).isEqualTo(600);
        assertThat(population.households()).hasSize(600 - marriages);
    }

    @Test
    void tooYoungOrTooOldPeopleDoNotMarry() {
        Population population = new Population();
        for (int i = 0; i < 300; i++) {
            CampFixture.add(population, population.newHousehold(), Sex.MALE, 17);
            CampFixture.add(population, population.newHousehold(), Sex.FEMALE, 60);
        }
        Camp camp = camp(population, 100);
        system(5).marriages(0, camp);
        camp.closeYear(1, 0);
        assertThat(camp.ledger().history().get(0).marriages()).isZero();
    }

    @Test
    void aCrowdedHouseholdDoesNotTakeInTheNewCouple() {
        Population population = new Population();
        List<Human> men = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            Household crowded = population.newHousehold();
            men.add(CampFixture.add(population, crowded, Sex.MALE, 28));
            for (int c = 0; c < 5; c++) {
                CampFixture.add(population, crowded, Sex.FEMALE, 6);
            }
            CampFixture.add(population, population.newHousehold(), Sex.FEMALE, 27);
        }
        Camp camp = camp(population, 100);

        system(2).marriages(0, camp);

        int couples = 0;
        for (Human man : men) {
            if (man.spouse() != null) {
                couples++;
                assertThat(man.household().size()).isEqualTo(2);
                assertThat(man.household()).isSameAs(man.spouse().household());
            }
        }
        assertThat(couples).isGreaterThan(0);
    }

    private static Population couples(int count, int womanAge) {
        Population population = new Population();
        for (int i = 0; i < count; i++) {
            Household home = population.newHousehold();
            Human wife = CampFixture.add(population, home, Sex.FEMALE, womanAge);
            Human husband = CampFixture.add(population, home, Sex.MALE, womanAge + 2);
            husband.marry(wife);
        }
        return population;
    }

    private static int birthsFor(Population population, double foodDays, double satisfaction, long seed) {
        Camp camp = camp(population, foodDays);
        camp.setFoodSatisfaction(satisfaction);
        system(seed).births(0, camp);
        camp.closeYear(1, 0);
        return camp.ledger().history().get(0).births();
    }

    @Test
    void marriedFertileWomenHaveBabiesInTheirOwnHousehold() {
        Population population = couples(400, 25);
        Camp camp = camp(population, 100);
        camp.setFoodSatisfaction(1.0);

        system(11).births(0, camp);

        // 400 * 0.03 * (0.6 + 0.4 * 0.75) = 10.8 expected
        int births = (int) camp.ledger().totalBirths();
        assertThat(births).isBetween(3, 22);
        assertThat(population.size()).isEqualTo(800 + births);
        int newborns = 0;
        for (Human human : population.humans()) {
            if (SimClock.ageYears(human.birthDay(), 0) == 0 && human.id() >= 800) {
                newborns++;
                assertThat(human.household().members()).anyMatch(m -> m.sex() == Sex.FEMALE && m.spouse() != null);
            }
        }
        assertThat(newborns).isEqualTo(births);
    }

    @Test
    void noBabiesInAFamineOrWithAnEmptyGranary() {
        assertThat(birthsFor(couples(400, 25), 100, 0.4, 11)).isZero();
        assertThat(birthsFor(couples(400, 25), 0, 1.0, 11)).isZero();
    }

    @Test
    void olderWomenAreLessFertileAndWomenPastFortyHaveNoBabies() {
        int young = birthsFor(couples(1500, 25), 100, 1.0, 4);
        int older = birthsFor(couples(1500, 38), 100, 1.0, 4);
        int past = birthsFor(couples(1500, 41), 100, 1.0, 4);
        assertThat(young).isGreaterThan((int) (older * 1.4));
        assertThat(older).isGreaterThan(0);
        assertThat(past).isZero();
    }

    @Test
    void unmarriedWomenHaveNoBabies() {
        Population population = CampFixture.adults(1000, 25);
        assertThat(birthsFor(population, 100, 1.0, 4)).isZero();
    }

    @Test
    void theWholeMonthlyStepKeepsPopulationAccountingConsistent() {
        Camp camp = camp(couples(100, 25), 100);
        camp.setFoodSatisfaction(1.0);
        LifecycleSystem lifecycle = system(21);
        for (int month = 1; month <= 24; month++) {
            lifecycle.update(month * 30L - 1, List.of(camp));
        }
        long expected = camp.startingPopulation() + camp.ledger().totalBirths() - camp.ledger().totalDeaths();
        assertThat(camp.population().size()).isEqualTo((int) expected);
        Map<Integer, Integer> seen = new HashMap<>();
        camp.population().humans().forEach(h -> seen.merge(h.id(), 1, Integer::sum));
        assertThat(seen.values()).allMatch(count -> count == 1);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.LifecycleSystemTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `LifecycleSystem`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/sim/LifecycleSystem.java`**

```java
package worldsim.sim;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Population;
import worldsim.people.Sex;
import worldsim.people.Traits;

/**
 * Monthly: illness and death, orphans taken in, marriages, births (spec 5.5). Migration needs
 * more than one settlement and arrives with the wanderers milestone.
 */
public final class LifecycleSystem implements SimSystem {

    static final double DISEASE_CHANCE = 0.02;
    /** Health below this makes a hungry person likely to die. */
    static final double STARVATION_HEALTH = 0.35;
    static final double MARRIAGE_CHANCE = 0.10;
    static final double BIRTH_CHANCE = 0.030;
    /** Days of food in the granary below which people postpone having children. */
    static final int SAFE_GRANARY_DAYS = 60;
    static final int MARRIAGE_MIN_AGE = 18;
    static final int MARRIAGE_MAX_AGE_GAP = 10;
    static final int FERTILE_FROM = 16;
    static final int FERTILE_UNTIL = 40;
    /** A married couple starts a new household instead of joining one this big. */
    static final int HOUSEHOLD_JOIN_LIMIT = 6;

    private final RandomGenerator rng;

    public LifecycleSystem(RandomGenerator rng) {
        this.rng = rng;
    }

    @Override
    public Cadence cadence() {
        return Cadence.MONTHLY;
    }

    @Override
    public void update(long day, List<Camp> camps) {
        for (Camp camp : camps) {
            deaths(day, camp);
            adoptOrphans(day, camp.population());
            marriages(day, camp);
            births(day, camp);
        }
    }

    /** Chance of dying in a year, by age and before the health adjustment. */
    static double annualMortality(int age) {
        double infant = age == 0 ? 0.12 : age < 5 ? 0.03 : 0.0;
        return 0.008 + 0.00012 * Math.exp(age / 11.0) + infant;
    }

    /** Converts a yearly chance into the equivalent monthly chance. */
    static double monthlyFromAnnual(double annual) {
        return 1.0 - Math.pow(1.0 - Math.min(0.99, annual), 1.0 / SimClock.MONTHS_PER_YEAR);
    }

    void deaths(long day, Camp camp) {
        Population population = camp.population();
        double capacity = camp.environment().shelterCapacity();
        double crowding = capacity <= 0 ? 0.0 : population.size() / capacity;
        double diseaseChance = DISEASE_CHANCE
                * (1.0 + 2.0 * Math.max(0.0, crowding - 0.8))
                * (1.0 - 0.7 * camp.environment().healerCoverage());
        boolean hungry = camp.foodSatisfaction() < 0.9;
        for (Human human : new ArrayList<>(population.humans())) {
            if (rng.nextDouble() < diseaseChance) {
                human.setHealth(human.health() - (0.15 + 0.20 * rng.nextDouble()));
            }
            int age = SimClock.ageYears(human.birthDay(), day);
            double natural = monthlyFromAnnual(annualMortality(age) * (1.0 + 2.5 * (1.0 - human.health())));
            double starvation = hungry && human.health() < STARVATION_HEALTH
                    ? 0.25 * (STARVATION_HEALTH - human.health()) / STARVATION_HEALTH
                    : 0.0;
            double roll = rng.nextDouble();
            if (roll < starvation) {
                die(camp, human, DeathCause.STARVATION);
            } else if (roll < starvation + (1.0 - starvation) * natural) {
                die(camp, human, DeathCause.NATURAL);
            }
        }
    }

    private static void die(Camp camp, Human human, DeathCause cause) {
        for (Human member : human.household().members()) {
            if (member != human) {
                member.markFamilyLoss();
            }
        }
        camp.population().remove(human);
        camp.ledger().recordDeath(cause);
    }

    /** Children left without an adult move in with the smallest household that has one. */
    static void adoptOrphans(long day, Population population) {
        for (Household household : new ArrayList<>(population.households())) {
            if (hasAdult(household, day)) {
                continue;
            }
            Household target = null;
            for (Household candidate : population.households()) {
                if (candidate != household
                        && hasAdult(candidate, day)
                        && (target == null || candidate.size() < target.size())) {
                    target = candidate;
                }
            }
            if (target != null) {
                for (Human child : new ArrayList<>(household.members())) {
                    population.moveTo(child, target);
                }
            }
        }
    }

    private static boolean hasAdult(Household household, long day) {
        for (Human member : household.members()) {
            if (LifeStage.isAdult(SimClock.ageYears(member.birthDay(), day))) {
                return true;
            }
        }
        return false;
    }

    void marriages(long day, Camp camp) {
        Population population = camp.population();
        List<Human> men = new ArrayList<>();
        List<Human> women = new ArrayList<>();
        for (Human human : population.humans()) {
            int age = SimClock.ageYears(human.birthDay(), day);
            if (human.spouse() != null || age < MARRIAGE_MIN_AGE) {
                continue;
            }
            if (human.sex() == Sex.MALE && age <= 60) {
                men.add(human);
            } else if (human.sex() == Sex.FEMALE && age <= 45) {
                women.add(human);
            }
        }
        for (Human man : men) {
            if (rng.nextDouble() >= MARRIAGE_CHANCE) {
                continue;
            }
            int manAge = SimClock.ageYears(man.birthDay(), day);
            List<Human> candidates = new ArrayList<>();
            for (Human woman : women) {
                int gap = Math.abs(manAge - SimClock.ageYears(woman.birthDay(), day));
                if (gap <= MARRIAGE_MAX_AGE_GAP && woman.household() != man.household()) {
                    candidates.add(woman);
                }
            }
            if (candidates.isEmpty()) {
                continue;
            }
            Human woman = candidates.get(rng.nextInt(candidates.size()));
            women.remove(woman);
            marry(population, man, woman);
            camp.ledger().recordMarriage();
        }
    }

    /** Births fall as food satisfaction drops from 0.9 to 0.5. */
    private static double satisfactionFactor(Camp camp) {
        return Math.max(0.0, Math.min(1.0, (camp.foodSatisfaction() - 0.5) / 0.4));
    }

    /** People hold off having children when the granary holds less than {@value #SAFE_GRANARY_DAYS} days of food. */
    private static double granaryFactor(long day, Camp camp) {
        double demand = 0;
        for (Human human : camp.population().humans()) {
            demand += LifeStage.foodNeed(SimClock.ageYears(human.birthDay(), day));
        }
        if (demand <= 0) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, camp.stockpile().foodValue() / demand / SAFE_GRANARY_DAYS));
    }

    private static void marry(Population population, Human man, Human woman) {
        man.marry(woman);
        if (man.household().size() >= HOUSEHOLD_JOIN_LIMIT) {
            Household home = population.newHousehold();
            population.moveTo(man, home);
            population.moveTo(woman, home);
        } else {
            population.moveTo(woman, man.household());
        }
    }

    void births(long day, Camp camp) {
        double foodFactor = Math.min(satisfactionFactor(camp), granaryFactor(day, camp));
        for (Human woman : new ArrayList<>(camp.population().humans())) {
            if (woman.sex() != Sex.FEMALE || woman.spouse() == null) {
                continue;
            }
            int age = SimClock.ageYears(woman.birthDay(), day);
            if (age < FERTILE_FROM || age > FERTILE_UNTIL) {
                continue;
            }
            double chance = BIRTH_CHANCE * foodFactor * (0.6 + 0.4 * woman.happiness()) * (age > 35 ? 0.5 : 1.0);
            if (rng.nextDouble() < chance) {
                Sex sex = rng.nextBoolean() ? Sex.FEMALE : Sex.MALE;
                camp.population().addHuman(sex, day, Traits.random(rng), woman.household());
                camp.ledger().recordBirth();
            }
        }
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.LifecycleSystemTest'`

Expected: `BUILD SUCCESSFUL`; 17 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the lifecycle system: death, orphans, marriage and births"
```

---

### Task 13: The simulation loop, invariants and scenarios

**Files:**
- Create: `core/src/main/java/worldsim/sim/Simulation.java`, `core/src/main/java/worldsim/sim/SimInvariants.java`
- Test: `core/src/test/java/worldsim/sim/TestWorlds.java`, `core/src/test/java/worldsim/sim/SimulationTest.java`, `core/src/test/java/worldsim/sim/SimInvariantsTest.java`

**Interfaces:**
- Consumes: every system (Tasks 9 to 12), `FoundingPopulation`, `Camp`, `World`, `WorldGenerator`, `RngStreams`, `ForageCapacity`.
- Produces:
  - `Simulation`: `static create(World)` (one camp per founding nation, each with 50 people, the starting cache, the founding environment and its province's wild food); `static of(World, List<Camp>)` (for scenarios); `step()`; `runDays(int)`; `runYears(int)`; `camps()`; `clock()`; `world()`; `fingerprint()` (64-bit digest of the whole state). Each step runs the systems that are due, in the order needs, foraging, happiness, lifecycle; at the year's last day it files each camp's yearly summary; then the clock advances. Constants `FOUNDING_POPULATION = 50`, `STARTING_FOOD_DAYS = 90`, `STARTING_LOGS = 100`, `STARTING_TOOLS = 20`.
  - `SimInvariants.check(Simulation)` returns the list of violations (empty means consistent): ids in order, household membership, empty households, stockpiles non-negative and finite, food satisfaction in range, spouse links mutual and in the same household, values in [0, 1], and population accounting (start + births − deaths = population).
  - Test helper `TestWorlds`: `small()` (60 × 40, 10 provinces, 2 nations) and `standard(long seed)` (the defaults).

- [ ] **Step 1: Write the failing tests**

**`core/src/test/java/worldsim/sim/TestWorlds.java`**

```java
package worldsim.sim;

import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

/** Worlds for simulation tests. */
final class TestWorlds {

    private TestWorlds() {}

    /** A small world; scenario tests put hand-made camps into it. */
    static World small() {
        return WorldGenerator.generate(new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0));
    }

    static World standard(long seed) {
        return WorldGenerator.generate(WorldGenConfig.defaults(seed));
    }
}
```

**`core/src/test/java/worldsim/sim/SimulationTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.economy.Good;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;

class SimulationTest {

    @Test
    void createsOneFiftyPersonCampForEveryFoundingNation() {
        World world = TestWorlds.standard(1);
        Simulation simulation = Simulation.create(world);
        List<Settlement> founders = world.settlements().stream()
                .filter(s -> s.kind() == SettlementKind.FOUNDING)
                .toList();

        assertThat(simulation.camps()).hasSize(8);
        for (int i = 0; i < founders.size(); i++) {
            Camp camp = simulation.camps().get(i);
            assertThat(camp.name()).isEqualTo(founders.get(i).name());
            assertThat(camp.provinceId()).isEqualTo(founders.get(i).provinceId());
            assertThat(camp.population().size()).isEqualTo(Simulation.FOUNDING_POPULATION);
            assertThat(camp.forage().total())
                    .isEqualTo(ForageCapacity.of(world.province(camp.provinceId()).stats()).total());
        }
    }

    @Test
    void everyCampStartsWithNinetyDaysOfFoodHundredLogsAndTwentyTools() {
        Simulation simulation = Simulation.create(TestWorlds.standard(1));
        for (Camp camp : simulation.camps()) {
            double demand = CampFixture.dailyDemand(camp.population(), 0);
            assertThat(camp.stockpile().foodValue()).isCloseTo(90 * demand, within(1e-6));
            assertThat(camp.stockpile().get(Good.LOGS)).isEqualTo(100);
            assertThat(camp.stockpile().get(Good.TOOLS)).isEqualTo(20);
        }
    }

    @Test
    void theSameWorldGivesTheSameHistory() {
        Simulation a = Simulation.create(TestWorlds.standard(4));
        Simulation b = Simulation.create(TestWorlds.standard(4));
        assertThat(a.fingerprint()).isEqualTo(b.fingerprint());
        a.runYears(3);
        b.runYears(3);
        assertThat(a.fingerprint()).isEqualTo(b.fingerprint());
    }

    @Test
    void differentWorldsAndDifferentDaysGiveDifferentFingerprints() {
        Simulation one = Simulation.create(TestWorlds.standard(4));
        Simulation other = Simulation.create(TestWorlds.standard(5));
        assertThat(one.fingerprint()).isNotEqualTo(other.fingerprint());
        long before = one.fingerprint();
        one.step();
        assertThat(one.fingerprint()).isNotEqualTo(before);
    }

    @Test
    void stepAdvancesTheClockOneDayAndEachYearFilesASummary() {
        Simulation simulation = Simulation.create(TestWorlds.standard(2));
        simulation.step();
        assertThat(simulation.clock().day()).isEqualTo(1);

        simulation.runDays(359);
        assertThat(simulation.clock().day()).isEqualTo(360);
        simulation.runYears(1);

        for (Camp camp : simulation.camps()) {
            List<YearSummary> history = camp.ledger().history();
            assertThat(history).hasSize(2);
            assertThat(history.get(0).year()).isEqualTo(1);
            assertThat(history.get(1).year()).isEqualTo(2);
            assertThat(history.get(1).population()).isEqualTo(camp.population().size());
            assertThat(history.get(1).households()).isEqualTo(camp.population().households().size());
        }
    }

    @Test
    void consistencyHoldsEveryMonthForTenYears() {
        Simulation simulation = Simulation.create(TestWorlds.standard(1));
        for (int month = 1; month <= 120; month++) {
            simulation.runDays(30);
            assertThat(SimInvariants.check(simulation)).as("month %d", month).isEmpty();
        }
    }

    @Test
    void aCampWithAbundantWildFoodGrowsAndStaysContent() {
        World world = TestWorlds.small();
        Camp camp = CampFixture.camp(8, new ForageCapacity(150, 50), 90);
        Simulation simulation = Simulation.of(world, List.of(camp));

        simulation.runYears(30);

        assertThat(camp.population().size()).isBetween(70, 130);
        YearSummary last = camp.ledger().history().get(29);
        assertThat(last.meanHappiness()).isGreaterThan(0.6);
        assertThat(last.averageFoodSatisfaction()).isGreaterThan(0.95);
        assertThat(SimInvariants.check(simulation)).isEmpty();
    }

    @Test
    void aCampWithNoFoodAtAllStarvesAndDiesOut() {
        World world = TestWorlds.small();
        Camp camp = CampFixture.camp(8, ForageCapacity.none(), 0);
        Simulation simulation = Simulation.of(world, List.of(camp));

        simulation.runYears(5);

        assertThat(camp.population().size()).isLessThanOrEqualTo(5);
        assertThat(camp.ledger().history().stream().mapToInt(YearSummary::starvationDeaths).sum()).isGreaterThan(30);
        assertThat(SimInvariants.check(simulation)).isEmpty();
    }

    @Test
    void everyFoundingCampOfTheDefaultWorldsSurvivesThirtyYears() {
        for (long seed = 1; seed <= 3; seed++) {
            Simulation simulation = Simulation.create(TestWorlds.standard(seed));
            simulation.runYears(30);
            assertThat(SimInvariants.check(simulation)).as("seed %d", seed).isEmpty();
            for (Camp camp : simulation.camps()) {
                assertThat(camp.population().size()).as("seed %d %s", seed, camp.name()).isBetween(10, 200);
                YearSummary last = camp.ledger().history().get(29);
                assertThat(last.meanHappiness()).as("seed %d %s", seed, camp.name()).isGreaterThan(0.55);
            }
        }
    }
}
```

**`core/src/test/java/worldsim/sim/SimInvariantsTest.java`**

```java
package worldsim.sim;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.economy.ForageCapacity;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Sex;

class SimInvariantsTest {

    private static Simulation simulationOf(Camp camp) {
        return Simulation.of(TestWorlds.small(), List.of(camp));
    }

    @Test
    void aFreshCampIsConsistent() {
        Camp camp = CampFixture.camp(1, new ForageCapacity(30, 10), 90);
        assertThat(SimInvariants.check(simulationOf(camp))).isEmpty();
    }

    @Test
    void detectsBirthsAndDeathsThatDoNotMatchThePopulation() {
        Camp camp = CampFixture.camp(1, new ForageCapacity(30, 10), 90);
        camp.ledger().recordBirth();
        assertThat(SimInvariants.check(simulationOf(camp)))
                .anyMatch(problem -> problem.contains("population accounting is off"));
    }

    @Test
    void detectsSpousesWhoLiveInDifferentHouseholds() {
        Camp camp = CampFixture.camp(1, new ForageCapacity(30, 10), 90);
        Household other = camp.population().newHousehold();
        Human wanderer = CampFixture.add(camp.population(), other, Sex.FEMALE, 30);
        Human husband = camp.population().humans().get(0);
        husband.marry(wanderer);
        camp.ledger().recordBirth();

        assertThat(SimInvariants.check(simulationOf(camp)))
                .anyMatch(problem -> problem.contains("different households"));
    }

    @Test
    void detectsOneSidedSpouseLinks() {
        Camp camp = CampFixture.camp(1, new ForageCapacity(30, 10), 90);
        Human a = camp.population().humans().get(0);
        Human b = camp.population().humans().get(1);
        Human c = camp.population().humans().get(2);
        a.marry(b);
        c.marry(a);

        assertThat(SimInvariants.check(simulationOf(camp))).anyMatch(problem -> problem.contains("not mutual"));
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.sim.*Test'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Simulation` and `SimInvariants`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/sim/Simulation.java`**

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

    /** Advances the world by one day. */
    public void step() {
        long day = clock.day();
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

**`core/src/main/java/worldsim/sim/SimInvariants.java`**

```java
package worldsim.sim;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import worldsim.economy.Good;
import worldsim.people.Household;
import worldsim.people.Human;
import worldsim.people.Need;

/**
 * Consistency checks that must hold at all times (spec 13). Returns a list of violations; an
 * empty list means the simulation is consistent.
 */
public final class SimInvariants {

    private SimInvariants() {}

    public static List<String> check(Simulation simulation) {
        List<String> problems = new ArrayList<>();
        for (Camp camp : simulation.camps()) {
            checkCamp(camp, problems);
        }
        return problems;
    }

    private static void checkCamp(Camp camp, List<String> problems) {
        String who = camp.name() + ": ";
        List<Human> humans = camp.population().humans();

        Set<Integer> ids = new HashSet<>();
        int previousId = -1;
        for (Human human : humans) {
            if (human.id() <= previousId) {
                problems.add(who + "humans are not in ascending id order at " + human.id());
            }
            previousId = human.id();
            ids.add(human.id());
            if (human.household() == null || !human.household().members().contains(human)) {
                problems.add(who + "human " + human.id() + " is not a member of its own household");
            }
            checkHuman(who, human, problems);
        }
        if (ids.size() != humans.size()) {
            problems.add(who + "duplicate human ids");
        }

        int members = 0;
        for (Household household : camp.population().households()) {
            members += household.size();
            if (household.size() == 0) {
                problems.add(who + "household " + household.id() + " is empty");
            }
            for (Human member : household.members()) {
                if (member.household() != household) {
                    problems.add(who + "human " + member.id() + " listed in household " + household.id()
                            + " but points elsewhere");
                }
            }
        }
        if (members != humans.size()) {
            problems.add(who + "households hold " + members + " people but the population is " + humans.size());
        }

        for (Good good : Good.values()) {
            double amount = camp.stockpile().get(good);
            if (!(amount >= 0.0) || Double.isInfinite(amount)) {
                problems.add(who + "stockpile of " + good + " is " + amount);
            }
        }
        if (!(camp.foodSatisfaction() >= 0.0 && camp.foodSatisfaction() <= 1.0)) {
            problems.add(who + "food satisfaction out of range: " + camp.foodSatisfaction());
        }

        long expected = camp.startingPopulation() + camp.ledger().totalBirths() - camp.ledger().totalDeaths();
        if (expected != humans.size()) {
            problems.add(who + "population accounting is off: start " + camp.startingPopulation() + " + births "
                    + camp.ledger().totalBirths() + " - deaths " + camp.ledger().totalDeaths() + " = " + expected
                    + " but there are " + humans.size());
        }
    }

    private static void checkHuman(String who, Human human, List<String> problems) {
        Human spouse = human.spouse();
        if (spouse != null) {
            if (spouse.spouse() != human) {
                problems.add(who + "spouse link of " + human.id() + " is not mutual");
            }
            if (spouse.household() != human.household()) {
                problems.add(who + "spouses " + human.id() + " and " + spouse.id() + " live in different households");
            }
        }
        double[] values = {human.health(), human.expectation(), human.happiness(), human.approval()};
        for (double value : values) {
            if (!(value >= 0.0 && value <= 1.0)) {
                problems.add(who + "human " + human.id() + " has a value outside [0, 1]: " + value);
            }
        }
        for (Need need : Need.values()) {
            double score = human.needs().get(need);
            if (!(score >= 0.0 && score <= 1.0)) {
                problems.add(who + "human " + human.id() + " need " + need + " is " + score);
            }
        }
    }
}
```

- [ ] **Step 4: Run the whole `core` suite to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test`

Expected: `BUILD SUCCESSFUL`; 9 + 4 tests `PASSED`, and every earlier test still passes.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the simulation loop and invariant checks"
```

---

### Task 14: Founders need wild food (changes M1)

**Files:**
- Modify (replace the M1 file): `core/src/main/java/worldsim/world/gen/StartPlacer.java`
- Test: `core/src/test/java/worldsim/world/gen/StartPlacerForageTest.java`

**Interfaces:**
- Consumes: `ForageCapacity.of(ProvinceStats)` (Task 6), `World`, `WorldGenerator` (M1).
- Produces: `StartPlacer` unchanged in signature. Package-private constants `STRONG_MIN_FORAGE = 45.0` and `BASIC_MIN_FORAGE = 30.0` (food per day). A basic start must also meet the basic farmland and timber minimums and the basic food minimum; a strong start must meet the strong minimums and the strong food minimum. The founder pool is now every province of the best tier, and spacing alone picks the founders. The M1 tests still pass.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/world/gen/StartPlacerForageTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import worldsim.economy.ForageCapacity;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;
import org.junit.jupiter.api.Test;

class StartPlacerForageTest {

    @Test
    void everyFoundingNationStartsWhereWildFoodCanFeedItsCamp() {
        int strong = 0;
        int founders = 0;
        for (long seed = 1; seed <= 5; seed++) {
            World world = WorldGenerator.generate(WorldGenConfig.defaults(seed));
            for (Settlement settlement : world.settlements()) {
                if (settlement.kind() != SettlementKind.FOUNDING) {
                    continue;
                }
                double forage = ForageCapacity.of(world.province(settlement.provinceId()).stats()).total();
                assertThat(forage).as("seed %d %s", seed, settlement.name()).isGreaterThanOrEqualTo(StartPlacer.BASIC_MIN_FORAGE);
                founders++;
                if (forage >= StartPlacer.STRONG_MIN_FORAGE) {
                    strong++;
                }
            }
        }
        assertThat(founders).isEqualTo(40);
        assertThat(strong).as("most founders have a strong, well-fed start").isGreaterThanOrEqualTo(36);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.StartPlacerForageTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `STRONG_MIN_FORAGE` and `BASIC_MIN_FORAGE`.

- [ ] **Step 3: Implement (replace the M1 file)**

**`core/src/main/java/worldsim/world/gen/StartPlacer.java`**

```java
package worldsim.world.gen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import worldsim.economy.ForageCapacity;
import worldsim.world.HexGrid;
import worldsim.world.Province;
import worldsim.world.ProvinceStats;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.Terrain;

/**
 * Chooses where founding nations and neutral villages start. Founders get fertile, resource-rich
 * provinces that are as far apart as possible; villages fill good provinces that remain.
 */
public final class StartPlacer {

    /** Wild food per day a province must offer so that a 50-person camp can live off it (about 42 are eaten daily). */
    static final double STRONG_MIN_FORAGE = 45.0;
    static final double BASIC_MIN_FORAGE = 30.0;
    /** A "strong" start has farmland, wood, stone and at least one ore tile (ore feeds the tool chain), and enough food. */
    static final int STRONG_MIN_FERTILE_TILES = 6;
    static final int STRONG_MIN_TIMBER_TILES = 3;
    static final int STRONG_MIN_STONE_TILES = 2;
    static final int STRONG_MIN_ORE_TILES = 1;
    /** A "basic" start has just enough farmland and wood to survive; used only when strong starts run out. */
    static final int BASIC_MIN_FERTILE_TILES = 5;
    static final int BASIC_MIN_TIMBER_TILES = 3;
    /** A village's home must be at least this many tiles from every founding nation's home. */
    static final int MIN_VILLAGE_DISTANCE_FROM_FOUNDER = 8;

    private StartPlacer() {}

    public static List<Settlement> place(
            WorldGenConfig config,
            HexGrid grid,
            Terrain[] terrain,
            ResourceDeposit[] deposits,
            List<Province> provinces) {
        int[] home = new int[provinces.size()];
        for (Province province : provinces) {
            home[province.id()] = homeTile(grid, terrain, deposits, province);
        }

        List<Integer> founderPool = founderPool(config, provinces, home);
        List<Integer> founders = farthestPoint(grid, home, founderPool, List.of(), config.foundingNations());

        List<Integer> villageCandidates = new ArrayList<>();
        for (Province province : bestFirst(provinces)) {
            int id = province.id();
            if (home[id] < 0 || founders.contains(id)) {
                continue;
            }
            boolean farEnough = true;
            for (int founder : founders) {
                if (grid.distance(home[id], home[founder]) < MIN_VILLAGE_DISTANCE_FROM_FOUNDER) {
                    farEnough = false;
                    break;
                }
            }
            if (farEnough) {
                villageCandidates.add(id);
            }
        }
        int villagePoolSize = Math.min(villageCandidates.size(), Math.max(config.villageCount(), (int) Math.ceil(villageCandidates.size() * 0.7)));
        List<Integer> villages =
                farthestPoint(grid, home, villageCandidates.subList(0, villagePoolSize), founders, config.villageCount());

        NameGenerator names = new NameGenerator(RngStreams.stream(config.seed(), "settlement-names"));
        List<Settlement> settlements = new ArrayList<>();
        for (int province : founders) {
            settlements.add(new Settlement(settlements.size(), names.next(), SettlementKind.FOUNDING, province, home[province]));
        }
        for (int province : villages) {
            settlements.add(new Settlement(settlements.size(), names.next(), SettlementKind.VILLAGE, province, home[province]));
        }
        return settlements;
    }

    /**
     * The best tier of provinces that has enough members for every founder: strong starts, else
     * basic starts, else any province with a home tile. Spacing, not score, picks among them. Both
     * named tiers require enough wild food to feed a founding camp.
     */
    private static List<Integer> founderPool(WorldGenConfig config, List<Province> provinces, int[] home) {
        List<Integer> strong = new ArrayList<>();
        List<Integer> basic = new ArrayList<>();
        List<Integer> any = new ArrayList<>();
        for (Province province : bestFirst(provinces)) {
            if (home[province.id()] < 0) {
                continue;
            }
            any.add(province.id());
            ProvinceStats stats = province.stats();
            double forage = ForageCapacity.of(stats).total();
            if (stats.tiles(ResourceType.FERTILE_SOIL) >= BASIC_MIN_FERTILE_TILES
                    && stats.tiles(ResourceType.TIMBER) >= BASIC_MIN_TIMBER_TILES
                    && forage >= BASIC_MIN_FORAGE) {
                basic.add(province.id());
                if (forage >= STRONG_MIN_FORAGE
                        && stats.tiles(ResourceType.FERTILE_SOIL) >= STRONG_MIN_FERTILE_TILES
                        && stats.tiles(ResourceType.STONE) >= STRONG_MIN_STONE_TILES
                        && stats.tiles(ResourceType.ORE) >= STRONG_MIN_ORE_TILES
                        && stats.tiles(ResourceType.TIMBER) >= STRONG_MIN_TIMBER_TILES) {
                    strong.add(province.id());
                }
            }
        }
        int needed = config.foundingNations();
        List<Integer> candidates = strong.size() >= needed ? strong : basic.size() >= needed ? basic : any;
        if (candidates.size() < needed) {
            throw new IllegalArgumentException("the world has room for only " + candidates.size()
                    + " founding nations but " + needed + " were requested");
        }
        return candidates;
    }

    /** Provinces sorted by start score, highest first (ties by id). */
    private static List<Province> bestFirst(List<Province> provinces) {
        List<Province> ranked = new ArrayList<>(provinces);
        ranked.sort(Comparator.comparingDouble((Province p) -> -startScore(p.stats())).thenComparingInt(Province::id));
        return ranked;
    }

    /** 0..1 rating of how good a province is to start in: farmland, wood, stone, ore, clay and fish. */
    static double startScore(ProvinceStats stats) {
        return 0.35 * Math.min(stats.tiles(ResourceType.FERTILE_SOIL), 20) / 20.0
                + 0.25 * Math.min(stats.tiles(ResourceType.TIMBER), 15) / 15.0
                + 0.15 * Math.min(stats.tiles(ResourceType.STONE), 10) / 10.0
                + 0.10 * Math.min(stats.tiles(ResourceType.ORE), 5) / 5.0
                + 0.05 * Math.min(stats.tiles(ResourceType.CLAY), 5) / 5.0
                + 0.10 * Math.min(stats.tiles(ResourceType.FISH), 5) / 5.0;
    }

    /**
     * Picks up to {@code count} provinces from {@code pool} (ordered best first). Each pick is the
     * one whose home is farthest from every home already placed; ties keep the better-ranked province.
     */
    private static List<Integer> farthestPoint(
            HexGrid grid, int[] home, List<Integer> pool, List<Integer> alreadyPlaced, int count) {
        List<Integer> placed = new ArrayList<>(alreadyPlaced);
        List<Integer> remaining = new ArrayList<>(pool);
        List<Integer> picked = new ArrayList<>();
        while (picked.size() < count && !remaining.isEmpty()) {
            int bestIndex = 0;
            int bestDistance = -1;
            for (int r = 0; r < remaining.size(); r++) {
                int distance = Integer.MAX_VALUE;
                for (int other : placed) {
                    distance = Math.min(distance, grid.distance(home[remaining.get(r)], home[other]));
                }
                if (distance > bestDistance) {
                    bestDistance = distance;
                    bestIndex = r;
                }
            }
            int chosen = remaining.remove(bestIndex);
            picked.add(chosen);
            placed.add(chosen);
        }
        return picked;
    }

    /** The farmland tile nearest the province centre, else any plains tile, else -1. */
    private static int homeTile(HexGrid grid, Terrain[] terrain, ResourceDeposit[] deposits, Province province) {
        int bestFarmland = -1;
        int bestPlains = -1;
        for (int tile : province.tiles()) {
            if (terrain[tile] != Terrain.PLAINS) {
                continue;
            }
            int distance = grid.distance(tile, province.centerTile());
            boolean farmland = deposits[tile] != null && deposits[tile].type() == ResourceType.FERTILE_SOIL;
            if (farmland && (bestFarmland < 0 || distance < grid.distance(bestFarmland, province.centerTile()))) {
                bestFarmland = tile;
            }
            if (bestPlains < 0 || distance < grid.distance(bestPlains, province.centerTile())) {
                bestPlains = tile;
            }
        }
        return bestFarmland >= 0 ? bestFarmland : bestPlains;
    }
}
```

- [ ] **Step 4: Run the whole `core` suite to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test`

Expected: `BUILD SUCCESSFUL`; 1 tests `PASSED` and all M1 `StartPlacerTest` tests still `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Founders must have enough wild food to feed their camp"
```

---

### Task 15: The population curve and the headless runner

**Files:**
- Create: `tools/src/main/java/worldsim/tools/PopulationCurve.java`, `tools/src/main/java/worldsim/tools/SimMain.java`
- Test: `tools/src/test/java/worldsim/tools/SimMainTest.java`
- Modify (replace): `tools/build.gradle`, `README.md`

**Interfaces:**
- Consumes: `Simulation`, `Camp`, `YearSummary`, `SimInvariants`, `WorldGenerator`, `WorldGenConfig` (Task 13 and M1).
- Produces:
  - `PopulationCurve.build(Simulation, int years)` returns the table: one row per year with total population, the min..max camp sizes, births, deaths, starvation deaths, happiness, misery share, approval and food satisfaction (population-weighted where it applies).
  - `SimMain.run(long seed, int years)` returns the full report (the curve, the final camps, and the invariant verdict); `main` parses `--seed` (default 1) and `--years` (default 60) and exits with 2 on bad input.
  - Gradle task `:tools:simrun` runs `SimMain` with the arguments given by `--args`.

- [ ] **Step 1: Write the failing test**

**`tools/src/test/java/worldsim/tools/SimMainTest.java`**

```java
package worldsim.tools;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SimMainTest {

    @Test
    void reportHasOneCurveRowPerYearAndAFinalCampSection() {
        String report = SimMain.run(3, 2);
        assertThat(report).contains("Population curve: 8 founding camps, 2 years");
        assertThat(report).contains("Final camps");
        long rows = report.lines().filter(line -> line.matches("^\\s*[12]\\s+\\d+\\s+.*")).count();
        assertThat(rows).isEqualTo(2);
    }

    @Test
    void reportEndsWithAnInvariantVerdict() {
        assertThat(SimMain.run(3, 1)).contains("Invariants: ok");
    }

    @Test
    void sameSeedAndYearsGiveTheSameReport() {
        assertThat(SimMain.run(5, 2)).isEqualTo(SimMain.run(5, 2));
    }

    @Test
    void theReportNamesEveryFoundingCamp() {
        String report = SimMain.run(7, 1);
        assertThat(report.lines().filter(l -> l.startsWith("  ")).count()).isGreaterThanOrEqualTo(8);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :tools:test --tests 'worldsim.tools.SimMainTest'`

Expected: FAIL at `:tools:compileTestJava` with `cannot find symbol` for `SimMain`.

- [ ] **Step 3: Implement**

**`tools/src/main/java/worldsim/tools/PopulationCurve.java`**

```java
package worldsim.tools;

import java.util.List;
import java.util.Locale;
import worldsim.sim.Camp;
import worldsim.sim.Simulation;
import worldsim.sim.YearSummary;

/** Turns a finished simulation into a year-by-year table across all founding camps. */
public final class PopulationCurve {

    private PopulationCurve() {}

    public static String build(Simulation simulation, int years) {
        List<Camp> camps = simulation.camps();
        StringBuilder out = new StringBuilder();
        out.append(String.format(Locale.ROOT, "Population curve: %d founding camps, %d years%n%n", camps.size(), years));
        out.append(String.format(Locale.ROOT, "%4s  %6s  %11s  %6s  %6s  %7s  %7s  %6s  %9s  %7s%n",
                "Year", "Pop", "Min..Max", "Births", "Deaths", "Starved", "Happy", "Misery", "Approval", "FoodSat"));
        for (int year = 0; year < years; year++) {
            int total = 0;
            int min = Integer.MAX_VALUE;
            int max = 0;
            int births = 0;
            int deaths = 0;
            int starved = 0;
            double happy = 0;
            double miserable = 0;
            double approval = 0;
            double food = 0;
            int counted = 0;
            for (Camp camp : camps) {
                if (camp.ledger().history().size() <= year) {
                    continue;
                }
                YearSummary s = camp.ledger().history().get(year);
                counted++;
                total += s.population();
                min = Math.min(min, s.population());
                max = Math.max(max, s.population());
                births += s.births();
                deaths += s.naturalDeaths() + s.starvationDeaths();
                starved += s.starvationDeaths();
                happy += s.meanHappiness() * s.population();
                miserable += s.miserableShare() * s.population();
                approval += s.meanApproval() * s.population();
                food += s.averageFoodSatisfaction();
            }
            if (counted == 0) {
                break;
            }
            double weight = Math.max(1, total);
            out.append(String.format(Locale.ROOT, "%4d  %6d  %11s  %6d  %6d  %7d  %7.2f  %6.2f  %9.2f  %7.2f%n",
                    year + 1, total, min + ".." + max, births, deaths, starved,
                    happy / weight, miserable / weight, approval / weight, food / counted));
        }
        return out.toString();
    }
}
```

**`tools/src/main/java/worldsim/tools/SimMain.java`**

```java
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
```

**`tools/build.gradle`**

```groovy
plugins {
    id 'application'
}

description = 'Headless runners: world generation reports and the founding-camp population curve.'

dependencies {
    implementation project(':core')
}

application {
    mainClass = 'worldsim.tools.WorldGenMain'
}

tasks.register('simrun', JavaExec) {
    group = 'application'
    description = 'Runs the founding camps for N years and prints the population curve.'
    classpath = sourceSets.main.runtimeClasspath
    mainClass = 'worldsim.tools.SimMain'
}
```

**`README.md`**

````markdown
# WorldSim

A single-player, real-time world simulator written in Java. You lead a small founding group on a
procedurally generated world: every human has needs, buildings need real resources, and unhappy
people can overthrow you. The full design is in
`docs/superpowers/specs/2026-12-30-worldsim-design.md`.

## Status

Milestone M2: humans, households, needs, happiness and lifecycle for the founding camps, with a
headless population runner. There is no game window yet.

## Build and test

Requires Java 21. The Gradle wrapper downloads Gradle itself.

```
./gradlew build
```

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
- `tools`: headless runners (`worldsim.tools.WorldGenMain` and `worldsim.tools.SimMain`).
````

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :tools:test`

Expected: `BUILD SUCCESSFUL`; 4 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add tools README.md
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add the population curve and the headless simrun task"
```

---

### Task 16: Final verification and calibration check

**Files:** none changed; this task only runs checks and records their output.

**Interfaces:**
- Consumes: everything above.
- Produces: a verified M2 build, a calibration record, and the M2 state on `main`.

- [ ] **Step 1: Full build**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim build`

Expected: `BUILD SUCCESSFUL`. Test counts: `core` 176 tests and `tools` 17 tests, none failing or skipped, no compiler warnings.

- [ ] **Step 2: Headless run, and determinism**

```bash
/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q --console=plain :tools:simrun --args="--seed 1 --years 60" > /tmp/worldsim-sim-a.txt
/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q --console=plain :tools:simrun --args="--seed 1 --years 60" > /tmp/worldsim-sim-b.txt
diff /tmp/worldsim-sim-a.txt /tmp/worldsim-sim-b.txt && echo IDENTICAL
rm /tmp/worldsim-sim-a.txt /tmp/worldsim-sim-b.txt
```

Expected: `IDENTICAL`. The report shows a 60-row curve, eight final camps and `Invariants: ok`. Read the curve and check: population stays in the hundreds, starvation is near zero after the first years, and the misery column is at or near 0.00 (see the known limit in the header).

- [ ] **Step 3: Calibration sweep over 30 seeds**

```bash
for s in $(seq 1 30); do /Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q --console=plain :tools:simrun --args="--seed $s --years 60"; done > /tmp/worldsim-sweep.txt
grep -c "Invariants: ok" /tmp/worldsim-sweep.txt
grep -c "pop    0 " /tmp/worldsim-sweep.txt
rm /tmp/worldsim-sweep.txt
```

Expected: the first count is 30 (every seed passes its invariants); the second count is 0 (no camp has died out at year 60). Record the counts in the report.

- [ ] **Step 4: Bad input**

```bash
/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q --console=plain :tools:simrun --args="--years 0"
```

Expected: `error: --years must be at least 1` and a failed task (exit code 2 from the program).

- [ ] **Step 5: Commit and state**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim status --short
git -C /Users/mullaguri.thanuj/projects/worldsim log --oneline -20
git -C /Users/mullaguri.thanuj/projects/worldsim branch -a
```

Expected: `status` is empty, the log shows one commit per task above the M1 history, and `branch -a` shows only `* main`. Do not push until the user approves the completed milestone. Report what was verified (with the output seen) separately from anything skipped or pending.

## Known limits recorded for later milestones

- The miserable share stays at zero in normal runs. Unrest (M7) needs that lower tail, so its tuning must be revisited there.
- Hand-gathering of logs and stone is not built; it belongs with M3, when those goods have a use.
- Logs and tools in the starting cache are unused until M3.
- Migration is not built; it needs more than one settlement with a chance to move between them (M5).
- The calibration covers the default world's 40 founders over 60 years only. Longer runs and other world sizes are not yet tested.
