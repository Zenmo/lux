package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.uiservices.inputs.GridConnectionGetters
import energy.lux.uiservices.inputs.SliderScope
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The two things [SliderScope] decides that a loaded model cannot show you.
 *
 * Its filtering needs real connections to mean anything — that is `EnergyHubCatalogTest` in `demo/backend`,
 * against businesspark. What a bare model still pins is which set of COLLECTIVE connections a scope drives,
 * the difference a screen cannot show: both sets are 0-capacity connections carrying the same three sliders.
 * And that "the whole model" is the absence of a test rather than a captured list, which is what lets a
 * catalog outlive the model instance it was built from.
 */
class SliderScopeTest {

    @Test
    fun theWholeModelDrivesTheMainCollectiveConnections() {
        val scope = SliderScope.wholeModel()

        assertEquals(GridConnectionGetters.MAIN_SOLAR_SLIDER_GC_ID, scope.solarSliderGcId())
        assertEquals(GridConnectionGetters.MAIN_WIND_SLIDER_GC_ID, scope.windSliderGcId())
        assertEquals(GridConnectionGetters.MAIN_BATTERY_SLIDER_GC_ID, scope.batterySliderGcId())
        assertTrue(scope.isWholeModel())
    }

    @Test
    fun anEnergyHubDrivesTheHubsOwnCollectiveConnections() {
        val scope = SliderScope.ofConnections(listOf("A", "B"))

        assertEquals(SliderScope.EHUB_SOLAR_SLIDER_GC_ID, scope.solarSliderGcId())
        assertEquals(SliderScope.EHUB_WIND_SLIDER_GC_ID, scope.windSliderGcId())
        assertEquals(SliderScope.EHUB_BATTERY_SLIDER_GC_ID, scope.batterySliderGcId())
        assertFalse(scope.isWholeModel())
        assertEquals(setOf("A", "B"), scope.memberIds())
    }

    /** `f_addSliderEAGridConnections` lets a member that is itself a slider connection take the role. */
    @Test
    fun anEnergyHubCanNameItsOwnCollectiveConnections() {
        val scope = SliderScope.ofConnections(listOf("A", "B"), "SF1", "WF1", "BAT1")

        assertEquals("SF1", scope.solarSliderGcId())
        assertEquals("WF1", scope.windSliderGcId())
        assertEquals("BAT1", scope.batterySliderGcId())
    }

    /**
     * A scope is not bound to a model: it answers against whichever one it is handed, and a dataset that
     * carries none of the collective connections simply serves no collective sliders.
     */
    @Test
    fun aScopeResolvesAgainstTheModelItIsHanded() {
        val scope = SliderScope.ofConnections(listOf("A", "B"))
        val em = EnergyModel()

        assertNull(scope.solarSliderGc(em))
        assertNull(scope.windSliderGc(em))
        assertNull(scope.batterySliderGc(em))
        assertTrue(scope.solarAndWindSliderGcs(em).isEmpty())
        assertTrue(scope.allHouses(em).isEmpty())
        assertTrue(scope.allCompanies(em).isEmpty())
    }
}
