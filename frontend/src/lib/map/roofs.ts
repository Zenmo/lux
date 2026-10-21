// roofs.js — 3D+ real LoD2.2 roofs, rendered as a three.js layer inside the MapLibre map.
//
// THE GEOMETRY COMES FROM THE ENGINE (`GET /buildings-3d`), no longer from a static GLB. Per building a
// list of SURFACES, each a ring of [lat, lon, height_m], plus one anchor for the whole model. They are
// converted here to LOCAL metres relative to that anchor, z-up = (east, north, up). The custom layer
// places the anchor on the ground (mercator) and scales metres -> mercator; (east, north, up) becomes
// (+x, -y, +z) because mercator y runs south. Per MapLibre 5: projection =
// args.defaultProjectionData.mainMatrix.
//
// Fails safe: if the area has no buildings to draw (or three.js is missing), showRoofs() returns false and
// the 3D+ view in MapView.svelte falls back to the 3D extrusion.
//
// A building the map draws but `/buildings-3d` has no shell for gets an ESTIMATED BLOCK instead — see
// BUILDINGS WITHOUT A SHELL below. An area without a single shell is then all blocks.
//
//   showRoofs(map, dataset, color, footprints) -> Promise<boolean>   // true once the roofs are actually mounted
//   hideRoofs(map) -> void
//   setRoofSun(map, sun) -> boolean                      // aim + colour the light; see THE SUN below
//   setRoofColors(map, spec) -> boolean                  // per-building colour; see THE MAP LAYER IN 3D+ below
//
// ── THE MAP LAYER IN 3D+ ───────────────────────────────────────────────────────────────────────────
// All buildings share one mesh and one material; each building gets its own colour through a
// per-vertex colour attribute on that shared mesh, so the whole layer still draws in a single call.
//
// ── WHICH TRIANGLE BELONGS TO WHICH BUILDING (used to be the hardest part of this file) ─────────────
// The old GLB was one unnamed, merged mesh (business park: 11,978 triangles, 1 mesh, 0 names) — glTF is
// a DRAWING format and has nowhere to put a building id. The link was therefore RECONSTRUCTED from the
// geometry on every mount: centroid of the triangle in local metres, first the footprint containing it,
// otherwise the nearest edge within 6 m. That cost ~120 lines plus a search grid, reached 99.4 %
// (business park), and on top of that hung on a SEPARATELY loading geojson — hence a
// `setRoofFootprints()` that corrected the link afterwards, and an area-switch race that needed its own
// cover.
//
// All of that is gone. `/buildings-3d` delivers the surfaces PER BUILDING, so the link is written at the
// moment the vertices are written and is correct by definition — no heuristic, no 0.6 % remainder, no
// second source that has to arrive in time.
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
import maplibregl from "maplibre-gl"
import { client } from "../client.js"
import type { Buildings3dResponse, GeoBuilding } from "lux-shared"

// three.js is heavy (~600 kB) and only needed for 3D+, so it is lazy-loaded (its own chunk) the first
// time someone picks 3D+. That keeps the app's first paint light.
const LAYER_ID = "bag-roofs"
let curLayer: any = null
let curDataset: string | null = null
// Held as `any` on purpose, though @types/three does provide the real module type: typing it makes every
// use after `await ensureThree()` a "possibly null" error (22 of them), and the lazy-load invariant — the
// module is there once ensureThree() has resolved — is not something a nullable module variable can express.
let THREE: any = null
// The mounted layer's two lights, so the sun can be re-aimed on every tick without touching the layer;
// and the last sun that was set, so 3D+ ALWAYS mounts at the clock's position (switch 3D+ on at 21:00
// and the roofs come up under an evening sun, not a midday one).
let curLights: { ambient: any; directional: any } | null = null
let lastSun: RoofSun | null = null
// The mounted meshes plus their vertex -> building tables, so a map-layer switch only has to overwrite the
// colour attributes. Two meshes at most: the shells, and the estimated blocks. `lastColorSpec` remembers
// the last colour assignment so 3D+ also comes up already coloured for the active map layer after a
// re-mount, just like the sun above.
/** The three.js objects stay `any`; the data fields are checked. */
type MeshPart = {
    mesh: any
    pandIds: string[]
    vertPand: Int32Array
}
type CurPaint = MeshPart & { colorAttr: any }
let curPaints: CurPaint[] = []
let curAnchor: number[] | null = null // [lon, lat] of the mounted layer
let lastColorSpec: RoofColorSpec | null = null // { colors: Record<pandid, hex>|null, fallback: hex }
let curHeights: Record<string, number> | null = null // { [pandid]: ridgeHeight_m } for the mounted area — see roofHeights()
// Sequence number of the current mount. showRoofs() is async (one API call), so two calls in quick
// succession — switching area while 3D+ is on — can overlap. Only the LAST one may still act: an older
// call that resolves later stops, and certainly never tears down the newer call's layer.
let mountSeq = 0
// Used only if nobody has ever set a sun (MapView does, on every map load): sun in the south at 45°,
// a position that genuinely occurs at this latitude between March and September.
const FALLBACK_SUN: RoofSun = {
    azimuth: 180,
    elevation: 45,
    ambientHex: "#ffffff",
    ambientIntensity: 1.7,
    sunHex: "#fff6ea",
    sunIntensity: 1.3,
}

