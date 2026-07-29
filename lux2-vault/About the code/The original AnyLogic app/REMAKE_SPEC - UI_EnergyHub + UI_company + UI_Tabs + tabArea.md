# REMAKE_SPEC — UI_EnergyHub + UI_company + UI_Tabs + tabArea (G2 slice)

> Extracted 2026-07-25 from the remake sources (`main_UI-remake` clone at scratchpad `il-remake\_alp\`, cross-checked against the results-remake `ru-remake\_alp\` for the CustomButton contract) against the OLD-UI baseline `C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\`. Method: per-file CR-stripped diff + full XML shape/control inventory parsed with nesting (never document order). Order truth: these four agents have **no `f_initialize*Pages` page system** — order is given per agent below (tab-bar order = `f_initializeUI_TabsButtons` add-order; the rest is visual Y-then-X within the dashboard). All Dutch labels verbatim. Status legend: **live** = wired to engine/behavior in remake, **parked** = present in XML but `ExcludeFromBuild=true` (never compiled), **dead** = present but unreferenced.

---

## 1. tabArea — NEW base-class inventory (never documented before)

**What it is.** `tabArea` is the abstract base agent type of all four tab agents. The `ExtendsReference` already existed on old main (`AOC.tabHeating.xml` etc. → `<ClassName>tabArea</ClassName>`, package `zerointerfaceloader`); what is NEW in the remake is its **first-ever presentation file** `Agents/tabArea/Levels/Level.level.xml` (59 lines).

**Who extends it (verified in remake AOC files):** tabElectricity, tabHeating, tabMobility, tabEHub — and nothing else. UI_Tabs does **not** extend it. tabArea itself is declared generic (`T extends Agent` generic parameter in its AOC) but the tabs bind no substitute; effectively it is a plain empty parent.

**What it contains.** No Code directory, no Variables.xml, no EmbeddedObjects.xml, no controls, no functions. The new Levels file holds exactly 2 shapes:

| id | type | X,Y | geometry | status | vs old |
|---|---|---|---|---|---|
| `max_size_tabs` | Line | 0,0 | Dx=2600, Dy=0, black, width 1 | design-time guide (PresentationFlag true, but a plain line — renders as a hairline if ever visible) | NEW |
| `max_size_tabs1` | Line | 0,480 | Dx=2600, Dy=0, black, width 1 | design-time guide | NEW |

COUNT RECONCILES: 2 shapes (0 controls, 0 functions, 0 variables).

**What it standardizes.** The two guides mark the **2600 × 480 px maximum tab-content canvas** used by the remade tab layouts (the shared page-group pattern of the four tabs lives in each tab, *not* here — tabArea contributes no shared code). For the Svelte/G3 port: treat 2600×480 as the tab viewport contract; nothing about tabArea is runtime-behavioral. The AOC delta vs old is AnyLogic-version churn only (`SceneSkybox` → `Environment*` tags + empty inherited-presentation stub).

**Inheritance side-effect to keep in mind:** because all four tabs extend it, any shape ever added to tabArea's level would be inherited into every tab's presentation. Today that inheritance carries only the two guide lines (marked design-time; `ShowLabel=false`).

---

## 2. UI_Tabs — tab bar rebuilt on CustomButton

### 2.1 Tab-button order (= `f_initializeUI_TabsButtons` add-order = visual X-order)

| # | button (CustomButton composite) | rect / icon / text shapes | label (verbatim) | X in `gr_energyDemandSettings` | OnClick (on group) | visible when | vs old |
|---|---|---|---|---|---|---|---|
| 1 | `v_UITabsElectricityButton` | `rect_electricityButton` + `im_UITabsElectricityIcon` + `txt_electricityButtonDescription` (in `gr_electricityButton`) | `Elektriciteit` | 20 | `f_setTab(OL_CustomScenarioTabs.ELECTRICITY);` | `!pop_tabElectricity.isEmpty()` (now set once in code, see 2.3) | CHANGED (was `ovalElectricityButton`+`image3`) |
| 2 | `v_UITabsHeatingButton` | `rect_heatingButton` + `im_UITabsHeatingIcon` + `txt_heatingButtonDescription` (in `gr_heatButton`) | `Warmte` | 122.5 | `f_setTab(OL_CustomScenarioTabs.HEAT);` | `!pop_tabHeating.isEmpty()` | CHANGED (was `ovalHeatButton`+`image10`; text renamed from `txt_heatButtonDescription`) |
| 3 | `v_UITabsMobilityButton` | `rect_mobilityButton` + `im_UITabsMobilityIcon` + `txt_mobilityButtonDescription` (in `gr_mobilityButton`) | `Transport` | 225 | `f_setTab(OL_CustomScenarioTabs.MOBILITY);` | `!pop_tabMobility.isEmpty()` | CHANGED (was `ovalTransportButton`+`image15`). Label still `Transport` in source; owner decision "Mobiliteit" remains a deliberate divergence, unchanged by the remake. |
| 4 | `v_UITabsEHubButton` | `rect_eHubButton` + `im_UITabsEHubIcon` + `txt_eHubButtonDescription` (in `gr_eHubButton`) | `E-hub` | 327.5 | `f_setTab(OL_CustomScenarioTabs.HUB);` | `!pop_tabEHub.isEmpty()` | CHANGED (was the 10-shape hand-drawn `ovalHubButton` logo) |

All four rects are RoundedRectangle 92.5×92.5 (fill white `-1`, line silver `-4144960`), icons 24–28 px at Y=20, texts font **HOLONline 14, CENTER, color #696969** at Y=65. All four labels are byte-identical to the old UI → labels INHERITED, geometry/skin CHANGED. **Native controls: 0 → 0** (the bar never used `Control` elements; clicks live on the groups). COUNT RECONCILES: 0 native controls in both trees.

Icon image index pairs (per `ImageFiles` order, index 0 first): electricity `electricity-icon_yellow.png`/`electricity-icon_black.png`; heating `flame_red.png`/`flame_black.png`; mobility `car_icon_blue.png`/`car_icon_black.png`; eHub `EHub-icon_teal.png`/`EHub-icon_black.png`.

### 2.2 New variables (+10, none removed)

| variable | type | initial value (verbatim) |
|---|---|---|
| `v_UITabsElectricityButton`, `v_UITabsHeatingButton`, `v_UITabsMobilityButton`, `v_UITabsEHubButton` | `CustomButton` | — (built in `f_initializeUI_TabsButtons`) |
| `v_UITabsButtonDefaultStyling` | `CustomButton.CustomButtonStateStyle` | `new CustomButton.CustomButtonStateStyle(white, dimGray, silver, LINE_STYLE_SOLID, 1)` |
| `v_UITabsButtonDisabledStyling` | `CustomButton.CustomButtonStateStyle` | `new CustomButton.CustomButtonStateStyle(silver, black, white, LINE_STYLE_SOLID, 1)` |
| `v_UITabsElectricityButtonSelectedStyling` | `CustomButton.CustomButtonStateStyle` | `new Color(252, 194, 0)` fill, black text, no line |
| `v_UITabsHeatingButtonSelectedStyling` | same | `new Color(242, 121, 169)` fill |
| `v_UITabsMobilityButtonSelectedStyling` | same | `new Color(177, 205, 251)` fill |
| `v_UITabsEHubButtonSelectedStyling` | same | `new Color(193, 230, 230)` fill |

NOTE: the G1 delta map called these "CustomButtonStyling holders" — the actual variable type is the inner record **`CustomButton.CustomButtonStateStyle`**; they are wrapped into a `CustomButton.CustomButtonStyling(default, selected, disabled, disabledAndSelected)` at construction time.

### 2.3 Code delta (23 → 24 functions: 1 added, 2 bodies changed)

- **NEW `f_initializeUI_TabsButtons()`**: builds the 4 CustomButtons from rect+text+icon with `new CustomButton.CustomButtonStyling(default, perTabSelected, disabled, disabled)` and `new CustomButton.CustomButtonImageSelection(0, 1, 1, 1)` (= colored icon when unselected, black icon when selected/disabled — record signature verified in `ru-remake\_alp\Classes\Class.CustomButton.java`: `(defaultImageIndex, selectedImageIndex, disabledImageIndex, disabledAndSelectedImageIndex)`), then hides all four (`setVisible(false)`).
- **CHANGED `f_initializeActiveTabs(electricityTabEASliderGCs)`**: now calls `f_initializeUI_TabsButtons()` first, then per non-empty tab population `v_UITabs*Button.setVisible(true)` + tab init. **Behavior change 1**: button visibility moved from per-frame XML `VisibleCode` (`!pop_tab*.isEmpty()`, old Level.xml lines 33/106/179/252) to a one-shot code decision — same effective result because populations are fixed after load. **Behavior change 2 (the big one)**: `pop_tabEHub.get(0).f_initializeTab_EHub();` is now **live** — on old main this exact call was commented out (old `Functions.java:243`), which is what left the E-hub tab stateless (old TAB_SPEC "NO STATE SYNC" trap). The remake's retrofitted tabEHub page system depends on this call.
- **CHANGED `f_showCorrectTab()`**: per `v_selectedTabType` case now drives exclusive selection across the four buttons (`setSelected(x, false)` — second arg false = do NOT fire the rect's OnClick) before toggling the `pop_tab*_presentation` visibility. `HUB` and `NFATO` both select the E-hub button (unchanged routing).
- `f_updateSliders()` still calls `f_updateSliders_EHub()` (unchanged; that function's stub-ness is a tabEHub matter).
- `AdditionalClassCode.java`: identical after CR-strip (raw bytes differ in line endings only). EmbeddedObjects.xml: only the pass-through parameter rename on the embedded tabElectricity — `p_currentPVOnLand_ha`/`p_currentWindTurbines_MW`/`p_currentTotalGridBatteryCapacity_MWh` → `p_initial*` (pairs with the tabElectricity slice, not this one).

### 2.4 Shape count reconciliation

Old 33 named shapes → new 28. Removed 16: `ovalElectricityButton`, `image3`, `ovalHeatButton`, `image10`, `ovalTransportButton`, `image15`, `ovalHubButton`, `line`, `line1`, `line2`, `line3`, `oval`, `oval1`, `oval3`, `oval4`, `txt_heatButtonDescription` (rename). Added 11: 4 × `rect_*Button`, 4 × `im_UITabs*Icon`, `txt_heatingButtonDescription`, plus dev-canvas annotations `rect_UITabsStylingFunctions` + `txt_UITabsStylingFunctions` (text `UI Tabs button styling` — scaffolding, do not ship). The four `txt_*ButtonDescription` texts moved INTO their button groups (were siblings). 28 = 33 − 16 + 11. **COUNT RECONCILES: 28.**

---

## 3. UI_EnergyHub — dashboard restyle + inline save/load panel

### 3.1 Native controls (7 → 5 in XML; **only 2 built at runtime**)

| # | control | group | type | label / linked var (verbatim) | bound function | status | vs old |
|---|---|---|---|---|---|---|---|
| 1 | `eb_scenarioName` | `gr_saveScenario` (in `gr_saveAndLoadScenarios`) | EditBox | links to `v_scenarioName`; instruction text `Geef je scenario een naam en klik rechts op het icoontje` (`t_saveScenarioInstructions1`) | value consumed by `f_saveScenario(v_scenarioName)` | live | INHERITED (moved into new compact panel) |
| 2 | `combobox_selectScenario` | `gr_scenarioLoad` (in `gr_saveAndLoadScenarios`) | ComboBox | default item `Geen Saves Beschikbaar`; instruction `Selecteer een scenario in de keuzelijst en klik op het icoontje` (`t_loadScenarioInstructions`); font HOLONLine2 11 | filled by `f_initializeUserSavedScenarios`; index consumed by `f_loadScenario` | live | INHERITED (parent group renamed `gr_loadScenario` → `gr_scenarioLoad`) |
| 3 | `eb_scenarioName2` | `gr_saveScenario1` | EditBox | links to `v_scenarioName` | — | **parked** (`ExcludeFromBuild=true` on the group) | NEW-as-parked copy |
| 4 | `button_saveScenario1` | top level, Y=−395 | Button | `Bewaar een scenario` | old-style action (references deleted `gr_loadScenario` — would not compile) | **parked** (`ExcludeFromBuild=true`) | NEW-as-parked copy of old `button_saveScenario` |
| 5 | `button_loadScenario2` | top level, Y=−395 | Button | `Laad een scenario in` | old-style action | **parked** (`ExcludeFromBuild=true`) | NEW-as-parked copy of old `button_loadScenario` |

REMOVED native controls (3): `button_exit` (Button, `Terug naar hoofdscherm`), `button_reconfigureEnergyHub` (Button, `Herconfigureer de EnergyHub`), `button_cancelSaveLoadScenario` (Button, `annuleren` — the forced save/load overlay lost its cancel button; closing is now done by re-clicking the active panel tab, see 3.2). CONVERTED to styled composites (2): old `button_saveScenario`/`button_loadScenario` Buttons → plain Rectangles of the same name with OnClickCode. **COUNT RECONCILES: 5 `<Control>` elements in the new XML (2 runtime + 3 parked); old had 7.** G3 must port **2** native controls, not 5.

### 3.2 Composite (CustomButton-style / hand-drawn) controls — visual order within the dashboard

| # | id | shapes | label (verbatim) | OnClick behavior | status | vs old |
|---|---|---|---|---|---|---|
| 1 | `gr_button_reconfigureEhub` (X 920, Y 60) | `button_reconfigureEHub` (RoundedRectangle 210×40) + `txt_reconfigureEHub` | `Herconfigureer de energiehub` | pause sim, `v_energyHubCoop.f_removeMemberGCs(c_sliderEAGCs, …)`, restore map scale/pos, navigate to `va_Interface`, `v_energyHubCoop = null`, **`zero_Interface.v_currentUIMode = OL_UIMode.EHUBSELECTION`** | live | CHANGED (was native Button `Herconfigureer de EnergyHub`; label re-cased; state flag was `b_inEnergyHubSelectionMode`) |
| 2 | `gr_buttonExit` (X 1150, Y 60) | `button_exit` (RoundedRectangle 210×40 — same NAME as the old native Button, now a rect!) + `txt_exit` | `Terug naar Hoofdscherm` | remove slider GCs, clear `c_sliderEAGCs`, restore map, `zero_Interface.button_clearFilters.onClick(0,0)`, `f_selectMapOverlayButton(DEFAULT)`, un-toggle `v_filterButton` via `clickButton()`, `f_updateMainInterfaceSliders()`, `f_setStartView()`, `v_energyHubCoop=null`, **`v_currentUIMode = OL_UIMode.DEFAULT`**, `runSimulation()` | live | CHANGED (old label `Terug naar hoofdscherm`, lowercase h; old exit went through `rb_mapOverlay`/checkbox APIs) |
| 3 | `gr_saveAndLoadScenarios` (X 210, Y 345) — the new inline save/load panel | tab rects `button_saveScenario` / `button_loadScenario` (Rectangles 140×30) + texts `s_saveScenarioText` `Bewaar een scenario` / `s_loadScenarioText` `Laad een scenario in` + underline `line_scenarioSaveLoadSelection` (hidden by default) + sub-panels `gr_saveScenario` (EditBox + `image_saveScenario` = `save_icon.png`, OnClick `f_saveScenarioButton()`) and `gr_scenarioLoad` (ComboBox + `image_loadScenario` = `load_icon.png`, OnClick `f_loadScenarioButton()`) | see left | `button_saveScenario` OnClick = inline toggle: show `gr_saveScenario`, show `gr_forceSaveLoadScenario`, underline to X=−115, save text **teal** / load text black; click again = collapse. `button_loadScenario` OnClick = `f_loadScenarioButtonAction();` | live | CHANGED (was: native Buttons opening a triple-rectangle forced overlay with 3 click-blockers + cancel Button) |
| 4 | `gr_forceSaveLoadScenario` (design Y=−1500, `YCode=0` → overlays at runtime; hidden by default) | `rect_forceSaveLoadScenarioClickBlocker4` (OnClick `;` = swallow clicks) + `rect_forceSaveLoadScenario4` | — | modal backdrop while a save/load sub-panel is open | live | CHANGED (was 6 rects + cancel button; cancel REMOVED) |

Panel styling constants: active tab text `teal`, inactive `black` (set in the toggle code and in `f_loadScenarioButtonAction`).

### 3.3 Code delta (24 → 25 functions: +`f_loadScenarioButtonAction`, 6 bodies changed, 0 removed)

| function | change |
|---|---|
| `f_loadScenarioButtonAction()` **NEW** | refresh combo via `f_initializeUserSavedScenarios`; if 0 items → `zero_Interface.f_setErrorScreen("Er zijn nog geen scenario's opgeslagen.", va_EHubDashboard.getX(), .getY())` and return; else toggle `gr_scenarioLoad` panel open (underline X=33, load text teal) / closed |
| `f_initializeEnergyHubDashboard` | map reset now `zero_Interface.f_selectMapOverlayButton(c_loadedMapOverlayTypes.indexOf(OL_MapOverlayTypes.DEFAULT))` — replaces `rb_mapOverlay.setValue(...)` (the radio button no longer exists). Rest of the sequence unchanged: `f_zoomMapToBuildings` → `f_initializeEnergyHubMemberNames` → `f_addSliderEAGridConnections` → `f_initializeEnergyHubResultsUI` → `f_initializeEnergyHubTabs` → `f_initializeUserSavedScenarios` → `runSimulation()` |
| `f_initializeEnergyHubResultsUI` | 4-arg contract: adds `selectedChartTypes_Sustainability = List.of(OL_ChartTypes.CO2)` and `boolean publicVersion = false` (source comment: `// Energyhub is never accesible in public version for now`); calls `uI_Results.f_initializeResultsUI(energy, economic, sustainability, publicVersion)`. Chart lists themselves are hardcoded in this function (energy/economic as before) |
| `f_styleEnergyHubResultsUI` | dropped `uI_Results.f_styleResultsUIHeader(...)` (header API gone from results-UI remake) |
| `f_initializeEnergyHubMemberNames` | member list capacity 8 → 10: new `t_energyHubMember8`/`t_energyHubMember9` (hidden by default, filled at sizes ≥9); "+ N anderen" overflow (`t_energyHubMemberOthers`) now triggers at `size() > 10` with `nbOthers = size() - 9` (was `> 8` / `- 7`); all member texts regrouped into `gr_ehubMembers` (X 870, Y 860) with `rect_memberNames` |
| `f_loadScenario(int)` | `zero_Interface.f_enableLivePlotsOnly(ui_results)` → `ui_results.f_enableLivePlotsOnly()` (function moved into the results-UI repo) |
| `f_loadScenarioButton` | `gr_loadScenario.setVisible(false)` → `gr_scenarioLoad.setVisible(false)` (group rename); still runs load on a background `Thread` with `f_setLoadingScreen` |

Variables.xml: **unchanged** (0/0). EmbeddedObjects.xml: embedded `uI_Results` gains the 7 chart-selection-menu map parameters (`map_chartButtonToCurrentChartType`, `map_ResultsUIModeToChartTypes`, `map_ResultsUIModeToLoadedChartTypes`, `map_resultsUIModeButtonToResultsUIMode`, `map_chartTypeToName`, `map_resultsUIModeToName`, `map_ResultsUIModeToDefaultImageIndex`) — declared, values left default.

### 3.4 Shape delta & reconciliation

70 → 72 named shapes; set-difference = 36 added / 34 removed (the delta map's +40/−38 counted path-level moves, e.g. `t_energyHubMember1..7` and `button_exit` moving into new groups). Highlights: REMOVED the hand-drawn EnergyHub logo (`gr_energyHubLogo` + 10 primitives), `rect_settings`/`txt_settings`, `rect_uITabsModelBlocker`, `rect_title`, old exit/simulate-year/forced-overlay scaffolding, `t_date`. ADDED `rect_mapMenu`, `gr_dataInfoBox` (`t_date1` = date via `f_getDateStringRapid()`/`f_getDateStringNormal()`, `t_date2` = `f_getTimeString() + " hr"` hidden in rapid run; its `roundRectangle` background is `ExcludeFromBuild=true`), `gr_simulateYearBackground` set, the save/load panel shapes, `gr_button_reconfigureEhub`, `gr_buttonExit`, `gr_ehubMembers`, `t_energyHubMember8/9`. Title text CHANGED: `EnergyHub Configurator` → `Energy Hub Configurator` (`txt_energyHubTitle`). `t_scenario` (`Scenario's`) and `rect_scenarios` kept (position moved). Background `rect_backGround` 1920×980 unchanged. **COUNT RECONCILES: 72 = 70 − 34 + 36.**

---

## 4. UI_company — per-company screen: second results instance + smart-charging checkbox, KPI-summary purge

### 4.1 Native control delta (40 → 40; −2/+2; other 38 INHERITED verbatim)

| control | group | type | label (verbatim) | range/def | bound engine call | status | vs old |
|---|---|---|---|---|---|---|---|
| `cb_smartChargingCompany` **NEW** | `gr_companyMobilitySliders` (X 101, Y −165; caption text `txt_transportSmartCharging` = `Slim laden` at X −170) | CheckBox | caption via sibling Text, LabelText empty | default unchecked | checked → `p_gridConnection.f_addChargingManagement(OL_ChargingAttitude.MAX_POWER)`; unchecked → `...(OL_ChargingAttitude.SIMPLE)`; then `f_setScenario(2)` (→ Custom) + `f_setSimulateYearScreen()` | live | NEW |
| `button_returnToMainUI` **NEW** | top level (X 1650, Y 25) | Button | `Terug naar hoofdscherm` | — | `zero_Interface.va_Interface.navigateTo(); v_currentViewArea = va_Interface;` | live | replaces old anonymous `button` (X 1670): same label, but old action FIRST reset the KPI-summary checkbox (`getCheckbox_KPISummary().setSelected(false,true)`) — that call is gone with the KPI feature |
| `button` | top level | Button | `Terug naar hoofdscherm` | — | — | — | REMOVED (renamed/reborn as above) |
| `cb_showGridloadPlot` | top level (X 1450, Y 130) | CheckBox | `Toon Netbelasting duurkromme` | — | toggled GridLoad vs Sankey chart + `txt_chartNameRight` (`Netbelasting`/`Energiestromen`) | — | REMOVED end-to-end (chart choice now lives in the results-UI chart-selection menu) |

**COUNT RECONCILES: exactly 40 `<Control>` elements in both old and new Level.level.xml.** The other 38 controls (sliders/checkboxes/combos/radio of the company screen) are byte-level INHERITED — spec coverage for them stays as-is.

### 4.2 Embedded objects & shapes

- **NEW second embedded `UI_Results` instance `uI_Results2`** (package `digital_twin_results`, only `energyModel = zero_Interface.energyModel` bound). Presentation `uI_Results2_presentation` at (1240, 270); `uI_Results_presentation` moved (380,220) → (460,270). Both instances declare the same 7 chart-selection-menu map parameters (values default). Intent: two chart panes side by side, each with its own chart-selection menu (chart choice per pane replaces the old 3 fixed chart slots + gridload checkbox).
- Shape set-diff (410 → 405): REMOVED 15 — `button`, `cb_showGridloadPlot`, `mask_resultsUI1`, `mask_resultsUI2`, the three chart-name header groups `gr_chartNameLeft/Middle/Right` (each rect+txt), and icon renames `image4`/`image11`. ADDED 10 — `uI_Results2_presentation`, `txt_transportSmartCharging`, `cb_smartChargingCompany`, `image_elecSliders`/`image_heatSliders` (renamed icons), `button_returnToMainUI`, `gr_dataInfoBox` (`roundRectangle` bg is `ExcludeFromBuild=true`, same pattern as UI_EnergyHub, + `t_date`/`t_date1`). **COUNT RECONCILES: 405 = 410 − 15 + 10.** Variables.xml: position-only moves, 0 semantic changes. Pre-existing `gr_heatingOptionBlockerCHP` `ExcludeFromBuild` is INHERITED, not a remake change.

### 4.3 The 8 changed function bodies (53 → 53, 0 added/removed)

| function | what changed |
|---|---|
| `f_setResultsUIPresets` | old hand-placement (`f_setChart*_Presentation`, `f_setResultsUIHeader`) commented out; KPI-summary visibility block deleted. Now builds hardcoded lists — Energy: PROFILES, BAR_TOTALS, LOAD_DURATION_CURVES, SANKEY; Economic: ENERGY_COSTS, CONNECTION_COSTS, CAPEX_AND_OPEX, TOTAL_COSTS; Sustainability: CO2 — under the verbatim comment `////TEMPORARY FUNCTION TO LET ALL CURRENT PROJECTS FUNCTION STILL!`, calls `f_initializeResultsUI(energy, economic, sustainability, false)` on **both** `uI_Results` and `uI_Results2`, sets `b_isCompanyUIResultsUI = true` on both, and runs `f_styleAllCharts(v_chartBackgroundColor, v_companyUILineColor, v_chartLineWidth, LINE_STYLE_SOLID)` on both. **G2 guidance: spec against `settings.resultsUISelectedChartTypes_*`, not this temporary hardcode (delta-map trap #4).** |
| `f_updateUIResultsCompanyUI` | now `uI_Results.f_updateResultsUI(p_gridConnection)` + `uI_Results2.f_updateResultsUI(p_gridConnection)`; the whole old chart-visibility block (incl. `cb_showGridloadPlot.isSelected()` branch) is commented out with `/* */` |
| `f_setScenarioFuture` | adds `cb_smartChargingCompany.setSelected(false, true)` (second arg true = FIRES the checkbox action → applies `SIMPLE` charging management to the GC and calls `f_setScenario(2)`) |
| `f_setScenarioCurrent` | `cb_curtailmentCompany.setSelected(false, false)` → `(false, true)` (now fires the curtailment action: removes `I_CurtailManagement` from the GC + `f_setScenario(2)`), and adds the same smart-charging reset as Future |
| `f_setSelectedGCSliders` | derives the checkbox state from the engine: `smartChargingSetting = p_gridConnection.f_getExternalAssetManagement(I_ChargingManagement.class) instanceof J_ChargingManagementMaxAvailablePower` (guarded by `f_isAssetManagementActive`), then `cb_smartChargingCompany.setSelected(smartChargingSetting, false)` (no action fire — reader path) |
| `f_enableAllSliders(boolean)` | adds `cb_smartChargingCompany.setEnabled(enable)` |
| `f_rapidRunFromCompanyUI` | KPI-summary post-run block deleted; adds `uI_Results2.f_enableNonLivePlotRadioButtons(true)` |
| `f_setPresentationOrder` | re-inserts `uI_Results2_presentation` at `presentation.size()-1` alongside `uI_Results_presentation` (z-order) |

---

## 5. Cross-repo contract facts verified in this slice (source: `ru-remake\_alp\Classes\Class.CustomButton.java`)

- `CustomButton(ShapeRectangle, ShapeText, ShapeImage, CustomButtonStyling, CustomButtonImageSelection)` (+ 6 smaller overloads — 7 constructors total). `setSelected(boolean select, boolean executeOnClick)` — `executeOnClick=true` calls `button.onClick(0,0)`, i.e. fires the rect's OnClickCode. `setVisible`/`setEnabled` cascade over rect+text+image. Styling state machine: enabled×selected → `defaultStyling`/`selectedStyling`; disabled×selected → `disabledStyling`/`disabledAndSelectedStyling`; image index likewise.
- Records: `CustomButtonStyling(defaultStyling, selectedStyling, disabledStyling, disabledAndSelectedStyling)`; `CustomButtonStateStyle(fillColor, textColor, lineColor, lineStyle, lineWidth)`; `CustomButtonImageSelection(defaultImageIndex, selectedImageIndex, disabledImageIndex, disabledAndSelectedImageIndex)`.
- Results-UI init contract used by both agents here: `f_initializeResultsUI(List<OL_ChartTypes> energy, List<OL_ChartTypes> economic, List<OL_ChartTypes> sustainability, boolean enablePublicVersion)`; `f_enableLivePlotsOnly()` is now an instance method on `UI_Results`.

---

## Onzekerheden

1. **Scenario-radio flip on Current/Future select (UI_company)** — `f_setScenarioCurrent`/`f_setScenarioFuture` now fire the curtailment/smart-charging checkbox actions (`setSelected(x, true)`), and those actions end with `f_setScenario(2)` → `rb_scenariosPrivateUI.setValue(2, false)`. Read literally, selecting "Huidig" resets the checkboxes *and* flips the radio to Custom mid-call. The same idiom pre-existed for `cb_curtailmentCompany` in `f_setScenarioFuture` on old main, so it may be accepted behavior (guards `b_runningMainInterfaceScenarioSettings` may mask it), but I could not verify runtime order without running the model. Flag for G3 parity testing; do not silently "fix".
2. **Parked UI_EnergyHub controls** (`gr_saveScenario1`, `eb_scenarioName2`, `button_saveScenario1`, `button_loadScenario2`, all `ExcludeFromBuild=true`; the two buttons' ActionCode still references the deleted `gr_loadScenario` group) — treated as mid-refactor backups analogous to the `*_OUD` functions: **do not port**. If the owner intends to delete them, that is a one-line cleanup on the branch.
3. **`CustomButtonImageSelection(0,1,1,1)` reading** — index 0 = colored icon (unselected), index 1 = black icon (selected/disabled) per the `ImageFiles` order in UI_Tabs. Verified against the record signature, but the *visual* intent (black-on-color when selected) is inferred from the styling pairing, not from a running model.
4. **`save_icon.png` / `load_icon.png`** (UI_EnergyHub panel icons) are not among the 34 new PNGs catalogued in the G1 delta §10 — they may pre-exist in resources or be part of the results repo package; registration in ModelResources.xml not re-verified in this pass.
5. **UI_company chart lists are explicitly temporary** (verbatim source comment). The Svelte/G3 spec for the company screen should bind chart selection to `settings.resultsUISelectedChartTypes_Energy/_Economic/_Sustainability` once the hardcode is lifted; until then the 4+4+1 lists above are the de-facto contract.
6. **tabArea guide lines carry `PresentationFlag=true`** — if AnyLogic actually renders them at runtime they would be two 2600px hairlines behind every tab. Old TAB_SPEC treats such guides as design-time only; assumed the same here (they sit behind the tab content and are 1px black). Not verified visually.
7. **UI_EnergyHub `f_initializeEnergyHubTabs` unchanged** but now runs against tabs whose page system was retrofitted (tabEHub) — cross-slice interaction with the tabEHub spec; the `f_initializeTab_EHub()` activation happens in UI_Tabs (§2.3), not here.

---

## Verification

Independent G2 verify pass (reader≠writer), 2026-07-25. All counts re-derived from source (`il-remake\_alp\` / `ru-remake\_alp\` vs old baseline), not from the spec.

**Counts reconciled (16/16):**
- tabArea: 2/2 shapes, 0 controls, 0 functions, 0 variables; Level file 59/59 lines; extenders = exactly {tabElectricity, tabHeating, tabMobility, tabEHub} (grep `ClassName>tabArea` over all AOC files).
- UI_Tabs: functions 23→24 (added only `f_initializeUI_TabsButtons`; changed exactly `f_initializeActiveTabs` + `f_showCorrectTab`, per-body diff); shapes 33→28 with set-diff exactly −16/+11 (name-by-name match with §2.4 lists); native controls 0→0; variables 12→22 (+10, names match §2.2 exactly).
- UI_EnergyHub: `<Control>` elements 7→5 (old names: reconfigure/exit/cancel/eb/combobox/save/load; new: eb_scenarioName + combobox_selectScenario live, eb_scenarioName2 + button_saveScenario1 + button_loadScenario2 parked under `ExcludeFromBuild` — parked buttons' ActionCode still references deleted `gr_loadScenario`, confirmed at Level lines 819/853); functions 24→25 (added only `f_loadScenarioButtonAction`; changed exactly the 6 listed in §3.3); shapes 70→72 with set-diff −34/+36; Variables.xml 10→10; embedded `uI_Results` gains exactly the 7 `map_*` params listed.
- UI_company: `<Control>` elements 40→40 (removed `button` + `cb_showGridloadPlot`, added `button_returnToMainUI` + `cb_smartChargingCompany`); functions 53→53 with changed bodies = exactly the 8 in §4.3 (per-body diff, 0 added/removed); shapes 410→405 with set-diff −15/+10 (name-by-name match §4.2); `uI_Results2` embedded (package `digital_twin_results`) confirmed.

**Order re-derived:** none of the four agents has any `f_initialize*Pages` (grep over all three Functions.java = 0 hits). `f_initializeUI_TabsButtons` add-order re-read from source: Electricity → Heating → Mobility → EHub, matching §2.1 rows 1–4; group X = 20 / 122.5 / 225 / 327.5 confirmed in Level XML; old `VisibleCode` at old Level lines 33/106/179/252 confirmed, and new Level has 0 `VisibleCode` entries (visibility fully moved to code).

**Spot-checks (10 control rows, end to end, all pass):** eb_scenarioName (in `gr_saveScenario`, links `v_scenarioName`, instruction text verbatim), combobox_selectScenario (default `Geen Saves Beschikbaar`, in `gr_scenarioLoad`, icon OnClick `f_loadScenarioButton()`), eb_scenarioName2 (parked via group), button_saveScenario1 + button_loadScenario2 (labels verbatim, parked, stale `gr_loadScenario` refs), cb_smartChargingCompany (X 101/Y −165, `Slim laden` caption, MAX_POWER/SIMPLE + `f_setScenario(2)` + `f_setSimulateYearScreen()` verbatim in ActionCode), button_returnToMainUI (X 1650/Y 25, `Terug naar hoofdscherm`, `navigateTo()` action), gr_button_reconfigureEhub (X 920/Y 60, `Herconfigureer de energiehub`, `OL_UIMode.EHUBSELECTION`), gr_buttonExit (X 1150/Y 60, `Terug naar Hoofdscherm`, `OL_UIMode.DEFAULT`), gr_saveAndLoadScenarios save/load tabs (texts verbatim, `f_loadScenarioButtonAction();` binding, `save_icon.png`/`load_icon.png`).

**Hazard checks:** the live `pop_tabEHub.get(0).f_initializeTab_EHub()` confirmed in new Functions.java (line 264) vs commented-out in old (line 243) — behavior change 2 of §2.3 is real. New-function bindings all resolve: `f_initializeUI_TabsButtons`, `f_loadScenarioButtonAction`, `f_saveScenarioButton`, `f_loadScenarioButton` all exist and are referenced. Do-not-expose flags verified in XML: 3 parked EnergyHub controls, `gr_dataInfoBox`→`roundRectangle` `ExcludeFromBuild=true` in BOTH UI_EnergyHub and UI_company, dev-canvas `rect_/txt_UITabsStylingFunctions` (text `UI Tabs button styling`) present, `gr_heatingOptionBlockerCHP` exclude is pre-existing/inherited as stated. CustomButton contract re-verified in `ru-remake\_alp\Classes\Class.CustomButton.java`: all 3 record signatures and `setSelected(boolean, boolean)` exact; member-name logic (`t_energyHubMember8/9`, `size() > 10`, `nbOthers = size() - 9`) exact. UI_Tabs icon file pairs (yellow/black, red/black, blue/black, teal/black) and text style (HOLONline 14 CENTER, color −9868951 = #696969) exact.

**Errors found + fixed (2, both minor):**
1. §5: CustomButton has 7 constructors (full 5-arg + **6** smaller overloads), not "+ 5" — corrected.
2. §2.3: UI_Tabs `AdditionalClassCode.java` is identical only after CR-strip (line-ending-only raw diff), not strictly byte-identical — wording corrected.

**Residual uncertainties:** none new beyond the 7 already listed under Onzekerheden; all 7 remain valid (none disproved by this pass). `save_icon.png`/`load_icon.png` ModelResources registration (Onzekerheid 4) was again not re-verified.
