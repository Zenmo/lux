// fetch-3dbag.mjs — the real LoD2.2 ingest: 3DBAG -> Buildings3D + RoofSurfaces CSV.
//
// Replaces tools/extract-3d-polygons.mjs, which recovered geometry from a pre-built GLB and could only
// approximate it. That script reconstructed surface outlines from a triangle soup and got them wrong in
// ways that showed on screen (see its own header). This one asks the source, which hands surfaces over
// as surfaces. Delete the recovery script once this has run for every project.
//
// WHERE THIS REALLY BELONGS. A separate application generates the project data (Buildings_<project>.xlsx
// and friends); this logic ends up there. It lives in tools/ because that is where the script it replaces
// lived, and because regenerating project data should be something a person runs deliberately — not a
// side effect of a build.
//
// ── WHAT THE API GIVES, MEASURED 2026-08-28 ─────────────────────────────────────────────────────────
// No API key, CC BY 4.0. One CRS only: EPSG:7415 = RD New (EPSG:28992) + NAP height. There is NO WGS84
// output option, so the transform below is mandatory rather than a convenience.
//
// PAGING HAS A TRAP. `numberReturned` counts CityObjects, and every pand is TWO of them (a Building plus
// a BuildingPart); the offsets in the `next` link follow that same doubled count. A request for limit=50
// reports 50 returned and contains 25 buildings. Follow the `next` link; never compute an offset from a
// feature count, or half the buildings are skipped silently.
//
// ONE TRANSFORM PER RESPONSE, shared by every feature in it — verified by decoding the same pand from a
// single-item fetch and from a bbox fetch and getting identical bounds. Each feature carries its own
// `vertices`, but the scale/translate lives on the response.
//
// ── HEIGHTS ────────────────────────────────────────────────────────────────────────────────────────
// Vertex z is NAP, so a building's ground sits at its own `b3_h_maaiveld` (e.g. -0.935 m), not at 0.
// Everything emitted here is height ABOVE GROUND: z - b3_h_maaiveld. That matches what the renderer and
// the 2D data assume, and keeps a building's own numbers independent of where the ground happens to be.
//
// ── WHICH PANDEN ───────────────────────────────────────────────────────────────────────────────────
// The workbook decides the AREA to fetch; an optional id list decides what is KEPT.
//
// Without the list, everything in the area is emitted — 687 buildings on businesspark, of which only 149
// are ones the model draws and 538 are sheds and houses the project deliberately leaves out. The 3D view
// would then show four and a half times more buildings than the 2D map.
//
// The list is deliberately an INPUT rather than a rule implemented here. Which panden a project models
// is decided per project in the loader (businesspark keeps non-residential over 150 m2; woonwijk keeps
// nearly everything), and reimplementing that here would be a copy that silently goes stale.
//
// The list used to be the frontend's own `<ds>.buildings.geojson`. WP1 DELETED THOSE FILES — the map now
// draws from `/geo`, so the set they described is served rather than shipped. `readIdList` still accepts
// a FeatureCollection, but the list to pass today is a newline-separated one taken from the engine:
//
//   curl -s 'http://localhost:8080/geo?dataset=Demo_Bedrijventerrein' \
//     | node -e "let s='';process.stdin.on('data',d=>s+=d).on('end',()=>console.log(JSON.parse(s).buildings.map(b=>b.id).join('\n')))" \
//     > ids.txt
//
// That is the same set by construction: `/geo` and `/buildings-3d` share `isDrawn` server-side (§17).
//
// USAGE
//   node tools/fetch-3dbag.mjs <buildings.xlsx> <outDir> <projectName> [idsFile]
// e.g.
//   node tools/fetch-3dbag.mjs demo/backend/data/data_Demo_Bedrijventerrein/Buildings_Demo_Bedrijventerrein.xlsx \
//        demo/backend/data/data_Demo_Bedrijventerrein Demo_Bedrijventerrein

import { readFileSync, writeFileSync, mkdtempSync, rmSync } from 'node:fs'
import { execFileSync } from 'node:child_process'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

