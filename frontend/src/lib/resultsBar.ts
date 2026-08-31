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
  /**
   * WHICH PAGE OF A PAGED VIEW. Only Profielen's Full Simulation has pages today (Consumptie/Productie and
   * Import/Export, the two views it replaced), so everywhere else this is null and nothing reads it.
   *
   * It is part of `Sel` rather than component state because it is part of WHAT YOU ARE LOOKING AT: the
   * sentence names it, the search jumps to it, and preview-then-commit has to be able to put it back. It is
   * deliberately NOT a `Dim`: `DIM_ORDER` is the bar, and the whole point of the merge is that the bar has
   * one cell for these two and the choice between them lives inside the view.
   */
  page: string | null
}

export interface DimCtx {
  ecCarriers: readonly string[]   // active energy-cost carriers off the payload
  co2Carriers: readonly string[]  // active CO2 carriers off the payload
  fullYear: boolean               // run covers >= 8760 h
  /** `J_RapidRunData.storeTotalAssetFlows` off the payload (charts.ts) — see `periodChoicesFor`. */
  storeTotalAssetFlows: boolean
}

export interface Opt {
  readonly id: string
  readonly labelKey: LabelKey
  readonly icon: string
  readonly rawLabel?: string      // for options named by the payload (carrier enums) instead of the table
}

/**
 * THE CELLS OF THE BAR — and `view` is no longer one of them (issue #154).
 *
 * Weergave was never a dimension you choose on its own: every list it can offer is a list the CHART decides
 * (`viewsFor`), and half the charts offer none at all, so the cell spent most of its life switched off while
 * still taking a fifth of the bar. It is now a SECOND SECTION INSIDE THE CHART PANEL: pick a chart, and its
 * views appear under the chart row — or, when the chart has no views to offer, the panel closes and the chart
 * is simply shown.
 *
 * `'view'` stays a `Dim` everywhere else: `stateOf`, `optionsOf`, `pick` and `DIM_WORD`/`DIM_PANEL` are what
 * that second section is built from, and the sub-line under the chart title still names the view.
 */
export const DIM_ORDER: readonly Dim[] = ['mode', 'chart', 'carrier', 'period']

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
  fullsim: { id: 'fullsim', labelKey: 'rc.view.fullsim', icon: 'fullsim' },
  selfcons: { id: 'selfcons', labelKey: 'rc.view.selfcons', icon: 'selfcons' },
  apparaten: { id: 'apparaten', labelKey: 'results.chart.apparaten', icon: 'devices' },
  duurkromme: { id: 'duurkromme', labelKey: 'rc.view.duurkromme', icon: 'duration' },
  heatmap: { id: 'heatmap', labelKey: 'rc.view.heatmap', icon: 'heatmap' },
  jaar: { id: 'jaar', labelKey: 'rc.view.perQuarter', icon: 'cal-year' },
  maand: { id: 'maand', labelKey: 'rc.view.perMonth', icon: 'cal-month' },
  verdeling: { id: 'verdeling', labelKey: 'rc.view.pie', icon: 'pie' },
}

/**
 * The two readings of Profielen: the consumption/production pair, or the net import/export line.
 *
 * They have been a lot of things — two views, then two pages behind a strip inside the picture, and now
 * pages again but named on the Weergave list beside the view they sit in ("Jaarsimulatie - Import/Export").
 * Through all of it they kept their own ids, icons and label rows, and that is why each move was a small
 * one: what changes is WHERE the choice is made, never what the reader is choosing between.
 */
const PAGE_OPTS: Readonly<Record<string, Opt>> = {
  consprod: { id: 'consprod', labelKey: 'rc.view.consprod', icon: 'consprod' },
  imexp: { id: 'imexp', labelKey: 'rc.view.imexp', icon: 'imexp' },
}

