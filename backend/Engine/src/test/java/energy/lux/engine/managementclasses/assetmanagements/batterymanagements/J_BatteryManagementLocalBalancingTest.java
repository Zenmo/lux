package energy.lux.engine.managementclasses.assetmanagements.batterymanagements;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import org.junit.jupiter.api.Test;

/**
 * With the default settings, local balancing pulls the battery towards half full at a fifth of its capacity per hour
 * for each unit of state of charge it is away from that.
 */
class J_BatteryManagementLocalBalancingTest {
    private static final double storageCapacity_kWh = 100.0;
    private static final double chargeCapacity_kW = 50.0;
    private static final double defaultFeedbackGain_ph = 0.2;

    private final J_TimeParameters timeParameters = new J_TimeParameters(0.25, 2023, 0.0, 8760.0, 18, 49);
    private final EnergyModel energyModel = new EnergyModel();

    @Test
    void aBatteryBelowHalfFullChargesTowardsIt() {
        energyModel.p_timeParameters = timeParameters;
        energyModel.p_timeVariables = new J_TimeVariables(0, timeParameters);

        double chargingAtHalfFull_kW = chargingPowerAt(0.5);
        double chargingAtFifthFull_kW = chargingPowerAt(0.2);

        // Both connections see the same load, so only the pull towards half full differs.
        assertEquals((0.5 - 0.2) * storageCapacity_kWh * defaultFeedbackGain_ph,
                chargingAtFifthFull_kW - chargingAtHalfFull_kW, 1e-9);
    }

    private double chargingPowerAt(double stateOfCharge_fr) {
        GCUtility connection = new GCUtility();
        connection.energyModel = energyModel;
        connection.p_gridConnectionID = "battery at " + stateOfCharge_fr;
        connection.onCreate();
        connection.v_liveConnectionMetaData.setCapacities_kW(1000.0, 1000.0, 1000.0);
        new J_EAStorageElectric(connection, chargeCapacity_kW, storageCapacity_kWh, 0.9, stateOfCharge_fr, timeParameters);

        new J_BatteryManagementLocalBalancing(connection, timeParameters).manageBattery(energyModel.p_timeVariables);

        return batteryFlow_kW(connection);
    }

    private static double batteryFlow_kW(GridConnection connection) {
        return connection.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY);
    }
}
