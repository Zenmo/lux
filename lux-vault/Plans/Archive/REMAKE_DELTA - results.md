# REMAKE_DELTA — zero_results_UI (branch `main_UI-remake`)

G1 delta map, 2026-07-25. Repo: `Zenmo/zero_results_UI`, branch `main_UI-remake` = **34 commits ahead / 0 behind `main`** (HEAD `fa9bf68`, "updated GTO graph positioning + warning positioning", Bas, 2026-07-24 15:59 CEST). Diff base: `main` @ `32367a7`. Files changed: **64** (+27 353 / −7 423): 46 `_alp` XML/Java files across **all 18 agents**, 1 new class (`Class.CustomButton.java`, 195 lines), `results_UI.alpx` (+36), `ModelResources.xml`, 15 icon PNGs (renames + new white/black/yellow icon variants).

**Headline: the long-scroll radio-button chart selector is replaced by a 3-mode header-button system (Ate's #14 answer), and two agents (Netbelasting, Profielen) each gain a 12-month × 24-hour heatmap view (288 tile controls each). Everything else is restyle (new HOLONline2/HolonBLOCK2 fonts, KPI-tile redesign, repositioning). No `f_initialize*Pages` exists in this repo** — page/chart ORDER truth here = the ADD-ORDER of the settings-supplied chart-type lists (see §1c), not XML order.

## 1. UI_Results shell (7 files — the chart-selection mechanism)

### 1a. LEVELS delta (visual contract) — 33 controls added, 11 removed

New top header `gr_resultsUIHeader` @ (12, −457) replaces the old left menu `rect_resultsMenuLarge` + `gr_mainRadioButtons` + `checkbox_KPISummary` (all removed). Added controls:

- **3 mode buttons**: `button_resultsUIMode0..2` + `txt_resultsUIMode0..2` + `image_button_resultsUIMode0..2` (rounded rects + text + icon image; icons per mode: electricity / euro / sustainability PNGs, white+black variants for selected state).
- **6 chart buttons**: `button_chart1..6` + `txt_header_chartbutton1..6` — a fixed pool of 6 slots, re-labelled per mode at runtime (hence the hard "max 6 charts per mode" rule).
- Groups `gr_resultsUIModeSelectionButtons`, `gr_chartSelectionButtons`, `gr_charts`, `gr_canvasManagement`, `gr_resultsUIHeader_background`, 3 header background rects, editor-canvas organizers (`rect_headerFunctions` etc.).
- Header sentence text (id line 1536): dynamic `TextCode = "Je bekijkt nu naar resultaten van: " + v_selectedObjectText` (replaces old `t_selectedObjectDisplayText` "Data van:"-setText mechanism).
- Removed: `txt_whatDoYouWantToLookAt`, `rb_locationTemplate`, `rect_old`/`txt_oldCode` (dead-code canvas), fonts SansSerif/Yu Gothic UI → new embedded fonts `HOLONline2`/`HolonBLOCK2` (added across ALL 18 agents — the restyle signature).
- `EmbeddedObjects.xml`: all 15+ chart-agent embeds shifted uniformly (−20 x, +20 y) under the new header. Cosmetic.

### 1b. CODE delta (behavior contract) — 8 functions changed, 5 added, 4 removed, 3 renamed

| Function | Change |
|---|---|
| `f_initializeResultsUI` | **SIGNATURE**: `(List Energy, List Economic)` → `(List Energy, List Economic, List Sustainability, boolean enablePublicVersion)`. No longer draws Profielen at init; calls `f_initializeResultsUIHeaderButtons` + optional `f_enablePublicVersion(true)` |
| `f_initializeResultsUIMainRB` → **`f_initializeResultsUIHeaderButtons`** | Builds mode buttons in fixed ADD-ORDER **Energy (mandatory) → Economic (if list non-empty) → Sustainability (if non-empty)**; fills `map_resultsUIModeButtonToResultsUIMode`, sets text/icon from `map_resultsUIModeToName` / `map_ResultsUIModeToDefaultImageIndex`; ends `f_selectResultsUIMode(button 0)` (= Energy, which auto-selects chart 0 = Profielen) |
| `f_initializeChartSelectionRB_Energy` → **`f_initializeChartSelection_Energy`** | No longer builds a `ShapeRadioButtonGroup`; validates each chart against `map_ResultsUIModeToChartTypes[ENERGY]` (**throws** RuntimeException on wrong-mode chart), forces PROFILES first, trims to 6 (now with traceln), stores in `map_ResultsUIModeToLoadedChartTypes` |
| `f_initializeChartSelectionRB_Economic` → **`f_initializeChartSelection_Economic`** | same pattern, no forced first chart |
| **`f_initializeChartSelection_Sustainability`** (NEW) | same pattern |
| **`f_selectResultsUIMode(CustomButton)`** (NEW) | selects mode button, deselects others, hides all 6 chart buttons, re-labels/reveals one button per loaded chart type in **list ADD-ORDER** via `map_chartButtonToCurrentChartType`, then `f_selectChart(0)` |
| **`f_selectChart(int)`** (NEW) | sets `v_selectedChartType = map_chartButtonToCurrentChartType.get(button)`, select/deselect styling, `f_showCorrectChart()` |
| `f_setChart_Energy`, `f_setChart_Economic` | **REMOVED** (replaced by `f_selectChart`) |
| `f_showCorrectChart` | hide-all block extracted to new **`f_resetChartVisibility`**; `b_showKPISummary` overlay block removed; new `case KPISUMMARY:` added — **BUG: missing `break`, falls through into `case CO2`** (shows KPI summary then immediately also runs/draws CO2) |
| **`f_enableLivePlotsOnly`** (NEW) | forces mode = ENERGY (via mode button), Profielen period radio to 0 (live), then `f_enableNonLivePlotRadioButtons(false)` — the loader-side "no rapid-run data" path now lives here |
| `f_enableNonLivePlotRadioButtons` | iterates `c_resultsUIModeButtons` + `c_chartButtons` (CustomButton.setEnabled) instead of the 3 old radio groups |
| `f_styleAllCharts` | +5 agents now styled (ConnectionCosts, CAPEXAndOPEX, TotalCosts, Bars, CO2) |
| `f_styleResultsUIHeader`, `f_setCB_KPISummary_Presentation` | **REMOVED** |
| `f_setSelectedObjectText` | writes to variable `v_selectedObjectText` (consumed by header TextCode) instead of setText; NL copy tweaks ("transformatorstation", lowercase); final setText line commented out |
| `f_setAllCharts` | drops the `b_showKPISummary` block |
| `AdditionalClassCode` | **REMOVED 4 public getters**: `getCheckbox_KPISummary`, `getResultsUIModeRadioButtons`, `getEnergyRadioButtons`, `getEconomicRadioButtons` — **library API break**; any Interface-Loader caller must move to `f_selectResultsUIMode` / `f_selectChart` / `f_enableLivePlotsOnly` |

**Chart-selection mechanism, net (Ate's #14):** project settings supply up to 3 lists of `OL_ChartTypes` (Energy / Economic / Sustainability). Static `map_ResultsUIModeToChartTypes` defines legal membership: ENERGY = {PROFILES, BAR_TOTALS, LOAD_DURATION_CURVES, SANKEY, GESPREKSLEIDRAAD_BEDRIJVEN, GESPREKSLEIDRAAD, BATTERY, GTO}, ECONOMIC = {ENERGY_COSTS, CONNECTION_COSTS, CAPEX_AND_OPEX, TOTAL_COSTS}, SUSTAINABILITY = {CO2}. Header shows 1–3 mode buttons (NL names: Energie / Financieel / Duurzaamheid) + up to 6 chart buttons re-labelled per mode (`map_chartTypeToName`: Profielen, Totalen, Netbelasting, Energie stromen, Leidraad bedrijven, Leidraad, Opslag, GTO, Energie kosten, Aansluiting, CAPEX, Totaal, CO2 Uitstoot). **KPISUMMARY exists in `OL_ChartTypes` and in `f_showCorrectChart` but is in NO mode list → currently unreachable; selecting it in settings throws.** The old always-on-top KPI-summary checkbox (`b_showKPISummary`) is gone.

### 1c. VARIABLES delta (state) — 18 added, 5 removed

Removed: `b_showKPISummary`, `rb_chartType_Energy`, `rb_chartType_Economic`, `rb_resultsUIMode`, `c_loadedChartTypes_Energy`, `c_loadedChartTypes_Economic`.
Added: `c_resultsUIModeButtons` (ArrayList<CustomButton>, 3, initializer wires button/txt/image shapes + styling), `c_chartButtons` (6), `map_ResultsUIModeToChartTypes` (static legal-membership map, above), `map_ResultsUIModeToLoadedChartTypes`, `map_resultsUIModeButtonToResultsUIMode`, `map_chartButtonToCurrentChartType`, `map_chartTypeToName`, `map_resultsUIModeToName`, `map_ResultsUIModeToDefaultImageIndex`, 6 × `CustomButton.CustomButtonStateStyle` styling params (UIMode/chart × default/selected/disabled), `v_selectedObjectText` (String, feeds header TextCode), `v_selectedChartText` (String — **written by Netbelasting/Profielen view toggles, but NO Levels TextCode consumer found; dangling, presumably a planned header sentence**), `v_shadowColor`.
New shared class **`CustomButton`** (rect + optional text + optional image, enabled/selected state machine, `CustomButtonStyling{default,selected,disabled,disabledSelected}`, `CustomButtonImageSelection` image-index switching, `reConfigureImageIndexes`) — registered in `results_UI.alpx` JavaClasses.
New OptionLists in `results_UI.alpx`: **`OL_ResultsUIMode`** {ENERGY, ECONOMIC, SUSTAINABILITY}, **`OL_heatmapColorSetting`** {MAX, TRAFO, FIVEKW}. `OL_ChartTypes` unchanged (KPISUMMARY already existed).

## 2. ChartNetbelasting (5 files) — NEW congestion heatmap view

- **LEVELS**: +338 controls / −2: group `gr_heatmap` with **288 tiles `jan0..dec23`** (12 months × 24 h) + ~37 axis label texts, `gr_KPIs` regroup, 3 scaling buttons `button_1..3` + texts, toggle `rect_heatmapbutton`. The existing view radio (`radio`) becomes **3-way**: duurkromme / duurkrommes (details) / **heatmaps**; each branch also writes `uI_Results.v_selectedChartText`. `rect_heatmapbutton` OnClick toggles `gr_heatmap` ↔ `gr_year`.
- **CODE** (+4 functions): `f_initHeatmap` (fills `v_heatmapTiles[12][24]`), **`f_makeHeatmapTrafo`** (per (month,hour) peak kW across `am_assetFlowsAccumulators_kW` categories filtered by `uI_Results.v_electricAssetFlows`, sign-flipped via `v_consumptionAssetFlows`; scaling limit from `v_heatmapColorSetting`: FIVEKW=5 kW, MAX=year peak from load-duration curve, TRAFO=`connectionMetaData.getContractedDeliveryCapacity_kW()`), **`f_heatmapColorTrafo`** (white→yellow→orange→red→dark-red for delivery, white→green→blue→dark-blue for feed-in, capped at 1.2×limit), `f_resetButtonColors`. `f_setCharts` now ends with `f_initHeatmap()`. Button clicks (Levels OnClickCode) set `v_heatmapColorSetting` and re-render. Minor: `plot_jaar.setColor(0, teal)`, removed hardcoded KPI-group repositioning.
- **VARIABLES**: `Variables.xml` is **NEW** (agent had none): `v_heatmapTiles` (ShapeRectangle[12][24]), `v_chartButtonBaseColor`, `v_chartButtonSelectedColor`, `v_heatmapColorSetting` (OL_heatmapColorSetting).
- **BUGS to not copy**: (1) tile-array row May in `f_makeHeatmapTrafo` reads `...may18, may22, may22, may22, may22, may23` — cells may19/20/21 never colored (correct in `f_initHeatmap`); (2) `f_heatmapColorTrafo` traceln's every tile → 288 debug lines per render.

## 3. ChartProfielen (5 files) — NEW consumption heatmap view

- **LEVELS**: +345 / −1: same 288-tile `gr_heatmap` grid + labels, `button_seeHeatmap` (toggles `gr_heatmap` ↔ `gr_chartsYear`, writes `v_selectedChartText` "de consumptie heatmap"/"de jaarprofielen"), new groups `gr_chartsYear` (year charts regrouped), `gr_hoogsteMomentInfo` (peak-moment info box shown on winter/summer week views), `v_weeklabel` now a static Levels text (old dynamic `v_weekLabel` ShapeText built in AOC StartupCode — StartupCode deleted), export-menu restyle (`txt_buttonExport(+Disabled)`, `line_exportMenu`), 6 numbered `rect_radioButtons1..6` replace 1.
- **CODE** (+5 functions, several edits): `f_setCharts` (year branch) now also calls `f_initHeatmap()` + **`f_makeHeatmapConsumption(dataObject.getRapidRunData().am_assetFlowsAccumulators_kW)`** — kWh energy sums per (month,hour) over ALL categories (no electric filter), normalized min–max, colored white→yellow→red→dark-red via `f_heatmapColorConsumption`. Case labels now set `uI_Results.v_selectedChartText` ("de live profielen"/"de hoogste afname"/"de laagste afname"/"de jaarprofielen") and show `gr_hoogsteMomentInfo`. `v_weekLabel`→`v_weeklabel` rename throughout.
- **VARIABLES**: −`v_weekLabel` (ShapeText), +`v_heatmapTiles` (ShapeRectangle[12][24]); `v_periodRadioButton` unchanged.
- **BUG/DEAD CODE — do not port**: Profielen also contains a copied `f_makeHeatmapTrafo(dataset, trafoCapacity_kW)` + `f_heatmapColorTrafo(double t, double trafoCapacity_kW)` pair that is **never called**, and `f_heatmapColorTrafo` references undefined `value_kW` and re-declares `t` — **does not compile as-is** (same May-row typo too). Live path is only the Consumption pair.

## 4. ChartSankey (4 files) — cosmetic only

SVG canvas 400×600 → **500×560** (both `svg2d` initializer in Variables and draw rect in `f_setSankey`); `f_setSelectedObjectDisplay(230,10)` → (240,10); variable canvas positions moved. No data/series change.

## 5. ChartBars (3 files) — restyle only

`AdditionalClassCode`: `getButton_monthlyDetails()` return type `ShapeButton` → **`ShapeGroup`** (button remade as styled group — minor API change for any caller). `f_setSelectedObjectDisplay(230,…)` → `(null,…)` (keep x). Levels (774 lines): monthly-details/electricity buttons rebuilt as rect+text pairs, title `txt_barsTitle`, fonts.

## 6. The 2-file agents (Area, Balans, Batteries, CAPEXAndOPEX, CO2, ConnectionCosts, EnergyCosts) + 1-file agents (GTO, Gelijktijdigheid, GespreksLeidraad) + unlisted (KPISummary, TotalCosts, GespreksleidraadBedrijven)

**CODE delta for all seven 2-file agents is exactly 1 line**: `uI_Results.f_setSelectedObjectDisplay(230, y, true)` → `(null, y, true)` (x untouched; display group now header-positioned). GTO/Gelijktijdigheid/GespreksLeidraad/KPISummary/TotalCosts/GespreksleidraadBedrijven: **zero code change**. All remaining deltas are LEVELS restyle:

| Agent | LEVELS delta (added / removed control names) |
|---|---|
| Area | +`line_centerX`, `line_centerY` (editor guides) only |
| Balans | buttons rebuilt as rect+text (`rect_monthlyDetails`+`text_monthlyDetails`, `rect_electricityChart1`+`text_electricityChart1`) |
| Batteries | +`txt_batteries` title, −`rect_radiobuttons`; fonts |
| CAPEXAndOPEX | +`line_capexOpex`, `line_total`, `rect_close`; −`rect_headerKPI` |
| CO2 | +`rect_selectedSupportChart`+`txt_selectedSupportChart`, `line_CO2EmissionChart`; −`rect_headerKPI` |
| ConnectionCosts | +`gr_individualConnectionCostsComponents` (regroup), `line_connectionCosts`; −`rect_headerKPI` |
| EnergyCosts | +`line_energyCosts`; −`rect_headerKPI` |
| GTO | positioning + warning positioning (HEAD commit); −`rect_header` |
| Gelijktijdigheid | font swap only |
| GespreksLeidraad | 1259-line restyle: −`rect_rb`, `rect_rbGSLD`; +`line_GSLD` |
| GespreksleidraadBedrijven | −`rect_GSLDSummary2/3`, `rect_resultsSmall3`; +`rect_gesprekleidraadBedrijven` |
| KPISummary | **biggest pure restyle (3046 lines, code untouched)**: oval KPIs → tile system: +`gr_overloadKPI(Circle)`, `gr_selfSufficientKPI(Circle)`, `gr_totalConsumption/Import/Export` tiles, `rect_background*` per energy carrier, `im_electricity/im_gas*` icons; **−`gr_exitSummaryKPI`/`rect_exitKPI`** (exit button gone — consistent with checkbox-overlay removal; it's now a (currently unreachable) full chart) |
| TotalCosts | −`rect_headerKPI`; fonts |

## 7. Engine data needs (J_RapidRunData accessors) — for G3

**New/heavier needs (the two heatmaps):**
- `I_EnergyData.getRapidRunData().am_assetFlowsAccumulators_kW` → `J_AccumulatorMap<OL_AssetFlowCategories>`; per category: `ZeroAccumulator.getSignalResolution_h()` and **`getTimeSeries_kW()` (full-year raw array)** — the port must serve complete per-category time series at GC, trafo (GridNode) and EnergyCoop scope, not just aggregates.
- `getRapidRunData().connectionMetaData.getContractedDeliveryCapacity_kW()` (TRAFO heatmap scaling).
- `getRapidRunData().getLoadDurationCurves().ds_loadDurationCurveTotal_kW` (`getYMax/getYMin` for MAX scaling) — pre-existing accessor, new use.
- `uI_Results.v_electricAssetFlows` / `v_consumptionAssetFlows` (pre-existing UI_Results lists) gate the Netbelasting heatmap.

**Unchanged needs** (all other agents' data code untouched): `getPeakWeekStart_h`, `assetsMetaData.activeAssetFlows`, `acc_summerWeekDeliveryCapacity_kW` etc. — same contract as old-UI baseline.

**Blocked-module flags (of the 6: tariffs, taxes, CAPEX/OPEX, CO2 factors, EnergyCoop):**
- **ECONOMIC mode** (Energie kosten / Aansluiting / CAPEX / Totaal) = blocked modules tariffs + taxes + CAPEX/OPEX. Chart code unchanged, but the new header makes the whole mode a first-class, settings-selectable button — if the demo settings pass an Economic list (demo delta note says it does: all 4), these screens will render against data the port doesn't serve yet. G3: either serve, or ship with Economic list empty (mode button then simply doesn't appear — graceful).
- **SUSTAINABILITY mode** (CO2) = blocked CO2-factors module. Same story: omit the Sustainability list until served.
- **EnergyCoop**: `f_setSelectedObjectText` and Profielen coop-subdivision paths still reference `EnergyCoop`/`f_getAllChildMemberGridConnections` — blocked EnergyCoop module only affects coop scope selection, not the default flows.
- The heatmaps themselves need **no blocked module** — only full asset-flow time series (engine core).

## 8. Cross-repo contract breaks (for the Interface-Loader G1 note / G3)

1. `f_initializeResultsUI(List, List)` → `(List, List, List, boolean)` — caller must pass Sustainability list + public-version flag (demo repo already passes 3 lists per REMAKE_DELTA — demo §1a).
2. Removed public API: `getCheckbox_KPISummary()`, `getResultsUIModeRadioButtons()`, `getEnergyRadioButtons()`, `getEconomicRadioButtons()`, `f_styleResultsUIHeader`, `f_setCB_KPISummary_Presentation`, `f_setChart_Energy/Economic`. Replacements: `f_selectResultsUIMode(CustomButton)`, `f_selectChart(int)`, `f_enableLivePlotsOnly()`, `f_enableNonLivePlotRadioButtons(boolean)`.
3. `ChartBars.getButton_monthlyDetails()` now returns `ShapeGroup`.
4. New enums the Settings/loader layer must know: `OL_ResultsUIMode`, `OL_heatmapColorSetting`.

## 9. Defect ledger (G2 must spec the *intent*, not these literals)

| # | Where | Defect | Verdict |
|---|---|---|---|
| 1 | UI_Results `f_showCorrectChart` | `case KPISUMMARY:` missing `break` → falls through to CO2 | confirmed in HEAD source |
| 2 | UI_Results maps | KPISUMMARY in no mode list → unreachable + init throw if selected | confirmed |
| 3 | Netbelasting `f_makeHeatmapTrafo` | May row: `may22` ×4 replaces may19–21 | confirmed |
| 4 | Profielen `f_heatmapColorTrafo` | undefined `value_kW`, shadowed `t` — non-compiling dead pair (`f_makeHeatmapTrafo` copy) | confirmed |
| 5 | Netbelasting `f_heatmapColorTrafo` | traceln per tile (288/render) | confirmed |
| 6 | UI_Results `v_selectedChartText` | written by 7 call sites, zero display consumers | confirmed (grep) |

G2 acceptance guidance: header = mode buttons (order Energy→Economic→Sustainability, only non-empty modes) + ≤6 chart buttons in settings-list ADD-ORDER, Profielen forced first in Energy, first mode+chart auto-selected at init; Netbelasting gets 3-way view radio incl. congestie-heatmap with 3 scaling buttons (Max waarde / trafo / 5 kW); Profielen gets jaar↔consumptie-heatmap toggle + peak-moment info on week views; KPI summary is a redesigned tile dashboard pending a mode home.
