package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.engine.ProfilePointer
import energy.lux.engine.dataclasses.TimeParameters
import energy.lux.engine.dataclasses.TimeVariables
import energy.lux.engine.gridconnections.GCUtility
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_ProfileUnits
import energy.lux.uiservices.CustomCoop
import energy.lux.uiservices.scenarios.ScenarioCurrent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * The coop the session holds for what is selected: a committed map filter or a selected building. The model holds one
 * such coop at a time.
 */
class SelectionCoopTest {
    private val sessions = ArrayList<FakeLiveSession>()

    @AfterEach
    fun pause() {
        sessions.forEach { it.liveSimulation.pause() }
    }

    @Test
    fun aNewCustomCoopTakesThePlaceOfTheOldOneAndRemoveTakesItOff() {
        val model = preparedLiveModel()
        val session = FakeLiveSession(energyModel = model).also(sessions::add)
        connection(model, "bakery")
        connection(model, "garage")
        connection(model, "shop")
        session.configureCustomCoop(listOf("bakery", "garage"))

        val coopId = session.configureCustomCoop(listOf("garage", "shop"))
        assertEquals(listOf(coopId), selectionCoopIds(model))

        session.removeCustomCoop()
        assertEquals(emptyList<String>(), selectionCoopIds(model))
    }

    @Test
    fun aSavedScenarioDoesNotBringBackTheCoopOfABuildingThatWasSelected() {
        val model = restorableModel()
        val bakery = connection(model, "bakery")
        val garage = connection(model, "garage")
        val shop = connection(model, "shop")
        // Saved while the building of the bakery and the garage was selected.
        val selectedThen = model.addEnergyCoop(arrayListOf<GridConnection>(bakery, garage), model.timeParameters, CustomCoop.ACTOR_ID)
        val scenario = ScenarioCurrent(model)
        // Now another building is selected.
        model.removeEnergyCoop(selectedThen, model.timeParameters, model.timeVariables)
        model.actors.remove(selectedThen)
        val selectedNow = model.addEnergyCoop(arrayListOf<GridConnection>(garage, shop), model.timeParameters, CustomCoop.ACTOR_ID)

        val loaded = scenario.applyScenario(model)

        // The building selected now keeps its coop, under the id the interface knows it by.
        val coop = loaded.energyCoops.single { it.actorID == CustomCoop.ACTOR_ID }
        assertEquals(selectedNow.uid, coop.uid)
        assertEquals(listOf("garage", "shop"), coop.memberGridConnections.map { it.gridConnectionID })
    }

    private fun selectionCoopIds(model: EnergyModel): List<String> =
        model.energyCoops.filter { it.actorID == CustomCoop.ACTOR_ID }.map { it.uid }

    /** A model a scenario can be made from and put back: a restored model makes its forecasts from these profiles. */
    private fun restorableModel(): EnergyModel = EnergyModel().apply {
        timeParameters = TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2)
        timeVariables = TimeVariables()
        ambientTemperatureProfilePointer_degC = flatYear("temperature", OL_ProfileUnits.TEMPERATURE_DEGC)
        pvProduction35DegreesSouthProfilePointer_fr = flatYear("solar south", OL_ProfileUnits.NORMALIZEDPOWER)
        pvProduction15DegreesEastWestProfilePointer_fr = flatYear("solar east west", OL_ProfileUnits.NORMALIZEDPOWER)
        windProductionProfilePointer_fr = flatYear("wind", OL_ProfileUnits.NORMALIZEDPOWER)
        dayAheadElectricityPricingProfilePointer_eurpMWh = flatYear("price", OL_ProfileUnits.PRICE_EURPMWH)
        co2EmissionFactorElectricityImportProfilePointer_kgpkWh = flatYear("co2", OL_ProfileUnits.NORMALIZEDPOWER)
    }

    private fun flatYear(name: String, units: OL_ProfileUnits) = ProfilePointer(name, DoubleArray(8760), 1.0, 0.0, units)

    /** A connection made the way the engine makes one, with its week filled up to now. */
    private fun connection(model: EnergyModel, id: String): GCUtility =
        GCUtility().apply {
            energyModel = model
            gridConnectionID = id
            onCreate()
            liveData.createNewLiveDataSets(model.timeParameters, model.timeVariables)
        }
}