export const PERIOD_OPTS: Readonly<Record<string, Opt>> = {
  jaar: { id: 'jaar', labelKey: 'common.year', icon: 'cal-year' },
  week: { id: 'week', labelKey: 'common.week', icon: 'cal-week' },
  oneDay: { id: 'oneDay', labelKey: 'common.day', icon: 'cal-day' },
  pwWinter: { id: 'pwWinter', labelKey: 'rc.period.peakWeekOfftake', icon: 'peak-week-high' },
  pwZomer: { id: 'pwZomer', labelKey: 'rc.period.peakWeekFeedin', icon: 'peak-week-low' },
  pdWinter: { id: 'pdWinter', labelKey: 'rc.period.peakDayOfftake', icon: 'peak-day-high' },
  pdZomer: { id: 'pdZomer', labelKey: 'rc.period.peakDayFeedin', icon: 'peak-day-low' },
  // THE SAME FOUR WINDOWS WHEN THE ENGINE STORED NO PER-DEVICE PROFILE (`storeTotalAssetFlows` off): the
  // engine's own FIXED summer and winter week (`am_assetFlowsSummerWeek_kW` / `...WinterWeek...`, always
  // 0.25 h over 168 h) instead of a peak week searched for in the year. A calendar icon rather than a peak
  // one, for the same reason the name changes: nothing was searched for. See `periodChoicesFor`.
  wZomer: { id: 'wZomer', labelKey: 'common.summerWeek', icon: 'cal-week' },
  wWinter: { id: 'wWinter', labelKey: 'common.winterWeek', icon: 'cal-week' },
  dZomer: { id: 'dZomer', labelKey: 'rc.period.summerDay', icon: 'cal-day' },
  dWinter: { id: 'dWinter', labelKey: 'rc.period.winterDay', icon: 'cal-day' },
  dag: { id: 'dag', labelKey: 'rc.period.daytime', icon: 'sun' },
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
    case 'profielen': return of(['fullsim', 'live'], VIEW_OPTS)
    case 'aansluitingen': return sel.carrier === 'ELECTRICITY' && sel.period === 'jaar' ? of(['selfcons', 'apparaten'], VIEW_OPTS) : []
    case 'netbelasting': return of(['duurkromme', 'heatmap'], VIEW_OPTS)
    case 'balans': return ctx.fullYear ? of(['jaar', 'maand'], VIEW_OPTS) : []
    case 'co2': return sel.carrier === 'Totaal' && ctx.fullYear ? of(['maand', 'verdeling'], VIEW_OPTS) : []
    default: return []
  }
}

/**
 * The pages the CURRENT view offers, or none — the one place that knows which views are paged.
 *
 * BOTH of Profielen's views are paged now. Consumptie/Productie and Import/Export are back on the Weergave
 * list as one option per combination, and "Live" without a page would be the odd one out on a list of four:
 * it used to stack all three panels at once, which is a third reading of the same run and not a view the
 * reader asked for. Live now reads like Jaarsimulatie does — the pair, or the net line.
 */
export function pagesFor(sel: Sel, _ctx: DimCtx): Opt[] {
  if (sel.chart === 'profielen') return of(['consprod', 'imexp'], PAGE_OPTS)
  return []
}

/** One row of the Weergave list: a view, and the page inside it when that view has pages. */
export interface ViewOpt {
  /** `view` or `view|page` — unique within the list, and what the markup keys on. */
  readonly id: string
  readonly view: string
  readonly page: string | null
  readonly viewKey: LabelKey
  readonly pageKey: LabelKey | null
  readonly icon: string
  readonly dead: boolean
}

/**
 * THE WEERGAVE LIST, FLATTENED — one button per thing you can actually be looking at.
 *
 * Profielen has two views and two pages inside each, and offering them as two lists one above the other
 * asks the reader to hold a product in their head. So the product is drawn: four buttons, each naming both
 * halves ("Jaarsimulatie - Consumptie/Productie"). Every other chart has no pages, so its list is exactly
 * its views and this function is the identity on them.
 *
 * The label is composed by the CALLER out of `viewKey` and `pageKey` — this file never calls `t()`, and the
 * two halves are separate rows of the string table on purpose: the view names appear on their own in the
 * chart's sub-line.
 *
 * Deadness is the VIEW's (`optDead`): Live is struck through and inert, so both of its pages are too.
 */
export function viewOptionsFor(sel: Sel, ctx: DimCtx): ViewOpt[] {
  const out: ViewOpt[] = []
  for (const v of viewsFor(sel, ctx)) {
    const dead = optDead('view', v.id)
    const pages = pagesFor({ ...sel, view: v.id }, ctx)
    if (pages.length === 0) {
      out.push({ id: v.id, view: v.id, page: null, viewKey: v.labelKey, pageKey: null, icon: v.icon, dead })
      continue
    }
    // The PAGE's icon, not the view's: the page is what changes the picture (the consumption/production pair
    // against the net line), and these two icons were drawn for exactly that distinction.
    for (const p of pages) {
      out.push({ id: `${v.id}|${p.id}`, view: v.id, page: p.id, viewKey: v.labelKey, pageKey: p.labelKey, icon: p.icon, dead })
    }
  }
  return out
}

