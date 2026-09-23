package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * WHICH connections the energy hub this session holds is made of (`GET|POST /energy-hub`).
 *
 * Membership and the coop it lives in. The hub serves the SAME sliders as the main screen — same ids, same
 * labels, the same `InputDef` objects — over a narrower set of grid connections, which is exactly what
 * `UI_EnergyHub` does in the source by giving its dashboard its own `UI_Tabs` initialised with the hub's
 * coop. So its catalogue is `GET /catalog?coop=<coopId>` and its values `POST /values` with that same id:
 * one document type, one write route, with the scope named rather than given its own endpoints.
 *
 * See [energy.lux.endpoints.EnergyHubGetEndpoint], [energy.lux.endpoints.EnergyHubPostEndpoint] and
 * `SimulationSession.getEnergyHub`.
 */
@JsExport
@Serializable
data class EnergyHubState(
    /** Is a hub configured in this session at all? Everything below is empty when it is not. */
    val configured: Boolean = false,
    /**
     * The id of the coop the engine holds this hub in — what `GET /catalog?coop=…` and `POST /values`
     * name to read and write the hub's sliders. It changes when a scenario press rebuilds the coop, so
     * the interface re-reads it rather than remembering one.
     */
    val coopId: String? = null,
    /** The connections the user picked on the map. */
    val memberIds: List<String> = emptyList(),
    /**
     * The hub's own collective solar/wind/battery connections — what its `el_collective` sliders build on.
     * Empty for a dataset that carries none (the loader only creates them for a project with more than one
     * company building).
     */
    val collectiveAssetIds: List<String> = emptyList(),
    /**
     * [memberIds] + [collectiveAssetIds]: what the hub's RESULTS aggregate over. The source adds the same
     * connections to the coop (`f_addSliderEAGridConnections` ends with `v_energyHubCoop.f_addMemberGCs`),
     * without which a solar farm the hub's own slider just built would produce outside its own picture.
     */
    val coopIds: List<String> = emptyList(),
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
