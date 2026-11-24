package energy.lux.service

import energy.lux.dto.LiveState
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/**
 * Runs the model of one [SimulationSession] at a steady pace, one time step per tick, so a user can watch it.
 *
 * This is the live simulation, as opposed to the rapid run which simulates a whole year at once. The two
 * take turns on the same model: the rapid run saves the live position and the states of the assets, and
 * puts them back when it is done. They must never run simultaneously, and
 * nor may anything else read or change the model during a tick. That is what [lock] is for.
 *
 * A new live simulation is paused. A closed one stays paused for good.
 *
 * @param lock the session lock, owned by the [SimulationSession].
 */
class LiveSimulation(
    private val model: LiveModel,
    private val lock: ReentrantLock,
) : AutoCloseable {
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

    /** The speed that was set, or null while the simulation still runs at the default of its model. */
    @Volatile
    private var chosenSpeed: LiveSimulationSpeed? = null

    /**
     * How fast the simulation runs; see [LiveSimulationSpeed]. Until it is set, that is the default for the
     * model's time step. It is read from the model on demand and not when this is made, because the model need
     * not be loaded yet then.
     */
    var speed: LiveSimulationSpeed
        get() = chosenSpeed ?: LiveSimulationSpeed.defaultFor(model.timeStep)
        set(value) {
            chosenSpeed = value
        }

    fun start(): Unit = lock.withLock {
        // After close the scope is cancelled, and a closed simulation stays paused.
        if (loop == null && scope.isActive) {
            loop = scope.launch { runLoop() }
        }
    }

    /**
     * Stop ticking. When this returns, no tick is running and none will run until the next [start].
     *
     * Do not call this while holding [lock]: it waits for the tick in progress, which waits for the lock.
     */
    fun pause() {
        check(!lock.isHeldByCurrentThread) {
            "pause() must not be called while holding the lock"
        }

        // Cancel inside the lock so a loop waiting at lock.withLock sees !isActive,
        // but join outside the lock so that loop can acquire the lock and exit.
        val stopping = lock.withLock {
            val current = loop
            current?.cancel()
            loop = null
            current
        } ?: return

        runBlocking {
            stopping.join()
        }
    }

    /**
     * Stop for good. A running loop holds on to the model, so a session that is let go of must close its live
     * simulation, or the model stays in memory and keeps ticking.
     *
     * Like [pause], do not call this while holding [lock].
     */
    override fun close() {
        // Inside the lock, so a start that comes in at the same time cannot begin a new loop after this.
        lock.withLock { scope.cancel() }
        pause()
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
            simulationTimePerSecond = speed.simulationTimePerSecond,
        )
    }

    private suspend fun CoroutineScope.runLoop() {
        var nextTick = TimeSource.Monotonic.markNow()
        while (true) {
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
                if (!this.isActive) {
                    // loop has been paused
                    return
                }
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
                speed.realTimePerTick(model.timeStep)
            }
            nextTick += interval
        }
    }
}
