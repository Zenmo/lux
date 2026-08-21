package energy.lux.service

import energy.lux.dto.*
import energy.lux.engine.EnergyModel
import energy.lux.engine.GridNode
import energy.lux.engine.gis.GIS_Building
import energy.lux.engine.gis.GIS_Object
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_GISObjectType
import energy.lux.engine.utils.GISUtil
import energy.lux.loader.GISBuilder
import energy.lux.mapper.ResultsMapper
import energy.lux.uiservices.catalog.CompanyCatalog
import energy.lux.uiservices.catalog.SliderCatalog


/**
 * Service layer of the API.
 *
 * All calls of the API for a specific [EnergyModel] should go through this class
 * or a subclass of [SimulationSession].
 */
open class SimulationSession(
    @JvmField var em: EnergyModel,
    @JvmField var catalog: SliderCatalog,
    @JvmField val dataset: String,
    @JvmField val residential: Boolean,
    @JvmField val label: String,
) {
    @JvmField var scenario: String = "Huidige situatie"
    @JvmField val appliedValues = LinkedHashMap<String, Double>()
    @JvmField val companyBaselines = LinkedHashMap<String, CompanyCatalog.Baseline>()
    @JvmField val capacitySharingContracts = ArrayList<MutableMap<String, Any?>>()

    private val resultsMapper = ResultsMapper()

    fun scenarioLabel(): String = "$label - $scenario (elektriciteit)"

    open fun getSimulationResult(): RapidRunResult = DefaultRapidRunResult(
        totalEnergyConsumed_MWh = em.v_totalEnergyConsumed_MWh,
        totalEnergyProduced_MWh = em.v_totalEnergyProduced_MWh,
    )

    /** See [energy.lux.endpoints.ResultsEndpoint]. */
    open fun getResults(): ResultsResponse = synchronized(this) {
        resultsMapper.toResults(em, scenarioLabel(), scenario, appliedValues)
    }

    /** See [energy.lux.endpoints.ScopeEndpoint]. */
    open fun getScope(type: ScopeType, id: String): ScopeResponse = synchronized(this) {
        when (type) {
            ScopeType.gc -> resultsMapper.toGcScope(em, id)
            ScopeType.node -> resultsMapper.toNodeScope(em, id)
        }
    }

    /** See [energy.lux.endpoints.CoopGetEndpoint] / [energy.lux.endpoints.CoopPostEndpoint]. */
    open fun getCoop(ids: List<String>): CoopResponse = synchronized(this) {
        if (ids.isEmpty()) {
            throw IllegalArgumentException("missing ids (query ?ids=a,b or POST body {\"ids\":[...]})")
        }
        resultsMapper.toCoop(em, ids)
    }

    /** See [energy.lux.endpoints.GeoEndpoint]. */
    open fun getGeo(): GeoResponse = synchronized(this) {
        geoPayload()
    }

    private fun geoPayload(): GeoResponse {
        val regionOfGc = LinkedHashMap<String, String>()
        val regions = regionObjects(regionOfGc)
        val nodes = ArrayList<GeoGridNode>()
        for (n: GridNode in em.pop_gridNodes) {
            if (n.p_latitude == 0.0 && n.p_longitude == 0.0) continue
            nodes.add(
                GeoGridNode(
                    id = n.p_gridNodeID,
                    type = n.p_nodeType?.toString(),
                    lat = n.p_latitude,
                    lon = n.p_longitude,
                    parentId = n.p_parentNodeID,
                ),
            )
        }
        val conns = ArrayList<GeoConnection>()
        for (gc: GridConnection in em.c_gridConnections) {
            if (gc.p_latitude == 0.0 && gc.p_longitude == 0.0) continue
            conns.add(
                GeoConnection(
                    id = gc.p_gridConnectionID,
                    scope = gc.getScope()?.toString(),
                    lat = gc.p_latitude,
                    lon = gc.p_longitude,
                    parentId = gc.p_parentNodeElectricID,
                    regionId = regionOfGc[gc.p_gridConnectionID],
                ),
            )
        }
        return GeoResponse(
            gridNodes = nodes,
            connections = conns,
            buildings = buildingPolygons(),
            regions = regions,
        )
    }

    private fun regionObjects(regionOfGc: MutableMap<String, String>): List<GeoRegion> {
        val regionGisObjects = em.pop_GIS_Objects.filter { region ->
            region.p_GISObjectType in listOf(
                OL_GISObjectType.REGION,
                OL_GISObjectType.NEIGHBOURHOOD
            )
                    && region.p_id != null
                    && region.p_id != ""
        }

        return regionGisObjects.map { regionGisObject: GIS_Object ->
            with (regionGisObject) {
                val points = regionRing(regionGisObject)
                val gcIds: MutableList<String?> = java.util.ArrayList<String?>()
                if (points != null) {
                    for (gc in em.c_gridConnections) {
                        if (gc.p_latitude == 0.0 && gc.p_longitude == 0.0) continue
                        if (regionOfGc.containsKey(gc.p_gridConnectionID)) continue  // first region wins, stable order

                        if (GISUtil.isPointInPolygon(points, gc.p_latitude, gc.p_longitude)) {
                            gcIds.add(gc.p_gridConnectionID)
                            regionOfGc.put(gc.p_gridConnectionID, regionGisObject.p_id)
                        }
                    }
                }

                GeoRegion(
                    id = p_id,
                    name = p_annotation,
                    type = p_GISObjectType?.toString(),
                    lat = p_latitude,
                    lon = p_longitude,
                    polygon = points?.toList()?.chunked(2),
                    membership = "point-in-polygon",
                    gridConnectionIds = gcIds.filterNotNull(),
                    connectionCount = gcIds.size,
                )
            }
        }
    }

    private fun regionRing(region: GIS_Object): DoubleArray? {
        if (region.p_GISRegion_coords == null || region.p_GISRegion_coords.isBlank()) {
            return null
        }
        try {
            return GISBuilder.f_createGISObjectTokens(region.p_GISRegion_coords, region.p_GISObjectType)
        } catch (e: java.lang.RuntimeException) {
            return null // malformed WKT: honest null for this one region
        }
    }

    private fun buildingPolygons(): List<GeoBuilding> {
        val out = ArrayList<GeoBuilding>()
        for (b: GIS_Building in em.pop_GIS_Buildings) {
            var ring: List<List<Double>>? = null
            val coords = b.p_GISRegion_coords
            if (!coords.isNullOrBlank()) {
                try {
                    val pts = GISBuilder.f_createGISObjectTokens(coords, b.p_GISObjectType)
                    val pairs = ArrayList<List<Double>>(pts.size / 2)
                    var i = 0
                    while (i + 1 < pts.size) {
                        pairs.add(listOf(pts[i], pts[i + 1]))
                        i += 2
                    }
                    ring = pairs
                } catch (_: RuntimeException) {
                    ring = null
                }
            }
            val gcIds = ArrayList<String>()
            for (gc in b.c_containedGridConnections) {
                gcIds.add(gc.p_gridConnectionID)
            }
            out.add(
                GeoBuilding(
                    id = b.p_id,
                    annotation = b.p_annotation,
                    type = b.p_GISObjectType?.toString(),
                    lat = b.p_latitude,
                    lon = b.p_longitude,
                    roofSurfaceArea_m2 = b.p_roofSurfaceArea_m2,
                    polygon = ring,
                    gridConnectionIds = gcIds,
                ),
            )
        }
        return out
    }
}
