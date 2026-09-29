package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * One request about the solar parks, wind parks and batteries a user draws on the map (`POST /custom-gc`):
 *
 *  - `check`: is the drawn `polygon` a usable area? Changes nothing.
 *  - `add`: builds a `kind` on the `polygon` (a solar park) or at `lat`/`lon` (the other two), hung off the
 *    transformer `gridNodeId`.
 *  - `remove` / `removeAll`: takes out the drawn connection `id`, or all of them.
 *  - `apply`: sets ONE setting `inputId` of the drawn connection `id` to `value`.
 */
@JsExport
@Serializable
data class CustomGcRequest(
    val action: String,
    val kind: String? = null,
    val gridNodeId: String? = null,
    val polygon: List<List<Double>> = emptyList(),
    val lat: Double? = null,
    val lon: Double? = null,
    val id: String? = null,
    val inputId: String? = null,
    val value: Double? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

/** How one kind is put on the map: drawn corner by corner as an area, or placed with one click. */
@JsExport
@Serializable
data class CustomGcKindRule(
    val kind: String,
    val area: Boolean,
)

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

/** A number the settings page shows but does not let the user change, like the size of a drawn area. */
@JsExport
@Serializable
data class CustomGcReadout(
    val id: String,
    val value: Double,
    val unit: String,
    /** How many decimals to show. */
    val decimals: Int,
)

/** The settings page of one drawn connection, read from the model. */
@JsExport
@Serializable
data class CustomGcSettings(
    val id: String,
    val kind: String,
    val name: String,
    val gridNodeId: String? = null,
    val readouts: List<CustomGcReadout> = emptyList(),
    /** Only the settings that apply right now, in the order the page shows them. */
    val controls: List<CustomGcControl> = emptyList(),
    /** Whether the year has been run since the connection was drawn. */
    val hasResults: Boolean = false,
)

/**
 * The answer of `GET` and `POST /custom-gc`. Which fields are filled depends on the question:
 *
 *  - `GET` without an id: the drawing rules, `kinds` and `minCorners`.
 *  - `GET` with an id, `add` and `apply`: the `settings` page of that connection.
 *  - `check`: `areaProblem`, empty when the area is usable.
 */
@JsExport
@Serializable
data class CustomGcResponse(
    val scenarioUUID: String? = null,
    val kinds: List<CustomGcKindRule> = emptyList(),
    /** The fewest corners a drawn area can have. */
    val minCorners: Int = 0,
    val settings: CustomGcSettings? = null,
    /** Why a drawn area cannot be used: `TOO_FEW_CORNERS` or `LINES_CROSS`. */
    val areaProblem: String? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}
