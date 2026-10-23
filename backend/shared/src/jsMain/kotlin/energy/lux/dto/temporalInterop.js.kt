package energy.lux.dto

import js.temporal.Duration as TemporalDuration
import js.temporal.Instant as TemporalInstant
import kotlin.js.JsExport
import kotlin.time.Duration
import kotlin.time.Instant

fun Instant.toTemporalInstant(): TemporalInstant =
    TemporalInstant.from(toString())

fun TemporalInstant.toKotlinInstant(): Instant =
    Instant.parse(toString())

fun Duration.toTemporalDuration(): TemporalDuration =
    TemporalDuration.from(toIsoString())

fun TemporalDuration.toKotlinDuration(): Duration =
    Duration.parseIsoString(toString())

/** Simulated time of the next tick as a JS `Temporal.Instant`. */
@JsExport
fun liveStateTimeStamp(state: LiveState): TemporalInstant =
    state.timeStamp.toTemporalInstant()

/** Simulated time that passes in one tick as a JS `Temporal.Duration`. */
@JsExport
fun liveStateTimeStep(state: LiveState): TemporalDuration =
    state.timeStep.toTemporalDuration()

/** Simulated time per real second as a JS `Temporal.Duration`. */
@JsExport
fun liveStateSimulationTimePerSecond(state: LiveState): TemporalDuration =
    state.simulationTimePerSecond.toTemporalDuration()

/** Time of the first value in [event] as a JS `Temporal.Instant`. */
@JsExport
fun liveEventTimeStamp(event: LiveDataEvent): TemporalInstant =
    event.timeStamp.toTemporalInstant()

/** Time between values in [event] as a JS `Temporal.Duration`. */
@JsExport
fun liveEventTimeStep(event: LiveDataEvent): TemporalDuration =
    event.timeStep.toTemporalDuration()
