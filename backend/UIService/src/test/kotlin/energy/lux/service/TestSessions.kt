package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.loader.ProjectSettings
import energy.lux.uiservices.catalog.SliderCatalog

fun testSession(
    energyModel: EnergyModel,
    dataset: String = "businesspark",
    label: String = "test",
    residential: Boolean = false,
): SimulationSession {
    val settings = ProjectSettings.builder().residential(residential).build()
    val catalog = SliderCatalog.forProject(energyModel, settings)
    return SimulationSession(energyModel, catalog, dataset, residential, label)
}

fun testSessionService(
    energyModel: EnergyModel,
    dataset: String = "businesspark",
    session: SimulationSession = testSession(energyModel, dataset),
): SessionRegistry = SessionRegistry(initialSessions = mapOf(dataset to session))
