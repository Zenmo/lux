// THE STRING-EXTRACTION TABLE (marathon plan, Track G4 standing constraint: "every label goes through the
// string-extraction table from screen one; zero hardcoded UI strings outside the table"). Both columns ship:
// A-16 (25 Jul 2026) filled the English column for all 238 rows, and the header carries an NL/EN switch.
//
// Provenance of the Dutch: labels marked "remake" are VERBATIM from the UI-remake sources —
//   `zero_results_UI@main_UI-remake` → `_alp/Agents/UI_Results/Variables.xml`
//   (`map_resultsUIModeToName`, `map_chartTypeToName`) and `_alp/.../Levels/Level.level.xml` (header TextCode),
//   plus `Code/Functions.java` → `f_setSelectedObjectText` for the selected-object phrasings.
// Labels marked "lux2" have no remake counterpart (charts the remake's OL_ChartTypes enum does not contain,
// or KPI tiles that live in the redesigned tile dashboard) and keep the wording this frontend already used.
//
// Adding a label: add a row here, then read it with `t('<key>')`. Never inline a user-visible string in a
// component — an empty `en` is fine (it falls back to Dutch), a missing row is not.
//
// THE DUTCH COLUMN IS FROZEN for every row marked "remake": it is verbatim source text and changing it would
// silently break the parity claim. Translations go in the `en` column only.

import { langState, setLanguage } from './lang.svelte'
import type { Lang } from './lang.svelte'

export type { Lang }

export interface LabelRow {
  /** Dutch — the shipping language, and for "remake" rows verbatim from the AnyLogic source. */
  readonly nl: string
  /** English — `t()` falls back to `nl` while a row is still empty. */
  readonly en: string
}

