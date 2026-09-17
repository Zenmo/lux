# CompanyInputs — findings and plan

Handoff note. Originally written 2026-09-17 against `UI_service_catalog_cleanup`; revised 2026-09-17 on
branch `companyUI-Inputs` after a second pass over the engine. Line numbers accurate at commit `696b319`.

**Question asked:** the main-interface inputs were refactored into `ElectricityInputs` / `HeatInputs` /
`MobilityInputs` behind an `InputCatalog`. The per-company dashboard (`UI_company`) still runs on the old
`CompanyCatalog`. Should its inputs become a `CompanyInputs` class in the same style, or be folded into the
existing three domain classes by category?

**Answer:** a separate `CompanyInputs`, in Java, under `uiservices/inputs/`. The reason is de-duplication,
not file size — see §2.

**The single most important finding of the revision is §6:** `CompanyCatalog.Baseline` re-derives a record
the engine already carries per company (`J_scenario_Current`). Reading that record instead deletes the
baseline cache, settles one of the three open decisions, simplifies the nine vehicle sliders, and fixes a
live bug. Read §6 before planning any of the rest.

Everything below is verifiable from the code; paths and line numbers are given so it can be re-checked
rather than trusted.

---

## 1. Background: what the main interface looks like after the refactor

One definition source, three consumers:

- **Definitions** — `InputDef` records built in
  `backend/UIService/src/main/java/energy/lux/uiservices/inputs/{Electricity,Heat,Mobility}Inputs.java`.
  Each carries its own `reader`, `effect` and optional `range`, so a control's metadata and its physics
  travel together.
- **Aggregation** — `InputCatalog.forProject(em, project)` concatenates the three lists. It also owns
  `currentValues`, `currentRanges`, `applyValues`, `applyScenario`.
- **Serialization** — `backend/UIService/src/main/kotlin/energy/lux/mapper/CatalogMapper.kt` reads the
  `InputDef` record components and does **layout only** (`GROUP_ORDER`, tab/group nesting, DTO shaping).
- **Physics** — `inputs/engineinterfaces/{electricity,heat,mobility}/*.java`, one class per effect family,
  each a verbatim port of the AnyLogic function it replaces.

Adding a control is one edit, in one file.

---

## 2. What the company screen looks like today — the actual problem

Company-control knowledge lives in **three** places:

| Where | What it holds | Called by |
|---|---|---|
| `uiservices/catalog/CompanyCatalog.java` → `toMap` | all 43 control definitions → `Map<String,Object>` | **nothing in production** — only `CompanyCatalogTest` |
| `kotlin/energy/lux/mapper/CompanyMapper.kt` | all 43 control definitions → typed DTOs | `SimulationSession:441,474` — the live `GET /company` |
| `CompanyCatalog.applyValues` | a hardcoded ordered id list + `switch` | `SimulationSession:468` — the live `POST /company` |

`CompanyMapper.kt`'s own header states it: *"Same document as `CompanyCatalog.toMap` — same groups, same 43
controls, same field names"*. The read path was reimplemented in Kotlin during the http4k migration and the
Java original was left behind.

Consequences:

- Adding one control means editing three files.
- The read and write paths hold **independent** copies of the id list, in different languages.
- `CompanyCatalogTest` (in `demo/backend`) exercises `CompanyCatalog.toMap` — **the path production does not
  use.** The live path has no equivalent document test.

### The two copies have already drifted

Not hypothetical. `CompanyMapper.kt:159`, `:178` and `:189` still emit `source` strings naming
`SliderEffects` — a class that no longer exists anywhere in the repo. The Java original at
`CompanyCatalog.java:532-534` was updated to `ElectricityReductionIncreaseSlider` /
`HeatReductionIncreaseSlider` / `MobilityReductionIncreaseSlider`; the Kotlin copy was not. Nothing caught
it, because the only document test points at the dead path.

Smaller, same cause: `toMap` emits radio and checkbox `value` as `Integer`, `CompanyMapper` as `Double`. The
"same document" claim is not literally true either.

