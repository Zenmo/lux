<script lang="ts">
  // The right-hand results area, reshaped after the UI-REMAKE's UI_Results header
  // (zero_results_UI@main_UI-remake — REMAKE_DELTA - results.md §1):
  //   up to 3 MODE buttons (Energie / Financieel / Duurzaamheid, add-order = Energy mandatory, the others
  //     only when their chart list is non-empty)
  //   + a fixed pool of 6 CHART-SLOT buttons that are re-labelled per mode (hard rule: max 6 charts per mode),
  // replacing the old category tab bar + scrolling stack of chart cards. Exactly ONE chart is shown at a time,
  // in a large canvas, with the KPI tiles above it behind one toggle button (smaakronde 1, Auke 26 juli: the
  // remake's always-on tile strip and the header sentence under the title are both gone).
  // Both button rows are built from lib/results.ts — registry-driven, never hardcoded markup (issue #5) — and
  // every label comes from lib/i18n/labels.ts. Charts the engine can already feed render live; the rest show an
  // honest "nog geen data" state (the AnyLogic gr_chartBlocker analogue).
  import { tick } from 'svelte'
  import Panel from './Panel.svelte'
  import KpiCard from './KpiCard.svelte'
  import ChartPanel from './ChartPanel.svelte'
  import NotBuiltYet from './NotBuiltYet.svelte'
  import InfoPopover from './InfoPopover.svelte'
  import LiveSimChart from './LiveSimChart.svelte'
  import LiveSimControls from './LiveSimControls.svelte'
  import SegmentedControl from './SegmentedControl.svelte'
  import CapexConfigModal from './CapexConfigModal.svelte'
  import NetloadHeatmap from './NetloadHeatmap.svelte'
  import RunNotices from './RunNotices.svelte'
  import type { Unhonoured } from '../queue'
  import { HEAT_SCALES, type HeatScaleId } from '../netloadHeatmap.js'
  import { defaultIncludedAssets, filterCapexOpex, includedAssetTypes, servedAssetKeys } from '../capexAssets'
  import { CHART_INFO } from '../chartInfo.js'
  import { rovingTabs } from '../tablist.js'
  import { t, tf, modeName, type LabelKey } from '../i18n/labels'
  import { langState } from '../i18n/lang.svelte'
  import { yearBalanceOption, weekOption, weekSeriesOption, sankeyOption, netLoadOption,
    carrierTotalsOption, carrierTotals,
    batterySocOption, batteryWeekLoadOption, batteryCapacityText,
    co2MonthlyOption, co2PieOption, co2TotalKg, ecName, assetName,
    energyCostsOption, energyCostsTotals, capexOpexKpis, connectionCostsOption, totalCostsOption,
    monthlyBalanceOption, monthlyBalanceBuckets, assetFlowsOption, hasAssetFlows,
    gtoOption, gelijktijdigheidOption, gtoSaving, monthsFull,
    // R1 — de periode-splitsingen van TOTALEN en de dag-resolutie van PROFIELEN
    electricityPeriodBuckets, periodSplitOption,
    dayOption, daySeriesOption, dayBalanceOption, peakWeekDayStartIndex,
    type TotalsPeriod, type PeriodBucket,
    type SankeyData, type NetLoadData, type NetLoadMode, type WeekSlice, type TotalsCarrier,
    type BatteriesData, type BatteryMode, type Co2Data, type CostsData, type AssetFlow,
    type GtoData, type GelijktijdigheidData } from '../charts.js'
  import { fmtMWh, fmt1, fmt1f, fmt2f, fmtPct, fmtEur } from '../format.js'
  import { getScope } from '../api.js'
  import { activeModes, loadedCharts, type ResultsMode, type ChartDef } from '../results'

  interface TimeParams { steps: number; timeStep_h: number; runEndTime_h: number }
  interface GridRow { id?: string; scope?: string; [k: string]: unknown }
  interface UiData {
    scenario: string
    kpis: Record<string, number | null | undefined>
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
    timeParameters: TimeParams
    engineVersion?: string
  }

  let { data, busy = false, highlightId = null, baseline = null, dataset = '', live = false,
        stale = false, pendingCount = 0, runError = null, notHonoured = [], refreshFailed = false,
        onrun = undefined, ondiscard = undefined, ondismisserror = undefined, onreload = undefined }:
    { data: UiData; busy?: boolean; highlightId?: string | null; baseline?: Record<string, number | null | undefined> | null;
      dataset?: string; live?: boolean
      // ── A-47: nothing recomputes by itself ────────────────────────────────────────────────────────────
      // App owns the queue of moved controls (see "NOTHING RECOMPUTES BY ITSELF" in App.svelte). This panel
      // gets four things from it: whether anything is queued, how many, whether the last run failed, and the
      // two buttons to empty the queue.
      /** the numbers below belong to the previous run; the controls no longer agree with them */
      stale?: boolean
      /** how many settings are waiting — the band says the number, the way the company screen does */
      pendingCount?: number
      /** the engine's own sentence after a FAILED run; the queue is still standing */
      runError?: string | null
      /** A-47: controls the last run's engine took a different value for than the one it was sent */
      notHonoured?: readonly Unhonoured[]
      /** A-47: the last run went through but the catalog re-read after it did not — the values are live and
          the controls may not be showing them */
      refreshFailed?: boolean
      /** run the queued batch: exactly one POST /values, one recompute */
      onrun?: () => void
      /** put every control back where the last run left it; no request */
      ondiscard?: () => void
      /** clear the failure line (the queue and both buttons stay) */
      ondismisserror?: () => void
      /** read the whole screen again from the engine — the one action that helps after a failed re-read */
      onreload?: () => void } = $props()

  /**
   * A-47 — the outputs are greyed whenever they may not match the controls: our own run is in flight
   * (`busy`, as before) or something is queued and has not been computed yet (`stale`, new). The dimming is
   * the THIRD cue, never the only one: the band says it in words and the "verouderd" tag stands above the
   * results. Colour/opacity alone never carries a meaning in this app.
   */
  const dimmed = $derived(busy || stale)

  // FOCUS IS NOT DROPPED (defect 9). Pressing the run button swaps it for the busy band, and the browser
  // parks focus on <body> — measured: `document.activeElement` became BODY for the whole ~11 s run. The
  // press is remembered and focus is put back when the run ends: on the button if it is still there (a run
  // that failed, or that was started with an empty queue), otherwise on the results region itself, so the
  // reader lands on the fresh numbers instead of at the top of the document.
  let runBtnEl = $state<HTMLButtonElement | null>(null)
  let resultsRegionEl = $state<HTMLDivElement | null>(null)
  let restoreFocus = false
  function startRun(): void { restoreFocus = true; onrun?.() }
  $effect(() => {
    if (busy || !restoreFocus) return
    restoreFocus = false
    tick().then(() => (runBtnEl ?? resultsRegionEl)?.focus())
  })

  // Verschil t.o.v. de Huidige-situatie-baseline (leeg bij Huidige zelf of ontbrekende baseline). ppMode = het
  // KPI is een fractie -> toon het verschil in procentpunten. Teken via +/−; verwaarloosbaar verschil = leeg.
  function deltaText(key: string, fmt: (n: number) => string, ppMode = false): string {
    if (!baseline || data.scenario === 'Huidige situatie') return ''
    const cur = k[key], base = baseline[key]
    if (cur == null || base == null) return ''
    const d = ppMode ? (cur - base) * 100 : cur - base
    if (Math.abs(d) < (ppMode ? 0.05 : 0.5)) return ''
    return (d > 0 ? '+' : '−') + fmt(Math.abs(d)) + (ppMode ? ' pp' : '')
  }

  // Kruislink vanaf de kaart: als een aangeklikte aansluiting in de (zichtbare) tabel staat, markeer + scroll ernaartoe.
  $effect(() => {
    const id = highlightId
    if (!id) return
    queueMicrotask(() => {
      const row = document.querySelector(`tr[data-gcid="${CSS.escape(id)}"]`)
      row?.scrollIntoView({ block: 'center', behavior: 'smooth' })
    })
  })

  // --- Remake header state (f_selectResultsUIMode / f_selectChart) ---------------------------------------
  // `mode` = the selected OL_ResultsUIMode; `slot` = which chart button is selected. Switching mode re-labels
  // the buttons from that mode's chart list and jumps back to slot 0 — the original's behavior.
  const modes = $derived(activeModes())
  let mode = $state<ResultsMode>('energy')
  let slot = $state(0)
  const slots = $derived<readonly ChartDef[]>(loadedCharts(mode))
  const chart = $derived<ChartDef | null>(slots[Math.min(slot, slots.length - 1)] ?? null)
  function selectMode(next: ResultsMode): void {
    mode = next
    slot = 0 // f_selectResultsUIMode ends with f_selectChart(0)
  }
  // Large graph area: the remake gives the selected chart the full canvas instead of a card in a stack.
  //   main  — one chart alone on the canvas.
  //   stack — a chart that is one half of a PAIR belonging together (zomer/winter, consumptie/productie).
  //           Was `split: 236`, the half height a pair needs when it stands in TWO COLUMNS. Two colleagues
  //           asked for those pairs at full width and Auke agreed ("zo breed mogelijk en onder elkaar"),
  //           so every pair is one column now and the height the second column used to pay for comes back.
  //           300 px is chosen on the ASPECT the chart actually ends up with, measured on the real track
  //           (narrow rail: 440 − 4 dock padding − 2 card border − 24 card padding = 410 px; wide rail
  //           600 px → 570 px): 410x300 = 1.37:1 and 570x300 = 1.90:1, so a week of 672 quarter-hours stays
  //           wider than it is tall on every window. A pair plus its two captions comes to ~640 px, which
  //           still lands inside the rail on a 900 px-tall window instead of forcing a scroll per chart.
  //   sub   — a chart that shares its box with a legend or a table underneath it.
  const H = { main: 380, stack: 300, sub: 200 } as const
  // ChartBalans jaar/maand-subview (het origineel toggelt gr_year <-> gr_monthlyTotals; f_setMonthlyCharts
  // aggregeert dezelfde jaar-balansreeks naar 12 maandbuckets). Maand alleen zinvol bij een volledige jaarrun.
  const BALANS_MODES = $derived([
    { id: 'jaar', label: t('results.balans.mode.year') },
    { id: 'maand', label: t('results.balans.mode.month') },
  ] as const)
  let balansMode = $state<'jaar' | 'maand'>('jaar')
  // --- Local bilingual strings, pending promotion into lib/i18n/labels.ts --------------------------------------
  // These three captions belong in the shared string table like every other text; they live here because that
  // table is edited by a separate step. `tl()` mirrors `t()` exactly: nl / en columns, and the `key` switch
  // position returns the row name, so a key-mode screenshot still announces which row a caption is.
  const LOCAL_TEXT = {
    'results.prof.carrier.allTotals': {
      nl: 'Jaartotalen per energiedrager. Alleen elektriciteit heeft een kwartierreeks in deze payload — gas, brandstof, warmte en waterstof komen binnen als jaartotalen, dus worden ze als totaal getoond in plaats van als een verzonnen verdeling over de week.',
      en: 'Year totals per energy carrier. Only electricity has a quarter-hour curve in this payload — gas, fuel, heat and hydrogen arrive as annual totals, so they are shown as totals rather than as a made-up split over the week.',
    },
    'results.tot.yearInsteadOfSplit': {
      nl: 'Jaartotalen van de gekozen drager. De periode-splitsing bestaat alleen voor elektriciteit: dat is de enige drager met een kwartierreeks in deze payload, en zonder tijdreeks is er geen eerlijke manier om een jaartotaal over de periodes te verdelen.',
      en: 'Year totals for the selected carrier. The period split exists for electricity only: it is the only carrier with a quarter-hour series in this payload, and without a time series there is no honest way to spread a year total over the periods.',
    },
    'results.tot.yearInsteadOfPartial': {
      nl: 'Jaartotalen. De periode-splitsing vraagt een volledig doorgerekend jaar met hele dagen (35.040 kwartieren); deze reeks telt er {n}, dus staat hier de jaarweergave die wel klopt.',
      en: 'Year totals. The period split needs a fully computed year of whole days (35,040 quarter-hours); this series counts {n}, so the year view — which does hold — is shown here.',
    },
  } as const
  type LocalKey = keyof typeof LOCAL_TEXT
  function tl(key: LocalKey, vars: Readonly<Record<string, string | number>> = {}): string {
    const lang = langState.current
    if (lang === 'key') return key
    const row = LOCAL_TEXT[key]
    const text = lang === 'en' ? row.en : row.nl
    return text.replace(/\{(\w+)\}/g, (whole, name: string) =>
      Object.prototype.hasOwnProperty.call(vars, name) ? String(vars[name]) : whole)
  }
  // ============================================================================================================
  // Z2 — the ORIGINAL's radio chains, in the original's place: a control card between the sub-pill row and the
  // chart, not inside the chart panel. Screenshots (C:\dev\lux2\screenshots-anylogic\):
  //   Profielen     chrome_qj2sOwbncI.png — 3 rows: periode · energiedrager · resolutie, Export at the right
  //   Totalen       chrome_p2nu40RPj7.png — 2 rows: energiedrager · periode-splitsing
  //   Netbelasting  chrome_jq5NvjJznv.png — 1 row: Jaar overzicht / Per seizoen / Heatmap
  //   Energiestromen chrome_RV8FOxj9kL.png — no radios at all (empty control card)
  // Every option in every chain here draws something real, so a radio carries nothing but its own word: no
  // flag, no chip, no second state to keep in step.
  // ============================================================================================================
  // `built: false` + `gap` mark an option the ORIGINAL offers whose function this app has not built. The
  // segment keeps its dashed chip and stays clickable, and the panel behind it carries the same statement
  // above whatever real numbers we can put there instead. The flag is removed only when the function itself
  // is built — that is what happened to "Live simulatie" (Auke, 29 Jul, card A-50).
  interface RadioOpt { readonly id: string; readonly label: string; readonly built?: boolean; readonly gap?: string }

  // --- Energie > Profielen ---------------------------------------------------------------------------------
  // Periode. "Hoogste afname" = the winter peak week, "Laagste afname" = the summer week — the two slices the
  // payload carries. "Live simulatie" plays the computed year back on a clock: the same 35,040 quarter-hours,
  // stepped through in time instead of drawn all at once (LiveSimControls + LiveSimChart).
  const PROF_PERIODS = $derived<readonly RadioOpt[]>([
    { id: 'live', label: t('results.prof.period.live') },
    { id: 'hoogste', label: t('results.prof.period.highest') },
    { id: 'laagste', label: t('results.prof.period.lowest') },
    { id: 'jaar', label: t('common.yearOverview') },
  ])
  let profPeriod = $state('jaar')
  // Energiedrager. The week slices are electricity only; "Netto balans" is the year balance we already draw.
  // R1 DATA CHECK, measured on GET /results (both datasets): only ELECTRICITY has a time series in the payload —
  // `yearBalance_kW`, 35,040 quarter-hours. Gas, diesel & petrol, heat and hydrogen carry year totals (sankey),
  // monthly amounts (costs) and monthly CO2 kilos (co2), and NOTHING per quarter-hour or per week. So "Alle
  // energiedragers" draws what those carriers DO have: the sankey block's year totals per carrier, as the two
  // stacked bars of carrierTotalsOption, with a caption saying it is a year total and not a weekly split. The
  // original stacks a per-carrier area here (chrome_UEpn2RBwXJ.png), which needs a curve this payload has not got.
  const PROF_CARRIERS = $derived<readonly RadioOpt[]>([
    { id: 'elek', label: t('common.electricityOnly') },
    { id: 'alle', label: t('common.allCarriers'), built: false, gap: t('results.prof.carrier.allGap') },
    { id: 'netto', label: t('results.prof.carrier.net') },
  ])
  let profCarrier = $state('elek')
  // Resolutie. Week = de 672-kwartier-slice zoals hij is; Dag = één van de 7 dagen eruit. Dat laatste is zuivere
  // herindexering (672 = 7 x 96), dus dezelfde kwartierwaarden — geen interpolatie, geen aggregatie.
  const PROF_RES = $derived<readonly RadioOpt[]>([
    { id: 'week', label: t('common.week') },
    { id: 'dag', label: t('common.day') },
  ])
  let profRes = $state('week')
  // Welke dag van de 7 de dag-resolutie toont. Geteld vanaf het begin van de weekslice; de payload noemt de
  // kalenderdatum van die slice niet, dus staat er "Dag 1..7" en geen weekdagnaam.
  const PROF_DAYS = $derived<readonly RadioOpt[]>(Array.from({ length: 7 }, (_, i) => ({
    id: String(i), label: tf('results.prof.day', { n: i + 1 }),
  })))
  let profDay = $state(0)

  // A-47 defect 8 — AND THE CHARTS GO GREY WITH THE TILES. Auke asked for "the output of the yearly
  // calculations is greyed out"; until now only the TILES were, because every `opacity-60` wrapper on this
  // screen sits around a KPI grid, a legend or a gauge pair, and the chart canvas — the biggest thing on the
  // screen — kept its full strength beside them. Measured while stale: `.gauges` 0.6, chart canvas 1.0.
  // The dimming is applied to the chart HOSTS by ONE rule in the style block (`.lux-chart-host`, a class
  // ChartPanel and NetloadHeatmap carry), so no chart can be forgotten and no new chart escapes it.
  // THE LIVE VIEW IS THE EXCEPTION and keeps its full strength: it is not a picture of the year's results,
  // it is a cursor playing the previous run back, and it says so in words directly above itself.
  const liveView = $derived(chart?.id === 'profielen' && profPeriod === 'live')
  const dimCharts = $derived(dimmed && !liveView)

  // "Alle energiedragers" reads the same sankey year totals the Totalen view reads, so the two screens print one
  // set of numbers; the legend below the bars is the same swatch + name + MWh + % row.
  const profAllImportRows = $derived(carrierTotals(data.sankey, 'ALL', 'import'))
  const profAllExportRows = $derived(carrierTotals(data.sankey, 'ALL', 'export'))
  const timeStep = $derived<number>(data.timeParameters?.timeStep_h ?? 0.25)
  // LiveSimChart declares its two week slices as `{ production_kW?: number[] }`; the payload type WeekSlice also
  // allows `null` on those arrays. Same objects — the component reads them as `week?.production_kW || []`, so an
  // absent or null series is already handled there. The narrowing sits here so the call site stays the plain
  // prop list; it can go the moment that component's own type widens to WeekSlice.
  type LiveWeek = { production_kW?: number[]; consumption_kW?: number[] } | undefined
  const liveSummerWeek = $derived<LiveWeek>(data.summerWeek as LiveWeek)
  const liveWinterWeek = $derived<LiveWeek>(data.winterWeek as LiveWeek)
  // De absolute kwartier-index van het begin van de gekozen dag in de piekweek — 'delivery' = de week rond de
  // hoogste afname (winter), 'feedin' = rond de hoogste invoeding (zomer). null als de reeks geen hele week
  // bevat; dan valt de weergave terug op het jaar.
  const dayStartWinter = $derived<number | null>(
    peakWeekDayStartIndex(data.yearBalance_kW, timeStep, 'delivery', profDay))
  const dayStartZomer = $derived<number | null>(
    peakWeekDayStartIndex(data.yearBalance_kW, timeStep, 'feedin', profDay))
  /** Het uur-van-het-jaar waar een dagslice begint, zodat het bijschrift controleerbaar is. */
  const dayHourLabel = (idx: number | null): string =>
    idx == null ? '' : tf('results.prof.hourOfYear', { h: Math.round(idx * timeStep).toLocaleString('nl-NL') })

  // --- Energie > Totalen -----------------------------------------------------------------------------------
  const TOT_CARRIERS = $derived<ReadonlyArray<RadioOpt & { id: TotalsCarrier }>>([
    { id: 'ELECTRICITY', label: t('carrier.electricity') },
    { id: 'HEAT', label: t('carrier.heat') },
    { id: 'ALL', label: t('common.allCarriers') },
  ])
  let totCarrier = $state<TotalsCarrier>('ALL')
  // R1 — de drie periode-splitsingen zijn nu LIVE, maar alleen voor elektriciteit. Ze worden client-side uit
  // `yearBalance_kW` gesneden; dat dat mag is gemeten en niet aangenomen: de positieve kwartieren integreren tot
  // exact sankey.importElectricity_MWh en de negatieve tot exact sankey.exportElectricity_MWh (relatieve fout 0),
  // en de periodegrenzen zelf zijn teruggemeten uit de duurkrommes van de engine (maxAbsDiff 0,000e+0 op beide
  // datasets). De volledige meting staat in de kop van het R1-blok in lib/charts.ts.
  const TOT_PERIODS = $derived<readonly RadioOpt[]>([
    { id: 'jaar', label: t('common.yearOverview') },
    { id: 'zomerwinter', label: t('results.tot.period.summerWinter') },
    { id: 'dagnacht', label: t('results.tot.period.dayNight') },
    { id: 'weekweekend', label: t('results.tot.period.weekWeekend') },
  ])
  let totPeriod = $state('jaar')
  const totBuckets = $derived<PeriodBucket[]>(
    totPeriod === 'jaar' ? [] : electricityPeriodBuckets(data.yearBalance_kW, timeStep, totPeriod as TotalsPeriod))
  // The split serves electricity over a whole year and nothing else. The other carriers have no time series in
  // the payload, and a partial run has no measured day/night or weekend boundary — in both cases the screen falls
  // back to the YEAR TOTALS of the carrier that is selected, which are real numbers, and says in one line why the
  // split is not there. Nothing is spread over periods that was not measured per period.
  const totShowYear = $derived<boolean>(
    totPeriod === 'jaar' || totCarrier !== 'ELECTRICITY' || totBuckets.length === 0)
  const totYearNote = $derived<string | null>(
    totPeriod === 'jaar' ? null
    : totCarrier !== 'ELECTRICITY' ? tl('results.tot.yearInsteadOfSplit')
    : totBuckets.length === 0
      ? tl('results.tot.yearInsteadOfPartial', { n: (data.yearBalance_kW?.length ?? 0).toLocaleString('nl-NL') })
      : null)
  // The same two cases, named for the honest label that stands above the fallback: WHICH split of the original
  // is missing here, and why. `null` on the Year view, where nothing is missing at all.
  const totGapName = $derived.by<{ label: string; gap: string } | null>(() => {
    const opt = TOT_PERIODS.find((o) => o.id === totPeriod)
    if (!opt || totPeriod === 'jaar') return null
    if (totCarrier !== 'ELECTRICITY') return { label: opt.label, gap: t('results.tot.gap.carrier') }
    if (totBuckets.length === 0) {
      return { label: opt.label,
        gap: tf('results.tot.gap.partialYear', { n: (data.yearBalance_kW?.length ?? 0).toLocaleString('nl-NL') }) }
    }
    return null
  })
  // Dag/Nacht en Week/Weekend verdelen het jaar volledig, dus hun aandelen horen samen 100 % te zijn: dat is een
  // controle die op het scherm kan staan. De twee piekweken doen dat niet (2 x 168 h van 8.760 h), dus daar niet.
  // Een richting waarin het jaar NUL beweegt (de woonwijk exporteert niets) levert geen percentage op — daar zou
  // "0 %" een fout suggereren die er niet is, dus die kant blijft dan weg.
  const totYear = $derived<PeriodBucket | null>(
    electricityPeriodBuckets(data.yearBalance_kW, timeStep, 'jaar')[0] ?? null)
  const totClosure = $derived.by<{ imp: number | null; exp: number | null } | null>(() => {
    if ((totPeriod !== 'dagnacht' && totPeriod !== 'weekweekend') || totBuckets.length === 0) return null
    return {
      imp: (totYear?.import_MWh ?? 0) >= 0.001 ? totBuckets.reduce((a, b) => a + b.importPct, 0) : null,
      exp: (totYear?.export_MWh ?? 0) >= 0.001 ? totBuckets.reduce((a, b) => a + b.exportPct, 0) : null,
    }
  })
  const totImportRows = $derived(carrierTotals(data.sankey, totCarrier, 'import'))
  const totExportRows = $derived(carrierTotals(data.sankey, totCarrier, 'export'))

  // Netbelasting sub-plot toggle. The original's row is Jaar overzicht / Per seizoen / Heatmap; dag-nacht and
  // week-weekend are kept because this frontend HAS those curves (the original files them under Totalen), and
  // Heatmap is added at the end as the option-B slot — `grep -i heatmap frontend/src` finds nothing else.
  const NET_VIEW_OPTS = $derived<readonly RadioOpt[]>([
    { id: 'jaar', label: t('common.yearOverview') },
    { id: 'seizoen', label: t('results.net.view.season') },
    { id: 'dagnacht', label: t('results.net.view.dayNight') },
    { id: 'week', label: t('results.net.view.weekWeekend') },
    { id: 'heatmap', label: 'Heatmap' },
  ])
  let netView = $state<NetLoadMode | 'heatmap'>('jaar')
  // The builder only knows the four real modes; heatmap never reaches it (guarded in the markup as well).
  const netMode = $derived<NetLoadMode>(netView === 'heatmap' ? 'jaar' : netView)
  // R4: the three pills above the original's heatmap grid (chrome_7bw5vvwDC5.png "Max waarde",
  // chrome_qmJXWmlNVE.png "Netcapaciteit", chrome_VgpVcDE14k.png "5 kW huis"). The labels come out of
  // netloadHeatmap.ts, so this row and the plate can never disagree about what a pill is called; the default
  // is MAX, which is the source's own start value (Variables.xml r.84).
  const HEAT_SCALE_OPTS = $derived<readonly RadioOpt[]>(HEAT_SCALES.map((h) => ({ id: h.id, label: t(h.labelKey) })))
  let heatScale = $state<HeatScaleId>('max')

  // The CAPEX & OPEX asset-configuration dialog of the original (chrome_T5NZ95YIuS.png): 15 checkboxes behind
  // "Klik hier om de CAPEX en OPEX berekening te configureren" — BUILT (R2), see CapexConfigModal.svelte.
  let capexConfigOpen = $state(false)
  // Which of the 15 assets count in the total. The original's own start state is all 15 ticked
  // (c_includeAssetSelection, Variables.xml), and the chart works on that list INTERSECTED with the assets the
  // run actually has (f_setChartCAPEXAndOPEXValues r.146-147) — which is exactly what the helpers below do.
  let capexIncluded = $state<string[]>(defaultIncludedAssets())
  // ChartBatteries-periodekeuze (radio_period case 3/1/2; "live" bestaat headless niet). Cycli-KPI volgt de
  // periode zoals f_addBatteryKPIs_total/_Week; de levensduur is periode-onafhankelijk (jaar-rainflow, r.374).
  const BAT_MODES = $derived<ReadonlyArray<{ id: BatteryMode; label: string }>>([
    { id: 'jaar', label: t('common.year') },
    { id: 'winter', label: t('results.bat.mode.winterWeek') },
    { id: 'zomer', label: t('results.bat.mode.summerWeek') },
  ])
  let batMode = $state<BatteryMode>('jaar')
  // ChartCO2-selectie: drager of 'Totaal' (cb_energyCarrierSelection; startwaarde v_selectedEnergyCarrier =
  // "ELECTRICITY") + de subgrafiek-keuze Monthly/Pie (v_selectedSupportChart, alleen relevant bij Totaal).
  let co2Sel = $state<string>('ELECTRICITY')
  let co2Support = $state<'Monthly' | 'Pie'>('Monthly')
  // f_setChartCO2 r.152-158: behoud de vorige selectie als die nog bestaat, anders terug naar ELECTRICITY.
  const co2Carriers = $derived<string[]>((data.co2?.carriers ?? []).map((c) => c.carrier ?? ''))
  const co2Effective = $derived<string>(co2Sel === 'Totaal' || co2Carriers.includes(co2Sel) ? co2Sel : 'ELECTRICITY')
  // Combobox-ActionCode (ChartCO2/Levels r.911-923): een drager kiezen reset de subgrafiek naar Monthly;
  // Totaal kiezen laat de keuze staan.
  function co2Select(opt: string): void {
    co2Sel = opt
    if (opt !== 'Totaal') co2Support = 'Monthly'
  }
  // --- L5.3 kosten-state -------------------------------------------------------------------------------------
  // ChartEnergyCosts EC-selectie (cb_energyCarrierSelection; startwaarde v_selectedEnergyCarrier = "ELECTRICITY",
  // Variables.xml) — behoud de vorige selectie als die nog bestaat, anders terug naar ELECTRICITY (r.19-25).
  let ecSel = $state<string>('ELECTRICITY')
  const ecCarriers = $derived<string[]>((data.costs?.energy?.carriers ?? []).map((c) => c.carrier ?? ''))
  const ecEffective = $derived<string>(ecSel === 'Totaal' || ecCarriers.includes(ecSel) ? ecSel : 'ELECTRICITY')
  // ChartCAPEXAndOPEX asset-selectie (cb_assetSelection; startwaarde v_selectedAsset = p_totalName = "Totaal",
  // Variables.xml) — terugval naar Totaal als het asset niet (meer) bestaat (f_setChartCAPEXAndOPEX r.22-28).
  let assetSel = $state<string>('Totaal')
  // R2: three lists, each with its own job, so un-ticking never reads as "the engine sent nothing".
  //   capexServed  — what this run really has (entry present AND count > 0). Drives the "is er data" guard.
  //   assetTypes   — served ∩ ticked. Drives the asset buttons, so un-ticking removes a button and the
  //                  existing fall-back-to-Totaal line (f_setChartCAPEXAndOPEX r.22-28) does the rest.
  //   capexFiltered— the same payload block with the un-ticked assets dropped, handed to the EXISTING
  //                  capexOpexKpis. Un-ticking is therefore a sum over a subset of engine amounts; there is
  //                  no second cost implementation and no number is computed here.
  const capexServed = $derived<string[]>(servedAssetKeys(data.costs?.capexOpex?.assets))
  const assetTypes = $derived<string[]>(includedAssetTypes(data.costs?.capexOpex?.assets, capexIncluded))
  const capexFiltered = $derived(filterCapexOpex(data.costs?.capexOpex, capexIncluded))
  const assetEffective = $derived<string>(assetSel === 'Totaal' || assetTypes.includes(assetSel) ? assetSel : 'Totaal')
  const fullYear = $derived((data.timeParameters?.steps ?? 0) * (data.timeParameters?.timeStep_h ?? 0) >= 8760)
  // Aansluit-/totalekosten zijn in het origineel GRIDCONNECTION-scope-only (f_setChartConnectionCosts r.5-9 /
  // f_setChartTotalCosts r.6-10) -> per-GC kostenblok on-demand via GET /scope zodra een aansluiting op de
  // kaart is aangeklikt (de bestaande onselect -> selectedGcId -> highlightId keten).
  let gcCosts = $state<CostsData | null>(null)
  let gcCostsFor = $state<string | null>(null) // id waarvoor gcCosts geldt
  let gcCostsErr = $state<string | null>(null)
  let gcCostsBusy = $state(false)
  // Niet elk BAG-pand op de kaart IS een engine-aansluiting (de BAG-koppeling is ruimer dan de GC-populatie);
  // alleen fetchen voor ids die de engine kent — zelfde join als de selectedGc-lookup in App.svelte.
  const gcKnown = $derived<boolean>(!!highlightId && (data.gridConnections ?? []).some((g) => g.id === highlightId))
  $effect(() => {
    const id = highlightId
    const ds = dataset
    void data.scenario // her-fetch na een scenario/slider-herberekening (payload-identiteit wisselt mee)
    gcCosts = null; gcCostsFor = null; gcCostsErr = null
    if (!id || !live || !ds || !gcKnown || data.costs?.tariffsAvailable !== true) return
    gcCostsBusy = true
    getScope(ds, 'gc', id)
      .then((detail: { costs?: CostsData | null }) => {
        gcCosts = detail?.costs ?? null
        gcCostsFor = id
      })
      .catch((e: unknown) => { gcCostsErr = e instanceof Error ? e.message : String(e) })
      .finally(() => { gcCostsBusy = false })
  })

  const batCycles = $derived.by<number | null | undefined>(() => {
    const b = data.batteries
    if (!b) return null
    return batMode === 'jaar' ? b.cyclesTotal : batMode === 'zomer' ? b.cyclesSummerWeek : b.cyclesWinterWeek
  })
  const k = $derived(data.kpis)
  // Smaakronde 1 (Auke, 26 juli): de kerngetallen stonden altijd open — "die moeten daar niet altijd
  // staan". Ze zitten nu achter één knop erboven en beginnen dicht, zodat de grafiek het scherm krijgt.
  // Lokale state, met opzet niet onthouden: één klik is goedkoper dan een instelling die iemand beheert.
  let kpiOpen = $state(false)
  const num = (v: unknown): string => (v == null ? '—' : fmtMWh(v as number))

  // --- Aansluitingen-tabel: zoeken + sorteren + CSV-export (pure UI over data.gridConnections) ---
  let gcFilter = $state('')
  let gcSortKey = $state('produced_MWh')
  let gcSortDir = $state(-1) // -1 = aflopend, 1 = oplopend
  const gcRows = $derived.by<GridRow[]>(() => {
    const q = gcFilter.trim().toLowerCase()
    let rows: GridRow[] = data.gridConnections ?? []
    if (q) rows = rows.filter((r) => `${r.id ?? ''} ${r.scope ?? ''}`.toLowerCase().includes(q))
    const key = gcSortKey, dir = gcSortDir
    return [...rows].sort((a, b) => {
      const x = a[key], y = b[key]
      // ascending comparator (negative when x<y); dir === -1 flips it to descending.
      const asc = (typeof x === 'string' || typeof y === 'string')
        ? String(x ?? '').localeCompare(String(y ?? ''))
        : (((x as number) ?? -Infinity) - ((y as number) ?? -Infinity))
      return dir === -1 ? -asc : asc
    })
  })
  function gcSort(key: string): void {
    if (gcSortKey === key) gcSortDir = -gcSortDir as 1 | -1
    else { gcSortKey = key; gcSortDir = -1 }
  }
  const gcArrow = (key: string): string => (gcSortKey === key ? (gcSortDir === -1 ? ' ↓' : ' ↑') : '')
  const gcAriaSort = (key: string): 'descending' | 'ascending' | 'none' =>
    gcSortKey === key ? (gcSortDir === -1 ? 'descending' : 'ascending') : 'none'

  // CSV of the currently filtered+sorted rows (RFC-4180, UTF-8 BOM so Excel reads it; full column set).
  function exportGcCsv(): void {
    const cols: ReadonlyArray<[string, string]> = [
      ['id', t('common.connection')], ['scope', t('results.gc.col.type')],
      ['produced_MWh', t('results.gc.col.productionMWh')], ['consumed_MWh', t('results.gc.col.consumptionMWh')],
      ['import_MWh', t('results.gc.col.importMWh')], ['export_MWh', t('results.gc.col.exportMWh')],
      ['peakFeedin_kW', t('results.gc.col.peakFeedinKW')], ['peakDelivery_kW', t('results.gc.col.peakDeliveryKW')],
    ]
    const esc = (v: unknown): string => {
      if (v == null) return ''
      const s = String(v)
      return /[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s
    }
    const BOM = String.fromCharCode(0xfeff) // Excel needs it to read UTF-8 accents
    const header = cols.map((c) => c[1]).join(',')
    const body = gcRows.map((r) => cols.map((c) => esc(r[c[0]])).join(',')).join('\r\n')
    const csv = BOM + header + '\r\n' + body
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    const stem = (data.scenario || 'export').replace(/[^\w.-]+/g, '-').replace(/^-+|-+$/g, '')
    a.href = url
    a.download = `lux-aansluitingen-${stem}.csv`
    document.body.appendChild(a); a.click(); a.remove()
    URL.revokeObjectURL(url)
  }

  // --- L5.5: kwartierwaarden-export (CSV) van de netto elektriciteitsbalans -------------------------------------
  // De 35.040-kwartier-reeks (yearBalance_kW) staat al in de payload; dit dumpt hem client-side als CSV
  // (analoog aan de PNG-export), met per rij het uur-van-het-jaar, de netto kW en de richting. Positief = afname,
  // negatief = teruglevering (zelfde tekenconventie als de balansgrafiek). Geen engine-blocker: pure serialisatie.
  function downloadBlobCsv(rows: string, name: string): void {
    const BOM = String.fromCharCode(0xfeff)
    const blob = new Blob([BOM + rows], { type: 'text/csv;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url; a.download = name
    document.body.appendChild(a); a.click(); a.remove()
    URL.revokeObjectURL(url)
  }
  // DOT-decimalen (geen locale-komma!) — de komma is het CSV-veldscheidingsteken, exact zoals exportGcCsv doet;
  // afgekapt op 6 decimalen tegen float-ruis. Excel leest dit met een BOM als UTF-8.
  function csvNum(v: number, decimals = 6): string {
    if (v == null || !isFinite(v)) return ''
    return String(Math.round(v * 10 ** decimals) / 10 ** decimals)
  }
  const scenarioStem = $derived((data.scenario || 'export').replace(/[^\w.-]+/g, '-').replace(/^-+|-+$/g, ''))
  function exportQuarterHourCsv(): void {
    const src = data.yearBalance_kW || []
    const step = data.timeParameters?.timeStep_h ?? 0.25
    const header = 'uur_van_jaar,netto_kW,richting'
    const lines = new Array<string>(src.length)
    for (let i = 0; i < src.length; i++) {
      const kW = src[i]
      const richting = kW < 0 ? 'teruglevering' : 'afname'
      lines[i] = `${csvNum(i * step)},${csvNum(kW)},${richting}`
    }
    downloadBlobCsv(header + '\r\n' + lines.join('\r\n'), `lux-kwartierwaarden-balans-${scenarioStem}.csv`)
  }
  // Maandtotalen-export (de geaggregeerde maandweergave als CSV): teruglevering + afname per maand in MWh.
  // The 12 full month names come from the string table (A-16 sweep), so the CSV header follows the UI language.
  function exportMonthlyBalansCsv(): void {
    const b = monthlyBalanceBuckets(data.yearBalance_kW, data.timeParameters?.timeStep_h ?? 0.25)
    const header = 'maand,teruglevering_MWh,afname_MWh'
    const lines = monthsFull().map((m, i) => `${m},${csvNum(b.export_MWh[i], 3)},${csvNum(b.import_MWh[i], 3)}`)
    downloadBlobCsv(header + '\r\n' + lines.join('\r\n'), `lux-maandbalans-${scenarioStem}.csv`)
  }
  const isFullYear = $derived((data.timeParameters?.steps ?? 0) * (data.timeParameters?.timeStep_h ?? 0) >= 8760)
</script>

<!-- One radio row of the original's control block: a group label, then its options as a choice-list.
     Selection is carried by the connected-square shape and by bolder type, never by ink alone.
     A2 (Auke, 26 Jul): the ring-and-dot radio chains are gone; every one of them is now the header's
     connected square choice-list (SegmentedControl). The chain keeps its group word on the left.
     Every option in every chain here draws a real chart, so a segment carries nothing but its own word.
     layout="wrap" throughout: these chains live in the narrow right column, so a chain must be allowed onto
     a second line rather than ellipsing its own labels away. -->
{#snippet radioRow(groupLabel: string, opts: readonly RadioOpt[], current: string, pick: (id: string) => void,
                   showCaption = true)}
  <!-- Auke, 27 Jul: the group words "Periode", "Energiedrager" and "Resolutie" are gone from the screen —
       the options say what they are. The NAME survives where it does its real work: `ariaLabel` below, so a
       screen reader still hears which group it is in. `showCaption` is therefore about the VISIBLE word only;
       every row still passes its full group name in. -->
  <div class="radiorow" class:radiorow--bare={!showCaption}>
    {#if showCaption}<span class="radiorow__label">{groupLabel}</span>{/if}
    <SegmentedControl
      as="radio"
      layout="wrap"
      size="sm"
      ariaLabel={groupLabel}
      value={current}
      onselect={pick}
      options={opts.map((o) => ({
        value: o.id,
        label: o.label,
        notBuilt: o.built === false,
        title: o.built === false ? tf('results.radio.notBuiltTitle', { what: o.gap ?? o.label }) : o.label,
      }))} />
  </div>
{/snippet}

<div class="lux-results flex h-full flex-col gap-3">
  <!-- ===== 1. THE TAB BAR - Energie / Financieel / Duurzaamheid ==============================================
       The original's top band (screenshot C:\dev\lux2\screenshots-anylogic\chrome_qj2sOwbncI.png, right rail):
       a solid teal strip with a card cut out of it for the OPEN tab. One deliberate deviation from the
       original (Auke, 27 Jul): that card is not white but the light grey of the sub-tab row underneath, so
       the open tab and the row below it merge into a single surface. Selection therefore reads as that merge
       PLUS a lifted card PLUS bolder type - three cues, of which none is hue
       (standing rule: colour is never the only carrier).
       Rows and labels still come from lib/results.ts + i18n/labels.ts: no mode is named in this markup. -->
  <div class="tabbar" role="tablist" aria-label={t('results.header.modeGroup')} use:rovingTabs>
    {#each modes as m (m.id)}
      <button
        type="button"
        role="tab"
        id={`mode-tab-${m.id}`}
        aria-selected={mode === m.id}
        aria-controls="results-tabpanel"
        class="tabbar__tab"
        class:tabbar__tab--on={mode === m.id}
        onclick={() => selectMode(m.id)}>
        <!-- A-40 (Auke, 27 Jul): the ORIGINAL's three marks, not the outline set this app drew before.
             Read off the atlas's main-screen band (C:\dev\lux2\screenshots-anylogic\chrome_qj2sOwbncI.png,
             enlarged 12x to count the pixels):
               Energie      = a SOLID lightning bolt. This is the SAME mark the left rail already draws on
                              the Elektriciteit TYPE button — the original uses one bolt in both places —
                              so the path is ControlPanel's electricity path verbatim, not a second bolt.
               Financieel   = a euro sign inside a THIN ring: the ring is a hairline, the C-arc is heavier,
                              and the two bars run right through it.
               Duurzaamheid = a SOLID leaf: a pointed almond with a knocked-out midrib and a short stem off
                              the base. Drawn as one path with fill-rule=evenodd, so the rib is a hole and
                              needs no second (background-coloured, therefore theme-dependent) fill.
             Ink is `currentColor` throughout, so each mark takes the tab's own token colour: white on the
             teal band, --lux-text on the active tab's grey. No separate active/inactive icon rule. -->
        <span class="tabbar__icon" aria-hidden="true">
          {#if m.icon === 'energy'}
            <svg viewBox="0 0 24 24" width="15" height="15" fill="currentColor" aria-hidden="true"><path d="M13.4 2 4.8 13.1h5.4L9.3 22l8.9-11.4h-5.5L13.4 2Z"/></svg>
          {:else if m.icon === 'euro'}
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="9.2" stroke-width="1.3"/><path d="M16 8.4a4.6 4.6 0 1 0 0 7.2" stroke-width="1.7"/><path d="M6.9 11.1h6.4M6.9 13.4h6.4" stroke-width="1.4"/></svg>
          {:else}
            <svg viewBox="0 0 24 24" width="15" height="15" aria-hidden="true"><path fill="currentColor" fill-rule="evenodd" d="M3.6 3.6c7.6.4 13.4 6.2 13.8 13.8C9.8 17 4 11.2 3.6 3.6Zm2 2q4 6.3 10.3 10.3Q11.9 9.6 5.6 5.6Z"/><path d="M16.6 16.6 20.3 20.3" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round"/></svg>
          {/if}
        </span>
        <span class="tabbar__label">{t(m.labelKey)}</span>
      </button>
    {/each}
  </div>

  <!-- ===== 2. THE STATE BANNERS (atlas rows 3-4) ============================================================
       The original replaces the whole control block with a grey banner until a year has been computed
       (chrome_T9twJNl3Yg.png), and with "Jaar wordt gesimuleerd" plus a spinner while it computes
       (chrome_9AzJeeH98p.png). DELIBERATE DEVIATION, ground rule 3 (the web version wins where it is nicer):
       here the banner sits ABOVE the control block instead of replacing it, so tabs and radios stay usable
       while the engine recomputes - the original greys them out and makes you wait. -->
  {#if busy}
    <!-- No `aria-live` here since A-47 defect 9: the ONE polite region for the whole queue story lives in
         App.svelte and announces the count, the start of a run and its end. Two regions saying the same
         thing is two announcements. -->
    <div class="cta cta--busy">
      <span class="cta__spinner" aria-hidden="true"></span>
      <span>{tf('results.banner.simulating', { status: t('results.header.recomputing') })}</span>
    </div>
  {:else if stale || !isFullYear}
    <!-- ── A-47: THE BANNER IS THE BUTTON ─────────────────────────────────────────────────────────────────
         It kept its words, its play glyph and its place, and it is now a real <button> that starts the run —
         until today it was a plain <div> telling the reader to go left and pick a scenario, which was the one
         thing that DID start a run behind their back. It stands up in two cases:
           · something is queued (`stale`) — then it also says how many settings are waiting, and a ghost
             "put everything back" sits beside it, exactly as on the company screen;
           · no full year has been computed yet (`!isFullYear`) — the first-run case it already covered.
         `aria-live` is not on this: it is a control, and a control that announces itself on every change
         would talk over the reader. The band that DOES announce is the busy one above. -->
    <div class="ctarow">
      <button
        type="button"
        class="cta"
        data-testid="results-run"
        bind:this={runBtnEl}
        title={stale ? t('results.stale.runTitle') : t('results.stale.runFirstTitle')}
        disabled={!onrun}
        onclick={startRun}>
        <span class="cta__mark" aria-hidden="true">
          <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="m10 8 4 4-4 4"/></svg>
        </span>
        <span>{t('results.banner.clickToRun')}
          <span class="cta__note" data-testid="results-stale-count">
            {#if stale}{tf('results.stale.body', { n: pendingCount })}{:else}{t('results.banner.clickToRunNote')}{/if}
          </span>
        </span>
      </button>
      {#if stale && ondiscard}
        <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost cta__discard" data-testid="results-discard"
                onclick={() => ondiscard?.()}>{t('results.stale.discard')}</button>
      {/if}
    </div>
  {/if}
  <!-- A-47 defect 3: A FAILED RUN NEVER REPLACES THE APPLICATION. It used to set the app-level `error`,
       which swapped the entire screen — map, left rail, results, run button, discard button — for one
       hard-coded panel saying the DATASET could not be loaded, which was false: only the recompute failed,
       and the only way back was a reload. It now prints the engine's own sentence right here, beside the
       button that started it, with the queue and both buttons still standing. Same shape as the company
       screen's `company-rejected` line. -->
  {#if runError}
    <div class="runerr" role="alert" data-testid="results-run-error">
      <p>{t('results.stale.runFailed')} — {runError}</p>
      {#if ondismisserror}
        <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost" data-testid="results-run-error-ok"
                onclick={() => ondismisserror?.()}>{t('results.stale.dismissError')}</button>
      {/if}
    </div>
  {/if}
  <!-- A-47 defects 1 and 2: a run that succeeded but did NOT do what was asked still has to say so. Neither
       of these is a failed run, so neither uses the line above; both sit beside the same button. -->
  <RunNotices {notHonoured} {refreshFailed} {onreload} />

  <!-- ===== 3. THE CONTROL CARD - sub-pills, then the selected chart's radio chains ===========================
       The original's white card with the teal border: a light band carrying the chart pills (Profielen /
       Totalen / Netbelasting / Energie stromen under Energie; CAPEX / Aansluiting / Energie kosten / Totaal
       under Financieel; CO2 uitstoot under Duurzaamheid - all three orders already correct in results.ts),
       and under that band the radios belonging to the PILL YOU PICKED. -->
  <div class="ctrlcard">
    <!-- ONE menu, every button equal (A-42, Auke: "we drop the limit and forget it ever existed"). Every chart
         the mode has is a button here; the strip wraps onto a second line when the words need it. The six-plus-
         indented-row split this replaces existed only because the original could not draw a seventh button.
         A2: the loose teal pills became the app's one choice-list shape (SegmentedControl).
         Labels come from `t(c.labelKey)` \u2014 nothing is spelled out here. -->
    <div class="pillband pillband--slots">
      <SegmentedControl
        layout="wrap"
        size="sm"
        ariaLabel={t('results.header.chartGroup')}
        controls="results-tabpanel"
        idPrefix="chart-slot-"
        value={slot}
        onselect={(v) => (slot = v as number)}
        options={slots.map((c, i) => ({
          value: i,
          label: `${t(c.labelKey)}${c.available ? '' : ' \u25CB'}`,
          title: c.available ? t(c.titleKey) : `${t(c.titleKey)} - ${t('results.blocked.title')}`,
        }))} />
    </div>

    <!-- The radio chains of the selected chart. Energiestromen has none in the original either, and neither
         does any Financieel or Duurzaamheid pill - their control card is empty there too
         (chrome_RV8FOxj9kL.png, chrome_T5NZ95YIuS.png, chrome_62VaJpwBKx.png), so an empty area here is
         faithful rather than a hole. -->
    <div class="radioarea">
      {#if chart?.id === 'profielen'}
        <!-- A-40: last argument `false` = the group WORD is off the screen ("Periode", "Energiedrager",
             "Resolutie"); the name is still handed in and still becomes the strip's aria-label. -->
        {@render radioRow(t('results.prof.group.period'), PROF_PERIODS, profPeriod, (id) => (profPeriod = id), false)}
        {@render radioRow(t('results.prof.group.carrier'), PROF_CARRIERS, profCarrier, (id) => (profCarrier = id), false)}
        {@render radioRow(t('results.prof.group.resolution'), PROF_RES, profRes, (id) => (profRes = id), false)}
        {#if profRes === 'dag'}
          <!-- R1: welke van de 7 dagen. Alleen zichtbaar bij Dag, want bij Week doet hij niets. -->
          {@render radioRow(t('results.prof.group.whichDay'), PROF_DAYS, String(profDay), (id) => (profDay = Number(id)))}
        {/if}
      {:else if chart?.id === 'aansluitingen'}
        <!-- A-40: same two words gone here ("Energiedrager", "Periode"), aria-label kept. -->
        {@render radioRow(t('results.prof.group.carrier'), TOT_CARRIERS, totCarrier, (id) => (totCarrier = id as TotalsCarrier), false)}
        {@render radioRow(t('results.prof.group.period'), TOT_PERIODS, totPeriod, (id) => (totPeriod = id), false)}
        <div class="radioarea__actions">
          <!-- The original puts Export at the right of the radio block; this is the connections CSV button
               that used to sit inside the table card. -->
          <button
            type="button"
            onclick={exportGcCsv}
            title={t('results.export.tableCsv')}
            class="lux-btn lux-btn--sm lux-btn--primary inline-flex items-center gap-1.5">
            <!-- B1: the ORIGINAL's export mark, traced off chrome_qj2sOwbncI.png / chrome_p2nu40RPj7.png — a folder
                 with a raised tab at the top-left, a down arrow with a SOLID head inside it, landing in a shallow
                 open-top tray. This app drew a plain tray-and-arrow before; the folder and the solid head are the
                 two parts that were missing. --><svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2.5 19V6a1 1 0 0 1 1-1h5l1.6 2h10.4a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1h-17a1 1 0 0 1-1-1Z"/><path d="M12 9v3.4"/><path d="m9.6 12.2 2.4 2.8 2.4-2.8Z" fill="currentColor" stroke="none"/><path d="M8.4 15.7v1.6h7.2v-1.6"/></svg>
            Export
          </button>
        </div>
      {:else if chart?.id === 'netbelasting'}
        {@render radioRow(t('common.view'), NET_VIEW_OPTS, netView, (id) => (netView = id as NetLoadMode | 'heatmap'))}
        {#if netView === 'heatmap'}
          {@render radioRow(t('common.scale'), HEAT_SCALE_OPTS, heatScale, (id) => (heatScale = id as HeatScaleId))}
        {/if}
      {:else}
        <p class="radioarea__empty">{t('results.radioarea.empty')}</p>
      {/if}
    </div>
  </div>

  <!-- Smaakronde 2 (Auke, 26 Jul nacht): titel, kerngetallen-knop, kerngetallen en grafiekvenster op
       ÉÉN wit vlak — "no text whatsoever against a non-white background". Het origineel zette de titel
       LOS boven de witte kaart; Auke's correctie wint van het origineel. De geneste section.lux-panel
       verliest rand/schaduw/achtergrond (zie .resultsurface in de stijlen), zodat het echt één
       oppervlak leest en geen kaart-in-kaart. -->
  <div class="resultsurface">
  <!-- A-47, cue two of three: the WORD above the results, so the grey underneath is never the only thing
       saying that these numbers are old. Same word and same dashed box as the company screen's tag. It
       reads `verouderd`, not `fout` — the numbers are not wrong, they are from the previous run. -->
  {#if dimmed}
    <p class="stale-tag" data-testid="results-stale-tag">{t('results.stale.tag')}</p>
  {/if}
  <!-- ===== 4. THE BIG CHART TITLE + info button ============================================================
       (was: blocky display face OUTSIDE the white card, like the original — overruled by Auke 26 Jul) -->
  {#if chart}
    {@const ci = CHART_INFO[chart.id]}
    <div class="charthead">
      <h2 class="charthead__title">{t(chart.titleKey)}</h2>
      {#if ci}<InfoPopover title={t(chart.titleKey)} info={ci} />{/if}
    </div>
  {/if}
  <!-- Smaakronde 1: de twee grijze tussenregels onder de titel ("Je bekijkt nu naar resultaten van: …" en
       de scenario-echo eronder) zijn weg — onleesbaar volgens Auke, en de titel zegt het al. -->

  <!-- De kerngetallen achter één knop. De knop zegt in woorden wat hij doet en draagt aria-expanded +
       een chevron die meedraait; kleur draagt hier niets (staande regel: nooit kleur alleen). -->
  <div>
    <button
      type="button"
      class="kpitoggle"
      aria-expanded={kpiOpen}
      aria-controls="kpi-strip"
      data-testid="kpi-toggle"
      onclick={() => (kpiOpen = !kpiOpen)}>
      <svg class="kpitoggle__chev" class:kpitoggle__chev--open={kpiOpen} viewBox="0 0 24 24" width="12" height="12" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" aria-hidden="true"><path d="m6 9 6 6 6-6"/></svg>
      {kpiOpen ? t('results.kpi.hide') : t('results.kpi.show')}
    </button>
  </div>
  {#if kpiOpen}
    <div id="kpi-strip" class="lux-kpi-grid--sm grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-2" class:opacity-60={dimmed}>
      <KpiCard label={t('results.kpi.production')} value={fmtMWh(k.totalElectricityProduced_MWh)} unit="MWh" deltaText={deltaText('totalElectricityProduced_MWh', fmtMWh)} />
      <KpiCard label={t('results.kpi.consumption')} value={fmtMWh(k.totalElectricityConsumed_MWh)} unit="MWh" deltaText={deltaText('totalElectricityConsumed_MWh', fmtMWh)} />
      <KpiCard label={t('results.kpi.import')} value={fmtMWh(k.totalEnergyImport_MWh)} unit="MWh" deltaText={deltaText('totalEnergyImport_MWh', fmtMWh)} />
      <KpiCard label={t('results.kpi.export')} value={fmtMWh(k.totalEnergyExport_MWh)} unit="MWh" deltaText={deltaText('totalEnergyExport_MWh', fmtMWh)} />
      <KpiCard label={t('results.kpi.selfConsumption')} value={fmtPct(k.collectiveSelfConsumption_fr)} deltaText={deltaText('collectiveSelfConsumption_fr', fmt1, true)} />
      <!-- G3-U0: modelSelfSufficiency_fr = de modelbrede zelfvoorziening die de engine zelf logt
           ("Energy selfsufficiency (via import calc)") en die de AnyLogic-kaart Zelfvoorzienendheid toonde
           (ChartKPISummary f_setKPIs r.42). Stond hier eerder op individualSelfSufficiency_fr = de SOM VAN DE
           AANSLUITINGEN (achter-de-meter) — een andere grootheid: BP 1,19 % vs 30,40 %. -->
      <KpiCard label={t('results.kpi.selfSufficiency')} value={fmtPct(k.modelSelfSufficiency_fr)} deltaText={deltaText('modelSelfSufficiency_fr', fmt1, true)}
               context={t('results.kpi.selfSufficiencyContext')} />
      <!-- De Balanssluiting-tegel is hier weg (Auke, 26 juli: "moet er helemaal niet zijn"). De controle
           zelf blijft draaien in de engine en in de tests; alleen de tegel is verdwenen. -->
    </div>
  {/if}

  <!-- Large graph area: exactly ONE chart, the selected slot.
       `is-stale` is what dims every chart canvas inside it (A-47 defect 8) — see `.lux-chart-host` in the
       style block. It is also the element focus lands on when a run ends and the run button is gone. -->
  <div id="results-tabpanel" role="tabpanel" aria-labelledby={`chart-slot-${slot}`} tabindex="0"
       class="flex flex-col gap-3" class:is-stale={dimCharts} bind:this={resultsRegionEl}>
  {#if chart}
    {#if chart.available}
      <!-- The card carries no title of its own any more: the original puts the blocky all-caps chart name and
           its info button ABOVE the card (see block 4), so repeating it here would be a second heading. -->
      <Panel>
        {#if chart.id === 'balans'}
          <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
            <p class="text-xs text-faint">
              {#if balansMode === 'jaar'}
                {t('results.balans.perQuarter')} <span class="dv-key dv-key--batt">{t('results.key.belowZero')}</span> ·
                <span class="dv-key dv-key--cap">{t('results.key.aboveZero')}</span>.
              {:else}
                {t('results.balans.perMonth')} <span class="dv-key dv-key--batt dv-key--h1">{t('results.key.feedin')}</span> {t('results.key.vs')} <span class="dv-key dv-key--cap dv-key--h2">{t('results.key.offtake')}</span>.
              {/if}
            </p>
            <div class="flex items-center gap-2">
              {#if isFullYear}
                <!-- ChartBalans jaar/maand-subview (gr_year <-> gr_monthlyTotals) -->
                <SegmentedControl
                  size="sm"
                  ariaLabel={t('results.balans.periodGroup')}
                  controls="balans-panel"
                  idPrefix="balans-tab-"
                  value={balansMode}
                  onselect={(v) => (balansMode = v as 'jaar' | 'maand')}
                  options={BALANS_MODES.map((m) => ({ value: m.id, label: m.label }))} />
              {/if}
              <!-- Kwartierwaarden- (jaar) of maandtotalen- (maand) export, analoog aan de PNG-export -->
              <button
                type="button"
                onclick={() => (balansMode === 'jaar' ? exportQuarterHourCsv() : exportMonthlyBalansCsv())}
                title={balansMode === 'jaar' ? t('results.export.quarterCsv') : t('results.export.monthCsv')}
                class="lux-btn lux-btn--sm lux-btn--ghost inline-flex items-center gap-1.5">
                <!-- B1: the ORIGINAL's export mark, traced off chrome_qj2sOwbncI.png / chrome_p2nu40RPj7.png — a folder
                 with a raised tab at the top-left, a down arrow with a SOLID head inside it, landing in a shallow
                 open-top tray. This app drew a plain tray-and-arrow before; the folder and the solid head are the
                 two parts that were missing. --><svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2.5 19V6a1 1 0 0 1 1-1h5l1.6 2h10.4a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1h-17a1 1 0 0 1-1-1Z"/><path d="M12 9v3.4"/><path d="m9.6 12.2 2.4 2.8 2.4-2.8Z" fill="currentColor" stroke="none"/><path d="M8.4 15.7v1.6h7.2v-1.6"/></svg>
                CSV
              </button>
            </div>
          </div>
          <div id="balans-panel" role="tabpanel" aria-labelledby={`balans-tab-${balansMode}`} tabindex="0">
            {#if balansMode === 'jaar'}
              <ChartPanel build={() => yearBalanceOption(data, data.netLoad)} height={H.main} label={t('chart.name.yearBalance')} />
            {:else}
              <ChartPanel build={() => monthlyBalanceOption(data.yearBalance_kW, data.timeParameters?.timeStep_h ?? 0.25)} height={H.main} label={t('chart.name.monthBalance')} />
            {/if}
          </div>
        {:else if chart.id === 'profielen'}
          <!-- PROFIELEN, in the original's shape: the radio chain above (Periode / Energiedrager / Resolutie)
               decides what is drawn, and the original then stacks TWO charts, Consumptie above Productie
               (chrome_qj2sOwbncI.png). "Hoogste afname" is the winter peak week, "Laagste afname" the summer
               week — the two slices the payload carries.
               LIVE comes first and stands on its own: it plays the computed year back on a clock, so the
               carrier and resolution rows say nothing about it and are simply not read here. -->
          {#if profPeriod === 'live'}
            <!-- ── A-47: THE LIVE VIEW IS THE ONE EXCEPTION, AND IT SAYS WHY ──────────────────────────────
                 Auke's premise for this exception was that the live view "simply calculates the next day on
                 the new settings", so it may keep going while everything else waits. It does not calculate
                 anything. Two files in this repo state it outright — LiveSimChart.svelte:2-7 ("wat hier
                 meeloopt is dus een CURSOR over een jaar dat al berekend is - afspelen, niet rekenen") and
                 lib/map/sunClock.svelte.js:11-14 — and LiveSimControls.svelte:28-31 already prints it on
                 screen. Its data is `data.yearBalance_kW`: the very payload the queue has just invalidated.
                 So the honest version of what was asked:
                   · it KEEPS RUNNING — not frozen, not disabled, not dimmed away. That half of the ask holds,
                     and an animation that stops dead is a worse answer than one that admits what it shows;
                   · it carries a line saying it is playing the PREVIOUS run, because that is what it is.
                 What is deliberately NOT built here is a forward simulation. Inventing one would mean writing
                 physics into the frontend that only the engine has, and the engine has no per-day entry
                 point — `f_runRapidSimulation` computes the whole year in one call (11-16 s measured). -->
            {#if stale}
              <p class="livenote" data-testid="results-live-stale-note">
                <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2"
                     stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" style="flex:none;margin-top:1px">
                  <circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" />
                </svg>
                <span>{t('results.stale.liveNote')}</span>
              </p>
            {/if}
            <LiveSimControls />
            <LiveSimChart yearBalance_kW={data.yearBalance_kW} timeStep_h={timeStep}
                          summerWeek={liveSummerWeek} winterWeek={liveWinterWeek} height={H.main} />
          {:else if profCarrier === 'alle'}
            <!-- ALLE ENERGIEDRAGERS. The ORIGINAL stacks a curve per carrier across the week; that is not built,
                 and the label saying so stands here (Auke, 29 Jul: the label may only go when the functionality
                 is actually built). Underneath it is what this app CAN show honestly for the same question: the
                 sankey block's year totals per carrier, as the same two stacked bars the Totalen view draws,
                 with the same swatch + name + MWh + % legend. -->
            <NotBuiltYet name={tf('results.prof.viewName', { label: t('common.allCarriers') })}
                         note={t('results.prof.carrier.allGap')} />
            <p class="mb-2 mt-3 text-xs text-faint">{tl('results.prof.carrier.allTotals')}</p>
            <div class:opacity-60={dimmed}>
              <ChartPanel build={() => carrierTotalsOption(data.sankey, 'ALL')} height={H.main}
                label={`${t('company.res.totals')} ${t('common.allCarriers')}`} />
              <div class="totlegend">
                {#each [{ dir: t('common.import'), rows: profAllImportRows }, { dir: t('common.export'), rows: profAllExportRows }] as g (g.dir)}
                  <div>
                    <p class="totlegend__dir">{g.dir}</p>
                    {#each g.rows as r (r.key)}
                      <p class="totlegend__row">
                        <span class="totlegend__dot" style={`background:var(${r.colorVar})`} aria-hidden="true"></span>
                        <span class="totlegend__name">{r.label}</span>
                        <span class="totlegend__val">{fmtMWh(r.mwh)} MWh ({fmt1(r.pct)} %)</span>
                      </p>
                    {:else}
                      <p class="totlegend__row totlegend__row--empty">{tf('results.tot.legendEmpty', { dir: g.dir.toLowerCase() })}</p>
                    {/each}
                  </div>
                {/each}
              </div>
            </div>
          {:else if profCarrier === 'netto'}
            <!-- R1: bij resolutie Dag wordt dezelfde nettoreeks tot één dag gesneden. De dag komt uit de
                 piekweek die bij de gekozen periode hoort, en het bijschrift noemt het uur-van-het-jaar waar
                 die dag begint — zo is elke getekende waarde terug te vinden in de kwartierreeks. -->
            {#if profRes === 'dag' && (dayStartWinter != null || dayStartZomer != null)}
              {#if profPeriod === 'jaar'}
                <!-- Summer day above, winter day below — ONE column, each over the full width (Auke, 29 Jul,
                     after two colleagues asked for it: "zo breed mogelijk en onder elkaar"). This was a
                     two-column grid, which cost half the track: (378 − 12 gap)/2 = 183 px per chart on the
                     narrow rail, in which a day's 96 quarter-hours are pressed against each other. Stacking
                     gives each chart the whole 378 px, and the Panel padding dropped in the styles below
                     makes it 410 px; H.stack hands back the height the second column used to pay for.
                     Comparing does not get worse: both days share the same x-axis length, so stacked they
                     line up hour under hour — side by side they did too, but at half the scale. -->
                <div class="flex flex-col gap-3" class:opacity-60={dimmed}>
                  <div>
                    <p class="mb-1 text-xs text-faint">{tf('results.prof.summerDay', { n: profDay + 1 })}
                      <span class="text-faint">({dayHourLabel(dayStartZomer)})</span>.</p>
                    <ChartPanel build={() => dayBalanceOption(data.yearBalance_kW, timeStep, dayStartZomer ?? 0)}
                      height={H.stack} label={`${t('results.prof.carrier.net')} ${t('common.summerWeek')} ${t('common.day')} ${profDay + 1}`} />
                  </div>
                  <div>
                    <p class="mb-1 text-xs text-faint">{tf('results.prof.winterDay', { n: profDay + 1 })}
                      <span class="text-faint">({dayHourLabel(dayStartWinter)})</span>.</p>
                    <ChartPanel build={() => dayBalanceOption(data.yearBalance_kW, timeStep, dayStartWinter ?? 0)}
                      height={H.stack} label={`${t('results.prof.carrier.net')} ${t('common.winterWeek')} ${t('common.day')} ${profDay + 1}`} />
                  </div>
                </div>
                <p class="mt-2 text-xs text-faint">
                  <span class="dv-key dv-key--batt">{t('results.key.belowZero')}</span> ·
                  <span class="dv-key dv-key--cap">{t('results.key.aboveZero')}</span>.
                </p>
              {:else}
                {@const start = profPeriod === 'hoogste' ? dayStartWinter : dayStartZomer}
                {@const wkName = t(profPeriod === 'hoogste' ? 'results.prof.weekWinter' : 'results.prof.weekSummerFeedin')}
                <p class="mb-2 text-xs text-faint">
                  {tf('results.prof.netDayCaption', { week: wkName, n: profDay + 1 })}
                  ({dayHourLabel(start)}).
                  <span class="dv-key dv-key--batt">{t('results.key.belowZero')}</span> ·
                  <span class="dv-key dv-key--cap">{t('results.key.aboveZero')}</span>.
                </p>
                <ChartPanel build={() => dayBalanceOption(data.yearBalance_kW, timeStep, start ?? 0)}
                  height={H.main} label={`${t('results.prof.carrier.net')} ${t('common.day')} ${modeName(profPeriod)} ${profDay + 1}`} />
              {/if}
            {:else}
              <p class="mb-2 text-xs text-faint">
                {t('results.prof.netYearCaption')}
                <span class="dv-key dv-key--batt">{t('results.key.belowZero')}</span> ·
                <span class="dv-key dv-key--cap">{t('results.key.aboveZero')}</span>.
              </p>
              <ChartPanel build={() => yearBalanceOption(data, data.netLoad)} height={H.main} label={t('results.prof.carrier.net')} />
            {/if}
          {:else if profPeriod === 'jaar'}
            <!-- Summer above, winter below — ONE column, each over the full width (same ask from the same
                 two colleagues, same answer from Auke, 29 Jul). This is the heavier of the two places: the
                 WEEK charts draw 672 quarter-hours, and in two columns those got 183 px on the narrow rail
                 — ~3.6 quarter-hours per pixel, at which no daily peak is a shape any more. Stacked it is
                 378 px, and 410 px once the Panel padding below is gone; on the wide rail (600 px) the
                 same pair goes from 263 px per chart to 570 px. -->
            <div class="flex flex-col gap-3" class:opacity-60={dimmed}>
              {#if profRes === 'dag'}
                <!-- R1: dag {n} uit elk van de twee weekslices — dezelfde kwartierwaarden, 96 in plaats van 672. -->
                <div>
                  <p class="mb-1 text-xs text-faint">{tf('results.prof.summerDayPC', { n: profDay + 1 })}</p>
                  <ChartPanel build={() => dayOption(data.summerWeek, profDay)} height={H.stack}
                    label={`${t('common.summerWeek')} ${t('common.day')} ${profDay + 1}`} />
                </div>
                <div>
                  <p class="mb-1 text-xs text-faint">{tf('results.prof.winterDayPC', { n: profDay + 1 })}</p>
                  <ChartPanel build={() => dayOption(data.winterWeek, profDay)} height={H.stack}
                    label={`${t('common.winterWeek')} ${t('common.day')} ${profDay + 1}`} />
                </div>
              {:else}
                <div>
                  <p class="mb-1 text-xs text-faint">{t('results.prof.summerWeekPC')}</p>
                  <ChartPanel build={() => weekOption(data.summerWeek)} height={H.stack} label={t('common.summerWeek')} />
                </div>
                <div>
                  <p class="mb-1 text-xs text-faint">{t('results.prof.winterWeekPC')}</p>
                  <ChartPanel build={() => weekOption(data.winterWeek)} height={H.stack} label={t('common.winterWeek')} />
                </div>
              {/if}
            </div>
          {:else}
            {@const wk = profPeriod === 'hoogste' ? data.winterWeek : data.summerWeek}
            {@const wkName = t(profPeriod === 'hoogste' ? 'results.prof.weekWinter' : 'results.prof.weekSummerLowest')}
            {@const dagName = tf('results.prof.dayName', { week: wkName, n: profDay + 1 })}
            <div class="flex flex-col gap-3" class:opacity-60={dimmed}>
              {#if profRes === 'dag'}
                <!-- R1: Consumptie boven, Productie eronder — dezelfde stapeling als bij Week, maar over
                     de 96 kwartieren van één dag uit dezelfde slice. -->
                <div>
                  <p class="mb-1 text-xs text-faint">{tf('results.prof.consumptionCaption', { what: dagName })}</p>
                  <ChartPanel build={() => daySeriesOption(wk, profDay, 'consumption')} height={H.stack}
                    label={`${t('common.consumption')} ${modeName(profPeriod)} ${t('common.day')} ${profDay + 1}`} />
                </div>
                <div>
                  <p class="mb-1 text-xs text-faint">{tf('results.prof.productionCaption', { what: dagName })}</p>
                  <ChartPanel build={() => daySeriesOption(wk, profDay, 'production')} height={H.stack}
                    label={`${t('common.production')} ${modeName(profPeriod)} ${t('common.day')} ${profDay + 1}`} />
                </div>
              {:else}
                <div>
                  <p class="mb-1 text-xs text-faint">{tf('results.prof.consumptionCaption', { what: wkName })}</p>
                  <ChartPanel build={() => weekSeriesOption(wk, 'consumption')} height={H.stack} label={`${t('common.consumption')} ${modeName(profPeriod)}`} />
                </div>
                <div>
                  <p class="mb-1 text-xs text-faint">{tf('results.prof.productionCaption', { what: wkName })}</p>
                  <ChartPanel build={() => weekSeriesOption(wk, 'production')} height={H.stack} label={`${t('common.production')} ${modeName(profPeriod)}`} />
                </div>
              {/if}
            </div>
          {/if}
        {:else if chart.id === 'apparaten'}
          {#if !hasAssetFlows(data.assetFlows)}
            <!-- Geen elektrische asset-flows (bv. productie-only topologie of oudere payload zonder assetFlows) -->
            <div class="flex items-start gap-3 rounded-md border border-dashed border-border p-4">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="var(--lux-text-faint)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" class="mt-0.5 shrink-0"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M3 9h18M9 21V9"/></svg>
              <div>
                <p class="text-sm text-text">{t('results.apparaten.emptyTitle')}</p>
                <p class="mt-1 text-xs text-muted">{t('results.apparaten.emptyNote')}</p>
              </div>
            </div>
          {:else}
            <p class="mb-2 text-xs text-faint">{t('results.apparaten.caption1')} <span class="dv-key dv-key--cat4 dv-key--h1">{t('chart.series.consumption')}</span> {t('results.apparaten.caption2')} <span class="dv-key dv-key--pv dv-key--h2">{t('chart.series.supply')}</span>{t('results.apparaten.caption3')}</p>
            <ChartPanel build={() => assetFlowsOption(data.assetFlows)} height={H.main} label={t('results.chartTitle.apparaten')} />
          {/if}
        {:else if chart.id === 'aansluitingen'}
          {@const totalGc = data.gridConnections?.length ?? 0}
          <!-- TOTALEN, in the original's shape: import and export over the year as two horizontal stacked bars,
               one segment per energy carrier, with the carrier name + MWh + share written out beside them
               (chrome_p2nu40RPj7.png). The numbers are the sankey block's own per-carrier totals — the same
               figures Energie stromen draws, read as a table.
               R1: the period splits (zomer/winter, dag/nacht, week/weekend) are LIVE for electricity — sliced
               client-side out of the 35,040-quarter-hour year series, with the period boundaries measured back
               off the engine's own duration curves (see the R1 header in lib/charts.ts). Where that split cannot
               be measured — another carrier, or a run shorter than a full year — the view falls back to the YEAR
               TOTALS of the selected carrier, with one line saying why the split is absent. -->
          <div class="mb-3" class:opacity-60={dimmed}>
            {#if totShowYear}
              <!-- The split the original offers here is not built for this combination, and the label saying so
                   stands above the fallback rather than instead of it (Auke, 29 Jul). -->
              {#if totGapName}
                <NotBuiltYet name={tf('results.tot.splitName', { label: totGapName.label })} note={totGapName.gap} />
              {/if}
              {#if totYearNote}<p class="mb-2 mt-3 text-xs text-faint">{totYearNote}</p>{/if}
              <ChartPanel build={() => carrierTotalsOption(data.sankey, totCarrier)} height={H.sub} label={`${t('company.res.totals')} ${totCarrier}`} />
              <div class="totlegend">
                {#each [{ dir: t('common.import'), rows: totImportRows }, { dir: t('common.export'), rows: totExportRows }] as g (g.dir)}
                  <div>
                    <p class="totlegend__dir">{g.dir}</p>
                    {#each g.rows as r (r.key)}
                      <!-- swatch + NAME + MWh + % — the original writes all three next to the dot, and that
                           text is what carries the meaning when the hue is unreadable. -->
                      <p class="totlegend__row">
                        <span class="totlegend__dot" style={`background:var(${r.colorVar})`} aria-hidden="true"></span>
                        <span class="totlegend__name">{r.label}</span>
                        <span class="totlegend__val">{fmtMWh(r.mwh)} MWh ({fmt1(r.pct)} %)</span>
                      </p>
                    {:else}
                      <p class="totlegend__row totlegend__row--empty">{tf('results.tot.legendEmpty', { dir: g.dir.toLowerCase() })}</p>
                    {/each}
                  </div>
                {/each}
              </div>
            {:else}
              <!-- R1: de splitsing. Per periodegroep een Import- en een Export-staaf, met daaronder in woorden
                   wat er gesommeerd is en hoeveel uur dat is — zodat het getal navertelbaar is. Import en
                   Export staan op eigen asrijen (tekst draagt het verschil) en hebben eigen arcering + eigen
                   stipvorm; kleur draagt hier niets, want de drager is één en dezelfde. -->
              <ChartPanel build={() => periodSplitOption(totBuckets)} height={H.sub}
                label={`${t('company.res.totals')} ${t('carrier.electricity')} ${modeName(totPeriod)}`} />
              <div class="totlegend">
                {#each totBuckets as b (b.key)}
                  <div>
                    <p class="totlegend__dir">{b.label}</p>
                    <p class="totlegend__row">
                      <span class="totlegend__dot" style="background:var(--lux-total-electricity)" aria-hidden="true"></span>
                      <span class="totlegend__name">{t('common.import')}</span>
                      <span class="totlegend__val">{fmtMWh(b.import_MWh)} MWh ({fmt1(b.importPct)} %)</span>
                    </p>
                    <p class="totlegend__row">
                      <span class="totlegend__dot totlegend__dot--export" style="background:var(--lux-total-electricity)" aria-hidden="true"></span>
                      <span class="totlegend__name">{t('common.export')}</span>
                      <span class="totlegend__val">{fmtMWh(b.export_MWh)} MWh ({fmt1(b.exportPct)} %)</span>
                    </p>
                    <p class="totlegend__note">{b.note} · {tf('results.tot.hours', { n: Math.round(b.hours).toLocaleString('nl-NL') })}</p>
                  </div>
                {/each}
              </div>
              <p class="totlegend__note mt-2">
                {t('results.tot.shareNote')}
                {#if totClosure && (totClosure.imp != null || totClosure.exp != null)}
                  {t('results.tot.checkPrefix')}
                  {#if totClosure.imp != null}{tf('results.tot.checkImport', { pct: fmt1(totClosure.imp) })}{/if}
                  {#if totClosure.imp != null && totClosure.exp != null}{t('results.tot.checkAnd')}{/if}
                  {#if totClosure.exp != null}{tf('results.tot.checkExport', { pct: fmt1(totClosure.exp) })}{/if}.
                {/if}
                <!-- 0,001 MWh = dezelfde verwaarloosbaar-drempel die de sankey aanhoudt, zodat float-ruis
                     (de warmte-import staat op 6e-15) niet als "er is export" leest. -->
                {#if (totYear?.export_MWh ?? 0) < 0.001}{t('results.tot.noExport')}{/if}
              </p>
            {/if}
          </div>
          <p class="mb-1 text-xs text-faint">
            {totShowYear ? t('results.tot.tableSameYear') : t('results.tot.tableWholeYear')}
          </p>
          <div class="mb-2 flex flex-wrap items-center gap-2">
            <label class="relative flex-1 min-w-[160px]">
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="var(--lux-text-faint)" stroke-width="2" stroke-linecap="round" aria-hidden="true" class="pointer-events-none absolute left-2.5 top-1/2 -translate-y-1/2"><circle cx="11" cy="11" r="7"/><path d="m21 21-4.3-4.3"/></svg>
              <!-- E5 focus repair (audit §7 row 7): focus was signalled by the border turning accent and
                   nothing else — a meaning a colourblind user cannot read. outline-none is gone, so the token
                   ring (2px --lux-focus, 4.19:1 worst case) is back; the accent border stays as reinforcement. -->
              <input
                type="search"
                bind:value={gcFilter}
                placeholder={t('results.gc.filterPlaceholder')}
                aria-label={t('results.gc.filterLabel')}
                class="w-full rounded-md border border-border bg-surface py-1.5 pl-8 pr-2 text-sm text-text placeholder:text-faint focus-visible:border-accent" />
            </label>
            <span class="text-xs text-faint tabular-nums">{gcRows.length === totalGc ? totalGc : `${gcRows.length}/${totalGc}`}</span>
          </div>
          <div class="lux-scroll max-h-[280px] overflow-auto rounded-md border border-border">
            <table class="w-full border-collapse text-sm">
              <thead>
                <tr>
                  {#each [['id', t('common.connection'), 'left'], ['produced_MWh', t('results.gc.col.produced'), 'right'], ['consumed_MWh', t('common.consumption'), 'right'], ['import_MWh', t('common.import'), 'right'], ['export_MWh', t('common.export'), 'right']] as [key, label, align] (key)}
                    <th aria-sort={gcAriaSort(key)} class="sticky top-0 border-b border-border bg-surface p-0 font-semibold text-faint">
                      <!-- E5 focus repair (audit §7 row 8): focus was signalled by the label text changing
                           colour and nothing else. outline-none is gone, so the token ring is back; the
                           colour change stays as reinforcement, and the sort arrow already carries direction. -->
                      <button
                        type="button"
                        onclick={() => gcSort(key)}
                        class="flex w-full items-center gap-0.5 px-3 py-2 hover:text-text focus-visible:text-text {align === 'right' ? 'justify-end' : 'justify-start'}">
                        {label}<span class="text-accent">{gcArrow(key)}</span>
                      </button>
                    </th>
                  {/each}
                </tr>
              </thead>
              <tbody>
                {#each gcRows as g (g.id)}
                  <tr data-gcid={g.id} class="hover:bg-surface-2 {g.id === highlightId ? 'bg-accent/10' : ''}">
                    <td class="border-b border-border px-3 py-1.5 text-left tabular-nums {g.id === highlightId ? 'border-l-2 border-l-accent' : ''}">{g.id ?? '—'}</td>
                    <td class="border-b border-border px-3 py-1.5 text-right tabular-nums">{num(g.produced_MWh)}</td>
                    <td class="border-b border-border px-3 py-1.5 text-right tabular-nums">{num(g.consumed_MWh)}</td>
                    <td class="border-b border-border px-3 py-1.5 text-right tabular-nums">{num(g.import_MWh)}</td>
                    <td class="border-b border-border px-3 py-1.5 text-right tabular-nums">{num(g.export_MWh)}</td>
                  </tr>
                {:else}
                  <tr><td colspan="5" class="px-3 py-6 text-center text-xs text-faint">{tf('results.gc.noRows', { q: gcFilter })}</td></tr>
                {/each}
              </tbody>
            </table>
          </div>
        {:else if chart.id === 'sankey'}
          <p class="mb-2 text-xs text-faint">
            {t('results.sankey.caption1')} <span class="dv-key dv-key--pv">{t('chart.sankey.ownGeneration')}</span>
            {t('results.sankey.caption2')} <span class="dv-key dv-key--cat1">{t('common.export').toLowerCase()}</span>.
          </p>
          <ChartPanel build={() => sankeyOption(data.sankey)} height={H.main} label="sankey" />
        {:else if chart.id === 'netbelasting'}
          <!-- NETBELASTING. The weergave radios moved UP into the control card, where the original has them
               (chrome_jq5NvjJznv.png); what is left here is the belastingduurkromme itself and, under it, the
               two ring gauges the original puts below the curve — Max. afname and Max levering. They used to
               be plain KPI cards labelled "Piek afname"/"Piek teruglevering"; the numbers are unchanged, only
               the words and the shape now match the original. Each ring carries its own words, which is what
               keeps it readable when its colour is not. -->
          <div id="netload-panel" role="tabpanel" aria-labelledby="chart-slot-{slot}" tabindex="0">
            {#if netView === 'heatmap'}
              <!-- R4: de plaat van 12 maanden x 24 uur. De pillen staan boven in de keuzekaart (waar het
                   origineel ze heeft), dus `pills` blijft uit en de schaal komt via de prop. -->
              <NetloadHeatmap
                series_kW={data.yearBalance_kW}
                timeStep_h={data.timeParameters?.timeStep_h ?? 0.25}
                netLoad={data.netLoad}
                scale={heatScale}
                scopeLabel={t('results.net.wholeArea')}
                height={H.main} />
            {:else}
              <p class="mb-2 text-xs text-faint">{t('results.net.sortedCaption')}</p>
              <ChartPanel build={() => netLoadOption(data.netLoad, netMode)} height={H.main} label={`${t('results.chartTitle.netbelasting')} ${modeName(netMode)}`} />
              {#if netView === 'jaar'}
                <div class="gauges" class:opacity-60={dimmed}>
                  <div class="gauge">
                    <p class="gauge__label">{t('results.net.maxOfftake')}</p>
                    <div class="gauge__ring gauge__ring--delivery">
                      <span class="gauge__value">{fmt1(data.netLoad?.peakDelivery_kW)}<span class="gauge__unit">kW</span></span>
                    </div>
                  </div>
                  <div class="gauge">
                    <p class="gauge__label">{t('results.net.maxDelivery')}</p>
                    <div class="gauge__ring gauge__ring--feedin">
                      <span class="gauge__value">{fmt1(data.netLoad?.peakFeedin_kW)}<span class="gauge__unit">kW</span></span>
                    </div>
                  </div>
                </div>
              {/if}
            {/if}
          </div>
        {:else if chart.id === 'batteries'}
          {@const b = data.batteries}
          {#if !b || !((b.capacity_MWh ?? 0) > 0)}
            <!-- f_addSOC_total-guard (capaciteit <= 0 -> geen datasets, cycli "0", levensduur "-"): nette lege staat -->
            <div class="flex items-start gap-3 rounded-md border border-dashed border-border p-4">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="var(--lux-text-faint)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" class="mt-0.5 shrink-0"><rect x="2" y="7" width="17" height="10" rx="2"/><path d="M22 11v2"/></svg>
              <div>
                <p class="text-sm text-text">{t('results.bat.emptyTitle')}</p>
                <p class="mt-1 text-xs text-muted">{t('results.bat.emptyNote')}</p>
              </div>
            </div>
          {:else}
            {@const cap = batteryCapacityText(b.capacity_MWh)}
            <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-2" class:opacity-60={dimmed}>
              <KpiCard label={t('results.bat.capacity')} value={cap.value} unit={cap.unit} />
              <KpiCard label={t('results.bat.cycles')} value={fmt1f(batCycles)} context={batMode === 'jaar' ? t('results.bat.overYear') : t(batMode === 'zomer' ? 'results.bat.inSummerPeakWeek' : 'results.bat.inWinterPeakWeek')} />
              <KpiCard label={t('common.lifetime')} value={fmt2f(b.lifetime_yr)} unit={t('results.unit.year')} context={t('results.bat.lifetimeContext')} />
            </div>
            <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
              <p class="text-xs text-faint">
                {#if batMode === 'jaar'}
                  {t('results.bat.socCaption')}
                {:else}
                  {(batMode === 'zomer' ? b.summerWeek?.label : b.winterWeek?.label) ?? t('results.bat.fixedWeek')}
                {/if}
              </p>
              <SegmentedControl
                size="sm"
                ariaLabel={t('results.bat.periodGroup')}
                controls="batteries-panel"
                idPrefix="bat-tab-"
                value={batMode}
                onselect={(v) => (batMode = v as BatteryMode)}
                options={BAT_MODES.map((m) => ({ value: m.id, label: m.label }))} />
            </div>
            <div id="batteries-panel" role="tabpanel" aria-labelledby={`bat-tab-${batMode}`} tabindex="0">
              <ChartPanel build={() => batterySocOption(data.batteries, batMode)} height={H.sub} label={`${t('chart.batteries.soc')} ${modeName(batMode)}`} />
              {#if batMode !== 'jaar'}
                <p class="mb-1 mt-2 text-xs text-faint">{t('results.bat.weekLoadCaption')}</p>
                <ChartPanel build={() => batteryWeekLoadOption(batMode === 'zomer' ? data.batteries?.summerWeek : data.batteries?.winterWeek, data.netLoad)} height={H.sub} label={`${t('asset.storageElectric')} ${t('results.chartTitle.netbelasting')} ${modeName(batMode)}`} />
              {:else}
                <p class="mt-2 text-xs text-faint">{t('results.bat.yearLoadNote')}</p>
              {/if}
            </div>
          {/if}
        {:else if chart.id === 'co2'}
          {#if co2Carriers.length === 0}
            <div class="flex items-start gap-3 rounded-md border border-dashed border-border p-4">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="var(--lux-text-faint)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" class="mt-0.5 shrink-0"><path d="M3 3v18h18"/><path d="M7 14l3-3 3 3 4-5"/></svg>
              <p class="text-sm text-text">{t('results.co2.emptyTitle')}</p>
            </div>
          {:else}
            {@const fullYear = (data.timeParameters?.steps ?? 0) * (data.timeParameters?.timeStep_h ?? 0) >= 8760}
            {@const showMonthly = fullYear && (co2Effective !== 'Totaal' || co2Support === 'Monthly')}
            <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-2" class:opacity-60={dimmed}>
              <!-- f_setYearlyKPIs r.6: DecimalFormat("0.00").format(kg/1000) + " ton" -->
              <KpiCard label={t('results.co2.kpiLabel')} value={fmt2f(co2TotalKg(data.co2, co2Effective) / 1000)} unit="ton"
                       context={co2Effective === 'Totaal' ? t('results.co2.contextAll') : tf('results.co2.contextCarrier', { carrier: ecName(co2Effective) })} />
            </div>
            <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
              <!-- Drager-keuze = cb_energyCarrierSelection: actieve dragers in c_defaultOrderEC-volgorde + 'Totaal' achteraan -->
              <SegmentedControl
                layout="wrap"
                size="sm"
                ariaLabel={t('results.co2.carrierGroup')}
                controls="co2-panel"
                idPrefix="co2-tab-"
                value={co2Effective}
                onselect={(v) => co2Select(v as string)}
                options={[...co2Carriers, 'Totaal'].map((opt) => ({
                  value: opt, label: opt === 'Totaal' ? t('common.total') : ecName(opt),
                }))} />
              {#if co2Effective === 'Totaal' && fullYear}
                <!-- button_selectedSupportChart (alleen zichtbaar bij Totaal): wissel maand- <-> verdelingsweergave -->
                <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost"
                  onclick={() => (co2Support = co2Support === 'Monthly' ? 'Pie' : 'Monthly')}>
                  {co2Support === 'Monthly' ? t('results.co2.showPie') : t('results.co2.showMonthly')}
                </button>
              {/if}
            </div>
            <div id="co2-panel" role="tabpanel" aria-labelledby={`co2-tab-${co2Effective}`} tabindex="0">
              {#if showMonthly}
                <p class="mb-1 text-xs text-faint">{tf('results.co2.monthlyCaption', { suffix: co2Effective === 'Totaal' ? t('results.co2.allCarriersSuffix') : '' })}</p>
                <ChartPanel build={() => co2MonthlyOption(data.co2, co2Effective)} height={H.main} label={`${t('results.chartTitle.co2')} ${co2Effective}`} />
              {:else if co2Effective === 'Totaal'}
                <p class="mb-1 text-xs text-faint">{t('results.co2.pieCaption')}</p>
                <ChartPanel build={() => co2PieOption(data.co2)} height={H.main} label={`${t('results.chartTitle.co2')} ${t('common.allCarriers')}`} />
              {/if}
            </div>
          {/if}
        {:else if chart.id === 'energyCosts'}
          {#if !data.costs?.energy || ecCarriers.length === 0}
            <div class="flex items-start gap-3 rounded-md border border-dashed border-border p-4">
              <p class="text-sm text-text">{t('results.costs.noCarrierData')}</p>
            </div>
          {:else}
            {@const tot = energyCostsTotals(data.costs?.energy, ecEffective)}
            <!-- f_setYearlyKPIs r.31-35: "€ " + #,##0 van import / export / netto -->
            <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={dimmed}>
              <KpiCard label={t('results.costs.importCosts')} value={fmtEur(tot.imp)} context={t('results.costs.importContext')} />
              <KpiCard label={t('results.costs.exportRevenue')} value={fmtEur(tot.exp)} context={t('results.costs.exportContext')} />
              <KpiCard label={t('results.costs.netEnergy')} value={fmtEur(tot.net)} context={t('results.costs.netContext')} />
            </div>
            <!-- cb_energyCarrierSelection (f_initializeECSelectionComboBox): actieve dragers in vaste volgorde + 'Totaal' -->
            <div class="mb-2">
              <SegmentedControl
                layout="wrap"
                size="sm"
                ariaLabel={t('results.costs.carrierGroup')}
                controls="energycosts-panel"
                idPrefix="ec-tab-"
                value={ecEffective}
                onselect={(v) => (ecSel = v as string)}
                options={[...ecCarriers, 'Totaal'].map((opt) => ({
                  value: opt, label: opt === 'Totaal' ? t('common.total') : ecName(opt),
                }))} />
            </div>
            <div id="energycosts-panel" role="tabpanel" aria-labelledby={`ec-tab-${ecEffective}`} tabindex="0">
              {#if fullYear}
                <!-- f_setChartEnergyCostsValues r.381: maandgrafiek alleen bij een run van >= 8760 uur -->
                <p class="mb-1 text-xs text-faint">{t('results.costs.monthlyCaption')}</p>
                <ChartPanel build={() => energyCostsOption(data.costs?.energy, ecEffective)} height={H.main} label={`${t('results.chartTitle.energyCosts')} ${ecEffective}`} />
              {/if}
            </div>
          {/if}
        {:else if chart.id === 'capexOpex'}
          {#if !data.costs?.capexOpex || capexServed.length === 0}
            <div class="flex items-start gap-3 rounded-md border border-dashed border-border p-4">
              <p class="text-sm text-text">{t('results.costs.noAssetData')}</p>
            </div>
          {:else}
            {@const co = capexOpexKpis(capexFiltered, assetEffective)}
            <!-- The original opens its 15-checkbox asset dialog from this banner ("Klik hier om de CAPEX en
                 OPEX berekening te configureren", chrome_T5NZ95YIuS.png). R2 built it: CapexConfigModal.svelte.
                 The banner stays exactly where it was, so the click chain is the original's. -->
            <button
              type="button"
              class="capexcfg"
              aria-expanded={capexConfigOpen}
              onclick={() => (capexConfigOpen = !capexConfigOpen)}>
              {t('results.capex.configure')}
            </button>
            <!-- In words, always visible: what the dialog is currently doing to the four KPI cards. Without
                 this line an un-ticked asset would silently lower a euro amount. -->
            {#if assetTypes.length < capexServed.length}
              <p class="mb-2 text-xs text-faint" data-testid="capex-filter-note">
                {tf('results.capex.filterNote', {
                  on: assetTypes.length,
                  total: capexServed.length,
                  off: capexServed.length - assetTypes.length,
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
            <!-- cb_assetSelection (f_initializeAssetSelectionButtons): actieve assets in vaste volgorde + 'Totaal'; startselectie = Totaal -->
            <div class="mb-2">
              <SegmentedControl
                layout="wrap"
                size="sm"
                ariaLabel={t('results.capex.assetGroup')}
                controls="capexopex-panel"
                idPrefix="asset-tab-"
                value={assetEffective}
                onselect={(v) => (assetSel = v as string)}
                options={[...assetTypes, 'Totaal'].map((opt) => ({
                  value: opt, label: opt === 'Totaal' ? t('common.total') : assetName(opt),
                }))} />
            </div>
            <!-- f_setYearlyKPIs (ChartCAPEXAndOPEX r.204-221): levensduur + CAPEX/OPEX per jaar en over de levensduur;
                 bij 'Totaal' is de levensduur vast 20 jaar (r.191-197, bewuste keuze origineel) -->
            <div id="capexopex-panel" role="tabpanel" aria-labelledby={`asset-tab-${assetEffective}`} tabindex="0"
                 class="grid grid-cols-[repeat(auto-fit,minmax(150px,1fr))] gap-2" class:opacity-60={dimmed}>
              <KpiCard label={t('results.capex.lifetime')} value={fmt2f(co.lifetime_yr)} unit={t('results.unit.year')}
                       context={t(assetEffective === 'Totaal' ? 'results.capex.lifetimeTotal' : 'results.capex.lifetimeCatalogue')} />
              <KpiCard label="CAPEX" value={fmtEur(co.capex_eurpyr)} unit={t('results.unit.perYear')} context={tf('results.capex.overLifetime', { eur: fmtEur(co.capexTotal_eur) })} />
              <KpiCard label="OPEX" value={fmtEur(co.opex_eurpyr)} unit={t('results.unit.perYear')} context={tf('results.capex.overLifetime', { eur: fmtEur(co.opexTotal_eur) })} />
              <KpiCard label="CAPEX & OPEX" value={fmtEur(co.combined_eurpyr)} unit={t('results.unit.perYear')} context={tf('results.capex.overLifetime', { eur: fmtEur(co.combinedTotal_eur) })} />
            </div>
          {/if}
        {:else if chart.id === 'gto'}
          <!-- G5-F1 / ChartGTO f_setGTOBarChart_noOriginalRapidRun (r.163-216), model scope: het gebied als
               ÉÉN groep. hasOriginalRun is getrouw false — er is geen baseline-run op modelniveau, en dat is
               precies het geval dat deze grafiek tekent. -->
          {#if !data.gto}
            <p class="p-4 text-sm text-muted">{t('results.gto.empty')}</p>
          {:else}
            {@const sv = gtoSaving(data.gto)}
            <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(150px,1fr))] gap-2" class:opacity-60={dimmed}>
              <KpiCard label={t('results.gto.delivery')} value={fmt1f(data.gto.gtoDelivery_kW)} unit="kW"
                       context={t('results.gto.deliveryContext')} />
              <KpiCard label={t('chart.gto.sumIndividual')} value={fmt1f(data.gto.peakIndividualDelivery_kW)} unit="kW"
                       context={tf('results.gto.members', { n: data.gto.memberCount ?? 0 })} />
              <KpiCard label={t('chart.gto.coincidentPeak')} value={fmt1f(data.gto.peakCollectiveDelivery_kW)} unit="kW" />
              <KpiCard label={t('results.gto.saving')} value={fmt1f(sv.kW)} unit="kW"
                       context={tf('results.gto.savingContext', { pct: fmt1f(sv.pct) })} good={sv.kW > 0} />
            </div>
            <ChartPanel build={() => gtoOption(data.gto)} height={H.main} label="GTO" />
          {/if}
        {:else if chart.id === 'gelijktijdigheid'}
          <!-- G5-F1 / ChartGelijktijdigheid f_setElectricityBalanceChartYear (r.487-542). -->
          {#if !data.gelijktijdigheid}
            <p class="p-4 text-sm text-muted">{t('results.gelijk.empty')}</p>
          {:else}
            <ChartPanel build={() => gelijktijdigheidOption(data.gelijktijdigheid)} height={H.main} label={t('results.chartTitle.gelijktijdigheid')} />
            <p class="mt-1 text-xs text-faint">
              {t('results.gelijk.note')}
              {#if data.gelijktijdigheid.batteryPresent}{t('results.gelijk.battery')}{/if}
            </p>
          {/if}
        {:else if chart.id === 'connectionCosts' || chart.id === 'totalCosts'}
          {#if data.costs?.tariffsAvailable !== true}
            <!-- Faithful WW/LIANDER-gedrag: geen tariefblad voor deze netbeheerder -> chart niet ondersteund
                 (AVGC_data/Functions.java r.175: "No gridOperatorTariffs sheet found ... -> Connection costs
                 chart won't be supported."; het tariefblad bestaat alleen voor ENEXIS 2025 = bedrijventerrein). -->
            <div class="flex items-start gap-3 rounded-md border border-dashed border-border p-4">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="var(--lux-text-faint)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" class="mt-0.5 shrink-0"><circle cx="12" cy="12" r="9"/><path d="M12 8v4M12 16h.01"/></svg>
              <div>
                <p class="text-sm text-text">{t('results.conn.noTariffsTitle')}</p>
                <p class="mt-1 text-xs text-muted">{t('results.conn.noTariffsNote')}</p>
              </div>
            </div>
          {:else if !highlightId}
            <!-- f_activateChartBlocker (UI_Results r.1070-1091) met supportedResultScopes = [GRIDCONNECTION]:
                 "- één aansluiting". Deze grafieken bestaan in het origineel alleen op aansluiting-niveau. -->
            <div class="flex items-start gap-3 rounded-md border border-dashed border-border p-4">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="var(--lux-text-faint)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" class="mt-0.5 shrink-0"><path d="M12 2v20M2 12h20"/></svg>
              <div>
                <p class="text-sm text-text">{t('results.conn.needGcTitle')}</p>
                <p class="mt-1 text-xs text-muted">{tf('results.conn.needGcNote', { what: t(chart.id === 'totalCosts' ? 'results.conn.whatTotal' : 'results.conn.whatConnection') })}</p>
              </div>
            </div>
          {:else if !gcKnown}
            <p class="p-4 text-sm text-muted">{tf('results.conn.notAGc', { id: highlightId ?? '' })}</p>
          {:else if gcCostsBusy}
            <p class="p-4 text-sm text-faint">{tf('results.conn.loading', { id: highlightId ?? '' })}</p>
          {:else if gcCostsErr}
            <p class="p-4 text-sm text-muted">{tf('results.conn.loadError', { err: gcCostsErr ?? '' })}</p>
          {:else if !gcCosts || gcCostsFor !== highlightId || (chart.id === 'connectionCosts' ? !gcCosts.connection : !gcCosts.total)}
            <p class="p-4 text-sm text-muted">{tf('results.conn.noResults', { id: highlightId ?? '' })}</p>
          {:else if chart.id === 'connectionCosts'}
            {@const cc = gcCosts.connection}
            <!-- f_setYearlyKPIs (ChartConnectionCosts r.230-248): de vier jaarcomponenten + totaal -->
            <p class="mb-2 text-xs text-faint">{t('results.conn.gcLabel')} <span class="text-text tabular-nums">{highlightId}</span></p>
            <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={dimmed}>
              <KpiCard label={t('results.conn.physical')} value={fmtEur(cc?.physical_eurpyr)} unit={t('results.unit.perYear')} />
              <KpiCard label={t('results.conn.fixedContract')} value={fmtEur(cc?.contract_eurpyr)} unit={t('results.unit.perYear')} />
              <KpiCard label={t('results.conn.transport')} value={fmtEur(cc?.transport_eur)} unit={t('results.unit.perYear')} context={t('results.conn.transportContext')} />
              <KpiCard label={t('results.conn.monthlyPeaks')} value={fmtEur(cc?.peak_eur)} unit={t('results.unit.perYear')} />
              <KpiCard label={t('common.total')} value={fmtEur(cc?.total_eur)} unit={t('results.unit.perYear')} />
            </div>
            {#if fullYear}
              <!-- f_setChartConnectionCosts r.35: maandgrafiek alleen bij een run van >= 8760 uur -->
              <p class="mb-1 text-xs text-faint">{t('results.conn.monthlyCaption')}</p>
              <ChartPanel build={() => connectionCostsOption(gcCosts?.connection)} height={H.main} label={`${t('results.chartTitle.connectionCosts')} ${highlightId}`} />
            {/if}
          {:else}
            {@const tc = gcCosts.total}
            <!-- f_setChartTotalCosts r.19-35: drie jaarposten + som; pie f_setPieChart r.68-76 -->
            <p class="mb-2 text-xs text-faint">{t('results.conn.gcLabel')} <span class="text-text tabular-nums">{highlightId}</span></p>
            <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={dimmed}>
              <KpiCard label={t('chart.totalCosts.energy')} value={fmtEur(tc?.energy_eurpyr)} unit={t('results.unit.perYear')} />
              <KpiCard label={t('common.gridConnectionCosts')} value={fmtEur(tc?.connection_eurpyr)} unit={t('results.unit.perYear')} />
              <KpiCard label="CAPEX & OPEX" value={fmtEur(tc?.capexOpex_eurpyr)} unit={t('results.unit.perYear')} />
              <KpiCard label={t('common.totalCosts')} value={fmtEur(tc?.total_eurpyr)} unit={t('results.unit.perYear')} />
            </div>
            <ChartPanel build={() => totalCostsOption(gcCosts?.total)} height={H.main} label={`${t('common.totalCosts')} ${highlightId}`} />
          {/if}
        {/if}
      </Panel>
    {:else}
      <!-- gr_chartBlocker analogue: the chart exists in the organization, data volgt uit de engine -->
      <div class="lux-panel flex items-start gap-3 border-dashed p-4 opacity-90" data-testid="chart-blocked">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="var(--lux-text-faint)" stroke-width="2" aria-hidden="true" class="mt-0.5 shrink-0"><path d="M3 3v18h18"/><path d="M7 14l3-3 3 3 4-5"/></svg>
        <div>
          <div class="font-heading text-sm font-semibold">{t(chart.titleKey)} — {t('results.blocked.title')}</div>
          <p class="mt-1 text-xs text-muted">{t(chart.noteKey)}</p>
          <p class="mt-1 text-xs text-faint">{t('results.chart.sourcePrefix')}{chart.source} · {t('results.chart.noEngineData')}</p>
        </div>
      </div>
    {/if}
  {/if}
  </div>
  </div>
</div>

<style>
  /* ============================================================================================
     E5 — results + charts skin. Tokens only; lux-tokens.css / lux-components.css / dataviz-tokens.css
     are frozen after E1 and none of them is touched from here.
     ============================================================================================ */

  /* ============================================================================================
     Z2 — the ORIGINAL's right column, in its own order (plan "Svelte UI in the AnyLogic order").
     Every colour below is a token; the --lux-tabbar-, --lux-tabrow- and --lux-cta-bg values were
     measured off the original's pixels and put in lux-tokens.css by the skeleton unit, which is
     frozen for this zone. Nothing here writes a hex.
     ============================================================================================ */

  /* ---- Smaakronde 2: één vlak voor titel + kerngetallen-knop + kerngetallen + grafiek. Zelfde recept
     als .lux-panel (surface + border + radius-lg + shadow-1). De geneste Panel-component
     (section.lux-panel) verliest zijn eigen chrome én zijn eigen padding zodat er één oppervlak leest en
     de grafiek de volle breedte van dat vlak krijgt (zie de twee regels hieronder); het geblokkeerde-
     grafiek-blok (div.lux-panel met border-dashed) houdt zijn gestippelde eerlijkheidsrand bewust. */
  .resultsurface {
    background: var(--lux-surface);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-lg);
    box-shadow: var(--lux-shadow-1);
    padding: var(--lux-space-3);
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-3);
  }
  .resultsurface :global(section.lux-panel) {
    background: transparent;
    border: none;
    box-shadow: none;
  }

  /* A-47, cue two: the "verouderd" tag above the results. Copied value for value from CompanyPanel's
     `.stale-tag`, so the two screens print the same badge. `flex: none` + `align-self` keep it to its own
     width inside the column, and the dashed border is a SHAPE cue — it survives greyscale. */
  .stale-tag {
    flex: none;
    align-self: flex-start;
    margin: 0;
    padding: 0 var(--lux-space-1_5);
    border: 1px dashed var(--lux-border-strong);
    border-radius: var(--lux-radius-sm);
    font-size: var(--lux-text-xs);
    font-weight: 700;
    letter-spacing: 0.04em;
    text-transform: uppercase;
    color: var(--lux-text-muted);
  }

  /* A-47 defect 8 — THE CHART CANVASES DIM WITH THE TILES. One rule reaches every chart on this screen,
     because ChartPanel and NetloadHeatmap both carry `.lux-chart-host` on their outer box: no chart can be
     forgotten, and a chart added tomorrow is covered the day it is added. The live view has no such host,
     so it never dims — and `is-stale` is not even set while it is on screen (see `dimCharts`).
     THE SECOND RULE UNDOES A DOUBLE DIM. Five of the existing `opacity-60` wrappers already contain a
     chart, and 0.6 x 0.6 = 0.36 would make those few charts read as disabled instead of out of date. Inside
     such a wrapper the host keeps its own opacity at 1 and inherits the wrapper's 0.6 — so every chart on
     the screen lands on exactly the same 0.6 as every tile, whichever way it got there. */
  #results-tabpanel.is-stale :global(.lux-chart-host) { opacity: 0.6; }
  #results-tabpanel.is-stale :global(.opacity-60 .lux-chart-host) { opacity: 1; }

  /* A-47 defect 3 — a failed run's own line, beside the button that started it. Same shape as the company
     screen's rejection line: the engine's sentence, and a way to dismiss it that leaves the queue alone. */
  .runerr {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: var(--lux-space-2);
    margin-bottom: var(--lux-space-3);
    padding: var(--lux-space-2) var(--lux-space-3);
    border: 1px solid var(--lux-danger-fg);
    border-radius: var(--lux-radius-md);
    background: var(--lux-danger-bg);
  }
  .runerr p { margin: 0; font-size: var(--lux-text-xs); color: var(--lux-danger-fg); }

  /* A-47, the live view's exception: it keeps playing, and says which run it is playing. Not dimmed —
     the reasoning is in the markup, at the LiveSimControls block. */
  .livenote {
    display: flex;
    align-items: flex-start;
    gap: var(--lux-space-1_5);
    margin-bottom: var(--lux-space-2);
    padding: var(--lux-space-1_5) var(--lux-space-2);
    border: 1px dashed var(--lux-border-strong);
    border-radius: var(--lux-radius-sm);
    font-size: var(--lux-text-xs);
    line-height: 1.35;
    color: var(--lux-text-muted);
  }
  /* ...and its INNER PADDING goes with the chrome (Peter, 29 Jul: "de grafieken zijn weer smaller
     geworden", Auke: "200 % eens"). Panel wraps whatever it is given in a `p-4` box. That box made sense
     when Panel was a card of its own; inside .resultsurface it is a SECOND inset on top of this card's own
     12 px, so every chart sat 16 px further in than the title above it and paid 32 px of width for a border
     that is not even drawn any more. Measured on the chart track: narrow rail (--lux-rail-right-w 440 px)
     378 -> 410 px, wide rail (--lux-rail-right-w-wide 600 px) 538 -> 570 px. The chart's left edge now lines
     up with .charthead__title and the kerngetallen-knop, which is what it should have done all along.
     Only the SECTION's own content box is emptied: the dashed "nog geen data" block is a div.lux-panel and
     keeps its p-4, exactly as it keeps its dashed border in the rule above. `:not(.lux-panel-head)` guards
     the header row Panel renders when it is given a title — ResultsPanel never gives it one, but a future
     call that does must not lose its header padding to this rule. */
  .resultsurface :global(section.lux-panel > div:not(.lux-panel-head)) { padding: 0; }

  /* ---- The tab bar. A-40, Auke's LIVE correction of 27 Jul, which replaces the earlier reading of the
     same card. His words: "de ACTIEVE TAB moet dezelfde kleur hebben als de ruimte er onder en de niet
     actieve tabs moeten Teal blijven. Nu heb je het precies andersom veranderd."
     So: the BAND stays teal (--lux-tabbar-bg) and the INACTIVE tabs stay teal with white ink, exactly as
     the original has them; only the ACTIVE tab changes — it drops the white card (--lux-tabbar-active-bg)
     and takes --lux-tabrow-bg, the SAME fill as the sub-tab row directly beneath it, so the chosen tab and
     the space under it read as one shape. That merge is the whole point: the hairline that used to sit
     between band and pill row is gone (see .pillband--slots), so nothing cuts the two apart.

     WHAT CARRIES THE SELECTION (standing rule — colour is never the only carrier):
       1. the merge itself — the open tab and the row below it are one continuous surface, the classic
          "this tab is open" cut-out, readable with every hue removed,
       2. the card lifts off the band (top shadow), so it is a raised shape, not a painted rectangle,
       3. weight 800 against 600,
       4. a real luminance step against the band, in both themes.
     MEASURED (WCAG 2.x, on the exact token hexes; light | dark):
       band --lux-tabbar-bg                       #008080 | #008080 (dark inherits)
       inactive label --lux-tabbar-fg on the band #ffffff on #008080 =  4.77:1 | 4.77:1   (AA)
       active card --lux-tabrow-bg                #efefef | #0b3436
       active label --lux-text on that card       #1d1d1b on #efefef = 14.68:1 | #f4f3f0 on #0b3436 = 12.14:1 (AAA)
       active card AGAINST the band (luminance)   4.15:1 | 2.82:1  — a visible step both ways, and cue 1-3
                                                  stand on their own if it is not seen.
     --lux-text is used for the active ink rather than --lux-tabbar-active-fg (#1d1d1b, fixed in both
     themes): on the DARK theme's card (#0b3436) that fixed dark ink would measure 1.24:1, i.e. invisible.
     --lux-text flips with the theme, so the ink is dark on the light grey and light on the dark petrol —
     which is also exactly what the sub-tab row under it does, keeping the merge honest.
     lux-tokens.css is another unit's file and is not touched from here. */
  .tabbar {
    /* flex: none — the root is `flex h-full flex-col`, so without this the band is squashed by the chart
       below it and `overflow: hidden` cuts the tab labels in half (measured: 13.7 px band, 18 px labels). */
    flex: none;
    display: flex;
    align-items: stretch;
    gap: 2px;
    padding: 3px 3px 0;
    background: var(--lux-tabbar-bg);
    /* 10px = --lux-radius-md. Attachment — the band's bottom edge butts the card below, so only the
       two top corners are rounded and the joined bottom edge stays straight. */
    border-radius: 10px 10px 0 0;
    overflow: hidden;
  }
  .tabbar__tab {
    flex: 1 1 0;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: var(--lux-space-2);
    padding: 9px var(--lux-space-2);
    border: 0;
    /* 6px = --lux-radius-sm, one step smaller than the band. A tab sits ON the card below it, so
       only its two top corners are rounded. */
    border-radius: 6px 6px 0 0;
    background: transparent;
    /* A-40 correction: the band is teal again, so the inactive label and its mark are white — the
       original's own pair, 4.77:1 = AA, identical in both themes because the band does not flip. */
    color: var(--lux-tabbar-fg);
    font: 600 var(--lux-text-sm)/1 var(--lux-font-heading);
    cursor: pointer;
    transition: background var(--lux-transition), color var(--lux-transition), box-shadow var(--lux-transition);
  }
  .tabbar__tab:hover:not(.tabbar__tab--on) { background: rgb(255 255 255 / 0.18); }
  /* A-40 correction (Auke, 27 Jul): the ACTIVE tab takes the fill of the row beneath it, so tab and row
     become one surface. No ring and no bottom edge — a line there would cut exactly the join he asked
     for. The lift is a shadow going UP only, which leaves the bottom join clean. */
  .tabbar__tab--on {
    background: var(--lux-tabrow-bg);
    color: var(--lux-text);
    font-weight: 800;
    box-shadow: 0 -2px 4px rgb(0 0 0 / 0.22);
  }
  .tabbar__icon { display: inline-flex; flex: none; }
  .tabbar__label { white-space: nowrap; }

  /* ---- The grey "Klik hier om een jaar door te rekenen" banner and its busy twin. */
  .cta {
    flex: none;
    display: flex;
    align-items: center;
    gap: var(--lux-space-3);
    /* cancels the column's 12px flex gap, so the banner hangs straight off the tab bar the way the
       original's does — it sits in the control card's own slot there. */
    margin-top: calc(-1 * var(--lux-space-3));
    padding: var(--lux-space-4);
    background: var(--lux-cta-bg);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-md);
    color: var(--lux-brand-black);
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-sm);
    line-height: 1.35;
  }
  .cta__mark { flex: none; display: inline-flex; }
  .cta__note { display: block; margin-top: 2px; font-size: var(--lux-text-xs); opacity: 0.75; }
  .cta--busy { justify-content: center; }

  /* ── A-47: the banner is now a button, with the ghost "put everything back" beside it ──────────────────
     The row carries the negative margin that used to sit on `.cta`, so the block still hangs straight off
     the tab bar; the button inside it drops that margin and stretches. Everything else about `.cta` is
     untouched — same fill, same border, same type — because the banner had to keep its look. */
  .ctarow {
    flex: none;
    display: flex;
    align-items: stretch;
    gap: var(--lux-space-2);
    margin-top: calc(-1 * var(--lux-space-3));
  }
  .ctarow .cta {
    flex: 1 1 auto;
    margin-top: 0;
    text-align: left;
    cursor: pointer;
    transition: border-color 120ms ease, box-shadow 120ms ease;
  }
  .ctarow .cta:hover { border-color: var(--lux-accent-border); box-shadow: var(--lux-shadow-1); }
  .ctarow .cta:focus-visible { outline: 2px solid var(--lux-accent); outline-offset: 2px; }
  .ctarow .cta:disabled { cursor: default; opacity: 0.6; }
  .cta__discard { flex: none; align-self: center; }
  .cta__spinner {
    flex: none;
    width: 16px; height: 16px;
    border: 2px solid var(--lux-border-strong);
    border-top-color: var(--lux-accent-fill);
    border-radius: var(--lux-radius-full);
    animation: lux-spin 900ms linear infinite;
  }
  @keyframes lux-spin { to { transform: rotate(360deg); } }
  @media (prefers-reduced-motion: reduce) { .cta__spinner { animation-duration: 0.01ms; } }

  /* ---- The control card: pill band on top, the selected chart's radio chains under it. */
  .ctrlcard {
    /* flex: none, same reason as .tabbar: the pill band and the radio chains must never be shrunk away. */
    flex: none;
    background: var(--lux-surface);
    border: 1px solid var(--lux-accent-border);
    border-top: 0;
    /* 10px = --lux-radius-md. This card hangs off the tab bar above it, so its two top corners stay
       straight where they meet the band; only the two bottom corners are rounded. */
    border-radius: 0 0 10px 10px;
    /* same trick as .cta: cancel the column's 12px flex gap so the card hangs straight off whatever is
       above it (the tab bar, or the banner when one is showing). */
    margin-top: calc(-1 * var(--lux-space-3));
    overflow: hidden;
  }
  .pillband {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: var(--lux-space-1_5);
    padding: var(--lux-space-2) var(--lux-space-3);
    background: var(--lux-tabrow-bg);
  }
  /* A-40 correction: NO rule between the band and this row. The active tab now carries this row's own
     fill, and the two are meant to read as one surface — a hairline here would draw the line straight
     under the open tab and undo the merge Auke asked for. */

  /* A-42 — ONE menu, and it WRAPS. Every chart of the mode is a button of the same size in the same strip;
     when the words no longer fit the rail the strip runs onto a second line, and every button on that
     second line is the equal of the ones above it. What this replaced was six buttons plus a separate
     indented row behind a dashed rule, which existed only to hold the charts a six-button ceiling pushed
     out — a ceiling the original had because its buttons were canvas shapes it could not add to while
     running. Nothing here has that ceiling, so the split is gone and the arithmetic that used to keep six
     labels on one line went with it.
     Natural widths, left-aligned, exactly as the original draws its pill row — NOT stretched to the full
     width, because a mode with one chart (Duurzaamheid) would then show one segment the width of the rail.
     Labels come from t(); none is written here. */
  .pillband--slots :global(.seg) { flex: 0 1 auto; min-width: 0; max-width: 100%; }
  .pillband--slots :global(.seg > div) { min-width: 0; }
  .pillband--slots :global(.seg .seg__btn) {
    min-width: 0;
    padding-left: var(--lux-space-2);
    padding-right: var(--lux-space-2);
  }
  .pillband--slots :global(.seg .seg__label) { min-width: 0; }
  /* A2 (Auke, 26 Jul): the round teal sub-pills are gone. The row is a SegmentedControl — the same
     connected square choice-list as the header — so .pill / .lradio and their variants have no markup
     left to style and were deleted rather than left to rot. */

  /* ---- The radio chains, in the original's stacked rows: a group word, then the options. */
  .radioarea {
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-1_5);
    padding: var(--lux-space-3);
  }
  .radioarea__actions { display: flex; justify-content: flex-end; }
  .radioarea__empty { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  .radiorow { display: flex; flex-wrap: wrap; align-items: baseline; gap: var(--lux-space-2); }
  /* A-40: a row whose group word is off the screen. No 84px gutter to reserve, so the strip starts at the
     left edge of the card and the rows read as one stack of choices. */
  .radiorow--bare { align-items: center; }
  .radiorow__label {
    flex: none;
    min-width: 84px;
    font-size: var(--lux-text-xs);
    font-weight: 700;
    color: var(--lux-text-faint);
  }

  /* ---- The big blocky chart title, ABOVE the card, as the original writes it.
     NOTE, measured: HolonBLOCK2CAPS covers 150 codepoints and has no U+2082, so the subscript 2 of
     "CO₂-uitstoot" falls back per glyph (it already does in HOLONline2 body text — 168 codepoints,
     also no U+2082). Listed for a later sitting, not fixable from inside this unit. */
  .charthead {
    display: flex;
    align-items: center;
    gap: var(--lux-space-2);
    margin-top: var(--lux-space-2);
  }
  /* A-40 (Auke, 27 Jul): the right column's chart title must be the SAME SIZE as the left column's
     section titles (SCENARIO / TYPES) and in the same teal. Those are ControlPanel's `.z1-heading`:
     `font: 400 var(--lux-text-lg)/1.1 var(--lux-font-display)`, letter-spacing 0.05em, uppercase,
     colour --lux-accent. Every one of those five values is copied here, so the two columns now write
     their headings identically. Size therefore drops 24px -> 18px and weight 600 -> 400.
     Contrast of --lux-accent on --lux-surface, computed on the exact hexes: light #006b70 on #ffffff
     6.29:1, dark #3aacb1 on #1d1d1b 6.20:1 — both over AA (4.5:1) even judged as normal-size text. */
  .charthead__title {
    font: 400 var(--lux-text-lg)/1.1 var(--lux-font-display);
    text-transform: uppercase;
    letter-spacing: 0.05em;
    color: var(--lux-accent);
  }
  /* De knop die de kerngetallen open- en dichtzet. Klein en rustig: hij mag de grafiek niet beconcurreren,
     maar draagt zijn betekenis volledig in woorden (tonen/verbergen) plus de draaiende chevron. */
  .kpitoggle {
    display: inline-flex;
    align-items: center;
    gap: var(--lux-space-1_5);
    padding: var(--lux-space-1) var(--lux-space-2);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-full);
    background: var(--lux-surface);
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-xs);
    font-weight: 600;
    color: var(--lux-text-muted);
    cursor: pointer;
  }
  .kpitoggle:hover { border-color: var(--lux-accent-border); color: var(--lux-accent-strong); }
  .kpitoggle:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: 2px; }
  .kpitoggle__chev { transition: transform var(--lux-transition); }
  .kpitoggle__chev--open { transform: rotate(180deg); }

  /* ---- The two ring gauges under the belastingduurkromme (Max. afname / Max levering).
     The ring is a full circle in the original too — decoration, not an arc reading — so the NUMBER and
     the WORD above it carry the meaning and the colour is the third cue only. */
  .gauges { display: flex; flex-wrap: wrap; justify-content: center; gap: var(--lux-space-6); margin-top: var(--lux-space-4); }
  .gauge { text-align: center; }
  .gauge__label {
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-sm);
    color: var(--lux-text-muted);
    margin-bottom: var(--lux-space-2);
  }
  .gauge__ring {
    display: grid;
    place-items: center;
    width: 104px; height: 104px;
    border-radius: var(--lux-radius-full);
    border: 5px solid var(--lux-border-strong);
  }
  .gauge__ring--delivery { border-color: var(--lux-gauge-delivery); }
  .gauge__ring--feedin { border-color: var(--lux-gauge-feedin); }
  .gauge__value {
    font: 400 var(--lux-text-lg)/1 var(--lux-font-display);
    font-variant-numeric: tabular-nums;
    color: var(--lux-text);
  }
  .gauge__unit { font-family: var(--lux-font-body); font-size: var(--lux-text-xs); margin-left: 3px; }

  /* ---- TOTALEN legend: swatch + NAME + MWh + share, exactly the three things the original prints. */
  .totlegend { display: grid; grid-template-columns: repeat(auto-fit, minmax(190px, 1fr)); gap: var(--lux-space-3); margin-top: var(--lux-space-2); }
  .totlegend__dir { font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-text-muted); }
  .totlegend__row { display: flex; align-items: baseline; gap: var(--lux-space-1_5); font-size: var(--lux-text-xs); color: var(--lux-text-muted); }
  .totlegend__row--empty { color: var(--lux-text-faint); font-style: italic; }
  /* Legend dot, 9x9px, and its sibling below is a circle. The square-vs-circle contrast between
     these two IS the cue, so neither shape may drift. */
  .totlegend__dot { flex: none; width: 9px; height: 9px; border-radius: 2px; border: 1px solid var(--lux-border-strong); }
  .totlegend__name { color: var(--lux-text); }
  .totlegend__val { margin-left: auto; font-variant-numeric: tabular-nums; }
  /* R1: bij de periode-splitsing is er één drager, dus staan Import en Export in DEZELFDE kleur. Het verschil
     zit in de tekst ("Import"/"Export"), in de arcering van de staaf, en hier in de VORM van de stip:
     import = vierkantje, export = rondje. Kleur draagt niets. */
  .totlegend__dot--export { border-radius: 50%; }
  .totlegend__note {
    margin-top: var(--lux-space-1);
    font-size: var(--lux-text-xs);
    color: var(--lux-text-faint);
  }

  /* ---- The CAPEX/OPEX configure banner (the original's clickable grey strip). */
  .capexcfg {
    display: block;
    width: 100%;
    margin-bottom: var(--lux-space-2);
    padding: var(--lux-space-2) var(--lux-space-3);
    background: var(--lux-cta-bg);
    border: 1px solid var(--lux-border);
    border-radius: var(--lux-radius-sm);
    color: var(--lux-brand-black);
    font: 600 var(--lux-text-xs)/1.3 var(--lux-font-body);
    cursor: pointer;
  }
  .capexcfg:hover { border-color: var(--lux-accent-border); }

  /* The prose that keys a chart series. These eight spans set their --dv-* colour in an inline style
     attribute (E0 audit §2.6): the token was already right, the inline attribute was the defect. Now classes
     — and each one also
     carries a SWATCH, hatched at the same angle as that series' ECharts decal where the series has one
     (charts.ts DECAL[0] = 45°, DECAL[1] = 135°). So the word is tied to its bar by SHAPE; colour is
     reinforcement, never the carrier (Auke is colourblind, DESIGN.md §0.3). */
  .dv-key { font-weight: 600; }
  .dv-key::before {
    content: '';
    display: inline-block;
    width: 9px;
    height: 9px;
    margin-right: var(--lux-space-1);
    vertical-align: -1px;
    /* 9x9px chart-key swatch whose hatching has to match the ECharts decal one-for-one, so its
       shape must stay as plain as the bar it stands for. */
    border-radius: 2px;
    background-color: currentColor;
  }
  /* The stripe is the panel surface, so the chip reads as a cut-out in both themes and no colour literal
     is introduced. Angle, not ink, is what has to match the bar. */
  .dv-key--h1::before {
    background-image: repeating-linear-gradient(45deg, var(--lux-surface) 0 1.5px, transparent 1.5px 4px);
  }
  .dv-key--h2::before {
    background-image: repeating-linear-gradient(-45deg, var(--lux-surface) 0 1.5px, transparent 1.5px 4px);
  }
  .dv-key--batt { color: var(--dv-batt); }
  .dv-key--cap  { color: var(--dv-cap); }
  .dv-key--cat1 { color: var(--dv-cat-1); }
  .dv-key--cat4 { color: var(--dv-cat-4); }
  .dv-key--pv   { color: var(--dv-pv); }
</style>
