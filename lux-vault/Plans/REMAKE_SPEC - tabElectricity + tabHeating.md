# REMAKE_SPEC — tabElectricity + tabHeating (branch `main_UI-remake`)

G2 spec extraction, 2026-07-25. Sources: remake clone `scratchpad\il-remake\_alp\Agents\{tabElectricity,tabHeating}\` (Levels/Level.level.xml, Code/Functions.java, Code/AdditionalClassCode.java, Variables.xml) + remake `Agents\Zero_Interface` for the map-click coupling; baseline = `C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\` + old-spec discipline `C:\dev\lux-refactor\docs\ui\TAB_SPEC.md`. Page order taken from `f_initializeElectricityPages` / `f_initializeHeatingPages` **add-order** and the dynamic `f_addCustomGCSettingsPage` tail — never XML document order (the XML still declares companies before households on both tabs). Delta column: NEW / INHERITED / CHANGED / REMOVED vs the old UI as documented in TAB_SPEC.md and re-verified against the old XML.

---

## tabElectricity — "Elektriciteit"

### Pagina's (in `c_loadedPageGroups`-volgorde)

| # | pagina-id | label (bron) | zichtbaar als |
|---|---|---|---|
| 1 | `gr_electricitySliders_households` | **HUIZEN** | hasHouses (`uI_Tabs.f_getActiveSliderGridConnections_houses().size() > 0`) |
| 2 | `gr_electricitySliders_companies` | **BEDRIJVEN** | hasCompanies (`...utilities().size() > 0`) |
| 3 | `gr_electricitySliders_collective` | **COLLECTIEF** | always (unconditional add) |
| — | `f_addCustomPage()` | — | empty override hook, called between static adds and indicator visibility check (INHERITED) |
| tail | exactly ONE of `gr_customGCSolarfarmSettings` (**INSTELLINGEN - ZONNEPARK**) / `gr_customGCWindfarmSettings` (**INSTELLINGEN - WINDPARK**) / `gr_customGCGridBatterySettings` (**INSTELLINGEN - BUURTBATTERIJ**) | NEW | appended at the END of `c_loadedPageGroups` by `f_addCustomGCSettingsPage()` when `zero_Interface.c_selectedGridConnections.get(0)` is in `c_customSolarfarmGCs` / `c_customWindfarmGCs` / `c_customGridBatteryGCs`; the UI jumps to it (`f_goToPage(targetPage)` after `uI_Tabs.f_setTab(ELECTRICITY)`). On deselect all three are removed and hidden; navigation falls back to the still-loaded active page, else to `v_previousPageIndex` (guarded against pointing at a removed settings page), else page 0. |

Static add-order is UNCHANGED vs old (households → companies → collective). The dynamic settings-page tail is the NEW mechanism. Page indices remain project-dependent AND selection-dependent — reference pages by group name only.

**COUNT RECONCILES: 3 static page groups + 3 dynamic settings page groups = 6 page-capable groups; `gr_trafoReinforcement` and `gr_pageIndicator` are NOT pages (never in `c_loadedPageGroups`).**

### Controls — bestaande pagina's (order = visual Y-order within page, page-relative coordinates; group XCode/YCode=0 so groups overlap at runtime exactly as before)

**HUIZEN** (`gr_electricitySliders_households`, design X=0)

| # | control | type | label (bron, sibling Text) | bereik min/max/step/def | eh | bound engine call | status | delta |
|---|---|---|---|---|---|---|---|---|
| 1 | `button_trafoReinforcement` | native Button | Trafo uitbereiding | | | opens `gr_trafoReinforcement` | _dev_ — `VisibleCode` = `false; // DOESNT WORK PROPERLY` | INHERITED (still dead) |
| 2 | `sl_householdRooftopPV_pct` | native Slider | Huizen met PV | 0/100/1/0 | % | `f_setPVSystemHouses(active houses, v)`; also re-fires `f_setHouseholdBatteries` (PV→battery coupling INHERITED); NEW extra: if `v_activeMapOverlay == PV_PRODUCTION` → `zero_Interface.f_setMapOverlay_PVProduction()` | live | CHANGED (label was "Aandeel huizen met PV"; map-overlay recolor added) |
| 3 | `sl_householdBatteries_pct` | native Slider | Welke een batterij hebben | 0/100/**1**/0 | % | `f_setHouseholdBatteries(v, active houses)` | live | CHANGED (step was 5, now 1) |
| 4 | `cb_householdCurtailment` | native CheckBox | Curtailment opwek (sibling Text, LabelText empty) | | | `f_setCurtailment(sel, active houses)` | live | CHANGED (position: checkbox now right-aligned x=360; was x=302) |
| 5 | `sl_householdElectricCooking_pct` | native Slider | Huizen met elektrisch koken | 0/100/**1**/0 | % | `f_setElectricCooking(active houses, v)` | live | CHANGED (label was "Aandeel die elektrisch koken"; step was 2, now 1) |
| 6 | `sl_householdElectricityDemandIncrease_pct` | native Slider | Groei elektriciteitsverbruik | -50/50/1/0 | % | `f_setDemandIncrease(ALL Houses via findAll, v)` — writer scope ALL, reader scope ACTIVE (INHERITED wart) | live | CHANGED (label was "Groei in elektr. consumptie") |

