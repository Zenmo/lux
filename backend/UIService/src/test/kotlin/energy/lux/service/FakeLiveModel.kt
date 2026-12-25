package energy.lux.service

import com.anylogic.engine.analysis.DataSet
import energy.lux.engine.EnergyModel
import energy.lux.engine.dataclasses.TimeParameters
import energy.lux.engine.dataclasses.TimeVariables
import energy.lux.engine.optionlists.OL_EnergyCarriers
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
    val liveModel: LiveModel = FakeLiveModel(),
    energyModel: EnergyModel = EnergyModel(),
) : SimulationSession(
    energyModel,
    InputCatalogFactory.builder().project(ProjectSettings.builder().build()).build().createInputCatalog(energyModel),
    "businesspark",
    "test",
) {
    override fun createLiveModel(): LiveModel = liveModel
}

/**
 * A bare model with time parameters, so [LiveDataReader] can convert its live data. Its datasets
 * start empty; [AppendingLiveModel] fills them.
 */
fun preparedLiveModel(): EnergyModel {
    val energyModel = EnergyModel()
    energyModel.timeParameters = TimeParameters(0.25, 2023, 0.0, 8760.0, 18, 49)
    // A live model reads its own time from timeVariables; a bare EnergyModel has none.
    energyModel.timeVariables = TimeVariables(0, energyModel.timeParameters)
    val liveData = energyModel.liveData
    liveData.liveDemandDataSetMap_kW.put(OL_EnergyCarriers.ELECTRICITY, DataSet(672))
    liveData.liveSupplyDataSetMap_kW.put(OL_EnergyCarriers.ELECTRICITY, DataSet(672))
    return energyModel
}

/**
 * A [LiveModel] that appends one point per tick to the model's own live data: demand starts at 10 kW
 * and rises 1 kW per tick, supply is half of demand, and delivery is the difference.
 */
class AppendingLiveModel(val energyModel: EnergyModel) : LiveModel {
    private var demand = 10.0

    override val timeStep: Duration = 0.25.hours

    override val currentTime: Instant
        get() = Instant.parse("2022-12-31T23:00:00Z")

    override fun runTimeStep() {
        val liveData = energyModel.liveData
        val x = ((liveData.totalDemand_kW.size().takeIf { it > 0 }
            ?.let { liveData.totalDemand_kW.getX(it - 1) })
            ?: -0.25) + 0.25
        liveData.liveDemandDataSetMap_kW.get(OL_EnergyCarriers.ELECTRICITY).add(x, demand)
        liveData.liveSupplyDataSetMap_kW.get(OL_EnergyCarriers.ELECTRICITY).add(x, demand / 2)
        liveData.totalDemand_kW.add(x, demand)
        liveData.liveElectricityBalance_kW.add(x, demand / 2)
        demand += 1.0
    }
}
