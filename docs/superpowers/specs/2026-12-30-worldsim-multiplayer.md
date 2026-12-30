# WorldSim: Multiplayer and Distribution (amendment to the design spec)

- **Date:** 2026-12-30
- **Status:** Approved 2026-12-30. M2.2 (client and server) is implemented; M2.3 (packaging) is next.
  Numbers marked *default* are starting values, not fixed requirements.
- **Amends:** `2026-12-30-worldsim-design.md` sections 1, 2, 3.1, 3.3, 15 and 16 (multiplayer leaves
  the deferred list). Everything else in that spec stands.
- **Milestones:** M2.2 "Client and server" and M2.3 "Packaging and releases", both between M2.1
  (done) and M2.5 (tile model v2). Order: M2.1, M2.2, M2.3, M2.5, M3. Each gets its own plan.

## 1. Why

The game is meant to be played with friends: several people in one real-time world, each leading
their own nation, and a way to send someone the game so they can connect. The simulation is
already separate from the window (`core` has no UI, and the window reads only immutable
`Snapshot`s). This amendment turns that separation into a real client and server, early, while the
game is small, so every later feature (orders, laws, war) is built as a command that a server
validates and applies, never as a call into live state.

## 2. Decisions

1. **Each human leads their own nation.** The 8 founding nations are the player slots. A slot nobody
   takes is run by AI (when the AI exists; until then it simply keeps its current state). Solo play
   is one human and seven others.
2. **Authoritative server.** Only the server runs the simulation. Clients send commands and receive
   snapshots. No lockstep: clients never simulate.
3. **One server program, two ways to run it:** inside the game app (a Host button) and as a headless
   `ServerMain` you can run on any machine. The same classes serve both.
4. **Solo goes through the same path** as multiplayer, over an in-memory transport (no sockets), so
   there is one client code path to test.
5. **Clock:** solo keeps pause and the speeds 1x, 2x, 5x and max. In multiplayer the server runs at
   one fixed speed chosen when it starts (*default* 1 day per second), with no pause.
6. **Distribution:** self-contained apps with Java bundled (macOS and Windows), plus a server zip,
   attached to GitHub Releases.

## 3. Scope

**In:** the `net` and `server` modules; commands as the only way to change the simulation; a
`GameClient` used by the viewer; a start screen (Solo, Host, Join); a player list; spectators;
reconnecting by name; an optional password; `ServerMain`; packaging and a release workflow.

**Out (later milestones or never):** real gameplay commands (orders, laws, war arrive with M4 and
later; M2.2 builds the path and tests it with a test command), saving and loading worlds (M10;
until then a world lives while its server runs), accounts, encryption, NAT traversal or a relay
service, a server browser, voice, chat history, fog of war, anti-cheat beyond server authority.

## 4. Modules

| Module | Contents | Depends on |
|---|---|---|
| `core` | unchanged, plus `Command`, `CommandQueue` and their application at the start of each tick (section 7.3) | none |
| `net` | messages, the binary codec, `Transport` with `InMemoryTransport` and `TcpTransport` | `core` |
| `server` | `GameServer`, player slots, the clock modes, `ServerMain` | `core`, `net` |
| `game` | the viewer, now reading from a `GameClient`; the start screen | `core`, `net`, `server` (to host in-app), libGDX |
| `desktop` | launchers and the dev launcher | `game` |

`core` never depends on `net`, `server` or libGDX. `net` has no dependencies beyond the JDK. The
codec is hand-written on `DataInputStream` and `DataOutputStream`: no libraries, and every message
has a round-trip test.

## 5. Transports

`Transport` is a duplex channel of whole messages: `send(Message)`, a blocking or callback
`receive`, and `close()`.

- **`InMemoryTransport`:** a pair of connected ends inside one process. Used for solo play and in
  tests. Messages still go through the codec, so solo exercises the real encoding.
- **`TcpTransport`:** one socket, messages framed as a 4-byte length and then the payload. A
  declared length above 1 MB drops the connection. Default port 47200.

Threads: the server has one simulation thread (the `SimulationRunner`), one accept thread, and a
reader thread per connection. Each connection has a bounded outbound queue; snapshots coalesce (a
slow client gets only the latest), and a client whose queue of other messages overflows is dropped.
No message from the network can throw out of its reader thread into the server: malformed input
closes that one connection.

## 6. Protocol

All messages carry a type id; unknown ids close the connection. `PROTOCOL_VERSION` is a single int,
bumped whenever any message changes.

| Message | Direction | Fields |
|---|---|---|
| `Hello` | client to server | protocol version, player name (1 to 24 characters), password or empty |
| `Welcome` | server to client | world config (seed, width, height, counts), world fingerprint, mode (solo or multiplayer), fixed speed, the 8 nations with their holder names, the current day |
| `Rejected` | server to client | a reason for a person to read (version mismatch, wrong password, name in use, server full) |
| `ChooseNation` | client to server | nation id 0 to 7, or spectate |
| `Joined` | server to client | your nation id or spectator |
| `Snapshot` | server to client | the day and every camp's summary (the existing `Snapshot`) |
| `Players` | server to client | who holds which nation, and who is connected; sent on every change |
| `Command` | client to server | sequence number and a command payload |
| `CommandResult` | server to client | sequence number, accepted or a reason |
| `ClockCommand` | client to server | pause or speed; accepted only in solo mode |
| `Chat` | both | text up to 200 characters; the server adds the sender and relays it |
| `Ping`, `Pong` | both | heartbeat |

