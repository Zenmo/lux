package energy.lux.service

import energy.lux.dto.CarrierSelection
import energy.lux.dto.EnergyCarrier
import energy.lux.dto.ProfilesPeriod
import energy.lux.dto.ProfilesSeries
import energy.lux.engine.EnergyModel
import energy.lux.engine.J_ProfilePointer
import energy.lux.engine.dataclasses.J_AVGC_Economic_data
import energy.lux.engine.dataclasses.J_AVGC_data
import energy.lux.engine.dataclasses.J_AssetsMetaData
import energy.lux.engine.dataclasses.J_RapidRunData
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.optionlists.OL_AssetFlowCategories
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.engine.optionlists.OL_ProfileUnits
import energy.lux.uiservices.charts.Co2Chart
import energy.lux.uiservices.charts.EnergyCostsChart
import energy.lux.uiservices.charts.ProfilesChart
import java.util.EnumSet
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Verifies that external heat-network exchange without HT delivery-set flows appears in CO2,
 * energy costs, and profile carrier/all-carrier charts without double-counting when HT and LT
 * district heating coexist.
 */
class DistrictHeatingChartsTest {

    private val timeParametersFullYear = J_TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2)
    private val timeParametersFixedWeeks = J_TimeParameters(1.0, 2023, 0.0, 8760.0, 14, 180)

    private fun testModel(timeParameters: J_TimeParameters = timeParametersFullYear): EnergyModel {
        val em = EnergyModel()
        em.p_timeParameters = timeParameters
        em.pp_CO2EmissionFactorElectricityImport_kgpkWh =
            J_ProfilePointer("co2_el", doubleArrayOf(0.4), 1.0, 0.0, OL_ProfileUnits.CO2EMISSION_KGPKWH)
        em.pp_dayAheadElectricityPricing_eurpMWh =
            J_ProfilePointer("price_el", doubleArrayOf(85.0), 1.0, 0.0, OL_ProfileUnits.PRICE_EURPMWH)

        val economic = J_AVGC_Economic_data()
        economic.setVAT_energy_fr(0.21)
        economic.setMap_avgCostOfEnergyCarrier_eurpkWh(
            mapOf(
                OL_EnergyCarriers.ELECTRICITY to 0.085,
                OL_EnergyCarriers.HEAT to 0.16,
            ),
        )
        economic.setMap_energyTaxesECImport_eurpkWh(
            mapOf(
                OL_EnergyCarriers.ELECTRICITY to 0.0,
                OL_EnergyCarriers.HEAT to 0.0,
            ),
        )
        economic.setMap_bracketDependentEnergyTaxesECImport_eurpkWh(emptyMap())
        em.avgc_data = J_AVGC_data.builder()
            .map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh(
                mapOf(
                    OL_EnergyCarriers.ELECTRICITY to 0.35,
                    OL_EnergyCarriers.HEAT to 0.10,
                ),
            )
            .economicAVGC(economic)
            .build()
        return em
    }

    private fun buildRapidRunData(
        timeParameters: J_TimeParameters,
        saveFullYear: Boolean,
        withDeliverySetFlow: Boolean,
        htHeatPerHour_kW: Double,
        ltHeatPerHour_kW: Double,
        elPerHour_kW: Double = 2.0,
    ): J_RapidRunData {
        val data = J_RapidRunData(timeParameters, saveFullYear)
        data.assetsMetaData = J_AssetsMetaData()
        val carriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.HEAT)
        val flows = EnumSet.of(OL_AssetFlowCategories.heatPumpElectricityConsumption_kW)
        if (withDeliverySetFlow) {
            flows.add(OL_AssetFlowCategories.districtHeatDelivery_kW)
        }
        data.initializeAccumulators(carriers, carriers, EnumSet.of(OL_EnergyCarriers.ELECTRICITY), flows)

        val totalHours = timeParameters.runDuration_h.toInt()
        val totalEl = data.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY)
        val totalHeat = data.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.HEAT)
        val hpEl = data.am_assetFlowsAccumulators_kW.get(OL_AssetFlowCategories.heatPumpElectricityConsumption_kW)
        val dhFlow = data.am_assetFlowsAccumulators_kW.get(OL_AssetFlowCategories.districtHeatDelivery_kW)

        for (acc in listOfNotNull(totalEl, totalHeat, hpEl, dhFlow)) {
            acc.setTimeStep_h(1.0)
        }
        for (h in 0 until totalHours) {
            totalEl?.addStep(elPerHour_kW)
            hpEl?.addStep(elPerHour_kW)
            totalHeat?.addStep(htHeatPerHour_kW + ltHeatPerHour_kW)
            dhFlow?.addStep(htHeatPerHour_kW)
        }
        if (!saveFullYear) {
            for (weekMap in listOf(
                data.am_summerWeekBalanceAccumulators_kW,
                data.am_winterWeekBalanceAccumulators_kW,
            )) {
                val weekEl = weekMap.get(OL_EnergyCarriers.ELECTRICITY)
                val weekHeat = weekMap.get(OL_EnergyCarriers.HEAT)
                weekEl?.setTimeStep_h(1.0)
                weekHeat?.setTimeStep_h(1.0)
                for (h in 0 until 168) {
                    weekEl?.addStep(elPerHour_kW)
                    weekHeat?.addStep(htHeatPerHour_kW + ltHeatPerHour_kW)
                }
            }
            for (weekFlowMap in listOf(data.am_assetFlowsSummerWeek_kW, data.am_assetFlowsWinterWeek_kW)) {
                val weekHp = weekFlowMap.get(OL_AssetFlowCategories.heatPumpElectricityConsumption_kW)
                val weekDh = weekFlowMap.get(OL_AssetFlowCategories.districtHeatDelivery_kW)
                weekHp?.setTimeStep_h(1.0)
                weekDh?.setTimeStep_h(1.0)
                for (h in 0 until 168) {
                    weekHp?.addStep(elPerHour_kW)
                    weekDh?.addStep(htHeatPerHour_kW)
                }
            }
        }
        return data
    }

    @Test
    fun internalHeatingNoiseDoesNotTriggerHeatCarrierCharts() {
        val em = testModel()
        val data = buildRapidRunData(
            timeParametersFullYear,
            saveFullYear = true,
            withDeliverySetFlow = false,
            htHeatPerHour_kW = 0.0,
            ltHeatPerHour_kW = 1e-12,
        )

        val co2 = Co2Chart.of(em, data)
        val costs = EnergyCostsChart.of(em, data, null)
        val profiles = ProfilesChart.of(data, timeParametersFullYear, emptyList())

        assertFalse(co2.carriers.any { it.carrier == "HEAT" })
        assertFalse(costs.carriers.any { it.carrier == "HEAT" })
        assertFalse(profiles.carrierBalances.any { it.carrier == EnergyCarrier.HEAT })
        for (window in profiles.windows) {
            assertTrue(window.stacks.none { it.carrier == CarrierSelection.ALL })
        }
    }

    @Test
    fun ltDistrictHeatingAppearsInCo2CostsAndAllProfilesWindows() {
        val em = testModel()
        val ltOnly = buildRapidRunData(
            timeParametersFullYear,
            saveFullYear = true,
            withDeliverySetFlow = false,
            htHeatPerHour_kW = 0.0,
            ltHeatPerHour_kW = 8.0,
        )

        val co2 = Co2Chart.of(em, ltOnly)
        val heatCo2 = co2.carriers.single { it.carrier == "HEAT" }
        // 168 hours * 8 kW = 1344 kWh * 0.10 kg/kWh = 134.4 kg CO2
        assertEquals(134.4, heatCo2.total_kg!!, 1e-6)

        val costs = EnergyCostsChart.of(em, ltOnly, null)
        val heatCosts = costs.carriers.single { it.carrier == "HEAT" }
        // 1344 kWh * 0.16 EUR/kWh = 215.04 EUR
        assertEquals(215.04, heatCosts.amounts.importCosts.scenario_eur!!, 1e-6)

        val profiles = ProfilesChart.of(ltOnly, timeParametersFullYear, emptyList())
        assertTrue(profiles.carrierBalances.any { it.carrier == EnergyCarrier.HEAT })
        for (window in profiles.windows) {
            val allStack = window.stacks.single { it.carrier == CarrierSelection.ALL }
            val heatSeries = allStack.consumption.series.filterIsInstance<ProfilesSeries.Carrier>()
                .single { it.carrier == EnergyCarrier.HEAT }
            assertTrue(heatSeries.kW.all { kotlin.math.abs(it - 8.0) < 1e-6 }, "Expected 8.0 kW HEAT in ${window.period}")
        }
    }

    @Test
    fun fixedWeekProfilesExposeLtHeatAndMixedHtPlusLtDoesNotDoubleCount() {
        val em = testModel(timeParametersFixedWeeks)
        val mixed = buildRapidRunData(
            timeParametersFixedWeeks,
            saveFullYear = false,
            withDeliverySetFlow = true,
            htHeatPerHour_kW = 5.0,
            ltHeatPerHour_kW = 8.0,
        )

        val profiles = ProfilesChart.of(mixed, timeParametersFixedWeeks, emptyList())
        assertTrue(profiles.carrierBalances.any { it.carrier == EnergyCarrier.HEAT })

        val fixedPeriods = setOf(
            ProfilesPeriod.YEAR,
            ProfilesPeriod.SUMMER_WEEK,
            ProfilesPeriod.WINTER_WEEK,
            ProfilesPeriod.SUMMER_DAY,
            ProfilesPeriod.WINTER_DAY,
        )
        assertEquals(fixedPeriods, profiles.windows.map { it.period }.toSet())

        for (window in profiles.windows) {
            val allStack = window.stacks.single { it.carrier == CarrierSelection.ALL }
            val dhSeries = allStack.consumption.series.filterIsInstance<ProfilesSeries.Device>()
                .single { it.key == "districtHeatDelivery_kW" }
            val ltHeatSeries = allStack.consumption.series.filterIsInstance<ProfilesSeries.Carrier>()
                .single { it.carrier == EnergyCarrier.HEAT }
            assertEquals(5.0, dhSeries.kW.first(), 1e-6)
            assertEquals(8.0, ltHeatSeries.kW.first(), 1e-6)
        }
    }
}
