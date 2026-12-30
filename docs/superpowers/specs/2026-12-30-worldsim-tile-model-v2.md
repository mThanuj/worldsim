# WorldSim: Tile Model v2 (amendment to the design spec)

- **Date:** 2026-12-30
- **Status:** Design approved in brainstorm 2026-12-30; awaiting spec review. Numbers marked
  *default* are starting values to be tuned by measurement in the plan, not fixed requirements.
- **Amends:** `2026-12-30-worldsim-design.md` sections 4.1, 4.2, 15 (new milestone M2.5) and 16
  (rivers and lakes leave the deferred list). Everything else in that spec stands.
- **Milestone:** M2.5 "World model v2", between M2 (done) and M3. It gets its own plan.

## 1. Why

M1 tiles hold one terrain label and at most one resource deposit. The elevation, temperature and
moisture used to pick the label are thrown away, there is only one kind of water, and a tile
cannot be "a bit fertile with some clay". Later milestones (farming, buildings, armies, migration,
the water need) need to know how fertile, how steep, how close to fresh water a tile is. This
amendment makes each tile a bundle of stored numbers, and makes the terrain type a label derived
from those numbers by rules.

## 2. Decisions

1. **Types plus stored attributes.** Every tile stores numeric attributes. Its terrain type is
   derived from them by rules at generation time and stored too, so the type list stays fixed
   for rules, UI and tests while the numbers carry the detail.
2. **Full water.** Deep ocean, ocean, sea, lake and river exist as types. Rivers flow downhill and
   end in the sea or a lake. Lakes sit in real basins.
3. **Attribute set:** the core set plus minerals (section 3).
4. **Rivers are tiles** (a river tile has a flow direction and a size), not hex edges.
5. **Order:** M2 first (done), then this milestone, then M3. M2's calibration is re-run on the
   new maps as part of this milestone.

## 3. What a tile stores

Existing: `coord`, `provinceId`. New, all immutable inside `World`:

| Group | Attribute | Range | Meaning |
|---|---|---|---|
| Shape | `elevation` | 0..1 | height; sea level is a world constant |
| Shape | `slope` | 0..1 | steepness against the six neighbours |
| Climate | `temperature` | 0..1 | latitude plus noise, lowered by altitude |
| Climate | `moisture` | 0..1 | noise, raised near water |
| Soil and cover | `fertility` | 0..1 | farm quality of the soil (section 4, step 6) |
| Soil and cover | `forest` | 0..1 | tree density |
| Water | `waterDistance` | tiles, capped | distance to the nearest river or lake tile |
| Water | `coastDistance` | tiles, capped | distance to the nearest salt-water tile |
| Water | `riverFlow` | 0 = none, else > 0 | accumulated upstream flow |
| Water | `flowDirection` | one of 6, or none | where the water on this tile goes next |
| Water | `waterBodyId` | id, or none | which sea or lake the tile belongs to |
| Water | `fish` | 0..1 | fish abundance, non-zero only on water tiles |
| Minerals | `stone`, `ore`, `clay` | 0..1 each | richness; a tile can hold several |
| Derived | `terrain` | one of 17 types | label from the rule table in section 4.1 |

`ResourceDeposit` is removed (a tile no longer has exactly one deposit). `ResourceType` stays as
the category used by `ProvinceStats`. Depletion of minerals and timber is simulation state kept
outside `World`, later (M3).

### 3.1 Terrain types (17)

| Group | Type | Land? | Defense | Movement | Notes |
|---|---|---|---|---|---|
| Salt water | deep ocean | no | 0 | n/a | `coastDistance` at least 4 |
| Salt water | ocean | no | 0 | n/a | shelf and open water |
| Salt water | sea | no | 0 | n/a | gulfs, straits and enclosed salt water |
| Fresh water | lake | no | 0 | n/a | a filled basin |
| Fresh water | river | yes | 0.10 | 2.5 | crossing it is slow; belongs to its province |
| Wet or low land | coast | yes | 0 | 1.0 | beach and low shore |
| Wet or low land | marsh | yes | 0 | 2.5 | low and very wet |
| Wet or low land | fertile plains | yes | 0 | 1.0 | high fertility |
| Open land | grassland | yes | 0 | 1.0 | |
| Open land | steppe | yes | 0 | 1.0 | dry and cool |
| Open land | desert | yes | 0 | 1.5 | |
| Wooded land | forest | yes | 0.10 | 1.5 | |
| Wooded land | jungle | yes | 0.10 | 2.0 | hot and wet |
| High or cold land | hills | yes | 0.20 | 2.0 | |
| High or cold land | mountains | yes | 0.40 | 3.0 | |
| High or cold land | tundra | yes | 0 | 1.5 | |
| High or cold land | snow | yes | 0.10 | 3.0 | permanent ice and snowfields |

*Defense* and *Movement* are the same kind of numbers as in M1 (defender bonus, relative travel
cost, plains = 1). Display symbols for the ASCII map are chosen in the plan.

## 4. Generation pipeline

M1's order stays; changed or new steps are marked.

1. **Heightmap** (unchanged algorithm): continents, relief, sea level. Worlds keep their overall
   shape; their tile types and details change.
