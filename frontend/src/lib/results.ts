// The results-panel organization, now shaped after the UI-REMAKE's results header
// (`zero_results_UI@main_UI-remake`, delta map: REMAKE_DELTA - results.md §1 "UI_Results shell").
//
// The remake replaced the long-scroll radio-button chart selector with a 3-mode header:
//   • up to 3 MODE buttons — Energie (mandatory) → Financieel (only if its chart list is non-empty) →
//     Duurzaamheid (idem). That is the add-order of `f_initializeResultsUIHeaderButtons`, not XML order.
//   • a FIXED POOL OF 6 CHART-SLOT buttons, re-labelled per mode at runtime
//     (`f_selectResultsUIMode` → `map_chartButtonToCurrentChartType`). Hence the hard rule: max 6 charts
//     per mode; anything beyond slot 6 is dropped with a trace, exactly like the Java original.
//   • Energy forces PROFILES into slot 1 (`f_initializeChartSelection_Energy`), so "enable live plots only"
//     can always reach it.
//
// Everything below is DATA (issue #5's constraint: screens are registry-driven, never hardcoded markup).
// `CHART_SELECTION` is this frontend's stand-in for the project settings the AnyLogic model passes in
// (`settings.resultsUISelectedChartTypes_Energy/_Economic/_Sustainability`); when G3 exposes those through the
// catalog, replace that one constant and the header follows — no component changes.
//
// `available` marks whether the headless engine already serializes the data for that chart; the rest render an
// honest "nog geen data" state (the equivalent of AnyLogic's `gr_chartBlocker`) until the serializer emits
// their series. This file stays the single source of truth for what the results panel shows.

import type { LabelKey } from './i18n/labels'

/** The remake's OL_ResultsUIMode. */
export type ResultsMode = 'energy' | 'economic' | 'sustainability'

export interface ModeDef {
  readonly id: ResultsMode
  /** Button text lives in the string table (map_resultsUIModeToName in the remake). */
  readonly labelKey: LabelKey
  /** Which icon the mode button shows (remake: electricity / euro / sustainability PNGs). */
  readonly icon: 'energy' | 'euro' | 'leaf'
}

/** ADD-ORDER — Energy first and mandatory, then Economic, then Sustainability (f_initializeResultsUIHeaderButtons). */
export const MODES: readonly ModeDef[] = [
  { id: 'energy', labelKey: 'results.mode.energy', icon: 'energy' },
  { id: 'economic', labelKey: 'results.mode.economic', icon: 'euro' },
  { id: 'sustainability', labelKey: 'results.mode.sustainability', icon: 'leaf' },
] as const

export interface ChartDef {
  /** stable id, also the key the render layer switches on */
  readonly id: string
  /** the string-table row naming the panel above the chart itself (A-16 sweep) */
  readonly titleKey: LabelKey
  /** short header-button text, from the string table (remake: map_chartTypeToName) */
  readonly labelKey: LabelKey
  /** which header mode this chart belongs to; null = reachable outside the mode header (KPI strip) */
  readonly mode: ResultsMode | null
  /** the remake's OL_ChartTypes constant, or null when the remake has no such chart type */
  readonly chartType: string | null
  /** the AnyLogic Chart* agent this mirrors (provenance) */
  readonly source: string
  /** does the engine serialize this chart's data yet? */
  readonly available: boolean
  /** the string-table row with one line: what it shows, or what it still needs */
  readonly noteKey: LabelKey
}