const API = 'https://api.3dbag.nl/collections/pand/items'
/** Metres of slack around the project extent, so a pand on the boundary is not missed. */
const BBOX_PAD_M = 50
/** Buildings per request. The server counts CityObjects, so this yields about half as many panden. */
const PAGE = 200
/** A surface must enclose at least this much area to be worth emitting. */
const MIN_AREA_M2 = 0.01

// ── RD (EPSG:28992) <-> WGS84 ───────────────────────────────────────────────────────────────────────
// Schreutelkamp & Strang van Hees polynomials. No dependency, and measured against the one building we
// hold in both systems — 3DBAG in RD, the project workbook in WGS84 — the outlines agree to a median of
// 0.175 m and p90 0.241 m. Measured vertex-to-OUTLINE rather than vertex-to-vertex on purpose: 3DBAG
// carries more vertices than the workbook, so nearest-vertex distance would mix transform error with the
// two datasets simply describing the same wall at different detail.

function rdToWgs(X, Y) {
  const dX = (X - 155000) * 1e-5, dY = (Y - 463000) * 1e-5
  const lat = 52.15517440 + (3235.65389 * dY - 32.58297 * dX ** 2 - 0.24750 * dY ** 2
    - 0.84978 * dX ** 2 * dY - 0.06550 * dY ** 3 - 0.01709 * dX ** 2 * dY ** 2 - 0.00738 * dX
    + 0.00530 * dX ** 4 - 0.00039 * dX ** 2 * dY ** 3 + 0.00033 * dX ** 4 * dY - 0.00012 * dX * dY) / 3600
  const lon = 5.38720621 + (5260.52916 * dX + 105.94684 * dX * dY + 2.45656 * dX * dY ** 2
    - 0.81885 * dX ** 3 + 0.05594 * dX * dY ** 3 - 0.05607 * dX ** 3 * dY + 0.01199 * dY
    - 0.00256 * dX ** 3 * dY ** 2 + 0.00128 * dX * dY ** 4 + 0.00022 * dY ** 2 - 0.00022 * dX ** 2
    + 0.00026 * dX ** 5) / 3600
  return [lon, lat]
}

function wgsToRd(lon, lat) {
  const dLat = 0.36 * (lat - 52.15517440), dLon = 0.36 * (lon - 5.38720621)
  const X = 155000 + (190094.945 * dLon - 11832.228 * dLat * dLon - 114.221 * dLon * dLat ** 2
    - 32.391 * dLon ** 3 - 0.705 * dLat - 2.340 * dLat ** 3 * dLon - 0.608 * dLat * dLon ** 3
    - 0.008 * dLon ** 2 + 0.148 * dLat ** 2 * dLon ** 3)
  const Y = 463000 + (309056.544 * dLat + 3638.893 * dLon ** 2 + 73.077 * dLat ** 2
    - 157.984 * dLat * dLon ** 2 + 59.788 * dLat ** 3 + 0.433 * dLon - 6.439 * dLat ** 2 * dLon ** 2
    - 0.032 * dLat * dLon + 0.092 * dLon ** 4 - 0.054 * dLat * dLon ** 4)
  return [X, Y]
}

// ── The project's own building list ────────────────────────────────────────────────────────────────
// Which panden a project contains is decided by its Buildings workbook, not by us. Read `building_id`
// for the id set and `polygon` for the extent, so the fetch covers exactly the project's area.

