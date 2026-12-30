# WorldSim: Game Design Spec

- **Date:** 2026-12-30
- **Status:** Approved design (brainstorm 2026-12-30). Numbers marked *default* are starting
  values to be tuned during balancing, not fixed requirements.
- **Amendments:** `2026-12-30-worldsim-tile-model-v2.md` (richer tiles, rivers, lakes, seas; milestone M2.5);
  `2026-12-30-worldsim-viewer.md` (first window and hot reload; milestone M2.1);
  `2026-12-30-worldsim-multiplayer.md` (client and server, friends in one world, packaged apps; milestones M2.2 and M2.3).
- **Scope:** Whole-game design. Each roadmap milestone (section 15) gets its own implementation
  plan that must conform to this spec.

## 1. Vision

A real-time world simulator written in Java, played alone (with pause) or with friends (each human
leading their own nation, no pause). You are the leader of a small founding group on an unclaimed, procedurally generated world. Every human is simulated
individually with layered needs. You never control people directly: you issue construction
orders, set labor priorities and pass laws, and the population reacts. Buildings cost real
resources produced by real workers, resources flow through production chains, and everything
depends on everything else. Rival AI leaders grow their own settlements by the same rules.
Neglect your people and they protest, revolt and overthrow you; govern well and you can win by
conquest, prosperity or outlasting every rival.

## 2. Core decisions

| Area | Decision |
|---|---|
| Players | One human per nation: solo (you and 7 AI rivals) or up to 8 humans, AI filling empty nations; authoritative server (`2026-12-30-worldsim-multiplayer.md`) |
| Time | Real-time; 1 tick = 1 day. Solo: pause / 1x / 2x / 5x / max. Multiplayer: one fixed speed set by the server, no pause |
| Humans | Every human simulated individually; late-game cap 50k–200k worldwide |
| Needs | 4-layer gated ladder: Survival → Safety → Belonging → Freedom |
| Start | From scratch: ~50 people + Chieftain's Hall on unclaimed land |
| Economy | Communal stockpile first; progression laws unlock a full market economy |
| Production | Two-tier chains, 14 goods; tools wear out and tie the chains together |
| Buildings | Ordered by type + province; government picks the tile and builds via a construction queue; people also self-build |
| Control | Policy level: orders, labor priorities, rations, laws, taxes, budget |
| Unrest | Grievance-based movements → 5-stage escalation → revolt or coup = game over |
| War | Strategic armies of real drafted humans on a province graph; formula battles |
| World | Procedural from a seed; hex grid |
| Growth | Births + wanderer bands + neutral villages (absorb or conquer) |
| Victory | Conquest, Prosperity, Last ruler standing; plus a score |
| Tech | Java 21, Gradle (wrapper), libGDX (LWJGL3 desktop), JUnit 5 + AssertJ |
| Architecture | Plain-Java simulation core with tick "systems"; libGDX is a thin view |

## 3. Architecture

### 3.1 Modules (Gradle multi-project)

| Module | Contents | Depends on |
|---|---|---|
| `core` | The entire simulation. Pure Java 21. **No libGDX dependency.** | Jackson (data files) only |
| `tools` | Headless runner: `--seed <n> --years <n>`, prints yearly stats, ASCII map dump | `core` |
| `net` | Messages, binary codec, in-memory and TCP transports (created in M2.2) | `core` |
| `server` | `GameServer`, player slots, clock modes, dedicated `ServerMain` (created in M2.2) | `core`, `net` |
| `game` | libGDX screens, map renderer, scene2d.ui panels, input (created in M2.1) | `core`, `net`, `server`, libGDX |
| `desktop` | LWJGL3 launcher (macOS and Windows) and the dev launcher (created in M2.1) | `game` |

Core packages (base package `worldsim`):

| Package | Responsibility |
|---|---|
| `sim` | `Simulation`, `SimClock`, `SimSystem`, `Cadence`, `Command`, `CommandQueue`, `Snapshot` |
| `world` | `World`, `HexCoord`, `Tile`, `Terrain`, `Province` |
| `world.gen` | `WorldGenConfig`, heightmap, climate, province, and start-placement generators |
| `people` | `Human`, `Household`, `Population`, `Needs`, `Traits`, lifecycle and migration |
| `economy` | `Good`, `Recipe`, `Stockpile`, `BuildingType`, `Building`, `ConstructionQueue`, labor allocation, `Firm`, markets, trade |
| `politics` | `Nation`, `Government`, `Law`, `PolicyRegistry`, `Treasury`, `Movement`, unrest |
| `military` | `Army`, `Battle`, occupation, diplomacy |
| `ai` | Builder AI, full `AiRuler` with `Personality`, village AI |
| `victory` | Victory checks, `Score` |