/** The id `viewOptionsFor` gives to whatever the selection is standing on right now. */
export function viewOptId(sel: Sel): string | null {
  if (sel.view == null) return null
  return sel.page == null ? sel.view : `${sel.view}|${sel.page}`
}

export function pageOpt(id: string): Opt | null { return PAGE_OPTS[id] ?? null }

export function carrierChoicesFor(sel: Sel, ctx: DimCtx): { opts: Opt[]; lock: string | null } {
  switch (sel.chart) {
    case 'aansluitingen': return { opts: ['ELECTRICITY', 'HEAT', 'ALL'].map(carrierOpt), lock: null }
    case 'energyCosts': return { opts: [...ctx.ecCarriers, 'Totaal'].map(carrierOpt), lock: null }
    case 'co2': return { opts: [...ctx.co2Carriers, 'Totaal'].map(carrierOpt), lock: null }
    case 'sankey': return { opts: [carrierOpt('ALL')], lock: 'ALL' }
    // Feedback batch 1: Profielen offers all three carriers on every view. Only electricity has a time
    // series in the payload; the other two are honest empty states rather than an invented curve.
    case 'profielen': return { opts: ['ELECTRICITY', 'HEAT', 'ALL'].map(carrierOpt), lock: null }
    case 'netbelasting': case 'batteries': case 'balans': case 'apparaten':
    case 'gto': case 'gelijktijdigheid': return { opts: [carrierOpt('ELECTRICITY')], lock: 'ELECTRICITY' }
    default: return { opts: [], lock: null } // capexOpex, connectionCosts, totalCosts: no carrier at all
  }
}

/**
 * THE PERIODE LIST, AND WHY TWO OF THE FOUR CHARTS HAVE TWO OF THEM (issue #153).
 *
 * A period may only be offered where the engine kept data that can answer it, and for two charts that is a
 * question about `J_RapidRunData.storeTotalAssetFlows` — the flag that decides whether the per-device
 * accumulators were kept per quarter-hour (35 040 samples) or as 365 daily averages. What each period needs:
 *
 *   Net year balance          `am_totalBalanceAccumulators_kW[ELECTRICITY]`, always 0.25 h    NOT flag-bound
 *   Per-device YEAR series    `am_assetFlowsAccumulators_kW`, 0.25 h on / 24 h off            FLAG-BOUND
 *   Per-device WEEK series    `am_assetFlowsSummerWeek_kW` / `...WinterWeek...`, always 0.25 h over 168 h
 *                                                                                             NOT flag-bound
 *   Battery week slice        serializer `batteryWeekOf` — peak week on, FIXED week off        FLAG-BOUND
 *
 * So the flag never takes a period away; it changes WHICH WEEK two of them name. With the profile stored,
 * the four windows are peaks searched for in the year (Piekweek/Piekdag, afname and invoeding). Without it,
 * a per-device peak cannot be searched for — daily averages have no peak quarter-hour — and what the engine
 * does have is its own fixed summer and winter week, which is what those options are then called.
 *
 * TOTALEN and NETBELASTING do not move: both read `yearBalance_kW`, which is always full resolution, so
 * their peak weeks and duration curves are as findable with the flag off as with it on.
 *
 * As it stands the right-hand column is unreachable: the engine passes `true` at all three construction
 * sites and the rule that would set it false is commented out in the `J_RapidRunData` constructor. The check
 * is here for when that changes — and reading it off the payload (charts.ts `storeTotalAssetFlows`) is what
 * makes the list follow the engine rather than a second opinion held here.
 */
