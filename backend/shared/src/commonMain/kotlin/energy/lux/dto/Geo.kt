package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * Response body of [energy.lux.endpoints.GeoEndpoint] (`GET /geo`).
 */
@JsExport
@Serializable
data class GeoResponse(
    val gridNodes: List<GeoGridNode>,
    val connections: List<GeoConnection>,
    val buildings: List<GeoBuilding>,
    val regions: List<GeoRegion>,
    /** `OL_GISObjectType.PARKING` GIS objects — the Parkeertype overlay paints these by their own type. */
    val parkingSpaces: List<GeoParkingSpace> = emptyList(),
    val cables: List<GeoCable> = emptyList(),
) {
    /** JS interop */
    val gridNodesArray get() = gridNodes.toTypedArray()

    /** JS interop */
    val connectionsArray get() = connections.toTypedArray()

    /** JS interop */
    val buildingsArray get() = buildings.toTypedArray()

    /** JS interop */
    val regionsArray get() = regions.toTypedArray()

    /** JS interop */
    val parkingSpacesArray get() = parkingSpaces.toTypedArray()

    /** JS interop */
    val cablesArray get() = cables.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
data class GeoGridNode(
    val id: String?,
    val type: String?,
    val lat: Double,
    val lon: Double,
    val parentId: String?,
    val polygon: List<List<Double>>? = null,
    /** Region model only, from the national capacity map; null for every other project. */
    val capacityMap: GeoCapacityMap? = null,
) {
    /** JS interop */
    val pointsArray get() = polygon?.map { it.toTypedArray() }?.toTypedArray()
}

/**
 * What the national capacity map (capaciteitskaart) says about a grid node: who runs it, its voltage, the area it
 * feeds and the capacity there. Capacities in kW, null where none is published. A TenneT station carries the
 * numbers of its whole congestion area, named in [congestionAreaDelivery] and [congestionAreaFeedIn]. Colour codes
 * are the map's own: -1 no information, 0 transparent, 1 yellow, 2 orange, 3 red.
 */
@JsExport
@Serializable
data class GeoCapacityMap(
    val name: String? = null,
    val operator: String? = null,
    val voltage_kV: Double? = null,
    /** The area the node feeds, as WKT in EPSG:4326 (lon lat), built from the postcode areas linked to it. */
    val serviceAreaWkt: String? = null,
    val forecastYear: Int? = null,
    val capacityDelivery_kW: Double? = null,
    val capacityFeedIn_kW: Double? = null,
    val requiredCapacityDelivery_kW: Double? = null,
    val requiredCapacityFeedIn_kW: Double? = null,
    val queueDelivery_kW: Double? = null,
    val queueFeedIn_kW: Double? = null,
    val congestionAreaDelivery: String? = null,
    val congestionAreaFeedIn: String? = null,
    val colorCodeDelivery: Int? = null,
    val colorCodeFeedIn: Int? = null,
)

@JsExport
@Serializable
data class GeoConnection(
    val id: String?,
    val scope: String?,
    val lat: Double,
    val lon: Double,
    val parentId: String?,
    val regionId: String? = null,
    val gisType: String? = null,
    val active: Boolean? = null,
    /** Rings as `[lat, lon]` pairs. */
    val polygons: List<List<List<Double>>> = emptyList(),
    val name: String? = null,
    val custom: Boolean = false,
) {
    /** JS interop */
    val ringsArray get() = polygons.map { ring -> ring.map { it.toTypedArray() }.toTypedArray() }.toTypedArray()
}

@JsExport
@Serializable
data class GeoBuilding(
    val id: String?,
    val annotation: String?,
    val type: String?,
    val lat: Double,
    val lon: Double,
    val roofSurfaceArea_m2: Double,
    /** Ring as `[lat, lon]` pairs. */
    val polygon: List<List<Double>>? = null,
    val gridConnectionIds: List<String> = emptyList(),
) {
    /** JS interop */
    val pointsArray get() = polygon?.map { it.toTypedArray() }?.toTypedArray()

    /** JS interop */
    val gridConnectionIdsArray get() = gridConnectionIds.toTypedArray()
}

@JsExport
@Serializable
data class GeoParkingSpace(
    val id: String?,
    val type: String?,
    val annotation: String?,
    val lat: Double,
    val lon: Double,
    /** Ring as `[lat, lon]` pairs — same wire shape as the other geo objects. */
    val polygon: List<List<Double>>? = null,
    /** The carport energy-production connection this space feeds into, if the loader made one. */
    val gridConnectionIds: List<String> = emptyList(),
) {
    /** JS interop */
    val pointsArray get() = polygon?.map { it.toTypedArray() }?.toTypedArray()

    /** JS interop */
    val gridConnectionIdsArray get() = gridConnectionIds.toTypedArray()
}

@JsExport
@Serializable
data class GeoRegion(
    val id: String,
    val name: String?,
    val type: String?,
    val lat: Double,
    val lon: Double,
    /** Ring as `[lat, lon]` pairs. */
    val polygon: List<List<Double>>? = null,
    val membership: String,
    val gridConnectionIds: List<String> = emptyList(),
    val connectionCount: Int = 0,
) {
    /** JS interop */
    val pointsArray get() = polygon?.map { it.toTypedArray() }?.toTypedArray()

    /** JS interop */
    val gridConnectionIdsArray get() = gridConnectionIds.toTypedArray()
}

@JsExport
@Serializable
data class GeoCable(
    val id: String?,
    val type: String?,
    val lines: List<List<List<Double>>> = emptyList(),
) {
    /** JS interop */
    val linesArray get() = lines.map { line -> line.map { it.toTypedArray() }.toTypedArray() }.toTypedArray()
}
