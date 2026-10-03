package energy.lux.service

import energy.lux.dto.ResultsData
import energy.lux.engine.EnergyModel
import energy.lux.engine.J_ProfilePointer
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.dataclasses.J_TimeVariables
import energy.lux.engine.optionlists.OL_ProfileUnits
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalog
import energy.lux.uiservices.inputs.InputCatalogFactory
import java.util.concurrent.Delayed
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

fun testSession(
    energyModel: EnergyModel,
    dataset: String = "businesspark",
    label: String = "test",
    liveScheduler: ScheduledExecutorService = newLiveScheduler(dataset),
): SimulationSession {
    val settings = ProjectSettings.builder().build()
    val catalog = InputCatalogFactory.builder().project(settings).build().createInputCatalog(energyModel)
    return SimulationSession(energyModel, catalog, dataset, label, liveScheduler)
}

/**
 * A session whose model can actually tick.
 *
 * A bare [EnergyModel] has neither time parameters nor live datasets, and its one tick reads a
 * day-ahead price profile, so all three are wired here. Nothing is loaded: live-loop tests assert
 * ticking, timestamps and reset behaviour, not physics.
 */
fun tickingSession(
    dataset: String = "businesspark",
    liveScheduler: ScheduledExecutorService = newLiveScheduler(dataset),
): SimulationSession {
    val energyModel = EnergyModel()
    val timeParameters = J_TimeParameters(0.25, 2026, 0.0, 8760.0, 18, 49)
    energyModel.p_timeParameters = timeParameters
    energyModel.p_timeVariables = J_TimeVariables(0, timeParameters)
    energyModel.pp_dayAheadElectricityPricing_eurpMWh = J_ProfilePointer(
        "live-test-price",
        DoubleArray(35_040),
        0.25,
        0.0,
        OL_ProfileUnits.PRICE_EURPMWH,
    )
    val liveData = energyModel.v_liveData
    liveData.dsm_liveDemand_kW.createEmptyDataSets(liveData.activeConsumptionEnergyCarriers, 672)
    liveData.dsm_liveSupply_kW.createEmptyDataSets(liveData.activeProductionEnergyCarriers, 672)
    liveData.dsm_liveAssetFlows_kW.createEmptyDataSets(liveData.assetsMetaData.activeAssetFlows, 672)
    return testSession(energyModel, dataset, liveScheduler = liveScheduler)
}

fun testSessionService(
    energyModel: EnergyModel,
    dataset: String = "businesspark",
    session: SimulationSession = testSession(energyModel, dataset),
): SessionRegistry = SessionRegistry(initialSessions = mapOf(dataset to session))

/**
 * A session that answers the results-column read from fixtures, one per scope.
 *
 * `SimulationSession.getResultsData()` goes through `RapidRunSerializer`, which needs a model that has
 * actually run — a bare [EnergyModel] has no `p_timeParameters` and no rapid-run data. Loading a real dataset
 * to exercise route wiring and serialization would cost minutes per test and prove nothing extra, so the
 * fixtures are injected here the same way [energy.lux.service.ExtensibilityTest] injects a result. The
 * mapping from a real payload has its own test ([ResultsDataMapperTest]).
 *
 * [byScope] is keyed the way the query is: `"model"`, `"gc:<id>"`, `"coop:<id>,<id>"`, `"node:<id>"`. An
 * unkeyed scope throws the same [IllegalArgumentException] the real session throws for an unknown
 * connection, so the endpoint's 404 path is exercised too.
 */
class FixtureSession(
    private val results: ResultsData,
    private val byScope: Map<String, ResultsData> = emptyMap(),
    energyModel: EnergyModel = EnergyModel(),
) : SimulationSession(
    energyModel,
    InputCatalogFactory.builder().project(ProjectSettings.builder().build()).build().createInputCatalog(energyModel),
    "businesspark",
    "test",
) {
    override fun getResultsData(request: ResultsScopeRequest): ResultsData = when (request) {
        is ResultsScopeRequest.Model -> results
        is ResultsScopeRequest.Connection -> byScope["gc:${request.id}"]
            ?: throw IllegalArgumentException("unknown gridConnection: ${request.id}")
        is ResultsScopeRequest.Coop -> byScope["coop:${request.memberIds.joinToString(",")}"]
            ?: throw IllegalArgumentException("unknown gridConnection in ${request.memberIds}")
        is ResultsScopeRequest.NamedCoop -> byScope["coop:${request.coopId}"]
            ?: throw IllegalArgumentException("unknown coop: ${request.coopId}")
        is ResultsScopeRequest.Node -> byScope["node:${request.id}"]
            ?: throw IllegalArgumentException("unknown gridNode: ${request.id}")
    }
}

/**
 * Captures scheduled ticks instead of running them, so a test decides when wall-clock time passes.
 */
class ManualScheduler : ScheduledExecutorService by Executors.newSingleThreadScheduledExecutor() {
    private var callback: (() -> Unit)? = null
    val delaysNanos = mutableListOf<Long>()
    var cancellationCount = 0
        private set

    override fun schedule(command: Runnable, delay: Long, unit: TimeUnit): ScheduledFuture<*> {
        delaysNanos += unit.toNanos(delay)
        callback = command::run
        return RecordingFuture { cancellationCount++ }
    }

    fun runScheduled() {
        callback?.invoke()
    }
}

private class RecordingFuture(private val onCancel: () -> Unit) : ScheduledFuture<Any?> {
    override fun cancel(mayInterruptIfRunning: Boolean): Boolean {
        onCancel()
        return true
    }

    override fun isCancelled(): Boolean = false

    override fun isDone(): Boolean = false

    override fun get(): Any? = null

    override fun get(timeout: Long, unit: TimeUnit): Any? = null

    override fun getDelay(unit: TimeUnit): Long = 0

    override fun compareTo(other: Delayed): Int = 0
}
