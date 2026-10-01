package energy.lux.mapper

import energy.lux.dto.CoopResponse
import energy.lux.dto.ResultsResponse
import energy.lux.dto.ScopeResponse
import energy.lux.uiservices.CustomCoop
import energy.lux.engine.EnergyModel
import energy.lux.engine.gridconnections.GCHouse
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_EnergyCarriers

/**
 * Builds typed results / scope / coop DTOs directly from a loaded [EnergyModel].
 */
class ResultsMapper(
    private val builder: ResultsBuilder = ResultsBuilder(),
) {

    fun toResults(
        energyModel: EnergyModel,
        scenarioUUID: String?,
    ): ResultsResponse {
        val rapidRunData = energyModel.rapidRunData
        val timeParameters = energyModel.p_timeParameters
        val timeStep_h = timeParameters?.timeStep_h ?: 0.25
        return ResultsResponse(
            scenarioUUID = scenarioUUID,
            engineVersion = "zero-headless-phase2",
            timeParameters = builder.timeParametersDto(energyModel),
            kpis = builder.resultsKpisDto(energyModel),
            yearBalance_kW = rapidRunData?.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)?.timeSeries_kW?.toList(),
            yearBalanceDaily_kW = builder.yearBalanceDailyDto(rapidRunData),
            summerWeek = rapidRunData?.let { builder.weekSliceDto(it.am_summerWeekProductionAccumulators_kW, it.am_summerWeekConsumptionAccumulators_kW, it.am_assetFlowsSummerWeek_kW, it) },
            winterWeek = rapidRunData?.let { builder.weekSliceDto(it.am_winterWeekProductionAccumulators_kW, it.am_winterWeekConsumptionAccumulators_kW, it.am_assetFlowsWinterWeek_kW, it) },
            sankey = builder.sankeyDto(rapidRunData),
            netLoad = rapidRunData?.let { builder.netLoadDto(it, timeStep_h) },
            batteries = rapidRunData?.let { rr -> timeParameters?.let { tp -> builder.batteriesDto(rr, tp) } },
            co2 = rapidRunData?.let { builder.co2Dto(energyModel, it) },
            costs = rapidRunData?.takeIf { energyModel.avgc_data?.economicAVGC() != null }?.let { builder.modelCostsDto(energyModel, it) },
            assetFlows = rapidRunData?.let { rr -> timeParameters?.let { tp -> builder.assetFlowsDto(rr, tp) } } ?: emptyList(),
            carrierBalances = builder.carrierBalancesDto(rapidRunData, timeParameters),
            gto = rapidRunData?.let { rr -> timeParameters?.let { tp -> builder.modelGtoDto(energyModel, rr, tp) } },
            gelijktijdigheid = rapidRunData?.let { builder.modelGelijktijdigheidDto(it) },
            gridConnections = energyModel.c_gridConnections.map { builder.gridConnectionDto(it) },
            gridNodes = energyModel.pop_gridNodes.map { builder.gridNodeDto(it) },
        )
    }

    fun toGcScope(energyModel: EnergyModel, gridConnectionId: String): ScopeResponse {
        val gridConnection = energyModel.c_gridConnections.firstOrNull { it.p_gridConnectionID == gridConnectionId }
            ?: energyModel.pop_gridConnections.firstOrNull { it.p_gridConnectionID == gridConnectionId }
            ?: throw IllegalArgumentException("unknown gridConnection: $gridConnectionId")
        val rapidRunData = gridConnection.rapidRunData
        if (rapidRunData == null) {
            return ScopeResponse(
                id = gridConnection.p_gridConnectionID,
                scope = gridConnection.scope?.toString(),
                active = gridConnection.v_isActive,
                type = gridConnection.javaClass.simpleName,
                energyLabel = gridConnection.p_energyLabel?.toString(),
                eigenOprit = (gridConnection as? GCHouse)?.let { it.p_eigenOprit },
                buildYear = if (gridConnection.p_buildYear > 0) gridConnection.p_buildYear else null,
                detailed = gridConnection.p_owner?.p_detailedCompany,
                vehicleCount = gridConnection.c_vehicleAssets?.size ?: 0,
                evCount = gridConnection.c_electricVehicles?.size ?: 0,
                parentId = gridConnection.p_parentNodeElectricID,
                kpis = null,
            )
        }
        val timeParameters = energyModel.p_timeParameters
        return ScopeResponse(
            id = gridConnection.p_gridConnectionID,
            scope = gridConnection.scope?.toString(),
            active = gridConnection.v_isActive,
            type = gridConnection.javaClass.simpleName,
            energyLabel = gridConnection.p_energyLabel?.toString(),
            eigenOprit = (gridConnection as? GCHouse)?.let { it.p_eigenOprit },
            buildYear = if (gridConnection.p_buildYear > 0) gridConnection.p_buildYear else null,
            detailed = gridConnection.p_owner?.p_detailedCompany,
            vehicleCount = gridConnection.c_vehicleAssets?.size ?: 0,
            evCount = gridConnection.c_electricVehicles?.size ?: 0,
            parentId = gridConnection.p_parentNodeElectricID,
            kpis = builder.scopeKpisDto(rapidRunData),
            sankey = builder.sankeyDto(rapidRunData),
            summerWeek = builder.weekSliceDto(rapidRunData.am_summerWeekProductionAccumulators_kW, rapidRunData.am_summerWeekConsumptionAccumulators_kW, rapidRunData.am_assetFlowsSummerWeek_kW, rapidRunData),
            winterWeek = builder.weekSliceDto(rapidRunData.am_winterWeekProductionAccumulators_kW, rapidRunData.am_winterWeekConsumptionAccumulators_kW, rapidRunData.am_assetFlowsWinterWeek_kW, rapidRunData),
            netLoad = timeParameters?.let { builder.netLoadDto(rapidRunData, it.timeStep_h) },
            costs = energyModel.avgc_data?.economicAVGC()?.let { builder.gcCostsDto(energyModel, rapidRunData) },
            assetFlows = timeParameters?.let { builder.assetFlowsDto(rapidRunData, it) },
        )
    }

    fun toNodeScope(energyModel: EnergyModel, gridNodeId: String): ScopeResponse {
        val gridNode = energyModel.pop_gridNodes.firstOrNull { it.p_gridNodeID == gridNodeId }
            ?: throw IllegalArgumentException("unknown gridNode: $gridNodeId")
        val summary = builder.gridNodeDto(gridNode)
        val originalCapacity = gridNode.p_originalCapacity_kW
        val timeParameters = energyModel.p_timeParameters
        return ScopeResponse(
            id = summary.id,
            parentId = summary.parentId,
            type = summary.type,
            carrier = summary.carrier,
            capacity_kW = summary.capacity_kW,
            import_MWh = summary.import_MWh,
            export_MWh = summary.export_MWh,
            excessImport_MWh = summary.excessImport_MWh,
            excessExport_MWh = summary.excessExport_MWh,
            peakLoad_kW = summary.peakLoad_kW,
            peakFeedin_kW = summary.peakFeedin_kW,
            originalCapacity_kW = if (originalCapacity.isFinite()) originalCapacity else null,
            periods = builder.nodePeriodsDto(gridNode),
            gridConnectionIds = gridNode.c_connectedGridConnections?.map { it.p_gridConnectionID } ?: emptyList(),
            childNodeIds = gridNode.c_connectedGridNodes?.map { it.p_gridNodeID } ?: emptyList(),
            netLoad = timeParameters?.let { builder.nodeLoadDto(gridNode, it) },
        )
    }

    fun toCoop(energyModel: EnergyModel, connectionIds: List<String>): CoopResponse {
        val byId = energyModel.c_gridConnections.associateBy { it.p_gridConnectionID }
        val members = ArrayList<GridConnection>()
        for (connectionId in connectionIds) {
            val gridConnection = byId[connectionId] ?: throw IllegalArgumentException("unknown gridConnection: $connectionId")
            if (!members.contains(gridConnection)) members.add(gridConnection)
        }
        if (members.size < 2) {
            throw IllegalArgumentException("energy coop needs at least 2 grid connections, got ${members.size}")
        }
        val coop = energyModel.f_addEnergyCoop(members, energyModel.p_timeParameters, CustomCoop.ACTOR_ID)
        try {
            val rapidRunData = coop.v_rapidRunData
            val timeParameters = energyModel.p_timeParameters
            return CoopResponse(
                memberIds = members.map { it.p_gridConnectionID },
                memberCount = members.size,
                activeMemberCount = members.count { it.v_isActive },
                kpis = builder.scopeKpisDto(rapidRunData),
                gto = builder.coopGtoDto(coop, rapidRunData, timeParameters),
                gelijktijdigheid = builder.coopGelijktijdigheidDto(coop, rapidRunData),
                sankey = builder.sankeyDto(rapidRunData),
                summerWeek = builder.weekSliceDto(rapidRunData.am_summerWeekProductionAccumulators_kW, rapidRunData.am_summerWeekConsumptionAccumulators_kW, rapidRunData.am_assetFlowsSummerWeek_kW, rapidRunData),
                winterWeek = builder.weekSliceDto(rapidRunData.am_winterWeekProductionAccumulators_kW, rapidRunData.am_winterWeekConsumptionAccumulators_kW, rapidRunData.am_assetFlowsWinterWeek_kW, rapidRunData),
                netLoad = builder.netLoadDto(rapidRunData, timeParameters.timeStep_h),
            )
        } finally {
            energyModel.f_removeEnergyCoop(coop, energyModel.p_timeParameters, energyModel.p_timeVariables)
            energyModel.c_actors.remove(coop)
        }
    }
}
