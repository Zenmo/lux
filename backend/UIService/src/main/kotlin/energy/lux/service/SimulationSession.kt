package energy.lux.service

import energy.lux.dto.DefaultRapidRunResult
import energy.lux.dto.RapidRunResult
import energy.lux.engine.EnergyModel
import energy.lux.uiservices.catalog.CompanyCatalog
import energy.lux.uiservices.catalog.SliderCatalog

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
}
