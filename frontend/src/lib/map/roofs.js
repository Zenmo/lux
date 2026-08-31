// roofs.js — 3D+ real LoD2.2 roofs (3D BAG), rendered as a three.js layer inside the MapLibre map.
//
// The GLB (built by data/layers/bag/build/build_area_roofs.py) sits in local metres relative to an
// anchor (area centroid), z-up = (east, north, up), floor at 0. The custom layer places that anchor
// on the ground in mercator space and scales metres -> mercator; (east, north, up) becomes
// (+x, -y, +z) because mercator y runs south. Per MapLibre 5: projection =
// args.defaultProjectionData.mainMatrix.
//
// Fails safe: if the GLB/meta (or three.js) is missing, showRoofs() returns false and the 3D+ view
// in MapView.svelte falls back to the 3D extrusion.
//
//   showRoofs(map, dataset, color) -> Promise<boolean>   // true once the roofs are actually mounted
//   hideRoofs(map) -> void
//   setRoofSun(map, sun) -> boolean                      // aim + colour the light; see THE SUN below
//   setRoofFootprints(map, footprints) -> boolean        // (re)build the triangle -> building mapping
//   setRoofColors(map, spec) -> boolean                  // per-building colour; see THE MAP LAYER IN 3D+ below
//
// ── THE MAP LAYER IN 3D+ ───────────────────────────────────────────────────────────────────────────
// All buildings share one mesh and one material; each building gets its own colour through a
// per-vertex colour attribute on that shared mesh, so the whole layer still draws in a single call.
//
// WHICH TRIANGLE BELONGS TO WHICH BUILDING is not in the GLB: the export is one unnamed, merged mesh,
// and buildings that touch share wall vertices and fuse together, so connected components don't
// separate them either. `preparePaint()` therefore assigns each triangle to a BAG footprint by
// position: the footprint whose outline contains its centroid, or else the nearest edge within 6 m
// (covers walls and roof overhang, which fall just outside the footprint polygon). Whatever still
// matches nothing keeps the fallback colour.
//
// FOOTPRINTS ARRIVE SEPARATELY, NOT THROUGH showRoofs(). They come from a static geojson that loads
// asynchronously: on an area switch the new GLB can land before the new footprints, and a mapping
// built at that moment would match nothing. `setRoofFootprints()` remembers the latest footprints and
// re-maps an already-mounted mesh. This also avoids a second race: if showRoofs() took footprints as
// an argument, MapView's view effect would depend on `buildings` too, and an area switch could start
// two mounts at once — the slower one tearing down the other's layer. `mountSeq` below covers the
// rest of that race.
//
// ── THE SUN ────────────────────────────────────────────────────────────────────────────────────────
// Sun direction and colour are computed per moment in lib/map/solar.js and shaped into a look in
// lib/map/sunLight.js; MapView owns the clock and pushes both via setRoofSun(). Because the whole
// scene lives in the model's own axes, an azimuth measured clockwise from north converts with three
// lines and no mirroring.
//
// NO REPAINT LOOP, ON PURPOSE. render() below never calls triggerRepaint() itself; a moving sun needs
// new frames, so setRoofSun() asks for exactly one frame per change. Nothing animating means nothing
// requested, which is what keeps flicker and battery drain away.
import maplibregl from 'maplibre-gl'

// three.js is heavy (~600 kB) and only needed for 3D+, so it is lazy-loaded (its own chunk) the first
// time someone picks 3D+. That keeps the app's first paint light.
/** Id of the roof layer. Exported so MapView can tell whether it is mounted (see raiseMarkers). */
export const ROOF_LAYER_ID = 'bag-roofs'
const LAYER_ID = ROOF_LAYER_ID
let curLayer = null
let curDataset = null
let THREE = null
let GLTFLoader = null
// The mounted layer's two lights, so the sun can be re-aimed on every tick without touching the
// layer; and the last sun that was set, so 3D+ always mounts at the clock's current position instead
// of some default regardless of time of day.
let curLights = null
let lastSun = null
// The mounted mesh plus its triangle -> building mapping, so a map-layer switch only has to overwrite
// the colour attribute (the mapping itself is expensive and doesn't change while the area stays the
// same). `lastColorSpec` remembers the last colour assignment so 3D+ also comes up already coloured
// for the active map layer after a re-mount.
let curPaint = null      // { mesh, pandIds: string[], vertPand: Int32Array, colorAttr }
let curAnchor = null     // anchor of the mounted GLB, needed to re-map
let curFootprints = null // last known BAG footprints (FeatureCollection), kept even before a mount
let lastColorSpec = null // { colors: Record<pandid, hex>|null, fallback: hex }
// Sequence number of the current mount. showRoofs() is async (meta + GLB), so two calls in quick
// succession — switching area while 3D+ is on — can overlap. Only the LAST one may still act: an
// older call that resolves later stops, and never tears down a newer call's layer.
let mountSeq = 0
// Used only if nobody has ever set a sun (MapView does, on every map load): sun in the south at 45°,
// a position that genuinely occurs at this latitude between March and September.
const FALLBACK_SUN = { azimuth: 180, elevation: 45, ambientHex: '#ffffff', ambientIntensity: 1.7, sunHex: '#fff6ea', sunIntensity: 1.3 }