2. **Climate** (algorithm unchanged): `temperature` and `moisture` are now kept on each tile.
3. **Hydrology** (new):
   - *Fill depressions.* Priority-flood from the sea edge gives every land tile a drain level. A
     tile whose drain level is clearly above its own elevation is in a basin. Basins of at least
     `LAKE_MIN_TILES` tiles (default 3) and depth at least `LAKE_MIN_DEPTH` (default 0.02) become
     **lakes**; smaller wet basins become marsh.
   - *Flow directions.* Each land tile drains to its lowest neighbour on the filled surface. Ties
     break by tile index; a tiny deterministic tilt from a seeded stream removes flat areas.
   - *Accumulate flow.* Each land tile adds rain proportional to its `moisture` and sums it
     downstream. Tiles at or above `RIVER_MIN_FLOW` (default: tuned by measurement) become
     **rivers**; `riverFlow` keeps the size.
4. **Water classification:** a salt-water tile with `coastDistance` at least 4 is deep ocean; a
   salt-water tile with at least half of the tiles within 5 steps being land is sea; any other
   salt-water tile is ocean. Lakes get their `waterBodyId`; each sea or ocean body gets one.
   `fish` is set from water type and distance to the shore.
5. **Distances:** multi-source breadth-first searches fill `waterDistance` and `coastDistance`.
6. **Soil and cover:**
   - `fertility` rises with moisture and a mild temperature, gets a floodplain bonus near rivers
     and lakes, and falls with slope, altitude, cold and dryness.
   - `forest` follows moisture and temperature, and is reduced on steep or high ground and on
     river tiles.
7. **Minerals:** `stone` and `ore` follow relief and elevation (mountains and hills are rich), with
   ore a rarer, clumpier noise layer; `clay` follows water (river banks, lake shores, low coasts).
8. **Terrain labels:** the rule table in section 4.1 assigns the type.
9. **Provinces and start placement:** as M1, with the changes in section 6.

All randomness comes from named `RngStreams` as in M1, so the same seed gives the same world.

### 4.1 Label rules (first match wins; thresholds are *default*)

| # | Condition | Type |
|---|---|---|
| 1 | tile is in a lake basin | lake |
| 2 | salt water, `coastDistance` ≥ 4 | deep ocean |
| 3 | salt water, land share within 5 steps ≥ 0.5 | sea |
| 4 | salt water | ocean |
| 5 | `riverFlow` ≥ `RIVER_MIN_FLOW` | river |
| 6 | temperature < 0.12, or elevation ≥ 0.85 and temperature < 0.30 | snow |
| 7 | relief in the top 7% of land | mountains |
| 8 | relief in the next 15% of land | hills |
| 9 | `coastDistance` = 1 and elevation within 0.03 of sea level | coast |
| 10 | temperature < 0.30 | tundra |
| 11 | moisture < 0.22 and temperature ≥ 0.45 | desert |
| 12 | moisture < 0.35 | steppe |
| 13 | moisture ≥ 0.75, low ground, `waterDistance` ≤ 1 | marsh |
| 14 | temperature ≥ 0.70 and moisture ≥ 0.65 and `forest` ≥ 0.5 | jungle |
| 15 | `forest` ≥ 0.5 | forest |
| 16 | `fertility` ≥ 0.65 | fertile plains |
| 17 | otherwise | grassland |

## 5. Guarantees (each is a test)

- No river flows uphill on the filled surface, and every river reaches the sea or a lake.
- Lakes are inland; no lake touches the ocean.
- Rivers exist on every default-size world, and the river count stays inside a measured band over
  many seeds. The same holds for lakes.
- Every land tile has a finite `waterDistance` and `coastDistance` (capped, never negative).
- Every attribute is inside its stated range.
- Same seed gives the same world and the same `fingerprint()`; the fingerprint covers the new
  fields. Old seeds make different worlds; no saves exist yet.
- The type list and the label rules agree (a tile's stored type equals what the rules give from
  its stored numbers).

## 6. What changes around the model

- **`ProvinceStats` and `ResourceType` keep their shape.** Only `ProvinceStats.compute(...)`
  changes its inputs. The existing keys are filled from the new numbers: timber counts tiles with
  `forest` above a threshold; stone, ore and clay count tiles above a richness threshold and sum
  the richness; fertile soil sums quality; fish counts fish-bearing water tiles.
  `ForageCapacity`, `Camp` and every M2 system stay unchanged.
- **Water ownership.** Rivers and lakes belong to the province they lie in. Deep ocean, ocean and
  sea stay unowned. A province's fish count includes its river and lake tiles plus the salt-water
  tiles within 1 step of its land.
- **Start placement keeps its logic** (tiers, spread, forage floors) and gains one rule: a
  founding province must have fresh water (a river or lake within 3 tiles of its centre). This
  makes the M2 assumption "drinking water exists" true, and feeds the water need later.
- **Tooling.** The ASCII renderer shows all 17 types with a legend; the world report adds river
  count, lake count and a per-type table.
- **M2 re-calibration.** After the new maps exist, the 30-seed sweep and the forage floors (45
  strong, 30 basic) from M2 are re-checked. If extinctions or invariant failures appear, the
  floors are tuned, not the formulas. The sweep numbers are recorded in the plan.

## 7. Out of scope for this milestone

Bridges and fords, river trade and navigation, floods and erosion, seasons, rivers on hex edges,
sea-level change, per-tile depletion of minerals and timber (simulation state, M3).

## 8. Edits made to the main spec

- Section 4.2 steps 2 to 5 are replaced by a short summary that points to this document.
- The modules table (section 3.1) drops `ResourceDeposit`.
- Section 15 gains the M2.5 row; section 16 no longer lists rivers and lakes as deferred.
