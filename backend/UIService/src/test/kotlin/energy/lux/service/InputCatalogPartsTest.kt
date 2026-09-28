package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.inputs.ElectricitySliderIds
import energy.lux.mapper.CapacitySharingMapper
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The catalogue's three CATEGORIES — one per screen the source has — are reachable, and independent.
 *
 * A smoke test rather than a behaviour test: what each category serves has its own tests (the demo
 * module's gate tests for the mainInterface, `CompanyCatalogTest` for the company screen). What is pinned
 * here is that naming them did not entangle them, and that there are three — the energy hub is not among
 * them, because it serves no inputs of its own.
 */
class InputCatalogPartsTest {

    private fun catalog(em: EnergyModel = EnergyModel()): InputCatalog =
        InputCatalog.forProject(em, ProjectSettings.builder().residential(false).build(), null)

    @Test
    fun everyCategoryIsReachable() {
        val catalog = catalog()

        assertNotNull(catalog.scenarios(), "UI_Scenarios")
        assertNotNull(catalog.mainInterface(), "UI_Tabs — the ELECTRICITY / HEAT / MOBILITY inputs")
        assertNotNull(catalog.company(), "UI_company")
        assertNotNull(catalog.project(), "and the project whose settings the document reports")

        // The main interface's three domain classes hold the seeded RNGs their effects draw from, so they
        // are held rather than rebuilt per read.
        val mainInterface = catalog.mainInterface()
        assertSame(mainInterface, catalog.mainInterface())
        assertSame(mainInterface.electricity(), catalog.mainInterface().electricity())
        assertNotNull(mainInterface.heat())
        assertNotNull(mainInterface.mobility())
        assertSame(mainInterface.inputObjects, catalog.inputObjects, "one list, not a copy per call")
    }

    /**
     * THREE categories, and the energy hub is not one of them. A hub is a narrower set of CONNECTIONS for
     * the dashboard's own inputs, so it lives on the session and reaches the catalogue as a list of ids
     * like any other scope.
     *
     * Asserted rather than left to the reader because it is the whole shape of this class: an accessor
     * that hands out a hub is the first step back to a second set of sliders.
     */
    @Test
    fun thereAreThreeCategoriesAndNoneOfThemIsAnEnergyHub() {
        val declared = InputCatalog::class.java.declaredMethods.filter { it.parameterCount == 0 }.map { it.name }

        assertTrue(declared.containsAll(listOf("scenarios", "mainInterface", "company")), "$declared")
        assertTrue(
            declared.none { it.contains("energyHub", ignoreCase = true) },
            "the hub is a scope, not a category: $declared",
        )
    }

    /**
     * Reading and writing go through the CATALOGUE, not through a category: one door, so the company
     * screen's controls can join it when they become `InputDef`s instead of growing a second write path.
     *
     * WHICH connections a call is about is one coop id, and an id this model does not hold is refused on
     * all three entry points — a caller holding a stale one has drifted from the server and should be told
     * so rather than quietly served the whole area.
     *
     * Asked here of a BARE model, which holds no coops and no connections: the refusal has to come before
     * anything is read, or it is not a refusal. An id the catalogue does not serve stays a no-op, which is
     * what lets a stale request body be harmless.
     */
    @Test
    fun anUnknownCoopIdIsRefusedOnEveryDoor() {
        val em = EnergyModel()
        val catalog = catalog(em)

        catalog.applyValue(em, "no-such-input", 50.0, null)

        assertThrows(IllegalArgumentException::class.java) { catalog.currentValues(em, "no-such-coop") }
        assertThrows(IllegalArgumentException::class.java) { catalog.currentRanges(em, "no-such-coop") }
        assertThrows(IllegalArgumentException::class.java) {
            catalog.applyValue(em, ElectricitySliderIds.LARGE_SCALE_PV_HA, 10.0, "no-such-coop")
        }
    }

    /**
     * The hub configurator's controls, which `GET /capacity-sharing` serves, are unchanged. The real guard
     * is `CapacitySharingCatalogTest`; this only pins that the eight controls are still there in order.
     */
    @Test
    fun theHubConfiguratorStillServesItsEightControls() {
        val controls = CapacitySharingMapper.controls()

        assertEquals(8, controls.size)
        assertEquals("cb_capacitySharingWeekendDistinction", controls.first().id)
        assertEquals("sl_capacitySharingWeekendCapacity", controls.last().id)
    }
}
