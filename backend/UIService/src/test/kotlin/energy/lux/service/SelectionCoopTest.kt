package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.engine.gridconnections.GCUtility
import energy.lux.uiservices.CustomCoop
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

    private fun selectionCoopIds(model: EnergyModel): List<String> =
        model.pop_energyCoops.filter { it.p_actorID == CustomCoop.ACTOR_ID }.map { it.p_uid }

    /** A connection made the way the engine makes one, with its week filled up to now. */
    private fun connection(model: EnergyModel, id: String): GCUtility =
        GCUtility().apply {
            energyModel = model
            p_gridConnectionID = id
            onCreate()
            v_liveData.createNewLiveDataSets(model.p_timeParameters, model.p_timeVariables)
        }
}
