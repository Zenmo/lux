package energy.lux.service

import energy.lux.dto.CarrierSelection
import energy.lux.dto.NetLoadHeatmapScale
import energy.lux.dto.ProfilesPeriod
import energy.lux.dto.TotalsItem
import energy.lux.dto.TotalsPart
import energy.lux.dto.TotalsPeriod
import energy.lux.dto.TotalsSplit
import energy.lux.engine.dataclasses.J_Address
import energy.lux.engine.dataclasses.J_AssetsMetaData
import energy.lux.engine.dataclasses.J_RapidRunData
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.gridconnections.GCEnergyProduction
import energy.lux.engine.gridconnections.GCGridBattery
import energy.lux.engine.gridconnections.GCUtility
import energy.lux.engine.optionlists.OL_AssetFlowCategories
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.uiservices.charts.NetLoadHeatmapChart
import energy.lux.uiservices.charts.ProfilesChart
import energy.lux.uiservices.charts.TotalsChart
import energy.lux.uiservices.inputs.GridConnectionFilters
import java.util.EnumSet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The profile, totals and heatmap numbers on a small run of two weeks per hour, with the highest offtake at
 * hour 200 and the highest feed-in at hour 10.
 */
class ChartClassesTest {
    private val timeParameters = timeParametersOf(14 * 24)

    private fun timeParametersOf(hours: Int) = J_TimeParameters(1.0, 2023, 0.0, hours.toDouble(), 26, 2)

