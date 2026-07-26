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
  import Panel from './Panel.svelte'
  import KpiCard from './KpiCard.svelte'
  import ChartPanel from './ChartPanel.svelte'
  import InfoPopover from './InfoPopover.svelte'
  import NotBuiltYet from './NotBuiltYet.svelte'
  import SegmentedControl from './SegmentedControl.svelte'
  import CapexConfigModal from './CapexConfigModal.svelte'
  import NetloadHeatmap from './NetloadHeatmap.svelte'
  import { HEAT_SCALES, type HeatScaleId } from '../netloadHeatmap.js'
  import { defaultIncludedAssets, filterCapexOpex, includedAssetTypes, servedAssetKeys } from '../capexAssets'
  import { CHART_INFO } from '../chartInfo.js'
  import { rovingTabs } from '../tablist.js'
  import { t } from '../i18n/labels'
  import { yearBalanceOption, weekOption, weekSeriesOption, sankeyOption, netLoadOption,
    carrierTotalsOption, carrierTotals,
    batterySocOption, batteryWeekLoadOption, batteryCapacityText,
    co2MonthlyOption, co2PieOption, co2TotalKg, EC_NAME, ASSET_NAME,
    energyCostsOption, energyCostsTotals, capexOpexKpis, connectionCostsOption, totalCostsOption,
    monthlyBalanceOption, monthlyBalanceBuckets, assetFlowsOption, hasAssetFlows,
    gtoOption, gelijktijdigheidOption, gtoSaving,
    // R1 — de periode-splitsingen van TOTALEN en de dag-resolutie van PROFIELEN
    electricityPeriodBuckets, periodSplitOption,
    dayOption, daySeriesOption, dayBalanceOption, peakWeekDayStartIndex,
    type TotalsPeriod, type PeriodBucket,
    type SankeyData, type NetLoadData, type NetLoadMode, type WeekSlice, type TotalsCarrier,
    type BatteriesData, type BatteryMode, type Co2Data, type CostsData, type AssetFlow,
    type GtoData, type GelijktijdigheidData } from '../charts.js'
  import { fmtMWh, fmt1, fmt1f, fmt2f, fmtPct, fmtEur } from '../format.js'
  import { getScope } from '../api.js'
  import { MAX_CHART_SLOTS, activeModes, loadedCharts, overflowCharts,
    type ResultsMode, type ChartDef } from '../results'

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

  let { data, busy = false, highlightId = null, baseline = null, dataset = '', live = false }:
    { data: UiData; busy?: boolean; highlightId?: string | null; baseline?: Record<string, number | null | undefined> | null;
      dataset?: string; live?: boolean } = $props()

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
  // `mode` = the selected OL_ResultsUIMode; `slot` = which of the 6 chart buttons is selected. Switching mode
  // re-labels the slots from that mode's loaded chart list and jumps back to slot 0 — the original's behavior.
  const modes = $derived(activeModes())
  let mode = $state<ResultsMode>('energy')
  let slot = $state(0)
  const slots = $derived<readonly ChartDef[]>(loadedCharts(mode))
  // G5-F1: the charts the original's 6-slot rule pushes out of the header. They used to be dropped with a
  // console message only; now they are a second, labelled row, so no chart is unreachable and the rule is
  // visible instead of asserted.
  const overflow = $derived<readonly ChartDef[]>(overflowCharts(mode))
  const reachable = $derived<readonly ChartDef[]>([...slots, ...overflow])
  const chart = $derived<ChartDef | null>(reachable[Math.min(slot, reachable.length - 1)] ?? null)
  function selectMode(next: ResultsMode): void {
    mode = next
    slot = 0 // f_selectResultsUIMode ends with f_selectChart(0)
  }
  // Large graph area: the remake gives the selected chart the full canvas instead of a card in a stack.
  const H = { main: 380, split: 236, sub: 200 } as const
  // ChartBalans jaar/maand-subview (het origineel toggelt gr_year <-> gr_monthlyTotals; f_setMonthlyCharts
  // aggregeert dezelfde jaar-balansreeks naar 12 maandbuckets). Maand alleen zinvol bij een volledige jaarrun.
  const BALANS_MODES = [
    { id: 'jaar', label: 'Jaar' },
    { id: 'maand', label: 'Maand' },
  ] as const
  let balansMode = $state<'jaar' | 'maand'>('jaar')
  // ============================================================================================================
  // Z2 — the ORIGINAL's radio chains, in the original's place: a control card between the sub-pill row and the
  // chart, not inside the chart panel. Screenshots (C:\dev\lux2\screenshots-anylogic\):
  //   Profielen     chrome_qj2sOwbncI.png — 3 rows: periode · energiedrager · resolutie, Export at the right
  //   Totalen       chrome_p2nu40RPj7.png — 2 rows: energiedrager · periode-splitsing
  //   Netbelasting  chrome_jq5NvjJznv.png — 1 row: Jaar overzicht / Per seizoen / Heatmap
  //   Energiestromen chrome_RV8FOxj9kL.png — no radios at all (empty control card)
  // Options the original offers and this app cannot serve yet render an option-B panel (NotBuiltYet.svelte) in
  // exactly that spot of the chain — Auke's answer B, plan §8. Each one is flagged `built: false` below, so the
  // radio stays visible and the gap is stated instead of hidden.
  // ============================================================================================================
  interface RadioOpt { readonly id: string; readonly label: string; readonly built?: boolean; readonly gap?: string }

  // --- Energie > Profielen ---------------------------------------------------------------------------------
  // Periode. "Hoogste afname" = the winter peak week, "Laagste afname" = the summer week — the two slices the
  // payload carries. "Live simulatie" is the original's stepping clock, which this frontend has no analogue for.
  const PROF_PERIODS: readonly RadioOpt[] = [
    { id: 'live', label: 'Live simulatie', built: false, gap: 'De meelopende simulatieklok van het origineel; deze app rekent een heel jaar in één keer door.' },
    { id: 'hoogste', label: 'Hoogste afname', built: true },
    { id: 'laagste', label: 'Laagste afname', built: true },
    { id: 'jaar', label: 'Jaar overzicht', built: true },
  ]
  let profPeriod = $state('jaar')
  // Energiedrager. The week slices are electricity only; "Netto balans" is the year balance we already draw.
  // R1 DATA CHECK, measured on GET /results (beide datasets): alleen ELEKTRICITEIT heeft een tijdreeks in de
  // payload — `yearBalance_kW`, 35.040 kwartieren. Gas, diesel & benzine, warmte en waterstof hebben jaartotalen
  // (sankey), maandbedragen (costs) en maand-kilo's CO2 (co2), en NIETS per kwartier of per week. Er is voor die
  // dragers dus niets te stapelen; "Alle energiedragers" blijft daarom een option-B-vlak in plaats van een
  // verzonnen verdeling. Het origineel toont hier per drager een gestapeld vlak (chrome_UEpn2RBwXJ.png).
  const PROF_CARRIERS: readonly RadioOpt[] = [
    { id: 'elek', label: 'Alleen elektriciteit', built: true },
    { id: 'alle', label: 'Alle energiedragers', built: false,
      gap: 'Consumptie en productie per drager als gestapeld vlak (gas, diesel & benzine, warmte), zoals het '
        + 'origineel. Gemeten in de payload: alleen elektriciteit heeft een tijdreeks (35.040 kwartieren); de '
        + 'andere dragers hebben alleen jaartotalen en maandwaarden — er is niets per kwartier om te stapelen.' },
    { id: 'netto', label: 'Netto balans', built: true },
  ]
  let profCarrier = $state('elek')
  // Resolutie. Week = de 672-kwartier-slice zoals hij is; Dag = één van de 7 dagen eruit. Dat laatste is zuivere
  // herindexering (672 = 7 x 96), dus dezelfde kwartierwaarden — geen interpolatie, geen aggregatie.
  const PROF_RES: readonly RadioOpt[] = [
    { id: 'week', label: 'Week', built: true },
    { id: 'dag', label: 'Dag', built: true },
  ]
  let profRes = $state('week')
  // Welke dag van de 7 de dag-resolutie toont. Geteld vanaf het begin van de weekslice; de payload noemt de
  // kalenderdatum van die slice niet, dus staat er "Dag 1..7" en geen weekdagnaam.
  const PROF_DAYS: readonly RadioOpt[] = Array.from({ length: 7 }, (_, i) => ({
    id: String(i), label: `Dag ${i + 1}`, built: true,
  }))
  let profDay = $state(0)
  const profGap = $derived<RadioOpt | null>(
    (PROF_PERIODS.find((o) => o.id === profPeriod && o.built === false))
    ?? (PROF_CARRIERS.find((o) => o.id === profCarrier && o.built === false))
    ?? (PROF_RES.find((o) => o.id === profRes && o.built === false))
    ?? null,
  )
  const timeStep = $derived<number>(data.timeParameters?.timeStep_h ?? 0.25)
  // De absolute kwartier-index van het begin van de gekozen dag in de piekweek — 'delivery' = de week rond de
  // hoogste afname (winter), 'feedin' = rond de hoogste invoeding (zomer). null als de reeks geen hele week
  // bevat; dan valt de weergave terug op het jaar.
  const dayStartWinter = $derived<number | null>(
    peakWeekDayStartIndex(data.yearBalance_kW, timeStep, 'delivery', profDay))
  const dayStartZomer = $derived<number | null>(
    peakWeekDayStartIndex(data.yearBalance_kW, timeStep, 'feedin', profDay))
  /** Het uur-van-het-jaar waar een dagslice begint, zodat het bijschrift controleerbaar is. */
  const dayHourLabel = (idx: number | null): string =>
    idx == null ? '' : `uur ${Math.round(idx * timeStep).toLocaleString('nl-NL')} van het jaar`

  // --- Energie > Totalen -----------------------------------------------------------------------------------
  const TOT_CARRIERS: ReadonlyArray<RadioOpt & { id: TotalsCarrier }> = [
    { id: 'ELECTRICITY', label: 'Elektriciteit', built: true },
    { id: 'HEAT', label: 'Warmte', built: true },
    { id: 'ALL', label: 'Alle energiedragers', built: true },
  ]
  let totCarrier = $state<TotalsCarrier>('ALL')
  // R1 — de drie periode-splitsingen zijn nu LIVE, maar alleen voor elektriciteit. Ze worden client-side uit
  // `yearBalance_kW` gesneden; dat dat mag is gemeten en niet aangenomen: de positieve kwartieren integreren tot
  // exact sankey.importElectricity_MWh en de negatieve tot exact sankey.exportElectricity_MWh (relatieve fout 0),
  // en de periodegrenzen zelf zijn teruggemeten uit de duurkrommes van de engine (maxAbsDiff 0,000e+0 op beide
  // datasets). De volledige meting staat in de kop van het R1-blok in lib/charts.ts.
  const TOT_PERIODS: readonly RadioOpt[] = [
    { id: 'jaar', label: 'Jaar overzicht', built: true },
    { id: 'zomerwinter', label: 'Zomer / Winter week', built: true },
    { id: 'dagnacht', label: 'Dag / Nacht', built: true },
    { id: 'weekweekend', label: 'Week / Weekend', built: true },
  ]
  let totPeriod = $state('jaar')
  const totBuckets = $derived<PeriodBucket[]>(
    totPeriod === 'jaar' ? [] : electricityPeriodBuckets(data.yearBalance_kW, timeStep, totPeriod as TotalsPeriod))
  // De splitsing kan één ding niet: de andere dragers. Die hebben geen tijdreeks in de payload, dus daar blijft
  // het option-B-vlak staan — met de reden erop, in plaats van een verdeling die niemand kan navertellen.
  const totGap = $derived.by<RadioOpt | null>(() => {
    const opt = TOT_PERIODS.find((o) => o.id === totPeriod)
    if (!opt || totPeriod === 'jaar') return null
    if (totCarrier !== 'ELECTRICITY') {
      return { id: opt.id, label: opt.label, built: false,
        gap: 'Deze splitsing bestaat alleen voor elektriciteit. Gemeten in de payload: alleen elektriciteit heeft '
          + 'een tijdreeks (35.040 kwartieren, die exact optelt tot de import- en exportgetallen van de '
          + 'Jaar-weergave); gas, diesel & benzine, warmte en waterstof hebben alleen jaartotalen. Zonder '
          + 'tijdreeks is er geen eerlijke manier om hun jaartotaal over de periodes te verdelen. '
          + 'Kies "Elektriciteit" om de splitsing te zien.' }
    }
    if (totBuckets.length === 0) {
      return { id: opt.id, label: opt.label, built: false,
        gap: 'Deze splitsing vraagt een volledig doorgerekend jaar met hele dagen (35.040 kwartieren). De huidige '
          + `reeks heeft ${(data.yearBalance_kW?.length ?? 0).toLocaleString('nl-NL')} kwartieren, en daarop zijn `
          + 'de dag/nacht- en weekend-grenzen niet teruggemeten — dus wordt er niets getoond.' }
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
  const NET_VIEW_OPTS: readonly RadioOpt[] = [
    { id: 'jaar', label: 'Jaar overzicht', built: true },
    { id: 'seizoen', label: 'Per seizoen', built: true },
    { id: 'dagnacht', label: 'Dag / nacht', built: true },
    { id: 'week', label: 'Week / weekend', built: true },
    { id: 'heatmap', label: 'Heatmap', built: true },
  ]
  let netView = $state<NetLoadMode | 'heatmap'>('jaar')
  // The builder only knows the four real modes; heatmap never reaches it (guarded in the markup as well).
  const netMode = $derived<NetLoadMode>(netView === 'heatmap' ? 'jaar' : netView)
  // R4: the three pills above the original's heatmap grid (chrome_7bw5vvwDC5.png "Max waarde",
  // chrome_qmJXWmlNVE.png "Netcapaciteit", chrome_VgpVcDE14k.png "5 kW huis"). The labels come out of
  // netloadHeatmap.ts, so this row and the plate can never disagree about what a pill is called; the default
  // is MAX, which is the source's own start value (Variables.xml r.84).
  const HEAT_SCALE_OPTS: readonly RadioOpt[] = HEAT_SCALES.map((h) => ({ id: h.id, label: h.label, built: true }))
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
  const BAT_MODES: ReadonlyArray<{ id: BatteryMode; label: string }> = [
    { id: 'jaar', label: 'Jaar' },
    { id: 'winter', label: 'Winterweek' },
    { id: 'zomer', label: 'Zomerweek' },
  ]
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
      ['id', 'Aansluiting'], ['scope', 'Type'],
      ['produced_MWh', 'Productie (MWh)'], ['consumed_MWh', 'Verbruik (MWh)'],
      ['import_MWh', 'Import (MWh)'], ['export_MWh', 'Export (MWh)'],
      ['peakFeedin_kW', 'Piek teruglevering (kW)'], ['peakDelivery_kW', 'Piek afname (kW)'],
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
  const MONTH_NAMES = ['Januari', 'Februari', 'Maart', 'April', 'Mei', 'Juni', 'Juli', 'Augustus', 'September', 'Oktober', 'November', 'December']
  function exportMonthlyBalansCsv(): void {
    const b = monthlyBalanceBuckets(data.yearBalance_kW, data.timeParameters?.timeStep_h ?? 0.25)
    const header = 'maand,teruglevering_MWh,afname_MWh'
    const lines = MONTH_NAMES.map((m, i) => `${m},${csvNum(b.export_MWh[i], 3)},${csvNum(b.import_MWh[i], 3)}`)
    downloadBlobCsv(header + '\r\n' + lines.join('\r\n'), `lux-maandbalans-${scenarioStem}.csv`)
  }
  const isFullYear = $derived((data.timeParameters?.steps ?? 0) * (data.timeParameters?.timeStep_h ?? 0) >= 8760)
</script>

<!-- One radio row of the original's control block: a group label, then its options as radio buttons.
     Selection is carried by the FILLED DOT (a shape) and by bolder type, never by ink alone; an option the app
     cannot serve yet says so in words, right on the radio (Auke's option B, plan section 8). -->
<!-- A2 (Auke, 26 Jul): the ring-and-dot radio chains are gone; every one of them is now the header's
     connected square choice-list (SegmentedControl). The chain keeps its group word on the left, and an
     option the original has but this app has not yet keeps its dashed "nog niet gebouwd" chip INSIDE the
     segment — it stays clickable, because picking it is what opens the option-B panel. layout="wrap"
     throughout: these chains live in the narrow right column and a segment carrying a chip is wide, so a
     chain must be allowed onto a second line rather than ellipsing its own labels away. -->
{#snippet radioRow(groupLabel: string, opts: readonly RadioOpt[], current: string, pick: (id: string) => void)}
  <div class="radiorow">
    <span class="radiorow__label">{groupLabel}</span>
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
        title: o.built === false ? `Nog niet gebouwd - ${o.gap ?? o.label}` : o.label,
      }))} />
  </div>
{/snippet}

<div class="lux-results flex h-full flex-col gap-3">
  <!-- ===== 1. THE TAB BAR - Energie / Financieel / Duurzaamheid ==============================================
       The original's top band (screenshot C:\dev\lux2\screenshots-anylogic\chrome_qj2sOwbncI.png, right rail):
       a solid teal strip in which the ACTIVE tab is a white card cut out of the band. Selection therefore reads
       as an inverted fill PLUS a card shape PLUS bolder type - three cues, of which only one is colour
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
        <span class="tabbar__icon" aria-hidden="true">
          {#if m.icon === 'energy'}
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><path d="M13 2 3 14h7l-1 8 10-12h-7z"/></svg>
          {:else if m.icon === 'euro'}
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M18 5a7 7 0 1 0 0 14"/><path d="M4 10h9M4 14h9"/></svg>
          {:else}
            <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 20A7 7 0 0 1 20 4c0 9-6 12-9 12"/><path d="M5 21c0-6 3-9 7-11"/></svg>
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
    <div class="cta cta--busy" role="status" aria-live="polite">
      <span class="cta__spinner" aria-hidden="true"></span>
      <span>Jaar wordt gesimuleerd - {t('results.header.recomputing')}</span>
    </div>
  {:else if !isFullYear}
    <div class="cta">
      <span class="cta__mark" aria-hidden="true">
        <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="m10 8 4 4-4 4"/></svg>
      </span>
      <span>Klik hier om een jaar door te rekenen en meer resultaten te bekijken.
        <span class="cta__note">Kies links een scenario; de engine rekent het jaar door en vult daarna alle tabbladen.</span>
      </span>
    </div>
  {/if}

  <!-- ===== 3. THE CONTROL CARD - sub-pills, then the selected chart's radio chains ===========================
       The original's white card with the teal border: a light band carrying the chart pills (Profielen /
       Totalen / Netbelasting / Energie stromen under Energie; CAPEX / Aansluiting / Energie kosten / Totaal
       under Financieel; CO2 uitstoot under Duurzaamheid - all three orders already correct in results.ts),
       and under that band the radios belonging to the PILL YOU PICKED. -->
  <div class="ctrlcard">
    <!-- The fixed pool of 6 chart-slot buttons: re-labelled per mode, hidden when the mode loads fewer.
         A2: the loose teal pills became the app's one choice-list shape (SegmentedControl). -->
    <div class="pillband">
      <SegmentedControl
        layout="wrap"
        ariaLabel={t('results.header.chartGroup')}
        controls="results-tabpanel"
        idPrefix="chart-slot-"
        value={slot}
        onselect={(v) => (slot = v as number)}
        options={slots.slice(0, MAX_CHART_SLOTS).map((c, i) => ({
          value: i, label: t(c.labelKey), title: c.title,
        }))} />
    </div>

    <!-- G5-F1: the overflow row. The original keeps exactly six buttons per mode and silently drops the rest;
         this frontend keeps the six and shows what fell out, labelled, so nothing is unreachable. -->
    {#if overflow.length > 0}
      <div class="pillband pillband--overflow">
        <span class="pillband__caption" data-testid="overflow-title" title={t('results.overflow.note')}
          >{t('results.overflow.title')}</span>
        <!-- A2 design choice: the two groups stay TELLABLE APART without relying on colour \u2014 the overflow
             group keeps its caption, sits behind the dashed rule, and is the small size of the strip. -->
        <SegmentedControl
          layout="wrap"
          size="sm"
          ariaLabel={t('results.overflow.title')}
          controls="results-tabpanel"
          idPrefix="chart-slot-"
          value={slot}
          onselect={(v) => (slot = v as number)}
          options={overflow.map((c, j) => ({
            value: MAX_CHART_SLOTS + j,
            label: `${t(c.labelKey)}${c.available ? '' : ' \u25CB'}`,
            title: c.available ? c.title : `${c.title} - ${t('results.blocked.title')}`,
          }))} />
      </div>
    {/if}

    <!-- The radio chains of the selected chart. Energiestromen has none in the original either, and neither
         does any Financieel or Duurzaamheid pill - their control card is empty there too
         (chrome_RV8FOxj9kL.png, chrome_T5NZ95YIuS.png, chrome_62VaJpwBKx.png), so an empty area here is
         faithful rather than a hole. -->
    <div class="radioarea">
      {#if chart?.id === 'profielen'}
        {@render radioRow('Periode', PROF_PERIODS, profPeriod, (id) => (profPeriod = id))}
        {@render radioRow('Energiedrager', PROF_CARRIERS, profCarrier, (id) => (profCarrier = id))}
        {@render radioRow('Resolutie', PROF_RES, profRes, (id) => (profRes = id))}
        {#if profRes === 'dag'}
          <!-- R1: welke van de 7 dagen. Alleen zichtbaar bij Dag, want bij Week doet hij niets. -->
          {@render radioRow('Welke dag', PROF_DAYS, String(profDay), (id) => (profDay = Number(id)))}
        {/if}
      {:else if chart?.id === 'aansluitingen'}
        {@render radioRow('Energiedrager', TOT_CARRIERS, totCarrier, (id) => (totCarrier = id as TotalsCarrier))}
        {@render radioRow('Periode', TOT_PERIODS, totPeriod, (id) => (totPeriod = id))}
        <div class="radioarea__actions">
          <!-- The original puts Export at the right of the radio block; this is the connections CSV button
               that used to sit inside the table card. -->
          <button
            type="button"
            onclick={exportGcCsv}
            title="Download de (gefilterde) tabel als CSV"
            class="lux-btn lux-btn--sm lux-btn--primary inline-flex items-center gap-1.5">
            <!-- B1: the ORIGINAL's export mark, traced off chrome_qj2sOwbncI.png / chrome_p2nu40RPj7.png — a folder
                 with a raised tab at the top-left, a down arrow with a SOLID head inside it, landing in a shallow
                 open-top tray. This app drew a plain tray-and-arrow before; the folder and the solid head are the
                 two parts that were missing. --><svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2.5 19V6a1 1 0 0 1 1-1h5l1.6 2h10.4a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1h-17a1 1 0 0 1-1-1Z"/><path d="M12 9v3.4"/><path d="m9.6 12.2 2.4 2.8 2.4-2.8Z" fill="currentColor" stroke="none"/><path d="M8.4 15.7v1.6h7.2v-1.6"/></svg>
            Export
          </button>
        </div>
      {:else if chart?.id === 'netbelasting'}
        {@render radioRow('Weergave', NET_VIEW_OPTS, netView, (id) => (netView = id as NetLoadMode | 'heatmap'))}
        {#if netView === 'heatmap'}
          {@render radioRow('Schaal', HEAT_SCALE_OPTS, heatScale, (id) => (heatScale = id as HeatScaleId))}
        {/if}
      {:else}
        <p class="radioarea__empty">Geen extra keuzes voor deze weergave.</p>
      {/if}
    </div>
  </div>

  <!-- Smaakronde 2 (Auke, 26 Jul nacht): titel, kerngetallen-knop, kerngetallen en grafiekvenster op
       ÉÉN wit vlak — "no text whatsoever against a non-white background". Het origineel zette de titel
       LOS boven de witte kaart; Auke's correctie wint van het origineel. De geneste section.lux-panel
       verliest rand/schaduw/achtergrond (zie .resultsurface in de stijlen), zodat het echt één
       oppervlak leest en geen kaart-in-kaart. -->
  <div class="resultsurface">
  <!-- ===== 4. THE BIG CHART TITLE + info button ============================================================
       (was: blocky display face OUTSIDE the white card, like the original — overruled by Auke 26 Jul) -->
  {#if chart}
    {@const ci = CHART_INFO[chart.id]}
    <div class="charthead">
      <h2 class="charthead__title">{chart.title}</h2>
      {#if ci}<InfoPopover title={chart.title} info={ci} />{/if}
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
      {kpiOpen ? 'Kerngetallen verbergen' : 'Kerngetallen tonen'}
    </button>
  </div>
  {#if kpiOpen}
    <div id="kpi-strip" class="lux-kpi-grid--sm grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-2" class:opacity-60={busy}>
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

  <!-- Large graph area: exactly ONE chart, the selected slot -->
  <div id="results-tabpanel" role="tabpanel" aria-labelledby={`chart-slot-${slot}`} tabindex="0" class="flex flex-col gap-3">
  {#if chart}
    {#if chart.available}
      <!-- The card carries no title of its own any more: the original puts the blocky all-caps chart name and
           its info button ABOVE the card (see block 4), so repeating it here would be a second heading. -->
      <Panel>
        {#if chart.id === 'balans'}
          <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
            <p class="text-xs text-faint">
              {#if balansMode === 'jaar'}
                Per kwartier (35.040 stappen). <span class="dv-key dv-key--batt">Onder nul = teruglevering</span> ·
                <span class="dv-key dv-key--cap">boven nul = afname</span>.
              {:else}
                Per maand (MWh): <span class="dv-key dv-key--batt dv-key--h1">teruglevering</span> vs. <span class="dv-key dv-key--cap dv-key--h2">afname</span>.
              {/if}
            </p>
            <div class="flex items-center gap-2">
              {#if isFullYear}
                <!-- ChartBalans jaar/maand-subview (gr_year <-> gr_monthlyTotals) -->
                <SegmentedControl
                  size="sm"
                  ariaLabel="Balans-periode"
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
                title={balansMode === 'jaar' ? 'Download de 35.040 kwartierwaarden als CSV' : 'Download de maandtotalen als CSV'}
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
              <ChartPanel build={() => yearBalanceOption(data, data.netLoad)} height={H.main} label="jaarbalans" />
            {:else}
              <ChartPanel build={() => monthlyBalanceOption(data.yearBalance_kW, data.timeParameters?.timeStep_h ?? 0.25)} height={H.main} label="maandbalans" />
            {/if}
          </div>
        {:else if chart.id === 'profielen'}
          <!-- PROFIELEN, in the original's shape: the radio chain above (Periode / Energiedrager / Resolutie)
               decides what is drawn, and the original then stacks TWO charts, Consumptie above Productie
               (chrome_qj2sOwbncI.png). "Hoogste afname" is the winter peak week, "Laagste afname" the summer
               week — the two slices the payload carries. Anything the chain can ask for that the payload
               cannot serve lands on the option-B panel, in exactly that spot of the chain. -->
          {#if profGap}
            <NotBuiltYet block name={`de weergave "${profGap.label}"`} note={profGap.gap ?? ''} />
          {:else if profCarrier === 'netto'}
            <!-- R1: bij resolutie Dag wordt dezelfde nettoreeks tot één dag gesneden. De dag komt uit de
                 piekweek die bij de gekozen periode hoort, en het bijschrift noemt het uur-van-het-jaar waar
                 die dag begint — zo is elke getekende waarde terug te vinden in de kwartierreeks. -->
            {#if profRes === 'dag' && (dayStartWinter != null || dayStartZomer != null)}
              {#if profPeriod === 'jaar'}
                <div class="grid gap-3 sm:grid-cols-2" class:opacity-60={busy}>
                  <div>
                    <p class="mb-1 text-xs text-faint">Zomerweek, dag {profDay + 1} — netto balans per kwartier
                      <span class="text-faint">({dayHourLabel(dayStartZomer)})</span>.</p>
                    <ChartPanel build={() => dayBalanceOption(data.yearBalance_kW, timeStep, dayStartZomer ?? 0)}
                      height={H.split} label={`netto dag zomer ${profDay + 1}`} />
                  </div>
                  <div>
                    <p class="mb-1 text-xs text-faint">Winterweek, dag {profDay + 1} — netto balans per kwartier
                      <span class="text-faint">({dayHourLabel(dayStartWinter)})</span>.</p>
                    <ChartPanel build={() => dayBalanceOption(data.yearBalance_kW, timeStep, dayStartWinter ?? 0)}
                      height={H.split} label={`netto dag winter ${profDay + 1}`} />
                  </div>
                </div>
                <p class="mt-2 text-xs text-faint">
                  <span class="dv-key dv-key--batt">Onder nul = teruglevering</span> ·
                  <span class="dv-key dv-key--cap">boven nul = afname</span>.
                </p>
              {:else}
                {@const start = profPeriod === 'hoogste' ? dayStartWinter : dayStartZomer}
                {@const wkName = profPeriod === 'hoogste' ? 'winterweek (hoogste afname)' : 'zomerweek (hoogste invoeding)'}
                <p class="mb-2 text-xs text-faint">
                  Netto elektriciteitsbalans — {wkName}, dag {profDay + 1}, per kwartier
                  ({dayHourLabel(start)}).
                  <span class="dv-key dv-key--batt">Onder nul = teruglevering</span> ·
                  <span class="dv-key dv-key--cap">boven nul = afname</span>.
                </p>
                <ChartPanel build={() => dayBalanceOption(data.yearBalance_kW, timeStep, start ?? 0)}
                  height={H.main} label={`netto dag ${profPeriod} ${profDay + 1}`} />
              {/if}
            {:else}
              <p class="mb-2 text-xs text-faint">
                Netto elektriciteitsbalans over het jaar, per kwartier.
                <span class="dv-key dv-key--batt">Onder nul = teruglevering</span> ·
                <span class="dv-key dv-key--cap">boven nul = afname</span>.
              </p>
              <ChartPanel build={() => yearBalanceOption(data, data.netLoad)} height={H.main} label="netto balans" />
            {/if}
          {:else if profPeriod === 'jaar'}
            <div class="grid gap-3 sm:grid-cols-2" class:opacity-60={busy}>
              {#if profRes === 'dag'}
                <!-- R1: dag {n} uit elk van de twee weekslices — dezelfde kwartierwaarden, 96 in plaats van 672. -->
                <div>
                  <p class="mb-1 text-xs text-faint">Zomerweek, dag {profDay + 1} — productie (—) vs. verbruik (- -).</p>
                  <ChartPanel build={() => dayOption(data.summerWeek, profDay)} height={H.split}
                    label={`zomer dag ${profDay + 1}`} />
                </div>
                <div>
                  <p class="mb-1 text-xs text-faint">Winterweek, dag {profDay + 1} — productie (—) vs. verbruik (- -).</p>
                  <ChartPanel build={() => dayOption(data.winterWeek, profDay)} height={H.split}
                    label={`winter dag ${profDay + 1}`} />
                </div>
              {:else}
                <div>
                  <p class="mb-1 text-xs text-faint">Zomerweek — productie (—) vs. verbruik (- -).</p>
                  <ChartPanel build={() => weekOption(data.summerWeek)} height={H.split} label="zomer" />
                </div>
                <div>
                  <p class="mb-1 text-xs text-faint">Winterweek — productie (—) vs. verbruik (- -).</p>
                  <ChartPanel build={() => weekOption(data.winterWeek)} height={H.split} label="winter" />
                </div>
              {/if}
            </div>
          {:else}
            {@const wk = profPeriod === 'hoogste' ? data.winterWeek : data.summerWeek}
            {@const wkName = profPeriod === 'hoogste' ? 'winterweek (hoogste afname)' : 'zomerweek (laagste afname)'}
            {@const dagName = `${wkName}, dag ${profDay + 1}`}
            <div class="flex flex-col gap-3" class:opacity-60={busy}>
              {#if profRes === 'dag'}
                <!-- R1: Consumptie boven, Productie eronder — dezelfde stapeling als bij Week, maar over
                     de 96 kwartieren van één dag uit dezelfde slice. -->
                <div>
                  <p class="mb-1 text-xs text-faint">Consumptie — {dagName}, per kwartier (streeplijn).</p>
                  <ChartPanel build={() => daySeriesOption(wk, profDay, 'consumption')} height={H.split}
                    label={`consumptie ${profPeriod} dag ${profDay + 1}`} />
                </div>
                <div>
                  <p class="mb-1 text-xs text-faint">Productie — {dagName}, per kwartier (doorgetrokken lijn).</p>
                  <ChartPanel build={() => daySeriesOption(wk, profDay, 'production')} height={H.split}
                    label={`productie ${profPeriod} dag ${profDay + 1}`} />
                </div>
              {:else}
                <div>
                  <p class="mb-1 text-xs text-faint">Consumptie — {wkName}, per kwartier (streeplijn).</p>
                  <ChartPanel build={() => weekSeriesOption(wk, 'consumption')} height={H.split} label={`consumptie ${profPeriod}`} />
                </div>
                <div>
                  <p class="mb-1 text-xs text-faint">Productie — {wkName}, per kwartier (doorgetrokken lijn).</p>
                  <ChartPanel build={() => weekSeriesOption(wk, 'production')} height={H.split} label={`productie ${profPeriod}`} />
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
                <p class="text-sm text-text">Geen apparaat-uitsplitsing voor dit scenario.</p>
                <p class="mt-1 text-xs text-muted">Er zijn geen actieve elektrische apparaatstromen om uit te splitsen (of dit is een oudere engine-snapshot zonder apparaatgegevens).</p>
              </div>
            </div>
          {:else}
            <p class="mb-2 text-xs text-faint">Jaartotaal per apparaat (MWh): <span class="dv-key dv-key--cat4 dv-key--h1">verbruik</span> en <span class="dv-key dv-key--pv dv-key--h2">opwek/teruglevering</span>, uitgesplitst uit de elektriciteitsstromen.</p>
            <ChartPanel build={() => assetFlowsOption(data.assetFlows)} height={H.main} label="apparaten" />
          {/if}
        {:else if chart.id === 'aansluitingen'}
          {@const totalGc = data.gridConnections?.length ?? 0}
          <!-- TOTALEN, in the original's shape: import and export over the year as two horizontal stacked bars,
               one segment per energy carrier, with the carrier name + MWh + share written out beside them
               (chrome_p2nu40RPj7.png). The numbers are the sankey block's own per-carrier totals — the same
               figures Energie stromen draws, read as a table.
               R1: the period splits (zomer/winter, dag/nacht, week/weekend) are now LIVE for electricity —
               sliced client-side out of the 35.040-kwartier year series, with the period boundaries measured
               back off the engine's own duration curves (see the R1 header in lib/charts.ts). For the other
               carriers there is no time series at all, so THOSE combinations keep the option-B panel. -->
          {#if totGap}
            <NotBuiltYet block name={`de splitsing "${totGap.label}"`} note={totGap.gap ?? ''} />
          {:else}
            <div class="mb-3" class:opacity-60={busy}>
              {#if totPeriod === 'jaar'}
                <ChartPanel build={() => carrierTotalsOption(data.sankey, totCarrier)} height={H.sub} label={`totalen ${totCarrier}`} />
                <div class="totlegend">
                  {#each [{ dir: 'Import', rows: totImportRows }, { dir: 'Export', rows: totExportRows }] as g (g.dir)}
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
                        <p class="totlegend__row totlegend__row--empty">geen {g.dir.toLowerCase()} voor deze drager</p>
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
                  label={`totalen elektriciteit ${totPeriod}`} />
                <div class="totlegend">
                  {#each totBuckets as b (b.key)}
                    <div>
                      <p class="totlegend__dir">{b.label}</p>
                      <p class="totlegend__row">
                        <span class="totlegend__dot" style="background:var(--lux-total-electricity)" aria-hidden="true"></span>
                        <span class="totlegend__name">Import</span>
                        <span class="totlegend__val">{fmtMWh(b.import_MWh)} MWh ({fmt1(b.importPct)} %)</span>
                      </p>
                      <p class="totlegend__row">
                        <span class="totlegend__dot totlegend__dot--export" style="background:var(--lux-total-electricity)" aria-hidden="true"></span>
                        <span class="totlegend__name">Export</span>
                        <span class="totlegend__val">{fmtMWh(b.export_MWh)} MWh ({fmt1(b.exportPct)} %)</span>
                      </p>
                      <p class="totlegend__note">{b.note} · {Math.round(b.hours).toLocaleString('nl-NL')} uur</p>
                    </div>
                  {/each}
                </div>
                <p class="totlegend__note mt-2">
                  Elektriciteit; de percentages zijn het aandeel van de jaarimport resp. -export.
                  {#if totClosure && (totClosure.imp != null || totClosure.exp != null)}
                    Controle: de groepen samen dekken
                    {#if totClosure.imp != null}{fmt1(totClosure.imp)} % van de jaarimport{/if}
                    {#if totClosure.imp != null && totClosure.exp != null}en{/if}
                    {#if totClosure.exp != null}{fmt1(totClosure.exp)} % van de jaarexport{/if}.
                  {/if}
                  <!-- 0,001 MWh = dezelfde verwaarloosbaar-drempel die de sankey aanhoudt, zodat float-ruis
                       (de warmte-import staat op 6e-15) niet als "er is export" leest. -->
                  {#if (totYear?.export_MWh ?? 0) < 0.001}Dit gebied exporteert dit jaar geen elektriciteit.{/if}
                </p>
              {/if}
            </div>
            <p class="mb-1 text-xs text-faint">
              {totPeriod === 'jaar' ? 'Per aansluiting, over hetzelfde jaar:' : 'Per aansluiting, over het hele jaar (deze tabel splitst niet):'}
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
                placeholder="Filter op naam of type…"
                aria-label="Filter aansluitingen"
                class="w-full rounded-md border border-border bg-surface py-1.5 pl-8 pr-2 text-sm text-text placeholder:text-faint focus-visible:border-accent" />
            </label>
            <span class="text-xs text-faint tabular-nums">{gcRows.length === totalGc ? totalGc : `${gcRows.length}/${totalGc}`}</span>
          </div>
          <div class="lux-scroll max-h-[280px] overflow-auto rounded-md border border-border">
            <table class="w-full border-collapse text-sm">
              <thead>
                <tr>
                  {#each [['id', 'Aansluiting', 'left'], ['produced_MWh', 'Geprod.', 'right'], ['consumed_MWh', 'Verbruik', 'right'], ['import_MWh', 'Import', 'right'], ['export_MWh', 'Export', 'right']] as [key, label, align] (key)}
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
                  <tr><td colspan="5" class="px-3 py-6 text-center text-xs text-faint">Geen aansluitingen voor “{gcFilter}”.</td></tr>
                {/each}
              </tbody>
            </table>
          </div>
          {/if}
        {:else if chart.id === 'sankey'}
          <p class="mb-2 text-xs text-faint">
            Jaarstromen (MWh): <span class="dv-key dv-key--pv">eigen opwek</span> → verbruik (zelfconsumptie),
            import per drager → verbruik, en <span class="dv-key dv-key--cat1">export</span>.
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
                scopeLabel="het hele gebied"
                height={H.main} />
            {:else}
              <p class="mb-2 text-xs text-faint">Gesorteerd van piekafname (links) naar piekteruglevering (rechts).</p>
              <ChartPanel build={() => netLoadOption(data.netLoad, netMode)} height={H.main} label={`netbelasting ${netMode}`} />
              {#if netView === 'jaar'}
                <div class="gauges" class:opacity-60={busy}>
                  <div class="gauge">
                    <p class="gauge__label">Max. afname</p>
                    <div class="gauge__ring gauge__ring--delivery">
                      <span class="gauge__value">{fmt1(data.netLoad?.peakDelivery_kW)}<span class="gauge__unit">kW</span></span>
                    </div>
                  </div>
                  <div class="gauge">
                    <p class="gauge__label">Max levering</p>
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
                <p class="text-sm text-text">Geen batterijcapaciteit in dit scenario.</p>
                <p class="mt-1 text-xs text-muted">Kies een scenario met batterijen (bv. “2030: Oplossing” of “Buurtbatterij”) om laadtoestand, cycli en levensduur te zien.</p>
              </div>
            </div>
          {:else}
            {@const cap = batteryCapacityText(b.capacity_MWh)}
            <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-2" class:opacity-60={busy}>
              <KpiCard label="Batterijcapaciteit" value={cap.value} unit={cap.unit} />
              <KpiCard label="Cycli" value={fmt1f(batCycles)} context={batMode === 'jaar' ? 'over het jaar' : `in de ${batMode === 'zomer' ? 'zomer' : 'winter'}piekweek`} />
              <KpiCard label="Levensduur" value={fmt2f(b.lifetime_yr)} unit="jaar" context="rainflow-schatting (li-ion)" />
            </div>
            <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
              <p class="text-xs text-faint">
                {#if batMode === 'jaar'}
                  Laadtoestand (SOC) van alle batterijen samen, over het jaar.
                {:else}
                  {(batMode === 'zomer' ? b.summerWeek?.label : b.winterWeek?.label) ?? 'Vaste representatieve week.'}
                {/if}
              </p>
              <SegmentedControl
                size="sm"
                ariaLabel="Periode batterijen"
                controls="batteries-panel"
                idPrefix="bat-tab-"
                value={batMode}
                onselect={(v) => (batMode = v as BatteryMode)}
                options={BAT_MODES.map((m) => ({ value: m.id, label: m.label }))} />
            </div>
            <div id="batteries-panel" role="tabpanel" aria-labelledby={`bat-tab-${batMode}`} tabindex="0">
              <ChartPanel build={() => batterySocOption(data.batteries, batMode)} height={H.sub} label={`batterij-soc ${batMode}`} />
              {#if batMode !== 'jaar'}
                <p class="mb-1 mt-2 text-xs text-faint">Netto belasting net in dezelfde week, met de capaciteitsgrens (gestreept = geschat).</p>
                <ChartPanel build={() => batteryWeekLoadOption(batMode === 'zomer' ? data.batteries?.summerWeek : data.batteries?.winterWeek, data.netLoad)} height={H.sub} label={`batterij-netbelasting ${batMode}`} />
              {:else}
                <p class="mt-2 text-xs text-faint">De netto jaarbelasting staat in de kaart “Netto elektriciteitsbalans (jaar)”.</p>
              {/if}
            </div>
          {/if}
        {:else if chart.id === 'co2'}
          {#if co2Carriers.length === 0}
            <div class="flex items-start gap-3 rounded-md border border-dashed border-border p-4">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="var(--lux-text-faint)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" class="mt-0.5 shrink-0"><path d="M3 3v18h18"/><path d="M7 14l3-3 3 3 4-5"/></svg>
              <p class="text-sm text-text">Geen actieve energiedragers met import in dit scenario.</p>
            </div>
          {:else}
            {@const fullYear = (data.timeParameters?.steps ?? 0) * (data.timeParameters?.timeStep_h ?? 0) >= 8760}
            {@const showMonthly = fullYear && (co2Effective !== 'Totaal' || co2Support === 'Monthly')}
            <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-2" class:opacity-60={busy}>
              <!-- f_setYearlyKPIs r.6: DecimalFormat("0.00").format(kg/1000) + " ton" -->
              <KpiCard label="CO₂-uitstoot" value={fmt2f(co2TotalKg(data.co2, co2Effective) / 1000)} unit="ton"
                       context={co2Effective === 'Totaal' ? 'alle dragers, door import' : `${EC_NAME[co2Effective] ?? co2Effective}, door import`} />
            </div>
            <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
              <!-- Drager-keuze = cb_energyCarrierSelection: actieve dragers in c_defaultOrderEC-volgorde + 'Totaal' achteraan -->
              <SegmentedControl
                layout="wrap"
                size="sm"
                ariaLabel="Energiedrager"
                controls="co2-panel"
                idPrefix="co2-tab-"
                value={co2Effective}
                onselect={(v) => co2Select(v as string)}
                options={[...co2Carriers, 'Totaal'].map((opt) => ({
                  value: opt, label: opt === 'Totaal' ? 'Totaal' : (EC_NAME[opt] ?? opt),
                }))} />
              {#if co2Effective === 'Totaal' && fullYear}
                <!-- button_selectedSupportChart (alleen zichtbaar bij Totaal): wissel maand- <-> verdelingsweergave -->
                <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost"
                  onclick={() => (co2Support = co2Support === 'Monthly' ? 'Pie' : 'Monthly')}>
                  {co2Support === 'Monthly' ? 'Totaal verdeling' : 'Maandelijkse verdeling'}
                </button>
              {/if}
            </div>
            <div id="co2-panel" role="tabpanel" aria-labelledby={`co2-tab-${co2Effective}`} tabindex="0">
              {#if showMonthly}
                <p class="mb-1 text-xs text-faint">CO₂-uitstoot per maand (ton), door energie-import{co2Effective === 'Totaal' ? ' van alle dragers' : ''}.</p>
                <ChartPanel build={() => co2MonthlyOption(data.co2, co2Effective)} height={H.main} label={`co2 per maand ${co2Effective}`} />
              {:else if co2Effective === 'Totaal'}
                <p class="mb-1 text-xs text-faint">Verdeling van de jaaruitstoot over de dragers (ton).</p>
                <ChartPanel build={() => co2PieOption(data.co2)} height={H.main} label="co2 verdeling dragers" />
              {/if}
            </div>
          {/if}
        {:else if chart.id === 'energyCosts'}
          {#if !data.costs?.energy || ecCarriers.length === 0}
            <div class="flex items-start gap-3 rounded-md border border-dashed border-border p-4">
              <p class="text-sm text-text">Geen kosten-data in deze payload (oudere engine-snapshot of geen actieve dragers).</p>
            </div>
          {:else}
            {@const tot = energyCostsTotals(data.costs?.energy, ecEffective)}
            <!-- f_setYearlyKPIs r.31-35: "€ " + #,##0 van import / export / netto -->
            <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={busy}>
              <KpiCard label="Importkosten" value={fmtEur(tot.imp)} context="incl. energiebelasting + btw" />
              <KpiCard label="Exportopbrengst" value={fmtEur(tot.exp)} context="excl. belasting/btw" />
              <KpiCard label="Netto energiekosten" value={fmtEur(tot.net)} context="import − export, per jaar" />
            </div>
            <!-- cb_energyCarrierSelection (f_initializeECSelectionComboBox): actieve dragers in vaste volgorde + 'Totaal' -->
            <div class="mb-2">
              <SegmentedControl
                layout="wrap"
                size="sm"
                ariaLabel="Energiedrager kosten"
                controls="energycosts-panel"
                idPrefix="ec-tab-"
                value={ecEffective}
                onselect={(v) => (ecSel = v as string)}
                options={[...ecCarriers, 'Totaal'].map((opt) => ({
                  value: opt, label: opt === 'Totaal' ? 'Totaal' : (EC_NAME[opt] ?? opt),
                }))} />
            </div>
            <div id="energycosts-panel" role="tabpanel" aria-labelledby={`ec-tab-${ecEffective}`} tabindex="0">
              {#if fullYear}
                <!-- f_setChartEnergyCostsValues r.381: maandgrafiek alleen bij een run van >= 8760 uur -->
                <p class="mb-1 text-xs text-faint">Per maand: importkosten en exportopbrengst (staafjes, linkeras) en de netto energiekosten (lijn, rechteras).</p>
                <ChartPanel build={() => energyCostsOption(data.costs?.energy, ecEffective)} height={H.main} label={`energiekosten ${ecEffective}`} />
              {/if}
            </div>
          {/if}
        {:else if chart.id === 'capexOpex'}
          {#if !data.costs?.capexOpex || capexServed.length === 0}
            <div class="flex items-start gap-3 rounded-md border border-dashed border-border p-4">
              <p class="text-sm text-text">Geen kosten-data in deze payload (oudere engine-snapshot of geen actieve assets).</p>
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
              Klik hier om de CAPEX en OPEX berekening te configureren
            </button>
            <!-- In words, always visible: what the dialog is currently doing to the four KPI cards. Without
                 this line an un-ticked asset would silently lower a euro amount. -->
            {#if assetTypes.length < capexServed.length}
              <p class="mb-2 text-xs text-faint" data-testid="capex-filter-note">
                {assetTypes.length} van de {capexServed.length} assets van deze doorrekening
                {assetTypes.length === 1 ? 'telt' : 'tellen'} mee in het
                totaal; {capexServed.length - assetTypes.length}
                {capexServed.length - assetTypes.length === 1 ? 'staat' : 'staan'} uitgevinkt in het
                configuratiescherm.
              </p>
            {/if}
            <CapexConfigModal
              open={capexConfigOpen}
              assets={data.costs?.capexOpex?.assets}
              included={capexIncluded}
              scopeLabel="het hele gebied"
              idPrefix="capexcfg-main"
              onchange={(next) => (capexIncluded = next)}
              onclose={() => (capexConfigOpen = false)} />
            <!-- cb_assetSelection (f_initializeAssetSelectionButtons): actieve assets in vaste volgorde + 'Totaal'; startselectie = Totaal -->
            <div class="mb-2">
              <SegmentedControl
                layout="wrap"
                size="sm"
                ariaLabel="Asset-type"
                controls="capexopex-panel"
                idPrefix="asset-tab-"
                value={assetEffective}
                onselect={(v) => (assetSel = v as string)}
                options={[...assetTypes, 'Totaal'].map((opt) => ({
                  value: opt, label: opt === 'Totaal' ? 'Totaal' : (ASSET_NAME[opt] ?? opt),
                }))} />
            </div>
            <!-- f_setYearlyKPIs (ChartCAPEXAndOPEX r.204-221): levensduur + CAPEX/OPEX per jaar en over de levensduur;
                 bij 'Totaal' is de levensduur vast 20 jaar (r.191-197, bewuste keuze origineel) -->
            <div id="capexopex-panel" role="tabpanel" aria-labelledby={`asset-tab-${assetEffective}`} tabindex="0"
                 class="grid grid-cols-[repeat(auto-fit,minmax(150px,1fr))] gap-2" class:opacity-60={busy}>
              <KpiCard label="Geschatte levensduur" value={fmt2f(co.lifetime_yr)} unit="jaar"
                       context={assetEffective === 'Totaal' ? 'vast 20 jaar voor het totaal' : 'catalogus per asset-type'} />
              <KpiCard label="CAPEX" value={fmtEur(co.capex_eurpyr)} unit="/jaar" context={`${fmtEur(co.capexTotal_eur)} over de levensduur`} />
              <KpiCard label="OPEX" value={fmtEur(co.opex_eurpyr)} unit="/jaar" context={`${fmtEur(co.opexTotal_eur)} over de levensduur`} />
              <KpiCard label="CAPEX & OPEX" value={fmtEur(co.combined_eurpyr)} unit="/jaar" context={`${fmtEur(co.combinedTotal_eur)} over de levensduur`} />
            </div>
          {/if}
        {:else if chart.id === 'gto'}
          <!-- G5-F1 / ChartGTO f_setGTOBarChart_noOriginalRapidRun (r.163-216), model scope: het gebied als
               ÉÉN groep. hasOriginalRun is getrouw false — er is geen baseline-run op modelniveau, en dat is
               precies het geval dat deze grafiek tekent. -->
          {#if !data.gto}
            <p class="p-4 text-sm text-muted">Geen GTO-blok in deze payload (oudere engine-snapshot).</p>
          {:else}
            {@const sv = gtoSaving(data.gto)}
            <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(150px,1fr))] gap-2" class:opacity-60={busy}>
              <KpiCard label="GTO afname" value={fmt1f(data.gto.gtoDelivery_kW)} unit="kW"
                       context="groepsopgave uit de duurkromme" />
              <KpiCard label="Som losse pieken" value={fmt1f(data.gto.peakIndividualDelivery_kW)} unit="kW"
                       context={`${data.gto.memberCount ?? 0} aansluitingen`} />
              <KpiCard label="Gelijktijdige piek" value={fmt1f(data.gto.peakCollectiveDelivery_kW)} unit="kW" />
              <KpiCard label="Winst door gelijktijdigheid" value={fmt1f(sv.kW)} unit="kW"
                       context={`${fmt1f(sv.pct)} % minder dan de som van de losse pieken`} good={sv.kW > 0} />
            </div>
            <ChartPanel build={() => gtoOption(data.gto)} height={H.main} label="GTO" />
          {/if}
        {:else if chart.id === 'gelijktijdigheid'}
          <!-- G5-F1 / ChartGelijktijdigheid f_setElectricityBalanceChartYear (r.487-542). -->
          {#if !data.gelijktijdigheid}
            <p class="p-4 text-sm text-muted">Geen gelijktijdigheid-blok in deze payload (oudere engine-snapshot).</p>
          {:else}
            <ChartPanel build={() => gelijktijdigheidOption(data.gelijktijdigheid)} height={H.main} label="gelijktijdigheid" />
            <p class="mt-1 text-xs text-faint">
              Klantlevering is hier getrouw 0: de engine vult die teller alleen in het live-stappad, nooit in de
              jaarloop (EnergyCoop.java:793). Dat is bewaard gedrag van de bron, geen ontbrekende meting.
              {#if data.gelijktijdigheid.batteryPresent}Er is een batterij actief in dit scenario.{/if}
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
                <p class="text-sm text-text">Geen nettarieven voor de netbeheerder van dit gebied.</p>
                <p class="mt-1 text-xs text-muted">Het tariefblad bestaat alleen voor ENEXIS (bedrijventerrein); voor deze netbeheerder wordt de grafiek — net als in het origineel — niet ondersteund.</p>
              </div>
            </div>
          {:else if !highlightId}
            <!-- f_activateChartBlocker (UI_Results r.1070-1091) met supportedResultScopes = [GRIDCONNECTION]:
                 "- één aansluiting". Deze grafieken bestaan in het origineel alleen op aansluiting-niveau. -->
            <div class="flex items-start gap-3 rounded-md border border-dashed border-border p-4">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="var(--lux-text-faint)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" class="mt-0.5 shrink-0"><path d="M12 2v20M2 12h20"/></svg>
              <div>
                <p class="text-sm text-text">Deze grafiek is alleen beschikbaar voor: één aansluiting.</p>
                <p class="mt-1 text-xs text-muted">Klik een pand/aansluiting op de kaart om de {chart.id === 'totalCosts' ? 'totale kosten' : 'aansluitkosten'} ervan te zien.</p>
              </div>
            </div>
          {:else if !gcKnown}
            <p class="p-4 text-sm text-muted">“{highlightId}” is geen aansluiting met engine-resultaten (pand zonder eigen aansluiting). Kies een ander pand op de kaart.</p>
          {:else if gcCostsBusy}
            <p class="p-4 text-sm text-faint">Kosten voor “{highlightId}” laden…</p>
          {:else if gcCostsErr}
            <p class="p-4 text-sm text-muted">Kon de aansluitingsdetails niet laden ({gcCostsErr}).</p>
          {:else if !gcCosts || gcCostsFor !== highlightId || (chart.id === 'connectionCosts' ? !gcCosts.connection : !gcCosts.total)}
            <p class="p-4 text-sm text-muted">Geen kostenresultaten voor “{highlightId}” (inactieve aansluiting of geen elektriciteitsbalans).</p>
          {:else if chart.id === 'connectionCosts'}
            {@const cc = gcCosts.connection}
            <!-- f_setYearlyKPIs (ChartConnectionCosts r.230-248): de vier jaarcomponenten + totaal -->
            <p class="mb-2 text-xs text-faint">Aansluiting: <span class="text-text tabular-nums">{highlightId}</span></p>
            <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={busy}>
              <KpiCard label="Fysieke aansluiting" value={fmtEur(cc?.physical_eurpyr)} unit="/jaar" />
              <KpiCard label="Vast contract" value={fmtEur(cc?.contract_eurpyr)} unit="/jaar" />
              <KpiCard label="Transport" value={fmtEur(cc?.transport_eur)} unit="/jaar" context="alleen over levering" />
              <KpiCard label="Maandpieken" value={fmtEur(cc?.peak_eur)} unit="/jaar" />
              <KpiCard label="Totaal" value={fmtEur(cc?.total_eur)} unit="/jaar" />
            </div>
            {#if fullYear}
              <!-- f_setChartConnectionCosts r.35: maandgrafiek alleen bij een run van >= 8760 uur -->
              <p class="mb-1 text-xs text-faint">Per maand, gestapeld: fysiek + contract (jaarbedrag/12), transport en maandpiek.</p>
              <ChartPanel build={() => connectionCostsOption(gcCosts?.connection)} height={H.main} label={`aansluitkosten ${highlightId}`} />
            {/if}
          {:else}
            {@const tc = gcCosts.total}
            <!-- f_setChartTotalCosts r.19-35: drie jaarposten + som; pie f_setPieChart r.68-76 -->
            <p class="mb-2 text-xs text-faint">Aansluiting: <span class="text-text tabular-nums">{highlightId}</span></p>
            <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={busy}>
              <KpiCard label="Energiekosten" value={fmtEur(tc?.energy_eurpyr)} unit="/jaar" />
              <KpiCard label="Netaansluitingskosten" value={fmtEur(tc?.connection_eurpyr)} unit="/jaar" />
              <KpiCard label="CAPEX & OPEX" value={fmtEur(tc?.capexOpex_eurpyr)} unit="/jaar" />
              <KpiCard label="Totale kosten" value={fmtEur(tc?.total_eurpyr)} unit="/jaar" />
            </div>
            <ChartPanel build={() => totalCostsOption(gcCosts?.total)} height={H.main} label={`totale kosten ${highlightId}`} />
          {/if}
        {/if}
      </Panel>
    {:else}
      <!-- gr_chartBlocker analogue: the chart exists in the organization, data volgt uit de engine -->
      <div class="lux-panel flex items-start gap-3 border-dashed p-4 opacity-90" data-testid="chart-blocked">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="var(--lux-text-faint)" stroke-width="2" aria-hidden="true" class="mt-0.5 shrink-0"><path d="M3 3v18h18"/><path d="M7 14l3-3 3 3 4-5"/></svg>
        <div>
          <div class="font-heading text-sm font-semibold">{chart.title} — {t('results.blocked.title')}</div>
          <p class="mt-1 text-xs text-muted">{chart.note}</p>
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
     (section.lux-panel) verliest zijn eigen chrome zodat er één oppervlak leest; het geblokkeerde-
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

  /* ---- The tab bar: a solid teal band, the active tab a white card cut out of it.
     Measured contrast (atlas): white label on the band 4.77:1, black on the active tab 16.88:1.
     Selection is carried by the inverted fill + the raised card shape + bolder type, never by hue
     alone (Auke is colourblind). */
  .tabbar {
    /* flex: none — the root is `flex h-full flex-col`, so without this the band is squashed by the chart
       below it and `overflow: hidden` cuts the tab labels in half (measured: 13.7 px band, 18 px labels). */
    flex: none;
    display: flex;
    align-items: stretch;
    gap: 2px;
    padding: 3px 3px 0;
    background: var(--lux-tabbar-bg);
    border-radius: var(--lux-radius-md) var(--lux-radius-md) 0 0;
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
    border-radius: var(--lux-radius-sm) var(--lux-radius-sm) 0 0;
    background: transparent;
    color: var(--lux-tabbar-fg);
    font: 600 var(--lux-text-sm)/1 var(--lux-font-heading);
    cursor: pointer;
    transition: background var(--lux-transition), color var(--lux-transition);
  }
  .tabbar__tab:hover:not(.tabbar__tab--on) { background: rgb(255 255 255 / 0.18); }
  .tabbar__tab--on {
    background: var(--lux-tabbar-active-bg);
    color: var(--lux-tabbar-active-fg);
    font-weight: 800;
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
    border-radius: 0 0 var(--lux-radius-md) var(--lux-radius-md);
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
  .pillband--overflow { border-top: 1px dashed var(--lux-border-strong); padding-top: var(--lux-space-1_5); }
  .pillband__caption {
    font-size: var(--lux-text-xs);
    font-weight: 700;
    color: var(--lux-text-muted);
    margin-right: var(--lux-space-1);
  }
  /* A2 (Auke, 26 Jul): the round teal sub-pills are gone. Both rows are now SegmentedControl — the same
     connected square choice-list as the header — so .pill / .lradio and their variants have no markup
     left to style and were deleted rather than left to rot. The two GROUPS are still tellable apart
     without colour: the overflow row keeps its caption, its dashed rule above, and the smaller size. */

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
  .charthead__title {
    font-family: var(--lux-font-display);
    font-size: var(--lux-text-xl);
    line-height: 1.1;
    text-transform: uppercase;
    letter-spacing: 0.06em;
    color: var(--lux-text);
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