**BEDRIJVEN** (`gr_electricitySliders_companies`, design X=430 — was 400)

| # | control | type | label (bron) | bereik | eh | bound engine call | status | delta |
|---|---|---|---|---|---|---|---|---|
| 1 | `sl_companiesElectricityDemandReduction_pct` | native Slider | Besparing elektriciteitsverbruik | -50/50/1/0 | % | `f_setDemandReduction(ALL UtilityConnections via findAll, v)` (ALL-scope INHERITED) | live | CHANGED (label was "Besparing verbruik") |
| 2 | `sl_companiesRooftopPV_pct` | native Slider | Bedrijven met PV op dak | 0/100/1/0 | % | `f_setPVSystemCompanies(active utilities, v, slider)` — slider object passed for write-back snapping (INHERITED); NEW extra: PV_PRODUCTION overlay recolor via `f_setMapOverlay()` | live | CHANGED (label was "Zon op dak bedrijven") |
| 3 | `cb_companiesCurtailment` | native CheckBox | Curtailment opwek | | | `f_setCurtailment(sel, active utilities)` | live | INHERITED |

**COLLECTIEF** (`gr_electricitySliders_collective`, design X=860) — now two sections: "Regionaal niveau" (sliders) and NEW "Lokaal niveau - Individuele assets toevoegen" (custom-GC buttons)

| # | control | type | label (bron) | bereik | eh | bound engine call | status | delta |
|---|---|---|---|---|---|---|---|---|
| 1 | `sl_largeScalePV_ha` | native Slider | Zon op land | runtime `setRange(min, min+50)` where min = `p_initialPVOnLand_ha` + custom-solarfarm ha; step 0.1; def 0 | ha | `f_setPVOnLand(v − p_initialPVOnLand_ha − customPV_ha, default slider PVfarm GCs)` — slider shows ABSOLUTE total, engine gets the movable-slider DELTA | live (still throws `IllegalStateException` if no PVFarmSliderGC — INHERITED) | CHANGED (old runtime hack `setRange(0,1000)` GONE; declared XML min/max removed; value semantics now initial+custom-offset absolute) |
| 2 | `sl_largeScaleWind_MW` | native Slider | Wind op land | runtime `setRange(min, min+20)` where min = `p_initialWindTurbines_MW` + custom-wind MW; step 0.1; def 0 | MW | `f_setWindTurbines(v − p_initialWindTurbines_MW − customWind_MW, default slider windfarm GCs)` | live (throws if no sliderWindFarmGC — INHERITED) | CHANGED (was `setRange(0,1000)`; headroom +10→+20) |
| 3 | `sl_gridBatteries_MWh` | native Slider | Buurtbatterij capaciteit | runtime `setRange(min, min+20)` where min = `p_initialTotalGridBatteryCapacity_MWh` + custom-battery MWh; step 0.1; def 0 | MWh | ActionCode computes `(v − customMWh − initialMWh)*1000` kWh and calls `f_setGridBatteries(kWh, slider GCGridBatteries)` | live (`f_setGridBatteries` throws if a GCGridBattery has no `p_batteryAsset` — INHERITED) | **RENAMED+CHANGED**: was `sl_gridBatteries_kWh` "Trafo batterij capaciteit" 0/1000/10/0 kWh showing AVERAGE battery size; now TOTAL capacity in MWh. Readout `getValue() + " MWh"` (was `getIntValue() + " kWh"`). Pairs with `J_SliderSettings_Residential.averageNeighbourhoodBatterySize_kWh→_MWh` — G3 numbers-sensitive |
| 4 | `cb_gridCurtailment` | native CheckBox | Curtailment opwek | | | `f_setCurtailment(sel, f_getAllSliderGridConnections_production())` (ALL-production scope INHERITED) | live | INHERITED |
| 5 | `button_AddCustomSolarfarmGC` | composite group (RoundedRect `rect_AddCustomSolarfarmGC` + Text `txt_AddCustomSolarfarmGC` + plus-icon subgroup `AddSignCustomSolarfarmGC`) | Zonnepark | | | group OnClick: `v_currentUIMode = ADD_CUSTOMGC`; `v_addCustomGCType = PHOTOVOLTAIC`; forced-click screen "ENERGIEASSETS TOEVOEGEN" / "Teken je locatie op de kaart. Kies nog minimaal 3 hoekpunten." | live; visible iff `v_currentUIMode != EHUB` | NEW |
| 6 | `button_DeleteCustomGC` | composite group (rect+text `Verwijderen...`+ bin icon) | Verwijderen... | | | `v_currentUIMode = REMOVE_CUSTOMGC`; forced-click "ENERGIEASSETS VERWIJDEREN" / "Kies een energieasset op de kaart" | live; visible iff `v_currentUIMode != EHUB` && any custom GC exists | NEW |
| 7 | `button_AddCustomWindparkGC` | composite group | Windpark | | | `ADD_CUSTOMGC` + `v_addCustomGCType = WINDMILL`; message "Kies een locatie op de kaart" | live; visible iff mode != EHUB | NEW |
| 8 | `button_DeleteAllCustomGCs` | composite group | Verwijder alles | | | `f_deleteAllCustomGCs()` | live; visible iff mode != EHUB && any custom GC exists | NEW |
| 9 | `button_AddCustomGridBatteryGC` | composite group | Buurtbatterij | | | `ADD_CUSTOMGC` + `v_addCustomGCType = STORAGE_ELECTRIC`; "Kies een locatie op de kaart" | live; visible iff mode != EHUB | NEW |

