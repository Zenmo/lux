<script>
  import ThemeToggle from './lib/components/ThemeToggle.svelte'
  import SegmentedControl from './lib/components/SegmentedControl.svelte'
  import Panel from './lib/components/Panel.svelte'
  import ControlPanel from './lib/components/ControlPanel.svelte'
  import ResultsPanel from './lib/components/ResultsPanel.svelte'
  import ScopePanel from './lib/components/ScopePanel.svelte'
  import CompanyPanel from './lib/components/CompanyPanel.svelte'
  import MapView from './lib/components/MapView.svelte'
  import MapOverlayStrip from './lib/components/MapOverlayStrip.svelte'
  import GcPicker from './lib/components/GcPicker.svelte'
  import FilterPanel from './lib/components/FilterPanel.svelte'
  import EHubPanel from './lib/components/EHubPanel.svelte'
  import CapacitySharingModal from './lib/components/CapacitySharingModal.svelte'
  import Skeleton from './lib/components/Skeleton.svelte'
  import Onboarding from './lib/components/Onboarding.svelte'
  import Logo from './lib/components/Logo.svelte'
  import TopStrip from './lib/components/TopStrip.svelte'
  import { fmtMWh, fmt1 } from './lib/format.js'
  import { getCatalog, getResults, postValues, getGeo, getCapacitySharing, postCapacitySharing } from './lib/api.js'
  import { themeState } from './lib/theme.svelte.js'
  import { t, tf } from './lib/i18n/labels'
  import { bucketsFor, bucketOf, loopColor, overlayDef, projectTypeOf, loadedOverlays,
    ordinalOf, isCategorical, ENERGY_LABEL_ORDER } from './lib/overlays'
  import { registerMapClickHandler, dispatchMapClick, uiModeState, setUiMode } from './lib/uimode.svelte'
  import { activeKey, applyFilters, buildFacts, filterDef, filterMenu, presenceOf } from './lib/filters'
  import { isCompanyGc } from './lib/company'
  import { applyControls, contractRequest, ehubState, pickCapacitySharingGc, resetCapacitySharingSettings, validateContract } from './lib/ehub.svelte'

  const datasets = [
    { value: 'businesspark', label: 'Bedrijventerrein' },
    { value: 'woonwijk', label: 'Woonwijk' },
  ]
  // Kaart-chrome: aanzicht (2D/3D/3D+) en ondergrond. Donker/licht volgen het thema (guarded, in een effect hieronder).
  const dims = [
    { value: '2d', label: '2D' },
    { value: '3d', label: '3D' },
    { value: '3dplus', label: '3D+' },
  ]
  // 'kaart' = de thema-ondergrond (donker/licht volgt het thema automatisch) — dus geen aparte
  // donker/licht-knoppen meer. PDOK en luchtfoto zijn vaste keuzes.
  const basemaps = [
    { value: 'kaart', label: 'kaart' },
    { value: 'grijs', label: 'PDOK' },
    { value: 'luchtfoto', label: 'luchtfoto' },
  ]
  // Legenda-kleuren voor de verzorgingsgebieden (spiegelt MapView.FEEDER_COLORS): sky / violet / roze.
  const FEEDER_COLORS = { LV: '#0ea5e9', MS: '#8b5cf6', HV: '#ec4899' }
  // Deelbare URL: dataset + scenario + sliderwaarden staan in de hash (#ds=..&sc=..&s=<json>). Bij laden
  // gelezen (heeft voorrang op localStorage); de scenario/slider-staat wordt na de eerste load eenmalig toegepast.
  function parseHash() {
    try {
      const p = new URLSearchParams(location.hash.replace(/^#/, ''))
      const s = p.get('s')
      return { ds: p.get('ds'), sc: p.get('sc'), s: s ? JSON.parse(decodeURIComponent(s)) : null }
    } catch { return {} }
  }
  const hash0 = parseHash()
  // Onthoud de laatst gekozen dataset over reloads (zoals het thema); de URL wint van localStorage.
  function initialDataset() {
    if (datasets.some((d) => d.value === hash0.ds)) return hash0.ds
    try {
      const s = localStorage.getItem('lux-dataset')
      if (datasets.some((d) => d.value === s)) return s
    } catch { /* ignore */ }
    return 'businesspark'
  }
  let dataset = $state(initialDataset())
  let viewDim = $state('2d')           // 2d | 3d | 3dplus
  // Ondergrond: onthouden over reloads; anders de thema-standaard (donker/licht).
  function initBasemap() {
    try { const s = localStorage.getItem('lux-basemap'); if (basemaps.some((b) => b.value === s)) return s } catch { /* ignore */ }
    return 'kaart'
  }
  let basemap = $state(initBasemap())
  // Wat de kaart echt krijgt: 'kaart' vertaalt naar donker/licht volgens het thema; PDOK/luchtfoto vast.
  const resolvedBasemap = $derived(basemap === 'kaart' ? (themeState.current === 'light' ? 'light' : 'dark') : basemap)
  // Eenmalige toe-te-passen gedeelde staat (scenario/sliders) uit de URL; geconsumeerd na de eerste live load.
  let pendingHashApply = hash0.s || hash0.sc ? { sc: hash0.sc, s: hash0.s } : null
  let data = $state(null)        // toUiJson payload (KPIs + series + per-GC)
  let geo = $state(null)         // grid topology for the map (live mode only)
  let buildings = $state(null)   // BAG-voetafdrukken van de gemodelleerde panden (statische laag)
  let net = $state(null)         // elektriciteitsnet (MS/HV-lijnen + stations + boom-omhoog), statische laag
  let showNet = $state(true)     // net-laag aan/uit
  let knelpunt = $state(false)   // trafo's kleuren naar belasting (piek/capaciteit) i.p.v. station-type
  let chargers = $state(null)    // publieke laadpalen (Open Charge Map), statische laag
  let showChargers = $state(false)
  let congestie = $state(null)   // transportschaarste (NBNL-capaciteitskaart), voedingsgebied-choropleet
  let showCongestie = $state(false)
  let congMode = $state('afname') // 'afname' (LDN) | 'opwek' (ODN)
  let storingen = $state(null)   // elektriciteitsstoringen (Liander iStoringen, PC4, rollend 12 mnd)
  let showStoringen = $state(false)
  let feeders = $state(null)     // verzorgingsgebieden LV/MS/HV (bottom-up uit de pand→trafo-koppeling)
  let showFeeders = $state(false)
  let feederLevel = $state('LV') // welk niveau tonen: LV (LS-trafo) / MS / HV
  let layersOpen = $state(false) // 'Lagen'-popover open?
  let legendOpen = $state(false) // 'Legenda'-popover open?
  let catalog = $state(null)     // slider catalog (live mode only)
  let sliderValues = $state({})  // id -> current value (drives the controls)
  let live = $state(false)       // engine server reachable?
  let loading = $state(true)
  let busy = $state(false)       // a recompute is in flight
  let error = $state(null)

  // Welkomst-/splashscherm: toont bij ELKE start (Auke wil het als opstart-scherm); herbereikbaar via de ?-knop.
  let showIntro = $state(true)
  function closeIntro() {
    showIntro = false
  }

  // Kaart-selectie: klik op een aansluiting -> tabel-highlight (kruislink) + in live-modus het per-scope-
  // detailpaneel (L5.4, GET /scope). scopeSel = {type:'gc'|'node', id} bestuurt het detailpaneel; selectedGcId
  // blijft de bestaande keten (highlight + per-GC kosten in het gebiedspaneel) — uitgebreid, niet gebroken.
  let selectedGcId = $state(null)
  let scopeSel = $state(null)
  const selectedGc = $derived(
    selectedGcId && data?.gridConnections ? data.gridConnections.find((g) => g.id === selectedGcId) : null,
  )
  function onMapSelect(id) {
    selectedGcId = id
    // Detailpaneel alleen live (statische snapshot heeft geen /scope) en alleen voor ids die de engine kent
    // (de BAG-koppeling is ruimer dan de GC-populatie); anders blijft de mini-kaart het gedrag.
    if (live && data?.gridConnections?.some((g) => g.id === id)) scopeSel = { type: 'gc', id }
  }
  function onMapSelectNode(id) {
    if (live) scopeSel = { type: 'node', id }
  }

  // ── G4-④ Bedrijfsscherm (UI_company): "selecteer een aansluiting" ────────────────────────────────────────
  // Het rechterpaneel toont voor een BEDRIJFSaansluiting (GCUtility, type-sleutel sinds G3-U6) een tweede
  // aanzicht: het per-bedrijf scherm met zijn eigen knoppen. Additief — de bestaande scope-keten verandert niet,
  // er komt alleen een keuze bij, en alleen waar de engine er een bedrijf ziet.
  let rightView = $state('scope') // 'scope' | 'company'
  const selectedGcType = $derived(
    scopeSel?.type === 'gc' ? (data?.gridConnections ?? []).find((g) => g.id === scopeSel.id)?.type ?? null : null,
  )
  const companyAvailable = $derived(live && isCompanyGc(selectedGcType))
  // Het bedrijvenportaal is een heel SCHERM over de kaart (AnyLogic-volgorde, Z4): zolang het open staat
  // heeft de kaartbediening linksonder niets te bedienen en stond die er alleen maar overheen.
  const portalOpen = $derived(!!(live && scopeSel && companyAvailable && rightView === 'company'))
  // Een andere selectie valt terug op het scope-aanzicht: het bedrijfsscherm hoort bij één aansluiting.
  $effect(() => {
    void scopeSel
    if (!companyAvailable && rightView === 'company') rightView = 'scope'
  })

  // ── G4-② Kaartinteracties: OL_UIMode + de multi-GC pand-klik (spec §7 en §8) ────────────────────────────
  // Elke kaartklik gaat door dispatchMapClick — de registry-versie van f_clickOnMap. DEFAULT is de enige modus
  // die deze sessie implementeert; FILTER/EHUB(SELECTION)/ADD_/REMOVE_CUSTOMGC/CAPACITY_SHARING registreren
  // hun eigen handler zodra hun scherm er is. Niets hieronder kent een modus-literal buiten DEFAULT.
  const gcIds = $derived(new Set((data?.gridConnections ?? []).map((g) => g.id)))
  /** { pandid, connIds, knownIds, index } — index 0 = het pandtotaal, k = connIds[k-1] (spec §8). */
  let buildingSel = $state(null)
  const showPicker = $derived(!!buildingSel && buildingSel.knownIds.length > 1)

  function applyBuildingIndex(i) {
    if (!buildingSel) return
    const b = { ...buildingSel, index: i }
    buildingSel = b
    if (i === 0) {
      // Pandtotaal: de engine bouwt er een tijdelijke coop over (GET/POST /coop) — echte collectieve pieken.
      selectedGcId = null
      scopeSel = live && b.knownIds.length > 1 ? { type: 'coop', id: b.pandid, ids: b.knownIds } : null
      return
    }
    const id = b.connIds[i - 1]
    selectedGcId = id ?? null
    scopeSel = live && id && gcIds.has(id) ? { type: 'gc', id } : null
  }

  function selectBuilding({ pandid, connIds }) {
    const knownIds = connIds.filter((id) => gcIds.has(id))
    if (knownIds.length > 1) {
      buildingSel = { pandid, connIds, knownIds, index: 0 }
      applyBuildingIndex(0)                                   // f_selectBuilding: >1 GC start op het pandtotaal
      return
    }
    const only = knownIds[0] ?? null
    buildingSel = { pandid, connIds, knownIds, index: only ? connIds.indexOf(only) + 1 : 0 }
    if (only) onMapSelect(only)                               // 1 GC: direct selecteren (kopzin reageert)
    else { selectedGcId = null; scopeSel = null }
  }

  function clearMapSelection() {
    buildingSel = null
    selectedGcId = null
    scopeSel = null
  }

  // DEFAULT-modus: gridnode wint van pand (zelfde volgorde als f_selectGISRegion), dan pand, dan losse stip.
  registerMapClickHandler('DEFAULT', (p) => {
    if (p.nodeId) { buildingSel = null; onMapSelectNode(p.nodeId); return }
    if (p.building) { selectBuilding(p.building); return }
    if (p.gcId) { buildingSel = null; onMapSelect(p.gcId) }
  })
  const onMapBuilding = (b) => dispatchMapClick({ lngLat: b.lngLat, building: { pandid: b.pandid, connIds: b.connIds } })
  const onMapNode = (id) => dispatchMapClick({ lngLat: { lng: 0, lat: 0 }, nodeId: id })
  const onMapConn = (id) => dispatchMapClick({ lngLat: { lng: 0, lat: 0 }, gcId: id })

  // ── Kaartlagen (OL_MapOverlayTypes) ────────────────────────────────────────────────────────────────────
  let mapOverlay = $state('DEFAULT')
  // Collapsed by default: the original's `Lagen` tile is a closed button until you click it (Z3, AnyLogic order).
  let overlayOpen = $state(false)
  let congestionDirection = $state('afname')   // rb_mapOverlayLegend_congestion: Afname/Teruglevering/Beide
  let overlayBlocked = $state(null)            // de verbatim jaarsimulatie-melding, na een geweigerde keuze
  const resultsReady = $derived(!!data && (data.gridConnections?.length ?? 0) > 0)

  // f_selectMapOverlayButton: radio-semantiek (geen deselect-bij-herklik) + weigeren wat niet geserveerd is.
  function selectOverlay(id) {
    if (id === mapOverlay) return
    const def = overlayDef(id)
    if (!def.served) return
    if (def.requiresResults && !resultsReady) {
      overlayBlocked = t('map.overlay.needsYearRun')
      mapOverlay = 'DEFAULT'                                  // auto-fallback, precies zoals f_setMapOverlay
      return
    }
    overlayBlocked = null
    mapOverlay = id
  }
  // Dataset-wissel kan een actieve laag onbruikbaar maken -> zelfde terugval, zonder melding.
  $effect(() => {
    const slots = loadedOverlays(projectTypeOf(dataset))
    const ok = slots.some((s) => s.def.id === mapOverlay && s.enabled && (!s.def.requiresResults || resultsReady))
    if (mapOverlay !== 'DEFAULT' && !ok) mapOverlay = 'DEFAULT'
  })

  // Pand -> zijn aansluitingen. TODO(G3-U5): dit is de STATISCHE BAG-koppeling uit `data/<ds>.buildings.geojson`;
  // vervang hem door de engine-polygonen met GC-ids zodra /geo v2 die serveert, en deze hele afleiding vervalt.
  // Gemeten gat op 2026-07-25 (bedrijventerrein): de geojson kent 219 conn_ids, waarvan er 208 een engine-
  // aansluiting zijn; de engine heeft 225 aansluitingen, waarvan de numerieke ids (o.a. álle PV-opwek) geen
  // BAG-voetafdruk hebben. Daarom kleuren de kaartlagen ook de losse aansluitings-stippen (connRanks).
  const pandConns = $derived.by(() => {
    const m = new Map()
    for (const f of buildings?.features ?? []) {
      let ids = f.properties?.conn_ids
      if (typeof ids === 'string') { try { ids = JSON.parse(ids) } catch { ids = [] } }
      m.set(String(f.properties?.pandid ?? ''), (ids ?? []).map(String))
    }
    return m
  })
  const gcRows = $derived.by(() => {
    const m = new Map()
    for (const g of data?.gridConnections ?? []) m.set(g.id, g)
    return m
  })
  const nodeById = $derived.by(() => {
    const m = new Map()
    for (const n of geo?.gridNodes ?? []) m.set(n.id, n)
    return m
  })
  const connParent = $derived.by(() => {
    const m = new Map()
    for (const c of geo?.connections ?? []) m.set(c.id, c.parentId)
    return m
  })
  // De netlus van een aansluiting = klim de ouderketen op tot een SUBMV/MVMV/HVMV-knoop (f_selectGridLoop).
  const LOOP_TYPES = new Set(['SUBMV', 'MVMV', 'HVMV'])
  function loopOf(gcId) {
    let id = connParent.get(gcId) ?? null
    const seen = new Set()
    let last = id
    while (id && !seen.has(id)) {
      seen.add(id)
      const n = nodeById.get(id)
      if (!n) break
      last = id
      if (LOOP_TYPES.has(n.type)) return id
      id = n.parentId ?? null
    }
    return last
  }
  // Belastingsgraad van een trafo, per richting (rb_mapOverlayLegend_congestion).
  function nodeRatioOf(n, dir) {
    const cap = n?.capacity_kW ?? 0
    if (!(cap > 0)) return null
    const afn = Math.max(n.peakLoad_kW ?? 0, 0)
    const ter = Math.max(-(n.peakFeedin_kW ?? 0), 0)
    const v = dir === 'afname' ? afn : dir === 'teruglevering' ? ter : Math.max(afn, ter)
    return v / cap
  }

  // Wat de kaart moet schilderen: rang per pand (+ per trafoknoop), en de kleur/dikte-tabel per rang.
  // Alle drempels en kleuren komen uit lib/overlays.ts; hier gebeurt alleen het optellen per pand.
  const overlayPaint = $derived.by(() => {
    const id = mapOverlay
    if (id === 'DEFAULT') return { id, ranks: {}, colors: {}, widths: {}, nodeRanks: {}, connRanks: {} }
    const pt = projectTypeOf(dataset)
    // ranks = per BAG-pand, connRanks = per aansluiting zonder pand (stip), nodeRanks = per trafoknoop.
    const ranks = {}, colors = {}, widths = {}, nodeRanks = {}, connRanks = {}

    if (id === 'GRID_NEIGHBOURS') {
      const rankByLoop = new Map()
      for (const [pandid, ids] of pandConns) {
        const loop = ids.map(loopOf).find(Boolean)
        if (!loop) continue
        if (!rankByLoop.has(loop)) rankByLoop.set(loop, rankByLoop.size + 1)
        ranks[pandid] = rankByLoop.get(loop)
      }
      for (const [loop, rank] of rankByLoop) { colors[rank] = loopColor(rank - 1); widths[rank] = 1.6; nodeRanks[loop] = rank }
      for (const c of geo?.connections ?? []) {
        const loop = loopOf(c.id)
        if (loop && rankByLoop.has(loop)) connRanks[c.id] = rankByLoop.get(loop)
      }
      // ook de tussenliggende knopen kleuren naar hun lus, zodat de keten zichtbaar is
      for (const n of geo?.gridNodes ?? []) {
        if (nodeRanks[n.id]) continue
        let cur = n, hops = 0
        while (cur && hops++ < 12) {
          if (rankByLoop.has(cur.id)) { nodeRanks[n.id] = rankByLoop.get(cur.id); break }
          cur = cur.parentId ? nodeById.get(cur.parentId) : null
        }
      }
      return { id, ranks, colors, widths, nodeRanks, connRanks }
    }

    const buckets = bucketsFor(id, pt)
    for (const b of buckets) { colors[b.rank] = b.color; widths[b.rank] = b.lineWidth }

    if (id === 'CONGESTION') {
      const ratioByNode = new Map()
      for (const n of data?.gridNodes ?? []) ratioByNode.set(n.id, nodeRatioOf(n, congestionDirection))
      for (const [nodeId, r] of ratioByNode) {
        const b = bucketOf(r, buckets)
        if (b) nodeRanks[nodeId] = b.rank
      }
      for (const [pandid, ids] of pandConns) {
        let worst = null
        for (const gcId of ids) {
          const r = ratioByNode.get(connParent.get(gcId))
          if (r != null && (worst == null || r > worst)) worst = r
        }
        const b = bucketOf(worst, buckets)
        if (b) ranks[pandid] = b.rank
      }
      for (const [gcId, nodeId] of connParent) {
        const r = nodeRanks[nodeId]
        if (r) connRanks[gcId] = r
      }
      return { id, ranks, colors, widths, nodeRanks, connRanks }
    }

    // G5-F2 — de drie CATEGORISCHE lagen. Per pand geldt de regel van de bron: het SLECHTSTE (hoogste)
    // klasse-nummer van zijn aansluitingen wint, zodat een pand met één G-label niet als A kleurt.
    // ENERGY_LABEL en PARKING_TYPE lezen een echt engine-veld; CUSTOM leest het bouwjaar uit de geojson van
    // het project zelf en draagt daarom de DEMO DATA-badge (lib/demoData.ts).
    if (isCategorical(id)) {
      const valueOf = (row) => (id === 'ENERGY_LABEL' ? row?.energyLabel
        : id === 'PARKING_TYPE' ? row?.eigenOprit : null)
      if (id === 'CUSTOM') {
        for (const f of buildings?.features ?? []) {
          const b = bucketOf(ordinalOf(id, f.properties?.bj), buckets)
          if (b) ranks[String(f.properties?.pandid ?? '')] = b.rank
        }
        return { id, ranks, colors, widths, nodeRanks, connRanks }
      }
      for (const [pandid, ids] of pandConns) {
        let worst = null
        for (const gcId of ids) {
          const o = ordinalOf(id, valueOf(gcRows.get(gcId)))
          if (o != null && (worst == null || o > worst)) worst = o
        }
        const b = bucketOf(worst, buckets)
        if (b) ranks[pandid] = b.rank
      }
      for (const c of geo?.connections ?? []) {
        const b = bucketOf(ordinalOf(id, valueOf(gcRows.get(c.id))), buckets)
        if (b) connRanks[c.id] = b.rank
      }
      return { id, ranks, colors, widths, nodeRanks, connRanks }
    }

    // ELECTRICITY_CONSUMPTION / PV_PRODUCTION: pand = som van de jaartotalen van zijn aansluitingen.
    const field = id === 'PV_PRODUCTION' ? 'produced_MWh' : 'consumed_MWh'
    const toKWh = id === 'ELECTRICITY_CONSUMPTION' && pt === 'RESIDENTIAL'
    for (const [pandid, ids] of pandConns) {
      let sum = null
      for (const gcId of ids) {
        const row = gcRows.get(gcId)
        if (!row) continue
        sum = (sum ?? 0) + (row[field] ?? 0)
      }
      if (sum == null) continue
      const b = bucketOf(toKWh ? sum * 1000 : sum, buckets)
      if (b) ranks[pandid] = b.rank
    }
    // Aansluitingen zonder BAG-pand krijgen hun eigen waarde — in dit gebied hangt daar juist de PV aan.
    for (const c of geo?.connections ?? []) {
      const row = gcRows.get(c.id)
      if (!row) continue
      const v = row[field] ?? 0
      const b = bucketOf(toKWh ? v * 1000 : v, buckets)
      if (b) connRanks[c.id] = b.rank
    }
    return { id, ranks, colors, widths, nodeRanks, connRanks }
  })

  // Legenda-rijen voor GRID_NEIGHBOURS: één rij per lus, met hoeveel panden erin zitten.
  const loopLegend = $derived.by(() => {
    if (mapOverlay !== 'GRID_NEIGHBOURS') return []
    const counts = new Map()
    for (const rank of Object.values(overlayPaint.ranks)) counts.set(rank, (counts.get(rank) ?? 0) + 1)
    const nodeByRank = new Map()
    for (const [nodeId, rank] of Object.entries(overlayPaint.nodeRanks ?? {})) {
      const n = nodeById.get(nodeId)
      if (!nodeByRank.has(rank) && n && LOOP_TYPES.has(n.type)) nodeByRank.set(rank, nodeId)
    }
    return [...counts.entries()]
      .sort((a, b) => a[0] - b[0])
      .map(([rank, count]) => ({ rank, color: loopColor(rank - 1), nodeId: nodeByRank.get(rank) ?? '—', count }))
  })

  // ── G4-③ FILTER-modus: de GC-filter / groepsselectie (spec §6, OL_FilterOptionsGC) ─────────────────────
  // Alle regels zitten in lib/filters.ts; hier alleen de STAAT die het origineel in Zero_Interface aanhoudt:
  // v_filterButton (paneel open + modus), c_selectedFilterOptions, b_inManualFilterSelectionMode,
  // c_filterSelectedGridLoops en de twee handmatige collecties.
  let filterOpen = $state(false)
  let activeFilters = $state([])       // c_selectedFilterOptions (met arg/threshold per rij)
  let manualMode = $state(false)       // b_inManualFilterSelectionMode
  let filterLoops = $state([])         // c_filterSelectedGridLoops
  let filterRegions = $state([])       // G5-F3: c_filterSelectedNeighborhoods (buurtkeuze van de gebruiker)
  let manualSelected = $state([])      // c_manualFilterSelectedGC
  let manualDeselected = $state([])    // c_manualFilterDeselectedGC
  let filterError = $state(null)       // de verbatim "filter geeft geen resultaten"-melding

  // G3-U5: de pand→aansluiting-koppeling komt nu van de ENGINE (`/geo.buildings[].gridConnectionIds` =
  // c_containedGridConnections), niet meer uit een statisch bestand. Gemeten op 25 juli: 219/219 (bedrijven-
  // terrein) en 711/711 (woonwijk) gekoppelde ids zijn echte engine-aansluitingen — de statische BAG-koppeling
  // haalde 208 van 219. De kaart tekent nog de statische voetafdrukken; de FILTER rekent op de engine.
  const engineBuildingOf = $derived.by(() => {
    const m = new Map()
    for (const b of geo?.buildings ?? []) for (const id of b.gridConnectionIds ?? []) m.set(String(id), String(b.id))
    return m
  })
  const engineBuildingConns = $derived.by(() => {
    const m = new Map()
    for (const b of geo?.buildings ?? []) m.set(String(b.id), (b.gridConnectionIds ?? []).map(String))
    return m
  })
  const geoIds = $derived(new Set((geo?.connections ?? []).map((c) => String(c.id))))
  // G5-F3: aansluiting -> buurt, uit `/geo.connections[].regionId`. De buurtgrenzen zelf staan in
  // `/geo.regions[]`; het toewijzen gebeurt server-side op de coördinaat van de aansluiting (declared).
  const regionOf = $derived.by(() => {
    const m = new Map()
    for (const c of geo?.connections ?? []) if (c.regionId) m.set(String(c.id), String(c.regionId))
    return m
  })
  const regions = $derived(geo?.regions ?? [])
  const regionIds = $derived(new Set(regions.map((r) => String(r.id))))
  const gcFacts = $derived(buildFacts({
    rows: data?.gridConnections ?? [], buildingOf: engineBuildingOf, loopOf, geoIds, regionOf,
  }))
  const loopIds = $derived(new Set(gcFacts.map((f) => f.loopId).filter(Boolean)))
  const presence = $derived(presenceOf(gcFacts, loopIds, regionIds))
  const filterMenuRows = $derived(filterMenu(presence))
  const pickers = $derived({ loops: filterLoops, manualSelected, manualDeselected, regions: filterRegions })
  const filterResult = $derived(applyFilters(gcFacts, activeFilters, pickers))
  const selectionIds = $derived(filterResult.ids)
  const filterPrompt = $derived(filterResult.promptKey ? t(filterResult.promptKey) : null)
  /** Waar de groepsresultaten naar heten: de actieve filters, in de volgorde waarin ze aan gingen. */
  const filterSummary = $derived(activeFilters.map((a) => (a.arg ? `${t(filterDef(a.id).labelKey)}: ${a.arg}` : t(filterDef(a.id).labelKey))).join(' + '))

  /**
   * f_applyFilter's revert rule: a filter that is not allowed to return zero and does is NOT applied — the
   * user gets the verbatim error instead of an empty screen. `allowZero` is the one stated deviation: while
   * dragging a lux2 threshold every keystroke would otherwise revert the row, so there the zero stands and only
   * the message appears.
   */
  function commitFilters(next, allowZero = false) {
    const res = applyFilters(gcFacts, next, { loops: filterLoops, manualSelected, manualDeselected, regions: filterRegions })
    if (res.revertedKey && !allowZero) { filterError = t('filter.error.noResults'); return false }
    filterError = res.ids.length === 0 && res.revertedKey ? t('filter.error.noResults') : null
    activeFilters = next
    return true
  }
  // f_setFilter: picking any non-manual filter first clicks button_removeManualSelection.
  function pickFilter(id, arg) {
    const key = arg ? `${id}:${arg}` : id
    if (activeFilters.some((a) => activeKey(a) === key)) return
    const def = filterDef(id)
    const base = id === 'MANUAL_SELECTION' ? [...activeFilters] : activeFilters.filter((a) => a.id !== 'MANUAL_SELECTION')
    commitFilters([...base, { id, arg, threshold: def.threshold?.initial }])
  }
  // f_removeFilter: drop one, re-apply the rest from scratch (that is what applyFilters always does).
  function removeFilter(key) {
    const next = activeFilters.filter((a) => activeKey(a) !== key)
    if (next.length === 0) { clearAllFilters(); return }
    commitFilters(next, true)
  }
  // button_clearFilters: clears grid-loop/manual collections, un-sets MANUAL_SELECTION, f_removeAllFilters.
  function clearAllFilters() {
    activeFilters = []; filterLoops = []; filterRegions = []; manualSelected = []; manualDeselected = []
    manualMode = false; filterError = null
    if (scopeSel?.kind === 'selection') { scopeSel = null; selectedGcId = null }
  }
  function setThreshold(key, value) {
    commitFilters(activeFilters.map((a) => (activeKey(a) === key ? { ...a, threshold: value } : a)), true)
  }
  // button_manualFilterSelection: toggles the mode and sets the MANUAL_SELECTION filter (which may return zero).
  function toggleManualMode() {
    manualMode = !manualMode
    if (manualMode && !activeFilters.some((a) => a.id === 'MANUAL_SELECTION')) {
      commitFilters([...activeFilters, { id: 'MANUAL_SELECTION' }], true)
    }
  }
  // button_removeManualSelection: clears both collections and un-sets the filter.
  function clearManualSelection() {
    manualSelected = []; manualDeselected = []; manualMode = false; filterError = null
    const next = activeFilters.filter((a) => a.id !== 'MANUAL_SELECTION')
    if (next.length === 0) clearAllFilters()
    else commitFilters(next, true)
  }

  /** Which connections a click hit — the engine's own building membership wins over the static footprint list. */
  function clickedConnIds(p) {
    if (p.building) {
      const fromEngine = engineBuildingConns.get(String(p.building.pandid))
      return fromEngine?.length ? fromEngine : (p.building.connIds ?? []).map(String)
    }
    if (p.gcId) return [String(p.gcId)]
    return []
  }
  // f_selectManualFilteredGC: one click toggles ALL connections of the clicked object; already-selected =>
  // deselect (they land in c_manualFilterDeselectedGC, which works subtractively on top of the other filters).
  function toggleManualIds(ids) {
    const sel = new Set(selectionIds)
    const wasSelected = ids.some((id) => sel.has(id))
    const s = new Set(manualSelected), d = new Set(manualDeselected)
    for (const id of ids) { s.delete(id); d.delete(id) }
    for (const id of ids) (wasSelected ? d : s).add(id)
    manualSelected = [...s]; manualDeselected = [...d]
    if (!activeFilters.some((a) => a.id === 'MANUAL_SELECTION')) {
      commitFilters([...activeFilters, { id: 'MANUAL_SELECTION' }], true)
    }
  }
  // f_selectGridLoop: walk the clicked building's parent chain to the loop node and toggle it.
  function toggleLoopOfIds(ids) {
    const loop = ids.map((id) => loopOf(id)).find(Boolean)
    if (!loop) return
    const s = new Set(filterLoops)
    if (s.has(loop)) s.delete(loop); else s.add(loop)
    filterLoops = [...s]
  }

  // The mode's map-click case (spec §7.1, FILTER shares its body with EHUBSELECTION): manual picker first,
  // then the loop picker; every other filter is panel-only and a click does nothing.
  registerMapClickHandler('FILTER', (p) => {
    const ids = clickedConnIds(p)
    if (!ids.length) return
    if (manualMode) { toggleManualIds(ids); return }
    if (activeFilters.some((a) => a.id === 'GRIDTOPOLOGY_SELECTEDLOOP')) toggleLoopOfIds(ids)
  })

  // v_filterButton: selected => panel visible + v_currentUIMode = FILTER; deselected => back to DEFAULT.
  function toggleFilterPanel() {
    filterOpen = !filterOpen
    if (filterOpen) { clearMapSelection(); setUiMode('FILTER') } else { setUiMode('DEFAULT'); clearAllFilters() }
  }

  // f_applyFilter's tail: >1 connection => an ad-hoc EnergyCoop over the selection (the engine's COLLECTIVE
  // aggregation via POST /coop, not a sum of peaks); exactly 1 => that single connection; 0 => the area.
  $effect(() => {
    if (!filterOpen || !live) return
    const ids = selectionIds
    const label = filterSummary
    if (ids.length > 1) { selectedGcId = null; scopeSel = { type: 'coop', id: label, ids, kind: 'selection' } }
    else if (ids.length === 1) { selectedGcId = ids[0]; scopeSel = { type: 'gc', id: ids[0] } }
    else if (scopeSel?.kind === 'selection') { selectedGcId = null; scopeSel = null }
  })

  // ── G4-⑤ De ENERGIEHUB-CONFIGURATOR (tabEHub, spec §gr_hubSliders/§gr_nfatoSettings) ────────────────────
  // Drie OL_UIMode-waarden horen bij dit scherm: EHUBSELECTION (panden voor de hub aanwijzen, deelt FILTER's
  // klik-case), EHUB (het dashboard; de kaart-case is bewust leeg) en CAPACITY_SHARING_SELECTION (twee
  // aansluitingen aanwijzen voor een contract). De staat zelf zit in lib/ehub.svelte.ts; hier alleen de
  // koppeling aan de kaart, de engine en het resultatenpaneel.
  const gcOptions = $derived((data?.gridConnections ?? []).map((g) => ({ id: g.id, type: g.type })))

  /** GET /capacity-sharing: de 8 bedieningen met de bereiken van de bron + de contracten die er al staan. */
  async function refreshCapacitySharing(seedControls = false) {
    if (!live) { ehubState.error = { key: 'ehub.error.offline' }; return }
    try {
      const s = await getCapacitySharing(dataset)
      if (seedControls || ehubState.controls.length === 0) applyControls(s.controls ?? [])
      ehubState.contracts = s.contracts ?? []
      ehubState.flows = s.flows ?? []
      ehubState.hasContracts = !!s.hasContracts
    } catch {
      ehubState.error = { key: 'ehub.error.offline' }
    }
  }

  function toggleEHubPanel() {
    ehubState.open = !ehubState.open
    if (ehubState.open) {
      if (filterOpen) toggleFilterPanel()          // beide panelen staan links; één tegelijk
      clearMapSelection()
      refreshCapacitySharing(true)
    } else {
      exitEnergyHub()
    }
  }

  // f_startEnergyHubConfiguration: pauzeert de simulatie, zet EHUBSELECTION, toont het forced-click scherm.
  function startEnergyHubConfiguration() {
    ehubState.members = []
    ehubState.phase = 'SELECTING'
    ehubState.error = null
    setUiMode('EHUBSELECTION')
  }
  // f_finalizeEnergyHubConfiguration: EHUBSELECTION -> EHUB, en het dashboard leest de coop van de engine.
  function finalizeEnergyHubConfiguration() {
    if (ehubState.members.length < 2) { ehubState.error = { key: 'ehub.selection.needTwo' }; return }
    ehubState.phase = 'ACTIVE'
    setUiMode('EHUB')
    selectedGcId = null
    scopeSel = live ? { type: 'coop', id: 'ehub', ids: [...ehubState.members], kind: 'hub' } : null
  }
  // gr_button_reconfigureEhub: terug naar EHUBSELECTION met de leden nog in de hand.
  function reconfigureEnergyHub() {
    ehubState.phase = 'SELECTING'
    setUiMode('EHUBSELECTION')
    scopeSel = null
  }
  // gr_buttonExit / f_cancelEnergyHubConfiguration: alles terug naar DEFAULT.
  function exitEnergyHub() {
    ehubState.phase = 'IDLE'
    ehubState.members = []
    ehubState.tab = 'HUB'
    resetCapacitySharingSettings()
    setUiMode('DEFAULT')
    if (scopeSel?.kind === 'hub') { scopeSel = null; selectedGcId = null }
  }

  // gr_energieHubButton: zet CAPACITY_SHARING_SELECTION, opent de modal, en pre-seedt de ontvangende
  // aansluiting uit een al geselecteerd gebouw — precies de optionele pre-seed van de OnClickCode.
  function openNfatoSettings() {
    ehubState.tab = 'NFATO'
    ehubState.error = null
    if (!ehubState.recievingGC && selectedGcId) ehubState.recievingGC = selectedGcId
    setUiMode('CAPACITY_SHARING_SELECTION')
  }
  // button_cancelCapacitySharging: f_setTab(HUB) + f_resetCapacitySharingSettings (die zet ook de modus terug).
  function cancelNfato() {
    resetCapacitySharingSettings()
    setUiMode(ehubState.phase === 'ACTIVE' ? 'EHUB' : 'DEFAULT')
  }

  /** De engine-weigering vertalen naar een regel uit de tabel; de letterlijke zin reist mee als detail. */
  function ehubErrorFor(res) {
    const key = res.kind === 'capacity' ? 'ehub.error.capacity'
      : res.kind === 'guard' ? 'ehub.error.needTwo'
        : 'ehub.error.request'
    return { key, detail: res.error }
  }

  // button_confirmCapacitySharingContract: eerst de drie guards (zie validateContract — de bron laat er twee
  // stilletjes falen), dan één POST die het hele wizard-drieluik draait en één keer herrekent.
  async function confirmCapacitySharing() {
    const bad = validateContract()
    if (bad) { ehubState.error = bad; return }
    if (!live) { ehubState.error = { key: 'ehub.error.offline' }; return }
    const pair = { receiving: ehubState.recievingGC, sending: ehubState.sendingGC }
    ehubState.busy = true
    busy = true
    try {
      const res = await postCapacitySharing(dataset, contractRequest())
      if (!res.ok) { ehubState.error = ehubErrorFor(res); return }
      ehubState.contracts = res.contracts ?? []
      ehubState.flows = res.flows ?? []
      ehubState.hasContracts = !!res.hasContracts
      if (res.results) {
        data = res.results
        if (catalog) catalog.scenario = res.results.scenario
      }
      resetCapacitySharingSettings()                       // f_resetCapacitySharingSettings na Voltooi
      setUiMode(ehubState.phase === 'ACTIVE' ? 'EHUB' : 'DEFAULT')
      viewContractPair(pair.receiving, pair.sending)       // de stromen meteen zichtbaar maken
    } catch (e) {
      ehubState.error = { key: 'ehub.error.request', detail: e.message }
    } finally {
      ehubState.busy = false
      busy = false
    }
  }

  // gr_removeCapacitySharingContracts: clearSharedCapacityManagers() over alle actieve aansluitingen.
  async function removeAllCapacitySharing() {
    if (!live) { ehubState.error = { key: 'ehub.error.offline' }; return }
    ehubState.busy = true
    busy = true
    try {
      const res = await postCapacitySharing(dataset, { action: 'clear' })
      if (!res.ok) { ehubState.error = ehubErrorFor(res); return }
      ehubState.contracts = res.contracts ?? []
      ehubState.flows = res.flows ?? []
      ehubState.hasContracts = !!res.hasContracts
      if (res.results) {
        data = res.results
        if (catalog) catalog.scenario = res.results.scenario
      }
      if (scopeSel?.kind === 'contract') { scopeSel = null; selectedGcId = null }
    } catch (e) {
      ehubState.error = { key: 'ehub.error.request', detail: e.message }
    } finally {
      ehubState.busy = false
      busy = false
    }
  }

  /** De twee partijen van een contract als één groep tonen — de engine telt ze collectief op (POST /coop). */
  function viewContractPair(receivingId, sendingId) {
    if (!live || !receivingId || !sendingId || receivingId === sendingId) return
    selectedGcId = null
    scopeSel = { type: 'coop', id: `${sendingId} → ${receivingId}`, ids: [receivingId, sendingId], kind: 'contract' }
  }

  // EHUBSELECTION deelt FILTER's klik-case: een klik zet alle aansluitingen van het aangeklikte object aan/uit.
  registerMapClickHandler('EHUBSELECTION', (p) => {
    const ids = clickedConnIds(p)
    if (!ids.length) return
    const s = new Set(ehubState.members)
    const on = ids.some((id) => s.has(id))
    for (const id of ids) { if (on) s.delete(id); else if (gcIds.has(id)) s.add(id) }
    ehubState.members = [...s]
  })

  // CAPACITY_SHARING_SELECTION -> f_checkGISRegion: eerst de ontvanger, dan de leverancier; de tweede keuze
  // zet de modus zelf terug op DEFAULT (dat doet de bron ook, binnen f_checkGISRegion).
  registerMapClickHandler('CAPACITY_SHARING_SELECTION', (p) => {
    const ids = clickedConnIds(p)
    const id = ids.find((x) => gcIds.has(x)) ?? null
    if (pickCapacitySharingGc(id) === 'sending') setUiMode('DEFAULT')
  })

  /** De panden die de hub-leden beslaan — de kaart omlijnt ze allemaal tijdens EHUBSELECTION. */
  const ehubPandIds = $derived.by(() => {
    if (ehubState.members.length === 0) return []
    const s = new Set()
    for (const id of ehubState.members) { const b = engineBuildingOf.get(id); if (b) s.add(b) }
    return [...s]
  })

  /** The panden the current filter selection covers — the map outlines all of them, not just one. */
  const selectedPandIds = $derived.by(() => {
    if (!filterOpen || selectionIds.length === 0) return []
    const s = new Set()
    for (const id of selectionIds) { const b = engineBuildingOf.get(id); if (b) s.add(b) }
    return [...s]
  })

  /** De twee aansluitingen van een lopende capaciteitsdeling-keuze (ontvanger + leverancier). */
  const nfatoIds = $derived([ehubState.recievingGC, ehubState.sendingGC].filter(Boolean))
  const nfatoPandIds = $derived.by(() => {
    const s = new Set()
    for (const id of nfatoIds) { const b = engineBuildingOf.get(id); if (b) s.add(b) }
    return [...s]
  })

  const mapSelection = $derived(ehubState.open && nfatoIds.length
    ? { pandid: null, pandids: nfatoPandIds, gcIds: nfatoIds, activeGcId: ehubState.sendingGC ?? ehubState.recievingGC }
    : ehubState.open && ehubState.members.length
      ? { pandid: null, pandids: ehubPandIds, gcIds: ehubState.members, activeGcId: null }
      : filterOpen && selectionIds.length
        ? { pandid: null, pandids: selectedPandIds, gcIds: selectionIds, activeGcId: null }
        : buildingSel
      ? { pandid: buildingSel.pandid, pandids: [String(buildingSel.pandid)], gcIds: buildingSel.knownIds, activeGcId: buildingSel.index > 0 ? (buildingSel.connIds[buildingSel.index - 1] ?? null) : null }
      : { pandid: null, pandids: [], gcIds: [], activeGcId: null })
  // Trafo-belasting voor de kaartkleuring, uit de bulk-/results-scalars (L4.4 gridNodes, 11 scalars per knoop):
  // grootste piek (afname of |teruglevering|) / capaciteit; null zonder capaciteit of doorrekening.
  const nodeLoads = $derived.by(() => {
    const out = {}
    for (const n of data?.gridNodes ?? []) {
      const cap = n.capacity_kW ?? 0
      out[n.id] = cap > 0 && (n.peakLoad_kW != null || n.peakFeedin_kW != null)
        ? Math.max(n.peakLoad_kW ?? 0, -(n.peakFeedin_kW ?? 0), 0) / cap
        : null
    }
    return out
  })

  // Baseline voor scenario-vergelijking: de KPI's van "Huidige situatie" per dataset. Deterministisch vastgelegd
  // (imperatief) telkens als er een Huidige-resultaat binnenkomt — niet reactief, om timing-races (gedeelde
  // URL-load die meteen een Custom-staat toepast) en effect-loops te vermijden. Blijft staan bij ander scenario.
  let baselines = $state({})
  function captureBaseline(ds, r) {
    if (r && r.scenario === 'Huidige situatie' && r.kpis) baselines = { ...baselines, [ds]: r.kpis }
  }
  const baseline = $derived(baselines[dataset] ?? null)

  // Schrijf dataset + scenario + sliderwaarden naar de URL-hash zodat de huidige stand deelbaar is.
  // Leest state, schrijft alleen history (geen state) -> geen effect-loop.
  $effect(() => {
    const ds = dataset
    const sc = catalog?.scenario
    const sv = sliderValues
    const p = new URLSearchParams()
    p.set('ds', ds)
    if (sc) p.set('sc', sc)
    if (sv && Object.keys(sv).length) p.set('s', encodeURIComponent(JSON.stringify(sv)))
    const newHash = '#' + p.toString()
    if (location.hash !== newHash) history.replaceState(null, '', newHash)
  })

  function initSliderValues(cat) {
    const v = {}
    for (const t of cat.tabs) for (const g of t.groups) for (const s of g.sliders) v[s.id] = s.value
    return v
  }

  // Load a dataset: try the live engine first (catalog + results); fall back to the static snapshot.
  async function loadDataset(set, cancelled) {
    loading = true
    error = null
    selectedGcId = null
    scopeSel = null
    // A dataset switch is a MODEL RELOAD in the original, so every filter collection resets with it. Without
    // this, loop ids and manual picks from the previous project survive, match nothing, and the next filter is
    // rejected by f_applyFilter's zero rule — measured on 25 July switching bedrijventerrein → woonwijk.
    activeFilters = []
    filterLoops = []
    filterRegions = []
    manualSelected = []
    manualDeselected = []
    manualMode = false
    filterError = null
    // Idem voor de energiehub: leden en de lopende contract-keuze horen bij het vorige project. De CONTRACTEN
    // zelf horen bij de sessie van dat project (de server houdt er één per dataset), dus die worden na de load
    // opnieuw opgehaald in plaats van weggegooid.
    ehubState.phase = 'IDLE'
    ehubState.members = []
    ehubState.tab = 'HUB'
    ehubState.recievingGC = null
    ehubState.sendingGC = null
    ehubState.contracts = []
    ehubState.flows = []
    ehubState.hasContracts = false
    ehubState.error = null
    geo = null
    buildings = null
    net = null
    chargers = null
    congestie = null
    storingen = null
    feeders = null
    // BAG-voetafdrukken zijn een statische laag (los van de engine); laad ze non-blocking naast de topologie.
    fetch(`data/${set}.buildings.geojson`, { cache: 'no-store' })
      .then((r) => (r.ok ? r.json() : null))
      .then((b) => { if (!cancelled() && b) buildings = b })
      .catch(() => {})
    // Elektriciteitsnet: statische laag (flex-lab-net-reconstructie, begrensd tot het gebied); non-blocking.
    fetch(`data/${set}.net.geojson`, { cache: 'no-store' })
      .then((r) => (r.ok ? r.json() : null))
      .then((n) => { if (!cancelled() && n) net = n })
      .catch(() => {})
    // Publieke laadpalen (Open Charge Map): statische laag.
    fetch(`data/${set}.chargers.geojson`, { cache: 'no-store' })
      .then((r) => (r.ok ? r.json() : null))
      .then((c) => { if (!cancelled() && c) chargers = c })
      .catch(() => {})
    // Transportschaarste (NBNL-capaciteitskaart): voedingsgebied-choropleet, statische laag.
    fetch(`data/${set}.congestie.geojson`, { cache: 'no-store' })
      .then((r) => (r.ok ? r.json() : null))
      .then((c) => { if (!cancelled() && c) congestie = c })
      .catch(() => {})
    // Storingen (Liander iStoringen, PC4, rollend 12 mnd): statische laag.
    fetch(`data/${set}.storingen.geojson`, { cache: 'no-store' })
      .then((r) => (r.ok ? r.json() : null))
      .then((s) => { if (!cancelled() && s) storingen = s })
      .catch(() => {})
    // Verzorgingsgebieden (bottom-up uit de flex-lab pand→trafo-koppeling): statische laag, verversbaar.
    fetch(`data/${set}.feeders.geojson`, { cache: 'no-store' })
      .then((r) => (r.ok ? r.json() : null))
      .then((f) => { if (!cancelled() && f) feeders = f })
      .catch(() => {})
    try {
      const [cat, res] = await Promise.all([getCatalog(set), getResults(set)])
      if (cancelled()) return
      catalog = cat
      sliderValues = initSliderValues(cat)
      data = res
      captureBaseline(set, res)
      live = true
      // Grid topology for the map — optional, non-blocking (a geo failure must not break the app).
      getGeo(set).then((g) => { if (!cancelled()) geo = g }).catch(() => {})
      // Capaciteitsdeling-staat van DIT project (bedieningen + contracten) — ook niet-blokkerend.
      getCapacitySharing(set).then((cs) => {
        if (cancelled()) return
        applyControls(cs.controls ?? [])
        ehubState.contracts = cs.contracts ?? []
        ehubState.flows = cs.flows ?? []
        ehubState.hasContracts = !!cs.hasContracts
      }).catch(() => {})
      // Gedeelde staat uit de URL eenmalig toepassen (na het vastleggen van de Huidige-baseline hierboven).
      if (pendingHashApply && (pendingHashApply.s || pendingHashApply.sc)) {
        const body = {}
        if (pendingHashApply.sc) body.scenario = pendingHashApply.sc
        if (pendingHashApply.s) body.values = pendingHashApply.s
        pendingHashApply = null
        postValues(set, body).then(async (r2) => {
          if (cancelled()) return
          data = r2
          try { const cat2 = await getCatalog(set); if (!cancelled()) { catalog = cat2; sliderValues = initSliderValues(cat2) } } catch { /* ignore */ }
        }).catch(() => {})
      } else {
        pendingHashApply = null
      }
    } catch {
      // Engine server not running -> static snapshot, read-only.
      try {
        const r = await fetch(`data/${set}.json`, { cache: 'no-store' })
        if (!r.ok) throw new Error(`${r.status} ${r.statusText}`)
        const d = await r.json()
        if (cancelled()) return
        data = d
        captureBaseline(set, d)
        catalog = null
        live = false
        // Statische kaart-topologie (optioneel, niet-blokkerend): zo verschijnt de kaart ook zonder engine.
        fetch(`data/${set}.geo.json`, { cache: 'no-store' })
          .then((g) => (g.ok ? g.json() : null))
          .then((gj) => { if (!cancelled() && gj) geo = gj })
          .catch(() => {})
      } catch (e2) {
        if (!cancelled()) { error = e2.message; data = null }
      }
    } finally {
      if (!cancelled()) loading = false
    }
  }

  $effect(() => {
    const set = dataset
    try { localStorage.setItem('lux-dataset', set) } catch { /* ignore */ }
    let cancelled = false
    loadDataset(set, () => cancelled)
    return () => { cancelled = true }
  })

  // Onthoud de ondergrond-keuze over reloads. 'kaart' volgt het thema vanzelf (zie resolvedBasemap),
  // dus geen aparte thema->ondergrond-koppeling meer nodig.
  $effect(() => { const b = basemap; try { localStorage.setItem('lux-basemap', b) } catch { /* ignore */ } })

  // The header is flex-wrap: on a narrow window it grows to two rows — measured on this machine, 59px at
  // a 1600px window and 107px at 1280px — and then every fixed number underneath it is wrong. E1 named
  // this ResizeObserver as the follow-up and left --lux-header-gap at a flat 72px; the top strip is what
  // makes it visible, because with a flat 72px the strip disappears behind a wrapped header.
  // This only READS the existing <header> element (its markup belongs to PR #42 and is not touched) and
  // writes the measured height + 13px of air to --lux-header-gap on <html>; --lux-header-offset follows on
  // its own. Without the observer the flat 72px from lux-tokens.css simply stays.
  $effect(() => {
    if (typeof ResizeObserver === 'undefined') return
    const el = document.querySelector('header')
    if (!el) return
    const apply = () => {
      const h = Math.round(el.getBoundingClientRect().height)
      if (h > 0) document.documentElement.style.setProperty('--lux-header-gap', `${h + 13}px`)
    }
    apply()
    const ro = new ResizeObserver(apply)
    ro.observe(el)
    return () => { ro.disconnect(); document.documentElement.style.removeProperty('--lux-header-gap') }
  })

  // --- Debounced POST on slider moves (absolute setters -> sending the changed sliders is idempotent) ---
  let pending = {}
  let timer = null
  function onSliderInput(id, value) {
    pending = { ...pending, [id]: value }
    if (timer) clearTimeout(timer)
    timer = setTimeout(flushPending, 220)
  }
  async function flushPending() {
    const values = pending
    pending = {}
    busy = true
    try {
      const res = await postValues(dataset, { values })
      data = res
      if (catalog) catalog.scenario = res.scenario // manual edit -> "Custom"
    } catch (e) {
      error = e.message
    } finally {
      busy = false
    }
  }

  async function onScenarioPick(name) {
    if (!catalog) return
    busy = true
    try {
      const res = await postValues(dataset, { scenario: name })
      data = res
      captureBaseline(dataset, res)
      const cat = await getCatalog(dataset) // re-read: preset values may have moved the sliders
      catalog = cat
      sliderValues = initSliderValues(cat)
    } catch (e) {
      error = e.message
    } finally {
      busy = false
    }
  }

</script>

{#if geo}
  <div class="fixed inset-0 z-0" data-testid="map-host" data-uimode={uiModeState.current} data-overlay={mapOverlay}>
    <MapView {geo} {buildings} {net} {chargers} {congestie} {storingen} {feeders} {showNet} {knelpunt} {nodeLoads} {showChargers} {showCongestie} {congMode} {showStoringen} {showFeeders} {feederLevel} {viewDim} basemap={resolvedBasemap} {dataset}
             onselect={onMapConn} onselectnode={onMapNode} onbuilding={onMapBuilding} onbackground={clearMapSelection}
             {overlayPaint} selection={mapSelection} />
  </div>
  {#if !portalOpen}
    <MapOverlayStrip {dataset} overlay={mapOverlay} {resultsReady} open={overlayOpen} {congestionDirection} {loopLegend}
                     onselect={selectOverlay} ondirection={(d) => (congestionDirection = d)} ontoggle={(o) => (overlayOpen = o)} />
  {/if}
{/if}

<header class="sticky inset-x-0 top-0 z-30 flex flex-wrap items-center gap-3 border-b border-border bg-surface/90 px-4 py-3 backdrop-blur-md lg:fixed lg:gap-4 lg:px-6">
  <h1 class="flex"><Logo height={34} /></h1>
  <span class="lux-status lux-status--success" title="Draait volledig zonder AnyLogic: Java + JDBC + Jackson">
    <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="3" aria-hidden="true"><path d="M20 6 9 17l-5-5"/></svg>
    AnyLogic-vrij
  </span>
  {#if live}
    <span class="lux-status lux-status--info" title="Verbonden met de headless-engine server: sliders herrekenen live">
      <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true"><path d="M13 2 3 14h7l-1 8 10-12h-7z"/></svg>
      Live engine
    </span>
  {:else}
    <span class="lux-status lux-status--warning" title="Engine-server niet bereikbaar — statische momentopname; start spike/tools/run_server.ps1 voor interactieve sliders">
      <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M12 8v4M12 16h.01"/></svg>
      Statisch
    </span>
  {/if}
  <div class="flex-1"></div>
  <SegmentedControl options={datasets} bind:value={dataset} ariaLabel="Kies dataset" />
  <SegmentedControl options={dims} bind:value={viewDim} ariaLabel="Aanzicht: 2D, 3D of 3D+" />
  <SegmentedControl options={basemaps} bind:value={basemap} ariaLabel="Ondergrond" />
  <!-- Lagen-popover: aan/uit per kaartlaag. -->
  <div class="relative">
    <button
      type="button"
      onclick={() => (layersOpen = !layersOpen)}
      aria-expanded={layersOpen}
      title="Kaartlagen kiezen"
      class="flex h-8 items-center gap-1.5 rounded-full border px-3 text-xs font-medium transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {layersOpen || knelpunt ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
      <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="m12 2 9 5-9 5-9-5 9-5Z"/><path d="m3 12 9 5 9-5"/><path d="m3 17 9 5 9-5"/></svg>
      Lagen
    </button>
    {#if layersOpen}
      <button type="button" class="fixed inset-0 z-20 cursor-default" aria-label="Sluiten" onclick={() => (layersOpen = false)}></button>
      <div class="absolute right-0 top-9 z-30 w-64 rounded-lg border border-border bg-surface p-2 shadow-lg">
        <p class="px-2 pb-1 pt-1 font-heading text-xs font-semibold text-faint">Elektriciteitsnet</p>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs text-text hover:bg-border/40">
          <input type="checkbox" bind:checked={showNet} class="accent-accent" />
          Net-lijnen &amp; stations
        </label>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs {showNet ? 'text-text' : 'text-faint'} hover:bg-border/40">
          <input type="checkbox" bind:checked={knelpunt} disabled={!showNet} class="accent-accent" />
          Trafo-knelpunten (belasting)
        </label>
        <p class="px-2 pt-1 text-[11px] leading-snug text-faint">Kleurt de trafo's naar piek/capaciteit — netkaart-laag geschat, modelknopen berekend uit de doorrekening. Klik een trafo voor het belasting-detail.</p>
        <p class="px-2 pb-1 pt-2 font-heading text-xs font-semibold text-faint">Extra lagen</p>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs text-text hover:bg-border/40">
          <input type="checkbox" bind:checked={showChargers} class="accent-accent" />
          Publieke laadpalen
        </label>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs text-text hover:bg-border/40">
          <input type="checkbox" bind:checked={showStoringen} class="accent-accent" />
          Storingen (12 mnd, PC4)
        </label>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs text-text hover:bg-border/40">
          <input type="checkbox" bind:checked={showCongestie} class="accent-accent" />
          Transportschaarste (voedingsgebieden)
        </label>
        {#if showCongestie}
          <div class="flex items-center gap-1 px-2 pb-1 pt-0.5">
            <button type="button" onclick={() => (congMode = 'afname')} class="rounded px-2 py-0.5 text-[11px] {congMode === 'afname' ? 'bg-accent/15 text-accent' : 'text-muted hover:text-text'}">afname (LDN)</button>
            <button type="button" onclick={() => (congMode = 'opwek')} class="rounded px-2 py-0.5 text-[11px] {congMode === 'opwek' ? 'bg-accent/15 text-accent' : 'text-muted hover:text-text'}">opwek (ODN)</button>
          </div>
        {/if}
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs text-text hover:bg-border/40">
          <input type="checkbox" bind:checked={showFeeders} class="accent-accent" />
          Verzorgingsgebieden (LV/MS/HV)
        </label>
        {#if showFeeders}
          <div class="flex items-center gap-1 px-2 pb-1 pt-0.5">
            {#each [['LV', 'LS-trafo'], ['MS', 'MS-station'], ['HV', 'HV-station']] as [lvl, lbl]}
              <button type="button" onclick={() => (feederLevel = lvl)} class="rounded px-2 py-0.5 text-[11px] {feederLevel === lvl ? 'bg-accent/15 text-accent' : 'text-muted hover:text-text'}">{lbl}</button>
            {/each}
          </div>
          <p class="px-2 pb-1 text-[11px] leading-snug text-faint">Bottom-up uit de pand→trafo-koppeling (flex-lab). Hoger niveau = optelsom van het lagere. Klik een gebied voor de geneste keten.</p>
        {/if}
      </div>
    {/if}
  </div>
  <!-- v_filterButton (gr_additionalOptionsButtons): opent gr_filterInterface en zet v_currentUIMode op FILTER. -->
  <button
    type="button"
    onclick={toggleFilterPanel}
    aria-pressed={filterOpen}
    data-testid="filter-button"
    title={t('filter.panel.title')}
    class="flex h-8 items-center gap-1.5 rounded-full border px-3 text-xs font-medium transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {filterOpen ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M3 5h18l-7 8v6l-4 2v-8L3 5Z"/></svg>
    {t('filter.panel.open')}
    {#if filterOpen && selectionIds.length}<span class="rounded-full bg-accent px-1.5 text-[10px] font-bold text-white">{selectionIds.length}</span>{/if}
  </button>
  <!-- tabEHub: de energiehub-configurator (gr_hubSliders). In het origineel een tab in de linker tabstrip;
       hier een knop naast de filter, zodat beide panelen dezelfde plek en dezelfde regels delen. -->
  <button
    type="button"
    onclick={toggleEHubPanel}
    aria-pressed={ehubState.open}
    data-testid="ehub-button"
    title={t('ehub.panel.title')}
    class="flex h-8 items-center gap-1.5 rounded-full border px-3 text-xs font-medium transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {ehubState.open ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="3"/><path d="M12 2v5M12 17v5M2 12h5M17 12h5"/></svg>
    {t('ehub.panel.open')}
    {#if ehubState.contracts.length}<span class="rounded-full bg-accent px-1.5 text-[10px] font-bold text-white">{ehubState.contracts.length}</span>{/if}
  </button>
  <!-- Legenda-popover: uitklapbaar naast 'Lagen', zelfde stijl. Toont alleen de symbolen van de actieve lagen. -->
  <div class="relative">
    <button
      type="button"
      onclick={() => (legendOpen = !legendOpen)}
      aria-expanded={legendOpen}
      title="Legenda tonen"
      class="flex h-8 items-center gap-1.5 rounded-full border px-3 text-xs font-medium transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {legendOpen ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
      <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M8 6h13M8 12h13M8 18h13"/><path d="M3 6h.01M3 12h.01M3 18h.01"/></svg>
      Legenda
    </button>
    {#if legendOpen}
      <button type="button" class="fixed inset-0 z-20 cursor-default" aria-label="Sluiten" onclick={() => (legendOpen = false)}></button>
      <div class="absolute right-0 top-9 z-30 w-72 rounded-lg border border-border bg-surface p-2 shadow-lg">
        <div class="flex flex-col gap-1.5 px-1 py-1 text-xs text-muted">
          {#if showNet && net}
            <span class="font-heading font-semibold text-faint">Elektriciteitsnet <span class="font-normal text-muted">(spanning: kleur + dikte + dash)</span></span>
            <span class="flex items-center gap-1.5"><span class="lg-line" style="background:#0077bb;height:2px"></span>MS 10 kV</span>
            <span class="flex items-center gap-1.5"><span class="lg-line" style="background:#009988;height:2.5px"></span>MS 20–30 kV</span>
            <span class="flex items-center gap-1.5"><span class="lg-line lg-dash" style="--c:#cc3311;height:3.5px"></span>HV 50–150 kV</span>
            <span class="flex items-center gap-1.5"><span class="lg-line lg-dash" style="--c:#ffaa00;height:4px"></span>EHV 220–380 kV</span>
            <span class="flex items-center gap-1.5"><span class="lg-line lg-dash" style="--c:#9a9a94;height:1.5px"></span>brug (geschat)</span>
            <span class="flex items-center gap-1.5"><span class="lg-dot" style="width:11px;height:11px;background:#e24b4a"></span>HV-station</span>
            <span class="flex items-center gap-1.5"><span class="lg-dot" style="width:10px;height:10px;background:#ffffff"></span>Hoofdstation</span>
            <span class="flex items-center gap-1.5"><span class="lg-dot" style="width:7px;height:7px;background:#34d399"></span>LS-trafo (Netstation)</span>
            {#if knelpunt}
              <span class="my-0.5 h-px bg-border"></span>
              <span class="font-heading font-semibold text-faint">Trafo-belasting <span class="font-normal text-muted">(piek/capaciteit · netkaart geschat, modelknopen berekend)</span></span>
              <span class="flex items-center gap-1.5"><span class="lg-dot" style="width:9px;height:9px;background:#22c55e"></span>&lt; 60% ruim</span>
              <span class="flex items-center gap-1.5"><span class="lg-dot" style="width:9px;height:9px;background:#eab308"></span>60–80%</span>
              <span class="flex items-center gap-1.5"><span class="lg-dot" style="width:9px;height:9px;background:#f59e0b"></span>80–100% krap</span>
              <span class="flex items-center gap-1.5"><span class="lg-dot" style="width:9px;height:9px;background:#dc2626"></span>&gt; 100% overbelast</span>
              <span class="flex items-center gap-1.5"><span class="lg-dot" style="width:9px;height:9px;background:#6b7280"></span>onbekend</span>
            {/if}
            <span class="my-0.5 h-px bg-border"></span>
          {/if}
          {#if showCongestie && congestie}
            <span class="font-heading font-semibold text-faint">Transportschaarste <span class="font-normal text-muted">({congMode === 'opwek' ? 'opwek/ODN' : 'afname/LDN'})</span></span>
            <span class="flex items-center gap-1.5"><span class="lg-sw" style="background:#22c55e"></span>ruim</span>
            <span class="flex items-center gap-1.5"><span class="lg-sw" style="background:#eab308"></span>beperkt</span>
            <span class="flex items-center gap-1.5"><span class="lg-sw" style="background:#f97316"></span>vol</span>
            <span class="flex items-center gap-1.5"><span class="lg-sw" style="background:#dc2626"></span>wachtrij/congestie</span>
            <span class="my-0.5 h-px bg-border"></span>
          {/if}
          {#if showStoringen && storingen}
            <span class="font-heading font-semibold text-faint">Storingen <span class="font-normal text-muted">(12 mnd, PC4)</span></span>
            <span class="flex items-center gap-1.5"><span class="lg-sw" style="background:#fde68a"></span>1–4</span>
            <span class="flex items-center gap-1.5"><span class="lg-sw" style="background:#fb923c"></span>5–9</span>
            <span class="flex items-center gap-1.5"><span class="lg-sw" style="background:#dc2626"></span>10+</span>
            <span class="my-0.5 h-px bg-border"></span>
          {/if}
          {#if showFeeders && feeders}
            <span class="font-heading font-semibold text-faint">Verzorgingsgebieden <span class="font-normal text-muted">({feederLevel === 'LV' ? 'LS-trafo' : feederLevel === 'MS' ? 'MS-station' : 'HV-station'})</span></span>
            <span class="flex items-center gap-1.5"><span class="lg-sw" style="background:{FEEDER_COLORS[feederLevel]};opacity:0.7"></span>gebied · optelsom van de gekoppelde panden</span>
            <span class="flex items-center gap-1.5"><span class="lg-line lg-dash" style="--c:{FEEDER_COLORS[feederLevel]};height:2px"></span>hiërarchie geschat (attach-brug)</span>
            <span class="my-0.5 h-px bg-border"></span>
          {/if}
          {#if showChargers && chargers}
            <span class="flex items-center gap-1.5"><span class="lg-dot" style="width:9px;height:9px;background:#a855f7"></span>Publieke laadpaal</span>
          {/if}
          <span class="flex items-center gap-1.5"><span class="lg-sq" style="background:var(--lux-accent-fill)"></span>Gebouw (BAG-pand)</span>
          <span class="flex items-center gap-1.5"><span class="lg-dot" style="width:6px;height:6px;background:var(--lux-text-muted)"></span>Aansluiting (model)</span>
        </div>
      </div>
    {/if}
  </div>
  <button
    type="button"
    onclick={() => (showIntro = true)}
    aria-label="Uitleg tonen"
    title="Uitleg tonen"
    class="grid h-8 w-8 place-items-center rounded-full border border-border text-muted transition hover:border-accent hover:text-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50">
    <span class="font-heading text-base font-semibold">?</span>
  </button>
  <ThemeToggle />
</header>

<Onboarding open={showIntro} onclose={closeIntro} />

<!-- Kaartlaag geweigerd (verbatim melding van f_setMapOverlay; de kaart valt terug op Standaard). -->
{#if overlayBlocked}
  <div class="pointer-events-auto fixed left-1/2 top-[var(--lux-header-offset)] z-40 w-[min(460px,92vw)] -translate-x-1/2 lux-panel p-3 text-xs" role="alert" data-testid="overlay-blocked">
    <div class="flex items-start justify-between gap-2">
      <span class="text-text">{overlayBlocked}</span>
      <button type="button" onclick={() => (overlayBlocked = null)} aria-label={t('map.building.close')}
              class="-mr-1 -mt-1 grid h-5 w-5 shrink-0 place-items-center rounded text-faint hover:text-text">✕</button>
    </div>
  </div>
{/if}

<!-- gr_filterInterface (§6) + de FILTERMODUS-titel van f_setForcedClickScreenTitleText. -->
<!-- E2, measured in the remake's own Level.level.xml (Zero_Interface, read-only clone): the mode title
     txt_forcedClickTitle is one of only 7 shapes on the whole shell set in the DISPLAY face HolonBLOCK2,
     and at 28 pt it is the largest text there. LUX2 had it at 12 px in the heading face — the smallest
     step on the scale. Now display face, --lux-text-lg. Named deviation: the remake's 28 pt is an
     AnyLogic canvas point size and its pixel equivalent is unmeasurable without a screenshot of the
     running model (card A-27), so the step is taken on the LUX scale, not converted. -->
{#if filterOpen && data}
  <div class="pointer-events-none fixed left-1/2 top-[var(--lux-header-offset)] z-40 -translate-x-1/2 rounded-full border border-accent bg-accent/10 px-4 py-1.5 font-display text-lg tracking-wide text-accent"
       data-testid="filter-mode-title">{t('filter.title.mode')}</div>
  <FilterPanel menu={filterMenuRows} active={activeFilters} {pickers} {manualMode} {selectionIds} {regions}
               ontoggleregion={(id) => { filterRegions = filterRegions.includes(id)
                 ? filterRegions.filter((r) => r !== id) : [...filterRegions, id]
                 commitFilters([...activeFilters], true) }}
               typeCensus={presence.types} total={gcFacts.length}
               errorText={filterError} promptText={filterPrompt}
               onpick={pickFilter} onremove={removeFilter} onclearall={clearAllFilters}
               ontogglemanual={toggleManualMode} onclearmanual={clearManualSelection}
               onthreshold={setThreshold} onclose={toggleFilterPanel}
               onpickgc={(id) => { selectedGcId = id; if (live) scopeSel = { type: 'gc', id } }} />
{/if}

<!-- tabEHub gr_hubSliders + gr_nfatoSettings: de 2-standen configurator. De modal (NFATO) ligt naast het
     paneel (HUB), zoals de bron ze met f_setTab wisselt op dezelfde XCode/YCode-plek. -->
{#if ehubState.open && data}
  <!-- De losse "EHUB SELECTIE"-pil is weg: het selectiepaneel draagt sinds de AnyLogic-volgorde zijn eigen
       titel over de kaart, dus de pil stond er twee keer (Z5, verzoek 2). -->

  <EHubPanel onclose={toggleEHubPanel}
             onstart={startEnergyHubConfiguration}
             onfinalize={finalizeEnergyHubConfiguration}
             oncancelselection={exitEnergyHub}
             onreconfigure={reconfigureEnergyHub}
             onexit={exitEnergyHub}
             onaddnfato={openNfatoSettings}
             onremoveall={removeAllCapacitySharing}
             onviewpair={viewContractPair}
             onviewpipes={() => (showNet = !showNet)}
             pipesOn={showNet}
             ondismisserror={() => (ehubState.error = null)} />
  {#if ehubState.tab === 'NFATO'}
    <CapacitySharingModal {gcOptions} onconfirm={confirmCapacitySharing} oncancel={cancelNfato} />
  {/if}
{/if}

<!-- Multi-GC pandklik: de adres-keuze van §8 (index 0 = pandtotaal). -->
{#if showPicker}
  <div class="pointer-events-auto fixed left-1/2 top-[var(--lux-header-offset)] z-30 w-[min(340px,92vw)] -translate-x-1/2">
    <GcPicker pandid={buildingSel.pandid}
              entries={buildingSel.connIds.map((id) => ({ id, known: gcIds.has(id) }))}
              index={buildingSel.index}
              onpick={applyBuildingIndex}
              onclose={clearMapSelection} />
  </div>
{/if}

<!-- Kaart-detail (mini-kaart): bij klik op een aansluiting ZONDER live detailpaneel (statische modus, of
     detailpaneel gesloten). In live-modus neemt het per-scope-detailpaneel rechts het over (L5.4). -->
{#if selectedGc && !(live && scopeSel) && !showPicker}
  <div class="pointer-events-auto fixed left-1/2 top-[var(--lux-header-offset)] z-30 w-[min(360px,92vw)] -translate-x-1/2 lux-panel p-4">
    <div class="flex items-start justify-between gap-2">
      <div class="min-w-0">
        <div class="text-xs text-faint">Aansluiting</div>
        <div class="break-all font-heading text-sm font-semibold">{selectedGc.id}</div>
      </div>
      <button type="button" onclick={() => (selectedGcId = null)} aria-label="Sluiten"
              class="-mr-1 -mt-1 grid h-6 w-6 shrink-0 place-items-center rounded text-faint hover:text-text">
        <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"/></svg>
      </button>
    </div>
    <div class="mt-3 grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
      <div><div class="text-xs text-faint">Productie</div><div class="tabular-nums">{fmtMWh(selectedGc.produced_MWh)} <span class="text-xs text-muted">MWh</span></div></div>
      <div><div class="text-xs text-faint">Verbruik</div><div class="tabular-nums">{fmtMWh(selectedGc.consumed_MWh)} <span class="text-xs text-muted">MWh</span></div></div>
      <div><div class="text-xs text-faint">Import</div><div class="tabular-nums">{fmtMWh(selectedGc.import_MWh)} <span class="text-xs text-muted">MWh</span></div></div>
      <div><div class="text-xs text-faint">Export</div><div class="tabular-nums">{fmtMWh(selectedGc.export_MWh)} <span class="text-xs text-muted">MWh</span></div></div>
      <div><div class="text-xs text-faint">Piek afname</div><div class="tabular-nums">{fmt1(selectedGc.peakDelivery_kW)} <span class="text-xs text-muted">kW</span></div></div>
      <div><div class="text-xs text-faint">Piek teruglev.</div><div class="tabular-nums">{fmt1(selectedGc.peakFeedin_kW)} <span class="text-xs text-muted">kW</span></div></div>
    </div>
  </div>
{/if}

<!-- Indeterminate voortgangsbalk tijdens de eerste load en tijdens een recompute (~10s) -->
{#if loading || busy}
  <div class="fixed inset-x-0 top-0 z-40 h-[2px] overflow-hidden bg-accent/15" aria-hidden="true">
    <div class="progress-bar h-full bg-accent"></div>
  </div>
{/if}

<!-- The three zones of the original, in its order: strip on top, then left rail / map / right rail.
     The grid itself is in the <style> block at the bottom of this file. -->
<main aria-busy={loading || busy} class="zone-grid pointer-events-auto relative z-20 space-y-3 px-3 pb-6 lg:pointer-events-none lg:fixed lg:inset-0 lg:space-y-0 lg:p-0">
  <!-- Zone Z6 — always rendered, also while loading and on an error, so the band under the header
       (--lux-header-offset) has the same height in every state. -->
  <div class="zone-strip pointer-events-none">
    <TopStrip timeParameters={data?.timeParameters ?? null} />
  </div>
  {#if error}
    <div class="pointer-events-auto mx-auto mt-4 w-[min(560px,92vw)] lux-panel p-4 text-danger-fg lg:absolute lg:left-1/2 lg:top-[var(--lux-header-offset)] lg:mt-0 lg:-translate-x-1/2">
      Kon dataset <code>{dataset}</code> niet laden ({error}). Start de engine-server met
      <code>powershell spike/tools/run_server.ps1</code>, of genereer de statische data met
      <code>run_loader.ps1</code> / <code>run_woonwijk.ps1</code>.
    </div>
  {:else if loading}
    <!-- Skeleton van de echte layout, zodat de dataset lijkt te materialiseren i.p.v. een lege 'Laden…' -->
    <div class="panel-dock panel-left lux-scroll pointer-events-auto w-full">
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
    <div class="panel-dock panel-right lux-scroll pointer-events-auto w-full">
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
    <div class="panel-dock panel-left lux-scroll pointer-events-auto relative w-full">
      <!-- gr_filterOverlay (§6): in FILTER-modus slikken rect_filterModusSettingClickBlocker /
           ...SettingBlocker de kliks op het slider-gebied, met de verbatim uitleg erbij. -->
      <!-- EHUBSELECTION deelt deze blokkade: de bron toont daar hetzelfde filter-interface (spec §7.1). -->
      {#if filterOpen || ehubState.phase === 'SELECTING'}
        <div class="filter-blocker" data-testid="filter-blocker" aria-hidden="true">
          <p>{t('filter.overlay.blockExplanation')}</p>
        </div>
      {/if}
      {#if live && catalog}
        <ControlPanel {catalog} bind:sliderValues oninput={onSliderInput} onscenario={onScenarioPick} {busy}
                      onehub={toggleEHubPanel} ehubOpen={ehubState.open} />
      {:else}
        <Panel title="Interactieve sliders">
          <p class="text-sm text-muted">De engine-server draait niet, dus dit is een statische momentopname.</p>
          <p class="mt-3 text-xs text-faint">Start <code>powershell spike/tools/run_server.ps1</code> en herlaad om de sliders live het jaar te laten herrekenen.</p>
        </Panel>
      {/if}
    </div>

    <!-- Right panel: gebiedsresultaten, of (L5.4) het per-scope-detailpaneel na een kaartklik op pand/trafo -->
    <div class="panel-dock panel-right lux-scroll pointer-events-auto w-full">
      {#if live && scopeSel}
        {#if companyAvailable && rightView !== 'company'}
          <!-- Aanzichtkeuze, alleen bij een bedrijfsaansluiting: de aansluiting zelf, of het bedrijfsscherm.
               Verborgen zodra het bedrijfsportaal open staat: dat is een volledig scherm en heeft zijn eigen
               "Terug naar hoofdscherm" (Z4, AnyLogic-volgorde). -->
          <div class="mb-3 flex gap-1" role="tablist" aria-label="Aanzicht van deze aansluiting" data-testid="company-view-switch">
            <button role="tab" aria-selected={rightView === 'scope'}
                    class="lux-btn lux-btn--sm {rightView === 'scope' ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                    onclick={() => (rightView = 'scope')}>Aansluiting</button>
            <button role="tab" aria-selected={rightView === 'company'}
                    class="lux-btn lux-btn--sm {rightView === 'company' ? 'lux-btn--primary' : 'lux-btn--ghost'}"
                    onclick={() => (rightView = 'company')}>Bedrijfsscherm</button>
          </div>
        {/if}
        {#if companyAvailable && rightView === 'company'}
          <CompanyPanel {dataset} gcId={scopeSel.id} payload={data} {busy}
                        onback={() => { rightView = 'scope'; scopeSel = null }}
                        onpick={(id) => { selectedGcId = id; scopeSel = { type: 'gc', id } }}
                        onresults={(res) => { data = res; if (catalog) catalog.scenario = res.scenario }} />
        {:else}
          <ScopePanel {dataset} scope={scopeSel} payload={data} {busy}
                      onback={() => (scopeSel = null)}
                      onpick={(sel) => { scopeSel = sel; if (sel.type === 'gc') selectedGcId = sel.id }} />
        {/if}
      {:else}
        <ResultsPanel {data} {busy} {dataset} {live} highlightId={selectedGcId} {baseline} />
      {/if}
    </div>
  {/if}
</main>

<style>
  /* Indeterminate voortgangsbalk (schuift herhaald over de volle breedte). */
  .progress-bar { width: 35%; will-change: transform; animation: lux-progress 1.15s ease-in-out infinite; }
  @keyframes lux-progress {
    0%   { transform: translateX(-110%); }
    100% { transform: translateX(400%); }
  }
  @media (prefers-reduced-motion: reduce) {
    .progress-bar { animation-duration: 0.01ms; width: 100%; opacity: 0.6; }
  }

  /* ── THE ZONE GRID — the original's rough order (plan "Svelte UI in the AnyLogic order", phase 1) ──
     The original app lays its screens out like this (measured off screenshots-anylogic\chrome_qj2sOwbncI.png,
     a 2500 px window: left rail 0-18 %, map 18.7-67 %, right rail 68.8-99 %, strip across the top):

         ┌──────────────────────────────────────────────────────┐
         │ strip   Z6: clock · weather · logos, full width      │
         ├──────────┬─────────────────────┬─────────────────────┤
         │ Z1 rail  │ Z3 map              │ Z2 rail             │
         │ scenario │ (shows through)     │ results tabs        │
         │ + types  │                     │                     │
         │ + card   │                     │                     │
         └──────────┴─────────────────────┴─────────────────────┘

     From lg up this <main> IS that grid; the column widths are the --lux-rail-* tokens, so one place
     decides them and the components that have to clear a rail can read --lux-dock-left-clear /
     --lux-dock-right-clear instead of hardcoding 360 / 464 px.

     WHAT STAYS DIFFERENT ON PURPOSE (ground rule 3 — the web version wins where it is nicer): the map
     is NOT inside the middle column. It is full-bleed behind the whole grid and the two rails float
     over it, which AnyLogic cannot do. The grid only decides where the rails sit and how wide they
     are; the middle column is the air between them, and that air is where the map shows through.
     Nothing that floats today was un-floated. Below lg everything stacks in document order, unchanged.

     Replaces the previous absolute docking (top/bottom/left/right + fixed widths). The rails land on
     exactly the number every floating panel and the map read-out already use: padding-top
     (--lux-header-gap, 72px with an unwrapped header) + strip 40 + row-gap 12 = --lux-header-offset.
     Measured on a 1600x900 window: strip at y=72, both rails at y=124, columns 336 / 776 / 440. */
  @media (min-width: 1024px) {
    .zone-grid {
      display: grid;
      grid-template-columns: var(--lux-rail-left-w) minmax(0, 1fr) var(--lux-rail-right-w);
      grid-template-rows: var(--lux-strip-h) minmax(0, 1fr);
      grid-template-areas:
        "strip     strip strip"
        "rail-left map   rail-right";
      column-gap: var(--lux-zone-gap);
      row-gap: var(--lux-zone-gap);
      padding: var(--lux-header-gap) var(--lux-zone-gap) var(--lux-zone-gap);
    }
    .zone-strip { grid-area: strip; }
    .panel-dock {
      /* relative, not static: the filter blocker inside the left rail positions against this box. */
      position: relative;
      min-height: 0;
      overflow-y: auto;
    }
    .panel-dock.panel-left { grid-area: rail-left; padding-right: var(--lux-space-1); }
    .panel-dock.panel-right { grid-area: rail-right; padding-left: var(--lux-space-1); }
  }
  /* Wide screens give the results rail more width, so the chosen chart gets something like the roomy
     canvas the original has — there the right column is ~30 % of the window. Was 560px from 1600px up;
     now --lux-rail-right-w-wide (600px) from 1700px up, because at exactly 1600 the map column was left
     with 616px against 600px of results, and then the map is no longer the middle of anything.
     Measured: 1600px window -> columns 336 / 776 / 440; 1700px -> 336 / 716 / 600. */
  @media (min-width: 1700px) {
    .zone-grid { grid-template-columns: var(--lux-rail-left-w) minmax(0, 1fr) var(--lux-rail-right-w-wide); }
  }

  /* gr_filterOverlay: de klik-blokkade over het scenario/slider-gebied tijdens FILTER-modus. */
  .filter-blocker {
    position: absolute;
    inset: 0;
    z-index: 5;
    display: grid;
    place-items: center;
    padding: var(--lux-space-4);
    border-radius: var(--lux-radius-md);
    background: color-mix(in srgb, var(--lux-surface) 78%, transparent);
    backdrop-filter: blur(2px);
  }
  .filter-blocker p {
    max-width: 15rem;
    text-align: center;
    font-size: var(--lux-text-xs);
    font-weight: 600;
    line-height: 1.4;
    color: var(--lux-text-muted);
  }

  /* Legenda-symbolen (spiegelt MapView): kleine lijn-/punt-/vlak-swatches in de Legenda-popover. */
  .lg-dot { display: inline-block; border-radius: 9999px; flex: none; }
  .lg-sq { display: inline-block; width: 11px; height: 9px; border-radius: 2px; flex: none; }
  .lg-line { display: inline-block; width: 16px; border-radius: 1px; flex: none; }
  .lg-dash { background: repeating-linear-gradient(90deg, var(--c) 0 4px, transparent 4px 7px) !important; }
  .lg-sw { display: inline-block; width: 12px; height: 10px; border-radius: 2px; opacity: 0.55; flex: none; }
</style>
