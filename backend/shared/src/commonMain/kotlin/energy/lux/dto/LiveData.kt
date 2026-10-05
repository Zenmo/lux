package energy.lux.dto

import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.serialization.Serializable

/**
 * THE WIRE CONTRACT OF THE LIVE SIMULATION — `GET /live/state` and the `PUT /live/...`
 * control routes of the live view (plan 04, slice 1).
 *
 * `Instant` and `Duration` ride the wire as their ISO-8601 strings (`"2026-01-01T00:00:00Z"`,
 * `"PT15M"`) via kotlinx-serialization's built-in serializers, so the hour offsets the engine
 * counts in never leave the service layer. `timestamp`/`timeStep` are null on a session whose
 * dataset never loaded time parameters — an honest answer rather than an exception, the same
 * way [ResultsData] carries nulls for blocks an engine did not produce.
 *
 * No `@JsExport` (yet): the frontend that will stream `GET /live/data` is future work, and
 * exporting these properties would freeze their JS interop before anything reads them.
 */
@Serializable
data class LiveState(
    /** Is the live clock ticking. */
    val running: Boolean = false,
    /** Wall-clock seconds per simulated day; smaller is faster. Default 5. */
    val secondsPerSimulatedDay: Double = DEFAULT_SECONDS_PER_SIMULATED_DAY,
    /** Current simulated time; null when the session has no time parameters (unloaded dataset). */
    val timestamp: Instant? = null,
    /** Hours per live tick, e.g. PT15M; null with no time parameters. */
    val timeStep: Duration? = null,
    /** How often the live clock was reset: the automatic year-end loop plus manual restarts. */
    val loopCount: Int = 0,
    /** Open `GET /live/data` streams. */
    val subscriberCount: Int = 0,
    /** The error that parked the live clock, if any. */
    val error: String? = null,
) {
    /** The body every `/live` control route answers with. */
    fun toJsonString(): String = encodeDto(serializer())

    companion object {
        /** The default the prompt set: one simulated day every five wall-clock seconds. */
        const val DEFAULT_SECONDS_PER_SIMULATED_DAY = 5.0
    }
}
