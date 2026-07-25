# G4-④ — CompanyUI (select-a-connection)

Session log. Worktree `C:\dev\lux2\.claude\worktrees\g4-4-company`, branch `g4-4-company`.
Spec: `REMAKE_SPEC - UI_EnergyHub + UI_company + UI_Tabs + tabArea.md` §4 · `REMAKE_DELTA - interface.md` §7.
Touches backend **and** frontend, so the gate is `:merged:test` (incl. both anchors) + `npm run build` + svelte-check + a live browser check.

## Coverage statement

**CompanyUI: 13 of 43 controls live, 30 disabled-honest, rest scheduled.**

The denominator is measured, not quoted: the remake's `UI_company/Levels/Level.level.xml` carries **40 `<Control>` elements** (re-derived here with an XML parse — matches the G2 verify count) **plus 3 hand-drawn composite controls** with their own `OnClickCode` (`gr_simulateYearToCalculateKPIs`, `button_errorOK`, `gr_GCisPausedScreenText`). 40 + 3 = 43. All 43 are emitted by the server and rendered on screen; a pinned test fails if one is dropped.

| # | Numbers | |
|---|---|---|
| Controls emitted / declared | **43 / 43** | `CompanyCatalogTest.catalogueEmitsAllFortyThreeControlsOfTheScreen` |
| Live (wired to the engine) | **13** | of which 9 mutate physics, 4 are navigation/run chrome |
| Disabled-honest (shown, off, reason on screen) | **30** | every one carries a reason > 20 chars, asserted |
| Backend tests | **8 new, 8 green** | `energy.lux.catalog.CompanyCatalogTest` |
| Frontend build | exit 0, **1.95 s** vite · svelte-check **0 errors / 1 warning** | the known `ControlPanel.svelte:21` |
| New labels through `labels.ts` | **15** | zero hardcoded UI strings added |
| Company connections in the businesspark demo | **221** of 225 GCs are `GCUtility` | |

### The 13 live controls

| id | what it does | path |
|---|---|---|
| `sl_GCCapacityCompany` | contracted delivery capacity (kW) | `CompanyEffects.setGCCapacity(GC, v, "DELIVERY")` — verbatim port |
| `sl_GCCapacityCompany_Feedin` | contracted feed-in capacity (kW) | same, `"FEEDIN"` |
| `sl_rooftopPVCompany` | rooftop PV (kWp) | `CompanyEffects.setPVSystem` + `addPVAsset` — verbatim port |
| `sl_batteryCompany` | battery (kWh) | `CompanyEffects.setBattery` — verbatim port |
| `sl_electricityDemandCompanyReduction` | electricity saving (%) | `SliderEffects.setDemandReduction(em, v, [GC])` |
| `sl_heatDemandCompanyReduction` | heat saving (%) | `SliderEffects.setHeatDemandReduction(em, v, [GC])` |
| `sl_mobilityDemandCompanyReduction` | transport saving (%) | `SliderEffects.setMobilityDemandReduction(em, v, [GC])` |
| `cb_curtailmentCompany` | curtailment on/off | `SliderEffects.setCurtailment(em, b, [GC])` |
| `cb_smartChargingCompany` | smart charging (MAX_POWER / SIMPLE) | `SliderEffects.setChargingAttitude(em, [GC], …)` |
| `cb_selectGC` | the owner's other company connections | `f_setComboBoxOwnedGC` order + wording |
| `button_returnToMainUI` | back to the area | — |
| `gr_simulateYearToCalculateKPIs` | recompute the year | every POST already runs one rapid run |
| `button_errorOK` | dismiss the refusal message | — |

**Why the five collection-level effects count as faithful per-GC:** the company ActionCode for each of them *is* the loop body of its collection sibling over one connection (two of the five, heat- and transport-saving, are documented in `SliderEffects` with `UI_company Level.level.xml:635 / :1694` as their source). So they are called with a single-element list rather than duplicated — same code path, same anchors.

### The 30 disabled-honest controls, with the measured reason

