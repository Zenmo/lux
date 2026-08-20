import type { LabelKey } from './i18n/labels'
import { activeModes, availableCount, chartById, loadedCharts, overflowCharts, reachableCharts, type ResultsMode } from './results'

export type Dim = 'mode' | 'chart' | 'view' | 'carrier' | 'period'
export type DimState = 'free' | 'locked' | 'off'

export interface Sel {
  mode: ResultsMode
  chart: string
  view: string | null
  carrier: string | null
  period: string | null
}

export interface DimCtx {
  ecCarriers: readonly string[]   // active energy-cost carriers off the payload
  co2Carriers: readonly string[]  // active CO2 carriers off the payload
  fullYear: boolean               // run covers >= 8760 h
}

export interface Opt {
  readonly id: string
  readonly labelKey: LabelKey
  readonly icon: string
  readonly rawLabel?: string      // for options named by the payload (carrier enums) instead of the table
}

export const DIM_ORDER: readonly Dim[] = ['mode', 'chart', 'view', 'carrier', 'period']

export const DIM_WORD: Readonly<Record<Dim | 'search', LabelKey>> = {
  mode: 'rc.dim.mode', chart: 'rc.dim.chart', view: 'rc.dim.view',
  carrier: 'rc.dim.carrier', period: 'rc.dim.period', search: 'rc.dim.search',
}
export const DIM_PANEL: Readonly<Record<Dim, LabelKey>> = {
  mode: 'rc.panel.mode', chart: 'rc.panel.chart', view: 'rc.panel.view',
  carrier: 'rc.panel.carrier', period: 'rc.panel.period',
}

const VIEW_OPTS: Readonly<Record<string, Opt>> = {
  live: { id: 'live', labelKey: 'rc.view.live', icon: 'play' },
  imexp: { id: 'imexp', labelKey: 'rc.view.imexp', icon: 'imexp' },
  consprod: { id: 'consprod', labelKey: 'rc.view.consprod', icon: 'consprod' },
  selfcons: { id: 'selfcons', labelKey: 'rc.view.selfcons', icon: 'selfcons' },
  apparaten: { id: 'apparaten', labelKey: 'results.chart.apparaten', icon: 'devices' },
  duurkromme: { id: 'duurkromme', labelKey: 'rc.view.duurkromme', icon: 'duration' },
  heatmap: { id: 'heatmap', labelKey: 'rc.view.heatmap', icon: 'heatmap' },
  jaar: { id: 'jaar', labelKey: 'rc.view.perQuarter', icon: 'cal-year' },
  maand: { id: 'maand', labelKey: 'rc.view.perMonth', icon: 'cal-month' },
  verdeling: { id: 'verdeling', labelKey: 'rc.view.pie', icon: 'pie' },
}

export const PERIOD_OPTS: Readonly<Record<string, Opt>> = {
  jaar: { id: 'jaar', labelKey: 'common.year', icon: 'cal-year' },
  pwWinter: { id: 'pwWinter', labelKey: 'rc.period.peakWeekOfftake', icon: 'peak-week-high' },
  pwZomer: { id: 'pwZomer', labelKey: 'rc.period.peakWeekFeedin', icon: 'peak-week-low' },
  pdWinter: { id: 'pdWinter', labelKey: 'rc.period.peakDayOfftake', icon: 'peak-day-high' },
  pdZomer: { id: 'pdZomer', labelKey: 'rc.period.peakDayFeedin', icon: 'peak-day-low' },
  dag: { id: 'dag', labelKey: 'rc.period.daytime', icon: 'sun-arc' },
  nacht: { id: 'nacht', labelKey: 'rc.period.night', icon: 'moon' },
  weekdagen: { id: 'weekdagen', labelKey: 'common.weekdays', icon: 'weekdays' },
  weekend: { id: 'weekend', labelKey: 'common.weekend', icon: 'weekend' },
  seizoen: { id: 'seizoen', labelKey: 'results.net.view.season', icon: 'sun' },
  dagnacht: { id: 'dagnacht', labelKey: 'results.net.view.dayNight', icon: 'daynight' },
  weekweekend: { id: 'weekweekend', labelKey: 'results.net.view.weekWeekend', icon: 'weekend' },
}

const CARRIER_ICON: Readonly<Record<string, string>> = {
  ELECTRICITY: 'bolt-circle', HEAT: 'radiator', METHANE: 'flame', PETROLEUM_FUEL: 'fuel',
  HYDROGEN: 'hydrogen', IRON_POWDER: 'iron', ALL: 'merge', Totaal: 'merge',
}
const CARRIER_KEY: Readonly<Record<string, LabelKey>> = {
  ELECTRICITY: 'carrier.electricity', HEAT: 'carrier.heat', METHANE: 'carrier.gas',
  PETROLEUM_FUEL: 'carrier.fuel', HYDROGEN: 'carrier.hydrogen', IRON_POWDER: 'carrier.ironPowder',
  ALL: 'common.allCarriers', Totaal: 'common.total',
}
export function carrierOpt(id: string): Opt {
  const labelKey = CARRIER_KEY[id] ?? 'common.total'
  return { id, labelKey, icon: CARRIER_ICON[id] ?? 'merge', rawLabel: CARRIER_KEY[id] ? undefined : id }
}

