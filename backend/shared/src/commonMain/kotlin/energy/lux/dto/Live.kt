package energy.lux.dto

import kotlin.js.JsExport
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.serialization.Serializable

/**
 * Where the live simulation of one dataset stands. Every `/live/` control route answers with this.
 */
@JsExport
@Serializable
data class LiveState(
    val running: Boolean,
    /** Simulated time of the next tick. */
    val timeStamp: Instant,
    /** Simulated time that passes in one tick. */
    val timeStep: Duration,
    /** Wall-clock time the live simulation takes to simulate one day. Zero runs it as fast as possible. */
    val realTimePerSimulatedDay: Duration,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
data class LiveSpeedRequest(
    /** See [LiveState.realTimePerSimulatedDay]. Must not be negative. */
    val realTimePerSimulatedDay: Duration,
) {
    fun toJsonString(): String = encodeDto(serializer())
}
