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
        em: EnergyModel,
        scenarioLabel: String,
        scenario: String,
        appliedValues: Map<String, Double>,
    ): ResultsResponse {
        val r = em.rapidRunData
        val tp = em.p_timeParameters
        val timeStep_h = tp?.timeStep_h ?: 0.25
        return ResultsResponse(
            scenario = scenario,
            engineVersion = "zero-headless-phase2",
            timeParameters = builder.timeParametersDto(em),
            kpis = builder.resultsKpisDto(em),
            yearBalance_kW = r?.am_totalBalanceAccumulators_kW?.get(OL_EnergyCarriers.ELECTRICITY)?.timeSeries_kW?.toList(),
            summerWeek = if (r != null) builder.weekSliceDto(r.am_summerWeekProductionAccumulators_kW, r.am_summerWeekConsumptionAccumulators_kW, r.am_assetFlowsSummerWeek_kW, r) else null,
            winterWeek = if (r != null) builder.weekSliceDto(r.am_winterWeekProductionAccumulators_kW, r.am_winterWeekConsumptionAccumulators_kW, r.am_assetFlowsWinterWeek_kW, r) else null,
            sankey = builder.sankeyDto(r),
            netLoad = if (r != null) builder.netLoadDto(r, timeStep_h) else null,
            batteries = if (r != null && tp != null) builder.batteriesDto(r, tp) else null,
            co2 = if (r != null) builder.co2Dto(em, r) else null,
            costs = if (r != null && em.avgc_data?.economicAVGC() != null) builder.modelCostsDto(em, r) else null,
            assetFlows = if (r != null && tp != null) builder.assetFlowsDto(r, tp) else emptyList(),
            gto = if (r != null && tp != null) builder.modelGtoDto(em, r, tp) else null,
            gelijktijdigheid = if (r != null) builder.modelGelijktijdigheidDto(r) else null,
            gridConnections = em.c_gridConnections.map { builder.gridConnectionDto(it) },
            gridNodes = em.pop_gridNodes.map { builder.gridNodeDto(it) },
            appliedValues = appliedValues,
        )
    }

    fun toGcScope(em: EnergyModel, id: String): ScopeResponse {
        val gc = em.c_gridConnections.firstOrNull { it.p_gridConnectionID == id }
            ?: em.pop_gridConnections.firstOrNull { it.p_gridConnectionID == id }
            ?: throw IllegalArgumentException("unknown gridConnection: $id")
        val r = gc.rapidRunData
        if (r == null) {
            return ScopeResponse(
                id = gc.p_gridConnectionID,
                scope = gc.scope?.toString(),
                active = gc.v_isActive,
                type = gc.javaClass.simpleName,
                isSliderGC = gc.p_isSliderGC,
                energyLabel = gc.p_energyLabel?.toString(),
                eigenOprit = if (gc is GCHouse) gc.p_eigenOprit else null,
                buildYear = if (gc.p_buildYear > 0) gc.p_buildYear else null,
                detailed = gc.p_owner?.p_detailedCompany,
                vehicleCount = gc.c_vehicleAssets?.size ?: 0,
                evCount = gc.c_electricVehicles?.size ?: 0,
                parentId = gc.p_parentNodeElectricID,
                kpis = null,
            )
        }
        val tp = em.p_timeParameters
        return ScopeResponse(
            id = gc.p_gridConnectionID,
            scope = gc.scope?.toString(),
            active = gc.v_isActive,
            type = gc.javaClass.simpleName,
            isSliderGC = gc.p_isSliderGC,
            energyLabel = gc.p_energyLabel?.toString(),
            eigenOprit = if (gc is GCHouse) gc.p_eigenOprit else null,
            buildYear = if (gc.p_buildYear > 0) gc.p_buildYear else null,
            detailed = gc.p_owner?.p_detailedCompany,
            vehicleCount = gc.c_vehicleAssets?.size ?: 0,
            evCount = gc.c_electricVehicles?.size ?: 0,
            parentId = gc.p_parentNodeElectricID,
            kpis = builder.scopeKpisDto(r),
            sankey = builder.sankeyDto(r),
            summerWeek = builder.weekSliceDto(r.am_summerWeekProductionAccumulators_kW, r.am_summerWeekConsumptionAccumulators_kW, r.am_assetFlowsSummerWeek_kW, r),
            winterWeek = builder.weekSliceDto(r.am_winterWeekProductionAccumulators_kW, r.am_winterWeekConsumptionAccumulators_kW, r.am_assetFlowsWinterWeek_kW, r),
            netLoad = if (tp != null) builder.netLoadDto(r, tp.timeStep_h) else null,
            costs = if (em.avgc_data?.economicAVGC() != null) builder.gcCostsDto(em, r) else null,
            assetFlows = if (tp != null) builder.assetFlowsDto(r, tp) else null,
        )
    }

    fun toNodeScope(em: EnergyModel, id: String): ScopeResponse {
        val gn = em.pop_gridNodes.firstOrNull { it.p_gridNodeID == id }
            ?: throw IllegalArgumentException("unknown gridNode: $id")
        val summary = builder.gridNodeDto(gn)
        val origCap = gn.p_originalCapacity_kW
        val tp = em.p_timeParameters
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
            originalCapacity_kW = if (origCap.isFinite()) origCap else null,
            periods = builder.nodePeriodsDto(gn),
            gridConnectionIds = gn.c_connectedGridConnections?.map { it.p_gridConnectionID } ?: emptyList(),
            childNodeIds = gn.c_connectedGridNodes?.map { it.p_gridNodeID } ?: emptyList(),
            netLoad = if (tp != null) builder.nodeLoadDto(gn, tp) else null,
        )
    }

    fun toCoop(em: EnergyModel, ids: List<String>): CoopResponse {
        val byId = em.c_gridConnections.associateBy { it.p_gridConnectionID }
        val members = ArrayList<GridConnection>()
        for (id in ids) {
            val gc = byId[id] ?: throw IllegalArgumentException("unknown gridConnection: $id")
            if (!members.contains(gc)) members.add(gc)
        }
        if (members.size < 2) {
            throw IllegalArgumentException("energy coop needs at least 2 grid connections, got ${members.size}")
        }
        val coop = em.f_addEnergyCoop(members, em.p_timeParameters)
        try {
            val r = coop.v_rapidRunData
            val tp = em.p_timeParameters
            return CoopResponse(
                memberIds = members.map { it.p_gridConnectionID },
                memberCount = members.size,
                activeMemberCount = members.count { it.v_isActive },
                kpis = builder.scopeKpisDto(r),
                gto = builder.coopGtoDto(coop, r, tp),
                gelijktijdigheid = builder.coopGelijktijdigheidDto(coop, r),
                sankey = builder.sankeyDto(r),
                summerWeek = builder.weekSliceDto(r.am_summerWeekProductionAccumulators_kW, r.am_summerWeekConsumptionAccumulators_kW, r.am_assetFlowsSummerWeek_kW, r),
                winterWeek = builder.weekSliceDto(r.am_winterWeekProductionAccumulators_kW, r.am_winterWeekConsumptionAccumulators_kW, r.am_assetFlowsWinterWeek_kW, r),
                netLoad = builder.netLoadDto(r, tp.timeStep_h),
            )
        } finally {
            em.f_removeEnergyCoop(coop, em.p_timeParameters, em.p_timeVariables)
            em.c_actors.remove(coop)
        }
    }
}
