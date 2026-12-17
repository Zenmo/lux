package energy.lux.service

import energy.lux.dto.LoadWarnings
import energy.lux.engine.EnergyModel
import energy.lux.loader.Loader
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalogFactory
import energy.lux.uplux.UserScenarioRepository
import java.util.*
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
    /** Makes the repository a user's scenarios of a dataset are saved in. */
    private val makeUserScenarioRepository: (userId: UUID, dataset: String) -> UserScenarioRepository =
        { userId, dataset -> UserScenarioRepository.builder().userId(userId).modelName(dataset).build() },
) {
    private val datasetsById = LinkedHashMap<String, DatasetSpec>().also { byId ->
        for (spec in datasets) {
            val id = spec.config.project_name()
            require(byId.putIfAbsent(id, spec) == null) { "Duplicate dataset $id" }
        }
    }

    /**
     * A model loads in its own lazy value, not in the map: the map locks a whole group of entries while it
     * computes one, so a load of minutes would hold up the requests for, and the closing of, other models too.
     */
    private val sessions = ConcurrentHashMap<String, Lazy<SimulationSession>>().apply {
        initialSessions.forEach { (dataset, session) -> put(dataset, lazyOf(session)) }
    }

    /** Makes the repository of the logged-in user for a dataset, or none before anyone logged in. */
    @Volatile
    private var userScenarioRepositoryFactory: (dataset: String) -> UserScenarioRepository? = { null }

    fun getSession(dataset: String): SimulationSession {
        val session = sessions.computeIfAbsent(dataset) {
            lazy { loadSession(dataset) }
        }.value
        // A model that loaded while the user logged in may have missed them.
        if (!session.savesUserScenarios()) {
            userScenarioRepositoryFactory(dataset)?.let(session::logIn)
        }
        return session
    }

    /**
     * Save the scenarios of [userId] from now on, in every model, and show the ones they saved before.
     *
     * The LUX Orchestrator calls this once, before it lets the user in.
     * The models that are loaded already get the user now, the others when they load.
     */
    fun logIn(userId: UUID) {
        userScenarioRepositoryFactory = { dataset ->
            makeUserScenarioRepository(userId, dataset)
        }
        for (session in sessions.values) {
            if (session.isInitialized()) {
                session.value.logIn(
                    makeUserScenarioRepository(
                        userId,
                        session.value.dataset
                    )
                )
            }
        }
    }

    /**
     * Close the session of [dataset] and let go of it, so the memory its model holds can be used again. The
     * interface asks for this when it switches to another model. Asking for the dataset later loads it again,
     * from the start.
     *
     * Does nothing when [dataset] is not open; in particular it does not load it. A model that is still loading
     * has nothing running yet: the requests waiting for it still get it, and after them nothing holds on to it.
     */
    fun closeSession(dataset: String) {
        val session = sessions.remove(dataset) ?: return
        if (session.isInitialized()) {
            session.value.close()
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

    private fun loadSession(dataset: String): SimulationSession {
        val spec = getDatasetSpec(dataset)
        System.out.println("[SessionService] loading dataset '$dataset' ...")
        val t0 = System.currentTimeMillis()
        val loader = spec.loader.get()
        val em: EnergyModel = loader.loadAndBuild()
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
            loadWarningsOf(loader),
        )
    }

    /** What went wrong while [loader] loaded its model without stopping it, as codes the screen knows. */
    private fun loadWarningsOf(loader: Loader): List<String> = buildList {
        if (loader.isBAGApiOffline) {
            add(LoadWarnings.BAG_API_OFFLINE)
        }
    }

    data class DatasetRef(val id: String, val label: String)

    data class DatasetSpec(
        val config: ProjectSettings,
        val loader: Supplier<Loader>,
        val inputCatalogFactory: InputCatalogFactory,
    )
}