NOTE: rows 5–9 are **plain ShapeGroups with group-level OnClickCode**, NOT `digital_twin_results.CustomButton` Java objects — tabElectricity's Variables.xml holds zero CustomButton refs (unlike Zero_Interface/UI_Tabs). Row order above is Y-then-X: add buttons column at x=75 (y=345/380/415), delete column at x=325 (y=345/380).

**`gr_trafoReinforcement`** (X=2860, opener dead): 4 native controls `sl_trafoReinforcement` (0/1000/50/0, no ActionCode — inert), `t_confirmTrafoReinforcement` "Voer netuitbreiding uit", `t_resetTrafoReinforcement` "Reset trafostations", `t_closeTrafoReinforcement` — all INHERITED dead scaffolding, still not in `c_loadedPageGroups`, still unreachable. Do not rebuild (same recommendation as old spec).

### Controls — NEW dynamic settings pages (the 10 new native controls)

All three pages share the pattern: title text, "Naam: <GIS annotation>" TextCode line, sliders with runtime `setRange` from `f_updateCustomGC*Settings()`, min/max endpoint label texts. All controls operate on `zero_Interface.c_selectedGridConnections.get(0)` via **inline ActionCode direct engine writes** (asset `setCapacityElectric_kW` / `setStorageCapacity_kWh`, `v_liveConnectionMetaData.setCapacities_kW`, `f_set/removeExternalAssetManagement`) + `f_setScenarioToCustom()` + `f_resetSettings()` — there is no `f_set*` wrapper for these; the paired reader is the page's updater function.

**INSTELLINGEN - ZONNEPARK** (`gr_customGCSolarfarmSettings`, X=1290; updater `f_updateCustomGCSolarfarmSettings`)

| # | control | type | label (bron) | bereik (runtime) | eh | writes | status | delta |
|---|---|---|---|---|---|---|---|---|
| 1 | `sl_customGCSolarfarmInstalledCapacity_kWpha` | native Slider | Vermogen per hectare | `(int)(0.8×p_avgSolarFieldPower_kWppha)` .. `(int)(1.2×…)`; step 10; def 0 | kW/ha | PV asset capacity = v × area_ha; re-clamps + maxes the contracted slider (`ceil(kW/10)*10`); readout `round(v*10)/10 + " kW/ha"`; read-only rows below show "Totaal oppervlak" (ha) and "Geïnstalleerd vermogen" (kW) | live | NEW |
| 2 | `cb_customGCSolarfarmPVOrientation` | native ComboBox | Oriëntatie | items: `Zuid (15°)` \| `Oost/West (35°)` (non-editable) | | `Zuid (15°)` → `pp_PVProduction35DegSouth_fr` + `OL_PVOrientation.SOUTH`; `Oost/West (35°)` → `pp_PVProduction15DegEastWest_fr` + `EASTWEST` — asset is removed and recreated with the new profile | live | NEW |
| 3 | `cb_customGCSolarfarmCurtailment` | native CheckBox | Curtailment opwek | | | add/remove `J_CurtailManagementContractCapacity` | live | NEW |
| 4 | `sl_customGCSolarfarmContractedCapacity_kW` | native Slider | Gecontracteerd vermogen | 0 .. `ceil(installed_kW/10)*10`; step 10; def 0 | kW | `setCapacities_kW(0, v, physical)` (feed-in contract) | live; **VisibleCode = `cb_customGCSolarfarmCurtailment.isSelected()`** | NEW |

**INSTELLINGEN - WINDPARK** (`gr_customGCWindfarmSettings`, X=1720; updater `f_updateCustomGCWindfarmSettings`)

| # | control | type | label (bron) | bereik (runtime) | eh | writes | status | delta |
|---|---|---|---|---|---|---|---|---|
| 1 | `sl_customGCWindfarmInstalledCapacity_MW` | native Slider | Geïnstalleerd vermogen | 0.1 .. `avgc_data.p_largestWindTurbine_land_MW` (NEW loader param, §9 of interface delta); step 0.1; def 0 | MW | wind asset capacity v×1000 kW + caps; re-clamps contracted slider (0..v+1E-10 float-error pad) | live | NEW |
| 2 | `cb_customGCWindfarmCurtailment` | native CheckBox | Curtailment opwek | | | add/remove `J_CurtailManagementContractCapacity` | live | NEW |
| 3 | `sl_customGCWindfarmContractedCapacity_MW` | native Slider | Gecontracteerd vermogen | 0 .. installed_MW + 1E-10; step 0.1; def 0 | MW | `setCapacities_kW(0, v*1000, physical)` | live; **visible iff curtailment checked** | NEW |

**INSTELLINGEN - BUURTBATTERIJ** (`gr_customGCGridBatterySettings`, X=2150; updater `f_updateCustomGCGridBatterySettings`)

