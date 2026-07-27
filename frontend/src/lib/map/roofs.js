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
//   setRoofColors(map, byPandid, fallback) -> boolean    // a colour PER BUILDING; see below
//   roofPandIds() -> string[]                            // which buildings this file actually has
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
//
// ── CAST SHADOWS (27 Jul, A-34 letter C) ───────────────────────────────────────────────────────────
// MapLibre has no shadows and is not getting any: no shadow map anywhere in 5.24.0, upstream issue
// #6060 closed without an implementation, and 6.0.0 ships none either. Three.js does have them, and
// 3D+ IS three.js — so this layer is the only surface in the whole app that can throw a real shadow.
// That is the argument for 3D+ existing rather than a decoration on it. Three parts:
//
//   1. THE SHADOW PASS. `renderer.shadowMap` on, PCFSoft (the soft-edged of the three cheap filters),
//      and the sun light casting into an ORTHOGRAPHIC shadow camera fitted to the buildings' own
//      bounding sphere — measured from the loaded mesh, not guessed — so every texel of the depth map
//      is spent on the neighbourhood and none of it on empty space.
//   2. A GROUND TO CATCH THEM. The ground under the buildings is a map TILE, not geometry, so a
//      shadow had nothing to land on. `ShadowMaterial` is a material that draws nothing at all except
//      where a shadow falls, so an invisible plane at z = 0 lets the aerial photo (or PDOK grey) stay
//      exactly as it was and only the shadow appears on it. The plane sits in the same scene as the
//      roofs, so it inherits the same anchor-and-scale matrix and tracks pan/zoom by construction.
//   3. A STRENGTH KNOB, 0…1, that comes from the same ramp as the light — see THE INSTRUMENT RULE.
//
// THE SHADOW MAP IS NOT REDRAWN EVERY FRAME. `shadowMap.autoUpdate = false`. Panning, zooming and
// tilting do not move the sun, so the depth map from the last sun position is still exactly right;
// only setRoofSun() marks it dirty. Same discipline as the missing repaint loop above, and it is why
// dragging the map costs nothing extra with shadows on.
//
// THE INSTRUMENT RULE APPLIES TO SHADOWS TOO. `sun.shadow` (0…1, from sunLight.js) goes straight into
// `light.shadow.intensity`, which is a UNIFORM: the shadow fades smoothly and at 0 nothing is shaded
// anywhere. It is 0 below the horizon (no sun, no shadow) and 0 while a data layer is active — a
// shadow lying across a data-coloured roof is exactly the misreading the research warned about.
// `castShadow` itself stays ON at every strength ON PURPOSE: switching it off changes the number of
// shadow-casting lights, which makes three.js recompile the roof shader — a visible hitch twice per
// simulated day, every day, as the sun crosses the horizon. Leaving it on at strength 0 costs one
// texture fetch multiplied by zero and NO shadow-map pass at all (autoUpdate is off, and a strength
// of 0 does not mark it dirty).
//
// ── A COLOUR PER BUILDING (27 Jul) ─────────────────────────────────────────────────────────────────
// Until today 3D+ was the one view where a data layer did nothing: the whole neighbourhood was a
// single mesh in a single colour. That was never a limit of the 3DBAG service — the builder downloads
// the buildings ONE BY ONE, by BAG number — but of our own build step, which poured them all into one
// anonymous heap and dropped the numbers. The numbers are back, in the meta file next to the GLB:
//
//   runs = [[pandid, triangleCount], ...]   in exactly the order the triangles are written
//
// so building k owns one unbroken stretch of triangles, and (the GLB being non-indexed) triangle t
// owns vertices 3t, 3t+1, 3t+2. No matching, no geometry guessing, no cost at mount.
//
// ONE MESH, ONE DRAW CALL, STILL. The colour rides along as a VERTEX ATTRIBUTE rather than as one
// material per building: 654 materials would be 654 draw calls, and the cheapness of this layer is
// the argument for it existing. Recolouring is overwriting a Float32Array and one `needsUpdate` — no
// reload, no new geometry, one frame. The material's own colour stays white, because three.js
// multiplies material colour by vertex colour; white x accent is exactly the old look.
import maplibregl from 'maplibre-gl'

