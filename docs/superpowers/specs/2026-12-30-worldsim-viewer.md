# WorldSim: Viewer and Hot Reload (amendment to the design spec)

- **Date:** 2026-12-30
- **Status:** Design approved in brainstorm 2026-12-30; awaiting spec review. Numbers marked
  *default* are starting values, not fixed requirements.
- **Amends:** `2026-12-30-worldsim-design.md` sections 12 and 15 (new milestone M2.1). Everything
  else in that spec stands.
- **Milestone:** M2.1 "Viewer", between M2 (done) and M2.5 (world model v2, paused until the viewer
  is running). It gets its own plan. Section 15's M4 shrinks to orders, construction and the rest
  of the panels.

## 1. Why

M1 and M2 are headless. The only way to see the world is an ASCII map and a printed table. This
milestone adds the first window so the world can be watched while it runs, and a development loop
where every code change shows up in the window within seconds, so each later milestone lands
visibly and incrementally.

## 2. Scope

**In:** one window that shows the generated world and the eight founding camps running live.

- A pannable, zoomable hex map.
- Map modes: terrain, provinces (with borders), resources, camp happiness.
- The eight founding camps marked on the map; a marker shows the camp's number and population.
- A top bar: date, play/pause, speed (1x, 2x, 5x, max), total population.
- Click a province to select it. A side panel shows the province's tile count and resources and,
  if a camp lives there, its population, average happiness, approval and food.
- Hot reload (section 6).

**Out (later milestones):** orders and construction (M4), charts and an event log, a human
inspector, saving games, sound, any UI beyond the panels above.

## 3. Modules

| Module | Contents | Depends on |
|---|---|---|
| `core` | unchanged, plus `Snapshot`, `SnapshotPublisher`, `SimulationRunner` in `worldsim.sim` | none |
| `game` | libGDX screens, map renderer, scene2d panels, input, view-state save and restore | `core`, libGDX |
| `desktop` | LWJGL3 launcher `Main`, and the dev launcher (section 6) | `game` |

`core` never depends on libGDX. All logic that can be separated from OpenGL (hex geometry,
palettes, view state, snapshot handling) is plain Java and unit tested.

## 4. Simulation and window

- `SimulationRunner` owns the `Simulation` and runs it on its own thread. It supports pause and the
  speeds 1x (1 day per second), 2x, 5x and max (as fast as ticks complete, with the window still
  responsive: at most a fixed time slice of ticks per publish).
- After every published step the runner swaps in an immutable `Snapshot` through an atomic
  reference: the date, and for each camp its settlement id, name, province id, population, mean
  happiness, mean approval, food stored and food satisfaction.
- The window reads only snapshots and the immutable `World`. It never touches live simulation
  state. Pause, speed and quit are calls on the runner.
- The runner is deterministic: the snapshots it publishes at a given day are identical for every
  run and every speed, and match `Simulation` stepped directly.

## 5. Map and panels

- **Hex layout:** `HexLayout` converts between world coordinates and hex indices for the odd-r
  pointy-top grid used by `HexGrid`, and is used for drawing, camera limits and click picking.
- **Palette:** `TerrainPalette` maps each `Terrain` to a colour read from a style file
  (`style.properties`, one `terrain.<NAME>=rrggbb` line each, plus UI colours). A test fails if any
  `Terrain` constant has no colour, so adding terrain types (M2.5) cannot be forgotten.
- **Drawing:** the 24,000 tiles are drawn once into a cached mesh per map mode. Each frame draws
  only that mesh plus overlays: province borders, selection outline, camp markers. Pan and zoom
  change the camera only.
- **Map modes:** terrain (palette colours); provinces (a colour per province, borders on);
  resources (the dominant resource of each tile, as in the ASCII map); camp happiness (provinces
  with a camp tinted from red to green by mean happiness, the rest grey).
- **Panels** are scene2d.ui. The skin is built in code from the libGDX default font and solid
  colours, so no asset downloads are needed. Colours come from the style file.
- **Camera:** drag to pan, scroll to zoom, clamped to the world; the mouse position stays over the
  same tile while zooming.

## 6. Hot reload

The development loop has two parts, both started from the terminal.

1. `gradlew -t classes` (Gradle continuous build) recompiles on every save.
2. `DevLauncher` (in `desktop`) starts the game as a child process and watches the compiled class
   output. When classes change (debounced, default 500 ms) it stops the child and starts a new one.

To land where the developer was, the game keeps a **view-state file** (default
`build/dev/view-state.properties`), written on a timer (default every 2 seconds) and on exit:
world seed and size, day, speed, paused flag, map mode, camera position and zoom, selected
province. On start with `--resume`, the game regenerates the world from the seed, steps a headless
`Simulation` to the saved day (the simulation is deterministic, so this reproduces the same state
unless the code changed, in which case the new code's result shows), then restores the view and
speed. A missing or unreadable file means a normal fresh start.

**F5** reloads the style file (colours and UI settings) without restarting.

Limits, stated so they are not a surprise: a restart takes a few seconds (compile, start, re-run
to the saved day); a very late day re-runs slower; changes to the world generator change the world
itself, so the saved camera may then show different terrain.

## 7. Platform notes

- Java 21, libGDX from Maven Central, LWJGL3 backend.
- On macOS the launch JVM needs `-XstartOnFirstThread`; the Gradle run task and the dev launcher
  both pass it. On Windows it is omitted.
- The window is not tested automatically. Everything that does not need OpenGL is unit tested; the
  window itself is confirmed by running it (section 8).

## 8. Verification

- Unit tests (headless): hex layout round trips and picking, palette completeness and parsing,
  view-state round trip and bad-file handling, `Snapshot` contents against `Simulation`, runner
  determinism across speeds, pause and stop behaviour, dev launcher debounce logic.
- Build: `gradlew build` compiles `game` and `desktop`.
- Run: the user starts the window with `gradlew :desktop:run` (or the dev script) and confirms what
  they see. Plan checkpoints say exactly what to look for. What was verified by Gradle and what
  awaits the user's run are reported separately.

## 9. Out of scope for this milestone

Orders and construction panels, charts, event log, human inspector, save and load, sound,
resizable layouts beyond the window simply scaling, gamepad input, any change to the simulation
rules.

## 10. Edits made to the main spec

- Section 3.1: the `game` and `desktop` modules are first created by M2.1 (not M4).
- Section 12: a note that M2.1 delivers the first window with the scope in section 2 above.
- Section 15: a new row for M2.1; M4's row now reads "Orders, construction and the remaining
  panels in the window".