export function periodChoicesFor(sel: Sel, ctx: DimCtx): { opts: Opt[]; lock: string | null } {
  switch (sel.chart) {
    case 'profielen': {
      // Feedback batch 1: Live is a week or a day; the reading view gets the year and the four peaks. The
      // period belongs to the VIEW and not to the page, so turning from Consumptie/Productie to Import/Export
      // keeps the window you are standing in — that is half of what merging them buys.
      const windows = ctx.storeTotalAssetFlows
        ? ['jaar', 'pwWinter', 'pwZomer', 'pdWinter', 'pdZomer']
        : ['jaar', 'wZomer', 'wWinter', 'dZomer', 'dWinter']
      const set = sel.view === 'live' ? ['week', 'oneDay'] : windows
      return { opts: of(set, PERIOD_OPTS), lock: null }
    }
    case 'aansluitingen':
      if (sel.carrier !== 'ELECTRICITY') return { opts: of(['jaar'], PERIOD_OPTS), lock: 'jaar' }
      return { opts: of(['jaar', 'pwWinter', 'pwZomer', 'dag', 'nacht', 'weekdagen', 'weekend'], PERIOD_OPTS), lock: null }
    case 'netbelasting':
      if (sel.view === 'heatmap') return { opts: [], lock: null }
      return { opts: of(['jaar', 'seizoen', 'dagnacht', 'weekweekend'], PERIOD_OPTS), lock: null }
    // Opslag branches on the flag in the SERIALIZER, not here: `batteryWeekOf` fills the same two slots from
    // the peak week or from the fixed week depending on it. These two names follow that choice.
    case 'batteries':
      return { opts: of(ctx.storeTotalAssetFlows ? ['jaar', 'pwWinter', 'pwZomer'] : ['jaar', 'wZomer', 'wWinter'], PERIOD_OPTS), lock: null }
    default: return { opts: [], lock: null }
  }
}

// Feedback batch 2: two carriers and one view are drawn, struck through and inert wherever they are offered.
// They keep their place — a choice that vanishes is one the reader stops looking for — but nothing can land
// on them: not a click, not a hover preview, and not a fall-back when some other dimension moves.
const DEAD_OPTS: Readonly<Record<string, ReadonlySet<string>>> = {
  carrier: new Set(['HEAT', 'ALL']),
  view: new Set(['heatmap', 'live']),
}
export function optDead(dim: Dim, id: string): boolean {
  return DEAD_OPTS[dim]?.has(id) ?? false
}
const firstAlive = (opts: Opt[], dim: Dim): Opt | undefined => opts.find((o) => !optDead(dim, o.id)) ?? undefined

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
  if (c.lock) return c.lock                   // a lock is the chart's own answer, not one of the offered options
  const held = sel.carrier != null && c.opts.some((o) => o.id === sel.carrier) && !optDead('carrier', sel.carrier)
  return held ? sel.carrier : (firstAlive(c.opts, 'carrier') ?? c.opts[0]).id
}
function resolveView(sel: Sel, ctx: DimCtx): string | null {
  const vs = viewsFor(sel, ctx)
  if (vs.length === 0) return null
  const held = sel.view != null && vs.some((o) => o.id === sel.view) && !optDead('view', sel.view)
  return held ? sel.view : (firstAlive(vs, 'view') ?? vs[0]).id
}
function resolvePage(sel: Sel, ctx: DimCtx): string | null {
  const ps = pagesFor(sel, ctx)
  if (ps.length === 0) return null
  return sel.page != null && ps.some((o) => o.id === sel.page) ? sel.page : ps[0].id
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
  sel.page = resolvePage(sel, ctx)  // after the view: a page only exists inside the view that offers it
  return sel
}

export function pick(dim: Dim, id: string, sel: Sel, ctx: DimCtx): Sel {
  const next: Sel = { ...sel }
  if (dim === 'mode') {
    if (!modeAvailable(id as ResultsMode)) return sel
    next.mode = id as ResultsMode
    if (!reachableCharts(next.mode).some((c) => c.id === next.chart && c.available)) {
      next.chart = firstAvailableChart(next.mode)
      next.period = null
    }
  } else if (dim === 'chart') {
    const def = chartById(id)
    if (!def || !def.available) return sel
    // A LOCKED value is not a choice, so it does not follow the reader to the next chart. Leaving Flows —
    // which is always all carriers — used to hand "all carriers" to Profiles, which then opened on an empty
    // panel for a carrier nobody picked. The freely-choosable dimension starts from its own first option.
    const wasLocked = carrierChoicesFor(sel, ctx).lock
    next.chart = id
    if (def.mode && def.mode !== next.mode) next.mode = def.mode
    if (wasLocked && !carrierChoicesFor(next, ctx).lock) next.carrier = null
    // A NEW CHART OPENS ON ITS OWN FIRST PERIOD. Carrying the held one across looks thrifty and reads as a
    // fault: arriving on Totalen with "piekweek afname" still set drew the window's import/export bars and
    // took the Weergave cell away with it, because Totalen's two views are year totals. The period is the
    // one dimension whose meaning changes completely from chart to chart, so it starts fresh. (Batch 2.)
    if (next.chart !== sel.chart) next.period = null
  } else if (dim === 'view') {
    if (optDead('view', id)) return sel
    next.view = id
    // THE READING VIEW OPENS ON THE YEAR. Asked for directly, back when Consumptie/Productie and Import/Export
    // were two views; they are pages of it now, named alongside it on one Weergave button, and the rule
    // belongs to the view half either way. The year is what this view is read for — the four peak windows
    // are the zoom you go to next, not the one you arrive in — and the year panels have the asset-flow
    // series to draw it with (charts.ts yearFlowsOption).
    if (next.chart === 'profielen' && id === 'fullsim') next.period = 'jaar'
  } else if (dim === 'carrier') {
    if (optDead('carrier', id)) return sel
    next.carrier = id
  } else {
    next.period = id
  }
  return ensure(next, ctx)
}

