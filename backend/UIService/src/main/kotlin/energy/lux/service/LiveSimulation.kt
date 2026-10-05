package energy.lux.service

import energy.lux.dto.LiveState
import energy.lux.dto.LiveState.Companion.DEFAULT_SECONDS_PER_SIMULATED_DAY
import energy.lux.engine.dataclasses.J_TimeParameters
import java.time.Year
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlin.time.DurationUnit
import kotlin.time.Instant
import kotlin.time.toDuration

/**
 * The live clock of one [SimulationSession] (plan 04): a loop thread that ticks the engine's
 * live simulation ([EnergyModel.f_runTimestep]) at a constant pace, plus the pause/start/reset
 * and speed controls the live API exposes.
 *
 * Everything that touches the model happens under the SESSION monitor — the same monitor every
 * [SimulationSession] method takes — so a tick can never interleave a session method, and a
 * model swap between ticks is always seen whole: the loop re-reads `session.em` every tick and
 * caches nothing model-shaped. Long model operations (a rapid run takes ~a minute) run inside
 * [whilePaused], which parks the loop instead of letting tick attempts pile up on the monitor;
 * ticks resume from the current wall clock afterwards, without a catch-up burst.
 *
 * The engine loops the year on its own (`f_loopSimulation` on the last step of the run) — that
 * behaviour is untouched; [restart] is the same reset on demand, to the run start (Jan 1st).
 */
class LiveSimulation(private val session: SimulationSession) {

    /** Is the live clock ticking. Written only under the session monitor. */
    @Volatile private var running = false

    /** Wall-clock seconds per simulated day; smaller is faster. */
    @Volatile private var secondsPerSimulatedDay: Double = DEFAULT_SECONDS_PER_SIMULATED_DAY

    /** How many [whilePaused] blocks are holding the loop parked. */
    private val pauseRequests = AtomicInteger(0)

    /** The error that parked the loop, or null. Written only under the session monitor. */
    private var lastError: String? = null

    /** When the next tick is due (System.nanoTime). Read/written only under the session monitor. */
    private var nextTickAtNanos = 0L

    /** The loop thread, lazily created by [start] and [restart]. Guarded by this LiveSimulation. */
    private var loopThread: Thread? = null

    /**
     * The loop thread's monitor handle. [SimulationSession] methods synchronize on `this` — the
     * session object — so this is that same monitor; parking and waking the loop needs
     * `wait`/`notifyAll`, which Kotlin only exposes through the platform `Object`.
     */
    private val sessionMonitor get() = session as java.lang.Object

    // ------------------------------------------------------------------ the controls

    /** Start ticking from the current position. A no-op when already running. */
    fun start(): LiveState {
        ensureLoopThread()
        synchronized(sessionMonitor) {
            requireTimeParameters("start")
            if (!running) {
                running = true
                lastError = null
                nextTickAtNanos = System.nanoTime() + tickDelayNanos()
            }
            sessionMonitor.notifyAll()
            return state()
        }
    }

    /** Stop ticking; the simulated position stays where it is. */
    fun pause(): LiveState = synchronized(sessionMonitor) {
        running = false
        sessionMonitor.notifyAll()
        state()
    }

    /**
     * Reset to the run start (Jan 1st 00:00) and start ticking — "play from the start". The
     * engine's own year-end loop does the same reset; this is that, on demand.
     */
    fun restart(): LiveState {
        ensureLoopThread()
        synchronized(sessionMonitor) {
            requireTimeParameters("restart")
            session.em.f_resetLiveSimulation()
            running = true
            lastError = null
            nextTickAtNanos = System.nanoTime() + tickDelayNanos()
            sessionMonitor.notifyAll()
            return state()
        }
    }

    /** Set the pace; applies from the next tick on. */
    fun setSecondsPerSimulatedDay(secondsPerSimulatedDay: Double): LiveState {
        require(secondsPerSimulatedDay.isFinite() && secondsPerSimulatedDay > 0.0) {
            "secondsPerSimulatedDay must be a positive number, got $secondsPerSimulatedDay"
        }
        synchronized(sessionMonitor) {
            this.secondsPerSimulatedDay = secondsPerSimulatedDay
            // Pull the pending deadline in to the new pace — never push it out: a tick that is
            // already due stays due, and a pace that slowed keeps at most its old deadline.
            val now = System.nanoTime()
            if (running && nextTickAtNanos > now) {
                nextTickAtNanos = minOf(nextTickAtNanos, now + tickDelayNanos())
            }
            sessionMonitor.notifyAll()
            return state()
        }
    }

    fun getState(): LiveState = synchronized(sessionMonitor) { state() }

    /**
     * Run [block] while the live clock is parked. The session's model-touching methods run
     * inside this, so a long model operation — a rapid run, a scenario apply that swaps the
     * model — is never interleaved by a tick. The session monitor is held for the whole block,
     * so ordinary session calls still queue up behind it exactly as they did before.
     */
    fun <R> whilePaused(block: () -> R): R {
        pauseRequests.incrementAndGet()
        try {
            return synchronized(sessionMonitor) { block() }
        } finally {
            if (pauseRequests.decrementAndGet() <= 0) {
                synchronized(sessionMonitor) { sessionMonitor.notifyAll() }
            }
        }
    }

    // ------------------------------------------------------------------ the state

    /** One live state, always read under the session monitor so it cannot land mid-tick. */
    private fun state(): LiveState = LiveState(
        running = running,
        secondsPerSimulatedDay = secondsPerSimulatedDay,
        timestamp = currentTimestampOrNull(),
        timeStep = currentTimeStepOrNull(),
        loopCount = session.em.v_liveSimLoopCount,
        // No /live/data streams exist yet (plan 04 slice 2); the count is a contract placeholder.
        subscriberCount = 0,
        error = lastError,
    )