export const CHARTS: readonly ChartDef[] = [
  // --- Outside the mode header: KPISUMMARY sits in no remake mode list (REMAKE_DELTA - results.md, defect #2),
  //     and the remake turned it into a tile dashboard — so its tiles ride along as an always-on strip.
  { id: 'kpiSummary', titleKey: 'results.chartTitle.kpiSummary', labelKey: 'results.chart.kpiSummary', mode: null, chartType: 'KPISUMMARY',
    source: 'ChartKPISummary', available: true,
    noteKey: 'results.chartNote.kpiSummary' },

  // --- Energie ---
  { id: 'profielen', titleKey: 'results.chartTitle.profielen', labelKey: 'results.chart.profielen', mode: 'energy',
    chartType: 'PROFILES', source: 'ChartProfielen', available: true,
    noteKey: 'results.chartNote.profielen' },
  { id: 'aansluitingen', titleKey: 'results.chartTitle.aansluitingen', labelKey: 'results.chart.aansluitingen', mode: 'energy',
    chartType: 'BAR_TOTALS', source: 'ChartBars', available: true,
    noteKey: 'results.chartNote.aansluitingen' },
  { id: 'netbelasting', titleKey: 'results.chartTitle.netbelasting', labelKey: 'results.chart.netbelasting', mode: 'energy',
    chartType: 'LOAD_DURATION_CURVES', source: 'ChartNetbelasting', available: true,
    noteKey: 'results.chartNote.netbelasting' },
  { id: 'sankey', titleKey: 'results.chartTitle.sankey', labelKey: 'results.chart.sankey', mode: 'energy',
    chartType: 'SANKEY', source: 'ChartSankey', available: true,
    noteKey: 'results.chartNote.sankey' },
  { id: 'batteries', titleKey: 'results.chartTitle.batteries', labelKey: 'results.chart.batteries', mode: 'energy',
    chartType: 'BATTERY', source: 'ChartBatteries', available: true,
    noteKey: 'results.chartNote.batteries' },
  { id: 'balans', titleKey: 'results.chartTitle.balans', labelKey: 'results.chart.balans', mode: 'energy',
    chartType: null, source: 'ChartBalans', available: true,
    noteKey: 'results.chartNote.balans' },
  { id: 'apparaten', titleKey: 'results.chartTitle.apparaten', labelKey: 'results.chart.apparaten', mode: 'energy',
    chartType: null, source: 'ChartProfielen', available: true,
    noteKey: 'results.chartNote.apparaten' },
  // G5-F1: LIVE. `/results.gto` (model scope) carries the nine numbers ChartGTO's headless case draws — the
  // group transport requirement per direction, the sum of the individual peaks, the collective peak and the
  // contracted capacity. Same shape as the coop-scope block `/coop` already served.
  { id: 'gto', titleKey: 'results.chartTitle.gto', labelKey: 'results.chart.gto', mode: 'energy',
    chartType: 'GTO', source: 'ChartGTO', available: true,
    noteKey: 'results.chartNote.gto' },
  // G5-F1: LIVE. `/results.gelijktijdigheid` carries the four totals + the battery flag of
  // f_setElectricityBalanceChartYear.
  { id: 'gelijktijdigheid', titleKey: 'results.chartTitle.gelijktijdigheid', labelKey: 'results.chart.gelijktijdigheid', mode: 'energy',
    chartType: null, source: 'ChartGelijktijdigheid', available: true,
    noteKey: 'results.chartNote.gelijktijdigheid' },
  // The two gespreksleidraad rows ("Leidraad", "Leidraad bedrijven") were parked on 27 Jul (Auke) until their
  // content exists — see the vault note "Leidraad charts - parked until content".

  // --- Financieel ---
  { id: 'capexOpex', titleKey: 'results.chartTitle.capexOpex', labelKey: 'results.chart.capexOpex', mode: 'economic',
    chartType: 'CAPEX_AND_OPEX', source: 'ChartCAPEXAndOPEX', available: true,
    noteKey: 'results.chartNote.capexOpex' },
  { id: 'connectionCosts', titleKey: 'results.chartTitle.connectionCosts', labelKey: 'results.chart.connectionCosts', mode: 'economic',
    chartType: 'CONNECTION_COSTS', source: 'ChartConnectionCosts', available: true,
    noteKey: 'results.chartNote.connectionCosts' },
  { id: 'energyCosts', titleKey: 'results.chartTitle.energyCosts', labelKey: 'results.chart.energyCosts', mode: 'economic',
    chartType: 'ENERGY_COSTS', source: 'ChartEnergyCosts', available: true,
    noteKey: 'results.chartNote.energyCosts' },
  { id: 'totalCosts', titleKey: 'results.chartTitle.totalCosts', labelKey: 'results.chart.totalCosts', mode: 'economic',
    chartType: 'TOTAL_COSTS', source: 'ChartTotalCosts', available: true,
    noteKey: 'results.chartNote.totalCosts' },

  // --- Duurzaamheid ---
  { id: 'co2', titleKey: 'results.chartTitle.co2', labelKey: 'results.chart.co2', mode: 'sustainability',
    chartType: 'CO2', source: 'ChartCO2', available: true,
    noteKey: 'results.chartNote.co2' },
] as const

/**
 * The project-settings analogue: which charts each mode ASKS for, in the order the buttons should appear.
 * The first four Energy entries and all four Economic entries are the demo project's own lists, verbatim
 * (REMAKE_DELTA - demo.md: Energy = PROFILES, BAR_TOTALS, LOAD_DURATION_CURVES, SANKEY; Economic =
 * CAPEX_AND_OPEX, CONNECTION_COSTS, ENERGY_COSTS, TOTAL_COSTS; Sustainability = CO2).
 *
 * A-41, decided by Auke on 3 Aug 2026, option B: the Energy list appends only the two charts the AnyLogic
 * app already knew and its demo file happened to leave switched off — `batteries` (Opslag) and `gto`. The
 * three buttons we invented ourselves are NOT selected: `balans`, `apparaten` and `gelijktijdigheid`. They
 * stay in the CHARTS catalogue above, because they are working charts and the engine still serves them;
 * they simply have no button. Putting one back is one word in this list.
 *
 * What that costs, from "Analysis - where the results menu deviates from AnyLogic": the month view and the
 * two spreadsheet exports on Balans (its year chart stays reachable through Profielen → Netto balans), the
 * per-device breakdown, and the year electricity balance. Nothing else shows those.
 *
 * The old note here said the list was deliberately longer than six so the 6-slot rule would be visible on
 * screen. That rule is gone — A-42, Auke, 3 Aug: "we laten de limiet vallen en vergeten dat hij ooit
 * bestond" — and with six entries there is nothing left to overflow either way.
 */