`CompanyCatalog` also still owns things that are genuinely live and must survive any refactor:
`Baseline`, `snapshot(gc)` (`SimulationSession:440,458`), `TOTAL_CONTROLS`, and `applyValues` — though §6
retires `Baseline` and `snapshot`.

Verify with:

```bash
grep -rn "CompanyCatalog\.\|CompanyMapper" --include=*.java --include=*.kt backend demo | grep -v "/build/"
```

```bash
grep -rn "SliderEffects" --include=*.java --include=*.kt backend demo | grep -v "/build/"
```

---

## 3. Java or Kotlin?

**Java, in `uiservices/inputs/`, next to the other `*Inputs` classes.** It is domain logic, not
serialization. The three sibling classes live there and the Kotlin mappers already reach into them.

Do not rewrite it in Kotlin on the assumption that "everything is moving to Kotlin". The migration is
partial, and not along the read/write axis:

- `GET|POST /company`, `/catalog`, `/capacity-sharing`, `/coop`, `/custom-gc`, `/results` are on http4k
  (`server/ApiServer.kt:100-127`).
- **`POST /values` — the main interface's write path — has not migrated at all.** It is still the legacy
  `com.sun.net.httpserver` handler at `uiservices/server/CatalogServer.java:57`, and it is the only caller
  of `InputCatalog.applyValues` (`CatalogServer.java:183`).

So `InputCatalog.applyValues` and `CompanyCatalog.applyValues` are reached from two different servers and
will stay different for a while. That is an argument for §7's "keep the company apply semantics", not
against it.

**No new DTOs are needed.** The POST path already has them end to end:

```
CompanyPostEndpoint.kt
  → decodes body into  CompanyRequest(id, values: Map<String,Double>, tripConfig: TripConfigRequest?)
  → SimulationSession.updateCompany(request)        // Kotlin, typed
  → returns            CompanyUpdateResponse(results, company, appliedCompanyValues, appliedTripConfig)
```

All four are `@Serializable @JsExport` in `backend/shared/src/commonMain/kotlin/energy/lux/dto/Company.kt`.
`CompanyInputs.applyValues(em, gc, values)` slots in exactly where `CompanyCatalog.applyValues` is called
today (`SimulationSession:468`) — same signature, same return.

The `List<String>` return is surfaced as `appliedCompanyValues`; the frontend contract lets it tell an
applied id from an ignored one. Keep it. (One known inaccuracy in it — see §10.)

---

## 4. Why not fold company inputs into ElectricityInputs / HeatInputs / MobilityInputs

**The category overlap is superficial.** The company screen's groups are

```
identity / scenario / grid / electricity / heat / mobility / tripconfig / run
```

Those are **screen sections**, not the domain axis. Only three of the eight line up with the domain classes;
`identity`, `grid`, `tripconfig` and `run` have no home in one at all.

**What is genuinely shared is the effect, not the category — and it is already shared.** `CompanyCatalog`
imports from `inputs.engineinterfaces.*` and calls the same physics with a one-element list
(`List<GridConnection> one = List.of(gc)`):

```java
case "cb_curtailmentCompany"                -> CurtailmentCheckbox.setCurtailment(em, v != 0, one);
case "sl_electricityDemandCompanyReduction" -> ElectricityReductionIncreaseSlider.setElectricityDemandReduction_pct(em, v, one);
case "sl_heatDemandCompanyReduction"        -> HeatReductionIncreaseSlider.setHeatDemandReduction_pct(em, v, one);
case "sl_mobilityDemandCompanyReduction"    -> MobilityReductionIncreaseSlider.setMobilityDemandReduction_pct(em, v, one);
case "cb_smartChargingCompany"              -> SmartChargingInput.setChargingAttitude(em, …, one);
```

The main interface passes a collection; the company screen passes a single-element list.
**`engineinterfaces` is already the shared layer between the two screens, and it works.** Per-GC-only
physics (`setGCCapacity`, `setPVSystem`, `setBattery`) sits in `CompanyEffects`, the company analogue of
`engineinterfaces`. Nothing needs to move.

---

## 5. Sizing: 21 of the 43 controls are input-shaped, and `CompanyInputs` owns 20 of them

