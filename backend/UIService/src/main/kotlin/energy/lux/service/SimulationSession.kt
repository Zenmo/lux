package energy.lux.service

import energy.lux.dto.*
import energy.lux.engine.EnergyModel
import energy.lux.engine.GridNode
import energy.lux.engine.actors.EnergyCoop
import energy.lux.engine.gis.GIS_Building
import energy.lux.engine.gis.GIS_Object
import energy.lux.engine.gridconnections.GCHouse
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_ConnectionSizeType
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.engine.optionlists.OL_GISObjectType
import energy.lux.engine.optionlists.OL_GridNodeType
import energy.lux.engine.optionlists.OL_HeatNodeType
import energy.lux.engine.utils.GISUtil
import energy.lux.loader.GISBuilder
import energy.lux.mapper.CapacitySharingMapper
import energy.lux.mapper.CatalogMapper
import energy.lux.mapper.CompanyMapper
import energy.lux.mapper.CustomGcMapper
import energy.lux.mapper.ResultsBuilder
import energy.lux.uiservices.CustomCoop
import energy.lux.uiservices.charts.RegionScenarioExport
import energy.lux.uiservices.capacitysharing.CapacitySharingCatalog
import energy.lux.uiservices.capacitysharing.CapacitySharingEffects
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.CustomSolarfarmAddButton
import energy.lux.uiservices.filters.ValueFilters
import energy.lux.uiservices.inputs.EnergyHubInputs
import energy.lux.uiservices.inputs.InputCatalog
import energy.lux.uiservices.maplayers.BuildYearLayer
import energy.lux.uiservices.maplayers.BuildingTypeLayer
import energy.lux.uiservices.maplayers.EnergyLabelLayer
import energy.lux.uiservices.maplayers.HeatGridLayer
import energy.lux.uiservices.maplayers.HeatStrategyLayer
import energy.lux.uiservices.maplayers.HeatingTypeLayer
import energy.lux.uiservices.maplayers.GridNeighboursLayer
import energy.lux.uiservices.maplayers.ParkingTypeLayer
import energy.lux.uiservices.maplayers.PvProductionLayer
import energy.lux.uiservices.maplayers.GNSupplyAreaLayer
import energy.lux.uiservices.scenarios.ScenarioCurrent
import energy.lux.uiservices.scenarios.TripConfiguration
import energy.lux.uplux.UserScenarioRepository
import java.util.UUID
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.time.Instant
import kotlin.time.toKotlinInstant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Service layer of the API.
 *
 * All calls of the API for a specific [EnergyModel] should go through this class
 * or a subclass of [SimulationSession].
 */
