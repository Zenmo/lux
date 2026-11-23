package energy.lux.LUX_Demo_Model.woonwijk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.LUX_Demo_Model.AnchorCheck;
import energy.lux.dto.CarrierSelection;
import energy.lux.dto.EnergyCarrier;
import energy.lux.dto.Profiles;
import energy.lux.dto.ProfilesSeries;
import energy.lux.dto.ProfilesStack;
import energy.lux.dto.ProfilesWindow;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.J_EAConversionHeatDeliverySet;
import energy.lux.engine.energyassets.J_EAConversionHeatPump;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.loader.Loader;
import energy.lux.uiservices.charts.Co2Chart;
import energy.lux.uiservices.charts.EnergyCostsChart;
import energy.lux.uiservices.charts.ProfilesChart;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Verifies household HT and LT district heating sliders in the residential demo model.
 */
public class DistrictHeatingSlidersTest {

    @Test
    void enablingDistrictHeatingSlidersAdjustsOtherHeatingSlidersAndSimulatesCleanly() {
        EnergyModel em = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(UserBuilder.getUser())
                .db(new DataReaderWoonwijk())
                .build()
                .loadAndBuild();
        InputCatalog catalog = InputCatalogFactory.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .build()
                .createInputCatalog(em);

        Map<String, Double> initialValues = catalog.currentValues(em, null);
        assertTrue(initialValues.containsKey(HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING));
        assertTrue(initialValues.containsKey(HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING));
        double initialGasPct = initialValues.get(HeatSliderIds.HOUSEHOLD_GAS_BURNER_PCT);
        assertTrue(initialGasPct > 50.0, "residential demo starts predominantly on gas");
        assertEquals(100.0, totalHouseholdHeatingPct(initialValues), 1.0);

        // Raising HT district heating lowers other household heating types while preserving a 100% total.
        catalog.applyValue(em, HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING, 25.0, null);
        Map<String, Double> afterHtValues = catalog.currentValues(em, null);
        assertEquals(25.0, afterHtValues.get(HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING), 1.0);
        assertTrue(afterHtValues.get(HeatSliderIds.HOUSEHOLD_GAS_BURNER_PCT) < initialGasPct);
        assertEquals(100.0, totalHouseholdHeatingPct(afterHtValues), 1.0);

        // Raising LT district heating creates heat-grid heat pumps that share the fallback root heat node.
        catalog.applyValue(em, HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING, 25.0, null);
        Map<String, Double> afterBothValues = catalog.currentValues(em, null);
        assertEquals(25.0, afterBothValues.get(HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING), 1.0);
        assertEquals(100.0, totalHouseholdHeatingPct(afterBothValues), 1.0);

        List<GridNode> heatNodes = em.pop_gridNodes.stream()
                .filter(node -> node.p_energyCarrier == OL_EnergyCarriers.HEAT)
                .toList();
        assertEquals(1, heatNodes.size(), "both district heating types share the fallback heat node");
        GridNode heatGrid = heatNodes.get(0);
        assertSame(OL_HeatNodeType.ROOT, heatGrid.p_heatNodeType);
        assertTrue(heatGrid.v_isSliderHeatGrid);
        assertTrue(em.c_gridNodeExecutionList.contains(heatGrid));
        assertTrue(em.c_gridNodeExecutionListReverse.contains(heatGrid));
        assertNull(heatGrid.acc_annualHeatBalance_kW);

        List<GCHouse> htHouses = housesWithType(em, OL_GridConnectionHeatingType.DISTRICTHEAT);
        List<GCHouse> ltHouses = housesWithType(em, OL_GridConnectionHeatingType.LT_DISTRICTHEAT);
        assertTrue(!htHouses.isEmpty() && !ltHouses.isEmpty());
        for (GCHouse house : htHouses) {
            assertSame(heatGrid, house.p_parentNodeHeat);
            assertTrue(heatGrid.c_connectedGridConnections.contains(house));
            assertTrue(house.c_heatingAssets.stream().anyMatch(J_EAConversionHeatDeliverySet.class::isInstance));
        }
        for (GCHouse house : ltHouses) {
            assertSame(heatGrid, house.p_parentNodeHeat);
            assertTrue(heatGrid.c_connectedGridConnections.contains(house));
            J_EAConversionHeatPump hp = house.c_heatingAssets.stream()
                    .filter(J_EAConversionHeatPump.class::isInstance)
                    .map(J_EAConversionHeatPump.class::cast)
                    .findFirst()
                    .orElse(null);
            assertNotNull(hp);
            assertSame(OL_AmbientTempType.HEAT_GRID, hp.getAmbientTempType());
            assertEquals(em.avgc_data.avgLowTempHeatGridHPCOP(), hp.getCOP(), 1e-9);
        }

        em.f_runRapidSimulation();
        AnchorCheck.assertBalanceCloses("WOONWIJK with HT+LT DH", em);
        assertTrue(em.v_rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.HEAT).getIntegralPos_kWh() > 0);
        assertTrue(heatGrid.acc_annualHeatBalance_kW.getIntegralPos_kWh() > 0);

