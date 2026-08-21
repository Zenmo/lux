// roofs.js — 3D+ : echte LoD2.2-daken (3D BAG) als three.js-laag in de MapLibre-kaart zelf.
//
// Faithful port van de flex-lab bagThree-laag, aangepast aan onze eigen GLB-conventie: de GLB
// (data/layers/bag/build/build_area_roofs.py) staat in LOKALE meters t.o.v. een anker (gebied-
// centroïde), z-up = (east, north, up), vloer op 0. De custom-layer plaatst dat anker op maaiveld
// (mercator) en schaalt meters->mercator; (east,north,up) -> (+x, -y, +z) want mercator-y loopt
// naar het zuiden. MapLibre-5-recept: projectie = args.defaultProjectionData.mainMatrix.
//
// Faalt veilig: ontbreekt de GLB/meta (of three), dan geeft showRoofs() `false` terug en valt het
// 3D+-aanzicht in MapView.svelte netjes terug op de 3D-extrusie.
//
//   showRoofs(map, dataset, kleur) -> Promise<boolean>   // true als de daken echt gemount zijn
//   hideRoofs(map) -> void
//   setRoofSun(map, sun) -> boolean                      // aim + colour the light; see THE SUN below
//   setRoofFootprints(map, footprints) -> boolean        // (her)bouw de driehoek->pand-koppeling
//   setRoofColors(map, spec) -> boolean                  // per-pand kleur; see THE KAARTLAAG IN 3D+ below
//
// ── DE KAARTLAAG IN 3D+ (21 aug) ────────────────────────────────────────────────────────────────────
// Deze laag droeg één materiaal met één kleur voor alle panden samen, en 3D+ zet de MapLibre-extrusie
// (die de kaartlaagkleur wél droeg) op dekking 0. Gevolg: koos je een kaartlaag, dan kleurden 2D en 3D
// mee en bleef 3D+ overal LUX-teal. `setRoofColors()` geeft elk pand zijn eigen kleur via een
// VERTEX-KLEUR-attribuut op dezelfde ene mesh — één draw call, geen materiaal per pand.
//
// WELKE DRIEHOEK BIJ WELK PAND HOORT, staat niet in de GLB: de export is één naamloze, samengevoegde
// mesh (bedrijventerrein: 11.978 driehoeken, 1 mesh, 0 namen). Samenhangende componenten helpen niet —
// panden die tegen elkaar aan staan delen wandpunten en smelten samen (99 componenten voor 150 panden).
// Daarom koppelt `preparePaint()` elke driehoek aan een BAG-voetafdruk op positie: zwaartepunt in
// lokale meters, eerst de voetafdruk die hem bevat, anders de dichtstbijzijnde rand binnen 6 m (dat
// vangt de wanden en de dakoverstek, die net buiten de voetafdruk vallen). Gemeten 21 aug:
// bedrijventerrein 99,4 % van de driehoeken toegewezen aan 150 panden, woonwijk 100 % aan 654 panden.
// Wat niet toegewezen raakt, houdt de terugvalkleur — nooit stilzwijgend de kleur van een buurpand.
//
// DE VOETAFDRUKKEN KOMEN APART BINNEN, NIET VIA showRoofs(). Ze zitten in een statische geojson die
// ASYNCHROON laadt: bij een gebiedswissel staat de nieuwe GLB er eerder dan de nieuwe voetafdrukken, en
// een koppeling die op dat moment gebouwd wordt haalt 0 %. Vandaar `setRoofFootprints()`, dat de laatste
// stand onthoudt én een al gemonteerde mesh opnieuw koppelt. Dat scheelt ook een tweede reden: zou
// showRoofs() de voetafdrukken als argument nemen, dan hangt MapView's aanzicht-effect óók aan
// `buildings` en start een gebiedswissel TWEE mounts tegelijk — waarvan de trager afgeronde de laag van
// de ander weer opruimt. `mountSeq` hieronder dekt de rest van die race af.
//
// ── THE SUN (26 Jul) ───────────────────────────────────────────────────────────────────────────────
// This layer used to carry a light nailed to `position(-0.55, 0.67, 0.5)`. In the model's own axes
// (east, north, up) that is elevation 30°, azimuth 320.6° — a sun standing high in the NORTH-WEST,
// which at 52.5° N never happens: in high summer the sun only reaches azimuth ~310° at the instant it
// sets, at elevation 0. It was a styling choice, not a position. `setRoofSun()` replaces it with a
// real one, computed per moment in lib/map/solar.js and shaped into a look in lib/map/sunLight.js;
// MapView owns the clock and pushes both. Because the whole scene lives in the model's axes, an
// azimuth measured from north clockwise converts with three lines and no mirroring.
//
// NO REPAINT LOOP, STILL. render() below deliberately does not call triggerRepaint(); a moving sun
// needs new frames, so setRoofSun() asks for EXACTLY ONE frame per change. Nothing is playing =
// nothing is requested, which is what keeps the documented flicker and battery drain away.
import maplibregl from 'maplibre-gl'

