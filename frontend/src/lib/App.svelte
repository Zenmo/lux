<script>
  import { untrack } from 'svelte'
  import './app.css'
  import { initTheme } from './theme.svelte.js'
  import { initLang } from './i18n/lang.svelte'
  import Panel from './components/common/Panel.svelte'
  import ControlPanel from './components/input/ControlPanel.svelte'
  import ResultsPanel from './components/output/ResultsPanel.svelte'
  import CalculateBar from './components/calcbar/CalculateBar.svelte'
  import ScopePanel from './components/output/ScopePanel.svelte'
  import CompanyPanel from './components/output/CompanyPanel.svelte'
  import MapView from './components/map/MapView.svelte'
  import GcPicker from './components/map/GcPicker.svelte'
  import FilterPanel from './components/input/FilterPanel.svelte'
  import EHubCard from './components/input/EHubCard.svelte'
  import EHubSelectionBanner from './components/input/EHubSelectionBanner.svelte'
  import CapacitySharingModal from './components/input/CapacitySharingModal.svelte'
  import CustomGcBanner from './components/input/CustomGcBanner.svelte'
  import Skeleton from './components/common/Skeleton.svelte'
  import Onboarding from './components/common/Onboarding.svelte'
  import AppHeader from './components/header/AppHeader.svelte'
  import { sunClock } from './map/sunClock.svelte.js'
  import { fmtMWh, fmt1 } from './format.js'
  import { getCatalog, getResults, postValues, applyValues, getGeo, getCapacitySharing, postCapacitySharing,
    getResultsData, getCustomGcs, addCustomGc, removeCustomGc, removeAllCustomGcs, applyCustomGcValues } from './api.js'
  import { themeState } from './theme.svelte.js'
  import { setFavicon } from './favicon.js'
  import { t, tf } from './i18n/labels'
  import { langState } from './i18n/lang.svelte'
  import { bucketsFor, bucketOf, overlayDef, projectTypeOf, loadedOverlays,
    parseActiveMapOverlayTypes, ordinalOf, isCategorical, ENERGY_LABEL_ORDER,
    parkingOrdinalOfBuilding } from './overlays'
  import { registerMapClickHandler, dispatchMapClick, uiModeState, setUiMode } from './uimode.svelte'
  import { activeKey, applyFilters, buildFacts, filterDef, filterMenu, presenceOf } from './filters'
  import { isCompanyGc } from './company'
  import { applyControls, contractRequest, ehubState, pickCapacitySharingGc, resetCapacitySharingSettings, validateContract } from './ehub.svelte'
  import { customGcState, startAdd as startAddCustomGc, startRemove as startRemoveCustomGc, stopDrawing,
    addVertex, finishPolygon, canFinishPolygon, previewRing, applyServerState, isCustomAsset,
    isSingleClick } from './customGc.svelte'

  initTheme()
  initLang()
  setFavicon()

  // Dataset picker: icon-only (factory/home), no visible label. The name lives in the tooltip and a
  // screen-reader-only span; selection reads via fill/weight/aria-selected, never colour alone.
  const datasets = $derived([
    { value: 'businesspark', label: t('app.dataset.businesspark'), icon: 'factory', hideLabel: true,
      title: t('app.dataset.businesspark') },
    { value: 'woonwijk', label: t('app.dataset.residential'), icon: 'home', hideLabel: true,
      title: t('app.dataset.residential') },
  ])
  const dims = [
    { value: '2d', label: '2D' },
    { value: '3dplus', label: '3D' },
  ]
  // 'kaart' resolves to the theme's dark/light basemap (see resolvedBasemap); the aerial photo is a fixed
  // choice alongside it. PDOK grey ('grijs') is a valid, fully working basemap (tile source in MapView,
  // attribution in the label table) that simply has no button in the picker — reachable only by setting
  // the `lux-basemap` localStorage key directly. BASEMAP_VALUES is what the app accepts; `basemaps` below
  // is only what the picker shows, which is why the two lists differ on purpose.
  const BASEMAP_VALUES = ['kaart', 'grijs', 'luchtfoto']
  const basemaps = $derived([
    { value: 'kaart', label: t('app.basemap.map') },
    { value: 'luchtfoto', label: t('app.basemap.aerial') },
  ])
  // Shareable URL: dataset + scenario + slider values live in the hash (#ds=..&sc=..&s=<json>). Read once
  // at load (wins over localStorage); the scenario/slider state is applied once after the first live load.
  function parseHash() {
    try {
      const params = new URLSearchParams(location.hash.replace(/^#/, ''))
      const slidersJson = params.get('s')
      return { dataset: params.get('ds'), scenario: params.get('sc'), sliders: slidersJson ? JSON.parse(decodeURIComponent(slidersJson)) : null }
    } catch { return {} }
  }
  const hash0 = parseHash()
  // Remember the last chosen dataset across reloads (like the theme); the URL wins over localStorage.
  function initialDataset() {
    if (datasets.some((option) => option.value === hash0.dataset)) return hash0.dataset
    try {
      const saved = localStorage.getItem('lux-dataset')
      if (datasets.some((option) => option.value === saved)) return saved
    } catch { /* ignore */ }
    return 'businesspark'
  }
  let dataset = $state(initialDataset())
  let viewDim = $state('2d')           // 2d | 3dplus ('3d' still exists in MapView but has no button — see `dims`)
  // Basemap: remembered across reloads, otherwise the theme default (dark/light).
  function initBasemap() {
    try { const saved = localStorage.getItem('lux-basemap'); if (BASEMAP_VALUES.includes(saved)) return saved } catch { /* ignore */ }
    return 'kaart'
  }
  let basemap = $state(initBasemap())
  // What the map actually gets: 'kaart' resolves to dark/light by theme; PDOK grey and the aerial photo
  // are fixed choices (grey reachable only via the `lux-basemap` localStorage key — see BASEMAP_VALUES).
  const resolvedBasemap = $derived(basemap === 'kaart' ? (themeState.current === 'light' ? 'light' : 'dark') : basemap)
  // Shared state (scenario/sliders) from the URL, applied once after the first live load.
  let pendingHashApply = hash0.sliders || hash0.scenario ? { scenario: hash0.scenario, sliders: hash0.sliders } : null
  let data = $state(null)        // toUiJson payload (KPIs + series + per-GC)
  // results comes from the typesafe API (GET /results-data) — see the $effect near `results` below, which
  // re-reads after every recompute. Without a live engine there is no such API, so it falls back to the
  // static snapshot (same field names, so the same component reads either).
  let results = $state(null)     // ResultsData (new API) or the static snapshot
  let geo = $state(null)         // grid topology for the map (live mode only)
  // (`buildings` used to live here: the static BAG footprints from `data/<ds>.buildings.geojson`. WP1
  // retired that layer — the map draws its buildings from `/geo.buildings[]`, and the build year for
  // CUSTOM comes from `/results.gridConnections[].buildYear`. The file is deleted, not just unhooked.)
  let net = $state(null)         // elektriciteitsnet (MS/HV-lijnen + stations + boom-omhoog), statische laag
  let showNet = $state(true)     // net-laag aan/uit
  let knelpunt = $state(false)   // trafo's kleuren naar belasting (piek/capaciteit) i.p.v. station-type
  let chargers = $state(null)    // publieke laadpalen (Open Charge Map), statische laag
  let showChargers = $state(false)
  let congestie = $state(null)   // grid congestion (national capacity map), feeder-area choropleth
  let showCongestie = $state(false)
  let congMode = $state('afname') // 'afname' (offtake) | 'opwek' (feed-in)
  let storingen = $state(null)   // grid outages (Liander iStoringen, PC4, rolling 12mo)
  let showStoringen = $state(false)
  let feeders = $state(null)     // feeder areas LV/MV/HV (derived bottom-up from building→transformer links)
  let showFeeders = $state(false)
  let feederLevel = $state('LV') // which level to show: LV (LV transformer) / MV / HV
  let catalog = $state(null)     // slider catalog (live mode only)
  let sliderValues = $state({})  // id -> current value (drives the controls)
  // ── #155 — DE TWEEDE CATALOGUS: die van de staande energiehub ─────────────────────────────────────────
  // Dezelfde catalogus uit dezelfde bouwer, alleen over de LEDEN van de hub (GET /catalog?ids=…). De bron
  // doet precies dit: `UI_EnergyHub.f_initializeEnergyHubTabs` bouwt een tweede `UI_Tabs` met
  // `v_energyHubCoop.f_getMemberGridConnectionsCollectionPointer()` in plaats van het hele model.
  // Aparte standen-objecten, zodat de model-schuiven blijven staan waar ze stonden terwijl je in de hub werkt.
  let hubCatalog = $state(null)
  let hubSliderValues = $state({})
  // De eigen collectieve slider-aansluitingen van de hub die op dit moment ACTIEF zijn (zon/wind/batterij van
  // het hub-dashboard). De motor noemt ze in het catalogus-antwoord; de resultatenkolom telt ze mee bij de
  // groep, zoals `f_addSliderEAGridConnections` ze in de bron aan de hub-coöperatie toevoegt.
  let hubSliderGcIds = $state([])
  let live = $state(false)       // engine server reachable?
  let loading = $state(true)
  let busy = $state(false)       // a recompute is in flight
  let error = $state(null)

  // Splash screen: shown on every start; reachable again via the ? button.
  let showIntro = $state(true)
  function closeIntro() {
    showIntro = false
  }

  // Map selection: click on a connection -> table highlight (cross-link) + in live mode the per-scope
  // detail panel (GET /scope). scopeSel = {type:'gc'|'node', id} drives the detail panel; selectedGcId
  // is the older highlight/per-GC-cost chain, kept alongside it.
  let selectedGcId = $state(null)
  let scopeSel = $state(null)
  const selectedGc = $derived(
    selectedGcId && data?.gridConnections ? data.gridConnections.find((conn) => conn.id === selectedGcId) : null,
  )
  function onMapSelect(id) {
    selectedGcId = id
    // Detail panel only in live mode (static snapshot has no /scope) and only for ids the engine knows
    // (the BAG linkage is broader than the GC population); otherwise the mini-card stays the behaviour.
    if (live && data?.gridConnections?.some((conn) => conn.id === id)) scopeSel = { type: 'gc', id }
    else if (live && isCustomAsset(id)) scopeSel = null
  }
  function onMapSelectNode(id) {
    if (live) scopeSel = { type: 'node', id }
  }

  // Company screen: for a company connection (GCUtility) the right panel offers a second view — the
  // per-company screen with its own controls. Additive: the existing scope chain is unchanged, this
  // only adds a choice, and only where the engine reports a company.
  let rightView = $state('scope') // 'scope' | 'company'
  const selectedGcType = $derived(
    scopeSel?.type === 'gc' ? (data?.gridConnections ?? []).find((conn) => conn.id === scopeSel.id)?.type ?? null : null,
  )
  const companyAvailable = $derived(live && isCompanyGc(selectedGcType))
  // The company portal is a full screen over the map: while it's open the map's own controls have
  // nothing to operate on underneath it.
  const portalOpen = $derived(!!(live && scopeSel && companyAvailable && rightView === 'company'))
  // A different selection falls back to the scope view — the company screen belongs to one connection.
  $effect(() => {
    void scopeSel
    if (!companyAvailable && rightView === 'company') rightView = 'scope'
  })

  // Every map click goes through dispatchMapClick, a per-mode handler registry. DEFAULT is the base
  // mode; FILTER/EHUB(SELECTION)/CAPACITY_SHARING register their own handler once their screen is open.
  const gcIds = $derived(new Set((data?.gridConnections ?? []).map((conn) => conn.id)))
  /** { pandid, connIds, knownIds, index } — index 0 = the building total, k = connIds[k-1]. */
  let buildingSel = $state(null)
  const showPicker = $derived(!!buildingSel && buildingSel.knownIds.length > 1)

  function applyBuildingIndex(index) {
    if (!buildingSel) return
    const next = { ...buildingSel, index }
    buildingSel = next
    if (index === 0) {
      // Building total: the engine builds a temporary co-op over it (GET/POST /coop) — real collective peaks.
      selectedGcId = null
      scopeSel = live && next.knownIds.length > 1 ? { type: 'coop', id: next.pandid, ids: next.knownIds } : null
      return
    }
    const id = next.connIds[index - 1]
    selectedGcId = id ?? null
    scopeSel = live && id && gcIds.has(id) ? { type: 'gc', id } : null
  }

  function selectBuilding({ pandid, connIds }) {
    const knownIds = connIds.filter((id) => gcIds.has(id))
    if (knownIds.length > 1) {
      buildingSel = { pandid, connIds, knownIds, index: 0 }
      applyBuildingIndex(0)
      return
    }
    const only = knownIds[0] ?? null
    buildingSel = { pandid, connIds, knownIds, index: only ? connIds.indexOf(only) + 1 : 0 }
    if (only) onMapSelect(only)
    else { selectedGcId = null; scopeSel = null }
  }

  function clearMapSelection() {
    buildingSel = null
    selectedGcId = null
    scopeSel = null
  }

  // DEFAULT mode: grid node wins over building (same order as f_selectGISRegion), then building, then a bare
  // connection. The building branch reads its connections through `clickedConnIds` — so from the ENGINE
  // (G3-U5), like the FILTER mode below, and not from the static BAG footprint. That difference is not
  // cosmetic: a building with a SURVEY COMPANY (`p_owner.p_detailedCompany`) no longer has an
  // `addressuid.…` connection in the model. The loader's Zorm branch takes that address from
  // `c_companyBuilding_data` (ZormCompanyBuilder f_getSurveyGCBuildingData) so GenericCompanyBuilder never
  // makes a GC for it, and gives the survey GC the survey's SEQUENCE NUMBER as its id
  // (`p_gridConnectionID = gridConnection.getSequence()`, so "1122"). Every static id of such a building
  // therefore points at a connection the engine doesn't know, `knownIds` stayed empty and the click did
  // nothing. Measured on the business park (225 GCs, 13 detailed): 9 of the 162 buildings were unclickable
  // and 3 mixed buildings were missing their survey company in the address picker.
  //
  // SINCE WP1 THERE IS NO STATIC LIST LEFT to diverge from — the map draws from `/geo` and carries the
  // engine ids on the feature too. The fault above can no longer come back along that route. What stands
  // here remains the reason `clickedConnIds` exists, not a still-live bug.
  registerMapClickHandler('DEFAULT', (click) => {
    if (click.nodeId) { buildingSel = null; onMapSelectNode(click.nodeId); return }
    if (click.building) { selectBuilding({ ...click.building, connIds: clickedConnIds(click) }); return }
    if (click.gcId) { buildingSel = null; onMapSelect(click.gcId); return }
    clearMapSelection()
  })
  const onMapBuilding = (building) => dispatchMapClick({ lngLat: building.lngLat, building: { pandid: building.pandid, connIds: building.connIds } })
  const onMapNode = (id) => dispatchMapClick({ lngLat: { lng: 0, lat: 0 }, nodeId: id })
  const onMapConn = (id) => dispatchMapClick({ lngLat: { lng: 0, lat: 0 }, gcId: id })
  // An empty click's behaviour depends on the active mode: DEFAULT clears the selection; FILTER and
  // EHUBSELECTION ignore it via their own `if (!ids.length) return`; EHUB registers no handler at all.
  const onMapBackground = (lngLat) => dispatchMapClick({ lngLat: lngLat ?? { lng: 0, lat: 0 } })

  // Map overlays (colour-coded layers)
  let mapOverlay = $state('DEFAULT')
  // Which overlays this project offers comes from `catalog.settings.activeMapOverlayTypes` — only those
  // get a button in the picker. Without a live engine (static snapshot) there is no settings block, so
  // `loadedOverlays` falls back to its own per-project-type order.
  const activeOverlayTypes = $derived(parseActiveMapOverlayTypes(catalog?.settings?.activeMapOverlayTypes))
  let congestionDirection = $state('afname')   // offtake / feed-in / both
  let overlayBlocked = $state(null)            // the exact refusal message, after a blocked overlay pick
  const resultsReady = $derived(!!data && (data.gridConnections?.length ?? 0) > 0)

  // The buttons the picker shows, in project order — one source for both the strip and the guard below.
  const overlaySlots = $derived(loadedOverlays(projectTypeOf(dataset), activeOverlayTypes))
  // Radio semantics (no deselect on re-click); refuses anything the project doesn't serve.
  function selectOverlay(id) {
    if (id === mapOverlay) return
    const def = overlayDef(id)
    if (!def.served) return
    // Guards against picking an overlay this project doesn't serve even via a call that bypasses the
    // strip (shared state, a future shortcut) — there is no button for it either way.
    if (!overlaySlots.some((slot) => slot.def.id === id)) return
    if (def.requiresResults && !resultsReady) {
      overlayBlocked = t('map.overlay.needsYearRun')
      mapOverlay = 'DEFAULT'
      return
    }
    overlayBlocked = null
    mapOverlay = id
  }
  // A dataset switch — or a catalog that arrives after the first paint with a different overlay list —
  // can make the active overlay invalid. Same fallback, no message.
  $effect(() => {
    const stillValid = overlaySlots.some((slot) => slot.def.id === mapOverlay && slot.enabled && (!slot.def.requiresResults || resultsReady))
    if (mapOverlay !== 'DEFAULT' && !stillValid) mapOverlay = 'DEFAULT'
  })

  // Building-to-connection links come from the engine (`/geo.buildings[].gridConnectionIds`); two lookup
  // shapes of the same data, both fed only by `/geo`.
  const engineBuildingOf = $derived.by(() => {
    const connToBuilding = new Map()
    for (const building of geo?.buildings ?? []) for (const id of building.gridConnectionIds ?? []) connToBuilding.set(String(id), String(building.id))
    return connToBuilding
  })
  const engineBuildingConns = $derived.by(() => {
    const buildingToConns = new Map()
    for (const building of geo?.buildings ?? []) buildingToConns.set(String(building.id), (building.gridConnectionIds ?? []).map(String))
    return buildingToConns
  })
  // ── BUILDING -> ITS CONNECTIONS, FOR THE MAP LAYERS: THE ENGINE AND NOTHING ELSE ────────────────────
  // WP1 removed the second source. Until then the map drew the static BAG footprints from
  // `data/<ds>.buildings.geojson` and this link walked THAT list, with the geojson field `conn_ids` as a
  // fallback; now `/geo.buildings[]` delivers the footprints itself, and `engineBuildingConns` is no longer
  // a preferred source alongside another — it is the only one. This derivation is therefore a rename.
  //
  // WHAT THE FALLBACK DID, AND WHY IT CAN GO (measured 2026-08-28 against the running engine). The
  // `conn_ids` in the geojson are Vallum ids of the form `addressuid.05050100000…`; on the business park
  // 11 of the 219 point at a connection the engine doesn't know under that name (the engine gives those
  // buildings a NUMERIC id — `1122`, `1131`, …, the survey's sequence number). Exactly those 11 are the
  // ids that fail to resolve against `/results.gridConnections`; the 220 the engine supplies itself all
  // 220 resolve. So the fallback could only ever contribute INCORRECT ids.
  //
  // NAME DIFFERENCES ARE NOT GAPS. On the business park the geojson calls one building 0505100000039311
  // where the engine says 0505100000039313; in the residential area 9 buildings carry their survey label in
  // the engine (`school`, `1`…`8`) where the geojson resolved the BAG building id. Checked against the
  // centroids: these are the same buildings (0.5–2.1 m apart, equal outline). Now that the map draws from
  // `/geo` as well, the engine's name is the only name and there is nothing left to line up side by side.
  //
  // Connections WITHOUT a footprint (among them all standalone PV) are no longer drawn at all: the grey
  // fallback dot and its `connRanks` table were removed in #157, so a connection the engine doesn't place
  // in a building has no mark on the map.
  const pandConns = $derived(engineBuildingConns)
  const gcRows = $derived.by(() => {
    const rows = new Map()
    for (const conn of data?.gridConnections ?? []) rows.set(conn.id, conn)
    return rows
  })
  const nodeById = $derived.by(() => {
    const byId = new Map()
    for (const node of geo?.gridNodes ?? []) byId.set(node.id, node)
    return byId
  })
  const connParent = $derived.by(() => {
    const parentOf = new Map()
    for (const conn of geo?.connections ?? []) parentOf.set(conn.id, conn.parentId)
    return parentOf
  })
  // A connection's grid loop: walk up the parent chain to the first SUBMV/MVMV/HVMV node.
  const LOOP_TYPES = new Set(['SUBMV', 'MVMV', 'HVMV'])
  function loopOf(gcId) {
    let id = connParent.get(gcId) ?? null
    const seen = new Set()
    let last = id
    while (id && !seen.has(id)) {
      seen.add(id)
      const node = nodeById.get(id)
      if (!node) break
      last = id
      if (LOOP_TYPES.has(node.type)) return id
      id = node.parentId ?? null
    }
    return last
  }
  // The GRID_NEIGHBOURS overlay needs the MV ring specifically (a SUBMV node) — `loopOf` above stops at
  // the first SUBMV/MVMV/HVMV node, which is correct for the FILTER mode but too loose here: an MVMV
  // transformer that isn't part of a ring would otherwise be miscounted as its own loop. Walking through
  // to an actual SUBMV node and returning nothing when there is none keeps a building/transformer that
  // hangs under no ring as unknown, with no legend row of its own.
  const MV_RING_TYPE = 'SUBMV'
  /** A grid node's MV ring: the node itself if it's SUBMV, otherwise its first SUBMV ancestor. */
  function ringOfNode(nodeId) {
    let id = nodeId ?? null
    const seen = new Set()
    while (id && !seen.has(id)) {
      seen.add(id)
      const node = nodeById.get(id)
      if (!node) return null
      if (node.type === MV_RING_TYPE) return id
      id = node.parentId ?? null
    }
    return null
  }
  /** A connection's MV ring: that of the transformer it hangs from. */
  function ringOfConn(gcId) { return ringOfNode(connParent.get(gcId) ?? null) }
  // A transformer's load ratio, per direction (offtake / feed-in / both).
  function nodeRatioOf(node, dir) {
    const cap = node?.capacity_kW ?? 0
    if (!(cap > 0)) return null
    const offtake = Math.max(node.peakLoad_kW ?? 0, 0)
    const feedIn = Math.max(-(node.peakFeedin_kW ?? 0), 0)
    const ratio = dir === 'afname' ? offtake : dir === 'teruglevering' ? feedIn : Math.max(offtake, feedIn)
    return ratio / cap
  }

  // What the map should paint: rank per building (+ per transformer node), which ranks exist, and each
  // rank's line width. Thresholds come from lib/overlays.ts; colours are decided separately by the
  // style-guide table lib/map/overlayPalette.ts (read by both the map and the legend) — this block only
  // produces the list of ranks in use.
  const overlayPaint = $derived.by(() => {
    const id = mapOverlay
    if (id === 'DEFAULT') return { id, ranks: {}, rankList: [], widths: {}, nodeRanks: {} }
    const projectType = projectTypeOf(dataset)
    // ranks = per BAG building, nodeRanks = per transformer node. (A third table, connRanks, used to
    // colour a connection without a building as a dot — removed in #157.)
    const ranks = {}, ranksInUse = new Set(), widths = {}, nodeRanks = {}

    if (id === 'GRID_NEIGHBOURS') {
      // One class per MS ring (SUBMV node); ranks are keyed to the ring's node id (sorted), not to
      // iteration order, so a ring keeps its rank as buildings come and go. Empty rings still get a
      // rank, since their node and transformers still colour on the map.
      const ringIds = (geo?.gridNodes ?? []).filter((node) => node.type === MV_RING_TYPE).map((node) => node.id)
        .sort((idA, idB) => String(idA).localeCompare(String(idB), 'en', { numeric: true }))
      const rankByRing = new Map(ringIds.map((rid, index) => [rid, index + 1]))
      for (const rank of rankByRing.values()) { ranksInUse.add(rank); widths[rank] = 1.6 }
      // No ring found => no rank; the map paints it as unknown and the legend counts it there — a
      // transformer that isn't part of a ring isn't a class.
      for (const [pandid, ids] of pandConns) {
        const ring = ids.map(ringOfConn).find(Boolean)
        if (ring) ranks[pandid] = rankByRing.get(ring)
      }
      // A ring and every transformer under it share the ring's colour, so the whole chain is visible.
      for (const node of geo?.gridNodes ?? []) {
        const ring = ringOfNode(node.id)
        if (ring) nodeRanks[node.id] = rankByRing.get(ring)
      }
      // Which SUBMV node corresponds to each rank — both legends name that node directly, read here
      // rather than reverse-engineered from nodeRanks (which by now also holds the ring's transformers).
      const ringByRank = {}
      for (const [rid, rank] of rankByRing) ringByRank[rank] = rid
      return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks, ringByRank }
    }

    const buckets = bucketsFor(id, projectType)
    for (const bucket of buckets) { ranksInUse.add(bucket.rank); widths[bucket.rank] = bucket.lineWidth }

    if (id === 'CONGESTION') {
      const ratioByNode = new Map()
      for (const node of data?.gridNodes ?? []) ratioByNode.set(node.id, nodeRatioOf(node, congestionDirection))
      for (const [nodeId, ratio] of ratioByNode) {
        const bucket = bucketOf(ratio, buckets)
        if (bucket) nodeRanks[nodeId] = bucket.rank
      }
      for (const [pandid, ids] of pandConns) {
        let worst = null
        for (const gcId of ids) {
          const ratio = ratioByNode.get(connParent.get(gcId))
          if (ratio != null && (worst == null || ratio > worst)) worst = ratio
        }
        const bucket = bucketOf(worst, buckets)
        if (bucket) ranks[pandid] = bucket.rank
      }
      return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks }
    }

    // PARKING_TYPE colours both buildings and parking areas on the same scale (#129). MapView reads the
    // areas directly from /geo.parkingSpaces; a building gets its class here from the `eigenOprit` field
    // of the homes inside it (loaded from the project's Buildings sheet, column `private_parking`). The
    // rule itself (one home without a driveway makes the whole building public parking) lives in
    // lib/overlays.ts, not here — it is NOT the same "worst class wins" reduction the other categorical
    // layers use below, and that difference belongs in one place.
    if (id === 'PARKING_TYPE') {
      for (const [pandid, ids] of pandConns) {
        const ordinal = parkingOrdinalOfBuilding(ids.map((gcId) => gcRows.get(gcId)?.eigenOprit))
        const bucket = bucketOf(ordinal, buckets)
        if (bucket) ranks[pandid] = bucket.rank
      }
      return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks }
    }

    // G5-F2 — the remaining CATEGORICAL layers. Per building the source's rule applies: the WORST
    // (highest) class number of its connections wins, so a building with one G label doesn't colour as A.
    //
    // BOTH NOW READ AN ENGINE FIELD. CUSTOM used to have its own branch here, because the build year only
    // existed in the static geojson: a separate loop over a separate list, with a separate chance of
    // going wrong. `p_buildYear` has since moved from GCHouse to GridConnection and the two company
    // builders set it as well, so `/results.gridConnections[].buildYear` exists and CUSTOM has become
    // just one of the two — one loop, one rule, and a building with several connections gets the same
    // worst-wins treatment as it does for the labels (for a build year that is the OLDEST, which the
    // builders already fold together per connection).
    //
    // The DEMO DATA badge stays (lib/demoData.ts): it is not there because the number was fake, but
    // because the CHOICE of this field is ours and not the project's. That doesn't change here.
    if (isCategorical(id)) {
      const valueOf = (row) => (id === 'ENERGY_LABEL' ? row?.energyLabel
        : id === 'CUSTOM' ? row?.buildYear : null)
      for (const [pandid, ids] of pandConns) {
        let worst = null
        for (const gcId of ids) {
          const ordinal = ordinalOf(id, valueOf(gcRows.get(gcId)))
          if (ordinal != null && (worst == null || ordinal > worst)) worst = ordinal
        }
        const bucket = bucketOf(worst, buckets)
        if (bucket) ranks[pandid] = bucket.rank
      }
      return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks }
    }

    // ELECTRICITY_CONSUMPTION / PV_PRODUCTION: a building's value is the sum of its connections' yearly totals.
    const field = id === 'PV_PRODUCTION' ? 'produced_MWh' : 'consumed_MWh'
    const toKWh = id === 'ELECTRICITY_CONSUMPTION' && projectType === 'RESIDENTIAL'
    for (const [pandid, ids] of pandConns) {
      let sum = null
      for (const gcId of ids) {
        const row = gcRows.get(gcId)
        if (!row) continue
        sum = (sum ?? 0) + (row[field] ?? 0)
      }
      if (sum == null) continue
      const bucket = bucketOf(toKWh ? sum * 1000 : sum, buckets)
      if (bucket) ranks[pandid] = bucket.rank
    }
    return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks }
  })

  // Legend rows for GRID_NEIGHBOURS: one row per MS ring (with its building count), plus one row for
  // buildings under no ring — that row carries no rank and paints with the unknown swatch, like the
  // other overlays.
  const loopLegend = $derived.by(() => {
    if (mapOverlay !== 'GRID_NEIGHBOURS') return []
    const counts = new Map()
    for (const rank of Object.values(overlayPaint.ranks)) counts.set(rank, (counts.get(rank) ?? 0) + 1)
    // No `color` field here: MapOverlayStrip looks up the swatch itself via overlayVar('GRID_NEIGHBOURS',
    // rank) in the style-guide table, so a colour here would just be a second, unread source of truth.
    const rows = Object.entries(overlayPaint.ringByRank ?? {})
      .map(([rank, nodeId]) => ({ rank: Number(rank), nodeId, count: counts.get(Number(rank)) ?? 0 }))
      .sort((rowA, rowB) => rowA.rank - rowB.rank)
    let ranked = 0
    for (const count of counts.values()) ranked += count
    // Count against the buildings this layer ALSO ranked — `ranks` is filled from `pandConns`, so by
    // construction that is the same set. Until WP1 this used the feature count of the static geojson: a
    // third list, which had to agree with neither `ranks` nor the map as drawn.
    const unknown = Math.max(0, pandConns.size - ranked)
    if (unknown) rows.push({ rank: 0, nodeId: 'unknown', count: unknown, unknown: true })
    return rows
  })

  // FILTER mode: the connection filter / group-selection screen. All the rules live in lib/filters.ts;
  // the state kept here is just what's active — filter panel open + mode, selected filter options,
  // manual-selection mode, and the two manual picker collections.
  let filterOpen = $state(false)
  let activeFilters = $state([])       // active filter rows (with arg/threshold per row)
  let manualMode = $state(false)       // manual-selection mode on/off
  let filterLoops = $state([])         // selected grid loops
  let filterRegions = $state([])       // selected neighbourhoods (user's area picks)
  let manualSelected = $state([])      // manually selected connections
  let manualDeselected = $state([])    // manually deselected connections
  let filterError = $state(null)       // the exact "filter returns nothing" message

  // The filter uses the same engine linkage as the map layers; `engineBuildingOf` and
  // `engineBuildingConns` are defined above, next to `pandConns`.
  const geoIds = $derived(new Set((geo?.connections ?? []).map((conn) => String(conn.id))))
  // Connection -> neighbourhood, from `/geo.connections[].regionId`; the boundaries themselves are in
  // `/geo.regions[]` and are assigned server-side by the connection's coordinate.
  const regionOf = $derived.by(() => {
    const byConn = new Map()
    for (const conn of geo?.connections ?? []) if (conn.regionId) byConn.set(String(conn.id), String(conn.regionId))
    return byConn
  })
  const regions = $derived(geo?.regions ?? [])
  const regionIds = $derived(new Set(regions.map((region) => String(region.id))))
  const gcFacts = $derived(buildFacts({
    rows: data?.gridConnections ?? [], buildingOf: engineBuildingOf, loopOf, geoIds, regionOf,
  }))
  const loopIds = $derived(new Set(gcFacts.map((fact) => fact.loopId).filter(Boolean)))
  const presence = $derived(presenceOf(gcFacts, loopIds, regionIds))
  const filterMenuRows = $derived(filterMenu(presence))
  const pickers = $derived({ loops: filterLoops, manualSelected, manualDeselected, regions: filterRegions })
  const filterResult = $derived(applyFilters(gcFacts, activeFilters, pickers))
  const selectionIds = $derived(filterResult.ids)
  const filterPrompt = $derived(filterResult.promptKey ? t(filterResult.promptKey) : null)
  /** What the group results are named after: the active filters, in the order they were turned on. */
  const filterSummary = $derived(activeFilters.map((filter) => (filter.arg ? `${t(filterDef(filter.id).labelKey)}: ${filter.arg}` : t(filterDef(filter.id).labelKey))).join(' + '))

  /**
   * A filter that isn't allowed to return zero and does is NOT applied — the user gets the exact error
   * instead of an empty screen. `allowZero` is the one exception: while dragging a threshold, every
   * keystroke would otherwise revert, so the zero stands and only the message shows.
   */
  function commitFilters(next, allowZero = false) {
    const res = applyFilters(gcFacts, next, { loops: filterLoops, manualSelected, manualDeselected, regions: filterRegions })
    if (res.revertedKey && !allowZero) { filterError = t('filter.error.noResults'); return false }
    filterError = res.ids.length === 0 && res.revertedKey ? t('filter.error.noResults') : null
    activeFilters = next
    return true
  }
  // Picking any non-manual filter first clears the manual selection.
  function pickFilter(id, arg) {
    const key = arg ? `${id}:${arg}` : id
    if (activeFilters.some((filter) => activeKey(filter) === key)) return
    const def = filterDef(id)
    const base = id === 'MANUAL_SELECTION' ? [...activeFilters] : activeFilters.filter((filter) => filter.id !== 'MANUAL_SELECTION')
    commitFilters([...base, { id, arg, threshold: def.threshold?.initial }])
  }
  // Drop one filter, re-apply the rest from scratch (applyFilters always starts over).
  function removeFilter(key) {
    const next = activeFilters.filter((filter) => activeKey(filter) !== key)
    if (next.length === 0) { clearAllFilters(); return }
    commitFilters(next, true)
  }
  // Clears grid-loop/manual collections and turns off manual-selection mode.
  function clearAllFilters() {
    activeFilters = []; filterLoops = []; filterRegions = []; manualSelected = []; manualDeselected = []
    manualMode = false; filterError = null
    if (scopeSel?.kind === 'selection') { scopeSel = null; selectedGcId = null }
  }
  function setThreshold(key, value) {
    commitFilters(activeFilters.map((filter) => (activeKey(filter) === key ? { ...filter, threshold: value } : filter)), true)
  }
  // Toggles manual mode and, the first time, adds the MANUAL_SELECTION filter (which may return zero).
  function toggleManualMode() {
    manualMode = !manualMode
    if (manualMode && !activeFilters.some((filter) => filter.id === 'MANUAL_SELECTION')) {
      commitFilters([...activeFilters, { id: 'MANUAL_SELECTION' }], true)
    }
  }
  // Clears both manual collections and turns the filter off.
  function clearManualSelection() {
    manualSelected = []; manualDeselected = []; manualMode = false; filterError = null
    const next = activeFilters.filter((filter) => filter.id !== 'MANUAL_SELECTION')
    if (next.length === 0) clearAllFilters()
    else commitFilters(next, true)
  }

  /**
   * Which connections a click hit.
   *
   * Both branches are the engine now: `click.building.connIds` is what MapView put on the feature, and
   * since WP1 that comes from `/geo.buildings[].gridConnectionIds` — the same source as
   * `engineBuildingConns`. The lookup still goes first, because MapLibre hands composite properties back
   * as JSON text (see `connIdsOf` there) and this path is the unmangled one. Before WP1 the difference
   * was bigger: the feature then carried the static geojson's own `conn_ids`.
   */
  function clickedConnIds(click) {
    if (click.building) {
      const fromEngine = engineBuildingConns.get(String(click.building.pandid))
      return fromEngine?.length ? fromEngine : (click.building.connIds ?? []).map(String)
    }
    if (click.gcId) return [String(click.gcId)]
    return []
  }
  // One click toggles ALL connections of the clicked object; already-selected means deselect (into
  // manualDeselected, which subtracts on top of the other filters).
  function toggleManualIds(ids) {
    const currentlySelected = new Set(selectionIds)
    const wasSelected = ids.some((id) => currentlySelected.has(id))
    const selected = new Set(manualSelected), deselected = new Set(manualDeselected)
    for (const id of ids) { selected.delete(id); deselected.delete(id) }
    for (const id of ids) (wasSelected ? deselected : selected).add(id)
    manualSelected = [...selected]; manualDeselected = [...deselected]
    if (!activeFilters.some((filter) => filter.id === 'MANUAL_SELECTION')) {
      commitFilters([...activeFilters, { id: 'MANUAL_SELECTION' }], true)
    }
  }
  // Walk the clicked building's parent chain to its loop node and toggle it.
  function toggleLoopOfIds(ids) {
    const loop = ids.map((id) => loopOf(id)).find(Boolean)
    if (!loop) return
    const loops = new Set(filterLoops)
    if (loops.has(loop)) loops.delete(loop); else loops.add(loop)
    filterLoops = [...loops]
  }

  // Map click in FILTER mode: the manual picker first, then the loop picker; every other filter is
  // panel-only and a click does nothing.
  //
  // #155 — EHUBSELECTION IS NOW LITERALLY THIS SHARED CASE, not a copy of it. The hub used to have its own
  // handler that toggled `ehubState.members` straight from a click, beside a filter panel the hub had just
  // force-closed. The issue asks for the source's arrangement instead — the filter builds the selection and
  // the hub reads it (see the mirror below `selectionIds`) — so both modes register ONE function.
  function onFilterMapClick(click) {
    const ids = clickedConnIds(click)
    if (!ids.length) return
    if (manualMode) { toggleManualIds(ids); return }
    if (activeFilters.some((filter) => filter.id === 'GRIDTOPOLOGY_SELECTEDLOOP')) toggleLoopOfIds(ids)
  }
  registerMapClickHandler('FILTER', onFilterMapClick)
  registerMapClickHandler('EHUBSELECTION', onFilterMapClick)

  // Opening shows the panel and switches to FILTER mode; closing clears filters and returns to DEFAULT.
  //
  // #155 — THE FILTER BUTTON MUST WORK DURING EHUB MODE. Closing always fell back to DEFAULT; with a hub
  // standing that is wrong, because the hub is the mode you are in and the results panel should fall back to
  // the hub rather than to nothing. While SELECTING this button is unreachable (the bar is `inert`), so that
  // branch can no longer interrupt the selection.
  function toggleFilterPanel() {
    // #155: tijdens het AANWIJZEN is dit paneel het selectiegereedschap zelf. Het wegklikken zou de selectie
    // wissen én de kaartmodus op DEFAULT zetten, terwijl de band erboven nog om gebouwen vraagt — precies de
    // vastloper die de issue over de bovenbalk beschrijft. Het paneel toont daar dan ook geen ✕ (`closable`);
    // dit is het slot op de deur voor elke andere weg hierheen.
    if (ehubState.phase === 'SELECTING') return
    filterOpen = !filterOpen
    if (filterOpen) { clearMapSelection(); setUiMode('FILTER'); return }
    clearAllFilters()
    if (ehubState.phase === 'ACTIVE') { setUiMode('EHUB'); showHubScope() } else setUiMode('DEFAULT')
  }

  // >1 connection selected => an ad-hoc energy co-op over the selection (the engine's real collective
  // aggregation via POST /coop, not a sum of peaks); exactly 1 => that connection; 0 => the whole area.
  //
  // #155: this holds while a hub is being assembled too — the filter selection IS the hub-in-progress, and
  // the right-hand column shows what that group does. Only the label differs.
  $effect(() => {
    if (!filterOpen || !live) return
    const ids = selectionIds
    const label = ehubState.phase === 'SELECTING' ? t('ehub.selection.scopeLabel') : filterSummary
    if (ids.length > 1) { selectedGcId = null; scopeSel = { type: 'coop', id: label, ids, kind: 'selection' } }
    else if (ids.length === 1) { selectedGcId = ids[0]; scopeSel = { type: 'gc', id: ids[0] } }
    else if (scopeSel?.kind === 'selection') { selectedGcId = null; scopeSel = null }
  })

  /**
   * #155 — THE HUB'S MEMBERS ARE THE FILTER SELECTION, for as long as you are picking.
   *
   * One mirror instead of a second selection bookkeeping: the band counts `ehubState.members`, the map
   * outlines them, the left column's card lists them and `finalizeEnergyHubConfiguration` reads them — all
   * unchanged, only the SOURCE is the filter panel now.
   *
   * SELECTING only: once "Energiehub voltooien" is pressed the hub is fixed and a later filter action must
   * not rebuild it from underneath. That is what makes the filter button safe to use during EHub mode.
   */
  $effect(() => {
    if (ehubState.phase !== 'SELECTING') return
    const ids = [...selectionIds]
    untrack(() => { ehubState.members = ids })
  })

  // The energy-hub configurator has three modes: EHUBSELECTION (pick buildings for the hub — shares
  // FILTER's click case), EHUB (the dashboard; the map click case is deliberately empty), and
  // CAPACITY_SHARING_SELECTION (pick two connections for a contract). State lives in lib/ehub.svelte.ts;
  // this file only wires it to the map, the engine and the results panel.
  const gcOptions = $derived((data?.gridConnections ?? []).map((conn) => ({ id: conn.id, type: conn.type })))

  /** Fetches the capacity-sharing controls (with their source ranges) and the contracts already in place. */
  async function refreshCapacitySharing(seedControls = false) {
    if (!live) { ehubState.error = { key: 'ehub.error.offline' }; return }
    try {
      const sharing = await getCapacitySharing(dataset)
      if (seedControls || ehubState.controls.length === 0) applyControls(sharing.controls ?? [])
      ehubState.contracts = sharing.contracts ?? []
      ehubState.flows = sharing.flows ?? []
      ehubState.hasContracts = !!sharing.hasContracts
    } catch {
      ehubState.error = { key: 'ehub.error.offline' }
    }
  }

  // `ehubState.open` means the energy-hub type is selected (the hub content is a context card under the
  // type buttons, not a floating panel). Opening it clears the filter and map selection and refreshes
  // capacity sharing; closing it resets the hub back to DEFAULT.
  function setEHubOpen(on) {
    if (ehubState.open === !!on) return
    ehubState.open = !!on
    if (ehubState.open) {
      // #155: the filter is NOT closed here any more. This used to read `if (filterOpen) toggleFilterPanel()`
      // with the reason "filter and hub both live on the left; only one open at a time" — true when each
      // claimed its own fixed spot on the same edge. They now sit in one column, one above the other
      // (`.left-overlay-stack`), and the filter IS the hub's selection tool.
      //
      // AND `clearMapSelection()` IS NOT UNCONDITIONAL ANY MORE. It nulls `scopeSel`, which is what the
      // results column reads. That was right while opening this card always meant "start fresh"; since #155
      // you can leave the card for another type WITHOUT leaving the hub, so coming back ran this line and
      // threw the column from the hub's collective figures back to the whole model's. With a hub standing,
      // re-opening its card re-asserts the hub scope instead of clearing it.
      //
      // A self-drawn asset still survives the trip either way: its settings page is the reason it is
      // selected, and picking the hub type should not throw that away.
      if (ehubState.phase === 'ACTIVE') showHubScope()
      else if (!isCustomAsset(selectedGcId)) clearMapSelection()
      refreshCapacitySharing(true)
      return
    }
    // #155 — EEN ANDER TYPE KIEZEN IS NIET DE HUB VERLATEN. "Als ik mijn E-hub heb gemaakt moet ik naar een
    // ander tabblad kunnen zonder uit de Ehub gegooid te worden." Tot deze wijziging viel élke manier om de
    // E-hub-kaart te verlaten hier op `exitEnergyHub()`, dus één klik op Elektriciteit sloopte de hub. Met een
    // STAANDE hub sluit dit alleen de kaart: de hub blijft, en de linkerkolom tekent voortaan zijn schuiven
    // (zie `hubSliders`). Weggaan doe je met "Terug naar Hoofdscherm" of met Annuleren — die roepen
    // `exitEnergyHub` rechtstreeks aan.
    if (ehubState.phase !== 'ACTIVE') exitEnergyHub()
  }
  /** Switches to the energy-hub type and back. */
  function toggleEHubType() { setEHubOpen(!ehubState.open) }

  /**
   * What the results column shows while the hub stands: the COLLECTIVE run over its members — plus the hub's
   * own slider connections.
   *
   * Those last are not an arbitrary addition. The solar park, wind park and battery that the collective hub
   * sliders drive hang off their own connections (`EnergyHub * slider`, created by the loader). Leave them
   * out of the group and opening the hub's solar slider changes nothing in the picture you are looking at.
   * The source solves it the same way: `f_addSliderEAGridConnections` adds them to the hub co-op. Only ACTIVE
   * ids travel (the engine serves them that way): a paused connection is not in `c_gridConnections` and a
   * co-op read over it answers 400.
   */
  const hubScopeIds = $derived([...ehubState.members, ...hubSliderGcIds.filter((id) => !ehubState.members.includes(id))])
  function showHubScope() {
    selectedGcId = null
    scopeSel = live && ehubState.members.length >= 2
      ? { type: 'coop', id: 'ehub', ids: hubScopeIds, kind: 'hub' }
      : null
  }

  /**
   * #155 — fetch the hub's sliders. Once per hub composition, and again after every edit: these readings are
   * derived numbers, so "what share of the houses in this hub has a heat pump" moves the moment the engine
   * converts one. Without an engine the endpoint does not exist and the card says so.
   */
  async function refreshHubCatalog() {
    if (!live || ehubState.members.length < 2) { hubCatalog = null; hubSliderGcIds = []; return }
    try {
      const cat = await getCatalog(dataset, ehubState.members)
      hubCatalog = cat
      hubSliderValues = initSliderValues(cat)
      hubSliderGcIds = cat.sliderGcIds ?? []
    } catch (e) {
      hubCatalog = null
      hubSliderGcIds = []
      ehubState.error = { key: 'ehub.error.request', detail: e.message }
    }
  }

  /**
   * Does a hub stand AND is a slider type chosen? Then the left column draws the HUB's sliders.
   *
   * Deliberately WITHOUT `hubCatalog` in the condition: while it is still in flight the card should say it is
   * fetching, not quietly fall back to the whole model's sliders — those look identical and would act on
   * something else entirely.
   */
  const hubSliders = $derived(ehubState.phase === 'ACTIVE' && !ehubState.open)
  /**
   * Does a hub EXIST — being assembled or standing? Not the same question as "is its card the visible type"
   * (`ehubState.open`), which is only about the left column. Everything that belongs to the hub itself — its
   * outline on the map, its sliders, its results — keys off this, so leaving the card for another type
   * changes what you SEE in the left column and nothing else.
   */
  const hubStanding = $derived(ehubState.phase !== 'IDLE')
  /** Where a slider edit goes: the hub, or the whole model (null). */
  const sliderScopeIds = $derived(hubSliders && hubCatalog ? ehubState.members : null)

  /**
   * Begins building selection for the hub.
   *
   * #155 — THE FILTER OPENS WITH IT, AND MANUAL IS OFF. "De filtermodus moet ook automatisch geactiveerd
   * worden en gebruikt worden voor het selecteren van de huizen/bedrijven. (…) De knop Handmatige selectie in
   * het filterkader moet de handmatige selectie activeren, dus handmatig selecteren moet niet meteen mogelijk
   * zijn als je begint met het maken van een energiehub." So: start clean, panel open, `manualMode` off — it
   * turns on when the user presses Handmatige selectie, which `toggleManualMode` already does.
   */
  function startEnergyHubConfiguration() {
    clearAllFilters()                 // wist ook de lus-, buurt- en handmatige verzamelingen én manualMode
    ehubState.members = []
    ehubState.phase = 'SELECTING'
    ehubState.error = null
    filterOpen = true
    setUiMode('EHUBSELECTION')
  }
  // Moves from selection to the active hub dashboard once at least two members are picked. The filter panel
  // closes with it: it was the tool that pointed the hub out, and the hub now stands. `clearAllFilters` runs
  // AFTER the phase change — before it, the mirror above would still drain the members.
  function finalizeEnergyHubConfiguration() {
    if (ehubState.members.length < 2) { ehubState.error = { key: 'ehub.selection.needTwo' }; return }
    ehubState.phase = 'ACTIVE'
    setUiMode('EHUB')
    filterOpen = false
    clearAllFilters()
    showHubScope()
    // De schuiven van deze hub ophalen; als ze binnen zijn draagt de kolom ook de eigen slider-aansluitingen
    // van de hub, dus daarna de scope nog eens zetten.
    refreshHubCatalog().then(showHubScope)
  }
  /**
   * Back to selection, keeping the current members.
   *
   * "Keeping" is literally the filter since #155: the members go back into the panel as a manual selection,
   * so you see them listed, can untick them and can click new ones in. Without that seeding, reconfiguring
   * would start from an empty selection and the members would be exactly what you lost.
   */
  function reconfigureEnergyHub() {
    const keep = [...ehubState.members]
    hubCatalog = null                 // hoort bij de oude samenstelling; komt terug bij Voltooien
    hubSliderGcIds = []
    clearAllFilters()
    manualSelected = keep
    ehubState.phase = 'SELECTING'
    filterOpen = true
    setUiMode('EHUBSELECTION')
    if (keep.length) commitFilters([{ id: 'MANUAL_SELECTION' }], true)
    scopeSel = null
  }
  // Resets everything back to DEFAULT.
  function exitEnergyHub() {
    ehubState.phase = 'IDLE'
    ehubState.open = false
    ehubState.members = []
    ehubState.tab = 'HUB'
    hubCatalog = null
    hubSliderValues = {}
    hubSliderGcIds = []
    resetCapacitySharingSettings()
    // Het paneel dat de hub samenstelde hoort met de hub mee te verdwijnen (#155).
    if (filterOpen) { filterOpen = false; clearAllFilters() }
    setUiMode('DEFAULT')
    if (scopeSel?.kind === 'hub') { scopeSel = null; selectedGcId = null }
  }

  // Opens the capacity-sharing modal, pre-filling the receiving connection from an already-selected
  // building, if any.
  function openNfatoSettings() {
    ehubState.tab = 'NFATO'
    ehubState.error = null
    if (!ehubState.recievingGC && selectedGcId) ehubState.recievingGC = selectedGcId
    setUiMode('CAPACITY_SHARING_SELECTION')
  }
  // Cancels the modal and resets capacity-sharing state.
  function cancelNfato() {
    resetCapacitySharingSettings()
    setUiMode(ehubState.phase === 'ACTIVE' ? 'EHUB' : 'DEFAULT')
  }

  /** Maps an engine refusal to a table row; the literal message travels along as detail. */
  function ehubErrorFor(refusal) {
    const key = refusal.kind === 'capacity' ? 'ehub.error.capacity'
      : refusal.kind === 'guard' ? 'ehub.error.needTwo'
        : 'ehub.error.request'
    return { key, detail: refusal.error }
  }

  // Runs the three validation guards first (see validateContract), then a single POST that both commits
  // the contract and recomputes.
  async function confirmCapacitySharing() {
    const bad = validateContract()
    if (bad) { ehubState.error = bad; return }
    if (!live) { ehubState.error = { key: 'ehub.error.offline' }; return }
    const pair = { receiving: ehubState.recievingGC, sending: ehubState.sendingGC }
    ehubState.busy = true
    busy = true
    try {
      const response = await postCapacitySharing(dataset, contractRequest())
      if (!response.ok) { ehubState.error = ehubErrorFor(response); return }
      ehubState.contracts = response.contracts ?? []
      ehubState.flows = response.flows ?? []
      ehubState.hasContracts = !!response.hasContracts
      if (response.results) {
        data = response.results
        if (catalog) catalog.scenario = response.results.scenario
      }
      resetCapacitySharingSettings()
      setUiMode(ehubState.phase === 'ACTIVE' ? 'EHUB' : 'DEFAULT')
      viewContractPair(pair.receiving, pair.sending)       // show the new flows immediately
    } catch (err) {
      ehubState.error = { key: 'ehub.error.request', detail: err.message }
    } finally {
      ehubState.busy = false
      busy = false
    }
  }

  // Clears every active capacity-sharing contract.
  async function removeAllCapacitySharing() {
    if (!live) { ehubState.error = { key: 'ehub.error.offline' }; return }
    ehubState.busy = true
    busy = true
    try {
      const response = await postCapacitySharing(dataset, { action: 'clear' })
      if (!response.ok) { ehubState.error = ehubErrorFor(response); return }
      ehubState.contracts = response.contracts ?? []
      ehubState.flows = response.flows ?? []
      ehubState.hasContracts = !!response.hasContracts
      if (response.results) {
        data = response.results
        if (catalog) catalog.scenario = response.results.scenario
      }
      if (scopeSel?.kind === 'contract') { scopeSel = null; selectedGcId = null }
    } catch (err) {
      ehubState.error = { key: 'ehub.error.request', detail: err.message }
    } finally {
      ehubState.busy = false
      busy = false
    }
  }

  /** Shows both parties of a contract as one group — the engine sums them collectively (POST /coop). */
  function viewContractPair(receivingId, sendingId) {
    if (!live || !receivingId || !sendingId || receivingId === sendingId) return
    selectedGcId = null
    scopeSel = { type: 'coop', id: `${sendingId} → ${receivingId}`, ids: [receivingId, sendingId], kind: 'contract' }
  }

  // (The separate EHUBSELECTION click handler that stood here is gone — #155. It set `ehubState.members`
  //  straight from a map click, beside a filter panel the hub had just slammed shut. The registration now
  //  sits with FILTER itself: one function, two modes, and the mirror under `selectionIds` turns that
  //  selection into the members. See `onFilterMapClick` above.)

  // First click picks the receiver, second the sender; picking the sender returns the mode to DEFAULT.
  registerMapClickHandler('CAPACITY_SHARING_SELECTION', (click) => {
    const ids = clickedConnIds(click)
    const id = ids.find((gcId) => gcIds.has(gcId)) ?? null
    if (pickCapacitySharingGc(id) === 'sending') setUiMode('DEFAULT')
  })

  //
  const customGcDrawing = $derived(
    customGcState.mode
      ? {
        mode: customGcState.mode,
        kind: customGcState.kind,
        phase: customGcState.phase,
        vertices: customGcState.vertices,
        preview: previewRing(),
      }
      : null)

  const customGcSettings = $derived(
    isCustomAsset(selectedGcId) && customGcState.settings?.id === selectedGcId ? customGcState.settings : null)

  const customGcAwaitingResults = $derived(
    live && isCustomAsset(selectedGcId) && !(data?.gridConnections ?? []).some((g) => g.id === selectedGcId))
  const customGcName = $derived(
    customGcState.assets.find((a) => a.id === selectedGcId)?.name ?? selectedGcId ?? '')

  $effect(() => {
    const id = selectedGcId
    if (!live || !id || !isCustomAsset(id)) return
    if ((data?.gridConnections ?? []).some((g) => g.id === id) && scopeSel?.id !== id) scopeSel = { type: 'gc', id }
  })

  async function afterCustomGcChange(response, unrunId) {
    applyServerState(response)
    if (response?.scenario && catalog) catalog.scenario = response.scenario
    markUnrun(unrunId)
    const [freshGeo, freshCatalog] = await Promise.all([
      getGeo(dataset).catch(() => null),
      getCatalog(dataset).catch(() => null),
    ])
    if (freshGeo) geo = freshGeo
    if (freshCatalog) {
      catalog = freshCatalog
      sliderValues = initSliderValues(freshCatalog)
    }
  }

  async function runCustomGc(work, unrunId) {
    if (customGcState.busy) return
    customGcState.busy = true
    customGcState.error = null
    try {
      await afterCustomGcChange(await work(), unrunId)
      return true
    } catch (e) {
      customGcState.error = tf('customgc.err.failed', { message: e?.message ?? String(e) })
      return false
    } finally {
      customGcState.busy = false
    }
  }

  function selectNewCustomGc(response) {
    const id = response?.settings?.id
    if (!id) return
    applyServerState(response)
    buildingSel = null
    onMapSelect(id)
  }

  registerMapClickHandler('ADD_CUSTOMGC', (p) => {
    if (customGcState.phase === 'polygon') {
      addVertex(p.lngLat.lat, p.lngLat.lng)
      return
    }
    if (!p.nodeId) return
    const kind = customGcState.kind
    const first = customGcState.vertices[0]
    const where = isSingleClick(kind)
      ? { lat: first?.lat ?? p.lngLat.lat, lon: first?.lng ?? p.lngLat.lng }
      : { polygon: customGcState.vertices.flatMap((v) => [v.lat, v.lng]) }
    const gridNodeId = p.nodeId
    runCustomGc(async () => {
      const response = await addCustomGc(dataset, kind, gridNodeId, where)
      stopDrawing()
      selectNewCustomGc(response)
      return response
    }, '(custom-gc:add)')
  })

  registerMapClickHandler('REMOVE_CUSTOMGC', (p) => {
    const id = [p.gcId, ...clickedConnIds(p)].find((x) => isCustomAsset(x)) ?? null
    if (!id) { stopDrawing(); return }
    runCustomGc(async () => {
      const response = await removeCustomGc(dataset, id)
      stopDrawing()
      clearMapSelection()
      return response
    }, '(custom-gc:remove)')
  })

  function finishCustomGcPolygon() {
    finishPolygon()
  }

  function removeAllCustomGc() {
    runCustomGc(async () => {
      const response = await removeAllCustomGcs(dataset)
      stopDrawing()
      clearMapSelection()
      return response
    }, '(custom-gc:remove-all)')
  }

  function commitCustomGcValue(controlId, value) {
    const id = customGcState.settings?.id
    if (!id) return
    runCustomGc(() => applyCustomGcValues(dataset, id, { [controlId]: value }), `(custom-gc:${controlId})`)
  }

  async function loadCustomGcs(id) {
    try {
      applyServerState(await getCustomGcs(dataset, id))
    } catch { }
  }

  $effect(() => {
    const id = selectedGcId
    if (!live) return
    if (id && isCustomAsset(id)) {
      if (customGcState.settings?.id !== id) loadCustomGcs(id)
    } else if (customGcState.settings) {
      customGcState.settings = null
    }
  })

  /** Buildings the hub members belong to — the map outlines all of them during EHUBSELECTION. */
  const ehubPandIds = $derived.by(() => {
    if (ehubState.members.length === 0) return []
    const pandIds = new Set()
    for (const id of ehubState.members) { const buildingId = engineBuildingOf.get(id); if (buildingId) pandIds.add(buildingId) }
    return [...pandIds]
  })

  /** The buildings the current filter selection covers — the map outlines all of them, not just one. */
  const selectedPandIds = $derived.by(() => {
    if (!filterOpen || selectionIds.length === 0) return []
    const pandIds = new Set()
    for (const id of selectionIds) { const buildingId = engineBuildingOf.get(id); if (buildingId) pandIds.add(buildingId) }
    return [...pandIds]
  })

  /** The two connections of an in-progress capacity-sharing pick (receiver + sender). */
  const nfatoIds = $derived([ehubState.recievingGC, ehubState.sendingGC].filter(Boolean))
  const nfatoPandIds = $derived.by(() => {
    const pandIds = new Set()
    for (const id of nfatoIds) { const buildingId = engineBuildingOf.get(id); if (buildingId) pandIds.add(buildingId) }
    return [...pandIds]
  })

  /**
    * The selected transformer node, for the map. `scopeSel` is the only place this is tracked, so it's
    * also the source; live mode only, since there's no /scope without an engine.
    */
  const selectedNodeId = $derived(scopeSel?.type === 'node' ? scopeSel.id : null)
  // A STANDING HUB STAYS OUTLINED ON THE MAP, whichever type is chosen. These two branches used to be gated
  // on `ehubState.open` — "is the E-hub card the visible type" — which is a fact about the LEFT COLUMN, not
  // about whether a hub exists. Since #155 let you leave the card without leaving the hub, that gate made the
  // members lose their colour the moment you clicked Elektriciteit and get it back when you clicked E-hub.
  // `hubStanding` is the real question, and it is the same one the sliders and the results column ask.
  const mapSelectionScope = $derived(hubStanding && nfatoIds.length
    ? { pandid: null, pandids: nfatoPandIds, gcIds: nfatoIds, activeGcId: ehubState.sendingGC ?? ehubState.recievingGC }
    : hubStanding && ehubState.members.length
      ? { pandid: null, pandids: ehubPandIds, gcIds: ehubState.members, activeGcId: null }
      : filterOpen && selectionIds.length
        ? { pandid: null, pandids: selectedPandIds, gcIds: selectionIds, activeGcId: null }
        : buildingSel
      ? { pandid: buildingSel.pandid, pandids: [String(buildingSel.pandid)], gcIds: buildingSel.knownIds, activeGcId: buildingSel.index > 0 ? (buildingSel.connIds[buildingSel.index - 1] ?? null) : null }
      : { pandid: null, pandids: [], gcIds: [], activeGcId: null })
  // `gcIds` above is only filled by a building/filter/hub selection. A bare click on a connection only
  // sets `selectedGcId`, which never reached the map — so a clicked solar/wind/battery/charger asset
  // wouldn't light up even though a building would. It rides along separately here so the existing
  // layers (rings, building fill) keep their own source and only the asset dots read it.
  const mapSelection = $derived({ ...mapSelectionScope, nodeId: selectedNodeId, gcId: selectedGcId })
  // Transformer load for map colouring, from the bulk results scalars: worst peak (offtake or
  // |feed-in|) over capacity; null without capacity or a computed result.
  const nodeLoads = $derived.by(() => {
    const out = {}
    for (const node of data?.gridNodes ?? []) {
      const cap = node.capacity_kW ?? 0
      out[node.id] = cap > 0 && (node.peakLoad_kW != null || node.peakFeedin_kW != null)
        ? Math.max(node.peakLoad_kW ?? 0, -(node.peakFeedin_kW ?? 0), 0) / cap
        : null
    }
    return out
  })

  // Baseline for scenario comparison: the KPIs of "Huidige situatie" (current situation) per dataset.
  // Captured from the same read as the results column itself (see the $effect below) so the column's
  // numbers and its deltas never come from two different APIs. Idempotent and keyed per dataset, so a
  // duplicate or overtaken read can't corrupt it; it survives a scenario switch.
  let baselines = $state({})
  function captureBaseline(datasetId, result) {
    if (!result || result.scenario !== 'Huidige situatie' || !result.kpis) return
    // Area only: since the map-click scope migration the column also reads single connections and
    // building totals, which carry the same KPI keys — without this guard the next map click during
    // "Huidige situatie" would overwrite the area baseline with one connection's. The static snapshot
    // has no scope block and IS the area, hence the default.
    if ((result.scope?.kind ?? 'model') !== 'model') return
    // untrack: this reads `baselines` to copy it and writes it back. A plain reactive read would
    // register a dependency on the very state it changes — an infinite update loop. The function must
    // be safe to call directly since the read now comes from one place.
    untrack(() => { baselines = { ...baselines, [datasetId]: result.kpis } })
  }
  const baseline = $derived(baselines[dataset] ?? null)

  // One re-read point instead of five. `data` gets a NEW object on every recompute (load, slider,
  // scenario, company change, capacity sharing), so that object IS the "the engine has computed" signal
  // every write path funnels through. Both servers share the same in-process engine, so what POST
  // /values just returned is already available here. Without a live engine there is no typesafe API:
  // `data` is the static snapshot, which shares the same field names and passes through unchanged.
  //
  // The column keeps showing its previous numbers until this read lands, even though `busy` already
  // clears when POST /values finishes — so the "computing" indicator stays up until the column has its
  // own numbers (see the `busy` prop below).
  let resultsPending = $state(false)
  // Which scope the column reads. A single connection and a building total are the same charts over a
  // different rapid-run — the column doesn't change, only what it describes. A transformer has no
  // rapid-run object and keeps the old panel instead.
  const resultsScope = $derived.by(() => {
    const sel = scopeSel
    if (!live || !sel) return null
    if (sel.type === 'gc') return { kind: 'gc', id: sel.id }
    if (sel.type === 'coop' && (sel.ids?.length ?? 0) >= 2) return { kind: 'coop', id: sel.id, ids: sel.ids }
    return null
  })
  $effect(() => {
    const snapshot = data
    const datasetId = dataset
    const isLive = live
    const scope = resultsScope
    if (!snapshot) { results = null; resultsPending = false; return }
    if (!isLive) { results = snapshot; captureBaseline(datasetId, snapshot); resultsPending = false; return }
    let cancelled = false
    resultsPending = true
    getResultsData(datasetId, scope ?? undefined)
      .then((result) => {
        // Outside the cancel guard on purpose: the baseline capture is idempotent (per dataset, only
        // from a current-situation read), so a read that gets overtaken by a fast follow-up recompute
        // must still capture it — otherwise the shared-link flow, which applies a Custom state right
        // after the first load, would lose the current-situation baseline and every delta would
        // silently disappear.
        captureBaseline(datasetId, result)
        if (!cancelled) results = result
      })
      .catch((err) => { if (!cancelled) console.error('[results-data] read failed', err) })
      // Only the still-valid read may clear the busy flag — an overtaken read finishing later would
      // otherwise report "done" while its successor is still in flight.
      .finally(() => { if (!cancelled) resultsPending = false })
    return () => { cancelled = true }
  })

  // Writes dataset + scenario + slider values to the URL hash so the current view is shareable. Reads
  // state, writes only history (not state) — so no effect loop.
  $effect(() => {
    const datasetId = dataset
    const scenario = catalog?.scenario
    const sliderState = sliderValues
    const params = new URLSearchParams()
    params.set('ds', datasetId)
    if (scenario) params.set('sc', scenario)
    if (sliderState && Object.keys(sliderState).length) params.set('s', encodeURIComponent(JSON.stringify(sliderState)))
    const newHash = '#' + params.toString()
    if (location.hash !== newHash) history.replaceState(null, '', newHash)
  })

  function initSliderValues(catalogData) {
    const values = {}
    for (const tab of catalogData.tabs) for (const group of tab.groups) for (const slider of group.sliders) values[slider.id] = slider.value
    return values
  }

  // Load a dataset: try the live engine first (catalog + results); fall back to the static snapshot.
  async function loadDataset(datasetId, cancelled) {
    loading = true
    error = null
    selectedGcId = null
    scopeSel = null
    // A dataset switch is a full model reload, so every filter collection resets with it — otherwise
    // loop ids and manual picks from the previous project would match nothing and the next filter would
    // be rejected by the zero-result guard.
    activeFilters = []
    filterLoops = []
    filterRegions = []
    manualSelected = []
    manualDeselected = []
    manualMode = false
    filterError = null
    // Same for the energy hub: members and any in-progress contract pick belong to the previous project.
    // Contracts themselves belong to that project's session (the server keeps one per dataset), so
    // they're re-fetched after the load rather than discarded.
    ehubState.phase = 'IDLE'
    ehubState.open = false
    ehubState.members = []
    ehubState.tab = 'HUB'
    ehubState.recievingGC = null
    ehubState.sendingGC = null
    // De hub-catalogus hoort bij de leden van het VORIGE project (#155): andere aansluiting-ids, ander model.
    hubCatalog = null
    hubSliderValues = {}
    hubSliderGcIds = []
    ehubState.contracts = []
    ehubState.flows = []
    ehubState.hasContracts = false
    ehubState.error = null
    geo = null
    net = null
    chargers = null
    congestie = null
    storingen = null
    feeders = null
    // Electricity grid: static layer (grid reconstruction, bounded to the area); non-blocking.
    fetch(`data/${datasetId}.net.geojson`, { cache: 'no-store' })
      .then((response) => (response.ok ? response.json() : null))
      .then((json) => { if (!cancelled() && json) net = json })
      .catch(() => {})
    // Public EV chargers (Open Charge Map): static layer.
    fetch(`data/${datasetId}.chargers.geojson`, { cache: 'no-store' })
      .then((response) => (response.ok ? response.json() : null))
      .then((json) => { if (!cancelled() && json) chargers = json })
      .catch(() => {})
    // Grid congestion (national capacity map): feeder-area choropleth, static layer.
    fetch(`data/${datasetId}.congestie.geojson`, { cache: 'no-store' })
      .then((response) => (response.ok ? response.json() : null))
      .then((json) => { if (!cancelled() && json) congestie = json })
      .catch(() => {})
    // Grid outages (Liander iStoringen, PC4, rolling 12mo): static layer.
    fetch(`data/${datasetId}.storingen.geojson`, { cache: 'no-store' })
      .then((response) => (response.ok ? response.json() : null))
      .then((json) => { if (!cancelled() && json) storingen = json })
      .catch(() => {})
    // Feeder areas (bottom-up from the building→transformer linkage): static layer, refreshable.
    fetch(`data/${datasetId}.feeders.geojson`, { cache: 'no-store' })
      .then((response) => (response.ok ? response.json() : null))
      .then((json) => { if (!cancelled() && json) feeders = json })
      .catch(() => {})
    try {
      const [catalogData, initialResults] = await Promise.all([getCatalog(datasetId), getResults(datasetId)])
      if (cancelled()) return
      // The standings the engine currently holds — kept aside because the hash-apply step below diffs
      // against them.
      const engineValues = initSliderValues(catalogData)
      catalog = catalogData
      sliderValues = engineValues
      data = initialResults
      live = true
      // Grid topology for the map — optional, non-blocking (a geo failure must not break the app).
      getGeo(datasetId).then((geoData) => { if (!cancelled()) geo = geoData }).catch(() => {})
      getCustomGcs(datasetId).then((response) => { if (!cancelled()) applyServerState(response) }).catch(() => {})
      // This project's capacity-sharing state (controls + contracts) — also non-blocking.
      getCapacitySharing(datasetId).then((sharing) => {
        if (cancelled()) return
        applyControls(sharing.controls ?? [])
        ehubState.contracts = sharing.contracts ?? []
        ehubState.flows = sharing.flows ?? []
        ehubState.hasContracts = !!sharing.hasContracts
      }).catch(() => {})
      // Apply the shared URL state once, but only the DIFFERENCE against what the engine already holds:
      // the $effect further down continuously writes the current standings to the hash, so after an
      // ordinary reload the hash already matches the engine — posting it back unchanged would cost a
      // full rapid run and, on the businesspark scenario branch, load a fresh model that drops the
      // session's capacity-sharing contracts and baselines. A real share link from someone else still
      // differs and is applied as before; only refreshing your own session is now a no-op.
      const hashState = pendingHashApply
      pendingHashApply = null
      if (hashState) {
        const body = {}
        if (hashState.scenario && hashState.scenario !== catalogData.scenario) body.scenario = hashState.scenario
        if (hashState.sliders) {
          const changedValues = {}
          for (const [id, value] of Object.entries(hashState.sliders)) {
            // Skip ids this catalog no longer serves; standings that already match need no reapplying.
            if (id in engineValues && !Object.is(engineValues[id], value)) changedValues[id] = value
          }
          // On a scenario switch ALL values go along: the scenario moves the sliders itself, so a difference
          // taken before that switch says nothing about what still needs adjusting after the presets land.
          if (body.scenario) Object.assign(changedValues, hashState.sliders)
          if (Object.keys(changedValues).length) body.values = changedValues
        }
        if (body.scenario || body.values) {
          postValues(datasetId, body).then(async (recomputed) => {
            if (cancelled()) return
            data = recomputed
            try {
              const freshCatalog = await getCatalog(datasetId)
              if (!cancelled()) { catalog = freshCatalog; sliderValues = initSliderValues(freshCatalog) }
            } catch { /* ignore */ }
          }).catch(() => {})
        }
      }
    } catch {
      // Engine server not running -> static snapshot, read-only.
      try {
        const response = await fetch(`data/${datasetId}.json`, { cache: 'no-store' })
        if (!response.ok) throw new Error(`${response.status} ${response.statusText}`)
        const snapshot = await response.json()
        if (cancelled()) return
        data = snapshot
        catalog = null
        live = false
        // Static map topology (optional, non-blocking) so the map still appears without an engine.
        fetch(`data/${datasetId}.geo.json`, { cache: 'no-store' })
          .then((response) => (response.ok ? response.json() : null))
          .then((json) => { if (!cancelled() && json) geo = json })
          .catch(() => {})
      } catch (err) {
        if (!cancelled()) { error = err.message; data = null }
      }
    } finally {
      if (!cancelled()) loading = false
    }
  }

  $effect(() => {
    const datasetId = dataset
    try { localStorage.setItem('lux-dataset', datasetId) } catch { /* ignore */ }
    let cancelled = false
    loadDataset(datasetId, () => cancelled)
    return () => { cancelled = true }
  })

  // Remember the basemap choice across reloads; 'kaart' already follows the theme (see resolvedBasemap).
  $effect(() => { const value = basemap; try { localStorage.setItem('lux-basemap', value) } catch { /* ignore */ } })

  // The header can wrap to two rows on a narrow window, which changes every fixed size below it. This
  // effect only reads the <header> element's own height and writes it (+13px) to --lux-header-gap on
  // <html>; --lux-header-offset derives from that. Without the observer the flat fallback in
  // lux-tokens.css is used. The same observer also decides which logos fit — see the drop-order comment
  // near HEADER_FIT_MARGIN below — so one measurement drives both the height token and the logo decision.
  $effect(() => {
    if (typeof ResizeObserver === 'undefined') {
      // No observer, no measurement: fall back to the old behaviour (two rows are allowed) rather than
      // letting a nowrap row run off the screen unmeasured.
      headerWrap = true
      return
    }
    const header = document.querySelector('header')
    if (!header) return
    const apply = () => {
      const height = Math.round(header.getBoundingClientRect().height)
      if (height > 0) document.documentElement.style.setProperty('--lux-header-gap', `${height + 13}px`)
      fitHeader(header)
    }
    untrack(() => apply())
    const observer = new ResizeObserver(apply)
    observer.observe(header)
    return () => { observer.disconnect(); document.documentElement.style.removeProperty('--lux-header-gap') }
  })

  // The bar is always the full width of the window, so the observer above only ever fires on a RESIZE.
  // What it cannot see is the CONTENT of the row getting wider or narrower on its own: the NL->EN switch
  // makes labels longer, the sun clock appears next to the sun switch, legend and sun disappear with the
  // map or during the company portal, and the "static data" warning comes and goes with the engine. This
  // sibling effect re-runs the same fit after any of those, one frame later — by then the new widths are
  // laid out and getBoundingClientRect tells the truth.
  $effect(() => {
    void live; void geo; void portalOpen; void sunClock.enabled; void langState.current
    if (typeof requestAnimationFrame === 'undefined') return
    const frameId = requestAnimationFrame(() => {
      const header = document.querySelector('header')
      if (header) fitHeader(header)
    })
    return () => cancelAnimationFrame(frameId)
  })

  // --- STAGED INPUTS. Touching a slider or picking a scenario no longer runs the engine: every edit is
  // collected here and nothing reaches the model until the results column's Calculate band is pressed.
  // That sends ONE POST /values {scenario?, values?} — the server applies the scenario's presets first and
  // the manual values on top, then does a single batched rapid run (CatalogServer.handleValues step 3).
  let stagedValues = $state({})     // sliderId -> value, waiting for the Calculate band
  let stagedScenario = $state(null) // scenario name, waiting for the same press
  const staged = $derived(Object.keys(stagedValues).length + (stagedScenario ? 1 : 0))

  // What the Calculate button counts, which is NOT `staged`. The button offers itself once something has
  // changed that the on-screen picture hasn't been through a year run with. `staged` can't answer that —
  // it counts edits that haven't reached the model yet, and a released slider reaches it at once
  // (`onSliderCommit` applies it through the cheap no-recompute route and un-stages it in the same
  // breath), so `staged` is back to 0 the instant you let go while the charts still show the old year.
  // This set is the honest one: every edit goes in, and only a completed run empties it. Ids rather than
  // a counter, so dragging the same slider four times still reads "1 change not simulated yet".
  let unrunIds = $state(new Set())
  const unrun = $derived(unrunIds.size)
  /** `id` is a slider id, or SCENARIO_EDIT for a scenario pick — one thing changed, one entry. */
  const SCENARIO_EDIT = '(scenario)'
  function markUnrun(id) {
    if (unrunIds.has(id)) return
    const next = new Set(unrunIds)
    next.add(id)
    unrunIds = next
  }

  // The Calculate band is its own module under the header (components/calcbar/), fed `unrun`, `busy` and
  // `runCalculation` directly rather than routed through ResultsPanel. The condition below picks the
  // screens it may appear on: the engine has answered, the first read has landed, and the right rail is
  // showing the results column — not the transformer detail panel, and not the company portal (which has
  // its own calculate button). Whether it actually shows anything on those screens is the module's own
  // call, off `unrun` and its own states — a "done" state that outlives the last unrun edit needs to
  // survive past when this condition would otherwise take the module down.
  const showCalcBar = $derived(!!(
    live && !error && !loading && data && results
    && !(scopeSel?.type === 'node')
    && !(companyAvailable && rightView === 'company')
  ))

  // Track a slider locally while dragging; the engine is only called on release (oncommit), or a drag
  // would restate the model dozens of times.
  //
  // #155 — WHICH CONNECTIONS A PARKED EDIT BELONGS TO. An edit always belongs to exactly one scope: while a
  // hub stands and a slider type is chosen the model's sliders are unreachable, and vice versa, so they
  // cannot mix. This remembers which side the parked work came from, so "Jaar doorrekenen" sends it back to
  // the same catalog.
  let stagedScopeIds = $state(null)

  function onSliderInput(id, value) {
    stagedValues = { ...stagedValues, [id]: value }
    stagedScopeIds = sliderScopeIds
    markUnrun(id)
  }

  // On release the engine applies the value and reports back the resulting standings — nothing here
  // predicts or normalises, the sliders take whatever the engine says. That matters for the vehicle mix
  // specifically: moving the electric share makes the source convert vehicles, and which fuel yields
  // (and whether the requested percentage is even reachable — a fleet counts whole vehicles) is the
  // engine's call, not the UI's. The year itself is not recomputed here — that stays behind "Calculate",
  // and until that's pressed the results column keeps showing its last computed picture.
  let commitSeq = 0
  async function onSliderCommit(id, value) {
    if (!catalog || busy) return
    const ids = sliderScopeIds
    stagedScopeIds = ids
    // The value is about to reach the model, and leave the year behind: applyValues does not recompute.
    // So the button has to stay on offer after the button is released, which is the whole reason `unrunIds`
    // exists next to `stagedValues`. Marked here as well as on input, because a slider can be moved by
    // keyboard or by a click on the track without a drag ever starting.
    markUnrun(id)
    const mine = ++commitSeq
    try {
      const response = await applyValues(dataset, { [id]: value }, ids)
      if (mine !== commitSeq) return   // a later commit already landed; it wins
      // The engine reads back through the SAME catalog the write went through, so the standings coming back
      // belong to the sliders on screen — model or hub, never mixed.
      if (response?.values) {
        if (ids) hubSliderValues = { ...hubSliderValues, ...response.values }
        else sliderValues = { ...sliderValues, ...response.values }
      }
      // Ranges derived from model state move with whatever just happened: every business switched to a
      // heat pump is one less candidate for the other heat sliders, so their upper bound drops. Without
      // this the slider could move past what the engine can actually reach.
      const edited = ids ? hubCatalog : catalog
      if (response?.ranges && edited) {
        for (const tab of edited.tabs) for (const group of tab.groups) for (const def of group.sliders) {
          const range = response.ranges[def.id]
          if (range) { def.min = range[0]; def.max = range[1] }
        }
        if (ids) hubCatalog = { ...hubCatalog }
        else catalog = { ...catalog }
      }
      // The scenario is model-wide and lives on the model catalog only; a hub edit sets it to "Custom" just
      // the same, because there is one engine.
      if (response?.scenario && catalog) catalog.scenario = response.scenario
      // The value is already applied in the model — resending it with the recompute would apply it
      // again, and asking a fleet already at 80.4% for 80% moves it again.
      const rest = { ...stagedValues }
      delete rest[id]
      stagedValues = rest
      // A slider can switch connections on/off, and the engine drops a switched-off one from the grid
      // topology — public EV chargers are the visible case (0% shows none, 100% shows all twenty).
      // Re-read the map layer after every edit; /geo is a cheap static read (~16ms), so this is fine
      // per slider.
      getGeo(dataset).then((geoData) => { if (geoData) geo = geoData }).catch(() => {})
    } catch (err) {
      error = err.message
    }
  }

  async function runCalculation() {
    if (!catalog || busy) return
    const body = {}
    if (stagedScenario) body.scenario = stagedScenario
    if (Object.keys(stagedValues).length > 0) body.values = stagedValues
    // #155 — waar het geparkeerde werk naartoe gaat. Een SCENARIO is model-breed (de motor weigert het met
    // ?ids=, want "pas Toekomstplannen toe op deze zes aansluitingen" bestaat in de bron niet), dus zodra er
    // een scenario meegaat is dit een model-brede aanroep. Anders volgt hij de scope waarin de bewerking is
    // gemaakt. In de praktijk is `stagedValues` bij het indrukken meestal al leeg — een losgelaten knop is
    // door `onSliderCommit` al toegepast — en is dit een kale herberekening van het jaar.
    const ids = stagedScenario ? null : stagedScopeIds
    busy = true
    try {
      // An empty body is a deliberate re-run: step 3 of handleValues recomputes whatever the model holds.
      const response = await postValues(dataset, body, ids)
      data = response
      // No captureBaseline call here: `data = response` above is exactly the signal the `results` $effect
      // reacts to, and that read captures the baseline — from the same payload the column itself uses.
      // Both paths re-read the catalog, not just the scenario path: a manual edit can convert vehicles
      // too (moving the electric slider of a class shifts that class's hydrogen/fossil sliders along
      // with it), and the engine may not hit a requested percentage exactly (a fleet counts whole
      // vehicles). Reading the standings back is the only way to show what the engine actually holds,
      // rather than where the slider was released. The result carries its own `scenario` (e.g. "Custom"
      // after a manual edit), so no separate assignment is needed here.
      const catalogData = await getCatalog(dataset)
      catalog = catalogData
      sliderValues = initSliderValues(catalogData)
      // With a hub standing its catalog deserves the same re-read: there is one engine, so a model-wide
      // recalculation also moves the percentages the hub's sliders report.
      //
      // Then set the scope again, because that read may have widened it: the hub's own solar, wind and
      // battery connections start PAUSED and only enter `c_gridConnections` once a collective hub slider
      // switches one on. `scopeSel.ids` is a copy taken when it was set, so without this the freshly
      // activated hub solar park stayed outside the group whose results you are looking at.
      if (ehubState.phase === 'ACTIVE') {
        await refreshHubCatalog()
        if (scopeSel?.kind === 'hub') showHubScope()
      }
      const freshGeo = await getGeo(dataset).catch(() => null)  // scenario presets can turn chargers on/off
      if (freshGeo) geo = freshGeo
      stagedValues = {}
      stagedScenario = null
      stagedScopeIds = null
      // The picture on screen has now been through a year run with every edit made so far, so the button
      // has nothing left to offer and takes itself off the screen. Only a COMPLETED run clears this: the
      // catch below leaves it standing, which is right — a failed run has simulated nothing.
      unrunIds = new Set()
    } catch (err) {
      error = err.message
    } finally {
      busy = false
    }
  }

  // Header height derives from LOGO_H, not fixed padding: the header uses py-0 so the tallest child
  // sets the height, giving 56px of logo + 1px border = 57px (vs 81px with 12px of padding above and
  // below). A header button is 32px and stays centred, keeping (56-32)/2 = 12px of air — so the logo
  // reads flush with the row edge while the buttons keep visible padding. No other measurement in the
  // app depends on this; the ResizeObserver above measures the real header height directly. The Zenmo
  // logo sits beside it under the same rule: equal height, so equal air.
  const LOGO_H = 56

  // Logo drop order (never shrink a logo, never wrap early):
  //   1. Zenmo moves to the far RIGHT end of the row (it used to stand next to LUX on the left);
  //   2. the row no longer fits on one line  -> the ZENMO logo goes;
  //   3. it still does not fit               -> the LUX logo goes as well;
  //   4. with a logo gone the buttons CENTRE themselves: there is a growing spacer on EACH side of the
  //      button block, so the free space is always split in two equal halves and nothing keeps pushing
  //      the buttons to one edge;
  //   5. and only if it STILL does not fit with both logos gone may the bar break into two rows —
  //      the old flex-wrap behaviour, kept as the last resort.
  //
  // HOW THE FIT IS MEASURED. Not by "is it overflowing right now": the two spacers always stretch the
  // row to exactly the bar's width, so scrollWidth would never exceed clientWidth and a dropped logo
  // could never come back. Instead every child is measured at its NATURAL width (they are all
  // flex: 0 0 auto, see the style block at the bottom, so they are never squeezed and never grow; the
  // spacers are the one exception and count as zero width, only for their gap) and are added up with
  // the real column gap and padding read off the element. That sum is what one line would cost;
  // comparing it with clientWidth answers the question for a configuration that is NOT on screen —
  // which is exactly what deciding to bring a logo back requires. A hidden logo keeps its last measured
  // width in luxW/zenmoW; both are height-locked SVGs, so that width is a constant, seeded from the
  // artwork's own aspect ratio.
  //
  // WHY THE 24 px MARGIN (anti-flap). A logo is dropped as soon as the row overflows, but it is only
  // brought back when there is its own width PLUS 24 px of slack. Without that dead band the two
  // decisions would sit on the same pixel: hiding Zenmo frees exactly Zenmo's width, the row then fits,
  // "it fits, so show it again" puts it back, the row overflows again — and the logo blinks at every
  // sub-pixel wobble of a drag-resize (a re-flowed image, an appearing scrollbar, an integer-rounded
  // width). 24 px turns that knife edge into a band you have to cross deliberately.
  const HEADER_FIT_MARGIN = 24
  // Aspect ratios of the two brand files: public/LUX-logo.svg is 663.336 x 308.329 and
  // public/zenmo-logo.svg 686.116 x 359.152. At LOGO_H = 56 that is ~120 px and ~107 px wide. These are
  // only the seed values — the first real measurement replaces them.
  let luxW = 0
  let zenmoW = 0
  let showLux = $state(true)
  let showZenmo = $state(true)
  let headerWrap = $state(false)

  function fitHeader(el) {
    if (!el || !el.isConnected) return
    const style = getComputedStyle(el)
    const gap = parseFloat(style.columnGap) || 0
    const padX = (parseFloat(style.paddingLeft) || 0) + (parseFloat(style.paddingRight) || 0)

    // Everything that is never dropped: the buttons and, when the engine is not live, the warning. The
    // two spacers are counted as items (they cost a gap each) but never as width — their width IS the
    // free space, so counting it would make every row look exactly full. They stay in the DOM in the
    // two-row fallback too, collapsed to zero width, so that this sum does not change between the two
    // modes; a sum that jumps by two gaps at the wrap threshold would flip the bar back and forth.
    let fixedW = 0
    let items = 0
    for (const child of el.children) {
      const role = child.dataset ? child.dataset.headbar : ''
      if (role === 'lux' || role === 'zenmo') continue
      if (role !== 'spacer') fixedW += child.getBoundingClientRect().width
      items++
    }
    const luxEl = el.querySelector('[data-headbar="lux"]')
    const zenmoEl = el.querySelector('[data-headbar="zenmo"]')
    const luxWidth = luxEl ? luxEl.getBoundingClientRect().width : 0
    const zenmoWidth = zenmoEl ? zenmoEl.getBoundingClientRect().width : 0
    if (luxWidth > 10) luxW = luxWidth
    if (zenmoWidth > 10) zenmoW = zenmoWidth
    const luxCost = (luxW || LOGO_H * (663.336 / 308.329)) + gap
    const zenmoCost = (zenmoW || LOGO_H * (686.116 / 359.152)) + gap

    const avail = el.clientWidth
    if (avail <= 0) return
    const bare = padX + fixedW + gap * Math.max(0, items - 1)
    const needLux = bare + luxCost
    const needBoth = needLux + zenmoCost

    // Hide on the bare threshold, show only with HEADER_FIT_MARGIN of slack on top of it.
    const nextLux = showLux ? needLux <= avail : needLux + HEADER_FIT_MARGIN <= avail
    const nextZenmo = nextLux && (showZenmo ? needBoth <= avail : needBoth + HEADER_FIT_MARGIN <= avail)
    const nextWrap = headerWrap ? bare + HEADER_FIT_MARGIN > avail : bare > avail

    if (showLux !== nextLux) showLux = nextLux
    if (showZenmo !== nextZenmo) showZenmo = nextZenmo
    if (headerWrap !== nextWrap) headerWrap = nextWrap
  }

  async function onScenarioPick(name) {
    if (!catalog || busy) return
    // A scenario writes every slider it owns, so edits staged before it would be overwritten by the presets
    // on the server anyway; dropping them keeps what the rail shows and what the run will do the same thing.
    stagedValues = {}
    stagedScenario = name
    markUnrun(SCENARIO_EDIT)
    // Recomputes immediately rather than waiting for the Calculate button: a scenario switches assets
    // on/off (e.g. a neighbourhood battery, or B1/B2/B3), and those go through the grid topology the map
    // reads — waiting would show the map out of sync with the model. The cheap apply-and-report route
    // can't be used here either: some scenarios build a fresh model with nothing computed yet (/results
    // would 500), so this takes the same full path as the Calculate button, just triggered earlier — no
    // extra cost, since that recompute was going to happen regardless.
    await runCalculation()
  }