**Terminology:** a **Nation** is any ruled polity (yours, an AI rival, or a neutral village).
A **Movement** is a group of discontented people inside a nation (section 8). The word
"faction" is not used in code to avoid confusion.

### 3.2 Simulation loop

- 1 tick = 1 in-game day. Calendar: 12 months × 30 days = 360-day year.
- Speeds: paused; 1x = 1 day/s; 2x; 5x; max = as fast as ticks complete.
- Each `SimSystem` declares a `Cadence`: DAILY, WEEKLY (every 7 days) or MONTHLY (every 30 days).
- Fixed system order each tick (systems not due this tick are skipped):
  1. Apply queued `Command`s
  2. Needs (consumption, need scores)
  3. Labor (job assignment)
  4. Production and construction
  5. Market (market phase only) and trade
  6. Happiness and approval
  7. Unrest
  8. Military and diplomacy
  9. AI decisions (enqueue commands for the next tick)
  10. Lifecycle (monthly: aging, births, deaths, marriage, migration, wanderers)
  11. Victory and game-over checks

### 3.3 Threading and snapshots

- The simulation runs on a dedicated thread; rendering runs on the libGDX thread.
- After each tick the sim publishes an immutable `Snapshot` (atomic reference swap). It contains
  per-province aggregates (population, happiness distribution, stockpiles or prices, buildings,
  movements, armies) and full detail only for the province the UI has selected.
- The UI never reads or mutates live sim state. All player actions become `Command` objects on
  a thread-safe `CommandQueue`, applied at the start of the next tick.
- AI rulers issue the same `Command` types through the same queue and read the same information
  a human player would see.
- The window talks to a `GameClient`, which is either in-process (solo, in-memory transport) or
  remote (TCP); either way commands go to the server, which validates them and applies them at the
  start of a tick (see `2026-12-30-worldsim-multiplayer.md`).

### 3.4 Determinism

- All randomness comes from RNGs derived from the world seed (one stream per system).
- No wall-clock time, no unordered-collection iteration that affects outcomes, fixed system order.
- Same seed + same command log ⇒ identical world state. This enables reproducible bugs,
  regression tests and (later) replays.

### 3.5 Data-driven content

Goods, recipes and building types are defined in JSON files under `core/src/main/resources`
and loaded at startup, so balancing does not require code changes. Policies and laws are small
classes registered in `PolicyRegistry` (one class + one test per lever).

## 4. World model and generation

### 4.1 Structure

`World` → `Province` (~120 by default) → hex `Tile` (default map 200 × 120 = 24,000 tiles).
Provinces are the unit for population, stockpiles, markets, construction and armies. Nations
own provinces. A province adjacency graph (land neighbors plus sea links between nearby coasts)
drives armies, migration, wanderers and trade.

### 4.2 Generation pipeline (all seeded; each step its own testable class)

1. **Heightmap:** a few seeded continent domes (3 on the default map) roughened by layered noise,
   plus edge falloff → separate continents and oceans. `landRatio` default 0.40. A separate relief
   noise decides where hills and mountains rise, so ranges are not confined to continent cores.
2. **Climate and hydrology:** temperature from latitude + noise, moisture from noise; both are
   stored on each tile. Hydrology then fills basins into lakes, routes water downhill and marks
   rivers where enough water collects. Details: `2026-12-30-worldsim-tile-model-v2.md`.
3. **Tile attributes and terrain:** each tile stores numbers (elevation, slope, temperature,
   moisture, fertility, forest density, distances to fresh and salt water, river flow, fish, and
   stone, ore and clay richness). A tile's terrain type is derived from them by rules. Types: deep
   ocean, ocean, sea, lake, river, coast, marsh, fertile plains, grassland, steppe, desert,
   forest, jungle, hills, mountains, tundra, snow. Timber, stone, ore, clay and fish are
   continuous per-tile values (finite and depletable in the simulation, not in the map); fertile
   soil is the `fertility` number.