    private fun run(hours: Int = 14 * 24, timeParameters: J_TimeParameters = this.timeParameters): J_RapidRunData {
        val data = J_RapidRunData(timeParameters, true)
        data.assetsMetaData = J_AssetsMetaData()
        val electricity = EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
        data.initializeAccumulators(
            electricity,
            electricity,
            electricity,
            EnumSet.of(OL_AssetFlowCategories.fixedConsumptionElectric_kW, OL_AssetFlowCategories.pvProductionElectric_kW),
        )
        val fixed = data.am_assetFlowsAccumulators_kW.get(OL_AssetFlowCategories.fixedConsumptionElectric_kW)
        val pv = data.am_assetFlowsAccumulators_kW.get(OL_AssetFlowCategories.pvProductionElectric_kW)
        val balance = data.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY)
        fixed.setTimeStep_h(1.0)
        pv.setTimeStep_h(1.0)
        balance.setTimeStep_h(1.0)
        for (hour in 0 until hours) {
            fixed.addStep(1000.0 + hour)
            pv.addStep(hour.toDouble())
            balance.addStep(
                when (hour) {
                    200 -> 5000.0
                    10 -> -5000.0
                    else -> if (hour % 24 in 7..17) -2.0 else 3.0
                },
            )
        }
        return data
    }

    @Test
    fun aPeakWeekAndAPeakDayAreCutOutOfTheYearData() {
        val profiles = ProfilesChart.of(run(), timeParameters, emptyList())

        assertEquals(
            listOf(
                ProfilesPeriod.YEAR,
                ProfilesPeriod.PEAK_WEEK_DELIVERY,
                ProfilesPeriod.PEAK_WEEK_FEEDIN,
                ProfilesPeriod.PEAK_DAY_DELIVERY,
                ProfilesPeriod.PEAK_DAY_FEEDIN,
            ),
            profiles.windows.map { it.period },
        )
        val week = profiles.windows[1]
        assertEquals(200.0 - 84, week.start_h)
        val electricity = week.stacks.single { it.carrier == CarrierSelection.ELECTRICITY }
        val fixed = electricity.consumption.series.single()
        assertEquals("fixedConsumptionElectric_kW", fixed.key)
        assertEquals((116 until 116 + 168).map { 1000.0 + it }, fixed.kW.toList())
        assertEquals(fixed.kW.toList(), electricity.consumption.total_kW.toList())
        assertEquals((116 until 116 + 168).map { it.toDouble() }, electricity.production.series.single().kW.toList())
        assertEquals(5000.0, week.balance_kW[84])

        // The feed-in peak lies in the first half week, so its week is the first week of the run.
        assertEquals(0.0, profiles.windows[2].start_h)
        val day = profiles.windows[3]
        assertEquals(200.0 - 12, day.start_h)
        assertEquals(24, day.balance_kW.size)
        assertEquals(0.0, profiles.windows[4].start_h)
    }

    @Test
    fun aRunShorterThanAWeekGivesPeakWeeksOverTheWholeRun() {
        val threeDays = timeParametersOf(72)
        val data = run(72, threeDays)

        val profiles = ProfilesChart.of(data, threeDays, emptyList())
        val week = profiles.windows.single { it.period == ProfilesPeriod.PEAK_WEEK_FEEDIN }
        assertEquals(0.0, week.start_h)
        assertEquals(72.0, week.hours)
        assertEquals(72, week.balance_kW.size)
        val day = profiles.windows.single { it.period == ProfilesPeriod.PEAK_DAY_FEEDIN }
        assertEquals(0.0, day.start_h)
        assertEquals(24, day.balance_kW.size)

        val node = ProfilesChart.ofGridNode(data.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY), threeDays)
        assertTrue(node.windows.filter { it.period != ProfilesPeriod.YEAR }.all { it.start_h >= 0.0 })
        assertEquals(72, node.windows.single { it.period == ProfilesPeriod.PEAK_WEEK_DELIVERY }.balance_kW.size)
    }

    @Test
    fun electricityByPeriodAddsUpToTheYear() {
        val totals = TotalsChart.of(run(), timeParameters, false)
        fun imported(period: TotalsPeriod): Double =
            totals.periodTotals
                .single { it.period == period && it.split == TotalsSplit.SELF_CONSUMPTION }
                .sides[0].parts
                .filterIsInstance<TotalsPart.Item>()
                .single { it.item == TotalsItem.EXTERNAL_SOURCES }
                .value_MWh

        val year_MWh = imported(TotalsPeriod.YEAR)
        assertEquals(year_MWh, imported(TotalsPeriod.DAYTIME) + imported(TotalsPeriod.NIGHTTIME), 1e-9)
        assertEquals(year_MWh, imported(TotalsPeriod.WEEKDAY) + imported(TotalsPeriod.WEEKEND), 1e-9)
        // Every hour outside 7 to 17 o'clock takes 3 kW, and hour 200 takes 5000 kW.
        assertEquals(14 * 13 * 3.0 / 1000 + 5.0, year_MWh, 1e-9)
        assertTrue(totals.periodTotals.any { it.split == TotalsSplit.DEVICES })
    }

    @Test
    fun theHeatmapKeepsTheStrongestQuarterHourOfEachMonthAndHour() {
        val balance_kW = DoubleArray(8760 * 4) { if (it == 4 * 13) -40.0 else 1.0 }
        balance_kW[4 * 24 * 40 + 4 * 18] = 25.0

        val heatmap = NetLoadHeatmapChart.of(balance_kW, 0.25, null, null, false)

        assertEquals(12 * 24, heatmap.cells.size)
        assertEquals(40.0, heatmap.largestPeak_kW)
        assertEquals(-40.0, heatmap.strongestFeedin?.value_kW)
        assertEquals(0, heatmap.strongestFeedin?.month)
        assertEquals(13, heatmap.strongestFeedin?.hour)
        assertEquals(25.0, heatmap.strongestOfftake?.value_kW)
        assertEquals(1, heatmap.strongestOfftake?.month)
        assertEquals(18, heatmap.strongestOfftake?.hour)
        assertEquals(31 * 4, heatmap.cells[0].samples)
    }

    @Test
    fun theHeatmapOffersTheGridLimitsWhenThereIsOneAndTheHouseScaleOnlyForAHouse() {
        val balance_kW = DoubleArray(8760 * 4) { 2.0 }
        fun scales(offtakeLimit_kW: Double?, feedinLimit_kW: Double?, household: Boolean) =
            NetLoadHeatmapChart.of(balance_kW, 0.25, offtakeLimit_kW, feedinLimit_kW, household).scales.toList()
        val withLimits = listOf(NetLoadHeatmapScale.LARGEST_PEAK, NetLoadHeatmapScale.GRID_CAPACITY)

        assertEquals(listOf(NetLoadHeatmapScale.LARGEST_PEAK), scales(null, null, false))
        assertEquals(listOf(NetLoadHeatmapScale.LARGEST_PEAK), scales(0.0, 0.0, false))
        assertEquals(withLimits, scales(17.0, 17.0, false))
        // A solar or wind park has a feed-in limit only.
        assertEquals(withLimits, scales(0.0, 4600.0, false))
        assertEquals(withLimits, scales(175.0, 100.0, false))
        assertEquals(withLimits + NetLoadHeatmapScale.HOUSEHOLD, scales(17.0, 17.0, true))
        assertEquals(5.0, NetLoadHeatmapChart.of(balance_kW, 0.25, null, null, true).householdConnection_kW)
        assertTrue(NetLoadHeatmapChart.of(null, 0.25, 17.0, 17.0, true).scales.isEmpty())
    }

    @Test
    fun heatUseIsItsOwnStackOnlyWhenTheRunHasIt() {
        val profiles = ProfilesChart.of(run(), timeParameters, emptyList())
        assertTrue(profiles.windows.all { window -> window.stacks.none { it.carrier == CarrierSelection.HEAT } })
    }

    @Test
    fun anEnergyHubListsItsOwnConnectionsUnderTheirNamesOnlyWhileTheyAreSwitchedOn() {
        val company = GCUtility().apply {
            p_gridConnectionID = "addressuid.1"
            p_address = J_Address("Rijksstraatweg", 52, null, null, "3316EH", "Dordrecht")
            v_rapidRunData = run()
        }
        val solarPark = GCEnergyProduction().apply {
            p_gridConnectionID = GridConnectionFilters.EHUB_SOLAR_SLIDER_GC_ID
            v_rapidRunData = run()
        }
        // Its slider stands at zero, so it took no part in the run. What it holds is left over from an earlier one.
        val battery = GCGridBattery().apply {
            p_gridConnectionID = GridConnectionFilters.EHUB_BATTERY_SLIDER_GC_ID
            v_isActive = false
            v_rapidRunData = run()
        }

        val profiles = ProfilesChart.of(run(), timeParameters, listOf(company, solarPark, battery))

        val windows = profiles.windows.filter { it.period != ProfilesPeriod.YEAR }
        assertEquals(4, windows.size)
        for (window in windows) {
            assertEquals(listOf("addressuid.1", GridConnectionFilters.EHUB_SOLAR_SLIDER_GC_ID), window.members.map { it.id })
            assertEquals(listOf("Rijksstraatweg 52", "Zonnepark (energiehub)"), window.members.map { it.label })
            assertEquals(listOf("Rijksstraatweg 52", "Solar park (energy hub)"), window.members.map { it.labelEnglish })
        }
    }
}