/** Minimal xlsx column reader — enough for a flat sheet, no dependency. */
function readXlsxColumns(xlsxPath, want) {
  const dir = mkdtempSync(join(tmpdir(), 'bag3d-'))
  try {
    execFileSync('unzip', ['-o', '-q', xlsxPath, '-d', dir], { stdio: 'pipe' })
    const shared = []
    try {
      const raw = readFileSync(join(dir, 'xl/sharedStrings.xml'), 'utf8')
      for (const si of raw.matchAll(/<si>([\s\S]*?)<\/si>/g)) {
        let s = ''
        for (const t of si[1].matchAll(/<t[^>]*>([\s\S]*?)<\/t>/g)) s += t[1]
        shared.push(s.replace(/&amp;/g, '&').replace(/&lt;/g, '<').replace(/&gt;/g, '>')
          .replace(/&quot;/g, '"').replace(/&apos;/g, "'"))
      }
    } catch { /* a sheet can carry no shared strings */ }
    const sheet = readFileSync(join(dir, 'xl/worksheets/sheet1.xml'), 'utf8')
    const cellsOf = (rowXml) => {
      const out = new Map()
      const re = /<c r="([A-Z]+)\d+"([^>]*)\/>|<c r="([A-Z]+)\d+"([^>]*)>([\s\S]*?)<\/c>/g
      for (const c of rowXml.matchAll(re)) {
        const col = c[1] ?? c[3], attrs = c[2] ?? c[4] ?? '', body = c[5] ?? ''
        const type = /t="([^"]+)"/.exec(attrs)?.[1]
        let val
        if (type === 's') {
          const v = /<v>([\s\S]*?)<\/v>/.exec(body)?.[1]
          val = v != null ? shared[Number(v)] : ''
        } else if (type === 'inlineStr') {
          val = [...body.matchAll(/<t[^>]*>([\s\S]*?)<\/t>/g)].map((m) => m[1]).join('')
        } else {
          val = /<v>([\s\S]*?)<\/v>/.exec(body)?.[1] ?? ''
        }
        out.set(col, val)
      }
      return out
    }
    const rows = [...sheet.matchAll(/<row[^>]*>([\s\S]*?)<\/row>/g)].map((m) => m[1])
    if (!rows.length) throw new Error(`${xlsxPath}: no rows`)
    const header = cellsOf(rows[0])
    const colFor = new Map()
    for (const [col, name] of header) if (want.includes(name)) colFor.set(name, col)
    const missing = want.filter((w) => !colFor.has(w))
    if (missing.length) throw new Error(`${xlsxPath}: missing column(s) ${missing.join(', ')}`)
    return rows.slice(1).map((r) => {
      const cells = cellsOf(r)
      return Object.fromEntries(want.map((w) => [w, cells.get(colFor.get(w)) ?? '']))
    })
  } finally {
    rmSync(dir, { recursive: true, force: true })
  }
}

/** The project's pand ids, and its extent as an RD bbox. */
function projectScope(xlsxPath) {
  const rows = readXlsxColumns(xlsxPath, ['building_id', 'polygon'])
  const ids = new Set()
  let minX = Infinity, minY = Infinity, maxX = -Infinity, maxY = -Infinity
  for (const r of rows) {
    const id = (r.building_id || '').replace('panduid.', '')
    if (id) ids.add(id)
    for (const m of (r.polygon || '').matchAll(/(-?\d+\.?\d*)\s+(-?\d+\.?\d*)/g)) {
      const [X, Y] = wgsToRd(Number(m[1]), Number(m[2]))
      if (X < minX) minX = X
      if (X > maxX) maxX = X
      if (Y < minY) minY = Y
      if (Y > maxY) maxY = Y
    }
  }
  if (!Number.isFinite(minX)) throw new Error(`${xlsxPath}: no usable polygons, cannot derive an extent`)
  return {
    ids,
    bbox: [minX - BBOX_PAD_M, minY - BBOX_PAD_M, maxX + BBOX_PAD_M, maxY + BBOX_PAD_M],
  }
}

// ── Fetch ──────────────────────────────────────────────────────────────────────────────────────────

async function* fetchArea(bbox) {
  let url = `${API}?bbox=${bbox.map((v) => v.toFixed(2)).join(',')}&limit=${PAGE}`
  let page = 0
  while (url) {
    const res = await fetch(url, { headers: { Accept: 'application/json' } })
    if (!res.ok) throw new Error(`3DBAG ${res.status} ${res.statusText} for ${url}`)
    const body = await res.json()
    page++
    process.stdout.write(`\r  page ${page}: ${body.features?.length ?? 0} buildings` + ' '.repeat(20))
    yield { features: body.features ?? [], transform: body.metadata.transform }
    // Follow the link; never derive the offset (see the paging trap in the header).
    url = (body.links ?? []).find((l) => l.rel === 'next')?.href ?? null
  }
  process.stdout.write('\n')
}