// three.js is zwaar (~600 kB) en alleen nodig voor 3D+ — dus LUI geladen (eigen chunk) pas bij de
// eerste keer dat iemand 3D+ kiest. Zo blijft de eerste paint van de app licht.
/** De id van de dakenlaag. Geëxporteerd omdat MapView moet weten of hij gemonteerd is (zie raiseMarkers). */
export const ROOF_LAYER_ID = 'bag-roofs'
const LAYER_ID = ROOF_LAYER_ID
let curLayer = null
let curDataset = null
let THREE = null
let GLTFLoader = null
// De twee lampen van de gemonteerde laag, zodat de zon per tik opnieuw gericht kan worden zonder de
// laag aan te raken; en de laatst gezette zon, zodat 3D+ ALTIJD op de stand van de klok mount (je
// zet 3D+ aan om 21:00 en de daken komen op met een avondzon, niet met een middagzon).
let curLights = null
let lastSun = null
// De gemonteerde mesh + de driehoek->pand-koppeling, zodat een kaartlaagwissel alleen nog het kleur-
// attribuut hoeft te overschrijven (de koppeling zelf kost werk en verandert niet zolang het gebied
// hetzelfde is). `lastColorSpec` onthoudt de laatste kleuropdracht zodat 3D+ ook na een hermontage
// meteen in de kleuren van de actieve kaartlaag opkomt, net als de zon hierboven.
let curPaint = null      // { mesh, pandIds: string[], vertPand: Int32Array, colorAttr }
let curAnchor = null     // het anker van de gemonteerde GLB, nodig om opnieuw te koppelen
let curFootprints = null // laatst bekende BAG-voetafdrukken (FeatureCollection), ook vóór de mount
let lastColorSpec = null // { colors: Record<pandid, hex>|null, fallback: hex }
// Volgnummer van de mount. showRoofs() is async (meta + GLB), dus twee snel opeenvolgende aanroepen —
// gebied wisselen terwijl 3D+ aanstaat — lopen door elkaar. Alleen de LAATSTE mag nog iets doen: een
// oudere die daarna terugkomt stopt, en ruimt zeker niet de laag van de nieuwere op.
let mountSeq = 0
// Alleen gebruikt als niemand ooit een zon heeft gezet (MapView doet dat bij elke kaart-load): zon
// in het zuiden op 45°, een stand die op deze breedte tussen maart en september echt voorkomt.
const FALLBACK_SUN = { azimuth: 180, elevation: 45, ambientHex: '#ffffff', ambientIntensity: 1.7, sunHex: '#fff6ea', sunIntensity: 1.3 }

async function ensureThree() {
  if (THREE) return
  const [t, g] = await Promise.all([import('three'), import('three/examples/jsm/loaders/GLTFLoader.js')])
  THREE = t
  GLTFLoader = g.GLTFLoader
}