open class SimulationSession @JvmOverloads constructor(
    @JvmField var em: EnergyModel,
    @JvmField var catalog: InputCatalog,
    @JvmField val dataset: String,
    @JvmField val label: String,
    /**
     * Problems the engine ran into while loading this model, which it loaded anyway: codes from
     * [energy.lux.dto.LoadWarnings]. The catalog carries them, so the screen can tell the user.
     */
    @JvmField val loadWarnings: List<String> = emptyList(),
) : AutoCloseable {
    @JvmField var scenarioUUID: String? = ScenarioCurrent.SCENARIO_CURRENT_UUID.toString()

    /**
     * Guards [em]: every read or change of the model in this class takes it, and so does every tick of
     * [liveSimulation], so they never overlap. Fair, so a request waiting for it gets its turn even when
     * the loop ticks without pause.
     */
    private val lock = ReentrantLock(true)
    private var regionScenarioExport: RegionScenarioExport? = null

    private val hiddenDataConnectionIds: Set<String> =
        em.f_getAllGridConnections()
            .filter { it.p_owner?.b_dataIsAccessible == false }
            .mapNotNull { it.p_gridConnectionID }
            .toSet()

    private val liveSimulationHolder = lazy { LiveSimulation(createLiveModel(), lock) }

    /**
     * The live simulation of [em].
     */
    val liveSimulation: LiveSimulation by liveSimulationHolder

    /** 0 to 1, or null when no rapid run is going. Does not take [lock], which the run holds from start to end. */
    val rapidRunProgress_fr: Double?
        get() = em.run {
            if (v_isRapidRun) v_timeStepsElapsed.toDouble() / p_timeParameters.numberOfTimeSteps else null
        }

    /** Overridden in tests, to drive the live simulation without loading a dataset. */
    protected open fun createLiveModel(): LiveModel = EnergyModelLiveModel({ em })

    /**
     * Stop what still runs for this session, so it can be cleaned up once it is let go of: its live simulation
     * holds on to the model while it runs.
     */
    override fun close() {
        // A session whose live simulation was never asked for has none to stop.
        if (liveSimulationHolder.isInitialized()) {
            liveSimulation.close()
        }
    }

    fun markCustom() {
        scenarioUUID = null
    }

    /**
     * Apply a [ValuesRequest] to this session and answer with the recomputed results, or — with
     * [recompute] false — the engine's own slider standings without running the year.
     *
     * A scenario selection applies that scenario's presets first; explicit values apply on top and
     * flip the session to Custom. Every scenario replaces the model — a SerializedScenario IS a
     * deserialized one, and any other is applied on top of the model the hard reset deserialized.
     *
     * A scenario may be applied without the rapid run too. The replacement model has not been run, but it
     * still answers the results of the run before it, because
     * [energy.lux.uiservices.scenarios.SerializedScenario] carries them over. The interface applies a
     * scenario pick this way: the sliders show the scenario's presets, and the rapid run waits for the
     * Calculate button like any other change.
     *
     * [coopId] aims the values at one coop's members instead of the whole model — the same slider ids, a
     * narrower set of connections. Null is the whole area.
     *
     * See [energy.lux.endpoints.ValuesEndpoint].
     */
    @JvmOverloads
    open fun updateValues(
        request: ValuesRequest,
        recompute: Boolean,
        coopId: String? = null,
    ): ValuesResult = lock.withLock {
        val requestedScenarioUUID = request.scenarioUUID
        if (!requestedScenarioUUID.isNullOrBlank()) {
            val uuid = UUID.fromString(requestedScenarioUUID)
            val selected = catalog.scenarios().getScenarioByUUID(uuid)
                ?: throw IllegalArgumentException("Unknown scenarioUUID: $requestedScenarioUUID")
            // Apply first: a saved scenario downloads now, and when that fails the model and its scenario stay.
            em = catalog.applyScenarioByUUID(uuid, em)
            scenarioUUID = selected.scenarioUUID.toString()
        }
        if (request.values.isNotEmpty()) {
            // CATALOGUE order, not the request's: one input's reader counts over what another has just
            // changed (rooftop PV before the home batteries whose denominator is houses-with-PV). The
            // catalogue holds that order; a loop over the request map would not have it.
            for (d in catalog.inputObjects) {
                val value = request.values[d.id()] ?: continue
                catalog.applyValue(em, d.id(), value, coopId)
            }
            markCustom()
        }
        if (!recompute) {
            ValuesResult.Applied(
                ValuesAppliedResponse(
                    scenarioUUID = scenarioUUID,
                    values = catalog.currentValues(em, coopId),
                    ranges = catalog.currentRanges(em, coopId).mapValues { it.value.toList() },
                    disabled = catalog.currentDisabled(em, coopId),
                    shown = catalog.currentShown(em, coopId),
                )
            )
        } else {
            em.f_runRapidSimulation()
            ValuesResult.Recomputed(getResultsData())
        }
    }

    open fun createScenarioExport(name: String, scope: ResultsScopeRequest): ByteArray = lock.withLock {
        val (rapidRunData, gridConnections) = when (scope) {
            is ResultsScopeRequest.Model -> modelScopeCoop()
                ?.let { it.v_rapidRunData to it.f_getMemberGridConnectionsCollectionPointer().toList() }
                ?: (em.rapidRunData to em.f_getActiveGridConnections().toList())
            is ResultsScopeRequest.Connection -> {
                val gridConnection = em.c_gridConnections.firstOrNull { it.p_gridConnectionID == scope.id }
                    ?: throw IllegalArgumentException("unknown gridConnection: ${scope.id}")
                gridConnection.rapidRunData to listOf(gridConnection)
            }
            is ResultsScopeRequest.Coop -> {
                val coop = EnergyHubInputs.getCoopByUid(em, scope.coopId)
                    ?: throw IllegalArgumentException("unknown coop: ${scope.coopId}")
                coop.v_rapidRunData to coop.f_getMemberGridConnectionsCollectionPointer().toList()
            }
            is ResultsScopeRequest.Node -> throw IllegalArgumentException("a scenario export needs the whole area, one connection or a held coop")
        }
        requireNotNull(rapidRunData) { "a scenario export needs a finished rapid run" }
        scenarioExport().f_createExport(name, em, rapidRunData, gridConnections)
    }

    open fun clearScenarioExport(): Unit = lock.withLock {
        scenarioExport().f_clearScenarioExport()
    }

    private fun scenarioExport(): RegionScenarioExport =
        regionScenarioExport ?: RegionScenarioExport().also { regionScenarioExport = it }

    fun savesUserScenarios(): Boolean = catalog.scenarios().hasUserScenarioRepository()

    /**
     * Save the scenarios of the user to [userScenarioRepository] from now on, and add the ones they saved before.
     * Does nothing when a user is logged in already: only one user can log in to a model.
     */
    fun logIn(userScenarioRepository: UserScenarioRepository): Unit = lock.withLock {
        if (savesUserScenarios()) {
            return@withLock
        }
        catalog.scenarios().logIn(userScenarioRepository, em)
    }

    open fun saveScenario(request: SaveScenarioRequest): SaveScenarioResponse = lock.withLock {
        val name = request.name.trim()
        require(name.isNotEmpty()) { "a saved scenario needs a name" }
        if (!catalog.scenarios().hasUserScenarioRepository()) {
            return@withLock SaveScenarioResponse(saved = false, reason = "noUser")
        }
        if (!request.overwrite && catalog.scenarios().getUserSavedScenarioByName(name) != null) {
            return@withLock SaveScenarioResponse(saved = false, exists = true)
        }
        val saved = catalog.scenarios().saveUserScenario(name, em)
            ?: return@withLock SaveScenarioResponse(saved = false, reason = "failed")
        scenarioUUID = saved.scenarioUUID.toString()
        SaveScenarioResponse(
            saved = true,
            scenarioUUID = saved.scenarioUUID.toString(),
            scenarios = catalog.scenariosMetaDataKotlin,
        )
    }

    /**
     * The live simulation as a stream of [LiveDataEvent], for `QUERY /live/data`.
     *
     * The first event carries the history: every retained point at or after the look-back before the
     * current model time, even while the simulation is paused. Every later event carries the points
     * completed since — usually one value per series per tick, several when a tick was slow or a rapid
     * run held the lock. `StateFlow` conflates, so a slow collector never slows the simulation.
     *
     * When the model loops at the end of the year, or is replaced by a scenario, the stream continues
     * from the current model time. It reads the current instant from `J_TimeVariables` rather than
     * comparing counters or model instances.
     *
     * Cancelling the collector is enough cleanup: nothing is registered. The scope is looked up again on
     * every tick, so a group or connection that a scenario removed ends the stream.
     *
     * @throws LiveScopeNotFoundException for a connection, group or transformer this model does not have
     */
    open fun liveData(request: LiveDataRequest): Flow<LiveDataEvent> {
        lock.withLock { liveSource(request.scope) }
        return flow {
            // Null until the first emission: with no cursor, the initial bound still applies.
            var after: Instant? = null
            var lastModel: EnergyModel? = null
            liveSimulation.ticks.collect {
                val event = lock.withLock {
                    val energyModel = em
                    val timeParameters = energyModel.p_timeParameters
                    val source = liveSource(request.scope)
                    val latest = LiveDataReader.latest(source, timeParameters)
                    // The look-back is relative to the model that owns the cursor. A scenario replaces
                    // the model, so the cursor no longer belongs to it: start the new model over.
                    if (energyModel !== lastModel || (latest != null && after?.let { latest < it } == true)) {
                        after = null
                    }
                    val from = if (after == null) {
                        // current model time − look-back; reads the model's own time, so a swap or
                        // loop is picked up without comparing counters
                        energyModel.p_timeVariables.getInstant(timeParameters).toKotlinInstant() - request.lookBackDuration
                    } else {
                        null
                    }
                    val read = LiveDataReader.read(source, timeParameters, request, after, from)
                    read?.also {
                        // The cursor is the model's latest time, so the next read is strictly after it
                        // even when several points were batched into one event.
                        lastModel = energyModel
                        after = LiveDataReader.latest(source, timeParameters)
                    }
                }
                if (event != null) emit(event)
            }
        }
    }

    /**
     * What a live-data scope reads in this session's model. A group the model holds reads its own live data.
     */
    private fun liveSource(scope: LiveDataScope): LiveSource =
        when (scope) {
            is LiveDataScope.Model -> modelScopeCoop()
                ?.let { LiveSource.OwnLiveData(it.v_liveData, liveMembers(it.f_getAllActiveChildMemberGridConnections())) }
                ?: LiveSource.OwnLiveData(em.v_liveData)
            is LiveDataScope.GridConnectionScope -> LiveSource.OwnLiveData(liveGridConnection(scope.gridConnectionId).v_liveData)
            is LiveDataScope.CoopScope -> {
                val coop = EnergyHubInputs.getCoopByUid(em, scope.coopId)
                    ?: throw LiveScopeNotFoundException("unknown coop: ${scope.coopId}")
                LiveSource.OwnLiveData(coop.v_liveData, liveMembers(coop.f_getAllActiveChildMemberGridConnections()))
            }
            is LiveDataScope.GridNodeScope -> {
                val gridNode = em.pop_gridNodes.firstOrNull { it.p_gridNodeID == scope.gridNodeId }
                    ?: throw LiveScopeNotFoundException("unknown grid node: ${scope.gridNodeId}")
                LiveSource.GridNodeLoad(gridNode.data_liveLoad_kW, liveCarrierOf(gridNode))
            }
        }

    private fun liveGridConnection(gridConnectionId: String): GridConnection =
        em.c_gridConnections.firstOrNull { it.p_gridConnectionID == gridConnectionId }
            ?: throw LiveScopeNotFoundException("unknown grid connection: $gridConnectionId")

    /** The connections of a group, each named by its display name, with its id added when two share a name. */
    private fun liveMembers(gridConnections: List<GridConnection>): List<LiveMember> {
        val nameCount = gridConnections.groupingBy { it.displayName }.eachCount()
        return gridConnections.map {
            val name = if ((nameCount[it.displayName] ?: 0) > 1) "${it.displayName} (${it.p_gridConnectionID})" else it.displayName
            LiveMember(it.p_gridConnectionID, name, it.v_liveData)
        }
    }

    /** A transformer streams electricity or heat; the live data knows no other node. */
    private fun liveCarrierOf(gridNode: GridNode): EnergyCarrier =
        when (gridNode.p_energyCarrier) {
            OL_EnergyCarriers.ELECTRICITY -> EnergyCarrier.ELECTRICITY
            OL_EnergyCarriers.HEAT -> EnergyCarrier.HEAT
            OL_EnergyCarriers.METHANE,
            OL_EnergyCarriers.HYDROGEN,
            OL_EnergyCarriers.PETROLEUM_FUEL,
            OL_EnergyCarriers.IRON_POWDER,
            null,
            -> throw IllegalStateException(
                "grid node ${gridNode.p_gridNodeID} carries ${gridNode.p_energyCarrier}, not electricity or heat"
            )
        }

    /**
     * Everything the results column and map draw, for one scope of this session's model as of the last rapid run.
     *
     * Three of the four scopes are the same eight charts over three different rapid-run objects — the whole
     * area's, one connection's, or a coop's over a building's connections. [ResultsBuilder] is the
     * one place those eight are built, so the scopes cannot drift from each other. The fourth, a grid node,
     * has no rapid-run object at all and answers only the blocks its own metering carries — see [nodeResults].
     *
     * Nothing is recomputed at any scope. [lock] is the same guard every write takes
     * around a run, so a read cannot land halfway through one.
     *
     * @throws IllegalArgumentException for an unknown connection or node id, or a coop of fewer than two
     *         connections
     */
    open fun getResultsData(request: ResultsScopeRequest = ResultsScopeRequest.Model): ResultsData =
        when (request) {
            is ResultsScopeRequest.Model -> modelResults()
            is ResultsScopeRequest.Connection -> connectionResults(request.id)
            is ResultsScopeRequest.Coop -> coopResults(request.coopId)
            is ResultsScopeRequest.Node -> nodeResults(request.id)
        }

    /**
     * The whole area, including per-connection and per-node summaries for the map and CSV export. A model that
     * is looked at as one of its coops (see [modelScopeCoop]) shows that coop instead, with the same summaries.
     */
    private fun modelResults(): ResultsData = lock.withLock {
        val modelCoop = modelScopeCoop()
        if (modelCoop?.v_rapidRunData != null) {
            return@withLock coopResultsData(modelCoop, ResultsScope.ModelScope(name = modelCoop.p_actorID), wholeModel = true)
        }
        val rapidRunData = em.rapidRunData
        val timeParameters = em.p_timeParameters
        val timeStep_h = timeParameters?.timeStep_h ?: 0.25
        val netLoad = rapidRunData?.let { builder.netLoadDto(it, timeStep_h) }
        ResultsDataMapper.toResultsData(
            scope = ResultsScope.ModelScope(),
            scenarioUUID = scenarioUUID,
            engineVersion = ENGINE_VERSION,
            timeParameters = builder.timeParametersDto(em),
            kpis = builder.resultsKpis(em),
            yearBalance_kW = rapidRunData?.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)?.timeSeries_kW?.toList(),
            yearBalanceDaily_kW = builder.yearBalanceDailyDto(rapidRunData),
            profiles = rapidRunData?.let { rr -> timeParameters?.let { tp -> builder.profiles(rr, tp) } },
            totals = rapidRunData?.let { rr -> timeParameters?.let { tp -> builder.totals(rr, tp, group = false) } },
            netLoadHeatmap = builder.netLoadHeatmap(rapidRunData?.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY), timeStep_h, netLoad),
            sankey = builder.sankeyDto(rapidRunData),
            netLoad = netLoad,
            co2 = rapidRunData?.let { builder.co2Dto(em, it) },
            costs = rapidRunData?.takeIf { em.avgc_data?.economicAVGC() != null }?.let { builder.areaCostsDto(em, it) },
            gridConnections = em.c_gridConnections.map { builder.gridConnectionSummary(it) }.toTypedArray(),
            gridNodes = em.pop_gridNodes.map { builder.gridNodeSummary(it) }.toTypedArray(),
            buildings = mapObjects().map { builder.buildingSummary(it) }.toTypedArray(),
        )
    }

    /**
     * One grid connection. The eight scope-agnostic blocks over `gc.getRapidRunData()`, plus the KPI block
     * computed off that same object and the connection/total cost pair the original defines only here.
     */
    private fun connectionResults(gridConnectionId: String): ResultsData = lock.withLock {
        val gridConnection = em.c_gridConnections.firstOrNull { it.p_gridConnectionID == gridConnectionId }
            ?: throw IllegalArgumentException("unknown gridConnection: $gridConnectionId")
        val rapidRunData = gridConnection.rapidRunData
            ?: throw IllegalArgumentException("gridConnection has no rapid-run results: $gridConnectionId")
        val timeParameters = em.p_timeParameters
        val timeStep_h = timeParameters?.timeStep_h ?: 0.25
        val netLoad = builder.netLoadDto(rapidRunData, timeStep_h)

        ResultsDataMapper.toResultsData(
            scope = ResultsScope.ConnectionScope(gridConnectionId, gridConnection.displayName, rapidRunData.connectionMetaData?.connectionSizeType?.let { it == OL_ConnectionSizeType.LARGE_CONNECTION }),
            scenarioUUID = scenarioUUID,
            engineVersion = ENGINE_VERSION,
            timeParameters = builder.timeParametersDto(em),
            kpis = builder.rapidRunResultsKpis(rapidRunData),
            yearBalance_kW = rapidRunData.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)?.timeSeries_kW?.toList(),
            yearBalanceDaily_kW = builder.yearBalanceDailyDto(rapidRunData),
            profiles = timeParameters?.let { builder.profiles(rapidRunData, it) },
            totals = timeParameters?.let { builder.totals(rapidRunData, it, group = false) },
            netLoadHeatmap = builder.netLoadHeatmap(
                rapidRunData.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY),
                timeStep_h,
                netLoad,
                household = gridConnection is GCHouse,
            ),
            sankey = builder.sankeyDto(rapidRunData),
            netLoad = netLoad,
            co2 = builder.co2Dto(em, rapidRunData),
            costs = builder.gcCostsDto(em, rapidRunData, builder.currentSituationOf(gridConnection), gridConnection),
        )
    }

    /**
     * The same totals for a coop this session holds — an energy hub, a committed map filter or a selected
     * building — named by its id. Nothing is built and nothing is removed: the selection stands, so its coop stands, and
     * `f_updateActiveAssetsMetaData` has been keeping it current.
     *
     * @throws IllegalArgumentException when this session holds no coop by that id — a selection the
     *     interface still believes in after a clear
     */
    private fun coopResults(coopId: String): ResultsData = lock.withLock {
        val coop = EnergyHubInputs.getCoopByUid(em, coopId)
            ?: throw IllegalArgumentException("unknown coop: $coopId")
        val members = coop.f_getMemberGridConnectionsCollectionPointer().toList()
        require(members.size >= 2) {
            "energy coop needs at least 2 grid connections, got ${members.size}"
        }
        val scope = ResultsScope.CoopScope(
            id = coopId,
            memberIds = members.map { it.p_gridConnectionID }.toTypedArray(),
            energyHub = CustomCoop.isEnergyHub(coop),
        )
        coopResultsData(coop, scope, wholeModel = false)
    }

    /**
     * The coop the whole model is looked at as, when the project made one (EnergyCoop.p_isModelScope): the
     * results, live data and export of the whole model then show that coop instead of the area. Null otherwise.
     */
    private fun modelScopeCoop(): EnergyCoop? = em.pop_energyCoops.firstOrNull { it.p_isModelScope }

    /**
     * The results of a coop, as its own scope or as the whole model. The whole model also carries the summaries
     * of every connection, node and building for the map, and no group contract.
     */
    private fun coopResultsData(coop: EnergyCoop, scope: ResultsScope, wholeModel: Boolean): ResultsData {
        val members = coop.f_getMemberGridConnectionsCollectionPointer().toList()
        val rapidRunData = coop.v_rapidRunData
        val timeParameters = em.p_timeParameters
        val timeStep_h = timeParameters?.timeStep_h ?: 0.25
        val netLoad = builder.netLoadDto(rapidRunData, timeStep_h)

        return ResultsDataMapper.toResultsData(
            scope = scope,
            scenarioUUID = scenarioUUID,
            engineVersion = ENGINE_VERSION,
            timeParameters = builder.timeParametersDto(em),
            kpis = builder.rapidRunResultsKpis(rapidRunData),
            yearBalance_kW = rapidRunData.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)?.timeSeries_kW?.toList(),
            yearBalanceDaily_kW = builder.yearBalanceDailyDto(rapidRunData),
            // Connection by connection, only those that are switched on: the others take no part in the year.
            profiles = timeParameters?.let { builder.profiles(rapidRunData, it, coop.f_getAllActiveChildMemberGridConnections()) },
            totals = timeParameters?.let { builder.totals(rapidRunData, it, group = true) },
            netLoadHeatmap = builder.netLoadHeatmap(rapidRunData.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY), timeStep_h, netLoad),
            sankey = builder.sankeyDto(rapidRunData),
            netLoad = netLoad,
            co2 = builder.co2Dto(em, rapidRunData),
            costs = if (scope is ResultsScope.CoopScope && scope.energyHub) {
                builder.energyHubCostsDto(em, coop, members, builder.currentSituationOf(coop, members))
            } else if (!wholeModel || em.avgc_data?.economicAVGC() != null) {
                builder.groupCostsDto(em, coop, members, builder.currentSituationOf(coop, members))
            } else {
                null
            },
            groupContract = if (wholeModel) null else timeParameters?.let { builder.groupContract(coop, it) },
            gridConnections = if (wholeModel) em.c_gridConnections.map { builder.gridConnectionSummary(it) }.toTypedArray() else emptyArray(),
            gridNodes = if (wholeModel) em.pop_gridNodes.map { builder.gridNodeSummary(it) }.toTypedArray() else emptyArray(),
            buildings = if (wholeModel) mapObjects().map { builder.buildingSummary(it) }.toTypedArray() else emptyArray(),
        )
    }

    /**
     * One transformer/station — the scope that is not like the other three.
     *
     * A [GridNode] has no `J_RapidRunData`: its rapid-run results are its own fields, so the eight blocks
     * the other scopes share cannot be built for it at all. Three of them have a node equivalent, and this
     * builds exactly those:
     *
     *  - `yearBalance_kW`, the node's own chronological balance accumulator (`+` offtake, `−` feed-in, the
     *    same convention as the model's). The results column draws it as the net import/export line, and it
     *    is why a node has only that reading: metering happens AT the node, so there is no
     *    production/consumption split behind it to draw the other one from.
     *  - `netLoad`, the duration curves off that same accumulator, with the transformer's physical capacity
     *    as the envelope — see [ResultsBuilder.nodeResultsLoadDto].
     *  - `co2`, the emissions of the offtake in that same accumulator, in the node's own carrier.
     *
     * The profiles and the heatmap are read off that same balance: the net line around the node's own peaks,
     * and no consumption or production, because there is none behind a metering point to tell apart.
     *
     * The other blocks are not emitted as zeros: [ResultsScope.notApplicable] names them, so the column
     * strikes those charts through.
     *
     * The scope also names everything below the node: the stations at every level under it, and the
     * connections they feed that are switched on. The map lights those up while the node is selected.
     *
     * Nothing is recomputed and nothing in the model moves — unlike the coop scope, this reads fields in
     * place, and `J_LoadDurationCurves` copies before sorting.
     */
    private fun nodeResults(gridNodeId: String): ResultsData = lock.withLock {
        val gridNode = em.pop_gridNodes.firstOrNull { it.p_gridNodeID == gridNodeId }
            ?: throw IllegalArgumentException("unknown gridNode: $gridNodeId")
        val timeParameters = em.p_timeParameters
        val carrier = if (gridNode.p_energyCarrier == OL_EnergyCarriers.HEAT) OL_EnergyCarriers.HEAT else OL_EnergyCarriers.ELECTRICITY
        val scope = ResultsScope.NodeScope(
            id = gridNodeId,
            nodeType = (gridNode.p_nodeType ?: gridNode.p_heatNodeType)?.toString(),
            carrier = carrier.toString(),
            downstreamGridNodeIds = gridNode.f_getLowerLVLConnectedGridNodes()
                .mapNotNull { it.p_gridNodeID }
                .toTypedArray(),
            downstreamGridConnectionIds = gridNode.f_getAllLowerLVLConnectedGridConnections()
                .filter { it.v_isActive }
                .mapNotNull { it.p_gridConnectionID }
                .toTypedArray(),
        )
        val netLoad = timeParameters?.let { builder.nodeResultsLoadDto(gridNode, it) }
        ResultsDataMapper.toResultsData(
            scope = scope,
            scenarioUUID = scenarioUUID,
            engineVersion = ENGINE_VERSION,
            timeParameters = builder.timeParametersDto(em),
            yearBalance_kW = builder.nodeYearBalanceDto(gridNode),
            yearBalanceDaily_kW = builder.nodeYearBalanceDailyDto(gridNode),
            profiles = timeParameters?.let { builder.nodeProfiles(gridNode, it) },
            netLoadHeatmap = builder.nodeNetLoadHeatmap(gridNode, timeParameters?.timeStep_h ?: 0.25, netLoad),
            netLoad = netLoad,
            co2 = builder.nodeCo2Dto(em, gridNode),
        )
    }

    /**
     * The hub configurator's control metadata and contract state.
     *
     * See [energy.lux.endpoints.CapacitySharingGetEndpoint].
     */
    open fun getCapacitySharing(): CapacitySharingState = lock.withLock {
        CapacitySharingMapper.state(em)
    }

    /**
     * The hub configurator's ONE action that changes the model: run the ported contract steps exactly
     * as the source runs them, then ONE `f_runRapidSimulation`, then the fresh state.
     *
     * See [energy.lux.endpoints.CapacitySharingPostEndpoint]. Like a contract in the source, this is
     * NOT undone: it stays on both connections until [clearCapacitySharingContracts]. The session
     * scenario flips to `Custom`, as both source ActionCodes end in `f_setScenarioToCustom`.
     *
     * @throws IllegalArgumentException for a missing or unknown connection id
     * @throws IllegalStateException for a missing connection, a connection picked twice (the source
     * itself guards here) or an invalid radio index
     * @throws CapacityCheckFailedException when the sender's capacity does not fit (answered 422)
     */
    open fun createCapacitySharingContract(request: CapacitySharingRequest): CapacitySharingMutation =
        lock.withLock {
            val receiving = CapacitySharingCatalog.requireGc(em, request.receivingId)
            val sending = CapacitySharingCatalog.requireGc(em, request.sendingId)
            val arrays = CapacitySharingEffects.constructCapacitySharingArrays(
                request.weekStart_h, request.weekEnd_h, request.weekCapacity_kW,
                request.weekendDistinction,
                request.weekendStart_h, request.weekendEnd_h, request.weekendCapacity_kW,
            )
            val check = CapacitySharingEffects.checkCapacitySharingContract(
                receiving, sending, request.deliveryOrFeedin, arrays[0], arrays[1],
            )
            if (!check.ok()) {
                throw CapacityCheckFailedException(
                    check.message() ?: "contract does not fit",
                    check.reason(),
                    check.sender(),
                    check.requested_kW(),
                )
            }
            CapacitySharingEffects.setCapacitySharingContract(
                em, receiving, sending, request.deliveryOrFeedin, arrays[0], arrays[1],
            )
            val contract = CapacitySharingContract(
                receivingId = receiving.p_gridConnectionID,
                sendingId = sending.p_gridConnectionID,
                deliveryOrFeedin = request.deliveryOrFeedin,
                mode = CapacitySharingEffects.DELIVERY_OR_FEEDIN_OPTIONS[request.deliveryOrFeedin],
                weekendDistinction = request.weekendDistinction,
                weekCapacities_kW = arrays[0].toList(),
                weekendCapacities_kW = arrays[1].toList(),
            )
            markCustom()
            em.f_runRapidSimulation()
            CapacitySharingMutation(
                state = CapacitySharingMapper.state(em),
                contract = contract,
                results = getResultsData(),
            )
        }

    /**
     * Remove every capacity-sharing contract, then one recompute.
     *
     * See [energy.lux.endpoints.CapacitySharingPostEndpoint].
     */
    open fun clearCapacitySharingContracts(): CapacitySharingMutation = lock.withLock {
        CapacitySharingEffects.removeAllCapacitySharingContracts(em)
        markCustom()
        em.f_runRapidSimulation()
        CapacitySharingMutation(
            state = CapacitySharingMapper.state(em),
            results = getResultsData(),
        )
    }

    open fun getCustomGcs(id: String? = null): CustomGcResponse = lock.withLock {
        customGcResponse(id)
    }

    open fun mutateCustomGcs(request: CustomGcRequest): CustomGcResponse = lock.withLock {
        val customGc = catalog.mainInterface().electricity().customGc()
        if (request.action == "check") {
            // Only looks at the drawn shape: the model stays as it is.
            return@withLock customGcResponse(null).copy(shapeProblem = CustomSolarfarmAddButton.shapeProblem(ringOf(request)))
        }
        var touchedId: String? = null
        var applied: List<String> = emptyList()
        when (request.action) {
            "add" -> touchedId = addCustomGc(request)
            "remove" -> {
                val id = request.id ?: throw IllegalArgumentException("remove needs an id")
                val gridConnection = CustomGcUtil.find(em, id)
                    ?: throw IllegalArgumentException("not a custom energy asset: $id")
                customGc.removeButton().effect().apply(em, 0.0, listOf(gridConnection))
            }
            "removeAll" -> customGc.removeAllButton().effect().apply(em, 0.0, CustomGcUtil.list(em))
            "apply" -> {
                val id = request.id ?: throw IllegalArgumentException("apply needs an id")
                val gridConnection = CustomGcUtil.find(em, id)
                    ?: throw IllegalArgumentException("not a custom energy asset: $id")
                applied = request.values.filter { (inputId, value) ->
                    customGc.applyValue(em, gridConnection, inputId, value)
                }.keys.toList()
                touchedId = id
            }
            else -> throw IllegalArgumentException(
                "unknown action: ${request.action} (use add|remove|removeAll|apply|check)"
            )
        }
        markCustom()
        customGcResponse(touchedId).copy(applied = applied)
    }

    private fun addCustomGc(request: CustomGcRequest): String {
        val gridNodeId = request.gridNodeId
            ?: throw IllegalArgumentException("add needs a gridNodeId — the transformer to connect to")
        val customGc = catalog.mainInterface().electricity().customGc()
        val gridConnection = when (OL_GISObjectType.entries.firstOrNull { it.name == request.kind }) {
            OL_GISObjectType.SOLARFARM -> customGc.solarfarmAddButton().effect().apply(em, ringOf(request), gridNodeId)
            OL_GISObjectType.WINDFARM -> customGc.windfarmAddButton().effect().apply(em, pointOf(request), gridNodeId)
            OL_GISObjectType.BATTERY -> customGc.batteryAddButton().effect().apply(em, pointOf(request), gridNodeId)
            else -> throw IllegalArgumentException(
                "unknown kind: ${request.kind} (use SOLARFARM|WINDFARM|BATTERY)"
            )
        }
        return gridConnection.p_gridConnectionID
    }

    private fun ringOf(request: CustomGcRequest): DoubleArray =
        request.polygon
            .filter { it.size >= 2 }
            .flatMap { listOf(it[0], it[1]) }
            .toDoubleArray()

    private fun pointOf(request: CustomGcRequest): DoubleArray =
        doubleArrayOf(requireLat(request), requireLon(request))

    private fun requireLat(request: CustomGcRequest): Double =
        request.lat ?: throw IllegalArgumentException("adding a ${request.kind} needs lat/lon")

    private fun requireLon(request: CustomGcRequest): Double =
        request.lon ?: throw IllegalArgumentException("adding a ${request.kind} needs lat/lon")

    private fun customGcResponse(id: String?): CustomGcResponse {
        val customGc = catalog.mainInterface().electricity().customGc()
        val settings = id?.let {
            val gridConnection = CustomGcUtil.find(em, it)
                ?: throw IllegalArgumentException("not a custom energy asset: $it")
            CustomGcMapper.toSettings(em, gridConnection, customGc)
        }
        return CustomGcResponse(
            scenarioUUID = scenarioUUID,
            minCorners = CustomSolarfarmAddButton.MIN_POLYGON_VERTICES,
            settings = settings,
        )
    }

    /**
     * The per-company control catalogue of one grid connection.
     *
     * See [energy.lux.endpoints.CompanyGetEndpoint].
     *
     * @throws IllegalArgumentException for a blank id ("missing id parameter") or an id this dataset
     * does not carry ("unknown gridConnection: ...").
     */
    open fun getCompany(id: String): CompanyResponse = lock.withLock {
        if (id.isBlank()) throw IllegalArgumentException("missing id parameter")
        val gridConnection = em.c_gridConnections.firstOrNull { it.p_gridConnectionID == id }
            ?: throw IllegalArgumentException("unknown gridConnection: $id")
        CompanyMapper.toResponse(catalog.company(), em, gridConnection)
    }

    /**
     * Apply ONE change to one company connection — a control value or a trip configuration — and return the
     * re-read catalogue. No rapid run here: both screens run it through [updateValues].
     *
     * See [energy.lux.endpoints.CompanyPostEndpoint].
     */
    open fun updateCompany(request: CompanyRequest): CompanyUpdateResponse = lock.withLock {
        val id = request.id
        if (id.isNullOrBlank()) throw IllegalArgumentException("missing id parameter")
        val gridConnection = em.c_gridConnections.firstOrNull { it.p_gridConnectionID == id }
            ?: throw IllegalArgumentException("unknown gridConnection: $id")

        val inputId = request.inputId
        val tripConfig = request.tripConfig
        var tripResult: TripConfigResult? = null
        when {
            inputId != null && tripConfig == null -> {
                val value = request.value ?: throw IllegalArgumentException("$inputId has no value")
                if (catalog.company().applyValue(em, inputId, value, gridConnection)) markCustom()
            }
            tripConfig != null && inputId == null -> tripResult = applyTripConfig(gridConnection, tripConfig)
            else -> throw IllegalArgumentException("send one change per request: an inputId with its value, or a tripConfig")
        }

        CompanyUpdateResponse(
            company = CompanyMapper.toResponse(catalog.company(), em, gridConnection),
            appliedTripConfig = tripResult,
        )
    }

    private fun applyTripConfig(
        gridConnection: GridConnection,
        tripConfig: TripConfigRequest,
    ): TripConfigResult {
        if (tripConfig.reset == true) {
            val changed = TripConfiguration.resetToOriginal(em, gridConnection)
            if (changed > 0) markCustom()
            return TripConfigResult(action = "reset", vehiclesChanged = changed)
        }
        val type = energy.lux.engine.optionlists.OL_VehicleType.valueOf(
            (tripConfig.vehicleType ?: throw IllegalArgumentException("tripConfig.vehicleType is required"))
                .uppercase()
        )
        val rows = tripConfig.matrix
            ?: throw IllegalArgumentException("tripConfig.matrix must be a 7 x 24 array of booleans")
        if (rows.size != TripConfiguration.DAYS || rows.any { it.size != TripConfiguration.HOURS }) {
            throw IllegalArgumentException("tripConfig.matrix must be a 7 x 24 array of booleans")
        }
        val matrix = Array(TripConfiguration.DAYS) { d -> BooleanArray(TripConfiguration.HOURS) { h -> rows[d][h] } }
        val km = tripConfig.weeklyTravelDistance_km ?: 0.0
        val dailyDistinction = tripConfig.dailyDistinction ?: false
        val days = tripConfig.activeDays
        val activeDays = if (days.isNullOrEmpty()) {
            energy.lux.engine.optionlists.OL_Days.entries.toSet()
        } else {
            days.map {
                energy.lux.engine.optionlists.OL_Days.valueOf(it.uppercase())
            }.toSet()
        }
        val changed = TripConfiguration.confirm(em, gridConnection, type, matrix, km, dailyDistinction, activeDays)
        markCustom()
        return TripConfigResult(
            action = "confirm",
            vehicleType = type.toString(),
            vehiclesChanged = changed,
            weeklyTravelDistance_km = km,
        )
    }

    /**
     * The tab -> group -> slider document, for one scope.
     *
     * [coopId] asks for one coop's version of it: the same sliders, read over that coop's members. That is
     * `UI_EnergyHub.f_initializeEnergyHubTabs`, which hands its own `UI_Tabs` the hub's coop where the main
     * screen hands it the model. Null is the whole area.
     *
     * See [energy.lux.endpoints.CatalogEndpoint].
     */
    @JvmOverloads
    open fun getCatalog(coopId: String? = null): CatalogResponse = lock.withLock {
        // Only the HUB's coop shortens the rail. A committed map filter has a coop too, but a filter is a
        // way of looking at the model, so it keeps every page.
        val coop = customCoop()
        val isEnergyHub = coopId != null && coop != null && coop.p_uid == coopId && CustomCoop.isEnergyHub(coop)
        CatalogMapper.toResponse(catalog, em, coopId, scenarioUUID, isEnergyHub)
            .copy(loadWarnings = loadWarnings)
    }

    // ------------------------------------------------------------------ the energy hub
    /**
     * How a hub is built and read.
     *
     * Made once, with the model, and never made again. It holds nothing of its own, so there is nothing in
     * it that a scenario press could make stale. It lives here rather than in [catalog] because a hub is
     * not a category of inputs: it serves no sliders, only a narrower set of connections for the ones the
     * main screen already has.
     */
    @JvmField val energyHub: EnergyHubInputs = EnergyHubInputs()

    /**
     * The one CUSTOM coop the model carries, or null when it carries none.
     *
     * Nothing about it is stored here. The engine is asked every time.
     *
     * A model can hold several coops. The ones from the dataset describe real cooperatives and are left
     * alone. A custom coop is one built for a selection a user made, and it carries the name
     * `CustomCoop.ACTOR_ID`. There is at most one, because every path that makes one takes the
     * previous one off first.
     */
    private fun customCoop(): EnergyCoop? =
        em.pop_energyCoops.firstOrNull { it.p_actorID == CustomCoop.ACTOR_ID }

    /**
     * Take the custom coop off the model, if there is one.
     *
     * Called before every path that makes a new one, so two can never stand at the same time. A coop left
     * standing is also one that every later `f_updateActiveAssetsMetaData` keeps refreshing.
     *
     * What the sliders already did to the model stays. A coop is a scope, not a container, so unbinding its
     * members leaves their assets alone.
     */
    open fun removeCustomCoop(): Unit = lock.withLock {
        val coop = customCoop() ?: return@withLock
        em.f_removeEnergyCoop(coop, em.p_timeParameters, em.p_timeVariables)
        em.c_actors.remove(coop)
    }

    /**
     * Commit a selection — a map filter's, or the connections of a selected building — so it stands as a coop:
     * the previous coop comes off and a new one goes on, because a selection that changed is a different set of
     * connections, not an edited one.
     *
     * The membership check is deliberately not shared with
     * [energy.lux.uiservices.inputs.EnergyHubInputs.configure] — the two refuse for the same reasons today,
     * but a hub and a filter are different selections and nothing says they stay in step.
     *
     * @return the id the interface then names this selection by
     * @throws IllegalArgumentException for an unknown connection or fewer than two of them
     */
    open fun configureCustomCoop(ids: List<String>): String = lock.withLock {
        val byId = em.f_getAllGridConnections().associateBy { it.p_gridConnectionID }
        val members = ids.distinct().map {
            byId[it] ?: throw IllegalArgumentException("unknown gridConnection: $it")
        }
        require(members.size >= 2) {
            "a coop needs at least 2 grid connections, got ${members.size}"
        }
        // The old coop comes off first, so the model never carries two.
        removeCustomCoop()
        em.f_addEnergyCoop(ArrayList(members), em.p_timeParameters, CustomCoop.ACTOR_ID).p_uid
    }

    /** See [energy.lux.endpoints.EnergyHubGetEndpoint]. */
    open fun getEnergyHub(): EnergyHubState = lock.withLock { energyHubState() }

    open fun getCoops(): CoopList = lock.withLock {
        CoopList(
            coops = em.pop_energyCoops.filter { it.p_actorID != CustomCoop.ACTOR_ID }.map { coop ->
                CoopSummary(
                    coopId = coop.p_uid,
                    actorId = coop.p_actorID,
                    memberIds = coop.f_getMemberGridConnectionsCollectionPointer().map { it.p_gridConnectionID },
                )
            },
        )
    }

    /**
     * Put a hub together from the connections a user picked. Re-configuring replaces the previous hub; the
     * values already in the model stay where they are, since a hub is a VIEW on the model, not a copy of it.
     *
     * @throws IllegalArgumentException for an unknown connection or fewer than two of them
     */
    open fun configureEnergyHub(ids: List<String>): EnergyHubState = lock.withLock {
        // The old coop comes off first, so the model never carries two. That does mean a refused hub takes
        // the previous one down with it, which is the price of the one-coop rule.
        removeCustomCoop()
        energyHub.configure(em, ids)
        energyHubState()
    }

    /**
     * Take the hub down, and its coop with it — a coop left standing is one every later
     * `f_updateActiveAssetsMetaData` keeps refreshing, and they would pile up across a session.
     *
     * **The model keeps whatever the hub's sliders did to it.** A coop is a SCOPE, not a container: the
     * effects wrote to the member connections themselves, so removing the coop unbinds the members
     * (`c_parentCoops`) without touching their assets. A user who raised rooftop PV inside a hub and then
     * closed the hub sees that PV in the area totals, which is the point — the hub was a way of aiming the
     * same sliders at fewer connections, not a sandbox.
     *
     * Only ever because the interface asked; a model swap no longer needs it.
     */
    open fun clearEnergyHub(): EnergyHubState = lock.withLock {
        removeCustomCoop()
        energyHubState()
    }

    private fun energyHubState(): EnergyHubState {
        val coop = customCoop() ?: return EnergyHubState()
        if (!CustomCoop.isEnergyHub(coop)) {
            return EnergyHubState()   // the custom coop belongs to a map filter, not to a hub
        }
        return EnergyHubState(coopId = coop.p_uid)
    }

    /** See [energy.lux.endpoints.GeoEndpoint]. */
    open fun getGeo(): GeoResponse = lock.withLock {
        geoPayload()
    }

    /** See [energy.lux.endpoints.Buildings3dEndpoint]. */
    open fun getBuildings3d(): Buildings3dResponse = lock.withLock {
        buildings3dPayload()
    }

    /** See [energy.lux.endpoints.AssetDataEndpoint]. */
    open fun getAssetData(): AssetDataResult = lock.withLock {
        assetDataPayload()
    }

    /** See [energy.lux.endpoints.FilterMatchesEndpoint]. */
    open fun getFilterMatches(filter: ValueFilter, threshold: Double): FilterMatchesResponse = synchronized(this) {
        FilterMatchesResponse(ValueFilters.matchingIds(em, filter, threshold))
    }

    /**
     * What is installed, per building and per grid connection. It lists the buildings `/geo` draws and the
     * connections that are switched on, and reads the model as it is now, so it needs no year run.
     */
    private fun assetDataPayload(): AssetDataResponse {
        val buildings = mapObjects().map { b ->
            BuildingAssetData(
                id = b.p_id,
                installedPVPower_kW = PvProductionLayer.installedOf(b),
                buildingType = BuildingTypeLayer.of(b),
                energyLabel = EnergyLabelLayer.worstOf(b),
                buildYear = BuildYearLayer.oldestOf(b),
                parkingSpaceType = ParkingTypeLayer.of(b),
                gridLoopId = GridNeighboursLayer.loopIdOf(em, b),
                supplyAreaIds = supplyAreaIdsOf { GNSupplyAreaLayer.nodeIdOf(em, b, it) },
                heatingType = HeatingTypeLayer.of(b),
                heatGridIds = HeatGridLayer.idsOf(em, b),
                heatStrategy = HeatStrategyLayer.of(b),
            )
        }
        val gridConnections = em.c_gridConnections.map { gc ->
            GridConnectionAssetData(
                id = gc.p_gridConnectionID,
                installedPVPower_kW = gc.f_getInstalledPVPower_kW(),
                gridLoopId = GridNeighboursLayer.loopIdOf(em, gc),
            )
        }
        val gridNodes = em.pop_gridNodes.map { node ->
            GridNodeAssetData(
                id = node.p_gridNodeID,
                gridLoopId = GridNeighboursLayer.loopIdOf(em, node),
                supplyAreaIds = supplyAreaIdsOf { GNSupplyAreaLayer.nodeIdOf(em, node, it) },
                heatGridIds = HeatGridLayer.idsOf(em, node),
            )
        }
        return AssetDataResponse(buildings = buildings, gridConnections = gridConnections, gridNodes = gridNodes)
    }

    private fun supplyAreaIdsOf(nodeIdOf: (OL_GridNodeType) -> String?): SupplyAreaIds =
        SupplyAreaIds(
            lvlv = nodeIdOf(OL_GridNodeType.LVLV),
            mvlv = nodeIdOf(OL_GridNodeType.MVLV),
            mvmv = nodeIdOf(OL_GridNodeType.MVMV),
            hvmv = nodeIdOf(OL_GridNodeType.HVMV),
            hvhv = nodeIdOf(OL_GridNodeType.HVHV),
        )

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
        b.p_showOnMap && b.c_containedGridConnections.any { it.v_isActive }

    private fun mapObjects(): List<GIS_Object> {
        val out = ArrayList<GIS_Object>()
        for (b: GIS_Building in em.pop_GIS_Buildings) {
            if (isDrawn(b)) {
                out.add(b)
            }
        }
        for (gisObject in drawnGisObjects().keys) {
            if (gisObject.p_id != null) {
                out.add(gisObject)
            }
        }
        return out
    }

    private fun drawnGisObjects(): Map<GIS_Object, List<GridConnection>> {
        val connectionsOf = LinkedHashMap<GIS_Object, ArrayList<GridConnection>>()
        for (gc: GridConnection in em.c_gridConnections) {
            for (gisObject in assetShapes(gc)) {
                connectionsOf.getOrPut(gisObject) { ArrayList() }.add(gc)
            }
        }
        return connectionsOf
    }

    private fun gisObjects(): List<GeoGisObject> =
        drawnGisObjects().map { (gisObject, connections) ->
            GeoGisObject(
                id = gisObject.p_id,
                type = gisObject.p_GISObjectType?.toString(),
                annotation = gisObject.p_annotation,
                lat = gisObject.p_latitude,
                lon = gisObject.p_longitude,
                polygon = polygonRing(gisObject.p_GISRegion_coords, gisObject.p_GISObjectType),
                gridConnectionIds = connections.map { it.p_gridConnectionID },
                dataAccessible = dataAccessible(connections),
            )
        }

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
        // A grid node is on the map through its GIS object: the place is the object's, and so is the shape
        // when a project gave it one. Without a shape the map draws the grid node itself.
        val nodes = ArrayList<GeoGridNode>()
        for (obj: GIS_Object in em.pop_GIS_Objects) {
            if (obj.p_GISObjectType != OL_GISObjectType.GRIDNODE) continue
            if (!obj.p_showOnMap) continue
            if (obj.p_latitude == 0.0 && obj.p_longitude == 0.0) continue
            val ring = polygonRing(obj.p_GISRegion_coords, obj.p_GISObjectType)
            for (n: GridNode in obj.containedGridNodes) {
                if ((n.p_heatNodeType == OL_HeatNodeType.DISTRIBUTION || n.p_heatNodeType == OL_HeatNodeType.TRANSPORT)
                    && !hasConnectedGridConnections(n)
                ) {
                    continue
                }
                nodes.add(
                    GeoGridNode(
                        id = n.p_gridNodeID,
                        type = (n.p_nodeType ?: n.p_heatNodeType)?.toString(),
                        lat = obj.p_latitude,
                        lon = obj.p_longitude,
                        parentId = n.p_parentNodeID,
                        polygon = ring,
                        dataAccessible = dataAccessible(activeConnectionsBelow(n)),
                    ),
                )
            }
        }
        val conns = ArrayList<GeoConnection>()
        for (gc: GridConnection in em.c_gridConnections) {
            if (!isOnMap(gc)) continue
            val shapes = assetShapes(gc)
            conns.add(
                GeoConnection(
                    id = gc.p_gridConnectionID,
                    scope = gc.getScope()?.toString(),
                    lat = gc.p_latitude,
                    lon = gc.p_longitude,
                    parentId = gc.p_parentNodeElectricID ?: gc.p_parentNodeHeatID,
                    regionId = regionOfGc[gc.p_gridConnectionID],
                    gisType = shapes.firstOrNull()?.p_GISObjectType?.toString(),
                    active = if (shapes.isEmpty()) null else gc.v_isActive,
                    name = gc.displayName,
                    custom = CustomGcUtil.kindOf(gc) != null,
                    dataAccessible = dataAccessible(listOf(gc)),
                ),
            )
        }
        return GeoResponse(
            gridNodes = nodes,
            connections = conns,
            buildings = buildingPolygons(),
            regions = regions,
            parkingSpaces = parkingSpaces(),
            cables = cables(),
            gisObjects = gisObjects(),
        )
    }

    private fun hasConnectedGridConnections(node: GridNode): Boolean =
        node.c_connectedGridConnections.isNotEmpty()
            || node.c_connectedGridNodes.any { hasConnectedGridConnections(it) }

    private fun activeConnectionsBelow(node: GridNode): List<GridConnection> =
        node.c_connectedGridConnections.filter { it.v_isActive } +
            node.c_connectedGridNodes.flatMap { activeConnectionsBelow(it) }

    private fun dataAccessible(connections: Collection<GridConnection>): Boolean =
        connections.size >= MIN_GROUP_WITH_HIDDEN_DATA
            || connections.none { it.p_gridConnectionID in hiddenDataConnectionIds }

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
            if (!obj.p_showOnMap) continue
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
            region.p_showOnMap
                && region.p_GISObjectType in listOf(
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
                    dataAccessible = dataAccessible(b.c_containedGridConnections.filter { it.v_isActive }),
                ),
            )
        }
        return out
    }

    /**
     * Whether the loader gave a connection anything for the map: a building, a shape or another map object. One
     * without, such as a slider's own connection, stays off the map but still counts in the results.
     */
    private fun isOnMap(gc: GridConnection): Boolean = gc.c_connectedGISObjects.isNotEmpty()

    /**
     * The map objects that make a connection a loose asset on the map. One without a shape counts too: the
     * map then draws the asset itself around its position.
     */
    private fun assetShapes(gc: GridConnection): List<GIS_Object> {
        val out = ArrayList<GIS_Object>()
        for (obj in gc.c_connectedGISObjects) {
            if (!obj.p_showOnMap) continue
            val type = obj.p_GISObjectType ?: continue
            if (type in ASSET_SHAPES) out.add(obj)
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

    /**
     * The cables the loader made. A cable can be stored in several pieces, and the map gets all of them.
     * A cable without a readable line is left out: the map has nothing to draw for it.
     */
    private fun cables(): List<GeoCable> {
        val out = ArrayList<GeoCable>()
        for (obj: GIS_Object in em.pop_GIS_Objects) {
            if (!obj.p_showOnMap) continue
            val type = obj.p_GISObjectType
            if (type !in CABLE_TYPES) continue
            val lines = cableLines(obj.p_GISRegion_coords, type)
            if (lines.isEmpty()) continue
            out.add(GeoCable(id = obj.p_id, type = type.toString(), lines = lines))
        }
        return out
    }

    /** Every piece of a cable as `[lat, lon]` pairs. Each bracketed list of points in the text is one piece. */
    private fun cableLines(wkt: String?, type: OL_GISObjectType): List<List<List<Double>>> {
        if (wkt.isNullOrBlank()) return emptyList()
        return CABLE_PIECE.findAll(wkt)
            .mapNotNull { piece -> polygonRing("LineString (${piece.groupValues[1].trim()})", type) }
            .filter { it.size >= 2 }
            .toList()
    }

    private companion object {
        val builder = ResultsBuilder()

        /** The engine build that every results answer reports. */
        const val ENGINE_VERSION = "zero-headless-phase2"

        /** The smallest group of connections whose total may include a company whose data is hidden. */
        const val MIN_GROUP_WITH_HIDDEN_DATA = 1000

        private val ASSET_SHAPES = setOf(
            OL_GISObjectType.CHARGER,
            OL_GISObjectType.SOLARFARM,
            OL_GISObjectType.WINDFARM,
            OL_GISObjectType.BATTERY,
            OL_GISObjectType.ELECTROLYSER,
            OL_GISObjectType.DIESEL_GEN,
            OL_GISObjectType.METHANE_GEN,
            OL_GISObjectType.FUEL_CELL,
            OL_GISObjectType.DISTRICTHEATING,
            OL_GISObjectType.NEIGHBOURHOOD,
        )

        private val CABLE_TYPES = setOf(
            OL_GISObjectType.LV_CABLE,
            OL_GISObjectType.MV_CABLE,
        )

        /** One bracketed list of points: the innermost brackets in the text of a line. */
        private val CABLE_PIECE = Regex("""\(([^()]+)\)""")
    }
}

/**
 * Which scope a results read is for. A sealed type rather than a string plus two nullable parameters, so a
 * connection read cannot be built without an id and a coop read cannot be built without its members.
 */
sealed interface ResultsScopeRequest {
    data object Model : ResultsScopeRequest
    data class Connection(val id: String) : ResultsScopeRequest

    /**
     * A coop the session ALREADY HOLDS — an energy hub or a committed map filter. The selection stands
     * until the user ends it, so the coop does too, and the read neither builds nor removes anything.
     */
    data class Coop(val coopId: String) : ResultsScopeRequest

    data class Node(val id: String) : ResultsScopeRequest
}
