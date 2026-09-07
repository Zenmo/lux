package energy.lux.mapper

import energy.lux.dto.CoopResponse
import energy.lux.dto.ResultsResponse
import energy.lux.dto.ScopeResponse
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
        scenarioLabel: String,
        scenario: String,
        appliedValues: Map<String, Double>,
    ): ResultsResponse {
        val rapidRunData = energyModel.rapidRunData
        val timeParameters = energyModel.p_timeParameters
        val timeStep_h = timeParameters?.timeStep_h ?: 0.25
        return ResultsResponse(
            scenario = scenario,
            engineVersion = "zero-headless-phase2",
            timeParameters = builder.timeParametersDto(energyModel),
            kpis = builder.resultsKpisDto(energyModel),
            yearBalance_kW = rapidRunData?.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)?.timeSeries_kW?.toList(),
            summerWeek = if (rapidRunData != null) builder.weekSliceDto(rapidRunData.am_summerWeekProductionAccumulators_kW, rapidRunData.am_summerWeekConsumptionAccumulators_kW, rapidRunData.am_assetFlowsSummerWeek_kW, rapidRunData) else null,
            winterWeek = if (rapidRunData != null) builder.weekSliceDto(rapidRunData.am_winterWeekProductionAccumulators_kW, rapidRunData.am_winterWeekConsumptionAccumulators_kW, rapidRunData.am_assetFlowsWinterWeek_kW, rapidRunData) else null,
            sankey = builder.sankeyDto(rapidRunData),
            netLoad = if (rapidRunData != null) builder.netLoadDto(rapidRunData, timeStep_h) else null,
            batteries = if (rapidRunData != null && timeParameters != null) builder.batteriesDto(rapidRunData, timeParameters) else null,
            co2 = if (rapidRunData != null) builder.co2Dto(energyModel, rapidRunData) else null,
            costs = if (rapidRunData != null && energyModel.avgc_data?.economicAVGC() != null) builder.modelCostsDto(energyModel, rapidRunData) else null,
            assetFlows = if (rapidRunData != null && timeParameters != null) builder.assetFlowsDto(rapidRunData, timeParameters) else emptyList(),
            gto = if (rapidRunData != null && timeParameters != null) builder.modelGtoDto(energyModel, rapidRunData, timeParameters) else null,
            gelijktijdigheid = if (rapidRunData != null) builder.modelGelijktijdigheidDto(rapidRunData) else null,
            gridConnections = energyModel.c_gridConnections.map { builder.gridConnectionDto(it) },
            gridNodes = energyModel.pop_gridNodes.map { builder.gridNodeDto(it) },
            appliedValues = appliedValues,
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
                isSliderGC = gridConnection.p_isSliderGC,
                energyLabel = gridConnection.p_energyLabel?.toString(),
                eigenOprit = if (gridConnection is GCHouse) gridConnection.p_eigenOprit else null,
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
            isSliderGC = gridConnection.p_isSliderGC,
            energyLabel = gridConnection.p_energyLabel?.toString(),
            eigenOprit = if (gridConnection is GCHouse) gridConnection.p_eigenOprit else null,
            buildYear = if (gridConnection.p_buildYear > 0) gridConnection.p_buildYear else null,
            detailed = gridConnection.p_owner?.p_detailedCompany,
            vehicleCount = gridConnection.c_vehicleAssets?.size ?: 0,
            evCount = gridConnection.c_electricVehicles?.size ?: 0,
            parentId = gridConnection.p_parentNodeElectricID,
            kpis = builder.scopeKpisDto(rapidRunData),
            sankey = builder.sankeyDto(rapidRunData),
            summerWeek = builder.weekSliceDto(rapidRunData.am_summerWeekProductionAccumulators_kW, rapidRunData.am_summerWeekConsumptionAccumulators_kW, rapidRunData.am_assetFlowsSummerWeek_kW, rapidRunData),
            winterWeek = builder.weekSliceDto(rapidRunData.am_winterWeekProductionAccumulators_kW, rapidRunData.am_winterWeekConsumptionAccumulators_kW, rapidRunData.am_assetFlowsWinterWeek_kW, rapidRunData),
            netLoad = if (timeParameters != null) builder.netLoadDto(rapidRunData, timeParameters.timeStep_h) else null,
            costs = if (energyModel.avgc_data?.economicAVGC() != null) builder.gcCostsDto(energyModel, rapidRunData) else null,
            assetFlows = if (timeParameters != null) builder.assetFlowsDto(rapidRunData, timeParameters) else null,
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
            netLoad = if (timeParameters != null) builder.nodeLoadDto(gridNode, timeParameters) else null,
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
        val coop = energyModel.f_addEnergyCoop(members, energyModel.p_timeParameters)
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