        // With both HT and LT DH active, CO2, energy costs, and profiles all include external heat without double counting.
        assertTrue(Arrays.stream(Co2Chart.of(em, em.v_rapidRunData).getCarriers().toArray(new energy.lux.dto.Co2CarrierDto[0]))
                .anyMatch(c -> "HEAT".equals(c.getCarrier()) && c.getTotal_kg() != null && c.getTotal_kg() > 0));
        assertTrue(Arrays.stream(EnergyCostsChart.of(em, em.v_rapidRunData, null).getCarriers())
                .anyMatch(c -> "HEAT".equals(c.getCarrier()) && c.getAmounts().getImportCosts().getScenario_eur() > 0));
        Profiles mixedProfiles = ProfilesChart.of(em.v_rapidRunData, em.p_timeParameters, List.of());
        assertTrue(Arrays.stream(mixedProfiles.getCarrierBalances()).anyMatch(b -> b.getCarrier() == EnergyCarrier.HEAT));
        ProfilesStack mixedAllYear = findAllYearStack(mixedProfiles.getWindows()[0]);
        double htSeriesMWh = sumDailyMWh(mixedAllYear, "districtHeatDelivery_kW");
        double ltHeatSeriesMWh = sumDailyMWh(mixedAllYear, EnergyCarrier.HEAT.name());
        assertTrue(htSeriesMWh > 0 && ltHeatSeriesMWh > 0);
        double totalHeatImportMWh = em.v_rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.HEAT).getIntegralPos_MWh();
        assertEquals(totalHeatImportMWh, htSeriesMWh + ltHeatSeriesMWh, 1.0);

        // Lowering HT DH back to 0% leaves only LT DH active, which still appears across all charts.
        catalog.applyValue(em, HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING, 0.0, null);
        em.f_runRapidSimulation();
        AnchorCheck.assertBalanceCloses("WOONWIJK with LT DH only", em);
        assertTrue(Arrays.stream(Co2Chart.of(em, em.v_rapidRunData).getCarriers().toArray(new energy.lux.dto.Co2CarrierDto[0]))
                .anyMatch(c -> "HEAT".equals(c.getCarrier()) && c.getTotal_kg() != null && c.getTotal_kg() > 0));
        assertTrue(Arrays.stream(EnergyCostsChart.of(em, em.v_rapidRunData, null).getCarriers())
                .anyMatch(c -> "HEAT".equals(c.getCarrier()) && c.getAmounts().getImportCosts().getScenario_eur() > 0));
        Profiles ltProfiles = ProfilesChart.of(em.v_rapidRunData, em.p_timeParameters, List.of());
        assertTrue(Arrays.stream(ltProfiles.getCarrierBalances()).anyMatch(b -> b.getCarrier() == EnergyCarrier.HEAT));
        ProfilesStack ltAllYear = findAllYearStack(ltProfiles.getWindows()[0]);
        assertTrue(sumDailyMWh(ltAllYear, EnergyCarrier.HEAT.name()) > 0);

        // Lowering LT slider back disconnects remaining homes cleanly and keeps the simulation balanced.
        catalog.applyValue(em, HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING, 0.0, null);
        assertTrue(heatGrid.c_connectedGridConnections.isEmpty());
        for (GCHouse house : em.Houses) {
            if (house.v_isActive) {
                assertNull(house.p_parentNodeHeat);
                assertNull(house.p_parentNodeHeatID);
            }
        }

        em.f_runRapidSimulation();
        AnchorCheck.assertBalanceCloses("WOONWIJK after resetting HT+LT DH", em);
    }

    private static ProfilesStack findAllYearStack(ProfilesWindow window) {
        return Arrays.stream(window.getStacks())
                .filter(stack -> stack.getCarrier() == CarrierSelection.ALL)
                .findFirst()
                .orElseThrow();
    }

    private static double sumDailyMWh(ProfilesStack stack, String seriesKey) {
        ProfilesSeries match = Arrays.stream(stack.getConsumption().getSeries())
                .filter(series -> seriesKey.equals(series.getKey()))
                .findFirst()
                .orElseThrow();
        return Arrays.stream(match.getKW()).mapToDouble(Double::doubleValue).sum() * 24.0 / 1000.0;
    }

    private static List<GCHouse> housesWithType(EnergyModel em, OL_GridConnectionHeatingType type) {
        return em.Houses.stream()
                .filter(house -> house.v_isActive && house.f_getCurrentHeatingType() == type)
                .toList();
    }

    private static double totalHouseholdHeatingPct(Map<String, Double> values) {
        return values.get(HeatSliderIds.HOUSEHOLD_GAS_BURNER_PCT)
                + values.get(HeatSliderIds.HOUSEHOLD_HEAT_PUMP_PCT)
                + values.get(HeatSliderIds.HOUSEHOLD_HYBRID_HEATPUMP_PCT)
                + values.get(HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING)
                + values.get(HeatSliderIds.HOUSEHOLD_LT_DISTRICT_HEATING);
    }
}
