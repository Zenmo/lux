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

    fun timeParametersDto(energyModel: EnergyModel): TimeParametersDto =
        serializer.timeParametersDto(energyModel)

    fun resultsKpisDto(energyModel: EnergyModel): ResultsKpisDto =
        serializer.resultsKpisDto(energyModel)

    fun scopeKpisDto(rapidRunData: J_RapidRunData?): ScopeKpisDto? =
        if (rapidRunData == null) null else serializer.scopeKpisDto(rapidRunData)

    fun weekSliceDto(
        production: J_AccumulatorMap<*>?,
        consumption: J_AccumulatorMap<*>?,
        flows: J_AccumulatorMap<OL_AssetFlowCategories>? = null,
        rapidRunData: J_RapidRunData? = null,
    ): WeekSliceDto =
        serializer.weekSliceDto(production, consumption, flows, rapidRunData)

    fun sankeyDto(rapidRunData: J_RapidRunData?): SankeyDto? =
        if (rapidRunData == null) null else serializer.sankeyDto(rapidRunData)

    fun netLoadDto(rapidRunData: J_RapidRunData, timeStep_h: Double): NetLoadDto =
        serializer.netLoadDto(rapidRunData, timeStep_h)

    fun nodeLoadDto(gridNode: GridNode, timeParameters: J_TimeParameters): NetLoadDto? =
        serializer.nodeLoadDto(gridNode, timeParameters)

    fun batteriesDto(rapidRunData: J_RapidRunData, timeParameters: J_TimeParameters): BatteriesDto =
        serializer.batteriesDto(rapidRunData, timeParameters)

    fun co2Dto(energyModel: EnergyModel, rapidRunData: J_RapidRunData): Co2Dto =
        serializer.co2Dto(energyModel, rapidRunData)

    fun modelCostsDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData): ModelCostsDto =
        serializer.modelCostsDto(energyModel, rapidRunData)

    fun gcCostsDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData): ModelCostsDto =
        serializer.gcCostsDto(energyModel, rapidRunData)

    fun assetFlowsDto(rapidRunData: J_RapidRunData, timeParameters: J_TimeParameters): List<AssetFlowDto> =
        serializer.assetFlowsDto(rapidRunData, timeParameters)

    fun modelGtoDto(energyModel: EnergyModel, rapidRunData: J_RapidRunData, timeParameters: J_TimeParameters): GtoDto =
        serializer.modelGtoDto(energyModel, rapidRunData, timeParameters)

    fun coopGtoDto(coop: EnergyCoop, rapidRunData: J_RapidRunData, timeParameters: J_TimeParameters): GtoDto =
        serializer.coopGtoDto(coop, rapidRunData, timeParameters)

    fun modelGelijktijdigheidDto(rapidRunData: J_RapidRunData): GelijktijdigheidDto =
        serializer.modelGelijktijdigheidDto(rapidRunData)

    fun coopGelijktijdigheidDto(coop: EnergyCoop, rapidRunData: J_RapidRunData): GelijktijdigheidDto =
        serializer.coopGelijktijdigheidDto(coop, rapidRunData)

    fun gridConnectionDto(gridConnection: GridConnection): ResultsGridConnectionDto =
        serializer.gridConnectionDto(gridConnection)

    fun gridNodeDto(gridNode: GridNode): ResultsGridNodeDto =
        serializer.gridNodeDto(gridNode)

    fun nodePeriodsDto(gridNode: GridNode): NodePeriodsDto =
        serializer.nodePeriodsDto(gridNode)
}