4. **Provinces:** spread-out seed points on land; provinces grow outward over land in lock-step so
   each is contiguous (about 80 land tiles each at the default size). Derived stats: fertility,
   resource totals, defense bonus, movement cost. Provinces whose coasts are within 8 tiles and
   that are not land neighbours get a sea link.
5. **Start placement:** 8 founding nations (player + 7 AI) on fertile, resource-rich tiles, far
   apart (maximize minimum pairwise distance), each with fresh water (river or lake) nearby.
   20–40 neutral villages (default 30) on remaining good land.
6. **Initial population:** each founding nation: ~50 humans in ~12 households, a Chieftain's Hall,
   and a starting cache (default: 90 days of food, 100 Logs, 20 Tools). Each village: 30–200
   humans with a simple communal economy and its own small hall.

`WorldGenConfig`: seed, width, height, landRatio, provinceCount, foundingNations, villageCount,
starting cache sizes.

### 4.3 Territory and growth

- All provinces start unclaimed except those containing a founding settlement or village.
- **Outposts** claim a new adjacent-or-nearby province: cost materials, require settlers
  (volunteer households move there).
- **Wanderers:** each month bands of 3–15 unaffiliated humans spawn in unclaimed provinces
  (rate default: tuned so the world population roughly doubles from immigration over the first
  20 years). A band joins the most attractive settlement within 3 provinces, scored on food
  security, housing vacancy, safety and average happiness. Unjoined bands dissolve after a year.
- **Neutral villages:** run by a simple village AI that keeps them stable. A village keeps an
  opinion of each neighboring nation, raised by trade, proximity to prosperity and good
  relations. Above a threshold (default 70/100) it joins that nation peacefully; otherwise it
  can be conquered.
- Initial world population ~3–5k; it grows toward the late-game cap of 50k–200k.

## 5. Humans, needs and happiness

### 5.1 Entities

- **Human:** id, age, sex, province, household, job, skill (0–1, grows with experience), money
  (market phase), health (0–1), traits, need scores, expectation, approval, top grievance.
- **Traits** (0–1 each): greed (weights wealth and fairness), boldness (joins and escalates
  movements), conformity (tolerates authority, weights order).
- **Household:** family unit sharing a home and (market phase) a wallet. Children consume but
  do not work. Marriage forms new households.

### 5.2 Needs ladder

Each need is a score in [0, 1], recomputed daily.

| Layer | Needs | Driven by |
|---|---|---|
| Survival (S) | Food, Shelter, Health | Rations or purchased food; housing capacity and quality; Healer coverage, starvation |
| Safety (Sa) | Order, Job security, Peace | Watch House coverage and crime; employment; nearby war or occupation |
| Belonging (B) | Family, Community | Household intact (no recent deaths or separation); Tavern and amenity coverage; province stability |
| Freedom (F) | Rights, Fairness | Rights law, martial law, conscription; tax burden; inequality |

Layer score = mean of its needs.

### 5.3 Happiness formula (default weights)

```
g1 = S
g2 = min(S, Sa)
g3 = min(S, Sa, B)
W  = wS·S + wSa·Sa·g1 + wB·B·g2 + wF·F·g3        // wellbeing
     with base weights wS=0.40, wSa=0.25, wB=0.20, wF=0.15,
     shifted per human by traits, then renormalized to sum to 1
E  ← E + 0.01·(W − E)        daily                // expectation drifts toward reality
H  = clamp(W + 0.5·(W − E), 0, 1)                // happiness
```

Higher layers count only as much as lower layers are met. Because of expectation E, cuts hurt
more than never giving, and long booms raise demands.

### 5.4 Approval

Approval A in [0, 1] is how a human feels about their ruler. Weekly:
`A ← A + 0.05·(H_attributed − A)`, where hardship caused by an enemy (enemy occupation, enemy
attacks) counts at half weight (default 0.5) when computing `H_attributed`. A **top grievance**
is the need with the lowest score among the lowest-scoring layer (e.g. Hunger, Housing, Taxes,
Oppression, War, Joblessness).

### 5.5 Lifecycle (monthly)

