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
    val gisObjects: List<GeoGisObject> = emptyList(),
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

    /** JS interop */
    val gisObjectsArray get() = gisObjects.toTypedArray()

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
    /**
     * May the figures of this station be shown? Not when it feeds fewer than ten switched-on connections and
     * one of them belongs to a company whose data is hidden from the user, as some are in a public version.
     * The screen then never selects it on its own.
     */
    val dataAccessible: Boolean = true,
) {
    /** JS interop */
    val pointsArray get() = polygon?.map { it.toTypedArray() }?.toTypedArray()
}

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
    val name: String? = null,
    val custom: Boolean = false,
    /** May the figures of this connection be shown? Not when its owner's data is hidden from the user. */
    val dataAccessible: Boolean = true,
)

@JsExport
@Serializable
data class GeoGisObject(
    val id: String?,
    val type: String?,
    val annotation: String?,
    val lat: Double,
    val lon: Double,
    val polygon: List<List<Double>>? = null,
    val gridConnectionIds: List<String> = emptyList(),
    /** May the figures of this object's connections be shown? The same rule as [GeoGridNode.dataAccessible]. */
    val dataAccessible: Boolean = true,
) {
    /** JS interop */
    val pointsArray get() = polygon?.map { it.toTypedArray() }?.toTypedArray()

    /** JS interop */
    val gridConnectionIdsArray get() = gridConnectionIds.toTypedArray()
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
    /** May the figures of this building be shown? The same rule as [GeoGridNode.dataAccessible]. */
    val dataAccessible: Boolean = true,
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
