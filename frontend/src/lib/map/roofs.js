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
import maplibregl from 'maplibre-gl'

// three.js is zwaar (~600 kB) en alleen nodig voor 3D+ — dus LUI geladen (eigen chunk) pas bij de
// eerste keer dat iemand 3D+ kiest. Zo blijft de eerste paint van de app licht.
const LAYER_ID = 'bag-roofs'
let curLayer = null
let curDataset = null
let THREE = null
let GLTFLoader = null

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
    return false
  }
}

export function hideRoofs(map) {
  if (curLayer && map && map.getLayer(LAYER_ID)) { try { map.removeLayer(LAYER_ID) } catch { /* ignore */ } }
  curLayer = null
  curDataset = null
}

function makeLayer(anchorLngLat, group) {
  const mc = maplibregl.MercatorCoordinate.fromLngLat({ lng: anchorLngLat[0], lat: anchorLngLat[1] }, 0)
  const s = mc.meterInMercatorCoordinateUnits()
  return {
    id: LAYER_ID, type: 'custom', renderingMode: '3d',
    onAdd(m, gl) {
      this.camera = new THREE.Camera()
      this.scene = new THREE.Scene()
      this.scene.add(new THREE.AmbientLight(0xffffff, 1.7))
      const zon = new THREE.DirectionalLight(0xfff6ea, 1.3)
      zon.position.set(-0.55, 0.67, 0.5)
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