/**
 * Monteer de daken van één gebied.
 *
 * MAG ZO VAAK AANGEROEPEN WORDEN ALS NODIG. MapView's aanzicht-effect draait bij een gebiedswissel
 * MEERDERE keren — het leest `dataset` én `loaded`, en die bewegen dan allebei — dus overlappende
 * aanroepen zijn de norm, niet de uitzondering. Twee dingen maken dat onschadelijk:
 *  1. GEEN hideRoofs() vooraf. Dat was de bron van het lege 3D+ na een gebiedswissel: de oude laag ging
 *     er meteen af, waarna er secondenlang niets stond én elke laat binnenkomende aanroep via `mountSeq`
 *     de laag van zijn opvolger sloopte. De wissel gebeurt nu pas als de nieuwe geometrie klaar is.
 *  2. `mountSeq`: alleen de LAATSTE aanroep mag de kaart aanraken. Een oudere die daarna terugkomt
 *     haakt af zonder iets te verwijderen.
 * Bewust GÉÉN samenvoegen van gelijke aanroepen tot één belofte: dat kostte een extra stuk staat dat
 * bij precies de verkeerde volgorde bleef hangen, waarna élke volgende aanroep die dode belofte kreeg
 * en 3D+ nooit meer opkwam. Twee keer laden is verspilling; nooit meer laden is een bug.
 */
export async function showRoofs(map, dataset, kleur) {
  if (!map) return false
  if (curLayer && curDataset === dataset && map.getLayer(LAYER_ID)) return true // al aan voor dit gebied
  const my = ++mountSeq
  try {
    await ensureThree()
    if (my !== mountSeq) return false
    const meta = await fetch(`data/${dataset}.roofs.meta.json`, { cache: 'no-store' }).then((r) => (r.ok ? r.json() : null))
    if (!meta || !meta.anchor_lnglat) return false
    if (my !== mountSeq) return false
    const gltf = await new GLTFLoader().loadAsync(`data/${dataset}.roofs.glb`)
    if (my !== mountSeq) return false   // een nieuwere mount is begonnen; deze laat de kaart met rust
    const group = gltf.scene

    // Materiaal: dubbelzijdig (een omgedraaid vlak wordt nooit een zwart gat), + dakranden
    // (EdgesGeometry, vouwen >= 30°) voor de scherpe LoD2.2-look. Harde vlaknormalen = de kartelige daken.
    //
    // KLEUR ZIT NU IN DE PUNTEN, NIET IN HET MATERIAAL. `vertexColors` vermenigvuldigt de puntkleur met
    // `material.color`, dus die moet WIT zijn — anders zou elke pandkleur er nog eens doorheen getint
    // worden. De meegegeven `kleur` is voortaan de TERUGVALKLEUR (geen kaartlaag = alles LUX-accent).
    const mat = new THREE.MeshLambertMaterial({ color: 0xffffff, vertexColors: true, side: THREE.DoubleSide, transparent: true, opacity: 0.92, depthWrite: true })
    const edgeMat = new THREE.LineBasicMaterial({ color: 0x0b0f15 })
    let mesh = null
    group.traverse((o) => {
      if (!o.isMesh) return
      const g = o.geometry.toNonIndexed()
      g.computeVertexNormals()
      o.geometry = g
      o.material = mat
      o.add(new THREE.LineSegments(new THREE.EdgesGeometry(g, 30), edgeMat))
      if (!mesh) mesh = o
    })
    // Puntkleuren + de driehoek->pand-koppeling, met de voetafdrukken die op DIT moment bekend zijn.
    // Zijn dat er nog geen (of nog die van het vorige gebied), dan zet `setRoofFootprints()` het recht
    // zodra de juiste binnen zijn. Faalt de koppeling helemaal, dan blijft alles één vlakke kleur —
    // precies wat 3D+ hiervoor deed.
    curAnchor = meta.anchor_lnglat
    curPaint = mesh ? preparePaint(mesh, curAnchor, curFootprints) : null
    if (typeof window !== 'undefined' && window.__zeroRoofs) window.__zeroRoofs.dataset = dataset
    applyColorSpec(lastColorSpec ?? { colors: null, fallback: kleur || '#007e84' })

    if (my !== mountSeq) return false   // laatste kans om af te haken vóór we de kaart aanraken
    dropLayer(map)                      // pas nu de vorige weg — zonder mountSeq-bump: dit Ís de nieuwe mount
    curLayer = makeLayer(meta.anchor_lnglat, group)
    // ACHTERAAN, dus BOVEN de kabellijnen, de congestie- en storingsvlakken (die worden later toegevoegd
    // en staan daarom bovenaan de stapel). Dat moet ook: het zijn grondvlakken, die horen niet over een
    // gebouw heen. De PUNT-lagen moeten er juist wél overheen; MapView tilt ze na deze mount weer op.
    map.addLayer(curLayer)
    curDataset = dataset
    return true
  } catch (e) {
    if (my !== mountSeq) return false   // afgekapt door een nieuwere mount: niet zijn laag opruimen
    console.error('roofs.js: 3D+ daken laden faalde —', e)
    // Opruimen: onAdd kan al halverwege zijn geweest (het maakt de lampen aan vóór de renderer, en
    // juist die renderer valt om als de WebGL-context weg is). Blijven die lampen staan, dan denkt
    // setRoofSun dat er iets te verlichten is en vraagt hij frames voor een laag die er niet is.
    hideRoofs(map)
    return false
  }
}

