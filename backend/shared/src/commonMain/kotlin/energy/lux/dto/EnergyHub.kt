package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * The energy hub this session holds (`GET|POST /energy-hub`).
 *
 * The hub serves the SAME sliders as the main screen — same ids, same labels — over a narrower set of grid
 * connections, which is exactly what `UI_EnergyHub` does in the source by giving its dashboard its own
 * `UI_Tabs` initialised with the hub's coop. So [catalog] is an ordinary [CatalogResponse] and the interface
 * renders it with the component it already has; only its content is narrower, and a group with no connection
 * in the hub is absent rather than served empty.
 *
 * Because the ids are shared, WHICH catalog a value is written to can never be implicit: hub values go to
 * `POST /energy-hub`, model values to `POST /values`, and neither route can be mistaken for the other.
 *
 * See [energy.lux.endpoints.EnergyHubGetEndpoint], [energy.lux.endpoints.EnergyHubPostEndpoint] and
 * `SimulationSession.getEnergyHub`.
 */
@JsExport
@Serializable
data class EnergyHubState(
    /** Is a hub configured in this session at all? Everything below is empty when it is not. */
    val configured: Boolean = false,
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
    /** The hub's tab → group → slider document, or `null` when no hub is configured. */
    val catalog: CatalogResponse? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

/**
 * Request body of [energy.lux.endpoints.EnergyHubPostEndpoint].
 *
 * - `configure` takes [ids] and builds the hub (at least two known connections).
 * - `values` takes [values] and applies them to the HUB's catalog. Like the main screen's released knob it
 *   does not recompute the year: that stays behind one `POST /values`, so a batch of edits costs one run.
 * - `clear` takes the hub down.
 */
@JsExport
@Serializable
data class EnergyHubRequest(
    val action: String = "configure",
    val ids: List<String> = emptyList(),
    val values: Map<String, Double> = emptyMap(),
) {
    fun toJsonString(): String = encodeDto(serializer())
}
