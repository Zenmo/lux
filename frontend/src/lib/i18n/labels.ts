// THE STRING-EXTRACTION TABLE (marathon plan, Track G4 standing constraint: "every label goes through the
// string-extraction table from screen one; zero hardcoded UI strings outside the table"). Dutch ships now; the
// `en` column is deliberately empty and is filled opportunistically (bilingual NL/EN is a named stretch goal).
//
// Provenance of the Dutch: labels marked "remake" are VERBATIM from the UI-remake sources —
//   `zero_results_UI@main_UI-remake` → `_alp/Agents/UI_Results/Variables.xml`
//   (`map_resultsUIModeToName`, `map_chartTypeToName`) and `_alp/.../Levels/Level.level.xml` (header TextCode),
//   plus `Code/Functions.java` → `f_setSelectedObjectText` for the selected-object phrasings.
// Labels marked "lux2" have no remake counterpart (charts the remake's OL_ChartTypes enum does not contain,
// or KPI tiles that live in the redesigned tile dashboard) and keep the wording this frontend already used.
//
// Adding a label: add a row here, then read it with `t('<key>')`. Never inline a user-visible string in a
// component — an empty `en` is fine, a missing row is not.

export type Lang = 'nl' | 'en'

export interface LabelRow {
  /** Dutch — ships this weekend. */
  readonly nl: string
  /** English — empty until translated; `t()` falls back to `nl`. */
  readonly en: string
}