/** Alleen de laag uit de kaart halen — zonder de lopende mount af te kappen. */
function dropLayer(map) {
  if (curLayer && map && map.getLayer(LAYER_ID)) { try { map.removeLayer(LAYER_ID) } catch { /* ignore */ } }
  curLayer = null
  curDataset = null
}

export function hideRoofs(map) {
  mountSeq++        // kap een lopende showRoofs() af: die mag hierna niets meer monteren
  dropLayer(map)
  curLights = null   // de lampen horen bij de verwijderde laag; lastSun blijft, voor de volgende mount
  curPaint = null    // idem: de mesh is weg, maar lastColorSpec/curFootprints blijven voor de volgende mount
  curAnchor = null
}

/**
 * Geef de dakenlaag de BAG-voetafdrukken van het huidige gebied. Onthoudt ze altijd (ook als 3D+ nog niet
 * aanstaat, zodat de volgende mount ze meteen heeft) en herbouwt de koppeling van een al gemonteerde mesh.
 * MapView roept dit bij elke wissel van de statische pandenlaag; op een gebiedswissel is dat precies wat
 * de eerste, met de oude voetafdrukken gebouwde koppeling rechtzet.
 * Geeft `false` terug als er niets gemonteerd is — dan is er alleen onthouden, en dat is geen fout.
 */
export function setRoofFootprints(map, footprints) {
  curFootprints = footprints
  if (!curPaint?.mesh || !curAnchor || !THREE) return false
  curPaint = preparePaint(curPaint.mesh, curAnchor, footprints)
  applyColorSpec(lastColorSpec ?? { colors: null, fallback: '#007e84' })
  map?.triggerRepaint()
  return true
}

/**
 * Kleur de 3D+-daken per pand. `spec` = { colors, fallback }:
 *  • `colors` — pandid -> CSS-kleur (elk formaat dat THREE.Color leest; onze tokens zijn hex). Alles
 *    wat er niet in staat — een pand zonder klasse, of een driehoek die aan géén voetafdruk te koppelen
 *    was — krijgt `fallback`. `null` betekent: geen kaartlaag, dus alles `fallback`.
 *  • `fallback` — de kleur voor precies die gevallen (LUX-accent zonder kaartlaag, de onbekend-kleur
 *    van de stijlgids met kaartlaag).
 * Geeft `false` terug als 3D+ niet gemonteerd is (2D/3D, of de GLB ontbreekt) — de opdracht wordt dan
 * wel ONTHOUDEN, zodat de volgende mount meteen goed opkomt.
 */
export function setRoofColors(map, spec) {
  if (!spec) return false
  lastColorSpec = spec
  if (!applyColorSpec(spec)) return false
  map?.triggerRepaint()   // één frame, net als setRoofSun — geen lus
  return true
}

