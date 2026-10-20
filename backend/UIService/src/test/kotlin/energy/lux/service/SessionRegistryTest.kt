package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.engine.gridconnections.GCUtility
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalogFactory
import java.lang.ref.WeakReference
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Closing the session of a model lets go of that model, so the memory it holds can be used again. The interface
 * closes the session of the model it leaves when it switches to another one.
 *
 * The models are small ones made by hand. One of their assets holds a large block of memory, so whether a model is
 * still in memory shows in the memory in use.
 */
class SessionRegistryTest {

    @Test
    fun closingASessionFreesItsModel() {
        val (registry, model) = registryWith { energyModel -> testSession(energyModel) }

        assertFreedByClosing(registry, model)
    }

    // A running live simulation reads the model on every tick, so it holds on to the model until it is stopped.
    @Test
    fun closingASessionStopsItsLiveSimulation() {
        val (registry, model) = registryWith { energyModel ->
            ModelReadingLiveSession(energyModel).also { session ->
                session.liveSimulation.speed = LiveSimulationSpeed(Duration.ZERO)
                session.liveSimulation.start()
                awaitUntil { session.ticksRead > 0 }
            }
        }

        assertFreedByClosing(registry, model)
    }

    // Loading takes minutes. Before, it held up every other model too, so closing the model the interface left
    // waited until the next one had loaded.
    @Test
    fun aModelThatLoadsHoldsUpNoOtherModel() {
        val loading = CountDownLatch(1)
        val finishLoading = CountDownLatch(1)
        val settings = ProjectSettings.builder().project_name("woonwijk").build()
        val open = testSession(EnergyModel())
        val registry = SessionRegistry(
            datasets = listOf(
                SessionRegistry.DatasetSpec(
                    settings,
                    {
                        loading.countDown()
                        finishLoading.await()
                        error("not loaded in this test")
                    },
                    InputCatalogFactory.builder().project(settings).build(),
                ),
            ),
            initialSessions = mapOf("businesspark" to open),
        )
        val load = thread { runCatching { registry.getSession("woonwijk") } }
        loading.await()

        var answered: SimulationSession? = null
        val other = thread {
            answered = registry.getSession("businesspark")
            registry.closeSession("businesspark")
        }
        other.join(5_000)
        val heldUp = other.isAlive
        finishLoading.countDown()
        load.join()
        other.join()

        assertFalse(heldUp, "the open model waited for another one to load")
        assertSame(open, answered)
    }

    @Test
    fun closingAModelThatIsNotOpenLoadsNothing() {
        val settings = ProjectSettings.builder().project_name("woonwijk").build()
        val registry = SessionRegistry(
            datasets = listOf(
                SessionRegistry.DatasetSpec(
                    settings,
                    { error("closing must not load a model") },
                    InputCatalogFactory.builder().project(settings).build(),
                ),
            ),
        )

        registry.closeSession("woonwijk")
    }

    private fun assertFreedByClosing(registry: SessionRegistry, model: WeakReference<EnergyModel>) {
        val heapWithModel = heapInUseAfterCollection()

        registry.closeSession("businesspark")

        val heapAfterClose = heapInUseAfterCollection()
        assertNull(model.get(), "the model of the closed session is still in memory")
        assertTrue(
            heapAfterClose < heapWithModel - BALLAST_BYTES / 2,
            "the memory in use went from $heapWithModel to $heapAfterClose bytes",
        )
    }

    /** Made in a function of its own, so no variable of the test keeps the model alive. */
    private fun registryWith(
        openSession: (EnergyModel) -> SimulationSession,
    ): Pair<SessionRegistry, WeakReference<EnergyModel>> {
        val model = EnergyModel()
        val connection = GCUtility()
        model.c_gridConnections.add(connection)
        val registry = SessionRegistry(initialSessions = mapOf("businesspark" to openSession(model)))
        // Added after the session stored its start situation, so the ballast is not saved along with it.
        connection.c_energyAssets.add(BallastAsset())
        return registry to WeakReference(model)
    }

    private fun awaitUntil(condition: () -> Boolean) {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (!condition()) {
            check(!deadline.hasPassedNow()) { "condition not met within 5 s" }
            Thread.sleep(5)
        }
    }
}

/** A session whose live simulation reads the model on every tick, as the real one does, but runs nothing. */
private class ModelReadingLiveSession(energyModel: EnergyModel) : SimulationSession(
    energyModel,
    InputCatalogFactory.builder().project(ProjectSettings.builder().build()).build().createInputCatalog(energyModel),
    "businesspark",
    "test",
) {
    @Volatile
    var ticksRead = 0

    override fun createLiveModel(): LiveModel = object : LiveModel {
        override fun runTimeStep() {
            ticksRead += em.c_gridConnections.size
        }

        override val timeStep: Duration = 1.hours

        override val currentTime: Instant = Instant.parse("2022-12-31T23:00:00Z")
    }
}