export const LABELS = {
  // --- Results header (remake: gr_resultsUIHeader) ---------------------------------------------------------
  /** remake — Levels TextCode: "Je bekijkt nu naar resultaten van: " + v_selectedObjectText */
  'results.header.viewing': { nl: 'Je bekijkt nu naar resultaten van: ', en: '' },
  /** remake — the header's design-time text for the whole-area default */
  'results.scope.area': { nl: 'het volledige gebied', en: '' },
  /** remake — f_setSelectedObjectText: BAG-ids ("verblijfsobject."/"pand.") are not shown raw */
  'results.scope.genericConnection': { nl: 'een generieke aansluiting', en: '' },
  /** remake — f_setSelectedObjectText: GRIDNODE scope */
  'results.scope.gridNodePrefix': { nl: 'transformatorstation : ', en: '' },
  'results.header.modeGroup': { nl: 'Resultaten: welke soort', en: '' },
  'results.header.chartGroup': { nl: 'Resultaten: welke grafiek', en: '' },
  'results.header.recomputing': { nl: 'herrekenen…', en: '' },

  // --- Mode buttons (remake: map_resultsUIModeToName) ------------------------------------------------------
  /** remake */
  'results.mode.energy': { nl: 'Energie', en: '' },
  /** remake — NB: "Financieel", not "Kosten" */
  'results.mode.economic': { nl: 'Financieel', en: '' },
  /** remake */
  'results.mode.sustainability': { nl: 'Duurzaamheid', en: '' },

  // --- Chart-slot buttons (remake: map_chartTypeToName) ----------------------------------------------------
  /** remake — OL_ChartTypes.PROFILES */
  'results.chart.profielen': { nl: 'Profielen', en: '' },
  /** remake — OL_ChartTypes.BAR_TOTALS */
  'results.chart.aansluitingen': { nl: 'Totalen', en: '' },
  /** remake — OL_ChartTypes.LOAD_DURATION_CURVES */
  'results.chart.netbelasting': { nl: 'Netbelasting', en: '' },
  /** remake — OL_ChartTypes.SANKEY */
  'results.chart.sankey': { nl: 'Energie stromen', en: '' },
  /** remake — OL_ChartTypes.BATTERY */
  'results.chart.batteries': { nl: 'Opslag', en: '' },
  /** remake — OL_ChartTypes.GTO */
  'results.chart.gto': { nl: 'GTO', en: '' },
  /** remake — OL_ChartTypes.GESPREKSLEIDRAAD */
  'results.chart.gespreksleidraad': { nl: 'Leidraad', en: '' },
  /** remake — OL_ChartTypes.ENERGY_COSTS */
  'results.chart.energyCosts': { nl: 'Energie kosten', en: '' },
  /** remake — OL_ChartTypes.CONNECTION_COSTS */
  'results.chart.connectionCosts': { nl: 'Aansluiting', en: '' },
  /** remake — OL_ChartTypes.CAPEX_AND_OPEX */
  'results.chart.capexOpex': { nl: 'CAPEX', en: '' },
  /** remake — OL_ChartTypes.TOTAL_COSTS */
  'results.chart.totalCosts': { nl: 'Totaal', en: '' },
  /** remake — OL_ChartTypes.CO2 */
  'results.chart.co2': { nl: 'CO2 Uitstoot', en: '' },
  /** lux2 — ChartBalans has no OL_ChartTypes entry in the remake (folded into BAR_TOTALS there) */
  'results.chart.balans': { nl: 'Balans', en: '' },
  /** lux2 — the asset-flow breakdown this frontend added on top of ChartProfielen */
  'results.chart.apparaten': { nl: 'Apparaten', en: '' },
  /** lux2 — ChartGelijktijdigheid has no OL_ChartTypes entry */
  'results.chart.gelijktijdigheid': { nl: 'Gelijktijdigheid', en: '' },
  /** lux2 — KPISUMMARY is in no remake mode list; the tiles live in the always-on strip */
  'results.chart.kpiSummary': { nl: 'Kengetallen', en: '' },

  // --- KPI strip (remake: the redesigned KPISummary tiles; wording kept from lux2) -------------------------
  'results.kpi.production': { nl: 'Productie', en: '' },
  'results.kpi.consumption': { nl: 'Verbruik', en: '' },
  'results.kpi.import': { nl: 'Import', en: '' },
  'results.kpi.export': { nl: 'Export', en: '' },
  'results.kpi.selfConsumption': { nl: 'Zelfconsumptie', en: '' },
  'results.kpi.selfSufficiency': { nl: 'Zelfvoorziening', en: '' },
  /** G3-U0: this tile is all-carrier (ChartKPISummary f_setKPIs r.42) while Productie/Verbruik above it are
   *  electricity-only — the scope difference is stated on the tile until the Verbruik dossier's A-D choice lands. */
  'results.kpi.selfSufficiencyContext': { nl: 'over alle energiedragers', en: '' },
  'results.kpi.balanceClosure': { nl: 'Balanssluiting', en: '' },
  'results.kpi.balanceClosureContext': { nl: 'import + productie − (export + verbruik + Δopslag)', en: '' },

  // --- Slider pages (remake: gr_pageIndicator / f_updatePageIndicator) -------------------------------------
  /** remake — f_updatePageIndicator: t_pageIndicator.setText("Pagina " + (i+1) + "/" + n) */
  'controls.page.prefix': { nl: 'Pagina ', en: '' },
  'controls.page.previous': { nl: 'Vorige pagina', en: '' },
  'controls.page.next': { nl: 'Volgende pagina', en: '' },

  // --- Empty / blocked states ------------------------------------------------------------------------------
  'results.chart.sourcePrefix': { nl: 'Bron: ', en: '' },
  'results.chart.noEngineData': { nl: 'nog geen engine-data', en: '' },

  // --- Map overlays (remake: gr_mapOverlayButtons / map_mapOverlayTypeToName, OL_MapOverlayTypes) -----------
  // The eight button texts are verbatim from `Variables.xml`; the source embeds a literal "\n" in three of
  // them ("Elektr. \n consumptie", "Parkeer-\ntype", "Energie\nlabel") purely because AnyLogic text shapes do
  // not wrap — CSS does, so the break is dropped and the words are kept.
  /** remake — the `Lagen` collapse toggle above the 8-slot strip (txt_mapOverlayButtonOpening) */
  'map.overlay.toggle': { nl: 'Lagen', en: '' },
  'map.overlay.group': { nl: 'Kaartlagen', en: '' },
  /** remake — gr_legenda header, verbatim uppercase */
  'map.overlay.legendTitle': { nl: 'LEGENDA', en: '' },
  /** remake — OL_MapOverlayTypes.DEFAULT */
  'map.overlay.default': { nl: 'Standaard', en: '' },
  'map.overlay.default.note': { nl: 'Alle panden in de LUX-accentkleur; geen waarde-codering.', en: '' },
  /** remake — OL_MapOverlayTypes.ELECTRICITY_CONSUMPTION ("Elektr. \n consumptie") */
  'map.overlay.electricityConsumption': { nl: 'Elektr. consumptie', en: '' },
  'map.overlay.electricityConsumption.note': { nl: 'Jaarverbruik per pand uit de doorrekening (som van zijn aansluitingen).', en: '' },
  /** remake — OL_MapOverlayTypes.PV_PRODUCTION */
  'map.overlay.pvProduction': { nl: 'PV opwek', en: '' },
  'map.overlay.pvProduction.note': { nl: 'Jaaropwek per pand. De API serveert geen opgesteld vermogen (kWp), dus de kWp-drempel van het origineel is omgerekend met 0,9 MWh per kWp per jaar.', en: '' },
  /** remake — OL_MapOverlayTypes.GRID_NEIGHBOURS */
  'map.overlay.gridNeighbours': { nl: 'Netburen', en: '' },
  'map.overlay.gridNeighbours.note': { nl: 'Eén kleur + één nummer per netlus (ouderketen tot het MS-station).', en: '' },
  /** remake — OL_MapOverlayTypes.CONGESTION */
  'map.overlay.congestion': { nl: 'Congestie', en: '' },
  'map.overlay.congestion.note': { nl: 'Belastingsgraad van de trafo achter het pand: piek gedeeld door capaciteit.', en: '' },
  /** remake — OL_MapOverlayTypes.ENERGY_LABEL ("Energie\nlabel") */
  'map.overlay.energyLabel': { nl: 'Energielabel', en: '' },
  'map.overlay.energyLabel.note': { nl: 'De engine kent het label (p_energyLabel A–G), maar /results serveert het niet. Uitgeschakeld tot de backend het meestuurt.', en: '' },
  /** remake — OL_MapOverlayTypes.PARKING_TYPE ("Parkeer-\ntype") */
  'map.overlay.parkingType': { nl: 'Parkeertype', en: '' },
  'map.overlay.parkingType.note': { nl: 'De loader kent eigen oprit per woning, maar /results serveert het niet. Uitgeschakeld tot de backend het meestuurt.', en: '' },
  /** remake — OL_MapOverlayTypes.CUSTOM; the placeholder text is verbatim, projects must override it */
  'map.overlay.custom': { nl: 'OVERSCHRIJF DIT VELD', en: '' },
  'map.overlay.custom.note': { nl: 'Lege haak voor projectspecifieke kleuring; dit project vult hem niet in.', en: '' },
  /** remake — f_setMapOverlay error string for ELECTRICITY_CONSUMPTION / CONGESTION without a year run */
  'map.overlay.needsYearRun': { nl: 'Dit overzicht wordt pas beschikbaar na het uitvoeren van een jaarsimulatie. In plaats daarvan is de standaard kaart geselecteerd.', en: '' },
  'map.overlay.unknown': { nl: 'onbekend / geen waarde', en: '' },
  'map.overlay.loopPrefix': { nl: 'Lus ', en: '' },
  'map.overlay.rankHint': { nl: 'Nummer op het pand = klasse uit deze legenda (niet alleen kleur).', en: '' },
  /** remake — rb_mapOverlayLegend_congestion header + its three options, verbatim */
  'map.overlay.congestion.direction': { nl: 'Type belasting:', en: '' },
  'map.overlay.congestion.afname': { nl: 'Afname', en: '' },
  'map.overlay.congestion.teruglevering': { nl: 'Teruglevering', en: '' },
  'map.overlay.congestion.beide': { nl: 'Beide', en: '' },

  // --- Multi-GC building click (remake: f_selectBuilding / gr_multipleBuildingInfo, spec §8) ----------------
  /** remake — f_selectBuilding, >1 GC: "Pand met " + N + " adressen: " + b.p_id */
  'map.building.multiTitle': { nl: 'Pand met {n} adressen: {id}', en: '' },
  'map.building.pickerHint': { nl: 'Kies een adres, of bekijk het pandtotaal.', en: '' },
  /** remake — index 0 is the building total: a temporary coop over ALL contained connections */
  'map.building.accumulated': { nl: 'Alle adressen samen', en: '' },
  /** remake — verbatim status text of index 0 (source spelling "addressen" kept) */
  'map.building.accumulatedStatus': { nl: 'Je kijkt naar de som van alle {n} addressen in dit pand', en: '' },
  /** remake — button_nextBuilding */
  'map.building.next': { nl: 'Volgend adres', en: '' },
  /** remake — button_previousBuilding */
  'map.building.previous': { nl: 'Vorig adres', en: '' },
  /** remake — f_switchSelectedGCInBuilding status text, "has address" branch */
  'map.building.viewingConnection': { nl: 'Je kijkt naar: de aansluiting van {address}', en: '' },
  /** remake — f_switchSelectedGCInBuilding status text, fallback branch */
  'map.building.viewingNth': { nl: 'Je kijkt naar het {k}e adres in het geselecteerde pand', en: '' },
  /** remake — f_selectBuilding address fallback */
  'map.building.unknownAddress': { nl: 'Onbekend adres', en: '' },
  'map.building.notInEngine': { nl: 'geen engine-aansluiting', en: '' },
  'map.building.close': { nl: 'Sluiten', en: '' },
  'map.selection.clear': { nl: 'Selectie wissen', en: '' },

  // --- Building-total (coop) scope in the results panel -----------------------------------------------------
  /** the header sentence's object for a whole building, mirroring results.scope.gridNodePrefix */
  'results.scope.buildingPrefix': { nl: 'pand : ', en: '' },
  'scope.coop.title': { nl: 'Pand (alle aansluitingen)', en: '' },
  'scope.coop.members': { nl: '{n} aansluitingen samengeteld door de engine', en: '' },
  'scope.coop.peakNote': { nl: 'De piek is de collectieve piek van de engine, niet de som van de losse pieken.', en: '' },

  // --- GC filter / group select (remake: gr_filterInterface, spec §6; OL_FilterOptionsGC) -------------------
  // The ten option names are VERBATIM from `Zero_Interface/Variables.xml` → `map_filterOptionUINames`
  // (r.2668-2679); the panel/button texts from `Levels/Level.level.xml` and the `f_*` bodies that write them.
  /** remake — gr_filterInterface header */
  'filter.panel.title': { nl: 'MAAK EEN SELECTIE VAN GEBOUWEN', en: '' },
  /** remake — sub-header above cb_filterOptions */
  'filter.panel.optionsHeader': { nl: 'Filteropties', en: '' },
  /** remake — the header above t_activeFilters (the old build's TextCode read "Actieve filters:") */
  'filter.panel.activeHeader': { nl: 'Active filters', en: '' },
  /** old build — txt_activeFilters TextCode, empty branch (kept: the remake header is static, this line is not) */
  'filter.panel.noneActive': { nl: 'Geen Actieve Filters.', en: '' },
  /** remake — cb_filterOptions placeholder at index 0; the combo snaps back to it after every pick */
  'filter.panel.placeholder': { nl: '-', en: '' },
  'filter.panel.open': { nl: 'Filters', en: '' },
  'filter.panel.close': { nl: 'Filterpaneel sluiten', en: '' },
  'filter.panel.matchCount': { nl: '{n} aansluitingen in de selectie', en: '' },
  'filter.panel.census': { nl: '{n} aansluitingen', en: '' },
  'filter.panel.blockedHeader': { nl: 'Nog niet beschikbaar', en: '' },
  'filter.panel.extraHeader': { nl: 'Op gemeten waarden (lux2)', en: '' },
  /** remake — button_clearFilters caption (sibling text7) */
  'filter.button.clearAll': { nl: 'Verwijder alle filters', en: '' },
  /** remake — button_manualFilterSelection design-time label */
  'filter.button.manual': { nl: 'Handmatige selectie', en: '' },
  /** remake — button_manualFilterSelection runtime LabelCode while manual mode is on */
  'filter.button.manualDone': { nl: 'Selectie voltooien', en: '' },
  /** remake — button_removeManualSelection */
  'filter.button.clearManual': { nl: 'Wis handmatige selectie', en: '' },
  /** remake — f_setForcedClickScreenTitleText on entering FILTER mode, verbatim uppercase */
  'filter.title.mode': { nl: 'FILTERMODUS', en: '' },
  /** remake — txt_filterOverlayBlockExplanation (source embeds a literal "\n"; CSS wraps, so it is dropped) */
  'filter.overlay.blockExplanation': { nl: 'In filtermodus kun je geen scenario instelling aanpassen', en: '' },
  /** remake — f_applyFilter forced-click prompt, GRIDTOPOLOGY_SELECTEDLOOP with no loop picked */
  'filter.prompt.loop': { nl: 'Selecteer een lus', en: '' },
  /** remake — same, SELECTED_NEIGHBORHOOD */
  'filter.prompt.neighbourhood': { nl: 'Selecteer een buurt', en: '' },
  /** remake — button_manualFilterSelection turns the forced-click message on with this text */
  'filter.prompt.manual': { nl: '(De)Selecteer gebouwen', en: '' },
  /** remake — f_applyFilter error screen when a non-interactive filter returns zero */
  'filter.error.noResults': { nl: 'Geselecteerde filter geeft geen resultaten. De filter is gedeactiveerd.', en: '' },
  /** remake — t_selectedGridLoop TextCode, three branches, verbatim */
  'filter.status.loopOne': { nl: 'Geselecteerde lus: {id}', en: '' },
  'filter.status.loopMany': { nl: 'Meerdere lussen geselecteerd.', en: '' },
  'filter.status.loopNone': { nl: 'Geen lus geselecteerd.', en: '' },
  /** remake — t_selectedNBh TextCode, the buurt equivalents, verbatim */
  'filter.status.nbhOne': { nl: 'Geselecteerde buurt: {id}', en: '' },
  'filter.status.nbhMany': { nl: 'Meerdere buurten geselecteerd.', en: '' },
  'filter.status.nbhNone': { nl: 'Geen buurt geselecteerd.', en: '' },
  'filter.status.manualCount': { nl: '{sel} handmatig toegevoegd · {des} afgevinkt', en: '' },

  // --- Filter option names (remake: map_filterOptionUINames, verbatim) --------------------------------------
  /** remake — OL_FilterOptionsGC.HOUSES */
  'filter.option.houses': { nl: 'Woonhuizen', en: '' },
  'filter.option.houses.note': { nl: 'Het GC-type uit de engine (GCHouse) — sinds G3-U6 staat het in /results, dus dit is de test van het origineel zelf, geen benadering.', en: '' },
  /** remake — OL_FilterOptionsGC.COMPANIES */
  'filter.option.companies': { nl: 'Bedrijfspanden', en: '' },
  'filter.option.companies.note': { nl: 'Het GC-type uit de engine (GCUtility), rechtstreeks uit /results.', en: '' },
  /** remake — OL_FilterOptionsGC.DETAILED */
  'filter.option.detailed': { nl: 'Met bekende data', en: '' },
  'filter.option.detailed.note': { nl: 'De engine kent p_owner.p_detailedCompany, maar /results serveert geen eigenaar. Uitgeschakeld tot de backend het meestuurt.', en: '' },
  /** remake — OL_FilterOptionsGC.NONDETAILED */
  'filter.option.nonDetailed': { nl: 'Met geschatte data', en: '' },
  'filter.option.nonDetailed.note': { nl: 'De keerzijde van "Met bekende data" — zelfde ontbrekende veld, zelfde blokkade.', en: '' },
  /** remake — OL_FilterOptionsGC.HAS_PV */
  'filter.option.hasPv': { nl: 'Met zonnepanelen', en: '' },
  'filter.option.hasPv.note': { nl: 'AFGELEID: de engine test op een actieve PV-assetstroom; hier op jaaropwek > 0. De tweede helft van de test — de slider-zonneparken buiten de selectie houden — is wél exact: isSliderGC en het ontbreken van een GIS-object komen sinds G3-U6/U5 uit de engine.', en: '' },
  /** remake — OL_FilterOptionsGC.HAS_TRANSPORT */
  'filter.option.hasTransport': { nl: 'Met voertuigen', en: '' },
  'filter.option.hasTransport.note': { nl: 'De engine kent c_vehicleAssets per aansluiting, maar /results serveert geen assetlijst. Per aansluiting op te vragen via /scope — 225 losse calls, dus niet als bulkfilter.', en: '' },
  /** remake — OL_FilterOptionsGC.HAS_EV */
  'filter.option.hasEv': { nl: 'Met EV', en: '' },
  'filter.option.hasEv.note': { nl: 'Idem via c_electricVehicles. In het origineel bovendien onvolledig (ghost-EVs vallen erbuiten) — een bekende beperking, geen bug van deze port.', en: '' },
  /** remake — OL_FilterOptionsGC.GRIDTOPOLOGY_SELECTEDLOOP */
  'filter.option.gridLoop': { nl: "In de aangewezen 'lus'", en: '' },
  'filter.option.gridLoop.note': { nl: 'Klik een pand op de kaart: de ouderketen tot het MS-station bepaalt de lus, en alle aansluitingen op die lus komen in de selectie.', en: '' },
  /** remake — OL_FilterOptionsGC.SELECTED_NEIGHBORHOOD */
  'filter.option.neighbourhood': { nl: "In de aangewezen 'buurt'", en: '' },
  'filter.option.neighbourhood.note': { nl: 'Vergt de REGION-GIS-objecten (buurten) van het model; /geo v2 serveert knopen, aansluitingen en gebouwen — geen regio\'s. Uitgeschakeld tot de backend ze meestuurt.', en: '' },
  /** remake — OL_FilterOptionsGC.MANUAL_SELECTION */
  'filter.option.manual': { nl: 'Handmatige selectie', en: '' },
  'filter.option.manual.note': { nl: 'Klik panden aan en uit op de kaart; werkt aftrekkend bovenop de andere filters.', en: '' },
  /** lux2 — no remake counterpart; expanded per GC-class the dataset contains (G3-U6 `/results.type`) */
  'filter.option.gcType': { nl: 'Type aansluiting', en: '' },
  'filter.option.gcType.note': { nl: 'lux2-eigen: de engine meldt per aansluiting zijn klasse. De remake-enum kent alleen woonhuis en bedrijfspand; deze regel opent de overige klassen die dit gebied echt bevat.', en: '' },
  /** lux2 — no remake counterpart; driven by the scalars /results does serve per connection */
  'filter.option.consumptionAbove': { nl: 'Verbruik boven…', en: '' },
  'filter.option.consumptionAbove.note': { nl: 'lux2-eigen: jaarverbruik van de aansluiting boven de ingestelde drempel.', en: '' },
  'filter.option.peakAbove': { nl: 'Piek afname boven…', en: '' },
  'filter.option.peakAbove.note': { nl: 'lux2-eigen: piekafname van de aansluiting boven de ingestelde drempel.', en: '' },
  'filter.option.netExporter': { nl: 'Netto teruglevering', en: '' },
  'filter.option.netExporter.note': { nl: 'lux2-eigen: aansluitingen die over het jaar meer teruggeven dan afnemen.', en: '' },

  // --- Grouped results (the ad-hoc coop f_applyFilter builds over a selection of >1 connections) ------------
  'scope.selection.title': { nl: 'Selectie (groep aansluitingen)', en: '' },
  'results.scope.selectionPrefix': { nl: 'selectie : ', en: '' },
  'filter.selection.header': { nl: 'Selectie', en: '' },
  'filter.selection.empty': { nl: 'Nog geen aansluitingen geselecteerd.', en: '' },
  'filter.selection.more': { nl: '+{n} meer', en: '' },
  'filter.selection.single': { nl: 'Eén aansluiting — de groepsresultaten vragen er minstens twee.', en: '' },
  // --- G4-④ Bedrijfsscherm (remake: UI_company) -----------------------------------------------------------
  // The control LABELS are NOT here: they come from the server's /company catalogue, verbatim from the
  // AnyLogic Level XML (txt_GCCapacity "Contr. capaciteit (af.)" etc.). Only this screen's own chrome is.
  /** remake — the screen's title; "Bedrijf" is the UI_company subject */
  'company.title': { nl: 'Bedrijfsaansluiting', en: '' },
  /** remake — text9 above cb_selectGC, verbatim */
  'company.selectConnection': { nl: 'Geselecteerde Aansluiting:', en: '' },
  /** remake — button_returnToMainUI LabelText, verbatim */
  'company.back': { nl: 'Terug naar hoofdscherm', en: '' },
  /** lux2 — the screen is only offered for company (GCUtility) connections */
  'company.notACompany': { nl: 'Dit is geen bedrijfsaansluiting — het bedrijfsscherm geldt alleen voor bedrijven.', en: '' },
  /** lux2 — the honest coverage sentence, shown on the screen itself and not only in the PR */
  'company.coverage': { nl: '{live} van {total} knoppen van dit scherm werken; {blocked} staan uit met reden.', en: '' },
  /** lux2 — heading above the disabled controls */
  'company.blockedHeading': { nl: 'Nog niet beschikbaar', en: '' },
  /** lux2 — the audit toggle that reveals the source function behind every control */
  'company.showSources': { nl: 'Toon bronfuncties', en: '' },
  /** lux2 — recompute is running after a company edit */
  'company.recomputing': { nl: 'jaar wordt herrekend…', en: '' },
  /** remake — t_simulateYearToCalculateCostsSmall, verbatim */
  'company.simulateYear': { nl: "Simuleer jaar voor KPI's", en: '' },
  /** lux2 — the connection's own numbers, after the engine recomputed */
  'company.resultsHeading': { nl: 'Resultaten van deze aansluiting', en: '' },
  /** remake — text1/2/3 of gr_TableConnectionCapacity, verbatim */
  'company.capacity.physical': { nl: 'Fysieke capaciteit', en: '' },
  'company.capacity.delivery': { nl: 'Contract capaciteit afname', en: '' },
  'company.capacity.feedin': { nl: 'Contract capaciteit teruglevering', en: '' },
  /** lux2 — the connection is paused in this scenario */
  'company.inactive': { nl: 'Deze aansluiting is niet actief in dit scenario — er zijn geen resultaten.', en: '' },
  /** lux2 — the server refused the batch (e.g. a contract above the physical capacity) */
  'company.rejected': { nl: 'De engine heeft deze waarde geweigerd', en: '' },
} as const satisfies Record<string, LabelRow>

