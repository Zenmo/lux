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
) {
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
    /** Rings as `[lat, lon]` pairs — same wire shape as CatalogServer. */
    val polygons: List<List<List<Double>>> = emptyList(),
)

@JsExport
@Serializable
data class GeoBuilding(
    val id: String?,
    val annotation: String?,
    val type: String?,
    val lat: Double,
    val lon: Double,
    val roofSurfaceArea_m2: Double,
    /** Ring as `[lat, lon]` pairs — same wire shape as CatalogServer. */
    val polygon: List<List<Double>>? = null,
    val gridConnectionIds: List<String> = emptyList(),
)

/**
 * One parking space, as the loader built it from `ParkingSpaces_<project>.xlsx`
 * (`energy.lux.loader.gridconnectionbuilders.ParkingSpaceBuilder`).
 *
 * [type] is `OL_ParkingSpaceType` as a string — PUBLIC / PRIVATE / ELECTRIC / DISABLED / KISS_AND_RIDE, or
 * null when the row left the column empty. The frontend maps it to a class and a colour; nothing here
 * decides how it looks, which is exactly what the AnyLogic original got wrong (it stored two Colors and
 * dropped the type).
 */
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
)

@JsExport
@Serializable
data class GeoRegion(
    val id: String,
    val name: String?,
    val type: String?,
    val lat: Double,
    val lon: Double,
    /** Ring as `[lat, lon]` pairs — same wire shape as CatalogServer. */
    val polygon: List<List<Double>>? = null,
    val membership: String,
    val gridConnectionIds: List<String> = emptyList(),
    val connectionCount: Int = 0,
)