`CompanyCatalog.TOTAL_CONTROLS = 43`. Writable through `applyValues`:

| Group | Controls | Writable |
|---|---|---|
| identity | 5 (combo + 4 buttons) | 0 |
| scenario | 1 radio | 1 — **out of scope, see below** |
| grid | 2 sliders + 1 checkbox | 3 |
| electricity | 3 sliders | 3 |
| heat | 1 radio + 1 slider | 2 |
| mobility | 1 slider + 1 checkbox + 9 vehicle sliders + 3 buttons | 11 |
| tripconfig | 12 (dialog rows) | 0 — these write via the separate `tripConfig` key of `POST /company` |
| run | 3 composites | 1 (`gr_GCisPausedScreenText`) |
| **total** | **43** | **21** |

The 21 = the 12 ids in the ordered list inside `applyValues` + the 9 vehicle sliders.

The trip-config row is confirmed independently by the wire contract: `TripConfigRequest` is its own DTO field
on `CompanyRequest`, separate from `values`, handled by `SimulationSession.applyTripConfig` and never routed
through `applyValues`. Those 12 controls are a dialog, not inputs.

**Scenarios are out of scope for this work.** `rb_scenariosPrivateUI` and everything behind it
(`CompanyScenario.applyCurrent` / `applyFuture`) is not touched. It still has to be *applied* — it must run
first, see the ordering note in §7 — so move its `case` branch into `CompanyInputs.applyValues` verbatim, but
do **not** model it as an `InputDef` and do not rework its option handling.

**So `CompanyInputs` owns 20 `InputDef`s, its `applyValues` handles 21 ids, and the other 22 controls stay
presentation in `CompanyMapper`.** Do not force buttons, dev-nav links or the trip-config dialog into
`InputDef` — that is the same category error as folding company inputs into `ElectricityInputs`, in the
other direction.

---

## 6. `Baseline` is a re-derivation of an engine record that already exists

**This section replaces the "there is no `J_CompanyScenarioSettings`" reasoning in `CompanyCatalog`'s class
comment, which is wrong.**

`CompanyCatalog`'s header says the source computes slider ranges from `p_scenarioSettings_Current`, that the
class "is NOT ported to lux2", and that a `Baseline` snapshot stands in for it. It *is* ported, under a
different name: `energy.lux.engine.dataclasses.J_scenario_Current`. Its own comment explains why it was
missed — *"Dormant until the apply/dispatch land"* — which was true when G4-4 was written and is not now.

Field for field:

| `CompanyCatalog.Baseline` | `J_scenario_Current` |
|---|---|
| `pv_kW` | `currentPV_kW` |
| `battery_kWh` | `currentBatteryCapacity_kWh` |
| `delivery_kW` | `currentContractDeliveryCapacity_kW` |
| `feedin_kW` | `currentContractFeedinCapacity_kW` |
| `physical_kW` | `currentPhysicalConnectionCapacity_kW` |

Plus `currentHeatingType` and the nine vehicle counts.

**It is present for every company connection.** Both loaders create it unconditionally at the top of their
per-company init (`GenericCompanyBuilder.java:111`, `ZormCompanyBuilder.java:374`), and the only other
`add_UtilityConnections()` caller is `EnergyModel.createGridConnectionDuringRuntime`, which `CustomGcService`
invokes only for `GCEnergyProduction` and `GCGridBattery`.

**It is immutable after load.** Every `setCurrent*` call in the repo is in one of the two loaders:

```bash
grep -rn "\.setCurrent[A-Za-z_]*(" --include=*.java --include=*.kt backend demo | grep -v "/build/"
```

**The rest of the codebase already reads it.** `VehicleScenario.companySliders:224` uses it for the nine
vehicle presets; `CompanyPVSlider.java:84` uses `getCurrentPV_kW()` as the main interface's company-PV floor.
The company screen is the odd one out.

### What switching to it buys

1. **The `companyBaselines` cache disappears.** `SimulationSession:40,440,458` and the `clear()` at
   `CatalogServer.java:164` exist only to re-derive what the model already carries per GC and already swaps
   with the model. This settles the caching question in §9 by making it moot.

