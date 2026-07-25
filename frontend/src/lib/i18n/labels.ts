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
