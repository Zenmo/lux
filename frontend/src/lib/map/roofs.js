// roofs.js — 3D+ : echte LoD2.2-daken als three.js-laag in de MapLibre-kaart zelf.
//
// DE GEOMETRIE KOMT UIT DE ENGINE (`GET /buildings-3d`), niet meer uit een statische GLB. Per pand een
// lijst VLAKKEN, elk een ring van [lat, lon, hoogte_m], plus één anker voor het hele model. Hier worden
// die omgerekend naar LOKALE meters t.o.v. dat anker, z-up = (east, north, up). De custom-layer plaatst
// het anker op maaiveld (mercator) en schaalt meters->mercator; (east,north,up) -> (+x, -y, +z) want
// mercator-y loopt naar het zuiden. MapLibre-5-recept: projectie = args.defaultProjectionData.mainMatrix.
//
// Faalt veilig: levert het gebied geen 3D (of ontbreekt three), dan geeft showRoofs() `false` terug en
// valt het 3D+-aanzicht in MapView.svelte netjes terug op de 3D-extrusie.
//
//   showRoofs(map, dataset, kleur) -> Promise<boolean>   // true als de daken echt gemount zijn
//   hideRoofs(map) -> void
//   setRoofSun(map, sun) -> boolean                      // aim + colour the light; see THE SUN below
//   setRoofColors(map, spec) -> boolean                  // per-pand kleur; see THE KAARTLAAG IN 3D+ below
//
// ── DE KAARTLAAG IN 3D+ (21 aug) ────────────────────────────────────────────────────────────────────
// Deze laag droeg één materiaal met één kleur voor alle panden samen, en 3D+ zet de MapLibre-extrusie
// (die de kaartlaagkleur wél droeg) op dekking 0. Gevolg: koos je een kaartlaag, dan kleurden 2D en 3D
// mee en bleef 3D+ overal LUX-teal. `setRoofColors()` geeft elk pand zijn eigen kleur via een
// VERTEX-KLEUR-attribuut op dezelfde ene mesh — één draw call, geen materiaal per pand.
//
// ── WELKE DRIEHOEK BIJ WELK PAND HOORT (was het moeilijkste deel van dit bestand) ────────────────────
// De oude GLB was één naamloze, samengevoegde mesh (bedrijventerrein: 11.978 driehoeken, 1 mesh, 0
// namen) — glTF is een TEKENformaat en heeft geen plek voor een pand-id. De koppeling werd daarom bij
// elke mount TERUGGEREKEND uit de meetkunde: zwaartepunt van de driehoek in lokale meters, eerst de
// voetafdruk die hem bevat, anders de dichtstbijzijnde rand binnen 6 m. Dat kostte ~120 regels plus een
// zoekrooster, haalde 99,4 % (bedrijventerrein), en hing bovendien aan een APART ladende geojson —
// vandaar een `setRoofFootprints()` die de koppeling naderhand rechtzette en een gebiedswissel-race die
// eigen afdekking nodig had.
//
// Dat is allemaal weg. `/buildings-3d` levert de vlakken PER PAND, dus de koppeling wordt geschreven op
// het moment dat de punten geschreven worden en klopt per definitie — geen heuristiek, geen 0,6 % rest,
// geen tweede bron die op tijd moet zijn.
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
import { getBuildings3d } from '../api.js'

