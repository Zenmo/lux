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
        assertTrue(GridConnectionFilters.getActive(none).isEmpty())
        assertTrue(GridConnectionFilters.getPaused(none).isEmpty())
        assertTrue(GridConnectionFilters.getHouses(none).isEmpty())
        assertTrue(GridConnectionFilters.getActiveHouses(none).isEmpty())
        assertTrue(GridConnectionFilters.getCompanies(none).isEmpty())
        assertTrue(GridConnectionFilters.getActiveCompanies(none).isEmpty())
        assertTrue(GridConnectionFilters.getPublicChargers(none).isEmpty())
        assertTrue(GridConnectionFilters.getEnergyProductionSites(none).isEmpty())
        assertTrue(GridConnectionFilters.getGridBatteries(none).isEmpty())
        assertTrue(GridConnectionFilters.getEnergyConversionSites(none).isEmpty())
        assertTrue(GridConnectionFilters.getDistrictHeatingSystems(none).isEmpty())
        assertTrue(GridConnectionFilters.getNeighborhoods(none).isEmpty())
    }

    @Test
    fun byIdIsNullSafeBothWays() {
        assertNull(GridConnectionFilters.getById(none, "A"))
        assertNull(GridConnectionFilters.getById(none, null))
    }

    /**
     * The message names all three things it looked for, so a dataset that carries a slider connection under
     * some other id tells you what to call it rather than just failing.
     */
    @Test
    fun theCollectivePickersSayWhatIsMissing() {
        for (picker in listOf<() -> Any>(
            { GridConnectionFilters.getSliderSolarFarm(none) },
            { GridConnectionFilters.getSliderWindFarm(none) },
            { GridConnectionFilters.getSliderBattery(none) },
            { GridConnectionFilters.getSliderSolarAndWindFarms(none) },
        )) {
            val thrown = assertThrows(IllegalStateException::class.java) { picker() }
            assertTrue(thrown.message!!.contains("Main "), thrown.message)
            assertTrue(thrown.message!!.contains("EnergyHub "), thrown.message)
            assertTrue(thrown.message!!.contains("p_isSliderGC"), thrown.message)
        }
    }
}
