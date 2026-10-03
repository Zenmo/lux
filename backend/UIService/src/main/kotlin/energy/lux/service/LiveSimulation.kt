package energy.lux.service

import energy.lux.dto.LiveStateResponse
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.roundToLong
import kotlin.time.DurationUnit
import kotlin.time.toDuration
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Drives the live simulation of one [SimulationSession].
 *
 * A tick is one `EnergyModel.f_runTimestep()`: the model advances a single time step and appends the
 * resulting point to its live datasets. Ticks run on a wall-clock schedule set by [setSpeed] — the
 * number of wall-clock seconds one simulated day takes, 5 by default — so a viewer can watch a
 * simulated year pass in half an hour.
 *
 * The tick loop is a second writer to the model that the API routes already mutate. [whilePaused] is
 * the one exclusion primitive: a tick holds the lock while it runs, and every method of
 * [SimulationSession] takes that same lock, so a model access never interleaves with a tick. "Paused"
 * here means "not being ticked"; a block run through [whilePaused] leaves the running/paused state
 * alone.
 *
 * In-memory only: a restart rewinds the model, it is not persisted anywhere.
 */
class LiveSimulation internal constructor(
    private val session: SimulationSession,
    private val scheduler: ScheduledExecutorService,
) {
    /**
     * One completed tick: the simulation loop it belongs to (a finished or restarted simulated year)
     * and the index of the last completed step within that loop. Subscribers order on it, so a year
     * wrap or restart is never mistaken for time moving backwards.
     */
    data class LivePosition(val loop: Int, val step: Int) : Comparable<LivePosition> {
        override fun compareTo(other: LivePosition): Int =
            compareValuesBy(this, other, { it.loop }, { it.step })
    }

    private val lock = ReentrantLock()
    private var running = false
    private var speedSecondsPerDay = DEFAULT_SPEED_SECONDS_PER_DAY
    private var scheduled: ScheduledFuture<*>? = null

    /**
     * Positions of completed ticks, for streaming readers. A bounded buffer with `DROP_OLDEST`: a slow
     * client must never hold back the simulation, and it can recover a gap by re-reading the ring
     * buffers from the last timestamp it processed.
     */
    private val mutableTicks = MutableSharedFlow<LivePosition>(
        replay = 1,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Notifies subscribers after every completed tick. */
    val ticks: SharedFlow<LivePosition> = mutableTicks.asSharedFlow()

    /**
     * Run [block] with exclusive model access: any tick either finished already or waits until the
     * block returns. Does not change whether the simulation is running.
     */
    fun <R> whilePaused(block: () -> R): R = lock.withLock(block)

    /** Start ticking. Idempotent: starting a running simulation leaves the schedule alone. */
    fun start(): LiveStateResponse = lock.withLock {
        if (!running) {
            running = true
            scheduleNext()
        }
        stateLocked()
    }

    /**
     * Stop ticking. An in-flight tick finishes first — [lock] waits for it — so when this returns, the
     * model stands still.
     */
    fun pause(): LiveStateResponse = lock.withLock {
        running = false
        scheduled?.cancel(false)
        scheduled = null
        stateLocked()
    }

    /**
     * Rewind the model to Jan 1 and reset every live state, keeping the running/paused state. The next
     * tick writes step 0 of a fresh simulated year; while paused, that is the first tick after a later
     * start.
     */
    fun restart(): LiveStateResponse = lock.withLock {
        session.em.f_restartLiveSimulation()
        stateLocked()
    }

    /**
     * Set the pace in wall-clock seconds per simulated day. Re-arms a running schedule, so the change
     * takes effect from the next tick.
     *
     * @throws IllegalArgumentException when [secondsPerDay] is not a positive, finite number
     */
    fun setSpeed(secondsPerDay: Double): LiveStateResponse = lock.withLock {
        require(secondsPerDay.isFinite() && secondsPerDay > 0.0) {
            "secondsPerDay must be a positive, finite number of seconds, got $secondsPerDay"
        }
        speedSecondsPerDay = secondsPerDay
        if (running) {
            scheduled?.cancel(false)
            scheduleNext()
        }
        stateLocked()
    }

    /** The current state. */
    fun state(): LiveStateResponse = lock.withLock { stateLocked() }

    /**
     * Run one tick if the simulation is running, then re-arm the schedule. The scheduler calls this;
     * tests call it directly to step the model without waiting on wall-clock time.
     *
     * <p>A tick that throws must not leave a running clock with no schedule, so the re-arm happens in a
     * finally and the failure is reported rather than swallowed by the executor.
     */
    internal fun tickOnce() = lock.withLock {
        if (!running) return@withLock
        try {
            session.em.f_runTimestep()
            mutableTicks.tryEmit(positionLocked())
        } catch (e: Exception) {
            System.err.println("live simulation tick failed for dataset '${session.dataset}': $e")
            e.printStackTrace()
        } finally {
            if (running) scheduleNext()
        }
    }

    private fun scheduleNext() {
        val timeStep_h = session.em.p_timeParameters.timeStep_h
        scheduled = scheduler.schedule(
            { tickOnce() },
            tickDelayNanos(speedSecondsPerDay, timeStep_h),
            TimeUnit.NANOSECONDS,
        )
    }

    private fun positionLocked(): LivePosition {
        val energyModel = session.em
        return LivePosition(loop = energyModel.v_liveSimLoopCount, step = energyModel.v_timeStepsElapsed - 1)
    }

    private fun stateLocked(): LiveStateResponse {
        val energyModel = session.em
        val timeParameters = energyModel.p_timeParameters
        val timeVariables = energyModel.p_timeVariables
        return LiveStateResponse(
            running = running,
            speedSecondsPerDay = speedSecondsPerDay,
            timeStamp = instantFromHourOffset(timeParameters.startYear, timeVariables.t_h),
            timeStep = timeParameters.timeStep_h.toDuration(DurationUnit.HOURS),
            loop = energyModel.v_liveSimLoopCount,
        )
    }

    companion object {
        /** Wall-clock seconds one simulated day takes unless a caller sets another pace. */
        const val DEFAULT_SPEED_SECONDS_PER_DAY = 5.0

        /** The wall-clock delay between two ticks at [speedSecondsPerDay], for a model time step of [timeStep_h]. */
        private fun tickDelayNanos(speedSecondsPerDay: Double, timeStep_h: Double): Long =
            (speedSecondsPerDay * timeStep_h / 24.0 * NANOS_PER_SECOND).roundToLong()

        private const val NANOS_PER_SECOND = 1_000_000_000.0
    }
}

/**
 * A daemon scheduler for one live simulation. The executor starts its thread on the first scheduled
 * tick, so a session that is never started costs no thread; the thread is named after the dataset so
 * concurrent sessions can be told apart in a thread dump.
 */
internal fun newLiveScheduler(dataset: String): ScheduledExecutorService =
    Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "live-simulation-$dataset").apply { isDaemon = true }
    }
