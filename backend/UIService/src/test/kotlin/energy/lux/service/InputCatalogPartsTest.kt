package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.mapper.CapacitySharingMapper
import energy.lux.uiservices.ProjectSettings
import energy.lux.uiservices.inputs.InputCatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The catalogue's three CATEGORIES — one per screen the source has — are reachable, and independent.
 *
 * A smoke test rather than a behaviour test: what each category serves has its own tests (the demo
 * module's gate tests for the dashboard, `CompanyCatalogTest` for the company screen). What is pinned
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
        assertNotNull(catalog.dashboard(), "UI_Tabs — the ELECTRICITY / HEAT / MOBILITY inputs")
        assertNotNull(catalog.company(), "UI_company")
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

        assertTrue(declared.containsAll(listOf("scenarios", "dashboard", "company")), "$declared")
        assertTrue(
            declared.none { it.contains("energyHub", ignoreCase = true) },
            "the hub is a scope, not a category: $declared",
        )
    }

    /**
     * Reading and writing go through the CATALOGUE, not through a category: one door, so the company
     * screen's controls can join it when they become `InputDef`s instead of growing a second write path.
     *
     * A write reaches one input over one set of connections, and nothing else. On a bare model there are
     * no connections to reach, which is exactly the case that has to be quiet rather than throw.
     */
    @Test
    fun applyValueIsTotalAndLivesOnTheCatalogue() {
        val em = EnergyModel()
        val catalog = catalog(em)

        catalog.applyValue(em, "household_rooftop_pv_pct", 50.0, emptyList())
        catalog.applyValue(em, "no-such-input", 50.0, listOf("A"))

        assertTrue(catalog.currentValues(em, emptyList()).isEmpty(), "nothing is served for no connections")
        assertTrue(catalog.currentRanges(em, emptyList()).isEmpty())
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