/** Schrijft `spec` in het kleurattribuut van de gemonteerde mesh. false = niets gemonteerd. */
function applyColorSpec(spec) {
  if (!curPaint || !THREE) return false
  const { pandIds, vertPand, colorAttr } = curPaint
  if (typeof window !== 'undefined' && window.__zeroRoofs) {
    window.__zeroRoofs.colored = spec.colors ? Object.keys(spec.colors).length : 0
    window.__zeroRoofs.fallback = spec.fallback
  }
  const arr = colorAttr.array
  const c = new THREE.Color()
  // Één Color-object per PAND, niet per punt: een gebied met 50.000 driehoekpunten zou anders 50.000
  // keer dezelfde CSS-string ontleden. `null` in de tabel = dit pand valt terug.
  const fallback = new THREE.Color()
  fallback.set(spec.fallback || '#007e84')
  const rgb = pandIds.map((pid) => {
    const hex = spec.colors ? spec.colors[pid] : null
    if (!hex) return null
    c.set(hex)
    return [c.r, c.g, c.b]
  })
  for (let v = 0; v < vertPand.length; v++) {
    const p = vertPand[v]
    const t = p >= 0 ? rgb[p] : null
    if (t) { arr[v * 3] = t[0]; arr[v * 3 + 1] = t[1]; arr[v * 3 + 2] = t[2] }
    else { arr[v * 3] = fallback.r; arr[v * 3 + 1] = fallback.g; arr[v * 3 + 2] = fallback.b }
  }
  colorAttr.needsUpdate = true
  return true
}

/**
 * Richt en verkleur de zon van de 3D+-daken. `sun` = { azimuth, elevation (graden), ambientHex,
 * ambientIntensity, sunHex, sunIntensity } — precies wat sunLight.js' `roof`-blok teruggeeft plus de
 * twee hoeken uit solar.js. Azimut wordt gemeten VANAF NOORD, KLOKSGEWIJS.
 * Geeft `false` terug als 3D+ niet gemonteerd is (2D/3D, of de GLB ontbreekt) — dan is er niets te
 * verlichten en is dat geen fout.
 */
export function setRoofSun(map, sun) {
  if (!sun) return false
  lastSun = sun
  if (!curLights || !THREE) return false
  applySunToLights(curLights, sun)
  // ÉÉN frame, geen lus. MapLibre tekent alle lagen (ook custom) in die ene frame opnieuw, dus de
  // daken staan meteen in het nieuwe licht; is er niets veranderd, dan wordt er niets gevraagd.
  map?.triggerRepaint()
  return true
}

function applySunToLights({ amb, dir }, sun) {
  amb.color.set(sun.ambientHex)
  amb.intensity = sun.ambientIntensity
  dir.color.set(sun.sunHex)
  dir.intensity = sun.sunIntensity
  // (east, north, up) = (x, y, z) in dit model, dus: azimut vanaf noord kloksgewijs, hoogte erboven.
  // three.js laat een DirectionalLight schijnen VAN `position` NAAR de oorsprong, dus dit is de
  // richting waarin de zon STAAT — dezelfde betekenis die de oude vaste vector had.
  const el = (sun.elevation * Math.PI) / 180
  const az = (sun.azimuth * Math.PI) / 180
  dir.position.set(Math.cos(el) * Math.sin(az), Math.cos(el) * Math.cos(az), Math.sin(el))
}

// ── DRIEHOEK -> BAG-PAND ──────────────────────────────────────────────────────────────
// De GLB staat in LOKALE METERS t.o.v. het anker: x = oost, y = noord (zie de kop). De voetafdrukken
// komen als GeoJSON in graden binnen, dus die gaan hier één keer naar dezelfde lokale meters — dan is
// "binnen 6 m" ook echt 6 meter en niet 6 graden. Op deze schaal (één bedrijventerrein, één wijk) is de
// vlakke benadering rond het anker ruim nauwkeurig genoeg; het gaat om welk pand het dichtst bij is,
// niet om landmeten.
const MERCATOR_R = 6371008.8
const M_PER_DEG_LAT = (2 * Math.PI * MERCATOR_R) / 360
/** Hoe ver buiten een voetafdruk een driehoek nog bij dat pand mag horen (wanden, dakoverstek). */
const SNAP_M = 6
/** Celmaat van het zoekrooster, in meters. */
const CELL_M = 40

/**
 * Bouwt het kleurattribuut van de mesh + de punt->pand-tabel.
 * Geeft { mesh, pandIds, vertPand, colorAttr } terug; `vertPand[v] = -1` als punt v aan geen enkele
 * voetafdruk te koppelen was.
 */
