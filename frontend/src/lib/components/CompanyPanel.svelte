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
  import Skeleton from './Skeleton.svelte'
  import Slider from './Slider.svelte'
  import Checkbox from './Checkbox.svelte'
  import CompanyResultTabs from './CompanyResultTabs.svelte'
  import SegmentedControl from './SegmentedControl.svelte'
  import CapexConfigModal from './CapexConfigModal.svelte'
  import NotBuiltYet from './NotBuiltYet.svelte'
  import WeekHeatmap from './WeekHeatmap.svelte'
  import { defaultIncludedAssets, filterCapexOpex, servedAssetKeys } from '../capexAssets'
  import { getCompany, postCompany, getScope } from '../api.js'
  import { t, tf, modeName, type LabelKey } from '../i18n/labels'
  import { langState } from '../i18n/lang.svelte'
  import { HEAT_SCALES, type HeatScaleId } from '../netloadHeatmap.js'
  import { rovingTabs } from '../tablist.js'
  import { weekOption, sankeyOption, netLoadOption, connectionCostsOption, totalCostsOption,
    energyCostsOption, energyCostsTotals, capexOpexKpis, ecName, assetName,
    co2MonthlyOption, co2PieOption, co2TotalKg,
    type NetLoadMode, type NetLoadData, type WeekSlice, type SankeyData, type CostsData,
    type Co2Data } from '../charts.js'
  import { fmtMWh, fmt1, fmt2f, fmtEur } from '../format.js'
  import { allControls, type CompanyDoc, type CompanyControl } from '../company'
  import { sameValue } from '../queue'
  import type { ResultsMode } from '../results'

  let { dataset, gcId, payload, busy = false, areaStale = false,
        onback, onpick, onrunstart, onresults, onrunend }: {
    dataset: string
    gcId: string
    /** the bulk results payload — used only as a re-fetch trigger (its identity changes per recompute) */
    payload: unknown
    busy?: boolean
    /** A-47: the AREA block this screen borrows from that payload is from the previous run — something is
        queued in the left rail and has not been computed. This screen's OWN per-company queue is a separate
        story and is not touched by it; only the area figures below carry the mark and the grey. */
    areaStale?: boolean
    onback: () => void
    /** switch to another connection of the same owner (cb_selectGC) */
    onpick?: (id: string) => void
    // ── A-47 defect 3: THIS SCREEN'S RUN UNDER THE APP'S RUN TOKEN ─────────────────────────────────────
    // Taken before the POST, handed back with the answer. If the number has moved on in the meantime — a
    // newer run, or a dataset switch that unmounted this panel — App drops the payload instead of landing
    // the old project's numbers on the new project's screen.
    /** take the app's run token; the app also goes busy for the duration */
    onrunstart?: () => number
    /** hand a fresh whole-model payload back up after a company edit recomputed the year */
    onresults?: (results: unknown, token?: number) => void
    /** release the app's busy flag, if this run still owns the screen */
    onrunend?: (token: number) => void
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
  // ── PANEL B: the state this connection was in when the screen opened ───────────────────────────────────────
  // There is no per-connection baseline anywhere in the app — App.svelte's `baseline` is the AREA kpis block and
  // goes to the area results panel only, and the scenario slots store slider positions, not results. So the
  // comparison is built here: the FIRST /scope answer for a connection is kept aside and never overwritten
  // while that connection is on screen. Running the year updates `detail`; `baseline` keeps the opening state,
  // so the two columns are a real before/after. Picking another connection starts its own baseline.
  let baseline = $state<GcDetail | null>(null)
  let err = $state<string | null>(null)
  let rejected = $state<string | null>(null)   // the engine refused a value (e.g. contract > physical)
  /** first sight of this connection — nothing to show yet, so placeholders are honest */
  let loading = $state(false)
  /** re-reading a connection that is already on screen — the screen STAYS, it does not go back to placeholders */
  let refreshing = $state(false)
  let posting = $state(false)
  let showSources = $state(false)
  /** control id -> knob position while the user drags (the server is the truth after each run) */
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
    readonly icon: 'flame' | 'bolt' | 'car'
    readonly ids: readonly string[]
    readonly vehicles?: readonly VehicleBlock[]
  }
  const STACKS: readonly RailStack[] = [
    { id: 'warmte', labelKey: 'company.stack.heat', icon: 'flame',
      ids: ['sl_heatDemandCompanyReduction', 'rb_heatingTypePrivateUI'] },
    { id: 'elektriciteit', labelKey: 'company.stack.electricity', icon: 'bolt',
      ids: ['sl_electricityDemandCompanyReduction', 'sl_GCCapacityCompany', 'sl_GCCapacityCompany_Feedin',
        'sl_batteryCompany', 'sl_rooftopPVCompany', 'cb_curtailmentCompany'] },
    { id: 'transport', labelKey: 'company.stack.transport', icon: 'car',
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

  /** which connection is on screen — a plain let, so reading it cannot make this effect its own trigger */
  let loadedKey = ''
  // The payload OUR OWN run produced: seeing it come back down is not news and must not start a re-read.
  // It is read back OUT of the prop after handing it up, not kept from the response — `$state` in the parent
  // wraps a plain object in a proxy, so the object we sent and the one that arrives here are never the same
  // reference. Reading the prop gives us the very reference the effect will be handed.
  let ownPayload: unknown = null

  // A CHANGED PAYLOAD RE-READS, IT DOES NOT BLANK. Measured 27 Jul: moving one slider used to cost a POST
  // (11,2 s), then three more requests, then a full teardown of the screen to its placeholders for 125 ms —
  // right at the end of the wait, which is the blink Auke reported. Two things cause that and both are dealt
  // with here: the run's own result came back down as a new `payload` and re-triggered this effect (so the
  // screen re-fetched what it had just been handed), and every trigger began by throwing `doc` and `detail`
  // away. Now the screen is only emptied when the CONNECTION changes; a re-read of the same connection keeps
  // everything on screen and only dims it.
  $effect(() => {
    const ds = dataset
    const id = gcId
    const p = payload // still a dependency: another screen's recompute must land here too
    const key = JSON.stringify([ds, id])
    const sameConnection = key === loadedKey
    if (sameConnection && p === ownPayload) return
    loadedKey = key
    if (!sameConnection) {
      // Another connection = another before/after: the old snapshot is thrown away with the rest.
      doc = null; detail = null; baseline = null; err = null; rejected = null
      pending = {}; pendingTrip = null
      loading = true; refreshing = false
    } else {
      refreshing = true
    }
    if (!ds || !id) { loading = false; refreshing = false; return }
    const my = ++seq
    Promise.all([getCompany(ds, id), getScope(ds, 'gc', id)])
      .then(([c, s]: [CompanyDoc, GcDetail]) => {
        if (my !== seq) return
        doc = c; detail = s; syncValues(c)
        // The FIRST answer for this connection is the baseline; every later read leaves it alone.
        baseline ??= s
      })
      .catch((e: unknown) => { if (my === seq) err = e instanceof Error ? e.message : String(e) })
      .finally(() => { if (my === seq) { loading = false; refreshing = false } })
  })

  // ── MOVING A CONTROL NEVER RUNS THE YEAR (Auke, 27 Jul) ────────────────────────────────────────────────────
  // What this screen used to do: 260 ms after you let go of any control it sent the change and the engine
  // recomputed the whole year — measured at 11,2 s a time, so setting three things in a row was three runs,
  // two of them thrown away, and the screen blinked at the end of each. The original AnyLogic screen never
  // worked that way; that is exactly what its "Simuleer jaar voor KPI's" button is FOR.
  //
  // So a change is now COLLECTED, not sent. `pending` is the queue, and it is the one thing that decides
  // whether the numbers on screen still belong to what the controls say. The run button empties it in ONE
  // batch — which is the shape the server already expects: it applies a batch in its own fixed order, scenario
  // preset first so a slider sent alongside it wins (CompanyCatalog's apply loop). One press = one run,
  // however many things you moved.
  //
  // The trip configurator's Confirm and Reset queue too, in their own slot, for the same reason: they are
  // settings, and settings do not get to start an 11-second run behind your back.
  let pending = $state<Record<string, number>>({})
  let pendingTrip = $state<Record<string, unknown> | null>(null)

  // ── A-47 defect 4: A QUEUE IS A DIFFERENCE, NOT A HISTORY ──────────────────────────────────────────────
  // This used to be `Object.keys(pending)` — key PRESENCE, never a comparison. So a control moved and moved
  // back still carried its `gewijzigd` tag, still held the band up, still greyed the outputs, and still
  // offered an ~11 s recompute of numbers already on the screen. The area queue in App.svelte was fixed for
  // exactly this; the same shape now stands here, off the same `sameValue`.
  //
  // The tolerance matters: the baseline is the SERVER's number, and the engine's numbers carry float drift
  // — `sl_rooftopPVCompany` comes back as 76.99999999999999 for a slider whose notch is 1, so `===` would
  // never match and the tag would never clear. Half a notch: anything the reader can set is a whole notch.
  /** Where the controls stood at the last run — `doc` is re-read from the engine after every one. */
  const docValues = $derived.by(() => {
    const v: Record<string, number> = {}
    for (const c of allControls(doc)) if (c.served && typeof c.value === 'number') v[c.id] = c.value
    return v
  })
  /** One notch of each control, out of the same document. */
  const controlSteps = $derived.by(() => {
    const m: Record<string, number> = {}
    for (const c of allControls(doc)) m[c.id] = Number(c.step) || 0
    return m
  })
  const pendingIds = $derived(Object.keys(pending)
    .filter((id) => !sameValue(pending[id], docValues[id], controlSteps[id])))
  /** The same answer for one control — what puts the `gewijzigd` tag beside it, and what the run sends. */
  const pendingSet = $derived(new Set(pendingIds))
  /** the numbers on screen belong to the previous run, and the controls no longer agree with them */
  const stale = $derived(pendingIds.length > 0 || pendingTrip != null)
  const pendingCount = $derived(pendingIds.length + (pendingTrip ? 1 : 0))
  /** The outputs are greyed whenever they may not match the controls: queued changes, our own run, or a
      re-read triggered by another screen. Only the first two put the band up — a re-read is not the user's
      doing and there is nothing for them to press. */
  const dimmed = $derived(stale || posting || refreshing)

  function onControlInput(id: string, value: number) {
    values = { ...values, [id]: value }
    pending = { ...pending, [id]: value }
  }

  /** Undo the queue: put every control back where the last run left it. */
  function discardPending() {
    pending = {}
    pendingTrip = null
    syncValues(doc)
  }

  /**
   * G5-B3 — gr_simulateYearToCalculateKPIs. The ONE thing on this screen that recomputes the year: it applies
   * everything queued and re-reads this connection. The screen is never emptied while it runs — `posting`
   * dims it and says so, because a blank screen tells you less than an out-of-date one that admits it.
   */
  async function simulateYear() {
    // Exactly what carries a `gewijzigd` tag is exactly what is sent: a control moved and moved back is not
    // in `pendingIds` and has nothing to apply.
    const batch: Record<string, number> = {}
    for (const id of pendingIds) batch[id] = pending[id]
    const trip = pendingTrip
    // A-47 defect 3: the app's run token, taken before the request and handed back with the answer.
    const token = onrunstart?.()
    // …and this panel's OWN screen, which the token does not cover: picking another connection of the same
    // owner keeps the panel mounted, so an answer for the previous connection could still land on it.
    const ranFor = JSON.stringify([dataset, gcId])
    const stillMine = () => JSON.stringify([dataset, gcId]) === ranFor
    posting = true
    rejected = null
    try {
      const res = await postCompany(dataset, gcId, batch, trip)
      // The token travels with the payload: App drops it if a newer run or a dataset switch owns the screen.
      onresults?.(res, token)
      if (!stillMine()) return
      // The response IS the fresh whole-model payload plus the re-read company block, so one round trip
      // updates this panel and the area panels together. Remembering it stops the effect above from
      // re-fetching what we are holding right here.
      const c = (res as { company?: CompanyDoc }).company
      if (c) { doc = c; syncValues(c) }
      pending = {}; pendingTrip = null
      const applied = (res as { appliedTripConfig?: { vehiclesChanged?: number } }).appliedTripConfig
      if (trip && applied) {
        tripMsg = trip.reset
          ? tf('company.trip.reset', { n: applied.vehiclesChanged ?? 0 })
          : tf('company.trip.applied', { n: applied.vehiclesChanged ?? 0 })
      }
      ownPayload = payload
      const s = await getScope(dataset, 'gc', gcId)
      if (stillMine()) detail = s
    } catch (e: unknown) {
      if (!stillMine()) return
      // A 400 here is the server refusing an impossible value (all-or-nothing, nothing was applied), so the
      // queue is KEPT — the values are still yours to correct, not silently dropped.
      rejected = e instanceof Error ? e.message : String(e)
      try { const c = await getCompany(dataset, gcId); doc = c } catch { /* keep what we have */ }
    } finally {
      posting = false
      if (token !== undefined) onrunend?.(token)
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

  /** Queued like every other setting on this screen — Confirm files the week, the run button computes it. */
  function confirmTrips() {
    if (!tripOpen) return
    // Back to OL_Days order for the engine.
    const matrix = Array.from({ length: 7 }, () => Array.from({ length: 24 }, () => false))
    for (let row = 0; row < 7; row++) {
      for (let h = 0; h < 24; h++) {
        if (tripDays.includes(DAY_NAMES[row])) matrix[DAY_INDEX[row]][h] = tripGrid[row][h]
      }
    }
    pendingTrip = {
      vehicleType: tripOpen, matrix, weeklyTravelDistance_km: tripKm,
      dailyDistinction: tripDaily, activeDays: tripDays,
    }
    tripMsg = t('company.trip.queued')
  }

  function resetTrips() {
    pendingTrip = { reset: true }
    tripMsg = t('company.trip.resetQueued')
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
  /** A-47 — the AREA figures this screen borrows (the CO2 block of the whole-model payload) may be out of
      date for a reason that has nothing to do with this screen: a queue standing in the left rail. They get
      the same word and the same grey as every other output. */
  const areaWorking = $derived(working || areaStale)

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

  // --- Local bilingual strings, pending promotion into lib/i18n/labels.ts --------------------------------------
  // These belong in the shared string table like every other text; they live here because that table is edited
  // by a separate step. `tl()` mirrors `t()` exactly: nl / en columns, and the `key` switch position returns the
  // row name, so a key-mode screenshot still announces which row a caption is.
  const LOCAL_TEXT = {
    'company.heat.summerCaption': {
      nl: 'Zomerweek van deze aansluiting — 7 dagen x 24 uur',
      en: 'Summer week of this grid connection — 7 days x 24 hours',
    },
    'company.heat.winterCaption': {
      nl: 'Winterweek van deze aansluiting — 7 dagen x 24 uur',
      en: 'Winter week of this grid connection — 7 days x 24 hours',
    },
    'company.heat.intro': {
      nl: 'Twee weken van deze aansluiting, elk 672 kwartieren in tijdsvolgorde uit de engine. De jaarplaat van 12 maanden bestaat alleen voor het hele gebied: per aansluiting levert de engine over het jaar een aflopend gesorteerde duurkromme, en daar zijn maand en uur niet uit terug te halen.',
      en: 'Two weeks of this grid connection, each 672 quarter-hours in time order from the engine. The 12-month plate exists for the whole area only: per connection the engine serves a descending load-duration curve over the year, from which month and hour cannot be recovered.',
    },
    'company.heat.scaleLabel': {
      nl: 'Schaal (geldt voor beide weken)',
      en: 'Scale (applies to both weeks)',
    },
    'company.co2.areaHeading': {
      nl: 'CO2-uitstoot van het HELE GEBIED (niet van deze aansluiting)',
      en: 'CO2 emissions of the WHOLE AREA (not of this grid connection)',
    },
    'company.co2.areaNote': {
      nl: 'De engine rekent CO2 alleen voor het hele gebied door; per aansluiting levert {field} geen co2-blok en de emissiefactoren verlaten de engine niet. De twee grafieken hierboven zijn dus gebiedscijfers. Wat hieronder staat is wél van deze aansluiting.',
      en: 'The engine computes CO2 for the whole area only; per connection {field} carries no co2 block, and the emission factors never leave the engine. The two charts above are therefore area figures. What is below IS this connection.',
    },
    'company.co2.areaMissing': {
      nl: 'Deze payload bevat geen co2-blok, dus er staat geen gebiedsgrafiek. Wat hieronder staat is van deze aansluiting.',
      en: 'This payload carries no co2 block, so no area chart is drawn. What is below is this connection.',
    },
    'company.co2.ownShare': {
      nl: 'Energie van DEZE aansluiting',
      en: 'Energy of THIS grid connection',
    },
    'company.co2.monthlyCaption': {
      nl: 'CO2-uitstoot per maand, alle energiedragers van het gebied samen.',
      en: 'CO2 emissions per month, all energy carriers of the area together.',
    },
    'company.co2.pieCaption': {
      nl: 'Verdeling over de energiedragers van het gebied.',
      en: 'Split across the energy carriers of the area.',
    },
    'company.compare.aTitle': {
      nl: 'A — de huidige stand',
      en: 'A — the current state',
    },
    'company.compare.bTitle': {
      nl: 'B — de stand bij het openen van dit scherm',
      en: 'B — the state when this screen opened',
    },
    'company.compare.bCaption': {
      nl: 'De eerste doorrekening van deze aansluiting, bewaard toen het scherm openging. Verandert niet meer zolang deze aansluiting op het scherm staat, dus paneel A en B zijn een echte voor/na. Voordat je iets doorrekent zijn ze gelijk — dat is geen fout maar de waarheid.',
      en: 'The first computation of this grid connection, kept aside when the screen opened. It does not change while this connection is on screen, so panels A and B are a real before/after. Before you recompute anything they are identical — that is not a fault, it is the truth.',
    },
    'company.compare.bWaiting': {
      nl: 'Nog geen doorrekening bewaard — zodra deze aansluiting is ingelezen staat hier de beginstand.',
      en: 'No computation kept yet — as soon as this connection is read in, the opening state appears here.',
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
  /** The whole-model results payload, narrowed to the two blocks this screen reads out of it. */
  interface AreaPayload {
    co2?: Co2Data | null
    timeParameters?: { steps?: number; timeStep_h?: number } | null
  }
  const area = $derived<AreaPayload | null>((payload as AreaPayload | null) ?? null)
  /** The monthly connection-cost bars only mean something over a full simulated year (same guard as ScopePanel). */
  const fullYear = $derived.by(() => {
    const tp = area?.timeParameters
    return (tp?.steps ?? 0) * (tp?.timeStep_h ?? 0) >= 8760
  })
  /** The quarter-hour resolution both week plates count with; 0,25 h when the payload does not say. */
  const timeStep_h = $derived(area?.timeParameters?.timeStep_h ?? 0.25)

  // ── DUURZAAMHEID: the CO2 block is an AREA number, and the panel says so in its own heading ────────────────
  // Measured 28 Jul on the live engine (`/scope?type=gc&id=1122`, dataset businesspark): the per-connection
  // payload carries id, kpis, sankey, summerWeek, winterWeek, netLoad, costs and assetFlows — and no `co2` key.
  // The engine emits CO2 at model scope only (RapidRunSerializer r.113), and the emission factors never leave
  // it, so a per-connection CO2 figure cannot be computed from anything this app holds. What IS shown here is
  // the AREA block from the bulk payload, titled as the area, next to this connection's own energy totals.
  const areaCo2 = $derived<Co2Data | null>(area?.co2 ?? null)
  const areaCo2Carriers = $derived((areaCo2?.carriers ?? [])
    .map((c) => c.carrier ?? '').filter((c): c is string => !!c))
  const areaCo2Ton = $derived(co2TotalKg(areaCo2, 'Totaal') / 1000)

  // The heatmap behind "Bekijk heatmap" and the CAPEX/OPEX asset dialog behind its configure button both open
  // in place in the click chain, exactly where the original puts them.
  let heatmapOpen = $state(false)
  let capexConfigOpen = $state(false)
  /** One scale for BOTH week plates, so summer and winter are read against the same 100 %. */
  let heatScale = $state<HeatScaleId>('max')

  /**
   * Which energy view panel B mirrors. Panel B is a MIRROR, not a second navigator: its own tab set stays
   * disabled and it follows panel A wherever the snapshot can answer the same question — the four energy
   * sub-views. On the Financieel and Duurzaamheid tabs of panel A there is nothing per-connection to compare,
   * so B falls back to the profiles it opens on.
   */
  const bSub = $derived(mode === 'energy' ? sub : 'profielen')
</script>

{#snippet changedTag(id: string)}
  <!-- Which controls are waiting for the next run — the word, not a colour, so it reads in greyscale too. -->
  {#if pendingSet.has(id)}
    <span class="chg" data-testid="company-changed-tag" data-control={id}>{t('company.stale.changed')}</span>
  {/if}
{/snippet}

{#snippet controlRow(c: CompanyControl, label: string)}
  {#if c.kind === 'slider'}
    <div class:is-changed={pendingSet.has(c.id)}>
      <Slider def={{ id: c.id, label, unit: c.unit ?? '', min: c.min ?? 0, max: c.max ?? 1, step: c.step ?? 1 }}
              value={values[c.id] ?? c.value ?? 0}
              oninput={onControlInput} />
      {@render changedTag(c.id)}
      {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{c.id} → {c.source}</p>{/if}
    </div>
  {:else if c.kind === 'radio'}
    <!-- G5-B3: a LIVE radio. An option the engine cannot build is disabled INSIDE the live control,
         with its reason spelled out underneath — the control works, that one choice does not. Never
         colour alone: the refused option carries a lock glyph and the reason as text. -->
    <div>
      <div class="text-xs font-semibold text-text">{label}{@render changedTag(c.id)}</div>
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
      {@render changedTag(c.id)}
      {#if c.boundsSource}
        <p class="mt-0.5 text-xs text-faint">bereik: {c.boundsSource}</p>
      {/if}
      {#if showSources}<p class="mt-0.5 font-mono text-xs text-faint">{c.id} → {c.source}</p>{/if}
    </div>
  {/if}
{/snippet}

{#snippet stackIcon(kind: 'flame' | 'bolt' | 'car')}
  <span class="stack__icon" aria-hidden="true">
    {#if kind === 'flame'}
      <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><path d="M12 2c1 4-3 5-3 9a3 3 0 0 0 6 0c0-1-.5-2-.5-2 2 1 3.5 3 3.5 5a6 6 0 0 1-12 0c0-5 6-6 6-12z"/></svg>
    {:else if kind === 'bolt'}
      <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><path d="M13 2 3 14h7l-1 8 10-12h-7z"/></svg>
    {:else}
      <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><path d="M5 16v2M19 16v2M3 13l2-5a2 2 0 0 1 2-1h10a2 2 0 0 1 2 1l2 5v3H3z"/><circle cx="7.5" cy="13.5" r="1"/><circle cx="16.5" cy="13.5" r="1"/></svg>
    {/if}
  </span>
{/snippet}

<div class="portal" data-testid="company-panel">
  <!-- ── De kop van het origineel: capaciteitstabel · bedrijfsnaam+adres · Terug naar hoofdscherm ──────────── -->
  <header class="portal__top">
    <section class="lux-panel cap" aria-label={t('company.cap.aria')}>
      <table class="cap__table">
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
      {#if doc}
        <p class="cap__coverage" data-testid="company-coverage">
          {tf('company.coverage', { live: doc.coverage.live, total: doc.coverage.total, blocked: doc.coverage.blocked })}
        </p>
      {/if}
    </section>

    <section class="lux-panel who">
      <p class="who__kicker">{t('company.title')}</p>
      <!-- t_companyName = p_companyName = GC.p_ownerID (UI_company:1338). Voor de BAG-afgeleide bedrijven IS
           die eigenaar-id gelijk aan de aansluitings-id; die twee keer tonen is ruis, dus dan staat het adres
           boven. De twaalf enquête-bedrijven hebben wel een echte naam ("Demo bedrijf A") en tonen die. -->
      <h2 class="who__name" class:who__name--plain={!hasOwnName} data-testid="company-owner">
        {hasOwnName ? doc?.owner : (doc?.address ?? gcId)}
      </h2>
      <p class="who__addr" data-testid="company-address">
        {doc?.address ?? '—'} <span class="text-faint">· {gcId}</span>
      </p>
    </section>

    <div class="portal__back">
      {#if working}<span class="text-xs font-semibold text-accent">{t('company.recomputing')}</span>{/if}
      <button type="button" onclick={onback} class="lux-btn lux-btn--secondary" data-testid="company-back">
        <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M19 12H5M12 19l-7-7 7-7"/></svg>
        {t('company.back')}
      </button>
    </div>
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

  <!-- ── De "nog niet doorgerekend"-band ───────────────────────────────────────────────────────────────────────
       Auke, 27 juli: veranderen mag nooit vanzelf een jaar herrekenen; hooguit worden de uitkomsten grijs "ten
       teken van het feit dat het jaar eerst herrekend moet worden voor ze kloppen". Dit IS dat teken, en het
       staat er in woorden bij — het grijs alleen zou kleur betekenis laten dragen, en dat doet deze app nooit.
       De knop erin is dezelfde als in de linkerkolom: er is precies één ding dat rekent. -->
  {#if stale || posting}
    <div class="run" class:run--busy={posting} role="status" data-testid="company-stale-banner">
      <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2"
           stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" class="run__mark">
        <circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" />
      </svg>
      <div class="run__words">
        {#if posting}
          <p class="run__title">{t('company.stale.running')}</p>
        {:else}
          <p class="run__title">{t('company.stale.title')}</p>
          <p class="run__body" data-testid="company-stale-count">{tf('company.stale.body', { n: pendingCount })}</p>
        {/if}
      </div>
      <div class="run__acts">
        <button type="button" class="lux-btn lux-btn--sm lux-btn--primary" data-testid="company-run"
                disabled={posting} onclick={simulateYear}>
          {simulateCtl?.served ? simulateCtl.label : t('company.stale.run')}
        </button>
        {#if !posting}
          <button type="button" class="lux-btn lux-btn--sm lux-btn--ghost" data-testid="company-discard"
                  onclick={discardPending}>{t('company.stale.discard')}</button>
        {/if}
      </div>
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
      <!-- ── LINKS: scenario, de aansluitingskeuze, en de drie schuifstapels in de volgorde van het origineel ── -->
      <aside class="portal__rail lux-scroll">
        {#if scenarioCtl}
          <section class="lux-panel stack" data-testid="company-scenario">
            <h3 class="stack__title stack__title--plain">{t('company.selectScenario')}</h3>
            {@render controlRow(scenarioCtl, scenarioCtl.label)}
            {#if scenarioCtl.scenarioTracked === false}
              <p class="mt-1 text-xs text-faint">{t('company.customScenarioNote')}</p>
            {/if}
          </section>
        {/if}

        <!-- cb_selectGC: de andere aansluitingen van dezelfde eigenaar, in de volgorde en schrijfwijze van de
             bron. ALTIJD getoond, ook met één optie: gemeten op 2026-07-25 heeft in het bedrijventerrein ELKE
             van de 221 bedrijfsaansluitingen precies één aansluiting per eigenaar, dus deze keuzelijst is wél
             bedraad maar wordt door deze dataset nooit verder gevuld. Verbergen zou dat gat onzichtbaar maken. -->
        <section class="lux-panel stack">
          <label class="stack__title stack__title--plain" for="company-gc-select">{t('company.selectConnection')}</label>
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
        </section>

        <!-- WARMTE → ELEKTRICITEIT → TRANSPORT, de volgorde van het origineel. Elke kop draagt een icoon én
             het woord — nooit kleur alleen. -->
        {#each STACKS as st (st.id)}
          {@const rows = pick(st.ids)}
          {#if rows.length || (st.vehicles ?? []).some((v) => pick(v.ids).length)}
            <section class="lux-panel stack" data-testid="company-stack" data-stack={st.id}>
              <h3 class="stack__title">{@render stackIcon(st.icon)}{t(st.labelKey)}</h3>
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
      <!-- `is-stale` dimt de uitkomsten zodra de instellingen niet meer bij de laatste berekening horen. Het
           grijs is het tweede signaal; het eerste zijn de woorden in de band hierboven en het label in de
           tabkop, want kleur mag hier nooit alleen de betekenis dragen. -->
      <div class="portal__results" class:is-stale={dimmed}>
        <!-- Paneel A — de echte resultaten van DEZE aansluiting: dezelfde /scope-payload en dezelfde
             grafiekbouwers als het kaartklik-detailpaneel, dus geen tweede grafiekimplementatie. -->
        <section class="portal__col" data-testid="company-result-panel-a" data-stale={dimmed}>
          <p class="mb-1 text-xs font-semibold text-text" data-testid="company-panel-a-title">
            {tl('company.compare.aTitle')}
          </p>
          <CompanyResultTabs {mode} {sub} subs={SUBS[mode]} prefix="company-a" panelId="company-panel-a"
                             onmode={pickMode} onsub={(s) => (sub = s)} />
          {#if dimmed}
            <p class="stale-tag" data-testid="company-stale-tag">{t('company.stale.tag')}</p>
          {/if}
          <div id="company-panel-a" class="portal__body-card lux-scroll" role="tabpanel" aria-busy={dimmed}
               aria-labelledby={`company-a-sub-${sub}`} tabindex="0">
            {#if detail && !detail.kpis}
              <p class="text-sm text-text">{t('company.inactive')}</p>
            {:else if !detail}
              <Skeleton h="11rem" w="100%" />
            {:else if mode === 'energy'}
              {#if sub === 'profielen'}
                <h3 class="res__title">{t('company.res.profiles')}</h3>
                <!-- SUMMER ABOVE WINTER, each over this panel's whole width — one column, never two.
                     Side by side they were 150 px tall and 355 px wide: this card's interior computes to 722 px
                     at a 1920 px window (1920 - 24 window inset - 24 portal padding - 336 rail - 12 gap = 1524
                     for both result panels, halved and minus 12 gap = 756 per panel, minus 2 x 16 card padding
                     and 2 x 1 border = 722), and halving that again over the 12 px gutter left 355 px. Of that,
                     weekOption's axes take 72 px (grid left 56 + right 16), so 672 quarter-hours had to share a
                     283 px plot: 0,42 px per sample, at which the dashed consumption line smears into a band.
                     Stacked, a week gets the full 722 px = a 650 px plot = 0,97 px per quarter-hour, so every
                     sample has its own pixel column. Height 260 is ChartPanel's own default; minus the 42 px the
                     axes take vertically (top 16 + bottom 26) that is a 650 x 218 px plot, 3:1 — the usual shape
                     for a time series, and the same reading order as the original's two week charts.
                     What tells the two lines apart stays the LINE SHAPE (production solid, consumption dashed),
                     never the hue; the extra width only makes that dash easier to see. -->
                <div class="grid gap-3" class:opacity-60={working}>
                  <div>
                    <p class="mb-1 text-xs text-faint">{t('results.prof.summerWeekPC')}</p>
                    <ChartPanel build={() => weekOption(detail?.summerWeek)} height={260} label={`${t('common.summerWeek')} ${gcId}`} />
                  </div>
                  <div>
                    <p class="mb-1 text-xs text-faint">{t('results.prof.winterWeekPC')}</p>
                    <ChartPanel build={() => weekOption(detail?.winterWeek)} height={260} label={`${t('common.winterWeek')} ${gcId}`} />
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
                <!-- Het origineel zet hier rechtsonder "Bekijk heatmap" (chrome_UEpn2RBwXJ.png); de knop staat
                     op diezelfde plek in de klikketen en klapt de twee weekplaten van deze aansluiting uit. -->
                <div class="mt-3 flex justify-end">
                  <button type="button" class="lux-btn lux-btn--sm lux-btn--secondary"
                          data-testid="company-heatmap-open" aria-expanded={heatmapOpen}
                          onclick={() => (heatmapOpen = !heatmapOpen)}>{t('company.viewHeatmap')}</button>
                </div>
                {#if heatmapOpen}
                  <!-- ZOMERWEEK EN WINTERWEEK, 7 dagen x 24 uur elk. De 672 kwartieren van een weekslice staan in
                       tijdsvolgorde met maandag eerst, dus dag en uur van elk vakje zijn afgelezen. De schaal
                       hoort bij BEIDE platen, zodat zomer en winter tegen dezelfde 100 % gelezen worden; per
                       aansluiting meldt de engine `deliveryCapacityKnown: true`, dus "Netcapaciteit" is hier een
                       gemeten noemer en geen aanname. -->
                  <div class="mt-3" data-testid="company-heatmap">
                    <!-- The original's plate here is 12 months x 24 hours for THIS connection, and that is not
                         built: the label saying so stands above what we can show honestly instead (Auke,
                         29 Jul, card A-50 — the label goes only when the function is built). -->
                    <NotBuiltYet name={t('company.heatmapName')} note={t('company.heatmapNote')} />
                    <p class="mt-3 text-xs leading-snug text-faint">{tl('company.heat.intro')}</p>
                    <div class="mt-2 flex flex-wrap items-center gap-2">
                      <span class="text-xs font-semibold text-text">{tl('company.heat.scaleLabel')}</span>
                      <SegmentedControl
                        as="radio"
                        size="sm"
                        layout="wrap"
                        ariaLabel={t('heat.scaleGroup')}
                        testid="company-heat-scale"
                        value={heatScale}
                        onselect={(v) => (heatScale = v as HeatScaleId)}
                        options={HEAT_SCALES.map((s) => ({ value: s.id, label: t(s.labelKey) }))} />
                    </div>
                    <!-- SUMMER ABOVE WINTER here too — one column at every window width. The auto-fit rule that
                         used to stand here put the two plates side by side as soon as each could get 420 px,
                         which needs a card interior of 2 x 420 + 16 = 856 px and so happened from a window of
                         about 2190 px up. A cell is (plate width - 34 name column - 12 right margin) / 24, so at
                         2560 px those two plates were 513 px wide = a 19,5 px cell: wide enough for the '+'/'-'
                         sign (needs 13 px), never for the value (needs 40 px), which left the "numbers in cells"
                         switch dead at every width. One column gives a plate this card's whole interior — 722 px
                         at a 1920 px window (a 28,2 px cell) and 1042 px at 2560 (41,5 px), and past that 40 px
                         threshold the switch starts working. The sign in the cell is this plate's colourblind
                         safety net, and stacking is what buys it room.
                         Height stays 230: the axes take 44 px of it (grid top 10 + bottom 34), so a day row is
                         (230 - 44) / 7 = 26,6 px against a 28,2 px cell width — square at the reference window.
                         Making it taller as well would tip the cells the other way, into tall and narrow. -->
                    <div class="mt-3"
                         style="display:grid; gap:var(--lux-space-4); grid-template-columns:minmax(0,1fr);">
                      <WeekHeatmap
                        consumption_kW={detail?.summerWeek?.consumption_kW ?? null}
                        production_kW={detail?.summerWeek?.production_kW ?? null}
                        {timeStep_h}
                        netLoad={detail?.netLoad ?? null}
                        scale={heatScale}
                        scopeLabel={tl('company.heat.summerCaption')}
                        height={230} />
                      <WeekHeatmap
                        consumption_kW={detail?.winterWeek?.consumption_kW ?? null}
                        production_kW={detail?.winterWeek?.production_kW ?? null}
                        {timeStep_h}
                        netLoad={detail?.netLoad ?? null}
                        scale={heatScale}
                        scopeLabel={tl('company.heat.winterCaption')}
                        height={230} />
                    </div>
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
              <!-- Duurzaamheid. De CO2-grafiek van het origineel (chrome_4gYB2QDa60.png) is een GEBIEDSgrafiek en
                   staat hier als zodanig: de titel zegt in zoveel woorden dat deze cijfers van het hele gebied
                   zijn. Daaronder staan de energiecijfers die WEL van deze aansluiting zijn, uit /scope.kpis. -->
              <!-- Per-connection CO2 is not built (the engine emits the block at model scope only), so the
                   label stands here and the AREA figures follow underneath, named as area figures. -->
              <NotBuiltYet name={t('company.co2Name')} note={tf('company.co2Note', { field: '/scope' })} block />
              <!-- A-47: the AREA figures wear the same "verouderd" badge as the area screen itself when a
                   queue is standing in the left rail — they come out of the same run, so they say the same
                   thing about themselves. -->
              <h3 class="res__title mt-3" data-testid="company-co2-heading">{tl('company.co2.areaHeading')}
                {#if areaStale}<span class="stale-tag" data-testid="company-area-stale-tag">{t('company.stale.tag')}</span>{/if}
              </h3>
              {#if areaCo2Carriers.length > 0}
                <div class="area-out" class:is-stale={areaWorking}>
                  <div class="mb-2 grid grid-cols-[repeat(auto-fit,minmax(140px,1fr))] gap-2" class:opacity-60={areaWorking}>
                    <KpiCard label={t('results.co2.kpiLabel')} value={fmt2f(areaCo2Ton)} unit="ton"
                             context={t('results.co2.contextAll')} />
                  </div>
                  <p class="mb-1 text-xs text-faint">{tl('company.co2.monthlyCaption')}</p>
                  <ChartPanel build={() => co2MonthlyOption(areaCo2, 'Totaal')} height={180}
                              label={`${t('results.chartTitle.co2')} ${t('results.net.wholeArea')}`} />
                  <p class="mb-1 mt-3 text-xs text-faint">{tl('company.co2.pieCaption')}</p>
                  <ChartPanel build={() => co2PieOption(areaCo2)} height={180}
                              label={`${t('results.chartTitle.co2')} ${t('common.allCarriers')}`} />
                </div>
                <p class="mt-2 text-xs leading-snug text-faint" data-testid="company-co2-note">
                  {tl('company.co2.areaNote', { field: '/scope' })}
                </p>
              {:else}
                <p class="text-xs leading-snug text-faint" data-testid="company-co2-note">
                  {tl('company.co2.areaMissing')}
                </p>
              {/if}
              <!-- Wat WEL per aansluiting bestaat: de energiestromen van deze aansluiting, uit /scope.kpis. -->
              <h3 class="res__title mt-4">{tl('company.co2.ownShare')}</h3>
              <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3" class:opacity-60={working}
                   data-testid="company-co2-own-kpis">
                <KpiCard label={t('common.import')} value={fmtMWh(detail?.kpis?.import_MWh)} unit="MWh" />
                <KpiCard label={t('common.export')} value={fmtMWh(detail?.kpis?.export_MWh)} unit="MWh" />
                <KpiCard label={t('common.consumption')} value={fmtMWh(detail?.kpis?.consumed_MWh)} unit="MWh" />
                <KpiCard label={t('common.production')} value={fmtMWh(detail?.kpis?.produced_MWh)} unit="MWh" />
              </div>
            {/if}
          </div>
        </section>

        <!-- Paneel B — de vergelijking. In het origineel staat hier een tweede, volledig eigen resultatenset
             (chrome_Elv7YV692v.png: twee identieke tabsets naast elkaar). Hier is het de BEGINSTAND van deze
             aansluiting: het eerste /scope-antwoord, bewaard toen het scherm openging en daarna nooit meer
             overschreven. De tabset blijft uitgezet — dit is een spiegel, geen tweede navigator: hij volgt de
             energieweergave van paneel A. -->
        <section class="portal__col" data-testid="company-result-panel-b">
          <p class="mb-1 text-xs font-semibold text-text" data-testid="company-panel-b-title">
            {tl('company.compare.bTitle')}
          </p>
          <CompanyResultTabs mode="energy" sub={bSub} subs={SUBS.energy} disabled
                             prefix="company-b" panelId="company-panel-b"
                             onmode={() => {}} onsub={() => {}} />
          <div id="company-panel-b" class="portal__body-card lux-scroll">
            <!-- The original compares TWO SCENARIOS side by side here; that is not built. What this column is
                 instead — the same connection before and after this session's changes — follows underneath the
                 label, so the reader knows which comparison they are looking at. -->
            <NotBuiltYet name={t('company.compareName')} note={t('company.compareNote')} />
            <div class="mt-3"></div>
            {#if !baseline}
              <p class="text-sm text-muted">{tl('company.compare.bWaiting')}</p>
            {:else if !baseline.kpis}
              <p class="text-sm text-text">{t('company.inactive')}</p>
            {:else if bSub === 'totalen'}
              <h3 class="res__title">{t('company.res.totals')}</h3>
              <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3" data-testid="company-b-kpis">
                <KpiCard label={t('common.production')} value={fmtMWh(baseline.kpis?.produced_MWh)} unit="MWh" />
                <KpiCard label={t('common.consumption')} value={fmtMWh(baseline.kpis?.consumed_MWh)} unit="MWh" />
                <KpiCard label={t('common.import')} value={fmtMWh(baseline.kpis?.import_MWh)} unit="MWh" />
                <KpiCard label={t('common.export')} value={fmtMWh(baseline.kpis?.export_MWh)} unit="MWh" />
                <KpiCard label={t('common.peakOfftake')} value={fmt1(baseline.kpis?.peakDelivery_kW)} unit="kW" />
                <KpiCard label={t('common.peakFeedin')} value={fmt1(baseline.kpis?.peakFeedin_kW)} unit="kW" />
                <KpiCard label={t('scope.kpi.selfConsumption')} value={fmtMWh(baseline.kpis?.selfConsumed_MWh)} unit="MWh" context={t('scope.kpi.selfConsumptionContext')} />
                <KpiCard label={t('scope.kpi.curtailed')} value={fmtMWh(baseline.kpis?.curtailed_MWh)} unit="MWh" context={t('scope.kpi.curtailedContext')} />
              </div>
            {:else if bSub === 'netbelasting'}
              <h3 class="res__title">{t('company.res.gridLoad')}</h3>
              <p class="mb-2 text-xs text-faint">{t('scope.ldc.gc')}</p>
              <ChartPanel build={() => netLoadOption(baseline?.netLoad ?? null, netMode)} height={200}
                          label={`${t('results.chartTitle.netbelasting')} ${gcId} ${modeName(netMode)} B`} />
            {:else if bSub === 'stromen'}
              <h3 class="res__title">{t('company.res.flows')}</h3>
              {#if baseline.sankey && Object.values(baseline.sankey).some((v) => typeof v === 'number' && v > 0.001)}
                <p class="mb-2 text-xs text-faint">{t('scope.sankey.gc')}</p>
                <ChartPanel build={() => sankeyOption(baseline?.sankey)} height={220} label={`${t('results.chartTitle.sankey')} ${gcId} B`} />
              {:else}
                <p class="text-sm text-muted">{t('company.noFlows')}</p>
              {/if}
            {:else}
              <h3 class="res__title">{t('company.res.profiles')}</h3>
              <!-- The same one column and the same 260 px as panel A above, for the same reason (355 x 150 px
                   side by side gave 0,42 px per quarter-hour) and because B is a MIRROR: a before/after only
                   reads if the two weeks sit in the same shape in both columns. -->
              <div class="grid gap-3">
                <div>
                  <p class="mb-1 text-xs text-faint">{t('results.prof.summerWeekPC')}</p>
                  <ChartPanel build={() => weekOption(baseline?.summerWeek)} height={260} label={`${t('common.summerWeek')} ${gcId} B`} />
                </div>
                <div>
                  <p class="mb-1 text-xs text-faint">{t('results.prof.winterWeekPC')}</p>
                  <ChartPanel build={() => weekOption(baseline?.winterWeek)} height={260} label={`${t('common.winterWeek')} ${gcId} B`} />
                </div>
              </div>
            {/if}
            <p class="mt-3 text-xs leading-snug text-faint" data-testid="company-compare-note">
              {tl('company.compare.bCaption')}
            </p>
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

  /* De kop: capaciteitstabel · naam+adres · terugknop. Wikkelt op smalle vensters. */
  .portal__top {
    display: flex;
    flex-wrap: wrap;
    align-items: stretch;
    gap: var(--lux-space-3);
    flex: none;
  }
  .cap { padding: var(--lux-space-2) var(--lux-space-3); min-width: 260px; }
  .cap__table { border-collapse: collapse; font-size: var(--lux-text-xs); }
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

  .who {
    flex: 1 1 320px;
    min-width: 0;
    display: flex;
    flex-direction: column;
    justify-content: center;
    align-items: center;
    text-align: center;
    padding: var(--lux-space-2) var(--lux-space-3);
  }
  .who__kicker { font-size: var(--lux-text-xs); color: var(--lux-text-faint); }
  /* The blocky display face is the original's own heading font for the company name (HolonBLOCK2CAPS is a
     caps-only face, hence the uppercase). A connection WITHOUT a real owner name shows its address here, and
     an address full of lowercase and digits reads badly in a caps face — so that case uses the body font. */
  .who__name {
    font-family: var(--lux-font-display);
    font-size: var(--lux-text-xl);
    line-height: 1.15;
    text-transform: uppercase;
    word-break: break-word;
  }
  .who__name--plain {
    font-family: var(--lux-font-heading);
    font-size: var(--lux-text-lg);
    font-weight: 600;
    text-transform: none;
  }
  .who__addr { margin-top: 2px; font-size: var(--lux-text-xs); color: var(--lux-text-muted); word-break: break-word; }

  .portal__back { display: flex; flex-direction: column; align-items: flex-end; justify-content: center; gap: var(--lux-space-1_5); }

  /* ── De "nog niet doorgerekend"-band en het grijs dat erbij hoort ──────────────────────────────────────────
     Drie signalen, want kleur alleen zegt hier niets (Auke is kleurenblind): de band met zijn woorden, het
     woord "verouderd" boven elk resultatenpaneel, en pas als derde het dimmen. Het dimmen gaat tot 0,5 en
     niet verder — de getallen moeten leesbaar blijven, ze zijn niet fout, ze zijn oud. */
  .run {
    flex: none;
    display: flex;
    align-items: center;
    gap: var(--lux-space-3);
    padding: var(--lux-space-2) var(--lux-space-3);
    border: 1px solid var(--lux-border-strong);
    border-radius: var(--lux-radius-md);
    background: var(--lux-surface);
    box-shadow: var(--lux-shadow-1);
  }
  .run__mark { flex: none; color: var(--lux-text-muted); }
  .run__words { flex: 1 1 auto; min-width: 0; }
  .run__title { font-size: var(--lux-text-sm); font-weight: 700; color: var(--lux-text); }
  .run__body { margin-top: 2px; font-size: var(--lux-text-xs); line-height: 1.35; color: var(--lux-text-muted); }
  .run__acts { flex: none; display: flex; flex-wrap: wrap; gap: var(--lux-space-2); }
  /* While it runs the band keeps its place and its size, so nothing on the screen jumps. */
  .run--busy .run__mark { animation: company-run-spin 1.6s linear infinite; }
  @keyframes company-run-spin { to { transform: rotate(360deg); } }
  @media (prefers-reduced-motion: reduce) { .run--busy .run__mark { animation: none; } }

  .stale-tag {
    flex: none;
    align-self: flex-start;
    margin: var(--lux-space-1) 0 0 var(--lux-space-1);
    padding: 0 var(--lux-space-1_5);
    border: 1px dashed var(--lux-border-strong);
    border-radius: var(--lux-radius-sm);
    font-size: var(--lux-text-xs);
    font-weight: 700;
    letter-spacing: 0.04em;
    text-transform: uppercase;
    color: var(--lux-text-muted);
  }
  .portal__results.is-stale .portal__body-card { opacity: 0.5; }

  /* A-47 defect 8 — the AREA charts grey with the area tile beside them. `.lux-chart-host` is the class
     ChartPanel puts on its own outer box; the second rule stops a chart that already sits inside an
     `opacity-60` wrapper from being dimmed twice. */
  .area-out.is-stale :global(.lux-chart-host) { opacity: 0.6; }
  .area-out.is-stale :global(.opacity-60 .lux-chart-host) { opacity: 1; }

  .chg {
    display: inline-block;
    margin-left: var(--lux-space-1_5);
    padding: 0 var(--lux-space-1);
    border: 1px dashed var(--lux-border-strong);
    border-radius: var(--lux-radius-sm);
    font-size: var(--lux-text-xs);
    font-weight: 700;
    color: var(--lux-text-muted);
    vertical-align: middle;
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
    /* 14px = --lux-radius-lg. This card hangs under the tab band, so its two top corners stay
       straight where they meet the band; only the two bottom corners are rounded. */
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