// three.js is zwaar (~600 kB) en alleen nodig voor 3D+ — dus LUI geladen (eigen chunk) pas bij de
// eerste keer dat iemand 3D+ kiest. Zo blijft de eerste paint van de app licht.
/** De id van de dakenlaag. Geëxporteerd omdat MapView moet weten of hij gemonteerd is (zie raiseMarkers). */
export const ROOF_LAYER_ID = 'bag-roofs'
const LAYER_ID = ROOF_LAYER_ID
let curLayer = null
let curDataset = null
let THREE = null
// De twee lampen van de gemonteerde laag, zodat de zon per tik opnieuw gericht kan worden zonder de
// laag aan te raken; en de laatst gezette zon, zodat 3D+ ALTIJD op de stand van de klok mount (je
// zet 3D+ aan om 21:00 en de daken komen op met een avondzon, niet met een middagzon).
let curLights = null
let lastSun = null
// De gemonteerde mesh + de punt->pand-tabel, zodat een kaartlaagwissel alleen nog het kleurattribuut
// hoeft te overschrijven. `lastColorSpec` onthoudt de laatste kleuropdracht zodat 3D+ ook na een
// hermontage meteen in de kleuren van de actieve kaartlaag opkomt, net als de zon hierboven.
let curPaint = null      // { mesh, pandIds: string[], vertPand: Int32Array, colorAttr }
let curAnchor = null     // [lon, lat] van de gemonteerde laag
let lastColorSpec = null // { colors: Record<pandid, hex>|null, fallback: hex }
let curHeights = null    // { [pandid]: nokhoogte_m } van het gemonteerde gebied — zie roofHeights()
// Volgnummer van de mount. showRoofs() is async (één API-call), dus twee snel opeenvolgende aanroepen —
// gebied wisselen terwijl 3D+ aanstaat — lopen door elkaar. Alleen de LAATSTE mag nog iets doen: een
// oudere die daarna terugkomt stopt, en ruimt zeker niet de laag van de nieuwere op.
let mountSeq = 0
// Alleen gebruikt als niemand ooit een zon heeft gezet (MapView doet dat bij elke kaart-load): zon
// in het zuiden op 45°, een stand die op deze breedte tussen maart en september echt voorkomt.
const FALLBACK_SUN = { azimuth: 180, elevation: 45, ambientHex: '#ffffff', ambientIntensity: 1.7, sunHex: '#fff6ea', sunIntensity: 1.3 }