Aging; marriage; births (probability scales with Food and happiness); deaths (old age,
starvation, disease scaled by Health, war); **migration**: humans whose happiness has been below
0.3 for 3+ months may move to a better province, including another nation's when Emigration is
open.

### 5.6 Rollups

Each province and nation tracks mean happiness and approval **and their distribution**
(% content ≥ 0.6, % struggling 0.3–0.6, % miserable < 0.3). Unrest is driven by the miserable
share, not the mean.

## 6. Resources, buildings and the economy

### 6.1 Goods (14)

| Tier | Goods |
|---|---|
| Raw | Logs, Stone, Clay, Ore, Grain, Fish |
| Processed | Planks, Bricks, Iron, Flour |
| Finished | Bread, Tools, Weapons, Furniture |

Edible: Grain (low value), Fish, Bread (high value). Furniture is a comfort good feeding Shelter
quality.

### 6.2 Recipes (default, per worker-day, before tool and skill modifiers)

| Building | Inputs | Output |
|---|---|---|
| Woodcutter | (timber tile) | Logs |
| Quarry | (stone tile) | Stone |
| Clay Pit | (clay tile) | Clay |
| Mine | (ore tile) | Ore |
| Farm | (fertile tile; yield × fertility) | Grain |
| Fishery | (fish tile) | Fish |
| Sawmill | Logs | Planks |
| Kiln | Clay + Logs (fuel) | Bricks |
| Smelter | Ore + Logs (fuel) | Iron |
| Mill | Grain | Flour |
| Bakery | Flour | Bread |
| Smithy | Iron + Planks | Tools |
| Armory | Iron + Planks | Weapons |
| Carpenter | Planks | Furniture |

Exact quantities live in `recipes.json`.

### 6.3 Tools: the glue

Each worker's output is multiplied by a tool factor (default: 0.4 with no tools, 1.0 with
tools). Tools carried by workers wear out (default lifetime 180 days), creating constant demand
that keeps the Ore → Iron → Tools chain essential.

### 6.4 Buildings

Each `BuildingType` (in `buildings.json`) defines: construction cost (materials +
builder-days), worker slots, recipe, valid tile requirement, decay rate and repair materials,
capacity (housing, storage), service radius (services), and required government tier.

| Category | Types |
|---|---|
| Government | Chieftain's Hall → Council House → Legislature |
| Housing | Hut → House → Townhouse |
| Extraction | Woodcutter, Quarry, Clay Pit, Mine, Farm, Fishery |
| Processing / production | Sawmill, Kiln, Smelter, Mill, Bakery, Smithy, Armory, Carpenter |
| Storage | Storehouse (stockpile capacity; uncovered food spoils, default 2%/day) |
| Services | Healer, Watch House, Tavern, Market Hall |
| Military | Barracks, Walls, Outpost |

Buildings decay; unrepaired buildings lose efficiency, then become ruins. Riots and battles can
damage buildings. Conquest transfers buildings to the new owner.

### 6.5 Construction

1. The player (or AI) orders a building: type + province.
2. The order joins the nation's **construction queue**, managed by the government building.
   Active slots: Chieftain's Hall 2, Council House 4, Legislature 8. Extra orders wait.
3. The government picks the best valid tile (resource match, proximity to workers and inputs).
4. Builders (humans in construction jobs) haul materials from the stockpile (or buy them in the
   market phase) and add builder-days of progress.
5. Missing materials stall the build; the UI shows the reason ("Waiting for 20 Planks").

**Self-building:** households build or upgrade their own housing when crowded and materials
are available (communal: drawn from the stockpile within a cap; market: bought). In the market
phase, entrepreneurs build firm buildings when an industry is profitable.

### 6.6 Economy phases

**Communal phase (start):**
- One stockpile per province, owned by the nation.
- The government assigns workers to building job slots according to the player's **labor
  priorities** (sector sliders).
