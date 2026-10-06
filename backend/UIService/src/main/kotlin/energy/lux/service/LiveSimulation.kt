package energy.lux.service

import energy.lux.dto.LiveStateDto
import energy.lux.engine.EnergyModel
import java.time.Year
import java.time.ZoneId
import java.util.concurrent.CancellationException
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.toKotlinInstant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class LiveSimulationState {
    RUNNING,
    PAUSED,
}

/**
 * Service managing live, step-by-step simulation execution for an [EnergyModel].
 *
 * Run ticks periodically on a background coroutine dispatcher, provide pause/start/restart/speed
 * control, and guarantee mutual exclusion with [SimulationSession] via [whilePaused].
 */
class LiveSimulation(
    @Volatile var energyModel: EnergyModel,
    val dataset: String,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default + SupervisorJob()),
) : AutoCloseable {

    private val lock = ReentrantLock()

    @Volatile
    var state: LiveSimulationState = LiveSimulationState.PAUSED
        private set

    @Volatile
    var secondsPerDay: Double = DEFAULT_SECONDS_PER_DAY
        private set

    private var tickerJob: Job? = null
    private var isClosed = false

    fun start() {
        lock.withLock {
            checkNotClosed()
            if (state == LiveSimulationState.RUNNING) return
            startInternal()
        }
    }

    fun pause() {
        lock.withLock {
            checkNotClosed()
            if (state == LiveSimulationState.PAUSED) return
            pauseInternal()
        }
    }

    fun restart() {
        lock.withLock {
            checkNotClosed()
            val wasRunning = state == LiveSimulationState.RUNNING
            if (wasRunning) {
                pauseInternal()
            }
            energyModel.f_resetLiveSimulation()
            if (wasRunning) {
                startInternal()
            }
        }
    }

    fun setSpeed(secondsPerDay: Double) {
        lock.withLock {
            checkNotClosed()
            require(secondsPerDay.isFinite() && secondsPerDay > 0.0) {
                "speed in secondsPerDay must be a finite positive number, got $secondsPerDay"
            }
            this.secondsPerDay = secondsPerDay
        }
    }

    /**
     * Execute [block] while guaranteeing that the simulation is not actively stepping.
     *
     * If the simulation is currently running, it is temporarily paused for the duration of [block]
     * and automatically resumed afterward. If already paused, it executes under the lock and remains paused.
     */
    fun <R> whilePaused(block: () -> R): R = lock.withLock {
        checkNotClosed()
        val wasRunning = state == LiveSimulationState.RUNNING
        if (wasRunning) {
            pauseInternal()
        }
        try {
            block()
        } finally {
            if (wasRunning && !isClosed) {
                startInternal()
            }
        }
    }

    fun getState(): LiveStateDto = lock.withLock {
        LiveStateDto(
            state = state.name,
            secondsPerDay = secondsPerDay,
            timeStepsElapsed = energyModel.v_timeStepsElapsed,
            currentTime = currentInstant(),
            timeStepDuration = timeStepDuration(),
        )
    }

    fun calculateTickDelayMs(): Long {
        val timeStep_h = energyModel.p_timeParameters.timeStep_h
        val stepsPerDay = 24.0 / timeStep_h
        val intervalMs = (secondsPerDay * 1000.0 / stepsPerDay).toLong()
        return intervalMs.coerceAtLeast(1L)
    }

    fun currentInstant(): Instant {
        val startYear = energyModel.p_timeParameters.startYear
        val startOfYear = Year.of(startYear)
            .atMonth(1)
            .atDay(1)
            .atStartOfDay(AMSTERDAM_ZONE)
            .toInstant()
            .toKotlinInstant()
        val elapsedSeconds = (energyModel.v_timeStepsElapsed * energyModel.p_timeParameters.timeStep_h * 3600.0).roundToLong()
        return startOfYear.plus(elapsedSeconds.seconds)
    }

    fun timeStepDuration(): Duration {
        val stepSeconds = (energyModel.p_timeParameters.timeStep_h * 3600.0).roundToLong()
        return stepSeconds.seconds
    }

    private fun startInternal() {
        state = LiveSimulationState.RUNNING
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive && state == LiveSimulationState.RUNNING) {
                val delayMs = calculateTickDelayMs()
                delay(delayMs)
                if (!isActive) break
                lock.withLock {
                    if (isActive && state == LiveSimulationState.RUNNING) {
                        try {
                            energyModel.f_runTimestep()
                        } catch (t: Throwable) {
                            if (t is CancellationException) throw t
                            state = LiveSimulationState.PAUSED
                            System.err.println("Live simulation encountered an error and paused: ${t.message}")
                            return@launch
                        }
                    }
                }
            }
        }
    }

    private fun pauseInternal() {
        state = LiveSimulationState.PAUSED
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun checkNotClosed() {
        check(!isClosed) { "LiveSimulation for dataset '$dataset' has been closed" }
    }

    override fun close() {
        lock.withLock {
            if (isClosed) return
            isClosed = true
            pauseInternal()
            scope.cancel()
        }
    }

    companion object {
        const val DEFAULT_SECONDS_PER_DAY = 5.0
        val AMSTERDAM_ZONE: ZoneId = ZoneId.of("Europe/Amsterdam")
    }
}
