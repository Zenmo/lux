package energy.lux.service

import energy.lux.dto.PriceCurveStage
import energy.lux.dto.Profiles
import energy.lux.dto.ProfilesPeriod
import energy.lux.dto.ProfilesWindow
import energy.lux.engine.J_ProfilePointer
import energy.lux.engine.dataclasses.J_PriceCurves
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.optionlists.OL_ProfileUnits
import energy.lux.uiservices.charts.PricesChart
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * The price windows of a run of two days per hour, cut to the periods of the profile charts.
 */
class PricesChartTest {
    private val twoDays = J_TimeParameters(1.0, 2023, 0.0, 48.0, 26, 2)

    private val profiles = Profiles(
        arrayOf(
            ProfilesWindow(ProfilesPeriod.YEAR, 0.0, 48.0),
            ProfilesWindow(ProfilesPeriod.PEAK_DAY_DELIVERY, 24.0, 24.0),
        ),
        emptyArray(),
    )

    @Test
    fun everyPeriodIsSentPerTimeStepAndTheYearAlsoPerDay() {
        val planned = J_PriceCurves(0.0, 1.0, 48)
        planned.record(J_PriceCurves.Stage.DAY_AHEAD, 0.0, DoubleArray(48) { it.toDouble() })
        planned.record(J_PriceCurves.Stage.AFTER_EVS, 24.0, DoubleArray(24) { 100.0 })

        val prices = PricesChart.of(planned, null, twoDays, profiles)!!

        val year = prices.windows[0]
        assertEquals(1.0, year.resolution_h)
        assertEquals(listOf(PriceCurveStage.DAY_AHEAD, PriceCurveStage.AFTER_EVS), year.curves.map { it.stage })
        assertEquals((0 until 48).map { it.toDouble() }, year.curves[0].values_eurpMWh.toList())
        assertEquals(listOf(11.5, 35.5), year.curves[0].daily_eurpMWh.toList())
        // The first day was not planned after the EVs, so it has no average.
        assertEquals(listOf(null, 100.0), year.curves[1].daily_eurpMWh.toList())

        val day = prices.windows[1]
        assertEquals(ProfilesPeriod.PEAK_DAY_DELIVERY, day.period)
        assertEquals(1.0, day.resolution_h)
        assertEquals((24 until 48).map { it.toDouble() }, day.curves[0].values_eurpMWh.toList())
        assertEquals(0, day.curves[0].daily_eurpMWh.size)
    }

    @Test
    fun withoutAnAggregatorTheDayAheadPriceIsSentOverTheWholeRun() {
        val dayAhead = J_ProfilePointer("price", DoubleArray(48) { it.toDouble() }, 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH)

        val prices = PricesChart.of(null, dayAhead, twoDays, Profiles())!!

        val year = prices.windows.single()
        assertEquals(ProfilesPeriod.YEAR, year.period)
        assertEquals(48.0, year.hours)
        assertEquals(PriceCurveStage.DAY_AHEAD, year.curves.single().stage)
        assertEquals(listOf(11.5, 35.5), year.curves.single().daily_eurpMWh.toList())
    }

    @Test
    fun withoutAnyPriceThereIsNoChart() {
        assertNull(PricesChart.of(null, null, twoDays, profiles))
    }
}