| # | control | type | label (bron) | bereik (runtime) | eh | writes | status | delta |
|---|---|---|---|---|---|---|---|---|
| 1 | `sl_customGCGridBatteryInstalledCapacity_MWh` | native Slider | Opslagcapaciteit | 0.2 .. 20; step 0.1; def 0 (0.2 floor "to prevent bugs in charge capacity slider") | MWh | storage capacity v×1000 kWh; re-clamps the MW slider (min `0.2/ratio/2`, max `v/p_avgRatioBatteryCapacity_v_Power + 1E-10`); readout `roundToDecimal(v,1) + " MWh"` | live | NEW |
| 2 | `sl_customGCGridBatteryInstalledCapacity_MW` | native Slider | (Ont)laad vermogen | `minMWh/ratio/2` .. `MWh/ratio + 1E-10`; step 0.05; def 0 | MW | `setCapacityElectric_kW(v*1000)` + caps | live | NEW |
| 3 | `cb_customGCGridBatteryAlgorithm` | native ComboBox | Sturing | items: `Zelfverbruik` \| `Peak shaving` \| `Prijssturing` (non-editable) | | `Zelfverbruik` → `J_BatteryManagementSelfConsumptionGridNode`; `Peak shaving` → `J_BatteryManagementPeakShaving` with `setTarget(p_parentNodeElectric)`; `Prijssturing` → `J_BatteryManagementPrice` | live | NEW |

**COUNT RECONCILES: 27 native `<Control>` elements = households 6 + companies 3 + collective 4 + trafoReinforcement 4 (dead) + solarfarm 4 + windfarm 3 + gridbattery 3. Old 17 + 10 NEW (6 sliders, 2 checkboxes, 2 comboboxes) − 0 removed (sl_gridBatteries_kWh→_MWh is a rename, not a removal). Matches G1 "17→27, 10 new controls".**

### The 16-net-new functions (18 added − 2 removed), 28→44