async function ensureThree() {
  if (THREE) return
  const [t, g ] = await Promise.all([import('three'), import('three/examples/jsm/loaders/GLTFLoader.js')])
  THREE = t
  GLTFLoader = g.GLTFLoader
}

/**
 * Mount one area's roofs.
 *
 * SAFE TO CALL AS OFTEN AS NEEDED. MapView's view effect runs several times on an area switch — it
 * reads both `dataset` and `loaded`, and both move — so overlapping calls are the norm, not the
 * exception. Two things make that harmless:
 *  1. NO hideRoofs() up front. An eager removal used to leave 3D+ empty for a moment after an area
 *     switch, and any late-arriving call would then tear down its successor's layer via `mountSeq`.
 *     The swap now only happens once the new geometry is ready.
 *  2. `mountSeq`: only the LAST call may touch the map. An older call that resolves later backs off
 *     without removing anything.
 * Deliberately does NOT coalesce identical calls into one promise: that added a piece of state that
 * could get stuck in exactly the wrong order, after which every later call received that dead promise
 * and 3D+ never came up again. Loading twice is waste; never loading again is a bug.
 */
export async function showRoofs(map, dataset, kleur) {
  if (!map) return false
  if (curLayer && curDataset === dataset && map.getLayer(LAYER_ID)) return true // already on for this area
  const my = ++mountSeq
  try {
    await ensureThree()
    if (my !== mountSeq) return false
    const meta = await fetch(`data/${dataset}.roofs.meta.json`, { cache: 'no-store' }).then((r) => (r.ok ? r.json() : null))
    if (!meta || !meta.anchor_lnglat) return false
    if (my !== mountSeq) return false
    const gltf = await new GLTFLoader().loadAsync(`data/${dataset}.roofs.glb`)
    if (my !== mountSeq) return false   // a newer mount has started; this one leaves the map alone
    const group = gltf.scene

    // Material: double-sided (a flipped face never becomes a black hole), plus roof edges
    // (EdgesGeometry, folds >= 30°) for the crisp LoD2.2 look. Hard face normals give the faceted roofs.
    //
    // COLOUR LIVES IN THE VERTICES, NOT THE MATERIAL. `vertexColors` multiplies the vertex colour by
    // `material.color`, so that must be WHITE — otherwise every building colour would be tinted again
    // on top of it. The `kleur` argument is now the FALLBACK colour (no map layer = everything accent).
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
    // Vertex colours + the triangle -> building mapping, using whichever footprints are known right
    // now. If none have arrived yet (or only the previous area's), setRoofFootprints() corrects it once
    // the right ones land. If the mapping fails entirely, everything stays one flat colour — exactly
    // what 3D+ did before per-building colour existed.
    curAnchor = meta.anchor_lnglat
    curPaint = mesh ? preparePaint(mesh, curAnchor, curFootprints) : null
    if (typeof window !== 'undefined' && window.__zeroRoofs) window.__zeroRoofs.dataset = dataset
    applyColorSpec(lastColorSpec ?? { colors: null, fallback: kleur || '#007e84' })

    if (my !== mountSeq) return false   // last chance to back off before touching the map
    dropLayer(map)                      // only now remove the previous layer — no mountSeq bump: this IS the new mount
    curLayer = makeLayer(meta.anchor_lnglat, group)
    // Added last, so it sits ABOVE the cable lines and the congestion/outage overlays (which are added
    // earlier and so sit lower in the stack) — those are ground planes and shouldn't run over a
    // building. Point layers should sit above the roofs; MapView re-raises them after this mount.
    map.addLayer(curLayer)
    curDataset = dataset
    return true
  } catch (e) {
    if (my !== mountSeq) return false   // superseded by a newer mount: don't clean up its layer
    console.error('roofs.js: 3D+ daken laden faalde —', e)
    // Clean up: onAdd may have been half-done (it creates the lights before the renderer, and the
    // renderer is exactly what fails if the WebGL context is gone). Leaving the lights in place would
    // make setRoofSun think there's something to light and keep requesting frames for a missing layer.
    hideRoofs(map)
    return false
  }
}

