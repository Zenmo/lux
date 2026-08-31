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

/**
 * Request body of [energy.lux.endpoints.ResultsDataPostEndpoint] (`POST /results-data`) — the same three
 * scopes the GET form takes, moved off the query string.
 *
 * WHY IT EXISTS. A results read for a COOP scope names every member connection. On the query string that is
 * fine for a building total (two or three ids) and breaks for an energy hub: a hub built by picking
 * "Bedrijfspanden" in the filter is 221 connections on the business park, whose ids are BAG address uids
 * (`addressuid.0505010000050506`), so the URL came to ~9 600 characters and the server answered 404 — the
 * results column silently kept whatever it had, which reads as "the whole model came back". A member list has
 * no upper bound, so it belongs in a body, exactly like [CoopRequest].
 *
 * The GET form stays: it is shorter to read in a log or a browser bar and is correct for `model`, `gc` and a
 * small coop.
 */
@JsExport
@Serializable
data class ResultsDataRequest(
    /** `model` | `gc` | `coop` — [energy.lux.dto.ResultsScope]'s own constants. */
    val scope: String,
    /** The connection id for `gc`; the label for `coop`; unused for `model`. */
    val id: String? = null,
    /** The member connections for `coop`. */
    val ids: List<String> = emptyList(),
) {
    fun toJsonString(): String = encodeDto(serializer())
}
