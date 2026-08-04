# G4-③ — GC filter, group select, FILTER mode

Session log. Worktree `C:\dev\lux2\.claude\worktrees\agent-aea727af2114aa8de`, branch `g4-3-gc-filter`.
Spec: `REMAKE_SPEC - Zero_Interface shell.md` §6 (GC filter / group select), §7 (OL_UIMode FILTER), §2.1 rows 13–15.
Source read back line-by-line in `C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\Agents\Zero_Interface\Code\Functions.java`.
Frontend only — no backend file touched, so the gate is `npm run build` + svelte-check + a live browser check.

## Numbers

| | |
|---|---|
| Filter registry | **13 rows** = 10 `OL_FilterOptionsGC` values attested in the source + 3 lux2 rows |
| Live today | **5 of the 10** source values (2 on the engine's GC class, 2 off the map, 1 derived) |
| Blocked-honest | **5** (DETAILED, NONDETAILED, HAS_TRANSPORT, HAS_EV, SELECTED_NEIGHBORHOOD) |
| lux2 rows | 4 entries from 3 defs (GC_TYPE expands per class present, CONSUMPTION_ABOVE, PEAK_ABOVE, NET_EXPORTER) |
| Labels through the table | **62 new** (83 → **145** rows) — zero hardcoded UI strings added |
| UI modes implemented | **2 of 7** (DEFAULT from G4-②, FILTER from this session) |
| Build | exit 0, **1.78 s** vite + svelte-check **0 errors / 1 warning** (the known `ControlPanel.svelte:21`) |
| Collective vs sum, BP 3 GCs | **1164.888 kW** collective vs **1233.622 kW** sum of the three peaks |
| Collective vs sum, WW 5 GCs | **106.974 kW** vs **111.852 kW** |
| GC leak check | 225 → 225 (BP) and 719 → 719 (WW) before/after `/coop`; model KPIs byte-identical |

## The enum, honestly

The `OL_FilterOptionsGC` **definition is not in the `_alp` export** — same situation the G2 spec records for
`OL_UIMode` (results-repo-owned; only usages are exported). So this port carries exactly the **10 values that
are attested**, harvested from `Zero_Interface/Code/Functions.java` and `Variables.xml`
(`map_filterOptionUINames`, r.2668-2679, the source of all ten Dutch names verbatim). The brief mentioned 13
enum values; three of them cannot be named from the material on disk, so nothing was invented to fill the gap.
The registry's own 13 rows are 10 + 3 lux2 — a coincidence of count, not the enum.

## What each row runs on

| row | source | what it reads |
|---|---|---|
| HOUSES / COMPANIES | **engine** | `/results.type` (G3-U6) = `GCHouse` / `GCUtility`, i.e. the source's own `instanceof` test |
| GRIDTOPOLOGY_SELECTEDLOOP | **engine** | the `/geo` parent chain up to SUBMV/MVMV/HVMV — `f_selectGridLoop`'s walk |
| MANUAL_SELECTION | **engine** | map clicks, two collections (selected / deselected), subtractive |
| HAS_PV | **derived** | jaaropwek > 0 stands in for the PV asset-flow test; the guard half is exact |
| DETAILED / NONDETAILED | blocked | `p_owner.p_detailedCompany` — `/results` serves no owner |
| HAS_TRANSPORT / HAS_EV | blocked | `c_vehicleAssets` / `c_electricVehicles` — no asset list in the bulk payload |
| SELECTED_NEIGHBORHOOD | blocked | REGION GIS objects — `/geo` v2 serves nodes, connections, buildings; no regions |
| GC_TYPE (lux2) | engine | one menu entry per GC class the dataset actually contains |
| CONSUMPTION_ABOVE / PEAK_ABOVE / NET_EXPORTER (lux2) | engine | the six scalars `/results` serves per connection |

**The HAS_PV guard is the nice one.** The source reads
`GC.c_connectedGISObjects.size() > 0 && …activeAssetFlows.contains(pvProductionElectric_kW)` with the comment
"to prevent selecting slider PVGC". On bedrijventerrein **9** connections produce; `SF1`, `SF2` and `WF1` are the
slider solar/wind farms and the engine gives them **no GIS object at all** (they are absent from both
`/geo.connections` and `/geo.buildings`). So the guard reproduces exactly, with engine data, and the filter
returns the **6** rooftop-PV connections `1115 1120 1121 1126 1128 1133` — not 9.

## Blocked-honest, as G4-② established it

Every blocked row is **shown, disabled, with the missing field named on screen**
(`data-testid="filter-blocked-note"`), instead of being omitted the way the original omits an option whose
presence gate fails. Same deviation, same reason: the gap becomes auditable. Flip one field in
`lib/filters.ts` when the backend serves it — nothing else changes.

The panel also prints the **type census it built its options from** (`data-testid="filter-type-census"`):
bedrijventerrein `225 aansluitingen · 221× GCUtility · 3× GCEnergyProduction · 1× GCPublicCharger`, woonwijk
`719 aansluitingen · 705× GCHouse · 8× GCPublicCharger · 6× GCUtility`. That census is what the `GC_TYPE` rows
expand from, so a project with a fifth GC class gets a fifth filter without a code change (issue #5).

## Faithful semantics that are easy to get wrong, and were tested

- **Stacking** (`f_applyFilter` r.960-966): the first filter starts from all active connections, every later one
  intersects the running selection. Measured: COMPANIES 221 → + CONSUMPTION_ABOVE(100 MWh) = 37.
- **Removal** (`f_removeFilter` r.1222): drop one, re-apply the remainder **from scratch** — so one function
  covers add, remove and reorder. Measured: removing COMPANIES from that stack leaves 37.
- **Zero is not allowed** for a non-interactive filter: it is REVERTED and the user gets the verbatim
  `Geselecteerde filter geeft geen resultaten. De filter is gedeactiveerd.` Measured twice (HAS_PV + a charger
  type on BP; PEAK_ABOVE 250 kW on woonwijk, whose largest peak is 76.8 kW).
- **Zero IS allowed** for an interactive filter with an empty picker set — it prompts instead. Measured:
  `Selecteer een lus` + `Geen lus geselecteerd.`
- **Manual selection is a toggle, not an add** (`f_selectManualFilteredGC` r.1435): clicking a building whose
  connections are already selected DESELECTS them into `c_manualFilterDeselectedGC`. Measured: 2 buildings
  clicked → 2 selected; re-clicking the first → `1 handmatig toegevoegd · 1 afgevinkt`, selection 1.
- **Picking a non-manual filter clears the manual one first** (`f_setFilter` r.1098-1100).
- **`cb_filterOptions` snaps back to `-`** after every pick (`setValueIndex(0, false)`).
- One deliberate deviation, stated in the code: while dragging a lux2 **threshold**, a zero result does not
  revert the row (every keystroke would otherwise throw the filter away) — the zero stands and the message shows.

## The engine join, not the static file

The filter uses `/geo` v2 (`buildings[].gridConnectionIds` = `c_containedGridConnections`), so the map click →
connection step no longer goes through `data/<ds>.buildings.geojson`. Measured difference: the engine joins
**219/219** ids on bedrijventerrein and **711/711** on woonwijk, where G4-②'s static join reached 208 of 219.
A concrete divergence caught during verification: pand `0505100000036813` → the engine says connection `1123`,
the static geojson said `addressuid.0505010000090958`. (The map still *draws* the static footprints; switching
the drawn layer to engine polygons is not this unit.)

## Live verification (dev :5187, engine :8080, DOM evidence only)

WebGL screenshots freeze, so everything below was read from the DOM / MapLibre with `javascript_tool`, the
trap G4-② documented.

| check | evidence |
|---|---|
| enter FILTER mode | `data-uimode="FILTER"`, title `FILTERMODUS`, panel header `MAAK EEN SELECTIE VAN GEBOUWEN` |
| scenario blocker | `filter-blocker` renders `In filtermodus kun je geen scenario instelling aanpassen` |
| menu is data-driven | BP: HOUSES disabled (0 GCHouse), COMPANIES enabled; WW after the switch: HOUSES enabled → **705** |
| blocked rows | 5 options `disabled=true`, 5 reason notes rendered as text |
| **3-GC selection by filter** | `PEAK_ABOVE` at 250 kW → **3** (`1133`, `1115`, `addressuid.0505010000093912`) |
| grouped results | kicker `Selectie (groep aansluitingen)`, `3 aansluitingen samengeteld door de engine` |
| collective KPI | `Piek afname 1.164,9 kW collectief` — sum of the three individual peaks is 1233.6 kW |
| no GC leak | `/results` 225 before and 225 after the `/coop` call; model KPIs byte-identical |
| clear selection | `Verwijder alle filters` → 0 active, `Geen Actieve Filters.`, results back to the area |
| **multi-select 2 buildings on the map** | manual mode on (`Selectie voltooien`, `(De)Selecteer gebouwen`), 2 pand clicks → selection 2, `houses-sel` filter carries **both** pandids |
| deselect by re-click | third click → `1 handmatig toegevoegd · 1 afgevinkt`, selection 1 |
| loop picker | click → `Geselecteerde lus: T34` (2); second loop → `Meerdere lussen geselecteerd.` (20); T0.2 alone → 27 |
| threshold tuning | WW `CONSUMPTION_ABOVE` 100 MWh → 1 (single-connection scope) → 30 MWh → 5 (group scope) |
| console | 0 errors |

## Bug found and fixed during verification

**Filter state survived a dataset switch.** Loop ids picked on bedrijventerrein stayed in
`c_filterSelectedGridLoops` after switching to woonwijk, matched nothing there, and every subsequent filter was
rejected by the zero rule — HOUSES on woonwijk returned 0 instead of 705. A dataset switch is a model reload in
the original, so all filter collections now reset with it. Caught only because the woonwijk numbers were checked
against the measured census rather than eyeballed.

## Not in this unit

- SELECTED_NEIGHBORHOOD needs REGION GIS objects in `/geo` — one backend addition, then flip one field.
- DETAILED / NONDETAILED / HAS_TRANSPORT / HAS_EV need owner + asset fields in `/results` — same.
- EHUBSELECTION shares FILTER's map-click case in the source; G4-⑤ can register its handler against the same
  pickers.
- The drawn building layer still uses the static geojson (the filter does not).
