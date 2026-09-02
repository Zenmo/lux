<script lang="ts">
  import { tick } from 'svelte'
  import ChartPanel from './ChartPanel.svelte'
  import ChartLegend from './ChartLegend.svelte'
  import InfoPopover from '../common/InfoPopover.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import CapexConfigModal from '../input/CapexConfigModal.svelte'
  import NetloadHeatmap from '../map/NetloadHeatmap.svelte'
  import StaleChrome from './stale/StaleChrome.svelte'
  import { HEAT_SCALES, type HeatScaleId } from '../../netloadHeatmap.js'
  import { defaultIncludedAssets, filterCapexOpex, includedAssetTypes, servedAssetKeys } from '../../capexAssets'
  import { CHART_INFO } from '../../chartInfo.js'
  import { t, tf, type LabelKey } from '../../i18n/labels'
  import { langState } from '../../i18n/lang.svelte'
  import { yearBalanceOption, windowBalanceOption, weekSeriesOption, daySeriesOption, sankeyOption, netLoadOption,
    batterySocOption, batteryWeekLoadOption, batteryCapacityText,
    co2MonthlyOption, co2PieOption, co2TotalKg, assetName,
    energyCostsOption, energyCostsTotals, capexOpexKpis, connectionCostsOption, totalCostsOption,
    monthlyBalanceOption, assetFlowsOption, hasAssetFlows, weekDaySlice,
    gtoOption, gelijktijdigheidOption, gtoSaving, seriesName, weekMembersOption, dayMembersOption,
    yearFlowsOption, yearFlowSeries, hasYearFlows, yearFlowsZoomable, storeTotalAssetFlows, assetFlowLabel, assetFlowColorVar,
    weekFlowsOption, dayFlowsOption, weekFlowSeries, hasWeekFlows,
    type NetLoadMode, type WeekSlice, type TotalsCarrier, type SankeyData, type NetLoadData,
    type BatteriesData, type BatteryMode, type Co2Data, type CostsData, type AssetFlow,
    type GtoData, type GelijktijdigheidData, type MemberSeries } from '../../charts.js'
  import { fmtMWh, fmt1, fmt1f, fmt2f, fmtPct, fmtEur } from '../../format.js'
  import { monthsShort } from '../../charts.js'
  // No `getScope` any more: the per-connection cost block rides on the scope payload itself.
  import { chartById, chartsNotApplicable, reachableCharts } from '../../results'
  import { icon } from '../../resultsIcons'
  import { DIM_ORDER, DIM_WORD, DIM_PANEL, PERIOD_OPTS, DEFAULT_SEL, type Dim, type Sel, type DimCtx, type Opt,
    stateOf, optionsOf, currentOpt, ensure, pick, pickPage, pickViewPage, pageOpt, sameSel, modeOptions,
    chartOptions, optDead, viewsFor, viewOptionsFor, viewOptId } from '../../resultsBar'
  import { resolveWin, maskFor, netStats, hoursOverLimits, peakDayStart, selfconsBars, deviceBars, carrierBars,
    windowBars, flowLegendRows, gridCurveRows, gridMasksFor, periodShape, fixedWeeksOf, fixedDayIndex,
    type BarSpec, type NetStats } from '../../resultsData'

  // ── What this column reads ────────────────────────────────────────────────────────────────────────────
  // Its data comes from the TYPESAFE API: `GET /results-data`, whose shape is the Kotlin `ResultsData` in
  // backend/shared/.../dto, compiled to JS and typed in lux-shared's .d.mts. App.svelte does the reading
  // (one place, after every recompute) and hands the payload down as `data`.
  //
  // The interface below is deliberately STRUCTURAL rather than `import type { ResultsData }`, and describes
  // only the fields this column touches. Two things have to satisfy it: that Kotlin class, and the plain
  // `public/data/<dataset>.json` snapshot the app falls back to when no engine is running — same field
  // names, no second shape. A nominal import would reject the snapshot and take offline mode with it.
  interface TimeParams { steps: number; timeStep_h: number; runEndTime_h: number }
  interface GridRow { id?: string; scope?: string; [key: string]: unknown }
  /** The four KPI rows this column prints — and, in `baseline`, compares against. */
  interface KpiRows {
    totalElectricityConsumed_MWh?: number | null
    totalElectricityProduced_MWh?: number | null
    collectiveSelfConsumption_fr?: number | null
    modelSelfSufficiency_fr?: number | null
  }
  /** The payload's self-description: which scope it is, and which of its own fields that scope cannot fill. */
  interface ScopeBlock {
    kind?: string
    id?: string | null
    label?: string
    memberIds?: readonly string[]
    notApplicable?: readonly string[]
  }
  interface UiData {
    /** Absent on the static snapshot, which is always the whole area — hence the `?? 'model'` reads below. */
    scope?: ScopeBlock
    scenario: string
    kpis: KpiRows
    yearBalance_kW?: number[]
    summerWeek?: WeekSlice
    winterWeek?: WeekSlice
    sankey?: SankeyData
    netLoad?: NetLoadData
    batteries?: BatteriesData
    co2?: Co2Data
    costs?: CostsData
    assetFlows?: AssetFlow[]
    gto?: GtoData
    gelijktijdigheid?: GelijktijdigheidData
    gridConnections: GridRow[]
    /**
     * COOP scope only: each selected connection's own week slices, so the profile charts can be split per
     * connection. Absent at every other scope AND on the static snapshot, which is why the split toggle is
     * gated on the array's length rather than on the scope kind — no members, nothing to split.
     */
    members?: MemberRow[]
    timeParameters: TimeParams
    engineVersion?: string
  }
  /** One row of `members` — the wire shape of `energy.lux.dto.MemberSlices`. */
  interface MemberRow {
    id: string
    label: string
    summerWeek?: WeekSlice
    winterWeek?: WeekSlice
  }

  let { data, busy = false, highlightId = null, baseline = null, dataset = '', live = false,
    unrun = 0, onback = undefined }:
    { data: UiData; busy?: boolean; highlightId?: string | null; baseline?: KpiRows | null;
      dataset?: string; live?: boolean
      /** #213 — App's `unrun`: edits this picture has not been through a year run with. The same count
       *  that feeds the Calculate bar, so the two can never say different things. */ unrun?: number
      onback?: (() => void) | undefined } = $props()

  // ---- the scope this column is describing ---------------------------------------------------------------
  const scopeKind = $derived<string>(data.scope?.kind ?? 'model')
  const isAreaScope = $derived(scopeKind === 'model')
  const scopeId = $derived<string>(data.scope?.id ?? '')
  const scopeMembers = $derived<number>(data.scope?.memberIds?.length ?? 0)
  /** Charts this scope structurally cannot answer — struck through, exactly like a chart with no data yet. */
  const scopeDead = $derived<ReadonlySet<string>>(chartsNotApplicable(data.scope?.notApplicable ?? []))
  const scopeTitle = $derived<string>(
    scopeKind === 'gc' ? tf('rc.scope.connection', { id: scopeId })
      : scopeKind === 'coop' ? tf('rc.scope.building', { count: String(scopeMembers) })
        : '',
  )

  const kpis = $derived(data.kpis)
  const timeStep = $derived(data.timeParameters?.timeStep_h ?? 0.25)
  const isFullYear = $derived((data.timeParameters?.steps ?? 0) * (data.timeParameters?.timeStep_h ?? 0) >= 8760)
  const bal = $derived(data.yearBalance_kW ?? [])
  const ecCarriers = $derived<string[]>((data.costs?.energy?.carriers ?? []).map((carrierRow) => carrierRow.carrier ?? ''))
  const co2Carriers = $derived<string[]>((data.co2?.carriers ?? []).map((carrierRow) => carrierRow.carrier ?? ''))
  const fullAssetFlows = $derived(storeTotalAssetFlows(data.assetFlows))
  const fixedWeeks = $derived(fixedWeeksOf(data.batteries))
  const ctx = $derived<DimCtx>({ ecCarriers, co2Carriers, fullYear: isFullYear, storeTotalAssetFlows: fullAssetFlows })

  function deltaText(key: keyof KpiRows, fmt: (n: number) => string, ppMode = false): string {
    if (!baseline || data.scenario === 'Huidige situatie') return ''
    const cur = kpis[key], base = baseline[key]
    if (cur == null || base == null) return ''
    const delta = ppMode ? (cur - base) * 100 : cur - base
    if (Math.abs(delta) < (ppMode ? 0.05 : 0.5)) return ''
    return (delta > 0 ? '+' : '−') + fmt(Math.abs(delta)) + (ppMode ? ' pp' : '')
  }

  // ---- selection: preview-then-commit ----------------------------------------------------------------
  let sel = $state<Sel>({ ...DEFAULT_SEL })
  let committed = $state<Sel>({ ...DEFAULT_SEL })
  let openDim = $state<Dim | 'search' | null>(null)
  const previewing = $derived(!sameSel(sel, committed))
  const chartDef = $derived(chartById(sel.chart))

  $effect(() => {
    const ctxNow = ctx
    const nextSel = ensure(sel, ctxNow)
    if (!sameSel(nextSel, sel)) sel = nextSel
    const nextCommitted = ensure(committed, ctxNow)
    if (!sameSel(nextCommitted, committed)) committed = nextCommitted
  })

  // Clicking a building while looking at GTO would otherwise leave the column parked on a chart this scope
  // cannot answer. Step to the mode's first live chart instead — the selection follows the scope, and the
  // struck-through button stays visible so it is clear WHY it moved.
  $effect(() => {
    const dead = scopeDead
    if (!dead.has(sel.chart) && !dead.has(committed.chart)) return
    const alive = chartOptions(sel.mode, dead).find((chartOpt) => !chartOpt.dead)
    if (!alive) return
    if (dead.has(sel.chart)) sel = pick('chart', alive.id, sel, ctx)
    if (dead.has(committed.chart)) committed = pick('chart', alive.id, committed, ctx)
  })

  function preview(dim: Dim, id: string): void {
    const next = pick(dim, id, sel, ctx)
    if (!sameSel(next, sel)) sel = next
  }
  function restore(): void {
    if (!sameSel(sel, committed)) sel = { ...committed }
  }
  function commitOption(dim: Dim, id: string): void {
    sel = pick(dim, id, sel, ctx)
    committed = { ...sel }
    closePanel()
  }
  /**
   * A CHART IS PICKED IN TWO BREATHS NOW, OR ONE (issue #154).
   *
   * Weergave lost its cell on the bar, so the views of the chart you just picked are the second section of
   * this same panel. Which means the chart click cannot close the panel the way every other option does: it
   * commits the chart — the picture behind changes at once, on the view `ensure` resolves for it — and then
   * either hands the reader the view row, or, when the chart has no views to offer, gets out of the way.
   */
  function commitChart(id: string): void {
    sel = pick('chart', id, sel, ctx)
    committed = { ...sel }
    if (viewsFor(sel, ctx).length === 0) closePanel()
    else scheduleFit()
  }
  /**
   * A Weergave row names a view and, where the view has pages, the page inside it — so hovering and clicking
   * one moves both halves at once. Otherwise the same preview-then-commit as every other option.
   */
  function previewViewPage(view: string, page: string | null): void {
    const next = pickViewPage(view, page, sel, ctx)
    if (!sameSel(next, sel)) sel = next
  }
  function commitViewPage(view: string, page: string | null): void {
    sel = pickViewPage(view, page, sel, ctx)
    committed = { ...sel }
    closePanel()
  }
  /**
   * What the column is actually drawing, for a chart whose view may have pages. On Profiles this is
   * always the page — the consumption/production pair or the net line, since both its views are paged
   * and chosen together on one View button. On every other chart there are no pages and it is the view
   * id itself, so every branch below asks this one question rather than picking apart a view and a page.
   */
  const profPage = $derived<string | null>(sel.page ?? sel.view)
  const pageLabel = (id: string): string => { const opt = pageOpt(id); return opt ? optLabel(opt) : id }
  function openPanel(dim: Dim | 'search'): void {
    restore()
    openDim = dim
    if (dim === 'search') { searchQ = ''; searchHi = 0 }
    scheduleFit()
  }
  function closePanel(): void {
    openDim = null
    scheduleFit()
  }
  function onCellClick(dim: Dim | 'search'): void {
    if (dim !== 'search' && stateOf(dim, sel, ctx) !== 'free') return
    if (openDim === dim) { restore(); closePanel(); return }
    openPanel(dim)
  }

  const cellHow = (dim: Dim): string => stateOf(dim, sel, ctx)
  function cellIcon(dim: Dim): string {
    if (dim === 'mode') return icon(modeOptions().find((modeOpt) => modeOpt.id === sel.mode)?.icon ?? 'bolt', 20)
    if (dim === 'chart') return icon(chartOptions(sel.mode, scopeDead).find((chartOpt) => chartOpt.id === sel.chart)?.icon ?? 'totals', 20)
    const opt = currentOpt(dim, sel, ctx)
    return opt ? icon(opt.icon, 20) : ''
  }
  function optLabel(opt: Opt): string { return opt.rawLabel ?? t(opt.labelKey) }
  function cellValue(dim: Dim): string {
    if (dim === 'mode') return t(modeOptions().find((modeOpt) => modeOpt.id === sel.mode)?.labelKey ?? 'results.mode.energy')
    if (dim === 'chart') return chartDef ? t(chartDef.labelKey) : ''
    const opt = currentOpt(dim, sel, ctx)
    return opt ? optLabel(opt) : ''
  }
  function cellAria(dim: Dim): string {
    const how = cellHow(dim)
    const word = t(DIM_WORD[dim])
    const chartName = chartDef ? t(chartDef.labelKey) : ''
    if (how === 'off') return tf('rc.cell.off', { dim: word, chart: chartName })
    if (how === 'locked') return tf('rc.cell.locked', { dim: word, value: cellValue(dim), chart: chartName })
    return tf('rc.cell.change', { dim: word, value: cellValue(dim) })
  }

  // ---- the panels ----------------------------------------------------------------------------------------
  const paneOpts = $derived.by<Array<{ id: string; label: string; iconName: string; on: boolean; dead: boolean; overflow: boolean }>>(() => {
    if (openDim === null || openDim === 'search') return []
    if (openDim === 'mode') return modeOptions().map((modeOpt) => ({ id: modeOpt.id, label: t(modeOpt.labelKey), iconName: modeOpt.icon, on: committed.mode === modeOpt.id, dead: modeOpt.dead, overflow: false }))
    if (openDim === 'chart') return chartOptions(sel.mode, scopeDead).map((chartOpt) => ({ id: chartOpt.id, label: t(chartOpt.labelKey), iconName: chartOpt.icon, on: committed.chart === chartOpt.id, dead: chartOpt.dead, overflow: chartOpt.overflow }))
    const cur = openDim === 'view' ? committed.view : openDim === 'carrier' ? committed.carrier : committed.period
    const dim = openDim
    return optionsOf(dim, sel, ctx).map((opt) => ({ id: opt.id, label: optLabel(opt), iconName: opt.icon, on: cur === opt.id, dead: optDead(dim, opt.id), overflow: false }))
  })
  const paneHeading = $derived.by<string>(() => {
    if (openDim === null || openDim === 'search') return ''
    let heading = t(DIM_PANEL[openDim])
    if (openDim === 'chart') heading += ' — ' + t(sel.mode === 'energy' ? 'results.mode.energy' : sel.mode === 'economic' ? 'results.mode.economic' : 'results.mode.sustainability')
    if (openDim === 'view' && chartDef) heading += ' — ' + t(chartDef.labelKey)
    return heading
  })
  const paneOverflowAt = $derived(paneOpts.findIndex((opt) => opt.overflow))
  /**
   * THE SECOND SECTION OF THE CHART PANEL — the views of the chart the reader is standing on.
   *
   * Built from `sel`, not from `committed`, and that is the point: hovering a chart above previews it, and
   * this row follows, so you can see what a chart offers to read it AS before choosing it. Both sections
   * share one hover fence in the markup (`.rc-secs`), so walking down from a hovered chart into its views
   * does not snap the preview back — click a view there and chart plus view commit together.
   *
   * Empty for every chart that offers no view at all; the markup then renders nothing, and `commitChart`
   * has already closed the panel.
   *
   * ONE BUTTON PER THING YOU CAN BE LOOKING AT. Profielen's two readings — the consumption/production pair
   * and the net import/export line — used to be a segmented strip inside the picture; they are named here
   * instead, beside the view they sit in, so the four rows read "Jaarsimulatie - Consumptie/Productie",
   * "Jaarsimulatie - Import/Export", "Live - Consumptie/Productie", "Live - Import/Export". The two halves
   * are separate rows of the string table and joined here, the way `paneHeading` joins its two.
   */
  const viewOpts = $derived.by<Array<{ id: string; view: string; page: string | null; label: string; iconName: string; on: boolean; dead: boolean }>>(() => {
    if (openDim !== 'chart') return []
    const here = viewOptId(sel)
    return viewOptionsFor(sel, ctx).map((opt) => ({
      id: opt.id, view: opt.view, page: opt.page,
      label: t(opt.viewKey) + (opt.pageKey ? ' - ' + t(opt.pageKey) : ''),
      iconName: opt.icon, on: here === opt.id, dead: opt.dead,
    }))
  })
  const viewHeading = $derived(t(DIM_PANEL.view) + (chartDef ? ' — ' + t(chartDef.labelKey) : ''))

  // ---- data windows for the current selection ------------------------------------------------------------
  // The range comes from the chart's own time bar. yearBalanceOption ships a dataZoom slider under its
  // axis; that bar is the control, and ChartPanel reports where its handles stand. Everything the column
  // prints for Import/Export — the key figures and the Showing sentence — reads that range, so the
  // numbers can never describe a different stretch than the picture.
  let chartRange = $state<{ min: number; max: number } | null>(null)
  $effect(() => { void sel.chart; void sel.view; void sel.page; void sel.carrier; void sel.period; void data; chartRange = null })

  const winFull = $derived(sel.period ? resolveWin(sel.period, bal, timeStep, fixedWeeks) : null)
  // the reported range is in the axis's own units (hours of the year for the year chart)
  const winSel = $derived.by<ReturnType<typeof resolveWin>>(() => {
    if (!chartRange || !winFull) return winFull
    const from = Math.max(winFull.from, Math.round(chartRange.min / timeStep))
    const to = Math.min(winFull.from + winFull.samples, Math.round(chartRange.max / timeStep))
    return to - from >= 2 ? { from, samples: to - from } : winFull
  })
  const maskSel = $derived(sel.period ? maskFor(sel.period, timeStep) : null)
  const perDay = $derived(Math.round(24 / timeStep))
  const profShape = $derived(periodShape(sel.period))
  const profWeek = $derived<WeekSlice | undefined>(profShape.side === 'summer' ? data.summerWeek : data.winterWeek)
  const profDayIdx = $derived.by<number>(() => {
    if (!profShape.day) return 0
    const dir = profShape.side === 'summer' ? 'feedin' : 'delivery'
    if (profShape.fixed) {
      const win = resolveWin(profShape.week ?? '', bal, timeStep, fixedWeeks)
      return win ? fixedDayIndex(bal, timeStep, win.from, dir) : 0
    }
    const peakWin = resolveWin(dir === 'delivery' ? 'pwWinter' : 'pwZomer', bal, timeStep)
    const dayStart = peakDayStart(bal, timeStep, dir)
    if (peakWin == null || dayStart == null) return 0
    // ROUND, not floor. The peak DAY is a calendar day (peakDayStart snaps to midnight) while the week slice
    // starts wherever the peak week's own scan put it, so the peak day almost never lines up with one of the
    // slice's seven days — here it landed 2.98 days in. Flooring took day 2, which overlaps the real peak day
    // by half an hour; rounding takes day 3, which overlaps it by 23.5. Invisible while the axis said
    // "00:00..24:00"; the dates on it now name the day out loud, so it has to be the right one.
    return Math.max(0, Math.min(6, Math.round((dayStart - peakWin.from) / perDay)))
  })
  const profIsDay = $derived(profShape.day)
  /**
   * WHERE IN THE YEAR THE DRAWN WEEK SLICE STARTS, in hours — what lets the peak-week and peak-day axes name
   * a real date instead of counting "ma..zo" or "d1..d7" from their own left edge.
   *
   * The slice itself carries no timestamp: `ResultsData.summerWeek` / `winterWeek` are bare arrays. But the
   * window IS knowable, and this file already knows it — `resolveWin` finds the peak week by scanning the
   * year balance with `peakWeekStartIndex`, which reproduces the engine's own getPeakWeekStart_h rule, and
   * that same number already decides which quarter-hours the key figures above are summed over. So the date
   * on the axis and the numbers beside it describe one and the same week, by construction.
   *
   * The four peak PERIODS come in pairs: a peak day is a day inside its own peak week (see profDayIdx), so
   * both members of a pair resolve to the same week and the day index does the rest.
   */
  const profWeekStartH = $derived.by<number>(() => {
    const win = profShape.week ? resolveWin(profShape.week, bal, timeStep, fixedWeeks) : null
    return win ? win.from * timeStep : 0
  })
  // Only electricity carries a time series in the payload (charts.ts R1 header: gas, fuel, heat and hydrogen
  // have year totals and month sums, nothing per quarter hour). The carrier is choosable on all three views,
  // so the two that cannot be drawn say so instead of borrowing the electricity curve.
  const profHasSeries = $derived(sel.carrier === 'ELECTRICITY')
  // ---- the YEAR profile -----------------------------------------------------------------------------------
  // Consumptie/Productie over a year draws from the payload's ASSET-FLOW accumulators, which the engine
  // keeps over the whole run — not from `summerWeek`/`winterWeek`, which are only ever one week each. So
  // the year panels stack the devices rather than borrow a week.
  //
  // Only CONSUMPTIE/PRODUCTIE reaches this: `periodChoicesFor` gives the year to the two reading views and
  // leaves Live on week/day, and of those two reading views only this one draws the dem/sol panels at all
  // (Import/Export draws the balance panel, off yearBalance_kW, which already worked).
  const profIsYear = $derived(sel.period === 'jaar')
  /** Do the two panels draw the YEAR profile rather than a week slice? */
  const profYearPanels = $derived(profIsYear && profPage === 'consprod')
  const yearFlowsAvailable = $derived(hasYearFlows(data.assetFlows))
  /** Zoom only where the engine kept the full profile — see charts.ts yearFlowsZoomable. */
  const yearZoomable = $derived(yearFlowsAvailable && yearFlowsZoomable(data.assetFlows))
  /** The year was asked for and there is no asset-flow series to answer it with. */
  const profYearGap = $derived(profYearPanels && !yearFlowsAvailable)
  const imexpStats = $derived<NetStats>(netStats(bal, timeStep, winSel))
  const windowWord = $derived.by<string>(() => {
    if (!sel.period) return t('common.year').toLowerCase()
    const periodOpt = PERIOD_OPTS[sel.period]
    return periodOpt ? t(periodOpt.labelKey).toLowerCase() : sel.period
  })

  const MONTHS_NL = $derived(monthsShort())
  // A sample index as a moment, so the sentence can name the stretch the time bar is showing.
  function stampAt(idx: number): string {
    const hour = idx * timeStep
    let day = Math.floor(hour / 24)
    const LEN = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31]
    let month = 0
    while (month < 11 && day >= LEN[month]) { day -= LEN[month]; month++ }
    const hourStr = String(Math.floor(hour % 24)).padStart(2, '0')
    return `${day + 1} ${MONTHS_NL[month]} ${hourStr}:00`
  }
  const rangeWords = $derived.by<string>(() => {
    if (!chartRange || !winSel) return ''
    return `${stampAt(winSel.from)} – ${stampAt(winSel.from + winSel.samples)}`
  })

  const sliceMean = (arr: number[] | null | undefined, day: boolean, dayIdx: number): number => {
    let values = arr ?? []
    if (day) { const daySlice = weekDaySlice({ production_kW: values, consumption_kW: values }, dayIdx); values = daySlice.production_kW ?? [] }
    if (!values.length) return 0
    return values.reduce((sum, value) => sum + value, 0) / values.length
  }
  const consMean = $derived(sliceMean(profWeek?.consumption_kW, profIsDay, profDayIdx))
  const prodMean = $derived(sliceMean(profWeek?.production_kW, profIsDay, profDayIdx))

  // ---- per-connection split (multi-GC selection) --------------------------------------------------------
  // A selection of several connections is drawn as ONE band: the engine builds an EnergyCoop over them and
  // the profile charts read its rapid-run data. That answers "what does this group do together" and hides
  // "who inside it does it" — which for a group that exists to be compared is the more interesting half. The
  // toggle swaps the same two charts for a stack of the members' own contributions.
  //
  // The members ride along on the payload (`ResultsData.members`, COOP scope only), read off the same
  // accumulators the coop's own slices come from, so the stack and the single band are one run's numbers.
  let splitByGc = $state(false)
  /**
   * Whether the toggle is offered at all. Two connections is the floor: a "stack" of one is the aggregate
   * with extra words. It is also only offered on the two views that draw the week slices — the net-balance
   * view draws the whole year, and the payload deliberately carries no per-member year series (see
   * RapidRunSerializer.memberSlices).
   */
  // NOT on the year panels: those already stack, by device, and stacking a stack has no reading. The two
  // breakdowns answer different questions and the period picks which one is on screen.
  const canSplitGc = $derived(
    (data.members?.length ?? 0) > 1 && profHasSeries && !profYearGap && !profYearPanels
    && (sel.chart === 'profielen') && profPage === 'consprod',
  )
  /**
   * The members, each with the week slice the period picked — the same summer/winter choice `profWeek` makes
   * for the aggregate, so the stack and the total always describe the same week.
   *
   * Labels are disambiguated here rather than on the server: two connections of one owner legitimately carry
   * the same name (a survey company with two meters is "Demo bedrijf C" twice), and a legend with two
   * identical rows is unreadable. Only the duplicates get their id appended, so the common case stays clean.
   */
  const profMembers = $derived.by<MemberSeries[]>(() => {
    const src = data.members ?? []
    const seen = new Map<string, number>()
    for (const member of src) seen.set(member.label, (seen.get(member.label) ?? 0) + 1)
    return src.map((member) => ({
      id: member.id,
      label: (seen.get(member.label) ?? 0) > 1 ? `${member.label} (${member.id})` : member.label,
      week: profShape.side === 'summer' ? member.summerWeek : member.winterWeek,
    }))
  })
  const splitOn = $derived(canSplitGc && splitByGc)
  /**
   * Do the WEEK and DAY panels draw the per-device stack too?
   *
   * Same breakdown as the year profile, off the engine's own week accumulators. Three things can take it
   * away, in this order: the year view has its own stack; the per-connection split is the reader ASKING for a
   * different breakdown of the same panel and wins over the default; and the static offline snapshot carries
   * no asset flows at all, in which case `hasWeekFlows` is false and the old aggregate curve stays.
   */
  const weekFlowsOn = $derived(!profYearPanels && !splitOn && hasWeekFlows(profWeek))
  // A selection that stops being splittable must not leave the toggle latched on behind the reader's back:
  // the next multi-GC selection would then open split without them asking for it.
  $effect(() => { if (!canSplitGc && splitByGc) splitByGc = false })

  // ---- Totals ---------------------------------------------------------------------------------------------
  const totSpecs = $derived.by<BarSpec[]>(() => {
    if (sel.chart !== 'aansluitingen') return []
    if (sel.carrier === 'ELECTRICITY' && sel.period !== 'jaar') {
      return windowBars(netStats(bal, timeStep, winSel, maskSel))
    }
    if (sel.carrier === 'HEAT' || sel.carrier === 'ALL') return carrierBars(data.sankey, sel.carrier as TotalsCarrier)
    return sel.view === 'apparaten' ? deviceBars(data.assetFlows) : selfconsBars(data.sankey)
  })
  const totMax = $derived(Math.max(1e-9, ...totSpecs.map((bar) => bar.total_MWh)))
  const totWindowStats = $derived(sel.chart === 'aansluitingen' && sel.period !== 'jaar' ? netStats(bal, timeStep, winSel, maskSel) : null)
  function totUnit(maxMwh: number): { div: number; unit: string } {
    return maxMwh >= 1000 ? { div: 1000, unit: 'GWh' } : { div: 1, unit: 'MWh' }
  }
  const totU = $derived(totUnit(totMax))

  // ---- Grid -----------------------------------------------------------------------------------------------
  const gridPeriod = $derived(sel.chart === 'netbelasting' ? (sel.period ?? 'jaar') : 'jaar')
  const gridMode = $derived<NetLoadMode>(gridPeriod === 'weekweekend' ? 'week' : (gridPeriod as NetLoadMode))
  const gridCurves = $derived(sel.chart === 'netbelasting' ? gridCurveRows(data.netLoad, gridPeriod) : [])
  const capDel = $derived(data.netLoad?.contractedDeliveryCapacity_kW ?? null)
  const capFeed = $derived(data.netLoad?.contractedFeedinCapacity_kW ?? null)
  const capDelKnown = $derived(data.netLoad?.deliveryCapacityKnown ?? false)
  const capFeedKnown = $derived(data.netLoad?.feedinCapacityKnown ?? false)
  const gridOver = $derived.by<{ del: number; feed: number }>(() => {
    if (sel.chart !== 'netbelasting') return { del: 0, feed: 0 }
    let del = 0, feed = 0
    for (const mask of gridMasksFor(gridPeriod, timeStep)) {
      const win = 'win' in mask && mask.win ? resolveWin(mask.win, bal, timeStep) : null
      const overLimits = hoursOverLimits(bal, timeStep, capDel, capFeed, win, 'keep' in mask ? mask.keep : null)
      del += overLimits.overDel_h; feed += overLimits.overFeed_h
    }
    return { del, feed }
  })
  const gridPeakDel = $derived(Math.max(0, ...gridCurves.map((curve) => curve.peakDelivery_kW)))
  const gridPeakFeed = $derived(Math.max(0, ...gridCurves.map((curve) => curve.peakFeedin_kW)))
  const formatHours = (value: number): string => (value >= 10 || value <= 0 ? fmtMWh(value) : fmt1f(value))
  let heatScale = $state<HeatScaleId>('max')

  // The two pointer tools, on the two Profielen views that draw a curve over time.
  let pointerMode = $state<'read' | 'zoom' | 'pan'>('read')
  // The zoomed x range lives here, not in the chart, so the two panels of Consumptie/Productie show the same
  // stretch. Any change of what is being drawn drops it — a range from last week's curve means nothing here.
  let xWindow = $state<{ min: number; max: number } | null>(null)
  $effect(() => { void sel.chart; void sel.view; void sel.page; void sel.carrier; void sel.period; void data; xWindow = null })
  // The read/zoom/pan tools follow the picture in front of them. On the YEAR profile that means they follow
  // `storeTotalAssetFlows`: a stack of daily averages has no finer picture to zoom into, so the tools are not
  // offered rather than offered and inert.
  const hasPointerTools = $derived(
    sel.chart === 'profielen' && (profPage === 'imexp' || profPage === 'consprod')
    && profHasSeries && !profYearGap && (!profYearPanels || yearZoomable),
  )

  // ---- Flows ----------------------------------------------------------------------------------------------
  const flowRows = $derived(sel.chart === 'sankey' ? flowLegendRows(data.sankey) : [])

  // ---- Batteries / balans / co2 / costs ------------------------------------------------------------------
  const batMode = $derived<BatteryMode>(
    sel.period === 'pwZomer' || sel.period === 'wZomer' ? 'zomer'
      : sel.period === 'pwWinter' || sel.period === 'wWinter' ? 'winter' : 'jaar',
  )
  const batCycles = $derived.by<number | null | undefined>(() => {
    const batteries = data.batteries
    if (!batteries) return null
    return batMode === 'jaar' ? batteries.cyclesTotal : batMode === 'zomer' ? batteries.cyclesSummerWeek : batteries.cyclesWinterWeek
  })
  const co2Effective = $derived<string>(sel.carrier && (sel.carrier === 'Totaal' || co2Carriers.includes(sel.carrier)) ? sel.carrier : 'ELECTRICITY')
  const ecEffective = $derived<string>(sel.carrier && (sel.carrier === 'Totaal' || ecCarriers.includes(sel.carrier)) ? sel.carrier : 'ELECTRICITY')
  let capexConfigOpen = $state(false)
  let capexIncluded = $state<string[]>(defaultIncludedAssets())
  let assetSel = $state<string>('Totaal')
  const capexServed = $derived<string[]>(servedAssetKeys(data.costs?.capexOpex?.assets))
  const assetTypes = $derived<string[]>(includedAssetTypes(data.costs?.capexOpex?.assets, capexIncluded))
  const capexFiltered = $derived(filterCapexOpex(data.costs?.capexOpex, capexIncluded))
  const assetEffective = $derived<string>(assetSel === 'Totaal' || assetTypes.includes(assetSel) ? assetSel : 'Totaal')

  // The two GRIDCONNECTION-scope cost charts. No fetch of their own any more: at connection scope the
  // payload already carries them, because the whole column is one read per scope. When the scope cannot
  // produce them the `scope` block says so and the chart row strikes them through, so reaching this code
  // with a null block means "connection selected, but the engine served no costs" — an honest empty state.
  const gcCosts = $derived<CostsData | null>(data.costs ?? null)

  // ---- exports (CSV; the PNG lives on every chart via ChartPanel) ------------------------------------------
  const scenarioStem = $derived((data.scenario || 'export').replace(/[^\w.-]+/g, '-').replace(/^-+|-+$/g, ''))
  function downloadBlobCsv(rows: string, name: string): void {
    const BOM = String.fromCharCode(0xfeff)
    const blob = new Blob([BOM + rows], { type: 'text/csv;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const anchor = document.createElement('a')
    anchor.href = url; anchor.download = name
    document.body.appendChild(anchor); anchor.click(); anchor.remove()
    URL.revokeObjectURL(url)
  }
  function csvNum(value: number, decimals = 6): string {
    if (value == null || !isFinite(value)) return ''
    return String(Math.round(value * 10 ** decimals) / 10 ** decimals)
  }
  function exportQuarterHourCsv(): void {
    const src = data.yearBalance_kW || []
    const step = timeStep
    const lines = new Array<string>(src.length)
    for (let i = 0; i < src.length; i++) lines[i] = `${csvNum(i * step)},${csvNum(src[i])},${src[i] < 0 ? 'teruglevering' : 'afname'}`
    downloadBlobCsv('uur_van_jaar,netto_kW,richting\r\n' + lines.join('\r\n'), `lux-kwartierwaarden-balans-${scenarioStem}.csv`)
  }
  function exportGcCsv(): void {
    const cols: ReadonlyArray<[string, string]> = [
      ['id', t('common.connection')], ['scope', t('results.gc.col.type')],
      ['produced_MWh', t('results.gc.col.productionMWh')], ['consumed_MWh', t('results.gc.col.consumptionMWh')],
      ['import_MWh', t('results.gc.col.importMWh')], ['export_MWh', t('results.gc.col.exportMWh')],
      ['peakFeedin_kW', t('results.gc.col.peakFeedinKW')], ['peakDelivery_kW', t('results.gc.col.peakDeliveryKW')],
    ]
    const esc = (value: unknown): string => {
      if (value == null) return ''
      const str = String(value)
      return /[",\n]/.test(str) ? `"${str.replace(/"/g, '""')}"` : str
    }
    const header = cols.map((col) => col[1]).join(',')
    const body = (data.gridConnections ?? []).map((row) => cols.map((col) => esc(row[col[0]])).join(',')).join('\r\n')
    downloadBlobCsv(header + '\r\n' + body, `lux-aansluitingen-${scenarioStem}.csv`)
  }
  const csvAction = $derived.by<{ run: () => void; title: string } | null>(() => {
    // Totals exports the connection table — which only the area HAS. A single connection or a building total
    // is not a table of connections, so at those scopes the same button exports what that scope does have:
    // its own quarter-hour balance. The chart itself is unaffected; it draws from `sankey`, which every
    // scope carries. (See CHART_NEEDS in results.ts for why Totals is the one chart the scope veto skips.)
    if (sel.chart === 'aansluitingen') {
      return isAreaScope
        ? { run: exportGcCsv, title: t('results.export.tableCsv') }
        : { run: exportQuarterHourCsv, title: t('results.export.quarterCsv') }
    }
    if (sel.chart === 'balans' || (sel.chart === 'profielen' && profPage === 'imexp')) return { run: exportQuarterHourCsv, title: t('results.export.quarterCsv') }
    return null
  })

  // ---- key figures ------------------------------------------------------------------------------------------
  interface KfRow { label: string; value: string; unit?: string; delta?: string }
  const kfRows = $derived.by<KfRow[]>(() => {
    const chart = sel.chart
    if (chart === 'profielen') {
      if (!profHasSeries || profYearGap) return []
      if (profPage === 'imexp') {
        const stats = imexpStats
        return [
          { label: t('rc.kf.imported'), value: fmtMWh(stats.import_MWh), unit: 'MWh' },
          { label: t('rc.kf.exported'), value: fmtMWh(stats.export_MWh), unit: 'MWh' },
          { label: t('common.peakOfftake'), value: fmt1(stats.peakDelivery_kW), unit: 'kW' },
          { label: t('common.peakFeedin'), value: fmt1(stats.peakFeedin_kW), unit: 'kW' },
        ]
      }
      if (profPage === 'consprod') {
        return [
          { label: t('results.kpi.consumption'), value: fmtMWh(kpis.totalElectricityConsumed_MWh), unit: 'MWh', delta: deltaText('totalElectricityConsumed_MWh', fmtMWh) },
          { label: t('results.kpi.production'), value: fmtMWh(kpis.totalElectricityProduced_MWh), unit: 'MWh', delta: deltaText('totalElectricityProduced_MWh', fmtMWh) },
          { label: t('results.kpi.selfConsumption'), value: fmtPct(kpis.collectiveSelfConsumption_fr), delta: deltaText('collectiveSelfConsumption_fr', fmt1, true) },
          { label: t('results.kpi.selfSufficiency'), value: fmtPct(kpis.modelSelfSufficiency_fr), delta: deltaText('modelSelfSufficiency_fr', fmt1, true) },
        ]
      }
      return []
    }
    if (chart === 'netbelasting' && sel.view === 'duurkromme') {
      const rows: KfRow[] = [
        { label: t('common.peakOfftake'), value: fmt1(gridPeakDel), unit: 'kW' },
        { label: t('common.peakFeedin'), value: fmt1(gridPeakFeed), unit: 'kW' },
      ]
      if (gridCurves.length > 1) {
        for (const curve of gridCurves) {
          rows.push({ label: tf('rc.grid.curvePeakOfftake', { curve: curve.label }), value: fmt1(curve.peakDelivery_kW), unit: 'kW' })
          rows.push({ label: tf('rc.grid.curvePeakFeedin', { curve: curve.label }), value: fmt1(curve.peakFeedin_kW), unit: 'kW' })
        }
      }
      // The six limit rows are PAIRED and emitted pair by pair: the block is a two-column grid that fills
      // by row, so this puts afname in the left column and teruglevering in the right one, on every period.
      const est = (known: boolean): string => (known ? '' : ` (${t('common.estimated')})`)
      const hasDel = capDel != null && capDel > 0
      const hasFeed = capFeed != null && capFeed > 0
      if (hasDel) rows.push({ label: t('rc.grid.importLimit') + est(capDelKnown), value: fmt1(capDel), unit: 'kW' })
      if (hasFeed) rows.push({ label: t('rc.grid.exportLimit') + est(capFeedKnown), value: fmt1(capFeed), unit: 'kW' })
      if (hasDel) rows.push({ label: t('rc.grid.importLimitUsed'), value: fmt1((gridPeakDel / capDel) * 100), unit: '%' })
      if (hasFeed) rows.push({ label: t('rc.grid.exportLimitUsed'), value: fmt1((gridPeakFeed / capFeed) * 100), unit: '%' })
      if (hasDel) rows.push({ label: t('rc.grid.timeOverImport'), value: formatHours(gridOver.del), unit: t('chart.ldc.hourSuffix') })
      if (hasFeed) rows.push({ label: t('rc.grid.timeOverExport'), value: formatHours(gridOver.feed), unit: t('chart.ldc.hourSuffix') })
      return rows
    }
    if (chart === 'batteries' && data.batteries && (data.batteries.capacity_MWh ?? 0) > 0) {
      const cap = batteryCapacityText(data.batteries.capacity_MWh)
      return [
        { label: t('results.bat.capacity'), value: cap.value, unit: cap.unit },
        { label: t('results.bat.cycles'), value: fmt1f(batCycles) },
        { label: t('common.lifetime'), value: fmt2f(data.batteries.lifetime_yr), unit: t('results.unit.year') },
      ]
    }
    if (chart === 'gto' && data.gto) {
      const saving = gtoSaving(data.gto)
      return [
        { label: t('results.gto.delivery'), value: fmt1f(data.gto.gtoDelivery_kW), unit: 'kW' },
        { label: t('chart.gto.sumIndividual'), value: fmt1f(data.gto.peakIndividualDelivery_kW), unit: 'kW' },
        { label: t('chart.gto.coincidentPeak'), value: fmt1f(data.gto.peakCollectiveDelivery_kW), unit: 'kW' },
        { label: t('results.gto.saving'), value: fmt1f(saving.kW), unit: 'kW', delta: tf('results.gto.savingContext', { pct: fmt1f(saving.pct) }) },
      ]
    }
    if (chart === 'co2' && co2Carriers.length > 0) {
      return [{ label: t('results.co2.kpiLabel'), value: fmt2f(co2TotalKg(data.co2, co2Effective) / 1000), unit: 'ton' }]
    }
    if (chart === 'energyCosts' && ecCarriers.length > 0 && data.costs?.energy) {
      const tot = energyCostsTotals(data.costs.energy, ecEffective)
      return [
        { label: t('results.costs.importCosts'), value: fmtEur(tot.imp) },
        { label: t('results.costs.exportRevenue'), value: fmtEur(tot.exp) },
        { label: t('results.costs.netEnergy'), value: fmtEur(tot.net) },
      ]
    }
    if (chart === 'capexOpex' && capexServed.length > 0) {
      const capexKpis = capexOpexKpis(capexFiltered, assetEffective)
      return [
        { label: t('results.capex.lifetime'), value: fmt2f(capexKpis.lifetime_yr), unit: t('results.unit.year') },
        { label: 'CAPEX', value: fmtEur(capexKpis.capex_eurpyr), unit: t('results.unit.perYear') },
        { label: 'OPEX', value: fmtEur(capexKpis.opex_eurpyr), unit: t('results.unit.perYear') },
        { label: 'CAPEX & OPEX', value: fmtEur(capexKpis.combined_eurpyr), unit: t('results.unit.perYear') },
      ]
    }
    if (chart === 'connectionCosts' && gcCosts?.connection) {
      const connCosts = gcCosts.connection
      return [
        { label: t('results.conn.physical'), value: fmtEur(connCosts.physical_eurpyr), unit: t('results.unit.perYear') },
        { label: t('results.conn.fixedContract'), value: fmtEur(connCosts.contract_eurpyr), unit: t('results.unit.perYear') },
        { label: t('results.conn.transport'), value: fmtEur(connCosts.transport_eur), unit: t('results.unit.perYear') },
        { label: t('results.conn.monthlyPeaks'), value: fmtEur(connCosts.peak_eur), unit: t('results.unit.perYear') },
        { label: t('common.total'), value: fmtEur(connCosts.total_eur), unit: t('results.unit.perYear') },
      ]
    }
    if (chart === 'totalCosts' && gcCosts?.total) {
      const totCosts = gcCosts.total
      return [
        { label: t('chart.totalCosts.energy'), value: fmtEur(totCosts.energy_eurpyr), unit: t('results.unit.perYear') },
        { label: t('common.gridConnectionCosts'), value: fmtEur(totCosts.connection_eurpyr), unit: t('results.unit.perYear') },
        { label: 'CAPEX & OPEX', value: fmtEur(totCosts.capexOpex_eurpyr), unit: t('results.unit.perYear') },
        { label: t('common.totalCosts'), value: fmtEur(totCosts.total_eurpyr), unit: t('results.unit.perYear') },
      ]
    }
    return []
  })
  const kfWindowWord = $derived.by<string>(() => {
    if (sel.chart === 'profielen' && profPage === 'imexp') return windowWord
    if (sel.chart === 'profielen' && profPage === 'consprod') return t('common.year').toLowerCase()
    if (sel.chart === 'netbelasting') return windowWord
    if (sel.chart === 'batteries') return windowWord
    return ''
  })

  // ---- legend rows ------------------------------------------------------------------------------------------
  /**
   * `toggle` is the name of the ECharts series this row switches on and off; a row without one is a reading,
   * not a control, and stays plain text. The Sankey's rows are the case that keeps it honest: they name FLOWS
   * inside a single series, so hiding one would change the totals the other rows print rather than take a
   * curve off a chart, and they are deliberately not clickable.
   */
  interface LegRow { label: string; colorVar?: string; cls?: string; value?: string; share?: string; toggle?: string; lap?: number }
  /**
   * EVERY LEGEND BELONGS TO ONE PANEL, and is drawn directly under it — never as one flat list under the
   * last chart in the column, which would put a swatch several panels away from the picture it names.
   * The rows are grouped by the panel key they name (`dem`, `sol`, `net`, `grid`,
   * `flow` — the same keys `chartH` and `PANEL_SERIES` use), and the `legendFor` snippet renders each group
   * right beneath its own chart. `legendRows` below flattens them again for the search index, which has no
   * panels and only wants the names.
   */
  const legendGroups = $derived.by<Record<string, LegRow[]>>(() => {
    const chart = sel.chart
    const groups: Record<string, LegRow[]> = {}
    if (chart === 'profielen') {
      if (!profHasSeries || profYearGap) return groups
      if (profPage !== 'imexp') {
        if (profYearPanels || weekFlowsOn) {
          // A device stack names its DEVICES in the serializer's own (enum-ordinal) order — the same order the
          // stack is built in, so a row's swatch is the band it names. Demand and supply are two charts, never
          // one stack, so each side is its own group. The year and the week draw the same categories from
          // different accumulators, so one branch serves both.
          for (const kind of ['consumption', 'production'] as const) {
            const picked = profYearPanels ? yearFlowSeries(data.assetFlows, kind) : weekFlowSeries(profWeek, kind)
            groups[kind === 'consumption' ? 'dem' : 'sol'] = picked.map((flow) => ({
              label: assetFlowLabel(flow.category as string),
              // The DEVICE's own token, not a slot — so the swatch matches the band whichever categories
              // this model happens to have, and there is no lap to hatch: the colours never cycle.
              colorVar: assetFlowColorVar(flow.category),
              toggle: assetFlowLabel(flow.category as string),
            }))
          }
        } else if (splitOn) {
          // One row per connection, in SELECTION order — the same order the stack and the palette use, so a
          // row's swatch is the band directly above it. `lap` repeats the chart's dash cue on the swatch once
          // the ten hues wrap, which is the only thing keeping member 1 and member 11 apart.
          //
          // BOTH panels draw the same members, so both carry the same rows. Printing the list twice is the
          // price of the rule above: a legend that names the picture over it has to be under each picture.
          const rows: LegRow[] = profMembers.map((member, index) => ({
            label: member.label,
            colorVar: `--dv-gc-${(index % 10) + 1}`,
            lap: Math.floor(index / 10),
            toggle: seriesName.member(member.id),
          }))
          groups.dem = rows
          groups.sol = rows
        } else {
          groups.dem = [{ label: t('common.consumption'), colorVar: '--dv-cat-4', toggle: seriesName.consumption() }]
          groups.sol = [{ label: t('common.production'), colorVar: '--dv-cat-1', toggle: seriesName.production() }]
        }
      }
      if (profPage !== 'consprod') {
        // The row's WORDING and the series' NAME are two different things and stay that way: the reader sees
        // "Geïmporteerd", the chart calls that series "afname". The row carries both.
        groups.net = [
          { label: t('rc.kf.imported'), cls: 'rc-mark--tlimp', toggle: seriesName.offtake() },
          { label: t('rc.kf.exported'), cls: 'rc-mark--tlexp', toggle: seriesName.feedin() },
          // The net line's mark is a solid rule, not a filled square, because that's what it is on the
          // chart (charts.ts netLineSeries) — a line over two fills.
          { label: t('results.prof.carrier.net'), cls: 'rc-mark--line', colorVar: '--dv-net', toggle: seriesName.net() },
        ]
      }
      return groups
    }
    if (chart === 'netbelasting' && sel.view === 'duurkromme') {
      // Names only: every number here is printed under Kengetallen a few rows down, and twice-printed
      // arithmetic is copy nobody checks against the curve.
      const rows: LegRow[] = gridCurves.map((curve) => ({ label: curve.label, colorVar: curve.colorVar, toggle: seriesName.ldc(curve.key) }))
      if (capDel != null && capDel > 0) rows.push({ label: seriesName.capDelivery(capDelKnown), cls: 'rc-mark--dash', toggle: seriesName.capDelivery(capDelKnown) })
      if (capFeed != null && capFeed > 0) rows.push({ label: seriesName.capFeedin(capFeedKnown), cls: 'rc-mark--dash', toggle: seriesName.capFeedin(capFeedKnown) })
      groups.grid = rows
      return groups
    }
    if (chart === 'sankey') {
      // Only the absolute number — the percentage column is off. `FlowRow.sharePct` is still computed in
      // resultsData.ts but read by nothing here; cheaper to leave it than to reshape the data model for a
      // column that could come back.
      groups.flow = flowRows.map((row) => ({ label: row.label, colorVar: row.colorVar, value: `${fmtMWh(row.mwh)} MWh` }))
      return groups
    }
    return groups
  })
  /** Every row once, panels flattened away — the search index lists names, not places. */
  const legendRows = $derived.by<LegRow[]>(() => {
    const seen = new Set<string>()
    return Object.values(legendGroups).flat().filter((row) => (seen.has(row.label) ? false : (seen.add(row.label), true)))
  })

  // ---- what the legend has switched off ----------------------------------------------------------------------
  // A click on a legend row hides the series it names. The names live in `charts.ts seriesName`, ChartPanel
  // turns this list into ECharts' `legend.selected`, and no builder had to learn about any of it.
  let hiddenSeries = $state<string[]>([])
  const isOff = (name: string): boolean => hiddenSeries.includes(name)
  function toggleSeries(name: string): void {
    hiddenSeries = isOff(name) ? hiddenSeries.filter((hiddenName) => hiddenName !== name) : [...hiddenSeries, name]
  }
  /**
   * Which series each PROFILE panel draws. Profielen is the one chart that spreads its legend over more than
   * one panel — "Verbruik" is a whole panel of its own, not a curve inside the panel below it — so this
   * list is also what says whether a panel EXISTS at all: no names, nothing for this run to draw there.
   */
  // Split view: both week panels draw the SAME set of member series, so switching one connection off thins
  // both stacks rather than emptying either of them.
  const yearFlowNames = (kind: 'consumption' | 'production'): string[] =>
    yearFlowSeries(data.assetFlows, kind).map((flow) => assetFlowLabel(flow.category as string))
  const weekFlowNames = (kind: 'consumption' | 'production'): string[] =>
    weekFlowSeries(profWeek, kind).map((flow) => assetFlowLabel(flow.category as string))
  const PANEL_SERIES: Readonly<Record<string, readonly string[]>> = $derived({
    dem: profYearPanels ? yearFlowNames('consumption')
      : splitOn ? profMembers.map((member) => seriesName.member(member.id))
      : weekFlowsOn ? weekFlowNames('consumption') : [seriesName.consumption()],
    sol: profYearPanels ? yearFlowNames('production')
      : splitOn ? profMembers.map((member) => seriesName.member(member.id))
      : weekFlowsOn ? weekFlowNames('production') : [seriesName.production()],
    net: [seriesName.feedin(), seriesName.offtake(), seriesName.net()],
  })
  /**
   * IS THERE A PANEL HERE — not "is anything in it switched on".
   *
   * Switching off the last legend row used to take the panel down with it, and since every legend is drawn
   * inside its own panel, the legend went with it. That left the reader no row to click back on: the only
   * way out was to change chart, view or period, and nothing on screen said so. A panel therefore stays for
   * as long as it HAS series — empty frame, axes and legend and all — and ChartPanel takes the curves out
   * through `legend.selected`, which is something the reader can undo.
   *
   * AN EMPTY LIST IS STILL NO PANEL. That one is not a reader's choice but this run's answer: a year profile
   * for a model with no production devices has nothing to put in the supply panel, and an empty frame there
   * would be inventing a picture rather than emptying one.
   */
  const panelHas = (key: string): boolean => (PANEL_SERIES[key] ?? []).length > 0

  // One y-axis for consumption and production, or each its own. By default each panel scales to its own
  // maximum, which reads the SHAPE of each half most sharply, but says nothing about their ratio relative
  // to each other — two equally tall peaks can represent very different numbers. Locked, both panels get
  // 0..the same maximum, so the smaller half is visibly smaller. Neither reading is "correct"; it's a
  // toggle, off by default.
  let yLock = $state(false)
  /** Only lockable when there really are two panels to line up. */
  const canLockY = $derived(
    sel.chart === 'profielen' && profPage === 'consprod'
    && panelHas('dem') && panelHas('sol'),
  )
  // If a change takes one of the panels away (legend off, chart switched), the lock must not stay on:
  // otherwise the pair would come back locked next time with nobody having asked for it.
  $effect(() => { if (!canLockY && yLock) yLock = false })

  /**
   * One profile panel's option — the chain the two panels below already used, now in one place so
   * consumption and production are guaranteed to build through the same branch. `bar` only matters on the
   * year chart, where the production half carries the time bar and consumption follows its window.
   */
  // `xWindow` is the pair's shared zoom, in the chart's own x units, so the week and day axes step down to
  // the clock on a drag exactly as the year axis does. The year branch reads `chartRange` instead: its
  // window comes from the time bar under the supply panel, not from a pinned axis.
  function profOption(kind: 'consumption' | 'production'): Record<string, unknown> {
    if (profYearPanels) return yearFlowsOption(data.assetFlows, kind, chartRange, kind === 'production')
    const weekStartH = profWeekStartH
    if (splitOn) {
      return profIsDay ? dayMembersOption(profMembers, profDayIdx, kind, weekStartH, xWindow) : weekMembersOption(profMembers, kind, weekStartH, xWindow)
    }
    if (weekFlowsOn) return profIsDay ? dayFlowsOption(profWeek, profDayIdx, kind, weekStartH, xWindow) : weekFlowsOption(profWeek, kind, weekStartH, xWindow)
    return profIsDay ? daySeriesOption(profWeek, profDayIdx, kind, weekStartH, xWindow) : weekSeriesOption(profWeek, kind, weekStartH, xWindow)
  }

  /**
   * The highest point an option actually DRAWS — not the highest series value: these panels stack (per
   * device or per connection), so the visible top is the SUM per x, not the tallest single band. Series
   * without a `stack` count on their own. All profile series here are >= 0 (the stacking builders take
   * `Math.abs`), so the bottom is always 0 and only the top needs computing.
   */
  function optionTop(opt: Record<string, unknown> | null | undefined): number {
    const series = (opt as { series?: Array<Record<string, unknown>> } | null)?.series ?? []
    let top = 0
    const stacks = new Map<string, Map<number, number>>()
    for (const seriesItem of series) {
      const stack = typeof seriesItem.stack === 'string' ? seriesItem.stack : null
      for (const point of (seriesItem.data as Array<[number, number] | number>) ?? []) {
        const xValue = Array.isArray(point) ? point[0] : 0
        const value = Array.isArray(point) ? point[1] : point
        if (!Number.isFinite(value)) continue
        if (stack == null) { if (value > top) top = value; continue }
        let stackMap = stacks.get(stack)
        if (!stackMap) { stackMap = new Map(); stacks.set(stack, stackMap) }
        const sum = (stackMap.get(xValue) ?? 0) + value
        stackMap.set(xValue, sum)
        if (sum > top) top = sum
      }
    }
    return top
  }

  /**
   * A round number above `v`, from the same family ECharts itself picks from (1 / 2 / 2.5 / 5 / 10 times
   * a power of ten). Setting `max: top` directly would produce tick labels like "287 kW"; this keeps the
   * axis readable and gives the peak a little headroom.
   */
  function niceTop(value: number): number | null {
    if (!(value > 0) || !Number.isFinite(value)) return null
    const pow = 10 ** Math.floor(Math.log10(value))
    const scaled = value / pow
    const step = scaled <= 1 ? 1 : scaled <= 2 ? 2 : scaled <= 2.5 ? 2.5 : scaled <= 5 ? 5 : 10
    return step * pow
  }

  /**
   * The two profile options as the panels draw them. Both are built here exactly once (the panels get the
   * result, not the builder), and when the lock is on, both get the same 0..max.
   */
  const profPair = $derived.by(() => {
    if (sel.chart !== 'profielen' || profPage !== 'consprod') return null
    const dem = panelHas('dem') ? profOption('consumption') : null
    const sol = panelHas('sol') ? profOption('production') : null
    if (yLock && dem && sol) {
      const max = niceTop(Math.max(optionTop(dem), optionTop(sol)))
      if (max != null) {
        for (const option of [dem, sol]) {
          option.yAxis = { ...(option.yAxis as Record<string, unknown>), min: 0, max }
        }
      }
    }
    return { dem, sol }
  })
  // Another chart draws other series, so a switch left standing would hide something the reader never chose to
  // hide. The toggles belong to the picture in front of them and are dropped when it is replaced.
  $effect(() => { void sel.chart; void sel.view; void sel.page; void splitOn; hiddenSeries = [] })

  // ---- search ------------------------------------------------------------------------------------------------
  let searchQ = $state('')
  let searchHi = $state(0)
  interface SearchItem { label: string; type: string; iconName?: string; colorVar?: string; cls?: string; on: boolean; act: (() => void) | null }
  interface KfHome { labelKey: LabelKey; chart: string; view: string | null; page?: string; whereKey: LabelKey; when: () => boolean }
  const kfHomes = $derived.by<KfHome[]>(() => {
    const capsOk = (capDel != null && capDel > 0) || (capFeed != null && capFeed > 0)
    return [
      { labelKey: 'results.kpi.consumption', chart: 'profielen', view: 'fullsim', page: 'consprod', whereKey: 'rc.view.consprod', when: () => true },
      { labelKey: 'results.kpi.production', chart: 'profielen', view: 'fullsim', page: 'consprod', whereKey: 'rc.view.consprod', when: () => true },
      { labelKey: 'results.kpi.selfConsumption', chart: 'profielen', view: 'fullsim', page: 'consprod', whereKey: 'rc.view.consprod', when: () => true },
      { labelKey: 'results.kpi.selfSufficiency', chart: 'profielen', view: 'fullsim', page: 'consprod', whereKey: 'rc.view.consprod', when: () => true },
      { labelKey: 'rc.kf.imported', chart: 'profielen', view: 'fullsim', page: 'imexp', whereKey: 'rc.view.imexp', when: () => true },
      { labelKey: 'rc.kf.exported', chart: 'profielen', view: 'fullsim', page: 'imexp', whereKey: 'rc.view.imexp', when: () => true },
      { labelKey: 'common.peakOfftake', chart: 'profielen', view: 'fullsim', page: 'imexp', whereKey: 'rc.view.imexp', when: () => true },
      { labelKey: 'common.peakFeedin', chart: 'profielen', view: 'fullsim', page: 'imexp', whereKey: 'rc.view.imexp', when: () => true },
      { labelKey: 'rc.grid.importLimit', chart: 'netbelasting', view: 'duurkromme', whereKey: 'results.chart.netbelasting', when: () => capDel != null && capDel > 0 },
      { labelKey: 'rc.grid.exportLimit', chart: 'netbelasting', view: 'duurkromme', whereKey: 'results.chart.netbelasting', when: () => capFeed != null && capFeed > 0 },
      { labelKey: 'rc.grid.importLimitUsed', chart: 'netbelasting', view: 'duurkromme', whereKey: 'results.chart.netbelasting', when: () => capDel != null && capDel > 0 },
      { labelKey: 'rc.grid.exportLimitUsed', chart: 'netbelasting', view: 'duurkromme', whereKey: 'results.chart.netbelasting', when: () => capFeed != null && capFeed > 0 },
      { labelKey: 'rc.grid.timeOverImport', chart: 'netbelasting', view: 'duurkromme', whereKey: 'results.chart.netbelasting', when: () => capDel != null && capDel > 0 },
      { labelKey: 'rc.grid.timeOverExport', chart: 'netbelasting', view: 'duurkromme', whereKey: 'results.chart.netbelasting', when: () => capFeed != null && capFeed > 0 },
      { labelKey: 'results.bat.capacity', chart: 'batteries', view: null, whereKey: 'results.chart.batteries', when: () => (data.batteries?.capacity_MWh ?? 0) > 0 },
      { labelKey: 'results.bat.cycles', chart: 'batteries', view: null, whereKey: 'results.chart.batteries', when: () => (data.batteries?.capacity_MWh ?? 0) > 0 },
      { labelKey: 'common.lifetime', chart: 'batteries', view: null, whereKey: 'results.chart.batteries', when: () => (data.batteries?.capacity_MWh ?? 0) > 0 },
      { labelKey: 'results.gto.delivery', chart: 'gto', view: null, whereKey: 'results.chart.gto', when: () => !!data.gto },
      { labelKey: 'results.gto.saving', chart: 'gto', view: null, whereKey: 'results.chart.gto', when: () => !!data.gto },
      { labelKey: 'results.costs.importCosts', chart: 'energyCosts', view: null, whereKey: 'results.chart.energyCosts', when: () => ecCarriers.length > 0 },
      { labelKey: 'results.costs.exportRevenue', chart: 'energyCosts', view: null, whereKey: 'results.chart.energyCosts', when: () => ecCarriers.length > 0 },
      { labelKey: 'results.costs.netEnergy', chart: 'energyCosts', view: null, whereKey: 'results.chart.energyCosts', when: () => ecCarriers.length > 0 },
      { labelKey: 'results.capex.lifetime', chart: 'capexOpex', view: null, whereKey: 'results.chart.capexOpex', when: () => capexServed.length > 0 },
      { labelKey: 'results.co2.kpiLabel', chart: 'co2', view: null, whereKey: 'results.chart.co2', when: () => co2Carriers.length > 0 },
    ]
  })
  /**
   * The View rows of Profiles, as places the search can send you — all four combinations, named the way
   * the buttons name them. Built from the same `viewOptionsFor` the panel draws, so a row can never
   * appear here that is not on that list, and the dead ones (Live) are left out: the search sends you
   * somewhere, and there is no sending you to a view that is inert.
   */
  const viewHomes = $derived(
    viewOptionsFor({ ...committed, chart: 'profielen' }, ctx)
      .filter((opt) => !opt.dead)
      .map((opt) => ({ chart: 'profielen', view: opt.view, page: opt.page ?? undefined,
                     label: t(opt.viewKey) + (opt.pageKey ? ' - ' + t(opt.pageKey) : ''), icon: opt.icon })),
  )
  /** Land on chart + view + page in one committed step, from wherever the column is standing. */
  function goTo(chart: string, view: string | null, page: string | undefined): void {
    let next = pick('chart', chart, committed, ctx)
    if (view) next = pick('view', view, next, ctx)
    if (page) next = pickPage(page, next, ctx)
    sel = next
    committed = { ...next }
    closePanel()
  }
  function reachableAvailable(chartId: string): boolean {
    const def = chartById(chartId)
    if (!def || !def.available || !def.mode) return false
    // The scope's own veto belongs HERE, at the one place the search row is built — a scope veto that the
    // selector honours but the search does not would let search reach a chart the scope can't answer.
    if (scopeDead.has(chartId)) return false
    return reachableCharts(def.mode).some((chartOpt) => chartOpt.id === chartId)
  }
  const searchItems = $derived.by<SearchItem[]>(() => {
    const items: SearchItem[] = []
    for (const chartOpt of chartOptions(sel.mode, scopeDead)) {
      if (chartOpt.dead) continue
      items.push({ label: t(chartOpt.labelKey), type: t('rc.search.typeChart'), iconName: chartOpt.icon, on: committed.chart === chartOpt.id, act: () => commitOption('chart', chartOpt.id) })
    }
    for (const home of viewHomes) {
      if (!reachableAvailable(home.chart)) continue
      items.push({
        label: home.label, type: t(DIM_WORD.view), iconName: home.icon,
        on: committed.chart === home.chart && committed.view === home.view && committed.page === (home.page ?? null),
        act: () => goTo(home.chart, home.view, home.page),
      })
    }
    for (const home of kfHomes) {
      if (!home.when() || !reachableAvailable(home.chart)) continue
      items.push({
        label: t(home.labelKey), type: tf('rc.search.typeKf', { where: t(home.whereKey) }),
        iconName: chartOptions(chartById(home.chart)?.mode ?? sel.mode, scopeDead).find((chartOpt) => chartOpt.id === home.chart)?.icon,
        on: committed.chart === home.chart && (!home.view || committed.view === home.view) && (!home.page || committed.page === home.page),
        act: () => goTo(home.chart, home.view, home.page),
      })
    }
    for (const row of legendRows) {
      items.push({ label: row.label, type: t('rc.search.typeSeries'), colorVar: row.colorVar, cls: row.cls, on: true, act: null })
    }
    const query = searchQ.trim().toLowerCase()
    if (!query) return items
    return items.filter((item) => item.label.toLowerCase().includes(query))
  })
  const searchShown = $derived(searchItems)
  function commitSearch(index: number): void {
    const item = searchShown[index]
    if (!item) return
    if (item.act) item.act()
    else closePanel()
  }

  // ---- the sentence, which is now the chart's sub-line ------------------------------------------------------
  //
  // Issue #154: the "Toont: … / Voorbeeld: …" paragraph under the bar is gone. It said, in a band of its own,
  // exactly what the grey line under the chart title was there to say — and the two disagreed, because the
  // sub-line only ever carried the mode and the view. So the sentence MOVED into that sub-line, minus its two
  // lead words: `Toont:` and `Voorbeeld:` are not information, they are a label on a box that no longer
  // exists. What is left of the preview state is carried the way the rest of this column carries state — by
  // how it is drawn (`data-preview`), not by a word.
  //
  // The tokens are plain text here rather than the doors they were on the band. A door in the results header
  // opened a panel one line above it; a door in the chart's own sub-line would open a panel a whole card away,
  // and Weergave — one of the five — no longer has a cell to open at all (see DIM_ORDER). The bar above is the
  // way in, and it is the one way in.
  const SHORT_KEY: Readonly<Record<string, LabelKey>> = {
    consprod: 'rc.short.consprod', imexp: 'rc.short.imexp',
    pwWinter: 'rc.short.peakWeekOfftake', pwZomer: 'rc.short.peakWeekFeedin',
    pdWinter: 'rc.short.peakDayOfftake', pdZomer: 'rc.short.peakDayFeedin',
  }
  // One size smaller than the band it came from: this is a sub-line under a title now, not a paragraph of its
  // own. Same ladder, same last rung — when even the smallest size still wraps past two lines, the six long
  // names fall back to their short forms.
  const SENT_STEPS = [{ px: 12, short: false }, { px: 11.5, short: false }, { px: 11, short: false }, { px: 11, short: true }] as const
  let sentStep = $state(0)
  let sentEl = $state<HTMLElement | undefined>(undefined)
  interface SentTok { dim: Dim | null; text: string; sep?: string }
  const sentToks = $derived.by<SentTok[]>(() => {
    const short = SENT_STEPS[Math.min(sentStep, SENT_STEPS.length - 1)].short
    const word = (id: string | null, label: string): string => (short && id && SHORT_KEY[id] ? t(SHORT_KEY[id]) : label)
    const toks: SentTok[] = []
    toks.push({ dim: 'mode', text: cellValue('mode') })
    toks.push({ dim: 'chart', text: cellValue('chart'), sep: ' — ' })
    // The line names the View button the reader pressed, both halves of it, joined the same way the
    // button itself does: "… · Full Simulation - Import/Export, electricity, year". Since one button now
    // carries both view and page, a sub-line that dropped either half would name something on no list.
    //
    // The page keeps its own token rather than being folded into the view's text, because only the token
    // machinery can shorten it: at the last rung of SENT_STEPS the six long names fall back to their
    // short forms, and "Imp/Exp" is how this line survives a narrow rail.
    if (cellHow('view') !== 'off' && sel.view) toks.push({ dim: 'view', text: word(sel.view, cellValue('view')), sep: ' · ' })
    if (sel.page) toks.push({ dim: null, text: word(sel.page, pageLabel(sel.page)), sep: sel.view ? ' - ' : ' · ' })
    if (cellHow('carrier') !== 'off' && sel.carrier) toks.push({ dim: 'carrier', text: cellValue('carrier').toLocaleLowerCase(), sep: ', ' })
    if (cellHow('period') !== 'off' && sel.period) toks.push({ dim: 'period', text: word(sel.period, cellValue('period')).toLocaleLowerCase(), sep: ', ' })
    // A range dragged on the time bar is part of what you are looking at, so the line carries it too.
    if (chartRange && rangeWords) toks.push({ dim: null, text: rangeWords, sep: ', ' })
    return toks
  })
  /** The whole line as one string — the sub-line's own `title` and spoken name. No lead word (issue #154). */
  const sentTitle = $derived(sentToks.map((tok, index) => (index ? (tok.sep ?? ' ') : '') + tok.text).join('') + '.')
  $effect(() => {
    void sel; void committed; void langState.current; void panelWidth
    sentStep = 0
  })
  $effect(() => {
    void sentToks; void sentStep
    const element = sentEl
    if (!element) return
    tick().then(() => {
      if (!element.isConnected || sentStep >= SENT_STEPS.length - 1) return
      const computedStyle = getComputedStyle(element)
      let lineHeight = parseFloat(computedStyle.lineHeight)
      if (!lineHeight || Number.isNaN(lineHeight)) lineHeight = parseFloat(computedStyle.fontSize) * 1.5
      const tokenEl = element.querySelector('.rc-tok')
      if (tokenEl) lineHeight = Math.max(lineHeight, tokenEl.getBoundingClientRect().height)
      const padding = (parseFloat(computedStyle.paddingTop) || 0) + (parseFloat(computedStyle.paddingBottom) || 0)
      if (element.scrollHeight - padding > lineHeight * 2 + 1) sentStep = Math.min(sentStep + 1, SENT_STEPS.length - 1)
    })
  })

  // ---- aspect caps and the window fit ------------------------------------------------------------------------
  let rootEl = $state<HTMLDivElement | undefined>(undefined)
  let resBodyEl = $state<HTMLDivElement | undefined>(undefined)
  let panelWidth = $state(392)
  let growFactor = $state(1)
  interface PanelSpec { key: string; ratio: number; cap: number }
  /**
   * The height budget of one VIEW, as a share of the panel width, split EQUALLY over its panels.
   *
   * Sibling panels that stack the SAME quantity on the SAME x axis are read against each other, so an
   * unequal frame misleads the eye: a bigger number drawn in a shorter box reads as the smaller one.
   * Panels here therefore never get an independent height — equal frames, equal reading.
   *
   * The budget is kept per view (one number, not one per panel), so its panels can never drift apart
   * from each other again; only the split between siblings changes with how many panels are shown.
   */
  const evenSpec = (keys: readonly string[], budget: number, cap = 0.75): PanelSpec[] =>
    keys.map((key) => ({ key, ratio: budget / keys.length, cap }))
  const growSpec = $derived.by<PanelSpec[]>(() => {
    if (sel.chart === 'profielen') {
      // `.filter(panelHas)`: a panel this run has no series for is not drawn, so it must not claim height
      // either - otherwise the fit keeps room for it and the panels that ARE drawn stay smaller than the
      // rail allows. A panel whose rows are all switched OFF does keep its height: it is still on screen.
      // Live had a third budget of its own, for the three panels it used to stack at once. It has the same
      // two readings as Jaarsimulatie now — the pair, or the net line — so it has the same two budgets.
      if (profPage === 'imexp') return evenSpec(['net'].filter(panelHas), 0.425)
      return evenSpec(['dem', 'sol'].filter(panelHas), 0.525)
    }
    if (sel.chart === 'netbelasting' && sel.view === 'duurkromme') return evenSpec(['grid'], 0.525)
    if (sel.chart === 'sankey') return evenSpec(['flow'], 0.625, 1.0)
    return []
  })
  const FIXED_R: Readonly<Record<string, number>> = {
    balans: 0.52, apparaten: 0.52, gto: 0.5, gelijktijdigheid: 0.45, co2: 0.5,
    energyCosts: 0.5, connectionCosts: 0.5, totalCosts: 0.55, batteries: 0.38, heatmap: 0.6,
  }
  // THE COLUMN FITS THE WINDOW; THE GRAPHS ARE WHAT GIVES.
  //
  // 0.4 of the panel's own width is what a graph gets when the rail can carry it — the window is the
  // fixed thing, so this floor yields before a scrollbar appears. `.panel-dock` is `overflow-y: auto`
  // (App.svelte), so the column scrolls to whatever the floor can't fit.
  //
  // Three numbers, in the order they give way:
  //   MIN_R / MIN_R_SANKEY  the design's floor. Honoured whenever honouring it still fits (`tight`).
  //                         They keep separate names because they are separate rules: lowering the
  //                         general floor must not quietly take the Sankey's minimum with it.
  //   the fit itself        `growFactor` can go below 1; solved so the panels take exactly the height the
  //                         rest of the column leaves.
  //   MIN_CHART_PX          the one that never yields. Under this a time series is a smear, and a
  //                         scrollbar is the better answer — see the note on `tight` below.
  const MIN_R = 0.4
  const MIN_R_SANKEY = 0.5
  const MIN_CHART_PX = 88
  /**
   * The rail cannot carry the design's floor, so the floor is off and the graphs are on the fit alone.
   *
   * Read this as the honest limit of "no scrolling": the graphs can only absorb what is left after
   * everything else in the column — the bar, the title, the sub-line, the tools, the panel headings, the
   * legends and the key figures. Measured on Profielen that furniture is ~360 px, so under roughly a
   * 615 px window even two graphs at MIN_CHART_PX do not fit and the column scrolls again. Shrinking the
   * furniture is a separate question from making the graphs adjustable.
   */
  let tight = $state(false)
  /** The soft floor for the chart on screen — the Sankey is given whichever of the two is larger. */
  const softR = $derived(sel.chart === 'sankey' ? Math.max(MIN_R, MIN_R_SANKEY) : MIN_R)
  /**
   * EVERY panel the current chart draws, growable or fixed, in one list — so the fit can see all of them.
   *
   * `growSpec` covers the charts that stack several panels of one quantity; the rest draw a single panel
   * at a fixed ratio, and used to sit outside the fit entirely, which meant they could not shrink at all.
   * A fixed chart that ever draws TWO panels needs its own `growSpec` branch the way Profielen has one;
   * none does today.
   */
  const fitSpec = $derived.by<PanelSpec[]>(() => {
    if (growSpec.length) return growSpec
    const key = sel.view === 'heatmap' ? 'heatmap' : sel.chart
    const ratio = FIXED_R[key]
    return ratio ? [{ key, ratio, cap: 0.75 }] : []
  })
  function chartH(key: string): number {
    const spec = fitSpec.find((panelSpec) => panelSpec.key === key)
    const ratio = spec ? spec.ratio : (FIXED_R[key] ?? 0.5)
    const cap = spec ? spec.cap : 0.75
    const want = panelWidth * Math.min(cap, ratio * growFactor)
    // The design's floor, then the one that never moves.
    return Math.max(MIN_CHART_PX, Math.round(tight ? want : Math.max(panelWidth * softR, want)))
  }
  let fitTimer = 0
  function scheduleFit(): void {
    clearTimeout(fitTimer)
    fitTimer = window.setTimeout(fit, 60)
  }
  function fit(): void {
    const root = rootEl
    if (!root || !root.isConnected) return
    const body = resBodyEl
    const width = body?.clientWidth || root.clientWidth - 26
    if (width > 60 && Math.abs(width - panelWidth) > 1) panelWidth = width
    const dock = root.closest('.panel-dock') as HTMLElement | null
    const railHeight = dock ? dock.clientHeight : Math.max(420, window.innerHeight - root.getBoundingClientRect().top - 12)
    const spec = fitSpec
    if (!spec.length) { growFactor = 1; tight = false; return }
    // Through chartH, so the floors above are part of the sum: measuring un-floored heights here would make
    // `nonChart` too big, `avail` too small, and the panels grow short of the rail they were fitted to.
    const cur = spec.reduce((sum, panelSpec) => sum + chartH(panelSpec.key), 0)
    // Everything in the column that is NOT a graph, by subtraction — so it stays right whatever the graphs
    // are currently drawn at, and cannot feed back into its own measurement.
    const nonChart = root.scrollHeight - cur
    const avail = railHeight - nonChart
    const baseSum = spec.reduce((sum, panelSpec) => sum + panelSpec.ratio * panelWidth, 0)
    // Can the rail still carry the design's floor? Decided here, off `avail` alone, so it does not depend on
    // what the graphs happen to be drawn at this frame and cannot oscillate.
    tight = spec.length * panelWidth * softR > avail
    let factor = avail / Math.max(1, baseSum)
    for (let pass = 0; pass < 4; pass++) {
      const capped = spec.filter((panelSpec) => panelSpec.ratio * factor >= panelSpec.cap)
      const free = spec.filter((panelSpec) => panelSpec.ratio * factor < panelSpec.cap)
      if (!free.length) { factor = Math.max(factor, ...spec.map((panelSpec) => panelSpec.cap / panelSpec.ratio)); break }
      const nextFactor = (avail - capped.reduce((sum, panelSpec) => sum + panelSpec.cap * panelWidth, 0)) / Math.max(1, free.reduce((sum, panelSpec) => sum + panelSpec.ratio * panelWidth, 0))
      if (Math.abs(nextFactor - factor) < 0.01) { factor = nextFactor; break }
      factor = nextFactor
    }
    // BELOW 1 IS ALLOWED NOW, and that is the change. `Math.max(1, …)` stood here, which meant the fit could
    // grow a panel but never shrink one: on a short rail every graph sat at its floor and the column
    // overflowed by whatever was left over. The bottom of the range is the pixel floor in `chartH`, not this
    // number, so the factor may go to 0 and the panels simply land on MIN_CHART_PX.
    factor = Math.max(0, Math.min(factor, 40))
    if (Math.abs(factor - growFactor) * baseSum > 3) growFactor = factor
  }
  $effect(() => {
    void sel; void data; void openDim; void kfRows; void legendRows; void langState.current
    scheduleFit()
  })
  $effect(() => {
    let tries = 0
    const poll = (): void => {
      if (!rootEl) return
      const width = resBodyEl?.clientWidth || 0
      if (width > 60) fit()
      else if (tries++ < 100) setTimeout(poll, 50)
    }
    poll()
    const onResize = (): void => scheduleFit()
    window.addEventListener('resize', onResize)
    // THE RAIL IS WHAT THE FIT IS AGAINST, so watch the rail and not only the window. The two are not the
    // same event: the rail also changes height when a band above it appears or goes (the scope band, the
    // engine banners), when the browser's own chrome grows, and on a zoom — and a window `resize` is not
    // fired for any of those. Without this the column keeps the height it was fitted to and scrolls, which
    // is exactly the failure the pixel floor above is meant to be the only cause of.
    const dock = rootEl?.closest('.panel-dock') ?? null
    const resizeObserver = dock ? new ResizeObserver(() => scheduleFit()) : null
    resizeObserver?.observe(dock as Element)
    return () => { window.removeEventListener('resize', onResize); resizeObserver?.disconnect(); clearTimeout(fitTimer) }
  })

  // ---- global listeners: outside click closes, Ctrl+K opens search ------------------------------------------
  $effect(() => {
    const onDown = (event: PointerEvent): void => {
      if (!openDim) return
      const top = rootEl?.querySelector('.rc-top')
      if (top && event.target instanceof Node && top.contains(event.target)) return
      restore(); closePanel()
    }
    const onKey = (event: KeyboardEvent): void => {
      if ((event.ctrlKey || event.metaKey) && !event.altKey && (event.key === 'k' || event.key === 'K')) {
        event.preventDefault()
        if (openDim === 'search') (rootEl?.querySelector('.rc-input') as HTMLInputElement | null)?.focus()
        else { openPanel('search'); tick().then(() => (rootEl?.querySelector('.rc-input') as HTMLInputElement | null)?.focus()) }
      }
    }
    document.addEventListener('pointerdown', onDown)
    document.addEventListener('keydown', onKey)
    return () => { document.removeEventListener('pointerdown', onDown); document.removeEventListener('keydown', onKey) }
  })
  function onTopKeydown(event: KeyboardEvent): void {
    if (event.key === 'Escape' && openDim) { event.preventDefault(); restore(); closePanel(); return }
    const cell = (event.target as HTMLElement).closest?.('.rc-cell')
    if (cell && rootEl) {
      const cells = Array.from(rootEl.querySelectorAll<HTMLButtonElement>('.rc-cell'))
      const index = cells.indexOf(cell as HTMLButtonElement)
      let next: HTMLButtonElement | undefined
      if (event.key === 'ArrowRight') next = cells[(index + 1) % cells.length]
      else if (event.key === 'ArrowLeft') next = cells[(index + cells.length - 1) % cells.length]
      else if (event.key === 'Home') next = cells[0]
      else if (event.key === 'End') next = cells[cells.length - 1]
      if (next) { event.preventDefault(); cells.forEach((btn) => (btn.tabIndex = btn === next ? 0 : -1)); next.focus() }
      return
    }
    if (openDim === 'search' && (event.target as HTMLElement).classList?.contains('rc-input')) {
      if (event.key === 'ArrowDown') { event.preventDefault(); searchHi = (searchHi + 1) % Math.max(1, searchShown.length) }
      else if (event.key === 'ArrowUp') { event.preventDefault(); searchHi = (searchHi - 1 + Math.max(1, searchShown.length)) % Math.max(1, searchShown.length) }
      else if (event.key === 'Enter') { event.preventDefault(); commitSearch(searchHi) }
      return
    }
    if (openDim && openDim !== 'search') {
      const opt = (event.target as HTMLElement).closest?.('[data-opt]')
      if (opt && rootEl) {
        const list = Array.from(rootEl.querySelectorAll<HTMLButtonElement>('[data-opt]'))
        const index = list.indexOf(opt as HTMLButtonElement)
        let next: HTMLButtonElement | undefined
        if (event.key === 'ArrowRight' || event.key === 'ArrowDown') next = list[(index + 1) % list.length]
        else if (event.key === 'ArrowLeft' || event.key === 'ArrowUp') next = list[(index + list.length - 1) % list.length]
        else if (event.key === 'Home') next = list[0]
        else if (event.key === 'End') next = list[list.length - 1]
        if (next) { event.preventDefault(); list.forEach((btn) => (btn.tabIndex = -1)); next.tabIndex = 0; next.focus() }
      }
    }
  }
  function onOptsLeave(): void { restore() }
  function onOptsFocusOut(event: FocusEvent): void {
    const target = event.relatedTarget as HTMLElement | null
    if (!target || !target.closest?.('[data-opt]')) restore()
  }

  /**
   * THE READING TOOLS — the row that used to hang off the right of the chart title.
   *
   * Issue #154 puts them where they are used: under the strip that turns the page, directly over the first
   * graph. `chartInfo` moves out of the markup's `{@const}` for the same reason the rest is derived here —
   * the row has to know in advance whether it would be empty, because an empty toolbar is a gap in the
   * column, not a toolbar.
   */
  const chartInfo = $derived(chartDef ? CHART_INFO[chartDef.id] : undefined)
  const hasTools = $derived(hasPointerTools || canLockY || csvAction != null || chartInfo != null)
</script>

<div class="rc" bind:this={rootEl}>
  <div class="rc-top" onkeydown={onTopKeydown} role="presentation">
    <div class="rc-bar" role="toolbar" aria-label={t('results.header.modeGroup')} data-testid="rc-bar">
      {#each DIM_ORDER as dim (dim)}
        {@const how = cellHow(dim)}
        <button
          type="button"
          class="rc-cell"
          class:is-open={openDim === dim}
          data-dim={dim}
          data-how={how}
          aria-haspopup={how === 'free' ? 'true' : undefined}
          aria-expanded={how === 'free' ? openDim === dim : undefined}
          aria-disabled={how !== 'free' ? 'true' : undefined}
          aria-label={cellAria(dim)}
          title={cellAria(dim)}
          tabindex={dim === 'mode' ? 0 : -1}
          onclick={() => onCellClick(dim)}>
          <span class="rc-cell__ic">{#if how !== 'off'}{@html cellIcon(dim)}{/if}</span>
          <span class="rc-cell__word">{t(DIM_WORD[dim])}</span>
        </button>
      {/each}
      <button
        type="button"
        class="rc-cell rc-cell--search"
        class:is-open={openDim === 'search'}
        data-dim="search"
        aria-haspopup="true"
        aria-expanded={openDim === 'search'}
        aria-label={t('rc.search.tip')}
        title={t('rc.search.tip')}
        tabindex="0"
        onclick={() => onCellClick('search')}>
        <span class="rc-cell__ic">{@html icon('search', 20)}</span>
        <span class="rc-cell__word">{t(DIM_WORD.search)}</span>
      </button>
    </div>

    {#if openDim && openDim !== 'search'}
      <div class="rc-panelbox">
        <div class="rc-pane">
          <h3 class="rc-pane__h">{paneHeading}</h3>
          <!-- ONE HOVER FENCE AROUND BOTH SECTIONS (issue #154). `restore()` on leaving is what undoes a
               hover preview, and the Chart panel now has a SECOND section under the first: fencing each
               section on its own would snap the preview back the moment the pointer crossed the gap between
               them, which is exactly the move "pick a chart, then pick how to read it" is made of. -->
          <div class="rc-secs" role="presentation" onmouseleave={onOptsLeave} onfocusout={onOptsFocusOut}>
            <div class="rc-opts" role="listbox" tabindex="-1" aria-label={paneHeading}>
              {#each paneOpts as opt, index (opt.id)}
                {#if index === paneOverflowAt && paneOverflowAt > 0}
                  <h4 class="rc-pane__sub rc-pane__sub--overflow">{t('results.overflow.title')}</h4>
                {/if}
                <button
                  type="button"
                  class="rc-opt"
                  class:rc-opt--wide={openDim === 'chart' || openDim === 'mode'}
                  role="option"
                  data-opt={opt.id}
                  data-off={opt.dead ? 'yes' : undefined}
                  aria-selected={opt.on}
                  aria-disabled={opt.dead ? 'true' : undefined}
                  aria-label={opt.dead ? tf(openDim === 'mode' ? 'rc.mode.dead' : openDim === 'carrier' ? 'rc.opt.noData' : 'rc.opt.deadView', { label: opt.label }) : opt.label}
                  title={opt.dead ? t('rc.opt.notAvailable') : opt.label}
                  tabindex="-1"
                  onmouseenter={() => { if (!opt.dead && openDim && openDim !== 'search') preview(openDim, opt.id) }}
                  onfocus={() => { if (!opt.dead && openDim && openDim !== 'search') preview(openDim, opt.id) }}
                  onclick={() => { if (opt.dead || !openDim || openDim === 'search') return
                                   if (openDim === 'chart') commitChart(opt.id)
                                   else commitOption(openDim, opt.id) }}>
                  <span class="rc-opt__ic">{@html icon(opt.iconName, 20)}</span>
                  <span class="rc-opt__w">{opt.label}{#if opt.on}<span class="rc-opt__check">{@html icon('check', 12)}</span>{/if}</span>
                </button>
              {/each}
            </div>
            <!-- WEERGAVE, WHERE IT BELONGS: under the chart it belongs to. It was a cell of its own on the
                 bar, switched off on every chart that offers no view — which is most of them. The row is
                 drawn only when there is something in it, and a chart with nothing in it closes the panel
                 instead (commitChart). -->
            {#if openDim === 'chart' && viewOpts.length > 0}
              <h4 class="rc-pane__sub rc-pane__sub--views" data-testid="rc-view-section">{viewHeading}</h4>
              <div class="rc-opts" role="listbox" tabindex="-1" aria-label={viewHeading}>
                {#each viewOpts as opt (opt.id)}
                  <button
                    type="button"
                    class="rc-opt rc-opt--wide"
                    role="option"
                    data-opt={opt.id}
                    data-off={opt.dead ? 'yes' : undefined}
                    aria-selected={opt.on}
                    aria-disabled={opt.dead ? 'true' : undefined}
                    aria-label={opt.dead ? tf('rc.opt.deadView', { label: opt.label }) : opt.label}
                    title={opt.dead ? t('rc.opt.notAvailable') : opt.label}
                    tabindex="-1"
                    onmouseenter={() => { if (!opt.dead) previewViewPage(opt.view, opt.page) }}
                    onfocus={() => { if (!opt.dead) previewViewPage(opt.view, opt.page) }}
                    onclick={() => { if (!opt.dead) commitViewPage(opt.view, opt.page) }}>
                    <span class="rc-opt__ic">{@html icon(opt.iconName, 20)}</span>
                    <span class="rc-opt__w">{opt.label}{#if opt.on}<span class="rc-opt__check">{@html icon('check', 12)}</span>{/if}</span>
                  </button>
                {/each}
              </div>
            {/if}
          </div>
        </div>
      </div>
    {:else if openDim === 'search'}
      <div class="rc-panelbox">
        <div class="rc-pane" data-kind="search">
          <h3 class="rc-pane__h">{t('rc.search.title')}</h3>
          <div class="rc-field">
            {@html icon('search', 16)}
            <input
              class="rc-input"
              type="text"
              role="combobox"
              aria-expanded="true"
              aria-autocomplete="list"
              aria-controls="rc-slist"
              aria-label={t('rc.search.aria')}
              placeholder={t('rc.search.placeholder')}
              autocomplete="off"
              spellcheck="false"
              bind:value={searchQ}
              oninput={() => (searchHi = 0)} />
          </div>
          <h4 class="rc-pane__sub">{t('rc.search.results')}</h4>
          <div class="rc-slist" id="rc-slist" role="listbox" aria-label={t('rc.search.results')}>
            {#if searchShown.length === 0}
              <p class="rc-snone">{t('rc.search.none')}</p>
            {:else}
              {#each searchShown as item, index (item.type + item.label)}
                <div
                  class="rc-srow"
                  role="option"
                  tabindex="-1"
                  data-hi={index === searchHi ? 'yes' : 'no'}
                  data-committed={item.on ? 'yes' : 'no'}
                  aria-selected={index === searchHi}
                  onmouseenter={() => (searchHi = index)}
                  onpointerdown={(event) => event.preventDefault()}
                  onclick={() => commitSearch(index)}
                  onkeydown={(event) => { if (event.key === 'Enter') commitSearch(index) }}>
                  <span class="rc-srow__ic">
                    {#if item.iconName}{@html icon(item.iconName, 16)}
                    {:else}<span class="rc-mark {item.cls ?? ''}" style={item.colorVar ? `background:var(${item.colorVar})` : ''} aria-hidden="true"></span>{/if}
                  </span>
                  <span class="rc-srow__name">{item.label}</span>
                  <span class="rc-srow__type">{item.type}</span>
                  <span class="rc-srow__check">{#if item.on}{@html icon('check', 13)}{/if}</span>
                </div>
              {/each}
            {/if}
          </div>
        </div>
      </div>
    {/if}
  </div>

  <!-- The scope band. Only when the column is describing something other than the whole area, because the
       area is the resting state and does not need announcing. It says WHAT these numbers are about and is
       the way back — the affordance the old detail panel had, kept. It sits ABOVE the Calculate band: what
       the column is about outranks what it is waiting for. -->
  {#if !isAreaScope}
    <div class="rc-band rc-band--scope">
      <span class="rc-band__mark" aria-hidden="true">{@html icon(scopeKind === 'coop' ? 'totals' : 'bolt', 18)}</span>
      <span class="rc-scope__what">{scopeTitle}</span>
      {#if onback}
        <button type="button" class="rc-scope__back" onclick={onback}
                title={t('rc.scope.backToArea')} aria-label={t('rc.scope.backToArea')}>
          {t('rc.scope.backToArea')}
        </button>
      {/if}
    </div>
  {/if}

  <!-- THE CALCULATE BAND HAS LEFT THIS COLUMN (issue #160, PR #164's variant 2). The one control that
       runs the engine now stands on its own, top centre of the screen under the header:
       components/calcbar/CalculateBar.svelte owns the button, its four states and the words for them.
       It is not a statement ABOUT these charts, it is what produces them. `staged` and `oncalculate`
       went with it, straight from App.svelte, so nothing about running a year passes through here.
       The two banners below stayed, and inherited the `live` guard the button used to give them by
       standing in front of them: without an engine there is no button, and these are then the only
       things that can say what the column is waiting for. -->
  {#if !live}
    {#if busy}
      <div class="rc-band rc-band--busy" role="status" aria-live="polite">
        <span class="rc-spinner" aria-hidden="true"></span>
        <span>{tf('results.banner.simulating', { status: t('results.header.recomputing') })}</span>
      </div>
    {:else if !isFullYear}
      <div class="rc-band">
        <span class="rc-band__mark" aria-hidden="true">{@html icon('play', 18)}</span>
        <span>{t('results.banner.clickToRun')} <span class="rc-band__note">{t('results.banner.clickToRunNote')}</span></span>
      </div>
    {/if}
  {/if}

  <!-- #213 — the ONLY place the outdated-results design touches this column. What StaleChrome draws
       around it lives in components/output/stale/; this column passes the count on and does not know what
       the result looks like. The Calculate bar of #160 counts the same number, at the top of the screen. -->
  <StaleChrome count={unrun} {busy}>
  <div class="rc-result" class:opacity-60={busy}>
    {#if chartDef}
      <header class="rc-head">
        <span class="rc-headmark" aria-hidden="true">{@html icon(chartOptions(sel.mode, scopeDead).find((chartOpt) => chartOpt.id === sel.chart)?.icon ?? 'totals', 22)}</span>
        <span class="rc-heads">
          <h2 class="rc-title">{t(chartDef.labelKey)}</h2>
          <!-- THE SUB-LINE IS THE SENTENCE NOW (issue #154). Everything the "Toont: …" band under the bar
               used to say, minus the two words that only named the band. `data-preview` is what is left of
               "Voorbeeld:": a hovered option is shown here in the accent, italic, before it is committed. -->
          <span class="rc-sub" bind:this={sentEl}
                style={`font-size:${SENT_STEPS[Math.min(sentStep, SENT_STEPS.length - 1)].px}px`}
                data-preview={previewing ? 'yes' : 'no'} title={sentTitle} aria-label={sentTitle}>
            {#each sentToks as tok, i (i)}
              {#if tok.sep}<span class="rc-sub__sep">{tok.sep}</span>{/if}<span class="rc-tok">{tok.text}</span>
            {/each}.
          </span>
        </span>
      </header>

      <!-- THE READING TOOLS, ON THE FIRST GRAPH'S OWN TITLE LINE.
           They act on the graphs, so they belong against the graphs and not off the right of the chart
           title — but a band of their own was a band of mostly nothing. The heading of the top panel is a
           full-width flex row with its name on the left, and taking the unit off its right end (it was the
           second `kW` on that picture) left exactly the gap they needed. So the tools are lifted out of the
           flow into that gap: `.rc-canvas` below is the frame they are pinned to.

           Only when the body OPENS with a panel is there a title line to sit on. Behind an empty state or
           the per-connection split switch there is none, and the CSS says so in one `:has()` rather than
           this file guessing at what each chart renders first — get it wrong there and a lone ⓘ button
           lands on top of an empty-state heading. -->
      <div class="rc-canvas">
      {#if hasTools}
        <div class="rc-tools" data-testid="rc-tools">
          {#if hasPointerTools}
            <span class="rc-modes" role="group" aria-label={t('rc.tool.group')}>
              <button type="button" class="rc-mode" aria-pressed={pointerMode === 'read'}
                      title={t('rc.tool.read')} aria-label={t('rc.tool.read')}
                      onclick={() => (pointerMode = 'read')}>{@html icon('read', 15)}</button>
              <button type="button" class="rc-mode" aria-pressed={pointerMode === 'zoom'}
                      title={t('rc.tool.zoom')} aria-label={t('rc.tool.zoom')}
                      onclick={() => (pointerMode = 'zoom')}>{@html icon('zoom', 15)}</button>
              <button type="button" class="rc-mode" aria-pressed={pointerMode === 'pan'}
                      title={t('rc.tool.pan')} aria-label={t('rc.tool.pan')}
                      onclick={() => (pointerMode = 'pan')}>{@html icon('pan', 15)}</button>
            </span>
          {/if}
          <!-- One shared y-axis for the consumption/production pair. Belongs here rather than above the
               panels: it's a view setting, like read/zoom/pan next to it, not something about the data.
               `aria-pressed` carries the state, same as the three mouse-mode buttons. -->
          {#if canLockY}
            <button type="button" class="rc-tool" data-testid="prof-ylock-toggle" aria-pressed={yLock}
                    title={t('rc.tool.ylock')} aria-label={t('rc.tool.ylock')}
                    onclick={() => (yLock = !yLock)}>{@html icon('ylock', 15)}</button>
          {/if}
          {#if csvAction}
            <button type="button" class="rc-tool" title={csvAction.title} aria-label={csvAction.title} onclick={csvAction.run}>{@html icon('export', 15)}</button>
          {/if}
          {#if chartInfo}<InfoPopover title={t(chartDef.titleKey)} info={chartInfo} />{/if}
        </div>
      {/if}

      <div class="rc-body" bind:this={resBodyEl}>
        {#if !chartDef.available}
          <div class="rc-empty" data-testid="chart-blocked">
            <p class="rc-empty__title">{t(chartDef.titleKey)} — {t('results.blocked.title')}</p>
            <p class="rc-empty__note">{t(chartDef.noteKey)}</p>
          </div>
        {:else if sel.chart === 'profielen'}
          {#if !profHasSeries}
            <div class="rc-empty" data-testid="prof-carrier-gap">
              <p class="rc-empty__title">{tf('rc.prof.noCarrierSeries', { carrier: cellValue('carrier') })}</p>
              <p class="rc-empty__note">{t('rc.prof.noCarrierSeriesNote')}</p>
            </div>
          {:else if profYearGap}
            <div class="rc-empty" data-testid="prof-year-gap">
              <p class="rc-empty__title">{t('rc.prof.noYearSeries')}</p>
              <p class="rc-empty__note">{t('rc.prof.noYearSeriesNote')}</p>
            </div>
          {:else}
          {#if profPage === 'consprod'}
            <!-- The split switch sits between the chart's own title and the first panel heading, so it reads
                 as belonging to BOTH week charts below it rather than to either one. Only drawn when the
                 selection has members to split (canSplitGc). -->
            {#if canSplitGc}
              <label class="rc-split" data-testid="prof-split-toggle">
                <input type="checkbox" bind:checked={splitByGc} />
                <span class="rc-split__txt">
                  <span class="rc-split__lbl">{t('rc.prof.split.toggle')}</span>
                  <span class="rc-split__hint">{t('rc.prof.split.hint')}</span>
                </span>
              </label>
              {#if splitOn && profMembers.length > 10}
                <p class="rc-split__note">{t('rc.prof.split.repeatNote')}</p>
              {/if}
            {/if}
            <!-- The year-resolution note stood here, between the reading tools and the first picture, and is
                 off the screen on request. What it said is not gone from the app: `yearZoomable` still
                 governs whether the pointer tools are offered at all, so a run the engine kept no
                 quarter-hour profile for shows no zoom to reach for rather than a zoom that does nothing. -->
            {#if panelHas('dem')}
            <div class="rc-panelblock">
              <p class="rc-panel__h">{t('common.consumption')}</p>
              <!-- ONE TIME BAR FOR THE PAIR. On the year profile this panel is the FOLLOWER (`bar: false`,
                   charts.ts yearFlowsOption): no slider under it, and its axis is whatever the supply panel's
                   bar below is showing. Two bars used to sit here, one per panel, and each moved only its own
                   stack — so the two halves of one year could be read against each other while showing
                   different stretches of it.
                   Dragging is allowed here too: a drag writes to the shared `xWindow`, and ChartPanel uses
                   that to also set the time bar of the leader below — otherwise it would keep showing the
                   whole year while this half is zoomed in. The bar reports that window back as `chartRange`,
                   which is what sets this follower's axis. One window, whether you drag above or below. -->
              <ChartPanel build={() => profPair?.dem} height={chartH('dem')} label={`${t('common.consumption')} ${windowWord}`} {pointerMode} zoomable={hasPointerTools} {xWindow} hidden={hiddenSeries} onwindow={(win) => (xWindow = win)} />
              <ChartLegend rows={legendGroups.dem ?? []} {hiddenSeries} ontoggle={toggleSeries} />
            </div>
            {/if}
            {#if panelHas('sol')}
            <div class="rc-panelblock">
              <p class="rc-panel__h">{t('common.production')}</p>
              <!-- The bar this pair shares lives here, under the lower of the two panels, and drives both. -->
              <ChartPanel build={() => profPair?.sol} height={chartH('sol')} label={`${t('common.production')} ${windowWord}`} {pointerMode} zoomable={hasPointerTools} {xWindow} hidden={hiddenSeries} onwindow={(win) => (xWindow = win)}
                          onrange={profYearPanels ? (range) => (chartRange = range) : undefined} />
              <ChartLegend rows={legendGroups.sol ?? []} {hiddenSeries} ontoggle={toggleSeries} />
            </div>
            {/if}
          {/if}
          {#if profPage === 'imexp' && panelHas('net')}
            <div class="rc-panelblock">
              <p class="rc-panel__h">{t('results.prof.carrier.net')}</p>
              {#if profPage === 'imexp' && sel.period === 'jaar'}
                <ChartPanel build={() => yearBalanceOption(data, data.netLoad, chartRange)} height={chartH('net')} label={`${t('results.prof.carrier.net')} ${windowWord}`} {pointerMode} zoomable={hasPointerTools} {xWindow} hidden={hiddenSeries} onwindow={(win) => (xWindow = win)} onrange={(range) => (chartRange = range)} />
              {:else if winSel}
                <ChartPanel build={() => windowBalanceOption(bal, timeStep, winSel.from, winSel.samples, data.netLoad, xWindow)} height={chartH('net')} label={`${t('results.prof.carrier.net')} ${windowWord}`} {pointerMode} zoomable={hasPointerTools} {xWindow} hidden={hiddenSeries} onwindow={(win) => (xWindow = win)} />
              {/if}
              <ChartLegend rows={legendGroups.net ?? []} {hiddenSeries} ontoggle={toggleSeries} />
            </div>
          {/if}
          {/if}
        {:else if sel.chart === 'aansluitingen'}
          {#if sel.view === 'apparaten' && !hasAssetFlows(data.assetFlows)}
            <div class="rc-empty">
              <p class="rc-empty__title">{t('results.apparaten.emptyTitle')}</p>
              <p class="rc-empty__note">{t('results.apparaten.emptyNote')}</p>
            </div>
          {:else}
            <div class="rc-tbars">
              {#each totSpecs as barSpec (barSpec.title)}
                <div class="rc-tbar">
                  <div class="rc-tbar__top">
                    <span class="rc-tbar__name">{barSpec.title}</span>
                    <span class="rc-tbar__tot">{barSpec.total_MWh / totU.div < 10 ? fmt2f(barSpec.total_MWh / totU.div) : fmt1(barSpec.total_MWh / totU.div)} {totU.unit}</span>
                  </div>
                  <div class="rc-tbar__track" role="img" aria-label={`${barSpec.title}: ${barSpec.parts.map((part) => `${part.label} ${fmtMWh(part.mwh)} MWh`).join(', ')}`}>
                    {#each barSpec.parts as part (part.label)}
                      <span class="rc-seg" style={`width:${((part.mwh / totMax) * 100).toFixed(3)}%;background:var(${part.colorVar})`} title={`${part.label} — ${fmtMWh(part.mwh)} MWh`} aria-hidden="true"></span>
                    {/each}
                  </div>
                  <div class="rc-tbar__leg">
                    {#each barSpec.parts as part (part.label)}
                      <div class="rc-lrow">
                        <span class="rc-mark" style={`background:var(${part.colorVar})`} aria-hidden="true"></span>
                        <span class="rc-lname">{part.label}</span>
                        <span class="rc-lval">{fmtMWh(part.mwh)} MWh</span>
                        <span class="rc-lshare">{fmt1(part.shareOfBar)} %</span>
                      </div>
                    {/each}
                  </div>
                </div>
              {/each}
              {#if totWindowStats}
                <p class="rc-note">{tf('rc.tot.windowNote', { what: windowWord, hours: fmtMWh(totWindowStats.hours) })}</p>
              {/if}
            </div>
          {/if}
        {:else if sel.chart === 'netbelasting'}
          {#if sel.view === 'heatmap'}
            <div class="rc-scale">
              <SegmentedControl
                size="sm"
                ariaLabel={t('common.scale')}
                value={heatScale}
                onselect={(value) => (heatScale = value as HeatScaleId)}
                options={HEAT_SCALES.map((scale) => ({ value: scale.id, label: t(scale.labelKey) }))} />
            </div>
            <NetloadHeatmap
              series_kW={data.yearBalance_kW}
              timeStep_h={timeStep}
              netLoad={data.netLoad}
              scale={heatScale}
              scopeLabel={t('results.net.wholeArea')}
              height={chartH('heatmap')} />
          {:else}
            <ChartPanel build={() => netLoadOption(data.netLoad, gridMode, hiddenSeries)} height={chartH('grid')} label={`${t('results.chartTitle.netbelasting')} ${windowWord}`} hidden={hiddenSeries} />
            <ChartLegend rows={legendGroups.grid ?? []} {hiddenSeries} ontoggle={toggleSeries} />
          {/if}
        {:else if sel.chart === 'sankey'}
          <ChartPanel build={() => sankeyOption(data.sankey)} height={chartH('flow')} label={t('results.chartTitle.sankey')} />
          <ChartLegend rows={legendGroups.flow ?? []} {hiddenSeries} ontoggle={toggleSeries} />
        {:else if sel.chart === 'batteries'}
          {#if !data.batteries || !((data.batteries.capacity_MWh ?? 0) > 0)}
            <div class="rc-empty">
              <p class="rc-empty__title">{t('results.bat.emptyTitle')}</p>
              <p class="rc-empty__note">{t('results.bat.emptyNote')}</p>
            </div>
          {:else}
            <ChartPanel build={() => batterySocOption(data.batteries, batMode)} height={chartH('batteries')} label={`${t('chart.batteries.soc')} ${windowWord}`} />
            {#if batMode !== 'jaar'}
              <p class="rc-note">{t('results.bat.weekLoadCaption')}</p>
              <ChartPanel build={() => batteryWeekLoadOption(batMode === 'zomer' ? data.batteries?.summerWeek : data.batteries?.winterWeek, data.netLoad)} height={chartH('batteries')} label={`${t('asset.storageElectric')} ${windowWord}`} />
            {/if}
          {/if}
        {:else if sel.chart === 'balans'}
          {#if sel.view === 'maand'}
            <ChartPanel build={() => monthlyBalanceOption(data.yearBalance_kW, timeStep)} height={chartH('balans')} label={t('chart.name.monthBalance')} />
          {:else}
            <ChartPanel build={() => yearBalanceOption(data, data.netLoad)} height={chartH('balans')} label={t('chart.name.yearBalance')} />
          {/if}
        {:else if sel.chart === 'apparaten'}
          {#if !hasAssetFlows(data.assetFlows)}
            <div class="rc-empty">
              <p class="rc-empty__title">{t('results.apparaten.emptyTitle')}</p>
              <p class="rc-empty__note">{t('results.apparaten.emptyNote')}</p>
            </div>
          {:else}
            <ChartPanel build={() => assetFlowsOption(data.assetFlows)} height={chartH('apparaten')} label={t('results.chartTitle.apparaten')} />
          {/if}
        {:else if sel.chart === 'gto'}
          {#if !data.gto}
            <p class="rc-empty__note">{t('results.gto.empty')}</p>
          {:else}
            <ChartPanel build={() => gtoOption(data.gto)} height={chartH('gto')} label="GTO" />
          {/if}
        {:else if sel.chart === 'gelijktijdigheid'}
          {#if !data.gelijktijdigheid}
            <p class="rc-empty__note">{t('results.gelijk.empty')}</p>
          {:else}
            <ChartPanel build={() => gelijktijdigheidOption(data.gelijktijdigheid)} height={chartH('gelijktijdigheid')} label={t('results.chartTitle.gelijktijdigheid')} />
            <p class="rc-note">{t('results.gelijk.note')} {#if data.gelijktijdigheid.batteryPresent}{t('results.gelijk.battery')}{/if}</p>
          {/if}
        {:else if sel.chart === 'co2'}
          {#if co2Carriers.length === 0}
            <p class="rc-empty__note">{t('results.co2.emptyTitle')}</p>
          {:else if co2Effective === 'Totaal' && sel.view === 'verdeling'}
            <p class="rc-note">{t('results.co2.pieCaption')}</p>
            <ChartPanel build={() => co2PieOption(data.co2)} height={chartH('co2')} label={`${t('results.chartTitle.co2')} ${t('common.allCarriers')}`} />
          {:else if isFullYear}
            <p class="rc-note">{tf('results.co2.monthlyCaption', { suffix: co2Effective === 'Totaal' ? t('results.co2.allCarriersSuffix') : '' })}</p>
            <ChartPanel build={() => co2MonthlyOption(data.co2, co2Effective)} height={chartH('co2')} label={`${t('results.chartTitle.co2')} ${co2Effective}`} />
          {/if}
        {:else if sel.chart === 'energyCosts'}
          {#if !data.costs?.energy || ecCarriers.length === 0}
            <p class="rc-empty__note">{t('results.costs.noCarrierData')}</p>
          {:else if isFullYear}
            <p class="rc-note">{t('results.costs.monthlyCaption')}</p>
            <ChartPanel build={() => energyCostsOption(data.costs?.energy, ecEffective)} height={chartH('energyCosts')} label={`${t('results.chartTitle.energyCosts')} ${ecEffective}`} />
          {/if}
        {:else if sel.chart === 'capexOpex'}
          {#if !data.costs?.capexOpex || capexServed.length === 0}
            <p class="rc-empty__note">{t('results.costs.noAssetData')}</p>
          {:else}
            <button type="button" class="rc-cfg" aria-expanded={capexConfigOpen} onclick={() => (capexConfigOpen = !capexConfigOpen)}>
              {t('results.capex.configure')}
            </button>
            {#if assetTypes.length < capexServed.length}
              <p class="rc-note" data-testid="capex-filter-note">
                {tf('results.capex.filterNote', {
                  on: assetTypes.length, total: capexServed.length, off: capexServed.length - assetTypes.length,
                  verb: t(assetTypes.length === 1 ? 'results.capex.verbCounts' : 'results.capex.verbCountsPlural'),
                  verb2: t(capexServed.length - assetTypes.length === 1 ? 'results.capex.verbStands' : 'results.capex.verbStandsPlural'),
                })}
              </p>
            {/if}
            <CapexConfigModal
              open={capexConfigOpen}
              assets={data.costs?.capexOpex?.assets}
              included={capexIncluded}
              scopeLabel={t('results.net.wholeArea')}
              idPrefix="capexcfg-main"
              onchange={(next) => (capexIncluded = next)}
              onclose={() => (capexConfigOpen = false)} />
            <div class="rc-scale">
              <SegmentedControl
                layout="wrap"
                size="sm"
                ariaLabel={t('results.capex.assetGroup')}
                value={assetEffective}
                onselect={(value) => (assetSel = value as string)}
                options={[...assetTypes, 'Totaal'].map((opt) => ({ value: opt, label: opt === 'Totaal' ? t('common.total') : assetName(opt) }))} />
            </div>
          {/if}
        {:else if sel.chart === 'connectionCosts' || sel.chart === 'totalCosts'}
          {#if data.costs?.tariffsAvailable !== true}
            <div class="rc-empty">
              <p class="rc-empty__title">{t('results.conn.noTariffsTitle')}</p>
              <p class="rc-empty__note">{t('results.conn.noTariffsNote')}</p>
            </div>
          <!-- The gate is the PAYLOAD's scope, not `highlightId`: that prop is the map's highlight and can
               move independently of what this column is describing (a building total clears it while the
               column still holds a connection's numbers). Reading the payload keeps the two from disagreeing. -->
          {:else if scopeKind !== 'gc'}
            <div class="rc-empty">
              <p class="rc-empty__title">{t('results.conn.needGcTitle')}</p>
              <p class="rc-empty__note">{tf('results.conn.needGcNote', { what: t(sel.chart === 'totalCosts' ? 'results.conn.whatTotal' : 'results.conn.whatConnection') })}</p>
            </div>
          {:else if !gcCosts || (sel.chart === 'connectionCosts' ? !gcCosts.connection : !gcCosts.total)}
            <p class="rc-empty__note">{tf('results.conn.noResults', { id: scopeId })}</p>
          {:else if sel.chart === 'connectionCosts'}
            <p class="rc-note">{t('results.conn.gcLabel')} <span class="rc-strong">{scopeId}</span></p>
            {#if isFullYear}
              <ChartPanel build={() => connectionCostsOption(gcCosts?.connection)} height={chartH('connectionCosts')} label={`${t('results.chartTitle.connectionCosts')} ${scopeId}`} />
            {/if}
          {:else}
            <p class="rc-note">{t('results.conn.gcLabel')} <span class="rc-strong">{scopeId}</span></p>
            <ChartPanel build={() => totalCostsOption(gcCosts?.total)} height={chartH('totalCosts')} label={`${t('common.totalCosts')} ${scopeId}`} />
          {/if}
        {/if}

        {#if sel.chart === 'netbelasting' && sel.view === 'duurkromme' && (capDel != null || capFeed != null)}
          <p class="rc-note">{t('rc.grid.limitNote')}</p>
        {/if}

        {#if kfRows.length > 0}
          <div class="rc-kf" data-testid="rc-kf">
            <h3 class="rc-kf__h">{t('rc.kf.title')}{#if kfWindowWord}&nbsp;<span>{kfWindowWord}</span>{/if}</h3>
            {#each kfRows as row (row.label)}
              <div class="rc-kf__row">
                <span class="rc-kf__label">{row.label}</span>
                <span class="rc-kf__val">{row.value}{#if row.unit}<span class="rc-kf__unit">{row.unit}</span>{/if}</span>
                {#if row.delta}<span class="rc-kf__delta">{row.delta}</span>{/if}
              </div>
            {/each}
          </div>
        {/if}
      </div>
      </div><!-- .rc-canvas — deliberately not re-indenting the body it wraps, so adding the frame stayed a
                    two-line change instead of a 300-line reflow of everything inside it. -->
    {/if}
  </div>
  </StaleChrome>
</div>

<style>
  .rc {
    display: flex;
    flex-direction: column;
    font-family: var(--lux-font-body);
    color: var(--lux-text);
  }
  .rc button { font: inherit; cursor: pointer; background: none; border: 0; padding: 0; color: inherit; }

  /* ---- the header card: bar + panel + sentence, welded into the slab top --------------------------------- */
  .rc-top {
    background: var(--lux-surface);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md) var(--lux-radius-md) 0 0;
    overflow: hidden;
  }
  .rc-bar {
    display: grid;
    grid-auto-flow: column;
    grid-auto-columns: 1fr;
    border-bottom: 1px solid var(--lux-border);
  }
  .rc-cell {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 2px;
    min-height: 48px;
    min-width: 0;
    padding: 5px 1px 3px;
    border-bottom: 4px solid transparent;
    color: var(--lux-text-muted);
    transition: background var(--lux-transition), color var(--lux-transition);
  }
  .rc-cell:not(:last-child) { border-right: 1px solid var(--lux-border); }
  .rc-cell:hover { background: var(--lux-surface-2); color: var(--lux-text); }
  .rc-cell.is-open { color: var(--lux-accent); border-bottom-color: var(--lux-accent); }
  .rc-cell.is-open .rc-cell__word { font-weight: 800; }
  .rc-cell--search.is-open { background: var(--lux-accent-subtle); }
  .rc-cell[data-how='locked'] {
    cursor: not-allowed;
    color: var(--lux-text-faint);
    border-bottom-style: dashed;
    border-bottom-color: var(--lux-border-strong);
  }
  .rc-cell[data-how='locked']:hover { background: none; color: var(--lux-text-faint); }
  .rc-cell[data-how='off'] { cursor: not-allowed; color: var(--lux-text-faint); opacity: 0.72; }
  .rc-cell[data-how='off']:hover { background: none; color: var(--lux-text-faint); }
  .rc-cell[data-how='off'] .rc-cell__ic { width: 20px; height: 20px; }
  .rc-cell__ic { display: inline-flex; }
  .rc-cell__word {
    font-size: var(--lux-text-xs);
    font-weight: 600;
    line-height: 1.15;
    max-width: 100%;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .rc-cell:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: -3px; }

  /* ---- the option panel, opened in the flow --------------------------------------------------------------- */
  .rc-panelbox { padding: 10px; border-bottom: 1px solid var(--lux-border); }
  .rc-pane__h {
    margin: 0 0 8px;
    font: 700 var(--lux-text-xs)/1 var(--lux-font-body);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--lux-text-faint);
  }
  .rc-opts { display: flex; flex-wrap: wrap; gap: 4px; }
  .rc-opt {
    flex: 1 1 74px;
    min-width: 74px;
    max-width: 130px;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 3px;
    padding: 7px 4px;
    border-radius: var(--lux-radius-sm);
    color: var(--lux-text-muted);
    transition: background var(--lux-transition), color var(--lux-transition);
  }
  .rc-opt--wide { flex: 1 1 92px; min-width: 92px; max-width: none; }
  .rc-opt:hover { background: var(--lux-surface-2); color: var(--lux-text); }
  .rc-opt[aria-selected='true'] { background: var(--lux-accent-subtle); color: var(--lux-accent); }
  .rc-opt[aria-selected='true'] .rc-opt__w { font-weight: 800; }
  .rc-opt:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 1px; }
  .rc-opt__ic { display: inline-flex; }
  .rc-opt__w {
    display: inline-flex;
    align-items: baseline;
    justify-content: center;
    flex-wrap: wrap;
    gap: 3px;
    font-size: var(--lux-text-xs);
    line-height: 1.2;
    max-width: 100%;
    text-align: center;
    white-space: normal;
    overflow-wrap: anywhere;
  }
  .rc-opt__check { display: inline-flex; flex: none; align-self: center; }
  .rc-opt[data-off='yes'] { opacity: 0.45; cursor: not-allowed; }
  .rc-opt[data-off='yes']:hover { background: var(--lux-surface-2); color: inherit; }
  .rc-opt[data-off='yes'] .rc-opt__w { text-decoration: line-through; }
  .rc-pane__sub {
    margin: 10px 0 4px;
    font: 700 var(--lux-text-xs)/1 var(--lux-font-body);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--lux-text-faint);
  }
  .rc-pane__sub--overflow { flex-basis: 100%; border-top: 1px dashed var(--lux-border-strong); padding-top: 6px; }
  /* The Weergave section of the Chart panel. A solid rule rather than the overflow row's dashed one: that
     one marks charts the six-slot rule pushed out, this one starts a second question. */
  .rc-pane__sub--views { border-top: 1px solid var(--lux-border); padding-top: 8px; }

  /* ---- the search pane -------------------------------------------------------------------------------------- */
  .rc-field {
    display: flex;
    align-items: center;
    gap: 7px;
    padding: 4px 0;
    color: var(--lux-text-faint);
  }
  .rc-field:focus-within { box-shadow: inset 0 -2px 0 var(--lux-accent); }
  .rc-input {
    flex: 1;
    min-width: 0;
    min-height: 24px;
    border: 0;
    background: none;
    color: var(--lux-text);
    font: 400 var(--lux-text-sm)/1.4 var(--lux-font-body);
  }
  .rc-input::placeholder { color: var(--lux-text-faint); }
  .rc-input:focus-visible { outline: none; }
  .rc-slist {
    max-height: 208px;
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: 1px;
    scrollbar-width: thin;
  }
  .rc-srow {
    display: grid;
    grid-template-columns: 18px 1fr auto 14px;
    align-items: center;
    gap: 8px;
    min-height: 30px;
    padding: 4px 8px;
    border-radius: var(--lux-radius-sm);
    font-size: var(--lux-text-sm);
    color: var(--lux-text);
    cursor: pointer;
    box-shadow: inset 3px 0 0 transparent;
  }
  .rc-srow[data-hi='yes'] { background: var(--lux-surface-2); box-shadow: inset 3px 0 0 var(--lux-accent); }
  .rc-srow[data-committed='yes'][data-hi='yes'] { background: var(--lux-accent-subtle); }
  .rc-srow__ic { display: inline-flex; justify-content: center; color: var(--lux-text-muted); }
  .rc-srow__name { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .rc-srow__type { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  .rc-srow__check { display: inline-flex; color: var(--lux-accent); }
  .rc-snone { margin: 4px 0; font-size: var(--lux-text-xs); color: var(--lux-text-faint); }

  /* ---- the sentence, which is the chart's sub-line: see `.rc-sub` in the result card ----------------------- */

  /* `.rc-calc` stood here — the full-width slab that ran the engine. It is the Pill under the header
     now; its styling went with it to components/calcbar/CalcBarPill.svelte. */

  /* ---- the banners, welded into the slab ---------------------------------------------------------------------- */
  .rc-band {
    display: flex;
    align-items: center;
    gap: var(--lux-space-3);
    min-height: 36px;
    padding: 8px 12px;
    background: var(--lux-cta-bg);
    border: 1px solid var(--lux-border);
    border-top: 0;
    color: var(--lux-brand-black);
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-sm);
    line-height: 1.35;
  }
  .rc-band__mark { flex: none; display: inline-flex; }
  .rc-band__note { display: block; margin-top: 2px; font-size: var(--lux-text-xs); opacity: 0.75; }
  .rc-band--busy { justify-content: center; }
  /* The scope band reads as a statement about the column, not a call to action, so it drops the CTA fill and
     sits on the panel's own surface. The way back is the only interactive thing in it. */
  .rc-band--scope {
    background: var(--lux-surface-2);
    color: var(--lux-text);
    gap: var(--lux-space-2);
  }
  .rc-scope__what { flex: 1 1 auto; min-width: 0; }
  .rc-scope__back {
    flex: none;
    background: none;
    border: 0;
    padding: 2px 4px;
    margin: -2px -4px;
    border-radius: var(--lux-radius-sm);
    color: var(--lux-accent);
    font: inherit;
    text-decoration: underline;
    text-underline-offset: 2px;
    cursor: pointer;
  }
  .rc-scope__back:hover { color: var(--lux-accent-strong); }
  .rc-scope__back:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .rc-spinner {
    flex: none;
    width: 16px; height: 16px;
    border: 2px solid var(--lux-border-strong);
    border-top-color: var(--lux-accent-fill);
    border-radius: var(--lux-radius-full);
    animation: rc-spin 900ms linear infinite;
  }
  @keyframes rc-spin { to { transform: rotate(360deg); } }
  @media (prefers-reduced-motion: reduce) { .rc-spinner { animation-duration: 0.01ms; } }

  /* ---- the result surface: last row of the slab ---------------------------------------------------------------- */
  .rc-result {
    background: var(--lux-surface);
    border: 1px solid var(--lux-border);
    border-top: 0;
    border-radius: 0 0 var(--lux-radius-md) var(--lux-radius-md);
    padding: 10px 12px;
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .rc-head { display: flex; align-items: flex-start; gap: 9px; }
  .rc-headmark {
    flex: none;
    display: inline-flex;
    background: var(--lux-accent-subtle);
    color: var(--lux-accent);
    border-radius: var(--lux-radius-sm);
    padding: 5px;
  }
  .rc-heads { display: flex; flex-direction: column; gap: 1px; min-width: 0; }
  .rc-title {
    margin: 0;
    font: 400 var(--lux-text-lg)/1.1 var(--lux-font-display);
    text-transform: uppercase;
    letter-spacing: 0.05em;
    color: var(--lux-accent);
  }
  /* The sub-line carries the whole "what you are looking at" sentence, so it has to wrap and be measured
     — the inline font-size on the element is the shrink ladder's own doing. */
  .rc-sub {
    display: block;
    min-width: 0;
    line-height: 1.45;
    color: var(--lux-text-muted);
    white-space: normal;
    overflow: hidden;
  }
  .rc-sub[data-preview='yes'] { color: var(--lux-accent); font-style: italic; }
  .rc-sub__sep { color: var(--lux-text-faint); }
  .rc-sub[data-preview='yes'] .rc-sub__sep { color: inherit; }
  .rc-tok { white-space: nowrap; }
  /* The reading tools, right-aligned. This is where they sit when there is no graph title to sit on —
     behind an empty state, say; `.rc-canvas` below lifts them onto that line whenever there is one. */
  .rc-tools { display: flex; align-items: center; justify-content: flex-end; gap: 4px; margin-top: -4px; }
  /* `.rc .rc-tool`, not a bare `.rc-tool`: the column-wide button reset (`.rc button { … border: 0 }`)
     has higher specificity than an unscoped `.rc-tool` and would otherwise win, leaving this border
     unrendered. Including the parent gives this rule the specificity it needs to win instead. */
  .rc .rc-tool {
    display: inline-grid;
    place-items: center;
    width: 24px;
    height: 24px;
    border: 1px solid var(--lux-border-strong);
    border-radius: var(--lux-radius-sm);
    color: var(--lux-text-muted);
  }
  .rc .rc-tool:hover { color: var(--lux-accent); border-color: var(--lux-accent-border); }
  /* A rc-tool that can be toggled on (the y-axis lock) carries the same three cues as the mode buttons
     next to it: fill, ink and an underline — so the state never rides on hue alone. */
  .rc .rc-tool[aria-pressed='true'] {
    background: var(--lux-accent-subtle);
    color: var(--lux-accent);
    border-color: var(--lux-accent-border);
    box-shadow: inset 0 -2px 0 var(--lux-accent);
  }
  .rc-modes { display: inline-flex; border: 1px solid var(--lux-border-strong); border-radius: var(--lux-radius-sm); overflow: hidden; }
  .rc-mode { display: inline-grid; place-items: center; width: 26px; height: 24px; color: var(--lux-text-muted); }
  .rc-mode:not(:last-child) { border-right: 1px solid var(--lux-border); }
  .rc-mode:hover { color: var(--lux-accent); background: var(--lux-surface-2); }
  /* the tool in force: fill + ink + an underline, so it does not ride on hue alone */
  .rc-mode[aria-pressed='true'] { background: var(--lux-accent-subtle); color: var(--lux-accent); box-shadow: inset 0 -2px 0 var(--lux-accent); }

  /* The frame the reading tools are pinned to: everything below the chart title, tools and graphs together. */
  .rc-canvas { position: relative; display: flex; flex-direction: column; gap: 10px; min-width: 0; }
  /* ONE CONDITION, ASKED OF THE DOM ITSELF: does the body open with a panel? Only then is there a title line
     for the tools to ride on, and only then are they lifted out of the flow onto it. Behind an empty state or
     the split switch the `:has()` does not match, the tools keep their own row above, and nothing lands on
     top of a heading that was never meant to share its line. */
  .rc-canvas:has(> .rc-body > .rc-panelblock:first-child) > .rc-tools {
    position: absolute;
    top: 0;
    right: 0;
    margin-top: 0;
    z-index: 1;
  }
  /* …and the line it rides on is given the tools' own height, so the buttons sit centred against the title
     instead of hanging over the top of the picture. */
  .rc-canvas:has(> .rc-body > .rc-panelblock:first-child) > .rc-body > .rc-panelblock:first-child > .rc-panel__h {
    min-height: 26px;
    align-items: center;
  }
  .rc-body { display: flex; flex-direction: column; gap: 10px; min-width: 0; }
  .rc-panelblock { position: relative; }
  /* The heading used to carry the unit on its right — `Verbruik … kW` — and the chart says `kW` itself, on
     its own y axis, where a unit belongs. Twice is once too many, so the right-hand one is gone; what is
     left of that side is where the reading tools now sit. */
  .rc-panel__h {
    display: flex;
    justify-content: space-between;
    margin: 0 0 1px;
    font: 700 var(--lux-text-xs)/1.2 var(--lux-font-body);
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: var(--lux-text-faint);
  }
  .rc-scale { display: flex; }
  /* `.rc-pages` stood here — the full-width strip that switched between Consumptie/Productie and
     Import/Export. Those two are Weergave options again, so the strip and everything that stretched it are
     gone with it. */
  .rc-strong { color: var(--lux-text); font-variant-numeric: tabular-nums; }

  /* ---- legends: two-up rows, marks in the colour of the thing they name ---------------------------------------- */
  /* The per-connection split switch. Sits above the first panel heading, indented to the same left edge as the
     chart bodies, so it reads as a control ON the two charts and not as a row of the panel chrome above it. */
  .rc-split { display: flex; align-items: flex-start; gap: 8px; padding: 2px 0 8px; cursor: pointer; }
  .rc-split input { margin: 2px 0 0; accent-color: var(--lux-accent-fill); flex: none; cursor: pointer; }
  .rc-split__txt { display: flex; flex-direction: column; gap: 1px; min-width: 0; }
  .rc-split__lbl { font-size: var(--lux-text-xs); color: var(--lux-text); }
  .rc-split__hint { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  .rc-split__note { margin: -4px 0 8px; font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  /* Used directly by the totals bars' own inline legend below (ChartLegend.svelte owns the per-chart
     legend styling — .rc-legend, the --btn/--off modifiers, the mark variants).
     `.rc .rc-lrow`, not a bare `.rc-lrow`: the same trap as `.rc-tool` above — the column-wide button
     reset (`.rc button { font: inherit; … }`) also resets font-size and would otherwise win over an
     unscoped `.rc-lrow` for a row that is a <button>. Including the parent gives this rule the
     specificity it needs to win instead, so every row lands on the same size. */
  .rc .rc-lrow { display: flex; align-items: baseline; gap: 6px; min-width: 0; padding: 1px 0; font-size: var(--lux-text-xs); }
  .rc-mark { display: inline-block; width: 10px; height: 10px; border-radius: 2px; flex: none; align-self: center; }
  .rc-lname { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--lux-text); }
  .rc-lval { margin-left: auto; font-variant-numeric: tabular-nums; color: var(--lux-text-muted); white-space: nowrap; }
  .rc-lshare { font-variant-numeric: tabular-nums; color: var(--lux-text-faint); min-width: 42px; text-align: right; }

  /* ---- Totals: two horizontal bars on one scale ----------------------------------------------------------------- */
  .rc-tbars { display: flex; flex-direction: column; gap: 14px; }
  .rc-tbar__top { display: flex; align-items: baseline; justify-content: space-between; gap: 8px; margin-bottom: 3px; }
  .rc-tbar__name {
    font: 700 var(--lux-text-xs)/1.2 var(--lux-font-body);
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: var(--lux-text-faint);
  }
  .rc-tbar__tot { font: 700 var(--lux-text-sm)/1.2 var(--lux-font-body); font-variant-numeric: tabular-nums; color: var(--lux-text); }
  .rc-tbar__track {
    position: relative;
    display: flex;
    height: 22px;
    border-radius: var(--lux-radius-sm);
    background: var(--lux-surface-2);
    background-image: repeating-linear-gradient(to right, transparent 0, transparent calc(20% - 1px), var(--lux-border) calc(20% - 1px), var(--lux-border) 20%);
    overflow: hidden;
  }
  .rc-seg { display: block; height: 100%; min-width: 1px; flex: none; }
  .rc-seg + .rc-seg { box-shadow: inset 1px 0 0 var(--lux-surface); }
  .rc-tbar__leg { margin-top: 4px; display: grid; grid-template-columns: 1fr 1fr; column-gap: 14px; }

  .rc-note { margin: 2px 0 0; font: 400 var(--lux-text-xs)/1.35 var(--lux-font-body); color: var(--lux-text-muted); }

  /* ---- key figures: thin rows, two-up --------------------------------------------------------------------------- */
  .rc-kf { display: grid; grid-template-columns: 1fr 1fr; column-gap: 14px; }
  .rc-kf__h {
    grid-column: 1 / -1;
    display: flex;
    gap: 8px;
    margin: 0 0 2px;
    font: 700 var(--lux-text-xs)/1.3 var(--lux-font-body);
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--lux-text-faint);
  }
  .rc-kf__h span { font-weight: 400; letter-spacing: 0; text-transform: none; }
  .rc-kf__row {
    display: flex;
    justify-content: space-between;
    align-items: baseline;
    gap: 10px;
    padding: 3px 0;
    border-bottom: 1px solid var(--lux-border);
    font-size: var(--lux-text-sm);
  }
  .rc-kf__row:nth-last-of-type(-n + 2) { border-bottom: 0; }
  .rc-kf__label { color: var(--lux-text-muted); min-width: 0; }
  .rc-kf__val { font-weight: 800; font-variant-numeric: tabular-nums; white-space: nowrap; color: var(--lux-text); }
  .rc-kf__unit { margin-left: 4px; font-weight: 400; font-size: var(--lux-text-xs); color: var(--lux-text-muted); }
  .rc-kf__delta { font-size: var(--lux-text-xs); color: var(--lux-accent); font-variant-numeric: tabular-nums; white-space: nowrap; }

  /* ---- states ------------------------------------------------------------------------------------------------ */
  .rc-empty {
    display: flex;
    flex-direction: column;
    gap: 4px;
    border: 1px dashed var(--lux-border-strong);
    border-radius: var(--lux-radius-md);
    padding: var(--lux-space-4);
  }
  .rc-empty__title { margin: 0; font-size: var(--lux-text-sm); color: var(--lux-text); }
  .rc-empty__note { margin: 0; font-size: var(--lux-text-xs); color: var(--lux-text-muted); }

  button.rc-cfg {
    display: block;
    width: 100%;
    padding: var(--lux-space-2) var(--lux-space-3);
    background: var(--lux-cta-bg);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-sm);
    color: var(--lux-brand-black);
    font: 600 var(--lux-text-xs)/1.3 var(--lux-font-body);
    text-align: left;
  }
  .rc-cfg:hover { border-color: var(--lux-accent-border); }
</style>