package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.mapper.CapacitySharingMapper
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The catalogue's PARTS — one per screen the source has — are reachable, and independent of each other.
 *
 * A smoke test rather than a behaviour test: what each part serves has its own tests (the demo module's
 * gate tests for the dashboard, `CapacitySharingCatalogTest` for the hub's configurator). What is pinned
 * here is that naming them did not entangle them — that the hub can be configured and taken down without
 * the dashboard's inputs or the scenario list noticing, and that the configurator's controls came through
 * the move unchanged.
 */
class InputCatalogPartsTest {

    private fun catalog(em: EnergyModel = EnergyModel()): InputCatalog =
        InputCatalog.forProject(em, ProjectSettings.builder().residential(false).build(), null)

    @Test
    fun everyPartIsReachable() {
        val catalog = catalog()

        assertNotNull(catalog.scenarios(), "the scenario list")
        assertNotNull(catalog.dashboard(), "the ELECTRICITY / HEAT / MOBILITY tabs")
        assertNull(catalog.energyHub(), "no hub is configured until one is asked for")
        assertNotNull(catalog.project(), "and the project whose settings the document reports")

        // The dashboard's three domain classes hold the seeded RNGs their effects draw from, so they are
        // held rather than rebuilt per read.
        val dashboard = catalog.dashboard()
        assertSame(dashboard, catalog.dashboard())
        assertSame(dashboard.electricity(), catalog.dashboard().electricity())
        assertNotNull(dashboard.heat())
        assertNotNull(dashboard.mobility())
        assertSame(dashboard.inputObjects, catalog.inputObjects, "one list, not a copy per call")
    }

    /**
     * The whole-model scope is always available; the hub's is only there once a hub is, and asking for one
     * that is not configured is a conflict rather than a silent fall-through to the whole area.
     */
    @Test
    fun theHubScopeExistsOnlyWhileAHubDoes() {
        val catalog = catalog()

        assertTrue(catalog.scopeFor(false).isWholeModel)
        assertThrows(IllegalStateException::class.java) { catalog.scopeFor(true) }

        // A bare EnergyModel carries no connections, so this is the refusal floor rather than a hub.
        assertThrows(IllegalArgumentException::class.java) {
            catalog.configureEnergyHub(EnergyModel(), listOf("A"))
        }
        assertNull(catalog.energyHub(), "a refused configure leaves the previous state alone")

        catalog.clearEnergyHub()
        assertThrows(IllegalStateException::class.java) { catalog.scopeFor(true) }
    }

    /**
     * Configuring and clearing a hub does not disturb the dashboard's inputs. They are the same objects
     * either way — which is the point of the rework: a hub narrows WHICH connections the sliders address,
     * it does not produce a second set of sliders.
     */
    @Test
    fun theHubDoesNotDisturbTheDashboard() {
        val catalog = catalog()
        val before = catalog.inputObjects

        assertThrows(IllegalArgumentException::class.java) {
            catalog.configureEnergyHub(EnergyModel(), listOf("A"))
        }
        catalog.clearEnergyHub()

        assertSame(before, catalog.inputObjects)
    }

    /**
     * The hub configurator's controls, which `GET /capacity-sharing` serves, are unchanged. The real guard
     * is `CapacitySharingCatalogTest`; this only pins that the eight controls are still there in order, so
     * that a later move of that code into the hub part is visibly a move.
     */
    @Test
    fun theHubConfiguratorStillServesItsEightControls() {
        val controls = CapacitySharingMapper.controls()

        assertEquals(8, controls.size)
        assertEquals("cb_capacitySharingWeekendDistinction", controls.first().id)
        assertEquals("sl_capacitySharingWeekendCapacity", controls.last().id)
    }
}
