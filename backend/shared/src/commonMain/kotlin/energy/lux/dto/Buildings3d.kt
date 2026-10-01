package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * Response body of [energy.lux.endpoints.Buildings3dEndpoint] (`GET /buildings-3d`).
 *
 * A SIBLING OF `/geo`, NOT PART OF IT. 3D shells run to megabytes on a large model while the 3D view is
 * off by default — so this is fetched when someone actually switches to it, and a dataset switch does not
 * pay for geometry nobody is looking at.
 */
@JsExport
@Serializable
data class Buildings3dResponse(
    /**
     * Scene origin for the renderer, as `anchorLat` / `anchorLon`.
     *
     * WHY THE PAYLOAD CARRIES ONE. Vertex buffers on a GPU are 32-bit floats — about seven significant
     * digits — and a latitude like `51.7691159275` needs twelve. Fed raw, the numbers land on a grid
     * roughly 0.8 m apart at this latitude and buildings visibly shimmer; measured from a nearby origin
     * they land sub-millimetre. The anchor is therefore a RENDERING device, not a data one: the geometry
     * below is absolute lat/lon and stands on its own, and this only says "measure from here".
     *
     * It is the first loaded `REGION` neighbourhood, which makes it MODEL-WIDE rather than derived from
     * whichever buildings this response happens to carry — so it stays put if this route is ever paged,
     * and any other route needing a scene origin can quote the same value.
     */
    val anchorLat: Double,
    val anchorLon: Double,
    val buildings: List<Building3d>,
) {
    /** JS interop */
    val buildingsArray get() = buildings.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
data class Building3d(
    /** `GIS_Building.p_id` — the BAG pand id, the same key `GeoBuilding.id` uses. */
    val id: String?,
    val surfaces: List<Surface3d> = emptyList(),
) {
    /** JS interop */
    val surfacesArray get() = surfaces.toTypedArray()
}

/**
 * One flat face of a building: its outline, plus any holes in it.
 *
 * A NAMED TYPE RATHER THAN A FOURTH LIST LEVEL. Holes need a ring level above points, which would make
 * this `List<List<List<List<Double>>>>` — four deep, and nobody reads that correctly at a glance. This
 * deliberately breaks the shape symmetry with [GeoConnection.polygons] that the 2D fields keep.
 *
 * NOT A CLOSED SHELL. Surfaces are what the source provides; no adjacency or watertightness is claimed,
 * and no volume may be computed from a building's surfaces.
 */
@JsExport
@Serializable
data class Surface3d(
    /** The outline, as a ring of `[lat, lon, height_m]`. Lat-first; the WKT it is parsed from is lon-first. */
    val outer: List<List<Double>>,
    /**
     * Openings in this surface — rooftop plant, light wells, courtyards.
     *
     * Usually empty, and never decorative: a roof measured without its holes is overstated, by 3.6 % on
     * the first building checked, and roof area is what the PV calculation reads.
     */
    val holes: List<List<List<Double>>> = emptyList(),
) {
    /** JS interop */
    val pointsArray get() = outer.map { it.toTypedArray() }.toTypedArray()

    /** JS interop */
    val ringsArray get() = holes.map { ring -> ring.map { it.toTypedArray() }.toTypedArray() }.toTypedArray()
}
