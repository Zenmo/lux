package energy.lux.dto

import kotlin.js.JsExport
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.serialization.Serializable

@JsExport
@Serializable
@Suppress("NON_EXPORTABLE_TYPE")
data class LiveStateDto(
    val state: String,
    val secondsPerDay: Double,
    val timeStepsElapsed: Int,
    val currentTime: Instant,
    val timeStepDuration: Duration,
)

@JsExport
@Serializable
data class SpeedRequest(
    val secondsPerDay: Double,
)
