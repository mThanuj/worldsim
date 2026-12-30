# WorldSim

A single-player, real-time world simulator written in Java. You lead a small founding group on a
procedurally generated world: every human has needs, buildings need real resources, and unhappy
people can overthrow you. The full design is in
`docs/superpowers/specs/2026-12-30-worldsim-design.md`.

## Status

Milestone M2.1: a desktop viewer (map, camps, time controls, province panel) on top of M2 (humans,
households, needs, happiness and lifecycle for the founding camps) with a hot-reload dev loop.

## Build and test

Requires Java 21. The Gradle wrapper downloads Gradle itself.

```
./gradlew build
```

## Open the viewer

```
./gradlew :desktop:run --args="--seed 42"
```

Controls: drag to pan, scroll to zoom, click a province to open its panel, `1` terrain, `2`
province, `3` resource, `4` happiness map, `Space` pause or resume, `Esc` clear the selection, `F5`
reload `game/src/main/resources/style.properties` (colours and sizes) without restarting. The top
bar shows the date, population and the pause and speed buttons. The viewer saves where you are to
`build/dev/view-state.properties` every two seconds and on exit.

Options: `--seed`, `--resume`, `--state`, `--style`, `--help`.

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
- `game`: the libGDX viewer (map mesh, input, panels, view state). Depends on `core`; `core`
  never depends on it.
- `desktop`: the LWJGL3 launcher (`worldsim.desktop.Main`) and the hot-reload launcher
  (`worldsim.desktop.DevLauncher`).
- `tools`: headless runners (`worldsim.tools.WorldGenMain` and `worldsim.tools.SimMain`).