// three.js is zwaar (~600 kB) en alleen nodig voor 3D+ — dus LUI geladen (eigen chunk) pas bij de
// eerste keer dat iemand 3D+ kiest. Zo blijft de eerste paint van de app licht.
const LAYER_ID = 'bag-roofs'
let curLayer = null
let curDataset = null
let THREE = null
let GLTFLoader = null
// De twee lampen van de gemonteerde laag, zodat de zon per tik opnieuw gericht kan worden zonder de
// laag aan te raken; en de laatst gezette zon, zodat 3D+ ALTIJD op de stand van de klok mount (je
// zet 3D+ aan om 21:00 en de daken komen op met een avondzon, niet met een middagzon).
let curLights = null
let lastSun = null
// De kleur-administratie van de gemonteerde laag: het kleur-attribuut zelf, en per pand waar zijn
// hoekpunten staan ([begin, eind) in hoekpunten). Leeg zolang er niets gemount is.
let curColors = null            // { attr, geom, ranges: Map(pandid -> [from, to)), base: hex }
// De laatst gezette kaartlaag-kleuren, om dezelfde reden als lastSun: schakel je van gebied of van
// aanzicht terwijl er een laag aanstaat, dan komen de daken op MET die kleuren, niet in accent-teal.
let lastRoofColors = null       // { byPandid: {pandid -> hex}, fallback: hex }
// Alleen gebruikt als niemand ooit een zon heeft gezet (MapView doet dat bij elke kaart-load): zon
// in het zuiden op 45°, een stand die op deze breedte tussen maart en september echt voorkomt.
const FALLBACK_SUN = { azimuth: 180, elevation: 45, ambientHex: '#ffffff', ambientIntensity: 1.7, sunHex: '#fff6ea', sunIntensity: 1.3, shadow: 0.34 }

// ── The shadow numbers, all four derived from the mesh rather than typed in ────────────────────────
// SHADOW_MARGIN_M — how far past the buildings' own bounding sphere the shadow camera looks. A low
//   sun throws a shadow h/tan(elevation) metres past the building that casts it: at 15 m and 10° that
//   is 85 m, so 120 m keeps the low-sun shadows of the outermost buildings inside the map instead of
//   cutting them off at the edge. Costs resolution, so it is not larger than it needs to be.
// SHADOW_TEXEL_TARGET_M — the size on the ground of one pixel of the depth map. The map side is then
//   the next power of two that reaches it, clamped to [1024, 4096]: a small area gets a small map,
//   and a big one does not silently get blurry shadows. 0.35 m ≈ a doorstep, which is the finest a
//   9-metre house needs.
// SHADOW_NORMAL_BIAS_TEXELS — the cure for shadow ACNE (a lit surface shading itself in stripes,
//   because one depth texel covers a patch of sloping roof and can only store one depth). Offsetting
//   the lookup ALONG THE SURFACE NORMAL by ~1.5 texels fixes it without the side effect the plain
//   depth `bias` has, which is PETER-PANNING: the shadow detaching from the foot of the wall.
// SHADOW_DEPTH_BIAS_M — a small extra push along the light ray, quoted in METRES here and converted
//   to three.js' normalised depth units against the real near/far span, so it stays 0.05 m whatever
//   the area's size.
const SHADOW_MARGIN_M = 120
const SHADOW_TEXEL_TARGET_M = 0.35
const SHADOW_NORMAL_BIAS_TEXELS = 1.5
const SHADOW_DEPTH_BIAS_M = 0.05
/** Darkness of the shadow ON THE GROUND at full strength. The roofs' own shading is the light's job. */
const SHADOW_GROUND_OPACITY = 0.38

const pow2ceil = (v) => 2 ** Math.ceil(Math.log2(Math.max(1, v)))

// Eén hergebruikte Color: setStyle() rekent sRGB-hex om naar de werkruimte van three.js, precies wat
// material.color.set() vroeger deed — dus de basiskleur ziet er identiek uit als vóór deze wissel.
let _c = null
function paintRange(attr, from, to, hex) {
  if (!_c) _c = new THREE.Color()
  _c.setStyle(hex)
  const a = attr.array
  for (let i = from; i < to; i++) { a[i * 3] = _c.r; a[i * 3 + 1] = _c.g; a[i * 3 + 2] = _c.b }
}