async function ensureThree() {
  if (THREE) return
  // Alleen de kern nog: de GLTFLoader is weg met de GLB, want de geometrie wordt hier zelf opgebouwd.
  THREE = await import('three')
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
export async function showRoofs(map, dataset, kleur, force = false) {
  if (!map) return false
  // Al aan voor dit gebied? Dan is er niets te doen — TENZIJ de aanroeper weet dat de gegevens zelf
  // veranderd zijn. Een scenario kan een aansluiting pauzeren of hervatten, en dan hoort het pand van
  // de kaart te verdwijnen of erop te verschijnen zonder dat iemand het aanzicht aanraakt. De server
  // beslist dat (`isDrawn`), dus de enige manier om het te merken is opnieuw ophalen.
  if (!force && curLayer && curDataset === dataset && map.getLayer(LAYER_ID)) return true
  const my = ++mountSeq
  try {
    await ensureThree()
    if (my !== mountSeq) return false
    const payload = await getBuildings3d(dataset)
    if (my !== mountSeq) return false   // een nieuwere mount is begonnen; deze laat de kaart met rust
    const built = buildGeometry(payload)
    if (!built) return false            // dit gebied heeft geen 3D-geometrie: 3D+ valt terug op de extrusie
    const { group, mesh: builtMesh, pandIds, vertPand, anchor, fanFallbacks, heights } = built

    // Materiaal: dubbelzijdig (een omgedraaid vlak wordt nooit een zwart gat), + dakranden
    // (EdgesGeometry, vouwen >= 30°) voor de scherpe LoD2.2-look. Harde vlaknormalen = de kartelige daken.
    //
    // KLEUR ZIT NU IN DE PUNTEN, NIET IN HET MATERIAAL. `vertexColors` vermenigvuldigt de puntkleur met
    // `material.color`, dus die moet WIT zijn — anders zou elke pandkleur er nog eens doorheen getint
    // worden. De meegegeven `kleur` is voortaan de TERUGVALKLEUR (geen kaartlaag = alles LUX-accent).
    const mat = new THREE.MeshLambertMaterial({ color: 0xffffff, vertexColors: true, side: THREE.DoubleSide, transparent: true, opacity: 0.92, depthWrite: true })
    const edgeMat = new THREE.LineBasicMaterial({ color: 0x0b0f15 })
    builtMesh.material = mat
    builtMesh.add(new THREE.LineSegments(new THREE.EdgesGeometry(builtMesh.geometry, 30), edgeMat))

    // De driehoek->pand-koppeling komt nu UIT DE DATA: elk vlak kwam binnen onder zijn eigen pand-id, dus
    // `vertPand` is al gevuld toen de punten geschreven werden. Wat hier vroeger stond — een koppeling
    // TERUGREKENEN uit de meetkunde, met een zoekrooster en een 6 m-straal, op elke mount opnieuw — is weg.
    curAnchor = anchor
    curHeights = heights
    curPaint = { mesh: builtMesh, pandIds, vertPand, colorAttr: builtMesh.geometry.getAttribute('color') }
    if (typeof window !== 'undefined') {
      window.__zeroRoofs = { dataset, panden: pandIds.length, triangles: vertPand.length / 3, fanFallbacks }
    }
    applyColorSpec(lastColorSpec ?? { colors: null, fallback: kleur || '#007e84' })

    if (my !== mountSeq) return false   // laatste kans om af te haken vóór we de kaart aanraken
    dropLayer(map)                      // pas nu de vorige weg — zonder mountSeq-bump: dit Ís de nieuwe mount
    curLayer = makeLayer(anchor, group)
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
  curPaint = null    // idem: de mesh is weg, maar lastColorSpec blijft voor de volgende mount
  curAnchor = null
  curHeights = null  // geen daken meer, dus ook geen hoogtes om een klikdoel op te bouwen
}

/**
 * NOKHOOGTE PER PAND van het gemonteerde gebied — `{ [pandid]: meters }`, of `null` als 3D+ niet staat.
 *
 * WAAROM DIT BESTAAT. MapLibre's `houses-ext` is in 3D+ het onzichtbare KLIKDOEL onder deze daken: de
 * three.js-laag doet zelf niet aan aanwijzen (geen raycaster), en `houses-fill` staat in 3D uit. Zonder
 * een hoogte om op te extruderen is dat doel er niet en zijn de panden in 3D+ niet meer aan te klikken.
 *
 * De hoogte kwam tot WP1 uit de statische geojson (`h`, van 3DBAG). Die is weg, en `/geo` draagt geen
 * hoogte. Maar `/buildings-3d` doet dat wel — elk punt van elk dakvlak is `[lat, lon, hoogte_m]` — en dat
 * antwoord is in 3D+ per definitie al binnen. Dus geen tweede bron en geen tweede verzoek: de hoogte valt
 * af bij het bouwen van de meetkunde die er toch al doorheen loopt.
 *
 * GEVOLG DAT DE MOEITE WAARD IS OM TE WETEN: het klikdoel bestaat precies voor de panden die ook een dak
 * hebben. Dat is de goede verzameling — een pand zonder dak tekent 3D+ niet, dus valt er ook niets aan te
 * klikken. Maar het betekent óók dat de oude terugval "3D+ zonder daken valt terug op de zichtbare
 * extrusie" niet meer bestaat: geen daken is nu geen hoogtes, en dus een lege 3D+-kaart. Zie WP6a.
 */
export function roofHeights() {
  return curHeights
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

// ── VAN /buildings-3d NAAR EEN MESH ───────────────────────────────────────────────────
// De engine levert per pand een lijst VLAKKEN, elk een ring van [lat, lon, hoogte_m]. Hier worden die
// omgerekend naar de LOKALE METERS waarin de laag tekent (x = oost, y = noord, z = omhoog, oorsprong op
// het anker) en tot driehoeken gemaakt. Op deze schaal — één bedrijventerrein, één wijk — is de vlakke
// benadering rond het anker ruim nauwkeurig genoeg.
const MERCATOR_R = 6371008.8
const M_PER_DEG_LAT = (2 * Math.PI * MERCATOR_R) / 360
// De grondvlakken liggen op hoogte 0, precies op de ondergrond, en dat flikkert (z-fighting). De hele
// stapel gaat daarom een halve meter omlaag — dezelfde `sink_m` die de oude GLB-bouwer al toepaste.
const SINK_M = 0.5
// Ondergrens voor een vlak dat nog getekend wordt. 1 cm2 is ruim onder alles wat een echt bouwdeel kan
// zijn, en ruim boven de ontaarde resten die uit een omtrek-reconstructie komen.
const MIN_SURFACE_M2 = 0.01

/**
 * Bouwt de three.js-geometrie uit het `/buildings-3d`-antwoord.
 *
 * WAAROM DIT MAAR ~40 REGELS IS. Hier stond de duurste code van dit bestand: de GLB was één naamloze
 * driehoekenbrij zonder pand-identiteit, dus werd bij ELKE mount teruggerekend welke driehoek bij welk
 * pand hoorde — punt-in-veelhoek tegen de BAG-voetafdrukken, met een zoekrooster en een 6 m-straal voor
 * de wanden. Dat haalde 99,4 % (bedrijventerrein). Nu komt elk vlak binnen ONDER ZIJN EIGEN pand-id, dus
 * de koppeling wordt geschreven terwijl de punten geschreven worden, en klopt per definitie.
 *
 * Geeft `{ group, mesh, pandIds, vertPand, anchor }` terug, of `null` als dit gebied geen 3D heeft —
 * dan valt 3D+ netjes terug op de MapLibre-extrusie, precies zoals bij een ontbrekende GLB.
 */
function buildGeometry(payload) {
  const buildings = payload?.buildings ?? []
  if (!buildings.length) return null
  const lat0 = payload.anchorLat
  const lon0 = payload.anchorLon
  const mPerDegLon = M_PER_DEG_LAT * Math.cos((lat0 * Math.PI) / 180)

  const positions = []
  const pandIds = []
  const pandOfVertex = []
  // NOKHOOGTE PER PAND, meegenomen terwijl we toch al elk punt langslopen. Niet voor deze laag — die
  // tekent de echte vlakken — maar voor MapLibre's `houses-ext`, die in 3D+ als onzichtbaar KLIKDOEL
  // onder de daken ligt. Zie `roofHeights()` hieronder.
  const heights = {}

  // Eén ring naar lokale meters. Het gesloten laatste punt (gelijk aan het eerste) valt weg: dat hoort
  // niet in een driehoek, en de oor-afknipper hieronder zou het er zelf uit halen — waarmee de indexen
  // die hij teruggeeft niet meer op onze puntenlijst zouden passen.
  const toLocal = (ring) => {
    const closed = ring.length > 3 && samePoint(ring[0], ring[ring.length - 1])
    return (closed ? ring.slice(0, -1) : ring)
      .map((p) => [(p[1] - lon0) * mPerDegLon, (p[0] - lat0) * M_PER_DEG_LAT, p[2] - SINK_M])
  }

  let fanFallbacks = 0
  for (const b of buildings) {
    const surfaces = b?.surfaces ?? []
    if (!surfaces.length) continue
    const pandIndex = pandIds.length
    let wrote = false
    let top = 0
    for (const surface of surfaces) {
      // HET HOOGSTE PUNT, niet een representatieve hoogte. De geojson droeg 3DBAG's eigen `h`, en die is
      // een MAAT VOOR HET DAK — vergeleken over de panden die allebei hebben: mediaan verschil +0,14 m
      // (bedrijventerrein) en +0,02 m (woonwijk), dus voor gewone panden hetzelfde getal. Ze lopen uiteen
      // op panden met een uitsteeksel: 0505100000063930 heeft 60 vlakken met mediaan 6,8 m en top 18,0 m,
      // waar 3DBAG 6,9 m zei. Voor een KLIKDOEL wint de top: een doel dat op 6,9 m ophoudt laat het stuk
      // dat je ziet staan onaanklikbaar. En bij 22 panden lag 3DBAG's `h` juist BOVEN deze meetkunde —
      // dit getal komt uit de vlakken die ook echt getekend worden, dus doel en beeld kunnen niet meer
      // uit elkaar lopen.
      //
      // De hoogte komt van de ONBEWERKTE ring: `toLocal` trekt er SINK_M af om z-fighting te vermijden,
      // en dat is een teken-truc die in een gebouwhoogte niets te zoeken heeft.
      for (const p of surface.outer ?? []) if (p[2] > top) top = p[2]
      // Eerst naar lokale meters, dan pas driehoeken maken: het opdelen gebeurt zo in een ruimte waar
      // beide assen dezelfde eenheid hebben. In graden is x ~1,6x samengedrukt t.o.v. y op deze breedte,
      // en dat vertekent de hoeken waar het oor-afknippen op beslist.
      const outer = toLocal(surface.outer ?? [])
      if (outer.length < 3) continue
      // ONTAARDE VLAKKEN OVERSLAAN. Een ring waarvan alle punten op één lijn liggen heeft geen oppervlak
      // maar wél lengte, en de dakrandlijnen trekken er dan een streep langs dwars over een dak. De
      // normaal die eruit volgt is bovendien een deling door bijna-nul.
      if (area3d(outer) < MIN_SURFACE_M2) continue
      // GATEN. Een dakvlak met installaties erop komt binnen als omtrek + openingen; zonder ze zou het
      // dichtgelegd worden. `pts` is de omtrek gevolgd door elk gat, want dat is de volgorde waarin de
      // oor-afknipper zijn indexen teruggeeft.
      const holes = (surface.holes ?? []).map(toLocal).filter((h) => h.length >= 3)
      const pts = holes.length ? [...outer, ...holes.flat()] : outer
      const tris = triangulate(outer, holes)
      if (!tris) fanFallbacks++
      // De waaier-terugval kent geen gaten: liever een dichtgelegd dak dan een gat in het pand.
      for (const [a, c, d] of tris ?? fan(outer)) {
        positions.push(pts[a][0], pts[a][1], pts[a][2])
        positions.push(pts[c][0], pts[c][1], pts[c][2])
        positions.push(pts[d][0], pts[d][1], pts[d][2])
        pandOfVertex.push(pandIndex, pandIndex, pandIndex)
        wrote = true
      }
    }
    if (wrote) {
      pandIds.push(String(b.id ?? ''))
      if (top > 0) heights[String(b.id ?? '')] = top
    }
  }
  if (!positions.length) return null

  const geom = new THREE.BufferGeometry()
  geom.setAttribute('position', new THREE.BufferAttribute(new Float32Array(positions), 3))
  // Harde vlaknormalen op niet-geïndexeerde punten = de kartelige LoD2.2-look die de GLB-tak ook gaf.
  geom.computeVertexNormals()
  geom.setAttribute('color', new THREE.BufferAttribute(new Float32Array(positions.length), 3))

  const mesh = new THREE.Mesh(geom)
  const group = new THREE.Group()
  group.add(mesh)
  return { group, mesh, pandIds, vertPand: Int32Array.from(pandOfVertex), anchor: [lon0, lat0], fanFallbacks, heights }
}

/**
 * Deel één vlak op in driehoeken. Geeft indexdrietallen in `pts` terug, of `null` als het niet lukte.
 *
 * WAAROM GEEN WAAIER VANAF PUNT 0. Dat was de eerste versie en het was zichtbaar mis. Een waaier klopt
 * alleen voor BOLLE ringen, en dat zijn deze lang niet altijd: gemeten op de echte data is 18,6 % van de
 * vlakken op het bedrijventerrein hol en 28,3 % in de woonwijk, met ringen tot 88 punten. Bij een holle
 * ring legt de waaier driehoeken BUITEN het vlak, met omgeklapte normalen — die schaduwen verkeerd en de
 * dakrandlijnen (EdgesGeometry, vouwen >= 30°) trekken er zwarte strepen dwars over het pand.
 *
 * three.js draagt zelf een oor-afknipper (`ShapeUtils.triangulateShape`, earcut), dus dit kost geen extra
 * pakket. Die werkt in 2D, dus het vlak wordt eerst plat gelegd: de normaal bepalen (Newell, robuust voor
 * bijna-vlakke ringen), en dan de grootste component van die normaal weglaten. Dat is de projectie die het
 * vlak het minst indrukt — langs de andere twee assen blijft de vorm en dus de holte behouden.
 */
function triangulate(pts, holes = []) {
  const n = pts.length
  if (n === 3 && !holes.length) return [[0, 1, 2]]
  // Newell: sommeer de randen; werkt ook als de ring niet exact vlak is (en dat is hij nooit helemaal).
  let nx = 0, ny = 0, nz = 0
  for (let i = 0; i < n; i++) {
    const a = pts[i], b = pts[(i + 1) % n]
    nx += (a[1] - b[1]) * (a[2] + b[2])
    ny += (a[2] - b[2]) * (a[0] + b[0])
    nz += (a[0] - b[0]) * (a[1] + b[1])
  }
  const ax = Math.abs(nx), ay = Math.abs(ny), az = Math.abs(nz)
  if (ax + ay + az < 1e-12) return null   // ontaard vlak zonder oppervlak
  // Laat de as met de grootste normaalcomponent vallen; de andere twee dragen de vorm. Omtrek en gaten
  // moeten door DEZELFDE projectie, anders liggen ze niet meer in hetzelfde platte vlak.
  const project = az >= ax && az >= ay
    ? (p) => new THREE.Vector2(p[0], p[1])
    : ax >= ay
      ? (p) => new THREE.Vector2(p[1], p[2])
      : (p) => new THREE.Vector2(p[2], p[0])
  try {
    // De indexen die dit teruggeeft lopen over de omtrek GEVOLGD DOOR elk gat, in deze volgorde — de
    // aanroeper bouwt zijn puntenlijst precies zo op.
    const tris = THREE.ShapeUtils.triangulateShape(pts.map(project), holes.map((h) => h.map(project)))
    return tris.length ? tris : null
  } catch {
    return null   // de aanroeper valt terug op de waaier: liever iets ruws dan een gat in het pand
  }
}

/** Oppervlak van een ring in 3D (Newell). Nul voor punten die allemaal op één lijn liggen. */
function area3d(pts) {
  let nx = 0, ny = 0, nz = 0
  for (let i = 0; i < pts.length; i++) {
    const a = pts[i], b = pts[(i + 1) % pts.length]
    nx += (a[1] - b[1]) * (a[2] + b[2])
    ny += (a[2] - b[2]) * (a[0] + b[0])
    nz += (a[0] - b[0]) * (a[1] + b[1])
  }
  return Math.hypot(nx, ny, nz) / 2
}

/** Terugval als het opdelen faalt. Ruw bij een holle ring, maar beter dan een ontbrekend vlak. */
function fan(pts) {
  const out = []
  for (let i = 1; i + 1 < pts.length; i++) out.push([0, i, i + 1])
  return out
}

const samePoint = (a, b) => Math.abs(a[0] - b[0]) < 1e-9 && Math.abs(a[1] - b[1]) < 1e-9 && Math.abs(a[2] - b[2]) < 1e-6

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
