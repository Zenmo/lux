<script lang="ts">
  // The right-hand results area, reorganized from the AnyLogic UI_Results agent. Instead of one flat radio-button
  // list over ~18 charts, the charts are grouped into a few CATEGORIES (see lib/results.ts) navigated with a
  // compact tab bar; the active category shows its charts as a scrollable stack of cards. Charts the engine can
  // already feed render live; the rest show an honest "nog geen data" card (the AnyLogic gr_chartBlocker analogue).
  // Svelte 5 runes keep it fine-grained: switching category or recomputing only touches the affected cards.
  import Panel from './Panel.svelte'
  import KpiCard from './KpiCard.svelte'
  import ChartPanel from './ChartPanel.svelte'
  import InfoPopover from './InfoPopover.svelte'
  import { CHART_INFO } from '../chartInfo.js'
  import { rovingTabs } from '../tablist.js'
  import { yearBalanceOption, weekOption, sankeyOption, netLoadOption,
    batterySocOption, batteryWeekLoadOption, batteryCapacityText,
    co2MonthlyOption, co2PieOption, co2TotalKg, EC_NAME, ASSET_NAME,
    energyCostsOption, energyCostsTotals, capexOpexKpis, connectionCostsOption, totalCostsOption,
    monthlyBalanceOption, monthlyBalanceBuckets, assetFlowsOption, hasAssetFlows,
    type SankeyData, type NetLoadData, type NetLoadMode, type WeekSlice,
    type BatteriesData, type BatteryMode, type Co2Data, type CostsData, type AssetFlow } from '../charts.js'
  import { fmtMWh, fmt1, fmt1f, fmt2f, fmtPct, fmtEur } from '../format.js'
  import { getScope } from '../api.js'
  import { CATEGORIES, chartsIn, availableCount, type ChartCategory, type ChartDef } from '../results'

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

  let active = $state<ChartCategory>('overzicht')
  // ChartBalans jaar/maand-subview (het origineel toggelt gr_year <-> gr_monthlyTotals; f_setMonthlyCharts
  // aggregeert dezelfde jaar-balansreeks naar 12 maandbuckets). Maand alleen zinvol bij een volledige jaarrun.
  const BALANS_MODES = [
    { id: 'jaar', label: 'Jaar' },
    { id: 'maand', label: 'Maand' },
  ] as const
  let balansMode = $state<'jaar' | 'maand'>('jaar')
  // Netbelasting sub-plot toggle (jaar / seizoen / dag-nacht / week) — swapping it re-runs the builder on the
  // reused ECharts instance (the fast recompute the panel showcases).
  const NET_MODES: ReadonlyArray<{ id: NetLoadMode; label: string }> = [
    { id: 'jaar', label: 'Jaar' },
    { id: 'seizoen', label: 'Seizoen' },
    { id: 'dagnacht', label: 'Dag/nacht' },
    { id: 'week', label: 'Week' },
  ]
  let netMode = $state<NetLoadMode>('jaar')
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
  const assetTypes = $derived<string[]>((data.costs?.capexOpex?.assets ?? []).map((a) => a.asset ?? ''))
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
  const cards = $derived<readonly ChartDef[]>(chartsIn(active))
  // Een categorie zonder enige beschikbare grafiek (Kosten, Milieu) krijgt één nette samenvattingskaart
  // i.p.v. een rij identieke dashed "nog geen data"-kaarten.
  const anyAvailable = $derived(cards.some((c) => c.available))
  const activeLabel = $derived(CATEGORIES.find((c) => c.id === active)?.label ?? '')
  const k = $derived(data.kpis)
  const closes = $derived(
    k.energyBalanceClosure_MWh != null && Math.abs(k.energyBalanceClosure_MWh) < 1e-6,
  )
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

