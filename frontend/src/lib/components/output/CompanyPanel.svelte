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
  // read on screen is a gap someone can close.
  //
  // ── Z4, 26 Jul: PUT IN THE ORIGINAL'S ORDER (plan "Svelte UI in the AnyLogic order", zone Z4) ──────────────
  // The original's bedrijvenportaal is a SCREEN, not a side panel: `C:\dev\lux2\screenshots-anylogic\
  // chrome_Elv7YV692v.png` (the portal as it opens) and `...\chrome_uKhijmnJBX.png` (Financieel open). Read off
  // those two pictures, the layout is:
  //
  //   ┌ capaciteit-tabel ┬ bedrijfsnaam + adres ┬ klok ┬ Terug naar hoofdscherm ┐
  //   ├──────────────────┴──────────────────────┴──────┴────────────────────────┤
  //   │ scenario radios │  resultatenpaneel A          │  resultatenpaneel B     │
  //   │ WARMTE          │  (Energie/Financieel/        │  (zelfde tabset —       │
  //   │ ELEKTRICITEIT   │   Duurzaamheid + sub-pillen) │   de vergelijking)      │
  //   │ TRANSPORT       │                              │                         │
  //   └─────────────────┴──────────────────────────────┴─────────────────────────┘
  //
  // WHAT CHANGED HERE, and nothing else: the ORDER and the SHELL. Every data binding, every POST, every
  // control id and every data-testid is the one that was here before. What moved:
  //   1. the panel became the portal SCREEN (a fixed layer under the app header, on the original's petrol
  //      canvas) instead of a stack of cards in the 440 px right rail — the two side-by-side result panels
  //      do not exist at 440 px, and they are the point of this screen;
  //   2. the three capacity numbers became the original's Aansluitings-capaciteit TABLE (type / status / kW);
  //   3. the sliders are ordered by the ORIGINAL's stacks — Warmte, then Elektriciteit, then Transport with
  //      its Auto's / Busjes / Trucks blocks — instead of by the server's group order. The server's groups
  //      are still the source of every control; only the reading order is the original's (see STACKS).
  //   4. the results got the original's Energie / Financieel / Duurzaamheid tab set with its sub-pills.
  // Anything the server serves that this order does not name still renders, under "Overige bedieningen" —
  // an unnamed control must never silently disappear.
  //
  // THE CLOCK of the original's header is deliberately NOT rebuilt here: this app computes a whole year in
  // one go, so there is no simulation clock to show. (The top strip that used to carry the run period was
  // removed in smaakronde 1, Auke 26 juli.)
  import KpiCard from './KpiCard.svelte'
  import ChartPanel from './ChartPanel.svelte'
  import Skeleton from '../common/Skeleton.svelte'
  import Slider from '../input/Slider.svelte'
  import Checkbox from '../common/Checkbox.svelte'
  import NotBuiltYet from '../common/NotBuiltYet.svelte'
  import CompanyResultTabs from './CompanyResultTabs.svelte'
  import SegmentedControl from '../common/SegmentedControl.svelte'
  import TypeIcon from '../common/TypeIcon.svelte'
  import InfoPopover from '../common/InfoPopover.svelte'
  import CapexConfigModal from '../input/CapexConfigModal.svelte'
  import { defaultIncludedAssets, filterCapexOpex, servedAssetKeys } from '../../capexAssets'
  import { getCompany, postCompany, getScope } from '../../api.js'
  import { t, tf, modeName, type LabelKey } from '../../i18n/labels'
  import { rovingTabs } from '../../tablist.js'
  import { weekOption, sankeyOption, netLoadOption, connectionCostsOption, totalCostsOption,
    energyCostsOption, energyCostsTotals, capexOpexKpis, ecName, assetName,
    type NetLoadMode, type NetLoadData, type WeekSlice, type SankeyData, type CostsData } from '../../charts.js'
  import { fmtMWh, fmt1, fmtEur } from '../../format.js'
  import { allControls, type CompanyDoc, type CompanyControl } from '../../company'
  import type { ResultsMode } from '../../results'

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
    /** L5.3 — the per-GC cost block (energy + capexOpex + connection + total). Feeds the Financieel tab. */
    costs?: CostsData | null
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
  const liveInputs = $derived<readonly CompanyControl[]>(live.filter((c) => INPUT_KINDS.has(c.kind)))
  const byId = $derived.by(() => {
    const m = new Map<string, CompanyControl>()
    for (const c of liveInputs) m.set(c.id, c)
    return m
  })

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

  // ── The ORIGINAL's left-rail order ─────────────────────────────────────────────────────────────────────────
  // Read straight off chrome_Elv7YV692v.png: WARMTE (besparing, then the five heating options), ELEKTRICITEIT
  // (besparing, the two contract capacities, batterij, PV, curtailment) and TRANSPORT (besparing, slim laden,
  // then Auto's / Busjes / Trucks, each with Elektrisch / Waterstof / Fossiele brandstof and its own
  // "Configureer rijtijden" button). Note what this fixes: the original's ELEKTRICITEIT stack mixes two SERVER
  // groups (`electricity` and `grid`), which is exactly why the order has to be written out by control id
  // rather than taken from the groups. Ids that are not in this table still render (see restControls).
  interface VehicleBlock { readonly labelKey: LabelKey; readonly type: string; readonly ids: readonly string[] }
  interface RailStack {
    readonly id: string
    readonly labelKey: LabelKey
    /** A `TypeIcon` id — the main screen's own four type glyphs, so a Warmte block reads the same on both. */
    readonly icon: 'warmte' | 'electricity' | 'mobility' | 'ehub'
    readonly ids: readonly string[]
    readonly vehicles?: readonly VehicleBlock[]
  }
  const STACKS: readonly RailStack[] = [
    { id: 'warmte', labelKey: 'company.stack.heat', icon: 'warmte',
      ids: ['sl_heatDemandCompanyReduction', 'rb_heatingTypePrivateUI'] },
    { id: 'elektriciteit', labelKey: 'company.stack.electricity', icon: 'electricity',
      ids: ['sl_electricityDemandCompanyReduction', 'sl_batteryCompany', 'sl_rooftopPVCompany'] },
    // The connection's own three controls, which used to sit at the top of ELEKTRICITEIT. They are the
    // server's own `grid` group (CompanyCatalog: "Aansluiting"), and they are what the two lines in the
    // capacity table above them describe — so they read as one thing, not as an electricity setting.
    { id: 'aansluiting', labelKey: 'company.stack.connection', icon: 'ehub',
      ids: ['sl_GCCapacityCompany', 'sl_GCCapacityCompany_Feedin', 'cb_curtailmentCompany'] },
    { id: 'transport', labelKey: 'company.stack.transport', icon: 'mobility',
      ids: ['sl_mobilityDemandCompanyReduction', 'cb_smartChargingCompany'],
      vehicles: [
        { labelKey: 'company.vehicles.cars', type: 'CAR',
          ids: ['sl_electricCarsCompany', 'sl_hydrogenCarsCompany', 'sl_petroleumFuelCarsCompany'] },
        { labelKey: 'company.vehicles.vans', type: 'VAN',
          ids: ['sl_electricVansCompany', 'sl_hydrogenVansCompany', 'sl_petroleumFuelVansCompany'] },
        { labelKey: 'company.vehicles.trucks', type: 'TRUCK',
          ids: ['sl_electricTrucksCompany', 'sl_hydrogenTrucksCompany', 'sl_petroleumFuelTrucksCompany'] },
      ] },
  ]
  const SCENARIO_ID = 'rb_scenariosPrivateUI'
  const RAIL_IDS = new Set<string>([SCENARIO_ID, ...STACKS.flatMap((s) =>
    [...s.ids, ...(s.vehicles ?? []).flatMap((v) => v.ids)])])

  // ── The rail FOLDS (issue #197) ────────────────────────────────────────────────────────────────────────────
  // The original showed all 43 controls at once, which for a company with no vehicles is nine empty rows of
  // nothing. Every card in the rail folds; which ones start open is the reading order's own answer — the
  // connection you picked and its scenario, then the two carriers most companies have something to set.
  // Transport starts shut because it is the longest stack and the one most often empty.
  //
  // Folding is never colour: the header is a button carrying `aria-expanded`, a chevron that turns, and the
  // stack's own type icon, and the body is simply not there when it is shut.
  let openCards = $state<Set<string>>(new Set(['connection', 'scenario', 'warmte', 'elektriciteit', 'aansluiting']))
  const isOpen = (id: string): boolean => openCards.has(id)
  function toggleCard(id: string): void {
    const next = new Set(openCards)
    if (!next.delete(id)) next.add(id)
    openCards = next
  }

  /** The served controls of one id list, in the list's order; ids the server did not send are skipped. */
  function pick(ids: readonly string[]): CompanyControl[] {
    const out: CompanyControl[] = []
    for (const id of ids) { const c = byId.get(id); if (c) out.push(c) }
    return out
  }
  const scenarioCtl = $derived(byId.get(SCENARIO_ID))
  /** Everything the order above does not name — rendered at the bottom so nothing can silently vanish. */
  const restControls = $derived(liveInputs.filter((c) => !RAIL_IDS.has(c.id)))
  /** "Auto's — Elektrisch" inside a block already titled "Auto's" reads as just "Elektrisch". */
  function shortLabel(label: string): string {
    const i = label.indexOf('\u2014')
    return i >= 0 ? label.slice(i + 1).trim() : label
  }
  const capStatus = (v: number | null | undefined): string =>
    t(typeof v === 'number' && Number.isFinite(v) ? 'company.cap.known' : 'company.cap.unknown')
  const hasOwnName = $derived(doc != null && doc.owner != null && doc.owner !== gcId)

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
  const DAY_LABEL_KEYS = ['company.day.mon', 'company.day.tue', 'company.day.wed', 'company.day.thu',
    'company.day.fri', 'company.day.sat', 'company.day.sun'] as const satisfies readonly LabelKey[]
  const DAY_LABELS = $derived(DAY_LABEL_KEYS.map((k) => t(k)))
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
      tripMsg = tf('company.trip.applied', { n: applied?.vehiclesChanged ?? 0 })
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
      tripMsg = tf('company.trip.reset', { n: applied?.vehiclesChanged ?? 0 })
      if (tripOpen) openTrips(ctl(`button_openVehicleTripsConfigurationMenu_${tripOpen.toLowerCase()}`)!)
    } catch (e: unknown) {
      tripMsg = e instanceof Error ? e.message : String(e)
    } finally {
      posting = false
    }
  }

  const NET_MODES = $derived<ReadonlyArray<{ id: NetLoadMode; label: string }>>([
    { id: 'jaar', label: t('common.year') },
    { id: 'seizoen', label: t('scope.net.season') },
    { id: 'dagnacht', label: t('scope.net.dayNight') },
    { id: 'week', label: t('common.week') },
  ])
  let netMode = $state<NetLoadMode>('jaar')
  const hasFlows = $derived<boolean>(
    !!detail?.sankey && Object.values(detail.sankey).some((v) => typeof v === 'number' && v > 0.001))
  const working = $derived(busy || posting)

  // ── The result panels' tab set — the original's Energie / Financieel / Duurzaamheid with its sub-pills ────
  // The three MODES come from the shared registry (lib/results.ts) via CompanyResultTabs; the sub-pill lists
  // are the PORTAL's own (chrome_Elv7YV692v.png for Energie, chrome_uKhijmnJBX.png for Financieel), which is
  // why they are named here and not taken from the area screen's six chart slots.
  const SUBS: Readonly<Record<ResultsMode, readonly { id: string; labelKey: LabelKey }[]>> = {
    energy: [
      { id: 'profielen', labelKey: 'results.chart.profielen' },
      { id: 'totalen', labelKey: 'results.chart.aansluitingen' },
      { id: 'netbelasting', labelKey: 'results.chart.netbelasting' },
      { id: 'stromen', labelKey: 'results.chart.sankey' },
    ],
    economic: [
      { id: 'energiekosten', labelKey: 'results.chart.energyCosts' },
      { id: 'aansluiting', labelKey: 'results.chart.connectionCosts' },
      { id: 'capex', labelKey: 'results.chart.capexOpex' },
      { id: 'totaal', labelKey: 'results.chart.totalCosts' },
    ],
    sustainability: [
      { id: 'co2', labelKey: 'results.chart.co2' },
    ],
  }
  let mode = $state<ResultsMode>('energy')
  let sub = $state<string>('profielen')
  function pickMode(m: ResultsMode) { mode = m; sub = SUBS[m][0].id }
  /** What the (not yet built) compare panel shows on its inert tab set — the mode the original opens on. */
  const COMPARE_MODE: ResultsMode = 'energy'
  const COMPARE_SUB = 'profielen'

  // Financieel — all four sub-pills read the SAME per-GC cost block the map-click panel reads (/scope.costs),
  // with the same chart builders. No second cost implementation, and no invented numbers: without tariffs in
  // the dataset the block says so instead of drawing zeros.
  const costs = $derived<CostsData | null>(detail?.costs ?? null)
  const tariffs = $derived(costs?.tariffsAvailable === true)
  const ecCarriers = $derived((costs?.energy?.carriers ?? [])
    .map((c) => c.carrier ?? '').filter((c): c is string => !!c))
  let ecPick = $state<string>('ELECTRICITY')   // the original opens on Elektriciteit
  const ecSel = $derived(ecPick === 'Totaal' || ecCarriers.includes(ecPick) ? ecPick : 'Totaal')
  const ecTotals = $derived(energyCostsTotals(costs?.energy, ecSel))
  // R2: the same three lists as on the main screen. `capexIncluded` is the dialog's tick state (all 15 to
  // start, the original's own Variables.xml value); `assets` is served ∩ ticked, so un-ticking removes the
  // option from the dropdown and the existing fall-back to Totaal handles the rest; `capexFiltered` is the
  // engine's own block minus the un-ticked entries, handed to the EXISTING capexOpexKpis.
  let capexIncluded = $state<string[]>(defaultIncludedAssets())
  const capexServed = $derived(servedAssetKeys(costs?.capexOpex?.assets))
  const assets = $derived((costs?.capexOpex?.assets ?? [])
    .filter((a) => (a.count ?? 0) > 0 && capexIncluded.includes(a.asset ?? '')))
  let assetPick = $state<string>('Totaal')     // the original opens on "Geselecteerde asset: Totaal"
  const assetSel = $derived(assetPick === 'Totaal' || assets.some((a) => a.asset === assetPick) ? assetPick : 'Totaal')
  const capexFiltered = $derived(filterCapexOpex(costs?.capexOpex, capexIncluded))
  const capex = $derived(capexOpexKpis(capexFiltered, assetSel))
  /** The monthly connection-cost bars only mean something over a full simulated year (same guard as ScopePanel). */
  const fullYear = $derived.by(() => {
    const tp = (payload as { timeParameters?: { steps?: number; timeStep_h?: number } } | null)?.timeParameters
    return (tp?.steps ?? 0) * (tp?.timeStep_h ?? 0) >= 8760
  })

  // Option B (Auke, 26 Jul): what the original has and this app does not gets an EMPTY panel in the right
  // place in the click chain, with the sentence "Nog niet gebouwd — hier komt …". Three of them live on this
  // screen: the heatmap behind "Bekijk heatmap", the CAPEX/OPEX asset dialog behind its configure button, and
  // the whole second (compare) result panel.
  let heatmapOpen = $state(false)
  let capexConfigOpen = $state(false)
