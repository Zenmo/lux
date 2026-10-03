package energy.lux.service

import com.anylogic.engine.analysis.DataSet
import energy.lux.engine.EnergyModel
import energy.lux.engine.GridNode
import energy.lux.engine.dataclasses.J_AssetsMetaData
import energy.lux.engine.dataclasses.J_LiveData
import energy.lux.engine.dataclasses.J_RapidRunData
import energy.lux.engine.datastructures.ZeroAccumulator
import energy.lux.engine.energyassets.J_EA
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_EnergyCarriers
import java.util.EnumSet
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class LiveSimulationTest {

    private val scheduler = ManualScheduler()
    private lateinit var session: SimulationSession

    @BeforeEach
    fun setUp() {
        session = tickingSession(liveScheduler = scheduler)
    }

    @Test
    fun freshSessionIsPausedAtDefaultPaceOnJanuaryFirst() {
        val state = session.liveSimulation.state()

        assertFalse(state.running)
        assertEquals(LiveSimulation.DEFAULT_SPEED_SECONDS_PER_DAY, state.speedSecondsPerDay)
        assertEquals(Instant.parse("2025-12-31T23:00:00Z"), state.timeStamp)
        assertEquals(15.minutes, state.timeStep)
        assertEquals(0, state.loop)
    }

    @Test
    fun startSchedulesTicksAndEachTickAdvancesTheModelOneTimeStep() {
        val started = session.liveSimulation.start()

        assertTrue(started.running)
        assertEquals(listOf(52_083_333L), scheduler.delaysNanos)

        scheduler.runScheduled()
        assertEquals(1, session.em.v_timeStepsElapsed)
        assertEquals(1, session.em.v_liveData.data_liveElectricityBalance_kW.size())
        // The schedule re-arms itself after every tick.
        assertEquals(2, scheduler.delaysNanos.size)

        scheduler.runScheduled()
        assertEquals(2, session.em.v_timeStepsElapsed)
        assertEquals(Instant.parse("2025-12-31T23:15:00Z"), session.liveSimulation.state().timeStamp)
    }

    @Test
    fun pauseCancelsTheScheduleAndTheNextScheduledTickDoesNothing() {
        session.liveSimulation.start()
        scheduler.runScheduled()

        val paused = session.liveSimulation.pause()

        assertFalse(paused.running)
        assertEquals(1, scheduler.cancellationCount)
        scheduler.runScheduled()
        assertEquals(1, session.em.v_timeStepsElapsed)
    }

    @Test
    fun speedRearmsARunningScheduleAndRejectsNonsense() {
        session.liveSimulation.start()
        val startedDelays = scheduler.delaysNanos.toList()

        val state = session.liveSimulation.setSpeed(1.0)
        assertEquals(1.0, state.speedSecondsPerDay)
        assertEquals(startedDelays + 10_416_667L, scheduler.delaysNanos)
        assertEquals(1, scheduler.cancellationCount)

        for (invalid in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertThrows(IllegalArgumentException::class.java) { session.liveSimulation.setSpeed(invalid) }
        }
        // A rejected value is not remembered.
        assertEquals(1.0, session.liveSimulation.state().speedSecondsPerDay)
    }

    @Test
    fun speedAppliesFromTheNextTickWhenPaused() {
        session.liveSimulation.setSpeed(1.0)
        session.liveSimulation.start()

        assertEquals(listOf(10_416_667L), scheduler.delaysNanos)
    }

    @Test
    fun whilePausedBlocksATickUntilTheBlockReturnsAndKeepsTheSimulationRunning() {
        session.liveSimulation.start()
        val insideBlock = CountDownLatch(1)
        val releaseBlock = CountDownLatch(1)
        val blockHolder = thread {
            session.liveSimulation.whilePaused {
                insideBlock.countDown()
                releaseBlock.await()
            }
        }
        assertTrue(insideBlock.await(5, TimeUnit.SECONDS))

        val tickDone = CountDownLatch(1)
        val ticker = thread {
            scheduler.runScheduled()
            tickDone.countDown()
        }
        // The tick holds the same lock, so it cannot have run while the block is open.
        assertFalse(tickDone.await(200, TimeUnit.MILLISECONDS))

        releaseBlock.countDown()
        blockHolder.join(5_000)
        assertTrue(tickDone.await(5, TimeUnit.SECONDS))
        assertEquals(1, session.em.v_timeStepsElapsed)
        assertTrue(session.liveSimulation.state().running)
    }

    @Test
    fun restartRewindsToJanuaryFirstResetsAssetsAndKeepsTheRunningState() {
        val gridConnection = gridConnectionWithLiveData()
        val recordingAsset = RecordingAsset()
        gridConnection.c_energyAssets.add(recordingAsset)
        val rapidRunData = J_RapidRunData(session.em.p_timeParameters, false)
        val rapidAccumulator = ZeroAccumulator(true, 0.25, 8760.0)
        rapidAccumulator.addStep(5.0)
        val rapidIntegralBefore = rapidAccumulator.integralPos_kWh
        rapidRunData.am_totalBalanceAccumulators_kW.put(OL_EnergyCarriers.ELECTRICITY, rapidAccumulator)
        gridConnection.v_rapidRunData = rapidRunData
        session.em.c_gridConnections.add(gridConnection)

        val gridNode = gridNodeWithLiveData()
        gridNode.data_liveLoad_kW.add(0.0, 1.0)
        session.em.pop_gridNodes.add(gridNode)

        session.liveSimulation.start()
        scheduler.runScheduled()
        scheduler.runScheduled()
        assertEquals(2, gridConnection.v_liveData.data_liveElectricityBalance_kW.size())

        val restarted = session.liveSimulation.restart()

        assertTrue(restarted.running)
        assertEquals(0, session.em.v_timeStepsElapsed)
        assertEquals(0.0, session.em.p_timeVariables.t_h, 1e-9)
        assertEquals(1, session.em.v_liveSimLoopCount)
        // Every live buffer is empty again, on the model, the connection and the node.
        assertEquals(0, session.em.v_liveData.data_liveElectricityBalance_kW.size())
        assertEquals(0, gridConnection.v_liveData.data_liveElectricityBalance_kW.size())
        assertEquals(0, gridNode.data_liveLoad_kW.size())
        assertEquals(1, recordingAsset.resetCount)
        // The rapid-run data the results column reads is not what a live restart resets.
        assertTrue(rapidIntegralBefore > 0)
        assertEquals(
            rapidIntegralBefore,
            gridConnection.v_rapidRunData.am_totalBalanceAccumulators_kW
                .get(OL_EnergyCarriers.ELECTRICITY).integralPos_kWh,
            1e-9,
        )
    }

    @Test
    fun theLoopCounterAndTheStepIndexMoveForwardAfterARestart() {
        session.liveSimulation.start()
        scheduler.runScheduled()
        scheduler.runScheduled()
        val beforeRestart = session.liveSimulation.ticks.replayCache.last()

        session.liveSimulation.restart()
        scheduler.runScheduled()
        val afterRestart = session.liveSimulation.ticks.replayCache.last()

        assertEquals(LiveSimulation.LivePosition(loop = 0, step = 1), beforeRestart)
        assertEquals(LiveSimulation.LivePosition(loop = 1, step = 0), afterRestart)
        assertTrue(afterRestart > beforeRestart)
    }

    private fun gridConnectionWithLiveData(): GridConnection {
        val gridConnection = GridConnection()
        val liveData = J_LiveData()
        liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
        liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
        liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
        liveData.assetsMetaData = J_AssetsMetaData()
        liveData.dsm_liveDemand_kW.createEmptyDataSets(liveData.activeConsumptionEnergyCarriers, 672)
        liveData.dsm_liveSupply_kW.createEmptyDataSets(liveData.activeProductionEnergyCarriers, 672)
        liveData.dsm_liveAssetFlows_kW.createEmptyDataSets(liveData.assetsMetaData.activeAssetFlows, 672)
        gridConnection.v_liveData = liveData
        return gridConnection
    }

    private fun gridNodeWithLiveData(): GridNode {
        val gridNode = GridNode()
        gridNode.data_liveLoad_kW = DataSet(200)
        gridNode.data_liveCapacityDemand_kW = DataSet(200)
        gridNode.data_liveCapacitySupply_kW = DataSet(200)
        return gridNode
    }

    private class RecordingAsset : J_EA() {
        var resetCount = 0

        override fun storeStatesAndReset() {
            resetCount++
        }
    }
}
