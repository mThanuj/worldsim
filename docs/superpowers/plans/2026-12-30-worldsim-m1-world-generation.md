# WorldSim M1: Project Skeleton and World Generation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Create the Gradle project and generate a complete, deterministic, seeded world (continents, terrain, tile resources, provinces with adjacency, starting settlements), viewable through a headless runner that prints statistics and an ASCII map.

**Architecture:** A pure-Java `core` module holds the generation pipeline as small stage classes, each with one job and its own named RNG stream derived from the world seed: heightmap, climate, terrain, resources, provinces, start placement. `WorldGenerator` chains them into an immutable `World`. A `tools` module wraps the pipeline in a command-line runner. There is no libGDX in M1.

**Tech Stack:** Java 21, Gradle 8.9 (wrapper), JUnit 5.10.3, AssertJ 3.26.3. No runtime dependencies.

**Spec:** `/Users/mullaguri.thanuj/projects/worldsim/docs/superpowers/specs/2026-12-30-worldsim-design.md` (sections 3, 4 and 15 govern this plan).

## Global Constraints

- Java 21; Gradle via the wrapper; modules `core` and `tools` only (`game` and `desktop` arrive in M4); base package `worldsim`.
- Tests use JUnit 5 and AssertJ and target `core` (and the pure formatting code in `tools`).
- `core` is pure Java and must never depend on libGDX. In M1 it has no runtime dependencies at all (Jackson arrives with the data files in M3).
- Determinism (spec 3.4): all randomness comes from RNGs derived from the world seed, one stream per stage via `RngStreams`; no wall-clock time; no unordered-collection iteration that can change an outcome (use arrays, `List`, `TreeSet`, `EnumMap`). The same config must always give the same world.
- Default world (spec 4.1, 4.2): 200 x 120 hex tiles, landRatio 0.40, about 120 provinces, 8 founding nations, 30 neutral villages.
- Terrains: ocean, coast, plains, forest, hills, mountains, desert, tundra. Resources: timber, stone, clay, ore, fertile soil, fish (spec 4.2 step 3).
- Terminology: a ruled polity is a **Nation**; "faction" is not used in code.
- **Git rules for this repo:** work directly on the single `main` branch. Do not create other branches or worktrees (skip any skill step that would). The repo-local identity is already set to `mthanuj` / `mullagurithanuj0@gmail.com` with signing off; never use the global identity and never include any work setting, name or tool in code, docs or commits. No AI attribution anywhere (no co-author trailers, no "generated with" lines). Commit locally after each task once its verification output has been seen. There is no remote yet, so there is nothing to push; ask before creating a GitHub repo.
- Every command handed to the user uses absolute paths.
- Out of scope for M1 (do not build): humans, needs, economy, buildings, UI, save/load. Starting caches and populations in spec 4.2 step 6 belong to M2/M3.

## How M1 interprets the spec

These are deliberate choices; each is also reflected in the spec edit committed alongside this plan.

1. **No rivers or lakes yet.** `COAST` is low land touching the ocean (it holds fish). Clay sits on plains within 3 tiles of the ocean instead of on riverbanks.
2. **Province size.** At 120 provinces on about 9,600 land tiles a province averages about 80 tiles, not the spec's earlier "100 to 300" (which cannot be met with 120 provinces).
3. **Continents** come from 3 seeded dome-shaped continent centres (count scales with map size) roughened by noise, plus edge falloff. Hills and mountains come from a separate relief noise, so ranges are not confined to continent cores.
4. **Sea links** join provinces whose coasts are at most 8 tiles apart and that are not land neighbours.
5. **Founding nations** are chosen from the best tier of provinces that has enough members (strong: farmland, wood, stone and ore; basic: farmland and wood; else any with a plains tile), then spread out by farthest-point sampling. Villages fill remaining provinces at least 8 tiles from every founder.
6. At most one settlement per province; its home tile is a farmland plains tile near the province centre.

## File Structure

All paths are relative to `/Users/mullaguri.thanuj/projects/worldsim`.

| File | Responsibility |
|---|---|
| `settings.gradle`, `build.gradle`, `core/build.gradle`, `tools/build.gradle`, `.gitignore` | Gradle multi-project build, shared test setup |
| `core/.../world/HexCoord.java`, `HexGrid.java` | Hex coordinates, distances, neighbour tables, flat tile indices |
| `core/.../world/Terrain.java`, `ResourceType.java`, `ResourceDeposit.java`, `Tile.java` | Basic world vocabulary |
| `core/.../world/ProvinceStats.java`, `Province.java`, `SettlementKind.java`, `Settlement.java`, `World.java` | Province and settlement model, the immutable `World` and its fingerprint |
| `core/.../world/gen/WorldGenConfig.java`, `RngStreams.java`, `ValueNoise.java` | Config, seeded RNG streams, smooth noise |
| `core/.../world/gen/Heightmap.java`, `HeightmapGenerator.java` | Elevation, relief, sea level |
| `core/.../world/gen/Climate.java`, `ClimateGenerator.java`, `TerrainClassifier.java` | Temperature, moisture, terrain |
| `core/.../world/gen/ResourcePlacer.java` | Tile resource deposits |
| `core/.../world/gen/NameGenerator.java` | Place names |
| `core/.../world/gen/ProvinceLayout.java`, `ProvinceGenerator.java` | Provinces, adjacency, sea links |
| `core/.../world/gen/StartPlacer.java` | Founding nation and village placement |
| `core/.../world/gen/WorldGenerator.java` | Chains the stages into a `World` |
| `tools/.../AsciiMapRenderer.java`, `WorldReport.java` | ASCII maps and the statistics report |
| `tools/.../CliOptions.java`, `WorldGenMain.java` | Command-line parsing and the runner |

(`...` stands for `src/main/java/worldsim` or `src/test/java/worldsim`.)

---

### Task 1: Gradle skeleton and hex grid

**Files:**
- Create: `settings.gradle`, `build.gradle`, `core/build.gradle`, `tools/build.gradle`, `.gitignore`
- Generated by the Gradle wrapper task: `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`
- Create: `core/src/main/java/worldsim/world/HexCoord.java`, `core/src/main/java/worldsim/world/HexGrid.java`
- Test: `core/src/test/java/worldsim/world/HexCoordTest.java`, `core/src/test/java/worldsim/world/HexGridTest.java`

**Interfaces:**
- Consumes: nothing.
- Produces:
  - `record HexCoord(int col, int row)` with `List<HexCoord> neighbors()` (six, fixed order, may be out of bounds) and `int distanceTo(HexCoord)`.
  - `HexGrid(int width, int height)` with `width()`, `height()`, `size()`, `boolean inBounds(int col, int row)`, `int index(int col, int row)`, `int index(HexCoord)`, `HexCoord coord(int index)`, `int col(int index)`, `int row(int index)`, `int[] neighbors(int index)` (in-bounds, shared array, do not modify), `int distance(int a, int b)`, `double centerX(int index)`, `double centerY(int index)`.

- [ ] **Step 1: Create the build files**

**`settings.gradle`**

```groovy
rootProject.name = 'worldsim'

// game (libGDX screens) and desktop (launcher) modules are added in milestone M4.
include 'core', 'tools'
```

**`build.gradle`**

```groovy
subprojects {
    apply plugin: 'java'

    repositories {
        mavenCentral()
    }

    dependencies {
        testImplementation platform('org.junit:junit-bom:5.10.3')
        testImplementation 'org.junit.jupiter:junit-jupiter'
        testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
        testImplementation 'org.assertj:assertj-core:3.26.3'
    }

    tasks.withType(JavaCompile).configureEach {
        options.release = 21
        options.encoding = 'UTF-8'
        options.compilerArgs << '-Xlint:all'
    }

    tasks.withType(Test).configureEach {
        useJUnitPlatform()
        testLogging {
            events 'passed', 'skipped', 'failed'
            exceptionFormat = 'full'
        }
    }
}
```

**`core/build.gradle`**

```groovy
description = 'Pure-Java simulation core. Must never depend on libGDX.'
```

**`tools/build.gradle`**

```groovy
plugins {
    id 'application'
}

description = 'Headless runner: generates worlds and prints reports and ASCII maps.'

dependencies {
    implementation project(':core')
}

application {
    mainClass = 'worldsim.tools.WorldGenMain'
}
```

**`.gitignore`**

```text
# Gradle and build output
.gradle/
build/
out/

# IDE and editor files
.idea/
*.iml
.classpath
.project
.settings/
.vscode/
bin/

# OS files
.DS_Store
```

- [ ] **Step 2 (manual, by you): allow the Gradle download hosts**

Gradle itself is downloaded from `services.gradle.org`, and this machine's network allowlist currently answers 403 for it (and for its redirect target). In the sandbox dashboard (the localhost URL printed in the startup banner) open the **Domains** tab and add `services.gradle.org` and `downloads.gradle.org`. Each entry also allows every subdomain of that host, for all later sessions. Maven Central is already allowed.

Ask: "Done / Not done" before continuing. If a later download still returns 403, the error names one more host to add.

- [ ] **Step 3: Download and verify Gradle 8.9, then generate the wrapper**

Run each command and check its output before the next:

```bash
mkdir -p /tmp/gradle-bootstrap
curl -fsSL -o /tmp/gradle-bootstrap/gradle-8.9-bin.zip https://services.gradle.org/distributions/gradle-8.9-bin.zip
curl -fsSL -o /tmp/gradle-bootstrap/gradle-8.9-bin.zip.sha256 https://services.gradle.org/distributions/gradle-8.9-bin.zip.sha256
echo "$(cat /tmp/gradle-bootstrap/gradle-8.9-bin.zip.sha256)  /tmp/gradle-bootstrap/gradle-8.9-bin.zip" | shasum -a 256 -c -
```

Expected: `/tmp/gradle-bootstrap/gradle-8.9-bin.zip: OK`

```bash
unzip -q /tmp/gradle-bootstrap/gradle-8.9-bin.zip -d /tmp/gradle-bootstrap
/tmp/gradle-bootstrap/gradle-8.9/bin/gradle -p /Users/mullaguri.thanuj/projects/worldsim wrapper --gradle-version 8.9 --distribution-type bin --gradle-distribution-sha256-sum "$(cat /tmp/gradle-bootstrap/gradle-8.9-bin.zip.sha256)"
```

Expected: `BUILD SUCCESSFUL`, and `/Users/mullaguri.thanuj/projects/worldsim/gradlew`, `/Users/mullaguri.thanuj/projects/worldsim/gradlew.bat` and `/Users/mullaguri.thanuj/projects/worldsim/gradle/wrapper/gradle-wrapper.jar` now exist. (Gradle writes to `~/.gradle`; if the sandbox blocks that, retry with the sandbox disabled, and if it is still blocked hand the command to the user and wait for its output.)

