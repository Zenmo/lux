package energy.lux.service

import com.anylogic.engine.analysis.DataSet
import energy.lux.engine.EnergyModel
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.dataclasses.J_TimeVariables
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
    energyModel.p_timeParameters = J_TimeParameters(0.25, 2023, 0.0, 8760.0, 18, 49)
    // A live model reads its own time from p_timeVariables; a bare EnergyModel has none.
    energyModel.p_timeVariables = J_TimeVariables(0, energyModel.p_timeParameters)
    val liveData = energyModel.v_liveData
    liveData.dsm_liveDemand_kW.put(OL_EnergyCarriers.ELECTRICITY, DataSet(672))
    liveData.dsm_liveSupply_kW.put(OL_EnergyCarriers.ELECTRICITY, DataSet(672))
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
        val liveData = energyModel.v_liveData
        val x = ((liveData.data_totalDemand_kW.size().takeIf { it > 0 }
            ?.let { liveData.data_totalDemand_kW.getX(it - 1) })
            ?: -0.25) + 0.25
        liveData.dsm_liveDemand_kW.get(OL_EnergyCarriers.ELECTRICITY).add(x, demand)
        liveData.dsm_liveSupply_kW.get(OL_EnergyCarriers.ELECTRICITY).add(x, demand / 2)
        liveData.data_totalDemand_kW.add(x, demand)
        liveData.data_liveElectricityBalance_kW.add(x, demand / 2)
        demand += 1.0
    }
}
