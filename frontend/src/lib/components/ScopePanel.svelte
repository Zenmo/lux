<script lang="ts">
  // L5.4 — kaartklik → per-scope-resultaten. Detailpaneel voor één aansluiting (GridConnection) of één
  // trafo/station (GridNode), gevoed door GET /scope?type=gc|node&id=... (CatalogServer.handleScope; payload =
  // RapidRunSerializer.gcDetailMap r.155-192 / nodeDetailMap r.204-234). Het paneel HERGEBRUIKT de bestaande
  // chart-builders (weekOption, sankeyOption, netLoadOption, connectionCostsOption, totalCostsOption) op de
  // per-scope-payload — geen nieuwe chartlogica, dus dezelfde faithful drempels/kleuren/assen als het gebied.
  // In het origineel is dit de scope-keuze van UI_Results (v_selectedResultScope GRIDCONNECTION/GRIDNODE):
  // dezelfde charts, ander scope-object; f_activateChartBlocker blokkeert wat een scope niet ondersteunt.
  import Panel from './Panel.svelte'
  import KpiCard from './KpiCard.svelte'
  import ChartPanel from './ChartPanel.svelte'
  import Skeleton from './Skeleton.svelte'
  import SegmentedControl from './SegmentedControl.svelte'
  import { getScope, getCoop } from '../api.js'
  import { t, tf, modeName, type LabelKey } from '../i18n/labels'
  import { weekOption, sankeyOption, netLoadOption, connectionCostsOption, totalCostsOption,
    type NetLoadMode, type NetLoadData, type WeekSlice, type SankeyData, type CostsData } from '../charts.js'
  import { fmtMWh, fmt1, fmtEur } from '../format.js'

  // G4-②: a third scope — 'coop' = the BUILDING TOTAL of a multi-connection building (spec §8, index 0).
  // `id` is then the BAG pand id (display only) and `ids` are the connections the engine aggregates.
  // G4-③: the same 'coop' scope carries a FILTER SELECTION (`kind: 'selection'`), which is what f_applyFilter
  // does too — `c_selectedGridConnections.size() > 1` ⇒ `f_addEnergyCoop(...)` ⇒ `f_updateResultsUI(coop)`.
  // G4-⑤: and two more origins for the SAME scope — `kind: 'hub'` (the energy hub's members, what
  // `f_finalizeEnergyHubConfiguration` copies into `v_energyHubCoop`) and `kind: 'contract'` (the two
  // connections of one capacity-sharing contract). All four are one engine call: POST /coop over the ids.
  // One scope, four origins; only the heading differs.
  export interface ScopeSel {
    type: 'gc' | 'node' | 'coop'
    id: string
    ids?: readonly string[]
    kind?: 'building' | 'selection' | 'hub' | 'contract'
  }

  // ---- /scope-payloadvormen (subset die we tonen; contract = RapidRunSerializer) --------------------------------
  interface GcKpis {
    produced_MWh?: number | null; consumed_MWh?: number | null
    import_MWh?: number | null; export_MWh?: number | null
    peakDelivery_kW?: number | null; peakFeedin_kW?: number | null
    selfConsumed_MWh?: number | null; curtailed_MWh?: number | null
  }
  interface GcDetail {
    id: string; scope?: string; active?: boolean; parentId?: string | null
    kpis?: GcKpis | null; sankey?: SankeyData | null
    summerWeek?: WeekSlice | null; winterWeek?: WeekSlice | null
    netLoad?: NetLoadData | null; costs?: CostsData | null
  }
  interface NodePeriod { import_MWh?: number | null; export_MWh?: number | null; excessImport_MWh?: number | null; excessExport_MWh?: number | null }
  interface NodeNetLoad extends NetLoadData { capacity_kW?: number | null; peakLoad_kW?: number | null }
  interface NodeDetail {
    id: string; parentId?: string | null; type?: string | null; carrier?: string | null
    capacity_kW?: number | null; originalCapacity_kW?: number | null
    import_MWh?: number | null; export_MWh?: number | null
    excessImport_MWh?: number | null; excessExport_MWh?: number | null
    peakLoad_kW?: number | null; peakFeedin_kW?: number | null
    periods?: Record<string, NodePeriod> | null
    gridConnectionIds?: string[] | null; childNodeIds?: string[] | null
    netLoad?: NodeNetLoad | null
  }

  let { dataset, scope, payload, busy = false, stale = false, onback, onpick }: {
    dataset: string
    scope: ScopeSel
    /** de bulk-/results-payload — alleen als her-fetch-trigger (objectidentiteit wisselt per herberekening) + fullYear */
    payload: { timeParameters?: { steps?: number; timeStep_h?: number } } | null
    busy?: boolean
    /** A-47: something is queued in the left rail and has not been computed. These numbers come from the
        same run as everything else on the screen, so they wear the same word and the same grey. */
    stale?: boolean
    onback: () => void
    onpick?: (sel: ScopeSel) => void
  } = $props()

  /** A-47 — one flag for "what is on this panel may not match the controls any more". `busy` was already
      dimming these blocks while a run was in flight; `stale` is the other half of the same statement. */
  const dimmed = $derived(busy || stale)

  /** /coop payload (CatalogServer.handleCoop -> RapidRunSerializer.coopDetailMap). */
  interface CoopDetail {
    memberIds?: string[] | null; memberCount?: number | null; activeMemberCount?: number | null
    kpis?: GcKpis | null; sankey?: SankeyData | null
    summerWeek?: WeekSlice | null; winterWeek?: WeekSlice | null; netLoad?: NetLoadData | null
  }

  let detail = $state<GcDetail | NodeDetail | CoopDetail | null>(null)
  let err = $state<string | null>(null)
  let loading = $state(false)
  let seq = 0 // verouderde responses (snel doorklikken) niet meer toepassen

  $effect(() => {
    const ds = dataset
    const type = scope?.type
    const id = scope?.id
    const ids = scope?.ids
    void payload // her-fetch na elke herberekening: de accumulators achter /scope zijn dan ververst
    detail = null; err = null
    if (!ds || !type || !id) return
    const my = ++seq
    loading = true
    const req = type === 'coop' ? getCoop(ds, [...(ids ?? [])]) : getScope(ds, type, id)
    req
      .then((d: GcDetail | NodeDetail | CoopDetail) => { if (my === seq) detail = d })
      .catch((e: unknown) => { if (my === seq) err = e instanceof Error ? e.message : String(e) })
      .finally(() => { if (my === seq) loading = false })
  })

  const gc = $derived<GcDetail | null>(scope?.type === 'gc' ? (detail as GcDetail | null) : null)
  const node = $derived<NodeDetail | null>(scope?.type === 'node' ? (detail as NodeDetail | null) : null)
  const coop = $derived<CoopDetail | null>(scope?.type === 'coop' ? (detail as CoopDetail | null) : null)
  const coopHasFlows = $derived<boolean>(!!coop?.sankey && Object.values(coop.sankey).some((v) => typeof v === 'number' && v > 0.001))

  // Netbelasting-periodekeuze — zelfde vier sub-plots als het gebiedspaneel (ChartNetbelasting).
  const NET_MODES = $derived<ReadonlyArray<{ id: NetLoadMode; label: string }>>([
    { id: 'jaar', label: t('common.year') },
    { id: 'seizoen', label: t('scope.net.season') },
    { id: 'dagnacht', label: t('scope.net.dayNight') },
    { id: 'week', label: t('common.week') },
  ])
  let netMode = $state<NetLoadMode>('jaar')

  // Trafo-duurkromme: zelfde zeven krommes, maar de envelop is de FYSIEKE capaciteit van de trafo (±, uit de
  // netdata — geen contract-schatting), dus 'known' = doorgetrokken lijn (nodeLoadOf: capacity_kW).
  const nodeNetLoad = $derived<NetLoadData | null>(
    node?.netLoad
      ? { ...node.netLoad,
          contractedDeliveryCapacity_kW: node.netLoad.capacity_kW,
          contractedFeedinCapacity_kW: node.netLoad.capacity_kW,
          deliveryCapacityKnown: true, feedinCapacityKnown: true }
      : null,
  )

  // Belastingsgraad = grootste piek (afname of teruglevering, |kW|) / capaciteit — zelfde definitie als de
  // knelpunt-kaartlaag. peakFeedin_kW is de min van de balans (negatief bij teruglevering).
  const nodeRatio = $derived<number | null>(
    node && (node.capacity_kW ?? 0) > 0 && (node.peakLoad_kW != null || node.peakFeedin_kW != null)
      ? Math.max(node.peakLoad_kW ?? 0, -(node.peakFeedin_kW ?? 0), 0) / (node.capacity_kW as number)
      : null,
  )

  // Sankey alleen tonen als er een stroom boven de AnyLogic-drempel (0.001 MWh) is — anders is de kaart leeg.
  const gcHasFlows = $derived<boolean>(!!gc?.sankey && Object.values(gc.sankey).some((v) => typeof v === 'number' && v > 0.001))

  const fullYear = $derived(((payload?.timeParameters?.steps ?? 0) * (payload?.timeParameters?.timeStep_h ?? 0)) >= 8760)

  // OL_GridNodeType → NL (LVLV/MVLV/MVMV/HVMV/HT, model/OL_GridNodeType.java r.4-10).
  const NODE_TYPE_KEY: Readonly<Record<string, LabelKey>> = {
    LVLV: 'scope.nodeType.LVLV',
    MVLV: 'scope.nodeType.MVLV',
    MVMV: 'scope.nodeType.MVMV',
    HVMV: 'scope.nodeType.HVMV',
    // GERECONSTRUEERD: HVHV is nieuw in zero_engine@2c87d49; er bestaat nergens een team-authored NL-tekst voor
    // grid-node-types (deze hele map is lux2-eigen), dus deze regel is in dezelfde stijl bijgezet zodat een
    // HVHV-knooppunt geen kale code toont. Geen enkele dataset bevat er vandaag één.
    HVHV: 'scope.nodeType.HVHV',
    HT: 'scope.nodeType.HT',
  }
  /** The node type in the active language; an unknown type falls back to the generic word. */
  const nodeTypeName = (code: string): string => t(NODE_TYPE_KEY[code] ?? 'scope.nodeType.fallback')

  // Waar een 'coop'-scope vandaan komt — vier herkomsten, één engine-aanroep (POST /coop over de ids).
  const COOP_KIND_LABEL = {
    building: 'scope.coop.title',
    selection: 'scope.selection.title',
    hub: 'scope.hub.title',
    contract: 'scope.contract.title',
  } as const
  // Periodes-splits van f_nodeMetering/f_calculateKPIs, in serializer-volgorde (nodeDetailMap r.209-222).
  const PERIOD_ROWS: ReadonlyArray<[string, LabelKey]> = [
    ['summerWeek', 'scope.period.summerWeek'],
    ['winterWeek', 'scope.period.winterWeek'],
    ['daytime', 'scope.period.daytime'],
    ['nighttime', 'scope.period.nighttime'],
    ['weekday', 'scope.period.weekday'],
    ['weekend', 'scope.period.weekend'],
  ]
  const hasExcess = $derived<boolean>(
    !!node?.periods && Object.values(node.periods).some((p) => (p?.excessImport_MWh ?? 0) > 0 || (p?.excessExport_MWh ?? 0) > 0),
  )