2. **It fixes a live bug.** `Baseline` is snapshotted on the *first `GET /company`*, not at load
   (`computeIfAbsent`). The main interface's company-PV slider mutates the same `GCUtility`s. So: raise the
   main UI's company PV, then open the company screen → `sl_rooftopPVCompany`'s **min** is the raised value
   and the user cannot lower it back. Reading `getCurrentPV_kW()` makes the two screens agree on one floor.

3. **Two dead branches go with it.** With a record on every `GCUtility`, `scenarioTracked`
   (`CompanyMapper.kt:98`) is always true, `VehicleScenario.presetsFromLiveFleet` is unreachable from the
   company path, and `boundsSource` is a constant `"scenario-record"`.

### The one thing to verify first

In `ZormCompanyBuilder`, the capacity fields are written at lines 410-412, **inside**
`if (gridConnection.getElectricity().checkHasConnection())`. A company can be created on a gas connection or
an expansion request alone (`ZormCompanyBuilder.java:103`), and such a connection keeps
`currentPhysicalConnectionCapacity_kW = 0.0` — which is the **max** of both capacity sliders. Check against
the businesspark fixture before swapping `Baseline.physical_kW()`; a 0 there collapses
`sl_GCCapacityCompany` and `sl_GCCapacityCompany_Feedin` to a dead range.

(`GenericCompanyBuilder` writes the three capacities unconditionally at lines 116-121, so only the Zorm
survey path is at risk.)

---

## 7. `InputDef` fits, with one extension

`InputDef.Reader` is `double read(EnergyModel em)` — no `GridConnection` parameter. Not a blocker: the domain
classes already capture their collections at construction and close over them. A company input does the same
with one connection:

```java
CompanyInputs(EnergyModel em, GridConnection gc)   // gc captured, like `houses` is; bounds off J_scenario_Current

m      -> CompanyEffects.installedPV_kW(gc)
(m, v) -> CompanyEffects.setPVSystem(m, gc, v)
```

### The ranges are constants, not live ranges

All 20 bounds derive from `J_scenario_Current`, which never changes after load. So they go straight into
`InputDef`'s `min` / `max`, computed once in the constructor. **No `RangeReader` is needed anywhere in
`CompanyInputs`** — unlike the main interface, where heat-pump ceilings genuinely move.

This includes the nine vehicle sliders, which an earlier draft of this note wrongly flagged as the hard case.
`VehicleScenario.f_setVehicleSliderPresets:471` feeds off the static record:

```
maxEVCarSlider         = EV + petroleum + hydrogen + P_MAX_ADDED_VEHICLES
maxPetroleumCarSlider  =      petroleum + hydrogen + P_MAX_ADDED_VEHICLES
minEVCarSlider         = EV        // an EV baked into a quarter-hourly profile cannot be converted away
```

`P_MAX_ADDED_VEHICLES = 20` (`VehicleScenario.java:57`) is the port of `UI_company`'s `p_maxAddedVehicles`:
a class's slider can convert the whole existing fleet of that class **and** create up to 20 brand-new
vehicles. Only the *value* is live — `sliderCount:302` reads the actual assets, plus the preset EV minimum
when `v_hasQuarterHourlyValues`. So: build the `Counters` once in the `CompanyInputs` constructor, capture it
in the nine readers, emit literal min/max. One fleet pass per request, same as today.

Note also that these sliders are **absolute vehicle counts**, where the main interface's vehicle-mix sliders
are percentages. That is a unit difference at the definition site only — `InputDef` already carries `unit`
and arbitrary bounds.

### Apply semantics: keep the company version, it is the better one

`CompanyCatalog.applyValues` pre-validates and rejects the **whole batch**
(`rejectImpossibleCapacities`, `rejectUndefinedChoices`), applies in a fixed order, and returns the applied
ids. `InputCatalog.applyValues` silently ignores unknowns and returns void. `CompanyInputs` keeps the
company behaviour rather than reusing `InputCatalog.applyValues`.

Ordering is load-bearing and documented in `applyValues`: the scenario radio runs **first** (it re-applies a
whole preset, so a slider in the same batch must win over it), the pause toggle runs **last** (it rebuilds
active-asset metadata), and the nine vehicle sliders run after everything else.

