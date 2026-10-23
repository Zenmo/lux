package energy.lux.dto

import energy.lux.mapper.ResultsBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * What the CAPEX and maintenance type works out where it is read, on made-up amounts: the costs of one asset type over
 * its lifetime, the ticked asset types together, and when the investment the scenario adds is earned back.
 */
class CapexMaintenanceTest {

    private val rounding = 1e-9

    private val solarPanels = CapexMaintenanceAsset(
        asset = CapexMaintenanceAssetType.PHOTOVOLTAIC,
        count = 10.0,
        lifetime_yr = 25.0,
        investment_eur = 10_000.0,
        maintenancePerYear_eurpyr = 100.0,
        currentSituationInvestment_eur = 2_000.0,
        currentSituationMaintenancePerYear_eurpyr = 20.0,
    )
    private val battery = CapexMaintenanceAsset(
        asset = CapexMaintenanceAssetType.STORAGE_ELECTRIC,
        count = 1.0,
        lifetime_yr = 15.0,
        investment_eur = 3_000.0,
        maintenancePerYear_eurpyr = 50.0,
        currentSituationInvestment_eur = 4_500.0,
        currentSituationMaintenancePerYear_eurpyr = 50.0,
    )
    private val capexMaintenance = CapexMaintenance(arrayOf(solarPanels, battery))

    @Test
    fun oneAssetTypeCostsItsInvestmentAtTheStartAndItsMaintenanceInEveryYearAfter() {
        val amounts = solarPanels.amounts

        assertEquals(25.0, amounts.lifetime_yr)
        assertEquals(10_000.0 / 25.0 + 100.0, amounts.costsPerYear_eurpyr!!, rounding)
        assertEquals((10_000.0 / 25.0 + 100.0) * 25.0, amounts.costsOverLifetime_eur!!, rounding)
        assertEquals(26, amounts.yearlyCosts_eur.size)
        assertEquals(10_000.0, amounts.yearlyCosts_eur[0])
        assertEquals(100.0, amounts.yearlyCosts_eur[1])
        assertEquals(10_000.0 + 25 * 100.0, amounts.cumulativeCosts_eur.last(), rounding)
        // A bigger investment is neither good nor bad; higher running costs are.
        assertNull(amounts.investment.changeIsFavourable)
        assertEquals(false, amounts.maintenancePerYear.changeIsFavourable)
    }

    @Test
    fun theTickedAssetTypesAreAddedUpOverTwentyYears() {
        val both = capexMaintenance.tickedAssets(arrayOf(CapexMaintenanceAssetType.PHOTOVOLTAIC, CapexMaintenanceAssetType.STORAGE_ELECTRIC))
        assertEquals(20.0, both.lifetime_yr)
        assertEquals(13_000.0, both.investment.scenario_eur)
        assertEquals(6_500.0, both.investment.currentSituation_eur)
        assertEquals(150.0, both.maintenancePerYear.scenario_eur)
        assertEquals(10_000.0 / 25.0 + 100.0 + 3_000.0 / 15.0 + 50.0, both.costsPerYear_eurpyr!!, rounding)
        assertEquals(21, both.yearlyCosts_eur.size)

        val onlySolar = capexMaintenance.tickedAssets(arrayOf(CapexMaintenanceAssetType.PHOTOVOLTAIC))
        assertEquals(10_000.0, onlySolar.investment.scenario_eur)
        assertEquals(0.0, capexMaintenance.tickedAssets(emptyArray()).investment.scenario_eur)
    }

    @Test
    fun thePaybackCountsOnlyWhatTheScenarioAdds() {
        val payback = paybackOf(capexMaintenance, 1_080.0)!!

        // The battery is cheaper than before: that gives no money back.
        assertEquals(8_000.0, payback.addedInvestment_eur)
        // The saving on energy and connection, less the 80 a year the assets cost more to keep running.
        assertEquals(1_000.0, payback.savingPerYear_eurpyr)
        assertEquals(8.0, payback.paybackTime_yr)
        assertEquals(1_000.0 / 8_000.0, payback.returnPerYear_fr)
        assertEquals((1_000.0 * 20 - 8_000.0) / 8_000.0, payback.returnOverLifetime_fr)
    }

    @Test
    fun theTwoLinesOfTheChartCrossAtThePaybackTime() {
        // A saving that earns the investment back between two whole years.
        val payback = paybackOf(capexMaintenance, 1_180.0)!!
        val time_yr = payback.paybackTime_yr!!
        assertEquals(8_000.0 / 1_100.0, time_yr, rounding)
        val costs = payback.cumulativeAddedCosts_eur
        val saving = payback.cumulativeSaving_eur

        val before = kotlin.math.floor(time_yr).toInt()
        assertTrue(costs[before] > saving[before], "the added costs lead before the payback time")
        assertTrue(costs[before + 1] < saving[before + 1], "the saving leads after it")
        // Both lines are straight after the start, so they meet where the payback time says.
        val costsAtTime = costs[0] + (costs[1] - costs[0]) * time_yr
        val savingAtTime = saving[0] + (saving[1] - saving[0]) * time_yr
        assertEquals(costsAtTime, savingAtTime, 1e-6)
    }

    @Test
    fun withoutACurrentSituationThereIsNothingToEarnBack() {
        val withoutCurrentSituation = CapexMaintenance(arrayOf(solarPanels.copy(currentSituationInvestment_eur = null, currentSituationMaintenancePerYear_eurpyr = null)))

        assertNull(paybackOf(withoutCurrentSituation, null))
        assertNull(withoutCurrentSituation.tickedAssets(arrayOf(CapexMaintenanceAssetType.PHOTOVOLTAIC)).investment.currentSituation_eur)
    }

    private fun paybackOf(capexMaintenance: CapexMaintenance, saving_eurpyr: Double?): CapexMaintenancePayback? {
        val total = ResultsBuilder().totalCostsDto(null, EnergyCosts(), capexMaintenance, saving_eurpyr)
        return TotalCosts(savingOnEnergyAndConnection_eurpyr = total.savingOnEnergyAndConnection_eurpyr, addedInvestment_eur = total.addedInvestment_eur, addedMaintenancePerYear_eurpyr = total.addedMaintenancePerYear_eurpyr).payback
    }
}