**COUNT RECONCILES: old Functions.java 28 ALCODESTART blocks, new 44; comm-diff = +18/−2; body-hash diff on the 26 common = 8 changed (G1's "28→44 (18/2/7)" undercounts by one: it missed the comment-only edit to `f_setPVOnLand` — see Changed bodies below and Verification).**

Added (18), grouped by role:

| Function | Role |
|---|---|
| `f_addCustomSolarfarmGC(GridNode)` | creates `GCEnergyProduction` via `f_createGridConnectionDuringRuntime`, GIS polygon → area_ha → installed kW = ha × `p_avgSolarFieldPower_kWppha`, SOUTH orientation, `pp_PVProduction35DegSouth_fr`, annotation "Zonnepark N", then immediately `f_selectBuilding` (opens the settings page) |
| `f_addCustomWindfarmGC(GridNode)` | default 1000 kW WINDMILL asset, circular GIS region (1000 m²), annotation "Windpark N" |
| `f_addCustomGridBatteryGC(GridNode)` | `GCGridBattery`, default 1000 kW / ratio-derived kWh, `J_BatteryManagementSelfConsumptionGridNode`, square GIS region (400 m²), annotation "Buurtbatterij N" |
| `f_createAndLinkGISObjectCustomGC(gc,id,type,fill,line)` | shared GIS-object factory (polygon for solar from drawn vertices; circle wind; square battery), styling via `zero_Interface.f_styleAreas` |
| `f_addCustomGCLocationSelection(x,y)` | PHASE 1 map clicks: collects vertices + red dot markers; wind/battery need 1 click then straight to phase 2; solar needs ≥3 vertices, live preview polygon, Dutch progress messages ("Kies nog minimaal N hoekpunt(en)", "Klik op 'Voltooien' om te bevestigen") |
| `f_addCustomGCTransformerSelection(x,y)` | PHASE 2: click a visible GridNode region → dispatch to the three `f_addCustom*GC` above → `f_stopCustomGCCreation` |
| `f_removeCustomGCSelection(x,y)` | REMOVE_CUSTOMGC map click: deletes only custom GCs; any other click cancels the mode |
| `f_removeCustomGC(gc)` | deactivate, remove assets + GIS object + population/collection entries, prune `c_modelActiveSpecialGISObjects` if last of type, refresh sliders/legend, `f_clearSelectionAndSelectEnergyModel` |
| `f_deleteAllCustomGCs()` | drains the three custom collections via `f_removeCustomGC` |
| `f_resetCustomGCCreation()` | clears dot markers, preview polygon, vertex list |
| `f_stopCustomGCCreation()` | `f_resetCustomGCCreation` + resets `b_customGCPolygonCreated`, `v_addCustomGCType`, `v_currentUIMode=DEFAULT`, hides forced-click screen |
| `f_addCustomGCSettingsPage()` | the dynamic page tail described under Pagina's (also re-derives page-indicator visibility) |
| `f_updateCustomGCSettings()` | selection-transition detector called from `Zero_Interface.f_selectBuilding` (line 356) and `f_deselectPreviousSelect` (line 415); triggers `f_addCustomGCSettingsPage` only on enter/leave of a custom-GC selection |
| `f_updateCustomGCSolarfarmSettings()` / `f_updateCustomGCWindfarmSettings()` / `f_updateCustomGCGridBatterySettings()` | per-page reader/updater (range + value + combo/checkbox state from the selected GC) — also dispatched from `f_updateSliders_Electricity` when the page is loaded |
| `f_getInitialPVOnLandAndWindturbineValues()` | RENAME of removed `f_getCurrentPVOnLandAndWindturbineValues`; now also EXCLUDES custom solar/wind GCs from the "initial" baseline |
| `f_getInitialGridBatterySize()` | RENAME of removed `f_getCurrentGridBatterySize`; sums TOTAL MWh (was average kWh), excludes custom battery GCs |

Removed (2): `f_getCurrentPVOnLandAndWindturbineValues`, `f_getCurrentGridBatterySize` (both renamed current→initial with semantics shift, see above).

Changed bodies (8): `f_setPVOnLand` (comment-only: TODO about multiple solar fields replaced by "Single solarfarm at GridNode T0" — no behavioural change), `f_initializeTab_Electricity` (calls the renamed initial-getters), `f_initializeElectricityPages` (unconditional `f_goToPage(0)` — old guarded on non-empty), `f_goToPage` (records `v_previousPageIndex`), `f_updateSliders_Electricity` (dispatches the 3 settings pages before the custom-else that still throws "Forgot to override the update custom electricity sliders functionality" — INHERITED landmine), `f_updateElectricitySliders_households` (whitespace only), `f_updateElectricitySliders_collective` (the min=initial+custom re-ranging shown in the COLLECTIEF table; the `setRange(0,1000)` AnyLogic-bug hack is gone), `f_setWindTurbines` (comment-only change).

### Cross-agent coupling (map placement flow)

`Zero_Interface.f_clickOnMap` routes `ADD_CUSTOMGC` clicks to `f_addCustomGCLocationSelection` until `b_customGCPolygonCreated`, then to `f_addCustomGCTransformerSelection`; `REMOVE_CUSTOMGC` → `f_removeCustomGCSelection`. The "Voltooien" button (`gr_completeAddingCustomEAToMap` in Zero_Interface, visible iff ≥3 vertices && !polygonCreated) validates self-intersection (`GISUtil.arePolygonEdgesSelfIntersecting`; on failure resets with message "De getekende lijnen mogen elkaar niet snijden! Begin opnieuw.") and sets `b_customGCPolygonCreated = true` + "Kies een trafo op de kaart". Cancel path: `gr_cancelAddingCustomEAToMap` (Zero_Interface) → `f_stopCustomGCCreation`.

### Variables

**COUNT RECONCILES: 18 variables new vs 6 old = +15/−3, matching G1.** Added: `v_addCustomGCType` (OL_EnergyAssetType), `b_customGCPolygonCreated`, `v_customSolarfarmGCCounter`/`v_customWindfarmGCCounter`/`v_customGridBatteryGCCounter`, `c_customSolarfarmGCs`/`c_customWindfarmGCs`/`c_customGridBatteryGCs`, `c_tempSavedPointCoordinatesCustomGC`, `c_tempSavedDotGISRegionsCustomGC`, `previewGISRegionCustomGC`, `v_previousPageIndex`, `p_initialPVOnLand_ha`, `p_initialWindTurbines_MW`, `p_initialTotalGridBatteryCapacity_MWh`. Removed: `p_currentPVOnLand_ha`, `p_currentWindTurbines_MW`, `p_currentTotalGridBatteryCapacity_MWh`.

AdditionalClassCode: accessors extended with page-navigation getters (`getGroupPageIndicator`, `getLoadedPages`, `getCurrentPageIndex`) plus per-slider getters incl. `getSliderGridBatteries()` → `sl_gridBatteries_MWh`.

### Restyle notes (shared with all tabs)

- Every surviving slider gained min/max endpoint label Texts (`txt_min/maxSlider*` with `getMin()`/`getMax()` TextCode; households wrap in `roundToInt`, collective show raw, demand-increase adds `" %"`). Value readouts moved from x=245 to x=380.
- Page headers are now in-page caps Texts (`HUIZEN`/`BEDRIJVEN`/`COLLECTIEF`) with an icon image at (20,25).
- `gr_pageIndicator` moved: now design (200,−20) **with XCode=200/YCode=−20 set** (the old "no XCode" trap is gone — it renders above the page area). Prev/next are now handled by two `Oval` shapes (`oval` → `f_previousPage()`, `oval1` → `f_nextPage()`); `arrowRightResidential1` (Image) ALSO carries `f_nextPage()` but `arrowLeftResidential` has NO OnClickCode anymore — left/right click wiring is asymmetric (left = oval only, right = oval + image).
- Info icons (Image `i_*` → `zero_Interface.f_setInfoText(...)`) survive with the same `v_infoText` keys as old: householdRooftopPV, householdBatteries, curtailment (×3), householdElectricCooking, householdElectricityConsumptionGrowth, companyRooftopPV, electricityDemandReduction, landPV, landWind, gridBattery_residential. No info icons on the three new settings pages.
- **COUNT RECONCILES: 194 named shapes new vs 81 old** (name-set diff: +116/−3 — removed `rect_electricityDemandSlidersHouseholds`, `sl_gridBatteries_kWh`, `txt_gridBatteries_kWh`; G1's +118/−5 counted per-path, see Onzekerheden).

---

## tabHeating — "Warmte" (pure restyle — CONFIRMED)

**Code identity verified**: `Functions.java`, `AdditionalClassCode.java` and `Variables.xml` are byte-identical to the old baseline after CR-strip (diff exit 0). 27 functions, 0 added/removed/changed. Page add-order unchanged: `gr_heatingSliders_households` (iff hasHouses) → `gr_heatingSliders_companies` (iff hasCompanies) → `f_addCustomPage()` hook. All old TAB_SPEC behavioural valkuilen (E-boiler stub, Custom display-only revert, district-heating checkboxes forgetting the hybrid slider, airco /100 rescale, ALL-vs-ACTIVE setter scopes) carry over verbatim.

### Controls — 15 native, all INHERITED (identical id/type/min/max/step/default), presentation-only deltas noted

**HUIZEN** (`gr_heatingSliders_households`) — visual order unchanged:

| # | control | type | label (bron) | bereik | status | presentational delta |
|---|---|---|---|---|---|---|
| 1 | `sl_householdGasBurner_pct` | Slider | Gas brander | 0/100/1/**100** | live | readout Text renamed `t_householdGasBurner_pct`→`txt_heatingGasBrander_pct`; info icon `i_householdGasBurner`→`i_heatingGasBrander` (see BUG below) |
| 2 | `sl_householdHybridHeatpump_pct` | Slider | Hybride warmtepomp | 0/100/1/0 | live | readout keeps old `t_` prefix wart (`t_householdHybridHeatPump_pct`) |
| 3 | `sl_householdElectricHeatPump_pct` | Slider | Elektrische warmtepomp | 0/100/1/0 | live | — |
| 4 | `cb_householdHTDistrictHeating` | CheckBox | HT-Warmtenet | | live | **caption source moved**: old = own `LabelText`; new = LabelText EMPTY, caption is a sibling Text at (20,227) misnamed `txt_householdElectricHeatPumpDescription1`; checkbox moved x=20→x=360 |
| 5 | `cb_householdLTDistrictHeating` | CheckBox | *(geen caption — zie BUG)* | | live | LabelText emptied AND **no replacement Text exists** — the LT checkbox is caption-less in the remake |
| 6 | `sl_householdAirco_pct` | Slider | Huizen met Airco | 0/100/**5**/0 | live | only step-5 slider (INHERITED) |
| 7 | `sl_householdHeatDemandReduction_pct` | Slider | Huizen met betere isolatie | 0/100/1/0 | live | description/readout Texts renamed with `1` suffix |
| 8 | `sl_householdRooftopPT_pct` | Slider | Huizen met PT | 0/100/1/0 | live | idem |

**BEDRIJVEN** (`gr_heatingSliders_companies`) — visual order unchanged:

| # | control | type | label (bron) | bereik | status | presentational delta |
|---|---|---|---|---|---|---|
| 1 | `sl_companiesHeatDemandReduction_pct` | Slider | Besparing warmte | -50/50/1/0 | live | — |
| 2 | `sl_companiesGasBurner_pct` | Slider | HR ketel aardgas | 0/100/1/0 | live | inconsistent Dutch vs households "Gas brander" INHERITED |
| 3 | `sl_companiesHybridHeatPump_pct` | Slider | Hybride warmtepomp | 0/100/1/0 | live | uppercase-P id wart INHERITED |
| 4 | `sl_companiesElectricHeatPump_pct` | Slider | Elektrische warmtepomp | 0/100/1/0 | live | — |
| 5 | `sl_companiesDistrictHeating_pct` | Slider | Warmtenet | 0/100/1/0 | live | — |
| 6 | `sl_companiesEBoiler_pct` | Slider | E-boiler | 0/100/1/0 | source-stub (visible-iff-enabled, INHERITED) | **readout bug PRESERVED**: `txt_companiesEBoiler_pct` TextCode still reads `sl_companiesDistrictHeating_pct.getIntValue() + "%"` |
| 7 | `sl_companiesCustom_pct` | Slider | Custom systeem | 0/100/1/0 | display-only (reverts; dead un-thrown RuntimeException INHERITED) | — |

**COUNT RECONCILES: 15 `<Control>` elements (13 Slider + 2 CheckBox, 0 Button/ComboBox) in both old and new file — identical name set. Matches G1 "15→15, 0 code change".**

### Restyle deltas (LEVELS only, +41/−10 names; 76→107 named shapes — both COUNT RECONCILE with G1)

- Removed (10): flat page rects `rect_heatDemandSliders1`, `rect_heatDeandSlidersResidentialArea` (sic) → replaced by RoundedRectangles `rect_heatingSliders_companies` / `rect_heatingSliders_households`; icon `i_householdGasBurner` → `i_heatingGasBrander` (flame PNGs); 7 Texts renamed (readouts/descriptions with `1` suffix, `txt_heatingGasBrander_pct`).
- Added (41): the 2 RoundedRectangles, 26 min/max endpoint Texts — ALL misnamed `txt_min/maxSliderHouseholdRooftopPV_pct{,1..12}` even on the companies page (copy-paste naming; match by TextCode, not name) — 2 header icon Images (both named `im_electricityIconElectricityDemandSlidersHousesholds*`, another copy-paste), `i_heatingGasBrander`, the HT caption Text, renamed description/readout Texts, and page-indicator Ovals `oval`/`oval1`.
- Headers 'Huizen'/'Bedrijven' → caps 'HUIZEN'/'BEDRIJVEN' (+50,27 with icon).
- Row pitch stretched 30px → ~53px; companies group design X 400→430; checkboxes right-aligned at x=360; readouts at x=380 (`getIntValue() + "%"` unchanged); pages now extend to y≈445 (within the tabArea 2600×480 viewport contract).
- `gr_pageIndicator` (185,20)→(200,−20) with XCode/YCode set; same oval/arrow wiring asymmetry as tabElectricity (left arrow Image lost its `f_previousPage()` OnClickCode; ovals carry the clicks).
- Info icons: same 15 icons and keys as old **except one NEW BUG** (below). The two inherited wrong-key icons stay wrong: `i_householdLTDistrictHeating` → `v_infoText.householdElectricHeatpump` (should presumably be a LT key) in old AND new.

### Bugs introduced by the restyle (flag to owner; bug-compatible port per faithfulness rule)

1. **LT-Warmtenet caption lost**: `cb_householdLTDistrictHeating` had LabelText "LT-Warmtenet" in old; new LabelText is empty and no sibling Text carries the string — grep over the new Level.level.xml finds "HT-Warmtenet" (1×) and companies "Warmtenet" only. The LT checkbox renders without any label.
2. **Gas-burner info icon shows the wrong help text**: new `i_heatingGasBrander` OnClick uses `zero_Interface.v_infoText.householdRooftopPV`; the old `i_householdGasBurner` used `v_infoText.householdGasBoiler`. Regression, not inherited.
3. (Inherited, unchanged, listed for completeness): E-boiler readout tracks Warmtenet; LT info icon uses the electric-heat-pump key; HT caption Text is misnamed `txt_householdElectricHeatPumpDescription1`.

---

## Onzekerheden

1. **Shape add/remove counts vs G1**: G1 reports tabElectricity +118/−5 and I measure +116/−3 by name-set diff (same 81→194 and 76→107 totals, which reconcile exactly). The gap is the `sl_gridBatteries_kWh`→`_MWh` + `txt_gridBatteries_kWh`→`_MWh` renames, which a per-path diff counts on both sides. Not re-derived; totals are the authoritative check.
2. **Duplicate delete-button handler with diverging styling**: `button_DeleteCustomGC` carries OnClickCode on BOTH the outer Group (caption "ENERGIEASSETS VERWIJDEREN", teal) and the inner `rect_DeleteCustomGC` ("Energieassets verwijderen", white/black). Which handler fires (or both) depends on AnyLogic hit-testing order — not verified at runtime. A port should pick one; flag which styling is intended.
3. **PV-orientation label/profile degree mismatch**: `Zuid (15°)` maps to `pp_PVProduction35DegSouth_fr` and `Oost/West (35°)` maps to `pp_PVProduction15DegEastWest_fr`. Writer and reader (`f_updateCustomGCSolarfarmSettings`) are internally consistent, so behaviour round-trips, but the degree numbers in the Dutch labels contradict the profile names. Could be intentional relabeling of the underlying profiles or a swap bug — owner decision needed before G3 copies the strings.
4. **Throw-behind-visibility**: the delete buttons' else-branch `throw new RuntimeException("There is no custom energy asset loaded in.")` is unreachable while VisibleCode gates on non-empty collections — kept as dead code in the spec, but if a port drops the visibility gate the throw becomes reachable.
5. **`txt_customGCSolarfarmTotalSolarfarmArea_ha` / `txt_customGC*Name` TextCodes** were read truncated (long one-line expressions); the visible pattern (guarded `c_selectedGridConnections.isEmpty() ? "" : ...` area/name rendering) is captured but the full expressions were not transcribed verbatim.
6. **Left-arrow dead image**: I read `arrowLeftResidential` as having no OnClickCode in both remade tabs (click carried by the underlying Oval). If the Oval z-order sits below the Image at runtime, the left-arrow hotspot could be partially dead — not runtime-verified.
7. **Info-icon image filenames** (`files=[]` in my extraction) come from embedded resources/class icons rather than `<FileName>` children; per-icon PNG identity (e.g. which `flame_*` variant `i_heatingGasBrander` uses) was not resolved.
8. **G1 headline "16 new functions"** in the marathon brief vs the actual +18/−2 = net +16: reconciled — 18 added minus the 2 current→initial renames.

---

## Verification (G2 independent verifier, 2026-07-25)

Re-derived from source by a reader independent of the writer (remake `scratchpad\il-remake\_alp\Agents\{tabElectricity,tabHeating,Zero_Interface}`; baseline `C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\Agents`). Note: `scratchpad\ru-remake\_alp` contains the Chart*/UI_Results agents only — it has no tabElectricity/tabHeating and played no role in this slice.

**Counts reconciled (10/11 exact, 1 corrected):**

| Claim | Spec | Re-derived | Verdict |
|---|---|---|---|
| tabElectricity `<Control>` old→new | 17→27 | 17→27 | OK |
| tabHeating `<Control>` old→new | 15→15 (13 Slider + 2 CheckBox) | 15→15 (13 sl_/2 cb_) | OK |
| tabElectricity functions (ALCODESTART) | 28→44, +18/−2 | 28→44; added/removed name sets match the spec's lists verbatim | OK |
| Changed bodies among 26 common | ~~7~~ | **8** (md5 of ALCODESTART..ALCODEEND bodies, CR-stripped) | **FIXED** — `f_setPVOnLand` comment-only change was missed by writer AND by G1's "(18/2/7)" |
| tabHeating functions | 27, byte-identical | 27=27; Functions.java, AdditionalClassCode.java, Variables.xml md5-identical after CR-strip | OK |
| tabElectricity variables | 6→18, +15/−3 | 6→18; all 15 added + 3 removed names match verbatim | OK |
| tabElectricity named shapes | 81→194, +116/−3 | 81→194 (Name-bearing elements excl. Font, incl. Controls); diff +116/−3; removed = `rect_electricityDemandSlidersHouseholds`, `sl_gridBatteries_kWh`, `txt_gridBatteries_kWh` | OK |
| tabHeating named shapes | 76→107, +41/−10 | 76→107, +41/−10 | OK |
| Page groups (electricity) | 3 static + 3 dynamic | confirmed from `f_initializeElectricityPages` (households iff hasHouses → companies iff hasCompanies → collective unconditional → `f_addCustomPage()` → indicator → **unconditional** `f_goToPage(0)`) + the 3 `gr_customGC*Settings` in `f_addCustomGCSettingsPage`; `gr_trafoReinforcement` never enters `c_loadedPageGroups` (0 occurrences in Functions.java) | OK |
| Page order (heating) | households → companies → hook | confirmed; heating keeps the old `!isEmpty()` guard before `f_goToPage(0)` | OK |
| Net-new functions headline | +16 net (18−2) | 18 added − 2 removed = 16 | OK |

**Spot-checks (12 control rows, end to end — id exists, label verbatim in XML, bound call real, range/step/default, status):** `sl_householdRooftopPV_pct` (0/100/1/0, `f_setPVSystemHouses` + PV_PRODUCTION overlay recolor, label "Huizen met PV"), `sl_householdBatteries_pct` (step 1 confirmed), `sl_householdElectricCooking_pct` (step 1), `sl_householdElectricityDemandIncrease_pct` (−50/50/1/0, `findAll(...Houses)` ALL-scope), `sl_gridBatteries_MWh` (step 0.1, ActionCode subtracts custom-battery MWh + initial before `f_setGridBatteries(kWh, ...)`), `cb_gridCurtailment` (`f_getAllSliderGridConnections_production()`), `sl_customGCSolarfarmContractedCapacity_kW` (step 10, `setCapacities_kW(0, v, physical)`, VisibleCode `cb_customGCSolarfarmCurtailment.isSelected()`), `sl_customGCWindfarmInstalledCapacity_MW` (step 0.1, re-clamps contracted slider to `v + 1E-10`), `cb_customGCGridBatteryAlgorithm` (Zelfverbruik/Peak shaving/Prijssturing switch), `sl_householdGasBurner_pct` (default **100**, unchecks both DH boxes), `sl_householdAirco_pct` (step **5**, `/100.0` rescale), `sl_companiesEBoiler_pct` (traceln stub, visible-iff-enabled). All 12 match the spec rows exactly.

**Slice-specific hazards re-verified:** (a) new-function bindings — all 18 added function names exist as ALCODESTART blocks; cross-agent call sites confirmed at Zero_Interface Functions.java lines 356 (`f_selectBuilding`) and 415 (`f_deselectPreviousSelect`) → `f_updateCustomGCSettings`, and 3106/3108/3113 (`f_clickOnMap`) → location/transformer/remove selection, exactly as the spec states; the three `gr_customGC*Settings` groups referenced by `f_addCustomGCSettingsPage` all exist. (b) do-not-expose flags — `button_trafoReinforcement` VisibleCode is literally `false; // DOESNT WORK PROPERLY`; EBoiler readout bug confirmed in XML (`txt_companiesEBoiler_pct` TextCode = `sl_companiesDistrictHeating_pct.getIntValue() + "%"`). (c) restyle bugs confirmed at source: "LT-Warmtenet" has 0 occurrences in the new tabHeating XML (caption lost); `i_heatingGasBrander` OnClick uses `v_infoText.householdRooftopPV` while `householdGasBoiler` has 0 occurrences (wrong-key regression). (d) PV-orientation degree mismatch confirmed verbatim: `case "Zuid (15°)"` → `pp_PVProduction35DegSouth_fr`, `case "Oost/West (35°)"` → `pp_PVProduction15DegEastWest_fr`.

**Errors found and fixed:** 1 — changed-bodies count corrected 7→8 (added `f_setPVOnLand`, comment-only) in the §functions COUNT line and the Changed-bodies list. No other error found; all labels quoted in the control tables that were grepped (20 electricity + 10 heating strings) appear verbatim exactly once (twice where two pages legitimately share the string, e.g. "Gecontracteerd vermogen").

**Residual uncertainties (beyond the spec's own Onzekerheden, which stand):** the "Kies nog minimaal N hoekpunt(en)" message is actually two literals in code ("hoekpunt."/"hoekpunten." on singular/plural branches) — spec's paraphrase is fine but not verbatim; runtime-only claims (hit-testing order of the duplicate delete handler, oval/image z-order, AnyLogic rendering of XCode/YCode) were not executed, only read; per-icon PNG identity remains unresolved as noted.
