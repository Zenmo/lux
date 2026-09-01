// The results panel's chart registry, driving a 3-mode header:
//   • up to 3 mode buttons — Energy (always shown), Financial and Sustainability (only when their chart
//     list is non-empty), in that order.
//   • a fixed pool of 6 chart-slot buttons, re-labelled per mode.
//   • Energy always forces the profiles chart into slot 1.
//
// Everything below is data: screens are registry-driven, never hardcoded markup. `CHART_SELECTION` stands
// in for project settings the engine will eventually serve through the catalog; swapping that one constant
// for a served value moves the header along with it, with no component changes.
//
// `available` marks whether the engine already serializes data for that chart; charts that don't yet render
// an honest "no data yet" state instead. This file is the single source of truth for what the panel shows.

import type { LabelKey } from './i18n/labels'

export type ResultsMode = 'energy' | 'economic' | 'sustainability'

export interface ModeDef {
  readonly id: ResultsMode
  readonly labelKey: LabelKey
  readonly icon: 'energy' | 'euro' | 'leaf'
}

/** Add-order: Energy first and mandatory, then Economic, then Sustainability. */
export const MODES: readonly ModeDef[] = [
  { id: 'energy', labelKey: 'results.mode.energy', icon: 'energy' },
  { id: 'economic', labelKey: 'results.mode.economic', icon: 'euro' },
  { id: 'sustainability', labelKey: 'results.mode.sustainability', icon: 'leaf' },
] as const

/** The header has exactly this many chart buttons, in every mode. */
export const MAX_CHART_SLOTS = 6

export interface ChartDef {
  /** stable id, also the key the render layer switches on */
  readonly id: string
  /** string-table row naming the panel above the chart itself */
  readonly titleKey: LabelKey
  /** short header-button text */
  readonly labelKey: LabelKey
  /** which header mode this chart belongs to; null = reachable outside the mode header (KPI strip) */
  readonly mode: ResultsMode | null
  /** the chart-type constant the engine payload uses to select this chart, or null if it has none */
  readonly chartType: string | null
  /** short provenance label for this chart's origin */
  readonly source: string
  /** does the engine serialize this chart's data yet? */
  readonly available: boolean
  /** string-table row with one line: what it shows, or what it still needs */
  readonly noteKey: LabelKey
}

export const CHARTS: readonly ChartDef[] = [
  // KPI summary sits outside the mode header, as an always-on tile strip.
  { id: 'kpiSummary', titleKey: 'results.chartTitle.kpiSummary', labelKey: 'results.chart.kpiSummary', mode: null, chartType: 'KPISUMMARY',
    source: 'ChartKPISummary', available: true,
    noteKey: 'results.chartNote.kpiSummary' },

  // --- Energy ---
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
  { id: 'gto', titleKey: 'results.chartTitle.gto', labelKey: 'results.chart.gto', mode: 'energy',
    chartType: 'GTO', source: 'ChartGTO', available: true,
    noteKey: 'results.chartNote.gto' },
  { id: 'gelijktijdigheid', titleKey: 'results.chartTitle.gelijktijdigheid', labelKey: 'results.chart.gelijktijdigheid', mode: 'energy',
    chartType: null, source: 'ChartGelijktijdigheid', available: true,
    noteKey: 'results.chartNote.gelijktijdigheid' },

  // --- Financial ---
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

  // --- Sustainability ---
  { id: 'co2', titleKey: 'results.chartTitle.co2', labelKey: 'results.chart.co2', mode: 'sustainability',
    chartType: 'CO2', source: 'ChartCO2', available: true,
    noteKey: 'results.chartNote.co2' },
] as const

/**
 * Which charts each mode asks for, in the order the buttons should appear. Storage, Balance, Devices, GTO
 * and Simultaneity stay in CHARTS above — the registry still knows them, and adding their id back here is
 * the one edit that returns them to the header — but they aren't currently offered.
 */
export const CHART_SELECTION: Readonly<Record<ResultsMode, readonly string[]>> = {
  energy: ['profielen', 'aansluitingen', 'netbelasting', 'sankey'],
  economic: ['capexOpex', 'connectionCosts', 'energyCosts', 'totalCosts'],
  sustainability: ['co2'],
} as const

const byId: ReadonlyMap<string, ChartDef> = new Map(CHARTS.map((c) => [c.id, c]))

export function chartById(id: string): ChartDef | undefined {
  return byId.get(id)
}