// ── CityJSON -> our two tables ─────────────────────────────────────────────────────────────────────

const ringArea = (pts) => {
  let nx = 0, ny = 0, nz = 0
  for (let i = 0; i < pts.length; i++) {
    const a = pts[i], b = pts[(i + 1) % pts.length]
    nx += (a[1] - b[1]) * (a[2] + b[2])
    ny += (a[2] - b[2]) * (a[0] + b[0])
    nz += (a[0] - b[0]) * (a[1] + b[1])
  }
  return Math.hypot(nx, ny, nz) / 2
}

/** One pand: its LoD2.2 surfaces (WGS84 + height above ground) and its roof planes. */
function convert(feature, transform) {
  const ids = Object.keys(feature.CityObjects)
  const buildingId = ids.find((i) => feature.CityObjects[i].type === 'Building')
  if (!buildingId) return null
  const building = feature.CityObjects[buildingId]
  const ground = building.attributes?.b3_h_maaiveld
  if (ground == null) return null   // no datum to measure from; skip rather than guess

  const part = ids.map((i) => feature.CityObjects[i]).find((o) => o.type === 'BuildingPart')
  const geom = (part ?? building).geometry?.find((g) => String(g.lod) === '2.2')
  if (!geom || geom.type !== 'Solid') return null

  // TWO vertex arrays, on purpose. Output is lon/lat, but AREAS MUST BE MEASURED IN RD, which is already
  // metres. Computing an area from [lon, lat, height] mixes degrees with metres and lands about five
  // orders of magnitude low — every surface then falls under MIN_AREA_M2 and the whole building is
  // dropped. (That was the first run: 7 buildings out of 710, and no roof planes at all.)
  const Vrd = [], Vwgs = []
  for (const v of feature.vertices) {
    const X = v[0] * transform.scale[0] + transform.translate[0]
    const Y = v[1] * transform.scale[1] + transform.translate[1]
    const Z = v[2] * transform.scale[2] + transform.translate[2] - ground
    Vrd.push([X, Y, Z])
    const [lon, lat] = rdToWgs(X, Y)
    Vwgs.push([lon, lat, Z])
  }

  const shell = geom.boundaries[0] ?? []
  const semValues = geom.semantics?.values?.[0] ?? []
  const semSurfaces = geom.semantics?.surfaces ?? []

  const surfaces = []
  const roofPlanes = []
  shell.forEach((surf, i) => {
    const keep = surf.filter((ring) => ring.length >= 3)
    if (!keep.length) return
    const metric = keep.map((ring) => ring.map((vi) => Vrd[vi]))     // for areas, in metres
    if (ringArea(metric[0]) < MIN_AREA_M2) return
    surfaces.push(keep.map((ring) => ring.map((vi) => Vwgs[vi])))    // for output, in lon/lat

    const sem = semSurfaces[semValues[i]]
    if (sem?.type !== 'RoofSurface') return
    // Area is the outer ring minus its holes — the whole point of carrying them.
    const area = ringArea(metric[0]) - metric.slice(1).reduce((s, r) => s + ringArea(r), 0)
    roofPlanes.push({
      area_m2: area,
      azimuth_deg: sem.b3_azimut,
      tilt_deg: sem.b3_hellingshoek,
      height_m: sem.b3_h_dak_50p == null ? null : sem.b3_h_dak_50p - ground,
    })
  })
  if (!surfaces.length) return null

  return {
    id: buildingId.replace('NL.IMBAG.Pand.', ''),
    surfaces,
    roofPlanes,
    validity: building.attributes?.b3_val3dity_lod22 ?? null,
  }
}

const pt = (p) => `${p[0].toFixed(8)} ${p[1].toFixed(8)} ${p[2].toFixed(2)}`
/** `MULTIPOLYGON Z (((outer),(hole)), ((outer)))` — one polygon per surface, holes as inner rings. */
const toWkt = (surfaces) =>
  `MULTIPOLYGON Z (${surfaces.map((rings) =>
    `(${rings.map((r) => `(${[...r, r[0]].map(pt).join(', ')})`).join(', ')})`).join(', ')})`

