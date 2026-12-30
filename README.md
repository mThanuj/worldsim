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