/**
 * Turn to another page of the current view. Its own entry point rather than a sixth `Dim`, because a page is
 * not a cell on the bar: nothing about the view, the carrier or the period moves when you turn the page.
 */
export function pickPage(id: string, sel: Sel, ctx: DimCtx): Sel {
  if (!pagesFor(sel, ctx).some((o) => o.id === id)) return sel
  return ensure({ ...sel, page: id }, ctx)
}

/**
 * Land on one row of the Weergave list — both halves in one move.
 *
 * The two halves are still set through `pick` and `pickPage`, so everything they carry comes along: the
 * reading view opening on the year, the period falling back to what the new view offers, `ensure` closing
 * over the rest. Passing `null` for the page is what every unpaged view does.
 */
export function pickViewPage(viewId: string, pageId: string | null, sel: Sel, ctx: DimCtx): Sel {
  if (optDead('view', viewId)) return sel
  const next = pick('view', viewId, sel, ctx)
  return pageId == null ? next : pickPage(pageId, next, ctx)
}

// Feedback batch 1: Financieel and Duurzaamheid are out of service whatever the registry says — they are
// drawn, struck through and inert, so the reader can see they are coming rather than that they vanished.
const MODE_OFF: ReadonlySet<ResultsMode> = new Set<ResultsMode>(['economic', 'sustainability'])

export function modeAvailable(mode: ResultsMode): boolean {
  return !MODE_OFF.has(mode) && availableCount(mode).available > 0
}
export function firstAvailableChart(mode: ResultsMode): string {
  const list = reachableCharts(mode)
  return (list.find((c) => c.available) ?? list[0])?.id ?? 'profielen'
}
export function modeOptions(): Array<{ id: ResultsMode; labelKey: LabelKey; icon: string; dead: boolean }> {
  return activeModes().map((m) => ({ id: m.id, labelKey: m.labelKey, icon: MODE_ICON[m.id], dead: !modeAvailable(m.id) }))
}
/**
 * The chart row for a mode, at a scope.
 *
 * `dead` now has two causes and the panel renders both the same way — dimmed and struck through:
 *  1. the engine does not serialize that chart yet (`available: false`), and
 *  2. THIS SCOPE cannot answer it (`notApplicable`) — GTO over a single connection, connection costs over
 *     the whole area. Same treatment on purpose: the row keeps its shape as you click around the map, so
 *     you can see what a scope cannot say instead of watching buttons appear and disappear.
 */
export function chartOptions(
  mode: ResultsMode,
  notApplicable: ReadonlySet<string> = EMPTY,
): Array<{ id: string; labelKey: LabelKey; icon: string; dead: boolean; overflow: boolean }> {
  const over = new Set(overflowCharts(mode).map((c) => c.id))
  return reachableCharts(mode).map((c) => ({
    id: c.id,
    labelKey: c.labelKey,
    icon: CHART_ICON[c.id] ?? 'totals',
    dead: !c.available || notApplicable.has(c.id),
    overflow: over.has(c.id),
  }))
}

const EMPTY: ReadonlySet<string> = new Set()

export function sameSel(a: Sel, b: Sel): boolean {
  return a.mode === b.mode && a.chart === b.chart && a.view === b.view && a.carrier === b.carrier
    && a.period === b.period && a.page === b.page
}

export const DEFAULT_SEL: Sel = { mode: 'energy', chart: 'profielen', view: 'fullsim', carrier: 'ELECTRICITY', period: 'jaar', page: 'consprod' }
