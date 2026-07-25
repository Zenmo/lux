<script>
  // Full-screen MapLibre map for the grid + gebouwen (DESIGN.md §7). Mirrors the flex-lab netdata viewer:
  // a swappable RASTER-ondergrond (donker/licht/PDOK/luchtfoto) with the model drawn on top as GeoJSON —
  // de trafo-knopen als punten, en de GEMODELLEERDE huizen als echte BAG-voetafdrukken (2D fill /
  // 3D fill-extrusion op 3DBAG-hoogte / 3D+ echte LoD2.2-daken). Kleuren komen uit de LUX-tokens.
  //   geo       = { gridNodes, connections }  (GET /geo of statische snapshot)
  //   buildings = FeatureCollection van pand-voetafdrukken (data/<ds>.buildings.geojson), props {pandid,conn_ids,h,bj,gd,...}
  //   viewDim   = '2d' | '3d' | '3dplus'   (aanzicht-toggle; 3d/3d+ kantelen isometrisch)
  //   basemap   = 'dark' | 'light' | 'grijs' | 'luchtfoto'   (ondergrond; donker/licht volgen het thema in App)
  import { onMount } from 'svelte'
  import maplibregl from 'maplibre-gl'
  import 'maplibre-gl/dist/maplibre-gl.css'
  import { showRoofs as roofsShow, hideRoofs as roofsHide } from '../map/roofs.js'

  let { geo = null, buildings = null, net = null, chargers = null, congestie = null, storingen = null, feeders = null, showNet = true, knelpunt = false, nodeLoads = null, showChargers = false, showCongestie = false, congMode = 'afname', showStoringen = false, showFeeders = false, feederLevel = 'LV', viewDim = '2d', basemap = 'dark', dataset = '', onselect = null, onselectnode = null, onbuilding = null, onbackground = null, overlayPaint = null, selection = null } = $props()

  let container
  let map = null
  let loaded = false

  const currentTheme = () => document.documentElement.getAttribute('data-theme') || 'dark'

  function tok(name, fallback) {
    const v = getComputedStyle(document.documentElement).getPropertyValue(name).trim()
    return v || fallback
  }

  // ── Ondergronden (raster). Donker/licht = CARTO no-labels (thema); PDOK = BRT-grijs; luchtfoto = ortho25.
  //    We zoomen altijd diep in op één gebied, dus het NL-masker uit de flex-lab-viewer is hier onnodig. ──
  const BASES = {
    dark:      { tiles: ['https://a.basemaps.cartocdn.com/dark_nolabels/{z}/{x}/{y}.png', 'https://b.basemaps.cartocdn.com/dark_nolabels/{z}/{x}/{y}.png'], attr: '© OpenStreetMap © CARTO', bg: '#0a0d12', dim: 0.85 },
    light:     { tiles: ['https://a.basemaps.cartocdn.com/light_nolabels/{z}/{x}/{y}.png', 'https://b.basemaps.cartocdn.com/light_nolabels/{z}/{x}/{y}.png'], attr: '© OpenStreetMap © CARTO', bg: '#dfe4ea', dim: 1 },
    grijs:     { tiles: ['https://service.pdok.nl/brt/achtergrondkaart/wmts/v2_0/grijs/EPSG:3857/{z}/{x}/{y}.png'], attr: '© PDOK / Kadaster — BRT achtergrondkaart', bg: '#e8e5dd', dim: 1 },
    luchtfoto: { tiles: ['https://service.pdok.nl/hwh/luchtfotorgb/wmts/v1_0/Actueel_ortho25/EPSG:3857/{z}/{x}/{y}.jpeg'], attr: '© PDOK / Beeldmateriaal Nederland — luchtfoto 25 cm', bg: '#c2c6b6', dim: 1 },
  }
  const base = (b) => BASES[b] || BASES.dark

  // ── Spanning-encoding (VCLASS uit de flex-lab-referentie, kleurenblind-veilig: kleur + dikte + dash
  //    dragen samen het spanningsniveau, DESIGN.md §7). [spanning V, label, kleur, breedte, dash]. ──
  const VCLASS = [
    [0,      'onbekend/LV', '#9a9a94', 1.0, [2, 4]],
    [3000,   '3 kV',        '#33bbee', 1.5, null],
    [10000,  '10 kV',       '#0077bb', 2.0, null],
    [20000,  '20 kV',       '#009988', 2.5, null],
    [30000,  '30 kV',       '#009988', 2.8, null],
    [50000,  '50 kV',       '#ee7733', 3.0, [10, 4]],
    [110000, '110 kV',      '#ee3377', 3.5, [10, 4]],
    [150000, '150 kV',      '#cc3311', 4.0, [10, 4]],
    [220000, '220 kV',      '#994455', 5.0, [16, 6]],
    [380000, '380 kV',      '#ffaa00', 6.0, [16, 6]],
  ]
  // Station-type -> [kleur, basisstraal, groep]. Major = HV/onderstation, minor = MS/LS-trafo.
  const STATION = {
    'Hoofdstation':                 ['#ffffff', 5.0, 'major'],
    'HV-station':                   ['#e24b4a', 5.5, 'major'],
    'Transportverdeelstation':      ['#fbbf24', 4.0, 'major'],
    'Distributieverdeelstation':    ['#f59e0b', 4.0, 'major'],
    'Netstation':                   ['#34d399', 2.6, 'minor'],
    'Klantstation':                 ['#9ca3af', 2.2, 'minor'],
    'Klantstation met medegebruik': ['#9ca3af', 2.2, 'minor'],
  }
  // match-expressies op de feature-property 'vc' (spanningsklasse) resp. 'st' (station-type).
  const vcColor = ['match', ['get', 'vc']]
  VCLASS.forEach(([v, , c]) => { if (v) vcColor.push(v, c) }); vcColor.push(VCLASS[0][2])
  const vcWidthMatch = ['match', ['get', 'vc']]
  VCLASS.forEach(([v, , , w]) => { if (v) vcWidthMatch.push(v, w) }); vcWidthMatch.push(VCLASS[0][3])
  // Dikte codeert de spanning óók op de kaart zelf (niet enkel de legenda), geschaald met de zoom.
  const vcWidth = ['interpolate', ['linear'], ['zoom'], 10, ['*', 0.5, vcWidthMatch], 14, ['*', 0.9, vcWidthMatch], 17, ['*', 1.5, vcWidthMatch]]
  const stColor = ['match', ['get', 'st']]
  Object.entries(STATION).forEach(([t, [c]]) => stColor.push(t, c)); stColor.push('#9ca3af')
  const stRadiusMatch = ['match', ['get', 'st']]
  Object.entries(STATION).forEach(([t, [, r]]) => stRadiusMatch.push(t, r)); stRadiusMatch.push(2.2)
  const stRadius = ['interpolate', ['linear'], ['zoom'], 11, ['*', 0.7, stRadiusMatch], 15, ['*', 1.1, stRadiusMatch], 18, ['*', 1.7, stRadiusMatch]]
  // Knelpunt-modus: LS-trafo's kleuren naar belasting (piek/capaciteit, geschat); andere station-types
  // houden hun type-kleur. Onbekende belasting = grijs (verzin geen '0 = laag belast').
  const KNEL_COLORS = { onbekend: '#6b7280', laag: '#22c55e', matig: '#eab308', hoog: '#f59e0b', over: '#dc2626' }
  const knelColor = ['case',
    ['!=', ['get', 'st'], 'Netstation'], stColor,
    ['==', ['get', 'ratio'], null], KNEL_COLORS.onbekend,
    ['>=', ['get', 'ratio'], 1.0], KNEL_COLORS.over,
    ['>=', ['get', 'ratio'], 0.8], KNEL_COLORS.hoog,
    ['>=', ['get', 'ratio'], 0.6], KNEL_COLORS.matig,
    KNEL_COLORS.laag]
  // Model-trafoknopen (engine /geo): type-kleur normaal; in knelpunt-modus de engine-BEREKENDE belasting
  // (ratio uit de gridNodes-scalars), zelfde vier drempels als de netkaart-laag. Zonder ratio: type-kleur.
  const gnTypeColor = () => ['match', ['get', 'type'], 'HVMV', tok('--lux-accent-strong', '#00575b'), tok('--lux-accent-fill', '#007e84')]
  const gnKnelColor = () => ['case',
    ['==', ['get', 'ratio'], null], gnTypeColor(),
    ['>=', ['get', 'ratio'], 1.0], KNEL_COLORS.over,
    ['>=', ['get', 'ratio'], 0.8], KNEL_COLORS.hoog,
    ['>=', ['get', 'ratio'], 0.6], KNEL_COLORS.matig,
    KNEL_COLORS.laag]

  // Overlay-lagen van onder naar boven; de ondergrond wordt ONDER de eerste hiervan ingevoegd (net als flex-lab:
  // alleen de 'base'-raster verwisselen, nooit map.setStyle — dat zou alle GeoJSON-lagen wissen).
  const OVERLAY_ORDER = ['houses-fill', 'houses-ovl-hatch', 'houses-line', 'houses-sel', 'houses-ext', 'conns-fallback', 'sel-gc', 'grid-nodes']
  const firstOverlayId = () => OVERLAY_ORDER.find((id) => map.getLayer(id))

  // Minimale inline-stijl: een egale LUX-achtergrond zodat 'load' METEEN valt (los van netwerk); de raster-
  // ondergrond en de lagen komen erna async erbovenop.
  function baseStyle() {
    return { version: 8, sources: {}, layers: [{ id: 'bg', type: 'background', paint: { 'background-color': base(basemap).bg } }] }
  }

  function applyBase(b) {
    if (!map) return
    const s = base(b)
    if (map.getLayer('base')) map.removeLayer('base')
    if (map.getSource('base')) map.removeSource('base')
    map.addSource('base', { type: 'raster', tiles: s.tiles, tileSize: 256, attribution: s.attr })
    map.addLayer({ id: 'base', type: 'raster', source: 'base', paint: { 'raster-opacity': s.dim } }, firstOverlayId())
    if (map.getLayer('bg')) map.setPaintProperty('bg', 'background-color', s.bg)
  }

  // ── GeoJSON-bronnen: trafo-knopen (punten) + huis-voetafdrukken + vangnet-stippen (huizen zonder pand) ──
  // ratio = engine-BEREKENDE belasting (grootste piek / capaciteit) uit de bulk-/results-gridNodes-scalars
  // (L4.4); null zonder capaciteit of doorrekening — de knelpunt-modus kleurt er de modelknopen mee.
  function nodeFC(g) {
    const nodeRanks = overlayPaint?.nodeRanks ?? null
    return {
      type: 'FeatureCollection',
      features: (g?.gridNodes ?? []).map((n) => {
        const props = { id: n.id, type: n.type ?? '', ratio: nodeLoads?.[n.id] ?? null }
        const rank = nodeRanks?.[n.id]
        if (rank) props.ovl = rank
        return { type: 'Feature', geometry: { type: 'Point', coordinates: [n.lon, n.lat] }, properties: props }
      }),
    }
  }
  // Aansluitingen die GEEN voetafdruk kregen (synthetisch id, of pand niet gevonden) blijven een stip.
  // Ze krijgen dezelfde kaartlaag-rang als de panden — anders zou een kaartlaag ze stilzwijgend weglaten,
  // en juist daar zit in dit gebied de PV (de opwek hangt aan aansluitingen zonder BAG-pand).
  function fallbackFC(g, b) {
    const covered = new Set()
    for (const f of b?.features ?? []) {
      let ids = f.properties?.conn_ids
      if (typeof ids === 'string') { try { ids = JSON.parse(ids) } catch { ids = [] } }
      for (const id of ids ?? []) covered.add(id)
    }
    const connRanks = overlayActive() ? (overlayPaint.connRanks ?? {}) : {}
    return {
      type: 'FeatureCollection',
      features: (g?.connections ?? []).filter((c) => !covered.has(c.id)).map((c) => {
        const props = { id: c.id }
        const rank = connRanks[c.id]
        if (rank) props.ovl = rank
        return { type: 'Feature', geometry: { type: 'Point', coordinates: [c.lon, c.lat] }, properties: props }
      }),
    }
  }
  const netFC = (n) => n && n.type === 'FeatureCollection' ? n : { type: 'FeatureCollection', features: [] }

  // ── Kaartlagen van de remake (OL_MapOverlayTypes, G4-②) ────────────────────────────────────────────────
  // App levert `overlayPaint` = { id, ranks:{pandid->rang}, colors:{rang->kleur}, widths:{rang->lijndikte},
  // nodeRanks?:{nodeId->rang} }. De rang is 1..n uit lib/overlays.ts; ontbrekende rang = 'onbekend' (nooit
  // stilzwijgend rang 1). Elke rang draagt DRIE cues: kleur, een arceerpatroon en de omtrekdikte — de
  // kleurenblind-regel uit DESIGN.md (betekenis nooit alleen via kleur).
  const HATCH_KINDS = ['solid', 'vertical', 'horizontal', 'diagonal', 'cross']
  const hatchOf = (rank) => HATCH_KINDS[(rank - 1) % HATCH_KINDS.length]
  const overlayActive = () => !!overlayPaint && overlayPaint.id && overlayPaint.id !== 'DEFAULT'

  // Voegt de rang + het patroon als feature-property toe; MapLibre kan feature-state niet in layout-props
  // gebruiken, dus de eigenschap gaat mee in de data (162 resp. 658 features — verwaarloosbaar).
  function buildingsFC(b) {
    const fc = b && b.type === 'FeatureCollection' ? b : { type: 'FeatureCollection', features: [] }
    if (!overlayActive()) return fc
    const ranks = overlayPaint.ranks ?? {}
    return {
      type: 'FeatureCollection',
      features: fc.features.map((f) => {
        const rank = ranks[f.properties?.pandid]
        if (!rank) return f
        return { ...f, properties: { ...f.properties, ovl: rank, hatch: hatchOf(rank) } }
      }),
    }
  }

  // Arceer-tegels (8x8) als kaart-afbeeldingen; MapLibre herhaalt ze zelf over het vlak.
  // NB: addImage accepteert GEEN canvas-element (dat gooit "mismatched image size") — het moet ImageData zijn.
  function hatchImage(kind) {
    const s = 8
    const c = document.createElement('canvas')
    c.width = s; c.height = s
    const g = c.getContext('2d')
    g.clearRect(0, 0, s, s)
    g.strokeStyle = 'rgba(12,16,22,0.62)'
    g.lineWidth = 1.4
    g.beginPath()
    if (kind === 'vertical') { g.moveTo(2, -1); g.lineTo(2, s + 1); g.moveTo(6, -1); g.lineTo(6, s + 1) }
    else if (kind === 'horizontal') { g.moveTo(-1, 2); g.lineTo(s + 1, 2); g.moveTo(-1, 6); g.lineTo(s + 1, 6) }
    else if (kind === 'diagonal') { g.moveTo(-2, s + 2); g.lineTo(s + 2, -2); g.moveTo(-2, 2); g.lineTo(2, -2); g.moveTo(s - 2, s + 2); g.lineTo(s + 2, s - 2) }
    else if (kind === 'cross') { g.moveTo(2, -1); g.lineTo(2, s + 1); g.moveTo(6, -1); g.lineTo(6, s + 1); g.moveTo(-1, 2); g.lineTo(s + 1, 2); g.moveTo(-1, 6); g.lineTo(s + 1, 6) }
    g.stroke()
    return g.getImageData(0, 0, s, s)
  }
  function addHatchImages() {
    for (const kind of HATCH_KINDS) {
      const id = `lux-hatch-${kind}`
      if (kind === 'solid' || map.hasImage(id)) continue
      try { map.addImage(id, hatchImage(kind), { pixelRatio: 1 }) } catch (e) { console.warn('hatch image failed', kind, e) }
    }
  }
  // ['match', ['get','ovl'], 1, kleur1, ...] met een expliciete 'onbekend'-kleur als fallback.
  const OVERLAY_UNKNOWN = '#6b7280'
  function ovlMatch(table, fallback) {
    const expr = ['match', ['get', 'ovl']]
    for (const [rank, val] of Object.entries(table ?? {})) expr.push(Number(rank), val)
    if (expr.length === 2) return fallback // geen rangen -> geen data-gestuurde expressie
    expr.push(fallback)
    return expr
  }
  function applyOverlay() {
    if (!map || !loaded) return
    // Debug-handle naast window.__zeroMap: G5 kan de kaartlaag-staat zo uitlezen zonder screenshot
    // (WebGL-screenshots bevriezen — DOM/queryRenderedFeatures is de betrouwbare route).
    if (typeof window !== 'undefined') window.__zeroOverlay = overlayPaint
    const on = overlayActive()
    const colors = on ? overlayPaint.colors : null
    const widths = on ? overlayPaint.widths : null
    if (map.getLayer('houses-fill')) {
      map.setPaintProperty('houses-fill', 'fill-color', on ? ovlMatch(colors, OVERLAY_UNKNOWN) : tok('--lux-accent-fill', '#007e84'))
      map.setPaintProperty('houses-fill', 'fill-opacity', on
        ? ['interpolate', ['linear'], ['zoom'], 13, 0.5, 16, 0.62, 19, 0.68]
        : ['interpolate', ['linear'], ['zoom'], 13, 0.45, 16, 0.62, 19, 0.7])
    }
    if (map.getLayer('houses-line')) {
      map.setPaintProperty('houses-line', 'line-color', on ? ovlMatch(colors, OVERLAY_UNKNOWN) : tok('--lux-accent-strong', '#6cc5c9'))
      map.setPaintProperty('houses-line', 'line-width', on ? ovlMatch(widths, 0.6) : 0.6)
      map.setPaintProperty('houses-line', 'line-opacity', on ? 0.95 : 0.8)
    }
    if (map.getLayer('houses-ext')) {
      map.setPaintProperty('houses-ext', 'fill-extrusion-color', on ? ovlMatch(colors, OVERLAY_UNKNOWN) : tok('--lux-accent-fill', '#007e84'))
    }
    const is3d = viewDim === '3d' || viewDim === '3dplus'
    if (map.getLayer('houses-ovl-hatch')) {
      map.setLayoutProperty('houses-ovl-hatch', 'visibility', on && !is3d ? 'visible' : 'none')
    }
    // Trafoknopen kleuren mee bij CONGESTION / GRID_NEIGHBOURS (het origineel kleurt gridnodes daar ook).
    if (map.getLayer('grid-nodes')) {
      const nodeOn = on && overlayPaint.nodeRanks && Object.keys(overlayPaint.nodeRanks).length > 0
      map.setPaintProperty('grid-nodes', 'circle-color',
        nodeOn ? ovlMatch(colors, OVERLAY_UNKNOWN) : (knelpunt ? gnKnelColor() : gnTypeColor()))
    }
    // Aansluitingen zonder voetafdruk: kleur mee, en groeien met de rang (tweede, niet-kleur-cue).
    if (map.getLayer('conns-fallback')) {
      map.setPaintProperty('conns-fallback', 'circle-color', on ? ovlMatch(colors, tok('--lux-text-muted', '#8a8a8a')) : tok('--lux-text-muted', '#8a8a8a'))
      map.setPaintProperty('conns-fallback', 'circle-radius', on
        ? ['interpolate', ['linear'], ['zoom'], 12, ['*', 1.4, ovlMatch(widths, 1)], 16, ['*', 2.4, ovlMatch(widths, 1)]]
        : ['interpolate', ['linear'], ['zoom'], 12, 1.5, 16, 3.5])
      map.setPaintProperty('conns-fallback', 'circle-opacity', on ? 0.9 : 0.65)
    }
    map.getSource('houses')?.setData(buildingsFC(buildings))
    map.getSource('conns-fallback')?.setData(fallbackFC(geo, buildings))
    map.getSource('grid-nodes')?.setData(nodeFC(geo))
  }

  // ── Selectie op de kaart (de remake tint het aangeklikte pand + de mede-gevoede panden) ────────────────
  // selection = { pandid, gcIds:[...], activeGcId }. Het pand krijgt een dikke accent-omtrek (dus niet enkel
  // een kleurverschil), de aansluitingen van het pand een ring, en de ACTIEVE aansluiting een dikkere ring.
  function selGcFC() {
    const ids = new Set(selection?.gcIds ?? [])
    if (!ids.size) return { type: 'FeatureCollection', features: [] }
    const active = selection?.activeGcId ?? null
    return {
      type: 'FeatureCollection',
      features: (geo?.connections ?? []).filter((c) => ids.has(c.id)).map((c) => ({
        type: 'Feature', geometry: { type: 'Point', coordinates: [c.lon, c.lat] },
        properties: { id: c.id, active: c.id === active ? 1 : 0 },
      })),
    }
  }
  function applySelection() {
    if (!map || !loaded) return
    // G4-③: een FILTER-selectie omvat MEERDERE panden, dus de omtrek-laag krijgt een lijst i.p.v. één id.
    // `pandid` blijft werken (G4-②'s pandklik) en telt gewoon als lijst van één.
    const pands = selection?.pandids?.length
      ? selection.pandids.map(String)
      : (selection?.pandid ? [String(selection.pandid)] : [])
    if (map.getLayer('houses-sel')) {
      map.setFilter('houses-sel', ['in', ['get', 'pandid'], ['literal', pands]])
      map.setPaintProperty('houses-sel', 'line-color', tok('--lux-accent-strong', '#6cc5c9'))
    }
    map.getSource('sel-gc')?.setData(selGcFC())
  }

  // ── Net-lagen (elektriciteitsnet): lijnen per spanningsklasse (kleur+dikte+dash) + stations per type.
  //    Dash kan MapLibre niet data-gestuurd -> aparte lijnlagen per spanning-tier (LV/MS solid, HV/EHV dash). ──
  const NET_LAYERS = ['net-line-solid', 'net-line-hv', 'net-line-ehv', 'net-line-attach', 'net-stations']
  function addNetLayers() {
    if (!net || map.getSource('net')) return
    map.addSource('net', { type: 'geojson', data: netFC(net) })
    const notAttach = ['!=', ['get', 'kind'], 'attach']
    // LV/MS (< 50 kV): doorgetrokken; kleur+dikte coderen de spanning.
    map.addLayer({
      id: 'net-line-solid', type: 'line', source: 'net',
      filter: ['all', notAttach, ['<', ['get', 'vc'], 50000]],
      layout: { 'line-cap': 'round', 'line-join': 'round', visibility: showNet ? 'visible' : 'none' },
      paint: { 'line-color': vcColor, 'line-width': vcWidth, 'line-opacity': 0.9 },
    })
    // HV (50–150 kV): dikke streepjeslijn.
    map.addLayer({
      id: 'net-line-hv', type: 'line', source: 'net',
      filter: ['all', notAttach, ['>=', ['get', 'vc'], 50000], ['<', ['get', 'vc'], 220000]],
      layout: { 'line-cap': 'butt', 'line-join': 'round', visibility: showNet ? 'visible' : 'none' },
      paint: { 'line-color': vcColor, 'line-width': vcWidth, 'line-opacity': 0.95, 'line-dasharray': [2.2, 1.4] },
    })
    // EHV (≥ 220 kV): dikste, lange streepjes.
    map.addLayer({
      id: 'net-line-ehv', type: 'line', source: 'net',
      filter: ['all', notAttach, ['>=', ['get', 'vc'], 220000]],
      layout: { 'line-cap': 'butt', 'line-join': 'round', visibility: showNet ? 'visible' : 'none' },
      paint: { 'line-color': vcColor, 'line-width': vcWidth, 'line-opacity': 0.95, 'line-dasharray': [1.6, 1.0] },
    })
    // Attach-bruggen (geschat): dunne gestippelde grijze verbinding waar de reconstructie een gat overbrugt.
    map.addLayer({
      id: 'net-line-attach', type: 'line', source: 'net',
      filter: ['==', ['get', 'kind'], 'attach'],
      layout: { 'line-cap': 'round', 'line-join': 'round', visibility: showNet ? 'visible' : 'none' },
      paint: { 'line-color': '#9a9a94', 'line-width': 1.2, 'line-opacity': 0.7, 'line-dasharray': [1, 2] },
    })
    // Stations: kleur + straal per type (HV/onderstation groot, MS/LS-trafo klein).
    map.addLayer({
      id: 'net-stations', type: 'circle', source: 'net',
      filter: ['==', ['get', 'kind'], 'station'],
      layout: { visibility: showNet ? 'visible' : 'none' },
      paint: {
        'circle-radius': stRadius, 'circle-color': stColor,
        'circle-stroke-width': 1, 'circle-stroke-color': 'rgba(6,10,15,0.85)', 'circle-opacity': 0.95,
      },
    })
    applyKnelpunt()
    wireNetInteractions()
  }
  function refreshNet() { map.getSource('net')?.setData(netFC(net)) }
  function applyKnelpunt() {
    if (!map) return
    if (map.getLayer('net-stations')) {
      map.setPaintProperty('net-stations', 'circle-color', knelpunt ? knelColor : stColor)
      // Knelpunt-modus: iets grotere trafo-rondjes + rand, zodat de belasting-kleur opvalt.
      map.setPaintProperty('net-stations', 'circle-stroke-width', knelpunt ? 1.4 : 1)
    }
    // Ook de model-trafoknopen kleuren mee (engine-berekende ratio uit de gridNodes-scalars) — tenzij een
    // kaartlaag de knopen al kleurt (CONGESTION / GRID_NEIGHBOURS); die wint, anders vechten twee schalen.
    const nodeOverlay = overlayActive() && overlayPaint?.nodeRanks && Object.keys(overlayPaint.nodeRanks).length > 0
    if (map.getLayer('grid-nodes') && !nodeOverlay) map.setPaintProperty('grid-nodes', 'circle-color', knelpunt ? gnKnelColor() : gnTypeColor())
  }
  function applyNetVisibility() {
    if (!map) return
    for (const id of NET_LAYERS) {
      if (map.getLayer(id)) map.setLayoutProperty(id, 'visibility', showNet ? 'visible' : 'none')
    }
  }
  // Klik op een trafo -> toon zijn belasting-detail (knelpunt). GEEN verzorgingsgebied-bepaling hier:
  // die is een data/engine-ding (optelsom van pand→trafo-koppelingen), niet iets dat de UI zelf verzint.
  let selected = $state(null)
  function selectStation(props) {
    selected = { st: props.st, name: props.name, kva: props.kva, afn: props.afn, ter: props.ter, ratio: props.ratio }
  }
  function clearSelection() { selected = null; clearHighlight() }

  // ── Transportschaarste (NBNL-capaciteitskaart): voedingsgebied-choropleet, afname (LDN) of opwek (ODN). ──
  const congestieFC = (c) => c && c.type === 'FeatureCollection' ? c : { type: 'FeatureCollection', features: [] }
  const CONG_COLORS = { '3': '#dc2626', '2': '#f97316', '1': '#eab308', '0': '#22c55e' } // rood/oranje/geel/groen; -1 = onbekend
  const congColor = (mode) => ['match', ['get', mode], 3, CONG_COLORS['3'], 2, CONG_COLORS['2'], 1, CONG_COLORS['1'], 0, CONG_COLORS['0'], '#9ca3af']
  const congOpacity = (mode) => ['case', ['<', ['get', mode], 0], 0.1, 0.34] // onbekend nauwelijks zichtbaar
  function addCongestieLayers() {
    if (!congestie || map.getSource('congestie')) return
    map.addSource('congestie', { type: 'geojson', data: congestieFC(congestie) })
    // onderop (net boven de ondergrond, onder de panden/net) zodat lijnen/stations leesbaar blijven.
    const before = ['houses-fill', 'conns-fallback', 'grid-nodes'].find((id) => map.getLayer(id))
    map.addLayer({
      id: 'congestie-fill', type: 'fill', source: 'congestie',
      layout: { visibility: showCongestie ? 'visible' : 'none' },
      paint: { 'fill-color': congColor(congMode), 'fill-opacity': congOpacity(congMode) },
    }, before)
    map.addLayer({
      id: 'congestie-line', type: 'line', source: 'congestie',
      layout: { visibility: showCongestie ? 'visible' : 'none' },
      paint: { 'line-color': congColor(congMode), 'line-width': 1, 'line-opacity': 0.7 },
    }, before)
    map.on('mouseenter', 'congestie-fill', () => { map.getCanvas().style.cursor = 'pointer' })
    map.on('mouseleave', 'congestie-fill', () => { map.getCanvas().style.cursor = '' })
    map.on('click', 'congestie-fill', (e) => {
      const p = e.features?.[0]?.properties; if (!p) return
      e.originalEvent._netHit = true
      selected = { congestie: p }
    })
  }
  function refreshCongestie() { map.getSource('congestie')?.setData(congestieFC(congestie)) }
  function applyCongestie() {
    for (const id of ['congestie-fill', 'congestie-line']) {
      if (!map.getLayer(id)) continue
      map.setLayoutProperty(id, 'visibility', showCongestie ? 'visible' : 'none')
    }
    if (map.getLayer('congestie-fill')) {
      map.setPaintProperty('congestie-fill', 'fill-color', congColor(congMode))
      map.setPaintProperty('congestie-fill', 'fill-opacity', congOpacity(congMode))
      map.setPaintProperty('congestie-line', 'line-color', congColor(congMode))
    }
  }

  // ── Storingen (Liander iStoringen, PC4, rollend 12 mnd): choropleet naar storingsaantal. ──
  const storingenFC = (s) => s && s.type === 'FeatureCollection' ? s : { type: 'FeatureCollection', features: [] }
  const storColor = ['step', ['get', 'n12'], 'rgba(0,0,0,0)', 1, '#fde68a', 5, '#fb923c', 10, '#dc2626']
  const storOpacity = ['case', ['<', ['get', 'n12'], 1], 0.0, 0.5]
  function addStoringenLayers() {
    if (!storingen || map.getSource('storingen')) return
    map.addSource('storingen', { type: 'geojson', data: storingenFC(storingen) })
    const before = ['houses-fill', 'conns-fallback', 'grid-nodes'].find((id) => map.getLayer(id))
    map.addLayer({
      id: 'storingen-fill', type: 'fill', source: 'storingen',
      layout: { visibility: showStoringen ? 'visible' : 'none' },
      paint: { 'fill-color': storColor, 'fill-opacity': storOpacity },
    }, before)
    map.addLayer({
      id: 'storingen-line', type: 'line', source: 'storingen',
      layout: { visibility: showStoringen ? 'visible' : 'none' },
      paint: { 'line-color': '#dc2626', 'line-width': 0.8, 'line-opacity': ['case', ['<', ['get', 'n12'], 1], 0.15, 0.6] },
    }, before)
    map.on('mouseenter', 'storingen-fill', () => { map.getCanvas().style.cursor = 'pointer' })
    map.on('mouseleave', 'storingen-fill', () => { map.getCanvas().style.cursor = '' })
    map.on('click', 'storingen-fill', (e) => {
      const p = e.features?.[0]?.properties; if (!p) return
      e.originalEvent._netHit = true
      selected = { storing: p }
    })
  }
  function refreshStoringen() { map.getSource('storingen')?.setData(storingenFC(storingen)) }
  function applyStoringenVisibility() {
    for (const id of ['storingen-fill', 'storingen-line'])
      if (map.getLayer(id)) map.setLayoutProperty(id, 'visibility', showStoringen ? 'visible' : 'none')
  }

  // ── Verzorgingsgebieden (build_area_feeders.py): LV/MS/HV-fills bottom-up uit de pand→trafo-koppeling.
  //    De vorm komt UIT de data (flex-lab); de kaart RENDERT alleen — geen berekening hier. Eén niveau
  //    tegelijk (feederLevel); klik licht de geneste keten LV→MS→HV op via de node_id/parent_*-ids. ──
  const feedersFC = (f) => f && f.type === 'FeatureCollection' ? f : { type: 'FeatureCollection', features: [] }
  const FEEDER_COLORS = { LV: '#0ea5e9', MS: '#8b5cf6', HV: '#ec4899' } // sky / violet / roze
  const feederColor = (lvl) => FEEDER_COLORS[lvl] || '#0ea5e9'
  const FEEDER_LAYERS = ['feeders-fill', 'feeders-line', 'feeders-line-est', 'feeders-hl']
  const lvlFilter = (lvl) => ['==', ['get', 'level'], lvl]
  function addFeederLayers() {
    if (!feeders || map.getSource('feeders')) return
    map.addSource('feeders', { type: 'geojson', data: feedersFC(feeders) })
    // onder de panden/net (net boven congestie/storingen) zodat gebouwen en netlijnen leesbaar blijven.
    const before = ['houses-fill', 'conns-fallback', 'grid-nodes'].find((id) => map.getLayer(id))
    const vis = showFeeders ? 'visible' : 'none'
    map.addLayer({
      id: 'feeders-fill', type: 'fill', source: 'feeders',
      filter: lvlFilter(feederLevel), layout: { visibility: vis },
      paint: { 'fill-color': feederColor(feederLevel), 'fill-opacity': 0.22 },
    }, before)
    // zekere hiërarchie = doorgetrokken rand; geschat (attach-brug) = gestreept (eerlijk geflagd).
    map.addLayer({
      id: 'feeders-line', type: 'line', source: 'feeders',
      filter: ['all', lvlFilter(feederLevel), ['==', ['get', 'zeker'], true]], layout: { visibility: vis },
      paint: { 'line-color': feederColor(feederLevel), 'line-width': 1.4, 'line-opacity': 0.85 },
    }, before)
    map.addLayer({
      id: 'feeders-line-est', type: 'line', source: 'feeders',
      filter: ['all', lvlFilter(feederLevel), ['!=', ['get', 'zeker'], true]], layout: { visibility: vis },
      paint: { 'line-color': feederColor(feederLevel), 'line-width': 1.2, 'line-opacity': 0.7, 'line-dasharray': [2, 1.5] },
    }, before)
    // highlight-keten (op klik): bovenop de fills, geen niveau-filter (toont LV+MS+HV samen).
    map.addLayer({
      id: 'feeders-hl', type: 'line', source: 'feeders',
      filter: ['in', ['get', 'node_id'], ['literal', []]], layout: { visibility: vis },
      paint: { 'line-color': '#f8fafc', 'line-width': 2.6, 'line-opacity': 0.95 },
    }, before)
    map.on('mouseenter', 'feeders-fill', () => { map.getCanvas().style.cursor = 'pointer' })
    map.on('mouseleave', 'feeders-fill', () => { map.getCanvas().style.cursor = '' })
    map.on('click', 'feeders-fill', (e) => {
      const p = e.features?.[0]?.properties; if (!p) return
      e.originalEvent._netHit = true
      selected = { feeder: p }
      highlightChain(p)
    })
  }
  function refreshFeeders() { map.getSource('feeders')?.setData(feedersFC(feeders)) }
  function highlightChain(p) {
    if (!map?.getLayer('feeders-hl')) return
    // de keten-knopen: LV -> zijn parent_MS + parent_HV; MS -> zijn parent_HV; HV -> zichzelf.
    const ids = p.level === 'LV' ? [p.node_id, p.parent_MS, p.parent_HV]
      : p.level === 'MS' ? [p.node_id, p.parent_HV] : [p.node_id]
    map.setFilter('feeders-hl', ['in', ['get', 'node_id'], ['literal', ids.filter(Boolean).map(String)]])
  }
  function clearHighlight() { if (map?.getLayer('feeders-hl')) map.setFilter('feeders-hl', ['in', ['get', 'node_id'], ['literal', []]]) }
  function applyFeeders() {
    const vis = showFeeders ? 'visible' : 'none'
    for (const id of FEEDER_LAYERS) if (map.getLayer(id)) map.setLayoutProperty(id, 'visibility', vis)
    if (!map.getLayer('feeders-fill')) return
    const c = feederColor(feederLevel)
    map.setFilter('feeders-fill', lvlFilter(feederLevel)); map.setPaintProperty('feeders-fill', 'fill-color', c)
    map.setFilter('feeders-line', ['all', lvlFilter(feederLevel), ['==', ['get', 'zeker'], true]]); map.setPaintProperty('feeders-line', 'line-color', c)
    map.setFilter('feeders-line-est', ['all', lvlFilter(feederLevel), ['!=', ['get', 'zeker'], true]]); map.setPaintProperty('feeders-line-est', 'line-color', c)
  }

  // ── Publieke laadpalen (Open Charge Map): puntlaag, straal ~ aantal laadpunten. ──
  const chargersFC = (c) => c && c.type === 'FeatureCollection' ? c : { type: 'FeatureCollection', features: [] }
  function addChargerLayers() {
    if (!chargers || map.getSource('chargers')) return
    map.addSource('chargers', { type: 'geojson', data: chargersFC(chargers) })
    map.addLayer({
      id: 'chargers', type: 'circle', source: 'chargers',
      layout: { visibility: showChargers ? 'visible' : 'none' },
      paint: {
        'circle-radius': ['interpolate', ['linear'], ['zoom'],
          11, ['min', 7, ['+', 3, ['*', 0.4, ['coalesce', ['get', 'points'], 1]]]],
          16, ['min', 12, ['+', 5, ['*', 0.7, ['coalesce', ['get', 'points'], 1]]]]],
        'circle-color': '#a855f7', 'circle-opacity': 0.85,
        'circle-stroke-width': 1.5, 'circle-stroke-color': '#ffffff',
      },
    })
    map.on('mouseenter', 'chargers', () => { map.getCanvas().style.cursor = 'pointer' })
    map.on('mouseleave', 'chargers', () => { map.getCanvas().style.cursor = '' })
    map.on('click', 'chargers', (e) => {
      const p = e.features?.[0]?.properties; if (!p) return
      e.originalEvent._netHit = true
      selected = { charger: { title: p.title, town: p.town, kw: p.kw, totkw: p.totkw, points: p.points } }
    })
  }
  function refreshChargers() { map.getSource('chargers')?.setData(chargersFC(chargers)) }
  function applyChargerVisibility() {
    if (map.getLayer('chargers')) map.setLayoutProperty('chargers', 'visibility', showChargers ? 'visible' : 'none')
  }

  function wireNetInteractions() {
    // Cursor wordt een handje boven een station; klik toont het belasting-detail van die trafo.
    const pointer = () => { map.getCanvas().style.cursor = 'pointer' }
    const clear = () => { map.getCanvas().style.cursor = '' }
    map.on('mouseenter', 'net-stations', pointer)
    map.on('mouseleave', 'net-stations', clear)
    map.on('click', 'net-stations', (e) => {
      const f = e.features?.[0]; if (!f) return
      e.originalEvent._netHit = true // markeer: achtergrond-klik hieronder niet laten wissen
      selectStation(f.properties)
    })
    // Klik op de lege kaart (niet op een feature) wist de lees-uit — het equivalent van de fallback
    // f_selectEnergyModel() aan het eind van f_selectGISRegion: geen object geraakt => terug naar het gebied.
    map.on('click', (e) => { if (!e.originalEvent._netHit) { clearSelection(); onbackground?.() } })
  }

  function fitTo(g) {
    const pts = [...(g?.gridNodes ?? []), ...(g?.connections ?? [])]
    if (!pts.length) return
    const bnds = new maplibregl.LngLatBounds()
    for (const p of pts) bnds.extend([p.lon, p.lat])
    map.fitBounds(bnds, { padding: 80, duration: 0, maxZoom: 17 })
  }

  const connIdsOf = (props) => {
    let ids = props?.conn_ids
    if (typeof ids === 'string') { try { ids = JSON.parse(ids) } catch { ids = [] } }
    return ids ?? []
  }
  const firstConnId = (props) => connIdsOf(props)[0] ?? null

  function addLayersOnce() {
    if (map.getSource('houses')) return
    map.addSource('houses', { type: 'geojson', data: buildingsFC(buildings), promoteId: 'pandid' })
    map.addSource('conns-fallback', { type: 'geojson', data: fallbackFC(geo, buildings) })
    map.addSource('grid-nodes', { type: 'geojson', data: nodeFC(geo) })

    // 2D-voetafdruk (fill) — de standaard-weergave; teal accent zoals de flex-lab-referentie.
    map.addLayer({
      id: 'houses-fill', type: 'fill', source: 'houses',
      paint: {
        'fill-color': tok('--lux-accent-fill', '#007e84'),
        'fill-opacity': ['interpolate', ['linear'], ['zoom'], 13, 0.45, 16, 0.62, 19, 0.7],
      },
    })
    // Arceerlaag boven de vulling: het patroon (niet de kleur) codeert de klasse mee — kleurenblind-regel.
    addHatchImages()
    map.addLayer({
      id: 'houses-ovl-hatch', type: 'fill', source: 'houses',
      filter: ['all', ['has', 'hatch'], ['!=', ['get', 'hatch'], 'solid']],
      layout: { visibility: 'none' },
      paint: {
        'fill-pattern': ['match', ['get', 'hatch'],
          'vertical', 'lux-hatch-vertical', 'horizontal', 'lux-hatch-horizontal',
          'diagonal', 'lux-hatch-diagonal', 'cross', 'lux-hatch-cross', 'lux-hatch-vertical'],
        'fill-opacity': ['interpolate', ['linear'], ['zoom'], 13, 0.55, 17, 0.85],
      },
    })
    map.addLayer({
      id: 'houses-line', type: 'line', source: 'houses',
      paint: { 'line-color': tok('--lux-accent-strong', '#6cc5c9'), 'line-width': 0.6, 'line-opacity': 0.8 },
    })
    // Selectie-omtrek van het aangeklikte pand (dik + accent; vorm-cue, niet alleen kleur).
    map.addLayer({
      id: 'houses-sel', type: 'line', source: 'houses',
      filter: ['in', ['get', 'pandid'], ['literal', []]],
      paint: { 'line-color': tok('--lux-accent-strong', '#6cc5c9'), 'line-width': 3, 'line-opacity': 1 },
    })
    // 3D-extrusie op 3DBAG-hoogte (verborgen tot 3D/3D+). filter ['has','h'] = alleen panden met hoogte.
    map.addLayer({
      id: 'houses-ext', type: 'fill-extrusion', source: 'houses', filter: ['has', 'h'],
      layout: { visibility: 'none' },
      paint: {
        'fill-extrusion-color': tok('--lux-accent-fill', '#007e84'),
        'fill-extrusion-height': ['get', 'h'], 'fill-extrusion-base': 0, 'fill-extrusion-opacity': 0.9,
      },
    })
    // Vangnet-stippen voor aansluitingen zonder voetafdruk.
    map.addLayer({
      id: 'conns-fallback', type: 'circle', source: 'conns-fallback',
      paint: {
        'circle-radius': ['interpolate', ['linear'], ['zoom'], 12, 1.5, 16, 3.5],
        'circle-color': tok('--lux-text-muted', '#8a8a8a'), 'circle-opacity': 0.65,
      },
    })
    // Aansluitingen van het GESELECTEERDE pand: ring per adres, dikkere ring voor het actieve adres.
    map.addSource('sel-gc', { type: 'geojson', data: selGcFC() })
    map.addLayer({
      id: 'sel-gc', type: 'circle', source: 'sel-gc',
      paint: {
        'circle-radius': ['case', ['==', ['get', 'active'], 1], 8, 5],
        'circle-color': 'rgba(0,0,0,0)',
        'circle-stroke-width': ['case', ['==', ['get', 'active'], 1], 3, 1.6],
        'circle-stroke-color': tok('--lux-accent-strong', '#6cc5c9'),
      },
    })
    // Trafo's blijven punten (bovenop): HVMV groter/accent-strong, rest accent-fill (knelpunt-modus kleurt om).
    map.addLayer({
      id: 'grid-nodes', type: 'circle', source: 'grid-nodes',
      paint: {
        'circle-radius': ['match', ['get', 'type'], 'HVMV', 9, 6],
        'circle-color': knelpunt ? gnKnelColor() : gnTypeColor(),
        'circle-stroke-width': 2, 'circle-stroke-color': tok('--lux-surface', '#fff'),
      },
    })

    wireInteractions()
  }

  function wireInteractions() {
    // Géén hover-popup (die leidde af): mouse-over doet niets. Wél: de cursor wordt een handje boven alles
    // met data, en een klik opent de detailkaart van die aansluiting. (Auke, 2026-07-11)
    const pointer = () => { map.getCanvas().style.cursor = 'pointer' }
    const clear = () => { map.getCanvas().style.cursor = '' }
    // Pand-klik = het enige ingangspunt van de remake-klikketen (f_clickOnMap -> f_selectGISRegion ->
    // f_selectBuilding). Één aansluiting => direct selecteren; MEER dan één => de adres-keuze van §8.
    // De hit-test blijft van MapLibre; MapView beslist niets over de selectie zelf.
    const clickHouse = (e) => {
      const f = e.features?.[0]
      if (!f) return
      e.originalEvent._netHit = true
      const ids = connIdsOf(f.properties).map(String)
      const pandid = String(f.properties?.pandid ?? '')
      if (onbuilding) { onbuilding({ pandid, connIds: ids, lngLat: { lng: e.lngLat.lng, lat: e.lngLat.lat } }); return }
      const id = ids[0] ?? null
      if (id) onselect?.(id)
    }
    for (const lyr of ['houses-fill', 'houses-ext']) {
      map.on('mouseenter', lyr, pointer)
      map.on('mouseleave', lyr, clear)
      map.on('click', lyr, clickHouse)
    }
    map.on('mouseenter', 'conns-fallback', pointer)
    map.on('mouseleave', 'conns-fallback', clear)
    map.on('click', 'conns-fallback', (e) => { const f = e.features?.[0]; if (f) onselect?.(f.properties.id) })
    // Model-trafoknoop: klik opent het per-scope-detailpaneel (L5.4). Ná de pand-handlers geregistreerd,
    // zodat bij overlap (knoop óp een pand) de trafo wint; _netHit voorkomt dat de achtergrond-klik wist.
    map.on('mouseenter', 'grid-nodes', pointer)
    map.on('mouseleave', 'grid-nodes', clear)
    map.on('click', 'grid-nodes', (e) => {
      const f = e.features?.[0]; if (!f) return
      e.originalEvent._netHit = true
      onselectnode?.(f.properties.id)
    })
  }

  function refreshData() {
    map.getSource('houses')?.setData(buildingsFC(buildings))
    map.getSource('conns-fallback')?.setData(fallbackFC(geo, buildings))
    map.getSource('grid-nodes')?.setData(nodeFC(geo))
  }

  // ── Aanzicht: 2D (plat), 3D (extrusie + isometrische kanteling), 3D+ (echte LoD2.2-daken) ──
  let roofsOn = false
  async function setViewDim(dim) {
    if (!map || !loaded) return
    const is3d = dim === '3d' || dim === '3dplus'
    const wantRoofs = dim === '3dplus'

    // Daken (3D+): probeer te tonen. Lukt dat, dan blijft de extrusie in de stack maar onzichtbaar
    // (dekking 0) als hover-/klik-doel ónder de daken; faalt het (GLB/asset ontbreekt), val terug op
    // de zichtbare extrusie zodat 3D+ nooit een lege kaart is.
    if (wantRoofs) {
      roofsOn = await roofsShow(map, dataset, tok('--lux-accent-fill', '#007e84')).catch(() => false)
    } else if (roofsOn) {
      roofsHide(map); roofsOn = false
    }
    const roofsShown = wantRoofs && roofsOn

    if (map.getLayer('houses-fill')) map.setLayoutProperty('houses-fill', 'visibility', is3d ? 'none' : 'visible')
    if (map.getLayer('houses-line')) map.setLayoutProperty('houses-line', 'visibility', is3d ? 'none' : 'visible')
    // De arceerlaag hoort bij de 2D-vulling; in 3D draagt de extrusie de kaartlaagkleur.
    if (map.getLayer('houses-ovl-hatch')) map.setLayoutProperty('houses-ovl-hatch', 'visibility', !is3d && overlayActive() ? 'visible' : 'none')
    if (map.getLayer('houses-sel')) map.setLayoutProperty('houses-sel', 'visibility', is3d ? 'none' : 'visible')
    if (map.getLayer('houses-ext')) {
      map.setLayoutProperty('houses-ext', 'visibility', is3d ? 'visible' : 'none')
      map.setPaintProperty('houses-ext', 'fill-extrusion-opacity', roofsShown ? 0 : 0.9)
    }

    // Camera: alleen de PITCH wisselen (isometrisch bij 3D(+), plat bij 2D). Bearing/zoom/center blijven
    // staan zodat de oriëntatie behouden blijft bij het schakelen 2D <-> 3D <-> 3D+.
    map.easeTo({ pitch: is3d ? 60 : 0, duration: 600 })
  }

  function retokenize() {
    if (!map) return
    if (map.getLayer('conns-fallback')) map.setPaintProperty('conns-fallback', 'circle-color', tok('--lux-text-muted', '#8a8a8a'))
    if (map.getLayer('grid-nodes')) map.setPaintProperty('grid-nodes', 'circle-stroke-color', tok('--lux-surface', '#fff'))
    // De pand- en knoopkleuren zitten in applyOverlay: die kiest tussen de LUX-tokens (DEFAULT) en de
    // kaartlaag-schaal, zodat een thema-wissel een actieve kaartlaag niet overschrijft.
    applyOverlay()
    applySelection()
  }

  onMount(() => {
    map = new maplibregl.Map({
      container, style: baseStyle(),
      center: [4.705, 52.514], zoom: 13, maxPitch: 75,
      attributionControl: { compact: true },
    })
    if (typeof window !== 'undefined') window.__zeroMap = map // debug handle
    map.on('load', () => {
      loaded = true
      map.resize()
      addLayersOnce()      // overlays eerst...
      applyBase(basemap)   // ...dan de ondergrond eronder
      if (geo) { refreshData(); fitTo(geo) }
      if (congestie) addCongestieLayers()
      if (storingen) addStoringenLayers()
      if (feeders) addFeederLayers()
      if (net) addNetLayers()
      if (chargers) addChargerLayers()
      applyOverlay()
      applySelection()
      if (viewDim !== '2d') setViewDim(viewDim)
    })
    const ro = new ResizeObserver(() => map?.resize())
    ro.observe(container)
    setTimeout(() => map?.resize(), 300)
    // Volg de thema-toggle: de vector-kleuren her-tokeniseren (de ondergrond-swap doet App via de basemap-prop).
    const obs = new MutationObserver(() => retokenize())
    obs.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] })
    return () => { obs.disconnect(); ro.disconnect(); map?.remove() }
  })

  // Reageer op prop-wijzigingen (elk effect leest alleen zijn eigen state → geen kruis-triggers).
  $effect(() => { const b = basemap; if (map && loaded) applyBase(b) })
  $effect(() => { const d = viewDim; if (map && loaded) setViewDim(d) })
  $effect(() => {
    const g = geo, b = buildings // eslint-disable-line no-unused-vars
    if (!map || !loaded || !g) return
    refreshData()
    fitTo(g)
  })
  // Net-laag: bij binnenkomst de lagen aanmaken; daarna alleen de data verversen. Zichtbaarheid apart.
  $effect(() => {
    const n = net // eslint-disable-line no-unused-vars
    if (!map || !loaded || !n) return
    if (map.getSource('net')) refreshNet(); else addNetLayers()
  })
  $effect(() => {
    const c = chargers // eslint-disable-line no-unused-vars
    if (!map || !loaded || !c) return
    if (map.getSource('chargers')) refreshChargers(); else addChargerLayers()
  })
  $effect(() => { const s = showChargers; if (map && loaded) applyChargerVisibility() }) // eslint-disable-line no-unused-vars
  $effect(() => {
    const c = congestie // eslint-disable-line no-unused-vars
    if (!map || !loaded || !c) return
    if (map.getSource('congestie')) refreshCongestie(); else addCongestieLayers()
  })
  $effect(() => { const s = showCongestie, mo = congMode; if (map && loaded) applyCongestie() }) // eslint-disable-line no-unused-vars
  $effect(() => {
    const s = storingen // eslint-disable-line no-unused-vars
    if (!map || !loaded || !s) return
    if (map.getSource('storingen')) refreshStoringen(); else addStoringenLayers()
  })
  $effect(() => { const s = showStoringen; if (map && loaded) applyStoringenVisibility() }) // eslint-disable-line no-unused-vars
  $effect(() => {
    const f = feeders // eslint-disable-line no-unused-vars
    if (!map || !loaded || !f) return
    if (map.getSource('feeders')) refreshFeeders(); else addFeederLayers()
  })
  $effect(() => { const s = showFeeders, l = feederLevel; if (map && loaded) applyFeeders() }) // eslint-disable-line no-unused-vars
  $effect(() => { const s = showNet; if (map && loaded) applyNetVisibility() }) // eslint-disable-line no-unused-vars
  $effect(() => { const k = knelpunt; if (map && loaded) applyKnelpunt() }) // eslint-disable-line no-unused-vars
  // Belasting-ratio's verversen mee met elke doorrekening (nodeLoads is afgeleid van de /results-payload).
  $effect(() => { const l = nodeLoads; if (map && loaded && geo) map.getSource('grid-nodes')?.setData(nodeFC(geo)) }) // eslint-disable-line no-unused-vars
  // Kaartlaag-keuze (OL_MapOverlayTypes): kleur + patroon + omtrekdikte in één keer opnieuw zetten.
  $effect(() => { const o = overlayPaint; if (map && loaded) applyOverlay() }) // eslint-disable-line no-unused-vars
  // Selectie (pand + zijn aansluitingen + het actieve adres).
  $effect(() => { const s = selection, g = geo; if (map && loaded) applySelection() }) // eslint-disable-line no-unused-vars
