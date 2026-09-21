package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.uiservices.inputs.GridConnectionFilters
import energy.lux.uiservices.inputs.GridConnectionScopes
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The ORDER a scope is in, which is the one contract the rest of the design leans on.
 *
 * A scope's own collective connections come first, so that
 * [GridConnectionFilters.sliderSolarFarm] and its two siblings answer with the right one even though the
 * area's list carries the energy hub's synthetic connections too. That rule is pure list work and is
 * pinned here; what it MEANS needs real connections and is pinned against businesspark in
 * `demo/backend`'s `GridConnectionScopesTest` and `EnergyHubCatalogTest`.
 */
class GridConnectionScopesTest {

    @Test
    fun theCollectiveConnectionsComeFirstAndEverythingElseKeepsItsOrder() {
        val ids = listOf("A", GridConnectionScopes.MAIN_BATTERY_SLIDER_GC_ID, "B",
            GridConnectionScopes.MAIN_SOLAR_SLIDER_GC_ID, "C")

        val ordered = GridConnectionScopes.withCollectiveFirst(
            ids,
            listOf(
                GridConnectionScopes.MAIN_SOLAR_SLIDER_GC_ID,
                GridConnectionScopes.MAIN_WIND_SLIDER_GC_ID,
                GridConnectionScopes.MAIN_BATTERY_SLIDER_GC_ID,
            ),
        )

        assertEquals(
            listOf(
                GridConnectionScopes.MAIN_SOLAR_SLIDER_GC_ID,
                GridConnectionScopes.MAIN_BATTERY_SLIDER_GC_ID,
                "A", "B", "C",
            ),
            ordered,
            "solar then battery — wind is not in this set, so it is skipped rather than invented",
        )
    }

    /** A connection named twice is one connection: a member can BE the collective one it plays. */
    @Test
    fun everyConnectionIsNamedOnce() {
        val ordered = GridConnectionScopes.withCollectiveFirst(
            listOf("SF1", "A", "SF1", "B"),
            listOf("SF1"),
        )

        assertEquals(listOf("SF1", "A", "B"), ordered)
    }

    /**
     * The scope is ids; the connections come from whichever model is handed over. One a model does not
     * carry is dropped rather than refused — a scenario press can deserialize a model without some
     * connection a hub was configured around, and the screen then has one member fewer.
     */
    @Test
    fun resolveAnswersAgainstTheModelItIsHanded() {
        val em = EnergyModel()

        assertTrue(GridConnectionScopes.resolve(em, listOf("A", "B")).isEmpty())
        assertTrue(GridConnectionScopes.wholeModel(em).isEmpty(), "a bare model carries no connections")
    }

    /** Every filter is total: an empty set of connections answers empty, never null and never a throw. */
    @Test
    fun theFiltersAreTotal() {
        val none = emptyList<energy.lux.engine.gridconnections.GridConnection>()

        assertTrue(GridConnectionFilters.active(none).isEmpty())
        assertTrue(GridConnectionFilters.paused(none).isEmpty())
        assertTrue(GridConnectionFilters.houses(none).isEmpty())
        assertTrue(GridConnectionFilters.companies(none).isEmpty())
        assertTrue(GridConnectionFilters.publicChargers(none).isEmpty())
        assertTrue(GridConnectionFilters.energyProductionSites(none).isEmpty())
        assertTrue(GridConnectionFilters.gridBatteries(none).isEmpty())
        assertTrue(GridConnectionFilters.sliderSolarAndWindFarms(none).isEmpty())
        assertNull(GridConnectionFilters.sliderSolarFarm(none))
        assertNull(GridConnectionFilters.sliderWindFarm(none))
        assertNull(GridConnectionFilters.sliderBattery(none))
        assertNull(GridConnectionFilters.byId(none, "A"))
        assertNull(GridConnectionFilters.byId(none, null))
    }
}
