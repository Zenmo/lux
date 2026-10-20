package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalogFactory
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * A [LiveModel] that only counts, so the live loop can be tested without loading a dataset.
 */
class FakeLiveModel(
    override val timeStep: Duration = 1.hours,
    private val startTime: Instant = Instant.parse("2022-12-31T23:00:00Z"),
) : LiveModel {
    val stepsTaken = AtomicInteger()

    /** Set by tests while they hold the lock, to prove that no tick runs at the same time. */
    val insideExclusiveBlock = AtomicBoolean(false)

    @Volatile
    var overlapDetected = false

    @Volatile
    var failNextStep = false

    private val stepsElapsed = AtomicInteger()

    override fun runTimeStep() {
        if (insideExclusiveBlock.get()) {
            overlapDetected = true
        }
        if (failNextStep) {
            failNextStep = false
            throw IllegalStateException("broken tick")
        }
        stepsTaken.incrementAndGet()
        stepsElapsed.incrementAndGet()
    }

    override val currentTime: Instant
        get() = startTime + timeStep * stepsElapsed.get()
}

/** A session on a bare model whose live simulation drives [liveModel]. */
class FakeLiveSession(
    val liveModel: FakeLiveModel = FakeLiveModel(),
    energyModel: EnergyModel = EnergyModel(),
) : SimulationSession(
    energyModel,
    InputCatalogFactory.builder().project(ProjectSettings.builder().build()).build().createInputCatalog(energyModel),
    "businesspark",
    "test",
) {
    override fun createLiveModel(): LiveModel = liveModel
}