<div class="flex h-full flex-col gap-3">
  <!-- Header: scenario + the category tab bar (replaces the AnyLogic radio group) -->
  <div class="lux-panel px-4 py-3">
    <div class="flex flex-wrap items-baseline justify-between gap-2">
      <h2 class="font-heading text-lg font-semibold">{data.scenario}</h2>
      {#if busy}<span class="text-xs text-accent">herrekenen…</span>{/if}
    </div>
    <div class="mt-3 flex flex-wrap gap-1" role="tablist" aria-label="Resultaten" use:rovingTabs>
      {#each CATEGORIES as cat (cat.id)}
        {@const avail = availableCount(cat.id)}
        <button
          role="tab"
          id={`cat-tab-${cat.id}`}
          aria-selected={active === cat.id}
          aria-controls="results-tabpanel"
          class="lux-btn lux-btn--sm {active === cat.id ? 'lux-btn--primary' : 'lux-btn--ghost'}"
          onclick={() => (active = cat.id)}>
          {cat.label}{#if avail > 0}<span class="ml-1 text-xs opacity-70">{avail}</span>{/if}
        </button>
      {/each}
    </div>
  </div>

  <!-- The active category's charts, as cards -->
  <div id="results-tabpanel" role="tabpanel" aria-labelledby={`cat-tab-${active}`} tabindex="0" class="flex flex-col gap-3 focus-visible:outline-none">
  {#if !anyAvailable}
    <!-- Hele categorie (Kosten/Milieu) nog leeg: één nette samenvatting i.p.v. losse dashed kaarten -->
    <div class="lux-panel p-5">
      <div class="flex items-start gap-3">
        <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="var(--lux-accent)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" class="mt-0.5 shrink-0"><circle cx="12" cy="12" r="9"/><path d="M12 8v4M12 16h.01"/></svg>
        <div>
          <h3 class="font-heading text-base font-semibold">{activeLabel} — nog niet beschikbaar</h3>
          <p class="mt-1 text-sm text-muted">Deze grafieken vergen kosten-, tarief- of CO₂-modules die nog niet naar de headless-engine zijn geport. De opzet staat er al; de data volgt zodra die modules geland zijn.</p>
        </div>
      </div>
      <ul class="mt-4 flex flex-col gap-2">
        {#each cards as chart (chart.id)}
          <li class="flex items-center justify-between gap-3 rounded-md border border-dashed border-border px-3 py-2">
            <span class="text-sm text-text">{chart.title}</span>
            <span class="text-xs text-faint">{chart.source}</span>
          </li>
        {/each}
      </ul>
    </div>
  {:else}
  {#each cards as chart (chart.id)}
    {#if chart.available}
      <Panel title={chart.title}>
        {#snippet info()}
          {@const ci = CHART_INFO[chart.id]}
          {#if ci}<InfoPopover title={chart.title} info={ci} />{/if}
        {/snippet}
        {#if chart.id === 'kpiSummary'}
          <div class="lux-kpi-grid--sm grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3" class:opacity-60={busy}>
            <KpiCard label="Productie" value={fmtMWh(k.totalElectricityProduced_MWh)} unit="MWh" deltaText={deltaText('totalElectricityProduced_MWh', fmtMWh)} />
            <KpiCard label="Verbruik" value={fmtMWh(k.totalElectricityConsumed_MWh)} unit="MWh" deltaText={deltaText('totalElectricityConsumed_MWh', fmtMWh)} />
            <KpiCard label="Import" value={fmtMWh(k.totalEnergyImport_MWh)} unit="MWh" deltaText={deltaText('totalEnergyImport_MWh', fmtMWh)} />
            <KpiCard label="Export" value={fmtMWh(k.totalEnergyExport_MWh)} unit="MWh" deltaText={deltaText('totalEnergyExport_MWh', fmtMWh)} />
            <KpiCard label="Zelfconsumptie" value={fmtPct(k.collectiveSelfConsumption_fr)} deltaText={deltaText('collectiveSelfConsumption_fr', fmt1, true)} />
            <KpiCard label="Zelfvoorziening" value={fmtPct(k.individualSelfSufficiency_fr)} deltaText={deltaText('individualSelfSufficiency_fr', fmt1, true)} />
            <KpiCard label="Balanssluiting" value={closes ? '≈ 0' : fmt1(k.energyBalanceClosure_MWh)} unit="MWh"
                     good={closes} context="import + productie − (export + verbruik + Δopslag)" />
          </div>
        {:else if chart.id === 'balans'}
          <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
            <p class="text-xs text-faint">
              {#if balansMode === 'jaar'}
                Per kwartier (35.040 stappen). <span style="color:var(--dv-batt)">Onder nul = teruglevering</span> ·
                <span style="color:var(--dv-cap)">boven nul = afname</span>.
              {:else}
                Per maand (MWh): <span style="color:var(--dv-batt)">teruglevering</span> vs. <span style="color:var(--dv-cap)">afname</span>.
              {/if}
            </p>
            <div class="flex items-center gap-2">
              {#if isFullYear}
                <!-- ChartBalans jaar/maand-subview (gr_year <-> gr_monthlyTotals) -->
                <div class="flex gap-1" role="tablist" aria-label="Balans-periode" use:rovingTabs>
                  {#each BALANS_MODES as m (m.id)}
                    <button
                      role="tab"
                      id={`balans-tab-${m.id}`}
                      aria-selected={balansMode === m.id}
                      aria-controls="balans-panel"
                      class="lux-btn lux-btn--sm {balansMode === m.id ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                      onclick={() => (balansMode = m.id)}>{m.label}</button>
                  {/each}
                </div>
              {/if}
              <!-- Kwartierwaarden- (jaar) of maandtotalen- (maand) export, analoog aan de PNG-export -->
              <button
                type="button"
                onclick={() => (balansMode === 'jaar' ? exportQuarterHourCsv() : exportMonthlyBalansCsv())}
                title={balansMode === 'jaar' ? 'Download de 35.040 kwartierwaarden als CSV' : 'Download de maandtotalen als CSV'}
                class="lux-btn lux-btn--sm lux-btn--ghost inline-flex items-center gap-1.5">
                <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><path d="M7 10l5 5 5-5"/><path d="M12 15V3"/></svg>
                CSV
              </button>
            </div>
          </div>
          <div id="balans-panel" role="tabpanel" aria-labelledby={`balans-tab-${balansMode}`} tabindex="0" class="focus-visible:outline-none">
            {#if balansMode === 'jaar'}
              <ChartPanel build={() => yearBalanceOption(data, data.netLoad)} height={232} label="jaarbalans" />
            {:else}
              <ChartPanel build={() => monthlyBalanceOption(data.yearBalance_kW, data.timeParameters?.timeStep_h ?? 0.25)} height={232} label="maandbalans" />
            {/if}
          </div>
        {:else if chart.id === 'profielen'}
          <div class="grid gap-3 sm:grid-cols-2" class:opacity-60={busy}>
            <div>
              <p class="mb-1 text-xs text-faint">Zomerweek — productie (—) vs. verbruik (- -).</p>
              <ChartPanel build={() => weekOption(data.summerWeek)} height={150} label="zomer" />
            </div>
            <div>
              <p class="mb-1 text-xs text-faint">Winterweek — productie (—) vs. verbruik (- -).</p>
              <ChartPanel build={() => weekOption(data.winterWeek)} height={150} label="winter" />
            </div>
          </div>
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
            <p class="mb-2 text-xs text-faint">Jaartotaal per apparaat (MWh): <span style="color:var(--dv-cat-4)">verbruik</span> en <span style="color:var(--dv-pv)">opwek/teruglevering</span>, uitgesplitst uit de elektriciteitsstromen.</p>
            <ChartPanel build={() => assetFlowsOption(data.assetFlows)} height={300} label="apparaten" />
          {/if}
        {:else if chart.id === 'aansluitingen'}
          {@const totalGc = data.gridConnections?.length ?? 0}
          <div class="mb-2 flex flex-wrap items-center gap-2">
            <label class="relative flex-1 min-w-[160px]">
              <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="var(--lux-text-faint)" stroke-width="2" stroke-linecap="round" aria-hidden="true" class="pointer-events-none absolute left-2.5 top-1/2 -translate-y-1/2"><circle cx="11" cy="11" r="7"/><path d="m21 21-4.3-4.3"/></svg>
              <input
                type="search"
                bind:value={gcFilter}
                placeholder="Filter op naam of type…"
                aria-label="Filter aansluitingen"
                class="w-full rounded-md border border-border bg-surface py-1.5 pl-8 pr-2 text-sm text-text placeholder:text-faint focus-visible:border-accent focus-visible:outline-none" />
            </label>
            <span class="text-xs text-faint tabular-nums">{gcRows.length === totalGc ? totalGc : `${gcRows.length}/${totalGc}`}</span>
            <button
              type="button"
              onclick={exportGcCsv}
              title="Download de (gefilterde) tabel als CSV"
              class="lux-btn lux-btn--sm lux-btn--ghost inline-flex items-center gap-1.5">
              <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><path d="M7 10l5 5 5-5"/><path d="M12 15V3"/></svg>
              CSV
            </button>
          </div>
          <div class="lux-scroll max-h-[280px] overflow-auto rounded-md border border-border">
            <table class="w-full border-collapse text-sm">
              <thead>
                <tr>
                  {#each [['id', 'Aansluiting', 'left'], ['produced_MWh', 'Geprod.', 'right'], ['consumed_MWh', 'Verbruik', 'right'], ['import_MWh', 'Import', 'right'], ['export_MWh', 'Export', 'right']] as [key, label, align] (key)}
                    <th aria-sort={gcAriaSort(key)} class="sticky top-0 border-b border-border bg-surface p-0 font-semibold text-faint">
                      <button
                        type="button"
                        onclick={() => gcSort(key)}
                        class="flex w-full items-center gap-0.5 px-3 py-2 hover:text-text focus-visible:text-text focus-visible:outline-none {align === 'right' ? 'justify-end' : 'justify-start'}">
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
        {:else if chart.id === 'sankey'}
          <p class="mb-2 text-xs text-faint">
            Jaarstromen (MWh): <span style="color:var(--dv-pv)">eigen opwek</span> → verbruik (zelfconsumptie),
            import per drager → verbruik, en <span style="color:var(--dv-cat-1)">export</span>.
          </p>
          <ChartPanel build={() => sankeyOption(data.sankey)} height={260} label="sankey" />
        {:else if chart.id === 'netbelasting'}
          <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
            <p class="text-xs text-faint">Gesorteerd van piekafname (links) naar piekteruglevering (rechts).</p>
            <div class="flex gap-1" role="tablist" aria-label="Periode" use:rovingTabs>
              {#each NET_MODES as m (m.id)}
                <button
                  role="tab"
                  id={`net-tab-${m.id}`}
                  aria-selected={netMode === m.id}
                  aria-controls="netload-panel"
                  class="lux-btn lux-btn--sm {netMode === m.id ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                  onclick={() => (netMode = m.id)}>{m.label}</button>
              {/each}
            </div>
          </div>
          <div id="netload-panel" role="tabpanel" aria-labelledby={`net-tab-${netMode}`} tabindex="0" class="focus-visible:outline-none">
            {#if netMode === 'jaar'}
              <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(120px,1fr))] gap-2" class:opacity-60={busy}>
                <KpiCard label="Piek afname" value={fmt1(data.netLoad?.peakDelivery_kW)} unit="kW" />
                <KpiCard label="Piek teruglevering" value={fmt1(data.netLoad?.peakFeedin_kW)} unit="kW" />
              </div>
            {/if}
            <ChartPanel build={() => netLoadOption(data.netLoad, netMode)} height={220} label={`netbelasting ${netMode}`} />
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
              <div class="flex gap-1" role="tablist" aria-label="Periode batterijen" use:rovingTabs>
                {#each BAT_MODES as m (m.id)}
                  <button
                    role="tab"
                    id={`bat-tab-${m.id}`}
                    aria-selected={batMode === m.id}
                    aria-controls="batteries-panel"
                    class="lux-btn lux-btn--sm {batMode === m.id ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                    onclick={() => (batMode = m.id)}>{m.label}</button>
                {/each}
              </div>
            </div>
            <div id="batteries-panel" role="tabpanel" aria-labelledby={`bat-tab-${batMode}`} tabindex="0" class="focus-visible:outline-none">
              <ChartPanel build={() => batterySocOption(data.batteries, batMode)} height={170} label={`batterij-soc ${batMode}`} />
              {#if batMode !== 'jaar'}
                <p class="mb-1 mt-2 text-xs text-faint">Netto belasting net in dezelfde week, met de capaciteitsgrens (gestreept = geschat).</p>
                <ChartPanel build={() => batteryWeekLoadOption(batMode === 'zomer' ? data.batteries?.summerWeek : data.batteries?.winterWeek, data.netLoad)} height={170} label={`batterij-netbelasting ${batMode}`} />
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
              <div class="flex flex-wrap gap-1" role="tablist" aria-label="Energiedrager" use:rovingTabs>
                {#each [...co2Carriers, 'Totaal'] as opt (opt)}
                  <button
                    role="tab"
                    id={`co2-tab-${opt}`}
                    aria-selected={co2Effective === opt}
                    aria-controls="co2-panel"
                    class="lux-btn lux-btn--sm {co2Effective === opt ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                    onclick={() => co2Select(opt)}>{opt === 'Totaal' ? 'Totaal' : (EC_NAME[opt] ?? opt)}</button>
                {/each}
              </div>
              {#if co2Effective === 'Totaal' && fullYear}
                <!-- button_selectedSupportChart (alleen zichtbaar bij Totaal): wissel maand- <-> verdelingsweergave -->
                <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost"
                  onclick={() => (co2Support = co2Support === 'Monthly' ? 'Pie' : 'Monthly')}>
                  {co2Support === 'Monthly' ? 'Totaal verdeling' : 'Maandelijkse verdeling'}
                </button>
              {/if}
            </div>
            <div id="co2-panel" role="tabpanel" aria-labelledby={`co2-tab-${co2Effective}`} tabindex="0" class="focus-visible:outline-none">
              {#if showMonthly}
                <p class="mb-1 text-xs text-faint">CO₂-uitstoot per maand (ton), door energie-import{co2Effective === 'Totaal' ? ' van alle dragers' : ''}.</p>
                <ChartPanel build={() => co2MonthlyOption(data.co2, co2Effective)} height={200} label={`co2 per maand ${co2Effective}`} />
              {:else if co2Effective === 'Totaal'}
                <p class="mb-1 text-xs text-faint">Verdeling van de jaaruitstoot over de dragers (ton).</p>
                <ChartPanel build={() => co2PieOption(data.co2)} height={220} label="co2 verdeling dragers" />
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
            <div class="mb-2 flex flex-wrap items-center gap-1" role="tablist" aria-label="Energiedrager kosten" use:rovingTabs>
              <!-- cb_energyCarrierSelection (f_initializeECSelectionComboBox): actieve dragers in vaste volgorde + 'Totaal' -->
              {#each [...ecCarriers, 'Totaal'] as opt (opt)}
                <button
                  role="tab"
                  id={`ec-tab-${opt}`}
                  aria-selected={ecEffective === opt}
                  aria-controls="energycosts-panel"
                  class="lux-btn lux-btn--sm {ecEffective === opt ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                  onclick={() => (ecSel = opt)}>{opt === 'Totaal' ? 'Totaal' : (EC_NAME[opt] ?? opt)}</button>
              {/each}
            </div>
            <div id="energycosts-panel" role="tabpanel" aria-labelledby={`ec-tab-${ecEffective}`} tabindex="0" class="focus-visible:outline-none">
              {#if fullYear}
                <!-- f_setChartEnergyCostsValues r.381: maandgrafiek alleen bij een run van >= 8760 uur -->
                <p class="mb-1 text-xs text-faint">Per maand: importkosten en exportopbrengst (staafjes, linkeras) en de netto energiekosten (lijn, rechteras).</p>
                <ChartPanel build={() => energyCostsOption(data.costs?.energy, ecEffective)} height={220} label={`energiekosten ${ecEffective}`} />
              {/if}
            </div>
          {/if}
        {:else if chart.id === 'capexOpex'}
          {#if !data.costs?.capexOpex || assetTypes.length === 0}
            <div class="flex items-start gap-3 rounded-md border border-dashed border-border p-4">
              <p class="text-sm text-text">Geen kosten-data in deze payload (oudere engine-snapshot of geen actieve assets).</p>
            </div>
          {:else}
            {@const co = capexOpexKpis(data.costs?.capexOpex, assetEffective)}
            <div class="mb-2 flex flex-wrap items-center gap-1" role="tablist" aria-label="Asset-type" use:rovingTabs>
              <!-- cb_assetSelection (f_initializeAssetSelectionButtons): actieve assets in vaste volgorde + 'Totaal'; startselectie = Totaal -->
              {#each [...assetTypes, 'Totaal'] as opt (opt)}
                <button
                  role="tab"
                  id={`asset-tab-${opt}`}
                  aria-selected={assetEffective === opt}
                  aria-controls="capexopex-panel"
                  class="lux-btn lux-btn--sm {assetEffective === opt ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                  onclick={() => (assetSel = opt)}>{opt === 'Totaal' ? 'Totaal' : (ASSET_NAME[opt] ?? opt)}</button>
              {/each}
            </div>
            <!-- f_setYearlyKPIs (ChartCAPEXAndOPEX r.204-221): levensduur + CAPEX/OPEX per jaar en over de levensduur;
                 bij 'Totaal' is de levensduur vast 20 jaar (r.191-197, bewuste keuze origineel) -->
            <div id="capexopex-panel" role="tabpanel" aria-labelledby={`asset-tab-${assetEffective}`} tabindex="0"
                 class="grid grid-cols-[repeat(auto-fit,minmax(150px,1fr))] gap-2 focus-visible:outline-none" class:opacity-60={busy}>
              <KpiCard label="Geschatte levensduur" value={fmt2f(co.lifetime_yr)} unit="jaar"
                       context={assetEffective === 'Totaal' ? 'vast 20 jaar voor het totaal' : 'catalogus per asset-type'} />
              <KpiCard label="CAPEX" value={fmtEur(co.capex_eurpyr)} unit="/jaar" context={`${fmtEur(co.capexTotal_eur)} over de levensduur`} />
              <KpiCard label="OPEX" value={fmtEur(co.opex_eurpyr)} unit="/jaar" context={`${fmtEur(co.opexTotal_eur)} over de levensduur`} />
              <KpiCard label="CAPEX & OPEX" value={fmtEur(co.combined_eurpyr)} unit="/jaar" context={`${fmtEur(co.combinedTotal_eur)} over de levensduur`} />
            </div>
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
              <ChartPanel build={() => connectionCostsOption(gcCosts?.connection)} height={220} label={`aansluitkosten ${highlightId}`} />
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
            <ChartPanel build={() => totalCostsOption(gcCosts?.total)} height={220} label={`totale kosten ${highlightId}`} />
          {/if}
        {/if}
      </Panel>
    {:else}
      <!-- gr_chartBlocker analogue: the chart exists in the organization, data volgt uit de engine -->
      <div class="lux-panel flex items-start gap-3 border-dashed p-4 opacity-90">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="var(--lux-text-faint)" stroke-width="2" aria-hidden="true" class="mt-0.5 shrink-0"><path d="M3 3v18h18"/><path d="M7 14l3-3 3 3 4-5"/></svg>
        <div>
          <div class="font-heading text-sm font-semibold">{chart.title}</div>
          <p class="mt-1 text-xs text-muted">{chart.note}</p>
          <p class="mt-1 text-xs text-faint">Bron: {chart.source} · nog geen engine-data</p>
        </div>
      </div>
    {/if}
  {/each}
  {/if}
  </div>
</div>
