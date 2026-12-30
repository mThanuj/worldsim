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
