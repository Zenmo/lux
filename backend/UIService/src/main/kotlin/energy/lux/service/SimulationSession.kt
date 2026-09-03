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
import energy.lux.uiservices.customgc.CustomGcService
import energy.lux.uiservices.results.RapidRunSerializer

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

    @JvmField val customGcs = CustomGcService()

    private val resultsMapper = ResultsMapper()

    fun scenarioLabel(): String = "$label - $scenario (elektriciteit)"

    open fun getSimulationResult(): RapidRunResult = DefaultRapidRunResult(
        totalEnergyConsumed_MWh = em.v_totalEnergyConsumed_MWh,
        totalEnergyProduced_MWh = em.v_totalEnergyProduced_MWh,
    )

    /**
     * Everything the results column draws, for ONE SCOPE of this session's model as of the last rapid run.
     *
     * Three of the four scopes are the same eight charts over three different rapid-run objects — the whole
     * area's, one connection's, or a temporary coop's over a building's connections.
     * [RapidRunSerializer.scopeBlocks] is the one place those eight are built, so the scopes cannot drift
     * from each other or from the legacy `GET /results`, which calls it too. The fourth, a grid node, has no
     * rapid-run object at all and answers the two blocks its own metering carries — see [nodeResults].
     *
     * Nothing is recomputed at any scope. `synchronized` on this session is the same guard `CatalogServer`
     * takes around a run, so a read cannot land halfway through one — and it is what makes the coop scope
     * safe, since that one briefly adds an aggregate to the model and removes it again.
     *
     * `scenarioLabel()` decorates for a chart title ("Bedrijventerrein - Custom (elektriciteit)"); the panel
     * compares against the scenario NAME to decide whether to show deltas, so [scenario] is what travels —
     * the same substitution `CatalogServer.resultsPayload` makes.
     *
     * @throws IllegalArgumentException for an unknown connection or node id, or a coop of fewer than two
     *         connections
     */
    open fun getResultsData(request: ResultsScopeRequest = ResultsScopeRequest.Model): ResultsData =
        when (request) {
            is ResultsScopeRequest.Model -> modelResults()
            is ResultsScopeRequest.Connection -> connectionResults(request.id)
            is ResultsScopeRequest.Coop -> coopResults(request.id, request.memberIds)
            is ResultsScopeRequest.Node -> nodeResults(request.id)
        }

    /** The whole area. Built by `toUiMap`, so this payload is the legacy `GET /results` one, typed. */
    private fun modelResults(): ResultsData {
        val payload = synchronized(this) { serializer.toUiMap(em, scenarioLabel()) }
        val scope = ResultsScope(
            kind = ResultsScope.MODEL,
            label = label,
            // The original draws connection and total costs at GRIDCONNECTION scope only.
            notApplicable = arrayOf("connectionCosts", "totalCosts"),
        )
        return ResultsDataMapper.toResultsData(payload, scenario, scope)
    }

    /**
     * One grid connection. The eight scope-agnostic blocks over `gc.getRapidRunData()`, plus the KPI block
     * computed off that same object and the connection/total cost pair the original defines only here.
     *
     * GTO is left out on purpose rather than emitted as zero: it compares the sum of a group's individual
     * peaks against its collective peak, and for a group of one those are the same number by definition.
     */
    private fun connectionResults(gridConnectionId: String): ResultsData {
        val payload = synchronized(this) {
            val gc = em.c_gridConnections.firstOrNull { it.p_gridConnectionID == gridConnectionId }
                ?: throw IllegalArgumentException("unknown gridConnection: $gridConnectionId")
            val r = gc.rapidRunData
                ?: throw IllegalArgumentException("gridConnection has no rapid-run results: $gridConnectionId")
            LinkedHashMap<String, Any?>().apply {
                put("engineVersion", ENGINE_VERSION)
                put("timeParameters", serializer.timeParameters(em))
                put("kpis", serializer.rapidRunKpis(r))
                putAll(serializer.scopeBlocks(em, r))
                // The GRIDCONNECTION-only cost pair, merged onto the energy/capexOpex block scopeBlocks built.
                @Suppress("UNCHECKED_CAST")
                val costs = get("costs") as? MutableMap<String, Any?>
                val gcCosts = serializer.connectionScopeCosts(em, r)
                costs?.put("connection", gcCosts["connection"])
                costs?.put("total", gcCosts["total"])
                put("gelijktijdigheid", serializer.simultaneity(r))
            }
        }
        val scope = ResultsScope(
            kind = ResultsScope.GC,
            id = gridConnectionId,
            label = gridConnectionId,
            memberIds = arrayOf(gridConnectionId),
            notApplicable = arrayOf("gto", "gridConnections"),
        )
        return ResultsDataMapper.toResultsData(payload, scenario, scope)
    }

    /**
     * A building total — the same aggregate `POST /coop` already served, now carrying the whole chart set.
     *
     * The coop is built, read and removed inside one `synchronized` block, exactly as
     * [RapidRunSerializer.coopDetailMap] does: nothing is recomputed, the aggregate only sums accumulators
     * its members already have, and the model is left byte-identical to how it was found. GTO is the point of
     * this scope, so unlike a single connection it is emitted.
     */
    private fun coopResults(buildingId: String?, memberIds: List<String>): ResultsData {
        val payload = synchronized(this) {
            val byId = em.c_gridConnections.associateBy { it.p_gridConnectionID }
            val members = memberIds.distinct().map {
                byId[it] ?: throw IllegalArgumentException("unknown gridConnection: $it")
            }
            require(members.size >= 2) {
                "energy coop needs at least 2 grid connections, got ${members.size}"
            }
            val coop = em.f_addEnergyCoop(ArrayList(members), em.p_timeParameters)
            try {
                val r = coop.v_rapidRunData
                LinkedHashMap<String, Any?>().apply {
                    put("engineVersion", ENGINE_VERSION)
                    put("timeParameters", serializer.timeParameters(em))
                    put("kpis", serializer.rapidRunKpis(r))
                    putAll(serializer.scopeBlocks(em, r))
                    // The COOP's own GTO, not the model's: the model one sums every connection in the area,
                    // which for a three-connection building would report the whole area as "the sum of the
                    // individual peaks" and make the saving look enormous. Measured on Bedrijventerrein
                    // before this was fixed: 4 796.9 kW reported where the members total 11.7 kW.
                    put("gto", serializer.coopGto(coop, r, em.p_timeParameters).apply {
                        put("scope", "COOP")
                        put("memberCount", members.size)
                    })
                    put("gelijktijdigheid", serializer.simultaneity(r))
                    // Each member's OWN week slices, so the results column can split the profile charts per
                    // connection. Read INSIDE the same synchronized block and from the same accumulators the
                    // coop's own slices come from, so the parts and the whole are one run's numbers; read in
                    // `memberIds` order so slot i is the same connection on every redraw (the palette is
                    // assigned by position, and a colour that moves when the selection changes is a lie).
                    put("members", serializer.memberSlices(members))
                }
            } finally {
                // Leave no trace, the same two steps `RapidRunSerializer.coopDetailMap` takes: remove the coop
                // from the population (which also reverses `gc.c_parentCoops`) AND from `c_actors`, which
                // `onCreate` fills and nothing ever reads — so this affects no result, it only stops repeated
                // building-total reads from piling up on a long-running server.
                em.f_removeEnergyCoop(coop, em.p_timeParameters, em.p_timeVariables)
                em.c_actors.remove(coop)
            }
        }
        val scope = ResultsScope(
            kind = ResultsScope.COOP,
            id = buildingId,
            label = buildingId ?: "",
            memberIds = memberIds.distinct().toTypedArray(),
            notApplicable = arrayOf("connectionCosts", "totalCosts", "gridConnections"),
        )
        return ResultsDataMapper.toResultsData(payload, scenario, scope)
    }

    /**
     * One transformer/station, and the scope that is not like the other three: a [GridNode] has no
     * `J_RapidRunData`, so [RapidRunSerializer.scopeBlocks] cannot be called for it at all. Its rapid-run
     * results are its own fields, and of the eight blocks only two have a node equivalent — see
     * [RapidRunSerializer.nodeScopeBlocks], which builds exactly those two.
     *
     * The other ten are named in [ResultsScope.notApplicable] rather than emitted as zeros, so the column
     * strikes those charts through instead of drawing a picture of nothing. Two of the ten are named for the
     * frontend's benefit and not for a chart of their own: without `summerWeek` and `assetFlows` there is no
     * production/consumption split behind this metering point, which is what reduces the profile chart to its
     * net import/export reading.
     *
     * Nothing is recomputed and nothing in the model moves — unlike the coop scope this reads fields in
     * place, and [RapidRunSerializer.nodeScopeBlocks] copies before sorting.
     */
    private fun nodeResults(nodeId: String): ResultsData {
        val (payload, node) = synchronized(this) {
            val node = em.pop_gridNodes.firstOrNull { it.p_gridNodeID == nodeId }
                ?: throw IllegalArgumentException("unknown gridNode: $nodeId")
            val payload = LinkedHashMap<String, Any?>().apply {
                put("engineVersion", ENGINE_VERSION)
                put("timeParameters", serializer.timeParameters(em))
                putAll(serializer.nodeScopeBlocks(node, em.p_timeParameters))
            }
            payload to node
        }
        val scope = ResultsScope(
            kind = ResultsScope.NODE,
            id = nodeId,
            label = nodeId,
            nodeType = node.p_nodeType?.toString(),
            carrier = node.p_energyCarrier?.toString(),
            notApplicable = arrayOf(
                "summerWeek", "winterWeek", "sankey", "assetFlows", "batteries", "co2", "costs",
                "gto", "gelijktijdigheid", "gridConnections", "connectionCosts", "totalCosts",
            ),
        )
        return ResultsDataMapper.toResultsData(payload, scenario, scope)
    }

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

    open fun getCustomGcs(id: String? = null): CustomGcResponse = synchronized(this) {
        customGcResponse(id)
    }

    open fun mutateCustomGcs(request: CustomGcRequest): CustomGcResponse = synchronized(this) {
        var touchedId: String? = null
        var applied: List<String> = emptyList()
        when (request.action) {
            "add" -> touchedId = addCustomGc(request)
            "remove" -> {
                val id = request.id ?: throw IllegalArgumentException("remove needs an id")
                if (!customGcs.remove(em, id)) {
                    throw IllegalArgumentException("not a custom energy asset: $id")
                }
            }
            "removeAll" -> customGcs.removeAll(em)
            "apply" -> {
                val id = request.id ?: throw IllegalArgumentException("apply needs an id")
                if (customGcs.kindOf(id) == null) {
                    throw IllegalArgumentException("not a custom energy asset: $id")
                }
                applied = customGcs.apply(em, id, request.values)
                touchedId = id
            }
            else -> throw IllegalArgumentException(
                "unknown action: ${request.action} (use add|remove|removeAll|apply)"
            )
        }
        scenario = "Custom"
        customGcResponse(touchedId).copy(applied = applied)
    }

    private fun addCustomGc(request: CustomGcRequest): String {
        val gridNodeId = request.gridNodeId
            ?: throw IllegalArgumentException("add needs a gridNodeId — the transformer to connect to")
        val gc = when (request.kind) {
            "SOLARFARM" -> {
                val ring = request.polygon
                    .filter { it.size >= 2 }
                    .flatMap { listOf(it[0], it[1]) }
                    .toDoubleArray()
                customGcs.addSolarfarm(em, ring, gridNodeId)
            }
            "WINDFARM" -> customGcs.addWindfarm(em, requireLat(request), requireLon(request), gridNodeId)
            "BATTERY" -> customGcs.addBattery(em, requireLat(request), requireLon(request), gridNodeId)
            else -> throw IllegalArgumentException(
                "unknown kind: ${request.kind} (use SOLARFARM|WINDFARM|BATTERY)"
            )
        }
        return gc.p_gridConnectionID
    }

    private fun requireLat(request: CustomGcRequest): Double =
        request.lat ?: throw IllegalArgumentException("adding a ${request.kind} needs lat/lon")

    private fun requireLon(request: CustomGcRequest): Double =
        request.lon ?: throw IllegalArgumentException("adding a ${request.kind} needs lat/lon")

    private fun customGcResponse(id: String?): CustomGcResponse {
        val settings = id?.let {
            customGcs.settings(em, it) ?: throw IllegalArgumentException("not a custom energy asset: $it")
        }
        return CustomGcResponse(
            scenario = scenario,
            assets = customGcs.list().map { entry ->
                CustomGcEntry(
                    id = entry.stringOrNull("id") ?: "",
                    kind = entry.stringOrNull("kind") ?: "",
                    name = entry.stringOrNull("name") ?: "",
                )
            },
            settings = settings?.let(::customGcSettings),
        )
    }

    private fun customGcSettings(raw: Map<*, *>): CustomGcSettings = CustomGcSettings(
        id = raw.stringOrNull("id") ?: "",
        kind = raw.stringOrNull("kind") ?: "",
        name = raw.stringOrNull("name") ?: "",
        gridNodeId = raw.stringOrNull("gridNodeId"),
        readouts = (raw["readouts"] as? Map<*, *>).orEmpty()
            .mapNotNull { (k, v) -> (k as? String)?.let { key -> (v as? Number)?.let { key to it.toDouble() } } }
            .toMap(),
        controls = (raw["controls"] as? List<*>).orEmpty()
            .filterIsInstance<Map<*, *>>()
            .map { control ->
                CustomGcControl(
                    id = control.stringOrNull("id") ?: "",
                    label = control.stringOrNull("label") ?: "",
                    kind = control.stringOrNull("kind") ?: "SLIDER",
                    unit = control.stringOrNull("unit") ?: "",
                    min = control.doubleOrZero("min"),
                    max = control.doubleOrZero("max"),
                    step = control.doubleOrZero("step"),
                    value = control.doubleOrZero("value"),
                    options = (control["options"] as? List<*>).orEmpty().filterIsInstance<String>(),
                )
            },
    )

    private fun Map<*, *>?.stringOrNull(key: String): String? = this?.get(key) as? String

    private fun Map<*, *>?.doubleOrZero(key: String): Double = (this?.get(key) as? Number)?.toDouble() ?: 0.0

    /** See [energy.lux.endpoints.GeoEndpoint]. */
    open fun getGeo(): GeoResponse = synchronized(this) {
        geoPayload()
    }

    /** See [energy.lux.endpoints.Buildings3dEndpoint]. */
    open fun getBuildings3d(): Buildings3dResponse = synchronized(this) {
        buildings3dPayload()
    }

    private fun buildings3dPayload(): Buildings3dResponse {
        val out = ArrayList<Building3d>()
        // ONE ENTRY PER PAND, first wins. `pop_GIS_Buildings` can hold the same pand twice — a pand with
        // addresses on both sides of the project's company/remaining split gets a GIS_Building from each
        // branch, and both carry the same p_id and the same shell. Measured on businesspark: 151 entries
        // for 149 distinct panden. Serving both would draw the same geometry twice, which costs triangles
        // and makes the two copies z-fight.
        val served = HashSet<String>()
        for (b: GIS_Building in em.pop_GIS_Buildings) {
            val id = b.p_id ?: continue
            if (!isDrawn(b)) continue
            if (!served.add(id)) continue
            val surfaces = surfaces3d(b.GISRegion_coords_3D)
            if (surfaces.isEmpty()) {
                served.remove(id)   // no geometry on this copy; a later one may still carry it
                continue
            }
            out.add(Building3d(id = id, surfaces = surfaces))
        }
        val anchor = sceneAnchor()
        return Buildings3dResponse(
            anchorLat = anchor[0],
            anchorLon = anchor[1],
            buildings = out,
        )
    }

    /**
     * Is this building on the map at all?
     *
     * A building is drawn only while at least one of its grid connections is ACTIVE. A connection can be
     * switched off and on again by a scenario — `f_setActive` moves it between [EnergyModel.c_gridConnections]
     * and `c_pausedGridConnections` and flips `v_isActive` in the same step — so a building tied only to
     * paused connections must disappear, and reappear when one of them comes back. A building with no
     * connections at all (a `REMAINING_BUILDING`) is never drawn.
     *
     * THIS MAKES THE RESPONSE MUTABLE. Its geometry is written once at load and never touched, but WHICH
     * buildings it carries follows model state, so anything caching this payload has to invalidate when a
     * connection pauses or resumes. `v_isActive` is read rather than collection membership because the two
     * are kept in lockstep and this is the field `/geo` already reports.
     */
    private fun isDrawn(b: GIS_Building): Boolean =
        b.c_containedGridConnections.any { it.v_isActive }

    /**
     * `MULTIPOLYGON Z` WKT to surfaces of `[lat, lon, height]` triples, holes included. Parsing happens
     * HERE rather than in the browser so there is one WKT parser in the system, in Kotlin, and no JS twin
     * that has to agree with it forever.
     */
    private fun surfaces3d(wkt: String?): List<Surface3d> {
        if (wkt.isNullOrBlank()) return emptyList()
        return try {
            GISBuilder.f_createGISObject3DTokens(wkt).map { rings ->
                // The parser puts the outline first and any holes after it.
                Surface3d(
                    outer = triples(rings[0]),
                    holes = rings.drop(1).map(::triples),
                )
            }
        } catch (_: RuntimeException) {
            emptyList()   // malformed WKT: honest empty for this one building, same as the 2D path
        }
    }

    /** A flat `[lat, lon, z, lat, lon, z, …]` array to a list of triples. */
    private fun triples(flat: DoubleArray): List<List<Double>> {
        val out = ArrayList<List<Double>>(flat.size / 3)
        var i = 0
        while (i + 2 < flat.size) {
            out.add(listOf(flat[i], flat[i + 1], flat[i + 2]))
            i += 3
        }
        return out
    }

    /**
     * The renderer's scene origin, as `[lat, lon]` — the first loaded `REGION` neighbourhood.
     *
     * Model-wide by construction, so it does not move with whichever buildings a response carries. Falls
     * back to any loaded GIS region, then to the mean of the 3D geometry's own extent, so a project without
     * a REGION row still renders rather than collapsing onto null island.
     */
    private fun sceneAnchor(): DoubleArray {
        val regions = em.pop_GIS_Objects.filter { it.p_latitude != 0.0 || it.p_longitude != 0.0 }
        val region = regions.firstOrNull { it.p_GISObjectType == OL_GISObjectType.REGION }
            ?: regions.firstOrNull { it.p_GISObjectType == OL_GISObjectType.NEIGHBOURHOOD }
        if (region != null) return doubleArrayOf(region.p_latitude, region.p_longitude)

        var lat = 0.0
        var lon = 0.0
        var n = 0
        for (b in em.pop_GIS_Buildings) {
            if (b.GISRegion_coords_3D.isNullOrBlank()) continue
            if (b.p_latitude == 0.0 && b.p_longitude == 0.0) continue
            lat += b.p_latitude
            lon += b.p_longitude
            n++
        }
        return if (n > 0) doubleArrayOf(lat / n, lon / n) else doubleArrayOf(0.0, 0.0)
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
            val shapes = assetShapes(gc)
            conns.add(
                GeoConnection(
                    id = gc.p_gridConnectionID,
                    scope = gc.getScope()?.toString(),
                    lat = gc.p_latitude,
                    lon = gc.p_longitude,
                    parentId = gc.p_parentNodeElectricID,
                    regionId = regionOfGc[gc.p_gridConnectionID],
                    gisType = shapes.firstOrNull()?.p_GISObjectType?.toString(),
                    active = if (shapes.isEmpty()) null else gc.v_isActive,
                    polygons = shapes.mapNotNull { polygonRing(it.p_GISRegion_coords, it.p_GISObjectType) },
                ),
            )
        }
        return GeoResponse(
            gridNodes = nodes,
            connections = conns,
            buildings = buildingPolygons(),
            regions = regions,
            parkingSpaces = parkingSpaces(),
        )
    }

    /**
     * The `OL_GISObjectType.PARKING` GIS objects, with the type the loader read from the project's
     * `ParkingSpaces_<project>.xlsx`.
     *
     * They are NOT in [assetShapes]: a parking space hangs off a shared carport connection (one
     * `GCEnergyProduction` per grid node, `ParkingSpaceBuilder`), so a dozen spaces of three different types
     * can share one `id`. Serving them per connection would collapse exactly the distinction the Parkeertype
     * overlay draws, so they travel as their own list, one entry per space.
     *
     * A space whose WKT will not parse is dropped rather than served without a shape — the map has nothing to
     * paint for it, and a shapeless entry would only inflate the legend counts.
     */
    private fun parkingSpaces(): List<GeoParkingSpace> {
        val out = ArrayList<GeoParkingSpace>()
        for (obj: GIS_Object in em.pop_GIS_Objects) {
            if (obj.p_GISObjectType != OL_GISObjectType.PARKING) continue
            val ring = polygonRing(obj.p_GISRegion_coords, obj.p_GISObjectType) ?: continue
            out.add(
                GeoParkingSpace(
                    id = obj.p_id,
                    type = obj.p_parkingSpaceType?.toString(),
                    annotation = obj.p_annotation,
                    lat = obj.p_latitude,
                    lon = obj.p_longitude,
                    polygon = ring,
                    gridConnectionIds = obj.c_containedGridConnections.map { it.p_gridConnectionID },
                ),
            )
        }
        return out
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
            // SAME RULE AS `/buildings-3d`, so the two routes cannot disagree about which buildings exist.
            // It also settles the REMAINING_BUILDING question on its own: those carry no grid connections
            // at all, so `isDrawn` already excludes them and no type check is needed.
            if (!isDrawn(b)) continue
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

    private fun assetShapes(gc: GridConnection): List<GIS_Object> {
        val out = ArrayList<GIS_Object>()
        for (obj in gc.c_connectedGISObjects) {
            val type = obj.p_GISObjectType ?: continue
            if (type !in ASSET_SHAPES) continue
            if (polygonRing(obj.p_GISRegion_coords, type) != null) out.add(obj)
        }
        return out
    }

    private fun polygonRing(wkt: String?, type: OL_GISObjectType?): List<List<Double>>? {
        if (wkt.isNullOrBlank()) return null
        return try {
            val pts = GISBuilder.f_createGISObjectTokens(wkt, type ?: OL_GISObjectType.BUILDING)
            val ring = ArrayList<List<Double>>(pts.size / 2)
            var i = 0
            while (i + 1 < pts.size) {
                ring.add(listOf(pts[i], pts[i + 1]))
                i += 2
            }
            ring
        } catch (_: RuntimeException) {
            null
        }
    }

    private companion object {
        /** Stateless — it holds only a Jackson mapper, and nothing here uses its Jackson path. */
        val serializer = RapidRunSerializer()

        /** The same literal `toUiMap` writes, so every scope reports the same engine build. */
        const val ENGINE_VERSION = "zero-headless-phase2"

        private val ASSET_SHAPES = setOf(
            OL_GISObjectType.CHARGER,
            OL_GISObjectType.SOLARFARM,
            OL_GISObjectType.WINDFARM,
            OL_GISObjectType.BATTERY,
        )
    }
}

/**
 * Which scope a results read is for. A sealed type rather than a string plus two nullable parameters, so a
 * connection read cannot be built without an id and a coop read cannot be built without its members.
 */
sealed interface ResultsScopeRequest {
    data object Model : ResultsScopeRequest
    data class Connection(val id: String) : ResultsScopeRequest
    data class Coop(val id: String?, val memberIds: List<String>) : ResultsScopeRequest
    data class Node(val id: String) : ResultsScopeRequest
}