/**
 * Which fields of the results payload each chart draws — the join between this registry and the scope block
 * the server sends (`ResultsData.scope.notApplicable`, which names payload FIELDS, not charts).
 *
 * The server describes its own payload; this table turns that into "which buttons go dark". Keeping the
 * mapping here rather than server-side is the point: the server has no business knowing the chart registry,
 * and the registry is the one place that decides what a screen offers (issue #5).
 *
 * `aansluitingen` (Totals) is the entry that needs a second look: it draws carrier totals from `sankey`, and
 * only its CSV export needs `gridConnections`. So a scope without the connection table (a connection, a
 * building total) does NOT lose the chart, it loses the export — which is why `gridConnections` names no
 * chart here at all; that swap lives in the panel, next to the export button. A scope without `sankey` (a
 * transformer, which meters a net flow and nothing else) does lose the chart.
 *
 * Charts absent from this table draw from blocks every scope has, so no scope can switch them off —
 * `profielen` and `netbelasting` are both built from `yearBalance_kW` / `netLoad`, which is exactly what a
 * transformer can still answer.
 */
const CHART_NEEDS: Readonly<Record<string, readonly string[]>> = {
  aansluitingen: ['sankey'],
  sankey: ['sankey'],
  batteries: ['batteries'],
  gto: ['gto'],
  gelijktijdigheid: ['gelijktijdigheid'],
  capexOpex: ['capexOpex'],
  connectionCosts: ['connectionCosts'],
  energyCosts: ['energyCosts'],
  totalCosts: ['totalCosts'],
  co2: ['co2'],
}

/** The charts a scope cannot answer, given the payload fields it says it cannot produce. */
export function chartsNotApplicable(notApplicableFields: readonly string[]): ReadonlySet<string> {
  const fields = new Set(notApplicableFields)
  const out = new Set<string>()
  for (const [chartId, needs] of Object.entries(CHART_NEEDS)) {
    if (needs.some((field) => fields.has(field))) out.add(chartId)
  }
  return out
}

/**
 * Can this scope draw the CONSUMPTION/PRODUCTION pair at all, or only the net import/export line?
 *
 * The pair is drawn from the week slices (a week or a day) and from the asset flows (the year). A
 * transformer meters neither — it has one net balance per time step and no idea which device or which
 * direction produced it — so `summerWeek` in `notApplicable` is the payload saying that reading does not
 * exist here. `resultsBar.pagesFor` reads this and offers Profielen only its Import/Export page.
 */
export function consProdAvailable(notApplicableFields: readonly string[]): boolean {
  return !notApplicableFields.includes('summerWeek')
}

/**
 * The charts actually loaded into a mode's 6 slots:
 *  1. unknown ids and charts belonging to another mode are dropped with a console error rather than
 *     thrown, so a bad id can't blank the screen;
 *  2. Energy forces 'profielen' into slot 1;
 *  3. never more than MAX_CHART_SLOTS; surplus charts are dropped from the tail.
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
  // Profiles is always present and always first in Energy mode.
  if (mode === 'energy') {
    const i = out.findIndex((c) => c.id === 'profielen')
    if (i > 0) out.unshift(out.splice(i, 1)[0])
    else if (i < 0) {
      const p = byId.get('profielen')
      if (p) out.unshift(p)
    }
  }
  // The 6-slot rule still decides what goes in the header's six buttons, but what falls out is returned
  // as an overflow list rather than silently dropped, so the panel can render it in a labelled second row.
  const overflow = out.length > MAX_CHART_SLOTS ? out.splice(MAX_CHART_SLOTS) : []
  loadedCache.set(mode, out)
  overflowCache.set(mode, overflow)
}

/** The charts in the mode's six header buttons. */
export function loadedCharts(mode: ResultsMode): readonly ChartDef[] {
  // Memoised: the selection is static and only needs computing once.
  if (!loadedCache.has(mode)) build(mode)
  return loadedCache.get(mode) ?? []
}

/** The charts the 6-slot rule pushed out of the header. Empty for a mode that fits within 6. */
export function overflowCharts(mode: ResultsMode): readonly ChartDef[] {
  if (!overflowCache.has(mode)) build(mode)
  return overflowCache.get(mode) ?? []
}

/** Every chart of a mode that the user can actually reach: the six slots plus the overflow row. */
export function reachableCharts(mode: ResultsMode): readonly ChartDef[] {
  return [...loadedCharts(mode), ...overflowCharts(mode)]
}

/**
 * Which mode buttons the header shows, in add-order: Energy always, Economic and Sustainability only
 * when their chart list is non-empty — an unserved mode simply doesn't appear.
 */
export function activeModes(): readonly ModeDef[] {
  return MODES.filter((m) => m.id === 'energy' || loadedCharts(m.id).length > 0)
}

/** How many charts of a mode already have engine data, out of how many the user can reach. */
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