</script>

{#snippet controlRow(c: CompanyControl, label: string)}
  {#if c.kind === 'slider'}
    <div>
      <Slider def={{ id: c.id, label, unit: c.unit ?? '', min: c.min ?? 0, max: c.max ?? 1, step: c.step ?? 1 }}
              value={values[c.id] ?? c.value ?? 0}
              oninput={onControlInput} />
      {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{c.id} → {c.source}</p>{/if}
    </div>
  {:else if c.kind === 'radio'}
    <!-- G5-B3: a LIVE radio. An option the engine cannot build is disabled INSIDE the live control,
         with its reason spelled out underneath — the control works, that one choice does not. Never
         colour alone: the refused option carries a lock glyph and the reason as text. -->
    <div>
      <div class="text-xs font-semibold text-text">{label}</div>
      <div class="mt-1">
        <!-- A2: the loose pill row became the app's one choice-list shape. The refused option keeps its
             lock glyph and its hatched fill inside the strip, and the reason stays underneath. -->
        <SegmentedControl
          as="radio"
          layout="wrap"
          size="sm"
          ariaLabel={label}
          testid="company-radio"
          value={values[c.id] ?? c.value ?? 0}
          onselect={(v) => onControlInput(c.id, v)}
          options={(c.options ?? []).map((o, i) => ({
            value: i,
            label: o,
            disabled: (c.disabledOptions ?? []).includes(i),
            testid: 'company-radio-option',
          }))} />
      </div>
      {#if c.optionReason}
        <p class="mt-1 text-xs leading-snug text-muted" data-testid="company-option-reason">{c.optionReason}</p>
      {/if}
      {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{c.id} → {c.source}</p>{/if}
    </div>
  {:else}
    <div>
      <Checkbox def={{ id: c.id, label }}
                value={values[c.id] ?? c.value ?? 0}
                oninput={onControlInput} />
      {#if c.boundsSource}
        <p class="mt-0.5 text-xs text-faint">bereik: {c.boundsSource}</p>
      {/if}
      {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{c.id} → {c.source}</p>{/if}
    </div>
  {/if}
{/snippet}

{#snippet scenarioInfoBtn(opt: { label: string })}
  <!-- The ⓘ per scenario row, exactly as ControlPanel places it: inside the segment's own box, so it stays
       with the row it explains. The text is the same fallback sentence the main screen falls back to; the
       portal's catalogue serves no per-scenario help of its own, and inventing one would be worse. -->
  <InfoPopover title={opt.label} info={{ what: tf('controls.info.scenario', { name: opt.label }), read: '', source: '' }} />
{/snippet}

{#snippet chevron(open: boolean)}
  <!-- The one thing the first round of this design was missing: a mark that says the card folds. `>` when
       shut, `v` when open — the same two glyphs a <details> triangle draws, but turned by CSS so the change
       is a movement and not a swap. -->
  <span class="fold__chev" class:is-open={open} aria-hidden="true">
    <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2.4"
         stroke-linecap="round" stroke-linejoin="round"><path d="m9 5 7 7-7 7"/></svg>
  </span>
{/snippet}

<!-- One foldable card header: chevron · icon · name. The whole row is the button, so the hit target is the
     header and not a 13 px glyph, and `aria-expanded` carries the state for anyone not looking at it. -->
{#snippet foldHead(id: string, label: string, icon: RailStack['icon'] | null, blocky: boolean)}
  <button type="button" class="fold__head" class:fold__head--plain={!blocky}
          aria-expanded={isOpen(id)} data-testid="company-fold" data-card={id}
          onclick={() => toggleCard(id)}>
    {@render chevron(isOpen(id))}
    {#if icon}<span class="stack__icon" aria-hidden="true"><TypeIcon id={icon} /></span>{/if}
    <span class="fold__name">{label}</span>
  </button>
{/snippet}

<div class="portal" data-testid="company-panel">
  <!-- ── De kop: alleen wie dit is ──────────────────────────────────────────────────────────────────────────
       Het origineel (en de eerste ontwerpronde) zette hier ook de capaciteitstabel, de aansluitingskeuze en
       de terugknop. Die zijn alle drie naar de kaart "Geselecteerde aansluiting" in de linkerkolom verhuisd:
       ze horen bij de aansluiting die je gekozen hebt, niet bij de titel van het scherm. Wat overblijft is
       een dunne balk — de smalle bovenbalk van variant Overlay, die Auke's voorkeur had. -->
  <header class="portal__top">
    <p class="who__kicker">{t('company.title')}</p>
    <!-- t_companyName = p_companyName = GC.p_ownerID (UI_company:1338). Voor de BAG-afgeleide bedrijven IS
         die eigenaar-id gelijk aan de aansluitings-id; die twee keer tonen is ruis, dus dan staat het adres
         boven. De twaalf enquête-bedrijven hebben wel een echte naam ("Demo bedrijf A") en tonen die. -->
    <h2 class="who__name" class:who__name--plain={!hasOwnName} data-testid="company-owner">
      {hasOwnName ? doc?.owner : (doc?.address ?? gcId)}
    </h2>
    <!-- Op één regel leest "adres · adres · id" als een fout. Een aansluiting ZONDER eigen eigenaarsnaam
         draagt het adres al als naam hierboven, dus dan blijft hier alleen de id over. -->
    <p class="who__addr" data-testid="company-address">
      {#if hasOwnName}{doc?.address ?? '—'} <span class="text-faint">· {gcId}</span>
      {:else}<span class="text-faint">{gcId}</span>{/if}
    </p>
    {#if working}<span class="portal__busy">{t('company.recomputing')}</span>{/if}
  </header>

  {#if rejected}
    <!-- G5-B3: button_errorOK. The server has always served this control; the banner had no OK button, so
         the one live control behind it had no affordance and the banner only cleared on the next write. -->
    <div class="lux-panel flex items-start justify-between gap-2 px-3 py-2" role="alert" data-testid="company-rejected">
      <p class="text-xs text-danger-fg">{t('company.rejected')} — {rejected}</p>
      {#if okCtl?.served}
        <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost shrink-0"
                data-testid="company-error-ok" onclick={() => (rejected = null)}>{okCtl.label}</button>
      {/if}
    </div>
  {/if}

  <!-- ── Het scherm zelf: links de schuifstapels, rechts de twee resultatenpanelen ─────────────────────────── -->
  <div class="portal__body">
    {#if loading}
      <aside class="portal__rail lux-panel lux-scroll">
        <Skeleton h="1.1rem" w="45%" />
        <div class="mt-4 space-y-4">
          {#each Array(6) as _, i (i)}<div class="space-y-2"><Skeleton h="0.7rem" w="45%" /><Skeleton h="0.5rem" w="100%" rounded="rounded-full" /></div>{/each}
        </div>
      </aside>
      <div class="portal__results">
        <div class="portal__col lux-panel p-4"><Skeleton h="11rem" w="100%" /></div>
        <div class="portal__col lux-panel p-4"><Skeleton h="11rem" w="100%" /></div>
      </div>
    {:else if err}
      <section class="portal__wide lux-panel p-4">
        <p class="text-sm text-danger-fg">{err}</p>
        <p class="mt-1 text-xs text-muted">{t('company.loadErrorNote')}</p>
      </section>
    {:else if doc && doc.type !== 'GCUtility'}
      <section class="portal__wide lux-panel p-4"><p class="text-sm text-text">{t('company.notACompany')}</p></section>
    {:else if doc}
      <!-- ── LINKS: de gekozen aansluiting, het scenario, en de schuifstapels in de volgorde van het origineel ── -->
      <aside class="portal__rail lux-scroll">
        <!-- GESELECTEERDE AANSLUITING — de kaart die het portaal opent.
             Hier staat alles wat over DEZE aansluiting gaat en niet over een instelling ervan: welke
             aansluiting je bekijkt (cb_selectGC), de weg terug, en de tabel met de fysieke en de
             gecontracteerde grenzen waar de twee schuiven van de stapel "Aansluiting" tegenaan lopen.
             Alle drie stonden eerder in de blauwe bovenbalk; die is nu de titel en niets meer.

             cb_selectGC wordt ALTIJD getoond, ook met één optie: gemeten op 2026-07-25 heeft in het
             bedrijventerrein ELKE van de 221 bedrijfsaansluitingen precies één aansluiting per eigenaar, dus
             deze keuzelijst is wél bedraad maar wordt door deze dataset nooit verder gevuld. Verbergen zou
             dat gat onzichtbaar maken. -->
        <section class="lux-panel fold" data-testid="company-connection-card">
          {@render foldHead('connection', t('company.module.connection'), null, false)}
          {#if isOpen('connection')}
            <div class="fold__body">
              <label class="fold__lbl" for="company-gc-select">{t('company.selectConnection')}</label>
              <select id="company-gc-select"
                      class="w-full rounded-md border border-border bg-surface px-3 py-2 text-sm text-text"
                      data-testid="company-gc-select"
                      value={gcId}
                      onchange={(e) => onpick?.((e.currentTarget as HTMLSelectElement).value)}>
                {#each doc.ownedConnections as o (o.id)}
                  <option value={o.id}>{o.label}</option>
                {/each}
              </select>
              {#if doc.ownedConnections.length <= 1}
                <p class="mt-1.5 text-xs leading-snug text-faint" data-testid="company-single-connection">
                  {t('company.singleConnection')}
                </p>
              {/if}

              <button type="button" onclick={onback} class="lux-btn lux-btn--secondary mt-3 w-full"
                      data-testid="company-back">
                <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M19 12H5M12 19l-7-7 7-7"/></svg>
                {t('company.back')}
              </button>

              <table class="cap__table mt-3" aria-label={t('company.cap.aria')}>
                <thead>
                  <tr><th scope="col">{t('company.cap.colType')}</th><th scope="col">{t('company.cap.colStatus')}</th><th scope="col">{t('company.cap.colValue')}</th></tr>
                </thead>
                <tbody>
                  <tr>
                    <th scope="row">{t('company.capacity.physical')}</th>
                    <td>{capStatus(doc?.physicalCapacity_kW)}</td>
                    <td class="cap__num">{fmt1(doc?.physicalCapacity_kW)} kW</td>
                  </tr>
                  <tr>
                    <th scope="row">{t('company.capacity.delivery')}</th>
                    <td>{capStatus(doc?.contractedDelivery_kW)}</td>
                    <td class="cap__num">{fmt1(doc?.contractedDelivery_kW)} kW</td>
                  </tr>
                  <tr>
                    <th scope="row">{t('company.capacity.feedin')}</th>
                    <td>{capStatus(doc?.contractedFeedin_kW)}</td>
                    <td class="cap__num">{fmt1(doc?.contractedFeedin_kW)} kW</td>
                  </tr>
                </tbody>
              </table>
              <p class="cap__coverage" data-testid="company-coverage">
                {tf('company.coverage', { live: doc.coverage.live, total: doc.coverage.total, blocked: doc.coverage.blocked })}
              </p>

              <!-- G5-B3: de twee draai-knoppen. Beide waren served:true zonder iets op het scherm om in te
                   drukken — een schijnbaar bedrade knop die niets doet is erger dan een eerlijk uitgezette. -->
              <div class="mt-3 flex flex-wrap items-center gap-2">
                {#if simulateCtl?.served}
                  <button type="button" class="lux-btn lux-btn--sm lux-btn--primary" data-testid="company-simulate"
                          disabled={working} onclick={simulateYear}>{simulateCtl.label}</button>
                {/if}
                {#if pausedCtl?.served}
                  <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost" data-testid="company-toggle-active"
                          disabled={working} aria-pressed={doc?.active ?? false}
                          onclick={() => onControlInput('gr_GCisPausedScreenText', doc?.active ? 0 : 1)}>
                    {pausedCtl.label}
                  </button>
                  <span class="text-xs text-faint" data-testid="company-active-state"
                    >{t(doc?.active ? 'company.active' : 'company.paused')}</span>
                {/if}
              </div>
            </div>
          {/if}
        </section>

        <!-- SCENARIO — dezelfde vorm als op het hoofdscherm (ControlPanel z1-radios): één keuze per regel,
             volle breedte, met de ⓘ van die regel ernaast in dezelfde doos. Het is dezelfde keuze, dus het
             is dezelfde knop. Wat het origineel hier heeft is een radiolijst; wat de app hier had was een
             strip van pillen. -->
        {#if scenarioCtl}
          <section class="lux-panel fold" data-testid="company-scenario">
            {@render foldHead('scenario', t('company.selectScenario'), null, false)}
            {#if isOpen('scenario')}
              <div class="fold__body">
                <SegmentedControl
                  as="radio"
                  layout="column"
                  ariaLabel={scenarioCtl.label}
                  testid="company-radio"
                  value={values[scenarioCtl.id] ?? scenarioCtl.value ?? 0}
                  onselect={(v) => onControlInput(scenarioCtl.id, v)}
                  options={(scenarioCtl.options ?? []).map((o, i) => ({
                    value: i,
                    label: o,
                    disabled: (scenarioCtl.disabledOptions ?? []).includes(i),
                    testid: 'company-radio-option',
                  }))}
                  after={scenarioInfoBtn} />
                {#if scenarioCtl.optionReason}
                  <p class="mt-1 text-xs leading-snug text-muted" data-testid="company-option-reason">{scenarioCtl.optionReason}</p>
                {/if}
                {#if scenarioCtl.scenarioTracked === false}
                  <p class="mt-1 text-xs text-faint">{t('company.customScenarioNote')}</p>
                {/if}
              </div>
            {/if}
          </section>
        {/if}

        <!-- WARMTE → ELEKTRICITEIT → AANSLUITING → TRANSPORT. Elke kop draagt de chevron, het type-icoon van
             het hoofdscherm én het woord — nooit kleur alleen, en nooit een vouw zonder mark. -->
        {#each STACKS as st (st.id)}
          {@const rows = pick(st.ids)}
          {#if rows.length || (st.vehicles ?? []).some((v) => pick(v.ids).length)}
            <section class="lux-panel fold" data-testid="company-stack" data-stack={st.id}>
              {@render foldHead(st.id, t(st.labelKey), st.icon, true)}
              {#if isOpen(st.id)}
              <div class="fold__body">
              <div class="space-y-4" class:opacity-60={working}>
                {#each rows as c (c.id)}
                  {@render controlRow(c, c.label)}
                {/each}
              </div>

              {#each st.vehicles ?? [] as v (v.type)}
                {@const vrows = pick(v.ids)}
                {@const openCtl = tripOpenCtls.find((c) => c.vehicleType === v.type)}
                {#if vrows.length}
                  <div class="veh" data-testid="company-vehicle-block" data-vehicle={v.type}>
                    <div class="veh__head">
                      <h4 class="veh__title">{t(v.labelKey)}</h4>
                      {#if openCtl}
                        <button type="button"
                                class="lux-btn lux-btn--sm {tripOpen === v.type ? 'lux-btn--primary' : 'lux-btn--secondary'}"
                                data-testid="company-trip-open" data-vehicle={v.type}
                                disabled={(openCtl.vehicleCount ?? 0) === 0}
                                title={(openCtl.vehicleCount ?? 0) === 0 ? t('company.trip.noVehicles') : openCtl.label}
                                onclick={() => openTrips(openCtl)}>
                          {tf('company.trip.configure', { n: openCtl.vehicleCount ?? 0 })}{#if openCtl.stored} ·{/if}
                        </button>
                      {/if}
                    </div>
                    <div class="mt-2 space-y-3" class:opacity-60={working}>
                      {#each vrows as c (c.id)}
                        {@render controlRow(c, shortLabel(c.label))}
                      {/each}
                    </div>
                  </div>
                {/if}
              {/each}
              </div>
              {/if}
            </section>
          {/if}
        {/each}

        <!-- G5-B5: de rijtijden-configurator zelf. Het 7x24-weekrooster IS het besturingselement: elk vakje is
             een uur. In het origineel klapt dit venster linksonder open — hier dus onder de Transport-stapel. -->
        {#if tripOpen}
          <section class="lux-panel stack" data-testid="company-trip-dialog" data-vehicle={tripOpen}>
            <h3 class="stack__title stack__title--plain">{t('company.trip.heading')}</h3>
            <p class="text-xs text-muted">{t('company.trip.explain')}</p>
            <label class="mt-2 flex items-center gap-2 text-xs text-text">
              <input type="checkbox" bind:checked={tripDaily} data-testid="company-trip-daily" />
              {t('company.trip.perDay')}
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
              <label class="text-xs text-text">{t('company.trip.weekKm')}
                <input type="number" min="0" step="10" bind:value={tripKm} data-testid="company-trip-km"
                       class="ml-1 w-24 rounded-md border border-border bg-surface px-2 py-1 text-sm text-text" />
              </label>
              <button type="button" class="lux-btn lux-btn--sm lux-btn--primary" data-testid="company-trip-confirm"
                      disabled={working || tripKm <= 0} onclick={confirmTrips}>{t('company.trip.confirm')}</button>
              {#if tripResetCtl?.served && tripResetCtl.value}
                <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost" data-testid="company-trip-reset"
                        disabled={working} onclick={resetTrips}>{tripResetCtl.label}</button>
              {/if}
              <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost" data-testid="company-trip-cancel"
                      onclick={() => { tripOpen = null; tripMsg = null }}>{t('company.trip.cancel')}</button>
            </div>
            {#if tripKm <= 0}
              <p class="mt-1 text-xs text-muted">{t('company.trip.zeroKm')}</p>
            {/if}
            {#if tripMsg}<p class="mt-1 text-xs text-text" data-testid="company-trip-msg">{tripMsg}</p>{/if}
          </section>
        {/if}

        <!-- Alles wat de bovenstaande volgorde niet noemt (o.a. de dag-vinkjes van de rijtijden-bron) — zodat
             een knop die de server wél serveert nooit stilletjes van het scherm verdwijnt. -->
        {#if restControls.length}
          <section class="lux-panel stack" data-testid="company-rest">
            <h3 class="stack__title stack__title--plain">{t('company.restHeading')}</h3>
            <div class="space-y-3" class:opacity-60={working}>
              {#each restControls as c (c.id)}
                {@render controlRow(c, c.label)}
              {/each}
            </div>
          </section>
        {/if}

        <!-- Blocked-honest: getoond, uitgezet, met de reden. Nooit kleur alleen — elke rij draagt het woord
             "uit", een slot-icoon en de reden als tekst, dus hij leest ook zonder kleur. -->
        <section class="lux-panel stack">
          <h3 class="stack__title stack__title--plain">{t('company.blockedHeading')}</h3>
          <p class="mb-2 text-xs text-faint">
            {tf('company.coverage', { live: doc.coverage.live, total: doc.coverage.total, blocked: doc.coverage.blocked })}
          </p>
          <ul class="space-y-2" data-testid="company-blocked-list">
            {#each blocked as c (c.id)}
              <li class="rounded-md border border-border px-2.5 py-2">
                <!-- Elke geblokkeerde knop wordt in zijn EIGEN vorm getekend en uitgezet — een uitgezette
                     schuif blijft herkenbaar een schuif. Nooit kleur alleen: slot + het woord "uit" + reden. -->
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
                      <div class="mt-1">
                        <!-- A blocked control keeps its OWN shape (a switched-off choice list is still
                             recognisably a choice list); the word "uit" and the reason sit underneath. -->
                        <SegmentedControl
                          as="radio" layout="wrap" size="sm" ariaLabel={c.label} value={c.value}
                          options={(c.options ?? []).map((o, i) => ({ value: i, label: o, disabled: true }))} />
                      </div>
                    {:else if c.kind === 'editbox'}
                      <label class="text-xs font-semibold text-text" for={`blocked-${c.id}`}>{c.label}</label>
                      <input id={`blocked-${c.id}`} type="text" disabled value="" placeholder={c.unit ?? ''}
                             class="mt-1 w-full rounded-md border border-border bg-surface px-2 py-1 text-sm text-muted" />
                    {:else}
                      <button type="button" disabled class="lux-btn lux-btn--sm lux-btn--ghost">{c.label}</button>
                    {/if}
                    <div class="mt-1 text-xs font-semibold text-faint">{t('company.off')}</div>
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
        </section>
      </aside>

      <!-- ── RECHTS: de twee resultatenpanelen naast elkaar (de vergelijking van het origineel) ─────────────── -->
      <div class="portal__results">
        <!-- Paneel A — de echte resultaten van DEZE aansluiting: dezelfde /scope-payload en dezelfde
             grafiekbouwers als het kaartklik-detailpaneel, dus geen tweede grafiekimplementatie. -->
        <section class="portal__col" data-testid="company-result-panel-a">
          <CompanyResultTabs {mode} {sub} subs={SUBS[mode]} prefix="company-a" panelId="company-panel-a"
                             onmode={pickMode} onsub={(s) => (sub = s)} />
          <div id="company-panel-a" class="portal__body-card lux-scroll" role="tabpanel"
               aria-labelledby={`company-a-sub-${sub}`} tabindex="0">
            {#if detail && !detail.kpis}
              <p class="text-sm text-text">{t('company.inactive')}</p>
            {:else if !detail}
              <Skeleton h="11rem" w="100%" />
            {:else if mode === 'energy'}
              {#if sub === 'profielen'}
                <h3 class="res__title">{t('company.res.profiles')}</h3>
                <div class="grid gap-3 sm:grid-cols-2" class:opacity-60={working}>
                  <div>
                    <p class="mb-1 text-xs text-faint">{t('results.prof.summerWeekPC')}</p>
                    <ChartPanel build={() => weekOption(detail?.summerWeek)} height={150} label={`${t('common.summerWeek')} ${gcId}`} />
                  </div>
                  <div>
                    <p class="mb-1 text-xs text-faint">{t('results.prof.winterWeekPC')}</p>
                    <ChartPanel build={() => weekOption(detail?.winterWeek)} height={150} label={`${t('common.winterWeek')} ${gcId}`} />
                  </div>
                </div>
              {:else if sub === 'totalen'}
                <h3 class="res__title">{t('company.res.totals')}</h3>
                <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3" class:opacity-60={working} data-testid="company-kpis">
                  <KpiCard label={t('common.production')} value={fmtMWh(detail?.kpis?.produced_MWh)} unit="MWh" />
                  <KpiCard label={t('common.consumption')} value={fmtMWh(detail?.kpis?.consumed_MWh)} unit="MWh" />
                  <KpiCard label={t('common.import')} value={fmtMWh(detail?.kpis?.import_MWh)} unit="MWh" />
                  <KpiCard label={t('common.export')} value={fmtMWh(detail?.kpis?.export_MWh)} unit="MWh" />
                  <KpiCard label={t('common.peakOfftake')} value={fmt1(detail?.kpis?.peakDelivery_kW)} unit="kW" />
                  <KpiCard label={t('common.peakFeedin')} value={fmt1(detail?.kpis?.peakFeedin_kW)} unit="kW" />
                  <KpiCard label={t('scope.kpi.selfConsumption')} value={fmtMWh(detail?.kpis?.selfConsumed_MWh)} unit="MWh" context={t('scope.kpi.selfConsumptionContext')} />
                  <KpiCard label={t('scope.kpi.curtailed')} value={fmtMWh(detail?.kpis?.curtailed_MWh)} unit="MWh" context={t('scope.kpi.curtailedContext')} />
                </div>
              {:else if sub === 'netbelasting'}
                <h3 class="res__title">{t('company.res.gridLoad')}</h3>
                <div class="mb-2 flex flex-wrap items-center justify-between gap-2">
                  <p class="text-xs text-faint">{t('scope.ldc.gc')}</p>
                  <SegmentedControl
                    size="sm"
                    ariaLabel={t('common.period')}
                    controls="company-netload-panel"
                    idPrefix="company-net-tab-"
                    value={netMode}
                    onselect={(v) => (netMode = v)}
                    options={NET_MODES.map((m) => ({ value: m.id, label: m.label }))} />
                </div>
                <div id="company-netload-panel" role="tabpanel" aria-labelledby={`company-net-tab-${netMode}`} tabindex="0">
                  <ChartPanel build={() => netLoadOption(detail?.netLoad ?? null, netMode)} height={200} label={`${t('results.chartTitle.netbelasting')} ${gcId} ${modeName(netMode)}`} />
                </div>
                <!-- Het origineel zet hier rechtsonder "Bekijk heatmap" (chrome_UEpn2RBwXJ.png). De heatmap
                     bestaat in deze app nog niet — optie B: de knop staat op zijn plek in de klikketen en
                     opent het lege vak met de zin erin. -->
                <div class="mt-3 flex justify-end">
                  <button type="button" class="lux-btn lux-btn--sm lux-btn--secondary"
                          data-testid="company-heatmap-open" aria-expanded={heatmapOpen}
                          onclick={() => (heatmapOpen = !heatmapOpen)}>{t('company.viewHeatmap')}</button>
                </div>
                {#if heatmapOpen}
                  <!-- R4: voor het HELE GEBIED is deze plaat er nu wel (Energie > Netbelasting > Heatmap).
                       Per aansluiting kan hij niet, en dat is gemeten, niet vermoed — zie de zin hieronder. -->
                  <div class="mt-2">
                    <NotBuiltYet block name={t('company.heatmapName')} note={t('company.heatmapNote')} />
                  </div>
                {/if}
              {:else}
                <h3 class="res__title">{t('company.res.flows')}</h3>
                {#if hasFlows}
                  <p class="mb-2 text-xs text-faint">{t('scope.sankey.gc')}</p>
                  <ChartPanel build={() => sankeyOption(detail?.sankey)} height={220} label={`${t('results.chartTitle.sankey')} ${gcId}`} />
                {:else}
                  <p class="text-sm text-muted">{t('company.noFlows')}</p>
                {/if}
              {/if}
            {:else if mode === 'economic'}
              {#if !tariffs}
                <h3 class="res__title">{t('company.res.financial')}</h3>
                <p class="text-sm text-muted">{tf('company.noTariffs', { field: 'tariffsAvailable' })}</p>
              {:else if sub === 'energiekosten'}
                <h3 class="res__title">{t('company.res.energyCosts')}</h3>
                <label class="mb-2 flex flex-wrap items-center gap-2 text-xs text-text">
                  {t('company.selectedCarrier')}
                  <select class="rounded-md border border-border bg-surface px-2 py-1 text-sm text-text"
                          data-testid="company-ec-select" value={ecSel}
                          onchange={(e) => (ecPick = (e.currentTarget as HTMLSelectElement).value)}>
                    {#each ecCarriers as c (c)}<option value={c}>{ecName(c)}</option>{/each}
                    <option value="Totaal">{t('common.total')}</option>
                  </select>
                </label>
                <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={working}>
                  <KpiCard label={t('results.costs.importCosts')} value={fmtEur(ecTotals.imp)} unit={t('results.unit.perYear')} />
                  <KpiCard label={t('company.exportRevenues')} value={fmtEur(ecTotals.exp)} unit={t('results.unit.perYear')} />
                  <KpiCard label={t('company.netCosts')} value={fmtEur(ecTotals.net)} unit={t('results.unit.perYear')} />
                </div>
                <ChartPanel build={() => energyCostsOption(costs?.energy, ecSel)} height={200} label={`${t('results.chartTitle.energyCosts')} ${gcId} ${ecSel}`} />
              {:else if sub === 'aansluiting'}
                <h3 class="res__title">{t('company.res.connectionCosts')}</h3>
                <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={working}>
                  <KpiCard label={t('results.conn.physical')} value={fmtEur(costs?.connection?.physical_eurpyr)} unit={t('results.unit.perYear')} />
                  <KpiCard label={t('results.conn.fixedContract')} value={fmtEur(costs?.connection?.contract_eurpyr)} unit={t('results.unit.perYear')} />
                  <KpiCard label={t('results.conn.transport')} value={fmtEur(costs?.connection?.transport_eur)} unit={t('results.unit.perYear')} context={t('results.conn.transportContext')} />
                  <KpiCard label={t('results.conn.monthlyPeaks')} value={fmtEur(costs?.connection?.peak_eur)} unit={t('results.unit.perYear')} />
                  <KpiCard label={t('common.total')} value={fmtEur(costs?.connection?.total_eur)} unit={t('results.unit.perYear')} />
                </div>
                {#if fullYear}
                  <p class="mb-1 text-xs text-faint">{t('results.conn.monthlyCaption')}</p>
                  <ChartPanel build={() => connectionCostsOption(costs?.connection)} height={200} label={`${t('results.chartTitle.connectionCosts')} ${gcId}`} />
                {:else}
                  <p class="text-xs text-muted">{t('company.monthlyAfterYear')}</p>
                {/if}
              {:else if sub === 'capex'}
                <h3 class="res__title">CAPEX &amp; OPEX</h3>
                <label class="mb-2 flex flex-wrap items-center gap-2 text-xs text-text">
                  {t('company.selectedAsset')}
                  <select class="rounded-md border border-border bg-surface px-2 py-1 text-sm text-text"
                          data-testid="company-asset-select" value={assetSel}
                          onchange={(e) => (assetPick = (e.currentTarget as HTMLSelectElement).value)}>
                    <option value="Totaal">{t('common.total')}</option>
                    {#each assets as a, i (a.asset ?? i)}<option value={a.asset}>{assetName(a.asset ?? '')}</option>{/each}
                  </select>
                </label>
                <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={working}>
                  <KpiCard label={t('common.lifetime')} value={fmt1(capex.lifetime_yr)} unit={t('results.unit.year')} />
                  <KpiCard label="CAPEX" value={fmtEur(capex.capex_eurpyr)} unit={t('results.unit.perYear')} />
                  <KpiCard label="OPEX" value={fmtEur(capex.opex_eurpyr)} unit={t('results.unit.perYear')} />
                  <KpiCard label={t('company.capexTotal')} value={fmtEur(capex.capexTotal_eur)} context={t('company.overLifetime')} />
                  <KpiCard label={t('company.opexTotal')} value={fmtEur(capex.opexTotal_eur)} context={t('company.overLifetime')} />
                </div>
                <!-- Het origineel opent hier hetzelfde venster met 15 vinkjes ("Welke assets moeten meegenomen
                     worden in de totaal berekening?", chrome_GbaQkUBXQh.png). R2 heeft het gebouwd; de knop en
                     zijn plek in de klikketen blijven precies zoals ze waren. -->
                <button type="button" class="lux-btn lux-btn--sm lux-btn--secondary"
                        data-testid="company-capex-config" aria-expanded={capexConfigOpen}
                        onclick={() => (capexConfigOpen = !capexConfigOpen)}>
                  {t('results.capex.configure')}
                </button>
                {#if assets.length < capexServed.length}
                  <p class="mt-2 text-xs text-faint" data-testid="company-capex-filter-note">
                    {tf('company.capexFilterNote', {
                      on: assets.length,
                      total: capexServed.length,
                      off: capexServed.length - assets.length,
                      verb: t(assets.length === 1 ? 'results.capex.verbCounts' : 'results.capex.verbCountsPlural'),
                      verb2: t(capexServed.length - assets.length === 1 ? 'results.capex.verbStands' : 'results.capex.verbStandsPlural'),
                    })}
                  </p>
                {/if}
                <CapexConfigModal
                  open={capexConfigOpen}
                  assets={costs?.capexOpex?.assets}
                  included={capexIncluded}
                  scopeLabel={tf('company.capexScopeLabel', { id: gcId })}
                  idPrefix="capexcfg-portal"
                  onchange={(next) => (capexIncluded = next)}
                  onclose={() => (capexConfigOpen = false)} />
              {:else}
                <h3 class="res__title">{t('company.res.totalCosts')}</h3>
                <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={working}>
                  <KpiCard label={t('chart.totalCosts.energy')} value={fmtEur(costs?.total?.energy_eurpyr)} unit={t('results.unit.perYear')} />
                  <KpiCard label={t('common.gridConnectionCosts')} value={fmtEur(costs?.total?.connection_eurpyr)} unit={t('results.unit.perYear')} />
                  <KpiCard label="CAPEX & OPEX" value={fmtEur(costs?.total?.capexOpex_eurpyr)} unit={t('results.unit.perYear')} />
                  <KpiCard label={t('common.totalCosts')} value={fmtEur(costs?.total?.total_eurpyr)} unit={t('results.unit.perYear')} />
                </div>
                <ChartPanel build={() => totalCostsOption(costs?.total)} height={200} label={`${t('common.totalCosts')} ${gcId}`} />
              {/if}
            {:else}
              <!-- Duurzaamheid. De CO2-grafiek van het origineel (chrome_4gYB2QDa60.png) bestaat wél voor het
                   GEBIED, maar /scope levert per aansluiting geen co2-blok — dus optie B, op zijn plek. -->
              <h3 class="res__title">{t('company.res.co2')}</h3>
              <NotBuiltYet name={t('company.co2Name')} block />
              <p class="mt-2 text-xs text-faint">{tf('company.co2Note', { field: '/scope' })}</p>
            {/if}
          </div>
        </section>

        <!-- Paneel B — de vergelijking. In het origineel staat hier een tweede, volledig eigen resultatenset
             (chrome_Elv7YV692v.png: twee identieke tabsets naast elkaar). Deze app heeft één resultatenset per
             aansluiting, dus optie B: de tabset staat er, uitgezet, met de zin erin. -->
        <section class="portal__col" data-testid="company-result-panel-b">
          <CompanyResultTabs mode={COMPARE_MODE} sub={COMPARE_SUB} subs={SUBS.energy} disabled
                             prefix="company-b" panelId="company-panel-b"
                             onmode={() => {}} onsub={() => {}} />
          <div id="company-panel-b" class="portal__body-card lux-scroll">
            <NotBuiltYet name={t('company.compareName')} block />
            <p class="mt-3 text-xs leading-snug text-faint">{t('company.compareNote')}</p>
          </div>
        </section>
      </div>
    {/if}
  </div>
</div>

<style>
  /* ── THE PORTAL IS A SCREEN ────────────────────────────────────────────────────────────────────────────────
     In the original the bedrijvenportaal takes the whole window: left rail of sliders, and TWO result panels
     next to each other. Neither fits in the 440 px right rail this component used to live in, so from `lg` up
     it lifts out of that rail and covers the working canvas — starting at --lux-header-offset, so the app
     header AND the top strip (with its clock) stay visible above it, and closing again through the same
     "Terug naar hoofdscherm" button the original has.

     This is CSS only: App.svelte still renders <CompanyPanel> in the right rail and still owns when it exists
     (`rightView === 'company'`), so nothing about the click chain moved. Below `lg` the fixed layer is off and
     everything stacks in document order, exactly like the rest of the app.

     The petrol canvas is the original's own portal background (--lux-canvas-petrol, measured from
     chrome_UEpn2RBwXJ.png). Only --lux-canvas-petrol-ink is AA on it, so every word on this screen sits on a
     white card, never straight on the petrol. */
  .portal {
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-3);
    min-height: 0;
  }
  @media (min-width: 1024px) {
    .portal {
      position: fixed;
      inset: var(--lux-header-offset) var(--lux-zone-gap) var(--lux-zone-gap);
      z-index: 30;
      padding: var(--lux-space-3);
      border-radius: var(--lux-radius-lg);
      background: var(--lux-canvas-petrol);
      box-shadow: var(--lux-shadow-3);
      overflow: hidden;
    }
  }

  /* DE DUNNE BOVENBALK (variant Overlay, Auke's voorkeur). Ze draagt alleen nog wie dit is: het woord
     Bedrijfsportaal, de naam en het adres. De tabel, de aansluitingskeuze en de terugknop staan in de
     kaart "Geselecteerde aansluiting" links — daar horen ze bij. Zonder die drie is dit één regel hoog. */
  .portal__top {
    position: relative;
    display: flex;
    flex-wrap: wrap;
    align-items: baseline;
    justify-content: center;
    gap: var(--lux-space-1) var(--lux-space-3);
    flex: none;
    padding: var(--lux-space-1_5) var(--lux-space-3);
    border-radius: var(--lux-radius-md);
    background: var(--lux-surface);
    border: 1px solid var(--lux-border);
    text-align: center;
  }
  .portal__busy { font-size: var(--lux-text-xs); font-weight: 700; color: var(--lux-accent); }
  .cap__table { border-collapse: collapse; font-size: var(--lux-text-xs); width: 100%; }
  .cap__table th, .cap__table td {
    padding: 2px var(--lux-space-2);
    text-align: left;
    border-bottom: 1px solid var(--lux-border);
  }
  .cap__table thead th {
    font-weight: 700;
    color: var(--lux-text-muted);
    background: var(--lux-surface-2);
    white-space: nowrap;
  }
  .cap__table tbody th { font-weight: 400; color: var(--lux-text); }
  .cap__num { font-variant-numeric: tabular-nums; text-align: right; white-space: nowrap; }
  .cap__coverage { margin-top: var(--lux-space-1_5); font-size: var(--lux-text-xs); color: var(--lux-text-faint); }

  .who__kicker { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  /* The blocky display face is the original's own heading font for the company name (HolonBLOCK2CAPS is a
     caps-only face, hence the uppercase). A connection WITHOUT a real owner name shows its address here, and
     an address full of lowercase and digits reads badly in a caps face — so that case uses the body font. */
  .who__name {
    margin: 0;
    font-family: var(--lux-font-display);
    font-size: var(--lux-text-lg);
    line-height: 1.15;
    text-transform: uppercase;
    word-break: break-word;
  }
  .who__name--plain {
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-base);
    font-weight: 600;
    text-transform: none;
  }
  .who__addr { font-size: var(--lux-text-xs); color: var(--lux-text-muted); word-break: break-word; }

  /* ── EEN INKLAPBARE KAART ───────────────────────────────────────────────────────────────────────────────
     Kop = knop. De hele regel is het doel, niet het chevron van 13 px, en `aria-expanded` draagt de stand
     voor wie het scherm niet ziet. Het chevron draait van > naar v; dat is een beweging en geen wissel, dus
     hij leest ook als je hem niet aan ziet komen. */
  /* `flex: none` is load-bearing, not tidiness. The rail is a flex COLUMN, and a flex item with
     `overflow: hidden` loses its automatic minimum size — so in an overflowing rail these cards would
     shrink to their borders while the two that have no `overflow` keep their height. The overflow is what
     clips the header's hover fill at the rounded corners, so the answer is to refuse the shrink. */
  .fold { padding: 0; overflow: hidden; flex: none; }
  .fold__head {
    display: flex;
    align-items: center;
    gap: var(--lux-space-2);
    width: 100%;
    padding: var(--lux-space-2) var(--lux-space-3);
    background: none;
    border: 0;
    text-align: left;
    cursor: pointer;
    color: inherit;
  }
  .fold__head:hover { background: var(--lux-surface-2); }
  .fold__head:focus-visible { outline: 2px solid var(--lux-focus); outline-offset: -3px; }
  .fold__chev { display: inline-flex; flex: none; color: var(--lux-text-muted); transition: transform var(--lux-transition); }
  .fold__chev.is-open { transform: rotate(90deg); }
  .fold__name {
    min-width: 0;
    font-family: var(--lux-font-display);
    font-size: var(--lux-text-lg);
    line-height: 1.1;
    text-transform: uppercase;
    color: var(--lux-text);
  }
  /* Koppen die geen stapelnaam zijn (de aansluiting, het scenario) blijven in de bodyfont: de blokletter is
     voor de vier stapels van het origineel. */
  .fold__head--plain .fold__name {
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-sm);
    font-weight: 700;
    letter-spacing: 0.04em;
    color: var(--lux-text-muted);
  }
  .fold__body { padding: 0 var(--lux-space-3) var(--lux-space-3); }
  .fold__lbl {
    display: block;
    margin-bottom: var(--lux-space-1);
    font-size: var(--lux-text-xs);
    font-weight: 700;
    letter-spacing: 0.04em;
    text-transform: uppercase;
    color: var(--lux-text-muted);
  }

  /* Het scherm: links de rail, rechts de twee panelen. Onder lg stapelt alles. */
  .portal__body { display: flex; flex-direction: column; gap: var(--lux-space-3); min-height: 0; }
  .portal__results { display: flex; flex-direction: column; gap: var(--lux-space-3); min-height: 0; }
  .portal__rail { display: flex; flex-direction: column; gap: var(--lux-space-3); min-height: 0; }
  .portal__col { display: flex; flex-direction: column; min-height: 0; }
  .portal__wide { padding: var(--lux-space-4); }

  @media (min-width: 1024px) {
    .portal__body {
      display: grid;
      grid-template-columns: var(--lux-rail-left-w) minmax(0, 1fr);
      gap: var(--lux-space-3);
      flex: 1 1 auto;
    }
    .portal__rail { overflow-y: auto; padding-right: var(--lux-space-1); }
    .portal__results {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: var(--lux-space-3);
    }
    .portal__wide { grid-column: 1 / -1; }
  }

  /* Eén schuifstapel = één witte kaart met een kop die een icoon én een woord draagt (nooit kleur alleen). */
  .stack { padding: var(--lux-space-3); }
  .stack__title {
    display: flex;
    align-items: center;
    gap: var(--lux-space-2);
    margin-bottom: var(--lux-space-2);
    font-family: var(--lux-font-display);
    font-size: var(--lux-text-lg);
    line-height: 1.1;
    text-transform: uppercase;
    color: var(--lux-text);
  }
  /* Koppen die geen stapelnaam zijn (scenario, aansluitingskeuze, rijtijden, overige) blijven in de bodyfont:
     de blokletter is voor de drie stapels van het origineel. */
  .stack__title--plain {
    display: block;
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-sm);
    font-weight: 700;
    letter-spacing: 0.04em;
    text-transform: uppercase;
    color: var(--lux-text-muted);
  }
  .stack__icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 26px;
    height: 26px;
    border-radius: var(--lux-radius-full);
    background: var(--lux-surface-2);
    border: 1px solid var(--lux-border);
    color: var(--lux-text);
    flex: none;
  }

  /* Auto's / Busjes / Trucks: een blok binnen de Transport-stapel, met zijn eigen rijtijden-knop. */
  .veh { margin-top: var(--lux-space-4); padding-top: var(--lux-space-2); border-top: 1px solid var(--lux-border); }
  .veh__head { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: var(--lux-space-2); }
  .veh__title {
    font-family: var(--lux-font-display);
    font-size: var(--lux-text-base);
    text-transform: uppercase;
    line-height: 1.1;
  }

  /* Het paneelvlak onder een tabset: het witte blad waar de gekozen grafiek op staat. */
  .portal__body-card {
    flex: 1 1 auto;
    min-height: 0;
    overflow-y: auto;
    padding: var(--lux-space-4);
    background: var(--lux-surface);
    border: 1px solid var(--lux-border);
    border-top: 0;
    /* House corner shape (A-35). Written out because a 4-value token cannot nest in a shorthand
       (see lux-tokens.css). 14px = --lux-radius-lg. Shape is UNCHANGED, on purpose: this card hangs
       under the tab band, so its top corners were already square and there is no free top-right
       corner to take away. */
    border-radius: 0 0 14px 14px;
    box-shadow: var(--lux-shadow-1);
  }
  .res__title {
    margin-bottom: var(--lux-space-2);
    font-family: var(--lux-font-display);
    font-size: var(--lux-text-lg);
    line-height: 1.1;
    text-transform: uppercase;
  }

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
    /* House corner shape (A-35). These are real clickable buttons (24x7 hour grid), so they follow
       the rule; at a 2px radius on a 14px cell the notch is near-invisible, which is the intent. */
    border-radius: 2px 0 2px 2px;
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
