<script>
  import { untrack } from 'svelte'
  import './app.css'
  import { initTheme } from './theme.svelte.js'
  import { initLang } from './i18n/lang.svelte'
  import ThemeToggle from './components/header/ThemeToggle.svelte'
  import LanguageSwitch from './components/header/LanguageSwitch.svelte'
  import SegmentedControl from './components/common/SegmentedControl.svelte'
  import Panel from './components/common/Panel.svelte'
  import ControlPanel from './components/input/ControlPanel.svelte'
  import ResultsPanel from './components/output/ResultsPanel.svelte'
  import CalculateBar from './components/calcbar/CalculateBar.svelte'
  import ScopePanel from './components/output/ScopePanel.svelte'
  import CompanyPanel from './components/output/CompanyPanel.svelte'
  import MapView from './components/map/MapView.svelte'
  import MapOverlayStrip from './components/map/MapOverlayStrip.svelte'
  import GcPicker from './components/map/GcPicker.svelte'
  import FilterPanel from './components/input/FilterPanel.svelte'
  import EHubCard from './components/input/EHubCard.svelte'
  import EHubSelectionBanner from './components/input/EHubSelectionBanner.svelte'
  import CapacitySharingModal from './components/input/CapacitySharingModal.svelte'
  import Skeleton from './components/common/Skeleton.svelte'
  import Onboarding from './components/common/Onboarding.svelte'
  import Logo from './components/header/Logo.svelte'
  import HeaderLegend from './components/header/HeaderLegend.svelte'
  import SunToggle from './components/header/SunToggle.svelte'
  import SunClock from './map/SunClock.svelte'
  import { sunClock } from './map/sunClock.svelte.js'
  import { fmtMWh, fmt1 } from './format.js'
  import { getCatalog, getResults, postValues, applyValues, getGeo, getCapacitySharing, postCapacitySharing,
    getResultsData } from './api.js'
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

  initTheme()
  initLang()
  setFavicon()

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
  // ── KAART-CHROME: AANZICHT EN ONDERGROND ─────────────────────────────────────────────
  // TWEE AANZICHTEN (21 aug, op verzoek): 2D en 3D, waarbij "3D" de vóór die dag als "3D+" gelabelde stand
  // is — de echte LoD2.2-daken. Alleen de KNOP is weg en het LABEL veranderd; de waarde heet in de code nog
  // steeds `3dplus`, zodat MapView's aanzicht-tak ongemoeid blijft.
  //
  // DE OUDE `'3d'` (platte extrusie) BLIJFT EEN WEES: MapView kent hem nog volledig (setViewDim,
  // extrusionLit, de is3d-tests), maar geen knop kiest hem meer. Weghalen zou meer zijn dan gevraagd én
  // hij is geen dode tak: als de daken-GLB ontbreekt zet `setViewDim` bij `3dplus` de extrusie wéér
  // zichtbaar, dus die code draagt nog steeds de terugval — alleen binnen `3dplus`, niet als eigen stand.
  const dims = [
    { value: '2d', label: '2D' },
    { value: '3dplus', label: '3D' },
  ]
  // 'kaart' = de thema-ondergrond (donker/licht volgt het thema automatisch) — dus geen aparte
  // donker/licht-knoppen meer. De luchtfoto staat daarnaast als vaste keuze in de balk.
  //
  // PDOK-GRIJS IS KNOPLOOS, NIET WEG (21 aug: eerst helemaal verwijderd, daarna teruggezet zónder knop).
  // De BRT-achtergrondkaart WERKT nog volledig: de tegelbron staat in MapView (BASES.grijs), de
  // bronvermelding staat in de labeltabel, en `'grijs'` is hieronder een GELDIGE waarde. Alleen de
  // kaartbalk biedt hem niet meer aan. Vandaar twee lijsten die niet langer hetzelfde zijn:
  //   BASEMAP_VALUES — wat de app ACCEPTEERT: de localStorage-sleutel `lux-basemap` wordt hiertegen
  //                    getoetst, dus wie daar 'grijs' zet krijgt de grijskaart ook echt te zien.
  //   basemaps       — wat de KNOPPENBALK toont. Zonder 'grijs'.
  // Het verschil is opzet, geen slordigheid: haal 'grijs' uit BASEMAP_VALUES en de ondergrond is niet
  // meer bereikbaar; zet hem in `basemaps` terug en de knop is terug.
  const BASEMAP_VALUES = ['kaart', 'grijs', 'luchtfoto']
  const basemaps = $derived([
    { value: 'kaart', label: t('app.basemap.map') },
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
  let viewDim = $state('2d')           // 2d | 3dplus  ('3d' bestaat nog in MapView, maar is knoploos — zie `dims`)
  // Ondergrond: onthouden over reloads; anders de thema-standaard (donker/licht).
  function initBasemap() {
    try { const s = localStorage.getItem('lux-basemap'); if (BASEMAP_VALUES.includes(s)) return s } catch { /* ignore */ }
    return 'kaart'
  }
  let basemap = $state(initBasemap())
  // Wat de kaart echt krijgt: 'kaart' vertaalt naar donker/licht volgens het thema; PDOK-grijs en de
  // luchtfoto zijn vaste keuzes (PDOK alleen nog via `lux-basemap` in localStorage — zie BASEMAP_VALUES).
  const resolvedBasemap = $derived(basemap === 'kaart' ? (themeState.current === 'light' ? 'light' : 'dark') : basemap)
  // Eenmalige toe-te-passen gedeelde staat (scenario/sliders) uit de URL; geconsumeerd na de eerste live load.
  let pendingHashApply = hash0.s || hash0.sc ? { sc: hash0.sc, s: hash0.s } : null
  let data = $state(null)        // toUiJson payload (KPIs + series + per-GC)
  // De resultatenkolom leest NIET meer uit `data`, maar uit de typesafe API (GET /results-data, gedeelde
  // Kotlin-DTO's). Zie de $effect bij `results` verderop: die herleest na élke herberekening. Zonder engine
  // (statische snapshot-modus) is er geen nieuwe API om te lezen, en valt hij terug op de snapshot zelf —
  // dezelfde veldnamen, dus dezelfde component leest beide.
  let results = $state(null)     // ResultsData (nieuwe API) of de statische snapshot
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
  // De pand-tak leest zijn aansluitingen via `clickedConnIds` — dus uit de ENGINE (G3-U5), net als de FILTER-
  // modus hieronder, en niet uit de statische BAG-voetafdruk. Dat verschil is niet cosmetisch: een pand met een
  // ENQUÊTEBEDRIJF (`p_owner.p_detailedCompany`) heeft in het model géén `addressuid.…`-aansluiting meer. De
  // Zorm-tak van de loader haalt dat adres uit `c_companyBuilding_data` (ZormCompanyBuilder
  // f_getSurveyGCBuildingData) zodat GenericCompanyBuilder er nooit een GC voor maakt, en geeft de enquête-GC
  // het VOLGNUMMER van de enquête als id (`p_gridConnectionID = gridConnection.getSequence()`, dus "1122").
  // Elke statische id van zo'n pand wijst daardoor naar een aansluiting die de engine niet kent, `knownIds`
  // bleef leeg en de klik deed niets. Gemeten op bedrijventerrein (225 GC's, 13 detailed): 9 van de 162 panden
  // waren onklikbaar en 3 gemengde panden misten hun enquêtebedrijf in de adreskeuze.
  registerMapClickHandler('DEFAULT', (p) => {
    if (p.nodeId) { buildingSel = null; onMapSelectNode(p.nodeId); return }
    if (p.building) { selectBuilding({ ...p.building, connIds: clickedConnIds(p) }); return }
    if (p.gcId) { buildingSel = null; onMapSelect(p.gcId); return }
    clearMapSelection()  // niets geraakt: f_selectEnergyModel() — de staart van f_selectGISRegion
  })
  const onMapBuilding = (b) => dispatchMapClick({ lngLat: b.lngLat, building: { pandid: b.pandid, connIds: b.connIds } })
  const onMapNode = (id) => dispatchMapClick({ lngLat: { lng: 0, lat: 0 }, nodeId: id })
  const onMapConn = (id) => dispatchMapClick({ lngLat: { lng: 0, lat: 0 }, gcId: id })
  // Klik op niets. Vroeger ging deze RECHTSTREEKS naar clearMapSelection, langs de modus-router heen — en dus
  // wiste hij ook tijdens 'handmatige selectie' de scope, waarna het resultatenpaneel terugviel op het hele
  // model terwijl de selectie zelf gewoon bleef staan (het $effect dat scope uit `selectionIds` afleidt ziet
  // geen wijziging en herstelt niets). Nu beslist de MODUS wat een lege klik doet: DEFAULT wist, FILTER en
  // EHUBSELECTION laten hem vallen op hun eigen `if (!ids.length) return`, EHUB is registry-inert.
  const onMapBackground = (lngLat) => dispatchMapClick({ lngLat: lngLat ?? { lng: 0, lat: 0 } })

  // ── Kaartlagen (OL_MapOverlayTypes) ────────────────────────────────────────────────────────────────────
  let mapOverlay = $state('DEFAULT')
  // WELKE kaartlagen dit project aanbiedt: `ProjectSettings.active_map_overlay_types`, geserveerd in
  // `catalog.settings.activeMapOverlayTypes` (SliderCatalog.settingsMap). Alleen deze lagen krijgen een knop
  // in de kiezer; wat het project niet aanzet, is geen keuze. Zonder engine (statische snapshot) is er geen
  // settings-blok en dus null — dan valt loadedOverlays terug op zijn eigen volgorde per projecttype.
  const activeOverlayTypes = $derived(parseActiveMapOverlayTypes(catalog?.settings?.activeMapOverlayTypes))
  // De eigen open/dicht-toggle van de kaartlaag-kiezer is weg: hij zit sinds smaakronde 1 IN de Lagen-popover
  // hierboven, en die popover is zijn toggle.
  let congestionDirection = $state('afname')   // rb_mapOverlayLegend_congestion: Afname/Teruglevering/Beide
  let overlayBlocked = $state(null)            // de verbatim jaarsimulatie-melding, na een geweigerde keuze
  const resultsReady = $derived(!!data && (data.gridConnections?.length ?? 0) > 0)

  // De knoppen die de kiezer toont, in projectvolgorde — één bron voor de strip en voor de bewaking hieronder.
  const overlaySlots = $derived(loadedOverlays(projectTypeOf(dataset), activeOverlayTypes))
  // f_selectMapOverlayButton: radio-semantiek (geen deselect-bij-herklik) + weigeren wat niet geserveerd is.
  function selectOverlay(id) {
    if (id === mapOverlay) return
    const def = overlayDef(id)
    if (!def.served) return
    // Wat dit project niet aanbiedt, kan ook niet gekozen worden. Er staat geen knop voor, dus dit is de
    // vangnetregel voor een aanroep buiten de strip om (gedeelde staat, toekomstige sneltoets).
    if (!overlaySlots.some((s) => s.def.id === id)) return
    if (def.requiresResults && !resultsReady) {
      overlayBlocked = t('map.overlay.needsYearRun')
      mapOverlay = 'DEFAULT'                                  // auto-fallback, precies zoals f_setMapOverlay
      return
    }
    overlayBlocked = null
    mapOverlay = id
  }
  // Dataset-wissel — of een catalogus die pas ná de eerste tekening binnenkomt en een andere lagenlijst
  // meebrengt — kan een actieve laag onbruikbaar maken. Zelfde terugval, zonder melding.
  $effect(() => {
    const ok = overlaySlots.some((s) => s.def.id === mapOverlay && s.enabled && (!s.def.requiresResults || resultsReady))
    if (mapOverlay !== 'DEFAULT' && !ok) mapOverlay = 'DEFAULT'
  })

  // G3-U5: de pand→aansluiting-koppeling komt van de ENGINE (`/geo.buildings[].gridConnectionIds` =
  // c_containedGridConnections). Twee vormen van dezelfde join; alleen `/geo` voedt ze.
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
  // ── PAND -> ZIJN AANSLUITINGEN, VOOR DE KAARTLAGEN: EERST DE ENGINE, DAARNA PAS DE GEOJSON ───────────
  // De kaart TEKENT nog de statische BAG-voetafdrukken uit `data/<ds>.buildings.geojson`, maar welke
  // aansluitingen in zo'n voetafdruk zitten, zegt de engine — niet het geojson-veld `conn_ids`.
  //
  // WAAROM DIT MOEST VERANDEREN (bedrijventerrein, gemeten 2026-08-21). De `conn_ids` in de geojson zijn
  // Vallum-ids van de vorm `addressuid.05050100000…`, en 11 van de 219 wijzen naar een aansluiting die de
  // engine niet (meer) onder die naam kent — de engine geeft die elf panden een NUMERIEK aansluitings-id
  // (`1122`, `1131`, …). Voor die panden vond elke kaartlaag dus géén aansluiting, en Netburen kleurde er
  // negen ten onrechte als "onbekend". Met de engine-koppeling erbij zakt dat gat naar nul: alle 162
  // voetafdrukken op het bedrijventerrein vinden hun aansluitingen.
  //
  // De geojson blijft de terugval voor een pandid dat de engine niet kent (één geval: de geojson heeft
  // 0505100000039311 waar de engine 0505100000039313 zegt), zodat zo'n pand niet stilzwijgend leegloopt.
  // Aansluitingen ZONDER voetafdruk kregen tot #157 een eigen grijze stip op de kaart (`connRanks` gaf die
  // stip de kleur van de actieve kaartlaag). Die laag is weg — de kaart tekent alleen nog wat de engine in
  // een pand plaatst — en `connRanks` is met de stip meegegaan.
  const pandConns = $derived.by(() => {
    const m = new Map()
    for (const f of buildings?.features ?? []) {
      const pandid = String(f.properties?.pandid ?? '')
      const fromEngine = engineBuildingConns.get(pandid)
      if (fromEngine?.length) { m.set(pandid, fromEngine); continue }
      let ids = f.properties?.conn_ids
      if (typeof ids === 'string') { try { ids = JSON.parse(ids) } catch { ids = [] } }
      m.set(pandid, (ids ?? []).map(String))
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
  // ── DE NETLUS VAN DE KAARTLAAG NETBUREN: EEN MS-RING, DUS EEN SUBMV-KNOOP EN NIETS ANDERS ──────
  // `loopOf` hierboven stopt bij de EERSTE knoop van type SUBMV/MVMV/HVMV en valt anders terug op de
  // bovenste knoop die hij tegenkwam. Voor de FILTER (f_selectGridLoop) is dat de bestaande afspraak en
  // die blijft staan; voor de kaartlaag Netburen was het fout. Het bedrijventerrein kent 3 MS-ringen
  // (T0.1, T0.2, T0.3 — de enige SUBMV-knopen) onder één HS/MS-station T0, maar 15 van de trafo's zijn
  // MVMV: `loopOf` stopte dus al bij zo'n trafo en de laag tekende 14 "lussen" (11 MVMV-trafo's + T0 +
  // 2 van de 3 ringen) in plaats van 3. Hier klimmen we door tot een SUBMV-knoop en geven we NIETS terug
  // als die er niet is: een pand of trafo dat onder geen enkele ring hangt (op het bedrijventerrein de
  // zeven trafo's die rechtstreeks aan T0 hangen) is ONBEKEND, en krijgt dus geen eigen legenda-rij.
  const MV_RING_TYPE = 'SUBMV'
  /** De MS-ring van een netknoop: de knoop zelf als hij SUBMV is, anders zijn eerste SUBMV-voorouder. */
  function ringOfNode(nodeId) {
    let id = nodeId ?? null
    const seen = new Set()
    while (id && !seen.has(id)) {
      seen.add(id)
      const n = nodeById.get(id)
      if (!n) return null
      if (n.type === MV_RING_TYPE) return id
      id = n.parentId ?? null
    }
    return null
  }
  /** De MS-ring van een aansluiting: die van de trafo waar hij aan hangt. */
  function ringOfConn(gcId) { return ringOfNode(connParent.get(gcId) ?? null) }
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
    if (id === 'DEFAULT') return { id, ranks: {}, rankList: [], widths: {}, nodeRanks: {} }
    const pt = projectTypeOf(dataset)
    // ranks = per BAG-pand, nodeRanks = per trafoknoop. (Een derde tabel, connRanks, kleurde de grijze
    // stip van een aansluiting zonder pand; die stip bestaat sinds #157 niet meer.)
    const ranks = {}, ranksInUse = new Set(), widths = {}, nodeRanks = {}

    if (id === 'GRID_NEIGHBOURS') {
      // Één klasse per MS-RING (SUBMV), en de rang hangt aan de RING, niet aan de volgorde waarin de
      // panden toevallig langskomen: gesorteerd op knoop-id is lus 1 altijd T0.1, lus 2 altijd T0.2 en
      // lus 3 altijd T0.3, ook als er een pand bijkomt of wegvalt. Ringen zonder pand houden hun rang,
      // want hun knoop en trafo's kleuren wel degelijk mee op de kaart.
      const ringIds = (geo?.gridNodes ?? []).filter((n) => n.type === MV_RING_TYPE).map((n) => n.id)
        .sort((a, b) => String(a).localeCompare(String(b), 'en', { numeric: true }))
      const rankByRing = new Map(ringIds.map((rid, i) => [rid, i + 1]))
      for (const rank of rankByRing.values()) { ranksInUse.add(rank); widths[rank] = 1.6 }
      // Geen ring gevonden => GEEN rang. De kaart schildert zo'n object dan in de onbekend-kleur
      // (MapView's ovlMatch valt terug op OVERLAY_UNKNOWN_TOKEN) en de legenda telt het in de rij
      // "onbekend" — een trafo die geen lus is, is geen klasse.
      for (const [pandid, ids] of pandConns) {
        const ring = ids.map(ringOfConn).find(Boolean)
        if (ring) ranks[pandid] = rankByRing.get(ring)
      }
      // De ring zelf én elke trafo eronder krijgen de kleur van hun ring, zodat de hele keten zichtbaar is.
      for (const n of geo?.gridNodes ?? []) {
        const ring = ringOfNode(n.id)
        if (ring) nodeRanks[n.id] = rankByRing.get(ring)
      }
      // ringByRank: welke SUBMV-knoop hoort bij welke rang. Beide legenda's (het lagen-paneel en de
      // kaartlegenda) noemen die knoop bij naam, en halen hem hier op in plaats van hem uit nodeRanks
      // terug te raden — daar staan de trafo's van de ring inmiddels ook in.
      const ringByRank = {}
      for (const [rid, rank] of rankByRing) ringByRank[rank] = rid
      return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks, ringByRank }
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
      return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks }
    }

    // PARKEERTYPE kleurt PANDEN én PARKEERVLAKKEN op dezelfde schaal (#129). De vlakken leest MapView
    // rechtstreeks uit /geo.parkingSpaces; de panden krijgen hier hun klasse uit p_eigenOprit van de
    // woningen die erin zitten — het veld dat de loader uit de kolom `private_parking` van het
    // Buildings-blad van het project vult. De regel zelf (één woning zonder oprit maakt het hele pand
    // openbaar parkeren) staat in lib/overlays.ts, niet hier: hij is NIET de "slechtste klasse wint"-
    // reductie van de andere categorische lagen, en dat verschil hoort op één plek te staan.
    if (id === 'PARKING_TYPE') {
      for (const [pandid, ids] of pandConns) {
        const o = parkingOrdinalOfBuilding(ids.map((gcId) => gcRows.get(gcId)?.eigenOprit))
        const b = bucketOf(o, buckets)
        if (b) ranks[pandid] = b.rank
      }
      // (Aansluitingen zonder pand kregen hier dezelfde regel op die ene aansluiting, om hun grijze stip
      // mee te kleuren. Die stip tekent de kaart sinds #157 niet meer, dus er valt niets te kleuren.)
      return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks }
    }

    // G5-F2 — de CATEGORISCHE lagen. Per pand geldt de regel van de bron: het SLECHTSTE (hoogste)
    // klasse-nummer van zijn aansluitingen wint, zodat een pand met één G-label niet als A kleurt.
    // ENERGY_LABEL leest een echt engine-veld; CUSTOM leest het bouwjaar uit de geojson van het project
    // zelf en draagt daarom de DEMO DATA-badge (lib/demoData.ts).
    if (isCategorical(id)) {
      const valueOf = (row) => (id === 'ENERGY_LABEL' ? row?.energyLabel : null)
      if (id === 'CUSTOM') {
        for (const f of buildings?.features ?? []) {
          const b = bucketOf(ordinalOf(id, f.properties?.bj), buckets)
          if (b) ranks[String(f.properties?.pandid ?? '')] = b.rank
        }
        return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks }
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
      return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks }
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
    return { id, ranks, rankList: [...ranksInUse], widths, nodeRanks }
  })

  // Legenda-rijen voor GRID_NEIGHBOURS: één rij per MS-ring, met hoeveel panden eraan hangen, plus één
  // rij voor de panden die onder geen enkele ring hangen. Die laatste rij is GEEN lus: hij draagt geen
  // rangnummer en de strip tekent hem met de onbekend-swatch, precies zoals bij de andere kaartlagen.
  const loopLegend = $derived.by(() => {
    if (mapOverlay !== 'GRID_NEIGHBOURS') return []
    const counts = new Map()
    for (const rank of Object.values(overlayPaint.ranks)) counts.set(rank, (counts.get(rank) ?? 0) + 1)
    // Geen `color` meer in de rij: MapOverlayStrip zoekt de swatch zelf op met overlayVar('GRID_NEIGHBOURS',
    // rank) in de stijlgids-tabel, dus een kleurveld hier was een tweede, niet-gelezen waarheid.
    const rows = Object.entries(overlayPaint.ringByRank ?? {})
      .map(([rank, nodeId]) => ({ rank: Number(rank), nodeId, count: counts.get(Number(rank)) ?? 0 }))
      .sort((a, b) => a.rank - b.rank)
    let ranked = 0
    for (const n of counts.values()) ranked += n
    const unknown = Math.max(0, (buildings?.features ?? []).length - ranked)
    if (unknown) rows.push({ rank: 0, nodeId: 'unknown', count: unknown, unknown: true })
    return rows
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

  // De FILTER rekent op dezelfde engine-koppeling als de kaartlagen; `engineBuildingOf` en
  // `engineBuildingConns` staan hierboven, naast `pandConns`.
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
  //
  // #155 — EHUBSELECTION IS NOW LITERALLY THAT SHARED CASE, not a copy of it. Until this change the hub had
  // its own handler that toggled `ehubState.members` straight from a click, next to a filter panel the hub
  // had just force-closed. The issue asks for the source's own arrangement instead: "de filtermodus moet ook
  // automatisch geactiveerd worden en gebruikt worden voor het selecteren van de huizen/bedrijven". So the
  // filter builds the selection and the hub reads it (see the mirror below `selectionIds`), and both modes
  // register ONE function — spec §7.1's "deelt de switch-case met EHUBSELECTION" is now true in the code and
  // not only in the comment.
  function onFilterMapClick(p) {
    const ids = clickedConnIds(p)
    if (!ids.length) return
    if (manualMode) { toggleManualIds(ids); return }
    if (activeFilters.some((a) => a.id === 'GRIDTOPOLOGY_SELECTEDLOOP')) toggleLoopOfIds(ids)
  }
  registerMapClickHandler('FILTER', onFilterMapClick)
  registerMapClickHandler('EHUBSELECTION', onFilterMapClick)

  // v_filterButton: selected => panel visible + v_currentUIMode = FILTER; deselected => back to DEFAULT.
  //
  // #155 — DE FILTERKNOP MOET TIJDENS DE EHUB-MODUS BRUIKBAAR ZIJN. Sluiten viel altijd terug op DEFAULT en
  // wiste alle filters; met een staande hub is dat verkeerd: de hub is dan de modus waar je in zit, en het
  // resultatenpaneel hoort terug te vallen op de hub in plaats van op niets. Tijdens het AANWIJZEN is deze
  // knop onbereikbaar (de balk staat op `inert`), dus die tak kan de selectie niet meer onderbreken.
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

  // f_applyFilter's tail: >1 connection => an ad-hoc EnergyCoop over the selection (the engine's COLLECTIVE
  // aggregation via POST /coop, not a sum of peaks); exactly 1 => that single connection; 0 => the area.
  //
  // #155: dit geldt óók tijdens het samenstellen van een hub — dan IS de filterselectie de hub-in-wording, en
  // de kolom rechts laat vast zien wat die groep doet. Alleen het label verschilt: "de hub in aanbouw" leest
  // beter dan de opsomming van filters waarmee je hem aanwees.
  $effect(() => {
    if (!filterOpen || !live) return
    const ids = selectionIds
    const label = ehubState.phase === 'SELECTING' ? t('ehub.selection.scopeLabel') : filterSummary
    if (ids.length > 1) { selectedGcId = null; scopeSel = { type: 'coop', id: label, ids, kind: 'selection' } }
    else if (ids.length === 1) { selectedGcId = ids[0]; scopeSel = { type: 'gc', id: ids[0] } }
    else if (scopeSel?.kind === 'selection') { selectedGcId = null; scopeSel = null }
  })

  /**
   * #155 — DE HUB-LEDEN ZIJN DE FILTERSELECTIE, zolang je aan het aanwijzen bent.
   *
   * Eén spiegel in plaats van een tweede selectie-administratie: de band telt `ehubState.members`, de kaart
   * omlijnt ze, de kaart in de linkerkolom somt ze op en `finalizeEnergyHubConfiguration` leest ze — dat
   * blijft allemaal ongewijzigd werken, alleen de BRON is nu het filterpaneel.
   *
   * Alleen tijdens SELECTING: na "Energiehub voltooien" staat de hub vast en mag een latere filteractie hem
   * niet meer van onderen verbouwen. Dat is precies wat #155 vraagt met "de filterknop moet tijdens de
   * EHub-modus aanklikbaar zijn" — bruikbaar, maar niet meer aan de hub geknoopt.
   */
  $effect(() => {
    if (ehubState.phase !== 'SELECTING') return
    const ids = [...selectionIds]
    untrack(() => { ehubState.members = ids })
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
      // #155: het filter wordt HIER niet meer dichtgeslagen. Tot deze wijziging stond er `if (filterOpen)
      // toggleFilterPanel()` met de reden "beide staan links; één tegelijk" — dat klopte toen ze allebei
      // hun eigen vaste plek op dezelfde rand opeisten. Ze staan nu in één kolom onder elkaar
      // (`.left-overlay-stack`), en het filter IS het selectiegereedschap van de hub.
      clearMapSelection()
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
  /** De kopknop naast de filter: springt naar het E-hub-type en terug. Heet niet meer *Panel*, want er is
      geen paneel meer — hij zet hetzelfde type aan dat de vierde typeknop links aanzet. */
  function toggleEHubType() { setEHubOpen(!ehubState.open) }

  /**
   * Wat de resultatenkolom laat zien zolang de hub staat: de COLLECTIEVE doorrekening over zijn leden —
   * PLUS de eigen slider-aansluitingen van de hub.
   *
   * Die laatste zijn geen willekeurige toevoeging: het zonnepark, windpark en de batterij die de collectieve
   * hub-schuiven aansturen hangen aan hun eigen aansluitingen (`EnergyHub * slider`, door de loader gemaakt).
   * Staan die buiten de groep, dan zet je de hub-zonschuif open en verandert er niets aan het beeld dat je
   * ervan bekijkt. De bron lost het op dezelfde manier op: `f_addSliderEAGridConnections` voegt ze aan de
   * hub-coöperatie toe, met in de code de opmerking dat dat vóór het maken van de coöperatie moet gebeuren.
   * Alleen ACTIEVE ids reizen mee (de motor levert ze zo aan): een uitgezette aansluiting zit niet in
   * `c_gridConnections` en een coöperatie-lezing eroverheen antwoordt 400.
   */
  const hubScopeIds = $derived([...ehubState.members, ...hubSliderGcIds.filter((id) => !ehubState.members.includes(id))])
  function showHubScope() {
    selectedGcId = null
    scopeSel = live && ehubState.members.length >= 2
      ? { type: 'coop', id: 'ehub', ids: hubScopeIds, kind: 'hub' }
      : null
  }

  /**
   * #155 — DE SCHUIVEN VAN DE HUB OPHALEN.
   *
   * Eén lezing per hub-samenstelling, en opnieuw na elke bewerking, want de standen van deze schuiven zijn
   * afgeleide getallen: "welk percentage van de woningen in deze hub heeft een warmtepomp" beweegt zodra de
   * motor er één omzet. Zonder engine bestaat het eindpunt niet en blijft de kaart zeggen wat er aan de hand is.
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
   * Staat er een hub én is er een schuif-type gekozen? Dan tekent de linkerkolom de HUB-schuiven.
   *
   * Bewust ZONDER `hubCatalog` in de voorwaarde: is die er nog niet, dan hoort de kaart te zeggen dat hij
   * hem ophaalt — niet stilletjes terug te vallen op de schuiven van het hele model, want die zien er
   * identiek uit en zouden op iets heel anders werken dan je denkt.
   */
  const hubSliders = $derived(ehubState.phase === 'ACTIVE' && !ehubState.open)
  /** De aansluitingen waar een schuifbewerking naartoe gaat: de hub, of het hele model (null). */
  const sliderScopeIds = $derived(hubSliders && hubCatalog ? ehubState.members : null)

  /**
   * f_startEnergyHubConfiguration: pauzeert de simulatie, zet EHUBSELECTION, toont het forced-click scherm.
   *
   * #155 — HET FILTER GAAT MEE OPEN, EN HANDMATIG STAAT UIT. "De filtermodus moet ook automatisch geactiveerd
   * worden en gebruikt worden voor het selecteren van de huizen/bedrijven. (…) De knop Handmatige selectie in
   * het filterkader moet de handmatige selectie activeren, dus handmatig selecteren moet niet meteen mogelijk
   * zijn als je begint met het maken van een energiehub." Dus: schoon beginnen (geen filter van een vorige
   * ronde), paneel open, `manualMode` uit — hij gaat pas aan als de gebruiker zelf op Handmatige selectie
   * drukt, wat `toggleManualMode` al doet.
   */
  function startEnergyHubConfiguration() {
    clearAllFilters()                 // wist ook de lus-, buurt- en handmatige verzamelingen én manualMode
    ehubState.members = []
    ehubState.phase = 'SELECTING'
    ehubState.error = null
    filterOpen = true
    setUiMode('EHUBSELECTION')
  }
  // f_finalizeEnergyHubConfiguration: EHUBSELECTION -> EHUB, en het dashboard leest de coop van de engine.
  // Het filterpaneel gaat dicht: het was het gereedschap waarmee je de hub aanwees, en die staat nu. De
  // filters zelf blijven NIET staan — `clearAllFilters` zou de spiegel hierboven nog leeg trekken als hij
  // vóór de faseovergang liep, dus hij loopt erna.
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
   * gr_button_reconfigureEhub: terug naar EHUBSELECTION met de leden nog in de hand.
   *
   * "In de hand" is sinds #155 letterlijk het filter: de huidige leden gaan als handmatige selectie terug het
   * paneel in, zodat je ze ziet staan, ze kunt afvinken en er nieuwe bij kunt klikken. Zonder deze seeding
   * zou herconfigureren met een lege selectie beginnen en waren de leden juist wél kwijt.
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
  // gr_buttonExit / f_cancelEnergyHubConfiguration: alles terug naar DEFAULT.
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

  // (De eigen EHUBSELECTION-klikafhandeling die hier stond is weg — #155. Hij zette `ehubState.members`
  //  rechtstreeks vanuit een kaartklik, náást een filterpaneel dat de hub zojuist had dichtgeslagen. De
  //  registratie staat nu bij FILTER zelf: één functie, twee modi, en de spiegel onder `selectionIds` maakt
  //  van die selectie de leden. Zie `onFilterMapClick` hierboven.)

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

  /**
    * De GEKOZEN trafoknoop, voor de kaart. Tot 21 aug kreeg een trafoklik helemaal geen kaartmarkering: hij
    * opende alleen het scope-paneel rechts, en welke van de knopen je had aangeklikt stond nergens meer.
    * `scopeSel` is de enige plek waar dat staat, dus die is ook de bron. Alleen live: zonder engine is er
    * geen /scope en zet onMapSelectNode niets.
    */
  const selectedNodeId = $derived(scopeSel?.type === 'node' ? scopeSel.id : null)
  const mapSelectionScope = $derived(ehubState.open && nfatoIds.length
    ? { pandid: null, pandids: nfatoPandIds, gcIds: nfatoIds, activeGcId: ehubState.sendingGC ?? ehubState.recievingGC }
    : ehubState.open && ehubState.members.length
      ? { pandid: null, pandids: ehubPandIds, gcIds: ehubState.members, activeGcId: null }
      : filterOpen && selectionIds.length
        ? { pandid: null, pandids: selectedPandIds, gcIds: selectionIds, activeGcId: null }
        : buildingSel
      ? { pandid: buildingSel.pandid, pandids: [String(buildingSel.pandid)], gcIds: buildingSel.knownIds, activeGcId: buildingSel.index > 0 ? (buildingSel.connIds[buildingSel.index - 1] ?? null) : null }
      : { pandid: null, pandids: [], gcIds: [], activeGcId: null })
  // `gcIds` hierboven wordt alleen gevuld door een PAND-, filter- of e-hub-selectie. Een kale klik op een
  // aansluiting zet alleen `selectedGcId`, en die haalde de kaart dus nooit — waardoor een aangeklikt zonnepark,
  // windpark, batterij of laadpaal niet oplichtte terwijl een pand dat wel deed. Hij rijdt hier apart mee zodat
  // de bestaande lagen (de ringen, de pand-vulling) hun eigen bron houden en alleen de asset-vlakken hem lezen.
  const mapSelection = $derived({ ...mapSelectionScope, nodeId: selectedNodeId, gcId: selectedGcId })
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

  // Baseline voor scenario-vergelijking: de KPI's van "Huidige situatie" per dataset. Vastgelegd zodra er een
  // Huidige-resultaat binnenkomt, uit dezelfde lezing als de kolom zelf (zie het $effect hieronder) — anders
  // zou de kolom zijn getallen uit de ene API halen en zijn delta's uit de andere. Idempotent en per dataset
  // gesleuteld, dus een dubbele of ingehaalde lezing kan hem niet bederven. Blijft staan bij ander scenario.
  let baselines = $state({})
  function captureBaseline(ds, r) {
    if (!r || r.scenario !== 'Huidige situatie' || !r.kpis) return
    // ALLEEN het gebied. De kolom leest sinds de kaartklik ook aansluitingen en pandtotalen, en die dragen
    // dezelfde KPI-sleutels — zonder deze regel zou de eerstvolgende kaartklik in Huidige situatie de
    // gebiedsbaseline overschrijven met die van één aansluiting, en zouden alle scenario-delta's verspringen.
    // De statische snapshot heeft geen scope-blok en IS het gebied, vandaar de default.
    if ((r.scope?.kind ?? 'model') !== 'model') return
    // untrack: dit leest `baselines` om hem te kopiëren én schrijft hem terug. Vanuit een $effect zou die
    // lezing een afhankelijkheid registreren op precies de staat die de schrijving verandert — een
    // oneindige lus (effect_update_depth_exceeded). De vorige versie ontliep dat door alleen imperatief
    // aangeroepen te worden; nu de lezing uit één punt komt moet de functie zelf veilig zijn.
    untrack(() => { baselines = { ...baselines, [ds]: r.kpis } })
  }
  const baseline = $derived(baselines[dataset] ?? null)

  // ── De resultatenkolom op de nieuwe API ───────────────────────────────────────────────────────────────
  // Eén herlees-punt in plaats van vijf. `data` krijgt een NIEUW object bij élke herberekening (load,
  // schuifknop, scenario, bedrijfsmutatie, capaciteitsdeling), dus dat object IS het signaal "de motor heeft
  // gerekend" — daar hangt deze lezing aan, en geen enkel schrijfpad kan hem daarmee omzeilen.
  // De motor achter beide servers is hetzelfde object in hetzelfde proces, dus wat POST /values zojuist
  // heeft opgeleverd staat hier al klaar. Zonder engine bestaat de nieuwe API niet: dan is `data` de
  // statische snapshot en die heeft dezelfde veldnamen, dus die gaat er ongewijzigd doorheen.
  //
  // Waar is de kolom dan aan toe? `busy` valt weg zodra POST /values klaar is, maar dán begint deze lezing
  // pas — en tot ze binnen is staat de kolom nog op de vórige getallen. Ongemarkeerd zou dat een kwart
  // seconde lang een leugen zijn, dus loopt de "aan het rekenen"-band door tot de kolom zijn eigen cijfers
  // heeft (zie de `busy`-prop hieronder).
  let resultsPending = $state(false)
  // Welke scope de kolom leest. Eén aansluiting en één pandtotaal zijn dezelfde acht grafieken over een
  // andere rapid-run: de kolom verandert niet, alleen wat hij beschrijft. Een trafo heeft helemaal geen
  // rapid-run-object en houdt daarom (deze ronde) het oude paneel; de kolom blijft dan op het gebied staan.
  const resultsScope = $derived.by(() => {
    const s = scopeSel
    if (!live || !s) return null
    if (s.type === 'gc') return { kind: 'gc', id: s.id }
    if (s.type === 'coop' && (s.ids?.length ?? 0) >= 2) return { kind: 'coop', id: s.id, ids: s.ids }
    return null
  })
  $effect(() => {
    const d = data
    const ds = dataset
    const isLive = live
    const scope = resultsScope
    if (!d) { results = null; resultsPending = false; return }
    if (!isLive) { results = d; captureBaseline(ds, d); resultsPending = false; return }
    let cancelled = false
    resultsPending = true
    getResultsData(ds, scope ?? undefined)
      .then((r) => {
        // Buiten de cancel-guard, met opzet: de baseline is idempotent (per dataset, en alleen uit een
        // Huidige-situatie-lezing), dus een lezing die door een snelle vervolgherberekening wordt ingehaald
        // moet hem nog steeds vastleggen. Anders zou de gedeelde-URL-route — die meteen na de eerste load een
        // Custom-staat toepast — de Huidige-baseline verliezen en zouden de delta's stilletjes wegvallen.
        captureBaseline(ds, r)
        if (!cancelled) results = r
      })
      .catch((e) => { if (!cancelled) console.error('[results-data] read failed', e) })
      // Alleen de lezing die nog geldig is mag de vlag omlaag zetten: een ingehaalde lezing die later
      // afrondt zou anders "klaar" melden terwijl de opvolger nog onderweg is.
      .finally(() => { if (!cancelled) resultsPending = false })
    return () => { cancelled = true }
  })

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
      // The standings the ENGINE currently holds. Kept aside because the hash application below compares
      // against them.
      const engineValues = initSliderValues(cat)
      catalog = cat
      sliderValues = engineValues
      data = res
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
      // Apply the shared state from the URL once — but ONLY the DIFFERENCE against the engine state.
      //
      // The $effect further down writes the CURRENT standings to the hash continuously, so after an ordinary
      // reload the hash holds, by construction, exactly what the engine already has. Posting that back
      // unchanged cost a full rapid run per refresh, and it did not stop at lost time: step 2 of handleValues
      // flips the scenario to "Custom", and the businesspark scenario branch even loads a FRESH model — which
      // drops the session's capacity-sharing contracts and company baselines. A REAL share link from a
      // colleague does differ from the engine state and is applied below exactly as before; only a refresh of
      // one's own session now does nothing.
      const hashState = pendingHashApply
      pendingHashApply = null
      if (hashState) {
        const body = {}
        if (hashState.sc && hashState.sc !== cat.scenario) body.scenario = hashState.sc
        if (hashState.s) {
          const changedValues = {}
          for (const [id, value] of Object.entries(hashState.s)) {
            // Skip ids this catalog no longer serves; standings that already match need no reapplying.
            if (id in engineValues && !Object.is(engineValues[id], value)) changedValues[id] = value
          }
          // On a scenario switch ALL values go along: the scenario moves the sliders itself, so a difference
          // taken before that switch says nothing about what still needs adjusting after the presets land.
          if (body.scenario) Object.assign(changedValues, hashState.s)
          if (Object.keys(changedValues).length) body.values = changedValues
        }
        if (body.scenario || body.values) {
          postValues(set, body).then(async (recomputed) => {
            if (cancelled()) return
            data = recomputed
            try {
              const freshCatalog = await getCatalog(set)
              if (!cancelled()) { catalog = freshCatalog; sliderValues = initSliderValues(freshCatalog) }
            } catch { /* ignore */ }
          }).catch(() => {})
        }
      }
    } catch {
      // Engine server not running -> static snapshot, read-only.
      try {
        const r = await fetch(`data/${set}.json`, { cache: 'no-store' })
        if (!r.ok) throw new Error(`${r.status} ${r.statusText}`)
        const d = await r.json()
        if (cancelled()) return
        data = d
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
  // makes labels longer, the sun clock appears next to the sun switch, legend and sun disappear with the
  // map or during the company portal, and the "static data" warning comes and goes with the engine. This
  // sibling effect re-runs the same fit after any of those, one frame later — by then the new widths are
  // laid out and getBoundingClientRect tells the truth.
  $effect(() => {
    void live; void geo; void portalOpen; void sunClock.enabled; void langState.current
    if (typeof requestAnimationFrame === 'undefined') return
    const id = requestAnimationFrame(() => {
      const el = document.querySelector('header')
      if (el) fitHeader(el)
    })
    return () => cancelAnimationFrame(id)
  })

  // --- STAGED INPUTS. Touching a slider or picking a scenario no longer runs the engine: every edit is
  // collected here and nothing reaches the model until the results column's Calculate band is pressed.
  // That sends ONE POST /values {scenario?, values?} — the server applies the scenario's presets first and
  // the manual values on top, then does a single batched rapid run (CatalogServer.handleValues step 3).
  let stagedValues = $state({})     // sliderId -> value, waiting for the Calculate band
  let stagedScenario = $state(null) // scenario name, waiting for the same press
  const staged = $derived(Object.keys(stagedValues).length + (stagedScenario ? 1 : 0))

  // --- WHAT THE SIMULATE BUTTON COUNTS, and it is NOT `staged`.
  //
  // The button is only offered once something has been changed that the picture on screen has not been
  // through a year run with. `staged` cannot answer that, because it is a different question: it counts
  // edits that have not reached the MODEL yet, and a released slider reaches it at once — `onSliderCommit`
  // applies the value through the cheap no-recompute route and un-stages it in the same breath. So `staged`
  // is back to 0 the instant you let go, while the charts still show the year from before you touched it.
  // Keying the button off it would put it on screen only while the mouse is down.
  //
  // This set is the honest one: every edit goes in, and only a COMPLETED run empties it. Ids rather than a
  // counter so that dragging the same slider four times still reads "1 change not simulated yet".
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

  // WHERE THE CALCULATE BAND IS NOW (issue #160, PR #164's variant 2). The button that spends the staged
  // edits used to be the first row of the results column; it is its own module under the header since this
  // change, so App hands it `unrun`, `busy` and `runCalculation` directly instead of routing them
  // through ResultsPanel.
  //
  // The condition below is not "live". It is EXACTLY the set of screens on which the button used to be
  // drawn, spelled out: the engine answers, the first read has landed, and the right rail is showing the
  // results column - not the trafo detail panel and not the company portal, neither of which ever carried
  // it (the portal has its own gr_simulateYearToCalculateKPIs button). The move was about WHERE the one
  // control sits, not about giving it screens it never had; widening it to all of them is a separate
  // decision, and components/calcbar/README.md is where that argument is written down.
  //
  // This decides WHICH SCREENS only. WHETHER there is anything to say on those screens is the module's own
  // call, off `unrun` and its four states — it has to be, because the "done ✓" moment outlives the last
  // unrun edit by 1.6 s and a gate here would take the module down before it could say so.
  const showCalcBar = $derived(!!(
    live && !error && !loading && data && results
    && !(scopeSel?.type === 'node')
    && !(companyAvailable && rightView === 'company')
  ))

  // Een schuif tijdens het SLEPEN alleen lokaal volgen: de motor wordt pas aangesproken als de knop wordt
  // losgelaten (oncommit), anders zou een sleep over de baan tientallen keren de modelstaat verzetten.
  // #155 — WELKE AANSLUITINGEN EEN GEPARKEERDE BEWERKING AANGAAT. Een bewerking hoort altijd bij precies één
  // scope: zolang de hub staat en er een schuif-type is gekozen zijn de model-schuiven onbereikbaar en
  // andersom, dus mengen kan niet. Dit onthoudt aan welke kant het geparkeerde werk hoort, zodat "Jaar
  // doorrekenen" het naar dezelfde catalogus stuurt als waar het vandaan kwam.
  let stagedScopeIds = $state(null)

  function onSliderInput(id, value) {
    stagedValues = { ...stagedValues, [id]: value }
    stagedScopeIds = sliderScopeIds
    markUnrun(id)
  }

  // Losgelaten knop: de motor VOERT de waarde UIT en meldt terug wat de standen daarna zijn. Er wordt hier
  // niets voorspeld en niets genormaliseerd - de schuiven nemen over wat de motor zegt. Dat is het verschil
  // dat ertoe doet bij de voertuigmix: wie het elektrisch-aandeel verzet, laat de bron voertuigen ombouwen,
  // en welke brandstof daarvoor wijkt (en of het gevraagde percentage haalbaar is - een wagenpark telt in
  // hele voertuigen) beslist de bron, niet de interface.
  // Het jaar wordt hier NIET doorgerekend; dat blijft aan "Jaar doorrekenen" hangen, en tot die knop is
  // ingedrukt toont de resultatenkolom het laatst doorgerekende beeld - wat hij zelf ook meldt.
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
      const res = await applyValues(dataset, { [id]: value }, ids)
      if (mine !== commitSeq) return   // een latere knop was er eerder; die telt
      // De motor leest terug door DEZELFDE catalogus als waar de schrijving doorheen ging, dus de standen die
      // terugkomen horen bij de schuiven die op het scherm staan — model of hub, nooit door elkaar.
      if (res?.values) {
        if (ids) hubSliderValues = { ...hubSliderValues, ...res.values }
        else sliderValues = { ...sliderValues, ...res.values }
      }
      // Bereiken die uit de modelstaat komen bewegen mee met wat er net gebeurd is: elk bedrijf dat op
      // warmtepomp is gezet, is er een minder om nog om te zetten, dus de bovengrens van de andere
      // warmte-rijen zakt. Zonder deze regel zou de knop nog voorbij kunnen waar de bron kan komen.
      const edited = ids ? hubCatalog : catalog
      if (res?.ranges && edited) {
        for (const tab of edited.tabs) for (const group of tab.groups) for (const def of group.sliders) {
          const range = res.ranges[def.id]
          if (range) { def.min = range[0]; def.max = range[1] }
        }
        if (ids) hubCatalog = { ...hubCatalog }
        else catalog = { ...catalog }
      }
      // Het scenario is model-breed en staat alleen op de model-catalogus; een hub-bewerking zet hem net zo
      // goed op "Custom", want de motor is er één.
      if (res?.scenario && catalog) catalog.scenario = res.scenario
      // De waarde staat nu IN het model. Hem nog eens meesturen met het doorrekenen zou hem opnieuw
      // toepassen - en 80 % opnieuw vragen aan een wagenpark dat op 80,4 % staat, verzet het weer.
      const rest = { ...stagedValues }
      delete rest[id]
      stagedValues = rest
      // Een schuif kan aansluitingen AAN of UIT zetten, en f_setActive haalt een uitgezette aansluiting uit
      // c_gridConnections — waar /geo overheen loopt. De publieke laadpalen zijn het zichtbare geval: op 0 %
      // staat er geen enkele op de kaart, op 100 % alle twintig. Daarom de kaartlaag opnieuw lezen na een
      // bewerking; /geo is een statische lezing van ~16 ms, dus dat mag per knop.
      getGeo(dataset).then((g) => { if (g) geo = g }).catch(() => {})
    } catch (e) {
      error = e.message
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
      const res = await postValues(dataset, body, ids)
      data = res
      // Geen captureBaseline hier: `data = res` hierboven is precies het signaal waar het $effect bij
      // `results` aan hangt, en dié lezing legt de baseline vast — uit dezelfde payload als de kolom zelf.
      // Twee vastleg-paden voor één stuk staat is hoe de baseline uit de ene API en de getallen uit de
      // andere zouden gaan komen.
      // BEIDE paden lezen de catalogus terug, niet alleen het scenario-pad. Een scenario verzet de schuiven
      // via zijn presets, maar een HANDMATIGE bewerking doet dat net zo goed: wie de elektrisch-schuif van een
      // voertuigklasse verzet, laat de bron voertuigen OMBOUWEN, en daarmee verschuiven de waterstof- en
      // fossiel-schuiven van diezelfde klasse mee. Ook zonder omzetting kan de motor een gevraagd percentage
      // niet exact halen - een wagenpark telt in hele voertuigen. Terugelezen waarden zijn de enige die de
      // MOTORSTAAT tonen in plaats van waar de knop is losgelaten; zonder deze lezing kon het paneel 100%
      // elektrisch en 100% fossiel tegelijk laten zien terwijl de motor allang iets anders wist.
      // Het verse document draagt zijn eigen `scenario` ("Custom" na een handmatige bewerking), dus de
      // losse toewijzing die hier stond is overbodig geworden.
      const cat = await getCatalog(dataset)
      catalog = cat
      sliderValues = initSliderValues(cat)
      // Staat er een hub, dan hoort zijn catalogus net zo goed opnieuw gelezen te worden: de motor is er één,
      // dus een model-brede doorrekening verzet ook de percentages die de hub-schuiven aflezen.
      //
      // En daarna de scope opnieuw zetten, want die lezing kan hem verbreed hebben: de eigen zon-, wind- en
      // batterij-aansluitingen van de hub staan bij het aanmaken op PAUZE en komen pas in `c_gridConnections`
      // zodra een collectieve hub-schuif ze aanzet. `scopeSel.ids` is een kopie uit het moment dat hij werd
      // gezet, dus zonder deze regel bleef het net aangezette hub-zonnepark buiten de groep waarvan je de
      // uitkomst bekijkt — precies de schuif waar je net aan hebt getrokken.
      if (ehubState.phase === 'ACTIVE') {
        await refreshHubCatalog()
        if (scopeSel?.kind === 'hub') showHubScope()
      }
      const freshGeo = await getGeo(dataset).catch(() => null)  // scenario-presets zetten laadpalen aan/uit
      if (freshGeo) geo = freshGeo
      stagedValues = {}
      stagedScenario = null
      stagedScopeIds = null
      // The picture on screen has now been through a year run with every edit made so far, so the button
      // has nothing left to offer and takes itself off the screen. Only a COMPLETED run clears this: the
      // catch below leaves it standing, which is right — a failed run has simulated nothing.
      unrunIds = new Set()
    } catch (e) {
      error = e.message
    } finally {
      busy = false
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

  async function onScenarioPick(name) {
    if (!catalog || busy) return
    // A scenario writes every slider it owns, so edits staged before it would be overwritten by the presets
    // on the server anyway; dropping them keeps what the rail shows and what the run will do the same thing.
    stagedValues = {}
    stagedScenario = name
    markUnrun(SCENARIO_EDIT)
    // En dan meteen DOORREKENEN, niet pas als de knop wordt ingedrukt. Een scenario zet ASSETS aan en uit - de
    // buurtbatterij van Bedrijventerrein, B1/B2/B3 van Woonwijk - en zulke aansluitingen gaan via f_setActive de
    // c_gridConnections in of uit, waar /geo overheen loopt. Wachten zou betekenen dat de kaart tot dat moment
    // iets anders toont dan het model heeft.
    // De goedkope apply-en-meld-route kan hier NIET: Bedrijventerrein bouwt bij een scenario een vers model, en
    // daar is nog niets van doorgerekend - /results geeft dan 500. Dit is dus dezelfde volle route als de knop,
    // alleen eerder. Extra kosten zijn er niet: dat doorrekenen stond hoe dan ook te wachten.
    await runCalculation()
  }

</script>

{#if geo}
  <div class="fixed inset-0 z-0" data-testid="map-host" data-uimode={uiModeState.current} data-overlay={mapOverlay}>
    <MapView {geo} {buildings} {net} {chargers} {congestie} {storingen} {feeders} {showNet} {knelpunt} {nodeLoads} {showChargers} {showCongestie} {congMode} {showStoringen} {showFeeders} {feederLevel} {viewDim} basemap={resolvedBasemap} {dataset}
             onselect={onMapConn} onselectnode={onMapNode} onbuilding={onMapBuilding} onbackground={onMapBackground}
             {overlayPaint} selection={mapSelection} />
  </div>
{/if}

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
<!-- #155: TIJDENS HET AANWIJZEN DOET DE BALK NIET MEE. Elke knop hierboven (dataset, aanzicht, ondergrond,
     lagen, legenda, filter, zon, taal, thema) grijpt in op de staat waar het selectiegereedschap op staat,
     dus één klik erop tijdens EHUB-selectie liet alleen "Annuleer configuratie" over. `inert` haalt de hele
     balk uit muis, toetsenbord én schermlezer in één attribuut; het dimmen zit in `header[inert]` onderaan.
     ALLEEN in phase SELECTING: staat de hub eenmaal, dan is de balk weer volledig levend — inclusief de
     filterknop, die daar sinds deze wijziging veilig is omdat het filter openen de hub niet meer verlaat. -->
<header class="sticky inset-x-0 top-0 z-30 flex items-center gap-3 border-b border-border bg-surface px-4 py-0 lg:fixed lg:gap-4 lg:px-6"
        class:is-wrapping={headerWrap} style="min-height:{LOGO_H + 1}px"
        inert={ehubState.phase === 'SELECTING'}>
  <!-- TWEE MERKEN, één maat (Auke, 27 juli): LUX groter, en Zenmo ernaast onder dezelfde regel. Het
       Zenmo-bestand is het merkbestand uit de huisstijl, niet nagetekend — de herkomst staat in
       lib/components/header/Logo.svelte.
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
        <!-- EXTRA LAGEN, nog ÉÉN laag (Auke, 20 aug): "Publieke laadpalen", "Storingen (12 mnd, PC4)" en
             "Verzorgingsgebieden (LV/MS/HV)" zijn van dit menu af. Alleen de KEUZEKNOPPEN zijn weg — de
             kaartlagen zelf staan nog in MapView en hun `show*`-vlaggen in de kop van dit bestand, nu
             onbereikbaar op false. Zo blijft terugzetten één regel markup, en tekent de kaart intussen
             niets van die drie: elke legenda-groep hangt al aan diezelfde vlag. -->
        <p class="px-2 pb-1 pt-2 font-heading text-xs font-semibold text-faint">{t('app.layers.extra')}</p>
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
        <!-- De kaartlaag-kiezer (f_initializeMapOverlayButtons): waarmee kleurt de kaart de panden? Stond
             tot vandaag in een eigen `Lagen`-tegel linksonder; hier is hij één sectie verder in hetzelfde
             paneel. Verborgen zolang het bedrijfsportaal open staat — dat scherm heeft geen kaart. -->
        {#if geo && !portalOpen}
          <p class="px-2 pb-1 pt-2 font-heading text-xs font-semibold text-faint">{t('app.layers.overlayHeading')}</p>
          <div class="px-2 pb-1">
            <MapOverlayStrip {dataset} overlay={mapOverlay} {resultsReady} {activeOverlayTypes}
                             {congestionDirection} {loopLegend}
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
  <!-- DE ZON (Auke, 27 juli). Twee bedieningen, allebei klein, en de tweede hangt aan de eerste:
       1. de SCHAKELAAR zet de zonverlichting van de kaart helemaal aan of uit, en staat STANDAARD UIT
          — uit de doos mag er niets flikkeren, want uit betekent hier: het licht dat de app had vóór
          de zon-unit bestond (sunLight.js geeft dan zijn neutrale rij terug);
       2. de KLOK — speel/pauze plus de tijd- en datumuitlezing — is wat er over is van het zwevende
          zonpaneel linksonder in de kaart. Alleen zichtbaar zolang de schakelaar aan staat. -->
  {#if geo && !portalOpen}
    <SunToggle />
    {#if sunClock.enabled}<SunClock variant="bar" />{/if}
  {/if}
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

<!-- THE CALCULATE-YEAR MODULE (issue #160): the one control that runs the engine, top centre of the
     screen, directly under the menu bar. It is a sibling of the <header> and not a child of <main> on
     purpose - below lg both are in normal flow, so this lands under the bar without any positioning at
     all, and from lg up (where the header is `fixed` and <main> pads itself clear of it) the module
     fixes itself to the same gap. -->
{#if showCalcBar}
  <CalculateBar {busy} staged={unrun} onrun={runCalculation} />
{/if}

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

<!-- ── DE KOLOM OVER DE KAART: de e-hub-band bovenop, gr_filterInterface (§6) eronder (#155) ─────────────
     Tot deze wijziging plaatsten die twee zichzelf, allebei `position: fixed` op dezelfde linkerrand: het
     filterpaneel op --lux-header-offset, de e-hub-band 44 px lager. Dat kon alleen omdat ze elkaar uitsloten —
     de e-hub openen sloot het filter. #155 draait dat om: je BOUWT de hub met het filter, dus staan ze samen op
     het scherm, band eerst en het filter er direct onder. Twee los-gepositioneerde panelen zijn niet te stapelen
     zonder de hoogte van de één in de `top` van de ander te bakken, dus is de plaatsing hierheen verhuisd: één
     kolom, één anker, en een flex-gap doet de stapeling. De componenten zelf tekenen alleen nog hun eigen kaart.

     WEG, EN NIET VERVANGEN (#155): de FILTERMODUS-titel (`txt_forcedClickTitle`, testid `filter-mode-title`)
     die hier midden boven de kaart hing. "De box Filtermodus in het midden van het scherm kan er helemaal uit,
     zowel voor de ehub-creatiemodus als voor de filtermodus." De regel filter.title.mode blijft in labels.ts
     staan (bevroren Nederlands) en is als wees vastgelegd in tools/i18n/known-orphans.json.
     (Die sleutel staat hier BEWUST zonder aanhalingstekens of backticks: check-key-parity.mjs zoekt een
     sleutel als GECITEERDE tekst waar dan ook in frontend/src, dus een genoemde sleutel in een commentaar
     telt daar als gebruik en zou de wees weer levend verklaren.) -->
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
                     ? filterRegions.filter((r) => r !== id) : [...filterRegions, id]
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

<!-- tabEHub gr_nfatoSettings: de capaciteitsdeling-modal. De 2-standen configurator zelf (gr_hubSliders) is
     sinds 26 juli de contextkaart onder de typeknoppen — zie de `ehubCard`-snippet verderop, die ControlPanel
     in die sleuf tekent. De modal ligt daarnaast, zoals de bron ze met f_setTab wisselt op dezelfde
     XCode/YCode-plek. -->
{#if ehubState.open && data && ehubState.tab === 'NFATO'}
  <CapacitySharingModal {gcOptions} onconfirm={confirmCapacitySharing} oncancel={cancelNfato} />
{/if}

<!-- De BODY van de e-hub-contextkaart. Hij staat hier, in App, zodat elke binding en elke handler op precies
     dezelfde plek blijft staan als toen het nog een zwevend paneel was; ControlPanel krijgt hem als snippet
     binnen en weet verder niets van de e-hub. -->
{#snippet ehubCard()}
  <!-- "Terug naar Hoofdscherm" verlaat de HUB, niet alleen het type. Sinds #155 zijn dat twee verschillende
       dingen: een ander type kiezen laat de hub staan (en tekent zijn eigen schuiven), en alleen deze knop —
       plus "Annuleer configuratie" op de band — breekt hem af. Vandaar `exitEnergyHub` in plaats van
       `setEHubOpen(false)`: die laatste doet met een staande hub bewust niets meer dan de kaart sluiten. -->
  <EHubCard onstart={startEnergyHubConfiguration}
            onreconfigure={reconfigureEnergyHub}
            onexit={exitEnergyHub}
            onfinalize={finalizeEnergyHubConfiguration}
            onaddnfato={openNfatoSettings}
            onremoveall={removeAllCapacitySharing}
            onviewpair={viewContractPair}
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
      <!-- `.rail-stack`: een gewone doos ín de scroller, zodat de blokkade hieronder de VOLLE inhoud kan
           afdekken en niet alleen het stukje dat toevallig in beeld staat (#155 — zie `.filter-blocker`
           in het style-blok onderaan dit bestand voor waarom `.panel-dock` zelf dat niet kon). -->
      <div class="rail-stack">
        <!-- gr_filterOverlay (§6): in FILTER-modus slikken rect_filterModusSettingClickBlocker /
             ...SettingBlocker de kliks op het slider-gebied, met de verbatim uitleg erbij. -->
        <!-- EHUBSELECTION deelt deze blokkade: de bron toont daar hetzelfde filter-interface (spec §7.1). -->
        {#if filterOpen || ehubState.phase === 'SELECTING'}
          <div class="filter-blocker" data-testid="filter-blocker" aria-hidden="true">
            <p>{t('filter.overlay.blockExplanation')}</p>
          </div>
        {/if}
        {#if live && catalog}
          <ControlPanel {catalog} bind:sliderValues oninput={onSliderInput} oncommit={onSliderCommit} onscenario={onScenarioPick} {busy} {stagedScenario}
                        onehub={setEHubOpen} ehubOpen={ehubState.open} {ehubCard}
                        ehubTitle={ehubState.phase === 'ACTIVE' ? t('ehub.dashboard.title') : t('ehub.panel.title')}
                        {hubCatalog} bind:hubSliderValues {hubSliders} hubMemberCount={ehubState.members.length} />
        {:else}
          <Panel title="Interactieve sliders">
            <p class="text-sm text-muted">De engine-server draait niet, dus dit is een statische momentopname.</p>
            <p class="mt-3 text-xs text-faint">Start <code>powershell spike/tools/run_server.ps1</code> en herlaad om de sliders live het jaar te laten herrekenen.</p>
          </Panel>
        {/if}
      </div>
    </div>

    <!-- Right panel: de resultatenkolom. Sinds de scope-migratie tekent hij ZELF het gebied, één aansluiting
         en één pandtotaal — dezelfde grafieken, andere rapid-run (zie `resultsScope`). Alleen de trafo houdt
         het oude detailpaneel: een GridNode heeft geen J_RapidRunData en dus niet dezelfde grafieken. -->
    <div class="panel-dock panel-right pointer-events-auto w-full">
      {#if live && scopeSel?.type === 'node'}
        <ScopePanel {dataset} scope={scopeSel} payload={data} {busy}
                    onback={() => (scopeSel = null)}
                    onpick={(sel) => { scopeSel = sel; if (sel.type === 'gc') selectedGcId = sel.id }} />
      {:else}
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
          <CompanyPanel {dataset} gcId={scopeSel.id} payload={data} {busy}
                        onback={() => { rightView = 'scope'; scopeSel = null }}
                        onpick={(id) => { selectedGcId = id; scopeSel = { type: 'gc', id } }}
                        onresults={(res) => { data = res; if (catalog) catalog.scenario = res.scenario }} />
        {:else if results}
          <!-- `data` is bewust NIET de bron hier: de kolom leest de typesafe API (zie het $effect bij
               `results`), en die lezing draagt zijn eigen scope-blok.
               `staged`/`oncalculate` staan hier niet meer (issue #160): de rekenknop hoort bij de staat die
               de motor nog MOET rekenen, niet bij de uitkomst die deze kolom tekent - en sinds die
               scheiding is hij een eigen module onder de kop, die `staged` en `runCalculation` rechtstreeks
               van App krijgt. Zie `showCalcBar` hierboven. -->
          <ResultsPanel data={results} busy={busy || resultsPending} {dataset} {live}
                        highlightId={selectedGcId} {baseline}
                        onback={() => { buildingSel = null; selectedGcId = null; scopeSel = null }} />
        {:else}
          <!-- De eerste lezing loopt nog, of hij is mislukt (dan staat de reden in de console). -->
          <section class="lux-panel p-4"><Skeleton h="11rem" w="100%" /></section>
        {/if}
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
     and is left alone. The legenda and the sun clock are no longer among them — since 27 July (Auke) they
     are buttons IN the top bar, not controls floating over the map.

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

  /* ── DE KOLOM OVER DE KAART (#155): e-hub-band + filterpaneel, in die volgorde ──────────────────────
     Het anker dat EHubSelectionBanner en FilterPanel tot vandaag ieder voor zich droegen, staat nu één keer
     hier. De waarden zijn die van het filterpaneel, ongewijzigd overgenomen (left/top/z-index/max-height/
     overflow); de band verliest zijn hardgecodeerde +44 px, die alleen de FILTERMODUS-pil ontweek die met
     deze wijziging weg is. De breedte is die van het filterpaneel: de band was breder (560 px), maar twee
     verschillende breedtes onder elkaar lezen als twee losse dingen in plaats van als één kolom. */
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
  /* Vrij van de gedokte linkerkolom — --lux-dock-left-clear (= gap + --lux-rail-left-w + gap) draagt die
     rekensom, zodat een bredere kolom deze stapel meeneemt in plaats van eronder te schuiven. */
  @media (min-width: 1024px) {
    .left-overlay-stack { left: var(--lux-dock-left-clear); right: auto; width: 300px; }
  }

  /* gr_filterOverlay: de klik-blokkade over het scenario/slider-gebied tijdens FILTER-modus.
     #155: "de semi-transparante blur-box is niet zo lang als de hele linkerkant — hij is zo lang als je
     schermhoogte, maar als ik scroll is hij niet meer geblurd." Dat klopte en de oorzaak stond hier:
     `inset: 0` rekende tegen `.panel-dock`, en die is de SCROLLER. Een absoluut kind van een scroll-container
     spant de PADDING-box op, oftewel precies één schermhoogte, niet de scroll-hoogte. De blokkade hangt nu in
     `.rail-stack` — een gewone, meegroeiende doos ín de scroller — dus `inset: 0` is de volle inhoud.
     De uitleg blijft in beeld terwijl je scrollt: sticky in plaats van gecentreerd in een doos die nu veel
     hoger is dan het venster. */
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

  /* #155: "als ik de EHub-creatiemodus start, moet er niets in de bovenbalk in te drukken zijn — anders
     breekt het selectiegereedschap en kan ik alleen nog de configuratie annuleren." Alleen tijdens het
     AANWIJZEN (phase SELECTING): zodra de hub staat is de balk weer volledig levend, inclusief de
     filterknop. `inert` op de <header> haalt hem uit muis, toetsenbord én schermlezer; deze regel is de
     zichtbare helft daarvan, zodat je ziet dat de balk even niet meedoet in plaats van erop te blijven
     klikken. `pointer-events` staat er los bij: `inert` is breed ondersteund, maar dit is de eigenschap
     die het klikken hoe dan ook stopt. */
  header[inert] { opacity: 0.45; pointer-events: none; filter: saturate(0.6); }

  /* De .lg-*-swatches stonden hier voor de Legenda-popover in de kop; die popover is weg (smaakronde 1).
     MapView heeft zijn eigen kopie voor de kaart-uitleesvensters — die blijft daar staan. */
</style>