function preparePaint(mesh, anchorLngLat, footprints) {
  const posAttr = mesh.geometry.getAttribute('position')
  const n = posAttr.count
  const colorAttr = new THREE.BufferAttribute(new Float32Array(n * 3), 3)
  mesh.geometry.setAttribute('color', colorAttr)
  const rings = ringsInLocalMeters(anchorLngLat, footprints)
  const vertPand = new Int32Array(n).fill(-1)
  if (!rings.length) return { mesh, pandIds: [], vertPand, colorAttr }

  const grid = new Map()
  const cellKey = (gx, gy) => `${gx}|${gy}`
  rings.forEach((r, i) => {
    for (let gx = Math.floor((r.x0 - SNAP_M) / CELL_M); gx <= Math.floor((r.x1 + SNAP_M) / CELL_M); gx++) {
      for (let gy = Math.floor((r.y0 - SNAP_M) / CELL_M); gy <= Math.floor((r.y1 + SNAP_M) / CELL_M); gy++) {
        const k = cellKey(gx, gy)
        const list = grid.get(k)
        if (list) list.push(i); else grid.set(k, [i])
      }
    }
  })

  const pos = posAttr.array
  // Per DRIEHOEK beslissen (drie punten van hetzelfde vlak horen bij hetzelfde pand), dus in stappen van 3.
  for (let t = 0; t + 2 < n; t += 3) {
    const x = (pos[t * 3] + pos[(t + 1) * 3] + pos[(t + 2) * 3]) / 3
    const y = (pos[t * 3 + 1] + pos[(t + 1) * 3 + 1] + pos[(t + 2) * 3 + 1]) / 3
    const hit = ringAt(x, y, rings, grid, cellKey)
    if (hit >= 0) { vertPand[t] = hit; vertPand[t + 1] = hit; vertPand[t + 2] = hit }
  }
  // Debug-handle naast window.__zeroMap / __zeroOverlay / __zeroSun: WebGL-screenshots bevriezen, dus
  // de koppelingsgraad is alleen zo controleerbaar. Wat hier staat is precies wat de kleuring gebruikt.
  if (typeof window !== 'undefined') {
    let assigned = 0
    for (let v = 0; v < vertPand.length; v += 3) if (vertPand[v] >= 0) assigned++
    const tri = Math.floor(n / 3)
    window.__zeroRoofs = { rings: rings.length, triangles: tri, assigned, unassigned: tri - assigned }
  }
  return { mesh, pandIds: rings.map((r) => r.pandid), vertPand, colorAttr }
}

/** De voetafdrukken als ringen in lokale meters, met hun omhullende doos erbij. */
function ringsInLocalMeters(anchorLngLat, footprints) {
  const [lng0, lat0] = anchorLngLat
  const mPerDegLng = M_PER_DEG_LAT * Math.cos((lat0 * Math.PI) / 180)
  const out = []
  for (const f of footprints?.features ?? []) {
    const pandid = String(f.properties?.pandid ?? '')
    const g = f.geometry
    if (!pandid || !g) continue
    // Alleen de BUITENRING per vlak: een binnenhof verandert niets aan bij welk pand een dak hoort.
    const outer = g.type === 'Polygon' ? [g.coordinates?.[0]]
      : g.type === 'MultiPolygon' ? (g.coordinates ?? []).map((p) => p?.[0])
      : []
    for (const ring of outer) {
      if (!ring || ring.length < 3) continue
      const xs = new Float64Array(ring.length), ys = new Float64Array(ring.length)
      let x0 = Infinity, x1 = -Infinity, y0 = Infinity, y1 = -Infinity
      for (let i = 0; i < ring.length; i++) {
        const x = (ring[i][0] - lng0) * mPerDegLng
        const y = (ring[i][1] - lat0) * M_PER_DEG_LAT
        xs[i] = x; ys[i] = y
        if (x < x0) x0 = x; if (x > x1) x1 = x
        if (y < y0) y0 = y; if (y > y1) y1 = y
      }
      out.push({ pandid, xs, ys, x0, x1, y0, y1 })
    }
  }
  return out
}

