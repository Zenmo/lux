# REMAKE_DELTA — Demo_Bedrijventerrein (branch `UI_remake`)

G1 delta map, 2026-07-25. Repo: `Zenmo/Demo_Bedrijventerrein`, branch `UI_remake` = **1 commit ahead of main** (`82c901f`, "updates for ui remake", Ate Hempenius, 2026-07-24 16:43 CEST). Diff base: `main` @ `c474e39`. Files changed: **5** — `LUX_Demo_Bedrijventerrein.alp` (+219/−121 lines of 3 871 total), `database/db.script` (1 line), `database/db.properties` (2 lines), `cache/giscache-tiles-1`, `cache/giscache-tiles-1.p`.

**Headline: this commit carries NO new library references, NO schema/data change, NO new pages/levels.** It is pure *wiring* of the demo project onto the remade `zerointerfaceloader` + `digital_twin_results` APIs: chart selection moves from a radio-button-setup enum to three per-tab chart-type lists, map-overlay wiring becomes 3 explicit maps, scenario info-text moves from a text control to the `v_infoText`/`i_scenarioN` (J_InfoText) mechanism, and 2 EnergyHub-mode booleans disappear from the interface parameter contract.

## 1. `.alp` delta (the config/wiring contract)

The `.alp` holds **3 ActiveObjectClasses**: `Loader_Demo_Bedrijventerrein` (id 1709049506453), `Interface_Demo_Bedrijventerrein` (id 1722364114814, extends library `Zero_Interface`), `StartUp_Demo_Bedrijventerrein` (id 1726154250910). Library references **unchanged** (4: `com.anylogic.libraries.modules.markup_descriptors`, `zero_engine`, `digital_twin_results`, `zerointerfaceloader`); `.gitmodules` unchanged (`data_Generic` only).

### 1a. VARIABLES delta (state)

`StartUp_Demo_Bedrijventerrein`, Settings block:

| Change | Element | Type / default | Note |
|---|---|---|---|
| − removed | `p_showKPISummary` | boolean, false | KPI summary toggle gone |
| − removed | `p_selectedResultsUIRadioButton` | `OL_RadioButtonSetup`, `DEFAULT` | old chart-selection mechanism gone |
| + added | `resultsUISelectedChartTypes_Energy` | `ArrayList<OL_ChartTypes>` | active: `PROFILES, BAR_TOTALS, LOAD_DURATION_CURVES, SANKEY`; commented-out available: `BATTERY, CO2, GESPREKSLEIDRAAD, GESPREKSLEIDRAAD_BEDRIJVEN, GTO, KPISUMMARY` |
| + added | `resultsUISelectedChartTypes_Economic` | `ArrayList<OL_ChartTypes>` | `CAPEX_AND_OPEX, CONNECTION_COSTS, ENERGY_COSTS, TOTAL_COSTS` |
| + added | `resultsUISelectedChartTypes_Sustainability` | `ArrayList<OL_ChartTypes>` | `CO2` only |
| + added | `c_selectedMapOverlayTypes` | `ArrayList<OL_MapOverlayTypes>`, **`ExcludeFromBuild=true`** | lists `DEFAULT, ELECTRICITY_CONSUMPTION, PV_PRODUCTION, GRID_NEIGHBOURS, CONGESTION, ENERGY_LABEL, PARKING_TYPE, CUSTOM` — declared but excluded from build; overlay selection evidently not live yet in demo |

Net: **2 parameters removed, 4 collections added** (1 excluded from build). Everything else in StartUp is pure X/Y layout shuffle (13 elements moved 20–60 px; no semantic content).

`Interface_Demo_Bedrijventerrein`: scenario description texts `t_scenario_GridBattery` / `t_scenario_Hydrogen` — default values lose their `\n` line breaks (single-line strings now; the new info-text renderer wraps itself). No variables added/removed here.

### 1b. Interface parameter contract (embedded `zero_Interface` wiring in Loader + class Parameters of `Interface_Demo_Bedrijventerrein` — both changed identically)

| Change | Parameter | Count |
|---|---|---|
| − removed | `b_inEnergyHubSelectionMode`, `b_inEnergyHubMode` | 2 params × 2 places |
| + added | `map_mapOverlayButtonToOverlayType`, `map_mapOverlayTypeToName`, `map_mapOverlayToImageIndex` | 3 params × 2 places |
| moved (reordered to end) | `map_filterOptionUINames`, `map_UINamesFilterOption` | 2 params × 2 places |

Net interface contract: **+3 / −2 / 2 reordered**. The 3 new `map_mapOverlay*` params and the removed EnergyHub booleans exist in **neither** old-UI baseline (`zero_Interface-Loader-main\_alp`, `zero_results_UI-main\_alp`) — they are new library-side surface the loader-repo G1 note must own. `OL_MapOverlayTypes`, `OL_ChartTypes`, `resultsUISelectedChartTypes`, `f_resetSpecialSlidersAndButtons` **do** already exist in the old-UI baseline (baseline is newer than demo `main` was); `f_initializeScenarioInformation`, `i_scenario1..5`, `p_showKPISummary`, `p_selectedResultsUIRadioButton` do **not** appear in baseline at all.

