package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * The energy hub this session holds (`GET|POST /energy-hub`).
 *
 * One field, because one is enough. A hub IS its coop, and the coop id is how every other route names it:
 * the hub's sliders are `GET /catalog?coop=<coopId>` and `POST /values` with that same id, and its results
 * are `GET /results-data?scope=coop&coop=<coopId>`.
 *
 * Nothing else is sent. The membership lives in the coop, so a copy of it here could only disagree with the
 * engine. Anything that needs to know which connections a hub covers asks the engine through one of those
 * routes.
 *
 * See [energy.lux.endpoints.EnergyHubGetEndpoint], [energy.lux.endpoints.EnergyHubPostEndpoint] and
 * `SimulationSession.getEnergyHub`.
 */
@JsExport
@Serializable
data class EnergyHubState(
    /** The coop this hub lives in, or null when there is no hub. */
    val coopId: String? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

/**
 * Request body of [energy.lux.endpoints.EnergyHubPostEndpoint].
 *
 * - `configure` takes [ids] and builds the hub (at least two known connections).
 * - `clear` takes the hub down.
 *
 * Slider values are not here: they go to `POST /values` with the hub's `coopId`, like every other
 * slider value.
 */
@JsExport
@Serializable
data class EnergyHubRequest(
    val action: String = "configure",
    val ids: List<String> = emptyList(),
) {
    fun toJsonString(): String = encodeDto(serializer())
}

/**
 * Request body of [energy.lux.endpoints.FilterCoopPostEndpoint].
 *
 * - `configure` takes [ids] and makes that selection stand (at least two known connections).
 * - `clear` drops it.
 */
@JsExport
@Serializable
data class FilterCoopRequest(
    val action: String = "configure",
    val ids: List<String> = emptyList(),
) {
    fun toJsonString(): String = dtoJson.encodeToString(serializer(), this)
}

/**
 * What the server holds for a committed map filter.
 *
 * [coopId] is the whole point: the results column names the selection by it on
 * `GET /results-data?scope=coop&coop=…` instead of resending its membership on every refresh. Null when no
 * filter stands.
 *
 * The SLIDERS are deliberately not scoped by this. A filter is a way of looking at the model, not of
 * editing part of it, so the rail keeps reading the whole area while a filter is committed — unlike an
 * energy hub, which narrows both.
 */
@JsExport
@Serializable
data class FilterCoopState(
    val coopId: String? = null,
    val memberIds: List<String> = emptyList(),
) {
    fun toJsonString(): String = dtoJson.encodeToString(serializer(), this)
}
