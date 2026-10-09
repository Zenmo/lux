package energy.lux.server

import energy.lux.dto.CapacitySharingContract
import energy.lux.dto.CapacitySharingControl
import energy.lux.dto.CapacitySharingMutation
import energy.lux.dto.CapacitySharingRequest
import energy.lux.dto.CapacitySharingState
import energy.lux.dto.GeoResponse
import energy.lux.dto.ResultsData
import energy.lux.dto.ResultsKpis
import energy.lux.dto.ResultsResponse
import energy.lux.dto.ResultsScope
import energy.lux.dto.ValuesAppliedResponse
import energy.lux.dto.ValuesRequest
import energy.lux.dto.dtoJson
import energy.lux.engine.EnergyModel
import energy.lux.engine.optionlists.OL_GISObjectType
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalogFactory
import energy.lux.service.FixtureSession
import energy.lux.service.SessionRegistry
import energy.lux.service.SimulationSession
import energy.lux.service.ValuesResult
import energy.lux.service.testSession
import energy.lux.service.testSessionService
import org.http4k.core.Method.GET
import org.http4k.core.Method.OPTIONS
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.NOT_FOUND
import org.http4k.core.Status.Companion.OK
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ApiServerTest {

    @Test
    fun getSimulationResultReturnsJson() {
        val energyModel = EnergyModel()
        energyModel.v_totalEnergyConsumed_MWh = 10.0
        energyModel.v_totalEnergyProduced_MWh = 4.0
        val handler = createHandler(testSessionService(energyModel))

        val response = handler(Request(GET, "/simulation-result?dataset=businesspark"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("totalEnergyConsumed_MWh"))
        assertTrue(response.bodyString().contains("totalEnergyProduced_MWh"))
    }

    @Test
    fun getDatasetsReturnsJson() {
        val settings = ProjectSettings.builder().project_name("businesspark").build()
        val sessions = SessionRegistry(
            datasets = listOf(
                SessionRegistry.DatasetSpec(settings, { error("unused") }, InputCatalogFactory.builder().project(settings).build()),
            ),
            initialSessions = mapOf("businesspark" to testSession(EnergyModel())),
        )
        val handler = createHandler(sessions)

        val response = handler(Request(GET, "/datasets"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("businesspark"))
    }

    @Test
    fun getResultsDataReturnsTheWholeShape() {
        val results = ResultsData(
            scenarioUUID = null,
            kpis = ResultsKpis(totalElectricityConsumed_MWh = 1234.5),
            yearBalance_kW = arrayOf(10.0, -5.0),
        )
        val handler = createHandler(sessionsWith(FixtureSession(results)))

        val response = handler(Request(GET, "/results-data?dataset=businesspark"))

        assertEquals(OK, response.status)
        val body = response.bodyString()
        assertTrue(body.contains("\"scenarioUUID\":null"), body)
        assertTrue(body.contains("\"totalElectricityConsumed_MWh\":1234.5"), body)
        assertTrue(body.contains("\"yearBalance_kW\":[10.0,-5.0]"), body)
        // encodeDefaults: an absent block is on the wire as an explicit null, not a missing key.
        assertTrue(body.contains("\"co2\":null"), body)
    }

    @Test
    fun theSameRouteAnswersTheConnectionScope() {
        val gc = ResultsData(
            scope = ResultsScope.ConnectionScope(id = "GC-1", name = "Demo bedrijf D"),
            kpis = ResultsKpis(totalElectricityConsumed_MWh = 7.5),
        )
        val handler = createHandler(sessionsWith(FixtureSession(ResultsData(), mapOf("gc:GC-1" to gc))))

        val response = handler(Request(GET, "/results-data?dataset=businesspark&scope=gc&id=GC-1"))

        assertEquals(OK, response.status)
        val body = response.bodyString()
        // The whole scope block: `notApplicable` follows from the kind, so it is not on the wire.
        assertTrue(body.contains("\"scope\":{\"kind\":\"gc\",\"id\":\"GC-1\",\"name\":\"Demo bedrijf D\"}"), body)
        assertTrue(body.contains("\"totalElectricityConsumed_MWh\":7.5"), body)
    }

    @Test
    fun theSameRouteAnswersTheBuildingTotalScope() {
        val coop = ResultsData(
            scope = ResultsScope.CoopScope(id = "PAND-9", memberIds = arrayOf("A", "B")),
        )
        val handler = createHandler(sessionsWith(FixtureSession(ResultsData(), mapOf("coop:A,B" to coop))))

        val response = handler(Request(GET, "/results-data?dataset=businesspark&scope=coop&id=PAND-9&ids=A,B"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("\"kind\":\"coop\""), response.bodyString())
    }

    /**
     * The same route, for a selection the session is HOLDING — an energy hub or a committed map filter,
     * named by its coop id instead of by its membership.
     *
     * Same `scope=coop`, because the answer is identical; what differs is who owns the coop's lifetime. The
     * results column re-reads after every recompute, so sending one short id rather than a few hundred
     * connection ids is the whole reason a committed selection gets a coop that stands.
     */
    @Test
    fun theSameRouteAnswersAHeldSelectionByItsCoopId() {
        val held = ResultsData(
            scope = ResultsScope.CoopScope(id = "coop-1", memberIds = arrayOf("A", "B")),
        )
        val handler = createHandler(sessionsWith(FixtureSession(ResultsData(), mapOf("coop:coop-1" to held))))

        val response = handler(Request(GET, "/results-data?dataset=businesspark&scope=coop&coop=coop-1"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("\"kind\":\"coop\""), response.bodyString())
        // `coop` wins over `ids`: naming a held selection is the more specific of the two.
        val both = handler(Request(GET, "/results-data?dataset=businesspark&scope=coop&coop=coop-1&ids=X,Y"))
        assertEquals(OK, both.status)
    }

    /**
     * Committing a selection is a write, so an id the model does not carry is refused before anything is
     * held — and a bare model carries none.
     */
    @Test
    fun aFilterCoopOverUnknownConnectionsIsRejected() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(
            Request(POST, "/filter-coop?dataset=businesspark")
                .body("""{"action":"configure","ids":["A","B"]}""")
        )

        assertEquals(BAD_REQUEST, response.status)
        assertTrue(response.bodyString().contains("unknown gridConnection"), response.bodyString())
    }

    /** Clearing is quiet whether or not a selection stood, so the interface can send it unconditionally. */
    @Test
    fun clearingAFilterCoopThatIsNotThereIsFine() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(
            Request(POST, "/filter-coop?dataset=businesspark").body("""{"action":"clear"}""")
        )

        assertEquals(OK, response.status)
    }

    /**
     * The node scope, and the two fields only it puts on the wire: the node's type and its carrier. The
     * results column locks its carrier cell to the second, so it has to survive the round trip.
     */
    @Test
    fun theSameRouteAnswersTheGridNodeScope() {
        val node = ResultsData(
            scope = ResultsScope.NodeScope(id = "SF-TR1", nodeType = "MVLV", carrier = "ELECTRICITY"),
            yearBalance_kW = arrayOf(12.0, -3.0),
        )
        val handler = createHandler(sessionsWith(FixtureSession(ResultsData(), mapOf("node:SF-TR1" to node))))

        val response = handler(Request(GET, "/results-data?dataset=businesspark&scope=node&id=SF-TR1"))

        assertEquals(OK, response.status)
        val body = response.bodyString()
        assertTrue(body.contains("\"kind\":\"node\""), body)
        assertTrue(body.contains("\"nodeType\":\"MVLV\""), body)
        assertTrue(body.contains("\"carrier\":\"ELECTRICITY\""), body)
        assertTrue(body.contains("\"yearBalance_kW\":[12.0,-3.0]"), body)
    }

    @Test
    fun anAbsentScopeIsTheArea() {
        val handler = createHandler(sessionsWith(FixtureSession(ResultsData(scenarioUUID = null))))

        val response = handler(Request(GET, "/results-data?dataset=businesspark"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("\"kind\":\"model\""), response.bodyString())
    }

    @Test
    fun aMalformedScopeIsRejectedBeforeTheEngineIsTouched() {
        val handler = createHandler(sessionsWith(FixtureSession(ResultsData())))

        // scope=gc and scope=node without an id, a coop of one, and a scope nobody serves
        assertEquals(BAD_REQUEST, handler(Request(GET, "/results-data?scope=gc")).status)
        assertEquals(BAD_REQUEST, handler(Request(GET, "/results-data?scope=coop&ids=A")).status)
        assertEquals(BAD_REQUEST, handler(Request(GET, "/results-data?scope=coop")).status)
        assertEquals(BAD_REQUEST, handler(Request(GET, "/results-data?scope=node")).status)
        assertEquals(BAD_REQUEST, handler(Request(GET, "/results-data?scope=feeder&id=T1")).status)
    }

    @Test
    fun anUnknownConnectionIsNotFound() {
        val handler = createHandler(sessionsWith(FixtureSession(ResultsData())))

        val response = handler(Request(GET, "/results-data?dataset=businesspark&scope=gc&id=nope"))

        assertEquals(NOT_FOUND, response.status)
    }

    @Test
    fun anUnknownGridNodeIsNotFound() {
        val handler = createHandler(sessionsWith(FixtureSession(ResultsData())))

        val response = handler(Request(GET, "/results-data?dataset=businesspark&scope=node&id=nope"))

        assertEquals(NOT_FOUND, response.status)
    }

    /**
     * The browser cannot read a route this server answers itself without this header, and for a long time it
     * was not actually sent — the filter used `ResponseFilters.Tap`, which drops the response its block
     * returns, so the immutable `header()` call went nowhere. Nothing caught it because every read the app
     * made fell through to the catalog server, which sets its own. Pinned here so it cannot come back.
     */
    @Test
    fun everyRouteThisServerAnswersCarriesTheCorsHeader() {
        val handler = createHandler(sessionsWith(FixtureSession(ResultsData())))

        for (path in listOf("/results-data", "/simulation-result", "/datasets")) {
            val response = handler(Request(GET, "$path?dataset=businesspark"))
            assertEquals("*", response.header("access-control-allow-origin"), "no CORS header on $path")
        }
    }

    @Test
    fun preflightIsAnswered() {
        val handler = createHandler(sessionsWith(FixtureSession(ResultsData())))

        val response = handler(Request(OPTIONS, "/results-data").header("Origin", "http://localhost:5173"))

        assertEquals(OK, response.status)
        assertEquals("*", response.header("access-control-allow-origin"))
    }

    @Test
    fun getGeoReturnsTopologyShell() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(Request(GET, "/geo?dataset=businesspark"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("gridNodes"))
        assertTrue(response.bodyString().contains("connections"))
        assertTrue(response.bodyString().contains("buildings"))
        assertTrue(response.bodyString().contains("regions"))
        assertTrue(response.bodyString().contains("parkingSpaces"))
        assertTrue(response.bodyString().contains("cables"))
    }

    @Test
    fun geoServesTheCablesOfTheModel() {
        // A cable travels with its kind and its line. A cable stored in several pieces keeps all of them,
        // and a map object that is not a cable is not in the list.
        val em = EnergyModel()

        val single = em.add_pop_GIS_Objects()
        single.p_id = "LS-1"
        single.p_GISObjectType = OL_GISObjectType.LV_CABLE
        single.p_GISRegion_coords = "LineString (4.0 52.0, 4.1 52.1)"

        val pieces = em.add_pop_GIS_Objects()
        pieces.p_id = "MS-1"
        pieces.p_GISObjectType = OL_GISObjectType.MV_CABLE
        pieces.p_GISRegion_coords = "MultiLineString ((4.0 52.0, 4.1 52.1),(4.2 52.2, 4.3 52.3, 4.4 52.4))"

        val other = em.add_pop_GIS_Objects()
        other.p_id = "PARCEL-1"
        other.p_GISObjectType = OL_GISObjectType.PARCEL
        other.p_GISRegion_coords = "LineString (5.0 53.0, 5.1 53.1)"

        val body = createHandler(testSessionService(em))(Request(GET, "/geo?dataset=businesspark")).bodyString()

        assertTrue(body.contains("""{"id":"LS-1","type":"LV_CABLE","lines":[[[52.0,4.0],[52.1,4.1]]]}"""))
        assertTrue(
            body.contains(
                """{"id":"MS-1","type":"MV_CABLE","lines":[[[52.0,4.0],[52.1,4.1]],[[52.2,4.2],[52.3,4.3],[52.4,4.4]]]}""",
            ),
        )
        assertTrue(!body.contains("PARCEL-1"), "only cables are in the cable list")
    }

    @Test
    fun geoServesOnlyBuildingsThatAreDrawn() {
        // The same rule `/buildings-3d` applies, so the two routes cannot disagree about which buildings
        // exist. It settles REMAINING_BUILDING on its own too: those carry no connections at all.
        val em = EnergyModel()

        val drawn = em.add_pop_GIS_Buildings()
        drawn.p_id = "PAND-DRAWN"
        drawn.p_GISObjectType = OL_GISObjectType.BUILDING
        val liveGc = em.add_pop_gridConnections()
        liveGc.p_gridConnectionID = "GC-LIVE"
        liveGc.v_isActive = true
        drawn.c_containedGridConnections.add(liveGc)

        val paused = em.add_pop_GIS_Buildings()
        paused.p_id = "PAND-PAUSED"
        paused.p_GISObjectType = OL_GISObjectType.BUILDING
        val deadGc = em.add_pop_gridConnections()
        deadGc.p_gridConnectionID = "GC-PAUSED"
        deadGc.v_isActive = false
        paused.c_containedGridConnections.add(deadGc)

        val remaining = em.add_pop_GIS_Buildings()
        remaining.p_id = "PAND-REMAINING"
        remaining.p_GISObjectType = OL_GISObjectType.REMAINING_BUILDING

        val body = createHandler(testSessionService(em))(Request(GET, "/geo?dataset=businesspark")).bodyString()

        assertTrue(body.contains("PAND-DRAWN"))
        assertTrue(!body.contains("PAND-PAUSED"), "a building with only paused connections is not drawn")
        assertTrue(!body.contains("PAND-REMAINING"), "a building with no connections is not drawn")
    }

    @Test
    fun geoServesAChargingStationWithOrWithoutAShape() {
        // A charging station is on the map through its map object. A shape from the data travels with it.
        // Without a shape it is still served as a charging station, and the map draws it itself.
        val em = EnergyModel()

        val plain = em.add_pop_gridConnections()
        plain.p_gridConnectionID = "CS-PLAIN"
        plain.p_latitude = 52.5
        plain.p_longitude = 4.5
        em.c_gridConnections.add(plain)
        val position = em.add_pop_GIS_Objects()
        position.p_GISObjectType = OL_GISObjectType.CHARGER
        plain.c_connectedGISObjects.add(position)

        val shaped = em.add_pop_gridConnections()
        shaped.p_gridConnectionID = "CS-SHAPED"
        shaped.p_latitude = 52.0
        shaped.p_longitude = 4.0
        em.c_gridConnections.add(shaped)
        val shape = em.add_pop_GIS_Objects()
        shape.p_GISObjectType = OL_GISObjectType.CHARGER
        shape.p_GISRegion_coords = "POLYGON ((4.0 52.1, 4.1 51.9, 3.9 51.9))"
        shaped.c_connectedGISObjects.add(shape)

        val body = createHandler(testSessionService(em))(Request(GET, "/geo?dataset=businesspark")).bodyString()
        val connections = dtoJson.decodeFromString(GeoResponse.serializer(), body).connections.associateBy { it.id }

        assertEquals("CHARGER", connections["CS-PLAIN"]?.gisType)
        assertEquals(emptyList<List<List<Double>>>(), connections["CS-PLAIN"]?.polygons, "no shape of its own")
        assertEquals("CHARGER", connections["CS-SHAPED"]?.gisType)
        assertEquals(
            listOf(listOf(listOf(52.1, 4.0), listOf(51.9, 4.1), listOf(51.9, 3.9))),
            connections["CS-SHAPED"]?.polygons,
            "the shape travels with the charging station",
        )
    }

    @Test
    fun geoServesGridNodesThroughTheirMapObject() {
        // A grid node is on the map where its map object is. By default that object has no shape, and the
        // map draws the node itself. A shape that a project gave travels with the node. A grid node without
        // a map object is not on the map.
        val em = EnergyModel()

        val placed = em.add_pop_gridNodes()
        placed.p_gridNodeID = "GN-PLACED"
        val position = em.add_pop_GIS_Objects()
        position.p_GISObjectType = OL_GISObjectType.GRIDNODE
        position.p_latitude = 52.5
        position.p_longitude = 4.5
        position.containedGridNodes.add(placed)
        placed.gisObject = position

        val shown = em.add_pop_gridNodes()
        shown.p_gridNodeID = "GN-SHOWN"
        val shape = em.add_pop_GIS_Objects()
        shape.p_GISObjectType = OL_GISObjectType.GRIDNODE
        shape.p_latitude = 52.0
        shape.p_longitude = 4.0
        shape.p_GISRegion_coords = "POLYGON ((4.0 52.1, 4.1 51.9, 3.9 51.9))"
        shape.containedGridNodes.add(shown)
        shown.gisObject = shape

        val unplaced = em.add_pop_gridNodes()
        unplaced.p_gridNodeID = "GN-UNPLACED"
        unplaced.p_latitude = 52.0
        unplaced.p_longitude = 4.0

        val body = createHandler(testSessionService(em))(Request(GET, "/geo?dataset=businesspark")).bodyString()

        assertTrue(
            body.contains("""{"id":"GN-PLACED","type":null,"lat":52.5,"lon":4.5,"parentId":null,"polygon":null}"""),
            "a position without a shape",
        )
        assertTrue(body.contains("GN-SHOWN"))
        assertTrue(body.contains("\"polygon\":[[52.1,4.0],[51.9,4.1],[51.9,3.9]]"), "the shape travels with the node")
        assertTrue(!body.contains("GN-UNPLACED"), "a grid node without a map object is not drawn")
    }

    @Test
    fun getScopeWithoutIdIsBadRequest() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(Request(GET, "/scope?dataset=businesspark&type=gc"))

        assertEquals(BAD_REQUEST, response.status)
    }

    @Test
    fun getCustomGcReturnsJson() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(Request(GET, "/custom-gc?dataset=businesspark"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("minCorners"))
    }

    @Test
    fun getResultsReturnsTypedResultsResponse() {
        val energyModel = EnergyModel()
        val handler = createHandler(testSessionService(energyModel))

        val response = handler(Request(GET, "/results?dataset=businesspark"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("engineVersion"))
        assertTrue(response.bodyString().contains("timeParameters"))
    }

    @Test
    fun getScopeGcReturnsTypedScopeResponse() {
        val energyModel = EnergyModel()
        val gridConnection = energyModel.add_pop_gridConnections()
        gridConnection.p_gridConnectionID = "GC-1"
        val handler = createHandler(testSessionService(energyModel))

        val response = handler(Request(GET, "/scope?dataset=businesspark&type=gc&id=GC-1"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("\"id\":\"GC-1\""))
    }

    @Test
    fun getScopeNodeReturnsTypedScopeResponse() {
        val energyModel = EnergyModel()
        val gridNode = energyModel.add_pop_gridNodes()
        gridNode.p_gridNodeID = "GN-1"
        val handler = createHandler(testSessionService(energyModel))

        val response = handler(Request(GET, "/scope?dataset=businesspark&type=node&id=GN-1"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("\"id\":\"GN-1\""))
    }

    @Test
    fun getCatalogReturnsTypedCatalogue() {
        // Wiring + serialization only: the mapper reads live values off the model, so a bare
        // EnergyModel cannot exercise it (same as the company catalogue). Route shape is what is pinned.
        val catalog = energy.lux.dto.CatalogResponse(
            scenarioUUID = null,
            scenarios = listOf(
                energy.lux.dto.ScenarioMetaData("11111111-1111-1111-1111-111111111111", "Huidige situatie", "Current situation", "", ""),
            ),
            settings = energy.lux.dto.CatalogSettings(
                timeStep_h = 0.25,
                summerWeekNumber = 27,
                winterWeekNumber = 3,
                simDuration_h = 8760.0,
                isPublicModel = false,
                resultsUISelectedChartTypes_Energy = listOf("PROFILES"),
                resultsUISelectedChartTypes_Economic = emptyList(),
                resultsUISelectedChartTypes_Sustainability = emptyList(),
                activeMapOverlayTypes = listOf("DEFAULT"),
                source = mapOf("timeStep_h" to "model", "isPublicModel" to "project"),
            ),
            tabs = listOf(
                energy.lux.dto.CatalogTab(
                    id = "electricity",
                    label = "Elektriciteit",
                    groups = listOf(
                        energy.lux.dto.CatalogGroup(
                            id = "el_households",
                            label = "Huizen",
                            sliders = listOf(
                                energy.lux.dto.CatalogSlider(
                                    id = "household_rooftop_pv_pct",
                                    labelDutch = "Zonnepanelen",
                                    labelEnglish = "Solar panels",
                                    group = "el_households",
                                    min = 10.0,
                                    max = 100.0,
                                    step = 1.0,
                                    unit = "%",
                                    kind = energy.lux.dto.CatalogInputKind.SLIDER,
                                    value = 42.0,
                                    infoDutch = "Met deze schuif kun je instellen...",
                                    infoEnglish = "With this slider you can set...",
                                )
                            ),
                        )
                    ),
                )
            ),
        )
        val energyModel = EnergyModel()
        val session = object : energy.lux.service.SimulationSession(
            energyModel,
            InputCatalogFactory.builder().project(energy.lux.uiservices.ProjectSettings.builder().build()).build().createInputCatalog(energyModel),
            "businesspark", "test",
        ) {
            override fun getCatalog(coopId: String?): energy.lux.dto.CatalogResponse = catalog
        }
        val handler = createHandler(
            energy.lux.service.SessionRegistry(initialSessions = mapOf("businesspark" to session))
        )

        val response = handler(Request(GET, "/catalog?dataset=businesspark"))

        assertEquals(OK, response.status)
        val body = response.bodyString()
        assertTrue(body.contains("\"scenarioUUID\":null"), body)
        assertTrue(body.contains("\"scenarioNameDutch\":\"Huidige situatie\""), body)
        assertTrue(body.contains("\"tabs\""), body)
        assertTrue(body.contains("\"sliders\""), body)
        assertTrue(body.contains("household_rooftop_pv_pct"), body)
        assertTrue(body.contains("\"settings\""), body)
        assertTrue(body.contains("\"infoDutch\":\"Met deze schuif kun je instellen...\""), body)
        assertTrue(body.contains("\"infoEnglish\":\"With this slider you can set...\""), body)
        assertTrue(body.contains("\"source\""), body)
    }

    @Test
    fun postValuesRecomputesAndReturnsTypedResults() {
        // Route wiring only: the real write runs the engine, so the session answers with a fixture.
        val session = valuesSession(
            ValuesResult.Recomputed(ResultsResponse(scenarioUUID = null, engineVersion = "test"))
        )
        val handler = createHandler(testSessionService(session.em, session = session))

        val response = handler(
            Request(POST, "/values?dataset=businesspark").body("""{"values":{"a":1.0}}""")
        )

        assertEquals(OK, response.status)
        val body = response.bodyString()
        assertTrue(body.contains("\"scenarioUUID\":null"), body)
        assertTrue(body.contains("\"engineVersion\":\"test\""), body)
    }

    @Test
    fun postValuesWithRecomputeFalseReturnsTheEngineStandings() {
        val session = valuesSession(
            ValuesResult.Applied(
                ValuesAppliedResponse(
                    scenarioUUID = "11111111-1111-1111-1111-111111111111",
                    values = mapOf("a" to 1.0),
                    ranges = mapOf("a" to listOf(0.0, 2.0)),
                )
            )
        )
        val handler = createHandler(testSessionService(session.em, session = session))

        val response = handler(
            Request(POST, "/values?dataset=businesspark&recompute=false").body("""{"values":{"a":1.0}}""")
        )

        assertEquals(OK, response.status)
        val body = response.bodyString()
        assertTrue(body.contains("\"scenarioUUID\":\"11111111-1111-1111-1111-111111111111\""), body)
        assertTrue(body.contains("\"values\":{\"a\":1.0}"), body)
        assertTrue(body.contains("\"ranges\":{\"a\":[0.0,2.0]}"), body)
    }

    @Test
    fun postValuesMalformedBodyIsBadRequest() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(Request(POST, "/values?dataset=businesspark").body("not-json"))

        assertEquals(BAD_REQUEST, response.status)
    }

    /**
     * A session that answers the values write from a fixture. The real [SimulationSession.updateValues]
     * runs the engine (and can replace the model), which a bare [EnergyModel] cannot do.
     */
    private fun valuesSession(result: ValuesResult): SimulationSession {
        val base = testSession(EnergyModel())
        return object : SimulationSession(base.em, base.catalog, base.dataset, base.label) {
            override fun updateValues(
                request: ValuesRequest,
                recompute: Boolean,
                coopId: String?,
            ): ValuesResult = result
        }
    }

    @Test
    fun getCompanyReturnsTypedCatalogue() {
        // Wiring + serialization only: a bare EnergyModel has no avgc_data, so the real mapper cannot
        // run here (same as the legacy path, which would NPE in roofPVPotential_kW). The mapper reads
        // the same physics as the legacy catalogue; route shape is what is pinned.
        val energyModel = EnergyModel()
        val company = energy.lux.dto.CompanyResponse(
            id = "GC-1",
            type = "GCUtility",
            active = true,
            groups = listOf(
                energy.lux.dto.CompanyControlGroup(
                    id = "grid",
                    label = "Aansluiting",
                    controls = listOf(
                        energy.lux.dto.CompanyControl(
                            id = "sl_GCCapacityCompany",
                            kind = "slider",
                            labelDutch = "Contr. capaciteit (af.)",
                            labelEnglish = "Contr. capacity (offtake)",
                            served = true,
                        )
                    ),
                )
            ),
        )
        val session = object : energy.lux.service.SimulationSession(
            energyModel,
            InputCatalogFactory.builder().project(energy.lux.uiservices.ProjectSettings.builder().build()).build().createInputCatalog(energyModel),
            "businesspark", "test",
        ) {
            override fun getCompany(id: String): energy.lux.dto.CompanyResponse = company
        }
        val handler = createHandler(
            energy.lux.service.SessionRegistry(initialSessions = mapOf("businesspark" to session))
        )

        val response = handler(Request(GET, "/company?dataset=businesspark&id=GC-1"))

        assertEquals(OK, response.status)
        val body = response.bodyString()
        assertTrue(body.contains("\"id\":\"GC-1\""), body)
        assertTrue(body.contains("\"groups\""), body)
        assertTrue(body.contains("\"coverage\""), body)
        assertTrue(body.contains("sl_GCCapacityCompany"), body)
    }

    @Test
    fun getCompanyWithoutIdIsBadRequest() {
        val handler = createHandler(testSessionService(EnergyModel()))

        assertEquals(BAD_REQUEST, handler(Request(GET, "/company?dataset=businesspark")).status)
    }

    @Test
    fun getCompanyUnknownIdIsNotFound() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(Request(GET, "/company?dataset=businesspark&id=nope"))

        assertEquals(NOT_FOUND, response.status)
    }

    @Test
    fun postCompanyUnknownIdIsNotFound() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(
            Request(org.http4k.core.Method.POST, "/company?dataset=businesspark")
                .body("""{"id":"nope","inputId":"sl_rooftopPVCompany","value":10.0}""")
        )

        assertEquals(NOT_FOUND, response.status)
    }

    @Test
    fun postCompanyMissingIdIsBadRequest() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(
            Request(org.http4k.core.Method.POST, "/company?dataset=businesspark")
                .body("""{"inputId":"sl_rooftopPVCompany","value":10.0}""")
        )

        assertEquals(BAD_REQUEST, response.status)
    }

    @Test
    fun getCapacitySharingReturnsTypedState() {
        // Wiring + serialization only: a bare EnergyModel has no live connection metadata, so the real
        // picture builder cannot run here. The contract calculations have their own test
        // (CapacitySharingTest).
        val session = capacitySharingSession(
            state = CapacitySharingState(
                controls = listOf(
                    CapacitySharingControl(
                        id = "cb_capacitySharingWeekendDistinction",
                        kind = "checkbox",
                        column = "none",
                        defaultBoolean = false,
                    )
                ),
                receivingPrompt = "Klik het bedrijf dat capaciteit gaat ontvangen",
            )
        )
        val handler = createHandler(testSessionService(session.em, session = session))

        val response = handler(Request(GET, "/capacity-sharing?dataset=businesspark"))

        assertEquals(OK, response.status)
        val body = response.bodyString()
        assertTrue(body.contains("\"controls\""), body)
        assertTrue(body.contains("cb_capacitySharingWeekendDistinction"), body)
        assertTrue(body.contains("\"receivingPrompt\""), body)
        assertTrue(body.contains("\"contracts\":[]"), body)
        assertTrue(body.contains("\"hasContracts\":false"), body)
        assertTrue(body.contains("\"flows\":[]"), body)
    }

    @Test
    fun postCapacitySharingUnknownActionIsBadRequest() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(
            Request(POST, "/capacity-sharing?dataset=businesspark")
                .body("""{"action":"explode"}""")
        )

        assertEquals(BAD_REQUEST, response.status)
        assertTrue(response.bodyString().contains("unknown action"), response.bodyString())
    }

    @Test
    fun postCapacitySharingCreateWithoutIdsIsBadRequest() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(
            Request(POST, "/capacity-sharing?dataset=businesspark")
                .body("""{"action":"create"}""")
        )

        assertEquals(BAD_REQUEST, response.status)
        assertTrue(response.bodyString().contains("missing gridConnection id"), response.bodyString())
    }

    @Test
    fun postCapacitySharingIdenticalGcsAreGuarded() {
        // The source's OWN guard (null or identical GCs) throws before any engine metadata is read,
        // so this runs without a loaded model — and answers 400 with kind:"guard", not a 500.
        val energyModel = EnergyModel()
        val gridConnection = energyModel.add_pop_gridConnections()
        gridConnection.p_gridConnectionID = "GC-1"
        energyModel.c_gridConnections.add(gridConnection)
        val handler = createHandler(testSessionService(energyModel))

        val response = handler(
            Request(POST, "/capacity-sharing?dataset=businesspark")
                .body("""{"action":"create","receivingId":"GC-1","sendingId":"GC-1"}""")
        )

        assertEquals(BAD_REQUEST, response.status)
        val body = response.bodyString()
        assertTrue(body.contains("\"kind\":\"guard\""), body)
        assertTrue(body.contains("different"), body)
    }

    @Test
    fun postCapacitySharingMalformedBodyIsBadRequest() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(
            Request(POST, "/capacity-sharing?dataset=businesspark").body("not-json")
        )

        assertEquals(BAD_REQUEST, response.status)
    }

    @Test
    fun postCapacitySharingClearAnswersMutation() {
        // Route wiring for the mutating path: the rapid run behind a real clear needs a loaded model,
        // so the session is stubbed the way FixtureSession stubs the results read.
        val session = capacitySharingSession(
            mutation = CapacitySharingMutation(state = CapacitySharingState(hasContracts = false))
        )
        val handler = createHandler(testSessionService(session.em, session = session))

        val response = handler(
            Request(POST, "/capacity-sharing?dataset=businesspark")
                .body("""{"action":"clear"}""")
        )

        assertEquals(OK, response.status)
        val body = response.bodyString()
        assertTrue(body.contains("\"hasContracts\":false"), body)
        assertTrue(body.contains("\"results\""), body)
    }

    @Test
    fun postCapacitySharingCreateAnswersMutation() {
        val contract = CapacitySharingContract(
            receivingId = "A",
            sendingId = "B",
            deliveryOrFeedin = 2,
            mode = "Beide",
            weekendDistinction = false,
        )
        val session = capacitySharingSession(
            mutation = CapacitySharingMutation(
                state = CapacitySharingState(contracts = listOf(contract), hasContracts = true),
                contract = contract,
            )
        )
        val handler = createHandler(testSessionService(session.em, session = session))

        val response = handler(
            Request(POST, "/capacity-sharing?dataset=businesspark")
                .body("""{"action":"create","receivingId":"A","sendingId":"B"}""")
        )

        assertEquals(OK, response.status)
        val body = response.bodyString()
        assertTrue(body.contains("\"receivingId\":\"A\""), body)
        assertTrue(body.contains("\"contracts\""), body)
    }

    @Test
    fun getEnergyHubAnswersNotConfiguredWithoutOne() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(Request(GET, "/energy-hub?dataset=businesspark"))

        assertEquals(OK, response.status)
        // No hub means no coop id. That is the whole answer: a hub IS its coop, so there is nothing else to
        // say about one that does not exist.
        val body = response.bodyString()
        assertTrue(body.contains("\"coopId\":null") || !body.contains("coopId"), body)
    }

    @Test
    fun postEnergyHubUnknownActionIsBadRequest() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(
            Request(POST, "/energy-hub?dataset=businesspark")
                .body("""{"action":"explode"}""")
        )

        assertEquals(BAD_REQUEST, response.status)
        assertTrue(response.bodyString().contains("unknown action"), response.bodyString())
    }

    @Test
    fun postEnergyHubConfigureWithoutTwoConnectionsIsBadRequest() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(
            Request(POST, "/energy-hub?dataset=businesspark")
                .body("""{"action":"configure","ids":[]}""")
        )

        assertEquals(BAD_REQUEST, response.status)
        assertTrue(response.bodyString().contains("at least 2"), response.bodyString())
    }

    /** An id the model does not carry is refused rather than quietly dropped from the hub. */
    @Test
    fun postEnergyHubConfigureWithAnUnknownConnectionIsBadRequest() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(
            Request(POST, "/energy-hub?dataset=businesspark")
                .body("""{"action":"configure","ids":["A","B"]}""")
        )

        assertEquals(BAD_REQUEST, response.status)
        assertTrue(response.bodyString().contains("unknown gridConnection"), response.bodyString())
    }

    /**
     * A coop id this session does not hold is a 404 on both routes.
     *
     * The scope is NAMED by the caller rather than inferred by the server, so a stale id — a hub the
     * interface still believes in after a clear or a scenario press — is the two states having drifted
     * apart, and it is refused before anything is read or written. Falling through to the whole model
     * would be the dangerous answer: one set of sliders serves both screens, so a write meant for three
     * connections would land on all 225.
     */
    @Test
    fun anUnknownCoopIdIsNotFound() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val read = handler(Request(GET, "/catalog?dataset=businesspark&coop=no-such-coop"))
        assertEquals(NOT_FOUND, read.status)
        assertTrue(read.bodyString().contains("unknown coop"), read.bodyString())

        val write = handler(
            Request(POST, "/values?dataset=businesspark")
                .body("""{"coopId":"no-such-coop","values":{"large_scale_pv_ha":10.0}}""")
        )
        assertEquals(NOT_FOUND, write.status)
        assertTrue(write.bodyString().contains("unknown coop"), write.bodyString())
    }

    /**
     * A session that answers the capacity-sharing read and writes from fixtures. A bare [EnergyModel]
     * has no live connection metadata, so the real picture builder cannot run here — the contract
     * calculations behind it have their own test
     * ([energy.lux.uiservices.capacitysharing.CapacitySharingTest]).
     */
    private fun capacitySharingSession(
        energyModel: EnergyModel = EnergyModel(),
        state: CapacitySharingState = CapacitySharingState(),
        mutation: CapacitySharingMutation = CapacitySharingMutation(state = state),
    ): SimulationSession {
        val base = testSession(energyModel)
        return object : SimulationSession(base.em, base.catalog, base.dataset, base.label) {
            override fun getCapacitySharing(): CapacitySharingState = state
            override fun createCapacitySharingContract(request: CapacitySharingRequest): CapacitySharingMutation =
                mutation
            override fun clearCapacitySharingContracts(): CapacitySharingMutation = mutation
        }
    }

    private fun sessionsWith(session: FixtureSession) =
        testSessionService(session.em, session = session)
}
