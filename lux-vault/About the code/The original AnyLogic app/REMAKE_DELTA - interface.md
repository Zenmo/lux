# REMAKE_DELTA — zero_Interface-Loader (branch `main_UI-remake`)

G1 delta map, 2026-07-25. Baseline = `C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\` (main). Remake = shallow clone of `Zenmo/zero_Interface-Loader@main_UI-remake` (stated 95 commits / 77 files ahead of main). Method: per-file `diff --strip-trailing-cr` (raw diffs are ~2x inflated by CRLF churn — all numbers below are CR-stripped), shape inventories parsed from `Levels/Level.level.xml` (recursing into Group/Presentation), function bodies parsed from `Code/Functions.java` ALCODESTART blocks and compared per name. Page order taken from `f_initialize*Pages` ADD-ORDER, never XML document order.

## 0. Headline numbers

| Agent | Levels Δ (−/+ lines) | Code Δ (Functions.java −/+) | Shapes old→new (names added/removed) | Functions old→new (add/rm/body-changed) | Native controls old→new | Vars added/removed |
|---|---|---|---|---|---|---|
| Zero_Interface | −3,979/+5,303 | −941/+968 | 315→358 (+85/−42) | 152→160 (19/11/35) | 19→15 | +15/−3 |
| tabMobility | −1,116/+2,158 | −72/+172 | 97→138 (+46/−5) | 44→46 (4/2/2) | 19→19 | 0/0 |
| tabElectricity | −424/+3,527 | −34/+629 | 81→194 (+118/−5) | 28→44 (18/2/7) | 17→27 | +15/−3 |
| tabHeating | −504/+1,317 | 0/0 | 76→107 (+41/−10) | 27→27 (0/0/**0**) | 15→15 | 0/0 |
| tabEHub | −120/+1,169 | −2/+72 | 32→71 (+42/−3) | 7→14 (7/0/2) | 14→12 | +2/−1 |
| tabArea (base class) | NEW file, 59 lines | no Code dir | 0→2 (+2) | — | — | — |
| UI_EnergyHub | −1,212/+1,248 | −9/+49 | 70→72 (+40/−38) | 24→25 (1/0/6) | 7→5 | 0/0 |
| UI_company | −595/+465 | −22/+49 | 410→405 (+10/−15) | 53→53 (0/0/8) | 40→40 | 0/0 |
| UI_Tabs | −386/+259 | −1/+35 | 33→28 (+11/−16) | 23→24 (1/0/2) | 0→0 | +10/0 |
| UI_Battery / UI_Hydrogen | **0/0** | 0/0 | unchanged | unchanged | — | — |
| Zero_Loader | −2/+28 | −8/+14 | +1 rect | 133→133 (0/0/2) | — | 0/0 |
| AVGC_data | −3/+53 | 0/+10 | +7 param shapes | 3→3 (0/0/1: `f_setAVGC_data`) | — | +7/0 |

"Names added/removed" excludes moves; e.g. Zero_Interface has 142 path-level adds / 99 path-level removes, of which only 85/42 are genuinely new/deleted names — the rest is regrouping. Loader logic is untouched apart from §9.

## 1. Cross-repo dependency (critical for G2/G3)

The remake imports **new types from the `digital_twin_results` library** (= zero_results_UI repo, remake branch — they do NOT exist in the old results-UI baseline):

- `CustomButton` (+ inner `CustomButton.CustomButtonStyling`, `CustomButton.CustomButtonImageSelection`) — the new hand-drawn button primitive: a RoundedRectangle + Text + Image group wrapped in a Java object with `setSelected(bool,bool)` / `setVisible` / `setEnabled` / `reConfigureImageIndexes`. This replaces AnyLogic native `Control:Button`/`Control:CheckBox` everywhere in the restyle (native control count drops in Zero_Interface 19→15, tabEHub 14→12, UI_EnergyHub 7→5).
- Enums (AnyLogic option lists): `OL_UIMode` {DEFAULT, FILTER, EHUB, EHUBSELECTION, CAPACITY_SHARING_SELECTION, ADD_CUSTOMGC, REMOVE_CUSTOMGC}; `OL_MapOverlayTypes` {DEFAULT, ELECTRICITY_CONSUMPTION, PV_PRODUCTION, GRID_NEIGHBOURS, CONGESTION, ENERGY_LABEL, PARKING_TYPE, CUSTOM}; `OL_ChartTypes` (seen: PROFILES, BAR_TOTALS, LOAD_DURATION_CURVES, SANKEY, ENERGY_COSTS, CONNECTION_COSTS, CAPEX_AND_OPEX, TOTAL_COSTS, CO2); `OL_ResultsUIMode` (referenced only via the 7 map parameters below).
- **Results-UI init contract changed**: `uI_Results.f_initializeResultsUI(energy, economic)` → `f_initializeResultsUI(List<OL_ChartTypes> energy, List<OL_ChartTypes> economic, List<OL_ChartTypes> sustainability, boolean enablePublicVersion)`. The old `f_styleResultsUI`, `f_enablePublicVersion(true)` call and `getCheckbox_KPISummary()` handling are gone.
- Every embedded `UI_Results` instance (in Zero_Interface, UI_EnergyHub, UI_company ×2) now carries **7 new map parameters** — the chart-selection-menu contract: `map_chartButtonToCurrentChartType`, `map_ResultsUIModeToChartTypes`, `map_ResultsUIModeToLoadedChartTypes`, `map_resultsUIModeButtonToResultsUIMode`, `map_chartTypeToName`, `map_resultsUIModeToName`, `map_ResultsUIModeToDefaultImageIndex`. The chart selection menu itself lives in the results-UI repo; the interface only supplies chart-type lists + these maps.

## 2. Zero_Interface (main screen)

### LEVELS delta (visual contract)
- **Map-overlay button strip replaces the overlay radio button**: 8 slots `rect/image/txt_mapOverlayButton0..7` + `rect/image/txt_mapOverlayButtonOpening` inside new groups `gr_mapOverlayButtons` / `gr_mapOverlayButtonOpening`. Removed: `rb_mapOverlay` control path (old `f_initializeMapOverlayRadioButton` deleted) and the whole old legend block (`rect_legenda`, `rect_legendaBackground`, `rect_dynamicLegend`, `gr_buildings`, `gr_colorings`, legend separator lines, congested/strained gridnode polylines).
- **Layer buttons** (new `gr_layerButtons`): cable / gridAreas / filter as CustomButtons (`gr_cableButton`, `gr_gridAreasButton`, `gr_filterButton` + rect/image each). Replace native `checkbox_cables` and `cb_showFilterInterface`.
- **Filter overlay**: new `gr_filterOverlay`, `gr_closeFilterMenu`, `rect_backgroundLegendFilter`, `rect_filterModusSettingBlocker`/`...ClickBlocker`, `txt_filterOverlayBlockExplanation`; `button_clearFilters` reborn as styled RoundedRectangle (was native Control:Button). Old `rect_filterInterface` removed.
- **Scenario buttons**: 6 image slots `i_scenario1..6` (dynamic; see CODE) — replace old `gr_scenarioDescription`/`t_scenarioName`/`t_scenarioDescription`.
- **Custom-EA map placement UI**: `gr_addingCustomGCToMapButtons`, `gr_cancelAddingCustomEAToMap`, `gr_completeAddingCustomEAToMap` (+ button rects/texts) — companion of tabElectricity's custom-GC feature.
- **Additional options block**: `rect_additionalOptions`, `txt_additionalOptions`, `gr_additionalOptionsButtons`.
- **Forced-click screen restyled**: split title/message with per-part background colors (`gr_forcedClickTitleTxt`, `rect_forcedClickTitle`, `gr_ForceMapSelectionMessageText`); old single-text `gr_ForceMapSelectionText` removed.
- Simulate-year screen shrunk: `gr_simulateYearScreen` → `roundedRect_simulatedYearScreenSmall` + `gr_simulateYearBackground`. Logos group (`gr_logos`, `rect_logoBackground`) removed. New `gr_dataInfoBox` (date display). New `rect_dateAndWeatherMenu`, `rect_functionsLegend`, `im_i_iconErrorScreen`.
- Removed obsolete manual-selection / EHub-selection leftovers: `button_completeManualSelectionMode`, `gr_completeEnergyHubSelection_grayedOut`, `button_completeSelection_grayedOut`, slider click-blockers, `rect_gismap`, `rect_errorOK`.

### CODE delta (behavior contract)
- **Map click routing rewritten as a state machine**: `f_clickOnMap(clickx, clicky)` is now a single `switch(v_currentUIMode)` over OL_UIMode: ADD_CUSTOMGC → `tabElectricity.f_addCustomGCLocationSelection` / `...TransformerSelection` (two-phase: polygon then transformer); REMOVE_CUSTOMGC → `f_removeCustomGCSelection`; EHUBSELECTION & FILTER → manual filter GC select or grid-loop/neighborhood select; CAPACITY_SHARING_SELECTION → `tabEHub.f_checkGISRegion`; DEFAULT → clear filters + `f_selectGISRegion`. Replaces nested boolean flags `b_inEnergyHubMode`/`b_inEnergyHubSelectionMode` (variables deleted).
- **19 functions added**: map-overlay set (`f_initializeMapOverlayButtons` — reads `settings.activeMapOverlayTypes()`, falls back to DEFAULT+ELECTRICITY_CONSUMPTION+PV_PRODUCTION+GRID_NEIGHBOURS+CONGESTION, +PARKING_TYPE when `project_data.project_type()==RESIDENTIAL`, force-inserts DEFAULT at index 0; `f_selectMapOverlayButton(int)` — single-select across `c_mapOverlayButtons` then `f_setMapOverlay()`; `f_resetMapOverlay`); `f_initializeAdditionalOptionsButtons` (filter button visible only if `!settings.isPublicModel()` && filter options exist; cable button iff LV+MV cables loaded; gridAreas button iff `c_GISNetplanes` non-empty); `f_initializeScenarioInformation` (fills `v_infoText.scenario1..6` + shows `i_scenario1..6`; scenario1=current always; BUSINESSPARK adds future+custom, RESIDENTIAL adds custom; explicitly designed to be overridden per project); `f_refreshLegend`, `f_colorSelectedBuildings(ArrayList<GridConnection>)`; forced-click-screen setters (`f_setForcedClickScreenTitleText/MessageText/TitleBackgroundColor/MessageBackgroundColor/TextBoxes` — replace one `f_setForcedClickScreenText`); split date helpers `f_getDateStringNormal`/`f_getDateStringRapid`/`f_getTimeString` (replace `f_getDateString`); and 4 `*_OUD` parked copies of the old EHub-configuration flow (`f_startEnergyHubConfiguration_OUD` etc.) — refactor in progress, the non-OUD versions were rewritten.
- **11 removed**: scenario batch-capture harness (`f_captureAllScenarios`, `f_captureOneScenarioFaithful`, `f_collectMainInterfaceSliderValues`, `f_enableLivePlotsOnly`, `f_resetAllMainInterfaceSlidersToZero`, `f_scenarioFileTag`, `f_styleResultsUI`), `f_initializeMapOverlayRadioButton`, `f_selectEnergyHubGC`, `f_setForcedClickScreenText`, `f_getDateString`.
- **35 bodies changed** — the selection/filter/scenario core: `f_UIStartup` (now calls `f_initializeMapOverlayButtons` + `f_initializeAdditionalOptionsButtons` instead of radio-button + cable-checkbox logic), `f_applyFilter`, `f_selectBuilding/GridNode/GridLoop/Neighborhood/EnergyModel`, `f_deselectPreviousSelect`, `f_setMapOverlay` (+`_Congestion`, `_ElectricityConsumption`), `f_setScenario_Current/Future`, `f_setSelectedScenario`, `f_scenarioRadioButtonAction`, `f_initializeScenarioRadioButton`, `f_connectResultsUI` (new 4-arg `f_initializeResultsUI`, sustainability list from settings, public-version boolean), `f_startEnergyHubConfiguration`, `f_finalizeEnergyHubConfiguration`, `f_cancelEnergyHubConfiguration`, `f_styleAreas`, `f_styleGridNodes`, `f_initializeSpecialGISObjectsLegend`, `f_setSpecialGISObjectLegendItem`, `f_resetSettings`, `f_resetSpecialSlidersAndButtons`, `f_simulateYearFromMainInterface`, `f_initializePresentationOrder`, `f_setColorsBasedOn*` (3×), `f_storeResidentialScenario_Current`, `f_setResidentialScenario_Current`, `f_getDateAndTimeString`.
- `AdditionalClassCode`: removed accessors `getBuildingColorsRB()` (rb_mapOverlay is gone) and `getCb_showFilterInterface()`.

### VARIABLES delta (state)
Added 15: `v_currentUIMode` (OL_UIMode — THE central UI state), `v_activeMapOverlay` (OL_MapOverlayTypes), `c_mapOverlayButtons` (ArrayList<CustomButton>), `map_mapOverlayButtonToOverlayType`, `map_mapOverlayToImageIndex`, `map_mapOverlayTypeToName`, `v_cableButton`/`v_filterButton`/`v_gridAreasButton` (CustomButton), and 6 styling holders `v_mapOverlayButton{Default,Selected,Disabled}Styling`, `v_additionalOptionButton{Default,Selected,Disabled}Styling`. Removed 3: `b_inEnergyHubMode`, `b_inEnergyHubSelectionMode`, `rb_mapOverlay`.

## 3. The four tabs

All four extend **tabArea** (§4). Shared new pattern per tab: `c_loadedPageGroups` (ArrayList<ShapeGroup>) + `v_currentPageIndex` + `gr_pageIndicator` (`t_pageIndicator`, oval/im arrows left+right) + `f_goToPage/f_nextPage/f_previousPage/f_updatePageIndicator/f_addCustomPage` (override hook, empty by default). Page indicator hidden when ≤1 page. Page membership gated by `hasHouses = uI_Tabs.f_getActiveSliderGridConnections_houses().size()>0` and `hasCompanies = ...utilities()...>0`.

### 3a. tabMobility
- **PAGE ORDER (add-order)**: `gr_mobilitySliders_households1` → `gr_mobilitySliders_households2` (both iff hasHouses) → `gr_mobilitySliders_companies1` → `gr_mobilitySliders_companies2` (both iff hasCompanies) → custom hook. Old: households → companies (2 pages).
- **Split contract** (all 19 native controls survive, redistributed): households1 = `sl_householdPrivateEVs_pct`, `cb_householdChargingStrategyPrivateParkedCars`, V2G private-parked-cars subgroup (`cb_householdActivateV2GPrivateParkedCars`, `sl_householdEVsThatSupportV2G_pct`); households2 = `sl_householdPublicChargers_pct`, `cb_householdChargingStrategyPrivatePublicChargers`, V1G/V2G public-charger subgroups; companies1 = cars (`sl_companiesElectricCars_pct`, `sl_companiesFossilFuelCars_pct`, `sl_companiesMobilityDemandReduction_pct`, `cb_companiesSpreadChargingEVs`); companies2 = vans+trucks (electric/fossil vans, electric/fossil/hydrogen trucks). `cb_setChargingAttitude` stays top-level.
- CODE: `f_updateMobilitySliders_households`/`_companies` each split into `..._1`/`..._2` (4 new, 2 removed); `f_updateSliders_Mobility` and `f_initializeMobilityPages` bodies changed. 46 shapes added (mostly per-slider min/max label texts `txt_min/maxSlider*` — the new slider-range display styling — plus rounded panels and icons), 5 removed. Variables: none (only XY moves).

### 3b. tabElectricity (biggest functional add: custom GC creation)
- **PAGE ORDER (add-order)**: `gr_electricitySliders_households` (iff hasHouses) → `gr_electricitySliders_companies` (iff hasCompanies) → `gr_electricitySliders_collective` (always) → custom hook. Same as old; NEW: `f_addCustomGCSettingsPage()` dynamically appends exactly one of `gr_customGCSolarfarmSettings` / `gr_customGCWindfarmSettings` / `gr_customGCGridBatterySettings` at the END of `c_loadedPageGroups` when the selected GC (`zero_Interface.c_selectedGridConnections.get(0)`) is a custom solarfarm/windfarm/grid-battery, and jumps to it; deselection removes all three.
- **Custom GC feature — 18 new functions**: add buttons per type (`f_addCustomSolarfarmGC`, `f_addCustomWindfarmGC`, `f_addCustomGridBatteryGC`), two-phase map placement driven from Zero_Interface's ADD_CUSTOMGC mode (`f_addCustomGCLocationSelection` = polygon points, `f_addCustomGCTransformerSelection`), `f_createAndLinkGISObjectCustomGC`, settings update per type (`f_updateCustomGCSettings`, `...Solarfarm/Windfarm/GridBattery...`), removal (`f_removeCustomGC`, `f_removeCustomGCSelection` via REMOVE_CUSTOMGC mode, `f_deleteAllCustomGCs`), lifecycle (`f_resetCustomGCCreation`, `f_stopCustomGCCreation`), and initial-value getters `f_getInitialPVOnLandAndWindturbineValues` / `f_getInitialGridBatterySize` (replace `f_getCurrent*` — semantics shift current→initial).
- LEVELS: +118 named shapes, including **10 new native controls**: sliders `sl_customGCSolarfarmInstalledCapacity_kWpha`, `sl_customGCSolarfarmContractedCapacity_kW`, `sl_customGCWindfarmInstalledCapacity_MW`, `sl_customGCWindfarmContractedCapacity_MW`, `sl_customGCGridBatteryInstalledCapacity_MW`, `sl_customGCGridBatteryInstalledCapacity_MWh`, checkboxes `cb_customGCSolarfarmCurtailment`/`cb_customGCWindfarmCurtailment`, combo boxes `cb_customGCSolarfarmPVOrientation`/`cb_customGCGridBatteryAlgorithm`; plus CustomButton groups `button_AddCustomSolarfarmGC/WindparkGC/GridBatteryGC`, `button_DeleteCustomGC`, `button_DeleteAllCustomGCs`. **UNIT RENAME**: `sl_gridBatteries_kWh` → `sl_gridBatteries_MWh` (with txt labels).
- VARIABLES: +15 (`v_addCustomGCType`, `b_customGCPolygonCreated`, `c_customSolarfarmGCs`/`c_customWindfarmGCs`/`c_customGridBatteryGCs`, counters ×3, `c_tempSavedDotGISRegionsCustomGC`, `c_tempSavedPointCoordinatesCustomGC`, `previewGISRegionCustomGC`, `v_previousPageIndex`, and `p_initialPVOnLand_ha`/`p_initialWindTurbines_MW`/`p_initialTotalGridBatteryCapacity_MWh`); −3 (`p_currentPVOnLand_ha`, `p_currentWindTurbines_MW`, `p_currentTotalGridBatteryCapacity_MWh`).

### 3c. tabHeating — pure restyle
- **ZERO code/variable change** (Functions.java byte-identical after CR-strip). PAGE ORDER unchanged: households (iff hasHouses) → companies (iff hasCompanies) → custom hook.
- LEVELS only: +41/−10 shapes — rectangles→RoundedRectangles, min/max slider label texts (same `txt_min/maxSlider*` pattern as mobility), icon swap `i_householdGasBurner`→`i_heatingGasBrander` (`flame_*` PNGs), renamed duplicate description texts. All 15 native controls unchanged.

### 3d. tabEHub — page system retrofitted + restyle
- OLD had NO page system. NEW **PAGE ORDER**: `gr_hubSliders` only → custom hook (`f_addCustomPage` comments show the intended extension). New functions (7): `f_initializeTab_EHub`, `f_initializeEHubPages`, `f_goToPage`, `f_nextPage`, `f_previousPage`, `f_updatePageIndicator`, `f_addCustomPage`. Changed: `f_checkGISRegion`, `f_resetCapacitySharingSettings` (now keyed on Zero_Interface's `v_currentUIMode==CAPACITY_SHARING_SELECTION` instead of removed `b_inCapacitySharingSelectionMode`).
- LEVELS: +42/−3. Native buttons → CustomButton groups: `button_cancel_capacitySharging`/`button_confirm_capacitySharingContract` (Control:Button, 14→12) replaced by styled groups `button_cancelCapacitySharging`/`button_confirmCapacitySharingContract`; new `button_startEHub` (+`im_startEHubSign`), `gr_scenarioLoadingButton` (`rect_backgroundLoadScenario`, `im_loadScenarioSign`, `txt_loadScenarioButton`), `gr_energieHubButton`, `gr_ATObutton`, `gr_removeCapacitySharingContracts`, `gr_pageIndicator`, backgrounds `rect_backgroundEHubTab` etc.; old `gr_hubSliders` content preserved, old copy parked as `gr_hubSlidersOld`. Two new native buttons inside code-referenced flow: `button_createEnergyHub`, `button_loadScenario`.
- VARIABLES: +`c_loadedPageGroups`, `v_currentPageIndex`; −`b_inCapacitySharingSelectionMode`.

## 4. tabArea (NEW inventory — never documented before)

`tabArea` is the **abstract base agent type** all four tabs extend (`<ExtendsReference><ClassName>tabArea</ClassName>` in each tab's AOC — this inheritance already existed on main). It has no Code directory, no variables, no controls. The remake adds its first-ever presentation file: `Levels/Level.level.xml` (59 lines) containing exactly 2 guide lines, `max_size_tabs` (at Y=0) and `max_size_tabs1` (at Y=480), each 2600 px wide — design-time canvas rulers marking the maximum tab width/height for the remade tab layouts. Functionally inert at runtime (plain lines, PresentationFlag true). AOC delta is AnyLogic-version churn (Environment* tags replacing SceneSkybox) + an empty inherited-presentation stub. G2 spec impact: the 2600×480 box is the tab-content viewport contract; G3 impact: none.

## 5. UI_Tabs (tab bar)

- CODE: new `f_initializeUI_TabsButtons` builds 4 `CustomButton`s (electricity, heating, mobility, eHub) from rect+txt+icon triplets with shared default/disabled styling and per-tab selected styling; `f_showCorrectTab` now drives exclusive `setSelected` across the 4 buttons; `f_initializeActiveTabs` changed.
- LEVELS: ovals/lines tab look (7 Ovals, 4 Lines) removed → `rect_electricityButton`/`rect_heatingButton`/`rect_mobilityButton`/`rect_eHubButton` (RoundedRectangle) + icon images `im_UITabs{Electricity,Heating,Mobility,EHub}Icon`.
- VARIABLES: +10 (4 CustomButton refs `v_UITabs*Button`, 4 per-tab selected stylings, shared `v_UITabsButtonDefaultStyling`, `v_UITabsButtonDisabledStyling`).

## 6. UI_EnergyHub

- CODE: +`f_loadScenarioButtonAction` (toggles a new inline save/load panel: `gr_scenarioLoad` vs `gr_saveScenario` with `line_scenarioSaveLoadSelection` underline tab-switcher; errors via `zero_Interface.f_setErrorScreen` when no saved scenarios). 6 bodies changed: `f_initializeEnergyHubDashboard`, `f_initializeEnergyHubMemberNames` (member list now `gr_ehubMembers`, grew to `t_energyHubMember8/9`), `f_initializeEnergyHubResultsUI` (4-arg contract), `f_loadScenario`, `f_loadScenarioButton`, `f_styleEnergyHubResultsUI`.
- LEVELS: near-total restyle at constant shape count (70→72; 40 added / 38 removed names). Native Buttons `button_exit`/`button_reconfigureEnergyHub`/`button_cancelSaveLoadScenario` removed (7→5 native controls) → CustomButton-style `gr_buttonExit`/`gr_button_reconfigureEhub`; old triple forced save/load rectangles + click blockers gone, replaced by the compact save/load panel (`gr_saveScenario1`, `gr_scenarioLoad`, `eb_scenarioName2`, `button_saveScenario1`, `button_loadScenario2`); new `gr_dataInfoBox`, `gr_simulateYearBackground`, `rect_mapMenu`. VARIABLES: unchanged.

## 7. UI_company

- CODE (8 bodies changed, 0 add/rm): `f_setResultsUIPresets` no longer hand-places charts (old `f_setChart*_Presentation` calls commented out) — it now builds hardcoded chart-type lists (Energy: PROFILES, BAR_TOTALS, LOAD_DURATION_CURVES, SANKEY; Economic: ENERGY_COSTS, CONNECTION_COSTS, CAPEX_AND_OPEX, TOTAL_COSTS; Sustainability: CO2) marked "TEMPORARY FUNCTION TO LET ALL CURRENT PROJECTS FUNCTION STILL", calls 4-arg `f_initializeResultsUI` on **both** results instances and styles `uI_Results2` (`b_isCompanyUIResultsUI=true`, `f_styleAllCharts`). Also changed: `f_enableAllSliders`, `f_rapidRunFromCompanyUI`, `f_setPresentationOrder`, `f_setScenarioCurrent`, `f_setScenarioFuture`, `f_setSelectedGCSliders`, `f_updateUIResultsCompanyUI`.
- EMBEDDED: **second `UI_Results` instance `uI_Results2`** (package `digital_twin_results`) added — explains EmbeddedObjects +118 lines; KPI-summary-era chart-name masks removed.
- LEVELS: modest (+10/−15): removed 3-chart name header groups (`gr_chartNameLeft/Middle/Right` + rects/texts, `mask_resultsUI1/2`, `cb_showGridloadPlot`); added `button_returnToMainUI`, `cb_smartChargingCompany` (+`txt_transportSmartCharging`), `gr_dataInfoBox`, `uI_Results2_presentation`. Native control count stays 40 (−2/+2). VARIABLES: unchanged (position moves only).

## 8. Classes, settings, help texts

- **`Class.J_InfoText.java`** (−8/+9): adds 6 dynamic help-text slots `public String scenario1..scenario6` (filled at runtime by `Zero_Interface.f_initializeScenarioInformation` from `t_scenario_current`/`t_scenario_future`/`t_scenario_custom`; shown with the `i_scenario1..6` info images). No existing help-text field changed. Also drops `implements Serializable` + `serialVersionUID` (snapshot-compat break for saved model snapshots).
- **`Class.Settings.java`** (−2/+1): REMOVED `Boolean showKPISummary` (KPI-summary feature deleted end-to-end); ADDED `List<OL_ChartTypes> resultsUISelectedChartTypes_Sustainability`. Pre-existing per-project fields `resultsUISelectedChartTypes_Energy/_Economic`, `isPublicModel`, `activeMapOverlayTypes` are now actually consumed by the new button initializers (§2).
- **`Class.J_SliderSettings_Residential.java`**: field+getter+setter rename `averageNeighbourhoodBatterySize_kWh` → `..._MWh` — **unit change, numbers-sensitive**; pairs with the `sl_gridBatteries_kWh`→`_MWh` slider rename in tabElectricity. G3 must check every caller for a /1000 factor.
- `Class.DumpGoldenMaster.java` exists only in the local baseline copy (lux-refactor golden-master harness), not on the branch — not a remake deletion. All other 31 Class files byte-identical.

## 9. Loader-side (only change; loader logic otherwise untouched)

`AVGC_data` gains 7 grid-infrastructure bound parameters: `p_maxCapacityMVMVStation_kW`, `p_maxNominalPowerMVCable_kW`, `p_maxCapacityMVLVStation_kW`, `p_maxNominalPowerLVCable_kW`, `p_minCapacityMVLVStation_kW`, `p_largestWindTurbine_land_MW`, `p_largestWindTurbine_sea_MW`; `f_setAVGC_data` (+10 lines) fills them; `Zero_Loader` passes them through its embedded AVGC_data (EmbeddedObjects +21) and touches `f_createGISNodesTokens` + `f_startUpLoader_default` (−8/+14) plus one new presentation rect (`rect_defaultStartup`). These bounds plausibly cap the new custom-GC sliders — G3 should confirm consumption sites.

## 10. Icons (34 new PNGs at repo root; 27 registered in ModelResources.xml)

| Icon file(s) | UI element implied |
|---|---|
| `icon_mapoverlay_{default,electricity_use,pv,gridneighbours,congestion,energylabel,parking}.png` + `icon_mapoverlay_{black,white}.png` | the 8-slot map-overlay button strip (`image_mapOverlayButton0..7`, opening button); black/white = closed-state toggle variants |
| `cables_icon_{black,white}.png`, `gridAreas-icon_{black,white}.png`, `filter-icon_{black,white}.png` | layer buttons `gr_cableButton`/`gr_gridAreasButton`/`gr_filterButton` (black=default, white=selected, per CustomButtonImageSelection index pairs) |
| `electricity-icon_{black,white,yellow}.png`, `flame_{black,red}.png`, `car_black.png`, `car_icon_{black,white,blue}.png`, `EHub-icon_{black,teal,white}.png` | UI_Tabs tab buttons (default/selected icon colorways) + in-tab header icons (`im_electricityIcon*`, `i_heatingGasBrander`, mobility images) |
| `plus.png`, `delete-bin-icon_pink.png`, `trash.png` | custom-GC add buttons (`AddSignCustom*GC`) and delete buttons (`im_DeleteCustomGC`, `im_DeleteAllCustomGCs`) |
| `download.png`, `settings.png`, `share-2.png`, `bliksemWhite.png.png` (sic, double ext) | scenario load/save signs (`im_loadScenarioSign`), additional-options block |
| Removed from resources: `noun-electricity-3408805.png`, `noun-fire-2429630.png` (old tab icons), **`uplux-4.jar` deregistered** (file still at root) |

7 of the 34 are on disk but NOT registered in ModelResources.xml: `EHub-icon_white.png`, `bliksemWhite.png.png`, `car_black.png`, `car_icon_white.png`, `electricity-icon_white.png`, `icon_mapoverlay_white.png`, `trash.png` — either dead or dynamically referenced; G2 flag for verification.

## 11. Traps & follow-ups for G2/G3

1. **kWh→MWh** double rename (§8) — verify conversion factors; golden-master comparisons will diverge if the engine still expects kWh.
2. **J_InfoText Serializable dropped** — old saved snapshots won't deserialize.
3. `f_initializeResultsUI` 2-arg→4-arg + 7 map params: the interface remake CANNOT run against the old results-UI library; G3 sequencing must land the results-UI (digital_twin_results) contract first. `CustomButton`/`OL_UIMode`/`OL_MapOverlayTypes`/`OL_ChartTypes`/`OL_ResultsUIMode` are all owned by that repo.
4. UI_company chart presets are explicitly "TEMPORARY" hardcoded lists — expect churn; G2 should spec against `settings.resultsUISelectedChartTypes_*`, not the hardcode.
5. `*_OUD` parked functions (Zero_Interface EHub config ×4, `gr_hubSlidersOld` in tabEHub) = mid-refactor backups; do not port them.
6. KPI summary (`showKPISummary`, `getCheckbox_KPISummary`, gridload-plot checkbox, chart-name headers) removed end-to-end — drop from specs.
7. tabHeating has zero behavior delta — its TAB_SPEC inherits unchanged; only restyle applies. UI_Battery and UI_Hydrogen are byte-identical — fully inherit existing specs.
8. Page add-order guards (`hasHouses`/`hasCompanies`) mean page indices are project-dependent; specs must reference pages by group name, never index. tabElectricity custom-GC settings pages are appended/removed dynamically at the tail.
