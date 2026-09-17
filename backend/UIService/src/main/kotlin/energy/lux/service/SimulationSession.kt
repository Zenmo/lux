package energy.lux.service

import energy.lux.dto.*
import energy.lux.engine.EnergyModel
import energy.lux.engine.GridNode
import energy.lux.engine.gis.GIS_Building
import energy.lux.engine.gis.GIS_Object
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.engine.optionlists.OL_GISObjectType
import energy.lux.engine.utils.GISUtil
import energy.lux.loader.GISBuilder
import energy.lux.mapper.CapacitySharingMapper
import energy.lux.mapper.CatalogMapper
import energy.lux.mapper.CompanyMapper
import energy.lux.mapper.ResultsBuilder
import energy.lux.mapper.ResultsMapper
import energy.lux.uiservices.catalog.CapacitySharingCatalog
import energy.lux.uiservices.catalog.CapacitySharingEffects
import energy.lux.uiservices.catalog.CompanyCatalog
import energy.lux.uiservices.inputs.EnergyHubInputs
import energy.lux.uiservices.inputs.InputCatalog
import energy.lux.uiservices.customgc.CustomGcService
import energy.lux.uiservices.scenarios.TripConfiguration

/**
 * Service layer of the API.
 *
 * All calls of the API for a specific [EnergyModel] should go through this class
 * or a subclass of [SimulationSession].
 */
