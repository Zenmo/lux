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

    /** Held while a model is opened, so two requests never open one at the same time. */
    private val opening = Any()

    /**
     * The session of [dataset], opening its model first when it is not open.
     *
     * Only one model stays open: opening another one first lets go of the model opened before it, so the memory
     * it held can be used again. Going back to an earlier model therefore loads it again, from the start.
     */
    fun getSession(dataset: String): SimulationSession {
        sessions[dataset]?.let { return it }
        synchronized(opening) {
            sessions[dataset]?.let { return it }
            // Looked up before anything is let go, so a request for an unknown dataset leaves the open model alone.
            val spec = getDatasetSpec(dataset)
            sessions.clear()
            val session = loadSession(dataset, spec)
            sessions[dataset] = session
            return session
        }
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

    private fun loadSession(dataset: String, spec: DatasetSpec): SimulationSession {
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