export const CHART_ICON: Readonly<Record<string, string>> = {
  profielen: 'profiles', aansluitingen: 'totals', netbelasting: 'grid', sankey: 'flows',
  batteries: 'storage', balans: 'balance', apparaten: 'devices', gto: 'gta',
  gelijktijdigheid: 'simultaneity', capexOpex: 'capex', connectionCosts: 'connection',
  energyCosts: 'energycost', totalCosts: 'totalcost', co2: 'co2', kpiSummary: 'totals',
}
export const MODE_ICON: Readonly<Record<ResultsMode, string>> = { energy: 'bolt', economic: 'euro', sustainability: 'leaf' }

const of = (ids: readonly string[], table: Readonly<Record<string, Opt>>): Opt[] => ids.map((id) => table[id]).filter(Boolean)

export function viewsFor(sel: Sel, ctx: DimCtx): Opt[] {
  switch (sel.chart) {
    case 'profielen': return of(['live', 'imexp', 'consprod'], VIEW_OPTS)
    case 'aansluitingen': return sel.carrier === 'ELECTRICITY' && sel.period === 'jaar' ? of(['selfcons', 'apparaten'], VIEW_OPTS) : []
    case 'netbelasting': return of(['duurkromme', 'heatmap'], VIEW_OPTS)
    case 'balans': return ctx.fullYear ? of(['jaar', 'maand'], VIEW_OPTS) : []
    case 'co2': return sel.carrier === 'Totaal' && ctx.fullYear ? of(['maand', 'verdeling'], VIEW_OPTS) : []
    default: return []
  }
}

export function carrierChoicesFor(sel: Sel, ctx: DimCtx): { opts: Opt[]; lock: string | null } {
  switch (sel.chart) {
    case 'aansluitingen': return { opts: ['ELECTRICITY', 'HEAT', 'ALL'].map(carrierOpt), lock: null }
    case 'energyCosts': return { opts: [...ctx.ecCarriers, 'Totaal'].map(carrierOpt), lock: null }
    case 'co2': return { opts: [...ctx.co2Carriers, 'Totaal'].map(carrierOpt), lock: null }
    case 'sankey': return { opts: [carrierOpt('ALL')], lock: 'ALL' }
    case 'profielen': case 'netbelasting': case 'batteries': case 'balans': case 'apparaten':
    case 'gto': case 'gelijktijdigheid': return { opts: [carrierOpt('ELECTRICITY')], lock: 'ELECTRICITY' }
    default: return { opts: [], lock: null } // capexOpex, connectionCosts, totalCosts: no carrier at all
  }
}

export function periodChoicesFor(sel: Sel, ctx: DimCtx): { opts: Opt[]; lock: string | null } {
  switch (sel.chart) {
    case 'profielen': {
      const detail = sel.view === 'imexp' ? ['jaar', 'pwWinter', 'pwZomer', 'pdWinter', 'pdZomer'] : ['pwWinter', 'pwZomer', 'pdWinter', 'pdZomer']
      return { opts: of(detail, PERIOD_OPTS), lock: null }
    }
    case 'aansluitingen':
      if (sel.carrier !== 'ELECTRICITY') return { opts: of(['jaar'], PERIOD_OPTS), lock: 'jaar' }
      return { opts: of(['jaar', 'pwWinter', 'pwZomer', 'dag', 'nacht', 'weekdagen', 'weekend'], PERIOD_OPTS), lock: null }
    case 'netbelasting':
      if (sel.view === 'heatmap') return { opts: [], lock: null }
      return { opts: of(['jaar', 'seizoen', 'dagnacht', 'weekweekend'], PERIOD_OPTS), lock: null }
    case 'batteries': return { opts: of(['jaar', 'pwWinter', 'pwZomer'], PERIOD_OPTS), lock: null }
    default: return { opts: [], lock: null }
  }
}

export function stateOf(dim: Dim, sel: Sel, ctx: DimCtx): DimState {
  if (dim === 'mode' || dim === 'chart') return 'free'
  if (dim === 'view') return viewsFor(sel, ctx).length > 0 ? 'free' : 'off'
  if (dim === 'carrier') {
    const c = carrierChoicesFor(sel, ctx)
    if (c.opts.length === 0) return 'off'
    return c.lock || c.opts.length === 1 ? 'locked' : 'free' // one option is not a choice
  }
  const p = periodChoicesFor(sel, ctx)
  if (p.opts.length === 0) return 'off'
  return p.lock || p.opts.length === 1 ? 'locked' : 'free'
}

