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
    /** Simulated time per real second. Zero runs it as fast as possible. */
    val simulationTimePerSecond: Duration,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
data class LiveSpeedRequest(
    /** Simulated time per real second. Must not be negative. */
    val simulationTimePerSecond: Duration,
) {
    fun toJsonString(): String = encodeDto(serializer())
}
