# Contract inventory — the 9 API endpoints

*Groundwork for [GitHub issue #2](https://github.com/Zenmo/lux2/issues/2) (Erik's API design), asked for by [[Architecture review - LUX v2 forward plan]] §5 Arc E. Written 26 Jul 2026 by an executor session on Auke's go for card A-21. Index: [[Plans]].*

**Measured on `bc04574`.** Every count, type and consumer in this note was read from the committed source at that sha. No server was started; the key trees come from the serializer and catalog sources, not from a live response.

**This note describes, it does not propose.** It is deliberately plain markdown and not OpenAPI, JSON Schema, TypeScript, or any other schema language — which format the contract eventually takes is part of Erik's design and is not pre-empted here. There is no recommendation section, and no key is called good or bad. Where the source does something surprising, the surprise is stated as a fact with the line it comes from.

---

## 1. What was read, and how it was counted

### Sources

| What | Full path |
|---|---|
| Endpoint registration + 9 handlers | `C:\dev\lux2\backend\merged\src\main\java\energy\lux\server\CatalogServer.java` |
| The results/scope/coop payloads | `C:\dev\lux2\backend\merged\src\main\java\energy\lux\results\RapidRunSerializer.java` |
| `/catalog` tabs + sliders | `C:\dev\lux2\backend\merged\src\main\java\energy\lux\catalog\SliderCatalog.java`, `…\catalog\SliderDef.java` |
| `/catalog` settings + help texts | `C:\dev\lux2\backend\merged\src\main\java\energy\lux\catalog\ProjectSettings.java`, `…\catalog\InfoTexts.java` |
| `/company` control catalogue | `C:\dev\lux2\backend\merged\src\main\java\energy\lux\catalog\CompanyCatalog.java` |
| `/capacity-sharing` controls + state | `C:\dev\lux2\backend\merged\src\main\java\energy\lux\catalog\CapacitySharingCatalog.java`, `…\catalog\CapacitySharingEffects.java` |
| Frontend client + consumers | everything under `C:\dev\lux2\frontend\src\` (47 files) |

The nine endpoints are the nine `server.createContext(…)` calls in `CatalogServer.start()` (lines 115–123).

### Counting rule

> **One key path counts as one key.** A branch key (an object or array that holds other keys) counts, and so does every leaf. An array of objects contributes its own key plus each element key **once** (so `gridConnections` + its 16 element keys = 17, whatever the array length). A map with data-dependent keys (`appliedValues`, `infoTexts`) counts as **one** key; its entry count is stated separately.

Two totals follow from that rule and both are reported below: the **per-endpoint key-path count** (the same shape counted again wherever it reappears, because it is a real key in a real response) and the **distinct key-name count** across all nine endpoints.

### Type column

"Java-side type" is the declared type of the value that is put into the map, not a guess about the wire. The JSON type follows from Jackson's default mapping (`double` → number, `double[]` → array of numbers, `boolean` → true/false, enum → its `toString()` string, `null` → null).

One convention runs through the whole serializer and is worth stating once: `RapidRunSerializer.putD` (line 1465) writes `null` instead of the number whenever the double is **not finite** (NaN or ±Infinity), because JSON has neither. Every key marked *putD* below is therefore `number | null` even where the Java type is a primitive `double`. Keys written with a plain `map.put` are **not** guarded that way — `CapacitySharingCatalog.capacityPicture` and `CompanyCatalog` write raw doubles.

### Consumer column

The consumers were found by searching every key string in `C:\dev\lux2\frontend\src\`. Paths in the tables are **relative to that folder** (so `lib\charts.ts` means `C:\dev\lux2\frontend\src\lib\charts.ts`), because a full path per cell would make the tables unreadable.

Keys whose name is a common English word (`total`, `source`, `count`, `live`, `mode`, `energy`, `contract`, `results`, `scenario`, …) match hundreds of unrelated lines, so for those the search was narrowed to the property access (`costs?.total`, `coverage?.live`, `geo?.buildings`) and the reading site was opened to confirm it. Three cell values are used:

- a file (with a line number where the read is a single identifiable site) — that file reads this key;
- **not consumed** — no read of this key path was found anywhere in `frontend\src` at `bc04574`;
- *not read from this document* — the same key name is read, but from a different endpoint's response; this copy has no reader.

---

## 2. The nine endpoints at a glance

| # | Methods | Path | Handler (`CatalogServer.java`) | Response key paths | Frontend entry point |
|---|---|---|---|---|---|
| 1 | GET | `/catalog` | `handleCatalog` (141) | 45 | `lib\api.js` → `getCatalog` |
| 2 | POST | `/values` | `handleValues` (710) | 165 | `lib\api.js` → `postValues` |
| 3 | GET | `/results` | `handleResults` (153) | 165 | `lib\api.js` → `getResults` |
| 4 | GET | `/scope` | `handleScope` (172) | 170 (gc 100 + node 70) | `lib\api.js` → `getScope` |
| 5 | GET, POST | `/coop` | `handleCoop` (209) | 73 | `lib\api.js` → `getCoop` |
| 6 | GET | `/geo` | `handleGeo` (545) | 32 | `lib\api.js` → `getGeo` |
| 7 | GET, POST | `/company` | `handleCompany` (266) | 216 (GET 44, POST 216) | `lib\api.js` → `getCompany` / `postCompany` |
| 8 | GET, POST | `/capacity-sharing` | `handleCapacitySharing` (417) | 224 (GET 50, POST 224) | `lib\api.js` → `getCapacitySharing` / `postCapacitySharing` |
| 9 | GET | `/datasets` | `handleDatasets` (133) | 3 | `lib\api.js` → `isLive` (body discarded) |

All nine answer a CORS preflight (`OPTIONS`) with **204 and no body** (`preflight`, line 860), and all nine send `Access-Control-Allow-Origin: *`. Every endpoint except `/datasets` takes `?dataset=businesspark|woonwijk`, defaulting to `businesspark` (`datasetParam`, line 832).

**Totals measured on `bc04574`:**

| Measure | Count |
|---|---|
| Key paths summed over the nine endpoints (each endpoint's shapes counted once) | **1 093** |
| Distinct key **names** across all nine endpoints | **245** |
| Of those, `/results` (= `POST /values`) alone | 165 paths |
| Dynamic-key maps (counted as 1 each) | `appliedValues`, `appliedCompanyValues`, `infoTexts` |
| `infoTexts` entries | 60 |
| Slider definitions the catalog can emit | 35 |

The architecture review's figure was "248 hand-built JSON keys". This inventory counts **245 distinct key names** on `bc04574` under the rule in §1. The two numbers are close but were not produced by the same procedure; this note states its rule so the count can be re-run, and does not claim to reproduce the review's.

---

## 3. Shared shapes

Six shapes appear at more than one place in the tree. They are tabulated once here; the endpoint sections reference them by tag.

### S1 — duration curve (`{kW, hours}`)

`RapidRunSerializer.curveOf`, lines 1333 and 1341.

| Key | Java-side type | JSON | Null when | Consumed by |
|---|---|---|---|---|
| `kW` | `double[]` (index-downsampled to ≤ 2 000 points, endpoints kept) | number[] \| null | the source array/DataSet is null or empty | `lib\charts.ts` (`DurationCurve`) |
| `hours` | `double` | number | never (0.0 for an empty curve) | `lib\charts.ts` |

### S2 — week slice (`{production_kW, consumption_kW}`)

`RapidRunSerializer.weekSlice`, line 573. 168 h at 0.25 h = 672 samples.

| Key | Java-side type | JSON | Null when | Consumed by |
|---|---|---|---|---|
| `production_kW` | `double[]` | number[] \| null | ELECTRICITY has no production accumulator for this scope | `lib\charts.ts` |
| `consumption_kW` | `double[]` | number[] \| null | ELECTRICITY has no consumption accumulator for this scope | `lib\charts.ts` |

### S3 — sankey block (8 keys)

`RapidRunSerializer.sankeyOf`, line 589. All eight are *putD*. A carrier that is not active for the scope is emitted as `0.0`, not omitted (`importMWh`/`exportMWh` guards, lines 603/608).

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `selfConsumed_MWh` | `double` *putD* | number \| null | `lib\charts.ts`, `lib\components\ScopePanel.svelte`, `lib\components\CompanyPanel.svelte` |
| `importElectricity_MWh` | `double` *putD* | number \| null | `lib\charts.ts` |
| `importMethane_MWh` | `double` *putD* | number \| null | `lib\charts.ts` |
| `importPetroleum_MWh` | `double` *putD* | number \| null | `lib\charts.ts` |
| `importHeat_MWh` | `double` *putD* | number \| null | `lib\charts.ts` |
| `importHydrogen_MWh` | `double` *putD* | number \| null | `lib\charts.ts` |
| `exportElectricity_MWh` | `double` *putD* | number \| null | `lib\charts.ts` |
| `exportHydrogen_MWh` | `double` *putD* | number \| null | `lib\charts.ts` |

### S4 — netLoad block, connection/model scope (29 keys)

`RapidRunSerializer.netLoadOf`, line 622.

| Key | Java-side type | JSON | Null when | Consumed by |
|---|---|---|---|---|
| `total` | S1 | object | — | `lib\charts.ts` (`NetLoadData`), `lib\components\ScopePanel.svelte` |
| `summer` | S1 | object | — | idem |
| `winter` | S1 | object | — | idem |
| `daytime` | S1 | object | — | idem |
| `nighttime` | S1 | object | — | idem |
| `weekday` | S1 | object | — | idem |
| `weekend` | S1 | object | — | idem |
| `contractedDeliveryCapacity_kW` | `double` *putD* | number \| null | non-finite | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `contractedFeedinCapacity_kW` | `double` *putD* | number \| null | non-finite | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `deliveryCapacityKnown` | `boolean` | true/false | never | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `feedinCapacityKnown` | `boolean` | true/false | never | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `peakDelivery_kW` | `double` *putD* | number \| null | non-finite | `lib\charts.ts`, `App.svelte`, `lib\filters.ts` |
| `peakFeedin_kW` | `double` *putD* | number \| null | non-finite | `lib\charts.ts`, `App.svelte`, `lib\filters.ts` |
| `growthFactor_fr` | `Double` (from `getFlexPotential().getFirst()`) | number \| null | delivery capacity unknown, or non-finite | **not consumed** |
| `requiredBatteryCapacity_kWh` | `Double` (`getFlexPotential().getSecond()`) | number \| null | idem | **not consumed** |

### S5 — netLoad block, node scope (24 keys)

`RapidRunSerializer.nodeLoadOf`, line 539. Same seven S1 curves; the envelope is the node's physical capacity, because a GridNode has no connection contract. **The whole block is `null`** when the node has no balance accumulator yet.

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `total`, `summer`, `winter`, `daytime`, `nighttime`, `weekday`, `weekend` | S1 (7×) | object | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `capacity_kW` | `double` *putD* | number \| null | `lib\components\ScopePanel.svelte`, `App.svelte` |
| `peakLoad_kW` | `double` *putD* | number \| null | `lib\components\ScopePanel.svelte`, `App.svelte` |
| `peakFeedin_kW` | `double` *putD* | number \| null | `lib\components\ScopePanel.svelte` |

### S6 — per-scope KPI block (8 keys)

Used by `/scope?type=gc` and `/coop`. All eight are *putD*.

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `produced_MWh` | `double` *putD* | number \| null | `App.svelte`, `lib\components\ScopePanel.svelte`, `lib\components\CompanyPanel.svelte`, `lib\filters.ts`, `lib\overlays.ts` |
| `consumed_MWh` | `double` *putD* | number \| null | idem |
| `import_MWh` | `double` *putD* | number \| null | idem |
| `export_MWh` | `double` *putD* | number \| null | idem |
| `peakDelivery_kW` | `double` *putD* | number \| null | idem |
| `peakFeedin_kW` | `double` *putD* | number \| null | idem |
| `selfConsumed_MWh` | `double` *putD* | number \| null | `lib\components\ScopePanel.svelte`, `lib\components\CompanyPanel.svelte` |
| `curtailed_MWh` | `double` *putD* | number \| null | `lib\components\ScopePanel.svelte`, `lib\components\CompanyPanel.svelte` |

---

## 4. `GET /catalog` — 45 key paths

**Handler** `handleCatalog` (line 141) → `SliderCatalog.toMap(em, scenario)` (line 568).
**Request:** `?dataset=` only. No body.
**Frontend:** `getCatalog` in `lib\api.js`, called from `App.svelte` (initial load, and re-read after every scenario switch); rendered by `lib\components\ControlPanel.svelte`.

### Root

| Key | Java-side type | JSON | Null when | Consumed by |
|---|---|---|---|---|
| `scenario` | `String` | string | never | `lib\components\ControlPanel.svelte` |
| `scenarios` | `List<String>` | string[] | never | `lib\components\ControlPanel.svelte` |
| `settings` | `Map<String,Object>` | object | never | **not consumed** — see below |
| `infoTexts` | `Map<String,String>` (60 entries, `InfoTexts.all()`) | object | never | **not consumed** |
| `tabs` | `List<Object>` | object[] | never | `App.svelte`, `lib\components\ControlPanel.svelte` |

The scenario list is project-dependent (`SliderCatalog.forProject`, line 558): the residential project and the business park get different lists; the default is `"Huidige situatie"`.

### `settings` (`ProjectSettings.toMap`, line 80)

| Key | Java-side type | JSON | Provenance (`settings.source`) | Consumed by |
|---|---|---|---|---|
| `timeStep_h` | `double` | number | `"model"` | **not consumed** |
| `summerWeekNumber` | `int` | number | `"model"` | **not consumed** |
| `winterWeekNumber` | `int` | number | `"model"` | **not consumed** |
| `simDuration_h` | `double` | number | `"model"` | **not consumed** |
| `isPublicModel` | `boolean` (hardcoded `false`) | false | `"remake-default"` | **not consumed** |
| `resultsUISelectedChartTypes_Energy` | `List<String>` (4 entries) | string[] | `"remake-default (…)"` | **not consumed** |
| `resultsUISelectedChartTypes_Economic` | `List<String>` (4) | string[] | `"remake-default (…)"` | **not consumed** |
| `resultsUISelectedChartTypes_Sustainability` | `List<String>` (1) | string[] | `"remake-default (…)"` | **not consumed** |
| `activeMapOverlayTypes` | `List<String>` (5 or 6; `PARKING_TYPE` added for the residential project) | string[] | `"remake-default (…)"` | **not consumed** |
| `source` | `Map<String,Object>` | object | — | **not consumed** |

`settings.source` repeats the nine key names above with a provenance string each (`"model"` or `"remake-default …"`), so the block carries 1 + 9 + 1 + 9 = 20 key paths.

**The whole block is served and unread at `bc04574`.** The two places that would use it hold their own copy instead: `lib\overlays.ts` implements the same `f_initializeMapOverlayButtons` fallback locally and its `loadedOverlays(projectType, activeMapOverlayTypes = null)` is called **without** the served list at both call sites (`App.svelte:218`, `lib\components\MapOverlayStrip.svelte:38`); `lib\results.ts:14` states in a comment that its `CHART_SELECTION` constant is "this frontend's stand-in for the project settings". So `settings` matches on a string search only inside comments.

### `tabs[]` → `groups[]` → `sliders[]`

| Key | Java-side type | JSON | Present when | Consumed by |
|---|---|---|---|---|
| `tabs[].id` | `String` | string | always | `lib\components\ControlPanel.svelte` |
| `tabs[].label` | `String` | string | always | `lib\components\ControlPanel.svelte` |
| `tabs[].groups` | `List<Object>` | object[] | always | `App.svelte`, `lib\components\ControlPanel.svelte` |
| `groups[].id` | `String` | string | always | **not consumed** |
| `groups[].label` | `String` | string | always | `lib\components\ControlPanel.svelte` (panel title) |
| `groups[].sliders` | `List<Object>` | object[] | always | `App.svelte`, `lib\components\ControlPanel.svelte` |
| `sliders[].id` | `String` | string | always | `App.svelte`, `Slider/Checkbox/Dropdown.svelte` |
| `sliders[].label` | `String` | string | always | `lib\components\Slider.svelte` and siblings |
| `sliders[].group` | `String` | string | always | **not consumed** (the frontend uses the `groups[]` nesting) |
| `sliders[].min` | `double` | number | always (live range wins over the declared bound when a `RangeReader` is set) | `lib\components\Slider.svelte` |
| `sliders[].max` | `double` | number | always (idem) | `lib\components\Slider.svelte` |
| `sliders[].step` | `double` | number | always | `lib\components\Slider.svelte` |
| `sliders[].unit` | `String` | string | always | `lib\components\Slider.svelte` |
| `sliders[].kind` | `SliderKind` enum name — one of `SLIDER_GC_CAPACITY`, `ASSET_PERCENTAGE`, `PROFILE_SCALING`, `CHECKBOX`, `ENUM` | string | always | `lib\components\ControlPanel.svelte` (picks the control) |
| `sliders[].options` | `List<String>` | string[] | **only when `kind == ENUM`** | `lib\components\Dropdown.svelte` |
| `sliders[].boundGcId` | `String` | string | **only when non-null** | **not consumed** |
| `sliders[].value` | `double` (live reader; falls back to `defaultValue` when non-finite) | number | always | `App.svelte` (`initSliderValues`) |
| `sliders[].presets` | `LinkedHashMap<String,Double>` keyed by scenario name | object | always (may be empty) | **not consumed** |
| `sliders[].infoKey` | `String` | string | **only when the slider has an `InfoTexts` mapping** (28 mappings) | **not consumed** |
| `sliders[].disabled` | `boolean` (only ever `true`) | true | **only for a blocked row** | **not consumed** |
| `sliders[].disabledReason` | `String` | string | **only for a blocked row** | **not consumed** |

Three of these keys are conditional in a way that changes the object's shape between rows: `options`, `boundGcId`, `infoKey` and the `disabled`/`disabledReason` pair are absent — not null — when they do not apply (`SliderDef.toMap`, lines 122–130).

### Non-200

| Status | Body | When |
|---|---|---|
| 204 | *(empty)* | `OPTIONS` preflight |
| 500 | `{"error": <message>}` | any exception (`sendError`, line 876) |

---

## 5. `GET /results` and `POST /values` — 165 key paths each

Both return the identical map: `resultsPayload` (line 773) = `RapidRunSerializer.toUiMap` + two grafted keys. `/results` recomputes nothing; `/values` runs exactly one `f_runRapidSimulation` first.

### Request

| Endpoint | Method | Query | Body key | Java-side type | Notes |
|---|---|---|---|---|---|
| `/results` | GET | `?dataset=` | — | — | — |
| `/values` | POST | `?dataset=` | `scenario` | `String` | applied when non-blank and not `"Custom"`; for the business park it triggers a **fresh dataset reload** (line 734) which drops applied values, company baselines and capacity-sharing contracts |
| `/values` | POST | `?dataset=` | `values` | `Map<String,Object>` | **only `Number` values are read** (line 752); anything else is silently skipped. A non-empty batch sets the session scenario to `"Custom"` |

`POST /values` with a non-POST method answers **405** `{"error":"POST only"}`.

### Response root (the "results payload", referenced elsewhere as **R**)

| Key | Java-side type | JSON | Notes | Consumed by |
|---|---|---|---|---|
| `scenario` | `String` | string | `toUiMap` first writes the composed label (`"Bedrijventerrein - Huidige situatie (elektriciteit)"`), then `resultsPayload` **overwrites the same key** with the bare session scenario name (line 775). The label never reaches the wire. | `App.svelte`, `lib\components\ResultsPanel.svelte` |
| `engineVersion` | `String` constant `"zero-headless-phase2"` | string | | `lib\components\ResultsPanel.svelte` |
| `timeParameters` | object (4 keys) | object | | `lib\components\ResultsPanel.svelte`, `lib\components\ScopePanel.svelte` |
| `kpis` | object (16 keys) | object | | `App.svelte`, `lib\components\ResultsPanel.svelte` |
| `yearBalance_kW` | `double[]` | number[] \| null | full-year ELECTRICITY balance (35 040 quarter-hour points at 0.25 h) | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `summerWeek` | S2 | object | | `lib\charts.ts` |
| `winterWeek` | S2 | object | | `lib\charts.ts` |
| `sankey` | S3 | object | | `lib\charts.ts` |
| `netLoad` | S4 | object | | `lib\charts.ts` |
| `batteries` | object (22 paths) | object | | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `co2` | object (5 paths) | object | | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `costs` | object (17 paths) | object | | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `assetFlows` | `List<Object>` (2 element keys) | object[] | empty array when asset-flow storage is off | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `gto` | object (11 keys) | object | | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `gelijktijdigheid` | object (5 keys) | object | | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `gridConnections` | `List<Object>` (16 element keys) | object[] | one entry per connection (719 on the business park, per the serializer comment) | `App.svelte`, `lib\filters.ts`, `lib\overlays.ts` |
| `gridNodes` | `List<Object>` (11 element keys) | object[] | one entry per node | `App.svelte:317/767` (map colouring; `MapView.svelte` receives the derived ratios, not this array) |
| `appliedValues` | `LinkedHashMap<String,Double>`, **keys are slider ids** | object | echo of every value applied this session | **not consumed** (named only in the `lib\api.js` doc comment) |

### `timeParameters`

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `timeStep_h` | `double` | number | `lib\charts.ts`, `lib\components\ResultsPanel.svelte`, `lib\components\ScopePanel.svelte` |
| `runStartTime_h` | `double` | number | **not consumed** |
| `runEndTime_h` | `double` | number | `lib\components\ResultsPanel.svelte` |
| `steps` | `int` | number | `lib\charts.ts`, `lib\components\ResultsPanel.svelte`, `lib\components\ScopePanel.svelte` |

### `kpis` (all 16 *putD* → `number | null`)

| Key | Source field | Consumed by |
|---|---|---|
| `totalEnergyProduced_MWh` | `em.v_totalEnergyProduced_MWh` | **not consumed** |
| `totalEnergyConsumed_MWh` | `em.v_totalEnergyConsumed_MWh` | **not consumed** |
| `totalEnergyImport_MWh` | `em.v_totalEnergyImport_MWh` | `lib\components\ResultsPanel.svelte` |
| `totalEnergyExport_MWh` | `em.v_totalEnergyExport_MWh` | `lib\components\ResultsPanel.svelte` |
| `totalEnergyCurtailed_MWh` | `em.v_totalEnergyCurtailed_MWh` | **not consumed** |
| `totalElectricityProduced_MWh` | `em.v_totalElectricityProduced_MWh` | `lib\components\ResultsPanel.svelte` |
| `totalElectricityConsumed_MWh` | `em.v_totalElectricityConsumed_MWh` | `lib\components\ResultsPanel.svelte` |
| `totalElectricitySelfConsumed_MWh` | `em.v_totalElectricitySelfConsumed_MWh` | **not consumed** |
| `individualSelfConsumption_fr` | `em.v_individualSelfConsumption_fr` | **not consumed** |
| `collectiveSelfConsumption_fr` | `em.v_collectiveSelfConsumption_fr` | `lib\components\ResultsPanel.svelte` |
| `individualSelfSufficiency_fr` | `em.v_individualSelfSufficiency_fr` | `lib\components\ResultsPanel.svelte` |
| `totalEnergySelfConsumed_MWh` | `em.v_totalEnergySelfConsumed_MWh` | **not consumed** |
| `modelSelfConsumption_fr` | `em.v_modelSelfConsumption_fr` | **not consumed** |
| `modelSelfSufficiency_fr` | `em.v_modelSelfSufficiency_fr` | `lib\components\ResultsPanel.svelte` |
| `batteryStoredEnergyDelta_MWh` | `em.v_batteryStoredEnergyDeltaSinceStart_MWh` | **not consumed** |
| `energyBalanceClosure_MWh` | computed closure (line 98) | `lib\components\ResultsPanel.svelte` |

### `batteries` (`batteriesOf`, line 663)

| Key | Java-side type | JSON | Value when battery capacity ≤ 0 | Consumed by |
|---|---|---|---|---|
| `capacity_MWh` | `double` *putD* | number \| null | the measured (≤ 0) capacity | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `cyclesTotal` | `double` *putD* | number \| null | literal `0.0` | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `cyclesSummerWeek` | `double` *putD* | number \| null | literal `0.0` | idem |
| `cyclesWinterWeek` | `double` *putD* | number \| null | literal `0.0` | idem |
| `lifetime_yr` | `double` *putD* (rainflow) | number \| null | `null` | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `socYear_fr` | `double[]` | number[] \| null | `null` | `lib\charts.ts` |
| `socResolution_h` | `double` *putD* | number \| null | `null` | `lib\charts.ts` |
| `summerWeek` | object (6 keys) | object \| null | `null` | `lib\charts.ts` |
| `winterWeek` | object (6 keys) | object \| null | `null` | `lib\charts.ts` |

`batteries.summerWeek` / `batteries.winterWeek` (`batteryWeekOf`, line 699) — 6 keys each:

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `label` | `String` (Dutch, e.g. `"Hoogste invoeding op: 21-06-2023 13:00"`) | string \| null | `lib\charts.ts` |
| `weekStart_h` | `double` *putD* | number \| null | `lib\charts.ts` |
| `soc_fr` | `double[]` | number[] \| null | `lib\charts.ts` |
| `balance_kW` | `double[]` | number[] \| null | `lib\charts.ts` |
| `deliveryCapacity_kW` | `double[]` | number[] \| null | `lib\charts.ts` |
| `feedinCapacity_kW` | `double[]` | number[] \| null | `lib\charts.ts` |

### `co2` (`co2Of`, line 756)

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `carriers` | `List<Object>` — one entry per **active consumption carrier**, in a fixed carrier order; HEAT only when district-heat delivery is active | object[] | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `carriers[].carrier` | `OL_EnergyCarriers` enum name | string | `lib\charts.ts` |
| `carriers[].monthly_kg` | `double[12]` | number[] | `lib\charts.ts` |
| `carriers[].total_kg` | `double` *putD* | number \| null | `lib\charts.ts` |

### `costs`, model scope (`modelCostsOf`, line 890)

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `tariffsAvailable` | `boolean` (false on the residential/LIANDER dataset, where the loader found no tariff sheet) | true/false | `lib\charts.ts`, `lib\components\ResultsPanel.svelte`, `lib\components\ScopePanel.svelte` |
| `energy` | object | object | `lib\components\ResultsPanel.svelte` |
| `energy.carriers` | `List<Object>` | object[] | `lib\charts.ts` |
| `energy.carriers[].carrier` | enum name | string | `lib\charts.ts` |
| `energy.carriers[].monthlyImport_eur` | `double[12]` | number[] | `lib\charts.ts` |
| `energy.carriers[].monthlyExport_eur` | `double[12]` | number[] | `lib\charts.ts` |
| `energy.carriers[].totalImport_eur` | `double` *putD* | number \| null | `lib\charts.ts` |
| `energy.carriers[].totalExport_eur` | `double` *putD* | number \| null | `lib\charts.ts` |
| `capexOpex` | object | object | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `capexOpex.assets` | `List<Object>` — active asset types in a fixed 15-type order | object[] | `lib\charts.ts` |
| `capexOpex.assets[].asset` | `OL_EnergyAssetType` enum name | string | `lib\charts.ts` |
| `capexOpex.assets[].count` | `double` *putD* | number \| null | `lib\charts.ts` |
| `capexOpex.assets[].capacity_kW` | `double` *putD* | number \| null | `lib\charts.ts` |
| `capexOpex.assets[].lifetime_yr` | `double` *putD* | number \| null | `lib\charts.ts` |
| `capexOpex.assets[].capex_eurpyr` | `double` *putD* | number \| null | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `capexOpex.assets[].opex_eurpyr` | `double` *putD* | number \| null | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |

### `assetFlows` (`assetFlowsOf`, line 847)

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `assetFlows[].category` | `OL_AssetFlowCategories` enum name | string | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `assetFlows[].integral_MWh` | `double` *putD* | number \| null | `lib\charts.ts` |

### `gto`, model scope (`modelGtoOf`, line 439)

| Key | Java-side type | JSON | Notes | Consumed by |
|---|---|---|---|---|
| `hasOriginalRun` | `boolean` | false | always false at model scope | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `scope` | `String` constant `"MODEL"` | string | **present only in the model-scope block**, not in the `/coop` one | **not consumed** |
| `gtoDelivery_kW` | `double` *putD* | number \| null | 0.0 when the curve is shorter than a year | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `gtoFeedin_kW` | `double` *putD* | number \| null | idem | `lib\charts.ts` |
| `memberCount` | `int` | number | **model-scope only** | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `peakIndividualDelivery_kW` | `double` *putD* | number \| null | | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `peakIndividualFeedin_kW` | `double` *putD* | number \| null | | `lib\charts.ts` |
| `peakCollectiveDelivery_kW` | `double` *putD* | number \| null | | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |
| `peakCollectiveFeedin_kW` | `double` *putD* | number \| null | | `lib\charts.ts` |
| `contractedDelivery_kW` | `double` *putD* | number \| null | | `lib\charts.ts` |
| `contractedFeedin_kW` | `double` *putD* | number \| null | | `lib\charts.ts` |

### `gelijktijdigheid` (`modelGelijktijdigheidOf`, line 493)

| Key | Java-side type | JSON | Notes | Consumed by |
|---|---|---|---|---|
| `productionTotal_MWh` | `double` *putD* | number \| null | | `lib\charts.ts` |
| `import_MWh` | `double` *putD* | number \| null | | `lib\charts.ts` |
| `export_MWh` | `double` *putD* | number \| null | | `lib\charts.ts` |
| `totalCustomerDelivery_MWh` | `double` *putD* | number \| null | literal `0.0` at model scope (the accumulator is only filled on the live-step path) | `lib\charts.ts` |
| `batteryPresent` | `boolean` | true/false | | `lib\charts.ts`, `lib\components\ResultsPanel.svelte` |

### `gridConnections[]` (16 element keys)

| Key | Java-side type | JSON | Present when | Consumed by |
|---|---|---|---|---|
| `id` | `String` | string | always | `App.svelte`, `lib\filters.ts` |
| `scope` | enum name (`GRIDCONNECTION` for all) | string | always | `lib\components\ResultsPanel.svelte` |
| `active` | `boolean` | true/false | always | `lib\filters.ts` |
| `type` | `String` — the Java **class simple name** (`GCHouse`, `GCUtility`, `GCEnergyProduction`, `GCGridBattery`, `GCPublicCharger`, `GCNeighborhood`, `GCDistrictHeating`, `GCEnergyConversion`, `GCIndustry`) | string | always | `App.svelte`, `lib\filters.ts` |
| `isSliderGC` | `boolean` | true/false | always | `lib\filters.ts` |
| `energyLabel` | `OL_GridConnectionEnergyLabel` enum name | string \| null | always (null when unset) | `lib\overlays.ts`, `lib\filters.ts`, `App.svelte` |
| `eigenOprit` | `Boolean` | true/false \| null | always (null for anything that is not a `GCHouse`) | `lib\filters.ts`, `lib\overlays.ts`, `App.svelte` |
| `detailed` | `Boolean` | true/false \| null | always (null without an owner record) | `lib\filters.ts` |
| `vehicleCount` | `int` | number | always | `lib\filters.ts`, `lib\company.ts` |
| `evCount` | `int` | number | always | `lib\filters.ts` |
| `produced_MWh` | `double` *putD* | number \| null | **only when the connection has rapid-run data** — the six KPI keys are absent, not null, for an inactive connection (line 139) | `App.svelte`, `lib\overlays.ts`, `lib\filters.ts` |
| `consumed_MWh` | `double` *putD* | number \| null | idem | idem |
| `import_MWh` | `double` *putD* | number \| null | idem | idem |
| `export_MWh` | `double` *putD* | number \| null | idem | idem |
| `peakDelivery_kW` | `double` *putD* | number \| null | idem | `App.svelte`, `lib\filters.ts` |
| `peakFeedin_kW` | `double` *putD* | number \| null | idem | `App.svelte`, `lib\filters.ts` |

### `gridNodes[]` (11 element keys, `nodeSummary` line 505)

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `id` | `String` | string | `App.svelte:317/767` |
| `parentId` | `String` | string \| null | *not read from this document* (the map reads `/geo.gridNodes[].parentId`) |
| `type` | `OL_GridNodeType` enum name | string \| null | *not read from this document* (the map reads `/geo.gridNodes[].type`) |
| `carrier` | `OL_EnergyCarriers` enum name | string \| null | **not consumed** |
| `capacity_kW` | `double` *putD* | number \| null | `App.svelte:270/768` (map colouring) |
| `import_MWh` | `double` *putD* | number \| null | *not read from this document* (`/scope?type=node` supplies the panel's copy) |
| `export_MWh` | `double` *putD* | number \| null | *idem* |
| `excessImport_MWh` | `double` *putD* | number \| null | *idem* |
| `excessExport_MWh` | `double` *putD* | number \| null | *idem* |
| `peakLoad_kW` | `double` *putD* (NaN → null when no accumulator) | number \| null | `App.svelte:272/769` |
| `peakFeedin_kW` | `double` *putD* (idem) | number \| null | `App.svelte:273/769` |

### Non-200

| Status | Body | When |
|---|---|---|
| 204 | *(empty)* | `OPTIONS` preflight |
| 405 | `{"error":"POST only"}` | `/values` reached with a non-POST method |
| 500 | `{"error": <message>}` | any exception |

---

## 6. `GET /scope` — 170 key paths across two shapes

One endpoint, **two different response shapes** selected by `?type=`. Both read the accumulators of the last rapid run; neither recomputes.

**Request**

| Parameter | In | Java-side type | Default | Required |
|---|---|---|---|---|
| `dataset` | query | `String` | `businesspark` | no |
| `type` | query | `String`, `gc` or `node` | `gc` | no |
| `id` | query | `String` | — | **yes** (400 when missing or blank) |

**Frontend:** `getScope` in `lib\api.js`, called from `lib\components\ScopePanel.svelte`, `lib\components\ResultsPanel.svelte` and `lib\components\CompanyPanel.svelte`.

### 6a. `?type=gc` — 100 key paths (`gcDetailMap`, line 173)

| Key | Java-side type | JSON | Notes | Consumed by |
|---|---|---|---|---|
| `id` | `String` | string | | *not read from this document* (the panels already hold the id they asked for) |
| `scope` | enum name | string | | *not read from this document* |
| `active` | `boolean` | true/false | | *not read from this document* (`lib\components\CompanyPanel.svelte` reads `company.active`) |
| `type` | class simple name | string | same key as the `/results` summary | *not read from this document* (read from `/results.gridConnections[]`) |
| `isSliderGC` | `boolean` | true/false | | *idem* |
| `energyLabel` | enum name | string \| null | | *idem* |
| `eigenOprit` | `Boolean` | true/false \| null | | *idem* |
| `detailed` | `Boolean` | true/false \| null | | *idem* |
| `vehicleCount` | `int` | number | | *idem* |
| `evCount` | `int` | number | | *idem* |
| `parentId` | `String` | string \| null | the connection's electric parent node | `lib\components\ScopePanel.svelte:187/191` (the "jump to my trafo" button) |
| `kpis` | S6 | object \| **null** | **`null`, and the response then stops** — an inactive connection returns 11 keys plus `kpis: null` and nothing else (line 185) | `lib\components\ScopePanel.svelte:217–233`, `lib\components\CompanyPanel.svelte:541–553` |
| `sankey` | S3 | object | | `lib\components\ScopePanel.svelte:269`, `lib\components\CompanyPanel.svelte:589` → `lib\charts.ts` |
| `summerWeek` | S2 | object | | `lib\components\ScopePanel.svelte:241`, `lib\components\CompanyPanel.svelte:561` |
| `winterWeek` | S2 | object | | `lib\components\ScopePanel.svelte:245`, `lib\components\CompanyPanel.svelte:565` |
| `netLoad` | S4 | object | per-GC contracted capacity comes from the connection metadata | `lib\components\ScopePanel.svelte:262`, `lib\components\CompanyPanel.svelte:582` |
| `costs` | model `costs` (17 paths) **plus** `connection` and `total` | object | only `tariffsAvailable`, `connection` and `total` are read here; `costs.energy` and `costs.capexOpex` are read from `/results` instead | `lib\components\ScopePanel.svelte:273–298` |
| `assetFlows` | as in R | object[] | | *not read from this document* (read from `/results`) |

`costs.connection` (`connectionCostsOf`, line 1089) — **the whole block is `null`** when the project has no grid-operator tariff engine (the residential/LIANDER path) or no ELECTRICITY accumulator:

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `physical_eurpyr` | `double` *putD* | number \| null | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `contract_eurpyr` | `double` *putD* | number \| null | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `transport_eur` | `double` *putD* | number \| null | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `peak_eur` | `double` *putD* | number \| null | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `total_eur` | `double` *putD* | number \| null | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `monthlyPhysical_eur` | `double` *putD* (year total / 12) | number \| null | `lib\charts.ts` |
| `monthlyContract_eur` | `double` *putD* (year total / 12) | number \| null | `lib\charts.ts` |
| `monthlyTransport_eur` | `double[12]` | number[] | `lib\charts.ts` |
| `monthlyPeak_eur` | `double[12]` | number[] | `lib\charts.ts` |

`costs.total` (`totalCostsOf`, line 1167) — **also `null`** whenever `costs.connection` is null:

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `energy_eurpyr` | `double` *putD* | number \| null | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `connection_eurpyr` | `double` *putD* | number \| null | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `capexOpex_eurpyr` | `double` *putD* | number \| null | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |
| `total_eurpyr` | `double` *putD* | number \| null | `lib\charts.ts`, `lib\components\ScopePanel.svelte` |

### 6b. `?type=node` — 70 key paths (`nodeDetailMap`, line 336)

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `id`, `parentId`, `type`, `capacity_kW`, `import_MWh`, `export_MWh`, `excessImport_MWh`, `excessExport_MWh`, `peakLoad_kW`, `peakFeedin_kW` | as in `/results.gridNodes[]` (10 of its 11 keys) | — | `lib\components\ScopePanel.svelte:182–199, 360–372` |
| `carrier` | `OL_EnergyCarriers` enum name | string \| null | **not consumed** |
| `originalCapacity_kW` | `double` *putD* | number \| null | `lib\components\ScopePanel.svelte:361` |
| `periods` | object, 6 named period blocks | object | `lib\components\ScopePanel.svelte:168` |
| `periods.{summerWeek, winterWeek, daytime, nighttime, weekday, weekend}` | object, 4 keys each (`import_MWh`, `export_MWh`, `excessImport_MWh`, `excessExport_MWh`), all *putD* | object | `lib\components\ScopePanel.svelte:168` (only `excessImport_MWh` / `excessExport_MWh` are tested by name) |
| `gridConnectionIds` | `List<String>` | string[] | `lib\components\ScopePanel.svelte:376` |
| `childNodeIds` | `List<String>` | string[] | `lib\components\ScopePanel.svelte:376–380` |
| `netLoad` | S5 | object \| **null** | `lib\components\ScopePanel.svelte:116–120/388` → `lib\charts.ts`; the panel substitutes `netLoad.capacity_kW` for the two contracted-capacity keys S4 would carry |

### Non-200

| Status | Body | When |
|---|---|---|
| 204 | *(empty)* | `OPTIONS` preflight |
| 400 | `{"error":"missing id parameter"}` | `id` absent or blank |
| 404 | `{"error": <message>}` | unknown id, or a `type` other than `gc`/`node` (message: `unknown scope type: … (use gc\|node)`) |
| 500 | `{"error": <message>}` | any other exception |

---

## 7. `GET`/`POST /coop` — 73 key paths

Builds a **temporary** `EnergyCoop` over the given connections, reads its aggregate, and removes it again; nothing is recomputed and the baseline does not move (`coopDetailMap`, line 243).

**Request**

| Parameter | In | Java-side type | Required |
|---|---|---|---|
| `dataset` | query | `String` | no |
| `ids` | query (`?ids=a,b`) on GET **or** body `{"ids":[…]}` on POST | `List<String>` | **yes** — at least 2 known ids; fewer or unknown answers 400 |

**Frontend:** `getCoop` in `lib\api.js` (POST form), called from `lib\components\ScopePanel.svelte`.

| Key | Java-side type | JSON | Notes | Consumed by |
|---|---|---|---|---|
| `memberIds` | `List<String>` | string[] | de-duplicated, request order | `lib\components\ScopePanel.svelte` |
| `memberCount` | `int` | number | | `lib\components\ScopePanel.svelte` |
| `activeMemberCount` | `int` | number | | `lib\components\ScopePanel.svelte` |
| `kpis` | S6 | object | same 8 keys as `/scope?type=gc` | `lib\components\ScopePanel.svelte` |
| `gto` | object, **9 keys** | object | the same names as the model-scope block **minus `scope` and `memberCount`** | `lib\charts.ts` |
| `gto.hasOriginalRun` | `boolean` | true/false | true only when the coop carries a baseline run | `lib\charts.ts` |
| `gto.gtoDelivery_kW`, `gto.gtoFeedin_kW` | `double` *putD* | number \| null | | `lib\charts.ts` |
| `gto.peakIndividualDelivery_kW`, `gto.peakIndividualFeedin_kW` | `double` *putD* | number \| null | | `lib\charts.ts` |
| `gto.peakCollectiveDelivery_kW`, `gto.peakCollectiveFeedin_kW` | `double` *putD* | number \| null | | `lib\charts.ts` |
| `gto.contractedDelivery_kW`, `gto.contractedFeedin_kW` | `double` *putD* | number \| null | | `lib\charts.ts` |
| `gelijktijdigheid` | object, 5 keys | object | same names as the model-scope block | `lib\charts.ts` |
| `gelijktijdigheid.totalCustomerDelivery_MWh` | `double` *putD* | number \| null | faithfully `0` for a members-only coop (`EnergyCoop.java:793`) | `lib\charts.ts` |
| `sankey` | S3 | object | | `lib\charts.ts` |
| `summerWeek` | S2 | object | | `lib\charts.ts` |
| `winterWeek` | S2 | object | | `lib\charts.ts` |
| `netLoad` | S4 | object | | `lib\charts.ts` |

### Non-200

| Status | Body | When |
|---|---|---|
| 204 | *(empty)* | `OPTIONS` preflight |
| 400 | `{"error":"missing ids (query ?ids=a,b or POST body {\"ids\":[...]})"}` | no ids at all |
| 400 | `{"error": <message>}` | unknown id, or fewer than 2 members (`energy coop needs at least 2 grid connections, got N`) |
| 500 | `{"error": <message>}` | any other exception |

---

## 8. `GET /geo` — 32 key paths

Static per dataset (topology does not move with sliders), so no recompute. `geoPayload`, line 558.

**Request:** `?dataset=` only.
**Frontend:** `getGeo` in `lib\api.js`, called from `App.svelte`; consumed by `lib\components\MapView.svelte`, `lib\filters.ts`, `lib\components\FilterPanel.svelte`.

| Key | Java-side type | JSON | Notes | Consumed by |
|---|---|---|---|---|
| `gridNodes` | `List<Object>` | object[] | nodes at coordinate (0,0) are **skipped** | `App.svelte`, `lib\components\MapView.svelte` |
| `gridNodes[].id` | `String` | string | | `App.svelte:244/301`, `lib\components\MapView.svelte:123` |
| `gridNodes[].type` | `OL_GridNodeType` enum name | string \| null | | `lib\components\MapView.svelte:123`, `App.svelte:263/401` (loop detection) |
| `gridNodes[].lat` | `double` | number | | `lib\components\MapView.svelte` |
| `gridNodes[].lon` | `double` | number | | `lib\components\MapView.svelte` |
| `gridNodes[].parentId` | `String` | string \| null | the frontend derives the grid **lines** from this | `App.svelte:301` |
| `connections` | `List<Object>` | object[] | connections at (0,0) are **skipped** | `App.svelte`, `lib\components\MapView.svelte` |
| `connections[].id` | `String` | string | | `App.svelte:249/435/440`, `lib\components\MapView.svelte:266` |
| `connections[].scope` | enum name | string | | **not consumed** |
| `connections[].lat` | `double` | number | | `lib\components\MapView.svelte:267` |
| `connections[].lon` | `double` | number | | `lib\components\MapView.svelte:267` |
| `connections[].parentId` | `String` | string \| null | | `App.svelte:249` |
| `connections[].regionId` | `String` | string \| null | null = in no region | `App.svelte:440`, `lib\filters.ts` |
| `buildings` | `List<Object>` | object[] | engine-provided outlines from `pop_GIS_Buildings` | `App.svelte:427/432` |
| `buildings[].id` | `String` | string | | `App.svelte:427/432` |
| `buildings[].annotation` | `String` | string \| null | | **not consumed** |
| `buildings[].type` | `GIS` object-type enum name | string \| null | | **not consumed** |
| `buildings[].lat` | `double` | number | | **not consumed** |
| `buildings[].lon` | `double` | number | | **not consumed** |
| `buildings[].roofSurfaceArea_m2` | `double` | number | | **not consumed** |
| `buildings[].polygon` | `List<double[2]>`, **lat-first** `[[lat,lon],…]` | number[][] \| null | null for a missing or malformed WKT | **not consumed** — the map draws footprints from the static `frontend\public\data\<dataset>.buildings.geojson` instead (`App.svelte:841`, `MapView.svelte:164/252`) |
| `buildings[].gridConnectionIds` | `List<String>` | string[] | the multi-GC picker's data path | `App.svelte:427/432`, `lib\filters.ts` |
| `regions` | `List<Object>` | object[] | rows of type `ANTI_LAYER` are **skipped**; empty array when the project has no usable neighbourhood polygons | `App.svelte:443`, `lib\components\FilterPanel.svelte` |
| `regions[].id` | `String` (code, else name) | string | | `lib\components\FilterPanel.svelte:134`, `lib\filters.ts` |
| `regions[].name` | `String` | string \| null | | `lib\components\FilterPanel.svelte:139` |
| `regions[].type` | `String` | string \| null | | **not consumed** |
| `regions[].lat` | `double` | number | | **not consumed** |
| `regions[].lon` | `double` | number | | **not consumed** |
| `regions[].polygon` | `List<double[2]>`, lat-first | number[][] \| null | membership is decided server-side, so the ring itself is not needed client-side | **not consumed** |
| `regions[].membership` | `String` constant `"point-in-polygon"` | string | states how membership was computed | **not consumed** — the screen prints its own sentence from `lib\i18n\labels.ts` (`t('filter.neighbourhood.membership')`), not this value |
| `regions[].gridConnectionIds` | `List<String>` | string[] | first region wins for a connection | `lib\filters.ts` |
| `regions[].connectionCount` | `int` | number | | `lib\components\FilterPanel.svelte:139` |

### Non-200

| Status | Body | When |
|---|---|---|
| 204 | *(empty)* | `OPTIONS` preflight |
| 500 | `{"error": <message>}` | any exception. An unknown dataset or unreadable database yields an **empty `regions` array**, not an error (line 624) |

---

## 9. `GET`/`POST /company` — 216 key paths

GET serves the per-connection control catalogue (44 paths). POST applies a batch, runs one `f_runRapidSimulation`, and answers with the **whole results payload R** plus three grafted keys (216 paths).

**Request**

| Parameter | In | Java-side type | Notes |
|---|---|---|---|
| `dataset` | query | `String` | |
| `id` | query (GET) or body (POST) | `String` | **required**; 400 when blank, 404 when it is not a connection of this dataset |
| `values` | body (POST) | `Map<String,Object>` | **only `Number` values are read**; ids that are not applied come back in `appliedCompanyValues` so an ignored id is visible |
| `tripConfig` | body (POST) | object | either `{reset:true}` or `{vehicleType, matrix[7][24], weeklyTravelDistance_km, dailyDistinction?, activeDays?[]}`. A grid that is not 7×24, or a non-positive weekly distance, is refused with the engine's own message |

**Frontend:** `getCompany`/`postCompany` in `lib\api.js`, called from `lib\components\CompanyPanel.svelte`; shapes typed in `lib\company.ts`.

### Response root (GET, and the `company` block of POST)

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `id` | `String` | string | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `type` | class simple name | string | `lib\company.ts` |
| `active` | `boolean` | true/false | `lib\components\CompanyPanel.svelte` |
| `address` | `String` | string \| null | `lib\company.ts`, `lib\components\CompanyPanel.svelte`, `lib\components\GcPicker.svelte` |
| `owner` | `String` (the owner id — the screen's "company name") | string \| null | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `physicalCapacity_kW` | `double` (raw, no putD guard) | number | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `contractedDelivery_kW` | `double` (raw) | number | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `contractedFeedin_kW` | `double` (raw) | number | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `ownedConnections` | `List<Object>` | object[] | empty when the connection has no owner | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `ownedConnections[].id` | `String` | string | idem |
| `ownedConnections[].label` | `String` (`"Aansluiting 1: <adres>"`) | string | idem |
| `ownedConnections[].selected` | `boolean` | true/false | idem |
| `groups` | `List<Object>` — **8 fixed groups**: `identity`, `scenario`, `grid`, `electricity`, `heat`, `mobility`, `tripconfig`, `run` | object[] | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `groups[].id` | `String` | string | idem |
| `groups[].label` | `String` (Dutch) | string | idem |
| `groups[].controls` | `List<Object>` | object[] | idem |
| `coverage` | object | object | `lib\components\CompanyPanel.svelte`, `lib\components\EHubPanel.svelte` |
| `coverage.total` | `int` constant `43` | number | idem |
| `coverage.emitted` | `int` (counted; must equal `total`) | number | `lib\company.ts` |
| `coverage.live` | `int` | number | `lib\components\CompanyPanel.svelte` |
| `coverage.blocked` | `int` | number | `lib\components\CompanyPanel.svelte` |

### `groups[].controls[]` — the union of control keys

Six keys are on every control (`CompanyCatalog.base`, line 597); the rest depend on the control kind.

| Key | Java-side type | JSON | Present on | Consumed by |
|---|---|---|---|---|
| `id` | `String` (the source's own control id, e.g. `sl_rooftopPVCompany`) | string | every control | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `kind` | `String` — one of `slider`, `checkbox`, `radio`, `combo`, `button`, `composite`, `editbox` | string | every control | idem |
| `label` | `String` (Dutch) | string | every control | idem |
| `served` | `boolean` | true/false | every control | idem |
| `reason` | `String` | string | **only when `served == false`** | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `source` | `String` — the source function/ActionCode the row stands for | string | every control | `lib\components\CompanyPanel.svelte:368/394/404/528` (shown in the provenance mode) |
| `unit` | `String` | string | `slider`, `editbox` | `lib\components\CompanyPanel.svelte` |
| `min` | `double` | number | `slider` | `lib\components\CompanyPanel.svelte` |
| `max` | `double` | number | `slider` | `lib\components\CompanyPanel.svelte` |
| `step` | `double` | number | `slider` | `lib\components\CompanyPanel.svelte` |
| `value` | `double`→number\|null (`slider`, NaN → null); `int` 0/1 (`checkbox`); `int` index (`radio`); `Double`\|null (the weekly-distance `editbox`); `int` 0/1 (the reset button and the pause composite) | number \| null | `slider`, `checkbox`, `radio`, and 3 individually-tagged buttons/composites | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `options` | `List<String>` | string[] | `radio` | `lib\components\CompanyPanel.svelte` |
| `scenarioTracked` | `boolean` | true/false | **only** `rb_scenariosPrivateUI` | `lib\company.ts` |
| `disabledOptions` | `List<Integer>` | number[] | `rb_scenariosPrivateUI` (when untracked: `[0,1]`) and `rb_heatingTypePrivateUI` (`[4]`) | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `optionReason` | `String` (Dutch) | string | with `disabledOptions` | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `boundsSource` | `String` | string | the 9 vehicle sliders | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `vehicleType` | `OL_VehicleType` enum name | string | the 3 trip-configurator buttons | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `vehicleCount` | `int` | number | the 3 trip-configurator buttons | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `stored` | object (4 keys) | object \| **null** | the 3 trip-configurator buttons; null when nothing was configured | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `stored.matrix` | `boolean[7][24]` | boolean[][] | | `lib\company.ts`, `lib\components\CompanyPanel.svelte` |
| `stored.weeklyTravelDistance_km` | `double` | number | | idem |
| `stored.dailyDistinctionEnabled` | `boolean` | true/false | | idem |
| `stored.activeDays` | `List<String>` (`OL_Days` names) | string[] | | idem |

The catalogue is a **fixed 43 rows** across the 8 groups: 5 identity, 1 scenario, 3 grid, 3 electricity, 2 heat, 13 mobility (1 saving + 1 smart-charging + 9 vehicle sliders + 3 configurator buttons), 12 trip-config, 3 run.

### POST-only keys

| Key | Java-side type | JSON | Notes | Consumed by |
|---|---|---|---|---|
| *(all of R)* | see §5 | — | the full results payload, so every open panel updates from one response | as in §5 |
| `company` | the GET tree above (44 paths) | object | the re-read catalogue, values and ranges refreshed | `lib\components\CompanyPanel.svelte` |
| `appliedCompanyValues` | `List<String>` | string[] | the control ids that were actually applied | **not consumed** (named only in the `lib\api.js` doc comment) |
| `appliedTripConfig` | object | object | **present only when a `tripConfig` was sent** | `lib\components\CompanyPanel.svelte:211/229` |
| `appliedTripConfig.action` | `String` — `"reset"` or `"confirm"` | string | | **not consumed** |
| `appliedTripConfig.vehiclesChanged` | `int` | number | | `lib\components\CompanyPanel.svelte:211/229` (the only member the panel types and reads) |
| `appliedTripConfig.vehicleType` | enum name | string | `confirm` only | **not consumed** |
| `appliedTripConfig.weeklyTravelDistance_km` | `double` | number | `confirm` only | **not consumed** |

A company write that applies anything sets the session scenario to `"Custom"`, which then shows up in `R.scenario`.

### Non-200

| Status | Body | When |
|---|---|---|
| 204 | *(empty)* | `OPTIONS` preflight |
| 400 | `{"error":"missing id parameter"}` | `id` blank |
| 400 | `{"error": <message>}` | `IllegalArgumentException` — e.g. a malformed `tripConfig.matrix` (`tripConfig.matrix must be a 7 x 24 array of booleans`) |
| 404 | `{"error":"unknown gridConnection: <id>"}` | the id is not a connection of this dataset |
| 500 | `{"error": <message>}` | any other exception |

---

## 10. `GET`/`POST /capacity-sharing` — 224 key paths

GET serves the hub configurator's control metadata plus contract state (50 paths). POST is the one mutating action: `create` or `clear`. Both POST branches run one `f_runRapidSimulation` and answer with the state **plus** the whole results payload.

**Request**

| Parameter | In | Java-side type | Default | Notes |
|---|---|---|---|---|
| `dataset` | query | `String` | `businesspark` | |
| `action` | body | `String` | `"create"` | `create` or `clear`; anything else → 400 |
| `receivingId` | body | `String` | — | `create`; resolved against the model |
| `sendingId` | body | `String` | — | `create` |
| `deliveryOrFeedin` | body | number → `int` | `2` (BOTH) | 0 Afname / 1 Teruglevering / 2 Beide |
| `weekendDistinction` | body | `boolean` | `false` | |
| `weekStart_h` | body | number → `int` (truncating cast, as the source does) | `8` | |
| `weekEnd_h` | body | number → `int` | `20` | |
| `weekCapacity_kW` | body | number → `int` | `100` | |
| `weekendStart_h` | body | number → `int` | `8` | |
| `weekendEnd_h` | body | number → `int` | `20` | |
| `weekendCapacity_kW` | body | number → `int` | `100` | |

**Frontend:** `getCapacitySharing`/`postCapacitySharing` in `lib\api.js`, called from `App.svelte`; state in `lib\ehub.svelte.ts`, rendered by `lib\components\EHubPanel.svelte` and `lib\components\CapacitySharingModal.svelte`.

### Response (GET, and the base of both POST branches) — `capacitySharingState`, line 499

| Key | Java-side type | JSON | Notes | Consumed by |
|---|---|---|---|---|
| `controls` | `List<Object>` — **8 controls**: 1 checkbox, 1 radio, 6 sliders | object[] | | `App.svelte`, `lib\ehub.svelte.ts`, `lib\components\CapacitySharingModal.svelte` |
| `controls[].id` | `String` (source control id) | string | | `lib\ehub.svelte.ts` |
| `controls[].kind` | `String` — `checkbox`, `radio`, `slider` | string | | `lib\ehub.svelte.ts` |
| `controls[].column` | `String` — `week`, `weekend`, `none` | string | which modal column the control belongs to | `lib\ehub.svelte.ts`, `lib\components\CapacitySharingModal.svelte` |
| `controls[].sourceLabel` | `String` (verbatim Dutch from the source) | string | provenance, not the shipped string — the frontend renders through `lib\i18n\labels.ts` | `lib\ehub.svelte.ts`, `lib\components\CapacitySharingModal.svelte` |
| `controls[].min` / `max` / `step` | `double` | number | sliders only | `lib\ehub.svelte.ts` |
| `controls[].default` | `double` (sliders), `Boolean.FALSE` (checkbox), `int` (radio) | number \| false | | `lib\ehub.svelte.ts` |
| `controls[].unit` | `String` (`uur`, `kW`) | string | sliders only | `lib\ehub.svelte.ts` |
| `controls[].options` | `List<String>` = `["Afname","Teruglevering","Beide"]` | string[] | radio only | `lib\ehub.svelte.ts` |
| `receivingPrompt` | `String` = `"Klik het bedrijf dat capaciteit gaat ontvangen"` | string | | **not consumed** |
| `contracts` | `List<Object>` — the contracts **this session** created, newest last | object[] | cleared on a business-park scenario reload, because those contracts lived on the replaced model | `App.svelte`, `lib\ehub.svelte.ts`, `lib\components\EHubPanel.svelte` |
| `contracts[].receivingId` | `String` | string | | `App.svelte`, `lib\ehub.svelte.ts` |
| `contracts[].sendingId` | `String` | string | | `App.svelte`, `lib\ehub.svelte.ts` |
| `contracts[].deliveryOrFeedin` | `int` | number | | `lib\ehub.svelte.ts` |
| `contracts[].mode` | `String` (the option label for that index) | string | | `lib\ehub.svelte.ts` |
| `contracts[].weekendDistinction` | `boolean` | true/false | | `lib\ehub.svelte.ts`, `lib\components\CapacitySharingModal.svelte` |
| `contracts[].weekCapacities_kW` | `double[24]` | number[] | | `lib\ehub.svelte.ts`, `lib\components\EHubPanel.svelte` |
| `contracts[].weekendCapacities_kW` | `double[24]` | number[] | | `lib\ehub.svelte.ts` |
| `hasContracts` | `boolean` — read from the **engine**, not from the session list | true/false | | `App.svelte`, `lib\ehub.svelte.ts`, `lib\components\EHubPanel.svelte` |
| `flows` | `List<Object>` — one pair per session contract | object[] | | `App.svelte`, `lib\ehub.svelte.ts`, `lib\components\EHubPanel.svelte` |
| `flows[].receiving` | capacity picture, 13 keys | object | | idem |
| `flows[].sending` | capacity picture, 13 keys | object | | idem |

The capacity picture (`CapacitySharingCatalog.capacityPicture`, line 105) — 13 keys, all written with a plain `put` (no non-finite guard):

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `id` | `String` | string | `lib\ehub.svelte.ts` |
| `ownerID` | `String` | string \| null | `lib\ehub.svelte.ts`, `lib\components\CompanyPanel.svelte` |
| `defaultContractedDelivery_kW` | `double` | number | `lib\ehub.svelte.ts`, `lib\components\EHubPanel.svelte` |
| `defaultContractedFeedin_kW` | `double` | number | `lib\ehub.svelte.ts` |
| `contractedDelivery_kW` | `double` | number | `lib\ehub.svelte.ts`, `lib\components\EHubPanel.svelte` |
| `contractedFeedin_kW` | `double` | number | `lib\ehub.svelte.ts` |
| `currentSharedDelivery_kW` | `double` | number | `lib\ehub.svelte.ts`, `lib\components\EHubPanel.svelte` |
| `currentSharedFeedin_kW` | `double` | number | `lib\ehub.svelte.ts` |
| `hasContract` | `boolean` | true/false | `App.svelte`, `lib\ehub.svelte.ts`, `lib\components\EHubPanel.svelte` |
| `sharedDeliveryWeek_kW` | `double[24]` | number[] | `lib\ehub.svelte.ts` |
| `sharedDeliveryWeekend_kW` | `double[24]` | number[] | `lib\ehub.svelte.ts` |
| `sharedFeedinWeek_kW` | `double[24]` | number[] | `lib\ehub.svelte.ts` |
| `sharedFeedinWeekend_kW` | `double[24]` | number[] | `lib\ehub.svelte.ts` |

### POST-only keys

| Key | Java-side type | JSON | Present on | Consumed by |
|---|---|---|---|---|
| `contract` | object, the same 7 keys as a `contracts[]` entry | object | `action:"create"` only | `App.svelte`, `lib\ehub.svelte.ts` |
| `results` | the full results payload R (166 paths incl. its own key) | object | both `create` and `clear` | `App.svelte` |

Both POST branches set the session scenario to `"Custom"`. A created contract is **real state on both connections** and stays until `action:"clear"` — unlike `/coop`, which adds and removes its aggregate within the request.

### Non-200

| Status | Body | When |
|---|---|---|
| 204 | *(empty)* | `OPTIONS` preflight |
| 400 | `{"kind":"guard","error": <verbatim engine message>}` | the engine's own guard: the two connections are null or identical (`IllegalStateException`) |
| 400 | `{"kind":"input","error": <message>}` | `IllegalArgumentException` — e.g. an unknown or missing connection id |
| 400 | `{"error":"unknown action: <x> (use create\|clear)"}` | any action other than create/clear — **note this one carries no `kind`** |
| 422 | `{"kind":"capacity","error": <verbatim engine message>}` | the wizard's capacity check refused the contract |
| 500 | `{"error": <message>}` | any other exception |

`lib\api.js` turns a non-2xx here into `{ok:false, status, kind, error}` and defaults `kind` to `'unknown'` — which is what happens for the unknown-action 400.

---

## 11. `GET /datasets` — 3 key paths

`handleDatasets`, line 133. The list is **hardcoded** in the handler (two entries), not read from the datasets on disk.

| Key | Java-side type | JSON | Consumed by |
|---|---|---|---|
| `datasets` | `List<Object>` (2 entries) | object[] | **not consumed** |
| `datasets[].id` | `String` — `businesspark`, `woonwijk` | string | **not consumed** |
| `datasets[].label` | `String` — `Bedrijventerrein`, `Woonwijk` | string | **not consumed** |

`lib\api.js#isLive` calls this endpoint purely as a reachability probe and **discards the body**; the frontend's own dataset list is hardcoded in `App.svelte:29`. No other caller exists.

| Status | Body | When |
|---|---|---|
| 204 | *(empty)* | `OPTIONS` preflight |
| 200 | as above | always (no dataset parameter, no failure path) |

---

## 12. Observations from the inventory

Facts, each with where it was measured. No recommendation follows from any of them here.

1. **Three error shapes across the nine endpoints.** `{"error": …}` (7 endpoints), `{"kind": …, "error": …}` (`/capacity-sharing`, three kinds: `guard`, `input`, `capacity`), and one `/capacity-sharing` 400 that has `error` but no `kind` (unknown action, line 443). Status codes in use: 200, 204, 400, 404, 405, 422, 500.

2. **The largest single tree is the results payload** (165 key paths), and four different calls return it: `GET /results`, `POST /values`, `POST /company` (inline at the root), `POST /capacity-sharing` (nested under `results`). Counted per occurrence, R accounts for **661 of the 1 093** key paths in this inventory (165 × 3 + 166 for the nested copy).

3. **Key paths no frontend file reads at `bc04574` — 59**, counting the results payload once rather than once per endpoint that returns it. (This is per *path*: a name such as `carrier` is read elsewhere in another block, but the path below is not.)

   | Endpoint | Unread key paths | Count |
   |---|---|---|
   | `/catalog` | the whole `settings` block (20 paths: the 9 values, `source`, and its 9 provenance strings), `infoTexts`, `groups[].id`, `sliders[].group`, `sliders[].presets`, `sliders[].boundGcId`, `sliders[].infoKey`, `sliders[].disabled`, `sliders[].disabledReason` | 28 |
   | `/results` (= `/values`, and its three re-uses) | `timeParameters.runStartTime_h`, eight `kpis.*` (`totalEnergyProduced_MWh`, `totalEnergyConsumed_MWh`, `totalEnergyCurtailed_MWh`, `totalElectricitySelfConsumed_MWh`, `individualSelfConsumption_fr`, `totalEnergySelfConsumed_MWh`, `modelSelfConsumption_fr`, `batteryStoredEnergyDelta_MWh`), `netLoad.growthFactor_fr`, `netLoad.requiredBatteryCapacity_kWh`, `appliedValues`, `gto.scope` | 13 |
   | `/geo` | `connections[].scope`; six `buildings[].*` (`annotation`, `type`, `lat`, `lon`, `roofSurfaceArea_m2`, `polygon`); five `regions[].*` (`type`, `lat`, `lon`, `polygon`, `membership`) | 12 |
   | `/scope?type=node` | `carrier` | 1 |
   | `/company` | `appliedCompanyValues` | 1 |
   | `/capacity-sharing` | `receivingPrompt` | 1 |
   | `/datasets` | all three | 3 |

   Separately from those: a further set of paths is *served twice and read once*, because two documents carry the same names for the same thing and the frontend picks one copy. `/scope?type=gc` repeats the 10 identity/attribute keys and `assetFlows` of `/results.gridConnections[]` and the panels read the `/results` copy; `/results.gridNodes[]` repeats six of the node-document keys and the panel reads the `/scope?type=node` copy; `/scope?type=gc.costs` carries `energy` and `capexOpex`, which are read from `/results.costs`. Marked *not read from this document* in the tables above.

4. **`/geo.buildings[].polygon` is served and unused**: the map draws its footprints from the static file `C:\dev\lux2\frontend\public\data\<dataset>.buildings.geojson` (`App.svelte:841`, `MapView.svelte:164/252`), while the engine-provided outline travels in every `/geo` response. Only `buildings[].id` and `buildings[].gridConnectionIds` are read (`App.svelte:427/432`).

5. **One key is written twice with different values.** `toUiMap` writes `scenario` as the composed label (`"Bedrijventerrein - Huidige situatie (elektriciteit)"`, `ModelSession.scenarioLabel`), and `resultsPayload` then overwrites the same key with the bare scenario name (line 775). The label is computed on every response and never leaves the process.

6. **Two null conventions coexist.** `RapidRunSerializer.putD` turns non-finite doubles into JSON `null` (used for ~120 numeric keys); `CompanyCatalog` and `CapacitySharingCatalog` write doubles straight into the map with no such guard.

7. **Shape-changing optional keys.** Nine keys are *absent* rather than null when they do not apply: `sliders[].options`, `sliders[].boundGcId`, `sliders[].infoKey`, `sliders[].disabled`, `sliders[].disabledReason`, `controls[].reason`, `appliedTripConfig` (and its two `confirm`-only members), `gto.scope` / `gto.memberCount` (model scope only), and the six per-GC KPI keys in `/results.gridConnections[]` for an inactive connection.

8. **One endpoint, two shapes.** `/scope` returns a connection document (100 paths) or a node document (70 paths) depending on `?type=`; they share only `id`, `type`, `parentId` and `netLoad` (and `netLoad` itself differs: S4 vs S5).

9. **Names carry units, and two carry Dutch.** Almost every numeric key ends in its unit (`_kW`, `_MWh`, `_kWh`, `_eur`, `_eurpyr`, `_kg`, `_h`, `_fr`, `_yr`, `_m2`, `_km`). Two response blocks are named in Dutch (`gelijktijdigheid`, and `gto` for *groepstransportopgave*), as are every `label`, `sourceLabel`, `reason`, `optionReason` and `batteries.*Week.label` string value.

10. **Four of the nine endpoints are marked PROVISIONAL in their own javadoc** — `/geo`, `/company`, `/capacity-sharing` and the catalog extensions in `/catalog` — each stating that its shape moves under issue #2 and that it relocates to the middle layer when Track K lands.

11. **The trees above exist a second time, by hand, on the frontend.** `frontend\src` carries 89 `interface`/`type` declarations at `bc04574`; the payload-mirroring ones are typed out from these same trees — `WeekSlice`, `SankeyData`, `DurationCurve`, `NetLoadData`, `BatteryWeek`, `BatteriesData`, `Co2Carrier`, `Co2Data` and more in `lib\charts.ts` (22 declarations); `CapacitySharingControl`, `CapacityPicture` in `lib\ehub.svelte.ts`; `CompanyDoc` and friends in `lib\company.ts`; `NodeDetail`, `TimeParams` inside the panels. `lib\api.js` itself is untyped JavaScript: all 11 of its exported functions return the parsed body with no declared shape.

---

*Reproducing the counts: the key trees above were transcribed from the sources named in §1 at `bc04574` and counted with the rule in §1. Nothing in this note was read from a running server.*