export function optionsOf(dim: Dim, sel: Sel, ctx: DimCtx): Opt[] {
  if (dim === 'view') return viewsFor(sel, ctx)
  if (dim === 'carrier') return carrierChoicesFor(sel, ctx).opts
  if (dim === 'period') return periodChoicesFor(sel, ctx).opts
  return []
}

export function currentOpt(dim: Dim, sel: Sel, ctx: DimCtx): Opt | null {
  const id = dim === 'view' ? sel.view : dim === 'carrier' ? sel.carrier : dim === 'period' ? sel.period : null
  if (id == null) return null
  if (dim === 'carrier') return carrierOpt(id)
  if (dim === 'period') return PERIOD_OPTS[id] ?? null
  return optionsOf(dim, sel, ctx).find((o) => o.id === id) ?? null
}

function resolveCarrier(sel: Sel, ctx: DimCtx): string | null {
  const c = carrierChoicesFor(sel, ctx)
  if (c.opts.length === 0) return sel.carrier // dimension is off: the held value stays, out of sight
  if (c.lock) return c.lock
  return c.opts.some((o) => o.id === sel.carrier) ? sel.carrier : c.opts[0].id
}
function resolveView(sel: Sel, ctx: DimCtx): string | null {
  const vs = viewsFor(sel, ctx)
  if (vs.length === 0) return null
  return vs.some((o) => o.id === sel.view) ? sel.view : vs[0].id
}
function resolvePeriod(sel: Sel, ctx: DimCtx): string | null {
  const p = periodChoicesFor(sel, ctx)
  if (p.opts.length === 0) return sel.period
  if (p.lock) return p.lock
  return p.opts.some((o) => o.id === sel.period) ? sel.period : p.opts[0].id
}

export function ensure(raw: Sel, ctx: DimCtx): Sel {
  const sel: Sel = { ...raw }
  const def = chartById(sel.chart)
  if (!def || !reachableCharts(sel.mode).some((c) => c.id === sel.chart)) {
    sel.chart = loadedCharts(sel.mode)[0]?.id ?? 'profielen'
  }
  sel.carrier = resolveCarrier(sel, ctx)
  sel.view = resolveView(sel, ctx)
  sel.period = resolvePeriod(sel, ctx)
  sel.view = resolveView(sel, ctx) // totals: view exists only on electricity + year, so it follows the period
  return sel
}

export function pick(dim: Dim, id: string, sel: Sel, ctx: DimCtx): Sel {
  const next: Sel = { ...sel }
  if (dim === 'mode') {
    if (!modeAvailable(id as ResultsMode)) return sel
    next.mode = id as ResultsMode
    if (!reachableCharts(next.mode).some((c) => c.id === next.chart && c.available)) {
      next.chart = firstAvailableChart(next.mode)
    }
  } else if (dim === 'chart') {
    const def = chartById(id)
    if (!def || !def.available) return sel
    next.chart = id
    if (def.mode && def.mode !== next.mode) next.mode = def.mode
  } else if (dim === 'view') {
    next.view = id
  } else if (dim === 'carrier') {
    next.carrier = id
  } else {
    next.period = id
  }
  return ensure(next, ctx)
}

export function modeAvailable(mode: ResultsMode): boolean {
  return availableCount(mode).available > 0
}
export function firstAvailableChart(mode: ResultsMode): string {
  const list = reachableCharts(mode)
  return (list.find((c) => c.available) ?? list[0])?.id ?? 'profielen'
}
export function modeOptions(): Array<{ id: ResultsMode; labelKey: LabelKey; icon: string; dead: boolean }> {
  return activeModes().map((m) => ({ id: m.id, labelKey: m.labelKey, icon: MODE_ICON[m.id], dead: !modeAvailable(m.id) }))
}
export function chartOptions(mode: ResultsMode): Array<{ id: string; labelKey: LabelKey; icon: string; dead: boolean; overflow: boolean }> {
  const over = new Set(overflowCharts(mode).map((c) => c.id))
  return reachableCharts(mode).map((c) => ({ id: c.id, labelKey: c.labelKey, icon: CHART_ICON[c.id] ?? 'totals', dead: !c.available, overflow: over.has(c.id) }))
}

export function sameSel(a: Sel, b: Sel): boolean {
  return a.mode === b.mode && a.chart === b.chart && a.view === b.view && a.carrier === b.carrier && a.period === b.period
}

export const DEFAULT_SEL: Sel = { mode: 'energy', chart: 'profielen', view: 'live', carrier: 'ELECTRICITY', period: 'pwWinter' }