open class SimulationSession
@JvmOverloads
constructor(
    @JvmField var em: EnergyModel,
    @JvmField var catalog: InputCatalog,
    @JvmField val dataset: String,
    @JvmField val residential: Boolean,
    @JvmField val label: String,
    /**
     * Loads a fresh model and its catalog for a scenario that must be applied to a fresh model.
     * Null for sessions that cannot reload; only consulted for non-residential scenarios.
     */
    private val reloadForScenario: ((String) -> Pair<EnergyModel, InputCatalog>)? = null,
) {
    @JvmField var scenario: String = "Huidige situatie"
    @JvmField val appliedValues = LinkedHashMap<String, Double>()
    @JvmField val companyBaselines = LinkedHashMap<String, CompanyCatalog.Baseline>()
    @JvmField val capacitySharingContracts = ArrayList<CapacitySharingContract>()

    @JvmField val customGcs = CustomGcService()

    private val resultsMapper = ResultsMapper()

    fun scenarioLabel(): String = "$label - $scenario (elektriciteit)"

    /**
     * Apply a [ValuesRequest] to this session and answer with the recomputed results, or — with
     * [recompute] false — the engine's own slider standings without running the year.
     *
     * A scenario selection applies that scenario's presets first; explicit values apply on top and
     * flip the session to `Custom`. A non-residential scenario is delta-based and only faithful on a
     * fresh model, so it goes through [reloadForScenario] and drops everything that belonged to the
     * replaced model; a residential one applies in place. The year is never skipped when the model was
     * reloaded, since a fresh model has no results to report.
     *
     * See [energy.lux.endpoints.ValuesEndpoint].
     */
    open fun updateValues(request: ValuesRequest, recompute: Boolean): ValuesResult = synchronized(this) {
        var modelWasReloaded = false
        val requestedScenario = request.scenario
        if (!requestedScenario.isNullOrBlank()) {
            scenario = requestedScenario
            if (requestedScenario != CUSTOM_SCENARIO) {
                if (residential) {
                    customGcs.removeAll(em)
                    catalog.applyScenario(em, requestedScenario)
                } else {
                    val (fresh, freshCatalog) = reloadForScenario?.invoke(requestedScenario)
                        ?: throw IllegalStateException("this session cannot reload for a scenario")
                    em = fresh
                    catalog = freshCatalog
                    modelWasReloaded = true
                    // Manual edits, company baselines and capacity-sharing contracts all referenced the
                    // replaced model, so none of them survive a fresh load.
                    appliedValues.clear()
                    companyBaselines.clear()
                    capacitySharingContracts.clear()
                    customGcs.forget()
                    // …and neither does an energy hub: its catalogue addresses the OLD model's connections,
                    // so its sliders would move objects nothing is simulating any more. The interface
                    // re-configures it from the member ids it still holds.
                    clearEnergyHub()
                }
            }
        }
        if (request.values.isNotEmpty()) {
            catalog.applyValues(em, request.values)
            appliedValues.putAll(request.values)
            scenario = CUSTOM_SCENARIO
        }
        if (!recompute && !modelWasReloaded) {
            ValuesResult.Applied(
                ValuesAppliedResponse(
                    scenario = scenario,
                    values = catalog.currentValues(em),
                    ranges = catalog.currentRanges(em).mapValues { it.value.toList() },
                )
            )
        } else {
            em.f_runRapidSimulation()
            ValuesResult.Recomputed(getResults())
        }
    }

    open fun getSimulationResult(): RapidRunResult = DefaultRapidRunResult(
        totalEnergyConsumed_MWh = em.v_totalEnergyConsumed_MWh,
        totalEnergyProduced_MWh = em.v_totalEnergyProduced_MWh,
    )

    /**
     * Everything the results column draws, for ONE SCOPE of this session's model as of the last rapid run.
     *
     * Three of the four scopes are the same eight charts over three different rapid-run objects — the whole
     * area's, one connection's, or a temporary coop's over a building's connections. [ResultsBuilder] is the
     * one place those eight are built, so the scopes cannot drift from each other or from the legacy
     * `GET /results`, which calls it too. The fourth, a grid node, has no rapid-run object at all and
     * answers only the two blocks its own metering carries — see [nodeResults].
     *
     * Nothing is recomputed at any scope. `synchronized` on this session is the same guard every write takes
     * around a run, so a read cannot land halfway through one — and it is what makes the coop scope
     * safe, since that one briefly adds an aggregate to the model and removes it again.
     *
     * `scenarioLabel()` decorates for a chart title ("Bedrijventerrein - Custom (elektriciteit)"); the panel
     * compares against the scenario NAME to decide whether to show deltas, so [scenario] is what travels —
     * the same substitution the `GET /results` path makes.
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

    /** The whole area. Built by `resultsMapper`, so this payload is typed. */
    private fun modelResults(): ResultsData {
        val results = synchronized(this) {
            resultsMapper.toResults(em, scenarioLabel(), scenario, appliedValues)
        }
        return ResultsDataMapper.toResultsData(results, scenario, ResultsScope.ModelScope())
    }

    /**
     * One grid connection. The eight scope-agnostic blocks over `gc.getRapidRunData()`, plus the KPI block
     * computed off that same object and the connection/total cost pair the original defines only here.
     *
     * GTO is left out on purpose rather than emitted as zero: it compares the sum of a group's individual
     * peaks against its collective peak, and for a group of one those are the same number by definition.
     */
    private fun connectionResults(gridConnectionId: String): ResultsData {
        val results = synchronized(this) {
            val gridConnection = em.c_gridConnections.firstOrNull { it.p_gridConnectionID == gridConnectionId }
                ?: em.pop_gridConnections.firstOrNull { it.p_gridConnectionID == gridConnectionId }
                ?: throw IllegalArgumentException("unknown gridConnection: $gridConnectionId")
            val rapidRunData = gridConnection.rapidRunData
                ?: throw IllegalArgumentException("gridConnection has no rapid-run results: $gridConnectionId")
            val timeParameters = em.p_timeParameters
            val timeStep_h = timeParameters?.timeStep_h ?: 0.25

            ResultsResponse(
                scenario = scenario,
                engineVersion = ENGINE_VERSION,
                timeParameters = builder.timeParametersDto(em),
                kpis = builder.rapidRunResultsKpisDto(rapidRunData),
                yearBalance_kW = rapidRunData.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)?.timeSeries_kW?.toList(),
                summerWeek = builder.weekSliceDto(rapidRunData.am_summerWeekProductionAccumulators_kW, rapidRunData.am_summerWeekConsumptionAccumulators_kW, rapidRunData.am_assetFlowsSummerWeek_kW, rapidRunData),
                winterWeek = builder.weekSliceDto(rapidRunData.am_winterWeekProductionAccumulators_kW, rapidRunData.am_winterWeekConsumptionAccumulators_kW, rapidRunData.am_assetFlowsWinterWeek_kW, rapidRunData),
                sankey = builder.sankeyDto(rapidRunData),
                netLoad = builder.netLoadDto(rapidRunData, timeStep_h),
                batteries = if (timeParameters != null) builder.batteriesDto(rapidRunData, timeParameters) else null,
                co2 = builder.co2Dto(em, rapidRunData),
                costs = builder.gcCostsDto(em, rapidRunData),
                assetFlows = if (timeParameters != null) builder.assetFlowsDto(rapidRunData, timeParameters) else emptyList(),
                gto = null,
                gelijktijdigheid = builder.modelGelijktijdigheidDto(rapidRunData),
                gridConnections = emptyList(),
            )
        }
        return ResultsDataMapper.toResultsData(results, scenario, ResultsScope.ConnectionScope(gridConnectionId))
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
        val (results, memberSlicesArray) = synchronized(this) {
            val byId = em.c_gridConnections.associateBy { it.p_gridConnectionID }
            val members = memberIds.distinct().map {
                byId[it] ?: throw IllegalArgumentException("unknown gridConnection: $it")
            }
            require(members.size >= 2) {
                "energy coop needs at least 2 grid connections, got ${members.size}"
            }
            val coop = em.f_addEnergyCoop(ArrayList(members), em.p_timeParameters)
            try {
                val rapidRunData = coop.v_rapidRunData
                val timeParameters = em.p_timeParameters
                val timeStep_h = timeParameters?.timeStep_h ?: 0.25
                val gto = if (timeParameters != null) builder.coopGtoDto(coop, rapidRunData, timeParameters) else null
                val gtoWithCoopScope = gto?.copy(
                    scope = "COOP",
                    memberCount = members.size,
                )
                val memberSlices = memberSlices(members)

                val resultsResponse = ResultsResponse(
                    scenario = scenario,
                    engineVersion = ENGINE_VERSION,
                    timeParameters = builder.timeParametersDto(em),
                    kpis = builder.rapidRunResultsKpisDto(rapidRunData),
                    yearBalance_kW = rapidRunData.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)?.timeSeries_kW?.toList(),
                    summerWeek = builder.weekSliceDto(rapidRunData.am_summerWeekProductionAccumulators_kW, rapidRunData.am_summerWeekConsumptionAccumulators_kW, rapidRunData.am_assetFlowsSummerWeek_kW, rapidRunData),
                    winterWeek = builder.weekSliceDto(rapidRunData.am_winterWeekProductionAccumulators_kW, rapidRunData.am_winterWeekConsumptionAccumulators_kW, rapidRunData.am_assetFlowsWinterWeek_kW, rapidRunData),
                    sankey = builder.sankeyDto(rapidRunData),
                    netLoad = builder.netLoadDto(rapidRunData, timeStep_h),
                    batteries = if (timeParameters != null) builder.batteriesDto(rapidRunData, timeParameters) else null,
                    co2 = builder.co2Dto(em, rapidRunData),
                    costs = builder.modelCostsDto(em, rapidRunData),
                    assetFlows = if (timeParameters != null) builder.assetFlowsDto(rapidRunData, timeParameters) else emptyList(),
                    gto = gtoWithCoopScope,
                    gelijktijdigheid = builder.modelGelijktijdigheidDto(rapidRunData),
                    gridConnections = emptyList(),
                )
                resultsResponse to memberSlices
            } finally {
                // Leave no trace, the same two steps `RapidRunSerializer.coopDetailMap` takes: remove the coop
                // from the population (which also reverses `gc.c_parentCoops`) AND from `c_actors`, which
                // `onCreate` fills and nothing ever reads — so this affects no result, it only stops repeated
                // building-total reads from piling up on a long-running server.
                em.f_removeEnergyCoop(coop, em.p_timeParameters, em.p_timeVariables)
                em.c_actors.remove(coop)
            }
        }
        val scope = ResultsScope.CoopScope(id = buildingId, memberIds = memberIds.distinct().toTypedArray())
        return ResultsDataMapper.toResultsData(results, scenario, scope, memberSlicesArray)
    }

    /**
     * One transformer/station — the scope that is not like the other three.
     *
     * A [GridNode] has no `J_RapidRunData`: its rapid-run results are its own fields, so the eight blocks
     * the other scopes share cannot be built for it at all. Two of them have a node equivalent, and this
     * builds exactly those:
     *
     *  - `yearBalance_kW`, the node's own chronological balance accumulator (`+` offtake, `−` feed-in, the
     *    same convention as the model's). The results column draws it as the net import/export line, and it
     *    is why a node has only that reading: metering happens AT the node, so there is no
     *    production/consumption split behind it to draw the other one from.
     *  - `netLoad`, the duration curves off that same accumulator, with the transformer's physical capacity
     *    as the envelope — see [ResultsBuilder.nodeResultsLoadDto].
     *
     * The other blocks are not emitted as zeros: [ResultsScope.notApplicable] names them, so the column
     * strikes those charts through. Without `summerWeek`/`winterWeek` and `assetFlows` there is no
     * consumption/production reading, so the profile chart shows only import/export.
     *
     * Nothing is recomputed and nothing in the model moves — unlike the coop scope, this reads fields in
     * place, and `J_LoadDurationCurves` copies before sorting.
     */
    private fun nodeResults(gridNodeId: String): ResultsData {
        val (results, gridNode) = synchronized(this) {
            val gridNode = em.pop_gridNodes.firstOrNull { it.p_gridNodeID == gridNodeId }
                ?: throw IllegalArgumentException("unknown gridNode: $gridNodeId")
            val timeParameters = em.p_timeParameters
            ResultsResponse(
                scenario = scenario,
                engineVersion = ENGINE_VERSION,
                timeParameters = builder.timeParametersDto(em),
                yearBalance_kW = builder.nodeYearBalanceDto(gridNode),
                netLoad = timeParameters?.let { builder.nodeResultsLoadDto(gridNode, it) },
            ) to gridNode
        }
        // The carrier of the balance itself: `RapidRunSerializer.nodeBalanceAcc` reads a HEAT node's heat
        // accumulator and every other node's electricity accumulator.
        val carrier = if (gridNode.p_energyCarrier == OL_EnergyCarriers.HEAT) OL_EnergyCarriers.HEAT else OL_EnergyCarriers.ELECTRICITY
        val scope = ResultsScope.NodeScope(
            id = gridNodeId,
            nodeType = gridNode.p_nodeType?.toString(),
            carrier = carrier.toString(),
        )
        return ResultsDataMapper.toResultsData(results, scenario, scope)
    }

    private fun memberSlices(members: List<GridConnection>): Array<MemberSlices> =
        members.map { memberConnection ->
            val memberRapidRun = memberConnection.rapidRunData
            val summer = memberRapidRun?.let {
                val productionAccumulator = it.am_summerWeekProductionAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)
                val consumptionAccumulator = it.am_summerWeekConsumptionAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)
                WeekSlice(production_kW = productionAccumulator?.timeSeries_kW?.toTypedArray(), consumption_kW = consumptionAccumulator?.timeSeries_kW?.toTypedArray())
            } ?: WeekSlice()
            val winter = memberRapidRun?.let {
                val productionAccumulator = it.am_winterWeekProductionAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)
                val consumptionAccumulator = it.am_winterWeekConsumptionAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)
                WeekSlice(production_kW = productionAccumulator?.timeSeries_kW?.toTypedArray(), consumption_kW = consumptionAccumulator?.timeSeries_kW?.toTypedArray())
            } ?: WeekSlice()
            MemberSlices(
                id = memberConnection.p_gridConnectionID,
                label = memberLabel(memberConnection),
                summerWeek = summer,
                winterWeek = winter,
            )
        }.toTypedArray()

    private fun memberLabel(gridConnection: GridConnection): String {
        val owner = gridConnection.p_ownerID
        val ownerIsName = !owner.isNullOrBlank() && owner != gridConnection.p_gridConnectionID
        if (ownerIsName) return owner
        val address = gridConnection.p_address?.address
        if (!address.isNullOrBlank()) return address
        return if (!owner.isNullOrBlank()) owner else gridConnection.p_gridConnectionID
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

    /**
     * The hub configurator's control metadata and contract state.
     *
     * See [energy.lux.endpoints.CapacitySharingGetEndpoint].
     */
    open fun getCapacitySharing(): CapacitySharingState = synchronized(this) {
        CapacitySharingMapper.state(em, capacitySharingContracts)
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
        synchronized(this) {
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
            if (!check.ok()) throw CapacityCheckFailedException(check.message() ?: "contract does not fit")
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
            capacitySharingContracts.add(contract)
            scenario = "Custom"
            em.f_runRapidSimulation()
            CapacitySharingMutation(
                state = CapacitySharingMapper.state(em, capacitySharingContracts),
                contract = contract,
                results = resultsMapper.toResults(em, scenarioLabel(), scenario, appliedValues),
            )
        }

    /**
     * Remove every capacity-sharing contract, then one recompute.
     *
     * See [energy.lux.endpoints.CapacitySharingPostEndpoint].
     */
    open fun clearCapacitySharingContracts(): CapacitySharingMutation = synchronized(this) {
        CapacitySharingEffects.removeAllCapacitySharingContracts(em)
        capacitySharingContracts.clear()
        scenario = "Custom"
        em.f_runRapidSimulation()
        CapacitySharingMutation(
            state = CapacitySharingMapper.state(em, capacitySharingContracts),
            results = resultsMapper.toResults(em, scenarioLabel(), scenario, appliedValues),
        )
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
        val gridConnection = when (request.kind) {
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
        return gridConnection.p_gridConnectionID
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
            assets = customGcs.list(),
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
    open fun getCompany(id: String): CompanyResponse = synchronized(this) {
        if (id.isBlank()) throw IllegalArgumentException("missing id parameter")
        val gridConnection = em.c_gridConnections.firstOrNull { it.p_gridConnectionID == id }
            ?: throw IllegalArgumentException("unknown gridConnection: $id")
        val baseline = companyBaselines.computeIfAbsent(id) { CompanyCatalog.snapshot(gridConnection) }
        CompanyMapper.toResponse(em, gridConnection, baseline, scenario)
    }

    /**
     * Apply company-control values and/or a trip configuration to ONE connection, recompute the year
     * once, and return the fresh bulk results plus the re-read catalogue.
     *
     * See [energy.lux.endpoints.CompanyPostEndpoint]. Same batch discipline as the legacy
     * `POST /company`: values apply first (flipping the session scenario to `Custom` when anything
     * landed), then ONE `f_runRapidSimulation`, then the re-read catalogue so every open panel updates
     * from one response.
     */
    open fun updateCompany(request: CompanyRequest): CompanyUpdateResponse = synchronized(this) {
        val id = request.id
        if (id.isNullOrBlank()) throw IllegalArgumentException("missing id parameter")
        val gridConnection = em.c_gridConnections.firstOrNull { it.p_gridConnectionID == id }
            ?: throw IllegalArgumentException("unknown gridConnection: $id")
        val baseline = companyBaselines.computeIfAbsent(id) { CompanyCatalog.snapshot(gridConnection) }

        var tripResult: TripConfigResult? = null
        val tripConfig = request.tripConfig
        if (tripConfig != null && (tripConfig.reset == true || tripConfig.vehicleType != null || tripConfig.matrix != null)) {
            tripResult = applyTripConfig(gridConnection, tripConfig)
        }

        var applied: List<String> = emptyList()
        if (request.values.isNotEmpty()) {
            applied = CompanyCatalog.applyValues(em, gridConnection, request.values)
            if (applied.isNotEmpty()) scenario = "Custom"
        }

        em.f_runRapidSimulation()
        val results = resultsMapper.toResults(em, scenarioLabel(), scenario, appliedValues)
        val company = CompanyMapper.toResponse(em, gridConnection, baseline, scenario)
        CompanyUpdateResponse(
            results = results,
            company = company,
            appliedCompanyValues = applied,
            appliedTripConfig = tripResult,
        )
    }

    private fun applyTripConfig(
        gridConnection: GridConnection,
        tripConfig: TripConfigRequest,
    ): TripConfigResult {
        if (tripConfig.reset == true) {
            val changed = TripConfiguration.resetToOriginal(em, gridConnection)
            if (changed > 0) scenario = "Custom"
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
        scenario = "Custom"
        return TripConfigResult(
            action = "confirm",
            vehicleType = type.toString(),
            vehiclesChanged = changed,
            weeklyTravelDistance_km = km,
        )
    }

    /** See [energy.lux.endpoints.CatalogEndpoint]. */
    open fun getCatalog(): CatalogResponse = synchronized(this) {
        CatalogMapper.toResponse(catalog, em, scenario, residential)
    }

    // ------------------------------------------------------------------ the energy hub
    /**
     * The hub the session currently holds, and the catalogue its tabs serve.
     *
     * Both belong to [em] the same way [catalog] does — a catalogue captures the connections it addresses at
     * construction — so a model swap has to drop them, exactly where it drops [companyBaselines].
     * [clearEnergyHub] is that call.
     */
    @JvmField var energyHub: EnergyHubInputs? = null
    private var energyHubCatalog: InputCatalog? = null

    /** See [energy.lux.endpoints.EnergyHubGetEndpoint]. */
    open fun getEnergyHub(): EnergyHubState = synchronized(this) { energyHubState() }

    /**
     * Put a hub together from the connections a user picked, and build the catalogue its Electricity / Heat /
     * Mobility tabs serve. Re-configuring replaces the previous hub; the values already in the model stay
     * where they are, since a hub is a VIEW on the model, not a copy of it.
     *
     * @throws IllegalArgumentException for an unknown connection or fewer than two of them
     */
    open fun configureEnergyHub(ids: List<String>): EnergyHubState = synchronized(this) {
        val hub = EnergyHubInputs.configure(em, ids)
        energyHub = hub
        energyHubCatalog = InputCatalog.forEnergyHub(em, catalog, hub)
        energyHubState()
    }

    /**
     * Apply slider values to the HUB's catalogue — the same ids the model catalogue serves, aimed at the hub's
     * members only. Does NOT recompute: the year run stays behind one `POST /values`, so a batch of edits
     * costs one run (`catalog-and-sliders`: "the batch owns the recompute").
     */
    open fun applyEnergyHubValues(values: Map<String, Double>): EnergyHubState = synchronized(this) {
        val hubCatalog = energyHubCatalog
            ?: throw IllegalStateException("no energy hub is configured in this session")
        hubCatalog.applyValues(em, values)
        // A manual edit is a manual edit wherever it was made (ARCHITECTURE §1d).
        scenario = "Custom"
        energyHubState()
    }

    /** Take the hub down. Also what a model swap must call: a catalogue outlives its model in name only. */
    open fun clearEnergyHub(): EnergyHubState = synchronized(this) {
        energyHub = null
        energyHubCatalog = null
        energyHubState()
    }

    private fun energyHubState(): EnergyHubState {
        val hub = energyHub ?: return EnergyHubState()
        val hubCatalog = energyHubCatalog ?: return EnergyHubState()
        return EnergyHubState(
            configured = true,
            memberIds = hub.memberIds(),
            collectiveAssetIds = hub.collectiveAssetIds(),
            coopIds = hub.coopIds(),
            catalog = CatalogMapper.toResponse(hubCatalog, em, scenario, residential),
        )
    }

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
        val builder = ResultsBuilder()

        /** The same literal `toUiMap` writes, so every scope reports the same engine build. */
        const val ENGINE_VERSION = "zero-headless-phase2"

        const val CUSTOM_SCENARIO = "Custom"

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