/**
 * Debug-handle (window.__zeroRoofs), in de lijn van window.__zeroMap / __zeroOverlay / __zeroSun: de
 * gekozen schaduw-instellingen zijn uitleesbaar zonder screenshot — WebGL-screenshots bevriezen.
 * `__zeroRoofs.profile = true` zet de meting in render() aan; hij staat uit, want hij kost een
 * gl.finish() per frame en dat is precies wat je in normaal gebruik niet wilt.
 */
const roofDebug = {
  profile: false,
  lastMs: 0, lastPlainMs: 0, lastShadowMs: 0, lastShadowPass: false, strength: 0,
  shadowMapPx: 0, texelM: 0, radiusM: 0, marginM: 0, groundSideM: 0, normalBias: 0, bias: 0,
  near: 0, far: 0, meshRadiusM: 0, maxHeightM: 0, sizeM: [0, 0, 0],
  // Kleur per pand, uitleesbaar zonder screenshot — WebGL-screenshots bevriezen, dus dit is de enige
  // eerlijke manier om te CONTROLEREN dat gebouw X echt de kleur van zijn rang draagt.
  pandCount: 0, colouredPanden: 0,
  /** De kleur die dit pand nu op zijn dak heeft, als hex — of null als het geen 3D-dak heeft. */
  colorOf(pandid) {
    if (!curColors || !THREE) return null
    const r = curColors.ranges.get(String(pandid))
    if (!r) return null
    return '#' + new THREE.Color().fromArray(curColors.attr.array, r[0] * 3).getHexString()
  },
}

async function ensureThree() {
  if (THREE) return
  const [t, g] = await Promise.all([import('three'), import('three/examples/jsm/loaders/GLTFLoader.js')])
  THREE = t
  GLTFLoader = g.GLTFLoader
}

