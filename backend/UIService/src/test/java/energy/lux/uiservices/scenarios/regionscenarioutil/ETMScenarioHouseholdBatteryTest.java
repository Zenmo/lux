package energy.lux.uiservices.scenarios.regionscenarioutil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** Home batteries take their power and storage per battery from the ETM, not from the AVGC defaults. */
class ETMScenarioHouseholdBatteryTest {

    @Test
    void powerAndStoragePerBatteryComeFromTheEtm() {
        // Drechtsteden 2050 (ETM scenario 1493537): 0.005 MW per battery, volume 4 hours.
        ETMScenarioData etm = ETMScenarioData.builder().households_flexibility_p2p_electricity_output_capacity_MW(0.005).volume_of_households_flexibility_p2p_electricity_h(4.0).build();

        assertEquals(5.0, etm.getHouseholdBatteryPower_kW(), 1e-9);
        assertEquals(20.0, etm.getHouseholdBatteryStorage_kWh(), 1e-9);

        // 100% penetration of 159,730 future residences gives the ETM node totals: 798.65 MW and 3,194.6 MWh.
        double batteries = 159_730;
        assertEquals(798.65, batteries * etm.getHouseholdBatteryPower_kW() / 1000, 1e-6);
        assertEquals(3194.6, batteries * etm.getHouseholdBatteryStorage_kWh() / 1000, 1e-6);
    }

    @Test
    void missingEtmValuesGiveAnError() {
        ETMScenarioData noPower = ETMScenarioData.builder().volume_of_households_flexibility_p2p_electricity_h(4.0).build();
        assertThrows(IllegalStateException.class, noPower::getHouseholdBatteryPower_kW);

        ETMScenarioData noVolume = ETMScenarioData.builder().households_flexibility_p2p_electricity_output_capacity_MW(0.005).build();
        assertThrows(IllegalStateException.class, noVolume::getHouseholdBatteryStorage_kWh);
    }
}
