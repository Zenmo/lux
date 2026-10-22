package energy.lux.service

import com.anylogic.engine.Agent
import energy.lux.engine.EnergyModel
import energy.lux.engine.J_ProfilePointer
import energy.lux.engine.dataclasses.J_AssetsMetaData
import energy.lux.engine.dataclasses.J_ConnectionMetaData
import energy.lux.engine.dataclasses.J_RapidRunData
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.dataclasses.J_TimeVariables
import energy.lux.engine.gridconnections.GCUtility
import energy.lux.engine.optionlists.OL_ProfileUnits
import energy.lux.uiservices.scenarios.ScenarioCurrent
import java.lang.ref.WeakReference
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Picking one scenario after another keeps only the newest model in memory.
 *
 * A pick builds a new model and hands it the results of the model it replaces, so the screen can keep showing them
 * until the year is run again. Those results must not keep the replaced model in memory: if they do, every pick adds
 * a whole model to the memory in use, and a long session runs out of it.
 *
 * The model is a small one made by hand. One of its assets holds a large block of memory, so whether the model is
 * still in memory shows in the memory in use.
 */
class ScenarioSwitchMemoryTest {

    @Test
    fun aModelThatAScenarioReplacedIsFreed() {
        val (picks, firstModel) = picksOnAModelWithBallast()
        val heapWithFirstModel = heapInUseAfterCollection()

        repeat(3) { picks.pickTheStartSituation() }

        val heapAfterPicks = heapInUseAfterCollection()
        assertNull(firstModel.get(), "the first model is still in memory after scenarios replaced it")
        assertTrue(
            heapAfterPicks < heapWithFirstModel - BALLAST_BYTES / 2,
            "the memory in use went from $heapWithFirstModel to $heapAfterPicks bytes",
        )
    }

    /** Replaces its model on every pick, as a session does. */
    private class Picks(private var model: EnergyModel) {
        private val startSituation = ScenarioCurrent(model)

        fun pickTheStartSituation() {
            model = startSituation.applyScenario(model)
        }
    }

    /** Made in a function of its own, so no variable of the test keeps the first model alive. */
    private fun picksOnAModelWithBallast(): Pair<Picks, WeakReference<EnergyModel>> {
        val model = EnergyModel()
        model.p_timeParameters = J_TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2)
        model.p_timeVariables = J_TimeVariables()
        // A restored model makes its forecasts from these, so a model that is to be restored needs them.
        model.pp_ambientTemperature_degC = flatYear("temperature", OL_ProfileUnits.TEMPERATURE_DEGC)
        model.pp_PVProduction35DegSouth_fr = flatYear("solar south", OL_ProfileUnits.NORMALIZEDPOWER)
        model.pp_PVProduction15DegEastWest_fr = flatYear("solar east west", OL_ProfileUnits.NORMALIZEDPOWER)
        model.pp_windProduction_fr = flatYear("wind", OL_ProfileUnits.NORMALIZEDPOWER)
        model.pp_dayAheadElectricityPricing_eurpMWh = flatYear("price", OL_ProfileUnits.PRICE_EURPMWH)
        model.pp_CO2EmissionFactorElectricityImport_kgpkWh = flatYear("co2", OL_ProfileUnits.NORMALIZEDPOWER)
        val connection = GCUtility().apply { p_gridConnectionID = "company" }
        model.c_gridConnections.add(connection)
        // Stores the start situation, which the picks go back to.
        val picks = Picks(model)

        // Results the way a year run leaves them: each knows whose results they are.
        connection.v_rapidRunData = resultsOf(connection, model.p_timeParameters)
        model.v_rapidRunData = resultsOf(model, model.p_timeParameters)
        // Added after the start situation was stored, so only this first model holds the ballast.
        connection.c_energyAssets.add(BallastAsset())
        return picks to WeakReference(model)
    }

    private fun flatYear(name: String, units: OL_ProfileUnits) = J_ProfilePointer(name, DoubleArray(8760), 1.0, 0.0, units)

    private fun resultsOf(owner: Agent, timeParameters: J_TimeParameters): J_RapidRunData =
        J_RapidRunData(timeParameters, true).apply {
            assetsMetaData = J_AssetsMetaData(owner)
            connectionMetaData = J_ConnectionMetaData(owner)
        }
}
