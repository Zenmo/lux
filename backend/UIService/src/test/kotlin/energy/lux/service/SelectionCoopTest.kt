package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.engine.J_ProfilePointer
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.dataclasses.J_TimeVariables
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
    fun aClearThatNamesAnotherCoopLeavesTheStandingOneAlone() {
        val model = preparedLiveModel()
        val session = FakeLiveSession(energyModel = model).also(sessions::add)
        connection(model, "bakery")
        connection(model, "garage")
        val coopId = session.configureFilterCoop(listOf("bakery", "garage"))

        // A clear that comes late, for a coop that something else has replaced in the meantime.
        session.clearFilterCoop("an earlier coop")
        assertEquals(listOf(coopId), selectionCoopIds(model))

        session.clearFilterCoop(coopId)
        assertEquals(emptyList<String>(), selectionCoopIds(model))
    }

    @Test
    fun aSavedScenarioDoesNotBringBackTheCoopOfABuildingThatWasSelected() {
        val model = restorableModel()
        val bakery = connection(model, "bakery")
        val garage = connection(model, "garage")
        val shop = connection(model, "shop")
        // Saved while the building of the bakery and the garage was selected.
        val selectedThen = model.f_addEnergyCoop(arrayListOf<GridConnection>(bakery, garage), model.p_timeParameters, CustomCoop.ACTOR_ID)
        val scenario = ScenarioCurrent(model)
        // Now another building is selected.
        model.f_removeEnergyCoop(selectedThen, model.p_timeParameters, model.p_timeVariables)
        model.c_actors.remove(selectedThen)
        val selectedNow = model.f_addEnergyCoop(arrayListOf<GridConnection>(garage, shop), model.p_timeParameters, CustomCoop.ACTOR_ID)

        val loaded = scenario.applyScenario(model)

        // The building selected now keeps its coop, under the id the interface knows it by.
        val coop = loaded.pop_energyCoops.single { it.p_actorID == CustomCoop.ACTOR_ID }
        assertEquals(selectedNow.p_uid, coop.p_uid)
        assertEquals(listOf("garage", "shop"), coop.c_memberGridConnections.map { it.p_gridConnectionID })
    }

    private fun selectionCoopIds(model: EnergyModel): List<String> =
        model.pop_energyCoops.filter { it.p_actorID == CustomCoop.ACTOR_ID }.map { it.p_uid }

    /** A model a scenario can be made from and put back: a restored model makes its forecasts from these profiles. */
    private fun restorableModel(): EnergyModel = EnergyModel().apply {
        p_timeParameters = J_TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2)
        p_timeVariables = J_TimeVariables()
        pp_ambientTemperature_degC = flatYear("temperature", OL_ProfileUnits.TEMPERATURE_DEGC)
        pp_PVProduction35DegSouth_fr = flatYear("solar south", OL_ProfileUnits.NORMALIZEDPOWER)
        pp_PVProduction15DegEastWest_fr = flatYear("solar east west", OL_ProfileUnits.NORMALIZEDPOWER)
        pp_windProduction_fr = flatYear("wind", OL_ProfileUnits.NORMALIZEDPOWER)
        pp_dayAheadElectricityPricing_eurpMWh = flatYear("price", OL_ProfileUnits.PRICE_EURPMWH)
        pp_CO2EmissionFactorElectricityImport_kgpkWh = flatYear("co2", OL_ProfileUnits.NORMALIZEDPOWER)
    }

    private fun flatYear(name: String, units: OL_ProfileUnits) = J_ProfilePointer(name, DoubleArray(8760), 1.0, 0.0, units)

    /** A connection made the way the engine makes one, with its week filled up to now. */
    private fun connection(model: EnergyModel, id: String): GCUtility =
        GCUtility().apply {
            energyModel = model
            p_gridConnectionID = id
            onCreate()
            v_liveData.createNewLiveDataSets(model.p_timeParameters, model.p_timeVariables)
        }
}
