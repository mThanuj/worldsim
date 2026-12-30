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
bar shows the date, population and the pause and speed buttons. Nothing is saved by default. With
`--state <file>` (or `--resume`, which uses `build/dev/view-state.properties`) the viewer saves where
you are every two seconds and on exit, and `--resume` restores it; the hot-reload loop works this way.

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