| group | n | reason (shown on screen, shortened here) |
|---|---|---|
| `button1/2/3` | 3 | AnyLogic-only agent navigation ("Go to GC/Building/Owner in engine") — no web equivalent |
| `rb_scenariosPrivateUI` | 1 | per-company scenarios come from `p_scenarioSettings_Current/_Future`; that class is not ported |
| `rb_heatingTypePrivateUI` | 1 | the source's own per-GC `f_setHeatingType` builds five heat assets and is not ported. The collective `f_setHeatingSystems` exists but is *different code* — using it silently would change behaviour, so it stays off |
| 9 vehicle sliders | 9 | standing do-not-expose decision: the replacement while-loops in `f_set*VehicleSliders` can loop forever; the remake changes nothing there (`REMAKE_SPEC - tabMobility`, §DE 7 GEBLOKKEERDE) |
| 3 trip-config open buttons + 12 trip-config dialog controls | 15 | the 7×24 driving-pattern writer (`f_confirmVehicleTripsConfiguration`) is not ported and has no endpoint |
| `gr_GCisPausedScreenText` | 1 | per-connection activate/pause: `f_setActive` exists, an endpoint does not. Scheduled |

Deliberate deviation from the original, same as screen ②: the AnyLogic screen shows all 43 as if they worked. Here the 30 are shown **disabled with the reason**, so the gap is auditable instead of invisible. Flip `served` on the server row and the control goes live — no markup changes.

## What was built

1. **`CompanyEffects.java`** (new) — the three per-GC mutation bodies that have no collection-level twin, ported verbatim from `UI_company/Code/Functions.java`: `f_setGCCapacity` (::1713537591117), `f_setBattery` (::1713537591121), `f_setPVSystem` (::1713954180112) + `f_addPVAsset` (::1715952034311). Only the AnyLogic UI tail is stripped (`f_setScenario(2)` + `f_setSimulateYearScreen()`), which is the same declared stripping `SliderEffects` uses; the server does one batched `f_runRapidSimulation` instead. Plus the four readers the sliders need (installed PV, installed battery, roof-PV potential, the three savings percentages per GC).
2. **`CompanyCatalog.java`** (new) — the 43-row registry, served as data, with per-control `served` / `reason` / `source` and the ranges the source computes (`f_setGCCapacitySliderPresets`: 0..physical capacity; `f_setPVSliderPresets`: baseline PV .. roof potential with the flat-roof `+1000` guard; `f_setBatSliderPresets`: baseline .. `max(2×min, 1000+1000·ceil(PV/1000))`; the three savings sliders −50..50). `applyValues` has a fixed application order and ignores anything not served.
3. **`CatalogServer.handleCompany`** — `GET /company?dataset=..&id=..` (the catalogue) and `POST /company` (the GC-addressed mutation). The POST answers with the normal results payload **plus** `company` (re-read catalogue) and `appliedCompanyValues`, so one round trip updates the company panel and the area panels together, and an ignored id is visible instead of silently swallowed. Additive; marked PROVISIONAL under Erik's API design (issue #2) exactly like `/geo`.
4. **`CompanyPanel.svelte` + `company.ts`** (new) — the screen. Live controls per group; the 30 blocked ones rendered **in their own widget form, disabled**, each with its reason (a disabled slider still looks like a slider). Per-connection results come from the same `GET /scope` and the same chart builders as the map-click detail panel — no second chart implementation. A "Toon bronfuncties" toggle prints `<controlId> → <source function>` under every control, so the screen can be audited against the AnyLogic XML by name.
5. **Wiring in `App.svelte`** — when the clicked connection is a `GCUtility` (the `type` key `/results` serves since G3-U6), the right panel offers two views: *Aansluiting* (the existing scope panel, untouched) and *Bedrijfsscherm*. Additive: no existing behaviour changes, and the switch only appears where the engine sees a company.

## Two engine facts found and pinned, not fixed

