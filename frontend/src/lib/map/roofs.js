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
// Alleen gebruikt als niemand ooit een zon heeft gezet (MapView doet dat bij elke kaart-load): zon
// in het zuiden op 45°, een stand die op deze breedte tussen maart en september echt voorkomt.
const FALLBACK_SUN = { azimuth: 180, elevation: 45, ambientHex: '#ffffff', ambientIntensity: 1.7, sunHex: '#fff6ea', sunIntensity: 1.3 }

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

    // Materiaal: LUX-accent, dubbelzijdig (een omgedraaid vlak wordt nooit een zwart gat), + dakranden
    // (EdgesGeometry, vouwen >= 30°) voor de scherpe LoD2.2-look. Harde vlaknormalen = de kartelige daken.
    const mat = new THREE.MeshLambertMaterial({ color: new THREE.Color(kleur || '#007e84'), side: THREE.DoubleSide, transparent: true, opacity: 0.92, depthWrite: true })
    const edgeMat = new THREE.LineBasicMaterial({ color: 0x0b0f15 })
    group.traverse((o) => {
      if (!o.isMesh) return
      const g = o.geometry.toNonIndexed()
      g.computeVertexNormals()
      o.geometry = g
      o.material = mat
      o.add(new THREE.LineSegments(new THREE.EdgesGeometry(g, 30), edgeMat))
    })

    curLayer = makeLayer(meta.anchor_lnglat, group)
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
  curLayer = null
  curDataset = null
  curLights = null   // de lampen horen bij de verwijderde laag; lastSun blijft, voor de volgende mount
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
