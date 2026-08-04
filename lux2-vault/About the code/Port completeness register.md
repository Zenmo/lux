# Port completeness register

*The honest inventory: every engine, loader, catalog, serializer, server and frontend subsystem, marked **done / partial / missing / never-port**, each line with `file:line` evidence in the code. Rebuilt 26 Jul 2026 (Arc A1 of [[Architecture review — LUX v2 forward plan]]) from the 16-line stub. Index: [[Plans]] · replaces the stub that lived in `Plans\Archive\`.*

**Measured on `77510dd`** (26 Jul 00:08). Every number below was re-derived against the code as it stands; nothing is carried over on trust. The 7 commits between `bc04574` and `77510dd` touch **only** `lux2-vault\` — `git diff --stat bc04574..77510dd -- backend frontend tools .github` is empty — so every code count is identical on both shas. Where a number differs from an earlier note, §9 says so and says why.

**The #14 coverage census is folded into this register as §7** — one note, not two. Issue [#14](https://github.com/Zenmo/lux2/issues/14) ("Creation of current new (anylogic) UI in java script for LUX 2") asks how much of the AnyLogic *remake* UI exists in lux2; that is a port-completeness question and belongs here.

**Verdict vocabulary** (words, never colour — the four are always spelled out):

| Verdict | Meaning |
|---|---|
| **done** | present in lux2 and exercised; the original's counterpart has no unported part left |
| **partial** | present, but measurably less than the original — the gap is named and counted |
| **missing** | no lux2 counterpart at all |
| **never-port** | exists upstream, deliberately not ported: AnyLogic-runtime machinery, dead-in-original code, or an upstream capability that does not exist headless. Not a debt; re-raising it is the error |

---

## 0. Method, so the numbers can be re-run

Four instruments, all read-only, all reproducible on this machine:

1. **Name-diff against the AnyLogic export.** Originals: `C:\dev\lux-refactor\zero_engine-main\zero_engine-main\_alp\` (engine), `C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\` (loader + interface UI), `C:\dev\lux-refactor\zero_results_UI-main\zero_results_UI-main\_alp\` (results UI). A function is "present" when its exact name occurs anywhere in the lux2 Java tree. **This is a name test, not a behaviour test** — a present name can still be an identity stub (§3 has six of those).
2. **Control census.** AnyLogic writes every interactive widget as a `<Control>` block in `<Agent>/Levels/Level.level.xml`; counting those blocks reproduces the "213 controls" figure the record has carried unverified since round 2 (§4).
3. **`tools\comment_census.py`** for comment survival — with the correction in §8.3, which matters.
4. **Direct `file:line` reading** for every catalog row, endpoint and chart key.

Two rules this register obeys: **every count names its sha**, and **an unverified claim is marked unverified** rather than repeated.

---

## 1. The scoreboard

| Layer | Original | In lux2 | Verdict |
|---|---|---|---|
| Engine agents (files) | 26 | 26 | **done** — every agent has a twin (§2.1) |
| Engine agent functions | 243 | 191 present by name, **52 absent** | **partial** (§2.2) |
| Engine classes | 151 | 138 twins, **13 without** | **partial**, and 12 of the 13 are never-port (§2.3) |
| Loader functions (`Zero_Loader`) | 133 | 90 present, **43 absent** | **partial** — 24 never-port, 3 renamed, **16 real gaps in 6 clusters** (§3) |
| Slider catalog rows | 38 (lux-refactor spike) | **38** | **done** as of `933ab2d` (§4.1) |
| Company screen controls | 40 (`UI_company` export) | 43 emitted, **40 live / 3 blocked-honest** | **done** (§4.2) |
| Charts | 17 chart agents in the results-UI export | `results.ts` carries 17 rows, **15 available**; of the remake's 14 `OL_ChartTypes`, **12 carry data** | **partial** — the 2 gaps are both gespreksleidraad (§5, §7.2). The two 17s are a coincidence, not a mapping |
| HTTP endpoints | — | **9** | **done** for what the frontend needs today (§6) |
| Interactive controls, whole UI | **213** (144 interface + 69 results) | see §4.5 for the per-screen split | **partial** |
| Frontend tests | — | **0** | **missing** (§8.4) |
| Golden masters | 8 files, 2.4 GB | on disk, **gitignored, single copy** | **at risk** (§8.1) |
| Anchor-pinned scenario/dataset pairs | 7 exist as goldens | **2** pinned, 2 of 5 totals each | **partial** (§8.2) |

**Read this way:** the physics port is substantially complete and its remaining gaps are named below; the *product* gaps (tests, sessions, auth, deployment, project modularity) are larger than the port gaps and are not this register's subject — they live in [[Architecture review — LUX v2 forward plan]] Arcs D–F.

---

## 2. Engine — `backend\merged\src\main\java\energy\lux\model\` (210 files, 28,596 lines)

### 2.1 Agents: 26 of 26 have a twin — **done** at file level

Every agent directory in `_alp\Agents\` has a same-named `.java` in `energy\lux\model\`. File-level completeness says nothing about content, which is what §2.2 measures.

### 2.2 Agent functions: 191 of 243 present, **52 absent** — **partial**

Measured per agent (unique function names in the export's `Code\*.java` ALCODESTART blocks vs occurrence in the lux2 twin):

| Agent | orig fns | in lux2 | orig lines | lux2 lines | Verdict |
|---|---:|---:|---:|---:|---|
| GCHouse · GIS_Object · NationalEnergyMarket | 3 · 3 · 2 | all | — | — | **done** |
| GridConnection | 56 | 54 | 1,285 | 1,496 | **partial** — the 2 absent are upstream drift (below) |
| EnergyModel | 43 | 41 | 1,299 | 1,963 | **partial** — the 2 absent are superseded (below) |
| GridNode | 25 | 24 | 579 | 753 | **partial** — `f_resetCongestionTariffs` |
| ConnectionOwner | 16 | 14 | 746 | 663 | **partial** — `f_updateFinances`, `f_gatherEnergyFlows` |
| EnergySupplier | 6 | 5 | 76 | 106 | **partial** — `f_connectToParentActor` |
| GridOperator | 3 | 2 | 67 | 98 | **partial** — `f_connectToParentActor` |
| EnergyCoop | 49 | 39 | 1,763 | 1,736 | **partial** — the finance subsystem, §2.4 |
| GCNeighborhood | 2 | 1 | 51 | 43 | **partial** — `f_batteryManagementBalanceNoGCCapacity_NBH` (dead in original) |
| GCDistrictHeating | 8 | 3 | 448 | 69 | **partial, thin** — 5 absent incl. `f_operateSmartHeating`, `f_heatWithHeatpump`, `f_heatWithHybridHeatpump`, `f_calcCheapestHeatingPrice` |
| GCIndustry | 6 | **0** | 329 | 6 | **missing** — shell class only |
| EnergyDataViewer | 10 | **0** | 484 | 6 | **missing** — shell class only |
| UI_EnergyAsset | 8 | **0** | 133 | 6 | **missing** — shell class only |
| UI_GridNode | 3 | **0** | 53 | 6 | **missing** — shell class only |
| 12 further agents | 0 | — | 0 | 17–39 | **done** — no functions upstream; structure only |

**The four shell classes** (`GCIndustry.java`, `EnergyDataViewer.java`, `UI_EnergyAsset.java`, `UI_GridNode.java` — 6 lines each) are the largest single block of unported engine code: **999 original lines, 27 functions**. Two of them (`EnergyDataViewer`, `UI_EnergyAsset`) are AnyLogic *presentation* agents — live datasets, stack charts, shape coordinates, visibilities — and are **never-port** in the headless architecture: the serializer replaces them. `UI_GridNode` is the same (map shape + click). **`GCIndustry` is the one that is not**: `f_operateFlexAssets_overwrite`, `f_operateFixedConsumptionAssets_overwrite`, `f_manageCurtailer`, `f_connectTo_J_EA_Industry`, `f_operateFlexAssets_agroenergyhub`, `f_connectToChild_overwrite` are physics. Neither demo dataset instantiates a GCIndustry today, so nothing is wrong now — it is a **missing** capability, not a live bug. Verdict: **missing, dormant** — a project with industrial connections cannot be loaded.

**Two functions absent by supersession** (not a gap): `EnergyModel.f_initializeEngineAfterLoad` and `f_initializeTimeDates` — lux2 carries the equivalent in `f_initializeEngine` / `f_startAfterDeserialisation` and in the loader. **never-port**.

**Two functions absent by upstream drift**: `GridConnection.f_getFlexAssetForecast` + `f_getFlexAssetForecast_Electricity` (AnyLogic blocks dated 2026-06-24, nine days newer than the newest ported block in that agent; the latter does not compile as exported — it reads `heatProfiles` without declaring it). **missing, upstream-broken** — porting means fixing source that does not compile, which is new model content, not a port.

### 2.3 Classes: 138 of 151 have a twin — 12 of the 13 gaps are **never-port**

The 13 originals with no lux2 twin, measured by filename + nested-declaration search across the whole Java tree:

- **7 AnyLogic Jackson mixins** — `ActorMixin`, `AgentMixin`, `DataSetMixin`, `EnergyModelMixin`, `IgnoreClassMixin`, `PopulationMixin`, `TableFunctionMixin`. They exist to make AnyLogic's own object graph serializable for the Cloud save/restore path. **never-port.**
- **`J_FlowsMapEnumMap`** — AnyLogic-collection helper. **never-port.**
- **5 `J_HeatingManagement*` variants** — `BuildingHybridHeatPump`, `BuildingSimple`, `BuildingWithPTBufferSimple`, `ProfileSimple`, `ProfileWithPTBufferSimple`. Referenced nowhere in `backend\`. **missing** (dormant): a dataset selecting one of these heating strategies has no implementation. Not reachable from either demo.

*Correction to the stub:* it said "5 mixins … 6 `J_HeatingManagement*`". Measured: **7 mixins and 5 heating variants** (total still 13).

### 2.4 EnergyCoop / ConnectionOwner finance — **never-port (dead upstream)**

Absent from lux2: 9 EnergyCoop functions — `f_updateFinances` (61 lines), `f_doEnergyTransaction` (16), `f_returnKPIData` (69), `f_setElectricityPriceBands` (24), `f_setInitPriceBands` (24), `f_totalFinances` (18), `f_totalAssetDepreciation` (29), `f_totalMembersBalance` (29), `f_fillAnnualDatasetsOLD` (201) = **471 lines**, plus the two `e_*ATO` events; and 3 ConnectionOwner finance functions = **146 lines**.

**The proof that this is dead upstream, not a gap:** in the AnyLogic original, `EnergyModel.f_calculateActorFlows` (`_alp\Agents\EnergyModel\Code\Functions.java:88-107`) has the *entire* `f_updateFinances` loop commented out — both the `ConnectionOwner` branch (`:91-99`) and the `EnergySupplier` loop (`:104-106`). Only `f_calculateEnergyBalance` runs. Porting these 617 lines today adds dead code to lux2 that is dead in AnyLogic too.

**Register verdict: never-port until a coop-finance chart is commissioned.** That is the same disposition as Arc C's C5 and it should stop appearing on backlogs as work.

### 2.5 The AnyLogic compat stub — **done and frozen**

`backend\anylogicstub\src\` — **405 lines in 12 files** (`Agent`, `AgentArrayList`, `Engine`, `Experiment`, `GISRegion`, `LineStyle`, `Pair`, `TextFile`, `Utilities`, `UtilitiesArray`, `UtilitiesCollection`, `analysis\DataSet`). It is the seam that lets the engine run and be tested without AnyLogic. Five of its quirks are bit-faithful on purpose and must never be "fixed" (planar `getNearestAgent`, `roundToInt = floor(x+0.5)`, radius `6378137.000000001`, rewinding `TextFile.close()`, `randomTrue(1.0)` consuming a draw). The RNG lives here: `Agent.java:18-19` (`RNG_SEED = 20240101L`), with the per-load reset at `:55` / `:63-65`. **Permanent, frozen, hands-off — not a debt.**

### 2.6 `zeroPackage` — **done**, with committed build output

6 Java files, 994 lines (`BatteryAsset`, `BatteryScheduler`, `FlexAssetScheduler`, `FlexConsumptionAsset`, `Market`, `ZeroMath`). **10 compiled `.class` files are committed beside them** (`git ls-files "*.class"` = 10) — hygiene debt, listed in Arc A3, harmless to the port.

---

## 3. Loader — `energy\lux\loader\` (14 files, 5,830 lines; `HeadlessLoader.java` is 3,721 of them)

The name-diff against `Zero_Loader\Code\Functions.java`: **133 functions upstream, 90 present in lux2, 43 absent.** Every one of the 43 was read in the original and classified.

### 3.1 never-port — 24 of 43

AnyLogic-runtime machinery with no headless meaning. **Not a debt; do not re-raise.**

- **Model save/restore (9):** `f_reconstructActors`, `f_reconstructAgent`, `f_reconstructEnergyModel`, `f_reconstructGIS_Objects`, `f_reconstructGridConnections`, `f_reconstructGridConnections1` (a dead `forceSetOwner` reflection variant), `f_reconstructGridNodes`, `f_reconstructOrderedCollections`, `f_setEngineInputDataAfterDeserialisation`. *(The record said "9 `f_reconstruct*`"; by name there are **8** — the ninth in this family is `f_setEngineInputDataAfterDeserialisation`.)*
- **GIS drawing (6):** `f_createGISCables`, `f_createGISNodesTokens`, `f_createGISParcels`, `f_createChargerPolygon`, `f_createRemainingBuildings`, `f_createAdditionalGISObjects`. All build AnyLogic map shapes; none creates a grid connection or an energy asset.
- **AnyLogic UI / Cloud (5):** `f_createInterface` (a stub that throws), `f_initializeInterfacePointers`, `f_loadScenario` (Cloud saved-model restore), `f_getUserUUID` (JWT decode, zero callers upstream), `f_addMixins` + `f_addMixins_old` (Jackson mixin registration — 2 functions, so this bullet is 6).
- **Excel ingest (1):** `f_importExcelTablesToDB` — AnyLogic's `ModelDatabase.importFromExternalDB` over per-project `.xlsx`. lux2 reads `db.script` directly (`ZeroDatabase.java:20-21`). Grep for `Excel|xlsx|POI|workbook` over `backend\merged\src\main\java` returns **0** ingest code. *(The record said "3 are the Excel path"; measured: **1** by name.)*
- **Dead in original (2):** `f_clearDataRecords` (whole body commented out), `f_overwriteSpecificDatabaseValues` (empty "SHOULD BE OVERRIDDEN" hook).

### 3.2 renamed / absorbed — 3 of 43 — **done**

| Original | lux2 counterpart |
|---|---|
| `f_createActors` | `HeadlessLoader.java:334` (`f_createEnergyActors`), called at `:205` |
| `f_createEngineProfile1` | `HeadlessLoader.java:325` + `ProfileUpsampler.java:39` |
| `f_setSimulationTimeParameters` | `HeadlessLoader.java:162-166` — caveat: the DST summer/winter correction is deliberately dropped, documented at `:157-159` |

### 3.3 real gaps — 16 of 43, in 6 clusters — **missing**

| Cluster | Functions | What is actually missing | Reachable today? |
|---|---|---|---|
| **Sub-scope filtering** | 6 (`f_get{Batteries,Buildings,Chargingstations,Electrolysers,Solarfarms,Windfarms,ParkingSpaces}InSubScope`, minus parking) | The lux2 seams exist at `HeadlessLoader.java:3688-3700` but every one is `return all;`, and `inSubscope(GridNode_data)` is `return true;` | No — `subscopesToSimulate` is empty for both demos. **A project with subscopes would silently load the whole model**, which is the dangerous shape: wrong, quiet, plausible |
| **PBL residential heat** | 2 (`f_getPBLObject_DHWAndCooking`, `f_getPBLObject_spaceHeatingAndResidents`) | Two PBL tables stay unread (`ZeroDatabase.java:79`); PBL-only columns nulled at `:257-260`; `HeadlessLoader.java:3363` throws `UnsupportedOperationException` | No — both demos set `use_pbl_data=false`. Fails **loud**, which is right |
| **Grid-node profiles** | 2 (`f_addGridNodeProfile`, `f_getGNTotalPV_kWp`) | Measured grid-node profile → synthetic profile GC + resampling + PV split. `profile_data_kWh` is not read at all (`LoaderData.java:27`, `ZeroDatabase.java:175`); noted "omitted headless" at `HeadlessLoader.java:373` | No dataset uses it today |
| **Parking spaces / carports** | 2 (`f_createParkingSpots`, `f_getParkingSpacesInSubScope`) | Parking-space agents + shared carport `EnergyProduction` GCs accumulating `PVPotential_kW`. Stated absent at `InterfaceStartup.java:27-28`; no `ParkingSpace_data` reader anywhere | No |
| **Per-user NBH access control** | 2 (`f_removeObjectsNotInActiveNBH`, `f_getNBHGISObjectType`) | Filtering every collection by the user's active neighbourhood. lux2 hardcodes `FULL` (`ProjectUserData.java:71`, `:74`); `NeighbourhoodRegions.java:83` returns the raw type with no access check | No — but this is the **multi-tenancy** hook, so it returns the moment auth exists (Arc F) |
| **Dead-in-original assets** | 2 (`f_addTransportHydrogen`, `f_addPTProductionAsset`) | H₂ fuel-cell vehicles; PVT heat-carrier production asset ("CONCEPT VERSION") | No — **zero callers anywhere in the AnyLogic repo**. Effectively never-port |

**Loader verdict: partial.** Of the 16, exactly **one cluster can produce a silently wrong answer** (sub-scope filtering) and it is unreachable for both current demos; the rest fail loud or are dormant. The register's recommendation: turn the six `InSubScope` identity stubs into loud failures when `subscopesToSimulate` is non-empty — three lines, no physics touched. *(Recommendation only. Nothing has been changed.)*

### 3.4 Loader shape — **frozen behind PR #39**

`HeadlessLoader.java` is 3,721 lines. [PR #39](https://github.com/Zenmo/lux2/pull/39) splits it into 7 classes (+36/−2,881) and is **Ate's**. All loader build-side work queues behind it; the free lane is `ZeroDatabase`, `ProjectConfig`, `CatalogServer`, fixtures and tests.

---

## 4. Catalog — `energy\lux\catalog\` (11 files, 4,159 lines)

### 4.1 Sliders: 38 rows — **done**, the 9-slider gap is closed

`SliderCatalog.java` emits **38 slider rows** (32 `new SliderDef(` sites at `:148…:551`, of which `:395` is a 4-row loop over the company heating types, plus 3 `SliderDef.blocked(` at `:282`, `:407`, `:418`). Of these, **35 are live and 3 are blocked-honest**.

Set-compared against `C:\dev\lux-refactor\spike\src\main\java\com\zenmo\zero\catalog\SliderCatalog.java` (38 rows): **the id sets are identical** except `grid_batteries_kwh` → `grid_batteries_mwh`, a unit rename.

The nine sliders the record lists as unported are all present: `company_gas_burner_pct`, `company_hybrid_heatpump_pct`, `company_heat_pump_pct`, `company_district_heating_pct` (`:390-393`, live), `company_eboiler_pct` (`:407`, blocked-honest), `company_custom_heating_pct` (`:418`, blocked-honest), `company_spread_charging` (`:431`, live), `household_ht_district_heating` (`:268`, live), `household_lt_district_heating` (`:282`, blocked-honest). They landed in **`933ab2d`, 25 Jul 20:04** — *after* the architecture review's measurement sha `317c645` (17:44), where the same file had 29 rows. **Arc C item C1 ("9 sliders re-port, 1–2 h") is already done.**

The 3 blocked-honest rows each carry a verbatim source reason and are the pattern working as designed:

- `company_eboiler_pct` — the original's ActionCode is literally `traceln("Slider doet nog niets!!")`. Making it work would invent physics.
- `company_custom_heating_pct` — `CUSTOM` is a readable state, not a settable type; `f_addHeatAsset` has no case for it.
- `household_lt_district_heating` — `f_addHeatAsset` (tabHeating:1010-1096) has no `LT_DISTRICTHEAT` case; moving the slider would strip a house's heating installation and build nothing back.

### 4.2 Company screen: 43 controls, 40 live / 3 blocked — **done**

`CompanyCatalog.java:54` declares `TOTAL_CONTROLS = 43`; the split is **test-asserted** at `CompanyCatalogTest.java:47` / `:55` / `:56` (`EXPECT_TOTAL = 43`, `EXPECT_LIVE = 40`) and reconciled at runtime (`CompanyCatalog.java:140-146` — `emitted` must equal `total`, and a mismatch is visible in the payload). The 3 blocked are AnyLogic dev-navigation buttons. The original `UI_company` export carries **40 `<Control>` blocks**, so lux2 emits three rows *more* than the export has widgets (derived read-outs).

*Correction:* the architecture review §3.5 says "13 live / 30 blocked". That was true at `317c645`; `933ab2d` moved it to 40/3.

### 4.3 Capacity sharing: 8 controls — **done**

`CapacitySharingCatalog.java` (146 lines) emits the 8 live `gr_nfatoSettings` controls in the source's own order (`:69-70`), plus `cb_capacitySharingWeekendDistinction` (`:74`) and `rb_capacitySharingDeliveryOrFeedin` (`:82`). Covered by `CapacitySharingCatalogTest` and `CapacitySharingTest`.

### 4.4 Info texts and project settings — **done**

`InfoTexts.java` (172 lines) carries the 60 verbatim Dutch help texts as data (`c6719cc`); `ProjectSettings.java` (105 lines) is the seam where Erik's `projectSettings` (#5) would land.

### 4.5 The 213-control census — **verified for the first time**

The "213 UI controls" figure has circulated since round 2 without a source. Measured by counting `<Control>` blocks in `<Agent>\Levels\Level.level.xml` across both UI exports:

| Export | Controls | lux2 counterpart | Verdict |
|---|---:|---|---|
| `UI_company` | 40 | `CompanyCatalog` — 43 emitted, 40 live | **done** |
| `tabElectricity` + `tabHeating` + `tabMobility` | 51 | `SliderCatalog` — 38 rows | **partial** (the export counts labels/nav widgets the catalog folds away; not a 1:1 mapping) |
| `tabEHub` + `UI_EnergyHub` | 21 | `CapacitySharingCatalog` (8) + `ehub.svelte.ts` (14 rows, 13 served, 1 blocked) | **partial** |
| `Zero_Interface` (shell: scenario, filter, map) | 19 | `ControlPanel.svelte` scenario buttons + `filters.ts` (14 rows, 0 blocked) | **partial** |
| `UI_Battery` + `UI_Hydrogen` | 11 | none | **missing** — dossier-gated (card A-04) |
| `Zero_Loader` | 2 | n/a headless | **never-port** |
| **Interface UI total** | **144** | | |
| Results UI (`ChartProfielen` 28, `ChartCAPEXAndOPEX` 16, `ChartBars` 5, `ChartBalans` 4, `ChartGespreksLeidraad` 4, 8 others) | **69** | `results.ts` 17 chart rows + per-chart sub-controls in `ResultsPanel.svelte` | **partial** (§5) |
| **Grand total** | **213** | | |

The instrument cross-validates: [[REMAKE_DELTA - interface]]'s independently-parsed "native controls" column sums to the same 144 for the same agents.

---

## 5. Serializer and charts — `energy\lux\results\RapidRunSerializer.java` (1,468 lines)

17 chart agents exist in the results-UI export. Their lux2 status:

| Original chart agent | Backend key (`RapidRunSerializer.java`) | `results.ts` | Verdict |
|---|---|---|---|
| ChartProfielen | `summerWeek` :105, `winterWeek` :106, `assetFlows` :120 | available | **done** |
| ChartBars | `gridConnections` :145 | available | **done** |
| ChartBalans | `yearBalance_kW` :104 | available | **done** |
| ChartNetbelasting | `netLoad` :110 | available | **done** |
| ChartSankey | `sankey` :108 | available | **done** |
| ChartBatteries | `batteries` :112 | available | **done** |
| ChartCO2 | `co2` :114 (+ `co2Of` :756, monthly :784-833) | available | **done** |
| ChartEnergyCosts | `costs.energy` :118 → :893 | available | **done** |
| ChartCAPEXAndOPEX | `costs.capexOpex` :118 → :894, `capexOpexOf` :1050 | available | **done** |
| ChartConnectionCosts | `costs.connection` — `gcCostsOf` :902 only | available | **done, GC-scope only** — blank until a connection is clicked, and the screen says so (`ResultsPanel.svelte:740-761`, mirroring `f_activateChartBlocker`). Faithful to the original, which blocks these two above GC scope |
| ChartTotalCosts | `costs.total` — `gcCostsOf` :903 only | available | **done, GC-scope only** |
| ChartGTO | `gto` :124 (model scope, `modelGtoOf` :440) + coop scope :287-298 | available | **done** |
| ChartGelijktijdigheid | `gelijktijdigheid` :125 + coop :308 | available | **done** |
| ChartKPISummary | `kpis` :101, `modelKpis` :39 | available | **done** — and *ahead* of the remake, where `KPISUMMARY` is in no mode list and is unreachable |
| ChartArea | — | — | **never-port** — 19-line AnyLogic drawing helper |
| **ChartGespreksLeidraad** | **none** — `grep -rni gespreksleidraad backend\merged\src\main\java` = **0 hits** | `results.ts:110`, `available:false` | **missing** — 791 lines upstream |
| **ChartGespreksleidraadBedrijven** | **none** | `results.ts:116`, `available:false` | **missing** — 246 lines upstream |

**Verdict: 15 of 17 chart rows carry engine data; the 2 that do not are both gespreksleidraad variants.**

*Correction to the review:* §1 says "only gespreksleidraad is real (0 backend matches)" — singular. It is **two** distinct chart agents (1,037 lines upstream together), and `results.ts` blocks both honestly with a verbatim reason. Arc C's C2 is therefore two panels, not one. And the review's "GTO and gelijktijdigheid are already served" is confirmed — both at model scope (`:124-125`) *and* coop scope (`:287-308`), landed in `933ab2d`; the `results.ts` notes that claimed otherwise are gone.

**Tariffs, taxes, CAPEX/OPEX, CO₂ — all four ported and rendering.** Tariff availability is honest per dataset: `RapidRunSerializer.java:892` emits `tariffsAvailable` = whether the grid-operator tariff engine exists; BUSINESSPARK/ENEXIS has one (`J_GridOperatorTariffsEnexis_2025.java`, 281 lines), WOONWIJK/LIANDER does not. That is **faithful, not a gap**: `HeadlessLoader.java:603-608` records that the LIANDER and STEDIN tariff entries are commented out *in the AnyLogic source CDATA*, so the original cannot draw those charts either. Woonwijk money charts are **blocked upstream** — authoring a Liander tariff sheet is new model content and is Ate's call.

---

## 6. Server — `energy\lux\server\CatalogServer.java` (890 lines)

**9 endpoints**, `CatalogServer.java:115-123`: `/catalog`, `/values`, `/results`, `/scope`, `/coop`, `/geo`, `/company`, `/capacity-sharing`, `/datasets`. *(The review measured the same 9 at `:107-115`; the lines moved, the count did not. The class javadoc still says 6 — a doc fix in Arc A3.)*

**Verdict: done for what the frontend needs today; the known limits are design questions for Erik's #2, not port gaps** — no auth, no versioning, CORS `*`, sessions keyed per dataset, 4 threads. The full request/response key inventory is [[Contract inventory — the 9 API endpoints]].

One port-relevant honesty note: `/values` silently swallows unknown slider ids yet echoes them as applied, while `/company` was deliberately built the honest way. That asymmetry is a **partial** in the honesty layer, not in the port.

---

## 7. The #14 coverage census — the remake UI in lux2

*This is the census GitHub issue [#14](https://github.com/Zenmo/lux2/issues/14) asks for, folded into this register rather than given its own note.*

**Reference material — a correction.** The record says the remake reference material is gone. The *clones* and screenshots are gone; the **derived specs are not**: 9 notes, 2,065 lines, in `lux2-vault\Plans\Archive\` — [[REMAKE_DELTA - interface]], [[REMAKE_DELTA - results]], [[REMAKE_DELTA — engine]], [[REMAKE_DELTA - demo]] and 5 `REMAKE_SPEC` notes with per-agent shape, control and function inventories. The census below is measured against those plus the exports on disk.

### 7.1 The eleven requirements in issue #14

| # | Requirement (issue #14, verbatim intent) | Verdict | Evidence |
|---|---|---|---|
| 1 | Chart selection menu, no long scroll | **done** | `ResultsPanel.svelte:310-330` (up to 3 mode buttons) + `:338-352` (fixed pool of 6 chart slots); `results.ts:43` `MAX_CHART_SLOTS = 6`, `:148-153` `CHART_SELECTION` per mode. This is the remake's own 3-mode / 6-slot design, ported |
| 2 | Slider selection menu + pages | **done** | `ControlPanel.svelte:57-70` (tab strip) + `:34-40` (`pages`/`pageIndex`) + `:88-104` ("Pagina i/n", hidden when one page). Backend supplies **3 tabs × 9 groups** (`SliderCatalog.java:81-101` declares 9 `GroupDef` — electricity 3, warmte 2, mobility 4; `mob_companies2` is empty today and drops out by presence-gating) |
| 3 | Filter/group select → results follow the selection | **partial** | Present: `filters.ts:92` `FILTER_REGISTRY` — **14 filter rows, 0 blocked**; `FilterPanel.svelte:109`; `App.svelte:557-564` (>1 GC ⇒ `POST /coop`). Missing: a filtered group renders **4 of the 17 charts** (`ScopePanel.svelte:324, 328, 346, 354` — summer week, winter week, netbelasting, sankey). The 6-slot menu of req 1 is model-scope only |
| 4 | Energy-hub configurator | **partial** | Present: `EHubPanel.svelte` (319 lines), `ehub.svelte.ts:40-59` = 14 controls, 13 served, 1 blocked (`gr_scenarioLoadingButton`, `:42`), 6 NFATO sliders `:52-57`. Missing: the 6 act on a **contract pair (2 GCs)**, not on the hub group; the 38 catalog sliders are model-wide only — `api.js:33-39` (`postValues` takes `{scenario, values}`, no scope argument). Hub charts = the same 4 as req 3 |
| 5 | CompanyUI — sliders for one company GC | **done** | `CompanyPanel.svelte:299-530`; GC-addressed write `api.js:83-92` (`postCompany(dataset, id, values)`); 40 of 43 controls live, test-asserted (§4.2) |
| 6 | Multi-GC building click, accumulated by default | **done** | `GcPicker.svelte:1-95` (index 0 = building total); `App.svelte:152-165` (`applyBuildingIndex`, `i === 0` ⇒ coop), `:167-178`, `:1223-1231` (picker only when >1 connection) |
| 7 | Clickable map | **done** | `MapView.svelte` (866 lines); handlers `:650` (building), `:661` (connection), `:666-669` (grid node), `:540` (clear), overlays `:383, 422, 472, 516, 533`; routed via `uimode.svelte.ts` |
| 8 | **Only engine-provided GIS; never its own building data** | **missing — violated** | The engine *does* serve polygons: `CatalogServer.java:589` (`root.put("buildings", buildingPolygons(em))`), `:678-706` (WKT parsed with the loader's own tokenizer, plus `gridConnectionIds`). The frontend consumes only the **id join** (`App.svelte:427, 432`) and renders geometry from **6 static self-collected GeoJSON files + 2 `.glb`** (`App.svelte:841` BAG footprints, `:846` net, `:851` Open Charge Map, `:856` congestie, `:861` storingen, `:866` feeders; `map\roofs.js:37` 3DBAG LoD2.2). `MapView.svelte:560` binds the map's `houses` source to `buildingsFC(buildings)` — the static prop, not `geo.buildings`. The repo's own TODO says so at `App.svelte:223-227` |
| 9 | Scenario buttons | **done** | `ControlPanel.svelte:45-56` (one button per `catalog.scenarios`, `aria-pressed`); handler `App.svelte:961-976`; backend list `SliderCatalog.java:558-560` |
| 10 | LUX colours | **done** | `lux\lux-tokens.css` (190 lines) + `lux-components.css` (189) + `lux-dataviz.json`; **517** `var(--lux-…)` references across `src\`; charts themed at `charts.ts:136-150, 172-173`. Counter-measurement: **260 raw hex literals remain (108 distinct)**, 51 of them in `MapView.svelte` (basemap + voltage colours), 22 in `App.svelte` (legend swatches) — the visual-redesign plan's ground |
| 11 | Large area for graphs | **partial** | One chart at a time in a dedicated canvas, `ResultsPanel.svelte:112` (`H.main = 380`, used 16×), PNG export `ChartPanel.svelte:50-60`. But the canvas is a fixed side dock: `App.svelte:1381` (`.panel-dock.panel-right { width: 440px }`), `:1386` (560px ≥1600px); `grep -c "fullscreen\|maximize\|expand"` in `ResultsPanel.svelte` + `ChartPanel.svelte` = **0**. 560 px is the hard ceiling |

**Score: 7 done, 3 partial, 1 missing.**

### 7.2 Chart-type coverage against the remake's own enum

The remake replaced the long radio list with 3 modes over `OL_ChartTypes` ([[REMAKE_DELTA - results]] §1b): ENERGY = {PROFILES, BAR_TOTALS, LOAD_DURATION_CURVES, SANKEY, GESPREKSLEIDRAAD_BEDRIJVEN, GESPREKSLEIDRAAD, BATTERY, GTO}, ECONOMIC = {ENERGY_COSTS, CONNECTION_COSTS, CAPEX_AND_OPEX, TOTAL_COSTS}, SUSTAINABILITY = {CO2}; `KPISUMMARY` exists in the enum but is in no mode list and is unreachable there.

lux2's `results.ts` carries a row for **all 14** of those enum values plus 3 of its own (`balans`, `apparaten`, `gelijktijdigheid` — `chartType: null`). **12 of the 14 carry engine data**; the 2 that do not are `GESPREKSLEIDRAAD` and `GESPREKSLEIDRAAD_BEDRIJVEN`, blocked honestly with a verbatim reason.

### 7.3 The single sentence for the Monday summary

**Of the remake UI, lux2 covers 7 of issue #14's 11 requirements fully, 3 partially and 1 not at all; 12 of the remake's 14 chart types carry real engine data; the two that do not (both gespreksleidraad) are visibly blocked rather than faked; and the one outright miss is req 8 — the map still draws its own GeoJSON although the engine already serves the polygons.**

Req 8 is also the cheapest of the four to close: the endpoint exists and the frontend already reads its `gridConnectionIds`; the move is swapping `MapView.svelte:560`'s source to `geo.buildings`. The repo's own comment quantifies the mismatch that has to be handled first (219 conn_ids in the GeoJSON, 208 matching engine connections, engine has 225). *Named, not started — this register changes no code.*

---

## 8. Data, evidence and verification

### 8.1 Golden masters — **at risk, single copy**

8 files, **2,512,947,764 bytes** (2.4 GB on disk), in `C:\dev\lux-refactor\golden\`: 4 BUSINESSPARK scenarios (Huidige, Toekomstplannen, Buurtbatterij, Waterstof) + 3 RESIDENTIAL (Huidige, 2030 Netcongestie, 2030 Oplossing) + 1 backup. SHA-256 and git-blob identity per file in `golden\MANIFEST.md`.

**The sharper fact:** `golden/*.json` is **gitignored** (`.gitignore:28`); `git ls-files golden/` returns **only** `MANIFEST.md`. The goldens are therefore *untracked working-tree files on one machine* — no remote, no second copy. And `lux-refactor`'s `master` is **20 commits ahead of `zenmo/master`, unpushed** (measured 26 Jul, HEAD `6cbfd73`). Highest preservation risk in the project; Auke's hands (Arc A2, card A-26).

*Correction:* "3 future scenarios have no goldens" is wrong twice over — goldens exist for **all 7** dataset/scenario combinations. What is missing is anchors (§8.2).

### 8.2 Anchors — **partial: 2 of 7 pairs, 2 of 5 totals**

`BusinessparkAnchorTest.java` pins BUSINESSPARK "Huidige situatie" at `consumed = 47786.55129723124` / `produced = 37983.879497671085` MWh plus balance closure < 1e-9. `WoonwijkAnchorTest.java` does the same for its dataset. That is **2 of the 7** scenario/dataset pairs, and **2 of the 5** headline totals — import, export and ΔStored are printed but never asserted, so compensating drift is invisible. `applyScenario` has **zero** test coverage. 13 test files exist under `backend\merged\src\test`, 1,382 lines total.

### 8.3 Comment survival — **done, but the instrument is now lying**

Running `tools\comment_census.py agents --attribute` today prints **MISS 575, restorable 251**. The record says 326 / 2. **Nothing regressed; the instrument broke.**

Cause, measured: `comment_texts()` compares comment texts *including their markers*, whitespace-normalised (`comment_census.py:148-152`). Track C's formatting run (google-java-format) does two things to every line comment — inserts a space after `//`, and re-wraps long ones across two `//` lines. Example, `EnergyCoop`: the original `//traceln("Contract list connectionOwner " + p_actorID + ": " + p_actorContractList.toString());` (`_alp\...\EnergyCoop\Code\Functions.java:350`) is now two lines at `EnergyCoop.java:640-641`, each starting `// `. Same words, two "missing" texts.

Re-measured under a marker-insensitive normalisation (strip `//`, `/*`, `*/`, leading `*`; collapse whitespace; then the same multiset difference, then a substring test against the file's whole comment stream): **392 missing, of which 86 are formatter re-wraps and 306 are genuinely absent** — and the 306 sit overwhelmingly on the functions §2.2 lists as absent (GCIndustry 75, GCDistrictHeating 65, EnergyDataViewer 56, EnergyCoop 54, GCNeighborhood 26, ConnectionOwner 22, UI_EnergyAsset 6, EnergyModel 1, GridConnection 1). That is consistent with the record's "324 on functions the port never carried over".

**Verdict: the comment backlog is still ~0 — "missing comments" remains "missing functions", i.e. this register's own subject. But `comment_census.py`'s printed numbers must not be quoted again until its normalisation strips markers.** *(A fix is recommended, not made — this unit touches no code.)*

### 8.4 Frontend tests — **missing, 0**

25 `.svelte` components, 10,026 lines of `.svelte`/`.ts`/`.js` across 42 files. Test files: **0**. No `vitest`/`playwright`/`jest` dependency, no test script in `frontend\package.json`. `data-testid` attributes are already present throughout (`gc-picker`, `filter-button`, `ehub-panel`, `mode-coverage`, `company-coverage`, …) and **nothing consumes them** — the hooks for a test floor exist; the floor does not.

### 8.5 Geo pipeline — **done, bus-factor 1**

20 static files, 6.6 MB in `frontend\public\data\` (14 `.geojson`, 2 `.glb`, 4 `.json`), all committed in one commit. The generators live only in `flex-lab` and nothing in this repo documents that. Two overlays are one serialized field away (`p_energyLabel` exists in the model, is never serialized).

### 8.6 Project modularity — **partial**

Scenario names are still literals in the code. Measured with the exact six demo names ("Huidige situatie", "Toekomstplannen", "Buurtbatterij", "Waterstof", "2030: Netcongestie", "2030: Oplossing"), counting only occurrences inside string literals: **107 in 22 runtime files** — backend `main` 99 in 18 files (heaviest: `ParityHarness.java` 30, `SliderCatalog.java` 26 preset keys, `BusinessparkScenario.java` 9, `CompanyCatalog.java` 8), frontend 8 in 4 files. Plus 6 in 4 test files. *(An earlier note said "83 in 27 runtime files" against an unstated pattern; this one states its pattern so it can be re-run.)*

The load-bearing ones are `BusinessparkScenario.java:43-58` (a `switch` over scenario names that calls different physics) and `SliderCatalog.java:558-560` (the scenario list per dataset). **This is the config-vs-code line**: a `project.toml` can carry names and presets; it cannot carry "activate GB1 and convert 3 trucks to H₂".

---

## 9. Corrections to the record — every claim re-measured

Each row: what the record says → what `77510dd` says.

| Circulating claim | Measured on `77510dd` |
|---|---|
| "6 engine modules block financial charts" | **4 of 6 ported and rendering**; the 5th (EnergyCoop finance, 471 lines + ConnectionOwner 146) is **dead upstream** — proof at `_alp\Agents\EnergyModel\Code\Functions.java:88-107`, the whole loop commented out. Register verdict: never-port (§2.4) |
| "3 chart types wired to nothing" | **2**, and both are gespreksleidraad variants (`ChartGespreksLeidraad` 791 lines, `ChartGespreksleidraadBedrijven` 246). 0 backend hits for either. GTO and gelijktijdigheid are served at model **and** coop scope (§5) |
| "~37 loader functions unported across 7 subsystems" | **43** exactly (133 upstream in `Zero_Loader`), now classified: **24 never-port, 3 renamed, 16 real gaps in 6 clusters** (§3). Sub-corrections: `f_reconstruct*` is **8** by name, not 9; the Excel path is **1** function, not 3 |
| "9 missing sliders, 2–4 h port" | **Already done** — 38 rows in lux2, id-identical to the spike's 38, landed `933ab2d` (25 Jul 20:04). Arc C's C1 is closed (§4.1) |
| "13 live / 30 blocked company controls" | **40 live / 3 blocked**, test-asserted (`CompanyCatalogTest.java:47,55`). Same commit `933ab2d` (§4.2) |
| "3 future scenarios have no goldens" | Goldens exist for **all 7** dataset/scenario pairs. The gap is anchors: **2 of 7** pinned, **2 of 5** totals each (§8.1–8.2) |
| "the goldens are in git" (`MANIFEST.md` §1) | **They are not**: `golden/*.json` is gitignored (`.gitignore:28`); only `MANIFEST.md` is tracked. 2.4 GB, one machine, no remote (§8.1) |
| "7 endpoints" | **9**, `CatalogServer.java:115-123` (the class javadoc still says 6) |
| "~50 scenario names hardcoded in 17 files" / "83 in 27" | **107 in 22 runtime files** with the pattern stated in §8.6 |
| "162 of 213 UI controls unported" | The **213** is now verified and split (144 interface + 69 results, §4.5). The "162 unported" is **superseded**: company is 40/43 live, sliders 38/38, ehub 13/14 — the remaining named gaps are `UI_Battery` + `UI_Hydrogen` (11 controls, dossier-gated) and the group-scope chart set (§7.1 req 3/4) |
| "13 Class originals with no lux2 twin: 5 mixins + 6 `J_HeatingManagement*`" | **13** is right; the split is **7 mixins + `J_FlowsMapEnumMap` + 5 `J_HeatingManagement*`** (§2.3) |
| "326 missing agent comments, 2 restorable" | Was true before the formatting run. The tool now prints 575/251 **because google-java-format changed the comment text, not the content**; re-measured marker-insensitively: 392 missing, 86 re-wraps, **306 genuinely absent, still on absent functions** (§8.3) |
| "remake reference material gone" | The clones and screenshots are gone; **9 derived notes, 2,065 lines, survive** in `lux2-vault\Plans\Archive\` (`REMAKE_SPEC` ×5, `REMAKE_DELTA` ×4) — enough to run the #14 census, which §7 does |
| "10 committed `.class` files (not 12)" | **10**, confirmed |
| "the AnyLogic stub is 405 lines in 12 files" | **405 in 12**, confirmed |

---

## 10. What is still genuinely missing — the whole list, ranked by whether it can bite

**Can produce a silently wrong answer (1):**
- Sub-scope filtering: six identity stubs at `HeadlessLoader.java:3688-3700` return everything. Unreachable for both demos (`subscopesToSimulate` empty); a third project with subscopes would load the whole model quietly (§3.3).

**Blocks a capability outright (5):**
- `GCIndustry` physics — 6 functions, 329 lines, shell class only (§2.2).
- Gespreksleidraad ×2 — 1,037 lines upstream, no backend key (§5).
- PBL residential heat — 2 functions, 2 unread tables; fails loud (§3.3).
- Grid-node profiles — 2 functions, `profile_data_kWh` unread (§3.3).
- Parking spaces / carport PV — 2 functions, no reader (§3.3).

**Blocks multi-tenancy, returns with auth (1):**
- Per-user NBH access control — 2 functions; lux2 hardcodes `FULL` (§3.3).

**Product gaps, not port gaps (4):**
- 0 frontend tests; 2 of 7 anchor pairs; group-scope charts (4 of 17); req-8 map data source (§7.1, §8.2, §8.4).

**Dormant / dossier-gated (3):**
- 5 `J_HeatingManagement*` strategy classes (§2.3); `UI_Battery` + `UI_Hydrogen` (11 controls, card A-04); `GridConnection` flex-forecast pair (upstream, does not compile as exported) (§2.2).

**Never-port, and this register says so once (5 groups):**
- EnergyCoop/ConnectionOwner finance (617 lines, dead upstream) · the 24 AnyLogic-machinery loader functions · the 7 mixins + `J_FlowsMapEnumMap` · the AnyLogic presentation agents `EnergyDataViewer` / `UI_EnergyAsset` / `UI_GridNode` · the Excel ingest path.

---

*Next re-measure: after PR #39 merges (the loader split changes every `HeadlessLoader.java` line number in §3) and after any Arc C unit lands. Every line above can be re-derived from §0's four instruments; nothing here is an estimate.*
