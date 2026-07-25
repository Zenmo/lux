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
  import { getScope, getCoop } from '../api.js'
  import { rovingTabs } from '../tablist.js'
  import { t, tf } from '../i18n/labels'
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

  let { dataset, scope, payload, busy = false, onback, onpick }: {
    dataset: string
    scope: ScopeSel
    /** de bulk-/results-payload — alleen als her-fetch-trigger (objectidentiteit wisselt per herberekening) + fullYear */
    payload: { timeParameters?: { steps?: number; timeStep_h?: number } } | null
    busy?: boolean
    onback: () => void
    onpick?: (sel: ScopeSel) => void
  } = $props()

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
  const NET_MODES: ReadonlyArray<{ id: NetLoadMode; label: string }> = [
    { id: 'jaar', label: 'Jaar' },
    { id: 'seizoen', label: 'Seizoen' },
    { id: 'dagnacht', label: 'Dag/nacht' },
    { id: 'week', label: 'Week' },
  ]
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
  const NODE_TYPE_NL: Readonly<Record<string, string>> = {
    LVLV: 'LS-knooppunt',
    MVLV: 'MS/LS-transformator',
    MVMV: 'MS-verdeelstation',
    HVMV: 'HS/MS-onderstation',
    // GERECONSTRUEERD: HVHV is nieuw in zero_engine@2c87d49; er bestaat nergens een team-authored NL-tekst voor
    // grid-node-types (deze hele map is lux2-eigen), dus deze regel is in dezelfde stijl bijgezet zodat een
    // HVHV-knooppunt geen kale code toont. Geen enkele dataset bevat er vandaag één.
    HVHV: 'HS-koppelstation',
    HT: 'Warmtenet-knooppunt',
  }

  // Waar een 'coop'-scope vandaan komt — vier herkomsten, één engine-aanroep (POST /coop over de ids).
  const COOP_KIND_LABEL = {
    building: 'scope.coop.title',
    selection: 'scope.selection.title',
    hub: 'scope.hub.title',
    contract: 'scope.contract.title',
  } as const
  // Periodes-splits van f_nodeMetering/f_calculateKPIs, in serializer-volgorde (nodeDetailMap r.209-222).
  const PERIOD_NL: ReadonlyArray<[string, string]> = [
    ['summerWeek', 'Zomerweek'],
    ['winterWeek', 'Winterweek'],
    ['daytime', 'Overdag'],
    ['nighttime', "'s Nachts"],
    ['weekday', 'Weekdagen'],
    ['weekend', 'Weekend'],
  ]
  const hasExcess = $derived<boolean>(
    !!node?.periods && Object.values(node.periods).some((p) => (p?.excessImport_MWh ?? 0) > 0 || (p?.excessExport_MWh ?? 0) > 0),
  )
</script>