export async function showRoofs(map, dataset, kleur) {
  if (!map) return false
  if (curLayer && curDataset === dataset && map.getLayer(LAYER_ID)) return true // al aan voor dit gebied
  hideRoofs(map)
  try {
    await ensureThree()
    const meta = await fetch(`data/${dataset}.roofs.meta.json`, { cache: 'no-store' }).then((r) => (r.ok ? r.json() : null))
    if (!meta || !meta.anchor_lnglat) return false
    const gltf = await new GLTFLoader().loadAsync(`data/${dataset}.roofs.glb`)
    const group = gltf.scene

    // Materiaal: WIT + kleur per hoekpunt (zie A COLOUR PER BUILDING), dubbelzijdig (een omgedraaid vlak
    // wordt nooit een zwart gat), + dakranden (EdgesGeometry, vouwen >= 30°) voor de scherpe LoD2.2-look.
    // Harde vlaknormalen = de kartelige daken.
    const mat = new THREE.MeshLambertMaterial({ color: 0xffffff, vertexColors: true, side: THREE.DoubleSide, transparent: true, opacity: 0.92, depthWrite: true })
    const edgeMat = new THREE.LineBasicMaterial({ color: 0x0b0f15 })
    let colorAttr = null, colorGeom = null
    group.traverse((o) => {
      if (!o.isMesh) return
      const g = o.geometry.toNonIndexed()
      g.computeVertexNormals()
      o.geometry = g
      o.material = mat
      // Eén mesh per GLB (de bouwer schrijft er precies één); zou dat ooit veranderen, dan kleurt de
      // eerste mee en de rest houdt de basiskleur — nooit een verkeerd gebouw in de verkeerde kleur.
      if (!colorAttr) {
        colorAttr = new THREE.BufferAttribute(new Float32Array(g.attributes.position.count * 3), 3)
        g.setAttribute('color', colorAttr)
        colorGeom = g
      } else if (!g.getAttribute('color')) {
        const solid = new THREE.BufferAttribute(new Float32Array(g.attributes.position.count * 3), 3)
        g.setAttribute('color', solid)
        paintRange(solid, 0, solid.count, kleur || '#007e84')
      }
      // Casting AND receiving: casting makes the shadow on the ground, receiving is what lets a tall
      // building darken its lower neighbour. Only meshes — the dakranden are LineSegments, and a line
      // rendered into a depth map is a hairline artefact, not a shadow.
      o.castShadow = true
      o.receiveShadow = true
      o.add(new THREE.LineSegments(new THREE.EdgesGeometry(g, 30), edgeMat))
    })

    // De pand-administratie uit de meta: [[pandid, aantal driehoeken], ...] in schrijfvolgorde.
    // Driehoek t = hoekpunten 3t..3t+2, dus een pand is één aaneengesloten stuk van het kleur-attribuut.
    curColors = null
    if (colorAttr) {
      const base = kleur || '#007e84'
      paintRange(colorAttr, 0, colorAttr.count, base)
      const ranges = new Map()
      let tri = 0
      for (const [pid, n] of Array.isArray(meta.runs) ? meta.runs : []) {
        ranges.set(String(pid), [tri * 3, (tri + n) * 3])
        tri += n
      }
      if (tri * 3 > colorAttr.count) {
        console.warn('roofs.js: meta.runs telt meer hoekpunten dan de GLB heeft — kleur per pand uit')
      } else {
        curColors = { attr: colorAttr, geom: colorGeom, ranges, base }
        if (lastRoofColors) applyRoofColors(curColors, lastRoofColors.byPandid, lastRoofColors.fallback)
      }
    }

    // De maat van de wijk, GEMETEN aan de geladen mesh (in lokale meters) en niet aangenomen: de
    // schaduwcamera, de resolutie van de dieptekaart en het vangvlak hangen er alle drie aan.
    const box = new THREE.Box3().setFromObject(group)
    const sphere = box.getBoundingSphere(new THREE.Sphere())
    const bounds = {
      center: sphere.center.clone(),
      radius: sphere.radius,
      maxHeight: box.max.z,
      size: box.getSize(new THREE.Vector3()),
    }

    curLayer = makeLayer(meta.anchor_lnglat, group, bounds)
    map.addLayer(curLayer)
    curDataset = dataset
    return true
  } catch (e) {
    console.error('roofs.js: 3D+ daken laden faalde —', e)
    // Opruimen: onAdd kan al halverwege zijn geweest (het maakt de lampen aan vóór de renderer, en
    // juist die renderer valt om als de WebGL-context weg is). Blijven die lampen staan, dan denkt
    // setRoofSun dat er iets te verlichten is en vraagt hij frames voor een laag die er niet is.
    hideRoofs(map)
    return false
  }
}