### The one `InputDef` extension: `disabledOptions` / `optionReason`

`InputDef` already carries `disabled` / `disabledReason` — the whole-control version of the same idea — so
two nullable fields for the per-option version is a consistent extension, not a new category. Defaults ride
on the existing convenience constructors.

**What it means.** For the heating radio, index 4 ("Custom") is a **read-only sink**: `heatingRadioIndex`
folds five of the ten `OL_GridConnectionHeatingType` members onto it (`NONE`, `HYDROGENBURNER`, `GAS_CHP`,
`CUSTOM`, `UNKNOWN`). Loaded data can put a company in one of those states and the radio will *show* it
selected, but no user may *choose* it, because `f_setHeatingType` has no case for it and would strip the
heating without rebuilding it.

**Why it belongs on the def and not in the mapper.** The write path already enforces exactly this rule with
its own copy of the constant (`rejectUndefinedChoices`, `CompanyCatalog.java:~437`). Leaving the read half
in `CompanyMapper` as a literal `listOf(4)` keeps two halves of one fact in two languages — the precise
failure this refactor exists to remove.

**And the main interface needs it too.** The two "Laad strategie" `ENUM`s in `MobilityInputs` have the same
problem and solve it worse: `SmartChargingInput.chargingAttitudeToIndex:72` returns a **sentinel index equal
to `options.size()`** for a mixed fleet, and `Dropdown.svelte` hardcodes a synthetic
`<option disabled selected>Gevarieerd (gemengd)</option>` for out-of-range values. That is `disabledOptions`
by another name, implemented in the widget. Putting it on `InputDef` lets that hack go too — a good
follow-up, not part of this change.

(The scenario radio's `disabledOptions` is the only *dynamic* one, and §5 puts it out of scope. §6 also makes
it dead in practice.)

---

## 8. Proposed shape

- **New** `uiservices/inputs/CompanyInputs.java` — Java, no new DTOs (§3) — constructed `(em, gc)`, reading
  its bounds off `em.c_scenarioMap_Current.get(gc.p_uid)` (§6), holding the 20 writable `InputDef`s with
  readers and effects attached, plus its own `applyValues` keeping the pre-flight validation, the fixed
  order and the applied-id echo.
- **`CompanyMapper.kt`** reads those defs for the 20, keeps the scenario radio as it is, and keeps building
  the other 22 itself — layout and presentation only, mirroring what `CatalogMapper` does for the main
  interface.
- **`CompanyCatalog`** shrinks to `TOTAL_CONTROLS`. `toMap`, `Baseline` and `snapshot` are deleted;
  `applyValues` moves to `CompanyInputs`. At that point the class is one constant and should probably not
  survive as a class at all.
- **`SimulationSession`** loses `companyBaselines` and the two `computeIfAbsent` calls;
  `CatalogServer.java:164` loses its `clear()`.
- **`CompanyControl.source`** is deleted — see §9.

### Do this first

**Repoint `CompanyCatalogTest` at `CompanyMapper`, as its own commit, before any of the above.** Right now
the only document test aims at the file being deleted, so the refactor would move 20 definitions with no
regression net. Repointing first turns the existing 43-control / coverage / blocked-means-explained
assertions into a real gate for the move.

Then sketch one group end to end — `grid` + `electricity`, 6 controls — before committing to all 20.

---

## 9. Decisions

### Settled

- **Caching: none.** `CompanyInputs` is built per request. The defs are lambdas and cost nothing next to the
  `f_runRapidSimulation` on the same call; a cached instance would capture a `GridConnection` that the
  businesspark scenario branch (`CatalogServer.java:157-166`) replaces wholesale, with a silent failure mode.
  §6 removes the only thing that *was* cached.
- **`disabledOptions` / `optionReason` go on `InputDef`.** Rationale in §7.
- **Scenarios are out of scope.** §5.
- **`CompanyControl.source` is deleted.** It is a port artefact: an audit string naming the AnyLogic function
  each row stands for (`"f_setPVSystem(GC, v)"`). It is typed in `frontend/src/lib/company.ts` but **nothing
  in the frontend renders it** — `CompanyControlRow.svelte:7-9` records that the audit line was removed after
  design feedback. It is also the field that has already drifted (§2). If the audit trail is wanted later it
  belongs next to the effect it names, not in the mapper.