<div class="flex h-full flex-col gap-3">
  <!-- Kop: terug naar het gebied + scope-titel -->
  <div class="lux-panel px-4 py-3">
    <button type="button" onclick={onback}
            class="lux-btn lux-btn--sm lux-btn--ghost -ml-1 inline-flex items-center gap-1.5">
      <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M19 12H5M12 19l-7-7 7-7"/></svg>
      Terug naar gebied
    </button>
    <div class="mt-2 flex flex-wrap items-baseline justify-between gap-2">
      <div class="min-w-0">
        <div class="text-xs text-faint" data-testid="scope-kicker">{scope.type === 'gc' ? 'Aansluiting' : scope.type === 'coop' ? t(COOP_KIND_LABEL[scope.kind ?? 'building']) : (NODE_TYPE_NL[node?.type ?? ''] ?? 'Trafo/station')}</div>
        <h2 class="break-all font-heading text-lg font-semibold">{scope.id}</h2>
      </div>
      {#if busy}<span class="text-xs text-accent">herrekenen…</span>{/if}
    </div>
    {#if gc?.parentId}
      <p class="mt-1 text-xs text-muted">
        Achter
        <button type="button" class="text-accent hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50"
                onclick={() => onpick?.({ type: 'node', id: gc?.parentId ?? '' })}
                title="Toon de resultaten van deze trafo">{gc.parentId}</button>
      </p>
    {:else if node?.parentId}
      <p class="mt-1 text-xs text-muted">
        Voedt door naar
        <button type="button" class="text-accent hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50"
                onclick={() => onpick?.({ type: 'node', id: node?.parentId ?? '' })}
                title="Toon de resultaten van het bovenliggende station">{node.parentId}</button>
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
      <p class="text-sm text-danger-fg">Kon de scope-resultaten niet laden ({err}).</p>
      <p class="mt-1 text-xs text-muted">Alleen in live-modus beschikbaar; “404” betekent dat de engine dit id niet kent.</p>
    </section>
  {:else if gc && !gc.kpis}
    <!-- gcDetailMap r.164-167: inactieve aansluiting -> geen rapid-run-resultaten (kpis = null) -->
    <section class="lux-panel p-4">
      <p class="text-sm text-text">Deze aansluiting is inactief in dit scenario — geen resultaten.</p>
    </section>
  {:else if gc}
    <!-- Zelfde zes kengetallen als de per-GC-samenvatting in de bulk-payload + de twee extra's van gcDetailMap -->
    <Panel title="Kengetallen">
      <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3" class:opacity-60={busy}>
        <KpiCard label="Productie" value={fmtMWh(gc.kpis?.produced_MWh)} unit="MWh" />
        <KpiCard label="Verbruik" value={fmtMWh(gc.kpis?.consumed_MWh)} unit="MWh" />
        <KpiCard label="Import" value={fmtMWh(gc.kpis?.import_MWh)} unit="MWh" />
        <KpiCard label="Export" value={fmtMWh(gc.kpis?.export_MWh)} unit="MWh" />
        <KpiCard label="Piek afname" value={fmt1(gc.kpis?.peakDelivery_kW)} unit="kW" />
        <KpiCard label="Piek teruglevering" value={fmt1(gc.kpis?.peakFeedin_kW)} unit="kW" />
        <KpiCard label="Zelfverbruik" value={fmtMWh(gc.kpis?.selfConsumed_MWh)} unit="MWh" context="eigen opwek direct verbruikt" />
        <KpiCard label="Afgeregeld" value={fmtMWh(gc.kpis?.curtailed_MWh)} unit="MWh" context="opwek die niet weg kon" />
      </div>
    </Panel>

    <Panel title="Profielen (zomer- & winterweek)">
      <div class="grid gap-3 sm:grid-cols-2" class:opacity-60={busy}>
        <div>
          <p class="mb-1 text-xs text-faint">Zomerweek — productie (—) vs. verbruik (- -).</p>
          <ChartPanel build={() => weekOption(gc?.summerWeek)} height={150} label={`zomer ${scope.id}`} />
        </div>
        <div>
          <p class="mb-1 text-xs text-faint">Winterweek — productie (—) vs. verbruik (- -).</p>
          <ChartPanel build={() => weekOption(gc?.winterWeek)} height={150} label={`winter ${scope.id}`} />
        </div>
      </div>
    </Panel>

    <Panel title="Netbelasting">
      <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
        <p class="text-xs text-faint">Duurkromme van deze aansluiting, met de gecontracteerde capaciteit.</p>
        <div class="flex gap-1" role="tablist" aria-label="Periode" use:rovingTabs>
          {#each NET_MODES as m (m.id)}
            <button role="tab" id={`scope-net-tab-${m.id}`} aria-selected={netMode === m.id} aria-controls="scope-netload-panel"
                    class="lux-btn lux-btn--sm {netMode === m.id ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                    onclick={() => (netMode = m.id)}>{m.label}</button>
          {/each}
        </div>
      </div>
      <div id="scope-netload-panel" role="tabpanel" aria-labelledby={`scope-net-tab-${netMode}`} tabindex="0" class="focus-visible:outline-none">
        <ChartPanel build={() => netLoadOption(gc?.netLoad, netMode)} height={200} label={`netbelasting ${scope.id} ${netMode}`} />
      </div>
    </Panel>

    {#if gcHasFlows}
      <Panel title="Energiestromen (Sankey)">
        <p class="mb-2 text-xs text-faint">Jaarstromen van deze aansluiting (MWh): eigen opwek, import per drager, export.</p>
        <ChartPanel build={() => sankeyOption(gc?.sankey)} height={220} label={`sankey ${scope.id}`} />
      </Panel>
    {/if}

    {#if gc.costs?.tariffsAvailable === true}
      <!-- De twee GRIDCONNECTION-only kosten-charts van het origineel (f_setChartConnectionCosts r.5-9 /
           f_setChartTotalCosts r.6-10): hier is de scope per definitie één aansluiting. -->
      <Panel title="Aansluitkosten">
        {@const cc = gc.costs?.connection}
        <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={busy}>
          <KpiCard label="Fysieke aansluiting" value={fmtEur(cc?.physical_eurpyr)} unit="/jaar" />
          <KpiCard label="Vast contract" value={fmtEur(cc?.contract_eurpyr)} unit="/jaar" />
          <KpiCard label="Transport" value={fmtEur(cc?.transport_eur)} unit="/jaar" context="alleen over levering" />
          <KpiCard label="Maandpieken" value={fmtEur(cc?.peak_eur)} unit="/jaar" />
          <KpiCard label="Totaal" value={fmtEur(cc?.total_eur)} unit="/jaar" />
        </div>
        {#if fullYear}
          <p class="mb-1 text-xs text-faint">Per maand, gestapeld: fysiek + contract (jaarbedrag/12), transport en maandpiek.</p>
          <ChartPanel build={() => connectionCostsOption(gc?.costs?.connection)} height={200} label={`aansluitkosten ${scope.id}`} />
        {/if}
      </Panel>
      <Panel title="Totale kosten">
        {@const tc = gc.costs?.total}
        <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={busy}>
          <KpiCard label="Energiekosten" value={fmtEur(tc?.energy_eurpyr)} unit="/jaar" />
          <KpiCard label="Netaansluitingskosten" value={fmtEur(tc?.connection_eurpyr)} unit="/jaar" />
          <KpiCard label="CAPEX & OPEX" value={fmtEur(tc?.capexOpex_eurpyr)} unit="/jaar" />
          <KpiCard label="Totale kosten" value={fmtEur(tc?.total_eurpyr)} unit="/jaar" />
        </div>
        <ChartPanel build={() => totalCostsOption(gc?.costs?.total)} height={200} label={`totale kosten ${scope.id}`} />
      </Panel>
    {/if}
  {:else if coop}
    <!-- Pandtotaal (spec §8, index 0): de engine bouwt een TIJDELIJKE coop over de aansluitingen van dit pand,
         leest de geaggregeerde payload en gooit hem weg. De piek is dus de COLLECTIEVE piek, niet de som. -->
    <Panel title="Kengetallen">
      <p class="mb-2 text-xs text-faint" data-testid="coop-members">
        {tf('scope.coop.members', { n: coop.activeMemberCount ?? coop.memberCount ?? 0 })} · {t('scope.coop.peakNote')}
      </p>
      <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3" class:opacity-60={busy}>
        <KpiCard label="Productie" value={fmtMWh(coop.kpis?.produced_MWh)} unit="MWh" />
        <KpiCard label="Verbruik" value={fmtMWh(coop.kpis?.consumed_MWh)} unit="MWh" />
        <KpiCard label="Import" value={fmtMWh(coop.kpis?.import_MWh)} unit="MWh" />
        <KpiCard label="Export" value={fmtMWh(coop.kpis?.export_MWh)} unit="MWh" />
        <KpiCard label="Piek afname" value={fmt1(coop.kpis?.peakDelivery_kW)} unit="kW" context="collectief" />
        <KpiCard label="Piek teruglevering" value={fmt1(coop.kpis?.peakFeedin_kW)} unit="kW" context="collectief" />
        <KpiCard label="Zelfverbruik" value={fmtMWh(coop.kpis?.selfConsumed_MWh)} unit="MWh" context="eigen opwek direct verbruikt" />
        <KpiCard label="Afgeregeld" value={fmtMWh(coop.kpis?.curtailed_MWh)} unit="MWh" context="opwek die niet weg kon" />
      </div>
    </Panel>

    <Panel title="Profielen (zomer- & winterweek)">
      <div class="grid gap-3 sm:grid-cols-2" class:opacity-60={busy}>
        <div>
          <p class="mb-1 text-xs text-faint">Zomerweek — productie (—) vs. verbruik (- -).</p>
          <ChartPanel build={() => weekOption(coop?.summerWeek)} height={150} label={`zomer pand ${scope.id}`} />
        </div>
        <div>
          <p class="mb-1 text-xs text-faint">Winterweek — productie (—) vs. verbruik (- -).</p>
          <ChartPanel build={() => weekOption(coop?.winterWeek)} height={150} label={`winter pand ${scope.id}`} />
        </div>
      </div>
    </Panel>

    {#if coop.netLoad}
      <Panel title="Netbelasting">
        <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
          <p class="text-xs text-faint">Duurkromme van alle aansluitingen in dit pand samen.</p>
          <div class="flex gap-1" role="tablist" aria-label="Periode" use:rovingTabs>
            {#each NET_MODES as m (m.id)}
              <button role="tab" id={`scope-net-tab-${m.id}`} aria-selected={netMode === m.id} aria-controls="scope-netload-panel"
                      class="lux-btn lux-btn--sm {netMode === m.id ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                      onclick={() => (netMode = m.id)}>{m.label}</button>
            {/each}
          </div>
        </div>
        <div id="scope-netload-panel" role="tabpanel" aria-labelledby={`scope-net-tab-${netMode}`} tabindex="0" class="focus-visible:outline-none">
          <ChartPanel build={() => netLoadOption(coop?.netLoad ?? null, netMode)} height={200} label={`netbelasting pand ${scope.id} ${netMode}`} />
        </div>
      </Panel>
    {/if}

    {#if coopHasFlows}
      <Panel title="Energiestromen (Sankey)">
        <p class="mb-2 text-xs text-faint">Jaarstromen van dit pand (MWh): eigen opwek, import per drager, export.</p>
        <ChartPanel build={() => sankeyOption(coop?.sankey)} height={220} label={`sankey pand ${scope.id}`} />
      </Panel>
    {/if}
  {:else if node}
    <Panel title="Kengetallen">
      <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3" class:opacity-60={busy}>
        <KpiCard label="Capaciteit" value={fmt1(node.capacity_kW)} unit="kW"
                 context={node.originalCapacity_kW != null && node.originalCapacity_kW !== node.capacity_kW ? `oorspronkelijk ${fmt1(node.originalCapacity_kW)} kW` : undefined} />
        <KpiCard label="Piek belasting" value={fmt1(node.peakLoad_kW)} unit="kW" />
        <KpiCard label="Piek teruglevering" value={fmt1(node.peakFeedin_kW)} unit="kW" />
        {#if nodeRatio != null}
          <KpiCard label="Belastingsgraad" value={`${Math.round(nodeRatio * 100)}%`} good={nodeRatio < 0.8}
                   context="grootste piek / capaciteit" />
        {/if}
        <KpiCard label="Import" value={fmtMWh(node.import_MWh)} unit="MWh" />
        <KpiCard label="Export" value={fmtMWh(node.export_MWh)} unit="MWh" />
        {#if (node.excessImport_MWh ?? 0) > 0 || (node.excessExport_MWh ?? 0) > 0}
          <KpiCard label="Boven capaciteit (afname)" value={fmtMWh(node.excessImport_MWh)} unit="MWh" good={false} />
          <KpiCard label="Boven capaciteit (teruglev.)" value={fmtMWh(node.excessExport_MWh)} unit="MWh" good={false} />
        {/if}
      </div>
      <p class="mt-3 text-xs text-faint">
        {node.gridConnectionIds?.length ?? 0} aansluitingen direct op dit station{#if node.childNodeIds?.length} · voedt {node.childNodeIds.length} onderliggende stations{/if}.
      </p>
      {#if node.childNodeIds?.length}
        <div class="mt-1.5 flex flex-wrap gap-1">
          {#each node.childNodeIds as cid (cid)}
            <button type="button" onclick={() => onpick?.({ type: 'node', id: cid })}
                    class="lux-btn lux-btn--sm lux-btn--ghost" title="Toon de resultaten van dit station">{cid}</button>
          {/each}
        </div>
      {/if}
    </Panel>

    {#if node.netLoad}
      <Panel title="Netbelasting">
        <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
          <p class="text-xs text-faint">Duurkromme van dit station; rode lijn = fysieke capaciteit (±{fmt1(node.netLoad?.capacity_kW)} kW).</p>
          <div class="flex gap-1" role="tablist" aria-label="Periode" use:rovingTabs>
            {#each NET_MODES as m (m.id)}
              <button role="tab" id={`scope-net-tab-${m.id}`} aria-selected={netMode === m.id} aria-controls="scope-netload-panel"
                      class="lux-btn lux-btn--sm {netMode === m.id ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                      onclick={() => (netMode = m.id)}>{m.label}</button>
            {/each}
          </div>
        </div>
        <div id="scope-netload-panel" role="tabpanel" aria-labelledby={`scope-net-tab-${netMode}`} tabindex="0" class="focus-visible:outline-none">
          <ChartPanel build={() => netLoadOption(nodeNetLoad, netMode)} height={200} label={`netbelasting ${scope.id} ${netMode}`} />
        </div>
      </Panel>
    {:else}
      <section class="lux-panel p-4">
        <p class="text-sm text-muted">Nog geen belastingdata voor dit station (geen doorrekening geweest).</p>
      </section>
    {/if}

    {#if node.periods}
      <Panel title="Periodes (import / export)">
        <!-- De zes metering-splits van GridNode f_nodeMetering/f_calculateKPIs (nodeDetailMap r.209-222). -->
        <div class="lux-scroll overflow-auto rounded-md border border-border">
          <table class="w-full border-collapse text-sm">
            <thead>
              <tr>
                <th class="border-b border-border bg-surface px-3 py-2 text-left font-semibold text-faint">Periode</th>
                <th class="border-b border-border bg-surface px-3 py-2 text-right font-semibold text-faint">Import (MWh)</th>
                <th class="border-b border-border bg-surface px-3 py-2 text-right font-semibold text-faint">Export (MWh)</th>
                {#if hasExcess}
                  <th class="border-b border-border bg-surface px-3 py-2 text-right font-semibold text-faint">Boven cap. afname</th>
                  <th class="border-b border-border bg-surface px-3 py-2 text-right font-semibold text-faint">Boven cap. teruglev.</th>
                {/if}
              </tr>
            </thead>
            <tbody>
              {#each PERIOD_NL as [key, label] (key)}
                {@const p = node.periods?.[key]}
                <tr class="hover:bg-surface-2">
                  <td class="border-b border-border px-3 py-1.5 text-left">{label}</td>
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
