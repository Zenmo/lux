package energy.lux.uiservices.charts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.EnergyCostAmounts;
import energy.lux.dto.EnergyCostCarrier;
import energy.lux.dto.EnergyCostVat;
import energy.lux.dto.EnergyCosts;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_AVGC_Economic_data;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.dataclasses.J_AssetsMetaData;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Heat in the energy costs chart: a house that a heat grid delivers to pays for its heat, and the heat plant
 * that delivers into the heat grid earns the same price for it. Added up, heat sold inside the area nets out.
 */
public class EnergyCostsChartHeatTest {
    private static final J_TimeParameters TIME_PARAMETERS = new J_TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2);
    private static final double HEAT_PRICE_eurpkWh = 0.15;
    private static final double HEAT_kW = 10.0;
    private static final double HEAT_IN_A_WEEK_kWh = HEAT_kW * 168;

    @Test
    void aHeatPlantEarnsTheHeatPriceForTheHeatItDeliversIntoTheHeatGrid() {
        EnergyModel energyModel = energyModel();
        GCDistrictHeating plant = energyModel.add_DistrictHeatingSystems();
        weekOf(plant, EnumSet.noneOf(OL_AssetFlowCategories.class), -HEAT_kW);

        EnergyCostAmounts heat = heatOf(EnergyCostsChart.of(energyModel, plant.v_rapidRunData, null));

        assertEquals(HEAT_PRICE_eurpkWh * HEAT_IN_A_WEEK_kWh, heat.getExportRevenue().getScenario_eur(), 1e-9);
        assertEquals(0.0, heat.getImportCosts().getScenario_eur(), 0.0);
    }

    @Test
    void heatSoldInsideTheAreaNetsOut() {
        EnergyModel energyModel = energyModel();
        GCDistrictHeating plant = energyModel.add_DistrictHeatingSystems();
        weekOf(plant, EnumSet.noneOf(OL_AssetFlowCategories.class), -HEAT_kW);
        GCHouse house = energyModel.add_Houses();
        weekOf(house, EnumSet.of(OL_AssetFlowCategories.districtHeatDelivery_kW), HEAT_kW);

        EnergyCostAmounts heat = heatOf(EnergyCostsChart.ofConnections(energyModel, List.of(plant, house), false));

        assertEquals(HEAT_PRICE_eurpkWh * HEAT_IN_A_WEEK_kWh, heat.getImportCosts().getScenario_eur(), 1e-9);
        assertEquals(HEAT_PRICE_eurpkWh * HEAT_IN_A_WEEK_kWh, heat.getExportRevenue().getScenario_eur(), 1e-9);
        assertEquals(0.0, heat.getNetCosts().getScenario_eur(), 1e-9);
    }

    @Test
    void withoutAHeatGridHeatHasNoCosts() {
        EnergyModel energyModel = energyModel();
        GCHouse house = energyModel.add_Houses();
        weekOf(house, EnumSet.noneOf(OL_AssetFlowCategories.class), HEAT_kW);

        EnergyCosts chart = EnergyCostsChart.of(energyModel, house.v_rapidRunData, null);

        assertTrue(Arrays.stream(chart.variant(EnergyCostVat.EXCLUDING_VAT).getCarriers()).noneMatch(carrier -> carrier.getCarrier().equals("HEAT")));
    }

    private static EnergyModel energyModel() {
        J_AVGC_Economic_data economicData = new J_AVGC_Economic_data();
        economicData.setMap_avgCostOfEnergyCarrier_eurpkWh(Map.of(OL_EnergyCarriers.HEAT, HEAT_PRICE_eurpkWh));
        economicData.setMap_energyTaxesECImport_eurpkWh(Map.of(OL_EnergyCarriers.HEAT, 0.0));
        economicData.setMap_bracketDependentEnergyTaxesECImport_eurpkWh(Map.of());
        economicData.setVAT_energy_fr(0.21);
        EnergyModel energyModel = new EnergyModel();
        energyModel.p_timeParameters = TIME_PARAMETERS;
        energyModel.avgc_data = J_AVGC_data.builder().economicAVGC(economicData).build();
        return energyModel;
    }

    /** A week of results with a steady heat balance: + taken from the heat grid, - delivered into it. */
    private static void weekOf(GridConnection connection, EnumSet<OL_AssetFlowCategories> assetFlows, double heatBalance_kW) {
        J_RapidRunData results = new J_RapidRunData(TIME_PARAMETERS, false);
        results.assetsMetaData = new J_AssetsMetaData(connection);
        EnumSet<OL_EnergyCarriers> heat = EnumSet.of(OL_EnergyCarriers.HEAT);
        results.initializeAccumulators(heat, heat, heat, assetFlows);
        ZeroAccumulator balance = results.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.HEAT);
        for (int hour = 0; hour < 168; hour++) {
            balance.setTimeStep_h(1.0);
            balance.addStep(heatBalance_kW);
        }
        connection.v_rapidRunData = results;
        connection.v_isActive = true;
    }

    private static EnergyCostAmounts heatOf(EnergyCosts chart) {
        return Arrays.stream(chart.variant(EnergyCostVat.EXCLUDING_VAT).getCarriers())
                .filter(carrier -> carrier.getCarrier().equals("HEAT"))
                .findFirst()
                .map(EnergyCostCarrier::getAmounts)
                .orElseThrow(() -> new AssertionError("the chart has no heat"));
    }
}
