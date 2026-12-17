package energy.lux.service

import energy.lux.dto.SaveScenarioRequest
import energy.lux.engine.EnergyModel
import energy.lux.uplux.InMemoryUserScenarioRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

/**
 * A saved scenario keeps its UUID when the model loads it again from Uplux, so the interface can still pick it.
 */
class SavedScenarioUUIDTest {

    @Test
    fun aSavedScenarioKeepsItsUUIDAfterARestart() {
        val repository = InMemoryUserScenarioRepository()
        val session = testSession(EnergyModel())
        session.logIn(repository)

        val savedUUID = session.saveScenario(SaveScenarioRequest(name = "test")).scenarioUUID

        val restartedSession = testSession(EnergyModel())
        restartedSession.logIn(repository)
        val reloaded = restartedSession.catalog.scenarios().getUserSavedScenarioByName("test")
        assertNotNull(reloaded)
        assertEquals(savedUUID, reloaded.scenarioUUID.toString())
    }

    @Test
    fun overwritingASavedScenarioKeepsItsUUID() {
        val session = testSession(EnergyModel())
        session.logIn(InMemoryUserScenarioRepository())

        val firstUUID = session.saveScenario(SaveScenarioRequest(name = "test")).scenarioUUID
        val overwrittenUUID = session.saveScenario(SaveScenarioRequest(name = "test", overwrite = true)).scenarioUUID

        assertEquals(firstUUID, overwrittenUUID)
    }
}
