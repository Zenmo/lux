package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * Request body of [energy.lux.endpoints.CoopPostEndpoint] (`POST /coop`).
 */
@JsExport
@Serializable
data class CoopRequest(
    val ids: List<String>,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

/**
 * Response body of [energy.lux.endpoints.CoopGetEndpoint] / [energy.lux.endpoints.CoopPostEndpoint] (`GET|POST /coop`).
 */
@JsExport
@Serializable
data class CoopResponse(
    val memberIds: List<String> = emptyList(),
    val memberCount: Int? = null,
    val activeMemberCount: Int? = null,
    val kpis: ScopeKpisDto? = null,
    val gto: GtoDto? = null,
    val gelijktijdigheid: GelijktijdigheidDto? = null,
    val sankey: SankeyDto? = null,
    val summerWeek: WeekSliceDto? = null,
    val winterWeek: WeekSliceDto? = null,
    val netLoad: NetLoadDto? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}
