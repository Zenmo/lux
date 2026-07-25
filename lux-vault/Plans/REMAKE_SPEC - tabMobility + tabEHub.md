# REMAKE_SPEC — tabMobility + tabEHub (branch `main_UI-remake`)

> G2 spec extraction, 2026-07-25. Sources: remake clone `scratchpad\il-remake\_alp\Agents\{tabMobility,tabEHub}\` (Level.level.xml, Code/Functions.java, Variables.xml, AOC, AdditionalClassCode), old baseline `C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\`, cross-checked against `REMAKE_DELTA - interface.md` §3a/§3d and old `docs/ui/TAB_SPEC.md`. Page order taken from `f_initialize*Pages` ADD-ORDER, never XML document order. Both agents extend `tabArea` (2600×480 canvas-guide contract, no behavior). Dutch labels verbatim from source.

---

## tabMobility — "Mobiliteit" (source tab label still 'Transport')

97→138 named shapes (my inventory: 45 added / 4 removed by name; delta doc said +46/−5 — see Onzekerheden), 44→46 functions (+4/−2, 2 bodies changed), **19→19 native controls (all survive, redistributed over 4 pages)**, variables unchanged (Y-position moves only).

### Pagina's (in `c_loadedPageGroups` ADD-ORDER — `f_initializeMobilityPages`, ALCODESTART::1777644430745)

| # | pagina-id | header (bron) | zichtbaar als | old counterpart |
|---|---|---|---|---|
| 1 | `gr_mobilitySliders_households1` | **HUIZEN** / sectie `Privé geparkeerde autos` | hasHouses (`uI_Tabs.f_getActiveSliderGridConnections_houses().size() > 0`) | first half of `gr_mobilitySliders_households` |
| 2 | `gr_mobilitySliders_households2` | **HUIZEN** / sectie `Publieke laadpalen` | hasHouses (added together with #1) | second half of `gr_mobilitySliders_households` |
| 3 | `gr_mobilitySliders_companies1` | **BEDRIJVEN** / secties `Algemeen`, `Verhouding - Auto's` | hasCompanies (`...utilities().size() > 0`) | first part of `gr_mobilitySliders_companies` |
| 4 | `gr_mobilitySliders_companies2` | **BEDRIJVEN** / secties `Verhouding - Vrachtwagens`, `Verhouding - Busjes` | hasCompanies (added together with #3) | second part of `gr_mobilitySliders_companies` |
| — | custom hook | — | `f_addCustomPage()` empty override point, called after the four adds | unchanged pattern |

Page indices are project-dependent (a companies-only model shows companies1 as "Pagina 1/2"). All four page groups now carry `<XCode>0</XCode><YCode>0</YCode>` (design-time parking at X=0/430/860/1290 collapses to (0,0) at runtime) **and `PresentationFlag=false`** (initially hidden; `f_goToPage(0)` shows the first). This FIXES the old-baseline wart where `gr_mobilitySliders_companies` had no XCode and rendered 400 px to the right. `gr_pageIndicator` moved to (200,−20) with XCode=200/YCode=−20 (was X=185,Y=20) and gained two white Ovals (`oval`,`oval1`) behind the arrows; arrow images keep their old names `arrowLeftResidential`/`arrowRightResidential1` (icon_arrow.png, rot 90/270, OnClick `f_previousPage()`/`f_nextPage()`); `t_pageIndicator` static text now "Pagina 1/4" + TextCode. Indicator hidden when ≤1 page; wrap-around modulo navigation; the `presentation.remove/add(gr_pageIndicator)` z-order hack survives in `f_updatePageIndicator`.

### Controls per pagina (order = Y-then-X within page; type = native AnyLogic Control unless noted)

**Pagina 1 — `gr_mobilitySliders_households1`** (4 controls)

| # | control | type | label (bron, sibling Text) | bereik min/max/step/def | eh | bound engine fn | status | delta |
|---|---|---|---|---|---|---|---|---|
| 1 | `sl_householdPrivateEVs_pct` | Slider | Aandeel Elektrisch | 0/100/1/0 | % | `f_setVehiclesPrivateParking(f_getActiveSliderGridConnections_houses(), value, sl_householdEVsThatSupportV2G_pct)` | live | INHERITED (restyled row; new min/max texts) |
| 2 | `cb_householdChargingStrategyPrivateParkedCars` | ComboBox | Laad strategie | opties: Niet slim laden / Slim laden: Prijs gestuurd / Slim laden: Prijs marktfeedback / Slim laden: Netbewust / Gevarieerd | | `f_setChargingAttitude(…, f_getActiveSliderGridConnections_houses())`; Netbewust→BALANCE_LOCAL | live | INHERITED (EnableExpression `sl_householdPrivateEVs_pct.isEnabled()`) |
| 3 | `cb_householdActivateV2GPrivateParkedCars` | CheckBox | Activeer V2G (sibling Text) | | | `f_activateV2G(f_getActiveSliderGridConnections_houses(), isSelected)` + toggles `gr_householdSettingsV2G_privateParkedCars` | live | INHERITED (in sub-group `gr_householdActivateV2GPrivateParkedCars`, local X=190,Y=−18) |
| 4 | `sl_householdEVsThatSupportV2G_pct` | Slider | EVs die V2G ondersteunen | 0/100/1/0 | % | `f_setV2GEVCapabilities(f_getActiveSliderGridConnections_houses(), value)` | live | INHERITED (in sub-group `gr_householdSettingsV2G_privateParkedCars`) |

Also on this page: two NEW **empty placeholder groups** `gr_householdSettings_loadingStrategy` (200,170) and `gr_householdSettings_sharedElectric` (200,125) — no children, no code; do not port as UI.

**Pagina 2 — `gr_mobilitySliders_households2`** (5 controls)

| # | control | type | label (bron) | bereik | eh | bound engine fn | status | delta |
|---|---|---|---|---|---|---|---|---|
| 1 | `sl_householdPublicChargers_pct` | Slider | Actieve laadpalen in gebied | 0/100/1/0 | % | `f_setPublicChargingStations(f_getAllSliderGridConnections_chargers(), value, sl_…V1G, sl_…V2G)` | live | INHERITED (moved to own page) |
| 2 | `cb_householdChargingStrategyPrivatePublicChargers` | ComboBox | Laad strategie | same 5 options as page 1 | | `f_setChargingAttitude(…, f_getAllSliderGridConnections_chargers())`; Netbewust→BALANCE_GRID | live | INHERITED (EnableExpression `sl_householdPublicChargers_pct.isEnabled()`) |
| 3 | `sl_householdChargersThatSupportV1G_pct` | Slider | Laadpalen met V1G | 0/100/1/0 | % | `f_setV1GChargerCapabilities(f_getActiveSliderGridConnections_chargers(), value)` | live | INHERITED (sub-group `gr_householdSettingsV1G_publicChargers`) |
| 4 | `cb_householdActivateV2GPublicChargers` | CheckBox | Activeer V2G | | | `f_activateV2G(f_getAllSliderGridConnections_chargers(), isSelected)` | live | INHERITED (sub-group `gr_householdActivateV2GPublicChargers`, local X=190,Y=−20) |
| 5 | `sl_householdChargersThatSupportV2G_pct` | Slider | Laadpalen met V2G | 0/100/1/0 | % | `f_setV2GChargerCapabilities(f_getActiveSliderGridConnections_chargers(), value)` | live | INHERITED (sub-group `gr_householdSettingsV2G_publicChargers`) |

**Pagina 3 — `gr_mobilitySliders_companies1`** (4 controls; sections `Algemeen` Y=65, `Verhouding - Auto's`)

| # | control | type | label (bron) | bereik | eh | bound engine fn | status | delta |
|---|---|---|---|---|---|---|---|---|
| 1 | `sl_companiesMobilityDemandReduction_pct` | Slider | Besparing transport | **−50/50**/1/0 | % | `f_setDemandReduction(f_getActiveSliderGridConnections_utilities(), value)` | live | INHERITED |
| 2 | `cb_companiesSpreadChargingEVs` | CheckBox | Slim laden | | | `f_setChargingAttitude(SIMPLE⇄MAX_POWER, f_getAllSliderGridConnections_utilities())` | live | INHERITED |
| 3 | `sl_companiesElectricCars_pct` | Slider | Elektrisch | 0/100/1/0 | % | twin-complement (`sl_companiesFossilFuelCars_pct.setValue(100−v,false)`) + `f_setElectricCars(f_getActiveSliderGridConnections_utilities(), …)` | live in AnyLogic — **LUX do-not-expose** (see below) | INHERITED |
| 4 | `sl_companiesFossilFuelCars_pct` | Slider | Fossiele brandstof | 0/100/1/0 | % | twin-complement + `f_setPetroleumFuelCars(…)` | live in AnyLogic — **LUX do-not-expose** | INHERITED |

**Pagina 4 — `gr_mobilitySliders_companies2`** (5 controls; sections `Verhouding - Vrachtwagens`, `Verhouding - Busjes`)

| # | control | type | label (bron) | bereik | eh | bound engine fn | status | delta |
|---|---|---|---|---|---|---|---|---|
| 1 | `sl_companiesElectricTrucks_pct` | Slider | Elektrisch | 0/100/1/0 | % | `f_setVehicleSliders(0,…)` + `f_setElectricTrucks(f_getActiveSliderGridConnections_utilities(), 3 sliders)` | live in AnyLogic — **LUX do-not-expose** | INHERITED |
| 2 | `sl_companiesHydrogenTrucks_pct` | Slider | Waterstof | 0/100/1/0 | % | `f_setVehicleSliders(1,…)` + `f_setHydrogenTrucks(…)` | idem | INHERITED |
| 3 | `sl_companiesFossilFuelTrucks_pct` | Slider | Fossiele brandstof | 0/100/1/0 | % | `f_setVehicleSliders(2,…)` + `f_setPetroleumFuelTrucks(…)` | idem | INHERITED |
| 4 | `sl_companiesElectricVans_pct` | Slider | Elektrisch | 0/100/1/0 | % | twin-complement + `f_setElectricVans(…)` | idem | INHERITED |
| 5 | `sl_companiesFossilFuelVans_pct` | Slider | Fossiele brandstof | 0/100/1/0 | % | twin-complement + `f_setPetroleumFuelVans(…)` | idem | INHERITED |

**(buiten elke pagina)**

| # | control | type | opties | status | delta |
|---|---|---|---|---|---|
| 1 | `cb_setChargingAttitude` | ComboBox | Standaard / Gelimiteerd vermogen / Prijsgestuurd / Custom | **dev-scaffolding — DO NOT PORT** (blast radius `f_getAllSliderGridConnections_all()`) | INHERITED; only moved deeper into the dev band, Y 640→850 |

**COUNT RECONCILES: 19** `<Control>` elements in Level.level.xml (households1: 2 Slider + 1 CheckBox + 1 ComboBox = 4; households2: 3 Slider + 1 CheckBox + 1 ComboBox = 5; companies1: 3 Slider + 1 CheckBox = 4; companies2: 5 Slider = 5; unassigned: 1 ComboBox) — matches delta 19→19. Plus 2 page-arrow Images = 21 interactive elements.

### THE 7 BLOCKED COMPANY-VEHICLE SLIDERS — direct answer

**All 7 are still present, on visible pages, `Enabled=true`, no VisibleCode, no EnableExpression** — i.e. fully exposed in the AnyLogic remake exactly as before, now split cars→companies1 / vans+trucks→companies2. Their ActionCodes are verbatim-identical to the old baseline, and the underlying engine setters (`f_setElectricTrucks`, `f_setHydrogenTrucks`, `f_setPetroleumFuelTrucks`, `f_setElectricVans`, `f_setPetroleumFuelVans`, `f_setElectricCars`, `f_setPetroleumFuelCars` + all `f_*To*Truck/Van/Car` swap helpers and `f_setVehicleSliders`) are **byte-identical after CR-strip** (full-file diff shows only the 4 updater renames/additions). The while-loop replacement algorithms that motivated the standing infinite-loop **do-not-expose** decision are therefore UNCHANGED by the remake — nothing in the remake resolves or mitigates it, and the standing rule remains in force for the LUX port: render the 7 sliders but do not wire them (or keep them disabled) until the loop issue is dispositioned. Note they still auto-disable via the updaters when the respective vehicle count is 0 (`setEnabled(false)` in `f_updateMobilitySliders_companies1/_companies2`) — engine-derived state, not a block.

### CODE delta (44→46)

- ADDED (4): `f_updateMobilitySliders_households1` (::1758183013077 — **byte-identical to the old full `f_updateMobilitySliders_households`**, so it still refreshes the page-2 charger controls too), `f_updateMobilitySliders_households2` (::1784624030466 — extracted charger half only), `f_updateMobilitySliders_companies1` (::1784642521189 — savings + smart-charging + cars), `f_updateMobilitySliders_companies2` (::1754928402694 — vans + trucks; keeps the old companies ALCODESTART id).
- REMOVED (2): `f_updateMobilitySliders_households`, `f_updateMobilitySliders_companies` (content redistributed as above).
- CHANGED (2): `f_updateSliders_Mobility` — now loops `c_loadedPageGroups` and dispatches per page group (any non-standard page → `f_updateMobilitySliders_custom()`, which still `throw new RuntimeException("Forgot to override …")` — the custom-page landmine survives); `f_initializeMobilityPages` — adds the four pages in the order above.
- UNCHANGED: everything else, incl. `f_initializeTab_Mobility` (still just calls `f_initializeMobilityPages`; called live from UI_Tabs `f_initializeActiveTabs`), the page-nav quartet, and all engine setters.

### Valkuilen (new + preserved)

1. **NEW REAL DISPLAY BUG — wrong slider bound in min/max labels on companies1**: `txt_minSliderHouseholdRooftopPV_pct4`/`txt_maxSliderHouseholdRooftopPV_pct4` (X=20/380, Y=122, the row of `sl_companiesMobilityDemandReduction_pct`) have TextCode `roundToInt(sl_householdPublicChargers_pct.getMin()/getMax())` — a cross-page copy-paste slip. The **Besparing transport** slider (−50..50) will display min=0 / max=100. Bug-compatible to reproduce; flag to owner.
2. **NEW identifier-level wart, invisible at runtime**: `txt_min/maxSliderHouseholdRooftopPV_pct7` (fossil-trucks row) reads `sl_companiesHydrogenTrucks_pct` min/max instead of FossilFuelTrucks — same 0/100 values, so no visible defect, but any range change breaks it.
3. **All 26 min/max labels (13 min + 13 max, suffixes ''..12 — one pair per slider) are named `txt_min/maxSliderHouseholdRooftopPV_pct*`** regardless of which slider they annotate (copied from tabElectricity's household PV row) — name-based mapping is useless; bind by TextCode expression.
4. **Double-update of charger controls**: because households1's updater is the old full function, on households pages the five page-2 charger controls are set twice per `f_updateSliders_Mobility` pass (households1 then households2). Idempotent today (both write identical values with notify=false) but a port that adds side effects to updates will double-fire.
5. **PRICE_MARKET_FEEDBACK self-blanking bug PRESERVED**: both charging-strategy combos still offer `Slim laden: Prijs marktfeedback` and write `OL_ChargingAttitude.PRICE_MARKET_FEEDBACK`, and both reader switches (households1 AND households2 updaters) still have no PRICE_MARKET_FEEDBACK case → combo caption blanks on next update while the engine keeps the attitude. Port as-is.
6. **'Gevarieerd' sentinel PRESERVED**: reader-only rendering of CUSTOM; manual selection shows `f_setErrorScreen(…)` and reverts to "Niet slim laden".
7. **Netbewust dual-enum PRESERVED**: private parked cars → BALANCE_LOCAL ("// For now Balance_Local"), public chargers → BALANCE_GRID.
8. Value-label formatting still differs by family: households value texts render `getIntValue() + " %"` (space), companies `+ "%"` (no space). `t_fossilFuelTrucks_pct` still breaks the `txt_` prefix convention. `txt_companiesHydrogenTrucks_pct` is still the only companies value label without a VisibleCode guard (all other description/value texts gained `<slider>.isVisible()` guards — NEW pattern).
9. Removed shapes (4 names): `gr_mobilitySliders_companies`, `gr_mobilitySliders_households` (replaced by numbered pages), `rect_mobilityDemandSliders_residential`, `txt_mobilitySlidersCompaniesDescription`. Added (45 exact, by name diff): the 4 page groups, the 26 min/max texts, 2 ovals, 4 header-icon images (`image15/17/18/19`), 3 per-page background RoundedRectangles (`rect_mobilitySliders_households`, `rect_mobilitySliders_households1`, `rect_mobilityDemandSliders_default1`), 3 header texts (`txt_mobilitySlidersHousesholdsDescription2/3/4` — note "Housesholds" typo is source-faithful, and 3/4 read **BEDRIJVEN**), 1 section text (`t_generalDescription` 'Algemeen'), 2 empty placeholder groups. (`txt_privateParkedCars` and `txt_publicChargePoints` are NOT new — both exist in the old baseline with identical text; earlier draft listed them as added in error.)
10. **Tab label**: remake UI_Tabs still captions the tab **'Transport'** (`txt_mobilityButtonDescription`); the owner's standing decision (tab label = 'Mobiliteit') remains a deliberate divergence to carry into LUX.
11. Fonts restyled to HOLONline/HOLONline2/HolonBLOCK2 throughout; sliders widened to 355–360 px. Cosmetic only.

---

## tabEHub — "E-hub"

32→71 named shapes (+42/−3 by name — reconciles: 32−3+42=71), 7→14 functions (+7/0, 2 bodies changed), 14→12 `<Control>` elements — **but only 8 are live**: the 4 old gr_hubSliders native Buttons are parked in `gr_hubSlidersOld` with `<ExcludeFromBuild>true</ExcludeFromBuild>` (5 ExcludeFromBuild flags total: rect + 4 buttons). Variables: +`c_loadedPageGroups`, +`v_currentPageIndex`; −`b_inCapacitySharingSelectionMode` (replaced by Zero_Interface's `v_currentUIMode`).

### Pagina's (in `c_loadedPageGroups` ADD-ORDER — `f_initializeEHubPages`, ::1780125279830 — NEW: the tabArea page system is retrofitted)

| # | pagina-id | zichtbaar als | notes |
|---|---|---|---|
| 1 | `gr_hubSliders` | always (`c_loadedPageGroups.add(gr_hubSliders)` unconditional; `hasHouses`/`hasCompanies` are computed but unused) | the NEW hub-configurator landing panel (see below) |
| — | custom hook | `f_addCustomPage()` empty override point | comment shows intended extension |
| modal | `gr_nfatoSettings` | NOT in the page registry — still a modal sub-flow toggled by `f_setTab(NFATO/HUB)` | XCode=0/YCode=0 overlap pattern preserved (design parking at X=430) |

Page indicator (`gr_pageIndicator`, 200,−20 — NEW, same construction as mobility but with named ovals `oval_arrowLeft/Right` + `im_arrowLeft/Right` + `t_pageIndicator` "Pagina 1/1") is hidden because there is exactly 1 registered page. Tab agent existence still gated on `energyModel.UtilityConnections.size() > 1` (Zero_Interface `f_createUITabs_default`), which also calls `getGroupHubSliders().setVisible(true)`. **NEW**: UI_Tabs `f_initializeActiveTabs` now actually calls `pop_tabEHub.get(0).f_initializeTab_EHub()` (old baseline had this line commented out) → `f_initializeEHubPages()` runs at startup. `f_updateSliders_EHub()` is still the empty stub → E-hub controls still never reflect engine state.

### gr_hubSliders — the hub configurator's NEW shape (all CustomButton-composite / clickable groups, zero native controls)

Panel: `rect_backgroundEHubTab` (RoundedRect 400×350, translucent fill −1516972079), header `txt_EHub` **ENERGY HUB** (HolonBLOCK2 18) + `im_configuration` (settings.png). Then top-to-bottom:

| # | element | type | label(s) (bron) | click behavior | visibility gate | status | delta |
|---|---|---|---|---|---|---|---|
| 1 | `button_startEHub` (20,65) | composite group (rect 360×60 teal + sign-rect + plus.png `im_startEHubSign`) | **Start een energiehub** / subtext **Groepeer bedrijven, verken GTO's en collectieve assets** | OnClickCode on inner `rect_backgroundStartEHub`: `zero_Interface.f_startEnergyHubConfiguration();` | `!settings.isPublicModel() && user.GCAccessType == OL_UserGCAccessType.FULL` | live | **CHANGED** — replaces native `button_createEnergyHub` ('Creeër je eigen Energie Hub'; typo not carried over) |
| 2 | `gr_scenarioLoadingButton` (20,135) | composite group (rect 360×60 grey + sign-rect + download.png `im_loadScenarioSign`) | **Scenario laden** / subtext **Laad een opgeslagen scenario in** | group OnClickCode: check saves via `uI_EnergyHub.f_initializeUserSavedScenarios`, error "Er zijn nog geen scenario's opgeslagen." if none; else threaded flow: `f_startEnergyHubConfiguration` → MANUAL_SELECTION filter over all active GCs → `f_applyFilter` → `f_finalizeEnergyHubConfiguration` → `uI_EnergyHub.f_loadScenarioButtonAction()` (NEW results-side fn, was `button_loadScenario.action()`) | same gate | live | **CHANGED** — replaces native `button_loadScenario` |
| 3 | header `txt_capacitySharing` **Capaciteitsdeling** + `im_capacitySharing` (share-2.png) at Y≈210 | — | — | — | — | — | NEW |
| 4 | `gr_ATObutton` (20,245) | container (rect 360×75 light) with text `txt_shareCapacity` **Deel netcapaciteit tussen bedrijven** | — | always | — | NEW container |
| 4a | └ `gr_energieHubButton` (10,30 in ATObutton) | composite button (teal 165×35 `roundRectangle2` + plus.png `image5` + `text1`) | **Voeg non-firm ATO toe** | OnClickCode: optional pre-seed of `v_recievingGC` from an already-selected building; **`uI_Tabs.zero_Interface.v_currentUIMode = OL_UIMode.CAPACITY_SHARING_SELECTION`**; `f_setTab(NFATO)`; re-applies the weekend-column show/hide block | `!isPublicModel && GCAccessType == FULL` | live | **CHANGED** — replaces native `button_add_capacitySharingContract` ('Voeg contractuele capaciteitsdeling toe'); the old dead commented-out VisibleCode asymmetry is resolved (gate now live) |
| 4b | └ `gr_removeCapacitySharingContracts` (185,30) | composite button (white/pink outline 165×34 `roundRectangle5` + delete-bin-icon_pink.png `image4`) | **Verwijder alles** | OnClickCode: `clearSharedCapacityManagers()` on all active GCs; `f_setScenarioToCustom` unless running scenarios; hides itself; `zero_Interface.f_resetSettings()` | `PresentationFlag=false` → hidden until first contract confirmed (`setVisible(true)` in confirm flow) | live | **CHANGED** — replaces native `button_remove_capacitySharingContracts` ('Verwijder alle contractuele capaciteitsdelingen'), which used Enabled=false→setEnabled toggling; the remake uses visibility instead |

### gr_nfatoSettings — capacity-sharing modal (8 native controls + 2 NEW composite buttons)

Background: `rect_capacitySharingBackground` (RoundedRect **400×350**, was plain `rect_nfatoSettings` 370×350). Status texts: `t_capacitySharingRecievingGC` (initial text CHANGED: **Klik het bedrijf dat capaciteit gaat ontvangen**; the reset function still writes the old sentence **Klik op een gebouw dat capaciteit gaat ontvangen** — inconsistent after first reset, flag), `t_capacitySharingSendingGC` (empty; set to "… zal ontvangen"/"Klik op een gebouw dat zijn capaciteit gaat afstaan"/"… zal leveren" by code).

| # | control | type | label (bron) | bereik min/max/step/def | eh | bound fn | status | delta |
|---|---|---|---|---|---|---|---|---|
| 1 | `cb_capacitySharingWeekendDistinction` | CheckBox | **Verschil week & weekend** (LabelText; capitalized — old: 'verschil week & weekend') | linked var `b_capacitySharingContractWeekendDistinction`, init false | | toggles Week/Weekend column visibility (12-line block) | live | CHANGED (label capitalization, font) |
| 2 | `rb_capacitySharingDeliveryOrFeedin` | RadioButtons | opties **Afname / Teruglevering / Beide** (was Delivery / Feed in / Both) | default 2 (=Beide, unchanged) | | read by `f_setCapacitySharingContract` / `f_checkCapacitySharingContract` (case 0=delivery, 1=feed-in, 2=both) | live | **CHANGED** — options translated to Dutch |
| 3 | `sl_capacitySharingWeekStartTime` | Slider | Start tijd (uur) | 0/24/1/8 | uur | `f_constructCapacitySharingArrays` | live | INHERITED |
| 4 | `sl_capacitySharingWeekendStartTime` | Slider | Start tijd (uur) | 0/24/1/8 | uur | idem (weekend col, hidden unless cb) | live | INHERITED |
| 5 | `sl_capacitySharingWeekEndTime` | Slider | Eind tijd (uur) | 0/24/1/20 | uur | idem | live | INHERITED |
| 6 | `sl_capacitySharingWeekendEndTime` | Slider | Eind tijd (uur) | 0/24/1/20 | uur | idem | live | INHERITED |
| 7 | `sl_capacitySharingWeekCapacity` | Slider | Capaciteit (kW) | 0/2000/10/100 | kW | idem | live | INHERITED |
| 8 | `sl_capacitySharingWeekendCapacity` | Slider | Capaciteit (kW) | 0/2000/10/100 | kW | idem | live | INHERITED |
| 9 | `button_confirmCapacitySharingContract` | **composite group** (20,290; teal rect 220×34 + `txt_confirmCapacitySharingContract`) | **Voltooi capaciteitsdeling contract** | | | OnClickCode: silent `traceln` guards on start==end (week AND weekend) → `f_constructCapacitySharingArrays` → `f_checkCapacitySharingContract` → `f_setCapacitySharingContract` → `f_setTab(HUB)` → `f_resetCapacitySharingSettings` → `zero_Interface.f_resetSettings()` → **NEW `gr_removeCapacitySharingContracts.setVisible(true)`** → `f_setScenarioToCustom` unless scenario run | live | **CHANGED** — was native Control:Button `button_confirm_capacitySharingContract` |
| 10 | `button_cancelCapacitySharging` | **composite group** (280,290; white/pink rect 100×34 + `txt_cancelCapacitySharging`) | **Annuleer** (was 'Cancel') | | | OnClickCode: `f_setTab(HUB); f_resetCapacitySharingSettings();` | live | **CHANGED** — was native `button_cancel_capacitySharging`; 'Sharging' typo preserved in the new group/rect/text names |

Week/Weekend column headers `txt_capacitySharingWeek` (175,155) / `txt_capacitySharingWeekend` (296,155), PresentationFlag=false until checkbox — unchanged pattern; the duplicated 12-line show/hide block now lives in the checkbox ActionCode AND in `gr_energieHubButton`'s OnClickCode (re-apply-on-entry semantics preserved).

**COUNT RECONCILES: 12** `<Control>` elements in Level.level.xml = 8 live (gr_nfatoSettings: 6 Slider + 1 CheckBox + 1 RadioButtons) + 4 parked with ExcludeFromBuild in `gr_hubSlidersOld` (Buttons `button_add_capacitySharingContract`, `button_remove_capacitySharingContracts`, `button_createEnergyHub`, `button_loadScenario`) — matches delta 14→12; the −2 are the confirm/cancel natives replaced by composites.

### OL_UIMode coupling (EHUB / EHUBSELECTION / CAPACITY_SHARING_SELECTION)

The tab no longer owns any selection-mode boolean; all map-click routing runs through Zero_Interface's central `v_currentUIMode` (OL_UIMode, owned by the digital_twin_results library):

- **CAPACITY_SHARING_SELECTION** — entered by `gr_energieHubButton` ("Voeg non-firm ATO toe"). While active, `Zero_Interface.f_clickOnMap` routes every GIS click to `uI_Tabs.pop_tabEHub.get(0).f_checkGISRegion(clickx, clicky)` (CHANGED body ::1722256365459), which picks receiving then sending GC and on the second pick sets `uI_Tabs.zero_Interface.v_currentUIMode = OL_UIMode.DEFAULT` (was `b_inCapacitySharingSelectionMode = false`). `f_resetCapacitySharingSettings` (CHANGED body ::1722256365483; fired by Annuleer and after Voltooi) also resets to DEFAULT and clears `v_recievingGC`/`v_sendingGC`.
- **EHUBSELECTION** — entered by `zero_Interface.f_startEnergyHubConfiguration()` (called from `button_startEHub` and inside the scenario-load thread): pauses simulation, sets mode, shows forced-click screen + filter interface. While in EHUBSELECTION, `f_clickOnMap` shares the FILTER case (manual filter GC select / grid-loop / neighborhood). `f_cancelEnergyHubConfiguration()` → DEFAULT.
- **EHUB** — set by `zero_Interface.f_finalizeEnergyHubConfiguration()` (only from EHUBSELECTION): moves scenario buttons + map into the E-hub dashboard view (`va_EHubDashboard`), copies the coop to `uI_EnergyHub`, then EHUBSELECTION→EHUB and `uI_EnergyHub.f_initializeEnergyHubDashboard()`. Several Zero_Interface guards key on `!= OL_UIMode.EHUB` / `!= EHUBSELECTION` for styling/selection.
- Do NOT port the `*_OUD` copies of these Zero_Interface functions (parked mid-refactor backups) nor `gr_hubSlidersOld`.

### Behavioral changes to carry / not to lose

1. **AdditionalClassCode accessors defanged (NEW)**: `getButton_remove_nfato()` and `getButton_createEnergyHub()` now `return null;` (bodies commented out); only `getGroupHubSliders()` still returns `gr_hubSliders`. Zero_Interface's `f_resetSpecialSlidersAndButtons` null-guards the accessor, so the old reset re-entrancy (programmatically firing the remove-contracts button, which itself called `f_resetSettings`) is now a **no-op**: a global reset NO LONGER clears capacity-sharing contracts. Deliberate or not, this is a behavior change vs old baseline — flag to owner.
2. The remove-contracts affordance moved from "always-present native button, disabled until used" to "hidden composite chip (`Verwijder alles`), revealed only after a confirm in this session" — after a snapshot load or page re-init the chip is hidden again even if contracts exist (visibility is not derived from engine state; `f_updateSliders_EHub` is still empty).
3. New access gate on all three main actions: `zero_Interface.user.GCAccessType == OL_UserGCAccessType.FULL` (new user-model dependency) AND `!settings.isPublicModel()`.
4. Silent-failure validation preserved: Voltooi's start==end guards still only `traceln`; the weekend guard still reads the weekend sliders even when the column is hidden (deadlock trap when equalized then unticked). `f_checkCapacitySharingContract` still hard-throws IllegalStateException when fewer than two distinct GCs are selected, and still mixes 'Capacity Sharing' / 'Non-Firm ATO' wording in error screens. Preserve verbatim.
5. Name typos preserved and propagated: `Sharging`, `v_recievingGC`.

### Onzekerheden

1. ~~tabMobility added/removed shape counts~~ **RESOLVED by G2 verification**: an independent Id→Name pairing diff of both Level.level.xml files gives exactly **+45 added / −4 removed** (97 unique old names, 138 unique new, no duplicates); the full added list matches §Valkuilen 9 as corrected. REMAKE_DELTA §0's +46/−5 is wrong.
2. **Double OnClickCode on `gr_scenarioLoadingButton`**: the group carries the full load-scenario flow, but its inner full-size `rect_backgroundLoadScenario` carries its own `OnClickCode: zero_Interface.f_startEnergyHubConfiguration();` (looks like a copy-paste from button_startEHub). Which handler AnyLogic fires on a click inside the rect (shape, group, or both) I did not verify at runtime; if the rect's fires (alone or first), the "Scenario laden" button starts a plain EHub configuration instead of / before the load flow. Needs a runtime check or owner confirmation before porting the click contract.
3. **`im_arrowLeft` in tabEHub's page indicator has NO OnClickCode** (the oval beneath it has `f_previousPage()`), while `im_arrowRight` duplicates `f_nextPage()` on both image and oval. Whether a click exactly on the left glyph falls through to the oval is unverified; moot today (indicator hidden at 1 page) but will matter the moment a custom page is added.
4. `f_setCapacitySharingContract`'s comments still call radio cases Delivery/Feed In/Both while the UI now says Afname/Teruglevering/Beide — I assumed index mapping 0=Afname(delivery), 1=Teruglevering(feed-in), 2=Beide(both) is unchanged (DefaultValueCode 2 on both sides supports this), but no runtime confirmation.
5. The `t_capacitySharingRecievingGC` initial-vs-reset wording mismatch ("Klik het bedrijf…" vs "Klik op een gebouw…") — unclear whether the new wording or the reset wording is the intended final copy.
6. The empty groups `gr_householdSettings_loadingStrategy`/`gr_householdSettings_sharedElectric` in households1: placeholders for upcoming controls or leftovers? No code references anywhere in the agent; treat as non-shipping until the owner says otherwise.
7. Provenance of the "7 blocked company-vehicle sliders / infinite loop" rule: I verified the loop-bearing algorithms are unchanged in the remake (byte-identical setters and swap helpers, cf. `docs/ui/kits/B_voertuigen.json` which documents the same 8 collection-wide functions), but I did not find the original infinite-loop incident write-up in the docs tree; the do-not-expose status is carried here as the orchestrator's standing instruction, not re-derived from a source document.

---

## Verification (G2 independent, 2026-07-25)

Re-derived from source by a reader≠writer verifier (remake: `scratchpad\il-remake\_alp\Agents\{tabMobility,tabEHub}`; old baseline: `C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\Agents\...`).

**Counts reconciled (10/10):**

| claim | spec | re-derived | verdict |
|---|---|---|---|
| tabMobility named shapes | 97→138 | 97→138 (Id-count both files) | ✓ |
| tabMobility add/remove by name | +45/−4 | +45/−4 exact (Id→Name diff; full lists match) | ✓ (delta doc's +46/−5 wrong) |
| tabMobility controls | 19→19 | 19→19 (13 Slider + 3 CheckBox + 3 ComboBox, both sides) | ✓ |
| tabMobility functions | 44→46 | 44→46 ALCODESTART bodies; added/removed/changed sets match exactly | ✓ |
| tabMobility page add-order | hh1,hh2,co1,co2,custom | verbatim in ::1777644430745 | ✓ |
| tabEHub named shapes | 32→71, +42/−3 | 32→71, +42/−3 (removed: `button_cancel_capacitySharging`, `button_confirm_capacitySharingContract`, `rect_nfatoSettings`) | ✓ |
| tabEHub controls | 14→12 (8 live) | 14→12 (new: 6 Slider + 1 CheckBox + 1 RadioButtons + 4 Button; the 4 Buttons carry ExcludeFromBuild) | ✓ |
| tabEHub ExcludeFromBuild flags | 5 | 5 | ✓ |
| tabEHub functions | 7→14 (+7/0, 2 changed) | 7→14; added = page-system septet; changed = `f_checkGISRegion`, `f_resetCapacitySharingSettings` | ✓ |
| tabEHub page add-order | gr_hubSliders, custom hook | verbatim in ::1780125279830 | ✓ |

**Spot-checks (10 control rows, end-to-end — id exists, label verbatim, bound fn defined, range, status): all pass.** `sl_householdPrivateEVs_pct` (0/100/1/0, 'Aandeel Elektrisch', `f_setVehiclesPrivateParking`), `cb_householdChargingStrategyPrivateParkedCars` (5 options verbatim incl. 'Gevarieerd' sentinel + Netbewust→BALANCE_LOCAL), `cb_householdActivateV2GPrivateParkedCars` (190,−18; `f_activateV2G`), `sl_householdChargersThatSupportV1G_pct` ('Laadpalen met V1G', `f_setV1GChargerCapabilities`), `sl_companiesMobilityDemandReduction_pct` (**−50/50** confirmed, 'Besparing transport', `f_setDemandReduction`), `sl_companiesElectricTrucks_pct` (`f_setVehicleSliders(0,…)` + `f_setElectricTrucks`), `cb_setChargingAttitude` (Y=850, 4 options verbatim, outside pages), `rb_capacitySharingDeliveryOrFeedin` (Afname/Teruglevering/Beide, default 2), `sl_capacitySharingWeekCapacity` (0/2000/10/100 — note: no ActionCode on the capacity/time sliders; they are *read* by `f_constructCapacitySharingArrays` at confirm time, as the table's "bound fn" column intends), `cb_capacitySharingWeekendDistinction` (LabelText `Verschil week &amp; weekend`, entity-encoded).

**Hazard/slice checks confirmed:** min/max copy-paste bug on companies1 — BOTH `txt_min` and `txt_max` `…pct4` read `sl_householdPublicChargers_pct` ✓; `…pct7` pair reads `sl_companiesHydrogenTrucks_pct` ✓; `f_updateMobilitySliders_households1` is byte-identical to old `f_updateMobilitySliders_households` (double-update hazard real) ✓; all 7 do-not-expose company-vehicle sliders have `Enabled=true`, no VisibleCode, no EnableExpression (fully exposed in AnyLogic, rule remains LUX-side) ✓; engine setters unchanged (function-body diff shows only the 4 updater adds / 2 removes / 2 changed) ✓; `getButton_remove_nfato()`/`getButton_createEnergyHub()` return null ✓; new bindings resolve: `uI_EnergyHub.f_loadScenarioButtonAction` defined in UI_EnergyHub/Code/Functions.java, `f_startEnergyHubConfiguration` in Zero_Interface, `CAPACITY_SHARING_SELECTION` present in `gr_energieHubButton` OnClickCode ✓; double-OnClick hazard on `rect_backgroundLoadScenario` (`zero_Interface.f_startEnergyHubConfiguration();`) confirmed present ✓.

**Errors found + fixed in this spec (3):**
1. Min/max label count was stated as **24**; source has **26** (13 min + 13 max, one pair per slider, suffixes ''..12). Fixed in Valkuilen 3 and 9.
2. Valkuilen 9 listed `txt_privateParkedCars` and `txt_publicChargePoints` as *added* shapes; both exist in the old baseline with identical text — removed from the added list (added list now itemizes to exactly 45).
3. Onzekerheid 1 (add/remove one-off vs REMAKE_DELTA) resolved: +45/−4 is exact; delta doc is the erroneous side.

**Residual uncertainties (unchanged, not resolvable from static source):** Onzekerheden 2–7 stand — in particular the runtime click-dispatch question on `gr_scenarioLoadingButton` (group vs inner rect handler) and the `im_arrowLeft` missing OnClickCode in tabEHub's indicator remain unverified at runtime. Additionally noted by this pass: the gr_nfatoSettings capacity/time sliders have no ActionCode at all (pure read-at-confirm), so any LUX port that expects per-change callbacks on them would be inventing behavior.
