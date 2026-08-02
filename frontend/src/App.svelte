<script>
  import { tick, untrack } from 'svelte'
  import ThemeToggle from './lib/components/ThemeToggle.svelte'
  import LanguageSwitch from './lib/components/LanguageSwitch.svelte'
  import SegmentedControl from './lib/components/SegmentedControl.svelte'
  import Panel from './lib/components/Panel.svelte'
  import ControlPanel from './lib/components/ControlPanel.svelte'
  import ResultsPanel from './lib/components/ResultsPanel.svelte'
  import RunQueueBar from './lib/components/RunQueueBar.svelte'
  import ScopePanel from './lib/components/ScopePanel.svelte'
  import CompanyPanel from './lib/components/CompanyPanel.svelte'
  import MapView from './lib/components/MapView.svelte'
  import MapOverlayStrip from './lib/components/MapOverlayStrip.svelte'
  import GcPicker from './lib/components/GcPicker.svelte'
  import FilterPanel from './lib/components/FilterPanel.svelte'
  import EHubCard from './lib/components/EHubCard.svelte'
  import EHubSelectionBanner from './lib/components/EHubSelectionBanner.svelte'
  import CapacitySharingModal from './lib/components/CapacitySharingModal.svelte'
  import Skeleton from './lib/components/Skeleton.svelte'
  import Onboarding from './lib/components/Onboarding.svelte'
  import Logo from './lib/components/Logo.svelte'
  import HeaderLegend from './lib/components/HeaderLegend.svelte'
  import { fmtMWh, fmt1 } from './lib/format.js'
  import { getCatalog, getResults, postValues, getGeo, getCapacitySharing, postCapacitySharing } from './lib/api.js'
  import { themeState } from './lib/theme.svelte.js'
  import { t, tf } from './lib/i18n/labels'
  import { langState } from './lib/i18n/lang.svelte'
  import { bucketsFor, bucketOf, overlayDef, projectTypeOf, loadedOverlays,
    ordinalOf, isCategorical, ENERGY_LABEL_ORDER } from './lib/overlays'
  import { registerMapClickHandler, dispatchMapClick, uiModeState, setUiMode } from './lib/uimode.svelte'
  import { activeKey, applyFilters, buildFacts, filterDef, filterMenu, presenceOf } from './lib/filters'
  import { isCompanyGc } from './lib/company'
  import { sameValue, unhonouredValues } from './lib/queue'
  import { applyControls, contractRequest, ehubState, pickCapacitySharingGc, resetCapacitySharingSettings, validateContract } from './lib/ehub.svelte'

  // THE AREA CHOICE AS TWO ICONS (Auke, 27 Jul): "replace bedrijventerrein and woonwijk with a logo
  // showing resp. a factory and a home", with the text appearing on mouse-over. So no visible word any
  // more (hideLabel), but the text stays in TWO places that never disappear — the tooltip (`title`) and
  // a screen-reader-only span inside the button. Which one is chosen still reads as fill + weight +
  // `aria-selected`, exactly as in the other choice lists; the icon is a shape cue, never a colour one.
  const datasets = $derived([
    { value: 'businesspark', label: t('app.dataset.businesspark'), icon: 'factory', hideLabel: true,
      title: t('app.dataset.businesspark') },
    { value: 'woonwijk', label: t('app.dataset.residential'), icon: 'home', hideLabel: true,
      title: t('app.dataset.residential') },
  ])
  // Kaart-chrome: aanzicht (2D/3D/3D+) en ondergrond. Donker/licht volgen het thema (guarded, in een effect hieronder).
  const dims = [
    { value: '2d', label: '2D' },
    { value: '3d', label: '3D' },
    { value: '3dplus', label: '3D+' },
  ]
  // 'kaart' = de thema-ondergrond (donker/licht volgt het thema automatisch) — dus geen aparte
  // donker/licht-knoppen meer. PDOK en luchtfoto zijn vaste keuzes.
  const BASEMAP_VALUES = ['kaart', 'grijs', 'luchtfoto']
  const basemaps = $derived([
    { value: 'kaart', label: t('app.basemap.map') },
    { value: 'grijs', label: 'PDOK' },
    { value: 'luchtfoto', label: t('app.basemap.aerial') },
  ])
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
    try { const s = localStorage.getItem('lux-basemap'); if (BASEMAP_VALUES.includes(s)) return s } catch { /* ignore */ }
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
  // De eigen open/dicht-toggle van de kaartlaag-kiezer is weg: hij zit sinds smaakronde 1 IN de Lagen-popover
  // hierboven, en die popover is zijn toggle.
  let congestionDirection = $state('afname')   // rb_mapOverlayLegend_congestion: Afname/Teruglevering/Beide
  let overlayBlocked = $state(null)            // de verbatim jaarsimulatie-melding, na een geweigerde keuze
  const resultsReady = $derived(!!data && (data.gridConnections?.length ?? 0) > 0)
  /** Is the map currently painting RUN OUTPUT? A data overlay does, and so does the trafo-load colouring;
      the default map (footprints, cables, stations by type) does not and needs no staleness mark. */
  const mapPaintsResults = $derived(!!geo && resultsReady && (mapOverlay !== 'DEFAULT' || knelpunt))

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

  // Wat de kaart moet schilderen: rang per pand (+ per trafoknoop), WELKE rangen er zijn, en de dikte per rang.
  // Alle drempels komen uit lib/overlays.ts. GEEN KLEUREN: welke kleur een rang krijgt beslist de stijlgids-
  // tabel lib/map/overlayPalette.ts, die zowel de kaart als de legenda leest. Dit blok gaf tot 26 juli ook nog
  // een `colors`-tabel door met de oude hex-letterlijken erin; MapView gooide die waarden al weg en gebruikte
  // alleen de sleutels, dus wat overblijft is precies dat: de LIJST van gebruikte rangen.
  const overlayPaint = $derived.by(() => {
    const id = mapOverlay
    if (id === 'DEFAULT') return { id, ranks: {}, rankList: [], widths: {}, nodeRanks: {}, connRanks: {} }
    const pt = projectTypeOf(dataset)
    // ranks = per BAG-pand, connRanks = per aansluiting zonder pand (stip), nodeRanks = per trafoknoop.
    const ranks = {}, ranksInUse = new Set(), widths = {}, nodeRanks = {}, connRanks = {}

    if (id === 'GRID_NEIGHBOURS') {
      const rankByLoop = new Map()
      for (const [pandid, ids] of pandConns) {
        const loop = ids.map(loopOf).find(Boolean)
        if (!loop) continue
        if (!rankByLoop.has(loop)) rankByLoop.set(loop, rankByLoop.size + 1)
        ranks[pandid] = rankByLoop.get(loop)
      }
      for (const [loop, rank] of rankByLoop) { ranksInUse.add(rank); widths[rank] = 1.6; nodeRanks[loop] = rank }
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
      return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks, connRanks }
    }

    const buckets = bucketsFor(id, pt)
    for (const b of buckets) { ranksInUse.add(b.rank); widths[b.rank] = b.lineWidth }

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
      return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks, connRanks }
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
        return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks, connRanks }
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
      return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks, connRanks }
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
    return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks, connRanks }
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
    // Geen `color` meer in de rij: MapOverlayStrip zoekt de swatch zelf op met overlayVar('GRID_NEIGHBOURS',
    // rank) in de stijlgids-tabel, dus een kleurveld hier was een tweede, niet-gelezen waarheid.
    return [...counts.entries()]
      .sort((a, b) => a[0] - b[0])
      .map(([rank, count]) => ({ rank, nodeId: nodeByRank.get(rank) ?? '—', count }))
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

  // De E-hub is sinds 26 juli (Auke) een TYPE in de linkerkolom, niet meer een zwevend paneel: `ehubState.open`
  // betekent nu "E-hub is het gekozen type", en de inhoud staat als contextkaart onder de vier typeknoppen —
  // precies waar het origineel hem zet (screenshots-anylogic\chrome_wmmQptXJqX.png). De aan/uit-keten eromheen
  // is ongewijzigd: openen ruimt de filter en de kaartselectie op en haalt de capaciteitsdeling op, sluiten
  // draait de hub terug naar DEFAULT.
  function setEHubOpen(on) {
    if (ehubState.open === !!on) return
    ehubState.open = !!on
    if (ehubState.open) {
      if (filterOpen) toggleFilterPanel()          // beide staan links; één tegelijk
      clearMapSelection()
      refreshCapacitySharing(true)
    } else {
      exitEnergyHub()
    }
  }
  /** De kopknop naast de filter: springt naar het E-hub-type en terug. Heet niet meer *Panel*, want er is
      geen paneel meer — hij zet hetzelfde type aan dat de vierde typeknop links aanzet. */
  function toggleEHubType() { setEHubOpen(!ehubState.open) }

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
  //
  // A-47 EXCEPTION, ON PURPOSE: this one and `removeAllCapacitySharing` below keep recomputing the moment
  // they are pressed. They are not controls being dragged — they are the deliberate one-off click on the
  // Confirm (resp. Remove) button at the END of the e-hub wizard, where pressing the button IS the asking.
  // Queueing them would mean asking twice for the same decision.
  async function confirmCapacitySharing() {
    const bad = validateContract()
    if (bad) { ehubState.error = bad; return }
    if (!live) { ehubState.error = { key: 'ehub.error.offline' }; return }
    const pair = { receiving: ehubState.recievingGC, sending: ehubState.sendingGC }
    const token = newRunToken()
    ehubState.busy = true
    busy = true
    try {
      const res = await postCapacitySharing(dataset, contractRequest())
      if (token !== runToken) return                       // a newer run (or a dataset switch) owns the screen
      if (!res.ok) { ehubState.error = ehubErrorFor(res); return }
      ehubState.contracts = res.contracts ?? []
      ehubState.flows = res.flows ?? []
      ehubState.hasContracts = !!res.hasContracts
      adoptRunResult(res.results)                          // never overwrites a QUEUED scenario
      resetCapacitySharingSettings()                       // f_resetCapacitySharingSettings na Voltooi
      setUiMode(ehubState.phase === 'ACTIVE' ? 'EHUB' : 'DEFAULT')
      viewContractPair(pair.receiving, pair.sending)       // de stromen meteen zichtbaar maken
    } catch (e) {
      if (token !== runToken) return
      ehubState.error = { key: 'ehub.error.request', detail: e.message }
    } finally {
      ehubState.busy = false
      if (token === runToken) busy = false
    }
  }

  // gr_removeCapacitySharingContracts: clearSharedCapacityManagers() over alle actieve aansluitingen.
  async function removeAllCapacitySharing() {
    if (!live) { ehubState.error = { key: 'ehub.error.offline' }; return }
    const token = newRunToken()
    ehubState.busy = true
    busy = true
    try {
      const res = await postCapacitySharing(dataset, { action: 'clear' })
      if (token !== runToken) return                       // a newer run (or a dataset switch) owns the screen
      if (!res.ok) { ehubState.error = ehubErrorFor(res); return }
      ehubState.contracts = res.contracts ?? []
      ehubState.flows = res.flows ?? []
      ehubState.hasContracts = !!res.hasContracts
      adoptRunResult(res.results)                          // never overwrites a QUEUED scenario
      if (scopeSel?.kind === 'contract') { scopeSel = null; selectedGcId = null }
    } catch (e) {
      if (token !== runToken) return
      ehubState.error = { key: 'ehub.error.request', detail: e.message }
    } finally {
      ehubState.busy = false
      if (token === runToken) busy = false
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
    //
    // A-47: a queue belongs to the project it was typed in, and is HELD PER PROJECT. Switching to the other
    // dataset parks the queue under its own name and switching back finds it exactly as it was left — it is
    // never fired at a model that never saw those controls, and never silently thrown away either.
    newRunToken()   // any run still in flight no longer owns this screen
    busy = false
    runError = null
    runAnnounce = ''
    clearRunNotices()   // they described the run of the project being left behind
    // `untrack` is REQUIRED, not tidiness. This function is called straight out of an $effect, so every
    // piece of state it READS synchronously becomes a dependency of that effect — and it also WRITES
    // `pending`, so reading it here would make the effect re-run itself. It did: the re-run found
    // `queueOwner === set`, took the restore path with an empty hand, and the queue parked one line above
    // was never handed back. Reading the queue to park it must not be a subscription.
    const restoreQueue = untrack(() => {
      if (queueOwner && queueOwner !== set) {
        queuedByDataset[queueOwner] = { values: { ...pending }, scenario: pendingScenario }
      }
      const held = queueOwner === set ? null : (queuedByDataset[set] ?? null)
      queueOwner = set
      return held
    })
    pending = {}
    pendingScenario = null
    // The knobs, the marks and the band are ONE story. Clearing the queue while `sliderValues` still holds
    // the positions that queue moved would leave queued values on screen with no mark and no band for the
    // length of the load; they go together, and the catalog that lands below puts the new project's own
    // values back.
    sliderValues = {}
    runValues = {}
    runScenario = null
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
      markRunBaseline()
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
      // A HASH RESTORES SETTINGS, IT NEVER STARTS A RUN (A-47, and the one place this screen still broke
      // its own rule). The effect further up writes `#ds=…&sc=…&s=<every slider value>` on every state
      // change, so EVERY ordinary session carries a hash and every F5 used to fire a POST down this path —
      // a full-year run with no spinner, no dimming and live controls, because it never set `busy`.
      // Now the shared state lands in the QUEUE: the controls show the sender's settings, every one of them
      // marked `gewijzigd`, the band says how many are waiting, and the reader presses the one obvious
      // button. The `getResults` above is untouched and still fetches this dataset's baseline payload —
      // that is a FIRST LOAD of a project, not a recompute started by a settings change.
      //
      // Same door, second key: a queue parked when the reader switched away from this dataset comes back
      // here. The hash wins when both exist, because following a link is the more explicit ask of the two.
      const fromHash = pendingHashApply && (pendingHashApply.s || pendingHashApply.sc)
        ? { values: pendingHashApply.s ?? null, scenario: pendingHashApply.sc ?? null }
        : null
      pendingHashApply = null
      applyQueue(fromHash ?? restoreQueue)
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

  // The header could grow to two rows on a narrow window — measured on this machine, 59px at a 1600px
  // window and 107px at 1280px — and then every fixed number underneath it is wrong. E1 named this
  // ResizeObserver as the follow-up and left --lux-header-gap at a flat 72px; the top strip is what
  // makes it visible, because with a flat 72px the strip disappears behind a wrapped header. (Since
  // 27 July two rows are the LAST resort — dropping the logos comes first — but the bar can still grow,
  // so the measurement is needed exactly as before.)
  // This only READS the existing <header> element and writes the measured height + 13px of air to
  // --lux-header-gap on <html>; --lux-header-offset follows on its own. Without the observer the flat
  // 72px from lux-tokens.css simply stays.
  //
  // SINCE 27 JULY the same observer also decides WHICH LOGOS FIT — see the "ONE ROW" block below. Both
  // jobs live in one `apply()` so there is a single observer story in this file: one measurement, then
  // the height token and the logo decision fall out of it.
  $effect(() => {
    if (typeof ResizeObserver === 'undefined') {
      // No observer, no measurement: fall back to the old behaviour (two rows are allowed) rather than
      // letting a nowrap row run off the screen unmeasured.
      headerWrap = true
      return
    }
    const el = document.querySelector('header')
    if (!el) return
    const apply = () => {
      const h = Math.round(el.getBoundingClientRect().height)
      if (h > 0) document.documentElement.style.setProperty('--lux-header-gap', `${h + 13}px`)
      fitHeader(el)
    }
    untrack(() => apply())
    const ro = new ResizeObserver(apply)
    ro.observe(el)
    return () => { ro.disconnect(); document.documentElement.style.removeProperty('--lux-header-gap') }
  })

  // The bar is always the full width of the window, so the observer above only ever fires on a RESIZE.
  // What it cannot see is the CONTENT of the row getting wider or narrower on its own: the NL->EN switch
  // makes labels longer, the legend disappears with the map or during the company portal, and the
  // "static data" warning comes and goes with the engine. This sibling effect re-runs the same fit after
  // any of those, one frame later — by then the new widths are laid out and getBoundingClientRect tells
  // the truth.
  $effect(() => {
    void live; void geo; void portalOpen; void langState.current
    if (typeof requestAnimationFrame === 'undefined') return
    const id = requestAnimationFrame(() => {
      const el = document.querySelector('header')
      if (el) fitHeader(el)
    })
    return () => cancelAnimationFrame(id)
  })

  // ── NOTHING RECOMPUTES BY ITSELF (Auke, card A-47) ─────────────────────────────────────────────────
  // Auke, verbatim: "recalculation is ALWAYS achieved by clicking explicitly and NEVER started without
  // asking. What happens however is that the output of the yearly calculations is greyed out because
  // that is now invalid."
  //
  // What this screen did until now: 220 ms after you let go of ANY control it POSTed the change and the
  // engine recomputed the whole year — measured at 11-16 s a time, so setting three things in a row was
  // three runs, two of them thrown away. Picking a SCENARIO was worse still: no debounce at all, and a
  // second request (GET /catalog) behind it that reset every slider position.
  //
  // So a change is now COLLECTED, not sent. `pending` is the queue of moved sliders/checkboxes/dropdowns
  // and `pendingScenario` the queued scenario; together they are the one thing that decides whether the
  // numbers on screen still belong to what the controls say. The run button (the banner in ResultsPanel)
  // empties both in ONE batch, which is the shape POST /values already expects: CatalogServer.handleValues
  // applies the scenario preset first (step 1), the explicit values after it (step 2), then does exactly
  // ONE recompute (step 3). One press = one run, however many things you moved.
  //
  // This is the port of AnyLogic's `b_resultsUpToDate` — the half of the pair that lib/overlays.ts:80
  // documents and that was never built (only `v_rapidRunData != null`, here `resultsReady`, existed).
  //
  // THE ONE EXCEPTION is the e-hub: `confirmCapacitySharing` and `removeAllCapacitySharing` are deliberate
  // one-off clicks on a Confirm/Remove button at the end of a wizard, not drags on a control. Pressing
  // Confirm IS the asking, so they keep running immediately — see their own functions above.
  let pending = $state({})            // control id -> queued value
  let pendingScenario = $state(null)  // queued scenario name, or null
  // The queue is HELD PER PROJECT: switching dataset parks it here under the name of the project it was
  // typed in, and switching back hands it straight back. Plain objects, not $state — nothing reads them
  // except `loadDataset`, which copies out of them into `pending`.
  let queuedByDataset = {}
  let queueOwner = null               // which dataset `pending` / `pendingScenario` belong to right now

  // Where the controls stood when the last run finished — what "put everything back" restores, and what
  // "is this queued value actually different?" is measured against. Kept as a plain copy rather than
  // re-read from the server, so undoing a queue costs no request at all. $state, because the derivations
  // below have to re-run when a run moves the baseline.
  let runValues = $state({})
  let runScenario = $state(null)
  function markRunBaseline() {
    runValues = { ...sliderValues }
    runScenario = catalog?.scenario ?? null
  }

  /** Step per control, out of the catalog — the size of one notch of the thing the reader is dragging. */
  const controlSteps = $derived.by(() => {
    const m = {}
    for (const tab of catalog?.tabs ?? []) for (const g of tab.groups ?? []) for (const s of g.sliders ?? []) {
      m[s.id] = Number(s.step) || 0
    }
    return m
  })

  // `sameValue` — same value measured at the precision of the control — now lives in `lib/queue.ts`, so this
  // queue and the company screen's queue answer the question the same way. See the import at the top.

  // A QUEUE IS A DIFFERENCE, NOT A HISTORY. `pending` holds every control that was touched; what counts as
  // queued is only what still differs from where the last run left it. Move a slider from 1 to 50 and back
  // to 1 and there is nothing to run: the mark goes, the band goes, and the button does not offer an ~11 s
  // recompute of numbers that are already on screen.
  const pendingIds = $derived(Object.keys(pending).filter((id) => !sameValue(pending[id], runValues[id], controlSteps[id])))
  const scenarioChanged = $derived(pendingScenario !== null && pendingScenario !== runScenario)
  /** The numbers on screen belong to the previous run and the controls no longer agree with them. */
  const stale = $derived(pendingIds.length > 0 || scenarioChanged)
  const pendingCount = $derived(pendingIds.length + (scenarioChanged ? 1 : 0))
  /** Exactly what a run would send, and exactly what carries a `gewijzigd` mark in the left rail. */
  const queuedValues = $derived(Object.fromEntries(pendingIds.map((id) => [id, pending[id]])))
  const queuedScenario = $derived(scenarioChanged ? pendingScenario : null)
  /** Is the banner (which IS the run button) on screen? A map click swaps the results panel for a detail
      screen and takes the banner with it — then the left rail carries a compact run bar instead. */
  const resultsPanelOnScreen = $derived(!(live && scopeSel))
  /** Has a whole year been computed at all? Same test the results panel makes, and the second reason the
      run affordance stands up: with no year yet there is nothing queued but everything still to compute. */
  const isFullYear = $derived(((data?.timeParameters?.steps ?? 0) * (data?.timeParameters?.timeStep_h ?? 0)) >= 8760)

  /** ONE polite live region for the whole screen, so a queue, a run and its end are announced exactly once
      however many panels are open. The visible bands carry no `aria-live` of their own for that reason —
      and a FAILED run is deliberately absent here: its own line is a `role="alert"`, which announces it
      once already, and saying it twice is worse than not saying it. */
  const queueAnnounce = $derived(
    busy ? t('results.stale.announceRunning')
      : runAnnounce ? runAnnounce
        : stale ? tf('results.stale.body', { n: pendingCount })
          : '')

  // ── ONE RUN OWNS THE SCREEN: THE RUN TOKEN ────────────────────────────────────────────────────────────
  // Every path that recomputes takes a number here first. When its answer comes back it compares: if the
  // number has moved on — a newer run was started, or the dataset was switched — the answer is DROPPED
  // whole. No `data`, no `catalog`, no `sliderValues`, no baseline. Without it a slow answer can land on
  // top of a fast one and leave the screen claiming to be up to date while showing another run's numbers.
  let runToken = 0
  function newRunToken() { return ++runToken }

  /** The engine's own sentence after a FAILED run. Its own line beside the run button — never `error`,
      which is the app-level fatal for "this dataset could not be loaded at all". */
  let runError = $state(null)
  /** What the screen-reader region says when a run ENDS; cleared as soon as anything is queued again. */
  let runAnnounce = $state('')

  // ── A-47: THE ENGINE DOES NOT ALWAYS TAKE WHAT IT IS SENT ─────────────────────────────────────────────
  // Measured 2 Aug against the live engine: queue `grid_batteries_mwh = 7,7` together with the scenario
  // "Buurtbatterij" and the slider comes back at 10 — that scenario raises the control's OWN minimum from 0
  // to 10 (`min: 10, max: 30`), and the engine clamps. That clamp is the engine's, is correct, and is
  // reproducible with `curl` and no frontend at all. What was wrong was here: this screen held BOTH halves
  // — the values it sent and the catalog it read back — and never compared them, so `markRunBaseline()`
  // absorbed the difference and the screen declared the results now matched the settings.
  //
  // So it is compared, and said out loud. Not fought, not re-sent, and no range rule of our own: the
  // engine decides, this list only reports what it decided. It stands until the reader's next action.
  let notHonoured = $state([])
  /** The POST went through and the catalog re-read did not — see `runYear`. The values ARE live; the
      controls on screen are the ones the reader typed and may no longer be what the engine holds. */
  let refreshFailed = $state(false)
  /** The one action that helps after that: read the whole screen again from the engine. */
  function reloadScreen() { location.reload() }

  /** Anything the reader does next clears the two after-a-run notices — they described the run before it. */
  function clearRunNotices() {
    notHonoured = []
    refreshFailed = false
  }

  /** A control moved: remember it, and do NOT run. The control itself has already moved through `bind:`. */
  function onSliderInput(id, value) {
    pending = { ...pending, [id]: value }
    runAnnounce = ''
    clearRunNotices()
  }

  /** Undo the queue: every control back to where the last run left it. No request. */
  function discardPending() {
    const hadScenario = pendingScenario !== null
    pending = {}
    pendingScenario = null
    runError = null
    runAnnounce = ''
    clearRunNotices()
    sliderValues = { ...runValues }
    // Restore whatever the radio stood on at the last run — INCLUDING null. The old `if (catalog &&
    // runScenario)` left the radio parked on the abandoned queued scenario whenever the baseline was falsy.
    if (catalog && hadScenario) catalog.scenario = runScenario
  }

  /**
   * Settings INTO THE QUEUE, never into a request. Used by the shared link (`#s=…&sc=…`) and by the
   * per-dataset hold below: the controls move, the `gewijzigd` marks come up, the band says how many are
   * waiting, and the reader presses the run button. A hash may restore SETTINGS; it may not start a RUN.
   */
  function applyQueue(restore) {
    if (!restore) return
    if (restore.values) {
      const q = {}
      for (const [id, v] of Object.entries(restore.values)) {
        if (!(id in sliderValues)) continue                            // a control this project does not serve
        if (sameValue(v, sliderValues[id], controlSteps[id])) continue // already there: nothing to queue
        q[id] = v
      }
      if (Object.keys(q).length) {
        pending = q
        sliderValues = { ...sliderValues, ...q }
      }
    }
    const sc = restore.scenario
    if (sc && catalog && (catalog.scenarios ?? []).includes(sc) && sc !== catalog.scenario) {
      pendingScenario = sc
      catalog.scenario = sc
    }
  }

  /**
   * A run that was NOT started by the run button (the e-hub's Confirm/Remove, the company screen's own
   * simulate) still lands a fresh whole-model payload. Adopt it — but never overwrite a scenario the
   * reader has queued and not yet run: that queued choice is theirs until they run it or discard it.
   *
   * A-47 defect 3: `token` is the run token of the path that produced this payload. If the number has moved
   * on — a newer run, or a dataset switch — the payload belongs to a screen that is no longer here and is
   * DROPPED. The e-hub's two callers check the token themselves before calling and pass nothing.
   */
  function adoptRunResult(res, token) {
    if (!res) return
    if (token !== undefined && token !== runToken) return
    data = res
    if (catalog && pendingScenario === null) {
      catalog.scenario = res.scenario
      runScenario = catalog.scenario
    }
  }

  // ── A-47 defect 3: THE COMPANY SCREEN'S RUN JOINS THE SAME TOKEN ──────────────────────────────────────
  // `runYear`, `confirmCapacitySharing` and `removeAllCapacitySharing` all take a token and drop their
  // answer if it has moved on. The company screen's "Simuleer jaar" did not: `loadDataset` nulls `scopeSel`
  // and unmounts the panel, but its in-flight promise still landed the OLD project's payload on the NEW
  // project's screen. These two give it the same protection through its props.
  //
  // Taking the token means OWNING `busy` as well — the same bargain the e-hub's two buttons keep. Without
  // it a company run started while `runYear` was in flight would bump the token, `runYear`'s `finally`
  // would decline to clear `busy` (it no longer owns the screen), and nothing else would: the app would
  // stay "recomputing" forever. And it is truthful: POST /company recomputes the whole model, not one
  // connection.
  function beginCompanyRun() {
    const token = newRunToken()
    busy = true
    return token
  }
  function endCompanyRun(token) {
    if (token === runToken) busy = false
  }

  // FOCUS IS NOT DROPPED WHEN THE RUN COMES FROM THE LEFT RAIL (defect 9). Pressing the rail's run button
  // swaps it for a busy line, and a SUCCESSFUL run then empties the queue — which takes the whole bar off
  // the screen, so there is nothing left in it to hand the focus back to. The flag lives here, where the
  // page does survive: focus returns to the button when it is still there (a failed run) and otherwise to
  // the right-hand rail, so the reader lands on the numbers they were waiting for.
  let railRunPending = false
  function runYearFromRail() { railRunPending = true; runYear() }
  $effect(() => {
    if (busy || !railRunPending) return
    railRunPending = false
    tick().then(() => {
      const el = document.querySelector('[data-testid="rail-run"]') ?? document.querySelector('[data-testid="right-rail"]')
      el?.focus?.()
    })
  })

  /**
   * The ONE thing on this screen that recomputes the year: it sends everything queued as a single batch.
   * With an empty queue it still runs — that is the "no year computed yet" case, where the banner is the
   * first-run button and there is nothing to apply, only something to compute.
   */
  async function runYear() {
    if (busy || !live) return
    const token = newRunToken()
    const values = queuedValues
    const scenario = queuedScenario
    const body = {}
    if (scenario) body.scenario = scenario
    if (Object.keys(values).length) body.values = values
    busy = true
    runError = null
    runAnnounce = ''
    clearRunNotices()
    try {
      // ── STAGE 1 — THE RUN. This is the only step whose failure is a FAILED RUN. ──────────────────────
      let res
      try {
        res = await postValues(dataset, body)
      } catch (e) {
        if (token !== runToken) return
        // The queue is KEPT: those values are still the reader's to correct or to discard, and nothing on
        // screen has moved. The failure gets its OWN line beside the run button — it never reaches the
        // app-level fatal, which would replace the whole screen with "dataset could not be loaded".
        runError = e.message
        runAnnounce = ''
        return
      }
      if (token !== runToken) return

      // ── STAGE 2 — THE RE-READ. THE ENGINE HAS ALREADY ADVANCED. ─────────────────────────────────────
      // A-47 defect 2: this used to sit in the same `try` as the POST, so a 503 on the catalog printed
      // "The run failed. Your settings are still there" and kept the queue — while the engine held the new
      // values. Pressing "Put everything back" then restored the pre-run controls and announced "the
      // results below match the settings again", leaving the screen, the controls and the engine as three
      // different things under a green all-clear. A failed re-read is NOT a failed run.
      //
      // ORDER, DELIBERATE: the re-read happens AFTER the run, never before it. A scenario preset moves
      // slider positions inside the engine (and on bedrijventerrein reloads the model outright), so the
      // catalog only tells the truth once the batch has been applied.
      //
      // IT NOW HAPPENS ON EVERY RUN, not only a scenario one. It costs a GET measured at 4-5 ms against a
      // ~13 s run, and it is the only place the truth about what the engine TOOK exists — a shared link
      // (`#s=…`) can queue a value the current range does not allow without any scenario in sight.
      let cat = null
      for (let attempt = 0; attempt < 2 && !cat; attempt++) {
        try { cat = await getCatalog(dataset) } catch { /* one retry, then say so */ }
        if (token !== runToken) return
      }

      data = res
      captureBaseline(dataset, res)
      if (cat) {
        catalog = cat
        sliderValues = initSliderValues(cat)
      }
      if (catalog) catalog.scenario = res.scenario // a manual edit on top of a preset -> "Custom"
      // WHAT THE ENGINE DID NOT TAKE, before the baseline moves and hides it.
      notHonoured = unhonouredValues(values, cat)
      // The queue goes in BOTH cases: these values are live in the engine now. Keeping them would offer an
      // undo that restores a fiction — controls the engine no longer holds, under a cleared band.
      pending = {}
      pendingScenario = null
      markRunBaseline()
      if (cat) {
        runAnnounce = notHonoured.length
          ? tf('results.notHonoured.announce', { n: notHonoured.length })
          : t('results.stale.announceDone')
      } else {
        refreshFailed = true
        runAnnounce = t('results.refresh.announce')
      }
    } finally {
      if (token === runToken) busy = false
    }
  }

  // ── HEADER HEIGHT AND LOGO HEIGHT (Auke, 27 Jul) ───────────────────────────────────────────────
  // SUPERSEDED RULE. What stood here derived the logo from a ratio: "the air above and below the logo
  // must be HALF the air above and below the buttons" (py-3 · h-8 ⇒ L = 56). Auke's later ask on the
  // same day replaces that ratio with a plain instruction — the top row has to get about 30 % shorter,
  // and the logos have to sit CLOSER to the edge of the row than the buttons do. So the padding goes,
  // not the logo:
  //
  //   · the header is py-0        -> the tallest child decides the height;
  //   · the logo stays LOGO_H=56  -> 56 px of logo + 1 px bottom border = 57 px, where it was 81 px
  //                                  with py-3 (12 px above and below). That is −29,6 %: the ~30 %
  //                                  that was asked for;
  //   · the logo then has ~0-1 px of air — it effectively touches the edge of the row;
  //   · a header button is h-8 = 32 px and is centred, so it keeps (56 − 32) / 2 = 12 px of air.
  //
  // Logo air ~0-1 px against button air 12 px is exactly the asked-for relation: the logos read as
  // closer to the edge than the buttons. No second number in the app is tuned to this — the
  // ResizeObserver above measures the header itself and writes --lux-header-gap.
  //
  // THE ZENMO LOGO sits beside it under the SAME rule: equal height, so equal air.
  const LOGO_H = 56

  // ── ONE ROW UNTIL BOTH LOGOS ARE GONE (Auke, 27 Jul) ──────────────────────────────────────────────
  // Auke's instruction, verbatim: "Plaats Zenmo aan het einde van de witregel bovenaan en laat het logo
  // wegvallen als het niet op het scherm past in plaats van het scherm twee regels te maken. Laat dan
  // het logo links wegvallen in plaats van het scherm twee regels te maken. Centreer de overige buttons
  // en ga over op twee regels als het ondanks het weglaten van de twee logo's echt niet meer past."
  //
  // THE DROP ORDER, in exactly this sequence — never shrink a logo, never wrap early:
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
    const cs = getComputedStyle(el)
    const gap = parseFloat(cs.columnGap) || 0
    const padX = (parseFloat(cs.paddingLeft) || 0) + (parseFloat(cs.paddingRight) || 0)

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
    const lw = luxEl ? luxEl.getBoundingClientRect().width : 0
    const zw = zenmoEl ? zenmoEl.getBoundingClientRect().width : 0
    if (lw > 10) luxW = lw
    if (zw > 10) zenmoW = zw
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

  /**
   * A-47: a scenario is QUEUED like every other setting — it is the most expensive change on the screen
   * (on bedrijventerrein the engine reloads the whole model for it), so it is the last thing that may run
   * behind the reader's back. The radio still answers the click at once: `catalog.scenario` is set here, so
   * the segment fills immediately; only the POST waits for the run button.
   */
  function onScenarioPick(name) {
    if (!catalog) return
    pendingScenario = name
    catalog.scenario = name
    runAnnounce = ''
    clearRunNotices()
  }

</script>

{#if geo}
  <div class="fixed inset-0 z-0" data-testid="map-host" data-uimode={uiModeState.current} data-overlay={mapOverlay}
       data-stale={mapPaintsResults && stale ? 'true' : 'false'}>
    <MapView {geo} {buildings} {net} {chargers} {congestie} {storingen} {feeders} {showNet} {knelpunt} {nodeLoads} {showChargers} {showCongestie} {congMode} {showStoringen} {showFeeders} {feederLevel} {viewDim} basemap={resolvedBasemap} {dataset}
             onselect={onMapConn} onselectnode={onMapNode} onbuilding={onMapBuilding} onbackground={clearMapSelection}
             {overlayPaint} selection={mapSelection} />
  </div>
{/if}

<!-- A-47 defect 7: THE MAP IS OUTPUT TOO. lib/overlays.ts:80 documents the AnyLogic pair
     `v_rapidRunData != null && b_resultsUpToDate`; only the first half was ever built here (`resultsReady`),
     so a data layer painted the previous run's numbers with no mark at all. The overlays are NOT refused —
     refusing them is behaviour nobody asked for, and the reader may well want to look at the old picture.
     What they get is the same word the rest of the screen wears, over the thing it is talking about. -->
{#if mapPaintsResults && stale}
  <div class="pointer-events-none fixed bottom-3 left-1/2 z-30 -translate-x-1/2" data-testid="map-stale-tag">
    <p class="map-stale">{t('results.stale.tag')} — {t('results.stale.mapNote')}</p>
  </div>
{/if}

<!-- A-47 defect 9: the ONE polite live region. Nothing on this screen announced staleness at all — the
     `verouderd` tag is a plain <p> and the queue band is a control, which may not announce itself on every
     change. This says the count while something is queued, says a run has started, and says when it has
     ended. It is the only aria-live on the queue story, so nothing is ever announced twice. -->
<p class="sr-only" role="status" aria-live="polite" data-testid="queue-live">{queueAnnounce}</p>

<!-- WHITE, NOT GREY — AND py-0 (Auke, 27 Jul). The bar was bg-surface/90 with a blur: 90 % opacity over
     the petrol-coloured page reads as grey, while the ask was "top row white instead of grey". It is now
     solid bg-surface — in the light theme --lux-surface is #ffffff, so actually white; the dark theme
     keeps its own dark surface. The blur went with it: there is nothing to blur behind an opaque bar.
     py-0 belongs to the logo sizing above — the header shrinks from 81 px to 57 px. -->
<!-- THE ROW ITSELF NEVER WRAPS while a logo is still on it (Auke, 27 Jul) — the drop order, the
     measurement and the anti-flap margin are written out at `ONE ROW UNTIL BOTH LOGOS ARE GONE` in the
     script above. `flex-wrap` therefore no longer lives in this class list: nowrap is the normal state
     and `is-wrapping` (last resort, both logos already gone) turns wrapping back on, both in the <style>
     block at the bottom. min-height is LOGO_H + the 1 px bottom border, so the bar keeps the exact 57 px
     it has today when the logos drop out and nothing underneath it jumps. -->
<header class="sticky inset-x-0 top-0 z-30 flex items-center gap-3 border-b border-border bg-surface px-4 py-0 lg:fixed lg:gap-4 lg:px-6"
        class:is-wrapping={headerWrap} style="min-height:{LOGO_H + 1}px">
  <!-- TWEE MERKEN, één maat (Auke, 27 juli): LUX groter, en Zenmo ernaast onder dezelfde regel. Het
       Zenmo-bestand is het merkbestand uit de huisstijl, niet nagetekend — de herkomst staat in
       lib/components/Logo.svelte.
       SINDS 27 JULI STAAN ZE NIET MEER NAAST ELKAAR: LUX blijft vooraan, Zenmo is naar het eind van de
       balk verhuisd (onderaan dit blok) en valt als eerste weg als de regel te smal wordt. Een
       weggevallen logo staat niet in de DOM, dus het laat ook geen gat en geen schermlezer-tekst achter. -->
  {#if showLux}
    <h1 class="flex" data-headbar="lux"><Logo height={LOGO_H} /></h1>
  {/if}
  <!-- Smaakronde 1 (Auke, 26 juli): de badges "AnyLogic-vrij" en "Live engine" zijn weg — die vertellen de
       kijker iets over onze bouw, niet over zijn gebied. De WAARSCHUWING blijft staan: als de engine niet
       draait kijk je naar een bevroren momentopname, en dat mag het scherm niet verzwijgen. -->
  {#if !live}
    <span class="lux-status lux-status--warning" title={t('app.static.title')}>
      <svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true"><circle cx="12" cy="12" r="9"/><path d="M12 8v4M12 16h.01"/></svg>
      {t('app.static.badge')}
    </span>
  {/if}
  <!-- TWO SPACERS, one on each side of the button block: both grow from zero, so the leftover space is
       split in two equal halves and the buttons sit in the middle of whatever is left — centred outright
       once both logos are gone, and centred in the remaining space when only LUX is still there. They
       are marked `spacer` because the fit measurement must count their gap but never their width. -->
  <div data-headbar="spacer" aria-hidden="true"></div>
  <SegmentedControl options={datasets} bind:value={dataset} ariaLabel={t('app.aria.dataset')} />
  <SegmentedControl options={dims} bind:value={viewDim} ariaLabel={t('app.aria.view')} />
  <SegmentedControl options={basemaps} bind:value={basemap} ariaLabel={t('app.aria.basemap')} />
  <!-- Lagen-popover: aan/uit per kaartlaag, PLUS (smaakronde 1) de kaartlaag-kiezer die tot vandaag als
       tweede `Lagen`-tegel linksonder over de kaart hing. Eén lagen-knop, bovenaan. -->
  <div class="relative">
    <!-- ROUND, ICON ONLY (Auke, 27 Jul): the word "Lagen" is gone from the bar and now lives in the
         tooltip and the aria-label — the same move the theme toggle already made. The button is the
         32 px circle the ?-button uses, so Lagen, Legenda, Filters and ? are one family of circles.
         Open/active is NOT carried by colour alone: `aria-expanded` says it to a screen reader, the
         tooltip says it in words, and the fill is the third cue on top of those. -->
    <button
      type="button"
      onclick={() => (layersOpen = !layersOpen)}
      aria-expanded={layersOpen}
      aria-label={t('map.overlay.toggle')}
      title={t('app.layers.title')}
      class="grid h-8 w-8 place-items-center rounded-full border transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {layersOpen || knelpunt ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
      <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="m12 2 9 5-9 5-9-5 9-5Z"/><path d="m3 12 9 5 9-5"/><path d="m3 17 9 5 9-5"/></svg>
    </button>
    {#if layersOpen}
      <button type="button" class="fixed inset-0 z-20 cursor-default" aria-label={t('common.close')} onclick={() => (layersOpen = false)}></button>
      <div class="absolute right-0 top-9 z-30 max-h-[calc(100vh-5rem)] w-72 overflow-y-auto rounded-lg border border-border bg-surface p-2 shadow-lg lux-scroll">
        <p class="px-2 pb-1 pt-1 font-heading text-xs font-semibold text-faint">{t('app.layers.electricityGrid')}</p>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs text-text hover:bg-border/40">
          <input type="checkbox" bind:checked={showNet} class="accent-accent" />
          {t('app.layers.netLines')}
        </label>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs {showNet ? 'text-text' : 'text-faint'} hover:bg-border/40">
          <input type="checkbox" bind:checked={knelpunt} disabled={!showNet} class="accent-accent" />
          {t('app.layers.trafoBottlenecks')}
        </label>
        <p class="px-2 pt-1 text-[11px] leading-snug text-faint">{t('app.layers.trafoNote')}</p>
        <p class="px-2 pb-1 pt-2 font-heading text-xs font-semibold text-faint">{t('app.layers.extra')}</p>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs text-text hover:bg-border/40">
          <input type="checkbox" bind:checked={showChargers} class="accent-accent" />
          {t('app.layers.publicChargers')}
        </label>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs text-text hover:bg-border/40">
          <input type="checkbox" bind:checked={showStoringen} class="accent-accent" />
          {t('app.layers.outages')}
        </label>
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs text-text hover:bg-border/40">
          <input type="checkbox" bind:checked={showCongestie} class="accent-accent" />
          {t('app.layers.congestion')}
        </label>
        {#if showCongestie}
          <div class="flex items-center gap-1 px-2 pb-1 pt-0.5">
            <button type="button" onclick={() => (congMode = 'afname')} class="rounded px-2 py-0.5 text-[11px] {congMode === 'afname' ? 'bg-accent/15 text-accent' : 'text-muted hover:text-text'}">{t('app.layers.congOfftake')}</button>
            <button type="button" onclick={() => (congMode = 'opwek')} class="rounded px-2 py-0.5 text-[11px] {congMode === 'opwek' ? 'bg-accent/15 text-accent' : 'text-muted hover:text-text'}">{t('app.layers.congFeedin')}</button>
          </div>
        {/if}
        <label class="flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-xs text-text hover:bg-border/40">
          <input type="checkbox" bind:checked={showFeeders} class="accent-accent" />
          {t('app.layers.feeders')}
        </label>
        {#if showFeeders}
          <div class="flex items-center gap-1 px-2 pb-1 pt-0.5">
            {#each [['LV', t('map.level.lvTrafo')], ['MS', t('map.level.mvStation')], ['HV', t('map.level.hvStation')]] as [lvl, lbl]}
              <button type="button" onclick={() => (feederLevel = lvl)} class="rounded px-2 py-0.5 text-[11px] {feederLevel === lvl ? 'bg-accent/15 text-accent' : 'text-muted hover:text-text'}">{lbl}</button>
            {/each}
          </div>
          <p class="px-2 pb-1 text-[11px] leading-snug text-faint">{t('app.layers.feedersNote')}</p>
        {/if}
        <!-- De kaartlaag-kiezer (f_initializeMapOverlayButtons): waarmee kleurt de kaart de panden? Stond
             tot vandaag in een eigen `Lagen`-tegel linksonder; hier is hij één sectie verder in hetzelfde
             paneel. Verborgen zolang het bedrijfsportaal open staat — dat scherm heeft geen kaart. -->
        {#if geo && !portalOpen}
          <p class="px-2 pb-1 pt-2 font-heading text-xs font-semibold text-faint">{t('app.layers.overlayHeading')}</p>
          <div class="px-2 pb-1">
            <MapOverlayStrip {dataset} overlay={mapOverlay} {resultsReady} {congestionDirection} {loopLegend}
                             onselect={selectOverlay} ondirection={(d) => (congestionDirection = d)} />
          </div>
        {/if}
      </div>
    {/if}
  </div>
  <!-- DE LEGENDA-KNOP (Auke, 27 juli): stond als zwevende LEGENDA-tegel boven-links over de kaart en
       staat nu naast Lagen, met hetzelfde soort uitklap onder de balk. Zelfde inhoud, zelfde
       swatch-vormen, zelfde aantallen — die komen uit lib/map/mapChrome.svelte.js, waar MapView ze in
       publiceert. Verborgen zonder kaart en tijdens het bedrijfsportaal, net als de kaartlaag-kiezer. -->
  {#if geo && !portalOpen}
    <HeaderLegend />
  {/if}
  <!-- v_filterButton (gr_additionalOptionsButtons): opent gr_filterInterface en zet v_currentUIMode op FILTER.
       ROUND, ICON ONLY (Auke, 27 Jul), like Lagen and Legenda beside it. The word "Filters" moved to the
       aria-label; the tooltip already carried it. The COUNT survives: it used to sit inside the pill as a
       chip and now hangs over the corner of the circle, so "you have a selection" is still a number you
       can read and not a shade of the button. -->
  <button
    type="button"
    onclick={toggleFilterPanel}
    aria-pressed={filterOpen}
    aria-label={filterOpen && selectionIds.length ? `${t('filter.panel.open')} (${selectionIds.length})` : t('filter.panel.open')}
    data-testid="filter-button"
    title={t('filter.panel.title')}
    class="relative grid h-8 w-8 place-items-center rounded-full border transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50 {filterOpen ? 'border-accent bg-accent/10 text-accent' : 'border-border text-muted hover:border-accent hover:text-accent'}">
    <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M3 5h18l-7 8v6l-4 2v-8L3 5Z"/></svg>
    {#if filterOpen && selectionIds.length}
      <span class="pointer-events-none absolute -right-1 -top-1 grid h-4 min-w-[16px] place-items-center rounded-full bg-accent px-1 text-[10px] font-bold leading-none text-on-accent" aria-hidden="true">{selectionIds.length}</span>
    {/if}
  </button>
  <!-- De Energiehub-knop die hier stond is weg (dezelfde smaakronde, Auke 26 juli, nacht van de integratie):
       hij zette PRECIES hetzelfde type aan als de vierde typeknop links — twee knoppen voor één ding, net als
       bij de twee legenda-knoppen hieronder. De ingang is nu de vierde typeknop in de linker tabstrip, waar
       de e-hub-inhoud sinds 26 juli óók staat (als contextkaart onder die knoppen). Het aantal contracten dat
       dit knopje als badge liet zien, staat op die kaart zelf.
       TERUGDRAAIEN = deze knop terugzetten met onclick={toggleEHubType}; die functie blijft bestaan. -->
  <!-- DE ZON STAAT HIER NIET MEER (Auke, 29 juli). De schakelaar staat nu vóór de speelknop van de
       afspeelbediening, in Profielen > Live simulatie (LiveSimControls.svelte). Daarmee vervalt ook de
       tijduitlezing die hier uit het niets verscheen zodra de zon aanging: die staat in diezelfde rij,
       één keer, naast de knop die haar laat lopen. -->
  <button
    type="button"
    onclick={() => (showIntro = true)}
    aria-label={t('app.help.aria')}
    title={t('app.help.aria')}
    class="grid h-8 w-8 place-items-center rounded-full border border-border text-muted transition hover:border-accent hover:text-accent focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent/50">
    <span class="font-heading text-base font-semibold">?</span>
  </button>
  <!-- A-16: NL/EN, reachable from every screen (the header is global). Sinds 27 juli één toggle die de
       HUIDIGE taal toont (NL of EN) plus de eigen KEY-toggle ernaast; de staat leest als tekst, niet
       als kleur. -->
  <!-- EQUAL GAPS BETWEEN THE THREE SQUARES (Auke, 27 Jul): language, # and sun/moon are the same 29x29
       box, so the air between them has to be the same too. LanguageSwitch already spaces its own two
       buttons with gap-1 (4 px); this wrapper gives #↔sun that same 4 px instead of the header's 12-16 px,
       and the trio reads as one control block instead of two loose things. -->
  <div class="flex items-center gap-1">
    <LanguageSwitch />
    <ThemeToggle />
  </div>
  <div data-headbar="spacer" aria-hidden="true"></div>
  <!-- ZENMO AAN HET EIND VAN DE REGEL (Auke, 27 juli): "Plaats Zenmo aan het einde van de witregel
       bovenaan". Het is nu het LAATSTE kind van de balk, na de thema-knop, en het eerste dat wegvalt
       als de regel te smal wordt — liever geen tweede merk dan een tweede regel. -->
  {#if showZenmo}
    <div class="flex" data-headbar="zenmo"><Logo brand="zenmo" height={LOGO_H} /></div>
  {/if}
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

<!-- tabEHub gr_hubSliders + gr_nfatoSettings: de 2-standen configurator.
     Het ZWEVENDE e-hub-paneel is weg (Auke, 26 juli): de inhoud is de contextkaart onder de typeknoppen
     geworden — zie de `ehubCard`-snippet verderop, die ControlPanel in die sleuf tekent.
     Wat WEL over de kaart blijft hangen is de EHUB SELECTIE-band, want dat is waar het origineel hem zet
     (screenshots-anylogic\chrome_O9iu5k57BT.png: kaart in de linkerkolom blijft staan én dimt, band over de
     kaart). De NFATO-modal ligt daarnaast, zoals de bron ze met f_setTab wisselt op dezelfde XCode/YCode-plek. -->
{#if ehubState.open && data}
  {#if ehubState.phase === 'SELECTING'}
    <EHubSelectionBanner onfinalize={finalizeEnergyHubConfiguration}
                         oncancelselection={exitEnergyHub}
                         ondismisserror={() => (ehubState.error = null)} />
  {/if}
  {#if ehubState.tab === 'NFATO'}
    <CapacitySharingModal {gcOptions} onconfirm={confirmCapacitySharing} oncancel={cancelNfato} />
  {/if}
{/if}

<!-- De BODY van de e-hub-contextkaart. Hij staat hier, in App, zodat elke binding en elke handler op precies
     dezelfde plek blijft staan als toen het nog een zwevend paneel was; ControlPanel krijgt hem als snippet
     binnen en weet verder niets van de e-hub. -->
{#snippet ehubCard()}
  <!-- "Terug naar Hoofdscherm" verlaat nu ook het TYPE — de kaart is een type geworden, dus terug naar het
       hoofdscherm betekent: terug naar de schuifjes van het laatst gekozen type. "Annuleer configuratie" op de
       band doet dat juist NIET: die stopt alleen de selectie en laat de ENERGY HUB-kaart staan, zoals het
       origineel. -->
  <EHubCard onstart={startEnergyHubConfiguration}
            onreconfigure={reconfigureEnergyHub}
            onexit={() => setEHubOpen(false)}
            onfinalize={finalizeEnergyHubConfiguration}
            onaddnfato={openNfatoSettings}
            onremoveall={removeAllCapacitySharing}
            onviewpair={viewContractPair}
            onviewpipes={() => (showNet = !showNet)}
            pipesOn={showNet}
            ondismisserror={() => (ehubState.error = null)} />
{/snippet}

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

<!-- Indeterminate voortgangsbalk tijdens de eerste load en tijdens een recompute (~10s) -->
{#if loading || busy}
  <div class="fixed inset-x-0 top-0 z-40 h-[2px] overflow-hidden bg-accent/15" aria-hidden="true">
    <div class="progress-bar h-full bg-accent"></div>
  </div>
{/if}

<!-- The zones of the original: left rail / map / right rail. The strip that used to run across the top
     (Z6: klok, weer, logo's) is gone — smaakronde 1, Auke 26 juli — and its grid row with it.
     The grid itself is in the <style> block at the bottom of this file. -->
<main aria-busy={loading || busy} class="zone-grid pointer-events-auto relative z-20 space-y-3 px-3 pb-6 lg:pointer-events-none lg:fixed lg:inset-0 lg:space-y-0 lg:p-0">
  {#if error}
    <div class="pointer-events-auto mx-auto mt-4 w-[min(560px,92vw)] lux-panel p-4 text-danger-fg lg:absolute lg:left-1/2 lg:top-[var(--lux-header-offset)] lg:mt-0 lg:-translate-x-1/2">
      Kon dataset <code>{dataset}</code> niet laden ({error}). Start de engine-server met
      <code>powershell spike/tools/run_server.ps1</code>, of genereer de statische data met
      <code>run_loader.ps1</code> / <code>run_woonwijk.ps1</code>.
    </div>
  {:else if loading}
    <!-- Skeleton van de echte layout, zodat de dataset lijkt te materialiseren i.p.v. een lege 'Laden…' -->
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
      <!-- gr_filterOverlay (§6): in FILTER-modus slikken rect_filterModusSettingClickBlocker /
           ...SettingBlocker de kliks op het slider-gebied, met de verbatim uitleg erbij. -->
      <!-- EHUBSELECTION deelt deze blokkade: de bron toont daar hetzelfde filter-interface (spec §7.1). -->
      {#if filterOpen || ehubState.phase === 'SELECTING'}
        <div class="filter-blocker" data-testid="filter-blocker" aria-hidden="true">
          <p>{t('filter.overlay.blockExplanation')}</p>
        </div>
      {/if}
      <!-- A-47 defect 4: the run affordance has to be reachable in EVERY view. The banner in the results
           panel is where Auke asked for it, but that panel is replaced outright by a detail screen after a
           map click — and then the `gewijzigd` marks below stayed up with no way to run them and no way to
           undo them. This compact bar stands in only when the results panel is NOT on screen, so there is
           never a second run button competing with the banner. -->
      {#if live && catalog && !resultsPanelOnScreen && (stale || busy || runError || !isFullYear || notHonoured.length || refreshFailed)}
        <RunQueueBar {stale} {pendingCount} {busy} error={runError} firstRun={!isFullYear}
                     {notHonoured} {refreshFailed} onreload={reloadScreen}
                     onrun={runYearFromRail} ondiscard={discardPending} ondismisserror={() => (runError = null)} />
      {/if}
      {#if live && catalog}
        <ControlPanel {catalog} bind:sliderValues oninput={onSliderInput} onscenario={onScenarioPick} {busy}
                      pending={queuedValues} pendingScenario={queuedScenario}
                      onehub={setEHubOpen} ehubOpen={ehubState.open} {ehubCard}
                      ehubTitle={ehubState.phase === 'ACTIVE' ? t('ehub.dashboard.title') : t('ehub.panel.title')} />
      {:else}
        <Panel title="Interactieve sliders">
          <p class="text-sm text-muted">De engine-server draait niet, dus dit is een statische momentopname.</p>
          <p class="mt-3 text-xs text-faint">Start <code>powershell spike/tools/run_server.ps1</code> en herlaad om de sliders live het jaar te laten herrekenen.</p>
        </Panel>
      {/if}
    </div>

    <!-- Right panel: gebiedsresultaten, of (L5.4) het per-scope-detailpaneel na een kaartklik op pand/trafo.
         `tabindex="-1"` is not decoration: this dock is the landing place for the focus after a run started
         from the left rail, whose own button disappears with the queue it emptied (A-47 defect 9). -->
    <div class="panel-dock panel-right pointer-events-auto w-full" data-testid="right-rail" tabindex="-1">
      {#if live && scopeSel}
        {#if companyAvailable && rightView !== 'company'}
          <!-- Aanzichtkeuze, alleen bij een bedrijfsaansluiting: de aansluiting zelf, of het bedrijfsscherm.
               Verborgen zodra het bedrijfsportaal open staat: dat is een volledig scherm en heeft zijn eigen
               "Terug naar hoofdscherm" (Z4, AnyLogic-volgorde). -->
          <!-- A2 (Auke, 26 juli): de laatste losse keuzerij van de app staat nu in dezelfde vierkante
               keuzelijst als alle andere. Zelfde rol (tablist), zelfde aria-label, zelfde testid, zelfde
               waarden — alleen de vorm verandert. -->
          <div class="mb-3">
            <SegmentedControl
              size="sm"
              ariaLabel={t('app.gcView.aria')}
              testid="company-view-switch"
              value={rightView}
              onselect={(v) => (rightView = v)}
              options={[{ value: 'scope', label: t('app.gcView.connection') }, { value: 'company', label: t('app.gcView.company') }]} />
          </div>
        {/if}
        {#if companyAvailable && rightView === 'company'}
          <!-- `areaStale` = the AREA numbers this screen borrows from the whole-model payload are from the
               previous run. Its own per-company queue is a separate story and stays untouched. -->
          <CompanyPanel {dataset} gcId={scopeSel.id} payload={data} {busy} areaStale={stale}
                        onback={() => { rightView = 'scope'; scopeSel = null }}
                        onpick={(id) => { selectedGcId = id; scopeSel = { type: 'gc', id } }}
                        onrunstart={beginCompanyRun} onrunend={endCompanyRun} onresults={adoptRunResult} />
        {:else}
          <ScopePanel {dataset} scope={scopeSel} payload={data} {busy} {stale}
                      onback={() => (scopeSel = null)}
                      onpick={(sel) => { scopeSel = sel; if (sel.type === 'gc') selectedGcId = sel.id }} />
        {/if}
      {:else}
        <ResultsPanel {data} {busy} {dataset} {live} highlightId={selectedGcId} {baseline}
                      {stale} {pendingCount} runError={runError}
                      {notHonoured} {refreshFailed} onreload={reloadScreen}
                      onrun={live ? runYear : undefined} ondiscard={discardPending}
                      ondismisserror={() => (runError = null)} />
      {/if}
    </div>
  {/if}
</main>

<style>
  /* ── THE TOP BAR STAYS ONE ROW (Auke, 27 Jul) ────────────────────────────────────────────────────
     The reasoning, the drop order and the anti-flap margin are in the script, at `ONE ROW UNTIL BOTH
     LOGOS ARE GONE`. Three rules is all it takes here:

     1. nowrap is the NORMAL state. Wrapping is what the instruction wants to avoid, so it is only
        switched on by `.is-wrapping`, which the fit only sets once both logos have already gone.
     2. every direct child keeps its natural width (`flex: 0 0 auto`). Without this the buttons would
        quietly squeeze themselves on a narrow window instead of overflowing, the row would always
        "fit", and no logo would ever be dropped — and the width measurement would be measuring the
        squeezed sizes, not the real ones.
     3. the two spacers are the exception: they grow from zero, split the free space evenly and so
        centre the button block. In the two-row fallback they collapse to nothing (the rows are centred
        by justify-content there) but they stay in the DOM, so the measured row cost does not change
        between the two modes. */
  header { flex-wrap: nowrap; }
  header > :global(*) { flex: 0 0 auto; }
  header > :global([data-headbar='spacer']) { flex: 1 1 0%; }
  header.is-wrapping { flex-wrap: wrap; justify-content: center; }
  header.is-wrapping > :global([data-headbar='spacer']) { flex: 0 0 0%; }

  /* A-47 defect 7 — the map's staleness mark. Same dashed box and the same word as the `verouderd` tag in
     the results panel and on the company screen, so one shape means one thing everywhere; it sits over the
     map, between the two rails, where what it is talking about is painted. A solid surface behind it,
     because it lies over an arbitrary aerial photo or basemap. */
  .map-stale {
    margin: 0;
    padding: var(--lux-space-1) var(--lux-space-3);
    border: 1px dashed var(--lux-border-strong);
    border-radius: var(--lux-radius-full);
    background: var(--lux-surface);
    box-shadow: var(--lux-shadow-1);
    font-size: var(--lux-text-xs);
    font-weight: 700;
    letter-spacing: 0.04em;
    text-transform: uppercase;
    color: var(--lux-text-muted);
  }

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
     a 2500 px window: left rail 0-18 %, map 18.7-67 %, right rail 68.8-99 %):

         ┌──────────┬─────────────────────┬─────────────────────┐
         │ Z1 rail  │ Z3 map              │ Z2 rail             │
         │ scenario │ (shows through)     │ results tabs        │
         │ + types  │                     │                     │
         │ + card   │                     │                     │
         └──────────┴─────────────────────┴─────────────────────┘

     THE TOP STRIP (Z6) IS GONE — smaakronde 1, Auke 26 juli. Its grid row went with it, so the rails now
     start directly under the header (padding-top = --lux-header-gap) and no empty band is left behind.
     --lux-header-offset still counts the old strip in, so the things that float OVER the map (meldingen,
     de modus-titel, de pand-kiezer) clear 52 px more than the rails do; that token lives in lux-tokens.css
     and is left alone. The legenda is no longer among them — since 27 July (Auke) it is a button IN the
     top bar, not a control floating over the map; the sun switch sits with the playback controls in
     Profielen > Live simulatie (Auke, 29 July).

     From lg up this <main> IS that grid; the column widths are the --lux-rail-* tokens, so one place
     decides them and the components that have to clear a rail can read --lux-dock-left-clear /
     --lux-dock-right-clear instead of hardcoding 360 / 464 px.

     WHAT STAYS DIFFERENT ON PURPOSE (ground rule 3 — the web version wins where it is nicer): the map
     is NOT inside the middle column. It is full-bleed behind the whole grid and the two rails float
     over it, which AnyLogic cannot do. The grid only decides where the rails sit and how wide they
     are; the middle column is the air between them, and that air is where the map shows through.
     Nothing that floats today was un-floated. Below lg everything stacks in document order, unchanged.

     Replaces the previous absolute docking (top/bottom/left/right + fixed widths). The rails start at
     padding-top = --lux-header-gap (72px with an unwrapped header), directly under the header.
     Measured on a 1600x900 window before the strip was removed: strip at y=72, rails at y=124, columns
     336 / 776 / 440; the columns are unchanged, only the strip row is gone. */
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
  /* Wide screens give the results rail more width, so the chosen chart gets something like the roomy
     canvas the original has — there the right column is ~30 % of the window. Was 560px from 1600px up;
     now --lux-rail-right-w-wide (600px) from 1700px up, because at exactly 1600 the map column was left
     with 616px against 600px of results, and then the map is no longer the middle of anything.
     Measured: 1600px window -> columns 336 / 776 / 440; 1700px -> 336 / 716 / 600. */
  @media (min-width: 1700px) {
    .zone-grid { grid-template-columns: var(--lux-rail-left-w) minmax(0, 1fr) var(--lux-rail-right-w-wide); }
  }

  /* Auke, 27 Jul: the rails scroll, but show no scrollbar — the thin bar on the inner edge of each rail
     was reading as a seam down the middle of the screen. Wheel, trackpad, keyboard and drag-select all
     keep working; only the visible track is gone. Popovers keep their `lux-scroll` bar, because there
     the bar is the only hint that the list continues. */
  .panel-dock { scrollbar-width: none; }
  .panel-dock::-webkit-scrollbar { display: none; }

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

  /* De .lg-*-swatches stonden hier voor de Legenda-popover in de kop; die popover is weg (smaakronde 1).
     MapView heeft zijn eigen kopie voor de kaart-uitleesvensters — die blijft daar staan. */
</style>