    private fun currentTimestampOrNull(): Instant? {
        val em = session.em
        val timeParameters = em.p_timeParameters ?: return null
        val timeVariables = em.p_timeVariables ?: return null
        return instantOfHourOffset(timeParameters, timeVariables.t_h)
    }

    private fun currentTimeStepOrNull(): Duration? =
        session.em.p_timeParameters?.let { hoursToDuration(it.timeStep_h) }

    // ------------------------------------------------------------------ the loop

    /**
     * One daemon thread per session, for the lifetime of the server: while paused or not
     * running it parks on the session monitor, so a parked loop costs nothing.
     */
    private fun ensureLoopThread() {
        synchronized(this) {
            val existing = loopThread
            if (existing != null && existing.isAlive) return
            loopThread = thread(
                isDaemon = true,
                name = "live-simulation-${session.dataset}",
            ) { runLoop() }
        }
    }

    private fun runLoop() {
        try {
            while (true) {
                synchronized(sessionMonitor) {
                    while (!running || pauseRequests.get() > 0) {
                        parkUntilWoken()
                    }
                    val now = System.nanoTime()
                    if (now < nextTickAtNanos) {
                        parkUntilDeadline(nextTickAtNanos - now)
                        // Re-check running/pause/speed first: a wake-up is not necessarily a tick.
                        continue
                    }
                    tick(now)
                }
            }
        } catch (e: InterruptedException) {
            // Nothing in this server interrupts the loop thread; if something ever does, park
            // honestly rather than die with a state that still claims to be ticking.
            synchronized(sessionMonitor) { park("the live loop was interrupted: $e") }
        }
    }

    /**
     * One live step, under the session monitor. Deadline-anchored, not re-anchored on the fire
     * time: the next deadline absorbs lateness up to one delay, so interference (a session call
     * parking the loop) does not slow the pace the interface set. A tick that overran its whole
     * delay fires the next one immediately — no catch-up burst either way.
     *
     * A tick that throws parks the loop with the error on record rather than killing the
     * thread — `GET /live/state` shows it and a later [start] revives the clock.
     */
    private fun tick(now: Long) {
        val em = session.em
        val timeParameters = em.p_timeParameters
        if (timeParameters == null || em.p_timeVariables == null) {
            park("the session has no time parameters; the dataset is not loaded for live simulation")
            return
        }
        try {
            em.f_runTimestep()
            nextTickAtNanos = max(now, nextTickAtNanos + tickDelayNanos())
        } catch (t: Throwable) {
            park(t.toString())
        }
    }

    private fun park(message: String) {
        running = false
        lastError = message
    }

    /**
     * Wall-clock nanoseconds between two ticks at the current pace. Saturated at a delay no
     * session ever outlives, so an absurdly slow pace cannot overflow the sum
     * `System.nanoTime() + delay` into the negative and busy-loop instead.
     */
    private fun tickDelayNanos(): Long {
        val timeStep_h = session.em.p_timeParameters?.timeStep_h ?: return 0L
        val nanos = secondsPerSimulatedDay * NANOS_PER_SECOND * timeStep_h / HOURS_PER_DAY
        return max(1L, nanos.coerceAtMost(MAX_TICK_DELAY_NANOS.toDouble()).roundToLong())
    }

    private fun parkUntilWoken() = sessionMonitor.wait()

    private fun parkUntilDeadline(nanosLeft: Long) {
        // + 1 ms so a deadline less than a millisecond away never integer-divides down to
        // wait(0), which parks forever rather than until the deadline.
        sessionMonitor.wait(nanosLeft / NANOS_PER_MILLISECOND + 1)
    }

    private fun requireTimeParameters(action: String) {
        val em = session.em
        require(em.p_timeParameters != null && em.p_timeVariables != null) {
            "cannot $action the live simulation: the dataset is not loaded for it"
        }
    }

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
        const val NANOS_PER_MILLISECOND = 1_000_000L
        const val HOURS_PER_DAY = 24.0
        const val SECONDS_PER_HOUR = 3600.0

        /** A tick delay ceiling (~31.7 years) that `System.nanoTime() + delay` cannot overflow. */
        const val MAX_TICK_DELAY_NANOS = 1_000_000_000_000_000_000L

        /**
         * The zone the engine's year starts in: LUX starts Jan 1st at 00:00 Europe/Amsterdam
         * time. Simulated hours are added linearly from that instant — a simulated day is 24
         * simulated hours, so summer time does not stretch it.
         */
        val AMSTERDAM = ZoneId.of("Europe/Amsterdam")
    }

    // ------------------------------------------------------------------ simulated time
    // The engine counts time as an hour offset from the year start; the API speaks instants.
    // These are the only places that translate, so the offset never leaks.

    private fun startOfYear(startYear: Int): java.time.Instant =
        Year.of(startYear).atMonth(1).atDay(1).atStartOfDay(AMSTERDAM).toInstant()

    /** An hour offset from the year start to the instant it names. */
    internal fun instantOfHourOffset(timeParameters: J_TimeParameters, t_h: Double): Instant {
        val start = startOfYear(timeParameters.startYear)
        return Instant.fromEpochSeconds(start.epochSecond + (t_h * SECONDS_PER_HOUR).roundToLong())
    }

    /** An hour count to the duration it names, e.g. 0.25 -> PT15M. */
    internal fun hoursToDuration(hours: Double): Duration =
        (hours * SECONDS_PER_HOUR).roundToLong().toDuration(DurationUnit.SECONDS)
}
