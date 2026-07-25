# REMAKE_SPEC — Zero_Interface shell (main screen)

> G2 spec note, 2026-07-25. Slice: the remade Zero_Interface main screen (315→358 shapes, 19→15 native
> controls, 152→160 functions) plus the parts of UI_Tabs that form the tab-navigation strip, the
> CustomButton composite (owned by digital_twin_results), the new icon set, and the J_InfoText /
> Settings class deltas.
> Sources: remake clone `scratchpad\il-remake\_alp\` (Agents/Zero_Interface: Functions.java 3,991
> lines, Level.level.xml 9,678 lines, Variables.xml 173 variables) + `scratchpad\ru-remake\_alp\Classes\Class.CustomButton.java`
> (195 lines). Baseline for NEW/INHERITED/CHANGED/REMOVED: `C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\`.
> Delta context: `REMAKE_DELTA - interface.md` §2. Format model: `C:\dev\lux-refactor\docs\ui\TAB_SPEC.md`.
> Truth rule honoured throughout: runtime ADD-ORDER (settings list / init function), never XML document order.

---

## 0. Count reconciliations (headline)

- **Native controls: 15.** Old 19 − 4 removed = 15. Removed natives: `checkbox_cables` (→ CustomButton `v_cableButton`), `cb_showFilterInterface` (→ CustomButton `v_filterButton`), `button_clearFilters` (native Button → styled RoundedRectangle of the same name), `button_completeManualSelectionMode` (deleted; manual selection now completes by toggling `button_manualFilterSelection` off). All 15 survivors verified by name below. **COUNT RECONCILES: 15.**
- **Map-overlay button slots: 8** (`rect/txt/image_mapOverlayButton0..7`) + 1 opening toggle. **COUNT RECONCILES: 8+1.**
- **OL_UIMode values handled by `f_clickOnMap`: 6 case labels covering 6 of the 7 values** (EHUBSELECTION and FILTER share a case body; EHUB deliberately has NO case — map clicks are inert in EHUB mode because the map is re-parented into the EHub dashboard). **COUNT RECONCILES: 7 enum values / 6 switch cases.**
- **Runtime-created controls: 1** (`rb_scenarios`, built from invisible template `rb_scenarios_template`).
- Shape total: G1 reports 358 named shapes. Independent G2-verification recount of `Level.level.xml`: 481 `<Name>` elements − 123 font names = **358 named presentation elements — G1's figure RECONCILES exactly** (an earlier G2 draft figure of 369 was a parser artifact and has been retracted; see Onzekerheden #1).

---

## 1. The CustomButton composite (spec once, for G4)

Owned by the **digital_twin_results** repo (`Class.CustomButton.java`, 195 lines) — the interface repo imports it. It is the styling brain wrapped around a hand-drawn triplet: `ShapeRectangle` (or RoundedRectangle) + optional `ShapeText` + optional `ShapeImage`. It is NOT itself a shape; the shapes stay in the presentation and keep their own OnClickCode. The composite only restyles them per state.

### 1.1 State model

Two booleans: `enabled` (default true) and `selected` (default false) → 4 states, each mapped to one `CustomButtonStateStyle` and one image index:

| state | style record | image index |
|---|---|---|
| enabled, !selected | `defaultStyling()` | `defaultImageIndex()` |
| enabled, selected | `selectedStyling()` | `selectedImageIndex()` |
| !enabled, !selected | `disabledStyling()` | `disabledImageIndex()` |
| !enabled, selected | `disabledAndSelectedStyling()` | `disabledAndSelectedImageIndex()` |

`CustomButtonStateStyle(fillColor, textColor, lineColor, lineStyle, lineWidth)` — applied to the rect (fill/line/lineStyle/lineWidth) and text (color). Records: `CustomButtonStyling(default, selected, disabled, disabledAndSelected)`, `CustomButtonImageSelection(int, int, int, int)` + static helper `createCustomButtonImageSelection(int i)` (all four = i).

### 1.2 API (complete)

- **Constructors** (7 overloads): `(rect)`, `(rect, styling)`, `(rect, text)`, `(rect, text, styling)`, `(rect, text, image)`, `(rect, text, image, styling)`, `(rect, text, image, styling, imageSelection)`. Missing styling ⇒ `getDefaultStyling`: base style captured from the rect/text's design-time colors, selected = base, disabled = `silver` fill+line. Missing imageSelection ⇒ all indexes 0. `rect == null || styling == null` ⇒ RuntimeException.
- `setText(String)` — throws RuntimeException if constructed without text shape.
- `reStyle(CustomButtonStyling)` — swap the whole styling, immediately restyles.
- `reConfigureImageIndexes(CustomButtonImageSelection)` — swap image indexes, immediately re-applies (this is how one physical button slot shows different icons: the map-overlay buttons carry an 8-image stack and get their per-overlay index at init).
- `clickButton()` — calls `button.onClick(0, 0)` (coords ignored). I.e. programmatic click executes the RECT's OnClickCode.
- `setEnabled(boolean)` — restyles.
- `setSelected(boolean select, boolean executeOnClick)` — restyles; if `executeOnClick` also fires `clickButton()`. **G4 trap: the second argument decides whether the click handler runs; callers in this screen almost always pass `false` and run their own logic.**
- `setVisible(boolean)` — sets rect + text + image visibility together.
- `isEnabled()`, `isSelected()`, `isVisible()` (delegates to rect).

Svelte twin: a component with props {styling×4, imageIndex×4, enabled, selected, text, icon-stack}, an `onclick` callback, and the exact 4-state resolution above. Nothing else — there is no hover state, no animation, no focus handling in the source.

---

## 2. Screen inventory & the 15 native controls

### 2.1 Native controls (all INHERITED from old UI unless noted)

| # | id | group | type | label (verbatim) | action / binding | enabled-expression | status | delta |
|---|---|---|---|---|---|---|---|---|
| 1 | `button_goToUI` | top-level | Button | `Bekijk bedrijf` (design-time; runtime overwritten by `f_setUIButton`: `Ga naar het Bedrijfsportaal` / `Ga naar het Waterstof Dashboard` / `Ga naar het Batterijen Dashboard`) | navigates to `uI_Company.va_companyUI` (Hydrogen/Battery branches commented out); error if no year sim: `Je kan alleen naar de companyUI gaan als er een jaar simulatie is voltooid.` | true (visibility driven by `f_setUIButton`) | live | INHERITED (body CHANGED: hydrogen/battery navigation commented out) |
| 2 | `rb_scenarios_template` | top-level | RadioButtons | — (VisibleCode `false`; pure position/width template for runtime `rb_scenarios`) | action `f_scenarioRadioButtonAction()` | — | template only | INHERITED |
| 3 | `button_gotoEngine` | top-level | Button | `Go to Engine` | `energyModel.va_engine.navigateTo()` | true | dev-only | INHERITED |
| 4 | `button_nextBuilding` | `gr_multipleBuildingInfo` | Button | `Volgend adres` | cycle `v_selectedGridConnectionIndex += 1` → `f_switchSelectedGCInBuilding` → `f_setUIButton` | `v_selectedGridConnectionIndex < v_nbGridConnectionsInSelectedBuilding` | live | INHERITED |
| 5 | `button_previousBuilding` | `gr_multipleBuildingInfo` | Button | `Vorig adres` | cycle down; at index 0 builds a coop of ALL contained GCs and shows the building sum | `v_selectedGridConnectionIndex > 0` | live | INHERITED |
| 6 | `fileChooser_exportBalanceLoadEnergyModel` | `gr_writeDataToExcel` | FileChooser | — | download harvested xlsx | toggled by export flow | dev/off-canvas | INHERITED |
| 7 | `button_exportBalanceLoadEnergyModel` | `gr_writeDataToExcel` | Button | `Schrijf kwartierwaarden naar excel (hele gebied)` | `f_harvestEnergyModelLoadData` → enable chooser | true | dev/off-canvas | INHERITED |
| 8 | `button_exportBalanceLoadSelectedCompanies` | `gr_writeDataToExcel` | Button | `Schrijf kwartierwaarden naar excel (Geselecteerde bedrijven)` | `f_harvestSelectedGCLoadData` | `c_selectedGridConnections.size() > 0 && size() < p_maxNrSelectedGCForExport + 1` | dev/off-canvas | INHERITED |
| 9 | `fileChooser_exportBalanceLoadSelectedCompanies` | `gr_writeDataToExcel` | FileChooser | — | — | — | dev/off-canvas | INHERITED |
| 10 | `fileChooser_exportBalanceLoadSelectedEnergyCoop` | `gr_writeDataToExcel` | FileChooser | — | — | — | dev/off-canvas | INHERITED |
| 11 | `button_exportBalanceLoadSelectedEnergyCoop` | `gr_writeDataToExcel` | Button | `Schrijf kwartierwaarden naar excel (Totaal van Geselecteerde Coop)` | `f_harvestTotalBalanceLoadOfSelectedEnergyCoop` | `c_selectedGridConnections.size() > 1 && v_customEnergyCoop != null` | dev/off-canvas | INHERITED |
| 12 | `rb_mapOverlayLegend_congestion` | `gr_mapOverlayLegend_congestion` | RadioButtons | options `Afname` / `Teruglevering` / `Beide` (header text: `Type belasting:`) | `f_setMapOverlay()` (re-colors congestion overlay for chosen load direction) | true | live | INHERITED |
| 13 | `cb_filterOptions` | `gr_filterInterface` | ComboBox | items dynamic, placeholder `-` first (see §6) | `f_setFilter(map_UINamesFilterOption.get(value))` then reset to `-` | `!gr_ForceMapSelectionMessageText.isVisible()` | live | INHERITED (options unchanged, container restyled) |
| 14 | `button_removeManualSelection` | `gr_filterInterface` | Button | `Wis handmatige selectie` | clears manual (de)selections, clears forced-click message, un-sets MANUAL_SELECTION filter | `!(c_manualFilterSelectedGC.isEmpty() && c_manualFilterDeselectedGC.isEmpty())` | live | INHERITED |
| 15 | `button_manualFilterSelection` | `gr_filterInterface` | Button | `Handmatige selectie` (design-time; runtime LabelCode `b_inManualFilterSelectionMode ? "Selectie voltooien" : "Handmatige selectie"`) | toggles `b_inManualFilterSelectionMode`; on: forced-click message `(De)Selecteer gebouwen` + sets MANUAL_SELECTION filter | `user.GCAccessType == OL_UserGCAccessType.FULL && (!gr_ForceMapSelectionMessageText.isVisible() \|\| b_inManualFilterSelectionMode)` | live | INHERITED |

**COUNT RECONCILES: 15** native controls, all verified in remake `Level.level.xml` (line-anchored at 556, 637, 796, 891, 936, 1521, 1550, 1605, 1635, 1664, 1693, 4396, 6789, 6831, 6870).

### 2.2 REMOVED versus old UI (controls & shape blocks)

- `checkbox_cables`, `cb_showFilterInterface` (native CheckBoxes) → CustomButtons `v_cableButton` / `v_filterButton` (§4).
- `button_clearFilters` native Button → styled `RoundedRectangle button_clearFilters` (caption via sibling `text7` = `Verwijder alle filters`); OnClickCode clears grid-loop/neighbourhood/manual collections, un-sets MANUAL_SELECTION, clears forced-click message, `f_removeAllFilters()`.
- `button_completeManualSelectionMode` — deleted, no replacement (manual mode toggles off via `button_manualFilterSelection`).
- `rb_mapOverlay` overlay radio + `f_initializeMapOverlayRadioButton` + old legend block (`rect_legenda`, `rect_legendaBackground`, `rect_dynamicLegend`, `gr_buildings`, `gr_colorings`, congested/strained polylines) → replaced by button strip (§3) + `gr_legenda` with `gr_mapOverlayLegenda` per-overlay legend groups.
- `gr_scenarioDescription` / `t_scenarioName` / `t_scenarioDescription` → replaced by info-bubble images `i_scenario1..6` (§5).
- Logos group `gr_logos`/`rect_logoBackground` removed; individual `image_tueLogo`/`image_luxLogo`/`image_zenmoLogo` remain (click → open website).
- Old single-text forced-click `gr_ForceMapSelectionText` + `f_setForcedClickScreenText` → split title/message system (§7.3).
- Scenario batch-capture harness (7 functions), `f_selectEnergyHubGC`, `f_getDateString` — removed.

---

## 3. Map area + overlay controls (OL_MapOverlayTypes, 8 values)

### 3.1 Structure (NEW)

`gr_mapOverlayButtons` contains:
- `gr_layerButtons` — the strip of **8 slots**: `rect_mapOverlayButton0..7` (RoundedRectangle) + `txt_mapOverlayButton0..7` + `image_mapOverlayButton0..7`. **Note: despite its name this group holds the OVERLAY buttons, not the cable/filter/gridAreas buttons** (G1 delta map §2 mislabels this — correction, see Onzekerheden #2).
- `gr_mapOverlayButtonOpening` — the collapse/expand toggle: `rect_mapOverlayButtonOpening` + `txt_mapOverlayButtonOpening` (verbatim: `Lagen`) + `image_mapOverlayButtonOpening` (icon_mapoverlay_black.png). OnClick: `gr_layerButtons.setVisible(!gr_layerButtons.isVisible())`.

Each slot i has OnClickCode `f_selectMapOverlayButton(i)`. The composite objects live in `c_mapOverlayButtons` (ArrayList<CustomButton>, initialised in Variables.xml with all 8 slots, each `new CustomButton(rect_i, txt_i, image_i, CustomButtonStyling(v_mapOverlayButtonDefaultStyling ×default, v_mapOverlayButtonSelectedStyling, v_mapOverlayButtonDisabledStyling ×2))`).

Stylings (Variables.xml, verbatim):
- default: `fill (239,239,239), text black, line (148,215,209), SOLID, 1`
- selected: `fill white, text black, line (148,215,209), SOLID, 2`
- disabled: `fill silver, text black, line gray, SOLID, 1`

### 3.2 Slot assignment — ADD-ORDER truth

`f_initializeMapOverlayButtons()` (NEW; called from `f_UIStartup`):
1. If `settings.activeMapOverlayTypes()` is non-null and non-empty → `c_loadedMapOverlayTypes` = that list **in settings order**, with `DEFAULT` force-inserted at index 0 if absent.
2. Else fallback ADD-ORDER: `DEFAULT`, `ELECTRICITY_CONSUMPTION`, `PV_PRODUCTION`, `GRID_NEIGHBOURS`, `CONGESTION`, plus `PARKING_TYPE` iff `project_data.project_type() == RESIDENTIAL`.
3. All 8 buttons hidden, then slot k gets the k-th loaded overlay: text from `map_mapOverlayTypeToName`, image index via `reConfigureImageIndexes(map_mapOverlayToImageIndex.get(type))`, `setVisible(true)`.

Button index == index in `c_loadedMapOverlayTypes` — used elsewhere (`f_selectMapOverlayButton(c_loadedMapOverlayTypes.indexOf(TYPE))`). Slot ordering is data-driven; never assume the fallback order in project models.

### 3.3 Names & icons per overlay (verbatim Dutch, from `map_mapOverlayTypeToName` / `map_mapOverlayToImageIndex`)

Every `image_mapOverlayButton*` carries the same 8-image stack; index = icon:

| OL_MapOverlayTypes | button text | image idx | icon file |
|---|---|---|---|
| DEFAULT | `Standaard` | 0 | icon_mapoverlay_default.png |
| ELECTRICITY_CONSUMPTION | `Elektr. \n consumptie` | 1 | icon_mapoverlay_electricity_use.png |
| PV_PRODUCTION | `PV opwek` | 2 | icon_mapoverlay_pv.png |
| CONGESTION | `Congestie` | 3 | icon_mapoverlay_congestion.png |
| PARKING_TYPE | `Parkeer-` + `\n` + `type` | 4 | icon_mapoverlay_parking.png |
| ENERGY_LABEL | `Energie` + `\n` + `label` | 5 | icon_mapoverlay_energylabel.png |
| GRID_NEIGHBOURS | `Netburen` | 6 | icon_mapoverlay_gridneighbours.png |
| CUSTOM | `OVERSCHRIJF DIT VELD` (placeholder — projects must override) | 7 | icon_mapoverlay_black.png (placeholder) |

(Static design-time `txt_mapOverlayButton0` text `Default` is always overwritten at runtime.)

### 3.4 Selection behaviour

`f_selectMapOverlayButton(int)` (NEW): no-op unless the button `isEnabled() && !isSelected()` (radio semantics, no deselect-by-reclick). Sets `v_activeMapOverlay` from `map_mapOverlayButtonToOverlayType`, selects clicked, deselects all others (`setSelected(false,false)`), then `f_setMapOverlay()`.

`f_setMapOverlay()` (CHANGED): `f_resetMapOverlay()` (hides all 6 legend groups + `p_customMapOverlayLegend`, sets `b_updateLiveCongestionColors=false`; skips selection clearing — a commented-out call, see Onzekerheden #6) then dispatches per overlay:
- DEFAULT: `gr_defaultLegenda` visible, live congestion colors ON, restyle all buildings.
- ELECTRICITY_CONSUMPTION / CONGESTION: **require rapid-run data** — if `energyModel.v_rapidRunData == null || !b_resultsUpToDate` → error screen (verbatim) `Dit overzicht wordt pas beschikbaar na het uitvoeren van een jaarsimulatie. In plaats daarvan is de standaard kaart geselecteerd.` and auto-fallback `f_selectMapOverlayButton(indexOf(DEFAULT))`.
- ELECTRICITY_CONSUMPTION: RESIDENTIAL projects use household-profile bucketing (0/1500/2500/4000/6000 kWh), others yearly-MWh bucketing (10/50/150/500 MWh); bucket colors read live from the 5 legend rectangles `rect_mapOverlayLegend_ElectricityConsumption1..5`.
- PV_PRODUCTION: 3 buckets (0 / < medium / ≥ medium; medium = 100 kWp, 5 kWp for RESIDENTIAL) from `rect_mapOverlayLegend_PVProduction1..3`.
- GRID_NEIGHBOURS: unique spectrum color per grid loop (`f_setGridTopologyColors`); legend rows appear progressively via VisibleCode on `v_amountOfDefinedGridLoops` (> 0, > 1, > 2, > 4).
- CONGESTION: colors buildings + gridnodes; direction filtered by `rb_mapOverlayLegend_congestion` (`Afname`/`Teruglevering`/`Beide`).
- ENERGY_LABEL: per worst label A..G/Unknown of contained GCs.
- PARKING_TYPE: private/public/unknown parking colors (houses only).
- CUSTOM: `f_setMapOverlay_Custom()` — empty override hook (with `f_setColorsBasedOnCustom_objects/_gridnodes` hooks).

`f_refreshLegend()` (NEW): hides special-legend rows 1..10 defensively, then `f_initializeLegend()`. (XML has 12 slots `rect/t_specialGISObjectLegend1..12` — loop only covers 10; trap, Onzekerheden #7.)

### 3.5 Legend & map furniture

- `gr_legenda`: header `LEGENDA`, expandable detail via `t_seeMoreLegend` (`Zie meer...` ↔ `Zie minder...`) toggling `gr_extendedLegend` (infrastructure legend: gridnodes, cables `t_HV/t_MV/t_LV`, `t_gasNetwork`; 12 dynamic special-GIS-object rows).
- `gr_zoomButton`: `rect_zoomIn` → `map.zoomIn()`, `rect_zoomOut` → `map.zoomOut()` (drawn +/− lines, NEW styling).
- `map` (GISMap): OnClick `f_clickOnMap(clickx, clicky)` — the single entry point of the whole mode machine (§7).
- Z-order contract `f_initializePresentationOrder()` (CHANGED), bottom→top: map, gr_additionalOptionsButtons, gr_zoomButton, gr_mapOverlayButtons, gr_forceMapSelection, gr_filterInterface, gr_infoText, gr_filterOverlay, gr_ForceMapSelectionMessageText, gr_forcedClickTitleTxt.

---

## 4. Additional-options buttons (filter / cables / grid areas) — NEW

Group `gr_additionalOptionsButtons` (near `rect_additionalOptions`; sibling text `txt_additionalOptions` = `Additional Option button initialization` is a developer canvas annotation, not UI — Onzekerheden #3). Three icon-only CustomButtons, each `CustomButtonImageSelection(1, 0, 1, 1)` over a `[black.png (idx 0), white.png (idx 1)]` stack — i.e. **white icon on teal when idle, black icon on white when selected**:

| id (var / rect / image) | icons | visible iff (`f_initializeAdditionalOptionsButtons`, NEW) | OnClick behaviour |
|---|---|---|---|
| `v_filterButton` / `rect_filterButton` / `image_filterButton` | filter-icon_black/white.png | `!settings.isPublicModel() && c_cbFilterOptions.size() > 0` | toggle select; selected ⇒ `gr_filterInterface` visible, `v_currentUIMode = FILTER`, forced-click title `FILTERMODUS` (teal); deselected ⇒ `v_currentUIMode = DEFAULT`, title cleared. Guarded by `isEnabled()` |
| `v_cableButton` / `rect_cableButton` / `image_cableButton` | cables_icon_black/white.png | `c_LVCables.size() + c_MVCables.size() > 0` | toggle visibility of all LV+MV `GISRoute`s + `gr_cablesLegend` |
| `v_gridAreasButton` / `rect_gridAreasButton` / `image_gridAreasButton` | gridAreas-icon_black/white.png | `c_GISNetplanes.size() > 0` | toggle netplanes; on: each plane gets a seeded-random (seed 12345) semi-transparent color (alpha 128), black outline; off: hidden |

Styling trio (Variables.xml): default `fill teal, text null, line teal, SOLID, 1`; selected `fill white, text black, line white, SOLID, 1`; disabled `fill silver, text black, line white, SOLID, 1`.

`gr_closeFilterMenu` (X-glyph inside filter panel; VisibleCode `v_filterButton.isEnabled()`) OnClick: `v_filterButton.clickButton()` — i.e. re-fires `rect_filterButton`'s handler to close the panel and leave FILTER mode.

---

## 5. Scenario system (header)

### 5.1 Radio buttons — runtime-built (CHANGED)

`f_initializeScenarioRadioButton()`: reads position/width from invisible `rb_scenarios_template`, builds `rb_scenarios = new ShapeRadioButtonGroup(...)` (font `HOLONline2` 14 PLAIN, vertical, text black) with options from `f_getScenarioOptions()` (override hook):
- BUSINESSPARK: `Huidige situatie`, `Toekomstplannen`, `Custom`
- RESIDENTIAL: `Huidige situatie`, `Custom`
Guards: `Custom` auto-appended with console warning if a project override forgot it; **> 6 options ⇒ RuntimeException** (`Not possible to have more than 6 scenario options. This includes the mandatory 'Custom' scenario!`). Action → `f_scenarioRadioButtonAction()`.

`f_scenarioRadioButtonAction()` (CHANGED): wraps `f_setSelectedScenario()` in `b_runningMainInterfaceScenarios` true/false; deselects a now-paused GC selection; for non-Custom scenario: `f_resetSettings()`, `f_updateMainInterfaceSliders()`, recolor PV overlay if active.

`f_setSelectedScenario()` (CHANGED, override hook): case 0 `Huidige situatie` → `f_setScenario_Current()`; case 1 → BUSINESSPARK `Toekomstplannen`/`f_setScenario_Future()`, RESIDENTIAL `Custom`; case 2 `Custom`. `f_setScenario_Current/Future` (CHANGED) both call `f_resetSpecialSlidersAndButtons()` first (which now also runs `tabElectricity.f_deleteAllCustomGCs()` and the tabEHub NFATO-remove button — custom GCs do NOT survive scenario switches), then company scenario maps / residential slider restore / `f_projectSpecificScenarioSettings("Current"|"Future")`.

`f_setScenarioToCustom()` (INHERITED, called by tab sliders): finds the `Custom` index and `rb_scenarios.setValue(index, true)`.

In EHUBSELECTION→EHUB finalize, `f_getScenarioButtons()` (returns `rb_scenarios`) is physically repositioned into the EHub dashboard.

### 5.2 Scenario info bubbles — NEW (replaces old description block)

`i_scenario1..6` (Image, icon_i.png), OnClick `f_setInfoText(i_scenarioN, v_infoText.scenarioN, x, y)`. `f_initializeScenarioInformation()` (NEW, explicit override hook) fills the J_InfoText dynamic slots and shows icons:
- always: `scenario1 = t_scenario_current`, show `i_scenario1`
- BUSINESSPARK: `scenario2 = t_scenario_future`, `scenario3 = t_scenario_custom`, show icons 2–3
- RESIDENTIAL: `scenario2 = t_scenario_custom`, show icon 2
- slots 4–6 exist but are commented-out scaffolding for project overrides.

Verbatim default texts (Variables.xml):
- `t_scenario_current`: `Het huidige scenario bevat de energie dynamieken van dit moment. Dit omvat o.a. de huidige zonnepanelen, het aantal elektrische voertuigen per buurt, de energie consumptie profielen van bedrijven en de huidige gasconsumptie voor verwarming.`
- `t_scenario_future`: `Het toekomstige scenario bevat de energie dynamieken van dit moment, plus de toekomst plannen van alle bedrijven die de enquete hebben ingevuld. Deze plannen kunnen bevatten: het installeren van extra zonnepanelen, aangevraagde net uitbereiding, maar ook plannen voor het elektrificeren van het transport.`
- `t_scenario_custom`: `""` (empty — projects fill it).

### 5.3 Other header furniture

- `gr_dataInfoBox` (NEW): `t_date1` TextCode `energyModel.v_isRapidRun ? f_getDateStringRapid() : f_getDateStringNormal()` (both `dd MMM yyyy`), `t_date` TextCode `energyModel.v_isRapidRun ? "" : (f_getTimeString() + " hr")` (`kk:mm`). These three split helpers are NEW, replacing `f_getDateString`.
- Weather texts (INHERITED; fed by `f_getWeatherInfo` each timestep event `e_calculateEnergyBalance`): `"Buiten temperatuur " + v_outsideTemperature + " graden"`, `"Zonneinstraling " + v_solarIrradiance + " W/m2"`, `"Windsnelheid: " + v_windspeed` with `v_windspeed` ∈ {`Laag` (<0.2), `Midden` (<0.6), `Hoog` (<0.8), `Zeer hoog`} of wind-production fraction.
- `gr_publicVersionWarningMessage`: VisibleCode `settings.isPublicModel()`; text `Dit is een publieke versie met beperkte functionaliteiten`; icon click shows `v_infoText.publicVersionWarning`.
- Logos `image_tueLogo`/`image_luxLogo`/`image_zenmoLogo` → open tue.nl / lux.energy / zenmo.com.
- Simulate-year (restyled, smaller): `gr_simulateYear` = `gr_simulateYearBackground` (OnClick `f_simulateYearFromMainInterface()`) + `gr_simulateYearButton` with text `Klik hier om een jaar door te rekenen\nen meer resultaten te bekijken` + icon_greater_than.png. During run: `gr_loadIconYearSimulation` with `Jaar wordt gesimuleerd`. `f_simulateYearFromMainInterface` (CHANGED) runs `energyModel.f_runRapidSimulation()` on a background Thread, then updates whichever results target is selected (gridnode / energyModel / single GC / coop + EHub coop), re-enables non-live plot buttons on all three UI_Results instances, sets `b_resultsUpToDate = true`.
- Error screen `gr_errorScreen` (restyled + NEW `im_i_iconErrorScreen` icon_i.png): `f_setErrorScreen(msg, xOff, yOff)` auto-sizes (44 chars/line, +40 px per line beyond 3), OK button group `button_errorOK` caption `Bevestig` hides it.
- Info bubbles: `f_setInfoText(bubble, text, x, y)` — toggle-off on second click of same bubble; 50-char wrap; panel placed on the side of the viewport with more room (quadrant logic); close via `gr_closeInfoText`.

---

## 6. GC filter / group select flow

Panel `gr_filterInterface` (restyled; header `MAAK EEN SELECTIE VAN GEBOUWEN`, sub `Filteropties`, `Active filters` list `t_activeFilters`, `t_selectedGridLoop` / `t_selectedNBh` status lines with verbatim TextCodes `Geselecteerde lus: …` / `Meerdere lussen geselecteerd.` / `Geen lus geselecteerd.` and the `buurt` equivalents; clear-button `Verwijder alle filters`).

**Dropdown ADD-ORDER** (`f_setFilterComboBoxOptions`, runs once at startup — determines menu order):
1. `HOUSES` (`Woonhuizen`) iff houses exist
2. `COMPANIES` (`Bedrijfspanden`) iff utilities exist; then `DETAILED` (`Met bekende data`) iff `v_numberOfSurveyCompanyGC > 0`
3. `SELECTED_NEIGHBORHOOD` (`In de aangewezen 'buurt'`) iff > 1 REGION GIS objects
4. `GRIDTOPOLOGY_SELECTEDLOOP` (`In de aangewezen 'lus'`) iff `b_gridLoopsAreDefined`
5. iff `user.GCAccessType == FULL`: `HAS_PV` (`Met zonnepanelen`); `HAS_TRANSPORT` (`Met voertuigen`) + `HAS_EV` (`Met EV`) iff companies present or any vehicle asset exists
6. `NONDETAILED` (`Met geschatte data`) — always last
ComboBox shows `-` placeholder at index 0 and snaps back to it after every pick.

**Apply/remove**: `f_setFilter` toggles; selecting any non-manual filter first clicks `button_removeManualSelection`. `f_applyFilter` (CHANGED) intersects against current selection when stacking (`c_selectedFilterOptions.size() > 1`), else against all active GCs; interactive filters may legally return zero and instead prompt via forced-click message: `Selecteer een lus` / `Selecteer een buurt` (and auto-select the GRID_NEIGHBOURS overlay when prompting for a loop, if loaded). Non-interactive zero result ⇒ filter reverted + error `Geselecteerde filter geeft geen resultaten. De filter is gedeactiveerd.` Non-zero result: all matched GIS objects tinted `v_selectionColorAddBuildings`; results UI updated with single GC or ad-hoc coop (`f_addEnergyCoop`).
`f_removeFilter` re-applies remaining filters from scratch; last one removed ⇒ `f_removeAllFilters` → `f_clearSelectionAndSelectEnergyModel`.

**Map-driven pickers** (active while mode is FILTER or EHUBSELECTION, via `f_clickOnMap`):
- `b_inManualFilterSelectionMode` ⇒ `f_selectManualFilteredGC`: building-first then GIS-object hit-test; toggles clicked GCs across `c_manualFilterSelectedGC` / `c_manualFilterDeselectedGC` (works subtractively on top of other filters); silently re-applies MANUAL_SELECTION twice with traceln suppressed.
- `GRIDTOPOLOGY_SELECTEDLOOP` active ⇒ `f_selectGridLoop`: walks the clicked building's parent chain up to SUBMV/MVMV/HVMV, toggles that node in `c_filterSelectedGridLoops` (deselect+reselect via double `f_setFilter`).
- `SELECTED_NEIGHBORHOOD` active ⇒ `f_selectNeighborhood`: toggles the clicked region in `c_filterSelectedNeighborhoods`; a neighbourhood set producing zero GCs is auto-popped.

FILTER-mode side panel blocker `gr_filterOverlay` (VisibleCode `v_currentUIMode == OL_UIMode.FILTER`): `rect_filterModusSettingClickBlocker`/`rect_filterModusSettingBlocker` swallow clicks over the slider/tab area; explanation text verbatim: `In filtermodus kun je geen scenario \ninstelling aanpassen`.

---

## 7. UIMode state machine (OL_UIMode, 7 values) — THE central contract

State variable: `v_currentUIMode` (NEW; type `OL_UIMode`, initial `OL_UIMode.DEFAULT`). Replaces deleted booleans `b_inEnergyHubMode` / `b_inEnergyHubSelectionMode` (and tabEHub's `b_inCapacitySharingSelectionMode`). All map clicks route through `f_clickOnMap(clickx, clicky)` — a single `switch(v_currentUIMode)`.

### 7.1 Modes: click routing, visible controls, transitions

**DEFAULT** (initial)
- Click: if any filters active → `f_removeAllFilters()`; then `f_selectGISRegion(clickx, clicky)` — gridnode-first hit-test, then buildings/GIS objects (visible, with GCs, access-checked via `f_checkIfGCsAreAccesible`: full access always; else group ≥ `p_minSelectedGCForPublicAggregation` (=10) or all owners accessible), fallback `f_selectEnergyModel()`.
- Visible: base screen; no mode overlays.
- Out-transitions: → FILTER (filter button), → EHUBSELECTION (`f_startEnergyHubConfiguration`, invoked from tabEHub `button_startEHub` and the EHub scenario-load flow), → ADD_CUSTOMGC / REMOVE_CUSTOMGC (tabElectricity add/delete custom-GC buttons set `zero_Interface.v_currentUIMode` directly), → CAPACITY_SHARING_SELECTION (tabEHub capacity-sharing button).

**FILTER**
- Click: manual-selection picker or loop/neighbourhood pickers (§6); other filter types are panel-only.
- Visible: `gr_filterInterface`, `gr_filterOverlay` (scenario-blocker), forced-click title `FILTERMODUS` (teal) via `f_setForcedClickScreenTextBoxes`.
- Transitions: → DEFAULT by deselecting `rect_filterButton` (or `gr_closeFilterMenu` which programmatically clicks it).

**EHUB SELECTION (`EHUBSELECTION`)**
- Entered by `f_startEnergyHubConfiguration()` (CHANGED): `pauseSimulation()`, mode = EHUBSELECTION, forced-click screen visible, `v_filterButton.setSelected(true,false)` + `setEnabled(false)` (panel pinned open, user cannot close it), `gr_filterInterface.setPos(170, 580)`.
- Click: same routing as FILTER (shared switch case).
- Visible: forced-click frame `gr_forceMapSelection` (4 gray frame rects + 4 click blockers) and `gr_energyHubSelectionButtons` (VisibleCode `v_currentUIMode == EHUBSELECTION`): banner `EHUB SELECTIE` (`text13`), instruction `Selecteer minimaal twee panden voor de energiehub\nKlik op de knop 'Start energiehub'` (`txt_energyHubConfigurator`), buttons `Annuleren` (`gr_cancelEnergyHubConfiguration`) and `START ENERGIEHUB` (`gr_completeEnergyHubSelection`).
- → EHUB: `gr_completeEnergyHubSelection` click — requires `c_selectedGridConnections.size() > 1` else error `Selecteer minimaal twee panden/bedrijven om een energiehub verkenning te starten`; `f_finalizeEnergyHubConfiguration()` (CHANGED) repositions `rb_scenarios` and `map` into the EHub dashboard geometry (`map.setScale(1, 0.965)`), navigates `va_EHubDashboard`, hands the coop over (`v_customEnergyCoop.p_actorID = "eHubConfiguratorCoop"` → `uI_EnergyHub.v_energyHubCoop`), sets mode = **EHUB**, `uI_EnergyHub.f_initializeEnergyHubDashboard()`.
- → DEFAULT: `f_cancelEnergyHubConfiguration()` (CHANGED): clicks `button_clearFilters`, mode = DEFAULT, clears both forced-click text boxes (white bg / black line), hides screen, re-enables and un-toggles the filter button via `clickButton()`.

**EHUB**
- No `f_clickOnMap` case: the map lives inside the EHub dashboard; interactions are owned by UI_EnergyHub (separate slice). `f_resetMapOverlay` contains an explicit `v_currentUIMode != OL_UIMode.EHUB` guard around a (currently commented-out) selection reset. Exit back to DEFAULT is performed by tabEHub/UI_EnergyHub code (`uI_Tabs.zero_Interface.v_currentUIMode = OL_UIMode.DEFAULT` at tabEHub Functions.java:66,223).

**ADD_CUSTOMGC** (two-phase placement; logic owned by tabElectricity, orchestrated here)
- Click: phase 1 (`!b_customGCPolygonCreated`) → `tabElectricity.f_addCustomGCLocationSelection(clickx, clicky)` (collect polygon points); phase 2 → `f_addCustomGCTransformerSelection(clickx, clicky)`.
- Visible: forced-click frame + `gr_addingCustomGCToMapButtons` (VisibleCode `mode == ADD_CUSTOMGC || mode == REMOVE_CUSTOMGC`): `Voltooien` (`gr_completeAddingCustomEAToMap`; VisibleCode `c_tempSavedPointCoordinatesCustomGC.size() >= 3 && !b_customGCPolygonCreated`) and `Annuleer` (`gr_cancelAddingCustomEAToMap`).
- `Voltooien` OnClick: self-intersection check via `GISUtil.arePolygonEdgesSelfIntersecting`; on failure resets creation + message `De getekende lijnen mogen elkaar niet snijden! Begin opnieuw.`; on success `b_customGCPolygonCreated = true` + message `Kies een trafo op de kaart`.
- `Annuleer` OnClick → `tabElectricity.f_stopCustomGCCreation()` → mode = DEFAULT, forced-click screen cleared.

**REMOVE_CUSTOMGC**
- Click → `tabElectricity.f_removeCustomGCSelection(clickx, clicky)`; clicking anything that is not a custom GC also ends the mode (`f_stopCustomGCCreation` fallthrough). Same overlay buttons group as ADD_CUSTOMGC.

**CAPACITY_SHARING_SELECTION**
- Entered from tabEHub (`uI_Tabs.zero_Interface.v_currentUIMode = OL_UIMode.CAPACITY_SHARING_SELECTION`, tabEHub Level line 1336). Click → `tabEHub.f_checkGISRegion(clickx, clicky)`. No Zero_Interface-owned overlay group; tabEHub drives its own forced-click messaging and returns mode to DEFAULT (`f_resetCapacitySharingSettings`, keyed on this mode).

### 7.2 Mode-driven visibility summary (all via VisibleCode, i.e. reactive)

| group | VisibleCode |
|---|---|
| `gr_filterOverlay` | `v_currentUIMode == OL_UIMode.FILTER` |
| `gr_addingCustomGCToMapButtons` | `v_currentUIMode == OL_UIMode.ADD_CUSTOMGC \|\| v_currentUIMode == OL_UIMode.REMOVE_CUSTOMGC` |
| `gr_completeAddingCustomEAToMap` | `…c_tempSavedPointCoordinatesCustomGC.size() >= 3 && !…b_customGCPolygonCreated` |
| `gr_energyHubSelectionButtons` | `v_currentUIMode == EHUBSELECTION` |
| `gr_closeFilterMenu` | `v_filterButton.isEnabled()` (hidden while EHUBSELECTION pins the panel) |
| `gr_publicVersionWarningMessage` | `settings.isPublicModel()` |

`gr_forceMapSelection` (frame), `gr_ForceMapSelectionMessageText`, `gr_forcedClickTitleTxt`, `gr_filterInterface`, `gr_errorScreen`, `gr_infoText`, `gr_simulateYear`, `gr_loadIconYearSimulation`, `gr_multipleBuildingInfo` are toggled imperatively by the functions above.

### 7.3 Forced-click screen API (NEW — replaces single `f_setForcedClickScreenText`)

- `f_setForcedClickScreenTitleText(String)` → `txt_forcedClickTitle` in `gr_forcedClickTitleTxt`, auto-fitted into `rect_forcedClickTitle` via `UIUtil.fitTextInRectangle(…, 30, 30, 25, 25)`; hidden when empty.
- `f_setForcedClickScreenMessageText(String)` → `t_forcedClickMessage` in `gr_ForceMapSelectionMessageText`, fitted into `rect_selectText` (35, 35, 25, 25); hidden when empty.
- `f_setForcedClickScreenTitleBackgroundColor(fill, line)` / `f_setForcedClickScreenMessageBackgroundColor(fill, line)`.
- `f_setForcedClickScreenTextBoxes(titleText, titleFill, titleLine, msgText, msgFill, msgLine)` — convenience composite.
- `f_setForcedClickScreenVisibility(boolean)` → `gr_forceMapSelection` frame.

Known message strings used on this screen (verbatim): `FILTERMODUS`, `EHUB SELECTIE` (static banner), `Selecteer een lus`, `Selecteer een buurt`, `(De)Selecteer gebouwen`, `Kies een trafo op de kaart`, `De getekende lijnen mogen elkaar niet snijden! Begin opnieuw.`.

### 7.4 `*_OUD` parked copies

`f_selectEnergyHubGC_OUD`, `f_startEnergyHubConfiguration_OUD`, `f_finalizeEnergyHubConfiguration_OUD`, `f_cancelEnergyHubConfiguration_OUD` are mid-refactor backups of the pre-rewrite EHub flow (`f_cancelEnergyHubConfiguration_OUD` even calls a nonexistent `f_clearFilters()`). **Do not port.**

---

## 8. Multi-GC building click flow

`f_selectBuilding(b, connectedList)` (CHANGED): stores clicked object + co-powered buildings, tints them `v_selectionColorAddBuildings`, sets `v_nbGridConnectionsInSelectedBuilding = b.c_containedGridConnections.size()`.
- **1 GC**: info line = annotation/owner/id + address (BUSINESSPARK shows detailed-company `p_actorID`); fallback `Onbekend adres`; `gr_multipleBuildingInfo` hidden.
- **> 1 GC**: `v_selectedGridConnectionIndex = 0`; info line verbatim `"Pand met " + N + " adressen: " + b.p_id`; `gr_multipleBuildingInfo` visible with `Volgend adres` / `Vorig adres` (§2.1 rows 4–5).
- Index semantics: **index 0 = the building total** — a temporary coop over ALL contained GCs (`f_addEnergyCoop`), status text `Je kijkt naar de som van alle N addressen in dit pand`; index k ≥ 1 = contained GC k−1 via `f_switchSelectedGCInBuilding()` (NEW) which also tints all GIS objects of that GC, status text (priority order, verbatim TextCode): detailed company → `Je kijkt naar: {ownerID}, {address}`; has address → `Je kijkt naar: de aansluiting van {address}`; else → `Je kijkt naar het {k}e adres in het geselecteerde pand`.
- Every selection ends with `f_updateUIResultsData()` (coop for multi, direct GC else) and `f_setUIButton()` (dashboard button visibility/label).
- NEW hook: selecting/deselecting refreshes tabElectricity custom-GC settings pages (`f_updateCustomGCSettings` when the selected GC is a custom solarfarm/windfarm/grid-battery; `f_deselectPreviousSelect` always notifies tabElectricity so it can retract those pages).
- `f_clearAdditionalGCBuildingSelection()` (NEW): drops co-selection tint back to just the clicked object when cycling addresses.

---

## 9. Slider selection menu / navigation to tabs (UI_Tabs strip)

Embedded as `uI_Tabs_presentation` under header `txt_sliderHeader` = `TYPES`. The old oval/line tab look is replaced by 4 CustomButtons built at runtime by `f_initializeUI_TabsButtons()` (NEW), all `CustomButtonImageSelection(0, 1, 1, 1)` — colored icon (idx 0) when idle on white, black icon (idx 1) when selected on the tab's accent color:

| order | group (click target) | rect / txt / im | label (verbatim) | icon stack [idx0, idx1] | selected fill | OnClick |
|---|---|---|---|---|---|---|
| 1 | `gr_electricityButton` | `rect_electricityButton` / `txt_electricityButtonDescription` / `im_UITabsElectricityIcon` | `Elektriciteit` | electricity-icon_yellow.png, electricity-icon_black.png | `(252,194,0)` | `f_setTab(OL_CustomScenarioTabs.ELECTRICITY)` |
| 2 | `gr_heatButton` | `rect_heatingButton` / `txt_heatingButtonDescription` / `im_UITabsHeatingIcon` | `Warmte` | flame_red.png, flame_black.png | `(242,121,169)` | `f_setTab(OL_CustomScenarioTabs.HEAT)` |
| 3 | `gr_mobilityButton` | `rect_mobilityButton` / `txt_mobilityButtonDescription` / `im_UITabsMobilityIcon` | `Transport` | car_icon_blue.png, car_icon_black.png | `(177,205,251)` | `f_setTab(OL_CustomScenarioTabs.MOBILITY)` |
| 4 | `gr_eHubButton` | `rect_eHubButton` / `txt_eHubButtonDescription` / `im_UITabsEHubIcon` | `E-hub` | EHub-icon_teal.png, EHub-icon_black.png | `(193,230,230)` | `f_setTab(OL_CustomScenarioTabs.HUB)` |

Shared stylings: default `fill white, text dimGray, line silver, SOLID, 1`; disabled `fill silver, text black, line white, SOLID, 1`; selected per-tab accent (`line null, width 0`).
`f_setTab` → `f_showCorrectTab()` (CHANGED): hides all four `pop_tab*_presentation`, exclusive `setSelected(true/false, false)` across the four buttons, shows the chosen tab's presentation (HUB and NFATO both map to the EHub tab). `f_initializeActiveTabs` shows each button only if its tab population is non-empty; the EHub tab is only populated when `energyModel.UtilityConnections.size() > 1` (`f_createUITabs_default`, override hook with documented custom-tab recipe).

Note: **the remake's tab label is `Transport`**, while the old-spec owner decision (TAB_SPEC.md header) fixed the label as `Mobiliteit` — conflict flagged, Onzekerheden #4.

---

## 10. Startup order contract (`f_UIStartup`, CHANGED)

Exact call order (matters for G4 init): `f_projectSpecificSettings` → `f_initialAssetOrdering` → `f_connectResultsUI` → `f_setUITabs` (creates tabs, initializes sliders/presets, stores residential current-scenario) → `f_initializeScenarioRadioButton` (→ `f_initializeScenarioInformation`) → `f_initializeLegend` → `f_initializeMapOverlayButtons` → `f_createAdditionalUIs` + hide `button_goToUI` → `f_setGridTopologyColors` → `f_initializePresentationOrder` → public-model restyle iff `settings.isPublicModel() || user.GCAccessType != FULL` → `b_updateLiveCongestionColors = true` → `f_setFilterComboBoxOptions` → `f_initializeAdditionalOptionsButtons`.

`f_connectResultsUI` (CHANGED): energy list = `settings.resultsUISelectedChartTypes_Energy()` with fallback `f_getSelectedChartTypes_Energy()` (marked `TEMPORARY FUNCTION TO LET ALL CURRENT PROJECTS FUNCTION STILL`: PROFILES, BAR_TOTALS, LOAD_DURATION_CURVES, SANKEY + radio-button-setup extras); economic + sustainability straight from settings (may be null); `enablePublicVersion = settings.isPublicModel() || user.GCAccessType != FULL`; then the NEW 4-arg call `uI_Results.f_initializeResultsUI(energy, economic, sustainability, enablePublicVersion)`. The 7 chart-selection map parameters exist on the embedded `uI_Results` but carry **no interface-side override values** — their defaults live in the results repo (Onzekerheden #5).

---

## 11. Icons (this slice) and what each is for

| file(s) | used by | role |
|---|---|---|
| icon_mapoverlay_default / _electricity_use / _pv / _congestion / _parking / _energylabel / _gridneighbours .png | `image_mapOverlayButton0..7` stack idx 0–6 | overlay button icons (§3.3) |
| icon_mapoverlay_black.png | stack idx 7 + `image_mapOverlayButtonOpening` | CUSTOM placeholder + `Lagen` collapse toggle |
| filter-icon_black/white.png | `image_filterButton` | filter layer button (white=idle-on-teal, black=selected-on-white) |
| cables_icon_black/white.png | `image_cableButton` | cables layer button |
| gridAreas-icon_black/white.png | `image_gridAreasButton` | netplanes layer button |
| electricity-icon_yellow/black.png | `im_UITabsElectricityIcon` | tab button (yellow=idle, black=selected) |
| flame_red/black.png | `im_UITabsHeatingIcon` | tab button |
| car_icon_blue/black.png | `im_UITabsMobilityIcon` | tab button |
| EHub-icon_teal/black.png | `im_UITabsEHubIcon` | tab button |
| icon_i.png | `i_scenario1..6`, `im_i_iconErrorScreen`, `i_publicVersionWarningMessage` (+ congestion legend info bubbles) | info-bubble trigger |
| icon_greater_than.png | `image_simulateYearToCalculateCostsSmall` | simulate-year chevron |

`icon_mapoverlay_white.png`, `electricity-icon_white.png`, `car_icon_white.png`, `car_black.png`, `EHub-icon_white.png`, `bliksemWhite.png.png`, `trash.png` are on disk but referenced by **no shape in this agent** and unregistered in ModelResources.xml (G1 §10) — treat as dead for this slice. `plus.png`, `delete-bin-icon_pink.png`, `download.png`, `settings.png`, `share-2.png` belong to the tabElectricity/tabEHub slices.

---

## 12. J_InfoText delta (verbatim)

`Class.J_InfoText.java`, exact diff vs old baseline:
1. `public class J_InfoText implements Serializable` → `public class J_InfoText` and the trailing `private static final long serialVersionUID = 1L;` block deleted. **Saved model snapshots from the old build will not deserialize.**
2. Six NEW dynamic slots inserted after the existing header fields:
   ```java
   //Scenarios (Dynamic)
   public String scenario1 = "";
   public String scenario2 = "";
   public String scenario3 = "";
   public String scenario4 = "";
   public String scenario5 = "";
   public String scenario6 = "";
   ```
3. **No existing help-text string was changed** — the delta is purely the additions above. The scenario slots are filled at runtime by `f_initializeScenarioInformation` from `t_scenario_current` / `t_scenario_future` / `t_scenario_custom` (verbatim defaults in §5.2); there are no new static help texts in this class.

---

## 13. Settings delta (config contract)

`Class.Settings.java`, exact diff vs old baseline:
- REMOVED: `Boolean showKPISummary;` (KPI-summary feature deleted end-to-end — do not spec).
- ADDED: `List<OL_ChartTypes> resultsUISelectedChartTypes_Sustainability;` — no default in the class (null until a project sets it; `f_connectResultsUI` passes it through as-is, results-side handles null).
- Now actually consumed by this screen (fields pre-existed but were dead): `activeMapOverlayTypes` (drives §3.2 slot order; null/empty ⇒ fallback list; DEFAULT force-inserted at index 0), `isPublicModel` (hides filter button, public restyle, enables public results version, shows warning banner), `resultsUISelectedChartTypes_Energy/_Economic` (results init lists).

---

## Onzekerheden

1. **Shape-count method**: RESOLVED by G2 verification. A raw `<Name><![CDATA[` census of `Level.level.xml` gives 481 entries, of which 123 are font names inside `<Font>` blocks; 481 − 123 = **358**, matching G1 exactly. (An earlier draft of this spec claimed 369 from a flawed parse — retracted.) The counts that gate G4 work (15 native controls, 8+1 overlay slots, clickable-shape inventory) are also independently verified. Still: do not treat the 358 total as a build checklist — it includes dev-canvas annotation text (see #3).
2. **G1 delta correction**: `REMAKE_DELTA - interface.md` §2 says "Layer buttons (new `gr_layerButtons`): cable / gridAreas / filter". In the source, `gr_layerButtons` is the 8-slot **map-overlay strip** inside `gr_mapOverlayButtons`; cable/gridAreas/filter live in `gr_additionalOptionsButtons`. The `Lagen` toggle collapses the overlay strip, not the cable/filter buttons.
3. `txt_additionalOptions` (`Additional Option button initialization`) and the whole `rect_functionsLegend` / `rect_mainFunctions` / `t_*Functions` text family are developer canvas annotations (design-time documentation), not runtime UI. I classified them as non-UI; if any turn out to be on-screen in the deployed viewport, that's a bug to raise, not spec.
4. **Tab label conflict**: remake ships `Transport` verbatim; the recorded owner decision in TAB_SPEC.md says the label must be `Mobiliteit`. Needs an owner call — spec'd here as source-verbatim `Transport`.
5. The 7 chart-selection-menu map parameters on the embedded `uI_Results` are declared but carry no interface-side values in `EmbeddedObjects.xml`; the authoritative defaults live in the results-UI repo (G2 results slice must spec them). G3 sequencing: interface cannot run against the old results library (4-arg `f_initializeResultsUI`, CustomButton, OL_* enums all results-owned).
6. `f_resetMapOverlay` contains a commented-out `f_clearSelectionAndSelectEnergyModel()` with dev note `deze voior nu even uit, volgens mij hebben we die niet nodig (PH 19-06-2026)` — overlay switching intentionally no longer clears the selection. Port the current (no-clear) behaviour; expect possible churn.
7. `f_refreshLegend` hides special-legend rows 1..10 but the XML provides 12 slots (`rect/t_specialGISObjectLegend1..12`); rows 11–12 would survive a refresh if ever used. Bug-compatible port; flag to owner.
8. `f_getDateAndTimeString` and `f_getDateStringNormal` have identical bodies (`dd MMM yyyy` — the "AndTime" name is stale; time only via separate `f_getTimeString`). Port as-is.
9. `i_scenario4..6` and `v_infoText.scenario4..6` are dead scaffolding in the default implementation (commented-out block) — reserved for project overrides; render capacity for 6 must exist.
10. EHUB mode has no `f_clickOnMap` case and no owned overlay here; the EHub dashboard interactions (exit, reconfigure, save/load) are in the UI_EnergyHub slice. CAPACITY_SHARING_SELECTION visuals are owned by tabEHub. Cross-slice boundaries, not gaps.
11. `f_selectMapOverlayButton` ignores clicks on an already-selected button (no toggle-off) and no code path in this agent ever calls `setEnabled(false)` on an overlay button — the disabled styling is currently unreachable here (reachable for `v_filterButton` via EHUBSELECTION pinning).
12. The design-time (static) item list of `cb_filterOptions` contains the typo `In de aangwezen 'buurt'`; it is irrelevant at runtime because `f_setFilterComboBoxOptions` rebuilds the items from `map_filterOptionUINames`, which spells it correctly (`In de aangewezen 'buurt'`). Port the runtime map spelling.

---

## Verification (G2 independent verifier, 2026-07-25)

Re-derived from source by a reader who did not write this spec. Sources re-read: remake `il-remake\_alp\Agents\Zero_Interface` (Functions.java/Functions.xml/Variables.xml/Level.level.xml/EmbeddedObjects.xml), `il-remake\_alp\Agents\{UI_Tabs, tabEHub, tabElectricity, UI_EnergyHub}`, `ru-remake\_alp\Classes\Class.CustomButton.java`, `il-remake\_alp\Classes\{J_InfoText, Settings}.java`, old baseline `C:\dev\lux-refactor\zero_Interface-Loader-main\...\_alp`.

**Counts reconciled (7/7):**
- Native controls: **15/15** (recounted via `<Control Type=…>`: 8 Button, 3 FileChooser, 2 RadioButtons, 1 ComboBox, 1 CheckBox→0 — exact id list matches §2.1). Old baseline: **19/19**, and the 4 removals are exactly `checkbox_cables`, `cb_showFilterInterface`, `button_clearFilters` (native), `button_completeManualSelectionMode`.
- Functions: **160/160** remake, **152/152** old (`<Function ` census of Functions.xml both repos).
- Shapes: **358/358** — raw census 481 `<Name>` entries − 123 font names = 358, matching G1 (the spec's earlier 369 counter-figure was wrong and has been corrected in §0 / Onzekerheden #1).
- Map-overlay slots: **8+1/8+1** (`rect/txt/image_mapOverlayButton0..7` each exactly once; `gr_mapOverlayButtonOpening` triplet with verbatim `Lagen`).
- OL_UIMode: **7/7 values** referenced across repos (ADD_CUSTOMGC, REMOVE_CUSTOMGC, EHUBSELECTION, FILTER, CAPACITY_SHARING_SELECTION, DEFAULT, EHUB); `f_clickOnMap` has **6 case labels**, EHUB absent — §7 transition table verified line-by-line incl. tabEHub Functions.java:66,223 (→DEFAULT), tabEHub Level:1336 (→CAPACITY_SHARING_SELECTION), UI_EnergyHub Level:1365 (→EHUBSELECTION) / :1780 (→DEFAULT), tabElectricity writes for ADD/REMOVE_CUSTOMGC.
- Special-legend slots: **12/12** in XML vs loop over 10 in `f_refreshLegend` (Onzekerheden #7 confirmed).
- Variables: **173** (34 collections + 29 parameters + 110 plain), spec header said 174 — corrected.

**Order checks (re-read, all match):** `f_UIStartup` 14-step call order §10 ✓; `f_initializeMapOverlayButtons` fallback ADD-ORDER (DEFAULT, ELECTRICITY_CONSUMPTION, PV_PRODUCTION, GRID_NEIGHBOURS, CONGESTION, +PARKING_TYPE iff RESIDENTIAL) and DEFAULT force-insert at index 0 ✓; `f_setFilterComboBoxOptions` dropdown ADD-ORDER §6 incl. the vehicle-asset fallback for HAS_TRANSPORT/HAS_EV ✓; `f_initializePresentationOrder` 10-entry z-order §3.5 ✓; overlay name/icon-index maps §3.3 verbatim ✓ (incl. `"Elektr. \n consumptie"` and `"OVERSCHRIJF DIT VELD"`).

**Spot-checks (12 control rows end-to-end, all ids/labels/bindings/enable-expressions verified):** rows 1 (`button_goToUI` incl. runtime `Ga naar het …` labels + error string), 2, 4, 5, 8, 9, 10, 11, 12 (`Afname`/`Teruglevering`/`Beide`, action `f_setMapOverlay()`), 13 (placeholder `-`, snap-back, enable-expr), 14, 15. One defect found (see below).

**Hazard checks:** CustomButton API §1 verified against the 195-line source — state model, records, `getDefaultStyling` (silver disabled; the code comment says "lightGray" but the constant is `silver` — spec is right), `clickButton()==onClick(0,0)`, `setSelected(select, executeOnClick)` trap ✓. Stylings §3.1/§4/§9 verified verbatim against Variables.xml (both agents), incl. `CustomButtonImageSelection(1,0,1,1)` for the 3 additional-options buttons and `(0,1,1,1)` for the 4 tab buttons, and all 4 tab accent fills. EHub enter/finalize/cancel bodies §7.1 verified incl. `setPos(170, 580)`, `map.setScale(1, 0.965)`, `eHubConfiguratorCoop` handover. J_InfoText §12 and Settings §13 deltas confirmed by exact diff vs baseline (only listed changes present).

**Errors found and fixed in this spec (4):**
1. Header: Variables.xml has **173** variables, not 174.
2. §0/Onzekerheden #1: the "369 shapes" independent count was a parser error; correct raw census reconciles at **358** = G1.
3. §1.2: CustomButton has **7** constructor overloads, not 6 (the list itself already enumerated 7).
4. §2.1 row 15: `button_manualFilterSelection` carries a runtime LabelCode toggling the caption to `Selectie voltooien` while manual mode is active — added (previously only the design-time label was spec'd).

**Residual uncertainties:** the `OL_UIMode` enum *definition* is not present in either `_alp` export (only usages; all 7 values attested) — assumed results-repo-owned per Onzekerheden; the CustomButton file reads as 195 lines with no trailing newline (`wc -l` says 194) — immaterial; Onzekerheden #4 (Transport vs Mobiliteit) and #5 (chart-map defaults) remain open owner calls, both re-confirmed as accurately described.