/** Welke ring hoort bij (x, y): eerst de ring die hem bevat, anders de dichtste rand binnen SNAP_M. */
function ringAt(x, y, rings, grid, cellKey) {
  const gx0 = Math.floor((x - SNAP_M) / CELL_M), gx1 = Math.floor((x + SNAP_M) / CELL_M)
  const gy0 = Math.floor((y - SNAP_M) / CELL_M), gy1 = Math.floor((y + SNAP_M) / CELL_M)
  let best = -1, bestD = SNAP_M
  for (let gx = gx0; gx <= gx1; gx++) {
    for (let gy = gy0; gy <= gy1; gy++) {
      const list = grid.get(cellKey(gx, gy))
      if (!list) continue
      for (const i of list) {
        const r = rings[i]
        if (x < r.x0 - SNAP_M || x > r.x1 + SNAP_M || y < r.y0 - SNAP_M || y > r.y1 + SNAP_M) continue
        if (x >= r.x0 && x <= r.x1 && y >= r.y0 && y <= r.y1 && pointInRing(x, y, r)) return i
        const d = distToRing(x, y, r)
        if (d < bestD) { bestD = d; best = i }
      }
    }
  }
  return best
}

function pointInRing(x, y, r) {
  const { xs, ys } = r
  let inside = false
  for (let i = 0, j = xs.length - 1; i < xs.length; j = i++) {
    if ((ys[i] > y) !== (ys[j] > y) && x < ((xs[j] - xs[i]) * (y - ys[i])) / (ys[j] - ys[i]) + xs[i]) inside = !inside
  }
  return inside
}

function distToRing(px, py, r) {
  const { xs, ys } = r
  let best = Infinity
  for (let i = 0, j = xs.length - 1; i < xs.length; j = i++) {
    const ax = xs[j], ay = ys[j], bx = xs[i], by = ys[i]
    const dx = bx - ax, dy = by - ay
    const L = dx * dx + dy * dy
    const t = L === 0 ? 0 : Math.max(0, Math.min(1, ((px - ax) * dx + (py - ay) * dy) / L))
    const d = Math.hypot(px - (ax + t * dx), py - (ay + t * dy))
    if (d < best) best = d
  }
  return best
}

function makeLayer(anchorLngLat, group) {
  const mc = maplibregl.MercatorCoordinate.fromLngLat({ lng: anchorLngLat[0], lat: anchorLngLat[1] }, 0)
  const s = mc.meterInMercatorCoordinateUnits()
  return {
    id: LAYER_ID, type: 'custom', renderingMode: '3d',
    onAdd(m, gl) {
      this.camera = new THREE.Camera()
      this.scene = new THREE.Scene()
      // De twee lampen worden hier AANGEMAAKT maar niet meer hier INGESTELD: hun kleur, sterkte en
      // richting komen van setRoofSun(), en de laatst gezette stand wordt meteen toegepast zodat 3D+
      // opkomt op de stand van de klok. Zonder klok: FALLBACK_SUN (zuiden, 45°).
      const amb = new THREE.AmbientLight(0xffffff, 1.7)
      const zon = new THREE.DirectionalLight(0xfff6ea, 1.3)
      curLights = { amb, dir: zon }
      applySunToLights(curLights, lastSun || FALLBACK_SUN)
      this.scene.add(amb)
      this.scene.add(zon)
      this.scene.add(group)
      this.renderer = new THREE.WebGLRenderer({ canvas: m.getCanvas(), context: gl, antialias: true })
      this.renderer.autoClear = false
      this.map = m
    },
    render(gl, args) {
      // model: anker in mercator + meters->mercator-schaal; (east,north,up) -> (+x, -y, +z)
      const model = new THREE.Matrix4()
        .makeTranslation(mc.x, mc.y, mc.z)
        .multiply(new THREE.Matrix4().makeScale(s, -s, s))
      const arr = args && args.defaultProjectionData ? args.defaultProjectionData.mainMatrix : args
      const proj = new THREE.Matrix4().fromArray(arr)
      this.camera.projectionMatrix = proj.multiply(model)
      this.renderer.resetState()
      this.renderer.render(this.scene, this.camera)
      // GEEN this.map.triggerRepaint(): de daken zijn statische geometrie. MapLibre roept render()
      // vanzelf aan bij elke kaart-render (pan/zoom/pitch-animatie); een oneindige repaint-lus 60x/sec
      // was overbodig en gaf een subtiele flikker onder de half-transparante panelen (+ vrat accu).
    },
  }
}
