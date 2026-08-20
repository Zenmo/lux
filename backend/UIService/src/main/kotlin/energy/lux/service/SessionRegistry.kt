package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.loader.Loader
import energy.lux.loader.ProjectSettings
import energy.lux.uiservices.catalog.SliderCatalog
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

    fun dbPath(dataset: String): String = getDatasetSpec(dataset).config.dbBasePath()

    fun getDatasetSpec(datasetName: String): DatasetSpec {
        return datasets[datasetName] ?: throw Exception("Unknown dataset $datasetName")
    }

    private fun loadSession(dataset: String): SimulationSession {
        val spec = getDatasetSpec(dataset)
        System.out.println("[SessionService] loading dataset '$dataset' ...")
        val t0 = System.currentTimeMillis()
        val em: EnergyModel = spec.loader.get().loadAndBuild()
        em.f_runRapidSimulation()
        val catalog = SliderCatalog.forProject(em, spec.config)
        System.out.printf(
            "[SessionService] dataset '%s' ready in %d ms (%d active GCs)%n",
            dataset,
            System.currentTimeMillis() - t0,
            em.c_gridConnections.size,
        )
        return SimulationSession(em, catalog, dataset, spec.config.residential(), spec.label)
    }

    data class DatasetRef(val id: String, val label: String)

    data class DatasetSpec(val config: ProjectSettings, val label: String, val loader: Supplier<Loader>)
}
