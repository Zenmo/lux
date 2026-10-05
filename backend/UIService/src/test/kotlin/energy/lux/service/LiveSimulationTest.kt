package energy.lux.service

import energy.lux.engine.EnergyModel
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

/**
 * The live clock itself (plan 04, slice 1): start/pause/restart, the pace, the exclusion, and
 * the state every `/live` route answers with — on [liveTickingModel]s, where ticks run the
 * real timestep path against empty populations.
 *
 * The loop thread is exercised through its observable effect (the elapsed-step counter) with
 * generous margins, never through sleeps sized to the tick delay. The engine-side behaviour
 * of a tick and of the reset is pinned by
 * `energy.lux.engine.LiveSimulationResetTest`, not here.
 */
class LiveSimulationTest {

    // ------------------------------------------------------------------ state

    @Test
    fun anUnloadedSessionAnswersAnHonestState() {
        val session = testSession(EnergyModel())

        val state = session.live.getState()

        assertFalse(state.running)
        assertNull(state.timestamp, "no time parameters, so no current time either")
        assertNull(state.timeStep)
        assertEquals(0, state.loopCount)
        assertEquals(0, state.subscriberCount)
        assertNull(state.error)
    }

    @Test
    fun theStateSpeaksInstantAndDuration() {
        val em = liveTickingModel()
        val session = testSession(em)

        em.f_runTimestep()

        // Jan 1st 00:00 Europe/Amsterdam of the start year — the zone the engine's year starts
        // in — as an instant, and the 15-minute step as a duration. The hour offsets the engine
        // counts in never leave this layer.
        val state = session.live.getState()
        assertEquals(Instant.parse("2025-12-31T23:00:00Z"), state.timestamp)
        assertEquals(Duration.parseIsoString("PT15M"), state.timeStep)
    }

    // ------------------------------------------------------------------ start, pause, restart

    @Test
    fun startTicksAndPauseFreezes() {
        val em = liveTickingModel()
        val session = testSession(em)

        session.live.setSecondsPerSimulatedDay(TINY_SECONDS_PER_SIMULATED_DAY)
        val started = session.live.start()
        assertTrue(started.running)

        awaitTicks(em, atLeast = 3)

        val paused = session.live.pause()
        assertFalse(paused.running)
        val atPause = em.v_timeStepsElapsed
        Thread.sleep(200)
        assertEquals(atPause, em.v_timeStepsElapsed, "a paused clock does not tick")
    }

    @Test
    fun restartResetsToTheRunStartAndKeepsRunning() {
        val em = liveTickingModel()
        val session = testSession(em)

        session.live.setSecondsPerSimulatedDay(TINY_SECONDS_PER_SIMULATED_DAY)
        session.live.start()
        awaitTicks(em, atLeast = 2)
        session.live.pause()
        assertTrue(em.v_timeStepsElapsed > 0, "the clock was demonstrably ticking before the reset")

        // A pace no test can observe a tick of, so the reset itself is asserted without racing
        // the resumed loop; the pace is not what is on trial here.
        session.live.setSecondsPerSimulatedDay(SLOW_SECONDS_PER_SIMULATED_DAY)

        val restarted = session.live.restart()

        assertTrue(restarted.running)
        assertEquals(0, em.v_timeStepsElapsed, "the live clock is back at Jan 1st 00:00")
        assertEquals(0.0, em.p_timeVariables.t_h, 1e-9)
        assertEquals(0, em.v_liveData.data_totalDemand_kW.size(), "the live window is cleared")
        assertEquals(1, restarted.loopCount, "a restart counts as a reset")

        // The clock kept running through the reset: ticks resume from the run start.
        session.live.setSecondsPerSimulatedDay(TINY_SECONDS_PER_SIMULATED_DAY)
        awaitTicks(em, atLeast = 1, because = "the clock keeps running after the reset")
    }

    @Test
    fun restartWhileRunningResetsWithoutStopping() {
        val em = liveTickingModel()
        val session = testSession(em)

        session.live.setSecondsPerSimulatedDay(TINY_SECONDS_PER_SIMULATED_DAY)
        session.live.start()
        awaitTicks(em, atLeast = 1)
        session.live.setSecondsPerSimulatedDay(SLOW_SECONDS_PER_SIMULATED_DAY)

        assertTrue(session.live.restart().running)
        assertEquals(0, em.v_timeStepsElapsed)

        session.live.setSecondsPerSimulatedDay(TINY_SECONDS_PER_SIMULATED_DAY)
        awaitTicks(em, atLeast = 1, because = "the clock kept running through the reset")
    }

    @Test
    fun anUnloadedSessionRefusesToStartOrRestart() {
        val session = testSession(EnergyModel())

        val startError = assertThrows(IllegalArgumentException::class.java) { session.live.start() }
        assertTrue(startError.message.orEmpty().contains("not loaded"), startError.message)
        val restartError = assertThrows(IllegalArgumentException::class.java) { session.live.restart() }
        assertTrue(restartError.message.orEmpty().contains("not loaded"), restartError.message)
    }

    // ------------------------------------------------------------------ speed

    @Test
    fun thePaceMustBePositiveAndFinite() {
        val session = testSession(liveTickingModel())

        for (bad in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { session.live.setSecondsPerSimulatedDay(bad) }
        }
        assertEquals(60.0, session.live.setSecondsPerSimulatedDay(60.0).secondsPerSimulatedDay)
    }

    // ------------------------------------------------------------------ the exclusion

    /**
     * The whole point of [LiveSimulation.whilePaused]: a block holds the loop — however long
     * it runs — while the clock ticks on either side of it. Every model-touching session
     * method runs inside one, so a tick can never land inside a model operation; the block
     * also calls one for real, so the mechanical wrapping is pinned too, along with the
     * nesting it must tolerate (a session method calling another, the way
     * `updateValues` calls `getResults`).
     */
    @Test
    fun whilePausedHoldsTheLoop() {
        val em = liveTickingModel()
        val session = testSession(em)

        session.live.setSecondsPerSimulatedDay(TINY_SECONDS_PER_SIMULATED_DAY)
        session.live.start()
        awaitTicks(em, atLeast = 1)

        val insideBlock = session.live.whilePaused {
            val atEntry = em.v_timeStepsElapsed
            session.getGeo()
            Thread.sleep(400)
            atEntry to em.v_timeStepsElapsed
        }
        assertEquals(insideBlock.first, insideBlock.second, "no tick landed inside the block")
        assertTrue(insideBlock.first > 0, "the loop was demonstrably ticking before the block")

        awaitTicks(em, atLeast = insideBlock.first + 1, because = "the loop resumed after the block")
    }

    // ------------------------------------------------------------------ helpers

    /** Wait at most 5 s for the elapsed-step counter to reach [atLeast] (plus [after], if given). */
    private fun awaitTicks(
        em: EnergyModel,
        atLeast: Int,
        after: Int = 0,
        because: String = "the clock ticks",
    ) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (em.v_timeStepsElapsed < atLeast + after) {
            assertTrue(System.nanoTime() < deadline, because)
            Thread.sleep(5)
        }
    }

    private companion object {
        /** Fast enough that several ticks land within a test's timeouts (~1 ms per tick). */
        const val TINY_SECONDS_PER_SIMULATED_DAY = 0.0001

        /** Slow enough that no tick can land inside a test (~331 years per simulated day). */
        const val SLOW_SECONDS_PER_SIMULATED_DAY = 1.0e12
    }
}
