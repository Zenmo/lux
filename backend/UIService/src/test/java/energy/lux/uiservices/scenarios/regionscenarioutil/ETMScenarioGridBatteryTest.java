package energy.lux.uiservices.scenarios.regionscenarioutil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.optionlists.OL_BatteryOperationMode;
import java.util.List;
import org.junit.jupiter.api.Test;

/** MV and flow batteries come from the ETM with their own power, storage and steering. */
class ETMScenarioGridBatteryTest {

    // Drechtsteden C (v2 KM), ETM scenario 1511321: MV 719 MW x 8 h, flow 96 MW x 18 h, both steered on a forecast.
    private static ETMScenarioData.ETMScenarioDataBuilder<?, ?> drechtstedenC() {
        return ETMScenarioData.builder()
                .capacity_of_energy_flexibility_mv_batteries_electricity_MW(719)
                .volume_of_energy_flexibility_mv_batteries_electricity_h(8)
                .settings_enable_storage_optimisation_energy_flexibility_mv_batteries_electricity(1)
                .capacity_of_energy_flexibility_flow_batteries_electricity_MW(96)
                .volume_of_energy_flexibility_flow_batteries_electricity_h(18)
                .settings_enable_storage_optimisation_energy_flexibility_flow_batteries_electricity(1);
    }

    private static GCNeighborhood neighborhood(int households) {
        GCNeighborhood nbh = new GCNeighborhood();
        nbh.p_nbHouseholds = households;
        return nbh;
    }

    @Test
    void powerAndStorageComeFromTheEtm() {
        ETMScenarioData etm = drechtstedenC().build();

        assertEquals(719_000, etm.getMVBatteryPower_kW(), 1e-6);
        assertEquals(5_752_000, etm.getMVBatteryStorage_kWh(), 1e-6);
        assertEquals(96_000, etm.getFlowBatteryPower_kW(), 1e-6);
        assertEquals(1_728_000, etm.getFlowBatteryStorage_kWh(), 1e-6);
    }

    @Test
    void batteriesAreDividedByShareOfHouseholdsWithTheirOwnPower() {
        ETMScenarioData etm = drechtstedenC().build();
        GCNeighborhood small = neighborhood(1_000);
        GCNeighborhood large = neighborhood(3_000);
        List<GCNeighborhood> scope = List.of(small, large);

        GCNBHScenarioSettings settings = ETMScenarioSettingsBuilder.withGridBatteries(GCNBHScenarioSettings.builder(), small, scope, etm).build();

        assertEquals(719_000 / 4.0, settings.gridBatteryPower_kW(), 1e-6);
        assertEquals(5_752_000 / 4.0, settings.gridBatteryCapacity_kWh(), 1e-6);
        assertEquals(OL_BatteryOperationMode.LOCAL_BALANCING, settings.gridBatteryOperationMode());
        assertEquals(96_000 / 4.0, settings.flowBatteryPower_kW(), 1e-6);
        assertEquals(1_728_000 / 4.0, settings.flowBatteryCapacity_kWh(), 1e-6);
        assertEquals(OL_BatteryOperationMode.LOCAL_BALANCING, settings.flowBatteryOperationMode());
    }

    @Test
    void steeringOnPriceGivesPriceMode() {
        // Drechtsteden Centraal (old), ETM scenario 1478887: MV batteries on price, flow batteries on a forecast.
        ETMScenarioData etm = drechtstedenC().capacity_of_energy_flexibility_mv_batteries_electricity_MW(210.95).settings_enable_storage_optimisation_energy_flexibility_mv_batteries_electricity(0).build();
        GCNeighborhood nbh = neighborhood(1_000);

        GCNBHScenarioSettings settings = ETMScenarioSettingsBuilder.withGridBatteries(GCNBHScenarioSettings.builder(), nbh, List.of(nbh), etm).build();

        assertEquals(OL_BatteryOperationMode.PRICE, settings.gridBatteryOperationMode());
        assertEquals(OL_BatteryOperationMode.LOCAL_BALANCING, settings.flowBatteryOperationMode());
    }

    @Test
    void withoutMVBatteriesTheNeighbourhoodBatteryStillFollowsTheEtmSteering() {
        ETMScenarioData onForecast = drechtstedenC().capacity_of_energy_flexibility_mv_batteries_electricity_MW(0).build();
        ETMScenarioData onPrice = onForecast.toBuilder().settings_enable_storage_optimisation_energy_flexibility_mv_batteries_electricity(0).build();
        GCNeighborhood nbh = neighborhood(1_000);

        GCNBHScenarioSettings settings = ETMScenarioSettingsBuilder.withGridBatteries(GCNBHScenarioSettings.builder(), nbh, List.of(nbh), onForecast).build();

        assertEquals(0, settings.gridBatteryPower_kW(), 1e-9);
        assertEquals(0, settings.gridBatteryCapacity_kWh(), 1e-9);
        assertEquals(OL_BatteryOperationMode.LOCAL_BALANCING, settings.gridBatteryOperationMode());
        assertEquals(OL_BatteryOperationMode.PRICE, ETMScenarioSettingsBuilder.withGridBatteries(GCNBHScenarioSettings.builder(), nbh, List.of(nbh), onPrice).build().gridBatteryOperationMode());
    }

    @Test
    void missingEtmValuesGiveAnError() {
        assertThrows(IllegalStateException.class, () -> drechtstedenC().capacity_of_energy_flexibility_mv_batteries_electricity_MW(Double.NaN).build().getMVBatteryPower_kW());
        assertThrows(IllegalStateException.class, () -> drechtstedenC().volume_of_energy_flexibility_mv_batteries_electricity_h(Double.NaN).build().getMVBatteryStorage_kWh());
        assertThrows(IllegalStateException.class, () -> drechtstedenC().settings_enable_storage_optimisation_energy_flexibility_mv_batteries_electricity(Double.NaN).build().mvBatteriesUseForecast());
        assertThrows(IllegalStateException.class, () -> drechtstedenC().capacity_of_energy_flexibility_flow_batteries_electricity_MW(Double.NaN).build().getFlowBatteryPower_kW());
        assertThrows(IllegalStateException.class, () -> drechtstedenC().volume_of_energy_flexibility_flow_batteries_electricity_h(Double.NaN).build().getFlowBatteryStorage_kWh());
        assertThrows(IllegalStateException.class, () -> drechtstedenC().settings_enable_storage_optimisation_energy_flexibility_flow_batteries_electricity(0.5).build().flowBatteriesUseForecast());
        // An ETM scenario that could not be read has no values at all.
        assertThrows(IllegalStateException.class, () -> ETMScenarioData.builder().build().getMVBatteryPower_kW());
    }
}
