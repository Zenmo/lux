package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.uiservices.inputs.SliderScope
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The one BRANCH in [SliderScope]: which set of collective connections a scope drives.
 *
 * Everything else about the class is filtering, and filtering needs a loaded model to mean anything — that is
 * `EnergyHubCatalogTest` in `demo/backend`, against businesspark. What a bare model can still pin is that the
 * main screen's sliders never reach for the hub's assets and the other way round, which is the difference a
 * screen cannot show you: both sets are 0-capacity connections with the same three sliders on top.
 */
class SliderScopeTest {

    @Test
    fun theWholeModelDrivesTheMainCollectiveConnections() {
        val scope = SliderScope.wholeModel(EnergyModel())

        assertEquals(
            listOf(
                SliderScope.MAIN_SOLAR_SLIDER_GC_ID,
                SliderScope.MAIN_WIND_SLIDER_GC_ID,
                SliderScope.MAIN_BATTERY_SLIDER_GC_ID,
            ),
            scope.collectiveSliderGcIds(),
        )
    }

    @Test
    fun anEnergyHubDrivesTheHubsOwnCollectiveConnections() {
        val scope = SliderScope.ofConnections(EnergyModel(), listOf("A", "B"))

        assertEquals(
            listOf(
                SliderScope.EHUB_SOLAR_SLIDER_GC_ID,
                SliderScope.EHUB_WIND_SLIDER_GC_ID,
                SliderScope.EHUB_BATTERY_SLIDER_GC_ID,
            ),
            scope.collectiveSliderGcIds(),
        )
    }

    /** `f_addSliderEAGridConnections` lets a member that is itself a slider connection take the role. */
    @Test
    fun anEnergyHubCanNameItsOwnCollectiveConnections() {
        val scope = SliderScope.ofConnections(EnergyModel(), listOf("A", "B"), "SF1", "WF1", "BAT1")

        assertEquals(listOf("SF1", "WF1", "BAT1"), scope.collectiveSliderGcIds())
    }

    /** A dataset that carries none of them serves no collective sliders, rather than failing to build. */
    @Test
    fun aCollectiveConnectionTheModelDoesNotCarryResolvesToNull() {
        val scope = SliderScope.ofConnections(EnergyModel(), listOf("A", "B"))

        assertNull(scope.solarSliderConnection())
        assertNull(scope.windSliderConnection())
        assertNull(scope.batterySliderConnection())
        assertTrue(scope.houses().isEmpty())
        assertTrue(scope.utilityConnections().isEmpty())
    }
}