export const LABELS = {
  // --- Results header (remake: gr_resultsUIHeader) ---------------------------------------------------------
  /** remake — Levels TextCode: "Je bekijkt nu naar resultaten van: " + v_selectedObjectText */
  'results.header.viewing': { nl: 'Je bekijkt nu naar resultaten van: ', en: 'You are now viewing results for: ' },
  /** remake — the header's design-time text for the whole-area default */
  'results.scope.area': { nl: 'het volledige gebied', en: 'the whole area' },
  /** remake — f_setSelectedObjectText: BAG-ids ("verblijfsobject."/"pand.") are not shown raw */
  'results.scope.genericConnection': { nl: 'een generieke aansluiting', en: 'a generic grid connection' },
  /** remake — f_setSelectedObjectText: GRIDNODE scope */
  'results.scope.gridNodePrefix': { nl: 'transformatorstation : ', en: 'substation : ' },
  'results.header.modeGroup': { nl: 'Resultaten: welke soort', en: 'Results: which kind' },
  'results.header.chartGroup': { nl: 'Resultaten: welke grafiek', en: 'Results: which chart' },
  'results.header.recomputing': { nl: 'herrekenen…', en: 'recomputing…' },

  // --- Mode buttons (remake: map_resultsUIModeToName) ------------------------------------------------------
  /** remake */
  'results.mode.energy': { nl: 'Energie', en: 'Energy' },
  /** remake — NB: "Financieel", not "Kosten" */
  'results.mode.economic': { nl: 'Financieel', en: 'Financial' },
  /** remake */
  'results.mode.sustainability': { nl: 'Duurzaamheid', en: 'Sustainability' },

  // --- Chart-slot buttons (remake: map_chartTypeToName) ----------------------------------------------------
  /** remake — OL_ChartTypes.PROFILES */
  'results.chart.profielen': { nl: 'Profielen', en: 'Profiles' },
  /** remake — OL_ChartTypes.BAR_TOTALS */
  'results.chart.aansluitingen': { nl: 'Totalen', en: 'Totals' },
  /** remake — OL_ChartTypes.LOAD_DURATION_CURVES */
  'results.chart.netbelasting': { nl: 'Netbelasting', en: 'Grid load' },
  /** remake — OL_ChartTypes.SANKEY */
  'results.chart.sankey': { nl: 'Energie stromen', en: 'Energy flows' },
  /** remake — OL_ChartTypes.BATTERY */
  'results.chart.batteries': { nl: 'Opslag', en: 'Storage' },
  /** remake — OL_ChartTypes.GTO */
  'results.chart.gto': { nl: 'GTO', en: 'GTO' },
  /** remake — OL_ChartTypes.GESPREKSLEIDRAAD */
  'results.chart.gespreksleidraad': { nl: 'Leidraad', en: 'Guide' },
  /** remake — OL_ChartTypes.ENERGY_COSTS */
  'results.chart.energyCosts': { nl: 'Energie kosten', en: 'Energy costs' },
  /** remake — OL_ChartTypes.CONNECTION_COSTS */
  'results.chart.connectionCosts': { nl: 'Aansluiting', en: 'Connection' },
  /** remake — OL_ChartTypes.CAPEX_AND_OPEX */
  'results.chart.capexOpex': { nl: 'CAPEX', en: 'CAPEX' },
  /** remake — OL_ChartTypes.TOTAL_COSTS */
  'results.chart.totalCosts': { nl: 'Totaal', en: 'Total' },
  /** remake — OL_ChartTypes.CO2 */
  'results.chart.co2': { nl: 'CO2 Uitstoot', en: 'CO2 emissions' },
  /** lux2 — ChartBalans has no OL_ChartTypes entry in the remake (folded into BAR_TOTALS there) */
  'results.chart.balans': { nl: 'Balans', en: 'Balance' },
  /** lux2 — the asset-flow breakdown this frontend added on top of ChartProfielen */
  'results.chart.apparaten': { nl: 'Apparaten', en: 'Devices' },
  /** lux2 — ChartGelijktijdigheid has no OL_ChartTypes entry */
  'results.chart.gelijktijdigheid': { nl: 'Gelijktijdigheid', en: 'Coincidence' },
  /** lux2 — KPISUMMARY is in no remake mode list; the tiles live in the always-on strip */
  'results.chart.kpiSummary': { nl: 'Kengetallen', en: 'Key figures' },

  // --- KPI strip (remake: the redesigned KPISummary tiles; wording kept from lux2) -------------------------
  'results.kpi.production': { nl: 'Productie', en: 'Production' },
  'results.kpi.consumption': { nl: 'Verbruik', en: 'Consumption' },
  'results.kpi.import': { nl: 'Import', en: 'Import' },
  'results.kpi.export': { nl: 'Export', en: 'Export' },
  'results.kpi.selfConsumption': { nl: 'Zelfconsumptie', en: 'Self-consumption' },
  'results.kpi.selfSufficiency': { nl: 'Zelfvoorziening', en: 'Self-sufficiency' },
  /** G3-U0: this tile is all-carrier (ChartKPISummary f_setKPIs r.42) while Productie/Verbruik above it are
   *  electricity-only — the scope difference is stated on the tile until the Verbruik dossier's A-D choice lands. */
  'results.kpi.selfSufficiencyContext': { nl: 'over alle energiedragers', en: 'across all energy carriers' },
  'results.kpi.balanceClosure': { nl: 'Balanssluiting', en: 'Balance closure' },
  'results.kpi.balanceClosureContext': { nl: 'import + productie − (export + verbruik + Δopslag)', en: 'import + production − (export + consumption + Δstorage)' },

  // --- Slider pages (remake: gr_pageIndicator / f_updatePageIndicator) -------------------------------------
  /** remake — f_updatePageIndicator: t_pageIndicator.setText("Pagina " + (i+1) + "/" + n) */
  'controls.page.prefix': { nl: 'Pagina ', en: 'Page ' },
  'controls.page.previous': { nl: 'Vorige pagina', en: 'Previous page' },
  'controls.page.next': { nl: 'Volgende pagina', en: 'Next page' },

  // --- Empty / blocked states ------------------------------------------------------------------------------
  'results.chart.sourcePrefix': { nl: 'Bron: ', en: 'Source: ' },
  'results.chart.noEngineData': { nl: 'nog geen engine-data', en: 'no engine data yet' },

  // --- Map overlays (remake: gr_mapOverlayButtons / map_mapOverlayTypeToName, OL_MapOverlayTypes) -----------
  // The eight button texts are verbatim from `Variables.xml`; the source embeds a literal "\n" in three of
  // them ("Elektr. \n consumptie", "Parkeer-\ntype", "Energie\nlabel") purely because AnyLogic text shapes do
  // not wrap — CSS does, so the break is dropped and the words are kept.
  /** remake — the `Lagen` collapse toggle above the 8-slot strip (txt_mapOverlayButtonOpening) */
  'map.overlay.toggle': { nl: 'Lagen', en: 'Layers' },
  'map.overlay.group': { nl: 'Kaartlagen', en: 'Map layers' },
  /** remake — gr_legenda header, verbatim uppercase */
  'map.overlay.legendTitle': { nl: 'LEGENDA', en: 'LEGEND' },
  /** remake — OL_MapOverlayTypes.DEFAULT */
  'map.overlay.default': { nl: 'Standaard', en: 'Default' },
  'map.overlay.default.note': { nl: 'Alle panden in de LUX-accentkleur; geen waarde-codering.', en: 'All buildings in the LUX accent colour; no value coding.' },
  /** remake — OL_MapOverlayTypes.ELECTRICITY_CONSUMPTION ("Elektr. \n consumptie") */
  'map.overlay.electricityConsumption': { nl: 'Elektr. consumptie', en: 'Electr. consumption' },
  'map.overlay.electricityConsumption.note': { nl: 'Jaarverbruik per pand uit de doorrekening (som van zijn aansluitingen).', en: 'Annual consumption per building from the model run (the sum of its grid connections).' },
  /** remake — OL_MapOverlayTypes.PV_PRODUCTION */
  'map.overlay.pvProduction': { nl: 'PV opwek', en: 'PV generation' },
  'map.overlay.pvProduction.note': { nl: 'Jaaropwek per pand. De API serveert geen opgesteld vermogen (kWp), dus de kWp-drempel van het origineel is omgerekend met 0,9 MWh per kWp per jaar.', en: 'Annual generation per building. The API does not serve installed capacity (kWp), so the original kWp threshold is converted using 0.9 MWh per kWp per year.' },
  /** remake — OL_MapOverlayTypes.GRID_NEIGHBOURS */
  'map.overlay.gridNeighbours': { nl: 'Netburen', en: 'Grid neighbours' },
  'map.overlay.gridNeighbours.note': { nl: 'Eén kleur + één nummer per netlus (ouderketen tot het MS-station).', en: 'One colour + one number per grid loop (parent chain up to the MV substation).' },
  /** remake — OL_MapOverlayTypes.CONGESTION */
  'map.overlay.congestion': { nl: 'Congestie', en: 'Congestion' },
  'map.overlay.congestion.note': { nl: 'Belastingsgraad van de trafo achter het pand: piek gedeeld door capaciteit.', en: 'Load factor of the transformer behind the building: peak divided by capacity.' },
  /** remake — OL_MapOverlayTypes.ENERGY_LABEL ("Energie\nlabel") */
  'map.overlay.energyLabel': { nl: 'Energielabel', en: 'Energy label' },
  'map.overlay.energyLabel.note': { nl: 'De engine kent het label (p_energyLabel A–G), maar /results serveert het niet. Uitgeschakeld tot de backend het meestuurt.', en: 'The engine knows the label (p_energyLabel A–G), but /results does not serve it. Disabled until the backend sends it along.' },
  /** remake — OL_MapOverlayTypes.PARKING_TYPE ("Parkeer-\ntype") */
  'map.overlay.parkingType': { nl: 'Parkeertype', en: 'Parking type' },
  'map.overlay.parkingType.note': { nl: 'De loader kent eigen oprit per woning, maar /results serveert het niet. Uitgeschakeld tot de backend het meestuurt.', en: 'The loader knows whether a home has its own driveway, but /results does not serve it. Disabled until the backend sends it along.' },
  /** remake — OL_MapOverlayTypes.CUSTOM; the placeholder text is verbatim, projects must override it */
  'map.overlay.custom': { nl: 'OVERSCHRIJF DIT VELD', en: 'OVERWRITE THIS FIELD' },
  'map.overlay.custom.note': { nl: 'Lege haak voor projectspecifieke kleuring; dit project vult hem niet in.', en: 'An empty hook for project-specific colouring; this project does not fill it in.' },
  /** remake — f_setMapOverlay error string for ELECTRICITY_CONSUMPTION / CONGESTION without a year run */
  'map.overlay.needsYearRun': { nl: 'Dit overzicht wordt pas beschikbaar na het uitvoeren van een jaarsimulatie. In plaats daarvan is de standaard kaart geselecteerd.', en: 'This overview only becomes available after running a year simulation. The default map has been selected instead.' },
  'map.overlay.unknown': { nl: 'onbekend / geen waarde', en: 'unknown / no value' },
  'map.overlay.loopPrefix': { nl: 'Lus ', en: 'Loop ' },
  'map.overlay.rankHint': { nl: 'Nummer op het pand = klasse uit deze legenda (niet alleen kleur).', en: 'The number on the building = the class from this legend (not colour alone).' },
  /** remake — rb_mapOverlayLegend_congestion header + its three options, verbatim */
  'map.overlay.congestion.direction': { nl: 'Type belasting:', en: 'Load type:' },
  'map.overlay.congestion.afname': { nl: 'Afname', en: 'Offtake' },
  'map.overlay.congestion.teruglevering': { nl: 'Teruglevering', en: 'Feed-in' },
  'map.overlay.congestion.beide': { nl: 'Beide', en: 'Both' },

  // --- Multi-GC building click (remake: f_selectBuilding / gr_multipleBuildingInfo, spec §8) ----------------
  /** remake — f_selectBuilding, >1 GC: "Pand met " + N + " adressen: " + b.p_id */
  'map.building.multiTitle': { nl: 'Pand met {n} adressen: {id}', en: 'Building with {n} addresses: {id}' },
  'map.building.pickerHint': { nl: 'Kies een adres, of bekijk het pandtotaal.', en: 'Pick an address, or view the building total.' },
  /** remake — index 0 is the building total: a temporary coop over ALL contained connections */
  'map.building.accumulated': { nl: 'Alle adressen samen', en: 'All addresses together' },
  /** remake — verbatim status text of index 0 (source spelling "addressen" kept) */
  'map.building.accumulatedStatus': { nl: 'Je kijkt naar de som van alle {n} addressen in dit pand', en: 'You are looking at the sum of all {n} addresses in this building' },
  /** remake — button_nextBuilding */
  'map.building.next': { nl: 'Volgend adres', en: 'Next address' },
  /** remake — button_previousBuilding */
  'map.building.previous': { nl: 'Vorig adres', en: 'Previous address' },
  /** remake — f_switchSelectedGCInBuilding status text, "has address" branch */
  'map.building.viewingConnection': { nl: 'Je kijkt naar: de aansluiting van {address}', en: 'You are looking at: the grid connection of {address}' },
  /** remake — f_switchSelectedGCInBuilding status text, fallback branch */
  'map.building.viewingNth': { nl: 'Je kijkt naar het {k}e adres in het geselecteerde pand', en: 'You are looking at address no. {k} in the selected building' },
  /** remake — f_selectBuilding address fallback */
  'map.building.unknownAddress': { nl: 'Onbekend adres', en: 'Unknown address' },
  'map.building.notInEngine': { nl: 'geen engine-aansluiting', en: 'no engine connection' },
  'map.building.close': { nl: 'Sluiten', en: 'Close' },
  'map.selection.clear': { nl: 'Selectie wissen', en: 'Clear selection' },

  // --- Building-total (coop) scope in the results panel -----------------------------------------------------
  /** the header sentence's object for a whole building, mirroring results.scope.gridNodePrefix */
  'results.scope.buildingPrefix': { nl: 'pand : ', en: 'building : ' },
  'scope.coop.title': { nl: 'Pand (alle aansluitingen)', en: 'Building (all grid connections)' },
  'scope.coop.members': { nl: '{n} aansluitingen samengeteld door de engine', en: '{n} grid connections aggregated by the engine' },
  'scope.coop.peakNote': { nl: 'De piek is de collectieve piek van de engine, niet de som van de losse pieken.', en: 'The peak is the collective peak of the engine, not the sum of the individual peaks.' },

  // --- GC filter / group select (remake: gr_filterInterface, spec §6; OL_FilterOptionsGC) -------------------
  // The ten option names are VERBATIM from `Zero_Interface/Variables.xml` → `map_filterOptionUINames`
  // (r.2668-2679); the panel/button texts from `Levels/Level.level.xml` and the `f_*` bodies that write them.
  /** remake — gr_filterInterface header */
  'filter.panel.title': { nl: 'MAAK EEN SELECTIE VAN GEBOUWEN', en: 'SELECT A SET OF BUILDINGS' },
  /** remake — sub-header above cb_filterOptions */
  'filter.panel.optionsHeader': { nl: 'Filteropties', en: 'Filter options' },
  /** remake — the header above t_activeFilters (the old build's TextCode read "Actieve filters:") */
  'filter.panel.activeHeader': { nl: 'Active filters', en: 'Active filters' },
  /** old build — txt_activeFilters TextCode, empty branch (kept: the remake header is static, this line is not) */
  'filter.panel.noneActive': { nl: 'Geen Actieve Filters.', en: 'No active filters.' },
  /** remake — cb_filterOptions placeholder at index 0; the combo snaps back to it after every pick */
  'filter.panel.placeholder': { nl: '-', en: '-' },
  'filter.panel.open': { nl: 'Filters', en: 'Filters' },
  'filter.panel.close': { nl: 'Filterpaneel sluiten', en: 'Close filter panel' },
  'filter.panel.matchCount': { nl: '{n} aansluitingen in de selectie', en: '{n} grid connections in the selection' },
  'filter.panel.census': { nl: '{n} aansluitingen', en: '{n} grid connections' },
  'filter.panel.blockedHeader': { nl: 'Nog niet beschikbaar', en: 'Not available yet' },
  'filter.panel.extraHeader': { nl: 'Op gemeten waarden (lux2)', en: 'By measured values (lux2)' },
  /** remake — button_clearFilters caption (sibling text7) */
  'filter.button.clearAll': { nl: 'Verwijder alle filters', en: 'Remove all filters' },
  /** remake — button_manualFilterSelection design-time label */
  'filter.button.manual': { nl: 'Handmatige selectie', en: 'Manual selection' },
  /** remake — button_manualFilterSelection runtime LabelCode while manual mode is on */
  'filter.button.manualDone': { nl: 'Selectie voltooien', en: 'Finish selection' },
  /** remake — button_removeManualSelection */
  'filter.button.clearManual': { nl: 'Wis handmatige selectie', en: 'Clear manual selection' },
  /** remake — f_setForcedClickScreenTitleText on entering FILTER mode, verbatim uppercase */
  'filter.title.mode': { nl: 'FILTERMODUS', en: 'FILTER MODE' },
  /** remake — txt_filterOverlayBlockExplanation (source embeds a literal "\n"; CSS wraps, so it is dropped) */
  'filter.overlay.blockExplanation': { nl: 'In filtermodus kun je geen scenario instelling aanpassen', en: 'In filter mode you cannot change a scenario setting' },
  /** remake — f_applyFilter forced-click prompt, GRIDTOPOLOGY_SELECTEDLOOP with no loop picked */
  'filter.prompt.loop': { nl: 'Selecteer een lus', en: 'Select a loop' },
  /** remake — same, SELECTED_NEIGHBORHOOD */
  'filter.prompt.neighbourhood': { nl: 'Selecteer een buurt', en: 'Select a neighbourhood' },
  /** remake — button_manualFilterSelection turns the forced-click message on with this text */
  'filter.prompt.manual': { nl: '(De)Selecteer gebouwen', en: '(De)select buildings' },
  /** remake — f_applyFilter error screen when a non-interactive filter returns zero */
  'filter.error.noResults': { nl: 'Geselecteerde filter geeft geen resultaten. De filter is gedeactiveerd.', en: 'The selected filter returns no results. The filter has been deactivated.' },
  /** remake — t_selectedGridLoop TextCode, three branches, verbatim */
  'filter.status.loopOne': { nl: 'Geselecteerde lus: {id}', en: 'Selected loop: {id}' },
  'filter.status.loopMany': { nl: 'Meerdere lussen geselecteerd.', en: 'Several loops selected.' },
  'filter.status.loopNone': { nl: 'Geen lus geselecteerd.', en: 'No loop selected.' },
  /** remake — t_selectedNBh TextCode, the buurt equivalents, verbatim */
  'filter.status.nbhOne': { nl: 'Geselecteerde buurt: {id}', en: 'Selected neighbourhood: {id}' },
  'filter.status.nbhMany': { nl: 'Meerdere buurten geselecteerd.', en: 'Several neighbourhoods selected.' },
  'filter.status.nbhNone': { nl: 'Geen buurt geselecteerd.', en: 'No neighbourhood selected.' },
  'filter.status.manualCount': { nl: '{sel} handmatig toegevoegd · {des} afgevinkt', en: '{sel} added by hand · {des} unticked' },

  // --- Filter option names (remake: map_filterOptionUINames, verbatim) --------------------------------------
  /** remake — OL_FilterOptionsGC.HOUSES */
  'filter.option.houses': { nl: 'Woonhuizen', en: 'Houses' },
  'filter.option.houses.note': { nl: 'Het GC-type uit de engine (GCHouse) — sinds G3-U6 staat het in /results, dus dit is de test van het origineel zelf, geen benadering.', en: 'The GC type from the engine (GCHouse) — since G3-U6 it is in /results, so this is the test of the original itself, not an approximation.' },
  /** remake — OL_FilterOptionsGC.COMPANIES */
  'filter.option.companies': { nl: 'Bedrijfspanden', en: 'Business premises' },
  'filter.option.companies.note': { nl: 'Het GC-type uit de engine (GCUtility), rechtstreeks uit /results.', en: 'The GC type from the engine (GCUtility), straight from /results.' },
  /** remake — OL_FilterOptionsGC.DETAILED */
  'filter.option.detailed': { nl: 'Met bekende data', en: 'With known data' },
  'filter.option.detailed.note': { nl: 'De engine kent p_owner.p_detailedCompany, maar /results serveert geen eigenaar. Uitgeschakeld tot de backend het meestuurt.', en: 'The engine knows p_owner.p_detailedCompany, but /results serves no owner. Disabled until the backend sends it along.' },
  /** remake — OL_FilterOptionsGC.NONDETAILED */
  'filter.option.nonDetailed': { nl: 'Met geschatte data', en: 'With estimated data' },
  'filter.option.nonDetailed.note': { nl: 'De keerzijde van "Met bekende data" — zelfde ontbrekende veld, zelfde blokkade.', en: 'The flip side of "With known data" — same missing field, same blocker.' },
  /** remake — OL_FilterOptionsGC.HAS_PV */
  'filter.option.hasPv': { nl: 'Met zonnepanelen', en: 'With solar panels' },
  'filter.option.hasPv.note': { nl: 'AFGELEID: de engine test op een actieve PV-assetstroom; hier op jaaropwek > 0. De tweede helft van de test — de slider-zonneparken buiten de selectie houden — is wél exact: isSliderGC en het ontbreken van een GIS-object komen sinds G3-U6/U5 uit de engine.', en: 'DERIVED: the engine tests for an active PV asset flow; here it tests annual generation > 0. The second half of the test — keeping the slider solar farms out of the selection — IS exact: isSliderGC and the absence of a GIS object have come from the engine since G3-U6/U5.' },
  /** remake — OL_FilterOptionsGC.HAS_TRANSPORT */
  'filter.option.hasTransport': { nl: 'Met voertuigen', en: 'With vehicles' },
  'filter.option.hasTransport.note': { nl: 'De engine kent c_vehicleAssets per aansluiting, maar /results serveert geen assetlijst. Per aansluiting op te vragen via /scope — 225 losse calls, dus niet als bulkfilter.', en: 'The engine knows c_vehicleAssets per grid connection, but /results serves no asset list. It can be requested per connection via /scope — 225 separate calls, so not as a bulk filter.' },
  /** remake — OL_FilterOptionsGC.HAS_EV */
  'filter.option.hasEv': { nl: 'Met EV', en: 'With EV' },
  'filter.option.hasEv.note': { nl: 'Idem via c_electricVehicles. In het origineel bovendien onvolledig (ghost-EVs vallen erbuiten) — een bekende beperking, geen bug van deze port.', en: 'The same via c_electricVehicles. In the original it is incomplete as well (ghost EVs fall outside it) — a known limitation, not a bug of this port.' },
  /** remake — OL_FilterOptionsGC.GRIDTOPOLOGY_SELECTEDLOOP */
  'filter.option.gridLoop': { nl: "In de aangewezen 'lus'", en: "In the designated 'loop'" },
  'filter.option.gridLoop.note': { nl: 'Klik een pand op de kaart: de ouderketen tot het MS-station bepaalt de lus, en alle aansluitingen op die lus komen in de selectie.', en: 'Click a building on the map: the parent chain up to the MV substation determines the loop, and every grid connection on that loop enters the selection.' },
  /** remake — OL_FilterOptionsGC.SELECTED_NEIGHBORHOOD */
  'filter.option.neighbourhood': { nl: "In de aangewezen 'buurt'", en: "In the designated 'neighbourhood'" },
  'filter.option.neighbourhood.note': { nl: 'Vergt de REGION-GIS-objecten (buurten) van het model; /geo v2 serveert knopen, aansluitingen en gebouwen — geen regio\'s. Uitgeschakeld tot de backend ze meestuurt.', en: 'Requires the REGION GIS objects (neighbourhoods) of the model; /geo v2 serves nodes, grid connections and buildings — no regions. Disabled until the backend sends them along.' },
  /** remake — OL_FilterOptionsGC.MANUAL_SELECTION */
  'filter.option.manual': { nl: 'Handmatige selectie', en: 'Manual selection' },
  'filter.option.manual.note': { nl: 'Klik panden aan en uit op de kaart; werkt aftrekkend bovenop de andere filters.', en: 'Click buildings on and off on the map; it works subtractively on top of the other filters.' },
  /** lux2 — no remake counterpart; expanded per GC-class the dataset contains (G3-U6 `/results.type`) */
  'filter.option.gcType': { nl: 'Type aansluiting', en: 'Connection type' },
  'filter.option.gcType.note': { nl: 'lux2-eigen: de engine meldt per aansluiting zijn klasse. De remake-enum kent alleen woonhuis en bedrijfspand; deze regel opent de overige klassen die dit gebied echt bevat.', en: 'lux2-own: the engine reports the class of every grid connection. The remake enum knows only house and business premises; this row opens up the other classes this area really contains.' },
  /** lux2 — no remake counterpart; driven by the scalars /results does serve per connection */
  'filter.option.consumptionAbove': { nl: 'Verbruik boven…', en: 'Consumption above…' },
  'filter.option.consumptionAbove.note': { nl: 'lux2-eigen: jaarverbruik van de aansluiting boven de ingestelde drempel.', en: 'lux2-own: annual consumption of the grid connection above the set threshold.' },
  'filter.option.peakAbove': { nl: 'Piek afname boven…', en: 'Peak offtake above…' },
  'filter.option.peakAbove.note': { nl: 'lux2-eigen: piekafname van de aansluiting boven de ingestelde drempel.', en: 'lux2-own: peak offtake of the grid connection above the set threshold.' },
  'filter.option.netExporter': { nl: 'Netto teruglevering', en: 'Net feed-in' },
  'filter.option.netExporter.note': { nl: 'lux2-eigen: aansluitingen die over het jaar meer teruggeven dan afnemen.', en: 'lux2-own: grid connections that feed back more over the year than they take off.' },

  // --- Grouped results (the ad-hoc coop f_applyFilter builds over a selection of >1 connections) ------------
  'scope.selection.title': { nl: 'Selectie (groep aansluitingen)', en: 'Selection (group of grid connections)' },
  'results.scope.selectionPrefix': { nl: 'selectie : ', en: 'selection : ' },
  'filter.selection.header': { nl: 'Selectie', en: 'Selection' },
  'filter.selection.empty': { nl: 'Nog geen aansluitingen geselecteerd.', en: 'No grid connections selected yet.' },
  'filter.selection.more': { nl: '+{n} meer', en: '+{n} more' },
  'filter.selection.single': { nl: 'Eén aansluiting — de groepsresultaten vragen er minstens twee.', en: 'One grid connection — the group results need at least two.' },
  // --- G4-④ Bedrijfsscherm (remake: UI_company) -----------------------------------------------------------
  // The control LABELS are NOT here: they come from the server's /company catalogue, verbatim from the
  // AnyLogic Level XML (txt_GCCapacity "Contr. capaciteit (af.)" etc.). Only this screen's own chrome is.
  /** remake — the screen's title; "Bedrijf" is the UI_company subject */
  'company.title': { nl: 'Bedrijfsaansluiting', en: 'Business connection' },
  /** remake — text9 above cb_selectGC, verbatim */
  'company.selectConnection': { nl: 'Geselecteerde Aansluiting:', en: 'Selected connection:' },
  /** remake — button_returnToMainUI LabelText, verbatim */
  'company.back': { nl: 'Terug naar hoofdscherm', en: 'Back to main screen' },
  /** lux2 — the screen is only offered for company (GCUtility) connections */
  'company.notACompany': { nl: 'Dit is geen bedrijfsaansluiting — het bedrijfsscherm geldt alleen voor bedrijven.', en: 'This is not a business connection — the business screen applies to companies only.' },
  /** lux2 — the honest coverage sentence, shown on the screen itself and not only in the PR */
  'company.coverage': { nl: '{live} van {total} knoppen van dit scherm werken; {blocked} staan uit met reden.', en: '{live} of {total} controls on this screen work; {blocked} are switched off with a reason.' },
  /** lux2 — heading above the disabled controls */
  'company.blockedHeading': { nl: 'Nog niet beschikbaar', en: 'Not available yet' },
  /** lux2 — the audit toggle that reveals the source function behind every control */
  'company.showSources': { nl: 'Toon bronfuncties', en: 'Show source functions' },
  /** lux2 — recompute is running after a company edit */
  'company.recomputing': { nl: 'jaar wordt herrekend…', en: 'recomputing the year…' },
  /** remake — t_simulateYearToCalculateCostsSmall, verbatim */
  'company.simulateYear': { nl: "Simuleer jaar voor KPI's", en: 'Simulate a year for KPIs' },
  /** lux2 — the connection's own numbers, after the engine recomputed */
  'company.resultsHeading': { nl: 'Resultaten van deze aansluiting', en: 'Results for this grid connection' },
  /** remake — text1/2/3 of gr_TableConnectionCapacity, verbatim */
  'company.capacity.physical': { nl: 'Fysieke capaciteit', en: 'Physical capacity' },
  'company.capacity.delivery': { nl: 'Contract capaciteit afname', en: 'Contracted capacity offtake' },
  'company.capacity.feedin': { nl: 'Contract capaciteit teruglevering', en: 'Contracted capacity feed-in' },
  /** lux2 — the connection is paused in this scenario */
  'company.inactive': { nl: 'Deze aansluiting is niet actief in dit scenario — er zijn geen resultaten.', en: 'This grid connection is not active in this scenario — there are no results.' },
  /** lux2 — the server refused the batch (e.g. a contract above the physical capacity) */
  'company.rejected': { nl: 'De engine heeft deze waarde geweigerd', en: 'The engine refused this value' },

  // --- Grouped results with a hub origin (the same 'coop' scope, a different heading) -----------------------
  'scope.hub.title': { nl: 'Energiehub (deelnemers)', en: 'Energy hub (participants)' },
  'scope.contract.title': { nl: 'Capaciteitsdeling (twee aansluitingen)', en: 'Capacity sharing (two grid connections)' },

  // --- G4-⑤ Energy-hub configurator (remake: tabEHub gr_hubSliders + gr_nfatoSettings, UI_EnergyHub) --------
  // Rows marked "remake" are VERBATIM from `_alp/Agents/tabEHub/Levels/Level.level.xml` and
  // `Agents/UI_EnergyHub/…`, as `REMAKE_SPEC - tabMobility + tabEHub.md` recorded them per control.
  // NOTE: this screen's error strings are ENGLISH IN THE SOURCE — they are the texts of
  // `f_checkCapacitySharingContract`'s IllegalStateException and of `f_setErrorScreen`. They are shown exactly
  // as the engine speaks them, under a Dutch line that explains what happened. Both live in this table.
  /** remake — txt_EHub, verbatim hoofdletters */
  'ehub.panel.title': { nl: 'ENERGY HUB', en: 'ENERGY HUB' },
  'ehub.panel.open': { nl: 'Energiehub', en: 'Energy hub' },
  'ehub.panel.close': { nl: 'Energiehub-paneel sluiten', en: 'Close energy-hub panel' },
  /** remake — button_startEHub, hoofdtekst + subtekst */
  'ehub.start.title': { nl: 'Start een energiehub', en: 'Start an energy hub' },
  'ehub.start.subtitle': { nl: "Groepeer bedrijven, verken GTO's en collectieve assets", en: 'Group companies, explore GTOs and collective assets' },
  /** remake — gr_scenarioLoadingButton, hoofdtekst + subtekst */
  'ehub.loadScenario.title': { nl: 'Scenario laden', en: 'Load scenario' },
  'ehub.loadScenario.subtitle': { nl: 'Laad een opgeslagen scenario in', en: 'Load a saved scenario' },
  /** remake — de bron toont exact deze melding als er geen saves zijn; hier is dat de permanente reden */
  'ehub.loadScenario.note': { nl: "Er zijn nog geen scenario's opgeslagen. Opslaan en laden loopt in het origineel via AnyLogic-gebruikersbestanden (f_saveScenario / f_initializeUserSavedScenarios); die laag is niet geport, dus de knop kan niets laden.", en: 'No scenarios have been saved yet. In the original, saving and loading runs through AnyLogic user files (f_saveScenario / f_initializeUserSavedScenarios); that layer has not been ported, so the button has nothing to load.' },
  /** remake — txt_capacitySharing + im_capacitySharing */
  'ehub.capacitySharing.header': { nl: 'Capaciteitsdeling', en: 'Capacity sharing' },
  /** remake — txt_shareCapacity in gr_ATObutton */
  'ehub.capacitySharing.subtitle': { nl: 'Deel netcapaciteit tussen bedrijven', en: 'Share grid capacity between companies' },
  /** remake — gr_energieHubButton */
  'ehub.addNfato': { nl: 'Voeg non-firm ATO toe', en: 'Add non-firm ATO' },
  /** remake — gr_removeCapacitySharingContracts */
  'ehub.removeAll': { nl: 'Verwijder alles', en: 'Remove everything' },

  // Selectiemodus (EHUBSELECTION) en het hub-dashboard (EHUB)
  /** remake — f_setForcedClickScreenTitleText bij het starten van een hub-configuratie */
  'ehub.title.selection': { nl: 'ENERGIEHUB SAMENSTELLEN', en: 'BUILD AN ENERGY HUB' },
  'ehub.selection.prompt': { nl: 'Klik de gebouwen aan die in de energiehub komen.', en: 'Click the buildings that will join the energy hub.' },
  'ehub.selection.count': { nl: '{n} aansluitingen in de hub', en: '{n} grid connections in the hub' },
  'ehub.selection.finalize': { nl: 'Energiehub voltooien', en: 'Finish the energy hub' },
  /** remake — f_cancelEnergyHubConfiguration */
  'ehub.selection.cancel': { nl: 'Annuleer configuratie', en: 'Cancel configuration' },
  'ehub.selection.needTwo': { nl: 'Een energiehub vraagt minstens twee aansluitingen.', en: 'An energy hub needs at least two grid connections.' },
  /** remake — txt_energyHubTitle (spatie toegevoegd t.o.v. de oude 'EnergyHub Configurator') */
  'ehub.dashboard.title': { nl: 'Energy Hub Configurator', en: 'Energy Hub Configurator' },
  'ehub.dashboard.members': { nl: 'Deelnemers', en: 'Participants' },
  /** remake — t_energyHubMemberOthers, "+ N anderen" */
  'ehub.dashboard.others': { nl: '+ {n} anderen', en: '+ {n} others' },
  /** remake — gr_button_reconfigureEhub */
  'ehub.dashboard.reconfigure': { nl: 'Herconfigureer de energiehub', en: 'Reconfigure the energy hub' },
  /** remake — gr_buttonExit */
  'ehub.dashboard.exit': { nl: 'Terug naar Hoofdscherm', en: 'Back to Main Screen' },
  'ehub.dashboard.collective': { nl: 'De resultaten rechts zijn de COLLECTIEVE waarden van de engine over deze deelnemers, niet de som van de losse pieken.', en: 'The results on the right are the COLLECTIVE values of the engine over these participants, not the sum of the individual peaks.' },
  /** remake — gr_saveAndLoadScenarios (opslaan/laden-paneel) */
  'ehub.dashboard.saveLoad': { nl: 'Bewaar een scenario', en: 'Save a scenario' },
  'ehub.dashboard.saveLoad.note': { nl: 'Scenario’s opslaan en laden hangt aan AnyLogic-gebruikersbestanden; niet geport, dus uitgeschakeld.', en: 'Saving and loading scenarios hangs off AnyLogic user files; not ported, so disabled.' },

  // gr_nfatoSettings — de capaciteitsdeling-modal
  'ehub.nfato.title': { nl: 'Capaciteitsdeling instellen', en: 'Set up capacity sharing' },
  /** remake — t_capacitySharingRecievingGC, begintekst */
  'ehub.nfato.pickReceiving': { nl: 'Klik het bedrijf dat capaciteit gaat ontvangen', en: 'Click the company that will receive capacity' },
  /** remake — dezelfde zin zoals f_resetCapacitySharingSettings hem terugschrijft (inconsistentie van de bron) */
  'ehub.nfato.pickReceivingReset': { nl: 'Klik op een gebouw dat capaciteit gaat ontvangen', en: 'Click a building that will receive capacity' },
  /** remake — t_capacitySharingSendingGC, prompt na de eerste keuze */
  'ehub.nfato.pickSending': { nl: 'Klik op een gebouw dat zijn capaciteit gaat afstaan', en: 'Click a building that will give up its capacity' },
  /** remake — t_capacitySharingRecievingGC na de keuze: "… zal ontvangen" */
  'ehub.nfato.receivingChosen': { nl: '{id} zal ontvangen', en: '{id} will receive' },
  /** remake — t_capacitySharingSendingGC na de keuze: "… zal leveren" */
  'ehub.nfato.sendingChosen': { nl: '{id} zal leveren', en: '{id} will supply' },
  'ehub.nfato.receivingLabel': { nl: 'Ontvangende aansluiting', en: 'Receiving grid connection' },
  'ehub.nfato.sendingLabel': { nl: 'Leverende aansluiting', en: 'Supplying grid connection' },
  'ehub.nfato.pickOnMap': { nl: 'Klik op de kaart, of kies hieronder', en: 'Click on the map, or pick below' },
  'ehub.nfato.dropdownPlaceholder': { nl: '— kies een aansluiting —', en: '— pick a grid connection —' },
  /** remake — cb_capacitySharingWeekendDistinction LabelText (hoofdletter is nieuw in de remake) */
  'ehub.nfato.weekendDistinction': { nl: 'Verschil week & weekend', en: 'Distinguish week & weekend' },
  /** remake — rb_capacitySharingDeliveryOrFeedin, kop + de drie Nederlandse opties */
  'ehub.nfato.direction': { nl: 'Richting', en: 'Direction' },
  'ehub.nfato.direction.afname': { nl: 'Afname', en: 'Offtake' },
  'ehub.nfato.direction.teruglevering': { nl: 'Teruglevering', en: 'Feed-in' },
  'ehub.nfato.direction.beide': { nl: 'Beide', en: 'Both' },
  /** remake — sl_capacitySharingWeek(end)StartTime */
  'ehub.nfato.startTime': { nl: 'Start tijd (uur)', en: 'Start time (hour)' },
  /** remake — sl_capacitySharingWeek(end)EndTime */
  'ehub.nfato.endTime': { nl: 'Eind tijd (uur)', en: 'End time (hour)' },
  /** remake — sl_capacitySharingWeek(end)Capacity */
  'ehub.nfato.capacity': { nl: 'Capaciteit (kW)', en: 'Capacity (kW)' },
  /** remake — txt_capacitySharingWeek / txt_capacitySharingWeekend, de kolomkoppen */
  'ehub.nfato.columnWeek': { nl: 'Week', en: 'Week' },
  'ehub.nfato.columnWeekend': { nl: 'Weekend', en: 'Weekend' },
  /** remake — button_confirmCapacitySharingContract */
  'ehub.nfato.confirm': { nl: 'Voltooi capaciteitsdeling contract', en: 'Complete capacity-sharing contract' },
  /** remake — button_cancelCapacitySharging (de 'Sharging'-typo zit in de id, niet in de tekst) */
  'ehub.nfato.cancel': { nl: 'Annuleer', en: 'Cancel' },
  'ehub.nfato.window': { nl: 'Van {start}:00 tot {end}:00 · {cap} kW', en: 'From {start}:00 to {end}:00 · {cap} kW' },
  'ehub.nfato.nightWrap': { nl: "Starttijd na eindtijd betekent 's nachts delen — dat is precies wat de engine doet.", en: 'A start time after the end time means sharing overnight — which is exactly what the engine does.' },

  // Contracten en de stromen die eruit komen
  'ehub.contracts.header': { nl: 'Contractuele capaciteitsdeling', en: 'Contractual capacity sharing' },
  'ehub.contracts.none': { nl: 'Nog geen capaciteitsdeling.', en: 'No capacity sharing yet.' },
  'ehub.contracts.row': { nl: '{sending} → {receiving}', en: '{sending} → {receiving}' },
  'ehub.contracts.mode': { nl: 'Richting: {mode}', en: 'Direction: {mode}' },
  'ehub.flows.header': { nl: 'Gemeten capaciteit na het contract', en: 'Measured capacity after the contract' },
  'ehub.flows.receiving': { nl: 'Ontvangt', en: 'Receives' },
  'ehub.flows.sending': { nl: 'Levert', en: 'Supplies' },
  'ehub.flows.own': { nl: 'Eigen aansluitcapaciteit', en: 'Own connection capacity' },
  'ehub.flows.now': { nl: 'Nu contractueel', en: 'Contracted now' },
  'ehub.flows.shared': { nl: 'Waarvan gedeeld (dit uur)', en: 'Of which shared (this hour)' },
  'ehub.flows.profile': { nl: 'Gedeeld per uur (week)', en: 'Shared per hour (week)' },
  'ehub.flows.peak': { nl: 'Piek gedeeld', en: 'Peak shared' },
  'ehub.flows.note': { nl: 'De engine telt de gedeelde capaciteit bij getContractedDeliveryCapacity_kW op; het verschil hieronder is precies wat het contract verplaatst.', en: 'The engine adds the shared capacity to getContractedDeliveryCapacity_kW; the difference below is exactly what the contract moves.' },
  'ehub.flows.viewCollective': { nl: 'Bekijk de twee samen', en: 'View the two together' },

  // Foutmeldingen — Nederlandse uitleg + de verbatim zin van de engine erachter
  /** de bron gooit hier IllegalStateException; deze regel legt hem uit, ehub.error.engine toont hem letterlijk */
  'ehub.error.needTwo': { nl: 'Kies eerst twee verschillende aansluitingen: één die ontvangt en één die levert.', en: 'First pick two different grid connections: one that receives and one that supplies.' },
  'ehub.error.sameGc': { nl: 'Ontvangende en leverende aansluiting mogen niet dezelfde zijn.', en: 'The receiving and the supplying grid connection must not be the same.' },
  'ehub.error.weekWindow': { nl: 'Start- en eindtijd van de week zijn gelijk, dus er is geen venster om in te delen. In het origineel gebeurt er dan niets en staat de reden alleen in de console.', en: 'The start and end time of the week are equal, so there is no window to share in. In the original nothing happens then and the reason appears only in the console.' },
  'ehub.error.weekendWindow': { nl: 'Start- en eindtijd van het weekend zijn gelijk, dus er is geen weekendvenster.', en: 'The start and end time of the weekend are equal, so there is no weekend window.' },
  'ehub.error.weekendHidden': { nl: 'De weekendtijden zijn aan elkaar gelijk. Het origineel controleert ze ook als de weekendkolom verborgen is — vink "Verschil week & weekend" aan om ze te corrigeren.', en: 'The weekend times are equal to each other. The original checks them even when the weekend column is hidden — tick "Distinguish week & weekend" to correct them.' },
  'ehub.error.capacity': { nl: 'De leverende aansluiting heeft niet genoeg capaciteit voor dit contract.', en: 'The supplying grid connection does not have enough capacity for this contract.' },
  /** kop boven de letterlijke engine-zin (die in de bron Engels is) */
  'ehub.error.engine': { nl: 'De engine zegt letterlijk:', en: 'The engine says, literally:' },
  'ehub.error.dismiss': { nl: 'Melding sluiten', en: 'Close message' },
  'ehub.error.offline': { nl: 'De engine-server draait niet, dus capaciteitsdeling kan niet rekenen.', en: 'The engine server is not running, so capacity sharing cannot compute.' },
  'ehub.error.request': { nl: 'De engine gaf een fout terug.', en: 'The engine returned an error.' },

  // Coverage-strook: wat wel en niet werkt, op het scherm zelf
  'ehub.coverage': { nl: '{live} van {total} bedieningen live · {blocked} uitgeschakeld met reden', en: '{live} of {total} controls live · {blocked} disabled with a reason' },
  'ehub.blocked.header': { nl: 'Nog niet beschikbaar', en: 'Not available yet' },
  // ══════════════════════════════════════════════════════════════════════════════════════════════════════════
  // G5 ADDITIVE TAIL — rows added by the "GUI proven complete" units (B1/F1/F2/F3/F5).
  //
  // Why they sit in one block at the END and nothing above this line was touched: PR #42 (the bilingual pass)
  // rewrites the `en` column of every existing row. Appending here gave that PR a nil conflict surface — the
  // merge was a pure append apart from the two `ehub.*` rows just above. These are ordinary rows now; the
  // banner stays only because the "note2" note further down still explains a pending cleanup.
  //
  // Their `en` column was filled during PR #42's rebase onto main (26 Jul), by the same pass and in the same
  // register as the rows above — so the NL/EN switch flips these texts too instead of falling back to Dutch.
  // ══════════════════════════════════════════════════════════════════════════════════════════════════════════

  // --- Chart honesty layer (F1) ------------------------------------------------------------------------------
  /** lux2 — the counter next to a mode button: how many of its charts have engine data */
  'results.mode.availableCount': { nl: '{n} van {total} met data', en: '{n} of {total} with data' },
  /** lux2 — heading of the overflow row: charts that do not fit the original's six header buttons */
  'results.overflow.title': { nl: 'Past niet in de zes knoppen van het origineel', en: 'Does not fit the six buttons of the original' },
  /** lux2 — why the overflow row exists, stated on screen instead of dropped into the console */
  'results.overflow.note': { nl: 'Het origineel heeft precies zes grafiekknoppen per soort en laat alles daarboven vallen. Die zes staan hierboven; wat er niet in past staat hier, zodat geen enkele grafiek onbereikbaar is.', en: 'The original has exactly six chart buttons per kind and drops everything beyond them. Those six are above; what does not fit is here, so no chart is unreachable.' },
  /** lux2 — the blocked-chart card's heading (the gr_chartBlocker analogue, now reachable) */
  'results.blocked.title': { nl: 'Deze grafiek heeft nog geen data', en: 'This chart has no data yet' },
  /** remake — map_chartTypeToName, the companies variant of the gespreksleidraad */
  'results.chart.gespreksleidraadBedrijven': { nl: 'Leidraad bedrijven', en: 'Guide companies' },

  // --- Map overlays that went live (F2) -----------------------------------------------------------------------
  'map.overlay.energyLabel.legend': { nl: 'Energielabel', en: 'Energy label' },
  'map.overlay.parkingType.legend': { nl: 'Parkeertype', en: 'Parking type' },
  'map.overlay.parkingType.own': { nl: 'eigen oprit', en: 'own driveway' },
  'map.overlay.parkingType.public': { nl: 'openbaar parkeren', en: 'public parking' },
  'map.overlay.parkingType.unknown': { nl: 'geen woning / onbekend', en: 'not a home / unknown' },
  'map.overlay.custom.legend': { nl: 'Bouwjaar (voorbeeldvulling)', en: 'Year built (example fill)' },
  /** lux2 — the DEMO-DATA badge text (decision A1). Text, never colour alone. */
  'badge.demoData': { nl: 'DEMO DATA', en: 'DEMO DATA' },
  /** lux2 — what the badge means, shown as its tooltip/aside */
  'badge.demoData.explain': { nl: 'Deze weergave staat niet op echte engine-uitvoer maar op een gedeclareerde voorbeeldvulling. Waar de cijfers vandaan komen staat in de legenda.', en: 'This view does not rest on real engine output but on a declared example fill. Where the numbers come from is stated in the legend.' },

  // --- Selection filters that went live (F3) -----------------------------------------------------------------
  'filter.neighbourhood.pick': { nl: 'Kies een buurt', en: 'Pick a neighbourhood' },
  'filter.neighbourhood.membership': { nl: 'Grens uit het projectbestand; toewijzing per coördinaat.', en: 'Boundary from the project file; membership decided per coordinate.' },

  // --- Reasons that stopped being true (B1 landed the fields) --------------------------------------------------
  // The rows these REPLACE are still above, untouched, because labels.ts is PR #42's ground: editing them would
  // create a conflict for a merge that has to be clean. The overlay/filter registries point at the keys below;
  // the old rows go when #42 has landed. Rule 3 of the plan says a stale reason on screen is a bug — these six
  // said "the backend does not serve this field" about fields the backend now serves.
  'map.overlay.energyLabel.note2': { nl: 'Energielabel per pand, uit p_energyLabel (A t/m G) — het veld dat de loader uit het projectbestand vult. Panden zonder label krijgen hun eigen klasse "onbekend", nooit die van een gelabeld pand.', en: 'Energy label per building, from p_energyLabel (A to G) — the field the loader fills from the project file. Buildings without a label get their own class "unknown", never that of a labelled building.' },
  'map.overlay.parkingType.note2': { nl: 'Eigen oprit of openbaar parkeren, uit p_eigenOprit per woning — hetzelfde veld waar de laadslider voor privé-parkeren al op draait. Alles wat geen woning is, krijgt de derde, zichtbare klasse.', en: 'Own driveway or public parking, from p_eigenOprit per home — the same field the charging slider for private parking already runs on. Anything that is not a home gets the third, visible class.' },
  'map.overlay.custom.note2': { nl: 'Lege haak voor projectspecifieke kleuring ("OVERSCHRIJF DIT VELD" in de bron). Hier gevuld met het bouwjaar uit de gebouwgegevens van dit project, als voorbeeld van wat een project erin kan zetten — daarom draagt hij het label DEMO DATA.', en: 'An empty hook for project-specific colouring ("OVERWRITE THIS FIELD" in the source). Filled here with the year built from this project\'s building data, as an example of what a project can put in it — which is why it carries the DEMO DATA label.' },
  'filter.option.detailed.note2': { nl: 'Aansluitingen waarvan de eigenaar enquêtegegevens heeft ingevuld (p_owner.p_detailedCompany).', en: 'Grid connections whose owner filled in survey data (p_owner.p_detailedCompany).' },
  'filter.option.nonDetailed.note2': { nl: 'De keerzijde: alles waarvan de eigenaar géén enquêtegegevens heeft, of geen eigenaarsrecord.', en: 'The flip side: everything whose owner has no survey data, or no owner record at all.' },
  'filter.option.hasTransport.note2': { nl: 'Aansluitingen die minstens één voertuig bezitten (c_vehicleAssets), geteld door de engine zelf.', en: 'Grid connections that own at least one vehicle (c_vehicleAssets), counted by the engine itself.' },
  'filter.option.hasEv.note2': { nl: 'Aansluitingen met minstens één elektrisch voertuig (c_electricVehicles). Let op: de bron telt hier alleen echte EV-assets, dus een EV die in een kwartierprofiel is verwerkt telt niet mee — een bekende eigenschap van het origineel, bewust overgenomen.', en: 'Grid connections with at least one electric vehicle (c_electricVehicles). Note: the source counts only real EV assets here, so an EV already worked into a quarter-hour profile does not count — a known property of the original, deliberately carried over.' },
  'filter.option.neighbourhood.note2': { nl: 'De buurten uit het projectbestand zelf. Welke aansluiting in welke buurt valt, wordt op coördinaat bepaald: AnyLogic gebruikt daar zijn eigen GIS-laag voor, die er zonder AnyLogic niet is.', en: 'The neighbourhoods from the project file itself. Which grid connection falls in which neighbourhood is decided on coordinates: AnyLogic uses its own GIS layer for that, which is not there without AnyLogic.' },
} as const satisfies Record<string, LabelRow>

