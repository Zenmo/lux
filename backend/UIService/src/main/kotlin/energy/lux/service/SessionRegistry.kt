package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.loader.Loader
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalog
import energy.lux.uplux.UserScenarioRepository
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Supplier

class SessionRegistry
@JvmOverloads
constructor(
    private val datasets: Map<String, DatasetSpec> = emptyMap(),
    /**
     * Sessions used to initialize the service.
     *
     * Intended for tests, allowing callers to provide preconstructed
     * sessions without creating the corresponding [DatasetSpec] dependencies.
     */
    initialSessions: Map<String, SimulationSession> = emptyMap(),
) {
    private val sessions = ConcurrentHashMap<String, SimulationSession>(initialSessions)

    fun getSession(dataset: String): SimulationSession =
        sessions.computeIfAbsent(dataset, ::loadSession)

    fun warm(dataset: String) {
        getSession(dataset)
    }

    fun listDatasets(): List<DatasetRef> = datasets.map { (id, spec) ->
        DatasetRef(id, spec.label)
    }

    fun createEnergyModel(dataset: String): EnergyModel {
        return datasets[dataset]!!.loader.get().loadAndBuild()
    }

    fun getDatasetSpec(datasetName: String): DatasetSpec {
        return datasets[datasetName] ?: throw Exception("Unknown dataset $datasetName")
    }

    private fun loadSession(dataset: String): SimulationSession {
        val spec = getDatasetSpec(dataset)
        System.out.println("[SessionService] loading dataset '$dataset' ...")
        val t0 = System.currentTimeMillis()
        val em: EnergyModel = spec.loader.get().loadAndBuild()
        val catalog = InputCatalog.forProject(em, spec.config, spec.userScenarioRepository)
        em.f_runRapidSimulation()
        System.out.printf(
            "[SessionService] dataset '%s' ready in %d ms (%d active GCs)%n",
            dataset,
            System.currentTimeMillis() - t0,
            em.c_gridConnections.size,
        )
        return SimulationSession(
            em,
            catalog,
            dataset,
            spec.config.residential(),
            spec.label,
        )
    }

    data class DatasetRef(val id: String, val label: String)

    /**
     * One dataset the service can serve. [userScenarioRepository] is the UPLUX handle the session's scenario
     * list is built from — null when there is no user to read scenarios for, which is a normal state, not an
     * error (see `UserSavedScenarioUtil`). Build it with `UserSavedScenarioUtil.f_getUserScenarioRepository`.
     */
    data class DatasetSpec(
        val config: ProjectSettings,
        val label: String,
        val userScenarioRepository: UserScenarioRepository?,
        val loader: Supplier<Loader>,
    )
}