export function hideRoofs(map) {
  if (curLayer && map && map.getLayer(LAYER_ID)) { try { map.removeLayer(LAYER_ID) } catch { /* ignore */ } }
  // DE DIEPTEKAART MOET TERUG (gemeten 27 juli, en het kostte een WebGL-context). Een schaduwkaart van
  // 4096x4096 is ~67 MB grafisch geheugen. Elke mount maakt er een; zonder dit opruimen lekt er per
  // gebiedswissel 67 MB weg, en na een paar wissels valt de WebGL-context om — waarna 3D+ met
  // "Cannot read properties of null (reading 'alpha')" niet meer laadt, want three.js kan geen
  // renderer maken op een verloren context. Vóór de schaduw was er niets van deze orde te lekken.
  if (curLights) {
    try { curLights.dir.shadow.dispose() } catch { /* ignore */ }
    try { curLights.groundMat.dispose() } catch { /* ignore */ }
    try { curLights.groundGeo.dispose() } catch { /* ignore */ }
  }
  curLayer = null
  curDataset = null
  curLights = null   // de lampen horen bij de verwijderde laag; lastSun blijft, voor de volgende mount
  curColors = null   // idem de kleur-administratie; lastRoofColors blijft, om dezelfde reden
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

/**
 * Geef elk gebouw zijn eigen kleur. `byPandid` = { pandid -> hex } (alleen de panden die een kleur
 * hebben); `fallback` = de kleur voor al het andere — de accent-kleur als er geen kaartlaag aanstaat,
 * en de 'geen waarde'-kleur als er wél een laag aanstaat maar dit pand geen rang heeft.
 * Geeft `false` terug als 3D+ niet gemonteerd is; dat is geen fout, de kleuren worden onthouden en
 * toegepast zodra de daken er zijn.
 */
export function setRoofColors(map, byPandid, fallback) {
  lastRoofColors = { byPandid: byPandid || {}, fallback: fallback || '#007e84' }
  if (!curColors || !THREE) return false
  applyRoofColors(curColors, lastRoofColors.byPandid, lastRoofColors.fallback)
  map?.triggerRepaint()          // één frame, net als de zon: geen lus
  return true
}

/** Welke panden dit gebied ECHT als 3D-dak heeft. De rest valt in MapView terug op de 3D-blokvorm. */
export function roofPandIds() {
  return curColors ? [...curColors.ranges.keys()] : []
}

function applyRoofColors(colors, byPandid, fallback) {
  // Alles eerst op de terugvalkleur, dan de panden die er een hebben: zo houdt een pand nooit stiekem
  // de kleur van een vorige kaartlaag.
  paintRange(colors.attr, 0, colors.attr.count, fallback)
  let n = 0
  for (const [pid, [from, to]] of colors.ranges) {
    const hex = byPandid[pid]
    if (hex) { paintRange(colors.attr, from, to, hex); n++ }
  }
  colors.attr.needsUpdate = true
  roofDebug.pandCount = colors.ranges.size
  roofDebug.colouredPanden = n
}

function applySunToLights(lights, sun) {
  const { amb, dir } = lights
  amb.color.set(sun.ambientHex)
  amb.intensity = sun.ambientIntensity
  dir.color.set(sun.sunHex)
  dir.intensity = sun.sunIntensity
  // (east, north, up) = (x, y, z) in dit model, dus: azimut vanaf noord kloksgewijs, hoogte erboven.
  // three.js laat een DirectionalLight schijnen VAN `position` NAAR de oorsprong, dus dit is de
  // richting waarin de zon STAAT — dezelfde betekenis die de oude vaste vector had.
  const el = (sun.elevation * Math.PI) / 180
  const az = (sun.azimuth * Math.PI) / 180
  const dx = Math.cos(el) * Math.sin(az)
  const dy = Math.cos(el) * Math.cos(az)
  const dz = Math.sin(el)
  // Zonder schaduw is dit een RICHTING en mag de afstand 1 meter zijn. MET schaduw is het ook de
  // STANDPLAATS van de schaduwcamera, en die moet buiten de wijk staan, anders ligt de halve wijk
  // achter de camera. Dus: op `dist` meter van het middelpunt, precies de afstand waar de near/far
  // van de schaduwcamera (bij het monteren gezet) op gerekend is.
  const b = lights.bounds
  if (b) {
    dir.position.set(b.center.x + dx * b.shadowDist, b.center.y + dy * b.shadowDist, b.center.z + dz * b.shadowDist)
  } else {
    dir.position.set(dx, dy, dz)
  }
  // De schaduwsterkte, 0…1, uit dezelfde ramp als het licht. `shadow.intensity` is een uniform: geen
  // hercompilatie, en bij 0 is er letterlijk niets geschaduwd (`mix(1.0, shadow, intensity)`).
  const strength = Math.max(0, Math.min(1, sun.shadow ?? 0))
  dir.shadow.intensity = strength
  // Alleen een ZICHTBARE schaduw is een nieuwe dieptekaart waard. Staat de sterkte op 0 (nacht, of een
  // actieve kaartlaag), dan blijft de oude dieptekaart staan en wordt er geen extra pass getekend.
  if (strength > 0 && lights.renderer) lights.renderer.shadowMap.needsUpdate = true
  lights.strength = strength
}

function makeLayer(anchorLngLat, group, bounds) {
  const mc = maplibregl.MercatorCoordinate.fromLngLat({ lng: anchorLngLat[0], lat: anchorLngLat[1] }, 0)
  const s = mc.meterInMercatorCoordinateUnits()
  return {
    id: LAYER_ID, type: 'custom', renderingMode: '3d',
    onAdd(m, gl) {
      this.camera = new THREE.Camera()
      this.scene = new THREE.Scene()
      // De renderer eerst, want de zon-instelling hieronder markeert er meteen een dieptekaart op.
      this.renderer = new THREE.WebGLRenderer({ canvas: m.getCanvas(), context: gl, antialias: true })
      this.renderer.autoClear = false
      this.renderer.shadowMap.enabled = true
      this.renderer.shadowMap.type = THREE.PCFSoftShadowMap
      // Alleen hertekenen als de ZON beweegt — pannen en zoomen veranderen de schaduw niet.
      this.renderer.shadowMap.autoUpdate = false

      // ── De schaduwcamera, gemaat naar de wijk ──────────────────────────────────────────────────
      // Een richtingslicht schijnt overal vandaan even hard, dus de schaduw wordt getekend door een
      // ORTHOGRAFISCHE camera die vanuit de zon naar de wijk kijkt. Straal = de bol om de gebouwen
      // plus de marge voor lage-zon-schaduwen; de camera staat op 2× die straal, en near/far spannen
      // precies 1× tot 3× — daarmee past de hele bol er bij ELKE zonrichting in, zonder rekenwerk per
      // stand. De resolutie volgt uit het gewenste grondformaat van één texel.
      const radius = bounds.radius + SHADOW_MARGIN_M
      const maxPx = Math.min(4096, gl.getParameter(gl.MAX_TEXTURE_SIZE) || 4096)
      const px = Math.max(1024, Math.min(maxPx, pow2ceil((2 * radius) / SHADOW_TEXEL_TARGET_M)))
      const texelM = (2 * radius) / px
      const near = radius
      const far = 3 * radius

      const amb = new THREE.AmbientLight(0xffffff, 1.7)
      const zon = new THREE.DirectionalLight(0xfff6ea, 1.3)
      zon.castShadow = true
      zon.shadow.mapSize.set(px, px)
      zon.shadow.camera.left = -radius
      zon.shadow.camera.right = radius
      zon.shadow.camera.top = radius
      zon.shadow.camera.bottom = -radius
      zon.shadow.camera.near = near
      zon.shadow.camera.far = far
      zon.shadow.camera.updateProjectionMatrix()
      zon.shadow.normalBias = SHADOW_NORMAL_BIAS_TEXELS * texelM
      // three.js' `bias` telt in genormaliseerde diepte (0…1 over near…far), dus een vast getal zou
      // in een groot gebied meters betekenen en in een klein gebied niets. Vandaar: uit meters om.
      zon.shadow.bias = -SHADOW_DEPTH_BIAS_M / (far - near)
      zon.target.position.copy(bounds.center)

      // ── Het vangvlak ───────────────────────────────────────────────────────────────────────────
      // ShadowMaterial tekent NIETS behalve waar schaduw valt, dus dit vlak is onzichtbaar boven de
      // luchtfoto en laat alleen de schaduw zien. z = 0 is maaiveld (de GLB staat 0,5 m verzonken,
      // `sink_m` in de meta, juist zodat de gevels het maaiveld raken). Geen dieptewaarde schrijven:
      // een onzichtbaar vlak hoort niets achter zich weg te knippen.
      const groundSide = 2 * (bounds.radius + 2 * SHADOW_MARGIN_M)
      const groundMat = new THREE.ShadowMaterial({ opacity: SHADOW_GROUND_OPACITY, transparent: true, depthWrite: false, side: THREE.DoubleSide })
      const groundGeo = new THREE.PlaneGeometry(groundSide, groundSide)
      const ground = new THREE.Mesh(groundGeo, groundMat)
      ground.position.set(bounds.center.x, bounds.center.y, 0)
      ground.receiveShadow = true
      ground.castShadow = false
      ground.renderOrder = -1   // eerst de grond, dan de half-transparante daken erover

      // De lampen worden hier AANGEMAAKT maar niet hier INGESTELD: kleur, sterkte, richting en
      // schaduwsterkte komen van setRoofSun(), en de laatst gezette stand wordt meteen toegepast zodat
      // 3D+ opkomt op de stand van de klok. Zonder klok: FALLBACK_SUN (zuiden, 45°).
      curLights = { amb, dir: zon, groundMat, groundGeo, renderer: this.renderer, strength: 0, bounds: { center: bounds.center, shadowDist: 2 * radius } }
      applySunToLights(curLights, lastSun || FALLBACK_SUN)
      this.scene.add(amb)
      this.scene.add(zon)
      this.scene.add(zon.target)   // zonder dit blijft light.target.matrixWorld op de oorsprong staan
      this.scene.add(ground)
      this.scene.add(group)
      this.map = m

      // Debug-handle naast window.__zeroMap / __zeroSun: de schaduw-instellingen zijn zo uitleesbaar
      // zonder screenshot, en `profile = true` laat render() zichzelf klokken (zie hieronder).
      Object.assign(roofDebug, {
        shadowMapPx: px, texelM, radiusM: radius, marginM: SHADOW_MARGIN_M, groundSideM: groundSide,
        normalBias: zon.shadow.normalBias, bias: zon.shadow.bias, near, far,
        meshRadiusM: bounds.radius, maxHeightM: bounds.maxHeight,
        sizeM: [bounds.size.x, bounds.size.y, bounds.size.z],
      })
      if (typeof window !== 'undefined') window.__zeroRoofs = roofDebug
    },
    render(gl, args) {
      // model: anker in mercator + meters->mercator-schaal; (east,north,up) -> (+x, -y, +z)
      const model = new THREE.Matrix4()
        .makeTranslation(mc.x, mc.y, mc.z)
        .multiply(new THREE.Matrix4().makeScale(s, -s, s))
      const arr = args && args.defaultProjectionData ? args.defaultProjectionData.mainMatrix : args
      const proj = new THREE.Matrix4().fromArray(arr)
      this.camera.projectionMatrix = proj.multiply(model)
      // METEN, alleen als iemand er in de console om vraagt. gl.finish() ervoor leegt wat MapLibre in
      // dezelfde frame al klaarzette, gl.finish() erna wacht tot de GPU ONZE laag echt af heeft — dus
      // wat er tussen staat is de kost van deze laag, GPU inbegrepen, en niet van de hele frame.
      const prof = roofDebug.profile
      const shadowPass = this.renderer.shadowMap.needsUpdate
      if (prof) gl.finish()
      const t0 = prof ? performance.now() : 0
      this.renderer.resetState()
      // ── DE VIEWPORT, en waarom deze regel er MOET staan (gemeten 27 juli) ────────────────────────
      // Zonder schaduw raakte three.js de viewport nooit aan en tekende hij dus gewoon in die van
      // MapLibre. De schaduw-pass tekent in een eigen framebuffer en zet daarna `setRenderTarget(null)`
      // terug — en DIE zet de viewport op de maat die three.js zelf onthoudt, de canvasmaat van het
      // moment dat de renderer werd gemaakt. Verandert het venster daarna van maat, dan tekent elke
      // frame WAARMEE DE ZON BEWEEGT de daken in een verkleind hoekje. Gemeten in de meetopstelling:
      // canvas van 400x300 naar 1280x800, en elke schaduw-frame zette de daken terug in een blok van
      // 400x300 linksonder. Eén regel per frame (een Vector4-kopie) haalt dat weg; de scissor krijgt
      // dezelfde maat, want `setRenderTarget` zet die net zo goed terug.
      const vw = gl.drawingBufferWidth, vh = gl.drawingBufferHeight
      this.renderer.setViewport(0, 0, vw, vh)
      this.renderer.setScissor(0, 0, vw, vh)
      this.renderer.render(this.scene, this.camera)
      if (prof) {
        gl.finish()
        roofDebug.lastMs = performance.now() - t0
        roofDebug.lastShadowPass = shadowPass
        if (shadowPass) roofDebug.lastShadowMs = roofDebug.lastMs; else roofDebug.lastPlainMs = roofDebug.lastMs
      }
      roofDebug.strength = curLights ? curLights.strength : 0
      // GEEN this.map.triggerRepaint(): de daken zijn statische geometrie. MapLibre roept render()
      // vanzelf aan bij elke kaart-render (pan/zoom/pitch-animatie); een oneindige repaint-lus 60x/sec
      // was overbodig en gaf een subtiele flikker onder de half-transparante panelen (+ vrat accu).
    },
  }
}