</script>

<!-- `is-stale` dims every chart on this panel, the same way and by the same amount as the tile grids above
     them (A-47 defect 8) — the rule is in the style block at the bottom. -->
<div class="flex h-full flex-col gap-3" class:is-stale={dimmed}>
  <!-- Kop: terug naar het gebied + scope-titel -->
  <div class="lux-panel px-4 py-3">
    <button type="button" onclick={onback}
            class="lux-btn lux-btn--sm lux-btn--ghost -ml-1 inline-flex items-center gap-1.5">
      <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M19 12H5M12 19l-7-7 7-7"/></svg>
      {t('scope.back')}
    </button>
    <div class="mt-2 flex flex-wrap items-baseline justify-between gap-2">
      <div class="min-w-0">
        <div class="text-xs text-faint" data-testid="scope-kicker">{scope.type === 'gc' ? t('common.connection') : scope.type === 'coop' ? t(COOP_KIND_LABEL[scope.kind ?? 'building']) : nodeTypeName(node?.type ?? '')}</div>
        <h2 class="lux-panel-title break-all">{scope.id}</h2>
      </div>
      {#if busy}
        <span class="text-xs text-accent">{t('scope.recomputing')}</span>
      {:else if stale}
        <!-- A-47: these numbers are from the same run as the area's, so they wear the same word. Without it
             a reader who queued three settings and then clicked a building saw a screen full of previous-run
             figures with no mark of any kind on them. -->
        <span class="stale-tag" data-testid="scope-stale-tag">{t('results.stale.tag')}</span>
      {/if}
    </div>
    {#if gc?.parentId}
      <p class="mt-1 text-xs text-muted">
        {t('scope.behind')}
        <button type="button" class="text-accent underline decoration-dotted underline-offset-2 hover:decoration-solid"
                onclick={() => onpick?.({ type: 'node', id: gc?.parentId ?? '' })}
                title={t('scope.showTrafoResults')}>{gc.parentId}</button>
      </p>
    {:else if node?.parentId}
      <p class="mt-1 text-xs text-muted">
        {t('scope.feedsInto')}
        <button type="button" class="text-accent underline decoration-dotted underline-offset-2 hover:decoration-solid"
                onclick={() => onpick?.({ type: 'node', id: node?.parentId ?? '' })}
                title={t('scope.showParentResults')}>{node.parentId}</button>
      </p>
    {/if}
  </div>

  {#if loading}
    <section class="lux-panel p-4">
      <Skeleton h="1.1rem" w="45%" />
      <div class="mt-4 grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3">
        {#each Array(6) as _, i (i)}<Skeleton h="3.5rem" w="100%" />{/each}
      </div>
      <div class="mt-4"><Skeleton h="9rem" w="100%" /></div>
    </section>
  {:else if err}
    <section class="lux-panel p-4">
      <p class="text-sm text-danger-fg">{tf('scope.loadError', { err: err ?? '' })}</p>
      <p class="mt-1 text-xs text-muted">{t('scope.loadErrorNote')}</p>
    </section>
  {:else if gc && !gc.kpis}
    <!-- gcDetailMap r.164-167: inactieve aansluiting -> geen rapid-run-resultaten (kpis = null) -->
    <section class="lux-panel p-4">
      <p class="text-sm text-text">{t('scope.gcInactive')}</p>
    </section>
  {:else if gc}
    <!-- Zelfde zes kengetallen als de per-GC-samenvatting in de bulk-payload + de twee extra's van gcDetailMap -->
    <Panel title={t('results.chartTitle.kpiSummary')}>
      <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3" class:opacity-60={dimmed}>
        <KpiCard label={t('common.production')} value={fmtMWh(gc.kpis?.produced_MWh)} unit="MWh" />
        <KpiCard label={t('common.consumption')} value={fmtMWh(gc.kpis?.consumed_MWh)} unit="MWh" />
        <KpiCard label={t('common.import')} value={fmtMWh(gc.kpis?.import_MWh)} unit="MWh" />
        <KpiCard label={t('common.export')} value={fmtMWh(gc.kpis?.export_MWh)} unit="MWh" />
        <KpiCard label={t('common.peakOfftake')} value={fmt1(gc.kpis?.peakDelivery_kW)} unit="kW" />
        <KpiCard label={t('common.peakFeedin')} value={fmt1(gc.kpis?.peakFeedin_kW)} unit="kW" />
        <KpiCard label={t('scope.kpi.selfConsumption')} value={fmtMWh(gc.kpis?.selfConsumed_MWh)} unit="MWh" context={t('scope.kpi.selfConsumptionContext')} />
        <KpiCard label={t('scope.kpi.curtailed')} value={fmtMWh(gc.kpis?.curtailed_MWh)} unit="MWh" context={t('scope.kpi.curtailedContext')} />
      </div>
    </Panel>

    <Panel title={t('results.chartTitle.profielen')}>
      <!-- SUMMER ABOVE WINTER, each over the whole card — one column, never two (two colleagues asked for it,
           Auke agreed 29 Jul: "zo breed mogelijk en onder elkaar"). Measured on the real track: this panel
           lives in the right rail, so its card interior is 440 − 4 dock padding − 2 x 1 card border −
           2 x 16 card padding = 402 px (562 px on the wide rail, --lux-rail-right-w-wide 600 px from a 1700 px
           window up). Side by side, over the 12 px gutter, that was 195 px per week; weekOption's axes take
           72 px of any track (grid left 56 + right 16), so 672 quarter-hours had to share a 123 px plot —
           0,18 px per sample. Stacked, a week gets all 402 px = a 330 px plot = 0,49 px per quarter-hour
           (490 px = 0,73 on the wide rail), 2,7x the horizontal resolution.
           That is not cosmetic: what tells the two lines apart is the LINE SHAPE (production solid,
           consumption dashed, weekOption r.314-315), never the hue — and at 0,18 px per sample the dashes
           merge into a solid band, leaving colour as the only carrier. Widening gives the dash back.
           Height 300 is the number ResultsPanel uses for its own stacked week pairs, and that panel occupies
           this exact rail slot (App.svelte swaps the two on a map click), so a week must not change size when
           you click from the area to one connection. 402 x 300 and 562 x 300 leave a 330 x 258 / 490 x 258 px
           plot, so the week stays wider than it is tall on every window. -->
      <div class="grid gap-3" class:opacity-60={dimmed}>
        <div>
          <p class="mb-1 text-xs text-faint">{t('results.prof.summerWeekPC')}</p>
          <ChartPanel build={() => weekOption(gc?.summerWeek)} height={300} label={`${t('common.summerWeek')} ${scope.id}`} />
        </div>
        <div>
          <p class="mb-1 text-xs text-faint">{t('results.prof.winterWeekPC')}</p>
          <ChartPanel build={() => weekOption(gc?.winterWeek)} height={300} label={`${t('common.winterWeek')} ${scope.id}`} />
        </div>
      </div>
    </Panel>

    <Panel title={t('results.chartTitle.netbelasting')}>
      <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
        <p class="text-xs text-faint">{t('scope.ldc.gc')}</p>
        <SegmentedControl size="sm" ariaLabel={t('common.period')} controls="scope-netload-panel" idPrefix="scope-net-tab-"
                          value={netMode} onselect={(v) => (netMode = v)}
                          options={NET_MODES.map((m) => ({ value: m.id, label: m.label }))} />
      </div>
      <div id="scope-netload-panel" role="tabpanel" aria-labelledby={`scope-net-tab-${netMode}`} tabindex="0">
        <ChartPanel build={() => netLoadOption(gc?.netLoad, netMode)} height={200} label={`${t('results.chartTitle.netbelasting')} ${scope.id} ${modeName(netMode)}`} />
      </div>
    </Panel>

    {#if gcHasFlows}
      <Panel title={t('results.chartTitle.sankey')}>
        <p class="mb-2 text-xs text-faint">{t('scope.sankey.gc')}</p>
        <ChartPanel build={() => sankeyOption(gc?.sankey)} height={220} label={`${t('results.chartTitle.sankey')} ${scope.id}`} />
      </Panel>
    {/if}

    {#if gc.costs?.tariffsAvailable === true}
      <!-- De twee GRIDCONNECTION-only kosten-charts van het origineel (f_setChartConnectionCosts r.5-9 /
           f_setChartTotalCosts r.6-10): hier is de scope per definitie één aansluiting. -->
      <Panel title={t('results.chartTitle.connectionCosts')}>
        {@const cc = gc.costs?.connection}
        <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={dimmed}>
          <KpiCard label={t('results.conn.physical')} value={fmtEur(cc?.physical_eurpyr)} unit={t('results.unit.perYear')} />
          <KpiCard label={t('results.conn.fixedContract')} value={fmtEur(cc?.contract_eurpyr)} unit={t('results.unit.perYear')} />
          <KpiCard label={t('results.conn.transport')} value={fmtEur(cc?.transport_eur)} unit={t('results.unit.perYear')} context={t('results.conn.transportContext')} />
          <KpiCard label={t('results.conn.monthlyPeaks')} value={fmtEur(cc?.peak_eur)} unit={t('results.unit.perYear')} />
          <KpiCard label={t('common.total')} value={fmtEur(cc?.total_eur)} unit={t('results.unit.perYear')} />
        </div>
        {#if fullYear}
          <p class="mb-1 text-xs text-faint">{t('results.conn.monthlyCaption')}</p>
          <ChartPanel build={() => connectionCostsOption(gc?.costs?.connection)} height={200} label={`${t('results.chartTitle.connectionCosts')} ${scope.id}`} />
        {/if}
      </Panel>
      <Panel title={t('common.totalCosts')}>
        {@const tc = gc.costs?.total}
        <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={dimmed}>
          <KpiCard label={t('chart.totalCosts.energy')} value={fmtEur(tc?.energy_eurpyr)} unit={t('results.unit.perYear')} />
          <KpiCard label={t('common.gridConnectionCosts')} value={fmtEur(tc?.connection_eurpyr)} unit={t('results.unit.perYear')} />
          <KpiCard label="CAPEX & OPEX" value={fmtEur(tc?.capexOpex_eurpyr)} unit={t('results.unit.perYear')} />
          <KpiCard label={t('common.totalCosts')} value={fmtEur(tc?.total_eurpyr)} unit={t('results.unit.perYear')} />
        </div>
        <ChartPanel build={() => totalCostsOption(gc?.costs?.total)} height={200} label={`${t('common.totalCosts')} ${scope.id}`} />
      </Panel>
    {/if}
  {:else if coop}
    <!-- Pandtotaal (spec §8, index 0): de engine bouwt een TIJDELIJKE coop over de aansluitingen van dit pand,
         leest de geaggregeerde payload en gooit hem weg. De piek is dus de COLLECTIEVE piek, niet de som. -->
    <Panel title={t('results.chartTitle.kpiSummary')}>
      <p class="mb-2 text-xs text-faint" data-testid="coop-members">
        {tf('scope.coop.members', { n: coop.activeMemberCount ?? coop.memberCount ?? 0 })} · {t('scope.coop.peakNote')}
      </p>
      <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3" class:opacity-60={dimmed}>
        <KpiCard label={t('common.production')} value={fmtMWh(coop.kpis?.produced_MWh)} unit="MWh" />
        <KpiCard label={t('common.consumption')} value={fmtMWh(coop.kpis?.consumed_MWh)} unit="MWh" />
        <KpiCard label={t('common.import')} value={fmtMWh(coop.kpis?.import_MWh)} unit="MWh" />
        <KpiCard label={t('common.export')} value={fmtMWh(coop.kpis?.export_MWh)} unit="MWh" />
        <KpiCard label={t('common.peakOfftake')} value={fmt1(coop.kpis?.peakDelivery_kW)} unit="kW" context={t('scope.kpi.collective')} />
        <KpiCard label={t('common.peakFeedin')} value={fmt1(coop.kpis?.peakFeedin_kW)} unit="kW" context={t('scope.kpi.collective')} />
        <KpiCard label={t('scope.kpi.selfConsumption')} value={fmtMWh(coop.kpis?.selfConsumed_MWh)} unit="MWh" context={t('scope.kpi.selfConsumptionContext')} />
        <KpiCard label={t('scope.kpi.curtailed')} value={fmtMWh(coop.kpis?.curtailed_MWh)} unit="MWh" context={t('scope.kpi.curtailedContext')} />
      </div>
    </Panel>

    <Panel title={t('results.chartTitle.profielen')}>
      <!-- The same one column and the same 300 px as the connection panel above, for the same measured reason
           (two columns gave each week a 123 px plot for 672 quarter-hours = 0,18 px per sample, at which the
           dashed consumption line stops being a dash). It has to be the same shape as well: a building total
           is read AGAINST the single connections behind it, and the eye can only do that if both are drawn on
           the same track. -->
      <div class="grid gap-3" class:opacity-60={dimmed}>
        <div>
          <p class="mb-1 text-xs text-faint">{t('results.prof.summerWeekPC')}</p>
          <ChartPanel build={() => weekOption(coop?.summerWeek)} height={300} label={`${t('common.summerWeek')} ${t('chart.name.building')} ${scope.id}`} />
        </div>
        <div>
          <p class="mb-1 text-xs text-faint">{t('results.prof.winterWeekPC')}</p>
          <ChartPanel build={() => weekOption(coop?.winterWeek)} height={300} label={`${t('common.winterWeek')} ${t('chart.name.building')} ${scope.id}`} />
        </div>
      </div>
    </Panel>

    {#if coop.netLoad}
      <Panel title={t('results.chartTitle.netbelasting')}>
        <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
          <p class="text-xs text-faint">{t('scope.ldc.building')}</p>
          <SegmentedControl size="sm" ariaLabel={t('common.period')} controls="scope-netload-panel" idPrefix="scope-net-tab-"
                            value={netMode} onselect={(v) => (netMode = v)}
                            options={NET_MODES.map((m) => ({ value: m.id, label: m.label }))} />
        </div>
        <div id="scope-netload-panel" role="tabpanel" aria-labelledby={`scope-net-tab-${netMode}`} tabindex="0">
          <ChartPanel build={() => netLoadOption(coop?.netLoad ?? null, netMode)} height={200} label={`${t('results.chartTitle.netbelasting')} ${t('chart.name.building')} ${scope.id} ${modeName(netMode)}`} />
        </div>
      </Panel>
    {/if}

    {#if coopHasFlows}
      <Panel title={t('results.chartTitle.sankey')}>
        <p class="mb-2 text-xs text-faint">{t('scope.sankey.building')}</p>
        <ChartPanel build={() => sankeyOption(coop?.sankey)} height={220} label={`${t('results.chartTitle.sankey')} ${t('chart.name.building')} ${scope.id}`} />
      </Panel>
    {/if}
  {:else if node}
    <Panel title={t('results.chartTitle.kpiSummary')}>
      <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3" class:opacity-60={dimmed}>
        <KpiCard label={t('scope.node.capacity')} value={fmt1(node.capacity_kW)} unit="kW"
                 context={node.originalCapacity_kW != null && node.originalCapacity_kW !== node.capacity_kW ? tf('scope.node.originalCapacity', { kW: fmt1(node.originalCapacity_kW) }) : undefined} />
        <KpiCard label={t('scope.node.peakLoad')} value={fmt1(node.peakLoad_kW)} unit="kW" />
        <KpiCard label={t('common.peakFeedin')} value={fmt1(node.peakFeedin_kW)} unit="kW" />
        {#if nodeRatio != null}
          <KpiCard label={t('scope.node.loadFactor')} value={`${Math.round(nodeRatio * 100)}%`} good={nodeRatio < 0.8}
                   context={t('scope.node.loadFactorContext')} />
        {/if}
        <KpiCard label={t('common.import')} value={fmtMWh(node.import_MWh)} unit="MWh" />
        <KpiCard label={t('common.export')} value={fmtMWh(node.export_MWh)} unit="MWh" />
        {#if (node.excessImport_MWh ?? 0) > 0 || (node.excessExport_MWh ?? 0) > 0}
          <KpiCard label={t('scope.node.excessImport')} value={fmtMWh(node.excessImport_MWh)} unit="MWh" good={false} />
          <KpiCard label={t('scope.node.excessExport')} value={fmtMWh(node.excessExport_MWh)} unit="MWh" good={false} />
        {/if}
      </div>
      <p class="mt-3 text-xs text-faint">
        {tf('scope.node.directCount', { n: node.gridConnectionIds?.length ?? 0 })}{#if node.childNodeIds?.length}{tf('scope.node.feedsCount', { n: node.childNodeIds.length })}{/if}.
      </p>
      {#if node.childNodeIds?.length}
        <div class="mt-1.5 flex flex-wrap gap-1">
          {#each node.childNodeIds as cid (cid)}
            <button type="button" onclick={() => onpick?.({ type: 'node', id: cid })}
                    class="lux-btn lux-btn--sm lux-btn--ghost" title={t('scope.showStationResults')}>{cid}</button>
          {/each}
        </div>
      {/if}
    </Panel>

    {#if node.netLoad}
      <Panel title={t('results.chartTitle.netbelasting')}>
        <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
          <p class="text-xs text-faint">{tf('scope.ldc.node', { cap: fmt1(node.netLoad?.capacity_kW) })}</p>
          <SegmentedControl size="sm" ariaLabel={t('common.period')} controls="scope-netload-panel" idPrefix="scope-net-tab-"
                            value={netMode} onselect={(v) => (netMode = v)}
                            options={NET_MODES.map((m) => ({ value: m.id, label: m.label }))} />
        </div>
        <div id="scope-netload-panel" role="tabpanel" aria-labelledby={`scope-net-tab-${netMode}`} tabindex="0">
          <ChartPanel build={() => netLoadOption(nodeNetLoad, netMode)} height={200} label={`${t('results.chartTitle.netbelasting')} ${scope.id} ${modeName(netMode)}`} />
        </div>
      </Panel>
    {:else}
      <section class="lux-panel p-4">
        <p class="text-sm text-muted">{t('scope.node.noLoadData')}</p>
      </section>
    {/if}

    {#if node.periods}
      <Panel title={t('scope.node.periodsTitle')}>
        <!-- De zes metering-splits van GridNode f_nodeMetering/f_calculateKPIs (nodeDetailMap r.209-222). -->
        <div class="lux-scroll overflow-auto rounded-md border border-border">
          <table class="w-full border-collapse text-sm">
            <thead>
              <tr>
                <th class="border-b border-border bg-surface px-3 py-2 text-left font-semibold text-faint">{t('common.period')}</th>
                <th class="border-b border-border bg-surface px-3 py-2 text-right font-semibold text-faint">{t('results.gc.col.importMWh')}</th>
                <th class="border-b border-border bg-surface px-3 py-2 text-right font-semibold text-faint">{t('results.gc.col.exportMWh')}</th>
                {#if hasExcess}
                  <th class="border-b border-border bg-surface px-3 py-2 text-right font-semibold text-faint">{t('scope.node.colExcessImport')}</th>
                  <th class="border-b border-border bg-surface px-3 py-2 text-right font-semibold text-faint">{t('scope.node.colExcessExport')}</th>
                {/if}
              </tr>
            </thead>
            <tbody>
              {#each PERIOD_ROWS as [key, labelKey] (key)}
                {@const p = node.periods?.[key]}
                <tr class="hover:bg-surface-2">
                  <td class="border-b border-border px-3 py-1.5 text-left">{t(labelKey)}</td>
                  <td class="border-b border-border px-3 py-1.5 text-right tabular-nums">{fmt1(p?.import_MWh)}</td>
                  <td class="border-b border-border px-3 py-1.5 text-right tabular-nums">{fmt1(p?.export_MWh)}</td>
                  {#if hasExcess}
                    <td class="border-b border-border px-3 py-1.5 text-right tabular-nums">{fmt1(p?.excessImport_MWh)}</td>
                    <td class="border-b border-border px-3 py-1.5 text-right tabular-nums">{fmt1(p?.excessExport_MWh)}</td>
                  {/if}
                </tr>
              {/each}
            </tbody>
          </table>
        </div>
      </Panel>
    {/if}
  {/if}
</div>

<style>
  /* A-47 — the "verouderd" badge, value for value the same as the one in ResultsPanel and on the company
     screen, so one shape means one thing on every screen. Dashed border = a SHAPE cue: it survives
     greyscale, which colour alone would not. */
  .stale-tag {
    flex: none;
    padding: 0 var(--lux-space-1_5);
    border: 1px dashed var(--lux-border-strong);
    border-radius: var(--lux-radius-sm);
    font-size: var(--lux-text-xs);
    font-weight: 700;
    letter-spacing: 0.04em;
    text-transform: uppercase;
    color: var(--lux-text-muted);
  }

  /* A-47 defect 8 — the charts on this panel grey with its tiles. `.lux-chart-host` is the class ChartPanel
     puts on its own outer box; the second rule keeps a chart that already sits inside an `opacity-60`
     wrapper from being dimmed twice (0.6 x 0.6 = 0.36 reads as disabled, not as out of date). */
  .is-stale :global(.lux-chart-host) { opacity: 0.6; }
  .is-stale :global(.opacity-60 .lux-chart-host) { opacity: 1; }
</style>
