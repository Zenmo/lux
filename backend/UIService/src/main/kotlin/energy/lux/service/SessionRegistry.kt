package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.loader.Loader
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalogFactory
import java.util.concurrent.ConcurrentHashMap
import java.util.function.Supplier

class SessionRegistry
@JvmOverloads
constructor(
    datasets: List<DatasetSpec> = emptyList(),
    /**
     * Sessions used to initialize the service.
     *
     * Intended for tests, allowing callers to provide preconstructed
     * sessions without creating the corresponding [DatasetSpec] dependencies.
     */
    initialSessions: Map<String, SimulationSession> = emptyMap(),
) {
    private val datasetsById = LinkedHashMap<String, DatasetSpec>().also { byId ->
        for (spec in datasets) {
            val id = spec.config.project_name()
            require(byId.putIfAbsent(id, spec) == null) { "Duplicate dataset $id" }
        }
    }

    private val sessions = ConcurrentHashMap<String, SimulationSession>(initialSessions)

    fun getSession(dataset: String): SimulationSession =
        sessions.computeIfAbsent(dataset, ::loadSession)

    /**
     * Close the session of [dataset] and let go of it, so the memory its model holds can be used again. The
     * interface asks for this when it switches to another model. Asking for the dataset later loads it again,
     * from the start.
     *
     * Does nothing when [dataset] is not open; in particular it does not load it.
     */
    fun closeSession(dataset: String) {
        sessions.remove(dataset)?.close()
    }

    fun warm(dataset: String) {
        getSession(dataset)
    }

    fun listDatasets(): List<DatasetRef> = datasetsById.map { (id, spec) ->
        DatasetRef(id, spec.config.project_name())
    }

    fun getDatasetSpec(datasetName: String): DatasetSpec {
        return datasetsById[datasetName] ?: throw Exception("Unknown dataset $datasetName")
    }

    private fun loadSession(dataset: String): SimulationSession {
        val spec = getDatasetSpec(dataset)
        System.out.println("[SessionService] loading dataset '$dataset' ...")
        val t0 = System.currentTimeMillis()
        val em: EnergyModel = spec.loader.get().loadAndBuild()
        val catalog = spec.inputCatalogFactory.createInputCatalog(em)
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
            spec.config.project_name(),
        )
    }

    data class DatasetRef(val id: String, val label: String)

    data class DatasetSpec(
        val config: ProjectSettings,
        val loader: Supplier<Loader>,
        val inputCatalogFactory: InputCatalogFactory,
    )
}
