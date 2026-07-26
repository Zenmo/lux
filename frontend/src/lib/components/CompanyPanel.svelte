<script lang="ts">
  // G4-④ — the remake's UI_company screen: SELECT A CONNECTION, then everything on this panel is that one
  // connection's. It is the only screen in the model whose controls address a single GridConnection
  // (issue #14, Ate's bullet "sliders specifically for a single (company) GC"); every other screen addresses
  // the whole area. The data path is GET/POST /company (CatalogServer.handleCompany → CompanyCatalog), and the
  // per-connection results come from the same GET /scope the map-click detail panel uses — same chart builders,
  // same thresholds, no second implementation.
  //
  // REGISTRY-DRIVEN, and honest. The server returns ALL 43 controls of the AnyLogic screen. A control the
  // engine can serve is rendered live; one it cannot is rendered DISABLED WITH ITS REASON, never hidden. That
  // is a deliberate deviation from the original (which just shows every control as if it worked): a gap you can
  // read on screen is a gap someone can close. No control id appears in this markup — flipping `served` on the
  // server is the whole change.
  import Panel from './Panel.svelte'
  import KpiCard from './KpiCard.svelte'
  import ChartPanel from './ChartPanel.svelte'
  import Skeleton from './Skeleton.svelte'
  import Slider from './Slider.svelte'
  import Checkbox from './Checkbox.svelte'
  import { getCompany, postCompany, getScope } from '../api.js'
  import { t, tf } from '../i18n/labels'
  import { rovingTabs } from '../tablist.js'
  import { weekOption, sankeyOption, netLoadOption,
    type NetLoadMode, type NetLoadData, type WeekSlice, type SankeyData } from '../charts.js'
  import { fmtMWh, fmt1 } from '../format.js'
  import { allControls, type CompanyDoc, type CompanyControl } from '../company'

  let { dataset, gcId, payload, busy = false, onback, onpick, onresults }: {
    dataset: string
    gcId: string
    /** the bulk results payload — used only as a re-fetch trigger (its identity changes per recompute) */
    payload: unknown
    busy?: boolean
    onback: () => void
    /** switch to another connection of the same owner (cb_selectGC) */
    onpick?: (id: string) => void
    /** hand a fresh whole-model payload back up after a company edit recomputed the year */
    onresults?: (results: unknown) => void
  } = $props()

  interface GcKpis {
    produced_MWh?: number | null; consumed_MWh?: number | null
    import_MWh?: number | null; export_MWh?: number | null
    peakDelivery_kW?: number | null; peakFeedin_kW?: number | null
    selfConsumed_MWh?: number | null; curtailed_MWh?: number | null
  }
  interface GcDetail {
    id: string; active?: boolean; type?: string | null
    kpis?: GcKpis | null; sankey?: SankeyData | null
    summerWeek?: WeekSlice | null; winterWeek?: WeekSlice | null; netLoad?: NetLoadData | null
  }

  let doc = $state<CompanyDoc | null>(null)
  let detail = $state<GcDetail | null>(null)
  let err = $state<string | null>(null)
  let rejected = $state<string | null>(null)   // the engine refused a value (e.g. contract > physical)
  let loading = $state(false)
  let posting = $state(false)
  let showSources = $state(false)
  /** control id -> knob position while the user drags (the server is the truth after each POST) */
  let values = $state<Record<string, number>>({})
  let seq = 0

  const live = $derived<readonly CompanyControl[]>(allControls(doc).filter((c) => c.served))
  const blocked = $derived<readonly CompanyControl[]>(allControls(doc).filter((c) => !c.served))
  // Only the controls this panel can actually render as an input; the live buttons/composites are chrome
  // (back, simulate-year, error-OK) and are drawn as the screen's own affordances, not as rows.
  // G5-B3: `radio` joined the list the moment the scenario and heating radios stopped being blocked. A control
  // that is served but has no affordance on screen is the worst of both worlds — it reads as working and does
  // nothing — so anything the server marks served is rendered here or drawn as its own affordance below.
  const INPUT_KINDS = new Set(['slider', 'checkbox', 'radio'])
  const inputGroups = $derived((doc?.groups ?? [])
    .map((g) => ({ ...g, controls: g.controls.filter((c) => c.served && INPUT_KINDS.has(c.kind)) }))
    .filter((g) => g.controls.length > 0))

  /** One control by its source id — used only by the screen's own affordances (buttons, the dialog). */
  function ctl(id: string): CompanyControl | undefined {
    return allControls(doc).find((c) => c.id === id)
  }
  const simulateCtl = $derived(ctl('gr_simulateYearToCalculateKPIs'))
  const okCtl = $derived(ctl('button_errorOK'))
  const pausedCtl = $derived(ctl('gr_GCisPausedScreenText'))
  const tripOpenCtls = $derived(allControls(doc)
    .filter((c) => c.id.startsWith('button_openVehicleTripsConfigurationMenu_') && c.served))
  const tripResetCtl = $derived(ctl('button_configureVehicleTrips_reset'))

  function syncValues(d: CompanyDoc | null) {
    const v: Record<string, number> = {}
    for (const c of allControls(d)) if (c.served && typeof c.value === 'number') v[c.id] = c.value
    values = v
  }

  $effect(() => {
    const ds = dataset
    const id = gcId
    void payload // re-read after every recompute: the catalogue's values and the /scope accumulators moved
    doc = null; detail = null; err = null; rejected = null
    if (!ds || !id) return
    const my = ++seq
    loading = true
    Promise.all([getCompany(ds, id), getScope(ds, 'gc', id)])
      .then(([c, s]: [CompanyDoc, GcDetail]) => {
        if (my !== seq) return
        doc = c; detail = s; syncValues(c)
      })
      .catch((e: unknown) => { if (my === seq) err = e instanceof Error ? e.message : String(e) })
      .finally(() => { if (my === seq) loading = false })
  })

  // --- Debounced GC-addressed POST. Same pattern as the area sliders: absolute setters, so re-sending the
  //     changed controls is idempotent and one batch = one rapid run. ---
  let pending: Record<string, number> = {}
  let timer: ReturnType<typeof setTimeout> | null = null
  function onControlInput(id: string, value: number) {
    values = { ...values, [id]: value }
    pending = { ...pending, [id]: value }
    if (timer) clearTimeout(timer)
    timer = setTimeout(flush, 260)
  }
  async function flush() {
    const batch = pending
    pending = {}
    if (!Object.keys(batch).length) return
    posting = true
    rejected = null
    try {
      const res = await postCompany(dataset, gcId, batch)
      // The response IS the fresh whole-model payload plus the re-read company block, so one round trip
      // updates this panel and the area panels together.
      const c = (res as { company?: CompanyDoc }).company
      if (c) { doc = c; syncValues(c) }
      onresults?.(res)
      detail = await getScope(dataset, 'gc', gcId)
    } catch (e: unknown) {
      // A 400 here is the server refusing an impossible value (all-or-nothing, nothing was applied).
      rejected = e instanceof Error ? e.message : String(e)
      try { const c = await getCompany(dataset, gcId); doc = c; syncValues(c) } catch { /* keep what we have */ }
    } finally {
      posting = false
    }
  }

  /** G5-B3 — gr_simulateYearToCalculateKPIs: recompute this connection's year and re-read everything. */
  async function simulateYear() {
    posting = true
    rejected = null
    try {
      const res = await postCompany(dataset, gcId, {})
      const c = (res as { company?: CompanyDoc }).company
      if (c) { doc = c; syncValues(c) }
      onresults?.(res)
      detail = await getScope(dataset, 'gc', gcId)
    } catch (e: unknown) {
      rejected = e instanceof Error ? e.message : String(e)
    } finally {
      posting = false
    }
  }

  // ── G5-B5: the trip configurator dialog ──────────────────────────────────────────────────────────────────
  // The AnyLogic screen paints a 7x24 grid of buttons plus a weekly distance. The engine work behind it
  // (f_confirmVehicleTripsConfiguration and the reset) rides on POST /company's `tripConfig` key.
  const DAY_NAMES = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'] as const
  const DAY_LABELS = ['ma', 'di', 'wo', 'do', 'vr', 'za', 'zo'] as const
  let tripOpen = $state<string | null>(null)          // the vehicle class whose dialog is open
  let tripGrid = $state<boolean[][]>([])
  let tripKm = $state(0)
  let tripDaily = $state(false)
  let tripDays = $state<string[]>([...DAY_NAMES])
  let tripMsg = $state<string | null>(null)

  function openTrips(c: CompanyControl) {
    tripOpen = c.vehicleType ?? 'CAR'
    tripMsg = null
    const st = c.stored
    // The stored matrix is day-of-week 0..6 in OL_Days order (SUNDAY first); the dialog shows Monday first, so
    // the two are mapped through DAY_INDEX rather than assumed equal.
    tripGrid = Array.from({ length: 7 }, (_, row) =>
      Array.from({ length: 24 }, (_, h) => !!st?.matrix?.[DAY_INDEX[row]]?.[h]))
    tripKm = st?.weeklyTravelDistance_km ?? 0
    tripDaily = st?.dailyDistinctionEnabled ?? false
    tripDays = st?.activeDays?.length ? [...st.activeDays] : [...DAY_NAMES]
  }
  /** Dialog row (Monday-first) -> OL_Days ordinal (SUNDAY=0). One place decides the mapping. */
  const DAY_INDEX = [1, 2, 3, 4, 5, 6, 0]

  function toggleCell(row: number, hour: number) {
    const next = tripGrid.map((r) => [...r])
    next[row][hour] = !next[row][hour]
    // "Verschil per dag" off = every day follows Monday, exactly like f_activateDailyDifferenceButtons.
    if (!tripDaily) for (let r = 0; r < 7; r++) next[r][hour] = next[row][hour]
    tripGrid = next
  }

  async function confirmTrips() {
    if (!tripOpen) return
    posting = true
    tripMsg = null
    try {
      // Back to OL_Days order for the engine.
      const matrix = Array.from({ length: 7 }, () => Array.from({ length: 24 }, () => false))
      for (let row = 0; row < 7; row++) {
        for (let h = 0; h < 24; h++) {
          if (tripDays.includes(DAY_NAMES[row])) matrix[DAY_INDEX[row]][h] = tripGrid[row][h]
        }
      }
      const res = await postCompany(dataset, gcId, {}, {
        vehicleType: tripOpen, matrix, weeklyTravelDistance_km: tripKm,
        dailyDistinction: tripDaily, activeDays: tripDays,
      })
      const applied = (res as { appliedTripConfig?: { vehiclesChanged?: number } }).appliedTripConfig
      const c = (res as { company?: CompanyDoc }).company
      if (c) { doc = c; syncValues(c) }
      onresults?.(res)
      detail = await getScope(dataset, 'gc', gcId)
      tripMsg = `${applied?.vehiclesChanged ?? 0} voertuigen kregen dit weekpatroon.`
    } catch (e: unknown) {
      tripMsg = e instanceof Error ? e.message : String(e)
    } finally {
      posting = false
    }
  }

  async function resetTrips() {
    posting = true
    tripMsg = null
    try {
      const res = await postCompany(dataset, gcId, {}, { reset: true })
      const applied = (res as { appliedTripConfig?: { vehiclesChanged?: number } }).appliedTripConfig
      const c = (res as { company?: CompanyDoc }).company
      if (c) { doc = c; syncValues(c) }
      onresults?.(res)
      detail = await getScope(dataset, 'gc', gcId)
      tripMsg = `${applied?.vehiclesChanged ?? 0} voertuigen terug op hun oorspronkelijke rijtijden.`
      if (tripOpen) openTrips(ctl(`button_openVehicleTripsConfigurationMenu_${tripOpen.toLowerCase()}`)!)
    } catch (e: unknown) {
      tripMsg = e instanceof Error ? e.message : String(e)
    } finally {
      posting = false
    }
  }

  const NET_MODES: ReadonlyArray<{ id: NetLoadMode; label: string }> = [
    { id: 'jaar', label: 'Jaar' },
    { id: 'seizoen', label: 'Seizoen' },
    { id: 'dagnacht', label: 'Dag/nacht' },
    { id: 'week', label: 'Week' },
  ]
  let netMode = $state<NetLoadMode>('jaar')
  const hasFlows = $derived<boolean>(
    !!detail?.sankey && Object.values(detail.sankey).some((v) => typeof v === 'number' && v > 0.001))
  const working = $derived(busy || posting)