**Flow.** The client connects and sends `Hello`. The server answers `Welcome` or `Rejected`. The
client regenerates the world from the config (generation is deterministic), compares the
fingerprint with the server's, and disconnects with a clear message if they differ. It then sends
`ChooseNation`; the server answers `Joined` or `Rejected`. From then on the server streams
`Snapshot`s (at most about 10 a second, *default*) and the client may send commands.

**Why the world is not sent.** 24,000 tiles would be a large payload; the config is a few numbers
and the client rebuilds the same world. The fingerprint catches a client built from different
code.

**Authority.** The nation a command applies to is taken from the connection, never from the
message. A spectator's commands are rejected. A client cannot see or change anything it could not
through a snapshot and the command types.

**Heartbeat.** `Ping` every 5 seconds; no traffic for 20 seconds closes the connection.

## 7. Server behaviour

### 7.1 Slots and reconnecting

A name holds a slot until the server stops. A name that reconnects gets its nation back; a name
that is connected cannot be taken by a second connection. A disconnected player's nation keeps
running under its last state. There are no accounts: reconnecting by name is a trust-the-friends
mechanism, and an optional `--password` keeps strangers out. Extra connections beyond 8 players can
spectate (no limit besides a *default* 32 connections in total).

### 7.2 The clock

`GameServer` has a mode. In **solo** mode (the in-app Solo button) the single client may send
`ClockCommand` and the server forwards it to the `SimulationRunner`, as the window does today. In
**multiplayer** mode (a hosted or dedicated server) the speed is fixed at start and `ClockCommand`
is rejected. The simulation starts as soon as the server starts, with no waiting for players.

### 7.3 Commands and determinism

`Command` is an immutable object with the nation it applies to (set by the server from the
connection). The server puts accepted commands into a `CommandQueue`; at the start of each tick the
simulation applies the commands queued for that tick, ordered by nation id and then sequence
number, before any system runs. The same seed and the same ordered command log therefore give the
same world (main spec section 3.4), and the log is what a later replay or save needs. M2.2 ships
the queue and a test command; real commands follow with M4.

### 7.4 Dedicated server

`ServerMain` options: `--seed`, `--port` (default 47200), `--speed` (1, 2 or 5 days per second,
default 1), `--password`, `--help`. It logs joins, leaves and rejections, and stops on Ctrl-C.

## 8. The viewer as a client

`GameClient` is what the window uses: `world()`, `snapshot()`, `players()`, `myNation()`,
`sendCommand(...)`, `sendChat(...)`, and, in solo mode only, `pause`, `resume` and `setSpeed`. It
has two builders: `GameClient.solo(config)`, which starts a `GameServer` in the same process over an
in-memory transport, and `GameClient.connect(host, port, name, password)`. The viewer's code does
not know which one it holds.

- **Start screen:** Solo (seed), Host (seed, speed, optional password: starts an in-app server,
  shows the address to share, and joins it), Join (address, name, optional password). Errors from
  `Rejected` show in plain words.
- **In the world:** the top bar shows your nation; a player list shows who holds which nation; the
  time controls appear in solo and are replaced by the fixed speed in multiplayer.
- **Hot reload (M2.1) keeps working:** the dev loop starts a solo session; resuming re-simulates the
  local server to the saved day exactly as it does today, then restores the view.

## 9. Packaging and releases (M2.3)

- `jlink` builds a trimmed Java runtime and `jpackage` wraps it with the game into a self-contained
  app: a `.app` (zipped) for macOS and a folder with an `.exe` (zipped) for Windows, plus a server
  zip with start scripts for each OS. Nobody needs Java installed. `jpackage` cannot cross-compile,
  so each OS is built on its own machine.
- Gradle tasks `packageGame` and `packageServer` run on the current OS. A GitHub Actions workflow
  runs them on macOS and Windows (and the server also on Linux) when a version tag is pushed, and
  attaches the zips to a GitHub Release on the public repository.
- The macOS app is not signed or notarized (that needs a paid Apple developer account), so a
  downloaded copy shows an "unidentified developer" warning. The readme documents opening it once
  with right-click and Open. The same applies to Windows SmartScreen.
- The game version (in `gradle.properties`) is shown on the start screen. Compatibility is decided
  by `PROTOCOL_VERSION`, not the game version.

## 10. Verification

- **Unit tests:** the codec round-trips every message and rejects truncated, oversized and unknown
  input without throwing out of the reader; `Transport` behaviour for both transports; slot
  assignment, name reuse, reconnecting, spectators and the password; fixed speed and the rejection
  of `ClockCommand` in multiplayer; commands attributed from the connection and applied in a fixed
  order; a client's world fingerprint equals the server's; snapshots decoded from the wire equal
  the server's.
- **Integration tests (Gradle, loopback):** a `GameServer` and two `GameClient`s over `TcpTransport`
  join, receive advancing snapshots, and see each other in `Players`; a client with a wrong
  protocol version is told why.
- **Checkpoints for the user:** solo looks and plays as before; Host plus Join in two windows on one
  Mac; a spectator; killing and rejoining a client; later, a friend over a real network; and the
  packaged app starting on a machine without Java.
- What Gradle verified and what awaits the user's run are reported separately.

## 11. Edits made to the main spec

- Section 1: the vision allows friends, one human per nation.
- Section 2: the Players and Time rows reflect this document.
- Section 3.1: `net` and `server` join the modules table.
- Section 3.3: a note that clients are remote or in-memory, and the commands go through the server.
- Section 15: rows for M2.2 and M2.3.
- Section 16: multiplayer leaves the deferred list (saving, accounts and relays stay deferred).