export type LabelKey = keyof typeof LABELS

let current: Lang = 'nl'

/** Switch the UI language (NL ships; EN shows Dutch until its column is filled). */
export function setLang(lang: Lang): void {
  current = lang
}

export function getLang(): Lang {
  return current
}

/** Read a label. Falls back to Dutch whenever the English column is still empty. */
export function t(key: LabelKey, lang: Lang = current): string {
  const row = LABELS[key]
  return (lang === 'en' && row.en) || row.nl
}

/**
 * Read a label and fill its `{placeholders}` — the table stays readable ("Pand met {n} adressen: {id}")
 * instead of being split into prefix/infix rows. An unknown placeholder is left untouched, so a typo shows up
 * on screen rather than silently disappearing.
 */
export function tf(key: LabelKey, vars: Readonly<Record<string, string | number>>, lang: Lang = current): string {
  return t(key, lang).replace(/\{(\w+)\}/g, (whole, name: string) =>
    Object.prototype.hasOwnProperty.call(vars, name) ? String(vars[name]) : whole)
}

/** Coverage of the English column — the i18n-lint number the done-when asks for. */
export function translationCoverage(): { total: number; translated: number } {
  const keys = Object.keys(LABELS) as LabelKey[]
  return { total: keys.length, translated: keys.filter((k) => LABELS[k].en !== '').length }
}
