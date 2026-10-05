package energy.lux.service

import energy.lux.dto.ResultsData
import energy.lux.engine.EnergyModel
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalog
import energy.lux.uiservices.inputs.InputCatalogFactory

fun testSession(
    energyModel: EnergyModel,
    dataset: String = "businesspark",
    label: String = "test",
): SimulationSession {
    val settings = ProjectSettings.builder().build()
    val catalog = InputCatalogFactory.builder().project(settings).build().createInputCatalog(energyModel)
    return SimulationSession(energyModel, catalog, dataset, label)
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