export type LabelKey = keyof typeof LABELS

/** Switch the UI language. The state itself lives in `lang.svelte.ts` (runes need a `.svelte.ts` module). */
export function setLang(lang: Lang): void {
  setLanguage(lang)
}

export function getLang(): Lang {
  return langState.current
}

/**
 * Read a label. Falls back to Dutch whenever the English column is still empty.
 *
 * The default `lang` is read from the reactive `langState` on EVERY call, so a component that renders
 * `{t('...')}` re-renders itself when the header switch flips — no page reload, no per-component wiring.
 */
export function t(key: LabelKey, lang: Lang = langState.current): string {
  // Key-display mode (A-19-C, the switch's third position): return the row name itself, so a screenshot of
  // the running app is self-annotating — the visible text IS the row in this table. i18next calls it `cimode`.
  if (lang === 'key') return key
  const row = LABELS[key]
  return (lang === 'en' && row.en) || row.nl
}

/**
 * Read a label and fill its `{placeholders}` — the table stays readable ("Pand met {n} adressen: {id}")
 * instead of being split into prefix/infix rows. An unknown placeholder is left untouched, so a typo shows up
 * on screen rather than silently disappearing.
 *
 * Key-display mode needs no branch of its own: `t()` hands back the bare key, which contains no `{…}`, so the
 * replace below is a no-op and the screen shows the row name — exactly what the mode is for.
 */
export function tf(key: LabelKey, vars: Readonly<Record<string, string | number>>, lang: Lang = langState.current): string {
  return t(key, lang).replace(/\{(\w+)\}/g, (whole, name: string) =>
    Object.prototype.hasOwnProperty.call(vars, name) ? String(vars[name]) : whole)
}

/**
 * Coverage of the English column — the i18n-lint number the done-when asks for. Reads the table through a
 * widened view: since A-16 filled every row, `LABELS[k].en` narrows to a union of string LITERALS and TS
 * rejects `!== ''` as a comparison that can never be true. The widened alias keeps the counter honest for the
 * next row somebody adds with an empty `en`.
 */
export function translationCoverage(): { total: number; translated: number } {
  const rows: Record<LabelKey, LabelRow> = LABELS
  const keys = Object.keys(rows) as LabelKey[]
  return { total: keys.length, translated: keys.filter((k) => rows[k].en.length > 0).length }
}