</script>

{#if geo}
  <div class="fixed inset-0 z-0" data-testid="map-host" data-uimode={uiModeState.current} data-overlay={mapOverlay}>
    <MapView {geo} {net} {chargers} {congestie} {storingen} {feeders} {showNet} {knelpunt} {nodeLoads} {showChargers} {showCongestie} {congMode} {showStoringen} {showFeeders} {feederLevel} {viewDim} basemap={resolvedBasemap} {dataset}
             onselect={onMapConn} onselectnode={onMapNode} onbuilding={onMapBuilding} onbackground={onMapBackground}
             {overlayPaint} selection={mapSelection} drawing={customGcDrawing} />
  </div>
{/if}

<AppHeader
  logoHeight={LOGO_H} {showLux} {showZenmo} {headerWrap} {live}
  {datasets} {dims} {basemaps}
  bind:dataset bind:viewDim bind:basemap
  bind:showNet bind:knelpunt bind:showCongestie bind:congMode
  {geo} {portalOpen}
  {mapOverlay} {resultsReady} {activeOverlayTypes}
  bind:congestionDirection {loopLegend}
  onselectoverlay={selectOverlay}
  {filterOpen} onclickfilter={toggleFilterPanel} {selectionIds}
  onhelp={() => (showIntro = true)}
  inert={ehubState.phase === 'SELECTING'} />

<!-- THE CALCULATE-YEAR MODULE (issue #160): the one control that runs the engine, top centre of the
     screen, directly under the menu bar. It is a sibling of the <header> and not a child of <main> on
     purpose - below lg both are in normal flow, so this lands under the bar without any positioning at
     all, and from lg up (where the header is `fixed` and <main> pads itself clear of it) the module
     fixes itself to the same gap. -->
{#if showCalcBar}
  <CalculateBar {busy} staged={unrun} onrun={runCalculation} />
{/if}

<Onboarding open={showIntro} onclose={closeIntro} />

<!-- Exact refusal message from the engine; the map falls back to Default. -->
{#if overlayBlocked}
  <div class="pointer-events-auto fixed left-1/2 top-[var(--lux-header-offset)] z-40 w-[min(460px,92vw)] -translate-x-1/2 lux-panel p-3 text-xs" role="alert" data-testid="overlay-blocked">
    <div class="flex items-start justify-between gap-2">
      <span class="text-text">{overlayBlocked}</span>
      <button type="button" onclick={() => (overlayBlocked = null)} aria-label={t('map.building.close')}
              class="-mr-1 -mt-1 grid h-5 w-5 shrink-0 place-items-center rounded text-faint hover:text-text">✕</button>
    </div>
  </div>
{/if}

<!-- THE COLUMN OVER THE MAP: the e-hub band on top, the filter panel directly under it (#155).
     Until this change those two positioned themselves, both `position: fixed` on the same left edge — the
     filter at --lux-header-offset, the band 44px lower. That only worked because they excluded each other:
     opening the hub closed the filter. #155 reverses it — you BUILD the hub with the filter — so they are on
     screen together, band first. Two independently-fixed panels cannot be stacked without baking one's
     height into the other's `top`, so the anchoring moved here: one column, one anchor, a flex gap doing the
     stacking. The components now draw only their own card.

     GONE, AND NOT REPLACED (#155): the FILTERMODUS title that hung over the top-centre of the map whenever
     the filter was open. "De box Filtermodus in het midden van het scherm kan er helemaal uit, zowel voor de
     ehub-creatiemodus als voor de filtermodus." Its row stays in labels.ts (the Dutch column is frozen) and
     is recorded as an orphan in tools/i18n/known-orphans.json.
     (The key is named there WITHOUT quotes or backticks on purpose: check-key-parity.mjs looks for a key as
     a QUOTED string anywhere under frontend/src, so a quoted mention in a comment counts as a use and would
     declare the orphan alive again.) -->
{#if data && (filterOpen || ehubState.phase === 'SELECTING')}
  <div class="left-overlay-stack" data-testid="left-overlay-stack">
    {#if ehubState.phase === 'SELECTING'}
      <EHubSelectionBanner onfinalize={finalizeEnergyHubConfiguration}
                           oncancelselection={exitEnergyHub}
                           ondismisserror={() => (ehubState.error = null)} />
    {/if}
    {#if filterOpen}
      <FilterPanel menu={filterMenuRows} active={activeFilters} {pickers} {manualMode} {selectionIds} {regions}
                   ontoggleregion={(id) => { filterRegions = filterRegions.includes(id)
                     ? filterRegions.filter((regionId) => regionId !== id) : [...filterRegions, id]
                     commitFilters([...activeFilters], true) }}
                   typeCensus={presence.types} total={gcFacts.length}
                   errorText={filterError} promptText={filterPrompt}
                   onpick={pickFilter} onremove={removeFilter} onclearall={clearAllFilters}
                   ontogglemanual={toggleManualMode} onclearmanual={clearManualSelection}
                   onthreshold={setThreshold} onclose={toggleFilterPanel}
                   closable={ehubState.phase !== 'SELECTING'}
                   onpickgc={(id) => { selectedGcId = id; if (live) scopeSel = { type: 'gc', id } }} />
    {/if}
  </div>
{/if}

<!-- The capacity-sharing modal. The configurator itself is the context card under the type buttons — see
     the `ehubCard` snippet below, which ControlPanel draws in that slot. -->
{#if ehubState.open && data && ehubState.tab === 'NFATO'}
  <CapacitySharingModal {gcOptions} onconfirm={confirmCapacitySharing} oncancel={cancelNfato} />
{/if}

{#if customGcState.mode}
  <CustomGcBanner onfinish={finishCustomGcPolygon} oncancel={stopDrawing} />
{/if}

<!-- The hub card's body lives here in App so every binding/handler stays in one place; ControlPanel
     receives it as a snippet and knows nothing about the hub itself. -->
{#snippet ehubCard()}
  <!-- "Back to main screen" leaves the HUB, not just the type. Since #155 those are two different things:
       picking another type leaves the hub standing (and draws its own sliders), and only this button — plus
       "Cancel configuration" on the banner — tears it down. Hence `exitEnergyHub` rather than
       `setEHubOpen(false)`, which with a hub standing deliberately does no more than close the card. -->
  <EHubCard onstart={startEnergyHubConfiguration}
            onreconfigure={reconfigureEnergyHub}
            onexit={exitEnergyHub}
            onfinalize={finalizeEnergyHubConfiguration}
            onaddnfato={openNfatoSettings}
            onremoveall={removeAllCapacitySharing}
            onviewpair={viewContractPair}
            ondismisserror={() => (ehubState.error = null)} />
{/snippet}

<!-- Multi-connection building click: address picker (index 0 = building total). -->
{#if showPicker}
  <div class="pointer-events-auto fixed left-1/2 top-[var(--lux-header-offset)] z-30 w-[min(340px,92vw)] -translate-x-1/2">
    <GcPicker pandid={buildingSel.pandid}
              entries={buildingSel.connIds.map((id) => ({ id, known: gcIds.has(id) }))}
              index={buildingSel.index}
              onpick={applyBuildingIndex}
              onclose={clearMapSelection} />
  </div>
{/if}

<!-- Connection detail (mini card): shown on click when there's no live detail panel (static mode, or
     panel closed). Live mode uses the per-scope detail panel on the right instead. -->
{#if selectedGc && !(live && scopeSel) && !showPicker}
  <div class="pointer-events-auto fixed left-1/2 top-[var(--lux-header-offset)] z-30 w-[min(360px,92vw)] -translate-x-1/2 lux-panel p-4">
    <div class="flex items-start justify-between gap-2">
      <div class="min-w-0">
        <div class="text-xs text-faint">{t('common.connection')}</div>
        <div class="break-all font-heading text-sm font-semibold">{selectedGc.id}</div>
      </div>
      <button type="button" onclick={() => (selectedGcId = null)} aria-label={t('common.close')}
              class="-mr-1 -mt-1 grid h-6 w-6 shrink-0 place-items-center rounded text-faint hover:text-text">
        <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>
      </button>
    </div>
    <div class="mt-3 grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
      <div><div class="text-xs text-faint">{t('common.production')}</div><div class="tabular-nums">{fmtMWh(selectedGc.produced_MWh)} <span class="text-xs text-muted">MWh</span></div></div>
      <div><div class="text-xs text-faint">{t('common.consumption')}</div><div class="tabular-nums">{fmtMWh(selectedGc.consumed_MWh)} <span class="text-xs text-muted">MWh</span></div></div>
      <div><div class="text-xs text-faint">{t('common.import')}</div><div class="tabular-nums">{fmtMWh(selectedGc.import_MWh)} <span class="text-xs text-muted">MWh</span></div></div>
      <div><div class="text-xs text-faint">{t('common.export')}</div><div class="tabular-nums">{fmtMWh(selectedGc.export_MWh)} <span class="text-xs text-muted">MWh</span></div></div>
      <div><div class="text-xs text-faint">{t('common.peakOfftake')}</div><div class="tabular-nums">{fmt1(selectedGc.peakDelivery_kW)} <span class="text-xs text-muted">kW</span></div></div>
      <div><div class="text-xs text-faint">{t('app.readout.peakFeedinShort')}</div><div class="tabular-nums">{fmt1(selectedGc.peakFeedin_kW)} <span class="text-xs text-muted">kW</span></div></div>
    </div>
  </div>
{/if}

<!-- Indeterminate progress bar during the first load and any recompute (~10s) -->
{#if loading || busy}
  <div class="fixed inset-x-0 top-0 z-40 h-[2px] overflow-hidden bg-accent/15" aria-hidden="true">
    <div class="progress-bar h-full bg-accent"></div>
  </div>
{/if}

<!-- Three zones: left rail / map / right rail. Grid layout is in the <style> block below. -->
<!-- `zone-grid--over` while the Bedrijfsportaal is open: <main> is a stacking context (z-20), so the
     portal's own z-index cannot reach past the header (z-30) from inside it however high it is set. The
     portal is a SCREEN and covers the whole window, header included, so the context it lives in has to
     rise with it. -->
<main aria-busy={loading || busy} class="zone-grid pointer-events-auto relative z-20 space-y-3 px-3 pb-6 lg:pointer-events-none lg:fixed lg:inset-0 lg:space-y-0 lg:p-0"
      class:zone-grid--over={portalOpen}>
  {#if error}
    <div class="pointer-events-auto mx-auto mt-4 w-[min(560px,92vw)] lux-panel p-4 text-danger-fg lg:absolute lg:left-1/2 lg:top-[var(--lux-header-offset)] lg:mt-0 lg:-translate-x-1/2">
      Kon dataset <code>{dataset}</code> niet laden ({error}). Start de engine-server met
      <code>powershell spike/tools/run_server.ps1</code>, of genereer de statische data met
      <code>run_loader.ps1</code> / <code>run_woonwijk.ps1</code>.
    </div>
  {:else if loading}
    <!-- Skeleton of the real layout, so the dataset looks like it's materializing rather than a blank "Loading…" -->
    <div class="panel-dock panel-left pointer-events-auto w-full">
      <section class="lux-panel p-4">
        <Skeleton h="1.25rem" w="55%" />
        <div class="mt-6 space-y-6">
          {#each Array(4) as _, i (i)}
            <div class="space-y-2">
              <Skeleton h="0.7rem" w="45%" />
              <Skeleton h="0.5rem" w="100%" rounded="rounded-full" />
            </div>
          {/each}
        </div>
      </section>
    </div>
    <div class="panel-dock panel-right pointer-events-auto w-full">
      <div class="space-y-3">
        <section class="lux-panel p-4">
          <Skeleton h="1.4rem" w="60%" />
          <div class="mt-3 flex gap-1.5">
            {#each Array(4) as _, i (i)}<Skeleton h="1.75rem" w="4.5rem" />{/each}
          </div>
        </section>
        <section class="lux-panel p-4">
          <div class="grid grid-cols-[repeat(auto-fit,minmax(130px,1fr))] gap-3">
            {#each Array(6) as _, i (i)}<Skeleton h="3.75rem" w="100%" />{/each}
          </div>
        </section>
        <section class="lux-panel p-4"><Skeleton h="11rem" w="100%" /></section>
      </div>
    </div>
    <div class="pointer-events-none absolute left-1/2 top-[var(--lux-header-offset)] z-10 -translate-x-1/2 rounded-full border border-border bg-surface/90 px-3 py-1 text-xs text-muted backdrop-blur">
      Laden…{#if live} <span class="text-faint">de engine rekent de dataset door</span>{/if}
    </div>
  {:else if data}
    <!-- Left panel: interactive controls (floats over the map from lg up, stacks on narrow screens) -->
    <div class="panel-dock panel-left pointer-events-auto relative w-full">
      <!-- `.rail-stack`: a plain box INSIDE the scroller, so the blocker below can cover the FULL content
           and not just the part that happens to be in view (#155 — see `.filter-blocker` in the style block
           at the foot of this file for why `.panel-dock` itself could not). -->
      <div class="rail-stack">
        <!-- In FILTER mode (and EHUBSELECTION, which shares this screen) a blocker intercepts clicks over
             the slider area, with an explanation. -->
        {#if filterOpen || ehubState.phase === 'SELECTING'}
          <div class="filter-blocker" data-testid="filter-blocker" aria-hidden="true">
            <p>{t('filter.overlay.blockExplanation')}</p>
          </div>
        {/if}
        {#if live && catalog}
          <ControlPanel {catalog} bind:sliderValues oninput={onSliderInput} oncommit={onSliderCommit} onscenario={onScenarioPick} {busy} {stagedScenario}
                        onehub={setEHubOpen} ehubOpen={ehubState.open} {ehubCard}
                        ehubTitle={ehubState.phase === 'ACTIVE' ? t('ehub.dashboard.title') : t('ehub.panel.title')}
                        {hubCatalog} bind:hubSliderValues {hubSliders} hubMemberCount={ehubState.members.length}
                        onaddcustomgc={startAddCustomGc} onremovecustomgc={startRemoveCustomGc}
                        onremoveallcustomgc={removeAllCustomGc} customGcAssets={customGcState.assets}
                        {customGcSettings} customGcDrawing={customGcDrawing}
                        oncustomgccommit={commitCustomGcValue} />
        {:else}
          <Panel title="Interactieve sliders">
            <p class="text-sm text-muted">De engine-server draait niet, dus dit is een statische momentopname.</p>
            <p class="mt-3 text-xs text-faint">Start <code>powershell spike/tools/run_server.ps1</code> en herlaad om de sliders live het jaar te laten herrekenen.</p>
          </Panel>
        {/if}
      </div>
    </div>

    <!-- Right panel: results column. Since the scope migration it draws the area, one connection, or one
         building total itself (same charts, different rapid-run — see `resultsScope`). Only a
         transformer keeps the old detail panel, since a grid node has no rapid-run data. -->
    <div class="panel-dock panel-right pointer-events-auto w-full">
      {#if live && scopeSel?.type === 'node'}
        <ScopePanel {dataset} scope={scopeSel} payload={data} {busy}
                    onback={() => (scopeSel = null)}
                    onpick={(sel) => { scopeSel = sel; if (sel.type === 'gc') selectedGcId = sel.id }} />
      {:else}
        <!-- NO VIEW PICKER. A company connection used to put a two-segment switch (Aansluiting /
             Bedrijfsscherm) above this column, which is a control that says what you are looking at in a
             column whose own scope band already says it. The portal is reached from that band instead —
             "Ga naar het bedrijfsportaal", one line down, on the connection it names. -->
        {#if companyAvailable && rightView === 'company'}
          <!-- `results` is this connection's own ResultsData: `resultsScope` is already `{kind:'gc', id}`
               whenever the portal can be open, so its chart board reads what this column would have drawn
               and nothing is fetched twice. -->
          <!-- `areaStaged`/`onrunarea`: the portal's own run button is the calculate module of the main
               screen, and one press has to answer for both screens — this hands it what is staged out
               here and the way to run it, so the count it shows is every change the press will
               simulate.

               LEAVING THE PORTAL KEEPS THE CONNECTION. `onback` used to drop `scopeSel` as well, which
               threw away the selection on the way out: the results column fell back to the whole area, and
               the scope band — the connection's name and the way back into its portal — went with it. The
               way out of the portal is a way back to the connection you were looking at, not a way to
               deselect it; clicking the map away from it is what deselects. -->
          <CompanyPanel {dataset} gcId={scopeSel.id} payload={data} {results} {busy} areaStaged={unrun}
                        onback={() => (rightView = 'scope')}
                        onpick={(id) => { selectedGcId = id; scopeSel = { type: 'gc', id } }}
                        onrunarea={runCalculation}
                        onresults={(res) => { data = res; if (catalog) catalog.scenario = res.scenario }} />
        {:else if customGcAwaitingResults}
          <section class="lux-panel p-4" data-testid="customgc-no-results">
            <div class="font-heading text-sm font-semibold">{t('customgc.results.title')}</div>
            <p class="mt-2 text-sm text-muted">{tf('customgc.results.body', { name: customGcName, action: t('rc.calc.run') })}</p>
          </section>
        {:else if results}
          <!-- `data` is deliberately NOT the source here: the column reads the typesafe API (see the
               `results` $effect), which carries its own scope. `staged`/`oncalculate` aren't passed here
               any more: the Calculate button belongs to what the engine still needs to compute, not to
               what this column is currently showing, so it's its own module under the header, fed
               `unrun` and `runCalculation` directly from App — see `showCalcBar` above. `unrun` DOES come
               here, for a second reason: #213 says on the charts themselves that they are older than the
               settings on the left, and both statements have to count the same edits. -->
          <ResultsPanel data={results} busy={busy || resultsPending} {dataset} {live}
                        highlightId={selectedGcId} {baseline} {unrun}
                        onportal={companyAvailable ? () => (rightView = 'company') : undefined} />
        {:else}
          <!-- The first read is still in flight, or it failed (the reason is in the console). -->
          <section class="lux-panel p-4"><Skeleton h="11rem" w="100%" /></section>
        {/if}
      {/if}
    </div>
  {/if}
</main>

<style>
  /* Indeterminate progress bar (repeats across the full width). */
  .progress-bar { width: 35%; will-change: transform; animation: lux-progress 1.15s ease-in-out infinite; }
  @keyframes lux-progress {
    0%   { transform: translateX(-110%); }
    100% { transform: translateX(400%); }
  }
  @media (prefers-reduced-motion: reduce) {
    .progress-bar { animation-duration: 0.01ms; width: 100%; opacity: 0.6; }
  }

  /* Three zones, roughly matching the original's layout: left rail (scenario/types/card), map, right
     rail (results tabs). --lux-header-offset clears more than the rails' own padding-top, since it also
     covers things that float OVER the map (notices, the mode title, the building picker); that token
     lives in lux-tokens.css.

     The map is intentionally NOT a grid column: it's full-bleed behind the whole grid, with both rails
     floating over it — the grid only decides the rails' width via the --lux-rail-* tokens, which
     components that need to clear a rail read as --lux-dock-left-clear / --lux-dock-right-clear. Below
     `lg` everything stacks in document order instead. */
  /* Above the header, but only while the portal is up — see the note on <main>. */
  .zone-grid--over { z-index: var(--lux-z-drawer); }

  @media (min-width: 1024px) {
    .zone-grid {
      display: grid;
      grid-template-columns: var(--lux-rail-left-w) minmax(0, 1fr) var(--lux-rail-right-w);
      grid-template-rows: minmax(0, 1fr);
      grid-template-areas: "rail-left map rail-right";
      column-gap: var(--lux-zone-gap);
      padding: var(--lux-header-gap) var(--lux-zone-gap) var(--lux-zone-gap);
    }
    .panel-dock {
      /* relative, not static: the filter blocker inside the left rail positions against this box. */
      position: relative;
      min-height: 0;
      overflow-y: auto;
    }
    .panel-dock.panel-left { grid-area: rail-left; padding-right: var(--lux-space-1); }
    .panel-dock.panel-right { grid-area: rail-right; padding-left: var(--lux-space-1); }
  }
  /* Wide screens give the results rail more width, for a roomier chart canvas, matching the original's
     ~30% right column. */
  @media (min-width: 1700px) {
    .zone-grid { grid-template-columns: var(--lux-rail-left-w) minmax(0, 1fr) var(--lux-rail-right-w-wide); }
  }

  /* Rails scroll without a visible scrollbar — wheel/trackpad/keyboard/drag-select all still work.
     Popovers keep their scrollbar since it's the only hint a list continues. */
  .panel-dock { scrollbar-width: none; }
  .panel-dock::-webkit-scrollbar { display: none; }

  /* THE COLUMN OVER THE MAP (#155): e-hub band + filter panel, in that order. The anchoring that
     EHubSelectionBanner and FilterPanel each carried for themselves lives here once. The values are the
     filter panel's, taken over unchanged; the band loses its hardcoded +44px, which only dodged the
     FILTERMODUS pill that this change removes. The width is the filter panel's: the band used to be wider
     (560px), but two different widths stacked read as two loose things rather than as one column. */
  .left-overlay-stack {
    position: fixed;
    left: var(--lux-space-3);
    right: var(--lux-space-3);
    top: var(--lux-header-offset);
    z-index: 26;
    max-height: calc(100vh - var(--lux-header-offset) - var(--lux-space-5));
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: var(--lux-space-2);
    pointer-events: auto;
  }
  /* Clear of the docked left rail — --lux-dock-left-clear (= gap + --lux-rail-left-w + gap) carries that
     arithmetic, so a wider rail moves this stack with it instead of sliding underneath. */
  @media (min-width: 1024px) {
    .left-overlay-stack { left: var(--lux-dock-left-clear); right: auto; width: 300px; }
  }

  /* Click-blocker over the scenario/slider area during FILTER mode.
     #155: "de semi-transparante blur-box is niet zo lang als de hele linkerkant — hij is zo lang als je
     schermhoogte, maar als ik scroll is hij niet meer geblurd." True, and the cause was here: `inset: 0`
     resolved against `.panel-dock`, which is the SCROLLER. An absolute child of a scroll container spans
     the PADDING box — exactly one screen height, not the scroll height. The blocker now hangs in
     `.rail-stack`, a plain box inside the scroller that grows with its content, so `inset: 0` is the full
     content. The explanation stays in view while you scroll: sticky, rather than centred in a box that is
     now much taller than the window. */
  .rail-stack { position: relative; }
  .filter-blocker {
    position: absolute;
    inset: 0;
    z-index: 5;
    padding: var(--lux-space-4);
    border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 78%, transparent);
    backdrop-filter: blur(2px);
  }
  .filter-blocker p {
    position: sticky;
    top: 40vh;
    margin-inline: auto;
    max-width: 15rem;
    text-align: center;
    font-size: var(--lux-text-xs);
    font-weight: 600;
    line-height: 1.4;
    color: var(--lux-text-muted);
  }
</style>