- [ ] **Step 4: Verify the empty build works through the wrapper**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim build`

Expected: `BUILD SUCCESSFUL` (compile tasks report `NO-SOURCE`). This first run downloads Gradle 8.9 into `~/.gradle`. Then clean up: `rm -rf /tmp/gradle-bootstrap`.

- [ ] **Step 5: Write the failing tests**

**`core/src/test/java/worldsim/world/HexCoordTest.java`**

```java
package worldsim.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class HexCoordTest {

    @Test
    void distanceToSelfIsZero() {
        assertThat(new HexCoord(5, 7).distanceTo(new HexCoord(5, 7))).isZero();
    }

    @Test
    void knownDistances() {
        HexCoord origin = new HexCoord(0, 0);
        assertThat(origin.distanceTo(new HexCoord(3, 0))).isEqualTo(3);
        assertThat(origin.distanceTo(new HexCoord(0, 2))).isEqualTo(2);
        assertThat(origin.distanceTo(new HexCoord(1, 1))).isEqualTo(2);
        assertThat(new HexCoord(2, 3).distanceTo(new HexCoord(6, 3))).isEqualTo(4);
    }

    @Test
    void sixDistinctNeighboursEachOneStepAwayOnEvenAndOddRows() {
        for (HexCoord start : List.of(new HexCoord(4, 4), new HexCoord(4, 5))) {
            List<HexCoord> neighbors = start.neighbors();
            assertThat(neighbors).hasSize(6).doesNotHaveDuplicates();
            for (HexCoord neighbor : neighbors) {
                assertThat(start.distanceTo(neighbor)).isEqualTo(1);
            }
        }
    }

    @Test
    void neighbourRelationAndDistanceAreSymmetric() {
        for (int col = 0; col < 6; col++) {
            for (int row = 0; row < 6; row++) {
                HexCoord a = new HexCoord(col, row);
                for (HexCoord b : a.neighbors()) {
                    assertThat(b.neighbors()).contains(a);
                    assertThat(b.distanceTo(a)).isEqualTo(a.distanceTo(b));
                }
            }
        }
    }
}
```

**`core/src/test/java/worldsim/world/HexGridTest.java`**

```java
package worldsim.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class HexGridTest {

    private final HexGrid grid = new HexGrid(7, 5);

    @Test
    void sizeAndIndexRoundTrip() {
        assertThat(grid.size()).isEqualTo(35);
        for (int i = 0; i < grid.size(); i++) {
            assertThat(grid.index(grid.coord(i))).isEqualTo(i);
            assertThat(grid.index(grid.col(i), grid.row(i))).isEqualTo(i);
        }
    }

    @Test
    void neighbourCountsDependOnPosition() {
        assertThat(grid.neighbors(grid.index(0, 0))).hasSize(2); // corner on an even row
        assertThat(grid.neighbors(grid.index(0, 1))).hasSize(5); // left edge on an odd row
        assertThat(grid.neighbors(grid.index(3, 2))).hasSize(6); // interior
    }

    @Test
    void neighboursAreInBoundsSymmetricAndOneStepAway() {
        for (int i = 0; i < grid.size(); i++) {
            for (int n : grid.neighbors(i)) {
                assertThat(n).isBetween(0, grid.size() - 1);
                assertThat(grid.distance(i, n)).isEqualTo(1);
                assertThat(grid.neighbors(n)).contains(i);
            }
        }
    }

    @Test
    void outOfBoundsAccessIsRejected() {
        assertThat(grid.inBounds(6, 4)).isTrue();
        assertThat(grid.inBounds(7, 0)).isFalse();
        assertThatThrownBy(() -> grid.index(-1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HexGrid(0, 3)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void oddRowsAreShiftedHalfATileRight() {
        assertThat(grid.centerX(grid.index(2, 0))).isEqualTo(2.0);
        assertThat(grid.centerX(grid.index(2, 1))).isEqualTo(2.5);
        assertThat(grid.centerY(grid.index(0, 2))).isEqualTo(2 * Math.sqrt(3.0) / 2.0);
    }
}
```

- [ ] **Step 6: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test`

Expected: FAIL at `:core:compileTestJava` with `error: cannot find symbol` for `HexCoord` and `HexGrid`.

- [ ] **Step 7: Implement `HexCoord` and `HexGrid`**

**`core/src/main/java/worldsim/world/HexCoord.java`**

```java
package worldsim.world;

import java.util.List;

/**
 * A position on a pointy-top hex grid in "odd-r" offset coordinates: odd rows are shifted half a
 * hex to the right. A pure value type; it knows nothing about the bounds of any grid.
 */
public record HexCoord(int col, int row) {

    // Neighbour offsets as {dCol, dRow} in the fixed order E, NE, NW, W, SW, SE.
    private static final int[][] EVEN_ROW = {{1, 0}, {0, -1}, {-1, -1}, {-1, 0}, {-1, 1}, {0, 1}};
    private static final int[][] ODD_ROW = {{1, 0}, {1, -1}, {0, -1}, {-1, 0}, {0, 1}, {1, 1}};

    /** The six adjacent positions in a fixed order. They may lie outside any particular grid. */
    public List<HexCoord> neighbors() {
        int[][] offsets = (row & 1) == 0 ? EVEN_ROW : ODD_ROW;
        HexCoord[] result = new HexCoord[6];
        for (int i = 0; i < 6; i++) {
            result[i] = new HexCoord(col + offsets[i][0], row + offsets[i][1]);
        }
        return List.of(result);
    }

    /** Number of steps between two hexes: 0 for the same hex, 1 for neighbours. */
    public int distanceTo(HexCoord other) {
        int ax = cubeX();
        int az = row;
        int ay = -ax - az;
        int bx = other.cubeX();
        int bz = other.row;
        int by = -bx - bz;
        return (Math.abs(ax - bx) + Math.abs(ay - by) + Math.abs(az - bz)) / 2;
    }

    private int cubeX() {
        return col - (row - (row & 1)) / 2;
    }
}
```

**`core/src/main/java/worldsim/world/HexGrid.java`**

```java
package worldsim.world;

import java.util.Arrays;

/**
 * A rectangular hex grid of {@code width x height} tiles. Tiles are addressed by a flat index
 * ({@code row * width + col}); neighbour lists are precomputed once.
 */
public final class HexGrid {

    private static final double ROW_SPACING = Math.sqrt(3.0) / 2.0;

    private final int width;
    private final int height;
    private final int[][] neighbors;

    public HexGrid(int width, int height) {
        if (width < 1 || height < 1) {
            throw new IllegalArgumentException("grid must be at least 1x1, was " + width + "x" + height);
        }
        this.width = width;
        this.height = height;
        this.neighbors = new int[width * height][];
        for (int i = 0; i < neighbors.length; i++) {
            int[] found = new int[6];
            int count = 0;
            for (HexCoord around : coord(i).neighbors()) {
                if (inBounds(around.col(), around.row())) {
                    found[count++] = index(around.col(), around.row());
                }
            }
            neighbors[i] = Arrays.copyOf(found, count);
        }
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int size() {
        return width * height;
    }

    public boolean inBounds(int col, int row) {
        return col >= 0 && col < width && row >= 0 && row < height;
    }

    public int index(int col, int row) {
        if (!inBounds(col, row)) {
            throw new IllegalArgumentException("(" + col + "," + row + ") is outside " + width + "x" + height);
        }
        return row * width + col;
    }

    public int index(HexCoord coord) {
        return index(coord.col(), coord.row());
    }

    public HexCoord coord(int index) {
        return new HexCoord(col(index), row(index));
    }

    public int col(int index) {
        return index % width;
    }

    public int row(int index) {
        return index / width;
    }

    /** In-bounds neighbour indices in a fixed order. The array is shared: do not modify it. */
    public int[] neighbors(int index) {
        return neighbors[index];
    }

    public int distance(int a, int b) {
        return coord(a).distanceTo(coord(b));
    }

    /** Planar x of the tile centre (odd rows shifted half a tile), for sampling smooth noise. */
    public double centerX(int index) {
        return col(index) + 0.5 * (row(index) & 1);
    }

    /** Planar y of the tile centre, with rows spaced so that all hex centres are equidistant. */
    public double centerY(int index) {
        return row(index) * ROW_SPACING;
    }
}
```

- [ ] **Step 8: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test`

Expected: `BUILD SUCCESSFUL`; `HexCoordTest` (4 tests) and `HexGridTest` (5 tests) all `PASSED`, no compiler warnings.

- [ ] **Step 9: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add .gitignore settings.gradle build.gradle core tools gradlew gradlew.bat gradle
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add Gradle skeleton and hex grid"
git -C /Users/mullaguri.thanuj/projects/worldsim log -1 --format='%an <%ae> signed=%G?'
```

Expected last line: `mthanuj <mullagurithanuj0@gmail.com> signed=N`. Stop and report if it shows any other identity.

---

### Task 2: World configuration and RNG streams

**Files:**
- Create: `core/src/main/java/worldsim/world/gen/WorldGenConfig.java`, `core/src/main/java/worldsim/world/gen/RngStreams.java`
- Test: `core/src/test/java/worldsim/world/gen/WorldGenConfigTest.java`, `core/src/test/java/worldsim/world/gen/RngStreamsTest.java`

**Interfaces:**
- Consumes: nothing.
- Produces:
  - `record WorldGenConfig(long seed, int width, int height, double landRatio, int provinceCount, int foundingNations, int villageCount)`; the constructor validates and throws `IllegalArgumentException` whose message contains `20x20`, `landRatio`, `foundingNations`, `provinceCount` or `villageCount`; `static WorldGenConfig defaults(long seed)` (200 x 120, 0.40, 120, 8, 30).
  - `RngStreams.stream(long worldSeed, String name)` returns a `java.util.SplittableRandom`; `RngStreams.mix(long)` returns a mixed `long` (SplitMix64).

- [ ] **Step 1: Write the failing tests**

**`core/src/test/java/worldsim/world/gen/WorldGenConfigTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class WorldGenConfigTest {

    @Test
    void defaultsMatchTheDesignSpec() {
        WorldGenConfig config = WorldGenConfig.defaults(42);
        assertThat(config.seed()).isEqualTo(42);
        assertThat(config.width()).isEqualTo(200);
        assertThat(config.height()).isEqualTo(120);
        assertThat(config.landRatio()).isEqualTo(0.40);
        assertThat(config.provinceCount()).isEqualTo(120);
        assertThat(config.foundingNations()).isEqualTo(8);
        assertThat(config.villageCount()).isEqualTo(30);
    }

    @Test
    void rejectsInvalidValues() {
        assertThatThrownBy(() -> new WorldGenConfig(1, 10, 100, 0.4, 20, 2, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("20x20");
        assertThatThrownBy(() -> new WorldGenConfig(1, 100, 100, 0.95, 20, 2, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("landRatio");
        assertThatThrownBy(() -> new WorldGenConfig(1, 100, 100, 0.4, 20, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("foundingNations");
        assertThatThrownBy(() -> new WorldGenConfig(1, 100, 100, 0.4, 3, 5, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("provinceCount");
        assertThatThrownBy(() -> new WorldGenConfig(1, 100, 100, 0.4, 20, 2, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("villageCount");
    }
}
```

**`core/src/test/java/worldsim/world/gen/RngStreamsTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class RngStreamsTest {

    private static long[] draw(SplittableRandom random) {
        return new long[] {random.nextLong(), random.nextLong(), random.nextLong()};
    }

    @Test
    void sameSeedAndNameGiveTheSameSequence() {
        assertThat(draw(RngStreams.stream(42, "terrain"))).containsExactly(draw(RngStreams.stream(42, "terrain")));
    }

    @Test
    void differentNamesGiveDifferentSequences() {
        assertThat(draw(RngStreams.stream(42, "terrain"))).isNotEqualTo(draw(RngStreams.stream(42, "resources")));
    }

    @Test
    void differentSeedsGiveDifferentSequences() {
        assertThat(draw(RngStreams.stream(1, "terrain"))).isNotEqualTo(draw(RngStreams.stream(2, "terrain")));
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.*'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `WorldGenConfig` and `RngStreams`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/world/gen/WorldGenConfig.java`**

```java
package worldsim.world.gen;

/**
 * Everything that determines a generated world. The same config always yields the same world.
 *
 * @param seed             master seed; every generation stage derives its own RNG stream from it
 * @param width            map width in tiles
 * @param height           map height in tiles
 * @param landRatio        target share of tiles that are land (before tiny islands are removed)
 * @param provinceCount    target number of provinces (extra ones are added for unreachable islands)
 * @param foundingNations  number of founding nations (the player plus the AI rivals)
 * @param villageCount     number of neutral villages (fewer are placed if there is no room)
 */
public record WorldGenConfig(
        long seed,
        int width,
        int height,
        double landRatio,
        int provinceCount,
        int foundingNations,
        int villageCount) {

    public WorldGenConfig {
        if (width < 20 || height < 20) {
            throw new IllegalArgumentException("map must be at least 20x20, was " + width + "x" + height);
        }
        if (landRatio < 0.15 || landRatio > 0.80) {
            throw new IllegalArgumentException("landRatio must be within [0.15, 0.80], was " + landRatio);
        }
        if (foundingNations < 1) {
            throw new IllegalArgumentException("foundingNations must be at least 1, was " + foundingNations);
        }
        if (provinceCount < foundingNations) {
            throw new IllegalArgumentException(
                    "provinceCount (" + provinceCount + ") must be at least foundingNations (" + foundingNations + ")");
        }
        if (villageCount < 0) {
            throw new IllegalArgumentException("villageCount must not be negative, was " + villageCount);
        }
    }

    /** The default game world: 200x120 tiles, 40% land, about 120 provinces, 8 nations, 30 villages. */
    public static WorldGenConfig defaults(long seed) {
        return new WorldGenConfig(seed, 200, 120, 0.40, 120, 8, 30);
    }
}
```

**`core/src/main/java/worldsim/world/gen/RngStreams.java`**

```java
package worldsim.world.gen;

import java.util.SplittableRandom;

/**
 * Derives independent, reproducible random streams from the world seed. Each generation stage asks
 * for its own named stream, so adding randomness to one stage never shifts another stage's results.
 */
public final class RngStreams {

    private RngStreams() {}

    public static SplittableRandom stream(long worldSeed, String name) {
        long state = mix(worldSeed);
        for (int i = 0; i < name.length(); i++) {
            state = mix(state ^ name.charAt(i));
        }
        return new SplittableRandom(state);
    }

    /** SplitMix64 finalizer: a fast, well-distributed 64-bit mixing function. */
    public static long mix(long z) {
        z += 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.*'`

Expected: `BUILD SUCCESSFUL`; `WorldGenConfigTest` (2 tests) and `RngStreamsTest` (3 tests) `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add world generation config and seeded RNG streams"
```

---

### Task 3: Value noise

**Files:**
- Create: `core/src/main/java/worldsim/world/gen/ValueNoise.java`
- Test: `core/src/test/java/worldsim/world/gen/ValueNoiseTest.java`

**Interfaces:**
- Consumes: `RngStreams.mix(long)` from Task 2.
- Produces: `ValueNoise(long seed)` with `double sample(double x, double y)` and `double fractal(double x, double y, int octaves, double persistence)`; both return values in [0, 1].

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/world/gen/ValueNoiseTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ValueNoiseTest {

    @Test
    void samplesStayWithinZeroAndOne() {
        ValueNoise noise = new ValueNoise(7);
        for (int i = 0; i < 2000; i++) {
            double x = i * 0.137 - 50;
            double y = i * 0.291 - 80;
            assertThat(noise.sample(x, y)).isBetween(0.0, 1.0);
            assertThat(noise.fractal(x, y, 5, 0.5)).isBetween(0.0, 1.0);
        }
    }

    @Test
    void sameSeedGivesSameValuesAndDifferentSeedDiffers() {
        assertThat(new ValueNoise(7).sample(3.3, 4.4)).isEqualTo(new ValueNoise(7).sample(3.3, 4.4));
        assertThat(new ValueNoise(7).sample(3.3, 4.4)).isNotEqualTo(new ValueNoise(8).sample(3.3, 4.4));
    }

    @Test
    void noiseIsSmooth() {
        ValueNoise noise = new ValueNoise(11);
        for (int i = 0; i < 500; i++) {
            double x = i * 0.31;
            double y = i * 0.17;
            assertThat(Math.abs(noise.sample(x + 0.001, y) - noise.sample(x, y))).isLessThan(0.01);
            assertThat(Math.abs(noise.sample(x, y + 0.001) - noise.sample(x, y))).isLessThan(0.01);
        }
    }

    @Test
    void valuesActuallyVary() {
        ValueNoise noise = new ValueNoise(3);
        double min = 1;
        double max = 0;
        for (int i = 0; i < 1000; i++) {
            double v = noise.fractal(i * 0.5, i * 0.25, 4, 0.5);
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        assertThat(max - min).isGreaterThan(0.2);
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.ValueNoiseTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `ValueNoise`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/world/gen/ValueNoise.java`**

```java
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
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.ValueNoiseTest'`

Expected: `BUILD SUCCESSFUL`; 4 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add seeded value noise"
```

---

### Task 4: Heightmap with continents

**Files:**
- Create: `core/src/main/java/worldsim/world/gen/Heightmap.java`, `core/src/main/java/worldsim/world/gen/HeightmapGenerator.java`
- Test: `core/src/test/java/worldsim/world/gen/HeightmapGeneratorTest.java`

**Interfaces:**
- Consumes: `WorldGenConfig`, `RngStreams.stream`, `ValueNoise` (Tasks 2 and 3); `HexGrid.size/col/row/width/height/centerX/centerY` (Task 1).
- Produces:
  - `record Heightmap(float[] elevation, float[] relief, float seaLevel)` with `boolean isLand(int index)` (true when `elevation[index] > seaLevel`).
  - `HeightmapGenerator.generate(WorldGenConfig, HexGrid)` returns a `Heightmap` whose land share equals `landRatio` (within 0.01) and whose map border is ocean; package-private `static int continentCount(WorldGenConfig)` (2 to 6; 3 for the default map).

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/world/gen/HeightmapGeneratorTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import worldsim.world.HexGrid;

class HeightmapGeneratorTest {

    private static Heightmap generate(WorldGenConfig config) {
        return HeightmapGenerator.generate(config, new HexGrid(config.width(), config.height()));
    }

    @Test
    void landShareMatchesTheConfiguredRatio() {
        WorldGenConfig config = new WorldGenConfig(5, 100, 60, 0.40, 30, 4, 5);
        Heightmap heightmap = generate(config);
        int land = 0;
        for (int i = 0; i < heightmap.elevation().length; i++) {
            if (heightmap.isLand(i)) {
                land++;
            }
        }
        assertThat(land / (double) heightmap.elevation().length).isCloseTo(0.40, within(0.01));
    }

    @Test
    void theMapBorderIsAlwaysOcean() {
        for (long seed = 1; seed <= 5; seed++) {
            WorldGenConfig config = new WorldGenConfig(seed, 80, 50, 0.40, 30, 4, 5);
            HexGrid grid = new HexGrid(config.width(), config.height());
            Heightmap heightmap = HeightmapGenerator.generate(config, grid);
            for (int i = 0; i < grid.size(); i++) {
                boolean border = grid.col(i) == 0
                        || grid.row(i) == 0
                        || grid.col(i) == grid.width() - 1
                        || grid.row(i) == grid.height() - 1;
                if (border) {
                    assertThat(heightmap.isLand(i)).as("seed %d tile %d", seed, i).isFalse();
                }
            }
        }
    }

    @Test
    void continentCountGrowsWithMapSizeWithinLimits() {
        assertThat(HeightmapGenerator.continentCount(new WorldGenConfig(1, 20, 20, 0.4, 5, 2, 0))).isEqualTo(2);
        assertThat(HeightmapGenerator.continentCount(WorldGenConfig.defaults(1))).isEqualTo(3);
        assertThat(HeightmapGenerator.continentCount(new WorldGenConfig(1, 600, 400, 0.4, 100, 8, 0))).isEqualTo(6);
    }

    @Test
    void sameSeedGivesSameHeightsAndDifferentSeedDiffers() {
        WorldGenConfig a = new WorldGenConfig(5, 60, 40, 0.40, 20, 2, 3);
        WorldGenConfig b = new WorldGenConfig(6, 60, 40, 0.40, 20, 2, 3);
        assertThat(generate(a).elevation()).isEqualTo(generate(a).elevation());
        assertThat(generate(a).elevation()).isNotEqualTo(generate(b).elevation());
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.HeightmapGeneratorTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Heightmap` and `HeightmapGenerator`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/world/gen/Heightmap.java`**

```java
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
```

**`core/src/main/java/worldsim/world/gen/HeightmapGenerator.java`**

```java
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
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.HeightmapGeneratorTest'`

Expected: `BUILD SUCCESSFUL`; 4 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add heightmap generation with seeded continents"
```

---

### Task 5: Climate and terrain

**Files:**
- Create: `core/src/main/java/worldsim/world/Terrain.java`, `core/src/main/java/worldsim/world/gen/Climate.java`, `core/src/main/java/worldsim/world/gen/ClimateGenerator.java`, `core/src/main/java/worldsim/world/gen/TerrainClassifier.java`
- Test: `core/src/test/java/worldsim/world/TerrainTest.java`, `core/src/test/java/worldsim/world/gen/GenFixture.java` (test helper, used by later tasks too), `core/src/test/java/worldsim/world/gen/ClimateGeneratorTest.java`, `core/src/test/java/worldsim/world/gen/TerrainClassifierTest.java`, `core/src/test/java/worldsim/world/gen/ContinentsTest.java`

**Interfaces:**
- Consumes: `Heightmap`, `HeightmapGenerator`, `WorldGenConfig`, `RngStreams`, `ValueNoise`, `HexGrid`.
- Produces:
  - `enum Terrain { OCEAN, COAST, PLAINS, FOREST, HILLS, MOUNTAINS, DESERT, TUNDRA }` with `char symbol()`, `boolean isLand()`, `double defenseBonus()`, `double movementCost()`.
  - `record Climate(float[] temperature, float[] moisture)`; `ClimateGenerator.generate(WorldGenConfig, HexGrid, Heightmap)` returns a `Climate`.
  - `TerrainClassifier.classify(HexGrid, Heightmap, Climate)` returns `Terrain[]` indexed like the grid; package-private constants `MIN_ISLAND_TILES = 12`, `MOUNTAIN_SHARE = 0.07`, `HILL_SHARE = 0.15`.
  - Test helper `GenFixture` (package-private, in `worldsim.world.gen` tests): fields `config`, `grid`, `heightmap`, `climate`, `terrain`; `static of(WorldGenConfig)`, `static defaults(long seed)`, `int landTiles()`, `List<Integer> landmassSizes()` (largest first).

- [ ] **Step 1: Write the failing tests**

**`core/src/test/java/worldsim/world/TerrainTest.java`**

```java
package worldsim.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class TerrainTest {

    @Test
    void symbolsAreUnique() {
        Set<Character> symbols = Arrays.stream(Terrain.values()).map(Terrain::symbol).collect(Collectors.toSet());
        assertThat(symbols).hasSize(Terrain.values().length);
    }

    @Test
    void onlyOceanIsWater() {
        for (Terrain terrain : Terrain.values()) {
            assertThat(terrain.isLand()).isEqualTo(terrain != Terrain.OCEAN);
        }
    }

    @Test
    void mountainsAreHarderToCrossAndDefendThanPlains() {
        assertThat(Terrain.MOUNTAINS.movementCost()).isGreaterThan(Terrain.PLAINS.movementCost());
        assertThat(Terrain.MOUNTAINS.defenseBonus()).isGreaterThan(Terrain.PLAINS.defenseBonus());
    }
}
```

**`core/src/test/java/worldsim/world/gen/GenFixture.java`**

```java
package worldsim.world.gen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import worldsim.world.HexGrid;
import worldsim.world.Terrain;

/** Runs the early generation stages for a config so stage tests can start from their inputs. */
final class GenFixture {

    final WorldGenConfig config;
    final HexGrid grid;
    final Heightmap heightmap;
    final Climate climate;
    final Terrain[] terrain;

    private GenFixture(WorldGenConfig config, HexGrid grid, Heightmap heightmap, Climate climate, Terrain[] terrain) {
        this.config = config;
        this.grid = grid;
        this.heightmap = heightmap;
        this.climate = climate;
        this.terrain = terrain;
    }

    static GenFixture of(WorldGenConfig config) {
        HexGrid grid = new HexGrid(config.width(), config.height());
        Heightmap heightmap = HeightmapGenerator.generate(config, grid);
        Climate climate = ClimateGenerator.generate(config, grid, heightmap);
        return new GenFixture(config, grid, heightmap, climate, TerrainClassifier.classify(grid, heightmap, climate));
    }

    static GenFixture defaults(long seed) {
        return of(WorldGenConfig.defaults(seed));
    }

    int landTiles() {
        int land = 0;
        for (Terrain t : terrain) {
            if (t.isLand()) {
                land++;
            }
        }
        return land;
    }

    /** Sizes of all connected land masses, largest first. */
    List<Integer> landmassSizes() {
        boolean[] visited = new boolean[grid.size()];
        List<Integer> sizes = new ArrayList<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int start = 0; start < grid.size(); start++) {
            if (!terrain[start].isLand() || visited[start]) {
                continue;
            }
            int size = 0;
            visited[start] = true;
            queue.add(start);
            while (!queue.isEmpty()) {
                int tile = queue.poll();
                size++;
                for (int neighbor : grid.neighbors(tile)) {
                    if (terrain[neighbor].isLand() && !visited[neighbor]) {
                        visited[neighbor] = true;
                        queue.add(neighbor);
                    }
                }
            }
            sizes.add(size);
        }
        sizes.sort(Comparator.reverseOrder());
        return sizes;
    }
}
```

**`core/src/test/java/worldsim/world/gen/ClimateGeneratorTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ClimateGeneratorTest {

    @Test
    void polesAreColderThanTheEquator() {
        GenFixture fixture = GenFixture.defaults(3);
        int height = fixture.grid.height();
        double pole = 0;
        double equator = 0;
        int poleCount = 0;
        int equatorCount = 0;
        for (int i = 0; i < fixture.grid.size(); i++) {
            int row = fixture.grid.row(i);
            if (row < height / 10 || row >= height - height / 10) {
                pole += fixture.climate.temperature()[i];
                poleCount++;
            } else if (Math.abs(row - height / 2) < height / 10) {
                equator += fixture.climate.temperature()[i];
                equatorCount++;
            }
        }
        assertThat(equator / equatorCount).isGreaterThan(pole / poleCount + 0.3);
    }

    @Test
    void moistureStaysWithinZeroAndOne() {
        Climate climate = GenFixture.defaults(3).climate;
        for (float moisture : climate.moisture()) {
            assertThat(moisture).isBetween(0.0f, 1.0f);
        }
    }

    @Test
    void sameConfigGivesSameClimate() {
        assertThat(GenFixture.defaults(3).climate.temperature())
                .isEqualTo(GenFixture.defaults(3).climate.temperature());
    }
}
```

**`core/src/test/java/worldsim/world/gen/TerrainClassifierTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import worldsim.world.Terrain;

class TerrainClassifierTest {

    private static Map<Terrain, Integer> count(Terrain[] terrain) {
        Map<Terrain, Integer> counts = new EnumMap<>(Terrain.class);
        for (Terrain t : terrain) {
            counts.merge(t, 1, Integer::sum);
        }
        return counts;
    }

    @Test
    void everyTerrainTypeAppearsAcrossSeeds() {
        Map<Terrain, Integer> total = new EnumMap<>(Terrain.class);
        for (long seed = 1; seed <= 5; seed++) {
            count(GenFixture.defaults(seed).terrain).forEach((t, n) -> total.merge(t, n, Integer::sum));
        }
        for (Terrain t : Terrain.values()) {
            assertThat(total.getOrDefault(t, 0)).as(t.name()).isGreaterThan(0);
        }
    }

    @Test
    void mountainAndHillSharesFollowTheConfiguredRanks() {
        for (long seed = 1; seed <= 3; seed++) {
            GenFixture fixture = GenFixture.defaults(seed);
            Map<Terrain, Integer> counts = count(fixture.terrain);
            double land = fixture.landTiles();
            assertThat(counts.get(Terrain.MOUNTAINS) / land)
                    .isCloseTo(TerrainClassifier.MOUNTAIN_SHARE, within(0.01));
            assertThat(counts.get(Terrain.HILLS) / land).isCloseTo(TerrainClassifier.HILL_SHARE, within(0.01));
        }
    }

    @Test
    void landShareStaysCloseToTheConfiguredRatio() {
        GenFixture fixture = GenFixture.defaults(2);
        assertThat(fixture.landTiles() / (double) fixture.grid.size()).isCloseTo(0.40, within(0.02));
    }

    @Test
    void noLandMassIsSmallerThanTheIslandMinimum() {
        for (long seed = 1; seed <= 5; seed++) {
            assertThat(GenFixture.defaults(seed).landmassSizes())
                    .allMatch(size -> size >= TerrainClassifier.MIN_ISLAND_TILES);
        }
    }

    @Test
    void lowLandNextToTheOceanIsCoast() {
        GenFixture fixture = GenFixture.defaults(4);
        for (int i = 0; i < fixture.grid.size(); i++) {
            Terrain t = fixture.terrain[i];
            if (!t.isLand()) {
                continue;
            }
            boolean touchesOcean = false;
            for (int neighbor : fixture.grid.neighbors(i)) {
                touchesOcean |= fixture.terrain[neighbor] == Terrain.OCEAN;
            }
            if (touchesOcean) {
                assertThat(t).isIn(Terrain.COAST, Terrain.HILLS, Terrain.MOUNTAINS);
            } else {
                assertThat(t).isNotEqualTo(Terrain.COAST);
            }
        }
    }

    @Test
    void sameConfigGivesSameTerrain() {
        assertThat(GenFixture.defaults(9).terrain).isEqualTo(GenFixture.defaults(9).terrain);
    }
}
```

**`core/src/test/java/worldsim/world/gen/ContinentsTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ContinentsTest {

    @Test
    void defaultWorldsUsuallyHaveSeveralContinents() {
        int worldsWithSeveral = 0;
        for (long seed = 1; seed <= 10; seed++) {
            long continents = GenFixture.defaults(seed).landmassSizes().stream().filter(size -> size >= 300).count();
            if (continents >= 2) {
                worldsWithSeveral++;
            }
        }
        assertThat(worldsWithSeveral).isGreaterThanOrEqualTo(7);
    }

    @Test
    void reliefVariesAcrossTheMapAndDoesNotFollowTheContinentDomes() {
        GenFixture fixture = GenFixture.defaults(3);
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (float value : fixture.heightmap.relief()) {
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        assertThat(max - min).isGreaterThan(0.3f);
        assertThat(fixture.heightmap.relief()).isNotEqualTo(fixture.heightmap.elevation());
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Terrain`, `Climate`, `ClimateGenerator` and `TerrainClassifier`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/world/Terrain.java`**

```java
package worldsim.world;

/** What a tile is made of. Coast is low land next to the ocean; there are no rivers or lakes yet. */
public enum Terrain {
    OCEAN('~', false, 0.0, 0.0),
    COAST(',', true, 0.0, 1.0),
    PLAINS('.', true, 0.0, 1.0),
    FOREST('f', true, 0.10, 1.5),
    HILLS('h', true, 0.20, 2.0),
    MOUNTAINS('^', true, 0.40, 3.0),
    DESERT('d', true, 0.0, 1.5),
    TUNDRA('t', true, 0.0, 1.5);

    private final char symbol;
    private final boolean land;
    private final double defenseBonus;
    private final double movementCost;

    Terrain(char symbol, boolean land, double defenseBonus, double movementCost) {
        this.symbol = symbol;
        this.land = land;
        this.defenseBonus = defenseBonus;
        this.movementCost = movementCost;
    }

    /** One-character symbol used by ASCII map dumps. */
    public char symbol() {
        return symbol;
    }

    public boolean isLand() {
        return land;
    }

    /** Defender bonus (0 = none) used later by battles. */
    public double defenseBonus() {
        return defenseBonus;
    }

    /** Relative cost of an army crossing this tile (1 = plains) used later for travel time. */
    public double movementCost() {
        return movementCost;
    }
}
```

**`core/src/main/java/worldsim/world/gen/Climate.java`**

```java
package worldsim.world.gen;

/** Per-tile temperature and moisture, both roughly in [0, 1]. Indexed like {@code HexGrid}. */
public record Climate(float[] temperature, float[] moisture) {}
```

**`core/src/main/java/worldsim/world/gen/ClimateGenerator.java`**

```java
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
```

**`core/src/main/java/worldsim/world/gen/TerrainClassifier.java`**

```java
package worldsim.world.gen;

import java.util.ArrayDeque;
import java.util.Arrays;
import worldsim.world.HexGrid;
import worldsim.world.Terrain;

/**
 * Turns relief and climate into terrain. Mountain, hill, desert and forest shares are set by rank
 * among land tiles (not by absolute thresholds), so every seed gets a similar mix of terrain.
 */
public final class TerrainClassifier {

    static final int MIN_ISLAND_TILES = 12;
    static final double MOUNTAIN_SHARE = 0.07;
    static final double HILL_SHARE = 0.15;
    static final double DESERT_SHARE = 0.10;
    static final double FOREST_SHARE = 0.38;
    static final float TUNDRA_TEMPERATURE = 0.28f;
    static final float DESERT_MIN_TEMPERATURE = 0.50f;

    private TerrainClassifier() {}

    public static Terrain[] classify(HexGrid grid, Heightmap heightmap, Climate climate) {
        int count = grid.size();
        boolean[] land = new boolean[count];
        for (int i = 0; i < count; i++) {
            land[i] = heightmap.isLand(i);
        }
        removeSmallIslands(grid, land);

        int landCount = 0;
        for (boolean isLand : land) {
            if (isLand) {
                landCount++;
            }
        }
        float[] reliefs = new float[landCount];
        float[] moistures = new float[landCount];
        int next = 0;
        for (int i = 0; i < count; i++) {
            if (land[i]) {
                reliefs[next] = heightmap.relief()[i];
                moistures[next] = climate.moisture()[i];
                next++;
            }
        }
        Arrays.sort(reliefs);
        Arrays.sort(moistures);
        float mountainFrom = quantile(reliefs, 1.0 - MOUNTAIN_SHARE);
        float hillFrom = quantile(reliefs, 1.0 - MOUNTAIN_SHARE - HILL_SHARE);
        float desertBelow = quantile(moistures, DESERT_SHARE);
        float forestFrom = quantile(moistures, 1.0 - FOREST_SHARE);

        Terrain[] terrain = new Terrain[count];
        for (int i = 0; i < count; i++) {
            if (!land[i]) {
                terrain[i] = Terrain.OCEAN;
                continue;
            }
            float relief = heightmap.relief()[i];
            float temperature = climate.temperature()[i];
            float moisture = climate.moisture()[i];
            if (relief >= mountainFrom) {
                terrain[i] = Terrain.MOUNTAINS;
            } else if (relief >= hillFrom) {
                terrain[i] = Terrain.HILLS;
            } else if (temperature < TUNDRA_TEMPERATURE) {
                terrain[i] = Terrain.TUNDRA;
            } else if (moisture <= desertBelow && temperature > DESERT_MIN_TEMPERATURE) {
                terrain[i] = Terrain.DESERT;
            } else if (moisture >= forestFrom) {
                terrain[i] = Terrain.FOREST;
            } else {
                terrain[i] = Terrain.PLAINS;
            }
        }
        markCoast(grid, terrain);
        return terrain;
    }

    /** Low land touching the ocean becomes COAST; high land (hills, mountains) keeps its terrain. */
    private static void markCoast(HexGrid grid, Terrain[] terrain) {
        Terrain[] original = terrain.clone();
        for (int i = 0; i < terrain.length; i++) {
            Terrain t = original[i];
            if (!t.isLand() || t == Terrain.HILLS || t == Terrain.MOUNTAINS) {
                continue;
            }
            for (int neighbor : grid.neighbors(i)) {
                if (original[neighbor] == Terrain.OCEAN) {
                    terrain[i] = Terrain.COAST;
                    break;
                }
            }
        }
    }

    /** Turns every land mass smaller than {@link #MIN_ISLAND_TILES} back into ocean. */
    private static void removeSmallIslands(HexGrid grid, boolean[] land) {
        boolean[] visited = new boolean[land.length];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        int[] members = new int[land.length];
        for (int start = 0; start < land.length; start++) {
            if (!land[start] || visited[start]) {
                continue;
            }
            int size = 0;
            visited[start] = true;
            queue.add(start);
            while (!queue.isEmpty()) {
                int tile = queue.poll();
                members[size++] = tile;
                for (int neighbor : grid.neighbors(tile)) {
                    if (land[neighbor] && !visited[neighbor]) {
                        visited[neighbor] = true;
                        queue.add(neighbor);
                    }
                }
            }
            if (size < MIN_ISLAND_TILES) {
                for (int m = 0; m < size; m++) {
                    land[members[m]] = false;
                }
            }
        }
    }

    private static float quantile(float[] sorted, double fraction) {
        if (sorted.length == 0) {
            return Float.POSITIVE_INFINITY;
        }
        int index = (int) Math.floor(fraction * sorted.length);
        return sorted[Math.max(0, Math.min(sorted.length - 1, index))];
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test`

Expected: `BUILD SUCCESSFUL`; the new classes `TerrainTest` (3), `ClimateGeneratorTest` (3), `TerrainClassifierTest` (6) and `ContinentsTest` (2) `PASSED`, together with all earlier tests.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add climate and terrain classification"
```

---

### Task 6: Tile resources

**Files:**
- Create: `core/src/main/java/worldsim/world/ResourceType.java`, `core/src/main/java/worldsim/world/ResourceDeposit.java`, `core/src/main/java/worldsim/world/gen/ResourcePlacer.java`
- Test: `core/src/test/java/worldsim/world/gen/ResourcePlacerTest.java`

**Interfaces:**
- Consumes: `Terrain`, `HexGrid`, `WorldGenConfig`, `RngStreams`, `ValueNoise`; test helper `GenFixture` (Task 5).
- Produces:
  - `enum ResourceType { TIMBER, STONE, CLAY, ORE, FERTILE_SOIL, FISH }` with `char symbol()`.
  - `record ResourceDeposit(ResourceType type, double amount, double regrowthPerDay)` with `boolean isRenewable()`; negative values throw `IllegalArgumentException`. For `FERTILE_SOIL`, `amount` is a quality rating in [0.5, 1.0].
  - `ResourcePlacer.place(WorldGenConfig, HexGrid, Terrain[])` returns `ResourceDeposit[]` indexed like the grid (null where there is no deposit); package-private constant `CLAY_MAX_DISTANCE_FROM_OCEAN = 3`.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/world/gen/ResourcePlacerTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Terrain;

class ResourcePlacerTest {

    private static ResourceDeposit[] place(GenFixture fixture) {
        return ResourcePlacer.place(fixture.config, fixture.grid, fixture.terrain);
    }

    @Test
    void depositsFollowTheTerrainRules() {
        GenFixture fixture = GenFixture.defaults(1);
        ResourceDeposit[] deposits = place(fixture);
        for (int i = 0; i < deposits.length; i++) {
            Terrain terrain = fixture.terrain[i];
            ResourceDeposit deposit = deposits[i];
            switch (terrain) {
                case OCEAN, DESERT, TUNDRA -> assertThat(deposit).as("tile %d %s", i, terrain).isNull();
                case FOREST -> assertThat(deposit.type()).isEqualTo(ResourceType.TIMBER);
                case COAST -> {
                    if (deposit != null) {
                        assertThat(deposit.type()).isEqualTo(ResourceType.FISH);
                    }
                }
                case HILLS, MOUNTAINS -> {
                    if (deposit != null) {
                        assertThat(deposit.type()).isIn(ResourceType.STONE, ResourceType.ORE);
                    }
                }
                case PLAINS -> assertThat(deposit.type()).isIn(ResourceType.CLAY, ResourceType.FERTILE_SOIL);
            }
        }
    }

    @Test
    void everyResourceTypeAppears() {
        Map<ResourceType, Integer> counts = new EnumMap<>(ResourceType.class);
        for (ResourceDeposit deposit : place(GenFixture.defaults(1))) {
            if (deposit != null) {
                counts.merge(deposit.type(), 1, Integer::sum);
            }
        }
        for (ResourceType type : ResourceType.values()) {
            assertThat(counts.getOrDefault(type, 0)).as(type.name()).isGreaterThan(0);
        }
    }

    @Test
    void renewableAndFiniteDepositsAreMarkedCorrectly() {
        for (ResourceDeposit deposit : place(GenFixture.defaults(1))) {
            if (deposit == null) {
                continue;
            }
            boolean shouldRegrow = deposit.type() == ResourceType.TIMBER || deposit.type() == ResourceType.FISH;
            assertThat(deposit.isRenewable()).as(deposit.type().name()).isEqualTo(shouldRegrow);
            if (deposit.type() == ResourceType.FERTILE_SOIL) {
                assertThat(deposit.amount()).isBetween(0.5, 1.0);
            } else {
                assertThat(deposit.amount()).isGreaterThan(100.0);
            }
        }
    }

    @Test
    void clayOnlyAppearsNearTheOcean() {
        GenFixture fixture = GenFixture.defaults(1);
        ResourceDeposit[] deposits = place(fixture);
        for (int i = 0; i < deposits.length; i++) {
            if (deposits[i] == null || deposits[i].type() != ResourceType.CLAY) {
                continue;
            }
            boolean nearOcean = false;
            for (int j = 0; j < deposits.length && !nearOcean; j++) {
                nearOcean = fixture.terrain[j] == Terrain.OCEAN
                        && fixture.grid.distance(i, j) <= ResourcePlacer.CLAY_MAX_DISTANCE_FROM_OCEAN;
            }
            assertThat(nearOcean).as("clay tile %d", i).isTrue();
        }
    }

    @Test
    void sameConfigGivesSameDeposits() {
        assertThat(place(GenFixture.defaults(6))).isEqualTo(place(GenFixture.defaults(6)));
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.ResourcePlacerTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `ResourceDeposit`, `ResourceType` and `ResourcePlacer`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/world/ResourceType.java`**

```java
package worldsim.world;

/** Raw resources that sit on map tiles. Goods and recipes arrive in a later milestone. */
public enum ResourceType {
    TIMBER('T'),
    STONE('S'),
    CLAY('C'),
    ORE('O'),
    /** Farmland. The deposit's {@code amount} is the soil quality rating in [0.5, 1.0], not a quantity. */
    FERTILE_SOIL('G'),
    FISH('F');

    private final char symbol;

    ResourceType(char symbol) {
        this.symbol = symbol;
    }

    /** One-character symbol used by ASCII resource maps. */
    public char symbol() {
        return symbol;
    }
}
```

**`core/src/main/java/worldsim/world/ResourceDeposit.java`**

```java
package worldsim.world;

/**
 * A resource on one tile.
 *
 * @param type           what the deposit is
 * @param amount         units available now (for FERTILE_SOIL: the quality rating in [0.5, 1.0])
 * @param regrowthPerDay units regained per day; 0 for finite deposits and for farmland
 */
public record ResourceDeposit(ResourceType type, double amount, double regrowthPerDay) {

    public ResourceDeposit {
        if (type == null) {
            throw new IllegalArgumentException("type is required");
        }
        if (amount < 0 || regrowthPerDay < 0) {
            throw new IllegalArgumentException("amount and regrowthPerDay must not be negative");
        }
    }

    public boolean isRenewable() {
        return regrowthPerDay > 0;
    }
}
```

**`core/src/main/java/worldsim/world/gen/ResourcePlacer.java`**

```java
package worldsim.world.gen;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.SplittableRandom;
import worldsim.world.HexGrid;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Terrain;

/**
 * Puts at most one resource deposit on each land tile, following the terrain rules of the design
 * spec (section 4.2). Rivers do not exist yet, so clay sits on plains close to the sea instead.
 */
public final class ResourcePlacer {

    static final int CLAY_MAX_DISTANCE_FROM_OCEAN = 3;
    static final double CLAY_CHANCE = 0.30;
    static final double FISH_CHANCE = 0.85;
    static final double SOIL_FREQUENCY = 0.08;

    static final double TIMBER_AMOUNT = 400;
    static final double TIMBER_REGROWTH = 0.5;
    static final double FISH_AMOUNT = 300;
    static final double FISH_REGROWTH = 0.4;
    static final double STONE_AMOUNT = 5000;
    static final double CLAY_AMOUNT = 3000;
    static final double ORE_AMOUNT = 1500;

    private ResourcePlacer() {}

    /** Returns an array indexed like the grid; entries are null where a tile has no deposit. */
    public static ResourceDeposit[] place(WorldGenConfig config, HexGrid grid, Terrain[] terrain) {
        SplittableRandom rng = RngStreams.stream(config.seed(), "resources");
        ValueNoise soilNoise = new ValueNoise(RngStreams.stream(config.seed(), "soil").nextLong());
        int[] oceanDistance = distanceToOcean(grid, terrain);

        ResourceDeposit[] deposits = new ResourceDeposit[grid.size()];
        for (int i = 0; i < deposits.length; i++) {
            double roll = rng.nextDouble();
            double variation = 0.6 + 0.8 * rng.nextDouble();
            switch (terrain[i]) {
                case FOREST -> deposits[i] = new ResourceDeposit(ResourceType.TIMBER, TIMBER_AMOUNT * variation, TIMBER_REGROWTH);
                case COAST -> {
                    if (roll < FISH_CHANCE) {
                        deposits[i] = new ResourceDeposit(ResourceType.FISH, FISH_AMOUNT * variation, FISH_REGROWTH);
                    }
                }
                case HILLS -> deposits[i] = hillOrMountain(roll, variation, 0.15, 0.65);
                case MOUNTAINS -> deposits[i] = hillOrMountain(roll, variation, 0.30, 0.85);
                case PLAINS -> {
                    if (oceanDistance[i] <= CLAY_MAX_DISTANCE_FROM_OCEAN && roll < CLAY_CHANCE) {
                        deposits[i] = new ResourceDeposit(ResourceType.CLAY, CLAY_AMOUNT * variation, 0);
                    } else {
                        double field = soilNoise.fractal(
                                grid.centerX(i) * SOIL_FREQUENCY, grid.centerY(i) * SOIL_FREQUENCY, 3, 0.5);
                        double quality = 0.5 + 0.5 * Math.max(0.0, Math.min(1.0, (field - 0.25) / 0.5));
                        deposits[i] = new ResourceDeposit(ResourceType.FERTILE_SOIL, quality, 0);
                    }
                }
                default -> {
                    // OCEAN, DESERT and TUNDRA hold no resources.
                }
            }
        }
        return deposits;
    }

    /** Ore below {@code oreBelow}, stone below {@code stoneBelow}, otherwise bare rock. */
    private static ResourceDeposit hillOrMountain(double roll, double variation, double oreBelow, double stoneBelow) {
        if (roll < oreBelow) {
            return new ResourceDeposit(ResourceType.ORE, ORE_AMOUNT * variation, 0);
        }
        if (roll < stoneBelow) {
            return new ResourceDeposit(ResourceType.STONE, STONE_AMOUNT * variation, 0);
        }
        return null;
    }

    private static int[] distanceToOcean(HexGrid grid, Terrain[] terrain) {
        int[] distance = new int[grid.size()];
        Arrays.fill(distance, Integer.MAX_VALUE);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < distance.length; i++) {
            if (terrain[i] == Terrain.OCEAN) {
                distance[i] = 0;
                queue.add(i);
            }
        }
        while (!queue.isEmpty()) {
            int tile = queue.poll();
            for (int neighbor : grid.neighbors(tile)) {
                if (distance[neighbor] == Integer.MAX_VALUE) {
                    distance[neighbor] = distance[tile] + 1;
                    queue.add(neighbor);
                }
            }
        }
        return distance;
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.ResourcePlacerTest'`

Expected: `BUILD SUCCESSFUL`; 5 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add tile resource placement"
```

---

### Task 7: Place names

**Files:**
- Create: `core/src/main/java/worldsim/world/gen/NameGenerator.java`
- Test: `core/src/test/java/worldsim/world/gen/NameGeneratorTest.java`

**Interfaces:**
- Consumes: `RngStreams.stream` (Task 2).
- Produces: `NameGenerator(java.util.random.RandomGenerator rng)` with `String next()`; names are unique per instance and start with an uppercase letter.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/world/gen/NameGeneratorTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class NameGeneratorTest {

    @Test
    void namesAreUniqueCapitalisedAndNonTrivial() {
        NameGenerator names = new NameGenerator(RngStreams.stream(1, "names"));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String name = names.next();
            assertThat(name).hasSizeGreaterThanOrEqualTo(4);
            assertThat(Character.isUpperCase(name.charAt(0))).isTrue();
            assertThat(seen.add(name)).as("duplicate name %s", name).isTrue();
        }
    }

    @Test
    void sameStreamGivesSameNames() {
        NameGenerator a = new NameGenerator(RngStreams.stream(1, "names"));
        NameGenerator b = new NameGenerator(RngStreams.stream(1, "names"));
        for (int i = 0; i < 20; i++) {
            assertThat(a.next()).isEqualTo(b.next());
        }
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.NameGeneratorTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `NameGenerator`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/world/gen/NameGenerator.java`**

```java
package worldsim.world.gen;

import java.util.HashSet;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Makes pronounceable place names such as "Kelmoor" or "Varanstead", unique per instance. */
public final class NameGenerator {

    private static final String[] STARTS = {
        "Al", "Ber", "Cor", "Dun", "El", "Fal", "Gar", "Hal", "Is", "Jor", "Kel", "Lor", "Mar",
        "Nor", "Os", "Per", "Quil", "Ran", "Sol", "Tar", "Ul", "Var", "Wen", "Yor", "Zan"
    };
    private static final String[] MIDDLES = {
        "", "", "", "a", "e", "i", "o", "u", "an", "en", "in", "on", "ar", "or", "el", "ad"
    };
    private static final String[] ENDS = {
        "dale", "moor", "wick", "ford", "haven", "mont", "vale", "stead", "reach", "fell", "mere",
        "burg", "ton", "by", "holm"
    };
    private static final int RETRIES = 50;

    private final RandomGenerator rng;
    private final Set<String> used = new HashSet<>();

    public NameGenerator(RandomGenerator rng) {
        this.rng = rng;
    }

    public String next() {
        for (int attempt = 0; attempt < RETRIES; attempt++) {
            String name = STARTS[rng.nextInt(STARTS.length)]
                    + MIDDLES[rng.nextInt(MIDDLES.length)]
                    + ENDS[rng.nextInt(ENDS.length)];
            if (used.add(name)) {
                return name;
            }
        }
        // Practically unreachable; keeps names unique even if the pool is exhausted.
        String base = STARTS[rng.nextInt(STARTS.length)] + ENDS[rng.nextInt(ENDS.length)];
        int suffix = 2;
        while (!used.add(base + " " + suffix)) {
            suffix++;
        }
        return base + " " + suffix;
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.NameGeneratorTest'`

Expected: `BUILD SUCCESSFUL`; 2 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add place name generator"
```

---

### Task 8: Provinces, adjacency and sea links

**Files:**
- Create: `core/src/main/java/worldsim/world/ProvinceStats.java`, `core/src/main/java/worldsim/world/Province.java`, `core/src/main/java/worldsim/world/gen/ProvinceLayout.java`, `core/src/main/java/worldsim/world/gen/ProvinceGenerator.java`
- Test: `core/src/test/java/worldsim/world/gen/ProvinceGeneratorTest.java`

**Interfaces:**
- Consumes: `Terrain`, `ResourceDeposit`, `ResourceType`, `HexGrid`, `WorldGenConfig`, `RngStreams`, `NameGenerator`; test helper `GenFixture` and `ResourcePlacer.place` for inputs.
- Produces:
  - `record ProvinceStats(int landTiles, double fertility, double defenseBonus, double movementCost, Map<ResourceType,Integer> resourceTiles, Map<ResourceType,Double> resourceAmounts)` with `int tiles(ResourceType)`, `double amount(ResourceType)`, `static ProvinceStats compute(List<Integer> tileIndices, Terrain[] terrain, ResourceDeposit[] deposits)`.
  - `record Province(int id, String name, List<Integer> tiles, int centerTile, ProvinceStats stats, List<Integer> landNeighbors, List<Integer> seaNeighbors)`; lists are ascending and immutable.
  - `record ProvinceLayout(int[] provinceOfTile, List<Province> provinces)` (`-1` for ocean tiles).
  - `ProvinceGenerator.generate(WorldGenConfig, HexGrid, Terrain[], ResourceDeposit[])` returns a `ProvinceLayout`; provinces are contiguous, every land tile is in exactly one, and the count is `provinceCount` plus one for each landmass that would otherwise have none.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/world/gen/ProvinceGeneratorTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import worldsim.world.Province;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;

class ProvinceGeneratorTest {

    private static ProvinceLayout generate(GenFixture fixture) {
        ResourceDeposit[] deposits = ResourcePlacer.place(fixture.config, fixture.grid, fixture.terrain);
        return ProvinceGenerator.generate(fixture.config, fixture.grid, fixture.terrain, deposits);
    }

    @Test
    void everyLandTileBelongsToExactlyOneProvinceAndOceanToNone() {
        GenFixture fixture = GenFixture.defaults(1);
        ProvinceLayout layout = generate(fixture);
        int claimed = 0;
        for (Province province : layout.provinces()) {
            claimed += province.tiles().size();
            for (int tile : province.tiles()) {
                assertThat(layout.provinceOfTile()[tile]).isEqualTo(province.id());
            }
        }
        assertThat(claimed).isEqualTo(fixture.landTiles());
        for (int i = 0; i < fixture.grid.size(); i++) {
            assertThat(layout.provinceOfTile()[i] >= 0).isEqualTo(fixture.terrain[i].isLand());
        }
    }

    @Test
    void provinceCountIsTheTargetPlusOneForEachLandmassWithoutASeed() {
        for (long seed = 1; seed <= 3; seed++) {
            GenFixture fixture = GenFixture.defaults(seed);
            int count = generate(fixture).provinces().size();
            assertThat(count).isBetween(fixture.config.provinceCount(),
                    fixture.config.provinceCount() + fixture.landmassSizes().size());
        }
    }

    @Test
    void provincesAreContiguousAndReasonablySized() {
        GenFixture fixture = GenFixture.defaults(2);
        ProvinceLayout layout = generate(fixture);
        double average = fixture.landTiles() / (double) layout.provinces().size();
        for (Province province : layout.provinces()) {
            assertThat(province.tiles()).isNotEmpty().isSorted();
            assertThat(reachableWithin(fixture, layout, province)).as(province.name()).isEqualTo(province.tiles().size());
            assertThat((double) province.tiles().size()).isLessThan(4 * average);
            assertThat(province.tiles()).contains(province.centerTile());
        }
    }

    private static int reachableWithin(GenFixture fixture, ProvinceLayout layout, Province province) {
        Set<Integer> seen = new HashSet<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen.add(province.tiles().get(0));
        queue.add(province.tiles().get(0));
        while (!queue.isEmpty()) {
            int tile = queue.poll();
            for (int neighbor : fixture.grid.neighbors(tile)) {
                if (layout.provinceOfTile()[neighbor] == province.id() && seen.add(neighbor)) {
                    queue.add(neighbor);
                }
            }
        }
        return seen.size();
    }

    @Test
    void idsFollowListOrderAndNamesAreUnique() {
        List<Province> provinces = generate(GenFixture.defaults(1)).provinces();
        Set<String> names = new HashSet<>();
        for (int i = 0; i < provinces.size(); i++) {
            assertThat(provinces.get(i).id()).isEqualTo(i);
            assertThat(names.add(provinces.get(i).name())).isTrue();
        }
    }

    @Test
    void landNeighboursReallyTouchAndAreSymmetric() {
        GenFixture fixture = GenFixture.defaults(1);
        ProvinceLayout layout = generate(fixture);
        for (Province province : layout.provinces()) {
            assertThat(province.landNeighbors()).doesNotContain(province.id()).isSorted();
            for (int otherId : province.landNeighbors()) {
                Province other = layout.provinces().get(otherId);
                assertThat(other.landNeighbors()).contains(province.id());
                boolean touch = false;
                for (int tile : province.tiles()) {
                    for (int neighbor : fixture.grid.neighbors(tile)) {
                        touch |= layout.provinceOfTile()[neighbor] == otherId;
                    }
                }
                assertThat(touch).as("%s and %s", province.name(), other.name()).isTrue();
            }
        }
    }

    @Test
    void seaLinksAreSymmetricAndNeverDuplicateLandLinks() {
        ProvinceLayout layout = generate(GenFixture.defaults(1));
        int links = 0;
        for (Province province : layout.provinces()) {
            assertThat(province.seaNeighbors()).doesNotContain(province.id());
            for (int otherId : province.seaNeighbors()) {
                assertThat(province.landNeighbors()).doesNotContain(otherId);
                assertThat(layout.provinces().get(otherId).seaNeighbors()).contains(province.id());
                links++;
            }
        }
        assertThat(links).as("a default world has some sea links").isGreaterThan(0);
    }

    @Test
    void provinceStatsAddUpToTheWholeWorld() {
        GenFixture fixture = GenFixture.defaults(1);
        ResourceDeposit[] deposits = ResourcePlacer.place(fixture.config, fixture.grid, fixture.terrain);
        ProvinceLayout layout = ProvinceGenerator.generate(fixture.config, fixture.grid, fixture.terrain, deposits);
        Map<ResourceType, Integer> fromProvinces = new EnumMap<>(ResourceType.class);
        for (Province province : layout.provinces()) {
            assertThat(province.stats().landTiles()).isEqualTo(province.tiles().size());
            assertThat(province.stats().fertility()).isBetween(0.0, 1.0);
            assertThat(province.stats().movementCost()).isBetween(1.0, 3.0);
            for (ResourceType type : ResourceType.values()) {
                fromProvinces.merge(type, province.stats().tiles(type), Integer::sum);
            }
        }
        Map<ResourceType, Integer> fromTiles = new EnumMap<>(ResourceType.class);
        for (ResourceDeposit deposit : deposits) {
            if (deposit != null) {
                fromTiles.merge(deposit.type(), 1, Integer::sum);
            }
        }
        for (ResourceType type : ResourceType.values()) {
            assertThat(fromProvinces.getOrDefault(type, 0)).as(type.name()).isEqualTo(fromTiles.getOrDefault(type, 0));
        }
    }

    @Test
    void sameConfigGivesSameProvinces() {
        assertThat(generate(GenFixture.defaults(5)).provinces()).isEqualTo(generate(GenFixture.defaults(5)).provinces());
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.ProvinceGeneratorTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Province`, `ProvinceLayout` and `ProvinceGenerator`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/world/ProvinceStats.java`**

```java
package worldsim.world;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Figures derived from the tiles of one province.
 *
 * @param landTiles       number of tiles in the province
 * @param fertility       sum of farmland quality ratings divided by tile count, in [0, 1]
 * @param defenseBonus    mean terrain defence bonus (used by battles later)
 * @param movementCost    mean terrain movement cost (used by army travel time later)
 * @param resourceTiles   number of tiles holding each resource type
 * @param resourceAmounts total amount of each resource type (farmland counts quality, not units)
 */
public record ProvinceStats(
        int landTiles,
        double fertility,
        double defenseBonus,
        double movementCost,
        Map<ResourceType, Integer> resourceTiles,
        Map<ResourceType, Double> resourceAmounts) {

    public int tiles(ResourceType type) {
        return resourceTiles.getOrDefault(type, 0);
    }

    public double amount(ResourceType type) {
        return resourceAmounts.getOrDefault(type, 0.0);
    }

    /** Computes the stats for the given tile indices. */
    public static ProvinceStats compute(List<Integer> tileIndices, Terrain[] terrain, ResourceDeposit[] deposits) {
        EnumMap<ResourceType, Integer> tiles = new EnumMap<>(ResourceType.class);
        EnumMap<ResourceType, Double> amounts = new EnumMap<>(ResourceType.class);
        double defense = 0;
        double movement = 0;
        double soil = 0;
        for (int index : tileIndices) {
            defense += terrain[index].defenseBonus();
            movement += terrain[index].movementCost();
            ResourceDeposit deposit = deposits[index];
            if (deposit != null) {
                tiles.merge(deposit.type(), 1, Integer::sum);
                amounts.merge(deposit.type(), deposit.amount(), Double::sum);
                if (deposit.type() == ResourceType.FERTILE_SOIL) {
                    soil += deposit.amount();
                }
            }
        }
        int count = Math.max(1, tileIndices.size());
        return new ProvinceStats(
                tileIndices.size(),
                soil / count,
                defense / count,
                movement / count,
                Collections.unmodifiableMap(tiles),
                Collections.unmodifiableMap(amounts));
    }
}
```

**`core/src/main/java/worldsim/world/Province.java`**

```java
package worldsim.world;

import java.util.List;

/**
 * A contiguous group of land tiles; the unit for population, stockpiles, construction and armies.
 *
 * @param id            index of this province in {@code World.provinces()}
 * @param name          generated display name
 * @param tiles         indices of its tiles, ascending
 * @param centerTile    the tile nearest its centroid
 * @param stats         derived figures (fertility, resources, terrain costs)
 * @param landNeighbors ids of provinces that share a tile edge, ascending
 * @param seaNeighbors  ids of provinces reachable across a short stretch of sea (not land neighbours), ascending
 */
public record Province(
        int id,
        String name,
        List<Integer> tiles,
        int centerTile,
        ProvinceStats stats,
        List<Integer> landNeighbors,
        List<Integer> seaNeighbors) {

    public Province {
        tiles = List.copyOf(tiles);
        landNeighbors = List.copyOf(landNeighbors);
        seaNeighbors = List.copyOf(seaNeighbors);
    }
}
```

**`core/src/main/java/worldsim/world/gen/ProvinceLayout.java`**

```java
package worldsim.world.gen;

import java.util.List;
import worldsim.world.Province;

/** Result of province generation: the owning province of every tile (-1 for ocean) and the provinces. */
public record ProvinceLayout(int[] provinceOfTile, List<Province> provinces) {}
```

**`core/src/main/java/worldsim/world/gen/ProvinceGenerator.java`**

```java
package worldsim.world.gen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import java.util.TreeSet;
import worldsim.world.HexGrid;
import worldsim.world.Province;
import worldsim.world.ProvinceStats;
import worldsim.world.ResourceDeposit;
import worldsim.world.Terrain;

/**
 * Splits the land into contiguous provinces. Seed tiles are spread out by "best candidate"
 * sampling, then every province grows outward over land in lock-step, so provinces never straddle
 * water. Each landmass is guaranteed at least one province.
 */
public final class ProvinceGenerator {

    static final int SEED_CANDIDATES = 12;
    static final int MIN_TILES_PER_PROVINCE = 4;
    /** Provinces whose coasts are at most this many tiles apart are linked by sea. */
    static final int SEA_LINK_DISTANCE = 8;

    private ProvinceGenerator() {}

    public static ProvinceLayout generate(
            WorldGenConfig config, HexGrid grid, Terrain[] terrain, ResourceDeposit[] deposits) {
        SplittableRandom rng = RngStreams.stream(config.seed(), "provinces");
        int[] landTiles = landTiles(terrain);
        if (landTiles.length == 0) {
            throw new IllegalArgumentException("the world has no land to divide into provinces");
        }

        List<Integer> seeds = chooseSeeds(config, grid, landTiles, rng);
        addSeedsForUnclaimedLandmasses(grid, terrain, seeds);
        int[] provinceOfTile = growProvinces(grid, terrain, seeds);

        int provinceCount = seeds.size();
        List<List<Integer>> tilesByProvince = new ArrayList<>();
        for (int p = 0; p < provinceCount; p++) {
            tilesByProvince.add(new ArrayList<>());
        }
        for (int tile = 0; tile < provinceOfTile.length; tile++) {
            if (provinceOfTile[tile] >= 0) {
                tilesByProvince.get(provinceOfTile[tile]).add(tile);
            }
        }

        List<TreeSet<Integer>> landNeighbors = landNeighbors(grid, provinceOfTile, provinceCount);
        List<TreeSet<Integer>> seaNeighbors = seaNeighbors(grid, terrain, tilesByProvince, landNeighbors);

        NameGenerator names = new NameGenerator(RngStreams.stream(config.seed(), "province-names"));
        List<Province> provinces = new ArrayList<>();
        for (int p = 0; p < provinceCount; p++) {
            List<Integer> tiles = tilesByProvince.get(p);
            provinces.add(new Province(
                    p,
                    names.next(),
                    tiles,
                    centerTile(grid, tiles),
                    ProvinceStats.compute(tiles, terrain, deposits),
                    new ArrayList<>(landNeighbors.get(p)),
                    new ArrayList<>(seaNeighbors.get(p))));
        }
        return new ProvinceLayout(provinceOfTile, provinces);
    }

    private static int[] landTiles(Terrain[] terrain) {
        return java.util.stream.IntStream.range(0, terrain.length)
                .filter(i -> terrain[i].isLand())
                .toArray();
    }

    /** Best-candidate sampling: each new seed is the farthest of a few random land tiles from existing seeds. */
    private static List<Integer> chooseSeeds(
            WorldGenConfig config, HexGrid grid, int[] landTiles, SplittableRandom rng) {
        int target = Math.max(1, Math.min(config.provinceCount(), landTiles.length / MIN_TILES_PER_PROVINCE));
        int[] nearestSeed = new int[grid.size()];
        Arrays.fill(nearestSeed, Integer.MAX_VALUE);
        List<Integer> seeds = new ArrayList<>();
        addSeed(grid, landTiles, nearestSeed, seeds, landTiles[rng.nextInt(landTiles.length)]);
        while (seeds.size() < target) {
            int best = -1;
            int bestDistance = 0;
            for (int c = 0; c < SEED_CANDIDATES; c++) {
                int candidate = landTiles[rng.nextInt(landTiles.length)];
                if (nearestSeed[candidate] > bestDistance) {
                    bestDistance = nearestSeed[candidate];
                    best = candidate;
                }
            }
            if (best >= 0) {
                addSeed(grid, landTiles, nearestSeed, seeds, best);
            }
        }
        return seeds;
    }

    private static void addSeed(HexGrid grid, int[] landTiles, int[] nearestSeed, List<Integer> seeds, int seed) {
        seeds.add(seed);
        for (int tile : landTiles) {
            nearestSeed[tile] = Math.min(nearestSeed[tile], grid.distance(tile, seed));
        }
    }

    /** Any landmass that received no seed gets one, so every land tile ends up in a province. */
    private static void addSeedsForUnclaimedLandmasses(HexGrid grid, Terrain[] terrain, List<Integer> seeds) {
        boolean[] hasSeed = new boolean[grid.size()];
        for (int seed : seeds) {
            hasSeed[seed] = true;
        }
        boolean[] visited = new boolean[grid.size()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        List<Integer> members = new ArrayList<>();
        for (int start = 0; start < grid.size(); start++) {
            if (!terrain[start].isLand() || visited[start]) {
                continue;
            }
            members.clear();
            boolean seeded = false;
            visited[start] = true;
            queue.add(start);
            while (!queue.isEmpty()) {
                int tile = queue.poll();
                members.add(tile);
                seeded |= hasSeed[tile];
                for (int neighbor : grid.neighbors(tile)) {
                    if (terrain[neighbor].isLand() && !visited[neighbor]) {
                        visited[neighbor] = true;
                        queue.add(neighbor);
                    }
                }
            }
            if (!seeded) {
                seeds.add(start); // the lowest-index tile of the landmass
            }
        }
    }

    /** Multi-source breadth-first growth: provinces claim land one ring at a time, in seed order. */
    private static int[] growProvinces(HexGrid grid, Terrain[] terrain, List<Integer> seeds) {
        int[] provinceOfTile = new int[grid.size()];
        Arrays.fill(provinceOfTile, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int p = 0; p < seeds.size(); p++) {
            provinceOfTile[seeds.get(p)] = p;
            queue.add(seeds.get(p));
        }
        while (!queue.isEmpty()) {
            int tile = queue.poll();
            for (int neighbor : grid.neighbors(tile)) {
                if (terrain[neighbor].isLand() && provinceOfTile[neighbor] < 0) {
                    provinceOfTile[neighbor] = provinceOfTile[tile];
                    queue.add(neighbor);
                }
            }
        }
        return provinceOfTile;
    }

    private static List<TreeSet<Integer>> landNeighbors(HexGrid grid, int[] provinceOfTile, int provinceCount) {
        List<TreeSet<Integer>> result = new ArrayList<>();
        for (int p = 0; p < provinceCount; p++) {
            result.add(new TreeSet<>());
        }
        for (int tile = 0; tile < provinceOfTile.length; tile++) {
            int province = provinceOfTile[tile];
            if (province < 0) {
                continue;
            }
            for (int neighbor : grid.neighbors(tile)) {
                int other = provinceOfTile[neighbor];
                if (other >= 0 && other != province) {
                    result.get(province).add(other);
                }
            }
        }
        return result;
    }

    private static List<TreeSet<Integer>> seaNeighbors(
            HexGrid grid, Terrain[] terrain, List<List<Integer>> tilesByProvince, List<TreeSet<Integer>> landNeighbors) {
        int provinceCount = tilesByProvince.size();
        List<List<Integer>> coastal = new ArrayList<>();
        for (List<Integer> tiles : tilesByProvince) {
            List<Integer> shore = new ArrayList<>();
            for (int tile : tiles) {
                for (int neighbor : grid.neighbors(tile)) {
                    if (terrain[neighbor] == Terrain.OCEAN) {
                        shore.add(tile);
                        break;
                    }
                }
            }
            coastal.add(shore);
        }
        List<TreeSet<Integer>> result = new ArrayList<>();
        for (int p = 0; p < provinceCount; p++) {
            result.add(new TreeSet<>());
        }
        for (int a = 0; a < provinceCount; a++) {
            for (int b = a + 1; b < provinceCount; b++) {
                if (landNeighbors.get(a).contains(b) || !shoresWithin(grid, coastal.get(a), coastal.get(b))) {
                    continue;
                }
                result.get(a).add(b);
                result.get(b).add(a);
            }
        }
        return result;
    }

    private static boolean shoresWithin(HexGrid grid, List<Integer> shoreA, List<Integer> shoreB) {
        for (int tileA : shoreA) {
            for (int tileB : shoreB) {
                if (grid.distance(tileA, tileB) <= SEA_LINK_DISTANCE) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The province tile nearest to the province's centroid (lowest index wins ties). */
    private static int centerTile(HexGrid grid, List<Integer> tiles) {
        double sumX = 0;
        double sumY = 0;
        for (int tile : tiles) {
            sumX += grid.centerX(tile);
            sumY += grid.centerY(tile);
        }
        double cx = sumX / tiles.size();
        double cy = sumY / tiles.size();
        int best = tiles.get(0);
        double bestDistance = Double.MAX_VALUE;
        for (int tile : tiles) {
            double dx = grid.centerX(tile) - cx;
            double dy = grid.centerY(tile) - cy;
            double distance = dx * dx + dy * dy;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = tile;
            }
        }
        return best;
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.ProvinceGeneratorTest'`

Expected: `BUILD SUCCESSFUL`; 8 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add province generation with adjacency and sea links"
```

---

### Task 9: Starting settlements

**Files:**
- Create: `core/src/main/java/worldsim/world/SettlementKind.java`, `core/src/main/java/worldsim/world/Settlement.java`, `core/src/main/java/worldsim/world/gen/StartPlacer.java`
- Test: `core/src/test/java/worldsim/world/gen/StartPlacerTest.java`

**Interfaces:**
- Consumes: `Province`, `ProvinceStats`, `ProvinceLayout`, `ProvinceGenerator.generate`, `ResourcePlacer.place`, `Terrain`, `ResourceType`, `HexGrid`, `WorldGenConfig`, `NameGenerator`, `RngStreams`; test helper `GenFixture`.
- Produces:
  - `enum SettlementKind { FOUNDING, VILLAGE }`.
  - `record Settlement(int id, String name, SettlementKind kind, int provinceId, int homeTile)`; founders get ids `0..foundingNations-1`, villages follow.
  - `StartPlacer.place(WorldGenConfig, HexGrid, Terrain[], ResourceDeposit[], List<Province>)` returns `List<Settlement>`; throws `IllegalArgumentException` containing `founding nations` when the world has too few usable provinces. Package-private constants `BASIC_MIN_FERTILE_TILES = 5`, `BASIC_MIN_TIMBER_TILES = 3`, `MIN_VILLAGE_DISTANCE_FROM_FOUNDER = 8`.

- [ ] **Step 1: Write the failing test**

**`core/src/test/java/worldsim/world/gen/StartPlacerTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import worldsim.world.Province;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.Terrain;

class StartPlacerTest {

    private record Placement(GenFixture fixture, List<Province> provinces, List<Settlement> settlements) {}

    private static Placement place(WorldGenConfig config) {
        GenFixture fixture = GenFixture.of(config);
        ResourceDeposit[] deposits = ResourcePlacer.place(config, fixture.grid, fixture.terrain);
        ProvinceLayout layout = ProvinceGenerator.generate(config, fixture.grid, fixture.terrain, deposits);
        List<Settlement> settlements =
                StartPlacer.place(config, fixture.grid, fixture.terrain, deposits, layout.provinces());
        return new Placement(fixture, layout.provinces(), settlements);
    }

    private static List<Settlement> ofKind(Placement placement, SettlementKind kind) {
        return placement.settlements().stream().filter(s -> s.kind() == kind).toList();
    }

    @Test
    void placesTheRequestedNumberOfFoundersAndVillages() {
        for (long seed = 1; seed <= 5; seed++) {
            Placement placement = place(WorldGenConfig.defaults(seed));
            assertThat(ofKind(placement, SettlementKind.FOUNDING)).hasSize(8);
            assertThat(ofKind(placement, SettlementKind.VILLAGE)).hasSize(30);
            for (int i = 0; i < placement.settlements().size(); i++) {
                assertThat(placement.settlements().get(i).id()).isEqualTo(i);
            }
            assertThat(placement.settlements().subList(0, 8)).allMatch(s -> s.kind() == SettlementKind.FOUNDING);
        }
    }

    @Test
    void everySettlementHasItsOwnProvinceAndStartsOnPlains() {
        Placement placement = place(WorldGenConfig.defaults(1));
        Set<Integer> provinces = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (Settlement settlement : placement.settlements()) {
            assertThat(provinces.add(settlement.provinceId())).as("one settlement per province").isTrue();
            assertThat(names.add(settlement.name())).isTrue();
            assertThat(placement.provinces().get(settlement.provinceId()).tiles()).contains(settlement.homeTile());
            assertThat(placement.fixture().terrain[settlement.homeTile()]).isEqualTo(Terrain.PLAINS);
        }
    }

    @Test
    void foundersAreFarApartAndWellEndowed() {
        for (long seed = 1; seed <= 5; seed++) {
            Placement placement = place(WorldGenConfig.defaults(seed));
            List<Settlement> founders = ofKind(placement, SettlementKind.FOUNDING);
            for (int i = 0; i < founders.size(); i++) {
                for (int j = i + 1; j < founders.size(); j++) {
                    int distance = placement.fixture().grid.distance(founders.get(i).homeTile(), founders.get(j).homeTile());
                    assertThat(distance).as("seed %d founders %d and %d", seed, i, j).isGreaterThanOrEqualTo(15);
                }
                var stats = placement.provinces().get(founders.get(i).provinceId()).stats();
                assertThat(stats.tiles(ResourceType.FERTILE_SOIL)).isGreaterThanOrEqualTo(StartPlacer.BASIC_MIN_FERTILE_TILES);
                assertThat(stats.tiles(ResourceType.TIMBER)).isGreaterThanOrEqualTo(StartPlacer.BASIC_MIN_TIMBER_TILES);
            }
        }
    }

    @Test
    void villagesKeepTheirDistanceFromFounders() {
        Placement placement = place(WorldGenConfig.defaults(2));
        for (Settlement village : ofKind(placement, SettlementKind.VILLAGE)) {
            for (Settlement founder : ofKind(placement, SettlementKind.FOUNDING)) {
                assertThat(placement.fixture().grid.distance(village.homeTile(), founder.homeTile()))
                        .isGreaterThanOrEqualTo(StartPlacer.MIN_VILLAGE_DISTANCE_FROM_FOUNDER);
            }
        }
    }

    @Test
    void zeroVillagesIsAllowed() {
        Placement placement = place(new WorldGenConfig(3, 200, 120, 0.40, 120, 8, 0));
        assertThat(placement.settlements()).hasSize(8);
    }

    @Test
    void failsClearlyWhenTheWorldHasNoRoomForTheFounders() {
        WorldGenConfig crowded = new WorldGenConfig(1, 40, 24, 0.30, 1000, 1000, 0);
        assertThatThrownBy(() -> place(crowded))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("founding nations");
    }

    @Test
    void sameConfigGivesSameSettlements() {
        assertThat(place(WorldGenConfig.defaults(4)).settlements())
                .isEqualTo(place(WorldGenConfig.defaults(4)).settlements());
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.StartPlacerTest'`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Settlement`, `SettlementKind` and `StartPlacer`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/world/SettlementKind.java`**

```java
package worldsim.world;

public enum SettlementKind {
    /** The start of a ruled nation: the player or an AI rival. */
    FOUNDING,
    /** An independent village that can later join a nation peacefully or be conquered. */
    VILLAGE
}
```

**`core/src/main/java/worldsim/world/Settlement.java`**

```java
package worldsim.world;

/**
 * Where a founding nation or neutral village starts.
 *
 * @param id         0..foundingNations-1 for founding nations, then villages
 * @param name       generated display name
 * @param kind       founding nation or village
 * @param provinceId the province it starts in (at most one settlement per province)
 * @param homeTile   index of the plains tile where its first buildings go
 */
public record Settlement(int id, String name, SettlementKind kind, int provinceId, int homeTile) {}
```

**`core/src/main/java/worldsim/world/gen/StartPlacer.java`**

```java
package worldsim.world.gen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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

    /** A "strong" start has farmland, wood, stone and at least one ore tile (ore feeds the tool chain). */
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
     * basic starts, else any province with a home tile. Spacing, not score, picks among them.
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
            if (stats.tiles(ResourceType.FERTILE_SOIL) >= BASIC_MIN_FERTILE_TILES
                    && stats.tiles(ResourceType.TIMBER) >= BASIC_MIN_TIMBER_TILES) {
                basic.add(province.id());
                if (stats.tiles(ResourceType.FERTILE_SOIL) >= STRONG_MIN_FERTILE_TILES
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

- [ ] **Step 4: Run the test to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test --tests 'worldsim.world.gen.StartPlacerTest'`

Expected: `BUILD SUCCESSFUL`; 7 tests `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add founding nation and village placement"
```

---

### Task 10: The assembled World and WorldGenerator

**Files:**
- Create: `core/src/main/java/worldsim/world/Tile.java`, `core/src/main/java/worldsim/world/World.java`, `core/src/main/java/worldsim/world/gen/WorldGenerator.java`
- Test: `core/src/test/java/worldsim/world/WorldTest.java`, `core/src/test/java/worldsim/world/gen/WorldGeneratorTest.java`

**Interfaces:**
- Consumes: every stage from Tasks 4 to 9, plus `HexCoord`, `HexGrid`.
- Produces:
  - `record Tile(HexCoord coord, Terrain terrain, ResourceDeposit deposit, int provinceId)` (`deposit` may be null; `provinceId` is `-1` for ocean).
  - `World(long seed, HexGrid grid, Tile[] tiles, List<Province> provinces, List<Settlement> settlements)` with `seed()`, `grid()`, `tileCount()`, `Tile tile(int index)`, `Tile tile(HexCoord)`, `List<Province> provinces()`, `Province province(int id)`, `List<Settlement> settlements()`, `Optional<Settlement> settlementIn(int provinceId)`, `long fingerprint()`. Immutable; the constructor rejects a tile array whose length differs from `grid.size()`.
  - `WorldGenerator.generate(WorldGenConfig)` returns a `World`.

- [ ] **Step 1: Write the failing tests**

**`core/src/test/java/worldsim/world/WorldTest.java`**

```java
package worldsim.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class WorldTest {

    @Test
    void rejectsATileArrayThatDoesNotMatchTheGrid() {
        assertThatThrownBy(() -> new World(1, new HexGrid(20, 20), new Tile[5], List.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("400");
    }

    @Test
    void depositsRejectNegativeAmounts() {
        assertThatThrownBy(() -> new ResourceDeposit(ResourceType.STONE, -1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new ResourceDeposit(ResourceType.TIMBER, 10, 0.5).isRenewable()).isTrue();
        assertThat(new ResourceDeposit(ResourceType.STONE, 10, 0).isRenewable()).isFalse();
    }
}
```

**`core/src/test/java/worldsim/world/gen/WorldGeneratorTest.java`**

```java
package worldsim.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import worldsim.world.Province;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.Terrain;
import worldsim.world.Tile;
import worldsim.world.World;

class WorldGeneratorTest {

    @Test
    void sameConfigGivesTheSameWorld() {
        World first = WorldGenerator.generate(WorldGenConfig.defaults(42));
        World second = WorldGenerator.generate(WorldGenConfig.defaults(42));
        assertThat(second.fingerprint()).isEqualTo(first.fingerprint());
    }

    @Test
    void differentSeedsGiveDifferentWorlds() {
        assertThat(WorldGenerator.generate(WorldGenConfig.defaults(1)).fingerprint())
                .isNotEqualTo(WorldGenerator.generate(WorldGenConfig.defaults(2)).fingerprint());
    }

    @Test
    void tilesAndProvincesAgreeWithEachOther() {
        World world = WorldGenerator.generate(WorldGenConfig.defaults(7));
        for (int i = 0; i < world.tileCount(); i++) {
            Tile tile = world.tile(i);
            assertThat(world.grid().index(tile.coord())).isEqualTo(i);
            if (tile.terrain().isLand()) {
                assertThat(tile.provinceId()).isBetween(0, world.provinces().size() - 1);
                assertThat(world.province(tile.provinceId()).tiles()).contains(i);
            } else {
                assertThat(tile.provinceId()).isEqualTo(-1);
                assertThat(tile.deposit()).isNull();
            }
        }
        int claimed = world.provinces().stream().mapToInt(p -> p.tiles().size()).sum();
        long land = java.util.stream.IntStream.range(0, world.tileCount())
                .filter(i -> world.tile(i).terrain().isLand())
                .count();
        assertThat(claimed).isEqualTo((int) land);
    }

    @Test
    void worldHasEveryTerrainAndEveryResource() {
        World world = WorldGenerator.generate(WorldGenConfig.defaults(7));
        Set<Terrain> terrains = EnumSet.noneOf(Terrain.class);
        Set<ResourceType> resources = EnumSet.noneOf(ResourceType.class);
        for (int i = 0; i < world.tileCount(); i++) {
            terrains.add(world.tile(i).terrain());
            if (world.tile(i).deposit() != null) {
                resources.add(world.tile(i).deposit().type());
            }
        }
        assertThat(terrains).containsExactlyInAnyOrder(Terrain.values());
        assertThat(resources).containsExactlyInAnyOrder(ResourceType.values());
    }

    @Test
    void defaultWorldMatchesTheSpecNumbers() {
        World world = WorldGenerator.generate(WorldGenConfig.defaults(7));
        long land = java.util.stream.IntStream.range(0, world.tileCount())
                .filter(i -> world.tile(i).terrain().isLand())
                .count();
        assertThat(land / (double) world.tileCount()).isCloseTo(0.40, within(0.02));
        assertThat(world.provinces().size()).isBetween(120, 130);
        assertThat(world.settlements()).hasSize(38);
    }

    @Test
    void settlementLookupFindsTheSettlementOfAProvince() {
        World world = WorldGenerator.generate(WorldGenConfig.defaults(7));
        Settlement first = world.settlements().get(0);
        assertThat(world.settlementIn(first.provinceId())).contains(first);
        Province empty = world.provinces().stream()
                .filter(p -> world.settlementIn(p.id()).isEmpty())
                .findFirst()
                .orElseThrow();
        assertThat(world.settlementIn(empty.id())).isEmpty();
    }

    @Test
    void generatedWorldCannotBeModified() {
        World world = WorldGenerator.generate(WorldGenConfig.defaults(7));
        assertThatThrownBy(() -> world.provinces().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> world.settlements().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test`

Expected: FAIL at `:core:compileTestJava` with `cannot find symbol` for `Tile`, `World` and `WorldGenerator`.

- [ ] **Step 3: Implement**

**`core/src/main/java/worldsim/world/Tile.java`**

```java
package worldsim.world;

/**
 * One map tile.
 *
 * @param coord      where it is
 * @param terrain    what it is made of
 * @param deposit    the resource on it, or null
 * @param provinceId owning province, or -1 for ocean
 */
public record Tile(HexCoord coord, Terrain terrain, ResourceDeposit deposit, int provinceId) {}
```

**`core/src/main/java/worldsim/world/World.java`**

```java
package worldsim.world;

import java.util.List;
import java.util.Optional;

/** A generated world: tiles, provinces and starting settlements. Read-only after generation. */
public final class World {

    private final long seed;
    private final HexGrid grid;
    private final Tile[] tiles;
    private final List<Province> provinces;
    private final List<Settlement> settlements;

    public World(long seed, HexGrid grid, Tile[] tiles, List<Province> provinces, List<Settlement> settlements) {
        if (tiles.length != grid.size()) {
            throw new IllegalArgumentException("expected " + grid.size() + " tiles but got " + tiles.length);
        }
        this.seed = seed;
        this.grid = grid;
        this.tiles = tiles.clone();
        this.provinces = List.copyOf(provinces);
        this.settlements = List.copyOf(settlements);
    }

    public long seed() {
        return seed;
    }

    public HexGrid grid() {
        return grid;
    }

    public int tileCount() {
        return tiles.length;
    }

    public Tile tile(int index) {
        return tiles[index];
    }

    public Tile tile(HexCoord coord) {
        return tiles[grid.index(coord)];
    }

    public List<Province> provinces() {
        return provinces;
    }

    public Province province(int id) {
        return provinces.get(id);
    }

    public List<Settlement> settlements() {
        return settlements;
    }

    public Optional<Settlement> settlementIn(int provinceId) {
        return settlements.stream().filter(s -> s.provinceId() == provinceId).findFirst();
    }

    /**
     * A 64-bit digest of everything generated (terrain, deposits, provinces, settlements). Equal
     * worlds have equal fingerprints, which makes determinism easy to test.
     */
    public long fingerprint() {
        long h = 0xcbf29ce484222325L;
        h = mixIn(h, seed);
        h = mixIn(h, grid.width());
        h = mixIn(h, grid.height());
        for (Tile tile : tiles) {
            h = mixIn(h, tile.terrain().ordinal());
            h = mixIn(h, tile.provinceId());
            ResourceDeposit deposit = tile.deposit();
            h = mixIn(h, deposit == null ? -1 : deposit.type().ordinal());
            h = mixIn(h, deposit == null ? 0 : Double.doubleToLongBits(deposit.amount()));
        }
        for (Province province : provinces) {
            h = mixIn(h, province.name().hashCode());
            h = mixIn(h, province.centerTile());
            for (int neighbor : province.landNeighbors()) {
                h = mixIn(h, neighbor);
            }
            for (int neighbor : province.seaNeighbors()) {
                h = mixIn(h, neighbor);
            }
        }
        for (Settlement settlement : settlements) {
            h = mixIn(h, settlement.name().hashCode());
            h = mixIn(h, settlement.kind().ordinal());
            h = mixIn(h, settlement.provinceId());
            h = mixIn(h, settlement.homeTile());
        }
        return h;
    }

    private static long mixIn(long hash, long value) {
        return (hash ^ value) * 0x100000001b3L;
    }
}
```

**`core/src/main/java/worldsim/world/gen/WorldGenerator.java`**

```java
package worldsim.world.gen;

import java.util.List;
import worldsim.world.HexCoord;
import worldsim.world.HexGrid;
import worldsim.world.ResourceDeposit;
import worldsim.world.Settlement;
import worldsim.world.Terrain;
import worldsim.world.Tile;
import worldsim.world.World;

/** Runs the whole generation pipeline. The same config always produces the same world. */
public final class WorldGenerator {

    private WorldGenerator() {}

    public static World generate(WorldGenConfig config) {
        HexGrid grid = new HexGrid(config.width(), config.height());
        Heightmap heightmap = HeightmapGenerator.generate(config, grid);
        Climate climate = ClimateGenerator.generate(config, grid, heightmap);
        Terrain[] terrain = TerrainClassifier.classify(grid, heightmap, climate);
        ResourceDeposit[] deposits = ResourcePlacer.place(config, grid, terrain);
        ProvinceLayout layout = ProvinceGenerator.generate(config, grid, terrain, deposits);
        List<Settlement> settlements =
                StartPlacer.place(config, grid, terrain, deposits, layout.provinces());

        Tile[] tiles = new Tile[grid.size()];
        for (int i = 0; i < tiles.length; i++) {
            tiles[i] = new Tile(new HexCoord(grid.col(i), grid.row(i)), terrain[i], deposits[i], layout.provinceOfTile()[i]);
        }
        return new World(config.seed(), grid, tiles, layout.provinces(), settlements);
    }
}
```

- [ ] **Step 4: Run the whole `core` suite to verify it passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :core:test`

Expected: `BUILD SUCCESSFUL`; `WorldTest` (2) and `WorldGeneratorTest` (7) `PASSED` together with every earlier test, 67 tests in `core` in total, no failures and no compiler warnings.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add core
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Assemble the World and add the WorldGenerator pipeline"
```

---

### Task 11: ASCII map renderer and statistics report

**Files:**
- Create: `tools/src/main/java/worldsim/tools/AsciiMapRenderer.java`, `tools/src/main/java/worldsim/tools/WorldReport.java`
- Test: `tools/src/test/java/worldsim/tools/AsciiMapRendererTest.java`, `tools/src/test/java/worldsim/tools/WorldReportTest.java`

**Interfaces:**
- Consumes: `World`, `HexGrid`, `Tile`, `Terrain`, `ResourceType`, `ResourceDeposit`, `Province`, `Settlement`, `SettlementKind` and `WorldGenerator.generate` (Tasks 1 to 10).
- Produces:
  - `AsciiMapRenderer.Mode { TERRAIN, PROVINCE, RESOURCE }`; `static String render(World, Mode)` (one line per row, odd rows indented one space; settlement homes marked `1`-`9`/`+` for founders and `v` for villages in TERRAIN and RESOURCE modes); `static String legend(Mode)`.
  - `WorldReport.build(World, long generationMillis)` returns the multi-line statistics report as a `String`. It uses `Locale.ROOT` formatting, so it does not depend on the user's locale.

- [ ] **Step 1: Write the failing tests**

**`tools/src/test/java/worldsim/tools/AsciiMapRendererTest.java`**

```java
package worldsim.tools;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import worldsim.world.ResourceType;
import worldsim.world.SettlementKind;
import worldsim.world.Terrain;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class AsciiMapRendererTest {

    private static final World WORLD = WorldGenerator.generate(new WorldGenConfig(7, 60, 40, 0.40, 10, 2, 3));

    private static long count(String text, char symbol) {
        return text.chars().filter(c -> c == symbol).count();
    }

    private static long tilesWhere(IntPredicate condition) {
        return IntStream.range(0, WORLD.tileCount()).filter(condition).count();
    }

    @Test
    void mapHasOneLinePerRowAndOddRowsAreIndented() {
        for (AsciiMapRenderer.Mode mode : AsciiMapRenderer.Mode.values()) {
            String[] lines = AsciiMapRenderer.render(WORLD, mode).split("\n", -1);
            assertThat(lines).hasSize(40);
            for (int row = 0; row < lines.length; row++) {
                assertThat(lines[row]).hasSize(row % 2 == 0 ? 60 : 61);
            }
        }
    }

    @Test
    void terrainMapShowsTerrainSymbolsAndSettlementMarks() {
        String map = AsciiMapRenderer.render(WORLD, AsciiMapRenderer.Mode.TERRAIN);
        long founders = WORLD.settlements().stream().filter(s -> s.kind() == SettlementKind.FOUNDING).count();
        assertThat(count(map, 'v')).isEqualTo(WORLD.settlements().size() - founders);
        assertThat(count(map, '1')).isEqualTo(1);
        assertThat(count(map, '2')).isEqualTo(1);
        assertThat(count(map, Terrain.OCEAN.symbol()))
                .isEqualTo(tilesWhere(i -> WORLD.tile(i).terrain() == Terrain.OCEAN));
    }

    @Test
    void provinceMapHasNoSettlementMarksAndMarksOceanOnly() {
        String map = AsciiMapRenderer.render(WORLD, AsciiMapRenderer.Mode.PROVINCE);
        assertThat(count(map, 'v')).isZero();
        assertThat(count(map, '~')).isEqualTo(tilesWhere(i -> WORLD.tile(i).provinceId() < 0));
    }

    @Test
    void resourceMapShowsEveryTimberTile() {
        String map = AsciiMapRenderer.render(WORLD, AsciiMapRenderer.Mode.RESOURCE);
        long timber = tilesWhere(i -> WORLD.tile(i).deposit() != null
                && WORLD.tile(i).deposit().type() == ResourceType.TIMBER);
        assertThat(count(map, ResourceType.TIMBER.symbol())).isEqualTo(timber);
    }

    @Test
    void legendsExplainTheSymbols() {
        assertThat(AsciiMapRenderer.legend(AsciiMapRenderer.Mode.TERRAIN)).contains("~ ocean", "^ mountains", "v village");
        assertThat(AsciiMapRenderer.legend(AsciiMapRenderer.Mode.RESOURCE)).contains("T timber", "F fish");
        assertThat(AsciiMapRenderer.legend(AsciiMapRenderer.Mode.PROVINCE)).contains("province id");
    }
}
```

**`tools/src/test/java/worldsim/tools/WorldReportTest.java`**

```java
package worldsim.tools;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class WorldReportTest {

    private static final World WORLD = WorldGenerator.generate(new WorldGenConfig(7, 60, 40, 0.40, 10, 2, 3));

    @Test
    void reportContainsEverySection() {
        String report = WorldReport.build(WORLD, 12);
        assertThat(report)
                .contains("seed 7 | 60x40 tiles | generated in 12 ms")
                .contains("Land", "Terrain", "Resources", "Provinces", "Settlements")
                .contains("OCEAN", "MOUNTAINS", "TIMBER", "FERTILE_SOIL")
                .contains("founding nations: 2")
                .contains("neutral villages: 3");
    }

    @Test
    void reportListsEveryFoundingNationByName() {
        String report = WorldReport.build(WORLD, 0);
        for (Settlement settlement : WORLD.settlements()) {
            if (settlement.kind() == SettlementKind.FOUNDING) {
                assertThat(report).contains(settlement.name());
            }
        }
    }

    @Test
    void reportStatesTheProvinceCount() {
        assertThat(WorldReport.build(WORLD, 0)).contains("count: " + WORLD.provinces().size());
    }

    @Test
    void reportDoesNotDependOnTheDefaultLocale() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.ROOT);
            String inRoot = WorldReport.build(WORLD, 5);
            Locale.setDefault(Locale.GERMANY);
            assertThat(WorldReport.build(WORLD, 5)).isEqualTo(inRoot);
        } finally {
            Locale.setDefault(original);
        }
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :tools:test`

Expected: FAIL at `:tools:compileTestJava` with `cannot find symbol` for `AsciiMapRenderer` and `WorldReport`.

- [ ] **Step 3: Implement**

**`tools/src/main/java/worldsim/tools/AsciiMapRenderer.java`**

```java
package worldsim.tools;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;
import worldsim.world.HexGrid;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.Terrain;
import worldsim.world.Tile;
import worldsim.world.World;

/**
 * Draws a world as text, one character per tile. Odd rows are indented by one space so the hex
 * stagger is visible. Terrain and resource maps mark settlement homes: 1-9 for founding nations
 * (in id order, '+' beyond the ninth) and 'v' for villages.
 */
public final class AsciiMapRenderer {

    public enum Mode {
        TERRAIN,
        PROVINCE,
        RESOURCE
    }

    private static final String PROVINCE_SYMBOLS =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final char VILLAGE_SYMBOL = 'v';
    private static final char MANY_NATIONS_SYMBOL = '+';
    private static final char NO_RESOURCE_SYMBOL = '.';

    private AsciiMapRenderer() {}

    public static String render(World world, Mode mode) {
        HexGrid grid = world.grid();
        char[] marks = new char[grid.size()];
        if (mode != Mode.PROVINCE) {
            for (Settlement settlement : world.settlements()) {
                marks[settlement.homeTile()] =
                        settlement.kind() == SettlementKind.FOUNDING ? nationSymbol(settlement.id()) : VILLAGE_SYMBOL;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int row = 0; row < grid.height(); row++) {
            if (row > 0) {
                out.append('\n');
            }
            if ((row & 1) == 1) {
                out.append(' ');
            }
            for (int col = 0; col < grid.width(); col++) {
                int index = grid.index(col, row);
                out.append(marks[index] != 0 ? marks[index] : symbol(world.tile(index), mode));
            }
        }
        return out.toString();
    }

    /** One line explaining the symbols used by {@link #render}. */
    public static String legend(Mode mode) {
        String marks = "  1-9 founding nation home  v village";
        return switch (mode) {
            case TERRAIN -> Arrays.stream(Terrain.values())
                            .map(t -> t.symbol() + " " + t.name().toLowerCase(Locale.ROOT))
                            .collect(Collectors.joining("  "))
                    + marks;
            case PROVINCE -> "0-9 A-Z a-z province id (repeats every 62)  ~ ocean";
            case RESOURCE -> Arrays.stream(ResourceType.values())
                            .map(r -> r.symbol() + " " + r.name().toLowerCase(Locale.ROOT))
                            .collect(Collectors.joining("  "))
                    + "  " + NO_RESOURCE_SYMBOL + " none  " + Terrain.OCEAN.symbol() + " ocean" + marks;
        };
    }

    private static char symbol(Tile tile, Mode mode) {
        return switch (mode) {
            case TERRAIN -> tile.terrain().symbol();
            case PROVINCE -> tile.provinceId() < 0
                    ? Terrain.OCEAN.symbol()
                    : PROVINCE_SYMBOLS.charAt(tile.provinceId() % PROVINCE_SYMBOLS.length());
            case RESOURCE -> {
                ResourceDeposit deposit = tile.deposit();
                if (deposit != null) {
                    yield deposit.type().symbol();
                }
                yield tile.terrain().isLand() ? NO_RESOURCE_SYMBOL : Terrain.OCEAN.symbol();
            }
        };
    }

    private static char nationSymbol(int id) {
        return id < 9 ? (char) ('1' + id) : MANY_NATIONS_SYMBOL;
    }
}
```

**`tools/src/main/java/worldsim/tools/WorldReport.java`**

```java
package worldsim.tools;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import worldsim.world.HexGrid;
import worldsim.world.Province;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.Terrain;
import worldsim.world.World;

/** Builds the human-readable statistics summary printed by the headless runner. */
public final class WorldReport {

    private WorldReport() {}

    public static String build(World world, long generationMillis) {
        HexGrid grid = world.grid();
        StringBuilder out = new StringBuilder();
        line(out, "WorldSim world report");
        line(out, "  seed %d | %dx%d tiles | generated in %d ms", world.seed(), grid.width(), grid.height(), generationMillis);

        Map<Terrain, Integer> terrainTiles = new EnumMap<>(Terrain.class);
        Map<ResourceType, Integer> resourceTiles = new EnumMap<>(ResourceType.class);
        Map<ResourceType, Double> resourceAmounts = new EnumMap<>(ResourceType.class);
        for (int i = 0; i < world.tileCount(); i++) {
            terrainTiles.merge(world.tile(i).terrain(), 1, Integer::sum);
            ResourceDeposit deposit = world.tile(i).deposit();
            if (deposit != null) {
                resourceTiles.merge(deposit.type(), 1, Integer::sum);
                resourceAmounts.merge(deposit.type(), deposit.amount(), Double::sum);
            }
        }

        int land = world.tileCount() - terrainTiles.getOrDefault(Terrain.OCEAN, 0);
        List<Integer> landmasses = landmassSizes(world);
        line(out, "");
        line(out, "Land");
        line(out, "  land tiles: %,d of %,d (%.1f%%) | landmasses: %d (largest %,d tiles)",
                land, world.tileCount(), 100.0 * land / world.tileCount(), landmasses.size(),
                landmasses.isEmpty() ? 0 : landmasses.get(0));

        line(out, "");
        line(out, "Terrain");
        for (Terrain terrain : Terrain.values()) {
            int tiles = terrainTiles.getOrDefault(terrain, 0);
            line(out, "  %-10s %,7d  %5.1f%%", terrain, tiles, 100.0 * tiles / world.tileCount());
        }

        line(out, "");
        line(out, "Resources (farmland total is summed soil quality, 0.5-1.0 per tile)");
        for (ResourceType type : ResourceType.values()) {
            line(out, "  %-13s %,6d tiles  %,12.0f total",
                    type, resourceTiles.getOrDefault(type, 0), resourceAmounts.getOrDefault(type, 0.0));
        }

        appendProvinces(out, world);
        appendSettlements(out, world);
        return out.toString();
    }

    private static void appendProvinces(StringBuilder out, World world) {
        List<Province> provinces = world.provinces();
        int smallest = Integer.MAX_VALUE;
        int largest = 0;
        int total = 0;
        int landLinks = 0;
        int seaLinks = 0;
        int unlinked = 0;
        for (Province province : provinces) {
            int size = province.tiles().size();
            smallest = Math.min(smallest, size);
            largest = Math.max(largest, size);
            total += size;
            landLinks += province.landNeighbors().size();
            seaLinks += province.seaNeighbors().size();
            if (province.landNeighbors().isEmpty() && province.seaNeighbors().isEmpty()) {
                unlinked++;
            }
        }
        line(out, "");
        line(out, "Provinces");
        line(out, "  count: %d | tiles per province: min %d, avg %.1f, max %d",
                provinces.size(), provinces.isEmpty() ? 0 : smallest, provinces.isEmpty() ? 0.0 : (double) total / provinces.size(), largest);
        line(out, "  land links: %d | sea links: %d | provinces with no links: %d", landLinks / 2, seaLinks / 2, unlinked);
    }

    private static void appendSettlements(StringBuilder out, World world) {
        HexGrid grid = world.grid();
        List<Settlement> founders = new ArrayList<>();
        List<Settlement> villages = new ArrayList<>();
        for (Settlement settlement : world.settlements()) {
            (settlement.kind() == SettlementKind.FOUNDING ? founders : villages).add(settlement);
        }

        int nearestPair = Integer.MAX_VALUE;
        for (int i = 0; i < founders.size(); i++) {
            for (int j = i + 1; j < founders.size(); j++) {
                nearestPair = Math.min(nearestPair, grid.distance(founders.get(i).homeTile(), founders.get(j).homeTile()));
            }
        }
        line(out, "");
        line(out, "Settlements");
        line(out, "  founding nations: %d | nearest pair: %s", founders.size(),
                nearestPair == Integer.MAX_VALUE ? "n/a" : nearestPair + " tiles apart");
        for (Settlement founder : founders) {
            Province province = world.province(founder.provinceId());
            line(out, "  %2d. %-14s in %-14s home (%d,%d)  fertility %.2f  timber %d  stone %d  ore %d  clay %d  fish %d",
                    founder.id() + 1, founder.name(), province.name(),
                    grid.col(founder.homeTile()), grid.row(founder.homeTile()),
                    province.stats().fertility(),
                    province.stats().tiles(ResourceType.TIMBER), province.stats().tiles(ResourceType.STONE),
                    province.stats().tiles(ResourceType.ORE), province.stats().tiles(ResourceType.CLAY),
                    province.stats().tiles(ResourceType.FISH));
        }

        int nearestVillage = Integer.MAX_VALUE;
        for (Settlement village : villages) {
            for (Settlement founder : founders) {
                nearestVillage = Math.min(nearestVillage, grid.distance(village.homeTile(), founder.homeTile()));
            }
        }
        line(out, "  neutral villages: %d | nearest to a founding nation: %s", villages.size(),
                nearestVillage == Integer.MAX_VALUE ? "n/a" : nearestVillage + " tiles");
    }

    /** Sizes of all connected land masses, largest first. */
    private static List<Integer> landmassSizes(World world) {
        HexGrid grid = world.grid();
        boolean[] visited = new boolean[grid.size()];
        List<Integer> sizes = new ArrayList<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int start = 0; start < grid.size(); start++) {
            if (!world.tile(start).terrain().isLand() || visited[start]) {
                continue;
            }
            int size = 0;
            visited[start] = true;
            queue.add(start);
            while (!queue.isEmpty()) {
                int tile = queue.poll();
                size++;
                for (int neighbor : grid.neighbors(tile)) {
                    if (world.tile(neighbor).terrain().isLand() && !visited[neighbor]) {
                        visited[neighbor] = true;
                        queue.add(neighbor);
                    }
                }
            }
            sizes.add(size);
        }
        sizes.sort(Comparator.reverseOrder());
        return sizes;
    }

    private static void line(StringBuilder out, String format, Object... args) {
        out.append(String.format(Locale.ROOT, format, args)).append('\n');
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :tools:test`

Expected: `BUILD SUCCESSFUL`; `AsciiMapRendererTest` (5) and `WorldReportTest` (4) `PASSED`.

- [ ] **Step 5: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add tools
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add ASCII map renderer and world statistics report"
```

---

### Task 12: Command-line runner, README and final verification

**Files:**
- Create: `tools/src/main/java/worldsim/tools/CliOptions.java`, `tools/src/main/java/worldsim/tools/WorldGenMain.java`, `README.md`
- Test: `tools/src/test/java/worldsim/tools/CliOptionsTest.java`

**Interfaces:**
- Consumes: `WorldGenConfig`, `WorldGenerator`, `World`, `AsciiMapRenderer`, `WorldReport`.
- Produces:
  - `record CliOptions(WorldGenConfig config, AsciiMapRenderer.Mode mapMode, boolean help)` with `static CliOptions parse(String[] args)` (throws `IllegalArgumentException` with a readable message) and `static String usage()`. Options: `--seed`, `--width`, `--height`, `--land`, `--provinces`, `--nations`, `--villages`, `--map terrain|province|resource`, `--help`.
  - `WorldGenMain.main(String[])`: prints the report, then optionally the legend and map; exit code 2 for bad options, 1 if the world cannot be generated.

- [ ] **Step 1: Write the failing test**

**`tools/src/test/java/worldsim/tools/CliOptionsTest.java`**

```java
package worldsim.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import worldsim.world.gen.WorldGenConfig;

class CliOptionsTest {

    @Test
    void noArgumentsGivesTheDefaultWorldWithSeedOne() {
        CliOptions options = CliOptions.parse(new String[] {});
        assertThat(options.config()).isEqualTo(WorldGenConfig.defaults(1));
        assertThat(options.mapMode()).isNull();
        assertThat(options.help()).isFalse();
    }

    @Test
    void parsesEveryOption() {
        CliOptions options = CliOptions.parse(new String[] {
            "--seed", "99", "--width", "120", "--height", "80", "--land", "0.5",
            "--provinces", "40", "--nations", "4", "--villages", "10", "--map", "Province"
        });
        assertThat(options.config()).isEqualTo(new WorldGenConfig(99, 120, 80, 0.5, 40, 4, 10));
        assertThat(options.mapMode()).isEqualTo(AsciiMapRenderer.Mode.PROVINCE);
    }

    @Test
    void helpShortCircuits() {
        assertThat(CliOptions.parse(new String[] {"--help"}).help()).isTrue();
        assertThat(CliOptions.usage()).contains("--seed", "--map");
    }

    @Test
    void rejectsBadInputWithAReadableMessage() {
        assertThatThrownBy(() -> CliOptions.parse(new String[] {"--bogus"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("unknown option: --bogus");
        assertThatThrownBy(() -> CliOptions.parse(new String[] {"--seed"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("missing value for --seed");
        assertThatThrownBy(() -> CliOptions.parse(new String[] {"--seed", "abc"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("--seed expects a whole number, got 'abc'");
        assertThatThrownBy(() -> CliOptions.parse(new String[] {"--map", "heat"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown map mode 'heat'");
        assertThatThrownBy(() -> CliOptions.parse(new String[] {"--land", "5"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("landRatio");
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim :tools:test --tests 'worldsim.tools.CliOptionsTest'`

Expected: FAIL at `:tools:compileTestJava` with `cannot find symbol` for `CliOptions`.

- [ ] **Step 3: Implement**

**`tools/src/main/java/worldsim/tools/CliOptions.java`**

```java
package worldsim.tools;

import java.util.Locale;
import worldsim.world.gen.WorldGenConfig;

/**
 * Parsed command-line options of the world generator runner.
 *
 * @param config  the world to generate
 * @param mapMode which ASCII map to print after the report, or null for none
 * @param help    true if usage was requested instead of generating a world
 */
public record CliOptions(WorldGenConfig config, AsciiMapRenderer.Mode mapMode, boolean help) {

    public static String usage() {
        return """
                Usage: worldgen [options]
                  --seed <n>        world seed (default 1)
                  --width <n>       map width in tiles (default 200)
                  --height <n>      map height in tiles (default 120)
                  --land <ratio>    share of land, 0.15 to 0.80 (default 0.40)
                  --provinces <n>   target number of provinces (default 120)
                  --nations <n>     founding nations (default 8)
                  --villages <n>    neutral villages (default 30)
                  --map <mode>      also print an ASCII map: terrain, province or resource
                  --help            show this help""";
    }

    /** Parses the arguments; throws {@link IllegalArgumentException} with a readable message if they are invalid. */
    public static CliOptions parse(String[] args) {
        WorldGenConfig defaults = WorldGenConfig.defaults(1);
        long seed = defaults.seed();
        int width = defaults.width();
        int height = defaults.height();
        double land = defaults.landRatio();
        int provinces = defaults.provinceCount();
        int nations = defaults.foundingNations();
        int villages = defaults.villageCount();
        AsciiMapRenderer.Mode mapMode = null;
        boolean help = false;

        for (int i = 0; i < args.length; i++) {
            String option = args[i];
            switch (option) {
                case "--help", "-h" -> help = true;
                case "--seed" -> seed = parseLong(option, valueAfter(args, ++i, option));
                case "--width" -> width = parseInt(option, valueAfter(args, ++i, option));
                case "--height" -> height = parseInt(option, valueAfter(args, ++i, option));
                case "--land" -> land = parseDouble(option, valueAfter(args, ++i, option));
                case "--provinces" -> provinces = parseInt(option, valueAfter(args, ++i, option));
                case "--nations" -> nations = parseInt(option, valueAfter(args, ++i, option));
                case "--villages" -> villages = parseInt(option, valueAfter(args, ++i, option));
                case "--map" -> mapMode = parseMode(valueAfter(args, ++i, option));
                default -> throw new IllegalArgumentException("unknown option: " + option);
            }
        }
        if (help) {
            return new CliOptions(defaults, null, true);
        }
        return new CliOptions(new WorldGenConfig(seed, width, height, land, provinces, nations, villages), mapMode, false);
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

    private static int parseInt(String option, String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " expects a whole number, got '" + text + "'");
        }
    }

    private static double parseDouble(String option, String text) {
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(option + " expects a number, got '" + text + "'");
        }
    }

    private static AsciiMapRenderer.Mode parseMode(String text) {
        try {
            return AsciiMapRenderer.Mode.valueOf(text.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("unknown map mode '" + text + "' (use terrain, province or resource)");
        }
    }
}
```

**`tools/src/main/java/worldsim/tools/WorldGenMain.java`**

```java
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
```

**`README.md`**

````markdown
# WorldSim

A single-player, real-time world simulator written in Java. You lead a small founding group on a
procedurally generated world: every human has needs, buildings need real resources, and unhappy
people can overthrow you. The full design is in
`docs/superpowers/specs/2026-12-30-worldsim-design.md`.

## Status

Milestone M1: project skeleton, world generation and a headless runner. There is no game window yet.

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

## Layout

- `core`: the simulation (pure Java, no libGDX). Currently world generation only.
- `tools`: the headless runner (`worldsim.tools.WorldGenMain`).
````

- [ ] **Step 4: Run the whole build to verify everything passes**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim build`

Expected: `BUILD SUCCESSFUL`. Test counts: `core` 67 and `tools` 13, so 80 tests in total, none failing or skipped, no compiler warnings.

- [ ] **Step 5: Run the runner and read its output**

Run: `/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q --console=plain :tools:run --args="--seed 42 --map terrain"`

Expected, in this order:
1. A report starting `WorldSim world report` and `seed 42 | 200x120 tiles | generated in <N> ms` with `<N>` under 1,000.
2. `land tiles` close to 40% of 24,000, with two or more landmasses.
3. A `Terrain` table where every terrain has a nonzero count, and a `Resources` table where all six resources have nonzero tiles.
4. `count: 120` or a little more under Provinces, and `founding nations: 8` and `neutral villages: 30` under Settlements.
5. A legend line, then a 120-line map: `~` ocean, the digits `1` to `8` marking the founding nations' homes, and `v` marking villages.

Also run the two other maps and eyeball them (provinces should be contiguous patches; resources should match the terrain):

```bash
/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q --console=plain :tools:run --args="--seed 42 --map province"
/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q --console=plain :tools:run --args="--seed 42 --map resource"
```

- [ ] **Step 6: Verify determinism and error handling from the command line**

```bash
/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q --console=plain :tools:run --args="--seed 7 --map terrain" | grep -v 'generated in' > /tmp/worldsim-run-a.txt
/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q --console=plain :tools:run --args="--seed 7 --map terrain" | grep -v 'generated in' > /tmp/worldsim-run-b.txt
diff /tmp/worldsim-run-a.txt /tmp/worldsim-run-b.txt && echo IDENTICAL
/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q --console=plain :tools:run --args="--seed 8" | grep -v 'generated in' | diff - /tmp/worldsim-run-a.txt | head -3
/Users/mullaguri.thanuj/projects/worldsim/gradlew -p /Users/mullaguri.thanuj/projects/worldsim -q --console=plain :tools:run --args="--bogus"
```

Expected: `IDENTICAL`; the seed 8 run differs from seed 7 (diff prints lines); the `--bogus` run prints `error: unknown option: --bogus` followed by the usage text and Gradle reports a failed `:tools:run` (exit code 2). Then `rm /tmp/worldsim-run-a.txt /tmp/worldsim-run-b.txt`.

- [ ] **Step 7: Commit**

```bash
git -C /Users/mullaguri.thanuj/projects/worldsim add tools README.md
git -C /Users/mullaguri.thanuj/projects/worldsim commit -m "Add world generation runner, CLI options and README"
git -C /Users/mullaguri.thanuj/projects/worldsim status --short
git -C /Users/mullaguri.thanuj/projects/worldsim log --oneline
git -C /Users/mullaguri.thanuj/projects/worldsim branch -a
```

Expected: `status` is empty, `log` shows the spec commit, the plan commit and one commit per task, and `branch -a` shows only `* main`.

- [ ] **Step 8: Report**

Hand back a summary that separates what was verified (with the output seen) from anything skipped or pending, and ask whether to create the GitHub repo `mThanuj/worldsim` (do not create it unprompted). M2 (humans, households, needs) gets its own brainstorm-light plan afterwards.
