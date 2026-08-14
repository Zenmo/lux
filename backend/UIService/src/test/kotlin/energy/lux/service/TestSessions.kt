package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.loader.ProjectSettings
import energy.lux.uiservices.catalog.SliderCatalog

fun testSession(
    energyModel: EnergyModel,
    dataset: String = "businesspark",
    label: String = "test",
    residential: Boolean = false,
): ModelSession {
    val settings = ProjectSettings.builder().residential(residential).build()
    val catalog = SliderCatalog.forProject(energyModel, settings)
    return ModelSession(energyModel, catalog, dataset, residential, label)
}

fun testSessionService(
    energyModel: EnergyModel,
    dataset: String = "businesspark",
    session: ModelSession = testSession(energyModel, dataset),
): SessionRegistry = SessionRegistry(initialSessions = mapOf(dataset to session))
