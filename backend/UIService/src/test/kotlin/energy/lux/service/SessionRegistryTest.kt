package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalogFactory
import java.lang.ref.WeakReference
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/**
 * One model is open at a time, so switching to another model frees the memory of the one before.
 *
 * Loading a real model takes minutes, so the model switched to here cannot load at all; the demo module has a
 * test that switches between two real ones.
 */
class SessionRegistryTest {

    @Test
    fun theOpenModelIsKeptWhileItIsInUse() {
        val open = testSession(EnergyModel(), dataset = "businesspark")
        val registry = SessionRegistry(initialSessions = mapOf("businesspark" to open))

        assertSame(open, registry.getSession("businesspark"))
        assertSame(open, registry.getSession("businesspark"))
    }

    @Test
    fun openingAnotherModelLetsGoOfTheOneBefore() {
        val registry = SessionRegistry(
            datasets = listOf(datasetThatCannotLoad("woonwijk")),
            initialSessions = mapOf("businesspark" to testSession(EnergyModel(), dataset = "businesspark")),
        )
        val before = WeakReference(registry.getSession("businesspark").em)

        assertThrows(IllegalStateException::class.java) { registry.getSession("woonwijk") }

        collectUntilCleared(before)
        assertNull(before.get(), "the model opened before is still in memory")
    }

    @Test
    fun anUnknownDatasetLeavesTheOpenModelAlone() {
        val open = testSession(EnergyModel(), dataset = "businesspark")
        val registry = SessionRegistry(initialSessions = mapOf("businesspark" to open))

        assertThrows(Exception::class.java) { registry.getSession("unknown") }

        assertSame(open, registry.getSession("businesspark"))
    }

    private fun datasetThatCannotLoad(name: String): SessionRegistry.DatasetSpec {
        val settings = ProjectSettings.builder().project_name(name).build()
        return SessionRegistry.DatasetSpec(
            settings,
            { error("$name cannot be loaded in this test") },
            InputCatalogFactory.builder().project(settings).build(),
        )
    }

    private fun collectUntilCleared(reference: WeakReference<*>) {
        repeat(10) {
            if (reference.get() == null) {
                return
            }
            System.gc()
            Thread.sleep(50)
        }
    }
}