### Still open

**`RADIO` as a new `InputType`, or map `ENUM` → `"radio"` in `CompanyMapper`?**

Context for deciding: **nothing in the payload picks the widget today.** The two screens have separate
renderers with separate hardcoded vocabularies.

- Main UI: `ControlPanel.svelte:381` and `:405` hardcode `ENUM → Dropdown.svelte`. There is no way to ask
  for a radio. The main catalog has exactly two `ENUM` inputs (`MobilityInputs.java:145,217`, both
  "Laad strategie"), plus one in the custom-GC path.
- Company UI: `CompanyControlRow.svelte:24` hardcodes `"radio" → SegmentedControl as="radio"`. There is no
  way to ask for a dropdown.
- The two wire vocabularies do not even share case: `CatalogInputKind.SLIDER` serializes as `"SLIDER"`, the
  company doc uses `"slider"`. `CompanyMapper` is translating regardless.

So the real question is who owns the widget name: the def, or the screen's mapper/renderer.

- Mapping `ENUM → "radio"` in `CompanyMapper` changes nothing in the frontend — the company renderer already
  switches on `"radio"`.
- Adding `InputType.RADIO` also forces a decision about what `CatalogInputKind` and `ControlPanel` do with a
  value the main UI never emits.

Related evidence either way: `gr_GCisPausedScreenText` is a boolean value (`CHECKBOX`-shaped) that the wire
calls `"composite"` and the frontend draws as its own affordance, not as a control row. So `InputType` and
the company `kind` are already not the same axis, whatever is decided about `RADIO`.

---

## 10. Known gaps — do not confuse these with this work

- **`appliedCompanyValues` overstates the scenario radio.** `applyValues` adds `rb_scenariosPrivateUI` to
  `applied` whenever the value parses, but `CompanyScenario.applyCurrent` / `applyFuture` early-return for a
  connection with no scenario record, and `rejectUndefinedChoices` only bounds-checks `0..2`. §6 makes this
  unreachable in practice (every `GCUtility` has a record); it is still wrong on paper. Out of scope per §5.
- **`InputCatalog.applyScenario` applies only the named-battery activation**, not the slider presets — the
  preset half hung off the old per-slider definitions and has not been rebuilt. `ParityHarness` and
  `RunWoonwijkScenarios` carry loud warnings. Unrelated to the per-company scenario radio.
- **`EnergyHubInputs.java` is an empty, unreferenced class.** Placeholder or leftover — decide separately.
- **`coverage` / `TOTAL_CONTROLS`** are not read by the frontend. Once `toMap` is gone, consider whether the
  block earns its place on the wire or becomes a test-only assertion.

---

## 11. Context a new session will want

- The main-interface refactor is done and green: `SliderCatalog`, `SliderDef`, `SliderEffects`,
  `InputReaders`, `InputRangeReaders` are deleted.
- Java formatting is Prince of Space via Spotless — see `skills/java-format/SKILL.md`.
  `./gradlew spotlessApply -PspotlessPath=<absolute dir>` from `backend/`.
  Known issue: `InputDef.java` fails to parse (flexible constructor bodies, JEP 513) and is left unformatted.
- Verification commands:

```bash
cd backend && ./gradlew :UIService:test
```

```bash
cd demo/backend && ./gradlew test
```

```bash
cd demo/backend && ./gradlew test --tests '*AnchorTest'
```

Anchor values that must stay bit-identical:

| | consumed MWh | produced MWh |
|---|---|---|
| Woonwijk | 16997.77119564456 | 4855.911491453971 |
| Businesspark | 47786.54048640464 | 37702.50027810964 |

Note `:UIService:build` currently fails on `spotlessJavaCheck` because
`catalog/CapacitySharingCatalog.java` is unformatted — that file is identical to main's copy, so the failure
is pre-existing and not caused by this work. `:UIService:test` passes.
