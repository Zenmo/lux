<script>
  // Full-screen MapLibre map for the grid + gebouwen (DESIGN.md §7). Mirrors the flex-lab netdata viewer:
  // a swappable RASTER-ondergrond (donker/licht/PDOK/luchtfoto) with the model drawn on top as GeoJSON —
  // de trafo-knopen als punten, en de GEMODELLEERDE huizen als echte BAG-voetafdrukken (2D fill /
  // 3D fill-extrusion op 3DBAG-hoogte / 3D+ echte LoD2.2-daken). Kleuren komen uit de LUX-tokens.
  //   geo       = { gridNodes, connections, buildings }  (GET /geo of statische snapshot)
  //               `buildings[]` DRAAGT SINDS WP1 DE VOETAFDRUKKEN. Ze kwamen tot dan uit een statisch
  //               bestand naast de app (`data/<ds>.buildings.geojson`); nu bouwt `buildingsFC` ze uit
  //               `geo.buildings[].polygon`, dezelfde ring die `gisAreasFC` voor de assets gebruikt en
  //               met dezelfde lat/lon-omkering. Eén bron voor WELKE panden er zijn, WAAR ze liggen en
  //               WELKE aansluitingen erin zitten — die drie konden daarvoor los van elkaar verlopen.
  //   viewDim   = '2d' | '3d' | '3dplus'   (aanzicht-toggle; 3d/3d+ kantelen isometrisch)
  //               '3d' is sinds 21 aug KNOPLOOS — App biedt alleen 2D en 3dplus aan. De tak blijft staan
  //               omdat `3dplus` dezelfde extrusie gebruikt: niet meer als terugval (die is met WP1 leeg
  //               komen te staan) maar als het KLIKDOEL onder de daken — zie `houses-ext` in addLayersOnce
  //   basemap   = 'dark' | 'light' | 'grijs' | 'luchtfoto'   (ondergrond; donker/licht volgen het thema in
  //               App. 'grijs' = de PDOK-BRT-kaart: werkend, maar sinds 21 aug zonder knop in de kaartbalk)
  import { onMount } from 'svelte'
  import maplibregl from 'maplibre-gl'
  import 'maplibre-gl/dist/maplibre-gl.css'
  import { showRoofs as roofsShow, hideRoofs as roofsHide, setRoofSun, setRoofColors, roofHeights, ROOF_LAYER_ID } from '../../map/roofs.js'
  // ── DE ZON (kaart A-34, Auke's letter B: de demoversie) ────────────────────────────────────────────
  // solar.js zegt WAAR de zon staat (NOAA-formule, datum+uur+plaats), sunLight.js wat dat moet
  // OPLEVEREN op de drie oppervlakken die we kunnen verlichten, sunClock.svelte.js is de KLOK (één
  // gedeelde state, het patroon van de thema-toggle) en SunClock.svelte is het knopje in de kaart.
  // Deze component is de enige die de drie aan elkaar knoopt — zie het blok "DE ZON" onderaan het
  // script. Geen bibliotheek toegevoegd: alles bij elkaar ~200 regels rekenwerk.
  import SunClock from '../../map/SunClock.svelte'
  import { sunClock, pause as sunPause } from '../../map/sunClock.svelte.js'
  import { sunAtHour } from '../../map/solar.js'
  import { sunLook } from '../../map/sunLight.js'
  // Z3: de LEGENDA hangt BOVENAAN de kaart en klapt uit — het flex-lab-patroon, niet de doos onder de
  // kaart die het origineel heeft (plan "Svelte UI in de AnyLogic order", grondregel 3).
  import MapLegend from '../../map/MapLegend.svelte'
  // De KAARTLAAG-kleuren: alleen tokennamen, nooit hex. Zie lib/map/overlayPalette.ts voor de meting
  // (24 van de 28 hex-letterlijken in lib/overlays.ts waren al gelijk aan hun token; de 4 die afweken
  // zijn de congestie-ramp, en dat is precies het paar dat een deuteranoop niet kan scheiden).
  import { overlayToken, overlayVar, OVERLAY_UNKNOWN_TOKEN } from '../../map/overlayPalette'
  // Alleen LEZEN uit de kaartlaag-registratie: de klassegrenzen en hun teksten, zodat de legenda
  // hierboven exact dezelfde klassen benoemt als de strip in het lagen-paneel. Eén definitie, twee lezers.
  import { bucketsFor, overlayDef, projectTypeOf } from '../../overlays'
  import { t, tf } from '../../i18n/labels'

  let { geo = null, net = null, chargers = null, congestie = null, storingen = null, feeders = null, showNet = true, knelpunt = false, nodeLoads = null, showChargers = false, showCongestie = false, congMode = 'afname', showStoringen = false, showFeeders = false, feederLevel = 'LV', viewDim = '2d', basemap = 'dark', dataset = '', onselect = null, onselectnode = null, onbuilding = null, onbackground = null, overlayPaint = null, selection = null } = $props()

  let container
  let map = null
  let loaded = false

  const currentTheme = () => document.documentElement.getAttribute('data-theme') || 'dark'

  function tok(name, fallback) {
    const v = getComputedStyle(document.documentElement).getPropertyValue(name).trim()
    return v || fallback
  }

  // ── DATA-PAINT (unit E3). Every map layer colour comes from a named palette in lux/dataviz-tokens.css,
  //    which unit E1 consolidated out of this file: one definition per ramp, so the map, the read-out card
  //    below and the legend cannot drift apart again (the load/congestion ramp used to exist in 5 copies).
  //    MapLibre needs a RESOLVED colour string, not a `var(...)`, so every paint value goes through dv().
  //    The one literal here is the "stylesheet not applied" guard: a neutral grey that belongs to no ramp,
  //    so a missing token shows up as visibly wrong rather than as a plausible-but-false class colour.
  //    Palettes must stay lazy (functions, not consts) — dv() may only be read after the CSS is applied. ──
  const DV_GUARD = '#6b7280'
  const dv = (name) => tok(name, DV_GUARD)

  // ── Ondergronden (raster). Donker/licht = CARTO no-labels (thema); grijs = PDOK BRT-achtergrondkaart;
  //    luchtfoto = PDOK ortho25.
  //    We zoomen altijd diep in op één gebied, dus het NL-masker uit de flex-lab-viewer is hier onnodig. ──
  //    THE FOUR `bg:` LITERALS BELOW STAY LITERAL — do not tokenise them (audit §2.4). They are matched to
  //    the third-party tile imagery, not to the LUX palette; a token would make the map flash the wrong
  //    colour under the PDOK-grijs and luchtfoto basemaps while their tiles load. ──
  //    `grijs` HEEFT SINDS 21 AUG GEEN KNOP MEER, maar wel nog een bron: App biedt hem niet aan in de
  //    kaartbalk en accepteert hem wél als waarde (localStorage `lux-basemap`), dus komt hij hier gewoon
  //    binnen als `basemap === 'grijs'`. Deze tabel is de implementatie; de balk is de etalage.
  const BASES = {
    dark:      { tiles: ['https://a.basemaps.cartocdn.com/dark_nolabels/{z}/{x}/{y}.png', 'https://b.basemaps.cartocdn.com/dark_nolabels/{z}/{x}/{y}.png'], attr: '© OpenStreetMap © CARTO', bg: '#0a0d12', dim: 0.85 },
    light:     { tiles: ['https://a.basemaps.cartocdn.com/light_nolabels/{z}/{x}/{y}.png', 'https://b.basemaps.cartocdn.com/light_nolabels/{z}/{x}/{y}.png'], attr: '© OpenStreetMap © CARTO', bg: '#dfe4ea', dim: 1 },
    grijs:     { tiles: ['https://service.pdok.nl/brt/achtergrondkaart/wmts/v2_0/grijs/EPSG:3857/{z}/{x}/{y}.png'], attr: t('map.attr.pdokGrey'), bg: '#e8e5dd', dim: 1 },
    luchtfoto: { tiles: ['https://service.pdok.nl/hwh/luchtfotorgb/wmts/v1_0/Actueel_ortho25/EPSG:3857/{z}/{x}/{y}.jpeg'], attr: t('map.attr.pdokAerial'), bg: '#c2c6b6', dim: 1 },
  }
  const base = (b) => BASES[b] || BASES.dark

  // ── Spanning-encoding (VCLASS uit de flex-lab-referentie, kleurenblind-veilig: kleur + dikte + dash
  //    dragen samen het spanningsniveau, DESIGN.md §7). [spanning V, label, kleur-TOKEN, breedte, dash].
  //    Values live in dataviz-tokens.css palette 2; the width and dash columns are the companion cues and
  //    stay here, because they are what rescues the two deuteranopia collapses inside this ramp. ──
  const VCLASS = [
    [0,      t('map.vclass.unknown'), '--dv-vclass-unknown', 1.0, [2, 4]],
    [3000,   '3 kV',        '--dv-vclass-3kv',     1.5, null],
    [10000,  '10 kV',       '--dv-vclass-10kv',    2.0, null],
    [20000,  '20 kV',       '--dv-vclass-20kv',    2.5, null],
    [30000,  '30 kV',       '--dv-vclass-30kv',    2.8, null],
    [50000,  '50 kV',       '--dv-vclass-50kv',    3.0, [10, 4]],
    [110000, '110 kV',      '--dv-vclass-110kv',   3.5, [10, 4]],
    [150000, '150 kV',      '--dv-vclass-150kv',   4.0, [10, 4]],
    [220000, '220 kV',      '--dv-vclass-220kv',   5.0, [16, 6]],
    [380000, '380 kV',      '--dv-vclass-380kv',   6.0, [16, 6]],
  ]
  // DE STATIONS ZIJN VAN DE KAART AF (Auke, 20 aug): het vinkje dat ze aanzette heet nu "Kabels & lijnen"
  // en mag geen netstations meer tonen. Er is geen ander vinkje dat ze aanzet, dus de laag `net-stations`
  // wordt niet meer gebouwd — en daarmee vielen ook de expressies weg die ALLEEN die cirkels kleurden:
  // `STATION` (type -> kleur/straal/randdikte, de kleurenblind-veilige (straal, randdikte)-paren uit audit
  // §7 #4) plus `stColor` / `stRadius` / `stStroke` / `knelColor` / `knelStroke`. Ze staan in de
  // geschiedenis van dit bestand als de stations ooit een eigen vinkje krijgen; dood in de boom laten staan
  // zou beweren dat er nog iets mee getekend wordt. `KNEL_TOKENS` bleef: de modelknopen gebruiken dezelfde
  // ramp, en die tekenen wél door.
  //
  // match-expressies op de feature-property 'vc' (spanningsklasse). De kleur-expressie is een FUNCTIE:
  // dv() leest de stylesheet, dus hij mag pas op teken-moment opgebouwd worden.
  const vcColor = () => {
    const e = ['match', ['get', 'vc']]
    VCLASS.forEach(([v, , c]) => { if (v) e.push(v, dv(c)) }); e.push(dv(VCLASS[0][2]))
    return e
  }
  const vcWidthMatch = ['match', ['get', 'vc']]
  VCLASS.forEach(([v, , , w]) => { if (v) vcWidthMatch.push(v, w) }); vcWidthMatch.push(VCLASS[0][3])
  // Dikte codeert de spanning óók op de kaart zelf (niet enkel de legenda), geschaald met de zoom.
  const vcWidth = ['interpolate', ['linear'], ['zoom'], 10, ['*', 0.5, vcWidthMatch], 14, ['*', 0.9, vcWidthMatch], 17, ['*', 1.5, vcWidthMatch]]
  // Onbekende belasting = grijs (verzin geen '0 = laag belast').
  // Één ramp voor de hele app (dataviz-tokens.css palette 4) — dit was kopie 1 van 5.
  const KNEL_TOKENS = { onbekend: '--dv-load-unknown', laag: '--dv-load-low', matig: '--dv-load-mid', hoog: '--dv-load-high', over: '--dv-load-over' }
  // Model-trafoknopen (engine /geo): type-kleur normaal; in knelpunt-modus de engine-BEREKENDE belasting
  // (ratio uit de gridNodes-scalars), zelfde vier drempels als de netkaart-laag. Zonder ratio: type-kleur.
  const gnTypeColor = () => ['match', ['get', 'type'], 'HVMV', tok('--lux-accent-strong', '#6cc5c9'), tok('--lux-accent-fill', '#007e84')]
  const gnKnelColor = () => ['case',
    ['==', ['get', 'ratio'], null], gnTypeColor(),
    ['>=', ['get', 'ratio'], 1.0], dv(KNEL_TOKENS.over),
    ['>=', ['get', 'ratio'], 0.8], dv(KNEL_TOKENS.hoog),
    ['>=', ['get', 'ratio'], 0.6], dv(KNEL_TOKENS.matig),
    dv(KNEL_TOKENS.laag)]
  // Trafo-straal: normaal, en gekozen (+4 px — de vormcue naast de selectiekleur).
  const GN_RADIUS = ['match', ['get', 'type'], 'HVMV', 9, 6]
  const GN_RADIUS_SEL = ['match', ['get', 'type'], 'HVMV', 13, 10]
  // Zelfde niet-kleur-cue op de modelknopen: de halo groeit met de belastingklasse (2.0 -> 4.4 px).
  const gnKnelStroke = ['case',
    ['==', ['get', 'ratio'], null], 2.0,
    ['>=', ['get', 'ratio'], 1.0], 4.4,
    ['>=', ['get', 'ratio'], 0.8], 3.6,
    ['>=', ['get', 'ratio'], 0.6], 2.8,
    2.0]

  // Overlay-lagen van onder naar boven; de ondergrond wordt ONDER de eerste hiervan ingevoegd (net als flex-lab:
  // alleen de 'base'-raster verwisselen, nooit map.setStyle — dat zou alle GeoJSON-lagen wissen).
  const OVERLAY_ORDER = ['houses-fill', 'houses-ovl-hatch', 'houses-sel-fill', 'houses-line', 'houses-sel', 'houses-ext', 'conns-fallback', 'sel-gc', 'grid-nodes']
  const firstOverlayId = () => OVERLAY_ORDER.find((id) => map.getLayer(id))
  // DE DRIE PUNT-LAGEN, en waarom ze een eigen lijst hebben: ze moeten ALTIJD bovenop liggen. Zie
  // `raiseMarkers()` — de 3D+-dakenlaag komt na hen de stapel in en zou ze anders toedekken.
  const MARKER_LAYERS = ['conns-fallback', 'sel-gc', 'grid-nodes']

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
    // De ondergrond is net OPNIEUW aangemaakt, dus zijn schilder-eigenschappen staan weer op de
    // standaard: het dag/nacht-licht moet er opnieuw op (zie applySun, punt 3). Zonder deze twee regels
    // springt de kaart bij een ondergrond-wissel midden in de nacht terug naar volle dagheldering.
    lastGround = null
    applySun()
  }

  // ── GeoJSON-bronnen: trafo-knopen (punten) + huis-voetafdrukken + vangnet-stippen (huizen zonder pand) ──
  // ratio = engine-BEREKENDE belasting (grootste piek / capaciteit) uit de bulk-/results-gridNodes-scalars
  // (L4.4); null zonder capaciteit of doorrekening — de knelpunt-modus kleurt er de modelknopen mee.
  function nodeFC(g) {
    const nodeRanks = overlayPaint?.nodeRanks ?? null
    return {
      type: 'FeatureCollection',
      // SUBMV-knopen horen niet op de kaart (Auke): op Bedrijventerrein zijn dat T0.1/T0.2/T0.3, de
      // onderstation-velden achter de HVMV-trafo T0. Ze zitten op dezelfde plek als hun ouder en zijn geen
      // trafo die je aanklikt. Alleen deze BRON slaat ze over; /geo blijft ze leveren en de rest van de
      // interface (knelpunt-kleuring, filters, de netlaag) kan er gewoon bij.
      features: (g?.gridNodes ?? []).filter((n) => n.type !== 'SUBMV').map((n) => {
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
  function fallbackFC(g) {
    // "Gedekt" = zit in een pand DAT WE OOK TEKENEN. Een pand zonder bruikbare ring bestaat voor de kaart
    // niet, dus zijn aansluitingen horen hier wél een stip te krijgen — anders vallen ze tussen wal en schip.
    const covered = new Set()
    for (const b of drawnBuildings(g)) for (const id of b.gridConnectionIds ?? []) covered.add(String(id))
    const connRanks = overlayActive() ? (overlayPaint.connRanks ?? {}) : {}
    return {
      type: 'FeatureCollection',
      features: (g?.connections ?? []).filter((c) => !covered.has(String(c.id)) && !GIS_ASSET_TYPES.includes(c.gisType)).map((c) => {
        const props = { id: c.id }
        const rank = connRanks[c.id]
        if (rank) props.ovl = rank
        return { type: 'Feature', geometry: { type: 'Point', coordinates: [c.lon, c.lat] }, properties: props }
      }),
    }
  }
  const netFC = (n) => n && n.type === 'FeatureCollection' ? n : { type: 'FeatureCollection', features: [] }

  // ── Kaartlagen van de remake (OL_MapOverlayTypes, G4-②) ────────────────────────────────────────────────
  // App levert `overlayPaint` = { id, ranks:{pandid->rang}, rankList:[rang…], widths:{rang->lijndikte},
  // nodeRanks?:{nodeId->rang} }. De rang is 1..n uit lib/overlays.ts; ontbrekende rang = 'onbekend' (nooit
  // stilzwijgend rang 1). Elke rang draagt DRIE cues: kleur, een arceerpatroon en de omtrekdikte — de
  // kleurenblind-regel uit DESIGN.md (betekenis nooit alleen via kleur).
  const HATCH_KINDS = ['solid', 'vertical', 'horizontal', 'diagonal', 'cross']
  const hatchOf = (rank) => HATCH_KINDS[(rank - 1) % HATCH_KINDS.length]
  const overlayActive = () => !!overlayPaint && overlayPaint.id && overlayPaint.id !== 'DEFAULT'

  // ── DE PANDEN DIE DEZE KAART TEKENT ──────────────────────────────────────────────────────────────────
  // WELKE panden bestaan is een engine-vraag, en `/geo` beantwoordt hem: de server past dezelfde `isDrawn`
  // toe als `/buildings-3d` (een pand telt zolang één van zijn aansluitingen actief is), dus 2D en 3D+
  // kunnen niet meer van mening verschillen over de verzameling. Hier blijft één filter over: een ring die
  // te weinig punten heeft om een vlak te zijn. `/geo` levert `polygon: null` als de WKT ontbrak of
  // onleesbaar was, en zo'n pand is niet te tekenen — maar zijn aansluitingen bestaan wél, en die vangt
  // `fallbackFC` dan als stip op.
  const drawnBuildings = (g) => (g?.buildings ?? []).filter((b) => (b.polygon?.length ?? 0) > 2)

  // Voegt de rang + het patroon als feature-property toe; MapLibre kan feature-state niet in layout-props
  // gebruiken, dus de eigenschap gaat mee in de data (162 resp. 658 features — verwaarloosbaar).
  //
  // `pandid` EN `conn_ids` HEten NOG ZO, maar komen nu uit `/geo`: `b.id` is hetzelfde BAG-pandid dat de
  // geojson droeg (`GIS_Building.p_id`), en `b.gridConnectionIds` is `c_containedGridConnections` — de
  // koppeling die App al sinds G3-U5 als primaire bron gebruikte. De NAMEN blijven omdat de hele app dit
  // ding een pandid noemt (selection.pandid, overlayPaint.ranks, GcPicker); alleen de BRON is veranderd.
  // Een pandid dat de engine anders spelt dan de oude geojson wint nu dus — dat was de bedoeling.
  //
  // `/geo` levert elke ring als [[lat, lon], …]; GeoJSON wil [lon, lat]. Exact dezelfde omkering als
  // `gisAreasFC` verderop doet, en om dezelfde reden: het is de lat-eerste volgorde van de loader-parser.
  // De ringen komen GESLOTEN binnen (gemeten: 162/162 en 658/658), zoals WKT-polygonen horen te zijn.
  function buildingsFC(g) {
    const ranks = overlayActive() ? (overlayPaint.ranks ?? {}) : null
    // `h` = nokhoogte, en die komt uit het 3D+-antwoord dat roofs.js toch al heeft (zie `roofHeights`
    // daar). Alleen gevuld zolang de daken staan; `houses-ext` filtert er zelf op met ['has','h'].
    const heights = roofHeights()
    return {
      type: 'FeatureCollection',
      features: drawnBuildings(g).map((b) => {
        const props = { pandid: String(b.id), conn_ids: (b.gridConnectionIds ?? []).map(String) }
        const rank = ranks?.[String(b.id)]
        if (rank) { props.ovl = rank; props.hatch = hatchOf(rank) }
        const h = heights?.[String(b.id)]
        if (h) props.h = h
        return {
          type: 'Feature',
          geometry: { type: 'Polygon', coordinates: [b.polygon.map(([lat, lon]) => [lon, lat])] },
          properties: props,
        }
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
    g.strokeStyle = dv('--dv-scrim-hatch')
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
  // Eén token voor 'geen waarde voor dit object' — overlays.ts kende dezelfde hex apart (dataviz palette 8).
  const overlayUnknown = () => dv(OVERLAY_UNKNOWN_TOKEN)
  // DE KLEUR VAN EEN KAARTLAAG-KLASSE KOMT UIT DE STIJLGIDS, NIET UIT DE DATA. App levert wélke rangen er
  // zijn (dat is een data-vraag: hoeveel lussen, hoeveel gevulde klassen); overlayPalette.ts levert wat ze
  // KLEUREN. Tot 26 juli kwam die lijst binnen als de SLEUTELS van een `colors`-tabel waarvan de waarden hier
  // werden weggegooid; App levert nu de rangen als lijst, zodat er nergens meer een kleur staat die niemand leest.
  const ovlColors = () => {
    const out = {}
    for (const rank of overlayPaint?.rankList ?? []) out[rank] = dv(overlayToken(overlayPaint.id, Number(rank)))
    return out
  }
  // ── DEZELFDE KAARTLAAGKLEUR OP DE 3D+-DAKEN ─────────────────────────────────────────────────
  // 2D kleurt `houses-fill`, 3D kleurt `houses-ext`, en 3D+ zet die extrusie op dekking 0 omdat de
  // three.js-daken eroverheen staan — dus zonder dit blok bleef 3D+ bij elke kaartlaag LUX-teal.
  // Één bron voor alle drie: dezelfde `overlayPaint.ranks` en dezelfde stijlgids-tabel, hier alleen
  // uitgeschreven als pandid -> kleur omdat een three.js-materiaal geen MapLibre-expressie leest.
  function applyRoofColors() {
    if (!map || !roofsOn) return
    // De SELECTIE wint van de kaartlaagkleur, op alle drie de oppervlakken. Op de daken kan dat niet met
    // een expressie (een three.js-materiaal leest er geen), dus schrijven we de gekozen panden gewoon als
    // laatste in dezelfde tabel — één regel, en 3D+ hoeft niets eigens te weten over selectie.
    const sel = selPandIds()
    if (!overlayActive()) {
      const colors = sel.length ? Object.fromEntries(sel.map((pid) => [pid, selColor()])) : null
      setRoofColors(map, { colors, fallback: tok('--lux-accent-fill', '#007e84') })
      return
    }
    const colors = {}
    for (const [pandid, rank] of Object.entries(overlayPaint.ranks ?? {})) {
      colors[pandid] = dv(overlayToken(overlayPaint.id, Number(rank)))
    }
    for (const pid of sel) colors[pid] = selColor()
    setRoofColors(map, { colors, fallback: overlayUnknown() })
  }
  function ovlMatch(table, fallback) {
    const expr = ['match', ['get', 'ovl']]
    for (const [rank, val] of Object.entries(table ?? {})) expr.push(Number(rank), val)
    if (expr.length === 2) return fallback // geen rangen -> geen data-gestuurde expressie
    expr.push(fallback)
    return expr
  }
  // Splitsing (21 aug): `applyOverlayPaint` zet alleen SCHILDER-eigenschappen, `applyOverlay` doet dat
  // plus het opnieuw uploaden van de drie bronnen. Nodig omdat de SELECTIE nu in diezelfde drie paints zit
  // (extrusie, vangnet-stip, trafoknoop): een klik moet ze hertekenen, maar hoeft de geojson niet opnieuw
  // door de bus te sturen. applySelection roept daarom de paint-helft aan, en niets anders.
  function applyOverlayPaint() {
    if (!map || !loaded) return
    // Debug-handle naast window.__zeroMap: G5 kan de kaartlaag-staat zo uitlezen zonder screenshot
    // (WebGL-screenshots bevriezen — DOM/queryRenderedFeatures is de betrouwbare route).
    if (typeof window !== 'undefined') window.__zeroOverlay = overlayPaint
    const on = overlayActive()
    const colors = on ? ovlColors() : null
    const widths = on ? overlayPaint.widths : null
    if (map.getLayer('houses-fill')) {
      map.setPaintProperty('houses-fill', 'fill-color', on ? ovlMatch(colors, overlayUnknown()) : tok('--lux-accent-fill', '#007e84'))
      map.setPaintProperty('houses-fill', 'fill-opacity', on
        ? ['interpolate', ['linear'], ['zoom'], 13, 0.5, 16, 0.62, 19, 0.68]
        : ['interpolate', ['linear'], ['zoom'], 13, 0.45, 16, 0.62, 19, 0.7])
    }
    if (map.getLayer('houses-line')) {
      map.setPaintProperty('houses-line', 'line-color', on ? ovlMatch(colors, overlayUnknown()) : tok('--lux-accent-strong', '#6cc5c9'))
      map.setPaintProperty('houses-line', 'line-width', on ? ovlMatch(widths, 0.6) : 0.6)
      map.setPaintProperty('houses-line', 'line-opacity', on ? 0.95 : 0.8)
    }
    if (map.getLayer('houses-ext')) {
      const extBase = on ? ovlMatch(colors, overlayUnknown()) : tok('--lux-accent-fill', '#007e84')
      map.setPaintProperty('houses-ext', 'fill-extrusion-color', withSel(isSelPand(), selColor(), extBase))
    }
    const is3d = viewDim === '3d' || viewDim === '3dplus'
    if (map.getLayer('houses-ovl-hatch')) {
      map.setLayoutProperty('houses-ovl-hatch', 'visibility', on && !is3d ? 'visible' : 'none')
    }
    // 3D+: de daken dragen de kaartlaagkleur per pand. In 2D/3D doet dit niets (niets gemonteerd).
    applyRoofColors()
    // Trafoknopen kleuren mee bij CONGESTION / GRID_NEIGHBOURS (het origineel kleurt gridnodes daar ook).
    if (map.getLayer('grid-nodes')) {
      const nodeOn = on && overlayPaint.nodeRanks && Object.keys(overlayPaint.nodeRanks).length > 0
      const nodeBase = nodeOn ? ovlMatch(colors, overlayUnknown()) : (knelpunt ? gnKnelColor() : gnTypeColor())
      map.setPaintProperty('grid-nodes', 'circle-color', withSel(isSelNode(), selColor(), nodeBase))
      // De gekozen trafo groeit én krijgt een dikkere halo: twee vormcues naast de kleur, want een
      // kaartlaag of de knelpuntmodus kleurt deze knopen zelf ook al (kleurenblind-regel, DESIGN.md).
      map.setPaintProperty('grid-nodes', 'circle-radius',
        withSel(isSelNode(), GN_RADIUS_SEL, GN_RADIUS))
      map.setPaintProperty('grid-nodes', 'circle-stroke-width',
        withSel(isSelNode(), 3.5, !nodeOn && knelpunt ? gnKnelStroke : 2))
    }
    // Aansluitingen zonder voetafdruk: kleur mee, en groeien met de rang (tweede, niet-kleur-cue).
    if (map.getLayer('conns-fallback')) {
      const connBase = on ? ovlMatch(colors, tok('--lux-text-muted', '#b9b7b0')) : tok('--lux-text-muted', '#b9b7b0')
      map.setPaintProperty('conns-fallback', 'circle-color', withSel(isSelConn(), selColor(), connBase))
      // ÉÉN zoom-`interpolate`, met de keuze in de STOPWAARDEN — niet twee interpolates in een `case`.
      // MapLibre staat maar één zoom-gestuurde step/interpolate per expressie toe: schrijf je
      // `['case', gekozen?, interpolate(...), interpolate(...)]`, dan keurt setPaintProperty de hele
      // waarde af ("Only one zoom-based step or interpolate subexpression may be used") en houdt de laag
      // stilzwijgend de straal die hij al had. Dat gebeurde hier sinds 21 aug, in álle standen: noch de
      // rang-dikte van de kaartlaag noch de groei bij selectie kwam nog aan. Zo omgeschreven gelden ze
      // allebei weer, met exact dezelfde getallen (12 -> 3.4/6.4 gekozen, 1.5/3.5 of rang-breedte niet).
      map.setPaintProperty('conns-fallback', 'circle-radius', ['interpolate', ['linear'], ['zoom'],
        12, withSel(isSelConn(), 3.4, on ? ['*', 1.4, ovlMatch(widths, 1)] : 1.5),
        16, withSel(isSelConn(), 6.4, on ? ['*', 2.4, ovlMatch(widths, 1)] : 3.5)])
      map.setPaintProperty('conns-fallback', 'circle-opacity', withSel(isSelConn(), 1, on ? 0.9 : 0.65))
      map.setPaintProperty('conns-fallback', 'circle-stroke-width', withSel(isSelConn(), 1.6, 0))
    }
  }

  function applyOverlay() {
    applyOverlayPaint()
    if (!map || !loaded) return
    map.getSource('houses')?.setData(buildingsFC(geo))
    map.getSource('conns-fallback')?.setData(fallbackFC(geo))
    map.getSource('grid-nodes')?.setData(nodeFC(geo))
  }

  // ── Selectie op de kaart: HET OBJECT KLEURT, ÉN DE RING STAAT EROVERHEEN ──────────────────────────────
  // selection = { pandid, pandids:[...], gcIds:[...], activeGcId, nodeId }.
  //
  // TWEE AANWIJZINGEN, NIET ÉÉN (21 aug, in twee stappen). Eerst was de ring vervangen dóór de kleur;
  // daarna is de ring teruggezet zonder de kleur weer weg te halen. Ze doen namelijk niet hetzelfde:
  //
  //   DE KLEUR zegt WELK OBJECT gekozen is. Het object zelf kleurt — het pand (2D-vulling, 3D-extrusie én
  //   3D+-dak), de trafoknoop, en de vangnet-stip van een aansluiting zonder voetafdruk. Eén selectiekleur
  //   voor alle vier: `--lux-map-selected`. Dat token stond al in de stijlgids — het is de selectiekleur
  //   van het origineel — met de aantekening "these tokens have no consumer yet; they are declared for the
  //   map unit that will wire them" (lux/lux-tokens.css). Dit is die eenheid.
  //
  //   DE RING (`sel-gc`) zegt WELK ADRES actief is. Een cirkel met doorzichtige vulling en een accent-rand,
  //   één per aansluiting van het gekozen pand: radius 8 + rand 3 voor het ACTIEVE adres, 5 + 1.6 voor de
  //   rest. Dat kan de kleur niet overnemen — een pand is één vlak, ook met vijf aansluitingen erin, dus
  //   een gekleurde polygoon kan `activeGcId` nergens kwijt. De ring is de enige plek op de kaart waar dat
  //   staat; het rechterpaneel (spec §8) is de andere.
  //
  // Ze liggen dus over elkaar heen en dat is de bedoeling: het vlak eronder is de KEUZE, de ring erop is
  // het ADRES BINNEN die keuze.
  //
  // KLEURENBLIND-REGEL (DESIGN.md): de kleur staat er nooit alleen voor. Het pand houdt zijn dikke omtrek,
  // de trafo groeit en krijgt een dikkere halo, de stip groeit en krijgt een rand, en de ring is per
  // definitie vorm. Dat is nodig ook: met een kaartlaag aan kleurt viridis-klasse 1 (#fde725) vlakbij deze
  // selectiegele (#ffff00), en dan is de VORM het verschil.
  /** De ringen: één punt per aansluiting van het gekozen pand, `active` = 1 voor het adres dat open staat. */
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
  const selColor = () => dv('--lux-map-selected')
  /** G4-③: een FILTER-selectie omvat MEERDERE panden; `pandid` (G4-②'s pandklik) telt als lijst van één. */
  function selPandIds() {
    return selection?.pandids?.length
      ? selection.pandids.map(String)
      : (selection?.pandid ? [String(selection.pandid)] : [])
  }
  // Drie predicaten voor de drie soorten object. `to-string` omdat de engine node- en aansluit-ids zowel
  // numeriek ("1122", de enquête-GC's) als tekstueel serveert, en `in` niet over types heen vergelijkt.
  const isSelPand = () => ['in', ['get', 'pandid'], ['literal', selPandIds()]]
  const isSelConn = () => ['in', ['to-string', ['get', 'id']], ['literal', (selection?.gcIds ?? []).map(String)]]
  // De asset-vlakken lichten ook op bij een KALE klik op een aansluiting (selection.gcId), niet alleen wanneer
  // die aansluiting in een pand-, filter- of e-hub-selectie zit. Elke asset is EEN feature (MultiPolygon), dus
  // de vier molens van WF1 gaan samen aan.
  const selAssetIds = () => {
    const ids = (selection?.gcIds ?? []).map(String)
    if (selection?.gcId && !ids.includes(String(selection.gcId))) ids.push(String(selection.gcId))
    return ids
  }
  const isSelAsset = () => ['in', ['to-string', ['get', 'id']], ['literal', selAssetIds()]]
  const isSelNode = () => ['in', ['to-string', ['get', 'id']], ['literal', selection?.nodeId ? [String(selection.nodeId)] : []]]
  const withSel = (pred, on, off) => ['case', pred, on, off]

  function applySelection() {
    if (!map || !loaded) return
    const pands = selPandIds()
    const inPands = ['in', ['get', 'pandid'], ['literal', pands]]
    if (map.getLayer('houses-sel-fill')) map.setFilter('houses-sel-fill', inPands)
    if (map.getLayer('houses-sel')) {
      map.setFilter('houses-sel', inPands)
      map.setPaintProperty('houses-sel', 'line-color', tok('--lux-accent-strong', '#6cc5c9'))
    }
    // De ringen hebben wél een eigen bron: welke aansluitingen erin zitten hangt aan de selectie, niet
    // aan de panden. `line-color` hierboven en `circle-stroke-color` hier lezen allebei --lux-accent-strong,
    // dat per thema verschilt — dus zet retokenize() ze via dit pad allebei opnieuw.
    if (map.getLayer('gis-asset-sel-fill')) map.setFilter('gis-asset-sel-fill', isSelAsset())
    map.getSource('sel-gc')?.setData(selGcFC())
    if (map.getLayer('sel-gc')) {
      map.setPaintProperty('sel-gc', 'circle-stroke-color', tok('--lux-accent-strong', '#6cc5c9'))
    }
    // De extrusie, de vangnet-stip en de trafoknoop delen hun schilder-eigenschap met de kaartlaag, dus
    // die gaan via dezelfde helper — de paint-helft, zonder de bronnen opnieuw te uploaden.
    applyOverlayPaint()
  }

  // ── Net-lagen (elektriciteitsnet): lijnen per spanningsklasse (kleur+dikte+dash). Dash kan MapLibre niet
  //    data-gestuurd -> aparte lijnlagen per spanning-tier (LV/MS solid, HV/EHV dash). GEEN stations meer:
  //    het vinkje dat deze lagen aanzet heet "Kabels & lijnen" en toont er geen. ──
  const NET_LAYERS = ['net-line-solid', 'net-line-hv', 'net-line-ehv', 'net-line-attach']
  function addNetLayers() {
    if (!net || map.getSource('net')) return
    map.addSource('net', { type: 'geojson', data: netFC(net) })
    const notAttach = ['!=', ['get', 'kind'], 'attach']
    // LV/MS (< 50 kV): doorgetrokken; kleur+dikte coderen de spanning.
    map.addLayer({
      id: 'net-line-solid', type: 'line', source: 'net',
      filter: ['all', notAttach, ['<', ['get', 'vc'], 50000]],
      layout: { 'line-cap': 'round', 'line-join': 'round', visibility: showNet ? 'visible' : 'none' },
      paint: { 'line-color': vcColor(), 'line-width': vcWidth, 'line-opacity': 0.9 },
    })
    // HV (50–150 kV): dikke streepjeslijn.
    map.addLayer({
      id: 'net-line-hv', type: 'line', source: 'net',
      filter: ['all', notAttach, ['>=', ['get', 'vc'], 50000], ['<', ['get', 'vc'], 220000]],
      layout: { 'line-cap': 'butt', 'line-join': 'round', visibility: showNet ? 'visible' : 'none' },
      paint: { 'line-color': vcColor(), 'line-width': vcWidth, 'line-opacity': 0.95, 'line-dasharray': [2.2, 1.4] },
    })
    // EHV (≥ 220 kV): dikste, lange streepjes.
    map.addLayer({
      id: 'net-line-ehv', type: 'line', source: 'net',
      filter: ['all', notAttach, ['>=', ['get', 'vc'], 220000]],
      layout: { 'line-cap': 'butt', 'line-join': 'round', visibility: showNet ? 'visible' : 'none' },
      paint: { 'line-color': vcColor(), 'line-width': vcWidth, 'line-opacity': 0.95, 'line-dasharray': [1.6, 1.0] },
    })
    // Attach-bruggen (geschat): dunne gestippelde grijze verbinding waar de reconstructie een gat overbrugt.
    map.addLayer({
      id: 'net-line-attach', type: 'line', source: 'net',
      filter: ['==', ['get', 'kind'], 'attach'],
      layout: { 'line-cap': 'round', 'line-join': 'round', visibility: showNet ? 'visible' : 'none' },
      paint: { 'line-color': dv('--dv-marker-attach'), 'line-width': 1.2, 'line-opacity': 0.7, 'line-dasharray': [1, 2] },
    })
    applyKnelpunt()
    wireNetInteractions()
  }
  function refreshNet() { map.getSource('net')?.setData(netFC(net)) }
  function applyKnelpunt() {
    if (!map) return
    // De model-trafoknopen kleuren (engine-berekende ratio uit de gridNodes-scalars) — tenzij een
    // kaartlaag de knopen al kleurt (CONGESTION / GRID_NEIGHBOURS); die wint, anders vechten twee schalen.
    const nodeOverlay = overlayActive() && overlayPaint?.nodeRanks && Object.keys(overlayPaint.nodeRanks).length > 0
    if (map.getLayer('grid-nodes') && !nodeOverlay) {
      map.setPaintProperty('grid-nodes', 'circle-color', knelpunt ? gnKnelColor() : gnTypeColor())
      map.setPaintProperty('grid-nodes', 'circle-stroke-width', knelpunt ? gnKnelStroke : 2)
    }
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
  function clearSelection() { selected = null; clearHighlight() }

  // ── Transportschaarste (NBNL-capaciteitskaart): voedingsgebied-choropleet, afname (LDN) of opwek (ODN). ──
  const congestieFC = (c) => c && c.type === 'FeatureCollection' ? c : { type: 'FeatureCollection', features: [] }
  // Dezelfde vier klassen als de knelpunt-laag — dit was kopie 2 van 5 van dezelfde ramp, met eigen literals.
  // Nu één definitie: dataviz-tokens.css palette 4 (3 = wachtrij/over, 0 = ruim).
  const congColor = (mode) => ['match', ['get', mode],
    3, dv(KNEL_TOKENS.over), 2, dv(KNEL_TOKENS.hoog), 1, dv(KNEL_TOKENS.matig), 0, dv(KNEL_TOKENS.laag),
    dv(KNEL_TOKENS.onbekend)]
  const congOpacity = (mode) => ['case', ['<', ['get', mode], 0], 0.1, 0.34] // onbekend nauwelijks zichtbaar
  // COMPANION CUE (audit §7 #2): de omtrekdikte stapt mee met de klasse, zodat de choropleet ook zonder
  // kleur geordend blijft — dezelfde truc als overlays.ts' `lineWidth`.
  const congWidth = (mode) => ['match', ['get', mode], 3, 3.4, 2, 2.4, 1, 1.6, 0, 0.8, 0.6]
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
      paint: { 'line-color': congColor(congMode), 'line-width': congWidth(congMode), 'line-opacity': 0.7 },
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
      map.setPaintProperty('congestie-line', 'line-width', congWidth(congMode))
    }
  }

  // ── Storingen (Liander iStoringen, PC4, rollend 12 mnd): choropleet naar storingsaantal. ──
  const storingenFC = (s) => s && s.type === 'FeatureCollection' ? s : { type: 'FeatureCollection', features: [] }
  // 'rgba(0,0,0,0)' is MapLibre's transparent sentinel voor '0 storingen' — geen palet-kleur, blijft literal.
  const storColor = () => ['step', ['get', 'n12'], 'rgba(0,0,0,0)',
    1, dv('--dv-outage-low'), 5, dv('--dv-outage-mid'), 10, dv('--dv-outage-high')]
  const storOpacity = ['case', ['<', ['get', 'n12'], 1], 0.0, 0.5]
  // COMPANION CUE (audit §7 #3: deze ramp had er geen enkele): de omtrekdikte stapt met het aantal storingen.
  const storWidth = ['step', ['get', 'n12'], 0.4, 1, 0.8, 5, 1.6, 10, 2.6]
  function addStoringenLayers() {
    if (!storingen || map.getSource('storingen')) return
    map.addSource('storingen', { type: 'geojson', data: storingenFC(storingen) })
    const before = ['houses-fill', 'conns-fallback', 'grid-nodes'].find((id) => map.getLayer(id))
    map.addLayer({
      id: 'storingen-fill', type: 'fill', source: 'storingen',
      layout: { visibility: showStoringen ? 'visible' : 'none' },
      paint: { 'fill-color': storColor(), 'fill-opacity': storOpacity },
    }, before)
    map.addLayer({
      id: 'storingen-line', type: 'line', source: 'storingen',
      layout: { visibility: showStoringen ? 'visible' : 'none' },
      paint: { 'line-color': dv('--dv-outage-line'), 'line-width': storWidth, 'line-opacity': ['case', ['<', ['get', 'n12'], 1], 0.15, 0.6] },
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
  // Eén definitie voor de app (dataviz-tokens.css palette 6) — App.svelte hield een verbatim kopie.
  // `feederVar` levert de CSS-variabele voor de lees-uit-kaart hieronder, `feederColor` de opgeloste
  // string die MapLibre nodig heeft. Zelfde token, twee vormen — nooit twee waardes.
  const FEEDER_TOKENS = { LV: '--dv-feeder-lv', MS: '--dv-feeder-ms', HV: '--dv-feeder-hv' } // sky / violet / roze
  const feederVar = (lvl) => `var(${FEEDER_TOKENS[lvl] || '--dv-feeder-fallback'})`
  const feederColor = (lvl) => dv(FEEDER_TOKENS[lvl] || '--dv-feeder-fallback')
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
      paint: { 'line-color': dv('--dv-feeder-highlight'), 'line-width': 2.6, 'line-opacity': 0.95 },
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
        'circle-color': dv('--dv-marker-charger'), 'circle-opacity': 0.85,
        'circle-stroke-width': 1.5, 'circle-stroke-color': dv('--dv-marker-charger-halo'),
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

  // ── De LOSSE assets met een eigen omtrek: laadpaal, zonnepark, windpark en netbatterij. Ze komen uit
  //    /geo.connections met een `gisType` (het type van het GIS-object dat de loader eraan hangt) en een
  //    `polygon`. Niet te verwarren met de Open Charge Map-laag hierboven, die losse werkelijkheidscontext is.
  //
  //    Ze staan er alleen als ze AAN staan: f_setActive(false) haalt een aansluiting uit c_gridConnections, en
  //    daar loopt /geo overheen. De schuif "Actieve laadpalen in gebied" laat de laadpalen zo verschijnen en
  //    verdwijnen; App leest /geo opnieuw na elke bewerking.
  //
  //    HET VLAK IS HET KLIKDOEL, niet alleen de stip: de stip blijft er als houvast wanneer je ver uitzoomt
  //    (een laadpaal-omtrek is dan een paar pixels), maar allebei de lagen openen dezelfde aansluiting. ──
  const GIS_ASSET_TYPES = ['CHARGER', 'SOLARFARM', 'WINDFARM', 'BATTERY']
  const gisAssetsOf = (g) => (g?.connections ?? []).filter((c) => GIS_ASSET_TYPES.includes(c.gisType) && (c.polygons ?? []).some((r) => (r ?? []).length > 2))
  // Een aansluiting = EEN feature, desnoods met meerdere vlakken: WF1 draagt vier molens, en die horen bij
  // elkaar te klikken en samen op te lichten. Vandaar MultiPolygon in plaats van een feature per ring.
  // /geo levert elke ring als [[lat, lon], …] (de lat-eerste volgorde van de loader-parser); GeoJSON wil
  // [lon, lat], dus hier draait hij om — dezelfde omkering die de pand-omtrekken ook ondergaan.
  const gisAreasFC = (g) => ({
    type: 'FeatureCollection',
    features: gisAssetsOf(g).map((c) => ({
      type: 'Feature',
      geometry: {
        type: 'MultiPolygon',
        coordinates: (c.polygons ?? []).filter((r) => (r ?? []).length > 2).map((r) => [r.map(([lat, lon]) => [lon, lat])]),
      },
      properties: { id: c.id, gisType: c.gisType },
    })),
  })
  // Een kleur per soort, als MapLibre-match op dezelfde property die /geo meestuurt.
  const byGisType = (suffix, fallback) => ['match', ['get', 'gisType'],
    'CHARGER', dv('--dv-gis-charger' + suffix),
    'SOLARFARM', dv('--dv-gis-solarfarm' + suffix),
    'WINDFARM', dv('--dv-gis-windfarm' + suffix),
    'BATTERY', dv('--dv-gis-battery' + suffix),
    dv(fallback)]

  function addGisAssetLayers() {
    if (!geo || map.getSource('gis-assets')) return
    map.addSource('gis-assets', { type: 'geojson', data: gisAreasFC(geo) })
    map.addLayer({
      id: 'gis-asset-fill', type: 'fill', source: 'gis-assets',
      // 0.45 liet het windpark doorschijnen: wit op 45 % over een donkere ondergrond wordt grijs, niet wit.
      // 0.92 was de andere kant op te veel - alles schreeuwde. 0.82 houdt wit herkenbaar wit en haalt tegelijk
      // de scherpte van de gekleurde vlakken af; voor het windpark is dit de ENIGE knop, want lichter dan wit
      // bestaat niet.
      paint: { 'fill-color': byGisType('', '--dv-unknown'), 'fill-opacity': 0.82 },
    })
    // Gekozen asset: dezelfde gele vulling als een gekozen pand (--lux-map-selected), boven de eigen kleur.
    // Alleen de FILTER beweegt (applySelection); kleur en dekking staan vast, want dit is een klasse.
    map.addLayer({
      id: 'gis-asset-sel-fill', type: 'fill', source: 'gis-assets',
      filter: ['in', ['to-string', ['get', 'id']], ['literal', []]],
      paint: { 'fill-color': dv('--lux-map-selected'), 'fill-opacity': 0.95 },
    })
    map.addLayer({
      id: 'gis-asset-line', type: 'line', source: 'gis-assets',
      paint: { 'line-color': byGisType('-line', '--dv-unknown'), 'line-width': 1.5 },
    })
    map.on('mouseenter', 'gis-asset-fill', () => { map.getCanvas().style.cursor = 'pointer' })
    map.on('mouseleave', 'gis-asset-fill', () => { map.getCanvas().style.cursor = '' })
    map.on('click', 'gis-asset-fill', (e) => {
      const id = e.features?.[0]?.properties?.id
      if (!id) return
      e.originalEvent._netHit = true   // de achtergrond-klik mag de selectie hierna niet weer wissen
      onselect?.(String(id))
    })
  }
  function refreshGisAssets() {
    if (!map.getSource('gis-assets')) { addGisAssetLayers(); return }
    map.getSource('gis-assets').setData(gisAreasFC(geo))
  }

  function wireNetInteractions() {
    // De station-cirkels zijn weg (zie NET_LAYERS), en met hen hun hover- en klik-afhandeling. Wat blijft is
    // de achtergrond-klik: de model-trafoknopen hebben hun eigen handler in wireInteractions().
    // Die klik wist de lees-uit van de kaart zelf. Wat hij met de SELECTIE doet, beslist de kaart niet:
    // `onbackground` gaat door dezelfde modus-router als elke andere klik, want de fallback
    // f_selectEnergyModel() staat aan het eind van f_selectGISRegion — de DEFAULT-tak van f_clickOnMap. In
    // FILTER/EHUBSELECTION komt die tak nooit langs, dus daar mag een klik op niets ook niets wissen.
    map.on('click', (e) => {
      if (e.originalEvent._netHit) return
      clearSelection()
      onbackground?.({ lng: e.lngLat.lng, lat: e.lngLat.lat })
    })
  }

  function fitTo(g) {
    const pts = [...(g?.gridNodes ?? []), ...(g?.connections ?? [])]
    if (!pts.length) return false
    const bnds = new maplibregl.LngLatBounds()
    for (const p of pts) bnds.extend([p.lon, p.lat])
    map.fitBounds(bnds, { padding: 80, duration: 0, maxZoom: 17 })
    return true
  }
  /** Het gebied waarop de camera al is ingesteld. Zie `fitIfNewArea`. */
  let fittedDataset = null
  /**
   * Zet de camera op het gebied — MAAR ALLEEN ALS HET EEN ANDER GEBIED IS.
   *
   * `/geo` wordt na élke bewerking opnieuw gelezen (een scenario, een schuif), en `getGeo` levert telkens
   * een vers object op, dus het effect hieronder draait dan opnieuw. Werd daar onvoorwaardelijk
   * `fitBounds` aangeroepen, dan sprong de kaart bij elke scenariowissel terug naar het hele gebied en
   * was je gedraaide, ingezoomde aanzicht weg. Inkaderen hoort bij een NIEUW gebied, niet bij nieuwe
   * getallen over hetzelfde gebied.
   *
   * Pas als er echt ingekaderd is telt het gebied als gedaan: een leeg `/geo` (nog geen punten) mag de
   * echte inkadering die erna komt niet wegnemen.
   */
  function fitIfNewArea(g) {
    if (fittedDataset === dataset) return
    if (fitTo(g)) fittedDataset = dataset
  }

  // De string-tak blijft nodig, óók nu `buildingsFC` de features zelf bouwt en `conn_ids` er als ECHTE
  // array in stopt: MapLibre draait een geojson-bron door zijn eigen vectortegel-codering, en die geeft
  // een samengestelde property als JSON-tekst terug in `e.features`. Wat erin gaat is dus niet altijd wat
  // eruit komt — dit is de plek die dat opvangt.
  const connIdsOf = (props) => {
    let ids = props?.conn_ids
    if (typeof ids === 'string') { try { ids = JSON.parse(ids) } catch { ids = [] } }
    return ids ?? []
  }
  const firstConnId = (props) => connIdsOf(props)[0] ?? null

  function addLayersOnce() {
    if (map.getSource('houses')) return
    map.addSource('houses', { type: 'geojson', data: buildingsFC(geo), promoteId: 'pandid' })
    map.addSource('conns-fallback', { type: 'geojson', data: fallbackFC(geo) })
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
    // DE SELECTIEVULLING — boven de kaartlaagvulling en boven de arcering, zodat een gekozen pand ook met
    // een kaartlaag aan meteen te zien is. Alleen de FILTER beweegt (applySelection); kleur en dekking
    // staan vast, want dit is één klasse: gekozen of niet.
    map.addLayer({
      id: 'houses-sel-fill', type: 'fill', source: 'houses',
      filter: ['in', ['get', 'pandid'], ['literal', []]],
      paint: {
        'fill-color': dv('--lux-map-selected'),
        'fill-opacity': ['interpolate', ['linear'], ['zoom'], 13, 0.55, 16, 0.7, 19, 0.78],
      },
    })
    map.addLayer({
      id: 'houses-line', type: 'line', source: 'houses',
      paint: { 'line-color': tok('--lux-accent-strong', '#6cc5c9'), 'line-width': 0.6, 'line-opacity': 0.8 },
    })
    // Selectie-omtrek van het aangeklikte pand (dik + accent; vorm-cue naast de vulling hierboven).
    map.addLayer({
      id: 'houses-sel', type: 'line', source: 'houses',
      filter: ['in', ['get', 'pandid'], ['literal', []]],
      paint: { 'line-color': tok('--lux-accent-strong', '#6cc5c9'), 'line-width': 3, 'line-opacity': 1 },
    })
    // 3D-extrusie op 3DBAG-hoogte (verborgen tot 3D/3D+). filter ['has','h'] = alleen panden met hoogte.
    //
    // IN 3D+ IS DIT HET KLIKDOEL, niet de weergave: de daken staan erboven en deze laag ligt eronder op
    // dekking 0 (zie setViewDim). Dat is geen bijvangst maar de enige manier waarop een pand in 3D+ aan
    // te klikken is — roofs.js heeft geen raycaster, en `houses-fill` staat in 3D uit.
    //
    // WAAR `h` VANDAAN KOMT, sinds WP1. Vroeger uit de statische geojson (3DBAG-hoogte per pand). Die is
    // weg en `/geo` draagt geen hoogte, dus komt hij nu uit `/buildings-3d` — het antwoord dat in 3D+ toch
    // al binnen is — via `roofHeights()` in roofs.js. Geen tweede bron, geen extra verzoek, geen verzonnen
    // constante. GEVOLG: het klikdoel bestaat precies voor de panden met een dak, wat de juiste verzameling
    // is, maar de oude terugval "3D+ zonder daken toont de zichtbare extrusie" bestaat niet meer — geen
    // daken is nu geen hoogtes. Op de twee demoprojecten onzichtbaar; op een project zonder 3DBAG is 3D+
    // vanaf nu leeg. Dat is WP6a in docs/gis-data-from-backend.md.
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
        'circle-color': tok('--lux-text-muted', '#b9b7b0'), 'circle-opacity': 0.65,
      },
    })
    // Aansluitingen van het GESELECTEERDE pand: ring per adres, dikkere ring voor het actieve adres.
    // Staat BOVEN de extrusie en de vangnet-stip, zodat hij ook in 3D leesbaar blijft; de gekleurde
    // vulling eronder blijft gewoon staan (zie het selectieblok hierboven — kleur = keuze, ring = adres).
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
        'circle-radius': GN_RADIUS,
        'circle-color': knelpunt ? gnKnelColor() : gnTypeColor(),
        'circle-stroke-width': knelpunt ? gnKnelStroke : 2, 'circle-stroke-color': tok('--lux-surface', '#1d1d1b'),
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
    map.getSource('houses')?.setData(buildingsFC(geo))
    map.getSource('conns-fallback')?.setData(fallbackFC(geo))
    map.getSource('grid-nodes')?.setData(nodeFC(geo))
  }

  // ── Aanzicht: 2D (plat), 3D (extrusie + isometrische kanteling), 3D+ (echte LoD2.2-daken) ──
  let roofsOn = false
  /**
   * DE PUNT-LAGEN WEER BOVENOP, na een 3D+-mount.
   *
   * WAAROM DIT MOET. De dakenlaag is `renderingMode: '3d'` en gaat ACHTERAAN de stijl de kaart in
   * (roofs.js) — bewust, want de kabellijnen en de congestie-/storingsvlakken worden pas ná
   * `addLayersOnce()` toegevoegd en staan daarom óók achteraan; grondvlakken horen niet over een gebouw.
   * Maar daarmee kwamen de daken ook boven de drie PUNT-lagen, en die horen er juist wél overheen.
   * MapLibre tekent alles na de eerste 3D-laag zonder dieptetest, puur in stijlvolgorde, dus "erboven"
   * is hier letterlijk "later in de lijst". Met een dakdekking van 0,92 verdween de selectiering onder
   * het dak zodra je in 3D een pand aanklikte — het zag eruit alsof hij áchter het gebouw zat.
   *
   * `moveLayer(id)` zonder tweede argument zet een laag achteraan; in bronvolgorde doorlopen houdt de
   * onderlinge stapeling van de drie intact (stip < ring < trafoknoop).
   */
  function raiseMarkers() {
    if (!map || !map.getLayer(ROOF_LAYER_ID)) return
    for (const id of MARKER_LAYERS) if (map.getLayer(id)) map.moveLayer(id)
  }
  /**
   * Monteer de 3D+-daken en zet `roofsOn`. Geeft `false` terug als het gebied tijdens het laden wisselde
   * — die uitkomst is dan verouderd en de aanroeper moet er niets meer mee doen.
   *
   * `force` haalt de geometrie opnieuw op ook al staat de laag er al: dat is wat een scenariowissel nodig
   * heeft, want daar verandert WELKE panden getekend worden zonder dat het aanzicht wijzigt.
   */
  async function mountRoofs(force = false) {
    const forDataset = dataset
    const ok = await roofsShow(map, forDataset, tok('--lux-accent-fill', '#007e84'), force).catch(() => false)
    // Wisselt het gebied terwijl de geometrie laadt, dan is deze uitkomst verouderd: hem toch in
    // `roofsOn` schrijven zette een geslaagde nieuwe mount weer op `false`, en 3D+ leek leeg.
    if (forDataset !== dataset) return false
    roofsOn = ok
    // De hoogtes bestaan pas ná deze mount, en `houses-ext` — het klikdoel van 3D+ — leest ze uit de
    // feature-property `h`. Dus de bron opnieuw schrijven, in beide richtingen: bij een geslaagde mount
    // komen ze erbij, bij een mislukte horen ze eruit. Zonder dit blijft de eerste 3D+-wissel klikloos.
    if (map.getSource('houses')) map.getSource('houses').setData(buildingsFC(geo))
    if (roofsOn) { raiseMarkers(); applyRoofColors() }
    return true
  }

  async function setViewDim(dim) {
    if (!map || !loaded) return
    const is3d = dim === '3d' || dim === '3dplus'
    const wantRoofs = dim === '3dplus'

    // Daken (3D+): probeer te tonen. Lukt dat, dan blijft de extrusie in de stack maar onzichtbaar
    // (dekking 0) als hover-/klik-doel ónder de daken — sinds WP1 haalt zij haar hoogte uit datzelfde
    // antwoord (zie `houses-ext` in addLayersOnce).
    //
    // DE TERUGVAL HIERONDER IS EEN LEGE HULS GEWORDEN. "Levert het gebied geen 3D, val terug op de
    // zichtbare extrusie zodat 3D+ nooit een lege kaart is" — dat kon toen de hoogte uit een ANDER
    // bestand kwam dan de daken. Nu komen ze uit hetzelfde antwoord, dus geen daken = geen hoogtes =
    // een lege extrusie. De regels blijven staan omdat ze kloppen zodra WP6a de hoogte ergens anders
    // vandaan haalt; wat er niet meer staat, is de belofte.
    if (wantRoofs) {
      if (!(await mountRoofs())) return   // gebied gewisseld tijdens het laden; deze uitkomst is oud
    } else if (roofsOn) {
      roofsHide(map); roofsOn = false
    }
    const roofsShown = wantRoofs && roofsOn

    if (map.getLayer('houses-fill')) map.setLayoutProperty('houses-fill', 'visibility', is3d ? 'none' : 'visible')
    if (map.getLayer('houses-line')) map.setLayoutProperty('houses-line', 'visibility', is3d ? 'none' : 'visible')
    // De arceerlaag hoort bij de 2D-vulling; in 3D draagt de extrusie de kaartlaagkleur.
    if (map.getLayer('houses-ovl-hatch')) map.setLayoutProperty('houses-ovl-hatch', 'visibility', !is3d && overlayActive() ? 'visible' : 'none')
    // De twee selectielagen zijn 2D-vlakken; in 3D(+) draagt de extrusie resp. het dak de selectiekleur.
    if (map.getLayer('houses-sel-fill')) map.setLayoutProperty('houses-sel-fill', 'visibility', is3d ? 'none' : 'visible')
    if (map.getLayer('houses-sel')) map.setLayoutProperty('houses-sel', 'visibility', is3d ? 'none' : 'visible')
    if (map.getLayer('houses-ext')) {
      map.setLayoutProperty('houses-ext', 'visibility', is3d ? 'visible' : 'none')
      map.setPaintProperty('houses-ext', 'fill-extrusion-opacity', roofsShown ? 0 : 0.9)
    }

    // Camera: alleen de PITCH wisselen (isometrisch bij 3D(+), plat bij 2D). Bearing/zoom/center blijven
    // staan zodat de oriëntatie behouden blijft bij het schakelen 2D <-> 3D <-> 3D+.
    map.easeTo({ pitch: is3d ? 60 : 0, duration: 600 })

    // Het aanzicht bepaalt WELKE oppervlakken licht nodig hebben, dus na elke wissel de zon opnieuw
    // toepassen: net gemounte daken komen zo op met de stand van de klok (zet je 3D+ aan om 21:00, dan
    // staat de zon laag in het noordwesten, niet ergens in het midden van de dag).
    applySun()
  }

  // ── DE ZON: één moment, drie oppervlakken ─────────────────────────────────────────────────────────
  // WAT ER TE ZIEN IS. De klok (linksonder in de kaart) loopt door het gesimuleerde jaar 2025; per tik
  // wordt de zonnestand voor dat moment en voor DIT gebied berekend, en die stand stuurt:
  //   1. het licht op de 3D+-daken (three.js, in roofs.js) — het enige oppervlak waarvan wij ook het
  //      omgevingslicht bezitten, dus het enige dat echt donker kan worden;
  //   2. MapLibre's eigen licht op de 3D-extrusie (`setLight`, anchor 'map' = vast aan de wereld, niet
  //      aan de camera; azimut vanaf noord, polair = 90 - hoogte). Alleen gezet als die extrusie ook
  //      echt het zichtbare oppervlak is — in 2D staat hij uit en in 3D+ ligt hij op dekking 0 onder de
  //      daken, en dan zou het per tik opnieuw zetten van een stijl-eigenschap alleen werk kosten;
  //   3. de ondergrond: dat is een raster-laag, dus dag en nacht zijn drie schilder-eigenschappen
  //      (brightness-max / saturation / hue-rotate) en er hoeft niets hertekend te worden.
  //
  // DE INSTRUMENTREGEL — de beslissing die het onderzoek als grootste risico aanmerkte. Staat er een
  // kaartlaag aan, dan kleuren de gebouwen naar DATAWAARDE (applyOverlay hierboven). Een zon die die
  // vlakken tint en dimt maakt die kleur onbetrouwbaar om te lezen. Daarom: zodra een kaartlaag actief
  // is valt het licht automatisch terug op neutraal — puur wit, volle omgevingssterkte, en alle drie de
  // ondergrond-eigenschappen terug op hun MapLibre-standaard — en de bediening zegt dat in woorden
  // ("laag actief - licht neutraal"). De RICHTING blijft de klok volgen: wit licht op een gekleurd vlak
  // schaalt de helderheid, het kan de kleurtoon niet verschuiven. Zo blijft de demo lopen zonder dat
  // het instrument liegt.
  //
  // GEEN REPAINT-LUS. Elke wijziging vraagt precies één frame (roofs.js: `triggerRepaint()`), en de tik
  // zelf bestaat alleen zolang er gespeeld wordt (sunClock.svelte.js: 10 Hz, gestopt bij pauze én bij
  // een verborgen tabblad). Staat de klok stil, dan wordt er niets gevraagd — precies de reden die
  // roofs.js noemt om géén 60-per-seconde-lus te draaien (flikker onder de half-transparante panelen).
  //
  // WAAR de zon voor gerekend wordt: het zwaartepunt van de punten van het GELADEN gebied zelf
  // (gemeten: woonwijk 4,705 / 52,514 · bedrijventerrein 4,637 / 51,768 — dezelfde coördinaten die de
  // dak-meta en het geo-bestand noemen). Over de paar kilometer van één gebied scheelt de zonnestand
  // ~0,01°, dus het zwaartepunt is nauwkeurig genoeg en het is een gemeten getal, geen aanname.
  const sunSite = $derived.by(() => {
    const pts = [...(geo?.gridNodes ?? []), ...(geo?.connections ?? [])]
    if (!pts.length) return { lon: 4.705, lat: 52.514 } // = de begin-center van de kaart hieronder
    let lon = 0, lat = 0
    for (const p of pts) { lon += p.lon; lat += p.lat }
    return { lon: lon / pts.length, lat: lat / pts.length }
  })
  const sunNow = $derived.by(() => sunAtHour(sunClock.hour, sunSite.lat, sunSite.lon))
  const sunLookNow = $derived.by(() => sunLook(sunNow.elevation, { neutral: overlayActive() }))
  // De extrusie is alleen het ZICHTBARE oppervlak in 3D, en in 3D+ alleen als de daken niet gemount
  // konden worden (dan is 3D+ een terugval op de extrusie — zie setViewDim).
  const extrusionLit = () => viewDim === '3d' || (viewDim === '3dplus' && !roofsOn)

  // Alleen schrijven wat verandert: bij vol daglicht en bij volle nacht staan deze getallen stil, dus
  // dan gaat er geen enkele stijl-eigenschap heen en weer. Rond de op- en ondergang bewegen ze wel.
  let lastGround = null
  let lastMapLight = null
  const same = (a, b, eps) => a != null && b != null && Math.abs(a - b) < eps

  function applySun() {
    if (!map || !loaded) return
    const s = sunNow
    const look = sunLookNow
    // 1. de 3D+-daken
    setRoofSun(map, { azimuth: s.azimuth, elevation: s.elevation, ...look.roof })
    // 2. MapLibre's licht op de extrusie
    if (extrusionLit()) {
      const azimuth = Math.round(s.azimuth * 10) / 10
      // Polair = 90 - hoogte, afgekapt op de horizon: de bibliotheek kent geen zon ONDER de horizon
      // (die zou de onderkanten aanlichten). Hoe donker de nacht is, zegt de intensiteit.
      const polar = Math.min(90, Math.round((90 - s.elevation) * 10) / 10)
      const changed = !lastMapLight
        || !same(lastMapLight.azimuth, azimuth, 0.15) || !same(lastMapLight.polar, polar, 0.15)
        || !same(lastMapLight.intensity, look.mapLight.intensity, 0.01)
        || lastMapLight.color !== look.mapLight.color
      if (changed) {
        lastMapLight = { azimuth, polar, intensity: look.mapLight.intensity, color: look.mapLight.color }
        // NB: MapLibre's schaduwvlakken krijgen de TEGENkleur van het licht (één regel in zijn shader),
        // dus een warme zon geeft blauwe schaduwzijden en het omgevingslicht staat vast op 0,03: de
        // platte blokken kunnen nooit echt donker worden. Dat is de bibliotheek, niet onze keuze.
        map.setLight({ anchor: 'map', position: [1.15, azimuth, polar], color: look.mapLight.color, intensity: look.mapLight.intensity })
      }
    }
    // 3. de ondergrond (raster). Bij een actieve kaartlaag zijn dit exact de MapLibre-standaarden.
    if (map.getLayer('base')) {
      const g = look.ground
      const bri = Math.round(g.brightnessMax * 100) / 100
      const sat = Math.round(g.saturation * 100) / 100
      const hue = Math.round(g.hueRotate * 10) / 10
      if (!lastGround || !same(lastGround.bri, bri, 0.005) || !same(lastGround.sat, sat, 0.005) || !same(lastGround.hue, hue, 0.05)) {
        lastGround = { bri, sat, hue }
        map.setPaintProperty('base', 'raster-brightness-max', bri)
        map.setPaintProperty('base', 'raster-saturation', sat)
        map.setPaintProperty('base', 'raster-hue-rotate', hue)
      }
    }
    // Debug-handle naast window.__zeroMap / __zeroOverlay: de zonnestand is zo uitleesbaar zonder
    // screenshot (WebGL-screenshots bevriezen — dat staat al bij applyOverlay).
    if (typeof window !== 'undefined') {
      window.__zeroSun = {
        hour: s.hour, step: s.step, dayOfYear: s.dayOfYear, offsetHours: s.offsetHours,
        local: `${String(s.date).padStart(2, '0')}-${String(s.month + 1).padStart(2, '0')}-2025 ${String(s.hours).padStart(2, '0')}:${String(s.minutes).padStart(2, '0')}`,
        elevation: s.elevation, azimuth: s.azimuth, phase: look.phase, neutral: look.neutral,
        site: sunSite, playing: sunClock.playing, viewDim, roofsOn,
        roof: look.roof, mapLight: look.mapLight, ground: look.ground,
      }
    }
  }

  function retokenize() {
    if (!map) return
    if (map.getLayer('conns-fallback')) map.setPaintProperty('conns-fallback', 'circle-color', tok('--lux-text-muted', '#b9b7b0'))
    if (map.getLayer('grid-nodes')) map.setPaintProperty('grid-nodes', 'circle-stroke-color', tok('--lux-surface', '#1d1d1b'))
    // De pand- en knoopkleuren zitten in applyOverlay: die kiest tussen de LUX-tokens (DEFAULT) en de
    // kaartlaag-schaal, zodat een thema-wissel een actieve kaartlaag niet overschrijft.
    applyOverlay()
    applySelection()
  }

  onMount(() => {
    map = new maplibregl.Map({
      container, style: baseStyle(),
      center: [4.705, 52.514], zoom: 13, maxPitch: 75,
      // Z3 — GEEN eigen attributie-bediening van MapLibre meer (Auke, 26 juli): de losse brontekst plus de
      // ⓘ-schakelaar zijn samen één "bronnen"-knop geworden, onderaan dit bestand. De VERMELDING verdwijnt
      // niet: `refreshSources()` leest dezelfde `sources[*].attribution` uit die deze control zou tonen.
      attributionControl: false,
    })
    // Z3 — ZOOM-KNOP. Het origineel heeft rechtsonder IN de kaart een verticale +/- pil
    // (screenshots-anylogic\chrome_qj2sOwbncI.png). Die stond hier nog niet: er was alleen scroll- en
    // pinch-zoom. MapLibre's eigen NavigationControl is de JS-native oplossing (grondregel 4 — geen
    // eigen bouwsel als het framework het al kan); geen kompas, want het origineel heeft er ook geen.
    // De CSS onderaan dit bestand schuift de hoek naar links, zodat de knop niet onder de rechterrail
    // verdwijnt — hij hoort rechtsonder in de KAART, niet rechtsonder in het venster.
    map.addControl(new maplibregl.NavigationControl({ showCompass: false, showZoom: true }), 'bottom-right')
    if (typeof window !== 'undefined') window.__zeroMap = map // debug handle
    // Elke stijl-/bronwijziging (ondergrond wisselen, laag toevoegen) kan de bronnenlijst veranderen.
    map.on('styledata', refreshSources)
    map.on('load', () => {
      loaded = true
      map.resize()
      addLayersOnce()      // overlays eerst...
      applyBase(basemap)   // ...dan de ondergrond eronder
      refreshSources()
      if (geo) { refreshData(); fitIfNewArea(geo) }
      if (congestie) addCongestieLayers()
      if (storingen) addStoringenLayers()
      if (feeders) addFeederLayers()
      if (net) addNetLayers()
      if (chargers) addChargerLayers()
      if (geo) addGisAssetLayers()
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
    // De klok-timer leeft in de store (zodat het knopje hem kan starten zonder de kaart te kennen), dus
    // hij moet hier ook gestopt worden: verdwijnt de kaart, dan is er niets meer om te verlichten.
    return () => { sunPause(); obs.disconnect(); ro.disconnect(); map?.remove() }
  })

  // Reageer op prop-wijzigingen (elk effect leest alleen zijn eigen state → geen kruis-triggers).
  $effect(() => { const b = basemap; if (map && loaded) applyBase(b) })
  $effect(() => { const d = viewDim; if (map && loaded) setViewDim(d) })
  // (Hier stond een effect dat de BAG-voetafdrukken naar roofs.js duwde, omdat de 3D+-laag daarmee moest
  // terugrekenen welke driehoek bij welk pand hoorde. `/buildings-3d` levert de vlakken per pand, dus die
  // koppeling — en deze tweede databron ervoor — bestaat niet meer.)
  $effect(() => {
    const g = geo
    if (!map || !loaded || !g) return
    refreshData()
    refreshGisAssets()   // /geo is opnieuw gelezen: welke assets AAN staan kan veranderd zijn
    // ...en dat geldt net zo goed voor de PANDEN. Een scenario kan een aansluiting pauzeren; de server
    // tekent een pand alleen zolang er één actief is, dus staat 3D+ aan dan moet de geometrie opnieuw
    // opgehaald worden. App leest /geo na elke bewerking, dus dit effect is precies het moment. `force`
    // omzeilt de "al gemonteerd"-poort, die anders juist deze wissel zou wegfilteren.
    if (roofsOn) mountRoofs(true)
    fitIfNewArea(g)   // alleen bij een ANDER gebied — zie fitIfNewArea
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
  // DE ZON. Eén effect voor alle drie de oppervlakken: het leest de berekende stand en de bijbehorende
  // look, dus het loopt bij elke tik van de klok, bij elk versleep van de schuif, bij een aanzicht-wissel
  // en zodra een kaartlaag aan of uit gaat. Staat de klok stil, dan verandert er niets en gebeurt er niets.
  // `sunClock.playing` staat er alleen bij zodat de debug-handle window.__zeroSun ook meteen na een
  // klik op spelen/pauze klopt; applySun schrijft alleen wat echt verandert, dus dat kost niets.
  $effect(() => { const s = sunNow, l = sunLookNow, p = sunClock.playing; if (map && loaded) applySun() }) // eslint-disable-line no-unused-vars
  // De bediening moet kunnen ZEGGEN dat het licht neutraal gehouden wordt; dat weet alleen deze
  // component (zij heeft overlayPaint), dus zij schrijft het in de gedeelde klok.
  $effect(() => { sunClock.neutral = overlayActive() })

  // ── Z3 — WAT DE LEGENDA BOVENAAN DE KAART LAAT ZIEN ───────────────────────────────────────────────
  // Het origineel zet onder de kaart een doos "LEGENDA" met vier rijen en de aantallen erbij:
  // Selectie · Gedetailleerd bedrijf: 13 · Standaard bedrijf: 208 · Overige gebouwen
  // (screenshots-anylogic\chrome_qj2sOwbncI.png). De VORM daarvan nemen we over — klasse + naam +
  // aantal — maar alleen voor klassen die deze kaart ook echt tekent. De splitsing
  // gedetailleerd/standaard bedrijf bestaat hier niet: `houses-fill` schildert álle panden met
  // dezelfde --lux-accent-fill. Een legenda die die splitsing tóch zou tonen, zou iets beweren wat de
  // kaart niet doet — precies de fout die unit E3b moest repareren. Staat dus in de gatenlijst, niet
  // in dit paneel.
  //
  // De tellingen zijn afgeleid, niet geteld tijdens het tekenen: één keer per datawissel.
  const legendBuildingCount = $derived(drawnBuildings(geo).length)
  // Aansluitingen zonder BAG-voetafdruk = precies de features van de laag `conns-fallback` (grijze stip),
  // dus wordt die laag hier GETELD in plaats van nagerekend. De hertelling die hier stond liet de
  // asset-aansluitingen staan die `fallbackFC` juist weglaat (die tekenen hun eigen vlak, zie
  // `gis-asset-fill`), en met de engine als bron zat ALLE overgebleven ruimte in precies die groep:
  // gemeten 4 resp. 8 aansluitingen die de legenda als stip zou aankondigen terwijl de kaart er geen
  // tekent. Eén definitie, twee lezers.
  const legendFallbackCount = $derived(fallbackFC(geo).features.length)
  // Telt wat er STAAT, niet wat er in het antwoord zit: de SUBMV-knopen worden niet getekend (zie nodeFC).
  const legendNodeCount = $derived((geo?.gridNodes ?? []).filter((n) => n.type !== 'SUBMV').length)
  // Hoeveel panden zijn er gekleurd als selectie (`houses-sel-fill` + `houses-sel`)? Eén bij een pandklik,
  // meer bij een filterselectie (G4-③).
  const legendSelCount = $derived(
    selection?.pandids?.length ? selection.pandids.length : (selection?.pandid ? 1 : 0),
  )
  // En hoeveel RINGEN staan er? Niet `gcIds.length`: de ring wordt alleen getekend voor aansluitingen die
  // ook echt in `geo.connections` staan (met een coördinaat), dus tel precies wat `selGcFC()` bouwt.
  const legendSelRingCount = $derived.by(() => {
    const ids = new Set(selection?.gcIds ?? [])
    if (!ids.size) return 0
    return (geo?.connections ?? []).filter((c) => ids.has(c.id)).length
  })
  // `hasMapSelection` stond hier: die vlag bediende alleen de "Selecteer een gebouw of trafostation"-pil,
  // en die is op 26 juli vervallen (Auke). `legendSelCount` blijft — de legenda telt er nog mee.

  // ── Z3 — "BRONNEN" (Auke, 26 juli) ─────────────────────────────────────────────────────────────────
  // De bronvermelding en MapLibre's ⓘ-schakelaar zijn vervangen door één ingeklapt knopje "bronnen".
  // WETTELIJK EERLIJK BIJ CONSTRUCTIE: deze lijst wordt niet met de hand geschreven, maar UITGELEZEN uit
  // de bronnen van de kaartstijl zelf — `map.getStyle().sources[*].attribution` — en dat is exact dezelfde
  // invoer als die MapLibre's eigen AttributionControl toont. Wat MapLibre zou hebben laten zien, staat er
  // dus per definitie in. Daarom mag `attributionControl: false` in de constructor: we vervangen de
  // WEERGAVE, niet de vermelding.
  // Meer bronnen later = één `attribution:` erbij op de bron die je toevoegt; deze lijst pikt hem vanzelf op.
  // VOLGORDE: de ondergrond ('base') eerst — dat is vandaag de PDOK-regel zodra de grijskaart of de
  // luchtfoto aanstaat — daarna de rest in stijlvolgorde, met dubbelen eruit.
  const BASE_SOURCE_ID = 'base'
  let mapSources = $state([])
  let sourcesOpen = $state(false)
  function refreshSources() {
    if (!map) return
    let style
    try { style = map.getStyle() } catch { return }   // stijl nog niet klaar: de volgende styledata haalt hem op
    const entries = Object.entries(style?.sources ?? {})
    const out = []
    for (const [id, src] of entries) {
      const text = typeof src?.attribution === 'string' ? src.attribution.trim() : ''
      if (!text) continue
      out.push({ id, text, isBase: id === BASE_SOURCE_ID })
    }
    out.sort((a, b) => Number(b.isBase) - Number(a.isBase))
    const seen = new Set()
    const deduped = out.filter((s) => (seen.has(s.text) ? false : (seen.add(s.text), true)))
    // Alleen schrijven als er echt iets verandert: `styledata` vuurt vaak.
    if (deduped.length !== mapSources.length || deduped.some((s, i) => s.text !== mapSources[i]?.text)) {
      mapSources = deduped
    }
  }

  // ── DE GEKOZEN KAARTLAAG IN DE LEGENDA (demo-eis Auke, 26 juli) ───────────────────────────────────
  // De laagkeuze kleurde de panden al, maar de legenda zweeg erover: wie "Congestie" koos zag vier
  // kleuren en nergens welke klasse welke was. Op de kaart zelf staat het rangnummer pas vanaf hoge
  // zoom op het pand, dus tot die zoom droeg de KLEUR de betekenis alleen — precies wat hier niet mag.
  // Deze groep zet er de twee kleurloze dragers bij: de klassenaam in woorden en het aantal in cijfers.
  const overlayId = $derived(overlayPaint?.id ?? 'DEFAULT')
  const overlayOn = $derived(!!overlayId && overlayId !== 'DEFAULT')
  // Geteld uit dezelfde rangtabel waarmee de kaart schildert, dus de legenda kán geen ander getal noemen
  // dan wat er staat.
  const overlayCounts = $derived.by(() => {
    const m = new Map()
    for (const r of Object.values(overlayPaint?.ranks ?? {})) m.set(r, (m.get(r) ?? 0) + 1)
    return m
  })
  // Netburen heeft één klasse per MS-ring (SUBMV) — data-gedreven, dus in een ander project mogelijk
  // tientallen. Meer dan dit worden er niet uitgeschreven; het restant wordt geteld genoemd, want een
  // legenda die 40 rijen lang is, legt niets meer uit. (Het bedrijventerrein heeft er 3: T0.1/T0.2/T0.3.)
  const OVERLAY_LEGEND_MAX = 8
  const overlayLegendGroup = $derived.by(() => {
    if (!overlayOn) return null
    const counts = overlayCounts
    const rows = []
    let extra = 0
    if (overlayId === 'GRID_NEIGHBOURS') {
      // De ring-knoop per rang komt van App (`ringByRank`), niet uit `nodeRanks`: daar staan de trafo's
      // van de ring inmiddels ook in, en dan zou de rij de naam van een willekeurige trafo dragen.
      const ranks = Object.keys(overlayPaint?.ringByRank ?? {}).map(Number).sort((a, b) => a - b)
      extra = Math.max(0, ranks.length - OVERLAY_LEGEND_MAX)
      for (const rank of ranks.slice(0, OVERLAY_LEGEND_MAX)) {
        rows.push({
          label: `${t('map.overlay.loopPrefix')}${rank} · ${overlayPaint.ringByRank[rank]}`,
          shape: 'square', color: overlayVar(overlayId, rank), count: counts.get(rank) ?? 0,
        })
      }
    } else {
      // Dezelfde klassen en dezelfde teksten als de strip in het lagen-paneel: één definitie
      // (lib/overlays.ts bucketsFor), twee lezers.
      for (const b of bucketsFor(overlayId, projectTypeOf(dataset))) {
        rows.push({ label: b.label, shape: 'square', color: overlayVar(overlayId, b.rank), count: counts.get(b.rank) ?? 0 })
      }
    }
    // "geen waarde" is nooit klasse 1. Alleen tonen als er ook echt panden zonder waarde zijn — een rij
    // met een 0 erachter zou een klasse suggereren die de kaart niet tekent.
    let ranked = 0
    for (const n of counts.values()) ranked += n
    const unknown = Math.max(0, legendBuildingCount - ranked)
    // De onbekend-rij mag hier ALLEEN staan: een model zonder één enkele MS-ring (de woonwijk kent geen
    // SUBMV-knoop) kleurt bij Netburen alles grijs, en dan is een legenda die zwijgt erger dan één rij die
    // zegt waarom het grijs is. Vandaar de test op rows ÓF unknown, niet op rows alleen.
    if (!rows.length && !unknown) return null
    if (unknown) {
      rows.push({ label: t('map.overlay.unknown'), shape: 'square', color: `var(${OVERLAY_UNKNOWN_TOKEN})`, count: unknown, dashed: true })
    }
    const def = overlayDef(overlayId)
    return {
      title: 'KAARTLAAG',
      note: `(${t(def.labelKey)}) ${t('map.overlay.rankHint')}${extra ? ` Nog ${extra} lus${extra === 1 ? '' : 'sen'} meer — zie het lagen-paneel.` : ''}`,
      // De DEMO DATA-markering reist mee met de laag: staat hij in het register (lib/demoData.ts), dan
      // draagt óók deze legenda het badge. Een eerlijkheidsmarkering hoort op elke plek waar de klassen
      // gelezen worden, niet alleen in het paneel waar je de laag kiest.
      demoId: `map.overlay.${overlayId}`,
      rows,
    }
  })

  // Elke kleur komt binnen als CSS-variabele — dezelfde tokens die de kaartlagen hierboven via dv()
  // oplossen. Geen enkele hex in dit blok, zodat legenda en kaart niet opnieuw uit elkaar kunnen lopen.
  const legendGroups = $derived.by(() => {
    const out = []
    // De gekozen kaartlaag staat BOVENAAN: het is het enige blok dat verandert als je een andere laag
    // kiest, dus het hoort waar je het meteen ziet.
    if (overlayLegendGroup) out.push(overlayLegendGroup)
    const base = []
    if (legendSelCount) {
      base.push({
        label: t(legendSelCount > 1 ? 'map.legend.selectionMany' : 'map.legend.selectionOne'),
        shape: 'square', color: 'var(--lux-map-selected)', count: legendSelCount,
        note: t('map.legend.selectionNote'),
      })
    }
    // De ring is een TWEEDE rij, geen andere swatch voor dezelfde rij: hij telt iets anders (adressen,
    // niet panden) en betekent iets anders (welk adres open staat, niet welk object gekozen is).
    if (legendSelRingCount) {
      base.push({
        label: t('map.legend.selectionRing'),
        shape: 'ring', color: 'var(--lux-accent-strong)', count: legendSelRingCount,
        note: t('map.legend.selectionRingNote'),
      })
    }
    // Staat er een kaartlaag aan, dan schildert `houses-fill` NIET meer de accentkleur maar de
    // klassekleur van die laag. Deze rij zegt dat dan ook, want een teal swatch zou hier een kleur
    // beloven die de kaart op dat moment nergens tekent.
    base.push(overlayOn
      ? { label: t('map.legend.buildingOverlay'), shape: 'square', count: legendBuildingCount }
      : { label: t('map.legend.building'), shape: 'square', color: 'var(--lux-accent-fill)', count: legendBuildingCount })
    if (legendFallbackCount) {
      base.push({ label: t('map.legend.gcNoBuilding'), shape: 'dot', color: 'var(--lux-text-muted)', count: legendFallbackCount })
    }
    if (legendNodeCount) {
      base.push({
        label: t(knelpunt ? 'map.legend.trafoByLoad' : 'map.legend.trafoByType'),
        shape: 'dot', color: knelpunt ? 'var(--dv-load-mid)' : 'var(--dv-station-net)', count: legendNodeCount,
      })
    }
    out.push({
      title: t('map.legend.buildingsTitle'),
      note: t('map.legend.buildingsNote'),
      rows: base,
    })

    // DE SYMBOLEN VAN DE ACTIEVE LAGEN, VOLLEDIG UITGESCHREVEN. Tot smaakronde 1 (Auke, 26 juli) stond
    // deze uitschrijving in een TWEEDE legenda-knop in de kop van App.svelte; die is weg, en wat daar
    // stond is hierheen gevouwen. Eén legenda, en hij leest zijn kleuren uit dezelfde tokens als de
    // kaartlagen hierboven — de oude kopie was al gaan afwijken (#22c55e waar de kaart #1a9850 tekent).
    if (showNet && net) {
      out.push({
        title: t('map.legend.netTitle'),
        note: t('map.legend.netNote'),
        rows: [
          { label: t('map.legend.mv10'), shape: 'line', color: 'var(--dv-vclass-10kv)' },
          { label: t('map.legend.mv2030'), shape: 'line', color: 'var(--dv-vclass-20kv)' },
          { label: t('map.legend.hv50150'), shape: 'line', color: 'var(--dv-vclass-150kv)', dashed: true },
          { label: t('map.legend.ehv220380'), shape: 'line', color: 'var(--dv-vclass-380kv)', dashed: true },
          { label: t('map.legend.bridgeEstimated'), shape: 'line', color: 'var(--dv-vclass-unknown)', dashed: true },
        ],
      })
      if (knelpunt) {
        out.push({
          title: t('map.legend.trafoLoadTitle'),
          note: t('map.legend.trafoLoadNote'),
          rows: [
            { label: t('map.legend.load60'), shape: 'dot', color: 'var(--dv-load-low)' },
            { label: t('map.legend.load6080'), shape: 'dot', color: 'var(--dv-load-mid)' },
            { label: t('map.legend.load80100'), shape: 'dot', color: 'var(--dv-load-high)' },
            { label: t('map.legend.load100'), shape: 'dot', color: 'var(--dv-load-over)' },
            { label: t('map.legend.loadUnknown'), shape: 'dot', color: 'var(--dv-load-unknown)', dashed: true },
          ],
        })
      }
    }
    if (showCongestie && congestie) {
      out.push({
        title: t('map.legend.congestionTitle'),
        note: t(congMode === 'opwek' ? 'map.legend.congestionFeedin' : 'map.legend.congestionOfftake'),
        rows: [
          { label: t('map.legend.ample'), shape: 'square', color: 'var(--dv-load-low)' },
          { label: t('map.legend.limited'), shape: 'square', color: 'var(--dv-load-mid)' },
          { label: t('map.legend.full'), shape: 'square', color: 'var(--dv-load-high)' },
          { label: t('map.legend.queue'), shape: 'square', color: 'var(--dv-load-over)' },
        ],
      })
    }
    if (showStoringen && storingen) {
      out.push({
        title: t('map.legend.outagesTitle'),
        note: t('map.legend.outagesNote'),
        rows: [
          { label: t('map.legend.outages14'), shape: 'square', color: 'var(--dv-outage-low)' },
          { label: t('map.legend.outages59'), shape: 'square', color: 'var(--dv-outage-mid)' },
          { label: t('map.legend.outages10'), shape: 'square', color: 'var(--dv-outage-high)' },
        ],
      })
    }
    if (showFeeders && feeders) {
      const lvl = t(feederLevel === 'LV' ? 'map.level.lvTrafo' : feederLevel === 'MS' ? 'map.level.mvStation' : 'map.level.hvStation')
      out.push({
        title: t('map.legend.feedersTitle'),
        note: `(${lvl})`,
        rows: [
          { label: t('map.legend.feederArea'), shape: 'square', color: feederVar(feederLevel) },
          { label: t('map.legend.feederEstimated'), shape: 'line', color: feederVar(feederLevel), dashed: true },
        ],
      })
    }
    if (showChargers && chargers) {
      out.push({ title: t('map.legend.chargersTitle'), rows: [{ label: t('map.legend.publicCharger'), shape: 'dot', color: 'var(--dv-marker-charger)' }] })
    }
    return out
  })
</script>

<div class="map" bind:this={container}></div>

<!-- Z3 — DE LEGENDA, BOVENAAN DE KAART EN INGEKLAPT (grondregel 3, Auke's woorden). Het origineel zet
     hem in een doos ONDER de kaart; hier is het een uitklapknop over de kaart, in dezelfde vorm als de
     lagen-knop, zoals in flex-lab (screenshots-anylogic\firefox_cQWn5NsLAv.png). -->
<MapLegend groups={legendGroups} />

<!-- DE ZONKLOK, linksonder IN de kaart (A-34, letter B). Speelknop + het gesimuleerde moment + een
     schuif over het jaar; de uitlezing heeft de vorm van het origineel ("08:15 hr" / "04 Jan 2025").
     Hij rekent zelf niets: MapView levert de stand, sunClock.svelte.js is de klok. -->
<SunClock sun={sunNow} phase={sunLookNow.phase} />

<!-- Z3 — DE PROMPT IS WEG (Auke, 26 juli). Hier hing de zwevende pil "Selecteer een gebouw of trafostation",
     de tegenhanger van de grijze balk die het origineel naast zijn LEGENDA-doos zet. Auke heeft hem laten
     vervallen zonder vervanging: wie de kaart ziet, klikt er ook op. Er komt dus GEEN andere hint voor terug. -->

<!-- Z3 — "BRONNEN": ingeklapt één woord, opengeklapt de LIJST met de bronnen van deze kaart. Vervangt de
     brontekst (het bronregeltje van de ondergrond) én MapLibre's ⓘ-schakelaar, die hier samen in dezelfde
     hoek stonden.
     De inhoud komt uit de kaartstijl zelf (zie refreshSources), dus wat MapLibre had getoond staat er ook in.
     Één regel per bron: een bron erbij is een `attribution:` erbij, geen zin die je moet herschrijven. -->
{#if mapSources.length}
  <div class="mapsrc" data-testid="map-sources" data-count={mapSources.length}>
    {#if sourcesOpen}
      <ul class="mapsrc__list" data-testid="map-sources-list">
        {#each mapSources as s (s.id)}
          <!-- MapLibre-attributies mogen HTML met links bevatten; die komen uit onze eigen BASES-tabel
               en uit de kaartstijl, niet van de gebruiker. -->
          <li data-source-id={s.id}>{@html s.text}</li>
        {/each}
      </ul>
    {/if}
    <button type="button" class="mapsrc__btn" data-testid="map-sources-toggle"
            aria-expanded={sourcesOpen} onclick={() => (sourcesOpen = !sourcesOpen)}>
      <span class="mapsrc__caret" aria-hidden="true">
        <!-- Ingeklapt wijst het pijltje OMHOOG (daar klapt de lijst open); open gedraaid het omlaag. -->
        <svg viewBox="0 0 24 24" width="11" height="11" fill="none" stroke="currentColor" stroke-width="2.5"
             stroke-linecap="round" stroke-linejoin="round"><path d="m6 15 6-6 6 6"/></svg>
      </span>
      {t('map.sources')}
    </button>
  </div>
{/if}

<!-- Lees-uit: verschijnt bij klik op een trafo (belasting), laadpaal, voedingsgebied (NBNL) of storing. Op alle schermen. -->
{#if selected}
  <!-- `readout-dock` zet de kop-afstand via --lux-header-offset (E1): 11 plekken schreven hier 64/72/76 px
       met de hand; dit was de `top-16` (64 px) daarvan. Eén getal, één plek. -->
  <div class="readout-dock absolute left-1/2 z-10 w-[min(92vw,22rem)] -translate-x-1/2">
    <div class="lux-panel flex flex-col gap-1.5 px-3 py-2 text-xs">
      {#if selected.charger}
        <div class="flex items-start justify-between gap-2">
          <span class="font-heading font-semibold text-text">🔌 {selected.charger.title || t('map.readout.charger')}</span>
          <button type="button" onclick={() => (selected = null)} aria-label={t('common.close')} class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text">✕</button>
        </div>
        <span class="text-muted">{selected.charger.town || ''}{selected.charger.points ? tf(selected.charger.points > 1 ? 'map.readout.chargePoints' : 'map.readout.chargePoint', { n: selected.charger.points }) : ''}</span>
        {#if selected.charger.kw}<span class="text-muted">{tf('map.readout.chargerKw', { kw: selected.charger.kw })}{selected.charger.totkw ? tf('map.readout.chargerTotKw', { kw: selected.charger.totkw }) : ''}</span>{/if}
      {:else if selected.congestie}
        {@const c = selected.congestie}
        {@const lbl = (s) => t(s >= 3 ? 'map.readout.congQueue' : s === 2 ? 'map.readout.congFull' : s === 1 ? 'map.readout.congLimited' : s === 0 ? 'map.readout.congAmple' : 'map.readout.congUnknown')}
        <!-- Zelfde ramp als de kaart (dataviz palette 4) en dezelfde tweede cue: de RINGDIKTE stapt met de
             klasse, zodat de stip ook zonder kleur te lezen is. Dit was kopie 4 van 5 van dezelfde ramp. -->
        {@const dot = (s) => s >= 3 ? 'var(--dv-load-over)' : s === 2 ? 'var(--dv-load-high)' : s === 1 ? 'var(--dv-load-mid)' : s === 0 ? 'var(--dv-load-low)' : 'var(--dv-load-unknown)'}
        {@const ring = (s) => s >= 3 ? 2.6 : s === 2 ? 1.8 : s === 1 ? 1.2 : s === 0 ? 0.6 : 0}
        <div class="flex items-start justify-between gap-2">
          <span class="font-heading font-semibold text-text">{c.naam || c.vg}</span>
          <button type="button" onclick={() => (selected = null)} aria-label={t('common.close')} class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text">✕</button>
        </div>
        <span class="text-muted">{tf('map.readout.supplyArea', { rnb: c.rnb || '—' })}{c.jaar ? ` · ${c.jaar}` : ''}</span>
        <span class="flex items-center gap-1.5 text-muted"><span class="lg-dot" style="width:9px;height:9px;background:{dot(c.afname)};box-shadow:0 0 0 {ring(c.afname)}px var(--lux-text-muted)"></span>{tf('map.readout.offtakeLabel', { state: lbl(c.afname) })}{c.cap_af != null ? tf('map.readout.capMw', { used: Math.round(c.ben_af), cap: Math.round(c.cap_af) }) + (c.wacht_af ? tf('map.readout.queueMw', { mw: Math.round(c.wacht_af) }) : '') : ''}</span>
        <span class="flex items-center gap-1.5 text-muted"><span class="lg-dot" style="width:9px;height:9px;background:{dot(c.opwek)};box-shadow:0 0 0 {ring(c.opwek)}px var(--lux-text-muted)"></span>{tf('map.readout.feedinLabel', { state: lbl(c.opwek) })}{c.cap_op != null ? tf('map.readout.capMw', { used: Math.round(c.ben_op), cap: Math.round(c.cap_op) }) + (c.wacht_op ? tf('map.readout.queueMw', { mw: Math.round(c.wacht_op) }) : '') : ''}</span>
        <span class="text-faint">{t('map.readout.nbnlSource')}</span>
      {:else if selected.storing}
        {@const s = selected.storing}
        <div class="flex items-start justify-between gap-2">
          <span class="font-heading font-semibold text-text">{tf('map.readout.postcodeArea', { pc4: s.pc4 })}</span>
          <button type="button" onclick={() => (selected = null)} aria-label={t('common.close')} class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text">✕</button>
        </div>
        <!-- Storingen-ramp (dataviz palette 5) + ringdikte als tweede cue; het aantal staat er ook in cijfers. -->
        <span class="flex items-center gap-1.5 text-muted"><span class="lg-dot" style="width:9px;height:9px;background:{s.n12 >= 10 ? 'var(--dv-outage-high)' : s.n12 >= 5 ? 'var(--dv-outage-mid)' : s.n12 >= 1 ? 'var(--dv-outage-low)' : 'var(--dv-load-unknown)'};box-shadow:0 0 0 {s.n12 >= 10 ? 2.6 : s.n12 >= 5 ? 1.6 : s.n12 >= 1 ? 0.8 : 0}px var(--lux-text-muted)"></span>{tf(s.n12 === 1 ? 'map.readout.outageLineOne' : 'map.readout.outageLine', { n12: s.n12, ntot: s.ntot })}</span>
        <span class="text-faint">{t('map.readout.outageSource')}</span>
      {:else if selected.feeder}
        {@const f = selected.feeder}
        {@const lvlLabel = t(f.level === 'LV' ? 'map.readout.feederLv' : f.level === 'MS' ? 'map.readout.feederMv' : 'map.readout.feederHv')}
        <div class="flex items-start justify-between gap-2">
          <span class="font-heading font-semibold text-text">{f.naam || f.trafo_id || '—'}</span>
          <button type="button" onclick={clearSelection} aria-label={t('common.close')} class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text">✕</button>
        </div>
        <span class="flex items-center gap-1.5 text-muted"><span class="lg-sw" style="background:{feederVar(f.level)};opacity:0.8"></span>{lvlLabel}</span>
        <span class="text-muted">{tf('map.readout.feederBuildings', { n: f.n_panden })}{f.level === 'MS' ? tf('map.readout.feederLvCount', { n: f.n_lv }) : f.level === 'HV' ? tf('map.readout.feederMvCount', { n: f.n_ms }) : ''}</span>
        {#if f.level === 'LV'}<span class="text-faint">{tf('map.readout.hierarchyPrefix', { state: t(f.zeker ? 'map.readout.hierarchyCertain' : 'map.readout.hierarchyEstimated') })}{f.reached_tennet ? '' : t('map.readout.noTennet')}</span>{/if}
        <span class="text-faint">{t('map.readout.feederShape')}</span>
      {:else}
      <div class="flex items-start justify-between gap-2">
        <span class="font-heading font-semibold text-text">{selected.st}{selected.name ? ` — ${selected.name}` : ''}</span>
        <button type="button" onclick={clearSelection} aria-label={t('common.close')} class="grid h-5 w-5 place-items-center rounded-full text-muted transition hover:bg-border hover:text-text">✕</button>
      </div>
      {#if selected.ratio != null}
        <!-- Trafo-belasting: dezelfde ramp én dezelfde ringdikte-stap als de stations op de kaart (kopie 5 van 5). -->
        <span class="mt-1 flex items-center gap-1.5 text-muted"><span class="lg-dot" style="width:8px;height:8px;background:{selected.ratio >= 1 ? 'var(--dv-load-over)' : selected.ratio >= 0.8 ? 'var(--dv-load-high)' : selected.ratio >= 0.6 ? 'var(--dv-load-mid)' : 'var(--dv-load-low)'};box-shadow:0 0 0 {selected.ratio >= 1 ? 2.6 : selected.ratio >= 0.8 ? 1.8 : selected.ratio >= 0.6 ? 1.2 : 0.6}px var(--lux-text-muted)"></span>{tf('map.readout.trafoLoad', { pct: Math.round(selected.ratio * 100), peak: Math.max(selected.afn || 0, selected.ter || 0), kva: selected.kva })} <span class="text-faint">{t('map.readout.estimated')}</span></span>
      {:else}
        <span class="text-faint">{t('map.readout.noTrafoData')}</span>
      {/if}
      <span class="text-faint">{t('map.readout.clickToClear')}</span>
      {/if}
    </div>
  </div>
{/if}

<style>
  .map { position: absolute; inset: 0; width: 100%; height: 100%; }
  /* Eén getal voor 'hangt onder de kop' — zie --lux-header-offset in lux-tokens.css. */
  .readout-dock { top: var(--lux-header-offset); }

  /* ── Z3 — ZOOM RECHTSONDER IN DE KAART ─────────────────────────────────────────────────────────────
     MapLibre hangt zijn knoppen in de hoek van de KAARTCONTAINER, en die container is hier het hele
     venster: de kaart ligt full-bleed onder de zwevende rails. Zonder correctie zou de zoomknop dus
     achter de resultatenrail verdwijnen. Deze regels schuiven de hoek naar de rand van de ZICHTBARE
     kaart, met dezelfde getallen die de linkerkant al gebruikt (--lux-dock-*-clear, benoemd door de
     skeleton-unit). Onder lg stapelt de app en valt de hoek terug op de vensterrand.
     De attributie zit in dezelfde hoek en schuift mee — die stond tot nu toe achter de rail. */
  .map :global(.maplibregl-ctrl-bottom-right) { right: var(--lux-space-3); bottom: var(--lux-space-3); }
  @media (min-width: 1024px) { .map :global(.maplibregl-ctrl-bottom-right) { right: var(--lux-dock-right-clear); } }
  /* Vanaf 1700px is de rechterrail 600px (--lux-rail-right-w-wide), dus schuift de hoek mee. */
  @media (min-width: 1700px) {
    .map :global(.maplibregl-ctrl-bottom-right) { right: calc(var(--lux-rail-right-w-wide) + 2 * var(--lux-zone-gap)); }
  }
  /* Vorm EN kleur van het origineel: één verticale pil, donkerteal gevuld, met witte + en - erin
     (screenshots-anylogic\chrome_qj2sOwbncI.png, rechtsonder in de kaart). Dit was gat 10 van de
     demo-notitie: de vulling stond nog wit, omdat MapLibre zijn + en - als donkergrijze
     ACHTERGROND-SVG tekent (fill='%23333' in maplibre-gl.css) en die kun je niet met `color`
     omkleuren. Nu doen we precies wat dat gat als prijs noemde — de twee iconen vervangen: dezelfde
     twee paden als MapLibre's eigen iconen, in wit, meegeleverd als data-URI zodat er geen extra
     bestand en geen netwerkverzoek bijkomt. De hex staat hier letterlijk omdat een CSS-variabele niet
     ín een url() past; #007e84 is --lux-brand-teal, thema-onafhankelijk, en wit erop meet 4,87:1 (AA).
     De regels staan binnen `.map`, dus ze winnen op specificiteit van MapLibre's eigen regel; zijn
     forced-colors-varianten (hoog-contrastmodus van het besturingssysteem) laten we met rust. */
  .map :global(.maplibregl-ctrl-group) {
    background: var(--lux-brand-teal);
    border: 1px solid var(--lux-brand-teal);
    border-radius: var(--lux-radius-full);
    box-shadow: none;
    overflow: hidden;
  }
  .map :global(.maplibregl-ctrl-group button) { width: 32px; height: 32px; }
  /* Scheidingslijntje tussen + en -: MapLibre zet daar #ddd, wat op teal een grijze streep is. */
  .map :global(.maplibregl-ctrl-group button + button) { border-top: 1px solid rgba(255, 255, 255, 0.4); }
  .map :global(.maplibregl-ctrl-group button:not(:disabled):hover) { background-color: var(--lux-accent-fill-hover); }
  .map :global(.maplibregl-ctrl button.maplibregl-ctrl-zoom-in .maplibregl-ctrl-icon) {
    background-image: url("data:image/svg+xml;charset=utf-8,%3Csvg xmlns='http://www.w3.org/2000/svg' width='29' height='29' fill='%23ffffff' viewBox='0 0 29 29'%3E%3Cpath d='M14.5 8.5c-.75 0-1.5.75-1.5 1.5v3h-3c-.75 0-1.5.75-1.5 1.5S9.25 16 10 16h3v3c0 .75.75 1.5 1.5 1.5S16 19.75 16 19v-3h3c.75 0 1.5-.75 1.5-1.5S19.75 13 19 13h-3v-3c0-.75-.75-1.5-1.5-1.5'/%3E%3C/svg%3E");
  }
  .map :global(.maplibregl-ctrl button.maplibregl-ctrl-zoom-out .maplibregl-ctrl-icon) {
    background-image: url("data:image/svg+xml;charset=utf-8,%3Csvg xmlns='http://www.w3.org/2000/svg' width='29' height='29' fill='%23ffffff' viewBox='0 0 29 29'%3E%3Cpath d='M10 13c-.75 0-1.5.75-1.5 1.5S9.25 16 10 16h9c.75 0 1.5-.75 1.5-1.5S19.75 13 19 13z'/%3E%3C/svg%3E");
  }

  /* ── Z3 — "BRONNEN", de ingeklapte bronvermelding rechtsonder ──────────────────────────────────────
     Vervangt de losse attributie-tekst én MapLibre's ⓘ-schakelaar door één knopje (Auke, 26 juli).
     Zelfde hoek als de zoomknop, en meeschuivend met dezelfde dock-getallen, alleen 40 px naar links
     zodat de twee elkaar niet raken. Ingeklapt is het alleen het woord; open is het een LIJST, één regel
     per bron. Het woord staat er als echte tekst (geen icoon), zodat het ook zonder kleur of vorm te lezen
     is en een schermlezer het voorleest. */
  .mapsrc {
    /* MapLibre stapelt zijn zoomknop in dezelfde hoek. Die stapel is GEMETEN 44 px breed (de pil van 34 px
       plus zijn eigen marge van 10 px; 26 juli, venster 1600x1000), dus 44 + 12 px tussenruimte zet dit
       knopje er netjes naast in plaats van eroverheen. Eén getal, drie regels — het schuift met de hoek mee. */
    --mapsrc-clear: 56px;
    position: absolute;
    bottom: var(--lux-space-3);
    right: calc(var(--lux-space-3) + var(--mapsrc-clear));
    z-index: 12;
  }
  @media (min-width: 1024px) {
    .mapsrc { right: calc(var(--lux-dock-right-clear) + var(--mapsrc-clear)); }
  }
  @media (min-width: 1700px) {
    .mapsrc { right: calc(var(--lux-rail-right-w-wide) + 2 * var(--lux-zone-gap) + var(--mapsrc-clear)); }
  }
  /* Ingeklapt: hetzelfde pilvormige knopje als de andere kaartbedieningen. --lux-cta-bg (#efefef) met de
     merkzwarte inkt #1d1d1b is thema-onafhankelijk, dus dit blijft leesbaar boven een donkere ondergrond,
     een luchtfoto én de PDOK-grijskaart. Contrast 14.7:1, berekend uit die twee tokenwaarden. */
  .mapsrc__btn {
    display: inline-flex; align-items: center; gap: var(--lux-space-1);
    padding: 3px var(--lux-space-2);
    border: 1px solid var(--lux-border-strong);
    border-radius: var(--lux-radius-full);
    background: var(--lux-cta-bg);
    color: var(--lux-canvas-petrol-ink);
    font-size: var(--lux-text-xs);
    line-height: 1.3;
    cursor: pointer;
  }
  .mapsrc__btn:hover { border-color: var(--lux-accent-fill); }
  /* Open/dicht draagt DRIE cues naast de kleur: het driehoekje draait, het woord krijgt vet, en de lijst
     verschijnt. Nooit alleen een kleurverschil (Auke is kleurenblind). */
  .mapsrc__caret { display: inline-flex; transition: transform var(--lux-transition); }
  .mapsrc__btn[aria-expanded='true'] { font-weight: 700; }
  .mapsrc__btn[aria-expanded='true'] .mapsrc__caret { transform: rotate(180deg); }
  .mapsrc__list {
    list-style: none;
    margin: 0 0 var(--lux-space-1);
    padding: var(--lux-space-2);
    max-width: min(320px, 60vw);
    max-height: 40vh;
    overflow-y: auto;
    border: 1px solid var(--lux-border-strong);
    border-radius: var(--lux-radius-sm);
    background: var(--lux-cta-bg);
    color: var(--lux-canvas-petrol-ink);
    font-size: var(--lux-text-xs);
    line-height: 1.35;
  }
  .mapsrc__list li + li { margin-top: var(--lux-space-1); }
  /* De links die een bron zelf meebrengt (MapLibre levert HTML) moeten zichtbaar links blijven. */
  .mapsrc__list :global(a) { color: inherit; text-decoration: underline; }

  /* Alleen de swatches die het lees-uit-paneel hierboven gebruikt; de volledige legenda-set staat nu in App.svelte.
     De stip draagt de klasse in TWEE cues: de vulling (dataviz-palet) en de ringdikte (box-shadow, per rij
     gezet) — dezelfde ringdikte-stap die de kaartlagen gebruiken. */
  .lg-dot { display: inline-block; border-radius: var(--lux-radius-full); flex: none; }
  /* corner-audit: exempt — map legend swatch, 12x10px. Too small for the house shape (A-35) to read
     as anything but a rendering fault, and its shape is a meaning cue that must match the other rows. */
  .lg-sw { display: inline-block; width: 12px; height: 10px; border-radius: 2px; opacity: 0.55; flex: none; }
</style>