### 1c. CODE delta (behavior contract) — 6 functions changed, 1 added, 1 override added

| Function (owner) | Change |
|---|---|
| `f_setSettings` (StartUp) | Settings builder: **−** `showKPISummary(p_showKPISummary)`, **−** `resultsUIRadioButtonSetup(p_selectedResultsUIRadioButton)`; **+** `resultsUISelectedChartTypes_Energy(...)`, `resultsUISelectedChartTypes_Economic(...)`, `resultsUISelectedChartTypes_Sustainability(...)` — the Settings class contract G3 must match |
| `f_initializeScenarioInformation_Demo_Bedrijventerrein` (Interface, **NEW**, id 1783932524135) | sets `v_infoText.scenario1..5 = t_scenario_current/future/GridBattery/Hydrogen/custom` and `i_scenario1..5.setVisible(true)` — the new J_InfoText scenario-description mechanism (5 scenarios) |
| `f_initializeScenarioInformation` (Interface, **NEW @Override**) | delegates to the above; new library hook |
| `f_setScenario_GridBattery` (Interface) | **+** leading call `f_resetSpecialSlidersAndButtons();` (comment: must run before scenario settings); `t_scenarioDescription.setText(t_scenario_GridBattery)` commented out |
| `f_setScenario_Hydrogen` (Interface) | same pattern: **+** `f_resetSpecialSlidersAndButtons();`, setText commented out |
| `f_setSelectedScenario_Demo_Bedrijventerrein` (Interface) | case 4 "Custom": `t_scenarioDescription.setText(t_scenario_custom)` commented out |

Reading for G2/G3: `t_scenarioDescription` (old direct text control) is dead in the demo; scenario text now flows Loader→`v_infoText` struct→`i_scenario1..5` visibility at initialization, once, not per-selection.

### 1d. LEVELS delta

**None.** The demo `.alp` contains no Level/presentation changes beyond X/Y positions of variables/functions on the editor canvas (13 canvas moves in StartUp, 7 in Interface — cosmetic, ignore). All real Levels/pages/controls live in the library repos; page ADD-ORDER truth is in their `f_initialize*Pages`, not here.

## 2. `db.script` — TABLE-LEVEL verdict: **ZERO real differences**

Compared `UI_remake` `database/db.script` against the port baseline `C:\dev\lux2\backend\merged\data\Demo_Bedrijventerrein-main\Demo_Bedrijventerrein-main\database\db.script`.

- Raw diff = **exactly 1 line**: `SET FILES CHECK 327452` vs `256171` (the known meaningless export counter). No AL_ID identity-counter drift either (they matched raw).
- After normalization (strip `SET FILES *` lines): **11 106 = 11 106 lines, byte-identical, diff exit 0.**
- Vs the repo's own `main`: same single `SET FILES CHECK` line (327452 vs 256060). `db.properties` delta = timestamp + `tx_timestamp` only.

Schema for the record (18 tables, 11 043 INSERTs): AL_* bookkeeping (AL_CONFIGURATION 1, AL_TABLES 11, AL_SELECTED_LOG_OBJECTS 28, AL_GROUPS/AL_CUSTOM_TYPE/AL_VIEWS/AL_DB_OBJECTS 0 rows) + data: PROFILES 8 760, CHARGERPROFILES 1 297, BUILDINGS 771, CABLES 125, GRIDNODES 38, WINDFARMS 4, NEIGHBOURHOODS 2, SOLARFARMS 2, BATTERIES 1, CHARGINGSTATIONS 1, ELECTROLYSERS 1, BLOCKS 1. **Nothing numbers-sensitive to flag; the lux2 backend db.script needs no change.**

## 3. Cache files — confirmed irrelevant

`cache/giscache-tiles-1` (37→41 KB) and `giscache-tiles-1.p` (5.2→9.8 MB) are binary AnyLogic **GIS tile caches** (siblings: `giscache`, `giscache.p`, `giscache-tiles-1.t`), regenerated by panning the map during the remake session. No porting relevance; never diff these again.

## Handoff pointers

- **G2 spec-extractor**: nothing demo-side defines pages; take page order from the loader/results repos' `f_initialize*Pages`. Demo constrains only: which charts appear per results tab (§1a lists), 5 scenario info-texts via J_InfoText, map-overlay wiring params exist but `c_selectedMapOverlayTypes` is `ExcludeFromBuild=true`.
- **G3 backend-porter**: the `Settings` builder contract is §1c row 1 (3 chart-type list setters in, `showKPISummary`/`resultsUIRadioButtonSetup` out). db.script: adopt nothing. Symbols new to the whole ecosystem (absent from old-UI baseline): `map_mapOverlayButtonToOverlayType/TypeToName/ToImageIndex`, `f_initializeScenarioInformation`, `i_scenario1..5` — their definitions live in the remade library repos, see the loader-repo G1 note.
