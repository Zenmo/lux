# Format provenance — Track C

*Status: **measured, 25 July 2026**, on `lux2@282007c`. This note answers one question and nothing else: **for each of the 265 backend `.java` files, who wrote it?** — because the answer decides whether Track C's formatter is allowed to touch it. It is the note the marathon plan requires "committed as a note before the first formatting commit". Companion: [[Readable Java template — Track C]] (the rules that get applied), [[Marathon 25-26 July and week plan]] §Track C.*

## Why this note exists

The formatter treatment in issue [#12](https://github.com/Zenmo/lux2/issues/12) has two caveats attached, from two people, and they do not overlap:

- **Erik's caveat** (his words, in the issue): the treatment is for **the AnyLogic code, not Claude's code**. He wants the machine-emitted export cleaned up; he does not want an AI reformatting code an AI already wrote in a style it chose.
- **Auke's caveat** (marathon plan, assumed reading 2, confirmed 25 July): also excluded is **team-authored lux2-era code** — Erik's Gradle/build/CI files, and anything authored by Erikvv or AteZenmo.

Both caveats are provenance questions. The plan therefore says the classification is made "from git provenance, committed as a note **before** the first formatting commit". This is that note.

## How it was measured

Git alone is not enough here, and saying why is the honest part. **255 of the 265 backend `.java` files arrived in a single commit** — `ed7021e` "Initial gradle project", Erik van Velzen, 23 July — which is Erik importing the finished lux-refactor port into the new repo. Blaming that commit would classify the entire engine as "Erik's", which is false. The remaining 10 arrived in `f82f8d0` (the JUnit gate tests, 25 July).

So provenance is established **against the AnyLogic exports on disk**, which is where the port's own tooling drew from:

| Evidence | Source |
|---|---|
| Was this file generated from an exported AnyLogic **Java class**? | a twin `Class.<name>.java` exists in `_alp\Classes` — engine: `C:\dev\lux-refactor\zero_engine-main\zero_engine-main\_alp\Classes` (151 files); loader: `C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\Classes` |
| Was it **reconstructed** from an AnyLogic agent? | a directory `<name>\` exists in `_alp\Agents` (26) — these have **no Java twin**; `spike\tools\extract_agents.py` builds them from `Variables.xml`, `EmbeddedObjects.xml` and `Code\Functions.java` |
| Was it generated from an **OptionList**? | `spike\tools\extract_enums.py` reads `<OptionList>` blocks straight out of `Zero_engine.alpx` → `OL_*.java` (41) |
| Does the lux2 file still carry the export's **code**, token for token? | `python tools\comment_verifier.py provenance` — the 0.6 verifier, re-run today |
| Everything else | `git log --diff-filter=A` per file, plus the file's own header comment (the port's scaffolding says so: *"PHASE 2: headless port of…"*, *"Synthetic stub (not in source)"*) |

The three codemod scripts are on disk and readable — `C:\dev\lux-refactor\spike\tools\codemod_classes.py`, `extract_agents.py`, `extract_enums.py` — so "mechanically generated" is a checkable claim, not a label. `codemod_classes.py` does exactly three things to an exported class: prepend a `package` line, prepend AnyLogic's own auto-import block, and rewrite `zero_engine.`-qualified references. That is why the verifier can compare the two sides token for token at all.

## The verifier, re-run today

```
python tools\comment_verifier.py provenance --batch \
    C:\dev\lux-refactor\zero_engine-main\zero_engine-main\_alp\Classes \
    backend\merged\src\main\java\energy\lux\model
```

| Verdict | Count | Change since Phase 0 (0.6) |
|---|---|---|
| pairs compared | 138 | — (of 151 `Class.*.java`; 13 have no lux2 twin) |
| **identical** | **118** | 119 → 118 |
| qualifier-rule only | 18 | — |
| really different | 2 | 1 → 2 |

The two movements are both accounted for and neither is a regression: `J_AVGC_data` was always the one declared difference (two reconstructed fields), and **`J_EAFuelVehicle` moved out of "identical" this afternoon** because [PR #22](https://github.com/Zenmo/lux2/pull/22) ported `zero_engine@6b95330 + af006c2` into it. The verifier noticing that within hours is the point of having it.

**These counts are a snapshot taken before any formatting.** Member reordering breaks token-stream identity by design, so the same batch after the 10-file trial ([PR #34](https://github.com/Zenmo/lux2/pull/34)) reads **108 identical / 18 qualifier-rule / 12 different** — the 10 extra being exactly the trial set. Consequences and the two mitigations: [[Readable Java template — Track C]] §11.

The 13 without a twin: 7 Jackson mixins (`ActorMixin`, `AgentMixin`, `DataSetMixin`, `EnergyModelMixin`, `IgnoreClassMixin`, `PopulationMixin`, `TableFunctionMixin` — deliberately skipped by the codemod, they target AnyLogic runtime types), `J_FlowsMapEnumMap`, and 5 `J_HeatingManagementBuilding*`/`Profile*` classes that the port did not need.

## Counts, totalled

| Bucket | What it is | Files | Lines | Formatter |
|---|---|---:|---:|---|
| **A1** | engine `_alp/Classes` → `codemod_classes.py` | 138 | 17,643 | **fair game** |
| **A3** | Interface-Loader `_alp/Classes` → codemod | 6 | 1,507 | **fair game** |
| **A2** | engine `_alp/Agents` → `extract_agents.py` | 26 | 6,284 | fair game, **deferred to pass 2** |
| **A4** | `.alpx` `<OptionList>` → `extract_enums.py` (`OL_*`) | 41 | 525 | **excluded — frozen floor F1** |
| **B** | port scaffolding written during the port | 27 | 11,445 | **excluded — Claude's code** |
| **C** | AnyLogic engine API stubs (`anylogicstub`) | 12 | 357 | **excluded — Claude's code** |
| **D** | the modelers' own Java library (`zeroPackage`) | 6 | 994 | **excluded — team-authored, pre-lux2** |
| **E** | lux2-era tests | 9 | 593 | **excluded — new-build** |
| | **total** | **265** | **39,348** | |

**AnyLogic-derived: 211 files / 25,959 lines — 66% of the backend Java by line.**

**Formattable now: 138 files / 17,843 lines** = A1 (138 / 17,643) minus the three carve-outs `J_AVGC_data`, `J_AssetsMetaData`, `J_EAFuelVehicle` (555 lines), plus the three A3 files that live in `energy\lux\model\` (755 lines). The three A3 files in `energy\lux\loader\` are held back for Track F.

**Trial: 10 files / 2,540 lines** — listed in `lux2-vault\Log-sessions\ORCH-claims.md`, claimed there before any formatting commit so Track A can exclude them.

### The judgement calls, stated

Four classifications are judgement, not measurement, so they are argued rather than asserted:

1. **`HeadlessLoader.java` (3,677 lines) is bucket B, not A** — even though it is a line-by-line port of `Zero_Loader.f_startUpLoader_default`. Its own header says *"PHASE 2: headless port of the Zero loader's build path"*: it was **written** by the AI, not **emitted** by AnyLogic. Erik's caveat is about who typed the characters, and the AI typed these. Same reasoning for `SliderCatalog`, `SliderEffects`, `RapidRunSerializer`, `ParityHarness`, `CatalogServer`, `CompanyScenario`, `VehicleScenario`, `ZeroDatabase` and the `app\Run*` entry points.
2. **`zeroPackage\*` (6 files, 994 lines) is bucket D, excluded.** This is `ZeroPackage.jar`'s source — a hand-written Zenmo Java library that the AnyLogic model depends on, not export output. It is neither AnyLogic-emitted nor AI-written, so neither caveat's *inclusion* applies and both caveats' spirit says leave it. If the team wants it formatted, that is a one-line change to the target list — and it should be their call, since `BatteryScheduler.java` carries large commented-out alternative implementations that read as someone's working notes.
3. **`ZLink.java` and `ZeroAgent.java` are bucket B**, despite living in `energy.lux.model` next to 200 ported files. Their own javadoc says *"Synthetic stub (not in source)"*: the port invented them so the codemod output would compile.
4. **The 26 Agent classes (A2) are fair game but deferred.** They are genuinely AnyLogic-derived and they are the ugliest and largest files in the tree (`EnergyModel`, `GridConnection`, `GridNode`). But: (a) they have **no `_alp` Java twin**, so the provenance verifier cannot check them — the safety net Track C leans on does not exist for these; (b) five of them use `java.lang.reflect`, which puts their **method order** on the frozen floor (template F5); (c) `EnergyModel` and `GridConnection` are where the collection-creation order that cost 1,296 MWh actually lives. Formatting them is a second pass with its own measurement, not a line item in the first one.

### What the team-authored exclusion actually covers

Zero backend `.java` files are authored by Erikvv or AteZenmo *as content* — Erik's 7 commits are the repo scaffolding (`Initial gradle project`, `Fix AnyLogic database access`, `Add frontend`, `Update gradle`, 3× readme). His hand is on the **build**, not the Java: `backend\build.gradle.kts`, `backend\settings.gradle.kts`, `backend\merged\build.gradle.kts`, `backend\gradle\libs.versions.toml`, `gradlew`/`gradlew.bat`, `.github\workflows\ci.yml`, and the frontend. **None of those are touched by Track C** — the formatter is Java-source only, and the pipeline's target list is an explicit committed file (`tools\format-targets.txt`), not a glob that could drift onto them.

---

## The full table — all 265 files

### A1 — engine `_alp/Classes` → `codemod_classes.py`

138 files, 17,643 lines — **fair game**  ·  `backend/merged/src/main/java/energy/lux/model`

| File | lines | code vs `_alp` original | verdict |
|---|---:|---|---|
| `DataOut` | 33 | identical | in scope |
| `DataSetConstructor` | 34 | identical | in scope |
| `DoubleCompare` | 51 | identical | in scope |
| `GISUtil` | 21 | identical | in scope |
| `I_AggregatorAssetManagement` | 30 | identical | in scope |
| `I_AggregatorBatteryManagement` | 31 | identical | in scope |
| `I_AggregatorChargingManagement` | 30 | identical | in scope |
| `I_AggregatorEnergyManagement` | 78 | identical | in scope |
| `I_AggregatorHeatingManagement` | 30 | identical | in scope |
| `I_AssetManagement` | 30 | identical | in scope |
| `I_AssetOwner` | 31 | identical | in scope |
| `I_BackupGeneratorManagement` | 31 | identical | in scope |
| `I_BatteryManagement` | 31 | identical | in scope |
| `I_ChargePointRegistration` | 29 | identical | in scope |
| `I_ChargingManagement` | 40 | identical | in scope |
| `I_ChargingRequest` | 53 | identical | in scope |
| `I_CurtailManagement` | 31 | identical | in scope |
| `I_ElectrolyserManagement` | 31 | identical | in scope |
| `I_EnergyData` | 20 | identical | in scope |
| `I_EnergyManagement` | 173 | identical | in scope |
| `I_FlexProfileManagement` | 23 | identical | in scope |
| `I_GridOperatorTariffs` | 17 | identical | in scope |
| `I_HeatingAsset` | 28 | identical | in scope |
| `I_HeatingManagement` | 45 | identical | in scope |
| `I_ProfileAsset` | 42 | identical | in scope |
| `I_StoreStatesAndReset` | 34 | identical | in scope |
| `I_Vehicle` | 46 | identical | in scope |
| `J_AVGC_Economic_data` | 164 | identical | in scope |
| `J_AVGC_data` | 166 | declared-diff | carve-out — declared-different, Track A ground |
| `J_AccumulatorMap` | 194 | identical | in scope |
| `J_ActivityTracker` | 48 | identical | in scope |
| `J_ActivityTrackerCooking` | 161 | qualifier-rule | in scope |
| `J_ActivityTrackerTrips` | 281 | identical | in scope |
| `J_ActorData` | 148 | identical | in scope |
| `J_Address` | 184 | identical | in scope |
| `J_AggregatorBatteryManagementCollectiveSelfConsumption_batterySize` | 88 | identical | in scope |
| `J_AggregatorBatteryManagementCollectiveSelfConsumption_exportRate` | 144 | identical | in scope |
| `J_AggregatorBatteryManagementCollectiveSelfConsumption_exportRateGH` | 110 | identical | in scope |
| `J_AggregatorBatteryManagementOff` | 72 | identical | in scope |
| `J_AggregatorEnergyManagementDefault` | 110 | identical | in scope |
| `J_AssetFlows` | 117 | identical | in scope |
| `J_AssetFlowsAccumulatorMap` | 177 | identical | in scope |
| `J_AssetsMetaData` | 177 | identical | carve-out — claimed elsewhere |
| `J_BackupGeneratorManagementContractCapacity` | 76 | identical | in scope |
| `J_BackupGeneratorManagementExternalSetpoint` | 68 | identical | in scope |
| `J_BatteryManagementExternalSetpoint` | 88 | identical | in scope |
| `J_BatteryManagementLocalBalancing` | 115 | identical | in scope |
| `J_BatteryManagementOff` | 76 | identical | in scope |
| `J_BatteryManagementPeakShaving` | 191 | identical | in scope |
| `J_BatteryManagementPeakShavingForecast` | 243 | identical | **TRIAL** |
| `J_BatteryManagementPrice` | 126 | identical | in scope |
| `J_BatteryManagementProfile` | 91 | identical | in scope |
| `J_BatteryManagementSelfConsumption` | 75 | identical | in scope |
| `J_BatteryManagementSelfConsumptionGridNode` | 79 | identical | in scope |
| `J_CapacitySharingContract` | 94 | identical | in scope |
| `J_ChargePoint` | 213 | identical | **TRIAL** |
| `J_ChargingManagementExternalSetpoint` | 98 | identical | in scope |
| `J_ChargingManagementGridBalancing` | 118 | identical | in scope |
| `J_ChargingManagementLocalBalancing` | 114 | identical | in scope |
| `J_ChargingManagementMaxAvailablePower` | 118 | identical | in scope |
| `J_ChargingManagementOffPeak` | 149 | identical | in scope |
| `J_ChargingManagementPrice` | 111 | identical | in scope |
| `J_ChargingManagementPriceScheduled` | 205 | identical | in scope |
| `J_ChargingManagementSimple` | 93 | identical | in scope |
| `J_ChargingSessionData` | 137 | identical | in scope |
| `J_ConnectionContract` | 40 | qualifier-rule | in scope |
| `J_ConnectionMetaData` | 175 | identical | in scope |
| `J_Contract` | 61 | identical | in scope |
| `J_CurtailManagementContractCapacity` | 70 | identical | in scope |
| `J_CurtailManagementExternalSetpoint` | 83 | identical | in scope |
| `J_CurtailManagementNodalPricing` | 77 | identical | in scope |
| `J_CurtailManagementPrice` | 71 | identical | in scope |
| `J_DataSetMap` | 103 | identical | in scope |
| `J_DeliveryContract` | 64 | qualifier-rule | in scope |
| `J_EA` | 156 | identical | in scope |
| `J_EAAirco` | 56 | qualifier-rule | in scope |
| `J_EABuilding` | 287 | qualifier-rule | in scope |
| `J_EAChargingSession` | 306 | qualifier-rule | in scope |
| `J_EAConsumption` | 90 | identical | in scope |
| `J_EAConversion` | 159 | qualifier-rule | in scope |
| `J_EAConversionAirConditioner` | 98 | identical | in scope |
| `J_EAConversionElectricHeater` | 56 | identical | in scope |
| `J_EAConversionElectrolyser` | 184 | qualifier-rule | in scope |
| `J_EAConversionGasBurner` | 52 | qualifier-rule | in scope |
| `J_EAConversionGasCHP` | 124 | qualifier-rule | in scope |
| `J_EAConversionHeatDeliverySet` | 61 | qualifier-rule | in scope |
| `J_EAConversionHeatPump` | 166 | qualifier-rule | in scope |
| `J_EAConversionHob` | 72 | identical | in scope |
| `J_EAConversionHydrogenBurner` | 44 | qualifier-rule | in scope |
| `J_EAEV` | 329 | identical | **TRIAL** |
| `J_EAFixed` | 34 | identical | in scope |
| `J_EAFlex` | 36 | identical | in scope |
| `J_EAFlexProfile` | 154 | identical | in scope |
| `J_EAFuelVehicle` | 212 | declared-diff | carve-out — changed by PR #22 today |
| `J_EAPetroleumFuelTractor` | 122 | identical | in scope |
| `J_EAProduction` | 159 | qualifier-rule | in scope |
| `J_EAProfile` | 181 | identical | in scope |
| `J_EAStorage` | 170 | identical | **TRIAL** |
| `J_EAStorageElectric` | 161 | identical | in scope |
| `J_EAStorageGas` | 98 | qualifier-rule | in scope |
| `J_EAStorageHeat` | 230 | qualifier-rule | in scope |
| `J_ElectrolyserManagementPowerSurplus` | 285 | identical | **TRIAL** |
| `J_ElectrolyserManagementPrice` | 174 | identical | in scope |
| `J_EnergyManagementDefault` | 173 | identical | in scope |
| `J_EnergyManagementElectrolyser` | 138 | identical | in scope |
| `J_ExperimentSettingsData` | 90 | identical | in scope |
| `J_FlexProfileManagementDefault` | 58 | identical | in scope |
| `J_FlexProfileManagementHeatprofileHeatpump` | 185 | identical | in scope |
| `J_FlowPacket` | 35 | identical | in scope |
| `J_FlowsMap` | 134 | identical | in scope |
| `J_HeatingFunctionLibrary` | 109 | identical | in scope |
| `J_HeatingManagementCHP` | 128 | identical | in scope |
| `J_HeatingManagementDistrictHeating` | 155 | identical | in scope |
| `J_HeatingManagementGhost` | 109 | identical | in scope |
| `J_HeatingManagementHeatpumpOffPeak` | 400 | identical | **TRIAL** |
| `J_HeatingManagementNeighborhood` | 356 | identical | in scope |
| `J_HeatingManagementPIcontrol` | 280 | identical | **TRIAL** |
| `J_HeatingManagementPIcontrolHybridHeatpump` | 275 | identical | in scope |
| `J_HeatingManagementProfileHybridHeatPump` | 171 | identical | in scope |
| `J_HeatingManagementSimple` | 273 | identical | in scope |
| `J_HeatingPreferences` | 106 | identical | in scope |
| `J_HourlyCurvesData` | 75 | identical | in scope |
| `J_LiveData` | 205 | identical | in scope |
| `J_LoadDurationCurves` | 219 | identical | **TRIAL** |
| `J_PBLParameters` | 62 | identical | in scope |
| `J_ProfileForecaster` | 69 | identical | in scope |
| `J_ProfilePointer` | 118 | identical | in scope |
| `J_RapidRunData` | 1128 | identical | in scope |
| `J_ReducedFlowsMap` | 66 | identical | in scope |
| `J_SimulationResults` | 172 | identical | in scope |
| `J_TaxContract` | 41 | qualifier-rule | in scope |
| `J_TimeParameters` | 188 | identical | **TRIAL** |
| `J_TimeVariables` | 137 | identical | in scope |
| `J_TransportContract` | 50 | qualifier-rule | in scope |
| `J_ValueMap` | 131 | identical | in scope |
| `LUXMath` | 92 | identical | in scope |
| `ZeroAccumulator` | 410 | identical | in scope |
| `ZeroTimeSeries` | 213 | identical | **TRIAL** |

### A3 — Interface-Loader `_alp/Classes` → codemod

6 files, 1,507 lines — **fair game**  ·  `backend/merged/src/main/java/energy/lux/loader`, `backend/merged/src/main/java/energy/lux/model`

Verified against `C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\Classes` — a **separate** run of the verifier from the engine batch above, and a less clean result: five of the six carry port edits.

| File | lines | code vs `_alp` original | verdict |
|---|---:|---|---|
| `J_GridOperatorTariffsEnexis_2025` | 279 | identical | in scope |
| `J_PBLUtil` | 123 | different — class made `final` | in scope |
| `J_RemainingTotals` | 178 | different — visibility narrowed at the class declaration | in scope |
| `J_RemainingTotalsManager` | 451 | different — `AVGC_data` → `J_AVGC_data` (port rename) | in scope |
| `J_scenario_Current` | 238 | different — `@JsonAutoDetect` block dropped by the port | in scope |
| `J_scenario_Future` | 238 | different — `@JsonAutoDetect` block dropped by the port | in scope |

**Ownership note:** the three files in `energy\lux\loader\` (`J_PBLUtil`, `J_RemainingTotals`, `J_RemainingTotalsManager`, 752 lines) sit on **Track F's** ground — the loader split, which ships as an open PR for Ate. Under the ownership map's four-way exclusion (A-xor-C-xor-F-xor-G3) Track C does **not** take them while F is live. The three in `energy\lux\model\` (755 lines) are unencumbered.

### A2 — engine `_alp/Agents` → `extract_agents.py`

26 files, 6,284 lines — fair game, **deferred to pass 2**  ·  `backend/merged/src/main/java/energy/lux/model`

| File | lines | note |
|---|---:|---|
| `A_SubTenant` | 28 | reconstructed from XML; no `_alp` Java twin to verify against |
| `Actor` | 39 | uses `java.lang.reflect` — method order frozen (F5) |
| `ConnectionOwner` | 612 | reconstructed from XML; no `_alp` Java twin to verify against |
| `EnergyCoop` | 1390 | reconstructed from XML; no `_alp` Java twin to verify against |
| `EnergyDataViewer` | 6 | reconstructed from XML; no `_alp` Java twin to verify against |
| `EnergyModel` | 1518 | uses `java.lang.reflect` — method order frozen (F5) |
| `EnergySupplier` | 113 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GCDistrictHeating` | 73 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GCEnergyConversion` | 20 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GCEnergyProduction` | 28 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GCGridBattery` | 20 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GCHouse` | 47 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GCIndustry` | 6 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GCNeighborhood` | 48 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GCPublicCharger` | 20 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GCUtility` | 22 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GIS_Building` | 16 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GIS_Object` | 110 | uses `java.lang.reflect` — method order frozen (F5) |
| `GIS_Parcel` | 6 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GovernmentLayer` | 6 | reconstructed from XML; no `_alp` Java twin to verify against |
| `GridConnection` | 1282 | uses `java.lang.reflect` — method order frozen (F5) |
| `GridNode` | 727 | uses `java.lang.reflect` — method order frozen (F5) |
| `GridOperator` | 102 | reconstructed from XML; no `_alp` Java twin to verify against |
| `NationalEnergyMarket` | 33 | reconstructed from XML; no `_alp` Java twin to verify against |
| `UI_EnergyAsset` | 6 | reconstructed from XML; no `_alp` Java twin to verify against |
| `UI_GridNode` | 6 | reconstructed from XML; no `_alp` Java twin to verify against |

### A4 — `Zero_engine.alpx` `<OptionList>` → `extract_enums.py`

41 files, 525 lines — **excluded — frozen floor F1**  ·  `backend/merged/src/main/java/energy/lux/model`

| File | lines | first introduced by |
|---|---:|---|
| `OL_ActorType` | 6 | `ed7021e` Erik van Velzen |
| `OL_AmbientTempType` | 10 | `ed7021e` Erik van Velzen |
| `OL_AssetFlowCategories` | 33 | `ed7021e` Erik van Velzen |
| `OL_BatteryOperationMode` | 15 | `ed7021e` Erik van Velzen |
| `OL_BuildingType` | 11 | `ed7021e` Erik van Velzen |
| `OL_ChargingAttitude` | 14 | `ed7021e` Erik van Velzen |
| `OL_ConnectionContractType` | 7 | `ed7021e` Erik van Velzen |
| `OL_ConnectionOwnerType` | 16 | `ed7021e` Erik van Velzen |
| `OL_ConnectionSizeType` | 7 | `ed7021e` Erik van Velzen |
| `OL_ContractType` | 9 | `ed7021e` Erik van Velzen |
| `OL_Days` | 12 | `ed7021e` Erik van Velzen |
| `OL_DeliveryContractType` | 11 | `ed7021e` Erik van Velzen |
| `OL_EAConversionTypes` | 11 | `ed7021e` Erik van Velzen |
| `OL_EAProductionTypes` | 8 | `ed7021e` Erik van Velzen |
| `OL_ElectrolyserOperationMode` | 7 | `ed7021e` Erik van Velzen |
| `OL_ElectrolyserState` | 11 | `ed7021e` Erik van Velzen |
| `OL_EnergyAssetType` | 51 | `ed7021e` Erik van Velzen |
| `OL_EnergyCarriers` | 11 | `ed7021e` Erik van Velzen |
| `OL_EnergyTaxesBracket` | 10 | `ed7021e` Erik van Velzen |
| `OL_FlowsMapKeys` | 17 | `ed7021e` Erik van Velzen |
| `OL_GISObjectType` | 24 | `ed7021e` Erik van Velzen |
| `OL_GridConnectionEnergyLabel` | 14 | `ed7021e` Erik van Velzen |
| `OL_GridConnectionHeatingType` | 15 | `ed7021e` Erik van Velzen |
| `OL_GridConnectionInsulationLabel` | 14 | `ed7021e` Erik van Velzen |
| `OL_GridNodeProfileLoaderType` | 9 | `ed7021e` Erik van Velzen |
| `OL_GridNodeType` | 29 | `ed7021e` Erik van Velzen |
| `OL_GridOperator` | 9 | `ed7021e` Erik van Velzen |
| `OL_HeatpumpType` | 8 | `ed7021e` Erik van Velzen |
| `OL_HouseholdCookingMethod` | 9 | `ed7021e` Erik van Velzen |
| `OL_MobilityPatternType` | 8 | `ed7021e` Erik van Velzen |
| `OL_PBL_DwellingType` | 12 | `ed7021e` Erik van Velzen |
| `OL_PBL_OwnershipType` | 9 | `ed7021e` Erik van Velzen |
| `OL_PVOrientation` | 8 | `ed7021e` Erik van Velzen |
| `OL_ParkingSpaceType` | 10 | `ed7021e` Erik van Velzen |
| `OL_ProfileUnits` | 12 | `ed7021e` Erik van Velzen |
| `OL_ResultScope` | 9 | `ed7021e` Erik van Velzen |
| `OL_SurveyType` | 12 | `ed7021e` Erik van Velzen |
| `OL_TaxContractType` | 7 | `ed7021e` Erik van Velzen |
| `OL_TransportContractType` | 9 | `ed7021e` Erik van Velzen |
| `OL_UserNBHAccessType` | 12 | `ed7021e` Erik van Velzen |
| `OL_VehicleType` | 9 | `ed7021e` Erik van Velzen |

### B — port scaffolding, written during the lux-refactor port

27 files, 11,445 lines — **excluded — Claude's code (Erik's caveat)**  ·  `backend/merged/src/main/java/energy/lux/app`, `backend/merged/src/main/java/energy/lux/catalog`, `backend/merged/src/main/java/energy/lux/loader`, `backend/merged/src/main/java/energy/lux/model`, `backend/merged/src/main/java/energy/lux/parity`, `backend/merged/src/main/java/energy/lux/results`, `backend/merged/src/main/java/energy/lux/scenario`, `backend/merged/src/main/java/energy/lux/server`, `backend/merged/src/main/java/energy/lux/util`

| File | lines | first introduced by |
|---|---:|---|
| `RunBusinessparkElectricity` | 51 | `ed7021e` Erik van Velzen |
| `RunCatalogServer` | 22 | `ed7021e` Erik van Velzen |
| `RunResidentialElectricity` | 64 | `ed7021e` Erik van Velzen |
| `RunWoonwijkScenarios` | 107 | `ed7021e` Erik van Velzen |
| `CapacitySharingEffects` | 303 | `f82f8d0` Auke Hoekstra |
| `SliderCatalog` | 1124 | `ed7021e` Erik van Velzen |
| `SliderDef` | 98 | `ed7021e` Erik van Velzen |
| `SliderEffects` | 1062 | `ed7021e` Erik van Velzen |
| `SliderKind` | 20 | `ed7021e` Erik van Velzen |
| `BusinessparkScenario` | 181 | `ed7021e` Erik van Velzen |
| `HeadlessLoader` | 3677 | `ed7021e` Erik van Velzen |
| `InterfaceStartup` | 186 | `ed7021e` Erik van Velzen |
| `LoaderData` | 117 | `ed7021e` Erik van Velzen |
| `LoaderRandom` | 63 | `ed7021e` Erik van Velzen |
| `ProfileUpsampler` | 93 | `ed7021e` Erik van Velzen |
| `ProjectConfig` | 63 | `ed7021e` Erik van Velzen |
| `ProjectUserData` | 73 | `ed7021e` Erik van Velzen |
| `SurveyProvider` | 63 | `ed7021e` Erik van Velzen |
| `ZeroDatabase` | 389 | `ed7021e` Erik van Velzen |
| `ZLink` | 6 | `ed7021e` Erik van Velzen |
| `ZeroAgent` | 6 | `ed7021e` Erik van Velzen |
| `ParityHarness` | 554 | `ed7021e` Erik van Velzen |
| `RapidRunSerializer` | 1317 | `ed7021e` Erik van Velzen |
| `CompanyScenario` | 439 | `ed7021e` Erik van Velzen |
| `VehicleScenario` | 874 | `ed7021e` Erik van Velzen |
| `CatalogServer` | 444 | `ed7021e` Erik van Velzen |
| `RepoRoot` | 49 | `ed7021e` Erik van Velzen |

### C — AnyLogic engine API stubs, hand-written for the port

12 files, 357 lines — **excluded — Claude's code**  ·  `backend/anylogicstub/src/main/java/com/anylogic/engine`, `backend/anylogicstub/src/main/java/com/anylogic/engine/analysis`

| File | lines | first introduced by |
|---|---:|---|
| `Agent` | 76 | `ed7021e` Erik van Velzen |
| `AgentArrayList` | 9 | `ed7021e` Erik van Velzen |
| `Engine` | 10 | `ed7021e` Erik van Velzen |
| `Experiment` | 7 | `ed7021e` Erik van Velzen |
| `GISRegion` | 14 | `ed7021e` Erik van Velzen |
| `LineStyle` | 4 | `ed7021e` Erik van Velzen |
| `Pair` | 13 | `ed7021e` Erik van Velzen |
| `TextFile` | 88 | `ed7021e` Erik van Velzen |
| `Utilities` | 65 | `ed7021e` Erik van Velzen |
| `UtilitiesArray` | 13 | `ed7021e` Erik van Velzen |
| `UtilitiesCollection` | 27 | `ed7021e` Erik van Velzen |
| `DataSet` | 31 | `ed7021e` Erik van Velzen |

### D — the modelers' own Java library (`ZeroPackage.jar` source)

6 files, 994 lines — **excluded — team-authored, pre-lux2**  ·  `backend/merged/src/main/java/zeroPackage`

| File | lines | first introduced by |
|---|---:|---|
| `BatteryAsset` | 50 | `ed7021e` Erik van Velzen |
| `BatteryScheduler` | 618 | `ed7021e` Erik van Velzen |
| `FlexAssetScheduler` | 158 | `ed7021e` Erik van Velzen |
| `FlexConsumptionAsset` | 41 | `ed7021e` Erik van Velzen |
| `Market` | 88 | `ed7021e` Erik van Velzen |
| `ZeroMath` | 39 | `ed7021e` Erik van Velzen |

### E — lux2-era tests, written this weekend

9 files, 593 lines — **excluded — new-build**  ·  `backend/merged/src/test/java/energy/lux/catalog`, `backend/merged/src/test/java/energy/lux/loader`, `backend/merged/src/test/java/energy/lux/parity`, `backend/merged/src/test/java/energy/lux/spike`, `backend/merged/src/test/java/energy/lux/testsupport`

| File | lines | first introduced by |
|---|---:|---|
| `CapacitySharingTest` | 101 | `f82f8d0` Auke Hoekstra |
| `IngestTest` | 76 | `f82f8d0` Auke Hoekstra |
| `RunTest` | 90 | `f82f8d0` Auke Hoekstra |
| `BusinessparkAnchorTest` | 41 | `f82f8d0` Auke Hoekstra |
| `WoonwijkAnchorTest` | 37 | `f82f8d0` Auke Hoekstra |
| `MicroModelTest` | 85 | `f82f8d0` Auke Hoekstra |
| `SmokeTest` | 54 | `f82f8d0` Auke Hoekstra |
| `AnchorCheck` | 66 | `f82f8d0` Auke Hoekstra |
| `DemoData` | 43 | `f82f8d0` Auke Hoekstra |