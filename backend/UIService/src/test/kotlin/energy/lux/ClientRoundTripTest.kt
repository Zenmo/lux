package energy.lux.uiservices

import energy.lux.client.DefaultLuxClient
import energy.lux.dto.CatalogGroup
import energy.lux.dto.CatalogInputKind
import energy.lux.dto.CatalogResponse
import energy.lux.dto.ScenarioMetaData
import energy.lux.dto.CatalogSettings
import energy.lux.dto.CatalogSlider
import energy.lux.dto.CatalogTab
import energy.lux.dto.CompanyRequest
import energy.lux.dto.CompanyResponse
import energy.lux.dto.CompanyUpdateResponse
import energy.lux.dto.Direction
import energy.lux.dto.EnergyCarrier
import energy.lux.dto.GridConnectionSummary
import energy.lux.dto.GridNodeSummary
import energy.lux.dto.GroupContract
import energy.lux.dto.GroupContractDirection
import energy.lux.dto.GroupContractValues
import energy.lux.dto.LiveDataRequest
import energy.lux.dto.LiveDataScope
import energy.lux.dto.LoadDurationCurve
import energy.lux.dto.LoadDurationCurvePeriod
import energy.lux.dto.SplitOrSum
import energy.lux.dto.TimeSeriesMeta
import energy.lux.dto.LoadDurationCurvePeriodGrouped
import energy.lux.dto.LoadDurationCurveChart
import energy.lux.dto.NetLoadGrowthPotential
import energy.lux.dto.AssetFlowCategory
import energy.lux.dto.CarrierSelection
import energy.lux.dto.Profiles
import energy.lux.dto.ProfilesPeriod
import energy.lux.dto.ProfilesSeries
import energy.lux.dto.ProfilesSide
import energy.lux.dto.ProfilesStack
import energy.lux.dto.ProfilesWindow
import energy.lux.dto.Totals
import energy.lux.dto.TotalsPart
import energy.lux.dto.TotalsPeriod
import energy.lux.dto.TotalsPeriodTotal
import energy.lux.dto.TotalsSide
import energy.lux.dto.TotalsSideTotal
import energy.lux.dto.TotalsSplit
import energy.lux.dto.LiveSpeedRequest
import energy.lux.dto.ResultsData
import energy.lux.dto.ResultsKpis
import energy.lux.dto.ResultsScope
import energy.lux.dto.ValuesAppliedResponse
import energy.lux.dto.ValuesRequest
import energy.lux.engine.EnergyModel
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalogFactory
import energy.lux.server.createServer
import energy.lux.service.AppendingLiveModel
import energy.lux.service.FakeLiveSession
import energy.lux.service.FixtureSession
import energy.lux.service.SessionRegistry
import energy.lux.service.SimulationSession
import energy.lux.service.ValuesResult
import energy.lux.service.testSession
import energy.lux.service.preparedLiveModel
import energy.lux.service.testSessionService
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ClientRoundTripTest {

    @Test
    fun ktorClientControlsTheLiveSimulation() {
        val session = FakeLiveSession()
        val server = createServer(testSessionService(session.em, session = session), 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}")
        try {
            assertFalse(await { client.liveClient.fetchState("businesspark") }.running)

            val speed = await { client.liveClient.setSpeed("businesspark", LiveSpeedRequest(2.hours)) }
            assertEquals(2.hours, speed.simulationTimePerSecond)

            assertTrue(await { client.liveClient.start("businesspark") }.running)
            val paused = await { client.liveClient.pause("businesspark") }
            assertFalse(paused.running)
        } finally {
            session.liveSimulation.pause()
            client.close()
            server.stop()
        }
    }

    @Test
    fun ktorClientClosesASession() {
        val session = FakeLiveSession()
        val server = createServer(testSessionService(session.em, session = session), 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}")
        try {
            session.liveSimulation.start()

            await { client.closeSession("businesspark") }

            assertFalse(session.liveSimulation.state().running)
        } finally {
            client.close()
            server.stop()
        }
    }

    @Test
    fun ktorClientStreamsLiveData() {
        val energyModel = preparedLiveModel()
        val appending = AppendingLiveModel(energyModel)
        repeat(2) { appending.runTimeStep() }
        val session = FakeLiveSession(appending, energyModel)
        val server = createServer(testSessionService(session.em, session = session), 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}").liveClient
        // Slow ticks: at full speed the loop would lap the 672-point ring buffer before the test reads.
        session.liveSimulation.start()
        try {
            val request = LiveDataRequest(
                scope = LiveDataScope.Model(),
                carrierSeries = LiveDataRequest.CarrierSeries(
                    directions = setOf(Direction.NET_LOAD),
                    energyCarriers = setOf(EnergyCarrier.ELECTRICITY),
                    splitOrSum = SplitOrSum.SPLIT,
                ),
                lookBackDuration = 2.days,
            )
            val events = await { client.liveData("businesspark", request).take(3).toList() }

            assertEquals(3, events.size)
            assertEquals(LiveDataScope.Model(), events[0].scope)
            assertEquals(15.minutes, events[0].timeStep)
            val series = events[0].timeSeries.single()
            val meta = series.meta as TimeSeriesMeta.CarrierMeta
            assertEquals(listOf(EnergyCarrier.ELECTRICITY), meta.energyCarriers)
            assertEquals(Direction.NET_LOAD, meta.direction)
            // Batching may vary when ticks are fast, but every point arrives exactly once, in order.
            val values = events.flatMap { it.timeSeries[0].values_kW }
            assertTrue(values.size >= 4, "two history points plus at least two ticks: $values")
            assertEquals(values.indices.map { 5.0 + it * 0.5 }, values)
            assertTrue(events.last().timeStamp > events[0].timeStamp)
            // Cancelling the collection (take) closes the server-side stream.
            awaitUntil { session.liveSimulation.tickSubscriptions.value == 0 }
        } finally {
            session.liveSimulation.pause()
            client.close()
            server.stop()
        }
    }

    @Test
    fun ktorClientFetchesDatasets() {
        val settings = ProjectSettings.builder().project_name("businesspark").build()
        val sessions = SessionRegistry(
            datasets = listOf(
                SessionRegistry.DatasetSpec(settings, { error("unused") }, InputCatalogFactory.builder().project(settings).build()),
            ),
        )
        val server = createServer(sessions, 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}")
        try {
            val result = await { client.fetchDatasets() }
            assertEquals(1, result.datasets.size)
            assertEquals("businesspark", result.datasets[0].id)
            assertEquals("businesspark", result.datasets[0].label)
        } finally {
            client.close()
            server.stop()
        }
    }

    /**
     * The results column's whole contract over a real socket. The JS-compiled client shares this source, so a
     * green run here is what says the frontend and the server agree on the shape.
     */
    @Test
    fun ktorClientFetchesResultsData() {
        val fixture = ResultsData(
            scenarioUUID = null,
            engineVersion = "test",
            kpis = ResultsKpis(totalElectricityConsumed_MWh = 1234.5, modelSelfSufficiency_fr = null),
            yearBalance_kW = arrayOf(10.0, -5.0, 0.0),
            profiles = Profiles(
                windows = arrayOf(
                    ProfilesWindow(
                        period = ProfilesPeriod.PEAK_DAY_DELIVERY,
                        stacks = arrayOf(
                            ProfilesStack(
                                carrier = CarrierSelection.ELECTRICITY,
                                resolution_h = 0.25,
                                production = ProfilesSide(
                                    series = arrayOf(ProfilesSeries.Device(AssetFlowCategory.pvProductionElectric_kW, arrayOf(1.0, 2.0))),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
            totals = Totals(
                periodTotals = arrayOf(
                    TotalsPeriodTotal(
                        period = TotalsPeriod.WEEKEND,
                        split = TotalsSplit.ALL_CARRIERS,
                        sides = arrayOf(TotalsSideTotal(TotalsSide.IMPORT, arrayOf(TotalsPart.Carrier(EnergyCarrier.METHANE, 5.0)))),
                    ),
                ),
            ),
            netLoad = NetLoadGrowthPotential(
                loadDurationCurveCharts = arrayOf(
                    LoadDurationCurveChart(
                        periodGrouped = LoadDurationCurvePeriodGrouped.YEAR,
                        curves = arrayOf(
                            LoadDurationCurve(
                                period = LoadDurationCurvePeriod.TOTAL,
                                kW = arrayOf(9.0, -2.0),
                                hours = 8759.75,
                            ),
                        ),
                    ),
                ),
                contractedDeliveryCapacity_kW = 400.0,
                deliveryCapacityKnown = true,
            ),
        )
        val session = FixtureSession(fixture)
        val server = createServer(testSessionService(session.em, session = session), 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}")
        try {
            val result = await { client.fetchResultsData("businesspark") }

            assertNull(result.scenarioUUID)
            assertEquals(1234.5, result.kpis.totalElectricityConsumed_MWh)
            assertNull(result.kpis.modelSelfSufficiency_fr)
            assertEquals(listOf(10.0, -5.0, 0.0), result.yearBalance_kW.toList())
            val production = result.profiles.windows.single().stacks.single().production.series.single()
            assertEquals(listOf(1.0, 2.0), production.kW.toList())
            assertEquals("pvProductionElectric_kW", production.key)
            val part = result.totals.periodTotals.single().sides.single().parts.single()
            assertEquals("carrier", part.kind)
            assertEquals(5.0, part.value_MWh)
            val year = result.netLoad.loadDurationCurveCharts.single()
            assertEquals(LoadDurationCurvePeriodGrouped.YEAR, year.periodGrouped)
            assertEquals(LoadDurationCurvePeriod.TOTAL, year.curves.single().period)
            assertEquals(8759.75, year.curves.single().hours)
            assertEquals(400.0, result.netLoad.contractedDeliveryCapacity_kW)
            assertTrue(result.netLoad.deliveryCapacityKnown)
            assertEquals(0, result.gridConnections.size)
        } finally {
            client.close()
            server.stop()
        }
    }

    /**
     * The four scopes over a real socket, through the compiled client. The JS build shares this source, so a
     * green run here is what says the map click and the frontend agree with the server on the shape — the
     * `kind` discriminator of the sealed [ResultsScope] included, which is a `dtoJson` setting and would
     * otherwise fail only at runtime.
     */
    @Test
    fun ktorClientFetchesEveryScope() {
        val area = ResultsData(scope = ResultsScope.ModelScope(), scenarioUUID = null)
        val gc = ResultsData(
            scope = ResultsScope.ConnectionScope(id = "GC-1", name = "Demo bedrijf D"),
            kpis = ResultsKpis(totalElectricityConsumed_MWh = 7.5),
        )
        val coop = ResultsData(
            scope = ResultsScope.CoopScope(id = "PAND-9", memberIds = arrayOf("A", "B")),
            groupContract = GroupContract(
                delivery = GroupContractDirection(
                    scenario = GroupContractValues(groupContractCapacity_kW = 540.0),
                    currentSituation = GroupContractValues(groupContractCapacity_kW = 620.0),
                ),
            ),
        )
        val node = ResultsData(
            scope = ResultsScope.NodeScope(
                id = "SF-TR1",
                nodeType = "MVLV",
                carrier = "ELECTRICITY",
                downstreamGridNodeIds = arrayOf("SF-TR2"),
                downstreamGridConnectionIds = arrayOf("GC-1", "GC-2"),
            ),
            yearBalance_kW = arrayOf(12.0, -3.0),
        )
        val session = FixtureSession(area, mapOf("gc:GC-1" to gc, "coop:coop-1" to coop, "node:SF-TR1" to node))
        val server = createServer(testSessionService(session.em, session = session), 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}")
        try {
            val readArea = await { client.fetchResultsData("businesspark") }
            assertInstanceOf(ResultsScope.ModelScope::class.java, readArea.scope)
            assertNull(readArea.scenarioUUID)

            val readGc = await { client.fetchConnectionResultsData("businesspark", "GC-1") }
            val gcScope = assertInstanceOf(ResultsScope.ConnectionScope::class.java, readGc.scope)
            assertEquals("GC-1", gcScope.id)
            // The results heading shows this name instead of the id.
            assertEquals("Demo bedrijf D", gcScope.name)
            assertEquals(listOf("gridConnections", "gridNodes", "buildings", "groupContract"), readGc.scope.notApplicable.toList())
            assertEquals(7.5, readGc.kpis.totalElectricityConsumed_MWh)

            val readCoop = await { client.fetchHeldCoopResultsData("businesspark", "coop-1") }
            assertEquals(listOf("A", "B"), assertInstanceOf(ResultsScope.CoopScope::class.java, readCoop.scope).memberIds.toList())
            assertEquals(540.0, readCoop.groupContract?.delivery?.scenario?.groupContractCapacity_kW)
            assertEquals(620.0, readCoop.groupContract?.delivery?.currentSituation?.groupContractCapacity_kW)
            assertNull(readCoop.groupContract?.feedin?.currentSituation)

            // The node's type, its carrier and what lies below it are the fields only this scope carries. The
            // column locks its Drager cell to the carrier, and the map lights up what lies below.
            val readNode = await { client.fetchNodeResultsData("businesspark", "SF-TR1") }
            val nodeScope = assertInstanceOf(ResultsScope.NodeScope::class.java, readNode.scope)
            assertEquals("SF-TR1", nodeScope.id)
            assertEquals("MVLV", nodeScope.nodeType)
            assertEquals("ELECTRICITY", nodeScope.carrier)
            assertEquals(listOf("SF-TR2"), nodeScope.downstreamGridNodeIds.toList())
            assertEquals(listOf("GC-1", "GC-2"), nodeScope.downstreamGridConnectionIds.toList())
            assertEquals(listOf(12.0, -3.0), readNode.yearBalance_kW.toList())
        } finally {
            client.close()
            server.stop()
        }
    }

    /**
     * The slider catalogue over a real socket, through the compiled client. The JS build shares this
     * source, so a green run here is what says the control panel and the server agree on the shape.
     */
    @Test
    fun ktorClientFetchesCatalog() {
        val catalog = CatalogResponse(
            scenarioUUID = null,
            scenarios = listOf(
                ScenarioMetaData("11111111-1111-1111-1111-111111111111", "Huidige situatie", "Current situation", "", ""),
            ),
            settings = CatalogSettings(
                timeStep_h = 0.25,
                summerWeekNumber = 27,
                winterWeekNumber = 3,
                simDuration_h = 8760.0,
                isPublicModel = false,
                source = mapOf("timeStep_h" to "model"),
            ),
            tabs = listOf(
                CatalogTab(
                    id = "electricity",
                    label = "Elektriciteit",
                    groups = listOf(
                        CatalogGroup(
                            id = "el_households",
                            label = "Huizen",
                            sliders = listOf(
                                CatalogSlider(
                                    id = "household_rooftop_pv_pct",
                                    labelDutch = "Zonnepanelen",
                                    labelEnglish = "Solar panels",
                                    group = "el_households",
                                    min = 10.0,
                                    max = 100.0,
                                    step = 1.0,
                                    unit = "%",
                                    kind = CatalogInputKind.SLIDER,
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
        val base = energy.lux.service.testSession(EnergyModel())
        val session = object : energy.lux.service.SimulationSession(
            base.em, base.catalog, base.dataset, base.label,
        ) {
            override fun getCatalog(coopId: String?): CatalogResponse = catalog
        }
        val server = createServer(testSessionService(session.em, session = session), 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}")
        try {
            val result = await { client.fetchCatalog("businesspark") }

            assertNull(result.scenarioUUID)
            assertEquals(listOf("Huidige situatie"), result.scenarios.map { it.scenarioNameDutch })
            assertEquals(0.25, result.settings.timeStep_h)
            assertEquals("model", result.settings.source["timeStep_h"])
            assertEquals(1, result.tabs.size)
            assertEquals("electricity", result.tabs[0].id)
            assertEquals("el_households", result.tabs[0].groups[0].id)
            val slider = result.tabs[0].groups[0].sliders[0]
            assertEquals("household_rooftop_pv_pct", slider.id)
            assertEquals(CatalogInputKind.SLIDER, slider.kind)
            assertEquals(42.0, slider.value)
            assertEquals("Zonnepanelen", slider.labelDutch)
            assertEquals("Solar panels", slider.labelEnglish)
            assertEquals("Met deze schuif kun je instellen...", slider.infoDutch)
            assertEquals("With this slider you can set...", slider.infoEnglish)
        } finally {
            client.close()
            server.stop()
        }
    }

    /**
     * The two `/values` routes over a real socket, through the compiled client: the recompute route
     * answers results, the `?recompute=false` route answers the engine's standings.
     */
    @Test
    fun ktorClientPostsAndAppliesValues() {
        val base = testSession(EnergyModel())
        val session = object : SimulationSession(
            base.em, base.catalog, base.dataset, base.label,
        ) {
            override fun updateValues(
                request: ValuesRequest,
                recompute: Boolean,
                coopId: String?,
            ): ValuesResult =
                if (recompute) {
                    ValuesResult.Recomputed(
                        ResultsData(
                            scenarioUUID = null,
                            engineVersion = "test",
                            gridConnections = arrayOf(
                                GridConnectionSummary(
                                    id = "GC-1",
                                    name = "Demo bedrijf D",
                                    scope = "GRIDCONNECTION",
                                    active = true,
                                    type = "GCUtility",
                                    detailed = true,
                                    vehicleCount = 3,
                                    evCount = 1,
                                    peakDelivery_kW = 42.0,
                                ),
                            ),
                            gridNodes = arrayOf(
                                GridNodeSummary(
                                    id = "GN-1",
                                    type = "MVLV",
                                    carrier = "ELECTRICITY",
                                    capacity_kW = 630.0,
                                    peakLoad_kW = 580.0,
                                ),
                            ),
                        )
                    )
                } else {
                    ValuesResult.Applied(
                        ValuesAppliedResponse(
                            scenarioUUID = null,
                            values = mapOf("household_rooftop_pv_pct" to 42.0),
                            ranges = mapOf("household_rooftop_pv_pct" to listOf(10.0, 100.0)),
                        )
                    )
                }
        }
        val server = createServer(testSessionService(session.em, session = session), 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}")
        try {
            val recomputed = await {
                client.postValues("businesspark", null, arrayOf("household_rooftop_pv_pct"), arrayOf(42.0))
            }
            assertNull(recomputed.scenarioUUID)
            assertEquals("test", recomputed.engineVersion)
            val connection = recomputed.gridConnections.single()
            assertEquals("GC-1", connection.id)
            assertEquals("Demo bedrijf D", connection.name)
            assertEquals(true, connection.detailed)
            assertEquals(3, connection.vehicleCount)
            assertEquals(1, connection.evCount)
            val node = recomputed.gridNodes.single()
            assertEquals("GN-1", node.id)
            assertEquals(630.0, node.capacity_kW)
            assertEquals(580.0, node.peakLoad_kW)

            val applied = await {
                client.applyValues("businesspark", arrayOf("household_rooftop_pv_pct"), arrayOf(42.0))
            }
            assertNull(applied.scenarioUUID)
            assertEquals(42.0, applied.values["household_rooftop_pv_pct"])
            assertEquals(listOf(10.0, 100.0), applied.ranges["household_rooftop_pv_pct"])
        } finally {
            client.close()
            server.stop()
        }
    }

    /**
     * A scenario pick through the compiled client travels on the `?recompute=false` route, so the session
     * applies the scenario without the rapid run. The interface runs it only when Calculate is pressed.
     */
    @Test
    fun ktorClientAppliesAScenarioWithoutRecomputing() {
        val scenario = "11111111-1111-1111-1111-111111111111"
        val requests = CopyOnWriteArrayList<Pair<ValuesRequest, Boolean>>()
        val base = testSession(EnergyModel())
        val session = object : SimulationSession(
            base.em, base.catalog, base.dataset, base.label,
        ) {
            override fun updateValues(
                request: ValuesRequest,
                recompute: Boolean,
                coopId: String?,
            ): ValuesResult {
                requests.add(request to recompute)
                return ValuesResult.Applied(
                    ValuesAppliedResponse(
                        scenarioUUID = request.scenarioUUID,
                        values = mapOf("household_rooftop_pv_pct" to 42.0),
                    )
                )
            }
        }
        val server = createServer(testSessionService(session.em, session = session), 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}")
        try {
            val applied = await { client.applyScenario("businesspark", scenario) }

            assertEquals(listOf(ValuesRequest(scenarioUUID = scenario) to false), requests.toList())
            assertEquals(scenario, applied.scenarioUUID)
            assertEquals(42.0, applied.values["household_rooftop_pv_pct"])
        } finally {
            client.close()
            server.stop()
        }
    }

    /** A company control through the compiled client travels as ONE change on `POST /company`. */
    @Test
    fun ktorClientAppliesOneCompanyValue() {
        val requests = CopyOnWriteArrayList<CompanyRequest>()
        val base = testSession(EnergyModel())
        val session = object : SimulationSession(
            base.em, base.catalog, base.dataset, base.label,
        ) {
            override fun updateCompany(request: CompanyRequest): CompanyUpdateResponse {
                requests.add(request)
                return CompanyUpdateResponse(company = CompanyResponse(id = "GC-1", type = "GCUtility", active = true))
            }
        }
        val server = createServer(testSessionService(session.em, session = session), 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}")
        try {
            val applied = await { client.applyCompanyValue("businesspark", "GC-1", "sl_rooftopPVCompany", 120.0) }

            assertEquals(
                listOf(CompanyRequest(id = "GC-1", inputId = "sl_rooftopPVCompany", value = 120.0)),
                requests.toList(),
            )
            assertEquals("GC-1", applied.company.id)
        } finally {
            client.close()
            server.stop()
        }
    }

    /** A refused company change reaches the caller with the server's reason, so the screen can say why. */
    @Test
    fun ktorClientPassesOnTheReasonOfARefusedCompanyValue() {
        val reason = "Dit bedrijf heeft geen verwarming, dus er is geen verwarmingssysteem om te vervangen."
        val base = testSession(EnergyModel())
        val session = object : SimulationSession(
            base.em, base.catalog, base.dataset, base.label,
        ) {
            override fun updateCompany(request: CompanyRequest): CompanyUpdateResponse {
                throw IllegalArgumentException(reason)
            }
        }
        val server = createServer(testSessionService(session.em, session = session), 0).start()
        val client = DefaultLuxClient("http://127.0.0.1:${server.port()}")
        try {
            val refused = runCatching {
                await { client.applyCompanyValue("businesspark", "GC-1", "rb_heatingTypePrivateUI", 0.0) }
            }.exceptionOrNull()

            assertEquals(reason, refused?.message)
        } finally {
            client.close()
            server.stop()
        }
    }
}

private fun <T> await(block: suspend () -> T): T {
    val latch = CountDownLatch(1)
    var outcome: Result<T>? = null
    block.startCoroutine(object : Continuation<T> {
        override val context = EmptyCoroutineContext
        override fun resumeWith(result: Result<T>) {
            outcome = result
            latch.countDown()
        }
    })
    check(latch.await(30, TimeUnit.SECONDS)) { "timed out waiting for client" }
    return outcome!!.getOrThrow()
}

private fun awaitUntil(condition: () -> Boolean) {
    val deadline = TimeSource.Monotonic.markNow() + 5.seconds
    while (!condition()) {
        check(!deadline.hasPassedNow()) { "condition not met within 5 s" }
        Thread.sleep(50)
    }
}
