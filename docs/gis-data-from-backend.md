# All GIS data from the backend

**Goal.** Every shape the frontend draws on the map arrives from the engine (`UIService`). The frontend
stops gathering, hosting or shipping geodata of its own.

**Status.** The 3D route is done end to end and both routes now agree on which buildings exist.
**Continuing this work? Read [§18 HANDOFF](#18-handoff--start-here-in-a-new-session) first** — it
supersedes §11 and carries the state of play, what is next, and the environment traps worth knowing.

**SCOPE — this PR is GIS only.** Where map data comes from, and in what shape. It moves geometry from
static files into the engine and out through the API; it changes no physics and no simulation result.
Nothing here should alter an anchor value.

Consuming that data in the simulation — above all **using the roof planes for PV** instead of the flat
footprint area — is deliberately NOT in this PR. It is a physics change, it moves anchor numbers, and it
brings in considerations this document does not cover. **It gets its own design doc.** Where PV appears
below it is a reminder of what the data makes possible, never a task to pick up here.

---

## 0. Decisions settled

Recorded here so they stop being re-argued. Everything else is still open in §5.

| # | Decision | Consequence |
|---|---|---|
| D1 | **3D geometry is a WKT column**, the direct analogue of the existing 2D `polygon` column — not a mesh asset, not a binary format | WP6 becomes a day-sized task instead of an open-ended one |
| D2 | Format is **`MULTIPOLYGON Z`**, not `POLYHEDRALSURFACE Z` | Claims only "a set of surfaces"; makes no closed-shell promise we cannot keep |
| D3 | The backend **parses server-side and sends numbers**, never the raw WKT string | One parser, in Kotlin, shared by construction. A JS WKT parser would be a second one that must agree forever |
| D4 | ~~DTO shape is `List<List<List<Double>>>`~~ → **superseded by D14.** Now `Building3d.surfaces: List<Surface3d>` with `outer` / `holes` | A named type beats four-deep nesting; breaks the shape symmetry with `GeoConnection.polygons` deliberately |
| D5 | 3D goes on a **sibling route**, not in `/geo` | ~3 MB for 654 buildings, and models exist with thousands. Only needed when the 3D view is on |
| D6 | The **scene anchor is the first loaded `REGION` neighbourhood's lat/lon**, returned in the same response as the geometry | Model-wide origin, shared by any future route that needs one; stable across pagination |
| D7 | ~~Roof/wall semantics out of scope~~ → **REOPENED, see D13.** The reasoning was that deriving them later would be small next to the PV work. 3DBAG hands them over already computed, so deferring means actively deleting them on the way in | A `RoofSurfaces_<project>` table carries area, azimuth and tilt per roof plane |
| D8 | The 2D→3D parser is a **sibling of `f_createGISObjectTokens`, not a replacement** | The original is bug-compatible with AnyLogic on purpose and `f_buildingLatLon` depends on its exact behaviour |
| D9 | **Reference layers are out of scope for this PR** — congestion, outages, public chargers. This PR is building geometry only | WP5 deferred, and Q2/Q4 with it. They return unchanged whenever WP5 is picked up |
| D10 | **No-engine mode does not survive.** Path D goes | Its only real use is filling the screen while the engine boots and runs its first rapid run — which does not need building geometry. Something smaller replaces it |
| D11 | **Basemap tiles stay third-party.** CARTO and PDOK keep serving them directly to the browser | They are background imagery, not model data |
| D12 | **Acceptance criterion: `frontend/` needs only an API base URL** | The library must stop demanding `data/<ds>.*.geojson` from its host app |
| D13 | **Roof planes get their own table**, separate from geometry — `RoofSurfaces_<project>`: `building_id, plane_index, area_m2, azimuth_deg, tilt_deg, height_m` | **DONE (§14).** Read by the loader onto `GIS_Building.roofSurfaces`; 420 planes on businesspark, 2,905 on woonwijk |
| D14 | **Surfaces carry inner rings.** D8's outer-ring-only rule was right for the 2D parser and wrong here | **DONE (§13).** Parser, DTO and renderer all carry holes — 99 on businesspark, 138 on woonwijk |
| D15 | **New engine classes drop the AnyLogic `p_` / `c_` prefixes; unit suffixes stay** | `area_m2`, not `p_area_m2`. Existing prefixed fields are left alone — new code simply stops adding them |
| D16 | **`polygon_3d` stays in the `Buildings3D_<project>` side-car; it does NOT become a column in the Buildings workbook** | Excel caps a cell at 32,767 characters and the 3D WKT does not fit. Measured on the demo data: businesspark pand `0505100000068336` (169 surfaces, 947 vertices) is **34,018** chars. Reducing precision was rejected — 7 decimals lands at 31,786, barely inside and no guarantee for a more complex shape, and 6 decimals is visible when zooming the map. One exception in 150 demo buildings means production will have more. The loader reads the side-car and only the side-car — the `polygon3dFor` coalesce that preferred a column was inlined away, since no project ships one and an unexercised branch rots. It is two lines to restore if a project ever wants it |

---

## 1. How data reaches the map today

There are **four** distinct paths, not one.

### Path A — the typed API (`GET /geo`)

`App.svelte` → `api.js:getGeo()` → `DefaultLuxClient.fetchGeo()` → `GeoEndpoint` → `SimulationSession.getGeo()`.

Wire format is the shared Kotlin DTO [`GeoResponse`](../backend/shared/src/commonMain/kotlin/energy/lux/dto/Geo.kt),
compiled to both JVM and JS, so server and browser cannot drift.

| `GeoResponse` field | Built from | Drawn by |
|---|---|---|
| `gridNodes[]` | `em.pop_gridNodes` | `grid-nodes` circle layer ([MapView.svelte:799](../frontend/src/lib/components/map/MapView.svelte#L799)) |
| `connections[].lat/lon` | `em.c_gridConnections` | `conns-fallback` circles ([MapView.svelte:798](../frontend/src/lib/components/map/MapView.svelte#L798)) |
| `connections[].polygons` | `GIS_Object` of type `CHARGER`/`SOLARFARM`/`WINDFARM`/`BATTERY` attached to the GC | `gis-assets` fill/line ([MapView.svelte:732](../frontend/src/lib/components/map/MapView.svelte#L732)) |
| `regions[]` | `GIS_Object` of type `REGION`/`NEIGHBOURHOOD` | **not drawn** — used by the filter panel only |
| `buildings[]` | `em.pop_GIS_Buildings` | **not drawn** — only `.id` + `.gridConnectionIds` are read, for the pand→GC join |

This is the path that already works and that everything else should be folded into.

### Path B — static GeoJSON shipped by the *consuming project*

Six non-blocking `fetch()` calls in [`App.svelte:1048–1074`](../frontend/src/lib/App.svelte#L1048), all reading
`data/<dataset>.<layer>.geojson` out of the demo app's `public/` folder
(`demo/frontend/public/data/`).

| Layer | File | Features (bp / ww) | Bytes (bp / ww) | Origin of the data |
|---|---|---|---|---|
| `buildings` | `<ds>.buildings.geojson` | 162 / 658 | 141 KB / 464 KB | BAG panden — footprint + `pandid`, `conn_ids`, `bj`, `gd`, `opp`, `h`, `bl`, `dak`, `status`, `n` |
| `net` | `<ds>.net.geojson` | 675 / 280 | 160 KB / 65 KB | flex-lab grid reconstruction — LineStrings, `kind`, `v`, `vc`, `src`, `sup`, `cbl` |
| `chargers` | `<ds>.chargers.geojson` | 7 / 2 | 1 KB / 0.4 KB | Open Charge Map — public charge points, `title`, `town`, `kw`, `totkw`, `points` |
| `congestie` | `<ds>.congestie.geojson` | 6 / 10 | 37 KB / 67 KB | Netbeheer NL capacity map — feeding-area choropleth, `vg`, `rnb`, `cap_af`, `ben_af`, `wacht_af`, … |
| `storingen` | `<ds>.storingen.geojson` | 5 / 2 | 28 KB / 11 KB | Liander iStoringen — PC4 polygons, `pc4`, `n12`, `ntot`, `klanten` |
| `feeders` | `<ds>.feeders.geojson` | 26 / 17 | 445 KB / 291 KB | bottom-up pand→trafo derivation — `level`, `trafo_id`, `node_id`, `parent_MS`, `parent_HV`, `zeker` |

**This is the "gathered by the frontend" part.** Note the architectural cost: `frontend/` is a *shared Svelte
NPM library*, but it hardcodes a `data/<ds>.*.geojson` contract that every consuming project must satisfy in
its own `public/` folder. A new project cannot use the library without reproducing this file layout.

### Path C — static 3D assets (the 3D+ view)

[`roofs.js:114–117`](../frontend/src/lib/map/roofs.js#L114) fetches, on first switch to 3D+:

- `data/<ds>.roofs.meta.json` — anchor lng/lat, `z_min`, `sink_m`, counts, provenance
- `data/<ds>.roofs.glb` — **576 KB (businesspark) / 2.35 MB (woonwijk)** LoD2.2 mesh, one merged unnamed
  mesh in *local metres* relative to the anchor

Source per the meta file: 3DBAG OGC Features API (`api.3dbag.nl`, LoD2.2 Solid, CC BY 4.0), built by a
Python script (`data/layers/bag/build/build_area_roofs.py`) that **does not live in this repo**.

Parsed from the businesspark GLB header, so this is what is actually in the file:

| | |
|---|---|
| meshes / primitives | **1 / 1**, unnamed |
| vertices | 35,934 (= 11,978 triangles × 3, fully de-indexed) |
| attributes | `POSITION` only — no normals, no colours, no ids |
| index buffer | 144 KB holding the values 0…35,933 — **an identity map**, 25 % of the file doing nothing |
| extent | 1,115 × 1,192 × 18 m, local metres |

glTF is a *rendering* format — no coordinate reference system, no attributes, no feature identity. There is
structurally nowhere for the pandid to live, which is why it was lost.

Because the GLB is one merged mesh with no per-building identity, `roofs.js` reconstructs the
triangle→pand mapping *client-side* by point-in-polygon against the Path-B footprints
(`preparePaint()`, ~120 lines, with a 40 m grid index and a 6 m snap radius), **on every 3D+ mount**.
Measured hit rate: 99.4 % (businesspark), 100 % (woonwijk).

⚠ **That 99.4 % is coverage, not accuracy.** It counts triangles that found *a* building, not the *right*
one. Where two panden abut, the shared wall's triangles have their centroid on the footprint boundary and
land on whichever building won — those count as assigned. True accuracy is unmeasured and lower. Both
figures are properties of the *existing* pipeline; neither is introduced by this rework, and both cease to
exist the moment geometry arrives keyed per building (D1).

The 3D **extrusion** view (non-plus) is separate again: it extrudes the Path-B footprints on the `h`
property ([MapView.svelte:845–849](../frontend/src/lib/components/map/MapView.svelte#L845)).

### Path D — the no-engine fallback

If `getCatalog`/`getResults` throw, [`App.svelte:1136–1148`](../frontend/src/lib/App.svelte#L1136) loads
`data/<ds>.json` (a full results snapshot) and `data/<ds>.geo.json` (a topology snapshot). The app then runs
read-only, no sliders.

⚠ **The `<ds>.geo.json` snapshot is already stale**: it contains only `gridNodes` and `connections` — no
`buildings`, no `regions`, no asset `polygons`. Anything relying on those silently degrades in fallback mode.

### Also external, and probably staying that way

Basemap raster tiles are fetched straight from CARTO (`basemaps.cartocdn.com`) and PDOK
(`service.pdok.nl` — BRT grey, ortho25 aerial), [MapView.svelte:79–84](../frontend/src/lib/components/map/MapView.svelte#L79).
These are background imagery, not model data. **Open question:** does "all data from the backend" include
proxying tiles? Assumed *no* for now.

---

## 2. What the engine already knows and does not tell us

This is the good news. Several layers are already loaded into the model and simply never leave it.

| Engine object | Loaded by | In `/geo` today? |
|---|---|---|
| `GIS_Building` (`BUILDING`) — polygon WKT, lat/lon, roof + floor m² | `GISBuilder.f_createGISBuilding` | ✅ but the polygon is **never drawn** |
| `GIS_Building` (`REMAINING_BUILDING`) — buildings without a GC | `GISBuilder.f_createRemainingBuildings` | ✅ same |
| `GIS_Object` (`LV_CABLE` / `MV_CABLE`) — WKT LineString, `nominal_voltage_v`, `label`, `status` | `GISBuilder.f_createGISCables` ([GISBuilder.java:118](../backend/Loader/src/main/java/energy/lux/loader/GISBuilder.java#L118)) | ❌ **not exposed at all** |
| `GIS_Parcel` (`PARCEL`) — polygon WKT | `GISBuilder.f_createGISParcels` | ❌ not exposed (and no `Parcels_*.xlsx` in either demo dataset, so empty today) |
| `GIS_Object` (`REGION` / `NEIGHBOURHOOD`) | `GISBuilder.f_createGISObject` | ✅ as `regions[]` |
| `GIS_Object` (`CHARGER`/`SOLARFARM`/`WINDFARM`/`BATTERY`) | the per-asset builders | ✅ as `connections[].polygons` |

`OL_GISObjectType` also declares `GN_SERVICE_AREA` — the exact concept the static `feeders` layer draws —
but **nothing in the codebase ever creates one**. The enum value is a placeholder.

### What the engine does *not* have

- **Building height.** `GIS_Building` carries only `p_roofSurfaceArea_m2` and `p_floorSurfaceArea_m2`
  ([GIS_Building.java](../backend/Engine/src/main/java/energy/lux/engine/gis/GIS_Building.java)).
  No `h`, no storey count, no roof type. The 3D extrusion has no engine source.
- **Any 3D geometry at all.** No LoD2.2, no meshes, no vertical data of any kind. WP6 fixes this with a
  second WKT column; test data exists (§8).
- **BAG attributes that `BuildingData` reads but `GIS_Building` drops**: `build_year`, `status`, `purpose`,
  `polygon_area_m2` are all read from the xlsx ([DataReader.java:228–230](../backend/Loader/src/main/java/energy/lux/loader/datareader/DataReader.java#L228))
  and then thrown away at `f_createGISBuilding`. The CUSTOM map overlay reads `bj` from the *geojson* today
  purely because the engine does not re-expose it.
- **Open-data layers**: congestion, outages, public charge points. None of these are in any loader.

### One parser landmine

`GISBuilder.f_createGISObjectTokens` — the single WKT parser used by both the loader and `/geo` — is a
verbatim AnyLogic port that **keeps only the first ring** of a multi-part geometry
([GISBuilder.java:233](../backend/Loader/src/main/java/energy/lux/loader/GISBuilder.java#L233)), except for
`ANTI_LAYER` which merges all rings into one. It returns a flat `double[]` of `lat, lon, lat, lon, …`.

That is fine for a single building footprint. It is **not** sufficient for:
- feeders (real `MultiPolygon`, 26 features with many parts),
- the cable network (many separate `LineString`s),
- buildings with courtyards (inner rings dropped — currently harmless, since the map ignores inner rings too).

So "serve the shapes we already have" is not purely an endpoint change; it needs a geometry representation
that survives multi-part input.

---

## 3. The gap, stated plainly

| Layer on the map | Where it comes from now | Engine has the data? | Work needed |
|---|---|---|---|
| Grid nodes | `/geo` | ✅ | none |
| GC points | `/geo` | ✅ | none |
| Asset areas (charger/solar/wind/battery) | `/geo` | ✅ | none |
| Building footprints (2D fill) | static geojson | ✅ **already in `/geo`, unused** | frontend rewire + parity + the `REMAINING_BUILDING` filter |
| Building attributes (`bj`, `gd`, `opp`, `status`) | static geojson | ⚠ read by loader, dropped by engine | engine fields + DTO + rewire |
| Building height `h` (3D extrusion) | static geojson | ❌ | ingest column + engine field + DTO — optional, see WP6a |
| LoD2.2 roofs (3D+) | static GLB + client-side matching | ❌ | **~a day** — second WKT column, see WP6 |
| Cable network | static geojson | ✅ in `pop_GIS_Objects`, unexposed | DTO + endpoint + multi-part geometry |
| Feeder / service areas | static geojson | ❌ (`GN_SERVICE_AREA` enum only) | decide: ingest vs. derive server-side |
| Congestion (NBNL) | static geojson | ❌ | new ingest path — external open data |
| Outages (Liander) | static geojson | ❌ | new ingest path — external open data |
| Public chargers (OCM) | static geojson | ❌ | new ingest path — external open data |
| Basemap tiles | third-party CDN | n/a | out of scope (confirm) |

---

## 4. Work packages

Ordered roughly by dependency, not by size.

### WP0 — Decisions before code

These change the shape of everything downstream. The 3D ones are settled — see §0. The rest are open in §5.

### WP1 — Building footprints from `/geo` (small, high value)

The engine already returns them. The frontend already receives them. It just draws the other copy.

- `MapView.svelte` `buildingsFC()` takes `geo.buildings[]` instead of the `buildings` prop; `.polygon` is
  `[lat, lon]` pairs and needs the same lat/lon flip `gisAreasFC()` already does.
- `promoteId: 'pandid'` becomes `promoteId: 'id'` (or the DTO gains a `pandid` alias).
- `pandConns` in `App.svelte` collapses to the engine join only; the `conn_ids` geojson fallback goes away.
- Delete `buildings` prop, its fetch, and `<ds>.buildings.geojson`.

**Parity check required.** The `App.svelte:310–320` comment records a real mismatch measured 2026-08-21:
11 of 219 geojson `conn_ids` point at connections the engine names differently, and one `pandid` differs by a
digit (`…39311` vs `…39313`). Before deleting the geojson, confirm the engine set is a **superset** —
162 vs 162 features on businesspark, 658 vs 658 on woonwijk, ids matching.

**⚠ The engine's building set is far larger than the map's, and this is the real trap in WP1.**
`buildingPolygons()` iterates `em.pop_GIS_Buildings` with **no type filter**, and
`f_createRemainingBuildings` puts every non-modelled pand in there with a polygon attached. Measured on
businesspark: the workbook holds **710** panden, the geojson **162**, the GLB **150**. Point the map at
`geo.buildings[]` unchanged and **548 sheds, garages and houses appear** that the businesspark map has never
drawn.

What the excluded 548 are (measured, per the workbook's own `purpose` and `polygon_area_m2`):

| group | n | footprint area (m²) |
|---|---|---|
| drawn, has 3D | 150 | min 151, median **546**, p75 1,275, max 29,971 |
| drawn, no 3D | 12 | min 416, median **896**, max 2,442 |
| never drawn | 548 | min 11, median **70**, p75 80, max 1,204 |

So the geojson was carrying an implicit **selection** — small structures and all 127 `woonfunctie` panden
dropped from a business-park model — that the DTO does not express. Woonwijk has no such filter (649 of 659
workbook panden have geometry), because in a residential model the houses *are* the model.

**Decision needed:** either `/geo` filters on `GISObjectType` (drop `REMAINING_BUILDING`), or `GeoBuilding`
exposes the type and the caller filters. Server-side is preferable — a UI should not have to know what a
remaining building is — but it is a behaviour change, and those buildings legitimately belong in the woonwijk
model.

**Blocked by:** nothing. This one can start immediately.

### WP2 — Building attributes on the DTO

Add to `GIS_Building` (engine) + `GeoBuilding` (DTO) + `f_createGISBuilding` (loader):
`buildYear`, `status`, `purpose`, `polygonArea_m2`. All four are already read into `BuildingData`.

Frees the CUSTOM overlay from the geojson and lets [`demoData.ts`](../frontend/src/lib/demoData.ts) drop its
single remaining row — the app then ships **zero** badged demo-fed elements. (`DECLARED_ROWS` must go to 0 in
the same commit or the build fails by design.)

**Blocked by:** WP1 (or parallel, if the DTO change lands first).

### WP3 — The cable network

The engine holds every cable already. Exposing it needs:

- a geometry representation that survives multi-part WKT (see §5, Q3);
- a `GeoCable`/`GeoLine` DTO — `id`, `type` (`LV_CABLE`/`MV_CABLE`), `nominalVoltage_v`, `label`, `status`,
  `line: [[lat, lon], …]`;
- the frontend's `net` layer to read it.

**Mind the property gap.** The static `net.geojson` carries `kind` (`local`/`backbone`/`attach`), `vc`
(voltage class), `src`, `sup` (grid operator) — the flex-lab reconstruction's own vocabulary. `CableData` has
`type`, `nominal_voltage_v`, `label`, `description`, `status`. `vc` can be derived from `nominal_voltage_v`;
`kind` and `sup` have **no engine equivalent** and either need new ingest columns or the layer's styling has
to change. This needs a decision, not a guess.

Also: 675 businesspark features vs however many rows `Cables_Demo_Bedrijventerrein.xlsx` holds — **count them
before promising parity.** The static file is a reconstruction over a wider bounding box than the model.

### WP4 — Feeder / service areas

`GN_SERVICE_AREA` exists as an enum value and nothing else. Two routes:

1. **Ingest** — a `ServiceAreas_<project>.xlsx` alongside the others, read into `GIS_Object`s of that type.
   Cheap, matches the existing pattern, but keeps the derivation outside the engine.
2. **Derive** — compute the service areas server-side from the pand→trafo assignment the engine already has.
   This is what the static file's own provenance says it is ("bottom-up uit de pand→trafo-koppeling").
   Better long-term, needs a polygon/hull implementation in Kotlin, and the `zeker` (certainty) flag and
   `reached_tennet` need defining.

Note the payload: this is the **largest** vector layer (445 KB businesspark). Worth its own endpoint either way.

### WP5 — The three open-data layers (congestion, outages, public chargers)

None of these are model data — they are third-party reference layers about the *area*, refreshed on their own
cadence (NBNL quarterly-ish, Liander rolling 12 months, OCM continuous). Making the engine the source means
deciding **who fetches and when** (§5, Q4). Options:

- **a) Ingest as project files** — `Congestion_<project>.xlsx`, etc. Consistent with everything else; freezes
  the data at load time; adds three files per project.
- **b) Backend proxy/cache** — UIService fetches from the upstream APIs, caches per dataset bbox. Keeps data
  fresh; adds outbound network dependency, credentials, cache invalidation and failure modes to the engine.
- **c) Backend serves static assets** — the files move from `demo/frontend/public/data/` to the backend and
  are served from there, unchanged. Satisfies "the frontend does not gather data" with the least work, but
  does not make them *engine* data.

(c) is a legitimate stepping stone and worth considering explicitly rather than by default.

### WP6 — 3D. Now the near-term task, and roughly a day.

This was scoped as the long pole. D1–D6 collapsed it: 3D geometry is **a second WKT column**, handled
exactly like the 2D one, and the mesh/binary-asset route is abandoned. What follows is the whole of it.

**6a — Extrusion height (`h`). Optional, and possibly unnecessary now.** A height column on the buildings
ingest, a field on `GIS_Building`, a field on `GeoBuilding`. This was worth doing first when 3D+ was
open-ended, because it made the plain 3D view engine-fed on its own. With 6b down to a day, it may be simpler
to skip straight there and let the plain 3D view keep using the geojson until WP7 retires it. Sources if
wanted: the 3DBAG roof-height minus ground-level attributes (something like `b3_h_dak_70p` − `b3_h_maaiveld`
— check the current 3DBAG schema, the prefixes changed between versions), or BAG storeys × storey height.

**6b — LoD2.2 surfaces as WKT.** Four pieces, in order:

1. **Ingest.** A `polygon_3d`-style column carrying `MULTIPOLYGON Z (((lon lat z, …)), ((…)))` per building,
   read alongside the existing `polygon`. Test data already exists — see §8. Real data comes from the 3DBAG
   OGC Features API, whose LoD2.2 Solid is a boundary representation: shared vertices plus surfaces tagged
   `RoofSurface` / `WallSurface` / `GroundSurface`. Provenance (CC BY 4.0, TU Delft / 3DGI) travels with it.
2. **Parser.** A sibling of `f_createGISObjectTokens` (D8), returning the same nested type with **inner lists
   of 3 rather than 2**.
   **⚠ The one trap:** WKT is lon-first, the DTO is lat-first. The existing parser swaps within *pairs*; the
   3D one must swap within *triples* — `lon lat z` → `[lat, lon, z]`. Reuse the pair loop and buildings come
   out mirrored at nonsense heights. Cheap to get right, and visible immediately once rendered.
3. **Engine + DTO.** A string field on `GIS_Building` next to `p_GISRegion_coords`, and a
   `polygons3d: List<List<List<Double>>>` on the response (D4). Served from a sibling route (D5), with the
   anchor in the same payload (D6):

   ```kotlin
   data class Buildings3dResponse(
       /** Scene origin: first loaded REGION neighbourhood. */
       val anchorLat: Double,
       val anchorLon: Double,
       val buildings: List<Building3d>,   // id + polygons3d
   )
   ```

   Named fields rather than a 2-element list — matches how `GeoGridNode` carries a point, and removes the
   lat/lon ordering ambiguity at the one place it is easiest to get backwards.
4. **Render.** The existing 3D rendering is **re-used almost entirely**. Placing the model on the map,
   lighting it, and colouring buildings by the active map layer are all independent of where geometry came
   from. What is replaced is only the *loading* step, which today reads the GLB. It must now:
   - convert each point from lat/lon/height into metres relative to the anchor — the same conversion already
     applied to 2D footprints;
   - split each flat surface into triangles, since the renderer only draws triangles;
   - tag each triangle with its building id — now read off the row instead of inferred from position.

   The identity work (`preparePaint`, the spatial grid, the 6 m snap, `setRoofFootprints` and its
   documented async race) is **deleted**, not ported.

**Two implementation notes for whoever does the render step:**

- **Subtract the anchor in float64, before anything becomes float32.** Vertex buffers are 32-bit floats
  (~7 significant digits); a raw latitude needs twelve. Narrow first and the precision is gone before the
  subtraction can help. Symptom: buildings shimmer or shift slightly as the camera moves — invisible in
  review, obvious only if you know to look. Height needs no anchoring; it is already 0–18 m.
- **Triangulation can start crude.** Fan-triangulating each ring from vertex 0 is correct for convex rings
  and wrong only for concave ones, and most of these surfaces are walls and simple roof planes — convex
  quads. That gets 3D rendering from engine data on day one, with proper triangulation (earcut on each
  surface's own plane) as a follow-up when a concave roof plane looks visibly wrong.

**Not in scope (D7):** roof-versus-wall semantics. `MULTIPOLYGON Z` has no slot for it, so flattening loses
the distinction. It only matters for the PV improvement below, and splitting into two columns later is small
relative to that work.

**The PV opportunity, for the record.** `p_roofSurfaceArea_m2` already drives PV potential in the engine, and
today it comes from the workbook's flat `polygon_area_m2`. An LoD2.2 solid carries real tilted roof-plane
area *and orientation per plane*, which is a materially better PV potential — and would make 3D data a
simulation input rather than decoration. Deliberately deferred, not overlooked.

### WP7 — Retire the static paths

Only after the above:

- delete the six `fetch()` calls in `App.svelte` and the props they feed;
- delete `demo/frontend/public/data/*.geojson`, `*.roofs.glb`, `*.roofs.meta.json`;
- **note the ordering trap:** [`tools/extract-3d-polygons.mjs`](../tools/extract-3d-polygons.mjs) reads the
  GLB, the footprint geojson *and* the meta file. Delete those before a real 3DBAG ingest exists and the
  WP6 test data can no longer be regenerated. Either keep them until the ingest lands, or accept the CSVs
  as frozen fixtures;
- decide the fate of the no-engine fallback (§5, Q5) — either regenerate `<ds>.geo.json` from the current
  `GeoResponse` shape, or remove fallback mode entirely;
- update the README's project-structure section (it still documents `lux-vault`, removed in #105).

---

## 5. Open questions — need answers before implementation

**Q1 — One endpoint or several? → SETTLED for 3D (D5), open for the rest.** `/geo` today is one JSON blob.
Folding in buildings-with-polygons, cables and feeders takes it from ~29 KB to roughly **0.8 MB
(businesspark) / 0.9 MB (woonwijk)** uncompressed, on every dataset switch. 3D is decided: its own route,
because it is ~3 MB for 654 buildings, models exist with thousands, and it is only needed when the 3D view is
on. The same logic points the same way for the other heavy layers.
*Recommendation for the rest:* split, mirroring the toggles the UI already has — the user turns feeders off,
so don't ship 445 KB of them by default.

**Q2 — Is the engine the right home for reference layers? → DEFERRED (D9).** Out of scope for this PR, which
covers building geometry only. The question is unchanged and unanswered: congestion, outages and public
chargers are not simulation inputs, so do they belong in `EnergyModel` or in a project-geodata service that
UIService also fronts? That is the difference between WP5(a/b) and WP5(c), and it gets decided when WP5 is
picked up.

**Q3 — Geometry representation. → SETTLED (D8).** `f_createGISObjectTokens` returns a flat lat-first
`double[]` and keeps only the first ring of a multi-part geometry. It stays untouched: it is bug-compatible
with AnyLogic on purpose, and `f_buildingLatLon` depends on its exact first-vertex behaviour. New,
clearly-named siblings handle multi-part input — the 3D one first (WP6), then whatever cables and feeders
need. Note that first-ring truncation is a real limit for those two as well: feeders are genuine
MultiPolygons and the cable network is many separate LineStrings.

**Q4 — Freshness. → DEFERRED with Q2 (D9).** Only bites once reference layers move, so it is moot for this
PR. It is not answered, though, and returns with WP5: if those layers become engine data, do they freeze at
model-load time? Today a quarterly congestion update means a human replaces a file; after the move it means
what? Building geometry does not raise the question — it changes on the timescale of the built environment,
not the quarter.

**Q5 — Does no-engine mode survive? → SETTLED: no (D10).** Path D goes. Its only genuine use is giving the
user something to look at while the engine boots and completes its first rapid run, and that job does not
need building geometry, grid topology or a results snapshot — a loading state does it. So `isLive()`, the
`live` flag, the "static data" warning in the header, the `<ds>.json` results snapshots and the
`<ds>.geo.json` topology snapshot all go with it.

Two consequences worth planning for. First, this deletes a decent chunk of `App.svelte`, and every branch
that reads `live` has to collapse rather than be left dangling. Second, **something must replace it** — today
a cold engine yields a populated screen, and afterwards it yields nothing until `/geo` answers. Whatever
stands in (a skeleton, a progress line reading the dataset-loading state the backend already logs) is a
small, separate piece of work, and it should land in the same PR that removes the fallback rather than after
it.

**Q6 — Basemap tiles. → SETTLED: out of scope (D11).** CARTO and PDOK keep serving tiles directly to the
browser. They are background imagery, not model data.

**Q7 — Does the shared library keep any project-data contract? → SETTLED: no (D12).** Right now `frontend/`
demands `data/<ds>.*.geojson` from its host app. After this work the library needs *only* an API base URL.
This is the acceptance criterion for the whole effort: when `demo/frontend/public/data/` can be deleted and
a new project can consume the library with nothing but a URL, it is done.

---

## 6. Risks

- **Silent visual regression.** Several layers are drawn with properties the engine does not have (`kind`,
  `sup`, `vc` on cables; `zeker`, `parent_MS` on feeders; `n12`/`klanten` on outages). Swapping the source
  without swapping the styling produces a map that renders but is subtly wrong. Every WP needs a
  before/after comparison, not just "it draws".
- **The pand↔GC join.** WP1 removes a fallback that currently protects the map overlays. The map colours a
  building from values that live on its *grid connection*, so it needs pand → connection ids. That mapping
  has two sources today: the engine (`/geo.buildings[].gridConnectionIds`) and a `conn_ids` property baked
  into each geojson footprint. `pandConns` in `App.svelte` (~line 322) takes the engine's answer and falls
  back to the geojson whenever the engine returns nothing for that pandid.

  The subtler half is the **iteration source**: `pandConns` loops over the *geojson's* features, so the
  geojson decides which buildings exist and the engine only fills in their connections. After WP1 the engine
  decides both. A pand the geojson had and the engine lacks does not lose its colour — it disappears.

  Before deleting the geojson, verify against a live `/geo`: every pand the map should draw is present in
  `buildings[]`, and its `gridConnectionIds` is non-empty. See §9.
- **The engine draws more buildings than the map does.** `/geo.buildings[]` returns ~710 where the geojson
  had 162, because `REMAINING_BUILDING` entries carry polygons too. Unfiltered, WP1 puts 548 sheds on the
  businesspark map. See WP1.
- **Payload growth on dataset switch.** See Q1. The current per-layer non-blocking loads mean the map appears
  progressively; one big `/geo` would make it appear all at once, later.
- **Lon/lat ordering in the 3D parser.** WKT is lon-first, the DTO is lat-first, and the 3D swap is within
  triples rather than pairs. Reusing the pair loop yields mirrored buildings at nonsense heights — loud
  enough to catch on first render, but only if someone renders before merging.
- **Float32 precision in the render step.** The anchor must be subtracted at full precision *before*
  coordinates reach the 32-bit vertex buffer. Getting this backwards produces sub-metre shimmer that passes
  review and ships. See WP6b.
- **`f_createGISObjectTokens` is bug-compatible on purpose.** Touching it risks parity failures in
  `AnchorCheck`/`BusinessparkAnchorTest`/`WoonwijkAnchorTest`. D8 keeps it untouched; the new parsers are
  siblings.

---

## 7. Suggested order

1. ~~**WP6b** 3D as a WKT column~~ — **DONE** (§11). Moved from last to first once D1 turned it from meshes
   and binary routes into a second WKT column; it turned out to be the best-specified task in the document.
2. **The real 3DBAG ingest** — now the critical path. It unblocks D13 and D14, replaces the recovery script
   and its known limitation, and carries the RD→WGS84 and height-datum work found in §10.
3. **WP1** building footprints from `/geo` — proves the pattern on the 2D side, deletes the biggest single
   geojson, and forces the parity check. The `REMAINING_BUILDING` filter question is already answered.
4. **WP2** building attributes — small, and takes the demo-data register to zero.
5. **WP6a** building height, if the plain 3D extrusion view is still wanted separately from 3D+.
6. **WP3** cables, once the multi-part parser exists.
7. **WP4** feeders (after deciding ingest vs. derive).
8. **WP5** reference layers (after deciding a/b/c).
9. **WP7** retire the static paths and the fallback.

Step 2 is the one whose size is still unknown, and everything about the 3D data quality now depends on it.

---

## 8. Test data for WP6 (already generated)

[`tools/extract-3d-polygons.mjs`](../tools/extract-3d-polygons.mjs) recovers per-building 3D geometry from
the existing GLB and writes it as `MULTIPOLYGON Z`, keyed on `building_id`:

- `demo/backend/data/data_Demo_Bedrijventerrein/Buildings3D_Demo_Bedrijventerrein.csv` — 689 KB, 150 buildings
- `demo/backend/data/data_Demo_Woonwijk/Buildings3D_Demo_Woonwijk.csv` — 2.87 MB, 654 buildings

Columns: `building_id, n_surfaces, n_vertices, polygon_3d`.

It parses the GLB, projects the BAG footprints into its local-metre frame, assigns each triangle to a
footprint by centroid (the identical rule `roofs.js` uses at runtime), groups each building's triangles by
plane, merges each coplanar group back into a polygon by cancelling interior edges, drops
triangulation-induced collinear vertices, and converts back to lon/lat/height. Businesspark: 11,978 triangles
→ 3,743 surfaces across 150 buildings. Woonwijk: 49,005 → 15,566 across 654.

Verified: bounding boxes match the footprints to ~10 m (the 6 m snap allowance), ground sits at 0 once
`sink_m` is added back, heights reach 18.0 m / 16.6 m, every row parses as CSV, and **the ids join cleanly to
the workbook** after `stripPanduid` — 150/150 on businesspark with zero orphans, 649/654 on woonwijk.

**Three things it is not.**

1. **Not watertight.** Shared walls between attached buildings land on one side only (pand
   `0505100000039106` has 9 footprint vertices, shares edges with three neighbours, and comes out carrying
   two walls). Hence `MULTIPOLYGON Z` and not `POLYHEDRALSURFACE Z` — no volume may be computed from this.
2. **Not free of the 0.6 %.** The runtime matching error is now *frozen into data* rather than recomputed.
   Fine for a fixture, wrong to ship.
3. **Not an ingest.** The authoritative source is the 3DBAG OGC Features API, which serves proper LoD2.2
   solids with the pandid already attached and no matching step at all. When the backend gains that ingest,
   this script should be **deleted, not maintained**.

The existing parser will not read these files: it matches `startsWith("MULTIPOLYGON")` then replaces the
literal `"MULTIPOLYGON ((("`, which does not match `MULTIPOLYGON Z (((` — leaving the string intact and the
token split producing garbage. That is what the new parser in WP6b is for.

Regenerate with:

```
node tools/extract-3d-polygons.mjs <glb> <footprints.geojson> <meta.json> <out.csv>
```

---

## 9. The pand↔GC join, in full

Background for the WP1 risk. This is the one piece of the current design where the geojson is not merely
*drawing* something but *deciding* something, which is why removing it is not a pure swap.

### What the join is for

A map overlay colours each building by a value — electricity consumption, PV production, energy label,
congestion class. Those values do not live on the building. They live on its **grid connection**. So every
overlay needs the same lookup: `pandid → [gridConnectionId] → value`.

### The two sources

| source | where | shape |
|---|---|---|
| the engine | `/geo.buildings[].gridConnectionIds`, from `GIS_Building.c_containedGridConnections` | authoritative, but only for panden the engine built |
| the geojson | a `conn_ids` array in each footprint's `properties` | baked in when the file was generated |

### The rule, and the fallback

`pandConns` in `App.svelte` (~line 322) iterates the geojson's footprints and for each one:

1. asks the engine map for that pandid;
2. if the engine returns a **non-empty** list, uses it and stops;
3. otherwise falls back to that footprint's own `conn_ids`.

**Step 3 is the fallback.** Note the condition is emptiness, not absence — a pand the engine knows but has
attached no connections to also falls through to the geojson.

### Why it exists

From the code comment, measured on businesspark 2026-08-21. The geojson's `conn_ids` are Vallum-style ids
(`addressuid.05050100000…`), and **11 of 219 name a connection the engine does not know under that name** —
the engine gives those eleven panden numeric connection ids (`1122`, `1131`, …). Geojson-only, those panden
matched nothing and nine were wrongly coloured "unknown" in the grid-neighbours overlay. Adding the engine as
the primary source took that gap to zero: all 162 businesspark footprints now find their connections.

The fallback covers the traffic going the other way, and the comment records **one** case: the geojson
carries pandid `0505100000039311` where the engine says `0505100000039313`.

### One correction to that comment

Both ids are in the workbook — `…39311` and `…39313` are part of a consecutive run (`…39311`–`…39316`), and
the geojson carries only `…39311`. So the engine is not missing that pand. The likelier trigger is step 2's
emptiness test: the engine built the pand but attached no grid connections to it, so the lookup returns an
empty list and the geojson answers instead.

That distinction matters for WP1, because it changes what to check. The question is not "does the engine know
every pandid" but **"does the engine return a non-empty `gridConnectionIds` for every pand the map draws"**.
Confirming it needs a running engine; it was not verified here.

### What to verify before deleting the geojson

One `/geo` call per dataset, three counts:

1. **Presence** — every pandid in the geojson appears in `buildings[]`. A miss means that building vanishes
   from the map, not that it renders grey.
2. **Non-empty connections** — every one of those has at least one `gridConnectionIds` entry. A miss means it
   renders but is uncoloured under every overlay.
3. **Reachability** — every id it returns resolves against the results payload's `gridConnections`. A miss
   means the colour lookup finds nothing at the last step.

Expect 162 / 162 on businesspark and 658 / 658 on woonwijk. Anything short of that is the list of buildings
that will change behaviour, and it should be looked at rather than absorbed.

---

## 10. What 3DBAG actually returns, and what we were dropping

One building was fetched from the live API on 2026-08-27 (`NL.IMBAG.Pand.0505100000064601` — the pand
behind address `addressuid.0505010000090999`) to check what the real ingest will be parsing.

**No API key.** HTTP 200, no `WWW-Authenticate`, 11 KB for one building, CC BY 4.0.

### It confirms the streaks are ours, not theirs

The building comes back as a `Building` with a `BuildingPart` child carrying three geometries — `Solid`
at LoD 1.2, 1.3 and **2.2** — plus a LoD 0 `MultiSurface` footprint. The 2.2 solid has 72 surfaces, and
the main roof is **one** of them:

```
surface 71: RoofSurface   rings=5   outer=16 pts   area=1660.6 m2   z 7.27..7.29
```

One outer ring and four holes. The recovery script turns that same roof into **11 carved-up coplanar
pieces** divided by interior edges, which is what the renderer draws as streaks across it (§8, known
limitation). Surfaces arrive as surfaces here; nothing is reconstructed, so the failure has nowhere to
occur.

### Three things the WKT translation was discarding

| dropped | what it is | why it matters |
|---|---|---|
| inner rings | 4 holes on that roof, 57.6 m² | outer-only overstates it by **3.6 %**, straight onto the roof area PV reads |
| `b3_azimut`, `b3_hellingshoek` | orientation + tilt, per roof plane | exactly the PV inputs, already computed — 7 of 7 planes carry both |
| semantic type | RoofSurface / WallSurface / GroundSurface | tells roof from wall without geometry analysis |

### The shape that keeps them

**Geometry gains rings** (D14). `MULTIPOLYGON Z` already writes them as `(((outer),(inner)))`, and the
renderer's triangulator already takes a holes argument, so the change is mostly the DTO:

```kotlin
// was: polygons3d: List<List<List<Double>>>   — surfaces -> points -> [lat, lon, z]
data class Building3d(
    val id: String?,
    val surfaces: List<Surface3d> = emptyList(),
)

data class Surface3d(
    val outer: List<List<Double>>,                     // ring of [lat, lon, height_m]
    val holes: List<List<List<Double>>> = emptyList(),
)
```

A named type rather than a fourth level of nesting: `List<List<List<List<Double>>>>` is not readable,
and this breaks D4's symmetry with `GeoConnection.polygons` deliberately. The field is renamed
`polygons3d` → `surfaces` at the same time — "surface" is what the thing is and the word the source
uses, and the route is new so nothing external depends on the old name.

**Attributes go in their own table** (D13), because PV needs numbers rather than outlines:

```
RoofSurfaces_<project>.csv
building_id, plane_index, area_m2, azimuth_deg, tilt_deg, height_m
```

```java
// on GIS_Building, alongside the existing p_roofSurfaceArea_m2
public ArrayList<RoofSurface> roofSurfaces = new ArrayList<>();

/** One roof plane's measurements. Carries NO geometry — the outline lives in p_GISRegion_coords_3D. */
public class RoofSurface {
    public double area_m2;
    public double azimuth_deg;
    public double tilt_deg;
    public double height_m;
}
```

`building_id` and `plane_index` exist in the **file** because a flat table has no nesting; they are
absent from the **engine object** because the parent supplies the first and list position the second.
`plane_index` is kept in the file purely so a row stays addressable when regenerated data is diffed.

Semantic tags are deliberately NOT carried on the geometry: nothing reads them, the renderer draws
every surface alike, and the roof table already answers "which parts are roof, and how much". One enum
on `Surface3d` is the change if that stops being true.

### Two more things the fetch surfaced

**Coordinates are RD (EPSG:28992) with NAP heights, not lat/lon.** The transform reads
`translate: [103435.03, 420036.78, -0.93]`, and the ground surface sits at −0.93 m NAP rather than 0.
The real ingest needs a coordinate transform and a decision on height datum (`b3_h_maaiveld` gives
ground level to subtract). Neither is anywhere in this plan yet.

**WP6a's height source is confirmed.** The building attributes carry `b3_h_dak_50p`, `b3_h_dak_70p`,
`b3_h_dak_max`, `b3_h_dak_min`, `b3_dak_type` and `b3_bouwlagen` — so extrusion height is
`b3_h_dak_70p` − `b3_h_maaiveld`, as guessed.

### Not testable until the ingest exists

The recovery script cannot produce holes (it has no way to tell a hole from a separate surface) or
attributes. So D13 and D14 need unit tests rather than a demo, and they land **with** WP6b's ingest
step, not before it.

---

## 11. Where we are

### Done — WP6b, 3D geometry from the engine

The whole chain, built and tested on 2026-08-27:

| piece | where | state |
|---|---|---|
| 3D WKT parser | `GISBuilder.f_createGISObject3DTokens` | 9 tests, incl. the lat/lon triple-swap guard |
| engine field | `GIS_Building.p_GISRegion_coords_3D` | — |
| ingest | `DataReader.setBuilding3D_data` + `polygon_3d` on `BuildingData` | a `polygon_3d` **column** wins if the workbook grows one; the side-car answers until then |
| DTO | `Buildings3dResponse` / `Building3d` | — |
| route | `GET /buildings-3d` | 8 tests |
| client | `LuxClient.fetchBuildings3d` | — |
| renderer | geometry built from the API, earcut triangulation | old GLB path and its 120-line identity heuristic deleted |
| fixtures | `Buildings3D_*.csv` for both datasets | §8 |

Verified live: businesspark 149 buildings / 632 KB, woonwijk 649 / 2.76 MB. The built model spans
1115 × 1191 m against the original GLB's 1115 × 1192 m, so the chain reproduces the source geometry.
Anchor resolves to the Dordtse Kil III REGION centroid exactly. Full backend suite green.

**Two visual defects were found and fixed after first render:** fan triangulation (replaced with earcut —
the fan spilled 9.8 % excess triangle area outside the outlines), and degenerate zero-area / needle
surfaces from the recovery script.

**One remains, in the fixture data only:** streaks across some roofs, from interior edges surviving the
recovery script's merge. Mechanism, failed fix and reasoning are in §8's known limitation. §10 confirms
it cannot occur once the real ingest lands.

### Not started

| | |
|---|---|
| **WP1** building footprints from `/geo` | the `REMAINING_BUILDING` filter question is now **settled empirically** — filtering to `BUILDING` reproduces the map's 162 exactly (§4, WP1) |
| **WP2** building attributes | unchanged |
| **WP3** cables · **WP4** feeders · **WP5** reference layers | unchanged; WP5 deferred by D9 |
| **WP6a** building height | height source confirmed as `b3_h_dak_70p` − `b3_h_maaiveld` (§10) |
| **WP7** retire the static paths | unchanged |

### New work this pass created

1. **The real 3DBAG ingest** — the largest remaining piece of WP6b, and now the blocker for D13/D14.
   Needs an RD (EPSG:28992) → WGS84 transform and a height-datum decision (§10).
2. **D14 — inner rings** through parser, DTO and renderer.
3. **D13 — the `RoofSurfaces` table** through ingest and engine.
4. **Cache the 3D payload.** `buildings3dPayload()` re-parses every building's WKT on **every request** —
   649 buildings × ~23 surfaces of text parsing per call on woonwijk. Parse once at dataset load. No
   format change, and it is the only genuinely wasteful repetition in the chain.
5. **The boot-time screen** that must replace the no-engine fallback when D10 lands — same PR as its
   removal, not after (§5, Q5).

---

## 12. The real ingest is in — and one thing it produces is still discarded

[`tools/fetch-3dbag.mjs`](../tools/fetch-3dbag.mjs) replaces the recovery script. Run 2026-08-28 for both
demo projects, and the recovery script's known limitation (§8) is gone with it: surfaces come from the
source as surfaces, so nothing is reconstructed and nothing can be reconstructed wrongly.

| | recovery from GLB | 3DBAG direct |
|---|---|---|
| businesspark | 150 buildings, 3,627 surfaces, 0 holes | **150**, 3,719 surfaces, **99 holes**, 420 roof planes |
| woonwijk | 654, 14,503, 0 holes | **649**, 16,086 surfaces, **138 holes**, 2,905 roof planes |
| triangulation fallbacks | 1 | **0** |

The pand behind the reported screenshot now carries its main roof as **one surface with five rings**
(outer + 4 holes) where the recovery script produced eleven carved-up coplanar pieces.

**Scope is filtered to the buildings the map already draws.** The tool takes an optional id list;
unfiltered it emitted 687 panden on businesspark, of which only 149 are modelled and 538 are sheds and
houses the project deliberately omits — the 3D view would have shown four and a half times more
buildings than the 2D map. The list passed today is `<ds>.buildings.geojson`, because that is exactly
that set. It is an input rather than a rule in the tool: which panden a project models is decided per
project in the loader, and a copy of that rule here would go stale silently.

Sanity check worth keeping: **median roof tilt is 3.5° on businesspark and 39.0° on woonwijk** — flat
industrial roofs against pitched houses. Azimuth and tilt are present and in range on all 4,399 planes.

### ⚠ The holes are in the data and the pipeline throws them away

237 holes now exist in the project files, and **not one of them reaches the renderer.** The parser still
takes outer rings only, so they are dropped at parse time (D8, corrected by D14 — not yet implemented).

It degrades cleanly rather than breaking: roofs render solid, no crash, no malformed geometry. But the
error it causes is real and lands where it matters — a roof measured without its holes is overstated,
by 3.6 % on the one building checked, and roof area is what PV reads.

This is now testable against real data for the first time, which it was not while the fixtures came from
the recovery script. **D14 is the next piece of work on this route.**

### Also still open from §11

**Payload and caching.** Businesspark went from 632 KB to ~700 KB and woonwijk to ~2.9 MB, and
`buildings3dPayload()` still re-parses every building's WKT on every request. The caching item is more
pressing than it was.

**The RoofSurfaces table is generated but not yet read.** `RoofSurfaces_<project>.csv` exists for both
projects; the loader does not ingest it and `GIS_Building` has no field for it. That is D13, and it is
independent of D14 — either can go first.

---

## 13. D14 done — holes now travel end to end

Implemented 2026-08-28, immediately after the real ingest made it testable.

| | |
|---|---|
| parser | `f_createGISObject3DTokens` returns `List<List<double[]>>` — surfaces → rings. Ring 0 is the outline, the rest are holes |
| DTO | `Building3d.surfaces: List<Surface3d>`, where `Surface3d` is `{ outer, holes }`. Field renamed from `polygons3d` |
| renderer | outline and holes go through the same plane projection, then into the triangulator's holes argument |

**Measured on businesspark, through the live endpoint:** 149 buildings, 3,634 surfaces, **46 of them
carrying 99 holes**. The mesh the renderer builds covers 600,559 m² against a true surface area of
600,558 m² — where drawing outlines alone covered 602,661 m², i.e. **2,103 m² of roof that is not there**.
Triangulation fallbacks: 0.

Tests: 11 on the parser (holes kept; holes not bleeding between polygons; a degenerate hole dropped
without losing its surface) and 10 on the endpoint (holes travel with their surface; a surface without
them says so rather than omitting the field).

**Deprecated code removed in the same pass:** `tools/extract-3d-polygons.mjs`, and the `*.roofs.glb` /
`*.roofs.meta.json` assets it read — 2.9 MB, unreferenced since the renderer stopped loading the GLB.
§8 now describes a script that no longer exists; it is kept as the record of what the GLB contained,
because nothing else documents that file.

### Still open on this route

1. **D13 — the `RoofSurfaces` table.** Generated for both projects (420 and 2,905 planes, azimuth and
   tilt on every one) and read by nothing: no loader step, no engine field.
2. **Caching.** `buildings3dPayload()` still re-parses every building's WKT on every request.
3. **The 12 / 9 panden absent from 3DBAG** — in the project but with no LoD2.2 reconstruction upstream.
   They fall back to the flat extrusion, which is correct behaviour, but they are permanently 3D-less
   rather than a bug to chase.

---

## 14. D13 done — roof planes are in the engine

Implemented 2026-08-28.

| | |
|---|---|
| file | `RoofSurfaces_<project>.csv` — `building_id, plane_index, area_m2, azimuth_deg, tilt_deg, height_m` |
| loader record | `RoofSurfaceData` — the file schema, join key included |
| read step | `DataReader.setRoofSurface_data`, before `setBuildingData` so the rows can be attached |
| engine | `RoofSurface` (four measurements, no prefixes per D15) on `GIS_Building.roofSurfaces` |

Measured on the real project file: **150 panden carrying 420 planes** on businesspark, 2,905 on woonwijk.

**The narrowing is the point.** `building_id` and `plane_index` exist in the file because a flat table
has no nesting and needs a join key. Neither reaches the engine: the parent supplies the first and list
position the second. `plane_index` is read and then dropped — it is there so a row stays individually
addressable when regenerated data is diffed against a previous run.

**An incomplete plane is skipped, never defaulted.** A missing azimuth defaulted to 0 would make an
unknown roof face due north in any PV sum, and nothing downstream could tell that apart from a roof that
genuinely does.

**Not on the DTO, deliberately.** The renderer needs none of this, so the 3D route ships none of it —
which is why the table is separate from the geometry in the first place.

Tests: 3 in the Loader (order preserved, empty-not-null, incomplete planes skipped) and 3 in the demo
project against the real file (planes present and physically possible, rows reach the buildings, a
pand's several address rows agree on its planes).

### What this unlocks — in a different PR

`GIS_Building.p_roofSurfaceArea_m2` **still drives PV potential from the flat footprint area**, and
nothing in the calc loop reads `roofSurfaces`. Replacing one with the other — per-plane, weighted by
orientation and tilt, holes subtracted — is what the data was collected for, and is **out of scope here
by design** (see the scope note at the top). It changes a simulation result; this PR does not. It has its
own design doc.

### Remaining on this route

1. **Caching** — `buildings3dPayload()` still re-parses every building's WKT on every request.
2. **The 12 / 9 panden absent from 3DBAG.** They fall back to the flat extrusion, which is correct; worth
   knowing they are permanently 3D-less rather than a bug to chase.

---

## 15. Buildings follow their connections' active state

**The rule:** a building is drawn only while at least one of its `c_containedGridConnections` is active.
No active connection — or none at all — and it is not on the map.

This matters because a scenario can pause a connection: `f_setActive` moves it between
`c_gridConnections` and `c_pausedGridConnections` and flips `v_isActive` in the same step. So a building
can appear or disappear **without the 2D/3D toggle being touched**. `/geo` already participates in this
(it loops `c_gridConnections`, so paused connections drop out naturally, and `App.svelte` re-reads it
after every scenario apply — the comment there says *"scenario-presets zetten laadpalen aan/uit"*).

`/buildings-3d` did not. It looped `pop_GIS_Buildings`, which nothing ever removes from, and had no
active check at all. Now it has one — `isDrawn()`, reading `v_isActive` because that is the field `/geo`
already reports and the two are kept in lockstep.

### This makes the response mutable, which changes the caching answer

The geometry is still written once at load and never touched. But **which** buildings the response
carries now follows model state, so anything caching this payload must invalidate when a connection
pauses or resumes. The earlier "safe because immutable" reasoning covered the geometry and missed the
selection — immutable data reached through a mutable filter is not an immutable response.

### A real bug found on the way

`ZormCompanyBuilder.f_createBuildingData_Vallum` synthesises a `BuildingData` from survey data rather
than from the Buildings file, and never set `polygon_3d`. A survey-selected building therefore kept its
2D footprint and silently lost its 3D shell. Measured: pand `0505100000069428` sat in the ingest output
with 85 surfaces and never reached the map. It now looks both `polygon_3d` and `roof_surfaces` up by
pand id, so D13's data does not fall into the same hole.

Businesspark now serves 149 of the 150 panden in the ingest. The one exclusion, `0505100000039311`,
has no grid connections at all and is correctly not drawn.

### The client now refreshes with it

The frontend fetched `/buildings-3d` only on a view toggle or a dataset switch, so after a scenario the
3D view kept the old building set until someone toggled 2D and back. It now refreshes in the same effect
that re-reads `/geo` — the moment App already treats as "the model moved".

Two details make that work. `showRoofs` has an "already mounted for this dataset" guard, which exists to
stop the view-toggle effect doing redundant work and would have filtered out exactly this case; it now
takes a `force` flag. And both callers go through one `mountRoofs()` helper, so the dataset-switch race
that `mountSeq` guards is handled in one place rather than two.

**Not exercised by the demo data.** Applying each businesspark scenario moves the CONNECTION count
(224 → 225 for Buurtbatterij, which adds a battery) but leaves the building count at 149: these scenarios
pause and resume asset connections, not building ones. The server behaviour has a unit test; the
end-to-end path is correct but currently invisible on these two projects.

---

## 16. The map no longer re-frames itself on every update

**Symptom:** applying a scenario or releasing a slider threw away the camera — pan, zoom and rotation all
snapped back to the whole-area view.

**Cause, and it predates this work.** `App` re-reads `/geo` after every mutation, and `getGeo` returns a
freshly parsed object each time, so the map's geo effect re-runs on identity change. That effect ended
with an unconditional `fitTo(g)` → `map.fitBounds(...)`. Confirmed against `HEAD`: the call sat at the
same place before any of this session's changes, and `roofsOn` — the flag §15 added a read of — is a
plain `let`, not `$state`, so reading it introduced no new dependency and could not have increased how
often the effect fires.

**Fix.** Framing the map belongs to a NEW AREA, not to new numbers about the same area. `fitIfNewArea()`
fits only when the dataset differs from the one already framed, and marks it done only once a fit
actually happened — an empty `/geo` arriving first must not suppress the real fit that follows.

Both call sites go through it: the one in the map's `load` handler and the one in the geo effect.

This is worth knowing beyond the camera: **that effect runs on every scenario and slider release**, so
anything put in it runs far more often than "when the geo changes" suggests. §15's roof refresh is in
there deliberately and is guarded by `roofsOn`, but it is the same trap.

---

## 17. `/geo` and `/buildings-3d` now agree

`/geo.buildings` returned every building the engine holds — about 710 — while `/buildings-3d` returned
only the drawn ones. Invisible today, because `/geo.buildings` feeds only the pand→GC join and is not
drawn, but WP1 makes it the drawing source and the two maps would then have shown different sets.

Both routes now share `isDrawn()`:

| | |
|---|---|
| `/geo` buildings | **162** (was ~710) |
| what the 2D map draws today, from the static geojson | **162** |
| `/buildings-3d` | 149 — a strict subset |
| in 3D but not in `/geo` | **0** |
| in `/geo` but not in 3D | 13 — panden 3DBAG has no LoD2.2 for |

**One rule replaced two.** A `REMAINING_BUILDING` has no grid connections at all, so `isDrawn` excludes
it with no type check. The `REMAINING_BUILDING` decision WP1 was going to have to make is the same
decision as active state, already made — so WP1 is smaller than §4 describes.

The one id of 162 that does not match the geojson is the `…39311` / `…39313` pair the `App.svelte`
comment has flagged since August: the geojson and the workbook genuinely name that building differently.
WP1 resolves it by making the engine's name the only one.

**Noticed, not fixed.** `buildingPolygons()` builds `gcIds` as `List<String>` straight from
`gc.p_gridConnectionID` with no null check, so a connection without an id makes the whole `/geo` response
fail to serialise — a 500, not a missing entry. Real loaded connections always have ids so it cannot fire
today; `filterNotNull` would make the failure proportionate.

---

## 18. HANDOFF — start here in a new session

Everything below supersedes §11.

### Done, working, tested

- **3D building geometry end to end** — engine → `GET /buildings-3d` → renderer. Real 3DBAG data.
- **The real ingest** — [`tools/fetch-3dbag.mjs`](../tools/fetch-3dbag.mjs). Replaced the GLB recovery
  script, which is deleted along with the `*.roofs.glb` / `*.roofs.meta.json` assets.
- **D14 holes** — parser, DTO and renderer. 99 on businesspark, 138 on woonwijk.
- **D13 roof planes** — `RoofSurfaces_<project>.csv` → `GIS_Building.roofSurfaces`. 420 / 2,905 planes.
- **Active-state rule (§15)** — a building is drawn only while one of its connections is active. Applied
  to both routes (§17), with the frontend refreshing on scenario change.
- **Camera fix (§16)** — the map no longer re-frames itself on every scenario or slider release.
- **WP1 — the 2D map draws from `/geo` (§19).** The static `<ds>.buildings.geojson` no longer feeds the
  footprints, the pand→GC join, or the legend counts.
- **3D+ clicks kept working (§19).** `houses-ext` is the hit target under the roofs, and its height now
  comes from `/buildings-3d` instead of the deleted geojson property.
- **`p_buildYear` is on the generic `GridConnection` (§19)** — one line moved, zero call sites, and both
  company builders now write it too, so CUSTOM works on a business park.
- **`<ds>.buildings.geojson` is DELETED (§19).** All four files. The 2D map, the pand→GC join and the
  CUSTOM overlay are served by the engine; nothing in `frontend/` asks for a building file any more.

### Next, in the order I would take it

1. **WP2 — the rest of the building attributes.** `status`, `purpose`, `polygonArea_m2` onto
   `GeoBuilding`. Same DTO and rewire as WP1. Note that §18's old claim that WP2 takes `demoData.ts` to
   zero did **not** survive contact: CUSTOM's badge is about whose *choice* of field it is, not where the
   field is served from, so `DECLARED_ROWS` is still 1 and the row retires when a project brings its own
   CUSTOM layer. `p_purposeBAG` has the same house-only gap `p_buildYear` had — the fix is the same shape.
2. **WP3 cables → WP4 feeders → WP5 reference layers (deferred by D9) → WP7 retire the static paths.**
3. **Caching** — deliberately deferred, see §5 Q1 and §15. 22 ms on a payload nobody waits on; the
   invalidation key is now known (whatever pauses or resumes a connection).
4. **WP6a extrusion height** — **narrowed, not urgent.** The layer has a height again (from
   `/buildings-3d`) and serves as the 3D+ hit target. What is left of WP6a is one question: should a
   project *without* 3DBAG roofs still get a flat 3D view? Today it gets an empty one. See §19.

### Explicitly NOT in this PR

**PV from the roof planes.** The data is in the engine and unread: per-plane area (holes subtracted),
azimuth and tilt on 420 / 2,905 planes, while `p_roofSurfaceArea_m2` still drives PV off the flat
footprint. Wiring those together is the point of having collected them — and it is a physics change that
moves anchor numbers, with a good deal more to it than this document covers. **It has its own design
doc.** Recorded here only so the next reader knows why the data exists.

Anything else that changes a simulation result belongs outside this PR too. This one moves data; it does
not change what the model computes from it.

### Things that will otherwise be re-derived the hard way

- **The Browser pane cannot run the map.** `requestAnimationFrame` never fires while the pane is hidden,
  so MapLibre's style never loads and `map.on('load')` never runs. 2D and 3D alike. Verify frontend
  geometry by importing the module in Node instead — copy `roofs.js` to a scratch file, append an export
  line, stub `getBuildings3d`, and drive it with a saved payload. That is how every geometry check in
  §13–§16 was done.
- **Stop the backend before running Gradle tests.** A running `runCatalogServer` locks
  `anylogicstub.jar` and every build fails with "Unable to delete file". `TaskStop` kills the wrapper but
  not the JavaExec child — find it by port and stop it.
- **The woonwijk anchor test fails on this branch and did so before any of this work** (`consumed
  anchor` expected 16997.77, got 16996.36). Confirmed with the user. Nothing added here is read by the
  calc loop.
- **The demo scenarios do not pause building connections**, only asset ones, so §15's appear/disappear
  behaviour is correct but invisible on these two projects. It shows up in real models.
- **`ProjectSettings` / dataset loading takes ~20 s per dataset**; woonwijk loads lazily on first request.
- **Adding a key to `RapidRunSerializer` is only half of it.** `/results` is decoded into
  `ResultsGridConnectionDto` (and `/scope` into `ScopeResponse`), and a key the DTO does not declare is
  dropped without a word. The symptom is a field that is provably in the compiled jar and absent from the
  wire — easy to misdiagnose as a stale server, which costs a rebuild-and-restart cycle per guess.

### Files this work touches

Modified: `GIS_Building`, `GISBuilder`, `DataReader`, `BuildingData`, `ZormCompanyBuilder`, `ApiServer`,
`SimulationSession`, `ApiServerTest`, `LuxClient`, `GridConnection`, `GCHouse`,
`GenericCompanyBuilder`, `RapidRunSerializer`, `ResultsResponse.kt`, `ScopeResponse.kt`, `IngestTest`, `api.js`,
`App.svelte`, `MapView.svelte`, `roofs.js`, `demoData.ts`, `tools/fetch-3dbag.mjs`.
New: `RoofSurface`, `RoofSurfaceData`, `Buildings3dEndpoint`, `Buildings3d.kt` (DTO), four test classes,
`tools/fetch-3dbag.mjs`, the four `Buildings3D_*` / `RoofSurfaces_*` CSVs, and `docs/`.
Deleted: `tools/extract-3d-polygons.mjs`, `*.roofs.glb`, `*.roofs.meta.json`,
`{public,dist}/data/{businesspark,woonwijk}.buildings.geojson`.

All untracked/uncommitted — the user handles git. Branch `3d_gis_update`, HEAD `07c5112`.

---

## 19. WP1 done — the 2D map draws from `/geo`

`MapView.buildingsFC()` now builds its features out of `geo.buildings[].polygon` instead of taking a
ready-made `FeatureCollection` from `data/<ds>.buildings.geojson`. The `buildings` prop is gone, the
pand→GC join has lost its second source, and the two legend counts read the same data as the layers they
describe. Verified on both demo projects against a running engine.

### The §9 parity check, run 2026-08-28

One `/geo` call and one `/results` call per dataset, against the branch as it stands.

| | businesspark | woonwijk |
|---|---|---|
| static geojson features | 162 | 658 |
| `/geo.buildings[]` | **162** | **658** |
| …with a drawable ring | 162 | 658 |
| **1. presence** — geojson ids absent from `/geo` | 1 | 9 |
| **2. non-empty** — drawn buildings with 0 `gridConnectionIds` | **0** | **0** |
| **3. reachability** — engine ids unresolved against `/results.gridConnections` | **0** of 220 | **0** of 711 |
| the same, for the geojson's own `conn_ids` | **11** of 219 | 0 of 711 |

Checks 2 and 3 are clean, and check 3 is the one that matters: **every** id the engine puts on a building
resolves, while eleven of the geojson's do not. Those eleven are the ones the `App.svelte` comment has
flagged since August — panden with a survey company, whose connection the engine names by sequence number
(`1122`, `1131`, …) rather than `addressuid.…`. The fallback could only ever have contributed wrong ids,
so removing it removes a liability, not a safety net.

### Check 1's ten "misses" are naming, not gaps

They looked like the one thing that would block the swap, so they were measured rather than assumed. For
each unmatched engine building, the nearest unmatched geojson footprint:

- **businesspark, 1** — the known `…39311` / `…39313` pair (§4, §17).
- **woonwijk, 9** — the engine calls them `school` and `1`…`8`; the geojson resolved them to BAG pand ids.
  The geojson's own `conn_ids` for those nine are literally `addressuid.school`, `addressuid.1`, … — the
  same labels, one layer down.

Centroids are **0.5–2.1 m** apart with matching outlines: same buildings, two naming schemes. With the map
drawing from `/geo`, the engine's name is the only name and the disagreement stops existing.

### What changes on screen

- **The grey "connection without a footprint" dots drop from 12 to 0 on businesspark** (woonwijk was
  already 0). Those twelve were connections the geojson could not name; they are inside a drawn pand now.
- **The legend's fallback count was going to lie.** It re-derived the number instead of counting the layer,
  and did not drop the asset-typed connections that `fallbackFC` drops — with the engine as the source,
  *every* remaining uncovered connection is asset-typed (4 on businesspark, 8 on woonwijk), so the legend
  would have announced dots the map does not draw. It now counts `fallbackFC()` itself.
- **`loopLegend`'s "unknown" row** counted the geojson's features — a third list that had to agree with
  neither `ranks` nor the map. It counts what the overlay actually ranked over.

### 3D+ clicks, and where the extrusion's height comes from now

Removing `h` had a consequence the first pass missed: **`houses-ext` is the 3D+ click target.** `roofs.js`
has no raycaster, and `setViewDim` hides `houses-fill` whenever the view is tilted, so the invisible
extrusion under the three.js roofs is the only thing MapLibre can hit-test. With `['has','h']` matching
nothing, buildings stopped being selectable in 3D+ — the only 3D mode the app offers.

**The height now comes from `/buildings-3d`**, which in 3D+ is already loaded: every ring point is
`[lat, lon, height_m]`. `roofs.js` takes the highest point per pand while it is walking the vertices
anyway and exposes it as `roofHeights()`; `buildingsFC` puts it on the feature as `h`. No second source,
no extra request, no invented constant, and `mountRoofs` rewrites the source so the property appears and
disappears with the roofs.

Checked against the `h` the geojson used to carry, over the panden that have both:

| | businesspark | woonwijk |
|---|---|---|
| panden compared | 149 | 649 |
| median difference | **+0.14 m** | **+0.02 m** |
| within 1 m | 119 | 582 |
| largest difference | 11.10 m | 9.48 m |

Same number for ordinary buildings. The outliers are **max vs. representative**: 3DBAG's `h` describes the
roof, this takes the ridge. Pand `0505100000063930` has 60 surfaces with median z 6.8 m and a top of
18.0 m where 3DBAG said 6.9 m. For a hit target the top is right — a target stopping at 6.9 m leaves the
part you can see unclickable — and for 22 panden 3DBAG's `h` was actually *above* this geometry, so
deriving it from the drawn surfaces means target and image cannot disagree.

**Coverage: 149/162 and 649/658** — exactly the panden that have a roof, which is the correct set, since a
pand without one is not drawn in 3D+ and has nothing to click.

**What this costs.** The old promise "3D+ falls back to the visible extrusion so it is never an empty map"
is gone: height and roofs now come from the same answer, so no roofs means no heights. Invisible on the two
demo projects. The lines stay because they become true again the moment WP6a sources a height elsewhere —
what was removed is the promise, not the code.

### `p_buildYear` moved to the generic `GridConnection`

One line moved out of `GCHouse`, **zero call sites changed** — all four uses go through a `GCHouse`
reference, so they compile untouched. It sits with the other BAG-derived attributes that were already
generic (`p_purposeBAG`, `p_roofSurfaceArea_m2`, `p_floorSurfaceArea_m2`, `p_annotation`) and next to
`p_energyLabel`, which is *derived from it* — the output being generic while its input was subtype-specific
was backwards. Keeps its `p_` prefix: D15 is a "stop adding them" rule, not a rename campaign.

**Verified value-neutral bit-exactly.** `BusinessparkAnchorTest` passes. `WoonwijkAnchorTest` and
`RngResetOrderIndependenceTest` fail on the woonwijk consumed anchor — the pre-existing failure §18 records.
Stashing the move and re-running gives **`16996.355320683888` either way**, the same bits, so the move
changes nothing.

### The CUSTOM exception closed — and `<ds>.buildings.geojson` is deleted

CUSTOM colours buildings by construction era and is `demoData.ts`'s single badged row. It read `bj` from
the geojson, and was the last thing keeping that file alive. Moving `p_buildYear` up was necessary but not
sufficient: only `HouseBuilder` wrote it, so routing CUSTOM through the connection would have blanked the
business park, where the geojson painted all 162.

**So the company builders write it too** — which the move is precisely what made possible. Both follow the
rule their neighbours already use: oldest wins, written out at each site rather than as a shared helper (see
below):

- `ZormCompanyBuilder` — in the per-pand accumulation loop, next to the two labels. The year was already
  being read there (`pand_data_vallum.getBouwjaar()`); it just had nowhere on the connection to go.
- `GenericCompanyBuilder` — outside the new-GC block, beside the floor-area accumulator, because several
  building rows can share one connection through the `findFirst` dedupe.

`0` is "unset" (`p_buildYear` is a primitive with no null), so it only ever loses to a real year.
`RapidRunSerializer` emits `null` rather than `0`, so an unset connection stays uncoloured instead of
bucketing into the oldest class.

**Why no helper.** The first version put a `getOldestBuildYear` in `PBLUtil`, beside `getWorstEnergyLabel`
and `getWorstInsulationLabel`. That was wrong on the user's reading, and the reading is right: those two are
in `PBLUtil` because they are *gnarly* (the energy-label one is a ~40-line switch), not because they are
shared — each has exactly one call site. And `PBLUtil` is named for the PBL lookup tables, which this has
nothing to do with. **`PBLUtil` already has seven such squatters** — `getWorstEnergyLabel`,
`getWorstInsulationLabel`, `getEnergyLabelOption`, `getInsulationLabelOption`,
`convertInsulationToEnergyLabel`, `convertEnergyToInsulationLabel` and `getTNOFloorSurfaceCode` (not even
PBL by name) — in a 204-line file. Adding an eighth to a misfiled utility is not the way to pay that down, so
the rule is written out at both call sites instead and `PBLUtil` is untouched by this work.

**Worth doing separately:** lift those seven into a properly named home. Mechanical (all static, no state),
but it touches `getWorstEnergyLabel`, which combines labels on every survey pand — not a change to make
without a test run.

**One trap worth recording.** The put in `gcAttributes` was not enough on its own: `/results` is decoded
into `ResultsGridConnectionDto`, so a key the DTO does not declare is silently dropped. The map had
`buildYear`, the compiled jar had it, the wire did not. `buildYear: Int?` was added there and on
`ScopeResponse`, which mirrors the same attribute block.

#### Measured against what CUSTOM used to paint

| | businesspark | woonwijk |
|---|---|---|
| `buildYear` on connections | **220 / 225** (was 0) | 711 / 719 |
| drawn panden CUSTOM can colour | **162 / 162** | **658 / 658** |
| uncoloured | 0 | 0 |
| **same era as the old geojson** | **161** | **649** |
| **different era** | **0** | **0** |
| painted now but not before | 1 | 9 |

Not one building changes class. The extra ten are exactly the panden the geojson named differently from the
engine — the `…39313` pair and woonwijk's `school` / `1`…`8` — which fell out of the layer before and are
now in it. The overlay is strictly better and nothing regressed.

**The badge stays and `DECLARED_ROWS` stays 1.** The register's own reason is that the *choice* of field is
ours, not the project's, and its `swapPath` retires the row when a project supplies its own CUSTOM layer.
Neither of those changed when the source moved from a file to the engine; only the `source` text did.

**A rule that is unobservable here, recorded so it is not rediscovered.** The builders combine several
panden into the *oldest* year per connection, while the pand-level loop in `App.svelte` takes the *worst*
(highest) ordinal across a pand's connections, which for an era means the *newest*. They point opposite
ways. Measured: **0 panden on either project have connections in different eras**, so it cannot be seen
today. It would take a pand whose connections carry genuinely different years.

**Verified value-neutral bit-exactly**, again: `BusinessparkAnchorTest` passes — and businesspark is exactly
where the new writes land — while the two pre-existing woonwijk failures report `16996.355320683888`, the
same bits as before any of this.

### Files deleted

`demo/frontend/{public,dist}/data/{businesspark,woonwijk}.buildings.geojson` — 1.2 MB, four files, two of
them tracked. `tools/fetch-3dbag.mjs` took one of them as its optional id-list argument; it already accepts
a plain newline-separated list, and its comment now carries the one-liner that produces the same set from
`/geo`. **Not done, and worth a thought:** nothing regenerates that list automatically, so the next 3DBAG
ingest needs the engine running or a committed id list.

### How it was verified

The Browser pane still cannot run the map (§18). The two builders were lifted out of `MapView.svelte`
**by text extraction, so the code under test is the code that ships**, and driven in Node against the
saved `/geo` payloads. Per dataset: feature count, ring closure, ring length, non-finite coordinates,
coordinates outside the Netherlands (which is what a lat/lon flip looks like), distinct pandids, features
carrying at least one connection id, `ovl` absent while no overlay is active, and with an overlay on, that
the right features are painted and all five hatch patterns appear. 26 checks, all passing.

A second harness does the same for the heights: `roofs.js`'s real `buildGeometry()` (three.js stubbed) over
the saved `/buildings-3d` payloads, feeding its `heights` into the real `buildingsFC()`. Per dataset: how
many panden get a height, that all are finite and within 2–120 m, that the count of features carrying `h`
equals it, and that no roofs mounted means no `h` at all. 14 checks, all passing, plus the comparison
against the old geojson `h` tabulated above.

`npm run build` passes. `svelte-check` reports the same 2 pre-existing errors in
`components/output/CompanyPanel.svelte` (a missing `oncommit` on `Slider`) that the branch already had —
that file is untouched here.

On the backend, `compileJava` + `compileTestJava` are clean and the full `test` task shows only the two
pre-existing woonwijk-anchor failures, re-run without the change to confirm the bits are identical.