const csvCell = (s) => (/[",\n]/.test(String(s)) ? `"${String(s).replace(/"/g, '""')}"` : String(s))
const num = (v, dp) => (v == null || !Number.isFinite(v) ? '' : v.toFixed(dp))

// ── main ───────────────────────────────────────────────────────────────────────────────────────────

const [xlsxPath, outDir, project, idsFile] = process.argv.slice(2)
if (!xlsxPath || !outDir || !project) {
  console.error('usage: node tools/fetch-3dbag.mjs <buildings.xlsx> <outDir> <projectName> [idsFile]')
  process.exit(1)
}

/** A GeoJSON FeatureCollection (pandid per feature) or a newline-separated list of BAG pand ids. */
function readIdList(path) {
  const raw = readFileSync(path, 'utf8')
  if (raw.trimStart().startsWith('{')) {
    const fc = JSON.parse(raw)
    return new Set((fc.features ?? []).map((f) => String(f.properties?.pandid ?? '')).filter(Boolean))
  }
  return new Set(raw.split('\n').map((s) => s.trim().replace('panduid.', '')).filter(Boolean))
}

const { ids, bbox } = projectScope(xlsxPath)
const keep = idsFile ? readIdList(idsFile) : null
console.log(`project ${project}: ${ids.size} panden in the workbook`)
if (keep) console.log(`  keeping only the ${keep.size} panden listed in ${idsFile}`)
console.log(`  RD bbox ${bbox.map((v) => Math.round(v)).join(', ')} (+${BBOX_PAD_M} m)`)

const wanted = new Map()
let seen = 0, invalid = 0
for await (const { features, transform } of fetchArea(bbox)) {
  for (const f of features) {
    seen++
    const b = convert(f, transform)
    if (!b || !ids.has(b.id) || wanted.has(b.id)) continue
    if (keep && !keep.has(b.id)) continue
    if (b.validity && b.validity !== '[]') invalid++
    wanted.set(b.id, b)
  }
}

const buildings = [...wanted.values()].sort((a, b) => a.id.localeCompare(b.id))
const geomRows = ['building_id,n_surfaces,n_vertices,polygon_3d']
const roofRows = ['building_id,plane_index,area_m2,azimuth_deg,tilt_deg,height_m']
let surfaceCount = 0, holeCount = 0, planeCount = 0
for (const b of buildings) {
  const verts = b.surfaces.reduce((n, rings) => n + rings.reduce((m, r) => m + r.length, 0), 0)
  surfaceCount += b.surfaces.length
  holeCount += b.surfaces.reduce((n, rings) => n + rings.length - 1, 0)
  geomRows.push([b.id, b.surfaces.length, verts, csvCell(toWkt(b.surfaces))].join(','))
  b.roofPlanes.forEach((p, i) => {
    planeCount++
    roofRows.push([b.id, i, num(p.area_m2, 2), num(p.azimuth_deg, 2), num(p.tilt_deg, 2), num(p.height_m, 2)].join(','))
  })
}

const geomOut = join(outDir, `Buildings3D_${project}.csv`)
const roofOut = join(outDir, `RoofSurfaces_${project}.csv`)
writeFileSync(geomOut, geomRows.join('\n') + '\n', 'utf8')
writeFileSync(roofOut, roofRows.join('\n') + '\n', 'utf8')

const target = keep ?? ids
const missing = [...target].filter((i) => !wanted.has(i))
console.log(`\n  fetched            ${seen} buildings in the area`)
console.log(`  matched the project ${buildings.length} of ${target.size}`)
console.log(`  surfaces           ${surfaceCount}  (${holeCount} holes)`)
console.log(`  roof planes        ${planeCount}`)
if (invalid) console.log(`  NOTE: ${invalid} buildings carry a non-empty b3_val3dity_lod22 (3DBAG's own validity flag)`)
if (missing.length) {
  console.log(`  not in 3DBAG       ${missing.length}${missing.length <= 5 ? ' -> ' + missing.join(', ') : ''}`)
}
console.log(`\n  ${geomOut}`)
console.log(`  ${roofOut}`)