</script>

<div class="flex h-full flex-col gap-3" data-testid="company-panel">
  <!-- Kop: terug + wie dit is. De aansluitings-id staat er altijd bij: dat is wat de kaart en /scope delen. -->
  <div class="lux-panel px-4 py-3">
    <button type="button" onclick={onback}
            class="lux-btn lux-btn--sm lux-btn--ghost -ml-1 inline-flex items-center gap-1.5">
      <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M19 12H5M12 19l-7-7 7-7"/></svg>
      {t('company.back')}
    </button>
    <div class="mt-2 flex flex-wrap items-baseline justify-between gap-2">
      <div class="min-w-0">
        <div class="text-xs text-faint">{t('company.title')}</div>
        <!-- t_companyName = p_companyName = GC.p_ownerID (UI_company:1338). Voor de BAG-afgeleide bedrijven IS
             die eigenaar-id gelijk aan de aansluitings-id; die twee keer tonen is ruis, dus dan staat het adres
             boven. De twaalf enquête-bedrijven hebben wel een echte naam ("Demo bedrijf A") en tonen die. -->
        <h2 class="lux-panel-title break-all" data-testid="company-owner">
          {doc?.owner && doc.owner !== gcId ? doc.owner : (doc?.address ?? gcId)}
        </h2>
        <p class="mt-0.5 break-all text-xs text-muted" data-testid="company-address">
          {doc?.address ?? '—'} <span class="text-faint">· {gcId}</span>
        </p>
      </div>
      {#if working}<span class="text-xs text-accent">{t('company.recomputing')}</span>{/if}
    </div>
  </div>

  {#if loading}
    <section class="lux-panel p-4">
      <Skeleton h="1.1rem" w="45%" />
      <div class="mt-4 space-y-4">
        {#each Array(5) as _, i (i)}<div class="space-y-2"><Skeleton h="0.7rem" w="45%" /><Skeleton h="0.5rem" w="100%" rounded="rounded-full" /></div>{/each}
      </div>
    </section>
  {:else if err}
    <section class="lux-panel p-4">
      <p class="text-sm text-danger-fg">{err}</p>
      <p class="mt-1 text-xs text-muted">Alleen in live-modus beschikbaar; “404” betekent dat de engine dit id niet kent.</p>
    </section>
  {:else if doc && doc.type !== 'GCUtility'}
    <section class="lux-panel p-4"><p class="text-sm text-text">{t('company.notACompany')}</p></section>
  {:else if doc}
    <!-- cb_selectGC: de andere aansluitingen van dezelfde eigenaar, in de volgorde en schrijfwijze van de bron.
         ALTIJD getoond, ook met één optie: gemeten op 2026-07-25 heeft in het bedrijventerrein ELKE van de 221
         bedrijfsaansluitingen precies één aansluiting per eigenaar, dus deze keuzelijst is wél bedraad maar
         wordt door deze dataset nooit verder gevuld. Verbergen zou dat gat onzichtbaar maken. -->
    <Panel title={t('company.selectConnection')}>
      <select class="w-full rounded-md border border-border bg-surface px-3 py-2 text-sm text-text"
              data-testid="company-gc-select"
              aria-label={t('company.selectConnection')}
              value={gcId}
              onchange={(e) => onpick?.((e.currentTarget as HTMLSelectElement).value)}>
        {#each doc.ownedConnections as o (o.id)}
          <option value={o.id}>{o.label}</option>
        {/each}
      </select>
      {#if doc.ownedConnections.length <= 1}
        <p class="mt-1.5 text-xs leading-snug text-faint" data-testid="company-single-connection">
          Deze eigenaar heeft één bedrijfsaansluiting in deze dataset.
        </p>
      {/if}
    </Panel>

    <!-- gr_TableConnectionCapacity: de drie capaciteiten naast elkaar, verbatim koppen. -->
    <Panel title="Aansluiting">
      <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3">
        <KpiCard label={t('company.capacity.physical')} value={fmt1(doc.physicalCapacity_kW)} unit="kW" />
        <KpiCard label={t('company.capacity.delivery')} value={fmt1(doc.contractedDelivery_kW)} unit="kW" />
        <KpiCard label={t('company.capacity.feedin')} value={fmt1(doc.contractedFeedin_kW)} unit="kW" />
      </div>
      <p class="mt-3 text-xs text-faint" data-testid="company-coverage">
        {tf('company.coverage', { live: doc.coverage.live, total: doc.coverage.total, blocked: doc.coverage.blocked })}
      </p>
      {#if rejected}
        <!-- G5-B3: button_errorOK. The server has always served this control; the banner had no OK button, so
             the one live control behind it had no affordance and the banner only cleared on the next write. -->
        <div class="mt-2 flex items-start justify-between gap-2 rounded-md border border-border px-2 py-1.5"
             role="alert" data-testid="company-rejected">
          <p class="text-xs text-danger-fg">{t('company.rejected')} — {rejected}</p>
          {#if okCtl?.served}
            <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost shrink-0"
                    data-testid="company-error-ok" onclick={() => (rejected = null)}>{okCtl.label}</button>
          {/if}
        </div>
      {/if}

      <!-- G5-B3: the two run affordances. Both were served:true on the server with nothing on screen to press —
           a false-wired control reads as working and does nothing, which is worse than an honest blocked one. -->
      <div class="mt-3 flex flex-wrap items-center gap-2">
        {#if simulateCtl?.served}
          <button type="button" class="lux-btn lux-btn--sm" data-testid="company-simulate"
                  disabled={working} onclick={simulateYear}>{simulateCtl.label}</button>
        {/if}
        {#if pausedCtl?.served}
          <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost" data-testid="company-toggle-active"
                  disabled={working} aria-pressed={doc?.active ?? false}
                  onclick={() => onControlInput('gr_GCisPausedScreenText', doc?.active ? 0 : 1)}>
            {pausedCtl.label}
          </button>
          <span class="text-xs text-faint" data-testid="company-active-state"
            >{doc?.active ? 'aansluiting is actief' : 'aansluiting staat op pauze'}</span>
        {/if}
      </div>
    </Panel>

    <!-- De werkende knoppen, per groep zoals het scherm ze groepeert. Volledig data-gedreven. -->
    {#each inputGroups as g (g.id)}
      <Panel title={g.label}>
        <div class="space-y-4" class:opacity-60={working}>
          {#each g.controls as c (c.id)}
            {#if c.kind === 'slider'}
              <div>
                <Slider def={{ id: c.id, label: c.label, unit: c.unit ?? '', min: c.min ?? 0, max: c.max ?? 1, step: c.step ?? 1 }}
                        value={values[c.id] ?? c.value ?? 0}
                        oninput={onControlInput} />
                {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{c.id} → {c.source}</p>{/if}
              </div>
            {:else if c.kind === 'radio'}
              <!-- G5-B3: a LIVE radio. An option the engine cannot build is disabled INSIDE the live control,
                   with its reason spelled out underneath — the control works, that one choice does not. Never
                   colour alone: the refused option carries a lock glyph and the reason as text. -->
              <div>
                <div class="text-xs font-semibold text-text">{c.label}</div>
                <div class="mt-1 flex flex-wrap gap-1" role="radiogroup" aria-label={c.label}
                     data-testid="company-radio" data-control={c.id}>
                  {#each c.options ?? [] as o, i (o)}
                    {@const off = (c.disabledOptions ?? []).includes(i)}
                    {@const on = (values[c.id] ?? c.value ?? 0) === i}
                    <button type="button" role="radio" aria-checked={on} disabled={off}
                            data-testid="company-radio-option" data-index={i} data-disabled={off}
                            class="lux-btn lux-btn--sm {on ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                            onclick={() => onControlInput(c.id, i)}>
                      {#if off}
                        <svg viewBox="0 0 24 24" width="11" height="11" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true" class="mr-1 inline-block align-[-1px]"><rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                      {/if}{o}
                    </button>
                  {/each}
                </div>
                {#if c.optionReason}
                  <p class="mt-1 text-xs leading-snug text-muted" data-testid="company-option-reason">{c.optionReason}</p>
                {/if}
                {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{c.id} → {c.source}</p>{/if}
              </div>
            {:else}
              <div>
                <Checkbox def={{ id: c.id, label: c.label }}
                          value={values[c.id] ?? c.value ?? 0}
                          oninput={onControlInput} />
                {#if c.boundsSource}
                  <p class="mt-0.5 text-xs text-faint">bereik: {c.boundsSource}</p>
                {/if}
                {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{c.id} → {c.source}</p>{/if}
              </div>
            {/if}
          {/each}
        </div>
      </Panel>
    {/each}

    <!-- G5-B5: de rijtijden-configurator. Drie openknoppen (auto's / busjes / trucks) en, als er een open staat,
         het 7x24-weekrooster met de weekafstand. Het rooster IS het besturingselement: elk vakje is een uur. -->
    {#if tripOpenCtls.length}
      <Panel title="Rijtijden configureren">
        <div class="flex flex-wrap gap-2">
          {#each tripOpenCtls as c (c.id)}
            <button type="button" class="lux-btn lux-btn--sm {tripOpen === c.vehicleType ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                    data-testid="company-trip-open" data-vehicle={c.vehicleType}
                    disabled={(c.vehicleCount ?? 0) === 0}
                    title={(c.vehicleCount ?? 0) === 0 ? 'Deze aansluiting heeft geen voertuigen van dit type' : c.label}
                    onclick={() => openTrips(c)}>
              {c.label} ({c.vehicleCount ?? 0}){#if c.stored} ·{/if}
            </button>
          {/each}
          {#if tripResetCtl?.served && tripResetCtl.value}
            <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost" data-testid="company-trip-reset"
                    disabled={working} onclick={resetTrips}>{tripResetCtl.label}</button>
          {/if}
        </div>

        {#if tripOpen}
          <div class="mt-3" data-testid="company-trip-dialog" data-vehicle={tripOpen}>
            <p class="text-xs text-muted">Wanneer zijn deze voertuigen onderweg? Klik de uren aan; de weekafstand
              wordt gelijk over de aangeklikte uren verdeeld (dat is de rekenregel van de bron zelf).</p>
            <label class="mt-2 flex items-center gap-2 text-xs text-text">
              <input type="checkbox" bind:checked={tripDaily} data-testid="company-trip-daily" />
              Verschil per dag
            </label>
            <div class="mt-2 overflow-x-auto">
              <table class="border-separate border-spacing-[1px] text-xs">
                <thead>
                  <tr><th class="pr-1 text-right font-normal text-faint"></th>
                    {#each Array(24) as _, h (h)}<th class="w-3 font-normal text-faint">{h % 6 === 0 ? h : ''}</th>{/each}
                  </tr>
                </thead>
                <tbody>
                  {#each DAY_LABELS as d, row (d)}
                    <tr>
                      <th class="pr-1 text-right font-normal text-faint">
                        <label class="flex items-center justify-end gap-1">
                          <input type="checkbox" class="scale-75" data-testid="company-trip-day" data-day={DAY_NAMES[row]}
                                 checked={tripDays.includes(DAY_NAMES[row])} disabled={!tripDaily}
                                 onchange={() => (tripDays = tripDays.includes(DAY_NAMES[row])
                                   ? tripDays.filter((x) => x !== DAY_NAMES[row]) : [...tripDays, DAY_NAMES[row]])} />
                          {d}
                        </label>
                      </th>
                      {#each Array(24) as _, h (h)}
                        <td>
                          <button type="button" aria-label={`${d} ${h}:00`} aria-pressed={tripGrid[row]?.[h] ?? false}
                                  data-testid="company-trip-cell" data-row={row} data-hour={h}
                                  disabled={!tripDays.includes(DAY_NAMES[row])}
                                  class="trip-cell" class:is-on={tripGrid[row]?.[h] ?? false}
                                  onclick={() => toggleCell(row, h)}></button>
                        </td>
                      {/each}
                    </tr>
                  {/each}
                </tbody>
              </table>
            </div>
            <div class="mt-2 flex flex-wrap items-end gap-2">
              <label class="text-xs text-text">Weekafstand (km)
                <input type="number" min="0" step="10" bind:value={tripKm} data-testid="company-trip-km"
                       class="ml-1 w-24 rounded-md border border-border bg-surface px-2 py-1 text-sm text-text" />
              </label>
              <button type="button" class="lux-btn lux-btn--sm" data-testid="company-trip-confirm"
                      disabled={working || tripKm <= 0} onclick={confirmTrips}>Voltooi</button>
              <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost" data-testid="company-trip-cancel"
                      onclick={() => { tripOpen = null; tripMsg = null }}>Annuleren</button>
            </div>
            {#if tripKm <= 0}
              <p class="mt-1 text-xs text-muted">De bron weigert een weekafstand van 0 km — vul er een in.</p>
            {/if}
            {#if tripMsg}<p class="mt-1 text-xs text-text" data-testid="company-trip-msg">{tripMsg}</p>{/if}
          </div>
        {/if}
      </Panel>
    {/if}

    <!-- Blocked-honest: getoond, uitgezet, met de reden. Nooit kleur alleen — elke rij draagt het woord "uit",
         een slot-icoon en de reden als tekst, dus hij leest ook zonder kleur. -->
    <Panel title={t('company.blockedHeading')}>
      <p class="mb-2 text-xs text-faint">
        {tf('company.coverage', { live: doc.coverage.live, total: doc.coverage.total, blocked: doc.coverage.blocked })}
      </p>
      <ul class="space-y-2" data-testid="company-blocked-list">
        {#each blocked as c (c.id)}
          <li class="rounded-md border border-border px-2.5 py-2">
            <!-- Elke geblokkeerde knop wordt in zijn EIGEN vorm getekend en uitgezet — een uitgezette schuif
                 blijft herkenbaar een schuif. Nooit kleur alleen: slot-icoon + het woord "uit" + de reden. -->
            <div class="flex items-start gap-2">
              <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" class="mt-1 shrink-0 text-faint" aria-hidden="true"><rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
              <div class="min-w-0 flex-1">
                {#if c.kind === 'slider'}
                  <Slider def={{ id: `blocked-${c.id}`, label: c.label, unit: c.unit ?? '', min: c.min ?? 0, max: c.max ?? 1, step: c.step ?? 1 }}
                          value={c.value ?? c.min ?? 0} oninput={() => {}} disabled />
                {:else if c.kind === 'checkbox'}
                  <Checkbox def={{ id: `blocked-${c.id}`, label: c.label }} value={c.value ?? 0} oninput={() => {}} disabled />
                {:else if c.kind === 'radio'}
                  <div class="text-xs font-semibold text-text">{c.label}</div>
                  <div class="mt-1 flex flex-wrap gap-1">
                    {#each c.options ?? [] as o, i (o)}
                      <button type="button" disabled aria-pressed={i === c.value}
                              class="lux-btn lux-btn--sm {i === c.value ? 'lux-btn--primary' : 'lux-btn--ghost'}">{o}</button>
                    {/each}
                  </div>
                {:else if c.kind === 'editbox'}
                  <label class="text-xs font-semibold text-text" for={`blocked-${c.id}`}>{c.label}</label>
                  <input id={`blocked-${c.id}`} type="text" disabled value="" placeholder={c.unit ?? ''}
                         class="mt-1 w-full rounded-md border border-border bg-surface px-2 py-1 text-sm text-muted" />
                {:else}
                  <button type="button" disabled class="lux-btn lux-btn--sm lux-btn--ghost">{c.label}</button>
                {/if}
                <div class="mt-1 text-xs font-semibold text-faint">uit</div>
                <p class="mt-0.5 text-xs leading-snug text-muted" data-testid="company-blocked-reason">{c.reason}</p>
                {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{c.id} → {c.source}</p>{/if}
              </div>
            </div>
          </li>
        {/each}
      </ul>
      <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost mt-3"
              aria-pressed={showSources}
              onclick={() => (showSources = !showSources)}>{t('company.showSources')}</button>
    </Panel>

    <!-- De resultaten van DEZE aansluiting: dezelfde /scope-payload en dezelfde grafiekbouwers als het
         kaartklik-detailpaneel, dus geen tweede grafiekimplementatie. -->
    {#if detail && !detail.kpis}
      <section class="lux-panel p-4"><p class="text-sm text-text">{t('company.inactive')}</p></section>
    {:else if detail}
      <Panel title={t('company.resultsHeading')}>
        <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3" class:opacity-60={working} data-testid="company-kpis">
          <KpiCard label="Productie" value={fmtMWh(detail.kpis?.produced_MWh)} unit="MWh" />
          <KpiCard label="Verbruik" value={fmtMWh(detail.kpis?.consumed_MWh)} unit="MWh" />
          <KpiCard label="Import" value={fmtMWh(detail.kpis?.import_MWh)} unit="MWh" />
          <KpiCard label="Export" value={fmtMWh(detail.kpis?.export_MWh)} unit="MWh" />
          <KpiCard label="Piek afname" value={fmt1(detail.kpis?.peakDelivery_kW)} unit="kW" />
          <KpiCard label="Piek teruglevering" value={fmt1(detail.kpis?.peakFeedin_kW)} unit="kW" />
          <KpiCard label="Zelfverbruik" value={fmtMWh(detail.kpis?.selfConsumed_MWh)} unit="MWh" context="eigen opwek direct verbruikt" />
          <KpiCard label="Afgeregeld" value={fmtMWh(detail.kpis?.curtailed_MWh)} unit="MWh" context="opwek die niet weg kon" />
        </div>
      </Panel>

      <Panel title="Profielen (zomer- & winterweek)">
        <div class="grid gap-3 sm:grid-cols-2" class:opacity-60={working}>
          <div>
            <p class="mb-1 text-xs text-faint">Zomerweek — productie (—) vs. verbruik (- -).</p>
            <ChartPanel build={() => weekOption(detail?.summerWeek)} height={150} label={`zomer ${gcId}`} />
          </div>
          <div>
            <p class="mb-1 text-xs text-faint">Winterweek — productie (—) vs. verbruik (- -).</p>
            <ChartPanel build={() => weekOption(detail?.winterWeek)} height={150} label={`winter ${gcId}`} />
          </div>
        </div>
      </Panel>

      <Panel title="Netbelasting">
        <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
          <p class="text-xs text-faint">Duurkromme van deze aansluiting, met de gecontracteerde capaciteit.</p>
          <div class="flex gap-1" role="tablist" aria-label="Periode" use:rovingTabs>
            {#each NET_MODES as m (m.id)}
              <button role="tab" id={`company-net-tab-${m.id}`} aria-selected={netMode === m.id} aria-controls="company-netload-panel"
                      class="lux-btn lux-btn--sm {netMode === m.id ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                      onclick={() => (netMode = m.id)}>{m.label}</button>
            {/each}
          </div>
        </div>
        <div id="company-netload-panel" role="tabpanel" aria-labelledby={`company-net-tab-${netMode}`} tabindex="0">
          <ChartPanel build={() => netLoadOption(detail?.netLoad ?? null, netMode)} height={200} label={`netbelasting ${gcId} ${netMode}`} />
        </div>
      </Panel>

      {#if hasFlows}
        <Panel title="Energiestromen (Sankey)">
          <p class="mb-2 text-xs text-faint">Jaarstromen van deze aansluiting (MWh): eigen opwek, import per drager, export.</p>
          <ChartPanel build={() => sankeyOption(detail?.sankey)} height={220} label={`sankey ${gcId}`} />
        </Panel>
      {/if}
    {/if}
  {/if}
</div>

<style>
  /* E4 — the trip grid, the one place in this file where colour was the only thing that said "on".
     It used to be an accent background with a hardcoded fallback versus `bg-transparent` on a 12x12 px
     cell; the E0 audit listed it as colour-only defect 11, and that fallback was Tailwind's default blue,
     a colour that exists nowhere in LUX. Now an ON hour carries three cues — accent fill, a diagonal hatch,
     and a stronger border — so the week pattern reads in greyscale and under every CVD type; aria-pressed
     already carried it for screen readers.
     Cells are 14 px (were 12): 24 columns at a 15 px pitch = 360 px, which still fits the 440 px right
     dock next to the day-label column. The 2 px corner is deliberately off the radius scale — the smallest
     token step (6 px) is 43 % of a 14 px cell and would turn the hour grid into a row of dots. */
  .trip-cell {
    width: 14px;
    height: 14px;
    padding: 0;
    border: 1px solid var(--lux-border);
    border-radius: 2px;
    background: transparent;
    cursor: pointer;
  }
  .trip-cell:disabled { opacity: 0.4; cursor: not-allowed; }
  .trip-cell.is-on {
    background-color: var(--lux-accent-fill);
    background-image: repeating-linear-gradient(
      45deg,
      transparent 0 2px,
      color-mix(in srgb, var(--lux-on-accent) 70%, transparent) 2px 3px
    );
    border-color: var(--lux-accent-strong);
  }
</style>