- Everyone eats from the stockpile under the **ration level** (Generous / Normal / Strict).
- No money, prices or wages.
- **Foraging and hand-gathering:** with or without buildings, unassigned workers can forage
  food (Grain-equivalent from fertile tiles, Fish from water tiles) and hand-gather Logs and
  Stone from matching tiles in their province at low yield (default 30% of a building
  worker's output). This keeps a fresh camp alive before its first buildings exist.

**Progression laws** (gated by government tier, section 7):
- **Currency:** mints the initial gold supply into the treasury; the state pays wages and sells
  stockpile goods in state stores.
- **Private Property:** households own homes and money; entrepreneurs can found firms that
  own buildings.
- **Free Trade** (requires a Market Hall): price-driven markets and inter-province trade.

**Market phase:**
- **Firms** own buildings, have an owner household (receives profits, so inequality emerges),
  workers, inventory, a posted price and a wage offer.
- **Adaptive pricing (damped):** raise price when sold out, lower when inventory accumulates;
  raise wage when slots stay unfilled, lower when applicants exceed slots.
- **Entry and exit:** entrepreneurs with enough savings found firms in profitable industries;
  bankrupt firms close and their workers become unemployed.
- **Labor market (daily):** the unemployed apply to the best-paying firm they qualify for in
  their province; the employed occasionally switch for a better wage.
- **Goods market (daily):** households spend in need order (food → housing/rent → tools and
  goods → furniture), cheapest seller first. Unmet demand is recorded as a shortage.
- **Trade (weekly):** goods flow from low-price to high-price adjacent provinces, limited by
  transport cost (terrain, distance), tariffs, embargoes; war blocks trade between enemies.
- **Money is conserved.** Gold moves only between wallets, firms and treasuries. Only explicit
  minting (Currency law; later policies) creates it.
- **Treasury:** income from income tax, sales tax and tariffs; spending on soldier wages,
  weapons, services, welfare, subsidies and state construction. If empty, soldiers and officials
  go unpaid (morale and Order fall). No state debt in v1.

Staying communal is a valid strategy: higher Fairness, lower productivity and Freedom.

### 6.7 Interdependence (design intent)

No resource or system is free-floating. Example chain reaction: overcut forest → Logs shortage
→ construction stalls → housing shortage → Shelter falls → happiness falls → unrest rises →
strikes cut output further. Every new feature must plug into this web rather than add isolated
modifiers.

## 7. Ruler control

**Principle:** orders and laws change simulation inputs, never happiness directly.

| Lever | Available | Effect |
|---|---|---|
| Construction orders | Always | Order (type + province), upgrade, demolish, reprioritize queue |
| Outposts | Always | Claim a province (materials + settlers) |
| Labor priorities | Communal phase | Sector sliders: Food / Materials / Construction / Production / Services |
| Ration level | Communal phase | Generous / Normal / Strict |
| Progression laws | By government tier | Currency → Private Property → Free Trade |
| Taxes | After Currency | Income tax, sales tax, tariffs |
| Budget | After Currency | Health, Order, Amenities, Welfare, Military, Construction |
| Social laws | Unlock progressively | Rights level (Free / Moderate / Authoritarian), Conscription (None / Limited / Mass), Food price cap, Minimum wage, Emigration (Open / Closed) |
| Province actions | Always (subsidies: market phase) | Martial law, industry subsidy |
| Unrest responses | Section 8 | Concede, negotiate, suppress, ignore |
| Diplomacy and war | Section 9 | Declare war, peace, alliance, embargo; army orders |

**Government tiers:**

| Tier | Queue slots | Unlocks | Upgrade requirement (default) |
|---|---|---|---|
| Chieftain's Hall | 2 | Communal levers, construction, outposts | (starting building) |
| Council House | 4 | Currency, Rights level, Conscription, Emigration | 300 population + materials |
| Legislature | 8 | Private Property, Free Trade, all remaining laws | 2,000 population + materials |

**Friction:** law changes phase in over 2–4 weeks; each lever has a cooldown (default 30 days);
sudden cuts hurt more via expectation (5.3).

## 8. Unrest, movements and overthrow

- **Movements** form around shared top grievances (e.g. "Bread Movement" for hunger, "Liberty
  League" for oppression). A movement is nation-wide with a presence per province.
- **Strength** per province = members × mean anger (1 − approval) × organization. Organization
  rises with members' boldness and with **wealthy members' funding**.
- **Unrest score** per province U = Σ movement strength / province population.

| Stage | Default threshold (U) | Effect |
|---|---|---|
| Calm | < 0.10 | none |
| Discontent | ≥ 0.10 | −5% productivity |
| Protests | ≥ 0.25 | −15% productivity, Order falls |
| Strikes / Riots | ≥ 0.40 | Buildings halt, property damage, trade disrupted |
| Revolt | ≥ 0.60 | Movement members spawn a rebel army that fights the garrison |

**Responses** (per movement):
- **Concede:** enact its demand (e.g. lower taxes, raise rations, end martial law). Anger drops
  fast, but expectations rise.
- **Negotiate:** pay gold or goods for temporary calm (default 60 days).
- **Suppress:** police or army action. Unrest drops now, but Safety and Freedom fall for
  everyone and the movement may **radicalize** (organization rises). Success depends on the
  Order budget, the Rights law and **army loyalty**.
- **Ignore.**

**Army loyalty:** soldiers are humans with approval. Low soldier approval (unpaid, war-weary,
from the rebelling province) means they may refuse to suppress or defect to rebels.

**Overthrow = game over for the player:**
- rebels capture the capital province, or
- **coup:** mean approval among soldiers and elites stays below 0.25 for 8 consecutive weeks.
  Elites = officials (humans working in government buildings) in the communal phase; officials
  plus the top 5% by wealth in the market phase.

Game over shows a reign summary: years ruled, peak population, peak wealth, wars, provinces
held, cause of fall. AI rulers fall by the same rules; their nation gets a new AI ruler with a
different personality and the world continues.

## 9. Diplomacy and war

### 9.1 Diplomacy (light)

- Relations per nation pair in [−100, +100]; states: Peace, Trade Pact, Alliance, War, Truce
  (forced, default 5 years after a peace deal).
- Actions: declare war, propose peace (with province transfers), form alliance, embargo.
- Declaring war on a nation you have good relations with lowers relations with all nations.

### 9.2 Armies

- **Recruitment** at a Barracks draws working-age humans (16–45) allowed by the Conscription law;
  each soldier is a worker removed from the economy.
- **Upkeep:** communal phase from the stockpile (food, weapons); market phase from the treasury
  (wages to soldiers' households, Weapons bought on the market).
- **Strength** = soldiers × equipment (Weapons per soldier) × morale × training.
- **Garrisons** defend a province; **field armies** move along the province graph with travel
  time set by terrain movement cost. Walls add defense.

### 9.3 Battles and occupation

- Hostile armies in the same province fight a battle resolved over several days: strength ×
  terrain defense × walls × randomness. Morale breaks cause retreat. Armies in hostile territory
  suffer attrition.
- **Casualties are real deaths.** Households lose members (Family need drops), war weariness
  rises (Peace need drops nation-wide).
- An uncontested army occupies a province after a siege period (default 30 days; longer with
  Walls). Residents' Safety drops; their approval of the occupier is very low.
- Peace deals transfer occupied provinces with their buildings. Conquered humans carry a
  **foreign rule** grievance that fades over years (default half-life 5 years), so fast conquest
  breeds revolts.

## 10. AI rulers

- **Builder AI (M5):** grows its settlement: keeps food positive, builds housing ahead of
  population, keeps the tool chain running, claims outposts, upgrades its government.
- **Full AI ruler (M9):** utility-based. Weekly it scores candidate commands (construction,
  labor, laws, taxes, budget, diplomacy, war, unrest responses) using heuristics on its own
  nation's state, weighted by a **personality**: Conqueror, Builder, Populist or Tyrant.
- AI uses the same `Command` types and sees the same information as the player. A difficulty
  bonus may be added later as an explicit, visible setting.
- **Village AI:** keeps neutral villages stable; no expansion.

## 11. Victory and score

| Victory | Condition (default) |
|---|---|
| Conquest | Control ≥ 60% of all land provinces |
| Prosperity | Nation mean happiness ≥ 0.75 and population ≥ 5,000, sustained 20 consecutive years |
| Last ruler standing | All 7 original rival rulers overthrown or eliminated while you remain in power |

**Score** (shown at any game end): weighted sum of years ruled, peak population, mean happiness
over the reign, and provinces held.

## 12. UI (libGDX + scene2d.ui)

M2.1 delivers the first window (map, camps, time controls, province panel, hot reload); its scope is
in `2026-12-30-worldsim-viewer.md`. The list below is the full UI target.

- **Map:** hex map with zoom and pan; buildings drawn on tiles; armies drawn on provinces.
- **Map modes:** terrain, resources, political, happiness, unrest, stockpile/prices, armies.
- **Top bar:** date, speed controls, treasury or stockpile summary, population, nation happiness.
- **Panels:** Province (needs breakdown, buildings, jobs, stockpile or prices, movements),
  Construction (order buildings, queue with stall reasons), Labor and Laws (sliders, toggles),
  Economy (price and employment line charts), Diplomacy, Armies (select, move).
- **Event log:** notable events ("Food riots in Varnis!", "Wanderers joined Eastmoor").
- **Human inspector:** select a province to browse a sample of its actual humans with needs,
  job, household, money and grievance.
- **Game start:** generate a world from a seed (or random), preview it, start as your founding
  nation.

## 13. Testing strategy

All automated tests target `core` (JUnit 5 + AssertJ). The `game` module stays thin and is
checked by running the game.

- **Unit tests** per system, using tiny hand-built test worlds via test fixture builders.
- **Invariants** (checked in tests and optionally each tick in debug mode):
  - money is conserved (except explicit minting),
  - population accounting balances (births − deaths ± migration ± wanderers),
  - no negative stockpiles or inventories,
  - every human belongs to exactly one household and one province.
- **Determinism:** same seed + same command log ⇒ identical state hash after N ticks.
- **Performance:** one tick at 100k humans < 20 ms on the dev Mac.
- **Stability (headless via `tools`):**
  - M3: a hands-off 50-person settlement driven by a fixed scripted build order survives
    20 years without collapsing.
  - M6: a 50-year market-phase run keeps prices, employment and population within sane bands.

## 14. Performance targets

| Metric | Target |
|---|---|
| Tick time at 100k humans | < 20 ms (max speed ≥ 50 days/s) |
| Heap at 200k humans | < 2 GB |
| Render | 60 fps while the sim runs at any speed |

Optimization (e.g. struct-of-arrays storage behind the `Population` interface) only if
profiling shows these targets are missed.

## 15. Roadmap

Each milestone ends with something runnable and gets its own implementation plan.

| # | Milestone | Runnable result |
|---|---|---|
| M1 | Gradle skeleton + world generation (terrain, tile resources, provinces, adjacency, start placement) + headless runner | ASCII map dump + resource and province stats from a seed |
| M2 | Humans, households, needs, happiness, lifecycle; founding group in a communal camp (foraging and hand-gathering only) | Headless population curve of a 50-person camp |
| M2.2 | Client and server: `net` and `server` modules, `GameClient`, solo through the same path, Host and Join with a start screen, spectators, dedicated `ServerMain` | Two windows in one world on one Mac; a dedicated server others can join |
| M2.3 | Packaging and releases: self-contained apps (macOS, Windows) and a server zip, release workflow | Send a friend a download that runs without Java |
| M2.5 | World model v2: per-tile attributes, 17 terrain types, rivers, lakes, seas; M2 calibration re-run | ASCII map with rivers, lakes and seas; per-type and water statistics; re-run population sweep |
| M2.1 | Viewer: libGDX window with the hex map, founding camps running live, time controls, province panel, and hot reload (auto-restart that keeps your place) | Watch the world and camps grow in a window; save a file and see the change |
| M3 | Goods, recipes, buildings, construction queue, labor priorities, rations, tool wear, storage and spoilage, self-built housing, resource regrowth | Headless: settlement grows from 50 people over 20 years without collapsing |
| M4 | Orders, construction and the remaining panels in the window (buildings on the map, human inspector) | First playable: build your settlement live |
| M5 | Outposts, wanderers, neutral villages + builder AI for rivals | The world fills up; rivals grow |
| M6 | Government tiers + progression laws → currency, market economy, taxes and budget, policy UI | Communal → market transition |
| M7 | Unrest, movements, overthrow | You can be overthrown |
| M8 | Diplomacy, armies, war | Wars with real casualties and conquest |
| M9 | Full AI rulers (personalities, diplomacy, war, unrest handling) | Rivals feel distinct |
| M10 | Victory, score, save/load (full state + command-log replay), polish | Complete game loop |

## 16. Deferred (out of scope for v1)

State debt, currency minting as a policy, tech trees, soil exhaustion, extra
goods (cloth, glass, etc.), religion and culture, accounts and NAT traversal for multiplayer, difficulty bonuses for AI, tactical battles,
modding support beyond the JSON data files.
