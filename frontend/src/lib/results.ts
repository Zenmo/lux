// The results-panel organization, recovered from the AnyLogic `UI_Results` agent (the ~18 `Chart*` agents it
// switches between with one big radio-button group). We keep the SAME set + provenance, but group them into a
// few logical categories so the panel navigates with category tabs + cards instead of a flat radio list — and
// stays legible on an HD screen. `available` marks whether the headless engine already serializes the data for
// that chart; the rest render an honest "nog geen data" state (the equivalent of AnyLogic's `gr_chartBlocker`)
// until the serializer emits their series. This is the single source of truth for what the results panel shows.

export type ChartCategory = 'overzicht' | 'energie' | 'kosten' | 'milieu'

export interface CategoryDef {
  readonly id: ChartCategory
  readonly label: string
}

export interface ChartDef {
  /** stable id, also the key the render layer switches on */
  readonly id: string
  /** panel title shown to the user */
  readonly title: string
  readonly category: ChartCategory
  /** the AnyLogic Chart* agent this mirrors (provenance) */
  readonly source: string
  /** does the engine serialize this chart's data yet? */
  readonly available: boolean
  /** one line: what it shows (available) or what it still needs (unavailable) */
  readonly note: string
}

export const CATEGORIES: readonly CategoryDef[] = [
  { id: 'overzicht', label: 'Overzicht' },
  { id: 'energie', label: 'Energie & net' },
  { id: 'kosten', label: 'Kosten' },
  { id: 'milieu', label: 'Milieu' },
] as const

export const CHARTS: readonly ChartDef[] = [
  // --- Overzicht ---
  { id: 'kpiSummary', title: 'Kengetallen', category: 'overzicht', source: 'ChartKPISummary', available: true,
    note: 'Productie, verbruik, import/export, zelfconsumptie/-voorziening en de balanssluiting.' },
  { id: 'gespreksleidraad', title: 'Gespreksleidraad', category: 'overzicht', source: 'ChartGespreksLeidraad', available: false,
    note: 'Narratieve samenvatting per gebied/bedrijf — vergt de scenario- + gespreksdata uit de engine.' },

  // --- Energie & net ---
  { id: 'balans', title: 'Netto elektriciteitsbalans (jaar)', category: 'energie', source: 'ChartBalans', available: true,
    note: 'Per kwartier over het jaar: teruglevering (onder nul) vs. afname (boven nul).' },
  { id: 'profielen', title: 'Profielen (zomer- & winterweek)', category: 'energie', source: 'ChartProfielen', available: true,
    note: 'Productie vs. verbruik over een representatieve zomer- en winterweek.' },
  { id: 'apparaten', title: 'Apparaten', category: 'energie', source: 'ChartProfielen', available: true,
    note: 'Per apparaat het jaartotaal (MWh): verbruik en opwek/teruglevering, uitgesplitst uit de elektriciteitsstromen.' },
  { id: 'aansluitingen', title: 'Aansluitingen', category: 'energie', source: 'ChartBars', available: true,
    note: 'Per grid-aansluiting: productie, verbruik, import/export en pieken.' },
  { id: 'netbelasting', title: 'Netbelasting', category: 'energie', source: 'ChartNetbelasting', available: true,
    note: 'Belastingduurkromme van het gebied (jaar/seizoen/dag-nacht/week) met de gecontracteerde capaciteitsgrens.' },
  { id: 'gelijktijdigheid', title: 'Gelijktijdigheid', category: 'energie', source: 'ChartGelijktijdigheid', available: false,
    note: 'Gelijktijdigheidsfactor van vraag/aanbod — vergt de gelijktijdigheidsberekening uit de engine.' },
  { id: 'sankey', title: 'Energiestromen (Sankey)', category: 'energie', source: 'ChartSankey', available: true,
    note: 'Sankey van bron naar verbruik per drager: zelfconsumptie, import per drager en export.' },
  { id: 'batteries', title: 'Batterijen', category: 'energie', source: 'ChartBatteries', available: true,
    note: 'Laadtoestand (SOC) over jaar en piekweken, met capaciteit, laadcycli en geschatte levensduur. Leeg zonder batterijen in het scenario.' },
  { id: 'gto', title: 'GTO', category: 'energie', source: 'ChartGTO', available: false,
    note: 'Grootste transportonttrekking / netmetriek — vergt de GTO-berekening uit de engine.' },

  // --- Kosten ---
  { id: 'energyCosts', title: 'Energiekosten', category: 'kosten', source: 'ChartEnergyCosts', available: true,
    note: 'Importkosten, exportopbrengst en netto energiekosten per maand en per drager (day-ahead-prijs, energiebelasting-staffel en btw).' },
  { id: 'capexOpex', title: 'CAPEX & OPEX', category: 'kosten', source: 'ChartCAPEXAndOPEX', available: true,
    note: 'Investerings- en exploitatiekosten per jaar en over de levensduur, per asset-type of als totaal.' },
  { id: 'connectionCosts', title: 'Aansluitkosten', category: 'kosten', source: 'ChartConnectionCosts', available: true,
    note: 'Nettarieven per aansluiting (fysiek, contract, transport, maandpiek) — alleen per individuele aansluiting, en alleen met een netbeheerder-tariefblad (ENEXIS).' },
  { id: 'totalCosts', title: 'Totale kosten', category: 'kosten', source: 'ChartTotalCosts', available: true,
    note: 'Som van energiekosten, aansluitkosten en CAPEX & OPEX per jaar — alleen per individuele aansluiting.' },

  // --- Milieu ---
  { id: 'co2', title: 'CO₂-uitstoot', category: 'milieu', source: 'ChartCO2', available: true,
    note: 'CO₂ door energie-import: per maand en per drager (elektriciteit via het uurlijkse emissieprofiel, overige dragers via de life-cycle-factoren).' },
] as const

/** Charts of one category, in declaration order. */
export function chartsIn(category: ChartCategory): readonly ChartDef[] {
  return CHARTS.filter((c) => c.category === category)
}

/** How many charts in a category already have engine data (for the tab badge). */
export function availableCount(category: ChartCategory): number {
  return CHARTS.reduce((n, c) => (c.category === category && c.available ? n + 1 : n), 0)
}