</script>

<div class="map" bind:this={container}></div>

<!-- Lees-uit: verschijnt bij klik op een trafo (belasting), laadpaal, voedingsgebied (NBNL) of storing. Op alle schermen. -->
{#if selected}
  <div class="absolute left-1/2 top-16 z-10 w-[min(92vw,22rem)] -translate-x-1/2">
    <div class="lux-panel flex flex-col gap-1.5 px-3 py-2.5 text-xs">
      {#if selected.charger}
        <div class="flex items-start justify-between gap-2">
          <span class="font-heading font-semibold text-text">🔌 {selected.charger.title || 'Laadpaal'}</span>
          <button type="button" onclick={() => (selected = null)} aria-label="Sluiten" class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text">✕</button>
        </div>
        <span class="text-muted">{selected.charger.town || ''}{selected.charger.points ? ` · ${selected.charger.points} laadpunt${selected.charger.points > 1 ? 'en' : ''}` : ''}</span>
        {#if selected.charger.kw}<span class="text-muted">Tot {selected.charger.kw} kW per punt{selected.charger.totkw ? ` · ${selected.charger.totkw} kW opgesteld` : ''}</span>{/if}
      {:else if selected.congestie}
        {@const c = selected.congestie}
        {@const lbl = (s) => s >= 3 ? 'wachtrij/vol (rood)' : s === 2 ? 'vol (oranje)' : s === 1 ? 'beperkt (geel)' : s === 0 ? 'ruim (groen)' : 'onbekend'}
        {@const dot = (s) => s >= 3 ? '#dc2626' : s === 2 ? '#f97316' : s === 1 ? '#eab308' : s === 0 ? '#22c55e' : '#9ca3af'}
        <div class="flex items-start justify-between gap-2">
          <span class="font-heading font-semibold text-text">{c.naam || c.vg}</span>
          <button type="button" onclick={() => (selected = null)} aria-label="Sluiten" class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text">✕</button>
        </div>
        <span class="text-muted">Voedingsgebied · {c.rnb || '—'}{c.jaar ? ` · ${c.jaar}` : ''}</span>
        <span class="flex items-center gap-1.5 text-muted"><span class="lg-dot" style="width:9px;height:9px;background:{dot(c.afname)}"></span>Afname (verbruik): {lbl(c.afname)}{c.cap_af != null ? ` · ${Math.round(c.ben_af)}/${Math.round(c.cap_af)} MW${c.wacht_af ? `, wachtrij ${Math.round(c.wacht_af)} MW` : ''}` : ''}</span>
        <span class="flex items-center gap-1.5 text-muted"><span class="lg-dot" style="width:9px;height:9px;background:{dot(c.opwek)}"></span>Opwek (teruglevering): {lbl(c.opwek)}{c.cap_op != null ? ` · ${Math.round(c.ben_op)}/${Math.round(c.cap_op)} MW${c.wacht_op ? `, wachtrij ${Math.round(c.wacht_op)} MW` : ''}` : ''}</span>
        <span class="text-faint">Bron: NBNL-capaciteitskaart (gemeten).</span>
      {:else if selected.storing}
        {@const s = selected.storing}
        <div class="flex items-start justify-between gap-2">
          <span class="font-heading font-semibold text-text">Postcodegebied {s.pc4}</span>
          <button type="button" onclick={() => (selected = null)} aria-label="Sluiten" class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text">✕</button>
        </div>
        <span class="flex items-center gap-1.5 text-muted"><span class="lg-dot" style="width:9px;height:9px;background:{s.n12 >= 10 ? '#dc2626' : s.n12 >= 5 ? '#fb923c' : s.n12 >= 1 ? '#fde68a' : '#9ca3af'}"></span>{s.n12} storing{s.n12 === 1 ? '' : 'en'} in 12 mnd · {s.ntot} totaal (sinds 2012)</span>
        <span class="text-faint">Liander iStoringen (elektriciteit). Stedin-gebieden: geen data.</span>
      {:else if selected.feeder}
        {@const f = selected.feeder}
        {@const lvlLabel = f.level === 'LV' ? 'LS-trafo · verzorgingsgebied' : f.level === 'MS' ? 'MS-station · verzorgingsgebied' : 'HV-station · verzorgingsgebied'}
        <div class="flex items-start justify-between gap-2">
          <span class="font-heading font-semibold text-text">{f.naam || f.trafo_id || '—'}</span>
          <button type="button" onclick={clearSelection} aria-label="Sluiten" class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text">✕</button>
        </div>
        <span class="flex items-center gap-1.5 text-muted"><span class="lg-sw" style="background:{FEEDER_COLORS[f.level]};opacity:0.8"></span>{lvlLabel}</span>
        <span class="text-muted">{f.n_panden} panden{f.level === 'MS' ? ` · ${f.n_lv} LS-trafo's` : f.level === 'HV' ? ` · ${f.n_ms} MS-gebieden` : ''}</span>
        {#if f.level === 'LV'}<span class="text-faint">Hiërarchie naar boven: {f.zeker ? 'zeker (over echt netpad)' : 'geschat (via attach-brug)'}{f.reached_tennet ? '' : ' · bereikt TenneT niet'}</span>{/if}
        <span class="text-faint">Vorm = optelsom van de gekoppelde panden (flex-lab); hoger niveau = union van het lagere. Klik op de lege kaart om te wissen.</span>
      {:else}
      <div class="flex items-start justify-between gap-2">
        <span class="font-heading font-semibold text-text">{selected.st}{selected.name ? ` — ${selected.name}` : ''}</span>
        <button type="button" onclick={clearSelection} aria-label="Sluiten" class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text">✕</button>
      </div>
      {#if selected.ratio != null}
        <span class="mt-0.5 flex items-center gap-1.5 text-muted"><span class="lg-dot" style="width:8px;height:8px;background:{selected.ratio >= 1 ? '#dc2626' : selected.ratio >= 0.8 ? '#f59e0b' : selected.ratio >= 0.6 ? '#eab308' : '#22c55e'}"></span>Belasting {Math.round(selected.ratio * 100)}% · piek {Math.max(selected.afn || 0, selected.ter || 0)} kW / {selected.kva} kVA <span class="text-faint">(geschat)</span></span>
      {:else}
        <span class="text-faint">Geen belastingdata voor deze trafo.</span>
      {/if}
      <span class="text-faint">Klik op de lege kaart om te wissen.</span>
      {/if}
    </div>
  </div>
{/if}

<style>
  .map { position: absolute; inset: 0; width: 100%; height: 100%; }
  /* Alleen de swatches die het lees-uit-paneel hierboven gebruikt; de volledige legenda-set staat nu in App.svelte. */
  .lg-dot { display: inline-block; border-radius: 9999px; flex: none; }
  .lg-sw { display: inline-block; width: 12px; height: 10px; border-radius: 2px; opacity: 0.55; flex: none; }
</style>
