package energy.lux.LUX_Demo_Model.woonwijk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.LUX_Demo_Model.AnchorCheck;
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
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;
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

        // Lowering both sliders back disconnects homes cleanly and keeps the simulation balanced.
        catalog.applyValue(em, HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING, 0.0, null);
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
