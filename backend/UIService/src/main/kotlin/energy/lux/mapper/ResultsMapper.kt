package energy.lux.mapper

import energy.lux.dto.CoopResponse
import energy.lux.dto.ResultsResponse
import energy.lux.dto.ScopeResponse
import energy.lux.dto.decodeDto
import energy.lux.engine.EnergyModel
import energy.lux.service.toJsonObject
import energy.lux.uiservices.results.RapidRunSerializer

/**
 * Builds typed results / scope / coop DTOs from a loaded [EnergyModel].
 *
 * Numeric algorithms stay in [RapidRunSerializer];
 * this facade only converts the ordered maps into kotlinx-serializable DTOs.
 */
class ResultsMapper {
    private val serializer = RapidRunSerializer()

    fun toResults(
        em: EnergyModel,
        scenarioLabel: String,
        scenario: String,
        appliedValues: Map<String, Double>,
    ): ResultsResponse {
        @Suppress("UNCHECKED_CAST")
        val map = serializer.toUiMap(em, scenarioLabel) as MutableMap<String, Any?>
        map["scenario"] = scenario
        map["appliedValues"] = appliedValues
        return decodeDto(ResultsResponse.serializer(), map.toJsonObject())
    }

    fun toGcScope(em: EnergyModel, id: String): ScopeResponse =
        decodeDto(ScopeResponse.serializer(), serializer.gcDetailMap(em, id).toJsonObject())

    fun toNodeScope(em: EnergyModel, id: String): ScopeResponse =
        decodeDto(ScopeResponse.serializer(), serializer.nodeDetailMap(em, id).toJsonObject())

    fun toCoop(em: EnergyModel, ids: List<String>): CoopResponse =
        decodeDto(CoopResponse.serializer(), serializer.coopDetailMap(em, ids).toJsonObject())
}
