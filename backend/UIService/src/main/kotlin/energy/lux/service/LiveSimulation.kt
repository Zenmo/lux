package energy.lux.service

import energy.lux.dto.LiveState
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Runs the model of one [SimulationSession] at a steady pace, one time step per tick, so a user can watch it.
 *
 * This is the live simulation, as opposed to the rapid run which simulates a whole year at once. The two
 * take turns on the same model: the rapid run saves the live position and the states of the assets, and
 * puts them back when it is done. They must never overlap, and neither may any other read or change of
 * the model. That is what [lock] is for: every tick takes it, and every other read or change of the model
 * takes it too.
 *
 * A new live simulation is paused.
 *
 * @param lock the session lock, owned by the [SimulationSession]. Passed in (rather than owned here) so
 * the session and the loop exclude each other on the same lock.
 */
class LiveSimulation(
    private val model: LiveModel,
    private val lock: ReentrantLock,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    /** Guarded by [lock]. Null while paused. */
    private var loop: Job? = null

    private val tickCounter = MutableStateFlow(0L)

    /**
     * Increases after every tick. Collect it to read the model each time it changed.
     */
    val ticks: StateFlow<Long> = tickCounter.asStateFlow()

    /**
     * How many collectors [ticks] currently has. Tests use it to prove a cancelled stream left no
     * subscriber behind; production code does not need it.
     */
    val tickSubscriptions: StateFlow<Int>
        get() = tickCounter.subscriptionCount

    /**
     * Wall-clock time it takes to simulate one day. Zero runs the simulation as fast as possible.
     */
    @Volatile
    var realTimePerSimulatedDay: Duration = 5.seconds
        set(value) {
            require(!value.isNegative()) { "realTimePerSimulatedDay must not be negative, got $value" }
            field = value
        }

    fun start(): Unit = lock.withLock {
        if (loop == null) {
            loop = scope.launch { runLoop() }
        }
    }

    /**
     * Stop ticking. When this returns, no tick is running and none will run until the next [start].
     *
     * Do not call this while holding [lock]: it waits for the tick in progress, which waits for the lock.
     */
    fun pause() {
        check(!lock.isHeldByCurrentThread) { "pause() must not be called while holding the lock" }
        // Join outside the lock: the tick in progress needs the lock to finish.
        val stopping = lock.withLock {
            val current = loop
            loop = null
            current
        } ?: return
        runBlocking { stopping.cancelAndJoin() }
    }

    /**
     * One synchronous tick, for tests: runs a tick and publishes it exactly like the loop does, but on
     * the calling thread, so a test controls the interleaving. Only while paused: with the loop running,
     * its ticks interleave like any other tick.
     */
    internal fun tickOnce(): Unit = lock.withLock {
        model.runTimeStep()
        tickCounter.value++
    }

    fun state(): LiveState = lock.withLock {
        LiveState(
            running = loop != null,
            timeStamp = model.currentTime,
            timeStep = model.timeStep,
            realTimePerSimulatedDay = realTimePerSimulatedDay,
        )
    }

    private suspend fun runLoop() {
        var nextTick = TimeSource.Monotonic.markNow()
        while (currentCoroutineContext().isActive) {
            // No catch-up: when a tick is late (a slow tick, or a rapid run holding the lock), the schedule
            // continues from now instead of firing the missed ticks in a burst.
            if (nextTick.hasPassedNow()) {
                nextTick = TimeSource.Monotonic.markNow()
            } else {
                // elapsedNow() of a mark in the future is negative
                val untilNextTick = -nextTick.elapsedNow()
                delay(untilNextTick)
            }
            val interval = lock.withLock {
                try {
                    model.runTimeStep()
                } catch (e: Throwable) {
                    // Throwable rather than Exception: an Error must pause the simulation too, or it would stay
                    // "running" without a loop. A tick never suspends, so this cannot swallow a cancellation.
                    System.err.println("[LiveSimulation] tick failed, pausing the live simulation")
                    e.printStackTrace()
                    loop = null
                    return
                }
                tickCounter.value++
                realTimePerSimulatedDay * (model.timeStep / 1.days)
            }
            nextTick += interval
        }
    }
}
