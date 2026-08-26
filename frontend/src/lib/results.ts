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

/** The header has exactly this many chart buttons, in every mode. Hard rule from the remake. */
export const MAX_CHART_SLOTS = 6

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
 * CAPEX_AND_OPEX, CONNECTION_COSTS, ENERGY_COSTS, TOTAL_COSTS; Sustainability = CO2). The Energy list then
 * appends the charts lux2 serializes that the demo left commented out — deliberately MORE than 6 (nine since
 * the two leidraad rows were parked on 27 Jul), so the 6-slot rule is visible in the running app instead of
 * merely asserted.
 */
export const CHART_SELECTION: Readonly<Record<ResultsMode, readonly string[]>> = {
  // Feedback batch 1 (Auke, 20 Aug 2026): Opslag, Balans, Apparaten, GTO and Gelijktijdigheid leave the
  // header. They stay in CHARTS above — the registry still knows them, and re-selecting them here is the
  // one edit that brings them back — but they are not offered, so Energy is the design's four.
  energy: ['profielen', 'aansluitingen', 'netbelasting', 'sankey'],
  economic: ['capexOpex', 'connectionCosts', 'energyCosts', 'totalCosts'],
  sustainability: ['co2'],
} as const

const byId: ReadonlyMap<string, ChartDef> = new Map(CHARTS.map((c) => [c.id, c]))

export function chartById(id: string): ChartDef | undefined {
  return byId.get(id)
}

/**
 * Which field of the results payload each chart draws — the join between this registry and the scope block
 * the server sends (`ResultsData.scope.notApplicable`, which names payload FIELDS, not charts).
 *
 * The server describes its own payload; this table turns that into "which buttons go dark". Keeping the
 * mapping here rather than server-side is the point: the server has no business knowing the chart registry,
 * and the registry is the one place that decides what a screen offers (issue #5).
 *
 * Charts absent from this table draw from blocks every scope has, so no scope can switch them off.
 */
const CHART_NEEDS: Readonly<Record<string, string>> = {
  gto: 'gto',
  connectionCosts: 'connectionCosts',
  totalCosts: 'totalCosts',
  aansluitingen: 'gridConnections',
}

/**
 * The charts a scope cannot answer, given the payload fields it says it cannot produce.
 *
 * `aansluitingen` (Totals) is the one that needs a second look: it draws carrier totals from `sankey`, which
 * every scope has — only its CSV export needs the connection table. So a scope without `gridConnections` does
 * NOT lose the chart; it loses the export. That exception lives in the panel, next to the export button.
 */
export function chartsNotApplicable(notApplicableFields: readonly string[]): ReadonlySet<string> {
  const fields = new Set(notApplicableFields)
  const out = new Set<string>()
  for (const [chartId, field] of Object.entries(CHART_NEEDS)) {
    if (chartId === 'aansluitingen') continue // see the note above: it loses its export, not itself
    if (fields.has(field)) out.add(chartId)
  }
  return out
}

/**
 * The charts actually loaded into a mode's 6 slots — the port of `f_initializeChartSelection_Energy /
 * _Economic / _Sustainability`, rules included:
 *  1. unknown ids and charts belonging to another mode are rejected (the original throws a RuntimeException;
 *     a thrown error would blank the screen here, so we drop + log with the same message — deviation noted
 *     for the G2 spec);
 *  2. Energy forces PROFILES ('profielen') into slot 1;
 *  3. never more than MAX_CHART_SLOTS; surplus charts are dropped from the tail with a trace.
 */
const loadedCache = new Map<ResultsMode, readonly ChartDef[]>()
const overflowCache = new Map<ResultsMode, readonly ChartDef[]>()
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
  // G5-F1 — the 6-slot rule, kept, but no longer a SILENT drop. The original throws away everything past slot 6
  // with only a trace; this frontend used to reproduce that with a console.info, which meant `apparaten` and
  // `gto` were selected, invisible, and nobody could tell from the screen. The rule still decides what goes in
  // the header's six physical buttons — that is faithful and stays — but what falls out is now RETURNED as the
  // overflow list, and the panel renders it in a second, clearly-labelled row. Deviation, stated on screen:
  // the original would leave those charts unreachable.
  const overflow = out.length > MAX_CHART_SLOTS ? out.splice(MAX_CHART_SLOTS) : []
  loadedCache.set(mode, out)
  overflowCache.set(mode, overflow)
}

/** The charts in the mode's six header buttons — the original's own selection, unchanged. */
export function loadedCharts(mode: ResultsMode): readonly ChartDef[] {
  // Memoised: the selection is static, and the original runs this once at init.
  if (!loadedCache.has(mode)) build(mode)
  return loadedCache.get(mode) ?? []
}

/**
 * G5-F1 — the charts the 6-slot rule pushed out of the header. Empty for a mode that fits. The panel shows
 * them in a labelled second row, so "the original drops these" is visible instead of console-only.
 */
export function overflowCharts(mode: ResultsMode): readonly ChartDef[] {
  if (!overflowCache.has(mode)) build(mode)
  return overflowCache.get(mode) ?? []
}

/** Every chart of a mode that the user can actually reach: the six slots plus the overflow row. */
export function reachableCharts(mode: ResultsMode): readonly ChartDef[] {
  return [...loadedCharts(mode), ...overflowCharts(mode)]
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
