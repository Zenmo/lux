package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * Request body of [energy.lux.endpoints.CustomGcEndpoint] (`POST /custom-gc`) — issue #156, the energy assets
 * a user draws onto the map.
 *
 * One body for four actions, the same way `POST /capacity-sharing` carries create and clear:
 *
 * - `add` — [kind] plus a location. A `SOLARFARM` carries the [polygon] the user clicked out; a `WINDFARM` or
 *   `BATTERY` carries [lat]/[lon], since the source generates their footprint from a single click.
 * - `remove` — [id] of a custom asset. Refuses anything that is not one.
 * - `removeAll` — every custom asset of this session.
 * - `apply` — [id] plus [values] of that asset's settings page.
 *
 * Nothing here recomputes the year. The model is mutated and the standings come back; the expensive run stays
 * behind the frontend's "Jaar doorrekenen", exactly as it does for a released slider. That mirrors the
 * source, where each of these ends in `f_resetSettings()` — results are invalid until the next rapid run.
 */
@JsExport
@Serializable
data class CustomGcRequest(
    /** `add` | `remove` | `removeAll` | `apply`. */
    val action: String,
    /** `add` only: `SOLARFARM` | `WINDFARM` | `BATTERY`. */
    val kind: String? = null,
    /** `add` only: the transformer to hang the new connection off. */
    val gridNodeId: String? = null,
    /** `add` of a `SOLARFARM`: the drawn ring as `[lat, lon]` pairs, at least three of them. */
    val polygon: List<List<Double>> = emptyList(),
    /** `add` of a `WINDFARM` or `BATTERY`: the clicked point. */
    val lat: Double? = null,
    val lon: Double? = null,
    /** `remove` and `apply`: which custom asset. */
    val id: String? = null,
    /** `apply`: control id -> value, an ENUM's value being its option index. */
    val values: Map<String, Double> = emptyMap(),
) {
    fun toJsonString(): String = encodeDto(serializer())
}

/** One custom asset, as the button block and the map need to know it. */
@JsExport
@Serializable
data class CustomGcEntry(
    val id: String,
    /** `SOLARFARM` | `WINDFARM` | `BATTERY`. */
    val kind: String,
    /** Its own name on the map — "Zonnepark 1", "Windpark 2", "Buurtbatterij 1". */
    val name: String,
)

/**
 * One control on a custom asset's settings page, in the same shape `GET /catalog` gives a slider — so the
 * page renders with the same Slider / Checkbox / Dropdown primitives as the rest of the left rail.
 *
 * [kind] is `SLIDER`, `CHECKBOX` or `ENUM`. For an `ENUM`, [options] holds the labels and [value] is the
 * index of the selected one.
 */
@JsExport
@Serializable
data class CustomGcControl(
    val id: String,
    val label: String,
    val kind: String,
    val unit: String = "",
    val min: Double = 0.0,
    val max: Double = 0.0,
    val step: Double = 1.0,
    val value: Double = 0.0,
    val options: List<String> = emptyList(),
)

/**
 * The settings page of ONE custom asset: what the AnyLogic `gr_customGC*Settings` groups draw.
 *
 * [readouts] are the figures the source prints as text rather than offering as a control — a solar park's
 * area in hectares and its resulting installed power in kW.
 */
@JsExport
@Serializable
data class CustomGcSettings(
    val id: String,
    val kind: String,
    val name: String,
    val gridNodeId: String? = null,
    val readouts: Map<String, Double> = emptyMap(),
    val controls: List<CustomGcControl> = emptyList(),
)

/**
 * Response body of [energy.lux.endpoints.CustomGcEndpoint] (`GET|POST /custom-gc`).
 *
 * [assets] is always the full current list, so one response tells the caller everything it needs to redraw
 * the button block. [settings] is present when the request addressed one asset (a `GET ?id=`, an `add`, or an
 * `apply`) and null otherwise. [applied] names the control ids an `apply` actually landed — an id this page
 * does not serve shows up by its absence instead of being silently swallowed.
 */
@JsExport
@Serializable
data class CustomGcResponse(
    val scenario: String,
    val assets: List<CustomGcEntry> = emptyList(),
    val settings: CustomGcSettings? = null,
    val applied: List<String> = emptyList(),
) {
    fun toJsonString(): String = encodeDto(serializer())
}
