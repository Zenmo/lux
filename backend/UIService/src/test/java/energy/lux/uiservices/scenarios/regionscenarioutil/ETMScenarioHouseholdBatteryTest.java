package energy.lux.uiservices.scenarios.regionscenarioutil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.uiservices.engineinterfaces.electricity.region.RegionHouseholdBatteriesSlider;
import org.junit.jupiter.api.Test;

/** In ETM scenarios home batteries take their size from the ETM; the region slider follows the size of the neighbourhood. */
class ETMScenarioHouseholdBatteryTest {

    // Drechtsteden 2050 (ETM scenario 1493537): 0.005 MW per battery, volume 4 hours.
    private static final ETMScenarioData ETM = ETMScenarioData.builder().households_flexibility_p2p_electricity_output_capacity_MW(0.005).volume_of_households_flexibility_p2p_electricity_h(4.0).build();

    @Test
    void powerAndStoragePerBatteryComeFromTheEtm() {
        assertEquals(5.0, ETM.getHouseholdBatteryPower_kW(), 1e-9);
        assertEquals(20.0, ETM.getHouseholdBatteryStorage_kWh(), 1e-9);

        // 100% penetration of 159,730 future residences gives the ETM node totals: 798.65 MW and 3,194.6 MWh.
        double batteries = 159_730;
        assertEquals(798.65, batteries * ETM.getHouseholdBatteryPower_kW() / 1000, 1e-6);
        assertEquals(3194.6, batteries * ETM.getHouseholdBatteryStorage_kWh() / 1000, 1e-6);
    }

    @Test
    void missingEtmValuesGiveAnError() {
        ETMScenarioData noPower = ETMScenarioData.builder().volume_of_households_flexibility_p2p_electricity_h(4.0).build();
        assertThrows(IllegalStateException.class, noPower::getHouseholdBatteryPower_kW);

        ETMScenarioData noVolume = ETMScenarioData.builder().households_flexibility_p2p_electricity_output_capacity_MW(0.005).build();
        assertThrows(IllegalStateException.class, noVolume::getHouseholdBatteryStorage_kWh);
    }

    @Test
    void sliderUsesTheBatterySizeOfTheNeighbourhood() {
        GCNeighborhood nbh = new GCNeighborhood();
        nbh.numberOfHouseholds = 1000;
        nbh.batteryStoragePerHousehold_kWh = 20;
        nbh.batteryPowerPerHousehold_kW = 5;

        // 300 batteries of 20 kWh: 30% of the households, not 40% as with 15 kWh batteries.
        nbh.householdsWithBattery_pct = RegionHouseholdBatteriesSlider.householdsWithBattery_pct(nbh, 6000);
        assertEquals(30.0, nbh.householdsWithBattery_pct, 1e-9);
        assertEquals(6000.0, RegionHouseholdBatteriesSlider.householdBatteryCapacity_kWh(nbh), 1e-9);
        assertEquals(1500.0, RegionHouseholdBatteriesSlider.householdBatteryPower_kW(nbh), 1e-9);
    }

    @Test
    void neighbourhoodWithoutBatterySizeGivesAnError() {
        GCNeighborhood nbh = new GCNeighborhood();
        nbh.numberOfHouseholds = 1000;
        assertThrows(IllegalStateException.class, () -> RegionHouseholdBatteriesSlider.householdsWithBattery_pct(nbh, 6000));
    }
}