/** Per-building roof colours: pandid -> CSS colour, plus the colour for everything not in that table. */
export type RoofColorSpec = {
    colors: Record<string, string> | null
    fallback: string
}

/** The sun aimed at the 3D+ roofs: two angles from solar.js plus the roof block from sunLight.js. */
export type RoofSun = {
    azimuth: number
    elevation: number
    ambientHex: string
    ambientIntensity: number
    sunHex: string
    sunIntensity: number
}

async function ensureThree() {
    if (THREE) {
        return
    }
    // Just the core now: the GLTFLoader went with the GLB, since the geometry is built here instead.
    THREE = await import("three")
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
export async function showRoofs(
    map: maplibregl.Map | null,
    dataset: string,
    color: string,
    footprints: readonly GeoBuilding[],
    force = false,
) {
    if (!map) {
        return false
    }
    // Already on for this area? Then there is nothing to do — UNLESS the caller knows the data itself
    // changed. A scenario can pause or resume a connection, and the building should then disappear from
    // or appear on the map without anyone touching the view. The server decides that (`isDrawn`), so the
    // only way to notice is to fetch again.
    if (
        !force
        && curLayer
        && curDataset === dataset
        && map.getLayer(LAYER_ID)
    ) {
        return true
    }
    const mySeq = ++mountSeq
    try {
        await ensureThree()
        if (mySeq !== mountSeq) {
            return false
        }
        const payload = await client.fetchBuildings3d(dataset)
        if (mySeq !== mountSeq) {
            return false
        } // a newer mount has started; this one leaves the map alone
        const built = buildGeometry(payload, footprints)
        if (!built) {
            return false
        } // this area has no buildings to draw: 3D+ falls back to the extrusion
        const { group, shells, blocks, anchor, fanFallbacks, heights } = built

        // Material: double-sided (a flipped face never becomes a black hole), plus roof edges
        // (EdgesGeometry, folds >= 30°) for the crisp LoD2.2 look. Hard face normals give the faceted roofs.
        //
        // COLOUR LIVES IN THE VERTICES, NOT THE MATERIAL. `vertexColors` multiplies the vertex colour by
        // `material.color`, so that must be WHITE — otherwise every building colour would be tinted again
        // on top of it. The `color` argument is now the FALLBACK colour (no map layer = everything accent).
        const mat = new THREE.MeshLambertMaterial({
            color: 0xffffff,
            vertexColors: true,
            side: THREE.DoubleSide,
            transparent: true,
            opacity: 0.92,
            depthWrite: true,
        })
        const edgeMat = new THREE.LineBasicMaterial({ color: 0x0b0f15 })
        if (shells) {
            shells.mesh.material = mat
            shells.mesh.add(
                new THREE.LineSegments(
                    new THREE.EdgesGeometry(shells.mesh.geometry, 30),
                    edgeMat,
                ),
            )
        }
        // ESTIMATED BLOCKS LOOK ESTIMATED: fainter faces and edges, so a guess never passes for a measured
        // shell. No depth writes, and drawn after the shells: a block is see-through, so the shells behind it
        // must already be in the depth buffer and must not be cut away by it.
        if (blocks) {
            blocks.mesh.material = new THREE.MeshLambertMaterial({
                color: 0xffffff,
                vertexColors: true,
                side: THREE.DoubleSide,
                transparent: true,
                opacity: 0.5,
                depthWrite: false,
            })
            blocks.mesh.renderOrder = 1
            blocks.mesh.add(
                new THREE.LineSegments(
                    new THREE.EdgesGeometry(blocks.mesh.geometry, 30),
                    new THREE.LineBasicMaterial({
                        color: 0x0b0f15,
                        transparent: true,
                        opacity: 0.35,
                    }),
                ),
            )
        }

        // The triangle -> building link now COMES FROM THE DATA: every surface arrived under its own building
        // id, so `vertPand` was already filled while the vertices were written. What used to stand here —
        // RECONSTRUCTING that link from the geometry, with a search grid and a 6 m radius, on every mount — is gone.
        curAnchor = anchor
        curHeights = heights
        curPaints = [shells, blocks]
            .filter((part): part is MeshPart => part !== null)
            .map((part) => ({
                ...part,
                colorAttr: part.mesh.geometry.getAttribute("color"),
            }))
        if (typeof window !== "undefined") {
            window.__zeroRoofs = {
                dataset,
                panden: shells?.pandIds.length ?? 0,
                estimated: blocks?.pandIds.length ?? 0,
                triangles:
                    ((shells?.vertPand.length ?? 0)
                        + (blocks?.vertPand.length ?? 0))
                    / 3,
                fanFallbacks,
            }
        }
        applyColorSpec(
            lastColorSpec ?? { colors: null, fallback: color || "#007e84" },
        )

        if (mySeq !== mountSeq) {
            return false
        } // last chance to back off before touching the map
        dropLayer(map) // only now remove the previous layer — no mountSeq bump: this IS the new mount
        curLayer = makeLayer(anchor, group)
        // Added LAST, so ABOVE the cable lines and the congestion/outage overlays (which are added later and
        // therefore sit at the top of the stack). That is right: those are ground planes and shouldn't run
        // over a building. The POINT layers should sit above; MapView re-raises them after this mount.
        map.addLayer(curLayer)
        curDataset = dataset
        return true
    } catch (error) {
        if (mySeq !== mountSeq) {
            return false
        } // superseded by a newer mount: don't clean up its layer
        console.error("roofs.js: loading 3D+ roofs failed —", error)
        // Clean up: onAdd may have been half-done (it creates the lights before the renderer, and the
        // renderer is exactly what fails if the WebGL context is gone). Leaving the lights in place would
        // make setRoofSun think there's something to light and keep requesting frames for a missing layer.
        hideRoofs(map)
        return false
    }
}

/** Remove just the layer from the map, without cutting off an in-flight mount. */
function dropLayer(map: maplibregl.Map | null) {
    if (curLayer && map && map.getLayer(LAYER_ID)) {
        try {
            map.removeLayer(LAYER_ID)
        } catch {
            /* ignore */
        }
    }
    curLayer = null
    curDataset = null
}

export function hideRoofs(map: maplibregl.Map | null) {
    mountSeq++ // cut off an in-flight showRoofs(): it may not mount anything after this
    dropLayer(map)
    curLights = null // the lights belong to the removed layer; lastSun stays, for the next mount
    curPaints = [] // same: the meshes are gone, but lastColorSpec stays for the next mount
    curAnchor = null
    curHeights = null // no roofs left, so no heights to build a click target from either
}

/**
 * RIDGE HEIGHT PER BUILDING for the mounted area — `{ [pandid]: metres }`, or `null` when 3D+ is off.
 *
 * WHY THIS EXISTS. In 3D+, MapLibre's `houses-ext` is the invisible CLICK TARGET underneath these roofs:
 * the three.js layer does no picking of its own (no raycaster), and `houses-fill` is off in 3D. Without a
 * height to extrude, that target doesn't exist and buildings in 3D+ stop being clickable.
 *
 * Until WP1 the height came from the static geojson (`h`, from 3DBAG). That is gone, and `/geo` carries no
 * height. `/buildings-3d` does — every vertex of every roof surface is `[lat, lon, height_m]` — and in 3D+
 * that response has by definition already arrived. So no second source and no second request: the height
 * falls out of building the geometry that runs through it anyway.
 *
 * CONSEQUENCE WORTH KNOWING: the click target exists for exactly the buildings 3D+ draws — the shells, and
 * the estimated blocks for buildings without one, at the block's height. An area without a single shell is
 * all blocks, at the default height. Only an area with no buildings to draw has no heights, and then the
 * old fallback "3D+ without roofs falls back to the visible extrusion" has nothing to extrude either. See WP6a.
 */
export function roofHeights() {
    return curHeights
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
export function setRoofColors(map: maplibregl.Map | null, spec: RoofColorSpec) {
    if (!spec) {
        return false
    }
    lastColorSpec = spec
    if (!applyColorSpec(spec)) {
        return false
    }
    map?.triggerRepaint() // one frame, same as setRoofSun — no loop
    return true
}

/** Writes `spec` into the mounted meshes' colour attributes. false = nothing mounted. */
function applyColorSpec(spec: RoofColorSpec) {
    if (!curPaints.length || !THREE) {
        return false
    }
    if (typeof window !== "undefined" && window.__zeroRoofs) {
        window.__zeroRoofs.colored = spec.colors
            ? Object.keys(spec.colors).length
            : 0
        window.__zeroRoofs.fallback = spec.fallback
    }
    const color = new THREE.Color()
    // One Color object per BUILDING, not per vertex: an area with 50,000 triangle vertices would
    // otherwise parse the same CSS string 50,000 times. `null` in the table = this building falls back.
    const fallback = new THREE.Color()
    fallback.set(spec.fallback || "#007e84")
    for (const { pandIds, vertPand, colorAttr } of curPaints) {
        const arr = colorAttr.array
        const rgb = pandIds.map((pid: string) => {
            const hex = spec.colors ? spec.colors[pid] : null
            if (!hex) {
                return null
            }
            color.set(hex)
            return [color.r, color.g, color.b]
        })
        for (
            let vertexIndex = 0;
            vertexIndex < vertPand.length;
            vertexIndex++
        ) {
            const pandIndex = vertPand[vertexIndex]
            const rgbTriple = pandIndex >= 0 ? rgb[pandIndex] : null
            if (rgbTriple) {
                arr[vertexIndex * 3] = rgbTriple[0]
                arr[vertexIndex * 3 + 1] = rgbTriple[1]
                arr[vertexIndex * 3 + 2] = rgbTriple[2]
            } else {
                arr[vertexIndex * 3] = fallback.r
                arr[vertexIndex * 3 + 1] = fallback.g
                arr[vertexIndex * 3 + 2] = fallback.b
            }
        }
        colorAttr.needsUpdate = true
    }
    return true
}

/**
 * Aim and colour the 3D+ roofs' sun. `sun` = { azimuth, elevation (degrees), ambientHex,
 * ambientIntensity, sunHex, sunIntensity } — exactly what sunLight.js' `roof` block returns plus the
 * two angles from solar.js. Azimuth is measured FROM NORTH, CLOCKWISE.
 * Returns `false` if 3D+ isn't mounted (2D/3D, or the GLB is missing) — there is nothing to light,
 * which is not an error.
 */
export function setRoofSun(map: maplibregl.Map | null, sun: RoofSun | null) {
    if (!sun) {
        return false
    }
    lastSun = sun
    if (!curLights || !THREE) {
        return false
    }
    applySunToLights(curLights, sun)
    // ONE frame, no loop. MapLibre redraws every layer (including custom ones) in that one frame, so the
    // roofs pick up the new light immediately; if nothing changed, nothing gets requested.
    map?.triggerRepaint()
    return true
}

function applySunToLights(
    { ambient, directional }: { ambient: any; directional: any },
    sun: RoofSun,
) {
    ambient.color.set(sun.ambientHex)
    ambient.intensity = sun.ambientIntensity
    directional.color.set(sun.sunHex)
    directional.intensity = sun.sunIntensity
    // (east, north, up) = (x, y, z) in this model, so: azimuth from north clockwise, elevation above it.
    // three.js points a DirectionalLight FROM `position` TOWARD the origin, so this is the direction the
    // sun STANDS IN — the same meaning the old fixed vector had.
    const elevationRad = (sun.elevation * Math.PI) / 180
    const azimuthRad = (sun.azimuth * Math.PI) / 180
    directional.position.set(
        Math.cos(elevationRad) * Math.sin(azimuthRad),
        Math.cos(elevationRad) * Math.cos(azimuthRad),
        Math.sin(elevationRad),
    )
}

// ── FROM /buildings-3d TO A MESH ───────────────────────────────────────────────────────────────────
// The engine delivers per building a list of SURFACES, each a ring of [lat, lon, height_m]. They are
// converted here to the LOCAL METRES the layer draws in (x = east, y = north, z = up, origin at the
// anchor) and turned into triangles. At this scale — one business park, one neighbourhood — the flat
// approximation around the anchor is accurate enough by a wide margin.
const MERCATOR_R = 6371008.8
const M_PER_DEG_LAT = (2 * Math.PI * MERCATOR_R) / 360
// The ground faces sit at height 0, exactly on the basemap, and that flickers (z-fighting). The whole
// stack therefore drops half a metre — the same `sink_m` the old GLB builder already applied.
const SINK_M = 0.5
// Lower bound for a surface still worth drawing. 1 cm2 is far below anything that could be a real part
// of a building, and far above the degenerate scraps an outline reconstruction leaves behind.
const MIN_SURFACE_M2 = 0.01

/**
 * Builds the three.js geometry from the `/buildings-3d` response.
 *
 * WHY THIS IS ONLY ~40 LINES. The most expensive code in this file used to live here: the GLB was one
 * unnamed soup of triangles with no building identity, so on EVERY mount it was reconstructed which
 * triangle belonged to which building — point-in-polygon against the BAG footprints, with a search grid
 * and a 6 m radius for the walls. That reached 99.4 % (business park). Now every surface arrives UNDER
 * ITS OWN building id, so the link is written while the vertices are written, and is correct by definition.
 *
 * Returns `{ group, shells, blocks, anchor }` — `shells` and `blocks` each `null` when there are none — or
 * `null` if this area has no buildings to draw at all. 3D+ then falls back cleanly to the MapLibre
 * extrusion, exactly as it did for a missing GLB.
 */
function buildGeometry(
    payload: Buildings3dResponse | null,
    footprints: readonly GeoBuilding[],
) {
    if (!payload) {
        return null
    }
    const buildings = payload.buildingsArray
    let lat0 = payload.anchorLat
    let lon0 = payload.anchorLon
    // An area without a shell AND without a region gets (0, 0) as its anchor from the engine. Measured from
    // there, blocks in the Netherlands would sit on the coarse float grid the anchor exists to avoid (see
    // Buildings3dResponse), so a footprint corner takes its place.
    if (lat0 === 0 && lon0 === 0) {
        const corner = footprints.find(
            (footprint) => (footprint.pointsArray?.length ?? 0) > 0,
        )?.pointsArray?.[0]
        if (corner) {
            ;[lat0, lon0] = corner
        }
    }
    const mPerDegLon = M_PER_DEG_LAT * Math.cos((lat0 * Math.PI) / 180)

    const positions: number[] = []
    const pandIds: string[] = []
    const pandOfVertex: number[] = []
    // RIDGE HEIGHT PER BUILDING, picked up while we walk every vertex anyway. Not for this layer — that
    // draws the real surfaces — but for MapLibre's `houses-ext`, which in 3D+ sits under the roofs as the
    // invisible CLICK TARGET. See `roofHeights()` below.
    const heights: Record<string, number> = {}
    // Where each shell stands and how high it typically is: what an estimated block takes its height from.
    const shellSpots: ShellSpot[] = []

    // One ring to local metres. The closing last vertex (equal to the first) is dropped: it has no place in
    // a triangle, and the ear clipper below would strip it itself — after which the indices it returns would
    // no longer line up with our vertex list.
    const toLocal = (ring: number[][]) => {
        const closed =
            ring.length > 3 && samePoint(ring[0], ring[ring.length - 1])
        return (closed ? ring.slice(0, -1) : ring).map((point) => [
            (point[1] - lon0) * mPerDegLon,
            (point[0] - lat0) * M_PER_DEG_LAT,
            point[2] - SINK_M,
        ])
    }

    let fanFallbacks = 0
    for (const building of buildings) {
        const surfaces = building.surfacesArray
        if (!surfaces.length) {
            continue
        }
        const pandIndex = pandIds.length
        let wrote = false
        let top = 0
        // For this shell's ShellSpot: the middle of its corners, and the heights of those above ground.
        let sumX = 0,
            sumY = 0,
            corners = 0
        const raisedHeights: number[] = []
        for (const surface of surfaces) {
            // THE HIGHEST VERTEX, not a representative height. The geojson carried 3DBAG's own `h`, which is a
            // MEASURE OF THE ROOF — compared across the buildings that have both: median difference +0.14 m
            // (business park) and +0.02 m (residential), so the same number for ordinary buildings. They diverge
            // on buildings with a protrusion: 0505100000063930 has 60 surfaces with median 6.8 m and top 18.0 m,
            // where 3DBAG said 6.9 m. For a CLICK TARGET the top wins: a target that stops at 6.9 m leaves the
            // part you can see unclickable. And on 22 buildings 3DBAG's `h` sat ABOVE this geometry — this number
            // comes from the surfaces that are actually drawn, so target and image can no longer drift apart.
            //
            // The height comes from the RAW ring: `toLocal` subtracts SINK_M to avoid z-fighting, and that is a
            // drawing trick with no business being in a building height.
            const points = surface.pointsArray
            for (const point of points) {
                if (point[2] > top) {
                    top = point[2]
                }
                if (point[2] > ABOVE_GROUND_M) {
                    raisedHeights.push(point[2])
                }
            }
            // To local metres first, only then triangulate: that way the split happens in a space where both
            // axes share a unit. In degrees x is squeezed ~1.6x relative to y at this latitude, which skews the
            // angles the ear clipping decides on.
            const outer = toLocal(points)
            for (const point of outer) {
                sumX += point[0]
                sumY += point[1]
                corners++
            }
            if (outer.length < 3) {
                continue
            }
            // SKIP DEGENERATE SURFACES. A ring whose vertices are all collinear has no area but does have
            // length, and the roof-edge lines then draw a streak along it straight across a roof. The normal
            // that follows from it is also a division by near-zero.
            if (area3d(outer) < MIN_SURFACE_M2) {
                continue
            }
            // HOLES. A roof surface with installations on it arrives as outline + openings; without them it
            // would be paved over. `pts` is the outline followed by each hole, because that is the order the ear
            // clipper returns its indices in.
            const holes = surface.ringsArray
                .map(toLocal)
                .filter((hole) => hole.length >= 3)
            const pts = holes.length ? [...outer, ...holes.flat()] : outer
            const triangles = triangulate(outer, holes)
            if (!triangles) {
                fanFallbacks++
            }
            // The fan fallback knows no holes: better a paved-over roof than a hole in the building.
            for (const [i0, i1, i2] of triangles ?? fan(outer)) {
                positions.push(pts[i0][0], pts[i0][1], pts[i0][2])
                positions.push(pts[i1][0], pts[i1][1], pts[i1][2])
                positions.push(pts[i2][0], pts[i2][1], pts[i2][2])
                pandOfVertex.push(pandIndex, pandIndex, pandIndex)
                wrote = true
            }
        }
        if (wrote) {
            pandIds.push(String(building.id ?? ""))
            if (top > 0) {
                heights[String(building.id ?? "")] = top
            }
            if (raisedHeights.length) {
                shellSpots.push({
                    x: sumX / corners,
                    y: sumY / corners,
                    height_m: median(raisedHeights),
                })
            }
        }
    }
    const shells = positions.length
        ? toMeshPart(positions, pandIds, pandOfVertex)
        : null
    const blocks = buildBlocks(
        footprints,
        new Set(pandIds),
        shellSpots,
        heights,
        (lat, lon) => [(lon - lon0) * mPerDegLon, (lat - lat0) * M_PER_DEG_LAT],
    )
    if (!shells && !blocks) {
        return null
    }
    const group = new THREE.Group()
    if (shells) {
        group.add(shells.mesh)
    }
    if (blocks) {
        group.add(blocks.mesh)
    }
    return {
        group,
        shells,
        blocks,
        anchor: [lon0, lat0],
        fanFallbacks,
        heights,
    }
}

/** One mesh with an (empty) per-vertex colour attribute, plus its vertex -> building table. */
function toMeshPart(
    positions: number[],
    pandIds: string[],
    pandOfVertex: number[],
): MeshPart {
    const geom = new THREE.BufferGeometry()
    geom.setAttribute(
        "position",
        new THREE.BufferAttribute(new Float32Array(positions), 3),
    )
    // Hard face normals on non-indexed vertices = the faceted LoD2.2 look the GLB branch gave too.
    geom.computeVertexNormals()
    geom.setAttribute(
        "color",
        new THREE.BufferAttribute(new Float32Array(positions.length), 3),
    )
    return {
        mesh: new THREE.Mesh(geom),
        pandIds,
        vertPand: Int32Array.from(pandOfVertex),
    }
}

// ── BUILDINGS WITHOUT A SHELL ──────────────────────────────────────────────────────────────────────
// 3DBAG lags behind the BAG: a building finished after its latest height scan has no shell, and the
// project data leaves it that way on purpose — Buildings3D_ holds measured shells only. Left out, 3D+
// shows a gap where the 2D map shows a building, and that building can't be clicked. So it is drawn as
// a BLOCK: its 2D footprint from `/geo`, raised to the median height of the nearest shells, with a flat
// roof. Made on screen, never written back, and drawn fainter than a shell (see showRoofs).
const BLOCK_NEIGHBOURS = 5
// The height of every block in an area without a single shell, where there is no median to take: an area
// whose project has no Buildings3D_ (yet) is then all blocks instead of an empty 3D+.
const DEFAULT_BLOCK_HEIGHT_M = 5
// A shell corner below this is on the ground. The corners above it are roof and wall tops; their median
// is the shell's typical height — its roof height when flat, between eaves and ridge when pitched, which
// suits a flat block better than the ridge height in `heights` does.
const ABOVE_GROUND_M = 0.1

/** Where a shell stands (local metres) and how high it typically is. */
type ShellSpot = { x: number; y: number; height_m: number }

/**
 * The estimated blocks for the `footprints` that have no shell, or `null` when there are none to draw.
 * Each block's height also goes into `heights`, so it gets a click target just like a shell.
 */
function buildBlocks(
    footprints: readonly GeoBuilding[],
    shellIds: Set<string>,
    shellSpots: ShellSpot[],
    heights: Record<string, number>,
    toLocal: (lat: number, lon: number) => number[],
): MeshPart | null {
    const positions: number[] = []
    const pandIds: string[] = []
    const pandOfVertex: number[] = []
    for (const footprint of footprints) {
        const pandId = String(footprint.id ?? "")
        if (!pandId || shellIds.has(pandId)) {
            continue
        }
        // `/geo` rings arrive closed; the repeated first point has no place in a wall or a triangle.
        const points = footprint.pointsArray ?? []
        const first = points[0]
        const last = points[points.length - 1]
        const closed =
            points.length > 3 && first[0] === last[0] && first[1] === last[1]
        const ring = (closed ? points.slice(0, -1) : points).map(([lat, lon]) =>
            toLocal(lat, lon),
        )
        if (ring.length < 3) {
            continue
        }
        const height_m = shellSpots.length
            ? nearestShellHeight(ring, shellSpots)
            : DEFAULT_BLOCK_HEIGHT_M

        // Same sink as the shells, so a block's foot lines up with theirs.
        const bottom = -SINK_M
        const top = height_m - SINK_M
        const roof = ring.map(([x, y]) => [x, y, top])
        if (area3d(roof) < MIN_SURFACE_M2) {
            continue
        }
        const pandIndex = pandIds.length
        const write = (point: number[]) => {
            positions.push(point[0], point[1], point[2])
            pandOfVertex.push(pandIndex)
        }
        for (const [i0, i1, i2] of triangulate(roof) ?? fan(roof)) {
            write(roof[i0])
            write(roof[i1])
            write(roof[i2])
        }
        // One wall per footprint edge, as two triangles. No floor: it sits below the basemap anyway.
        for (let index = 0; index < ring.length; index++) {
            const [ax, ay] = ring[index]
            const [bx, by] = ring[(index + 1) % ring.length]
            const wall = [
                [ax, ay, bottom],
                [bx, by, bottom],
                [bx, by, top],
                [ax, ay, top],
            ]
            if (area3d(wall) < MIN_SURFACE_M2) {
                continue
            }
            for (const corner of [0, 1, 2, 0, 2, 3]) {
                write(wall[corner])
            }
        }
        pandIds.push(pandId)
        heights[pandId] = height_m
    }
    return pandIds.length ? toMeshPart(positions, pandIds, pandOfVertex) : null
}

/** Median typical height of the BLOCK_NEIGHBOURS shells nearest to a footprint ring (all of them if fewer). */
function nearestShellHeight(ring: number[][], shellSpots: ShellSpot[]) {
    const middleX = ring.reduce((sum, point) => sum + point[0], 0) / ring.length
    const middleY = ring.reduce((sum, point) => sum + point[1], 0) / ring.length
    const distance = (spot: ShellSpot) =>
        Math.hypot(spot.x - middleX, spot.y - middleY)
    const nearest = [...shellSpots]
        .sort((spot1, spot2) => distance(spot1) - distance(spot2))
        .slice(0, BLOCK_NEIGHBOURS)
    return median(nearest.map((spot) => spot.height_m))
}

/** Median of a non-empty list. */
function median(values: number[]) {
    const sorted = [...values].sort((value1, value2) => value1 - value2)
    const middle = Math.floor(sorted.length / 2)
    return sorted.length % 2
        ? sorted[middle]
        : (sorted[middle - 1] + sorted[middle]) / 2
}

/**
 * Split one surface into triangles. Returns index triples into `pts`, or `null` if it failed.
 *
 * WHY NOT A FAN FROM VERTEX 0. That was the first version and it was visibly wrong. A fan is only correct
 * for CONVEX rings, and these are often not: measured on the real data, 18.6 % of the surfaces on the
 * business park are concave and 28.3 % in the residential area, with rings up to 88 vertices. On a concave
 * ring the fan lays triangles OUTSIDE the surface, with flipped normals — those shade wrongly and the
 * roof-edge lines (EdgesGeometry, folds >= 30°) draw black streaks straight across the building.
 *
 * three.js ships an ear clipper of its own (`ShapeUtils.triangulateShape`, earcut), so this costs no extra
 * package. It works in 2D, so the surface is flattened first: determine the normal (Newell, robust for
 * near-planar rings), then drop the largest component of that normal. That is the projection which
 * squashes the surface least — along the other two axes the shape, and so the concavity, is preserved.
 */
function triangulate(pts: number[][], holes: number[][][] = []) {
    const count = pts.length
    if (count === 3 && !holes.length) {
        return [[0, 1, 2]]
    }
    // Newell: sum the edges; works even when the ring isn't exactly planar (and it never entirely is).
    let nx = 0,
        ny = 0,
        nz = 0
    for (let index = 0; index < count; index++) {
        const point1 = pts[index],
            point2 = pts[(index + 1) % count]
        nx += (point1[1] - point2[1]) * (point1[2] + point2[2])
        ny += (point1[2] - point2[2]) * (point1[0] + point2[0])
        nz += (point1[0] - point2[0]) * (point1[1] + point2[1])
    }
    const ax = Math.abs(nx),
        ay = Math.abs(ny),
        az = Math.abs(nz)
    if (ax + ay + az < 1e-12) {
        return null
    } // degenerate surface with no area
    // Drop the axis with the largest normal component; the other two carry the shape. Outline and holes must
    // go through the SAME projection, or they no longer lie in the same flat plane.
    const project =
        az >= ax && az >= ay
            ? (point: number[]) => new THREE.Vector2(point[0], point[1])
            : ax >= ay
              ? (point: number[]) => new THREE.Vector2(point[1], point[2])
              : (point: number[]) => new THREE.Vector2(point[2], point[0])
    try {
        // The indices this returns run over the outline FOLLOWED BY each hole, in this order — the caller
        // builds its vertex list exactly that way.
        const triangles = THREE.ShapeUtils.triangulateShape(
            pts.map(project),
            holes.map((hole) => hole.map(project)),
        )
        return triangles.length ? triangles : null
    } catch {
        return null // the caller falls back to the fan: better something rough than a hole in the building
    }
}

/** Area of a ring in 3D (Newell). Zero for vertices that are all collinear. */
function area3d(pts: number[][]) {
    let nx = 0,
        ny = 0,
        nz = 0
    for (let index = 0; index < pts.length; index++) {
        const point1 = pts[index],
            point2 = pts[(index + 1) % pts.length]
        nx += (point1[1] - point2[1]) * (point1[2] + point2[2])
        ny += (point1[2] - point2[2]) * (point1[0] + point2[0])
        nz += (point1[0] - point2[0]) * (point1[1] + point2[1])
    }
    return Math.hypot(nx, ny, nz) / 2
}

/** Fallback when triangulation fails. Rough on a concave ring, but better than a missing surface. */
function fan(pts: number[][]) {
    const out = []
    for (let index = 1; index + 1 < pts.length; index++) {
        out.push([0, index, index + 1])
    }
    return out
}

const samePoint = (point1: number[], point2: number[]) =>
    Math.abs(point1[0] - point2[0]) < 1e-9
    && Math.abs(point1[1] - point2[1]) < 1e-9
    && Math.abs(point1[2] - point2[2]) < 1e-6

// The layer object is `any` by design: MapLibre calls `onAdd`/`render` with ITS OWN `this` shape
// (camera, scene, renderer hung off the layer), which no local type can describe without fighting the
// library's own CustomLayerInterface.
function makeLayer(anchorLngLat: number[], group: any): any {
    const mercatorCoord = maplibregl.MercatorCoordinate.fromLngLat(
        { lng: anchorLngLat[0], lat: anchorLngLat[1] },
        0,
    )
    const scale = mercatorCoord.meterInMercatorCoordinateUnits()
    return {
        id: LAYER_ID,
        type: "custom",
        renderingMode: "3d",
        onAdd(map: any, gl: any) {
            this.camera = new THREE.Camera()
            this.scene = new THREE.Scene()
            // The two lights are CREATED here but no longer AIMED here: their colour, strength and direction
            // come from setRoofSun(), and the last sun that was set is applied immediately so 3D+ comes up at
            // the clock's current position. With no clock yet: FALLBACK_SUN (south, 45°).
            const ambientLight = new THREE.AmbientLight(0xffffff, 1.7)
            const directionalLight = new THREE.DirectionalLight(0xfff6ea, 1.3)
            curLights = { ambient: ambientLight, directional: directionalLight }
            applySunToLights(curLights, lastSun || FALLBACK_SUN)
            this.scene.add(ambientLight)
            this.scene.add(directionalLight)
            this.scene.add(group)
            this.renderer = new THREE.WebGLRenderer({
                canvas: map.getCanvas(),
                context: gl,
                antialias: true,
            })
            this.renderer.autoClear = false
            this.map = map
        },
        render(gl: any, args: any) {
            // model: anchor in mercator + metres->mercator scale; (east, north, up) -> (+x, -y, +z)
            const model = new THREE.Matrix4()
                .makeTranslation(
                    mercatorCoord.x,
                    mercatorCoord.y,
                    mercatorCoord.z,
                )
                .multiply(new THREE.Matrix4().makeScale(scale, -scale, scale))
            const matrixArray =
                args && args.defaultProjectionData
                    ? args.defaultProjectionData.mainMatrix
                    : args
            const projectionMatrix = new THREE.Matrix4().fromArray(matrixArray)
            this.camera.projectionMatrix = projectionMatrix.multiply(model)
            this.renderer.resetState()
            this.renderer.render(this.scene, this.camera)
        },
    }
}
