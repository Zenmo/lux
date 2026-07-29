# What the API inventory revealed

*Eleven measured observations from reading the nine endpoints key by key, on `bc04574`. Where the list says "above" — the tables, the trees, the line numbers — it means [[Contract inventory — the 9 API endpoints]], which is where they were read.*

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
