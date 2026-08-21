package energy.lux.service

import energy.lux.dto.DefaultRapidRunResult
import energy.lux.dto.RapidRunResult
import energy.lux.dto.ResultsData
import energy.lux.dto.ResultsScope
import energy.lux.engine.EnergyModel
import energy.lux.uiservices.catalog.CompanyCatalog
import energy.lux.uiservices.catalog.SliderCatalog
import energy.lux.uiservices.results.RapidRunSerializer

/**
 * Service layer of the API.
 *
 * All calls of the API for a specific [EnergyModel] should go through this class
 * or a subclass of [SimulationSession].
 */
open class SimulationSession(
    @JvmField var em: EnergyModel,
    @JvmField var catalog: SliderCatalog,
    @JvmField val dataset: String,
    @JvmField val residential: Boolean,
    @JvmField val label: String,
) {
    @JvmField var scenario: String = "Huidige situatie"
    @JvmField val appliedValues = LinkedHashMap<String, Double>()
    @JvmField val companyBaselines = LinkedHashMap<String, CompanyCatalog.Baseline>()
    @JvmField val capacitySharingContracts = ArrayList<MutableMap<String, Any?>>()

    fun scenarioLabel(): String = "$label - $scenario (elektriciteit)"

    open fun getSimulationResult(): RapidRunResult = DefaultRapidRunResult(
        totalEnergyConsumed_MWh = em.v_totalEnergyConsumed_MWh,
        totalEnergyProduced_MWh = em.v_totalEnergyProduced_MWh,
    )

    /**
     * Everything the results column draws, for ONE SCOPE of this session's model as of the last rapid run.
     *
     * The three scopes are the same eight charts over three different rapid-run objects — the whole area's,
     * one connection's, or a temporary coop's over a building's connections. [RapidRunSerializer.scopeBlocks]
     * is the one place those eight are built, so the scopes cannot drift from each other or from the legacy
     * `GET /results`, which calls it too.
     *
     * Nothing is recomputed at any scope. `synchronized` on this session is the same guard `CatalogServer`
     * takes around a run, so a read cannot land halfway through one — and it is what makes the coop scope
     * safe, since that one briefly adds an aggregate to the model and removes it again.
     *
     * `scenarioLabel()` decorates for a chart title ("Bedrijventerrein - Custom (elektriciteit)"); the panel
     * compares against the scenario NAME to decide whether to show deltas, so [scenario] is what travels —
     * the same substitution `CatalogServer.resultsPayload` makes.
     *
     * @throws IllegalArgumentException for an unknown connection id, or a coop of fewer than two connections
     */
    open fun getResultsData(request: ResultsScopeRequest = ResultsScopeRequest.Model): ResultsData =
        when (request) {
            is ResultsScopeRequest.Model -> modelResults()
            is ResultsScopeRequest.Connection -> connectionResults(request.id)
            is ResultsScopeRequest.Coop -> coopResults(request.id, request.memberIds)
        }

    /** The whole area. Built by `toUiMap`, so this payload is the legacy `GET /results` one, typed. */
    private fun modelResults(): ResultsData {
        val payload = synchronized(this) { serializer.toUiMap(em, scenarioLabel()) }
        val scope = ResultsScope(
            kind = ResultsScope.MODEL,
            label = label,
            // The original draws connection and total costs at GRIDCONNECTION scope only.
            notApplicable = arrayOf("connectionCosts", "totalCosts"),
        )
        return ResultsDataMapper.toResultsData(payload, scenario, scope)
    }

    /**
     * One grid connection. The eight scope-agnostic blocks over `gc.getRapidRunData()`, plus the KPI block
     * computed off that same object and the connection/total cost pair the original defines only here.
     *
     * GTO is left out on purpose rather than emitted as zero: it compares the sum of a group's individual
     * peaks against its collective peak, and for a group of one those are the same number by definition.
     */
    private fun connectionResults(gridConnectionId: String): ResultsData {
        val payload = synchronized(this) {
            val gc = em.c_gridConnections.firstOrNull { it.p_gridConnectionID == gridConnectionId }
                ?: throw IllegalArgumentException("unknown gridConnection: $gridConnectionId")
            val r = gc.rapidRunData
                ?: throw IllegalArgumentException("gridConnection has no rapid-run results: $gridConnectionId")
            LinkedHashMap<String, Any?>().apply {
                put("engineVersion", ENGINE_VERSION)
                put("timeParameters", serializer.timeParameters(em))
                put("kpis", serializer.rapidRunKpis(r))
                putAll(serializer.scopeBlocks(em, r))
                // The GRIDCONNECTION-only cost pair, merged onto the energy/capexOpex block scopeBlocks built.
                @Suppress("UNCHECKED_CAST")
                val costs = get("costs") as? MutableMap<String, Any?>
                val gcCosts = serializer.connectionScopeCosts(em, r)
                costs?.put("connection", gcCosts["connection"])
                costs?.put("total", gcCosts["total"])
                put("gelijktijdigheid", serializer.simultaneity(r))
            }
        }
        val scope = ResultsScope(
            kind = ResultsScope.GC,
            id = gridConnectionId,
            label = gridConnectionId,
            memberIds = arrayOf(gridConnectionId),
            notApplicable = arrayOf("gto", "gridConnections"),
        )
        return ResultsDataMapper.toResultsData(payload, scenario, scope)
    }

    /**
     * A building total — the same aggregate `POST /coop` already served, now carrying the whole chart set.
     *
     * The coop is built, read and removed inside one `synchronized` block, exactly as
     * [RapidRunSerializer.coopDetailMap] does: nothing is recomputed, the aggregate only sums accumulators
     * its members already have, and the model is left byte-identical to how it was found. GTO is the point of
     * this scope, so unlike a single connection it is emitted.
     */
    private fun coopResults(buildingId: String?, memberIds: List<String>): ResultsData {
        val payload = synchronized(this) {
            val byId = em.c_gridConnections.associateBy { it.p_gridConnectionID }
            val members = memberIds.distinct().map {
                byId[it] ?: throw IllegalArgumentException("unknown gridConnection: $it")
            }
            require(members.size >= 2) {
                "energy coop needs at least 2 grid connections, got ${members.size}"
            }
            val coop = em.f_addEnergyCoop(ArrayList(members), em.p_timeParameters)
            try {
                val r = coop.v_rapidRunData
                LinkedHashMap<String, Any?>().apply {
                    put("engineVersion", ENGINE_VERSION)
                    put("timeParameters", serializer.timeParameters(em))
                    put("kpis", serializer.rapidRunKpis(r))
                    putAll(serializer.scopeBlocks(em, r))
                    // The COOP's own GTO, not the model's: the model one sums every connection in the area,
                    // which for a three-connection building would report the whole area as "the sum of the
                    // individual peaks" and make the saving look enormous. Measured on Bedrijventerrein
                    // before this was fixed: 4 796.9 kW reported where the members total 11.7 kW.
                    put("gto", serializer.coopGto(coop, r, em.p_timeParameters).apply {
                        put("scope", "COOP")
                        put("memberCount", members.size)
                    })
                    put("gelijktijdigheid", serializer.simultaneity(r))
                    // Each member's OWN week slices, so the results column can split the profile charts per
                    // connection. Read INSIDE the same synchronized block and from the same accumulators the
                    // coop's own slices come from, so the parts and the whole are one run's numbers; read in
                    // `memberIds` order so slot i is the same connection on every redraw (the palette is
                    // assigned by position, and a colour that moves when the selection changes is a lie).
                    put("members", serializer.memberSlices(members))
                }
            } finally {
                // Leave no trace, the same two steps `RapidRunSerializer.coopDetailMap` takes: remove the coop
                // from the population (which also reverses `gc.c_parentCoops`) AND from `c_actors`, which
                // `onCreate` fills and nothing ever reads — so this affects no result, it only stops repeated
                // building-total reads from piling up on a long-running server.
                em.f_removeEnergyCoop(coop, em.p_timeParameters, em.p_timeVariables)
                em.c_actors.remove(coop)
            }
        }
        val scope = ResultsScope(
            kind = ResultsScope.COOP,
            id = buildingId,
            label = buildingId ?: "",
            memberIds = memberIds.distinct().toTypedArray(),
            notApplicable = arrayOf("connectionCosts", "totalCosts", "gridConnections"),
        )
        return ResultsDataMapper.toResultsData(payload, scenario, scope)
    }

    private companion object {
        /** Stateless — it holds only a Jackson mapper, and nothing here uses its Jackson path. */
        val serializer = RapidRunSerializer()

        /** The same literal `toUiMap` writes, so every scope reports the same engine build. */
        const val ENGINE_VERSION = "zero-headless-phase2"
    }
}

/**
 * Which scope a results read is for. A sealed type rather than a string plus two nullable parameters, so a
 * connection read cannot be built without an id and a coop read cannot be built without its members.
 */
sealed interface ResultsScopeRequest {
    data object Model : ResultsScopeRequest
    data class Connection(val id: String) : ResultsScopeRequest
    data class Coop(val id: String?, val memberIds: List<String>) : ResultsScopeRequest
}