/** Remove just the layer from the map, without cutting off an in-flight mount. */
function dropLayer(map) {
  if (curLayer && map && map.getLayer(LAYER_ID)) { try { map.removeLayer(LAYER_ID) } catch { /* ignore */ } }
  curLayer = null
  curDataset = null
}

export function hideRoofs(map) {
  mountSeq++        // cut off an in-flight showRoofs(): it may not mount anything after this
  dropLayer(map)
  curLights = null   // the lights belong to the removed layer; lastSun stays, for the next mount
  curPaint = null    // same: the mesh is gone, but lastColorSpec/curFootprints stay for the next mount
  curAnchor = null
}

/**
 * Give the roof layer the current area's BAG footprints. Always remembers them (even if 3D+ isn't on
 * yet, so the next mount has them immediately) and rebuilds the mapping of an already-mounted mesh.
 * MapView calls this on every change to the static building layer; on an area switch that is exactly
 * what corrects the mapping first built with the previous area's footprints.
 * Returns `false` if nothing is mounted — the footprints are still remembered, which is not an error.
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
 * Colour the 3D+ roofs per building. `spec` = { colors, fallback }:
 *  • `colors` — pandid -> CSS colour (any format THREE.Color reads; our tokens are hex). Anything
 *    missing — a building with no class, or a triangle that couldn't be matched to any footprint —
 *    gets `fallback`. `null` means: no map layer, so everything is `fallback`.
 *  • `fallback` — the colour for exactly those cases (accent colour with no map layer, the unknown
 *    colour from the style guide when a map layer is active).
 * Returns `false` if 3D+ isn't mounted (2D/3D, or the GLB is missing) — the assignment is still
 * remembered, so the next mount comes up correctly right away.
 */
export function setRoofColors(map, spec) {
  if (!spec) return false
  lastColorSpec = spec
  if (!applyColorSpec(spec)) return false
  map?.triggerRepaint()   // one frame, same as setRoofSun — no loop
  return true
}

/** Writes `spec` into the mounted mesh's colour attribute. false = nothing mounted. */
function applyColorSpec(spec) {
  if (!curPaint || !THREE) return false
  const { pandIds, vertPand, colorAttr } = curPaint
  if (typeof window !== 'undefined' && window.__zeroRoofs) {
    window.__zeroRoofs.colored = spec.colors ? Object.keys(spec.colors).length : 0
    window.__zeroRoofs.fallback = spec.fallback
  }
  const arr = colorAttr.array
  const c = new THREE.Color()
  // One Color object per BUILDING, not per vertex: an area with 50,000 triangle vertices would
  // otherwise parse the same CSS string 50,000 times. `null` in the table = this building falls back.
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
 * Aim and colour the 3D+ roofs' sun. `sun` = { azimuth, elevation (degrees), ambientHex,
 * ambientIntensity, sunHex, sunIntensity } — exactly what sunLight.js' `roof` block returns plus the
 * two angles from solar.js. Azimuth is measured FROM NORTH, CLOCKWISE.
 * Returns `false` if 3D+ isn't mounted (2D/3D, or the GLB is missing) — there is nothing to light,
 * which is not an error.
 */
export function setRoofSun(map, sun) {
  if (!sun) return false
  lastSun = sun
  if (!curLights || !THREE) return false
  applySunToLights(curLights, sun)
  // ONE frame, no loop. MapLibre redraws every layer (including custom ones) in that one frame, so the
  // roofs pick up the new light immediately; if nothing changed, nothing gets requested.
  map?.triggerRepaint()
  return true
}

