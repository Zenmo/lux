package energy.lux.mapper

import energy.lux.dto.*
import energy.lux.engine.EnergyModel
import energy.lux.engine.GridNode
import energy.lux.engine.actors.EnergyCoop
import energy.lux.engine.dataclasses.J_RapidRunData
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.datastructures.J_AccumulatorMap
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_AssetFlowCategories
import energy.lux.uiservices.results.RapidRunSerializer

/**
 * Builds strongly-typed sub-DTOs for results, scope, and coop payloads.
 */
class ResultsBuilder(private val serializer: RapidRunSerializer = RapidRunSerializer()) {

    fun timeParametersDto(em: EnergyModel): TimeParametersDto =
        serializer.timeParametersDto(em)

    fun resultsKpisDto(em: EnergyModel): ResultsKpisDto =
        serializer.resultsKpisDto(em)

    fun scopeKpisDto(r: J_RapidRunData?): ScopeKpisDto? =
        if (r == null) null else serializer.scopeKpisDto(r)

    fun weekSliceDto(
        production: J_AccumulatorMap<*>?,
        consumption: J_AccumulatorMap<*>?,
        flows: J_AccumulatorMap<OL_AssetFlowCategories>? = null,
        r: J_RapidRunData? = null,
    ): WeekSliceDto =
        serializer.weekSliceDto(production, consumption, flows, r)

    fun sankeyDto(r: J_RapidRunData?): SankeyDto? =
        if (r == null) null else serializer.sankeyDto(r)

    fun netLoadDto(r: J_RapidRunData, timeStep_h: Double): NetLoadDto =
        serializer.netLoadDto(r, timeStep_h)

    fun nodeLoadDto(gn: GridNode, tp: J_TimeParameters): NetLoadDto? =
        serializer.nodeLoadDto(gn, tp)

    fun batteriesDto(r: J_RapidRunData, tp: J_TimeParameters): BatteriesDto =
        serializer.batteriesDto(r, tp)

    fun co2Dto(em: EnergyModel, r: J_RapidRunData): Co2Dto =
        serializer.co2Dto(em, r)

    fun modelCostsDto(em: EnergyModel, r: J_RapidRunData): ModelCostsDto =
        serializer.modelCostsDto(em, r)

    fun gcCostsDto(em: EnergyModel, r: J_RapidRunData): ModelCostsDto =
        serializer.gcCostsDto(em, r)

    fun assetFlowsDto(r: J_RapidRunData, tp: J_TimeParameters): List<AssetFlowDto> =
        serializer.assetFlowsDto(r, tp)

    fun modelGtoDto(em: EnergyModel, r: J_RapidRunData, tp: J_TimeParameters): GtoDto =
        serializer.modelGtoDto(em, r, tp)

    fun coopGtoDto(coop: EnergyCoop, r: J_RapidRunData, tp: J_TimeParameters): GtoDto =
        serializer.coopGtoDto(coop, r, tp)

    fun modelGelijktijdigheidDto(r: J_RapidRunData): GelijktijdigheidDto =
        serializer.modelGelijktijdigheidDto(r)

    fun coopGelijktijdigheidDto(coop: EnergyCoop, r: J_RapidRunData): GelijktijdigheidDto =
        serializer.coopGelijktijdigheidDto(coop, r)

    fun gridConnectionDto(gc: GridConnection): ResultsGridConnectionDto =
        serializer.gridConnectionDto(gc)

    fun gridNodeDto(gn: GridNode): ResultsGridNodeDto =
        serializer.gridNodeDto(gn)

    fun nodePeriodsDto(gn: GridNode): NodePeriodsDto =
        serializer.nodePeriodsDto(gn)
}
