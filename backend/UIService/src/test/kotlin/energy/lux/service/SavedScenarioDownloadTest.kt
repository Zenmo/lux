package energy.lux.service

import energy.lux.dto.ValuesRequest
import energy.lux.engine.EnergyModel
import energy.lux.uiservices.scenarios.ScenarioCurrent
import energy.lux.uiservices.scenarios.SerializedScenario
import java.io.IOException
import java.io.UncheckedIOException
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/**
 * A scenario a user saved in Uplux is downloaded when they pick it, not when the model starts.
 */
class SavedScenarioDownloadTest {

    private val model = EnergyModel()
    private val session = testSession(model)
    private var downloads = 0

    @Test
    fun aSavedScenarioIsNotDownloadedBeforeItIsPicked() {
        session.catalog.scenarios().addScenario(savedScenario { "{}" })

        assertEquals(0, downloads)
    }

    // The interface still shows the scenario that was picked before, so the model has to stay with it.
    @Test
    fun aFailedDownloadKeepsTheModelAndItsScenario() {
        val scenario = savedScenario { throw UncheckedIOException(IOException("Uplux is down")) }
        session.catalog.scenarios().addScenario(scenario)

        assertThrows<UncheckedIOException> {
            session.updateValues(ValuesRequest(scenarioUUID = scenario.scenarioUUID.toString()), recompute = false)
        }

        assertEquals(1, downloads)
        assertSame(model, session.em)
        assertEquals(ScenarioCurrent.SCENARIO_CURRENT_UUID.toString(), session.scenarioUUID)
    }

    private fun savedScenario(download: () -> String) = SerializedScenario(
        UUID.randomUUID(),
        "Opgeslagen scenario: \"test\"",
        "Saved scenario: \"test\"",
        "",
        "",
    ) {
        downloads++
        download()
    }
}