function applySunToLights({ amb, dir }, sun) {
  amb.color.set(sun.ambientHex)
  amb.intensity = sun.ambientIntensity
  dir.color.set(sun.sunHex)
  dir.intensity = sun.sunIntensity
  // (east, north, up) = (x, y, z) in this model, so: azimuth from north clockwise, elevation above it.
  // three.js points a DirectionalLight FROM `position` TOWARD the origin, so this is the direction the
  // sun STANDS IN — the same meaning the old fixed vector had.
  const el = (sun.elevation * Math.PI) / 180
  const az = (sun.azimuth * Math.PI) / 180
  dir.position.set(Math.cos(el) * Math.sin(az), Math.cos(el) * Math.cos(az), Math.sin(el))
}

// ── TRIANGLE -> BAG BUILDING ──────────────────────────────────────────────────────────────────────
// The GLB sits in LOCAL METRES relative to the anchor: x = east, y = north (see the file header). The
// footprints arrive as GeoJSON in degrees, so they're converted to the same local metres once here —
// that way "within 6 m" really means 6 metres, not 6 degrees. At this scale (one business park, one
// neighbourhood) the flat approximation around the anchor is accurate enough; this is about which
// building is closest, not surveying.
const MERCATOR_R = 6371008.8
const M_PER_DEG_LAT = (2 * Math.PI * MERCATOR_R) / 360
/** How far outside a footprint a triangle may still belong to that building (walls, roof overhang). */
const SNAP_M = 6
/** Search-grid cell size, in metres. */
const CELL_M = 40

/**
 * Builds the mesh's colour attribute plus the vertex -> building table.
 * Returns { mesh, pandIds, vertPand, colorAttr }; `vertPand[v] = -1` if vertex v couldn't be matched
 * to any footprint.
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
  // Decided per TRIANGLE (its three vertices belong to the same face, hence the same building), in steps of 3.
  for (let t = 0; t + 2 < n; t += 3) {
    const x = (pos[t * 3] + pos[(t + 1) * 3] + pos[(t + 2) * 3]) / 3
    const y = (pos[t * 3 + 1] + pos[(t + 1) * 3 + 1] + pos[(t + 2) * 3 + 1]) / 3
    const hit = ringAt(x, y, rings, grid, cellKey)
    if (hit >= 0) { vertPand[t] = hit; vertPand[t + 1] = hit; vertPand[t + 2] = hit }
  }
  // Debug handle alongside window.__zeroMap / __zeroOverlay / __zeroSun: WebGL screenshots freeze the
  // canvas, so this is the only way to check the match rate; what's here is exactly what colouring uses.
  if (typeof window !== 'undefined') {
    let assigned = 0
    for (let v = 0; v < vertPand.length; v += 3) if (vertPand[v] >= 0) assigned++
    const tri = Math.floor(n / 3)
    window.__zeroRoofs = { rings: rings.length, triangles: tri, assigned, unassigned: tri - assigned }
  }
  return { mesh, pandIds: rings.map((r) => r.pandid), vertPand, colorAttr }
}

/** Footprints as rings in local metres, with their bounding box. */
function ringsInLocalMeters(anchorLngLat, footprints) {
  const [lng0, lat0] = anchorLngLat
  const mPerDegLng = M_PER_DEG_LAT * Math.cos((lat0 * Math.PI) / 180)
  const out = []
  for (const f of footprints?.features ?? []) {
    const pandid = String(f.properties?.pandid ?? '')
    const g = f.geometry
    if (!pandid || !g) continue
    // Outer ring only: an inner courtyard doesn't change which building a roof belongs to.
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

/** Which ring (x, y) belongs to: the ring containing it first, else the nearest edge within SNAP_M. */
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
      // The two lights are CREATED here but no longer AIMED here: their colour, strength and direction
      // come from setRoofSun(), and the last sun that was set is applied immediately so 3D+ comes up at
      // the clock's current position. With no clock yet: FALLBACK_SUN (south, 45°).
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
      // model: anchor in mercator + metres->mercator scale; (east, north, up) -> (+x, -y, +z)
      const model = new THREE.Matrix4()
        .makeTranslation(mc.x, mc.y, mc.z)
        .multiply(new THREE.Matrix4().makeScale(s, -s, s))
      const arr = args && args.defaultProjectionData ? args.defaultProjectionData.mainMatrix : args
      const proj = new THREE.Matrix4().fromArray(arr)
      this.camera.projectionMatrix = proj.multiply(model)
      this.renderer.resetState()
      this.renderer.render(this.scene, this.camera)
    },
  }
}