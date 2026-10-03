package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * The live clock's state, served by `GET /live/state` and returned by every `PUT /live` control.
 *
 * The model keeps time as an hour offset from Jan 1; that detail stops here. [timeStamp] is a real
 * instant and [timeStep] a real duration, so a client draws a timeline without knowing the offset.
 */
@JsExport
@Serializable
data class LiveStateResponse(
    /** Whether the tick loop is running. A freshly loaded session is paused. */
    val running: Boolean,
    /** Wall-clock seconds per simulated day; the pace control's unit. */
    val speedSecondsPerDay: Double,
    /** The simulation time the model has reached. */
    val timeStamp: Instant,
    /** The model's time step, e.g. `PT15M`. */
    val timeStep: Duration,
    /** How many simulated years have completed or been restarted from. */
    val loop: Int,
) {
    fun toJsonString(): String = encodeDto(serializer())
}
