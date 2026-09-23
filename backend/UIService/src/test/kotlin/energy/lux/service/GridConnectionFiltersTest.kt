package energy.lux.service

import energy.lux.engine.gridconnections.GridConnection
import energy.lux.uiservices.inputs.GridConnectionFilters
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The two halves of [GridConnectionFilters] behave differently when a set carries nothing, and the
 * difference is deliberate.
 *
 * A NARROWING filter answers empty: no houses among these connections is an ordinary answer, and every
 * slider that reads houses copes with it. The three COLLECTIVE pickers throw instead, because "this set has
 * no solar slider connection" is not an answer any caller can use — the slider exists, so something is
 * wrong with the set it was handed, and saying so where it happens beats a null travelling into an engine
 * interface.
 *
 * What the pickers mean when a set DOES carry connections needs real ones, and is pinned against
 * businesspark in `demo/backend`'s `GridConnectionFiltersTest`.
 */
class GridConnectionFiltersTest {

    private val none = emptyList<GridConnection>()

    @Test
    fun narrowingFiltersAnswerEmpty() {
        assertTrue(GridConnectionFilters.active(none).isEmpty())
        assertTrue(GridConnectionFilters.paused(none).isEmpty())
        assertTrue(GridConnectionFilters.houses(none).isEmpty())
        assertTrue(GridConnectionFilters.activeHouses(none).isEmpty())
        assertTrue(GridConnectionFilters.companies(none).isEmpty())
        assertTrue(GridConnectionFilters.activeCompanies(none).isEmpty())
        assertTrue(GridConnectionFilters.publicChargers(none).isEmpty())
        assertTrue(GridConnectionFilters.energyProductionSites(none).isEmpty())
        assertTrue(GridConnectionFilters.gridBatteries(none).isEmpty())
        assertTrue(GridConnectionFilters.energyConversionSites(none).isEmpty())
        assertTrue(GridConnectionFilters.districtHeatingSystems(none).isEmpty())
        assertTrue(GridConnectionFilters.neighborhoods(none).isEmpty())
    }

    @Test
    fun byIdIsNullSafeBothWays() {
        assertNull(GridConnectionFilters.byId(none, "A"))
        assertNull(GridConnectionFilters.byId(none, null))
    }

    /**
     * The message names all three things it looked for, so a dataset that carries a slider connection under
     * some other id tells you what to call it rather than just failing.
     */
    @Test
    fun theCollectivePickersSayWhatIsMissing() {
        for (picker in listOf<() -> Any>(
            { GridConnectionFilters.sliderSolarFarm(none) },
            { GridConnectionFilters.sliderWindFarm(none) },
            { GridConnectionFilters.sliderBattery(none) },
            { GridConnectionFilters.sliderSolarAndWindFarms(none) },
        )) {
            val thrown = assertThrows(IllegalStateException::class.java) { picker() }
            assertTrue(thrown.message!!.contains("Main "), thrown.message)
            assertTrue(thrown.message!!.contains("EnergyHub "), thrown.message)
            assertTrue(thrown.message!!.contains("p_isSliderGC"), thrown.message)
        }
    }
}