export const CHART_SELECTION: Readonly<Record<ResultsMode, readonly string[]>> = {
  energy: ['profielen', 'aansluitingen', 'netbelasting', 'sankey', 'batteries', 'gto'],
  economic: ['capexOpex', 'connectionCosts', 'energyCosts', 'totalCosts'],
  sustainability: ['co2'],
} as const

const byId: ReadonlyMap<string, ChartDef> = new Map(CHARTS.map((c) => [c.id, c]))

export function chartById(id: string): ChartDef | undefined {
  return byId.get(id)
}

/**
 * The charts a mode offers — the port of `f_initializeChartSelection_Energy / _Economic / _Sustainability`,
 * rules included:
 *  1. unknown ids and charts belonging to another mode are rejected (the original throws a RuntimeException;
 *     a thrown error would blank the screen here, so we drop + log with the same message — deviation noted
 *     for the G2 spec);
 *  2. Energy forces PROFILES ('profielen') into the first button.
 *
 * There is no cap on how many buttons a mode may have. The original had exactly six because its six buttons
 * were shapes drawn on a canvas and it could not create a seventh while running; that is a property of the
 * tool it was built in, not of the menu, and nothing here inherits it (A-42).
 */
const loadedCache = new Map<ResultsMode, readonly ChartDef[]>()
const MODE_TRACE_NAME: Readonly<Record<ResultsMode, string>> = {
  energy: 'Energy', economic: 'Economic', sustainability: 'Sustainability',
}

function build(mode: ResultsMode): void {
  const out: ChartDef[] = []
  for (const id of CHART_SELECTION[mode] ?? []) {
    const def = byId.get(id)
    if (!def) {
      console.error(`Selected chart "${id}" does not exist in the chart registry`)
      continue
    }
    if (def.mode !== mode) {
      console.error(
        `Selected chart for ${MODE_TRACE_NAME[mode]} charts found that is not a ${MODE_TRACE_NAME[mode]} Chart: ${id}`,
      )
      continue
    }
    out.push(def)
  }
  // f_initializeChartSelection_Energy: profiles always present and always first.
  if (mode === 'energy') {
    const i = out.findIndex((c) => c.id === 'profielen')
    if (i > 0) out.unshift(out.splice(i, 1)[0])
    else if (i < 0) {
      const p = byId.get('profielen')
      if (p) out.unshift(p)
    }
  }
  loadedCache.set(mode, out)
}

/** Every chart button a mode shows, in order. */
export function loadedCharts(mode: ResultsMode): readonly ChartDef[] {
  // Memoised: the selection is static, and the original runs this once at init.
  if (!loadedCache.has(mode)) build(mode)
  return loadedCache.get(mode) ?? []
}

/** Every chart of a mode the user can reach. Same list — kept as a name callers read better with. */
export function reachableCharts(mode: ResultsMode): readonly ChartDef[] {
  return loadedCharts(mode)
}

/**
 * Which mode buttons the header shows, in add-order: Energy always (it has a PROFILES fallback), Economic and
 * Sustainability only when their chart list is non-empty — so an unserved mode simply doesn't appear
 * (the "graceful" path the delta map asks for on blocked modules).
 */
export function activeModes(): readonly ModeDef[] {
  return MODES.filter((m) => m.id === 'energy' || loadedCharts(m.id).length > 0)
}

/**
 * How many charts of a mode already have engine data, out of how many the user can reach. Rendered next to the
 * mode button (G5-F1) — it used to be exported and imported nowhere, which is how three unreachable charts and
 * one silently-dropped one could sit in the registry unnoticed.
 */
export function availableCount(mode: ResultsMode): { available: number; total: number } {
  const all = reachableCharts(mode)
  return { available: all.filter((c) => c.available).length, total: all.length }
}

/** The whole registry's honesty line, for the proof note: how many chart rows carry engine data. */
export function chartCoverage(): { total: number; available: number; blocked: readonly string[] } {
  return {
    total: CHARTS.length,
    available: CHARTS.filter((c) => c.available).length,
    blocked: CHARTS.filter((c) => !c.available).map((c) => c.id),
  }
}