- **`J_ConnectionMetaData.setCapacities_kW` writes before it validates.** It sets its three fields and *then* throws "contract capacities can never be higher than physical" — so a rejected write leaves the connection carrying the impossible value and skips the parent-coop propagation. Verbatim-ported code stays verbatim; instead `CompanyCatalog` validates the **whole batch first** and answers 400, so the setter is never handed a value it will reject. Both the wart and the guard are pinned by tests (`theEngineItselfCapsAContractAtThePhysicalCapacity`, `anImpossibleCapacityIsRefusedBeforeTheModelIsTouchedAtAll`).
- **`cb_selectGC` is wired but the demo data never exercises it.** Measured over all 221 company connections of the businesspark demo: **every** owner has exactly one `GCUtility` connection, so the dropdown never shows more than one option. It is still rendered (with that sentence under it) rather than hidden — hiding it would make the data gap invisible.

## Live verification (dev server :5191, engine :8085, DOM evidence only)

Same method as screen ②: WebGL screenshots freeze, so everything below was read from the DOM with `javascript_tool`; map clicks were synthesised as real `MouseEvent`s on the MapLibre canvas at the building's projected centroid.

| check | evidence |
|---|---|
| company GC selected → the view switch appears | pand `0505100000066916` → `[data-testid=company-view-switch]` present |
| **two different company GCs give different per-GC results** | `addressuid.0505010000093912` (Saffier 302): verbruik **1.073 MWh**, import 1.397 MWh, piek afname **278,9 kW** · `addressuid.0505010000099409` (Heliotroopring 880): verbruik **410 MWh**, import 533 MWh, piek afname **106,5 kW** |
| a per-GC slider really moves that connection | PV 0 → 139 kWp on `…087385`: productie **0 → 149 MWh**, export **0 → 51 MWh**, zelfverbruik **0 → 98 MWh**, piek teruglevering **0 → 95,6 kW**. Back to 0 → every number returns to its original value exactly |
| the slider range is the source's | that GC's PV max is **139 kW** = `p_avgRatioRoofPotentialPV × roofArea × p_avgPVPower_kWpm2`; the browser clamps a larger request to it |
| a saving is the saving it says | electricity saving 20 % on `…099409`: verbruik **410 → 328 MWh** (−20,0 %), import 533 → 451, piek **106,5 → 85,2 kW** |
| the whole model follows, from the same POST | model consumption **47786,55129723124 → 47704,61902558174 MWh** (−81,9 MWh ≈ 20 % of 410), scenario chip flips to **Custom** |
| the sankey changes with it | GC `1115`, PV 50 → 900 kWp: selfConsumed **37,687 → 306,262 MWh**, importElectricity **2554,421 → 2285,846 MWh**; model produced 37983,879498 → 38892,733827 MWh with consumption unmoved at the anchor |
| the engine refuses an impossible contract | `POST /company {sl_GCCapacityCompany: 99999}` → **400** `"… is outside [0, 1750.0] — a contracted capacity can never exceed the physical capacity"` |
| 30 blocked controls, all explained | 30 rows, **30** reason elements, 18 `input[disabled]` + 18 `button[disabled]` |
| coverage sentence on screen | `13 van 43 knoppen van dit scherm werken; 30 staan uit met reden.` |
| console | 0 errors |

## Colourblind rule

No state on this screen is carried by colour alone. A blocked control shows **four** cues: a padlock icon, the word "uit", the reason as text, and the native `disabled` state (which also stops keyboard focus). The live/blocked split is a heading + a count in words, never a colour legend.

## Not in this unit

- The 9 vehicle sliders and the trip configurator — blocked by the standing do-not-expose decision and by unported code, both stated on screen.
- Per-company scenarios (`rb_scenariosPrivateUI`) — needs the `p_scenarioSettings_*` port.
- Per-GC heating-type switch — needs `f_setHeatingType` ported; substituting the collective function would be a silent behaviour change.
- Per-connection activate/pause — `f_setActive` exists, an endpoint does not.
- Capacity sharing: `CapacitySharingEffects` is ported and unit-tested but has **no HTTP endpoint**; the company screen does not expose it. (Noted because the session brief assumed `POST /capacity-sharing` already existed — it does not; the GC-addressed mutation pattern is introduced here for the first time by `/company`.)
