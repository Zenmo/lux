package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorbatterymanagements;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.BatteryManagementExternalSetpoint;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * AggregatorBatteryManagementCollectiveSelfConsumptionExportRate
 */
public class AggregatorBatteryManagementCollectiveSelfConsumptionExportRate
        implements I_AggregatorBatteryManagement
{
    EnergyCoop energyCoop;

    /**
     * Default constructor
     */
    public AggregatorBatteryManagementCollectiveSelfConsumptionExportRate() {
    }

    public AggregatorBatteryManagementCollectiveSelfConsumptionExportRate(EnergyCoop energyCoop) {
        this.energyCoop = energyCoop;
    }

    public void manageExternalBatterySetpoints(TimeVariables timeVariables) {
        // Get all members that have a battery that is put on the external setpoint mode
        List<GridConnection> memberedGCWithSetpointBatteries = findAll(energyCoop.getMemberGridConnectionsCollectionPointer(), GC -> GC.batteryAsset != null
                && GC.getBatteryManagement() != null
                && GC.getBatteryManagement() instanceof BatteryManagementExternalSetpoint);
        // Determine prefered charge setpoint of the battery, for maximum (collective) selfconsumption
        // (equal to negative or positive balance)
        double collectiveChargeSetpoint_kW = 0;
        for (GridConnection GC : energyCoop.getMemberGridConnectionsCollectionPointer()) {
            double currentBatteryPowerElectric = 0;
            if (memberedGCWithSetpointBatteries.contains(GC)) {
                currentBatteryPowerElectric = GC.currentAssetFlowsMap_kW.get(
                        OL_AssetFlowCategories.batteriesChargingPower_kW
                ) - GC.currentAssetFlowsMap_kW.get(OL_AssetFlowCategories.batteriesDischargingPower_kW);
            }

            collectiveChargeSetpoint_kW -= (GC.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY) - currentBatteryPowerElectric);
        }
        // Initialize iterable gc list
        List<GridConnection> memberedGCWithSetpointBatteriesWithFreeCapacity = new ArrayList<GridConnection>();
        // Only add the gc that have the same direction as net coop charge flow to the gc that will use
        // their battery
        for (GridConnection GC : memberedGCWithSetpointBatteries) {
            double currentBatteryPowerElectric = GC.currentAssetFlowsMap_kW.get(
                    OL_AssetFlowCategories.batteriesChargingPower_kW
            ) - GC.currentAssetFlowsMap_kW.get(OL_AssetFlowCategories.batteriesDischargingPower_kW);

            double balanceFlowGC =
                    GC.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY) - currentBatteryPowerElectric;
            if ((collectiveChargeSetpoint_kW < 0 && -balanceFlowGC < 0)
                    || (collectiveChargeSetpoint_kW > 0 && -balanceFlowGC > 0)) {
                memberedGCWithSetpointBatteriesWithFreeCapacity.add(GC);
            }
        }
        // Initialize variables
        double remainingSumOfChargeSetpoints_kW = collectiveChargeSetpoint_kW;
        double balanceFlowElectricityGC_kW;
        double calculatedChargeSetpointGC_kW;
        double actualChargeSetpointGC_kW;
        List<GridConnection> memberedGCWithSetpointBatteriesNoCapacity = new ArrayList<GridConnection>();
        // Loop until no gc have battery capacity left or the setpoint is reached
        while (Math.abs(remainingSumOfChargeSetpoints_kW) > 0.0001
                && memberedGCWithSetpointBatteriesWithFreeCapacity.size() > 0) {
            memberedGCWithSetpointBatteriesNoCapacity.clear();
            double removedSumOfChargedSetpoints_kW = 0;
            double totalBalanceFlowRemainingGC_kW = 0;
            // Calculate the new combined balance flow, to use for distributing the remaining
            // chargeSetpoint
            for (GridConnection GC : memberedGCWithSetpointBatteriesWithFreeCapacity) {
                double currentBatteryPowerElectric = GC.currentAssetFlowsMap_kW.get(
                        OL_AssetFlowCategories.batteriesChargingPower_kW
                ) - GC.currentAssetFlowsMap_kW.get(OL_AssetFlowCategories.batteriesDischargingPower_kW);
                totalBalanceFlowRemainingGC_kW += (GC.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY) - currentBatteryPowerElectric);
            }
            if (Math.abs(totalBalanceFlowRemainingGC_kW) < 0.0001) {
                traceln(
                        "Warning: totalBalanceFlowRemainingGC is zero, cant distribute any further, nr GC left: "
                        + memberedGCWithSetpointBatteriesWithFreeCapacity.size()
                );
                break;
            }
            // Iterate over the gc that still have space left in their charge capacity or battery storage
            for (GridConnection GC : memberedGCWithSetpointBatteriesWithFreeCapacity) {
                BatteryManagementExternalSetpoint gridConnectionBatteryAlgorithm =
                        (BatteryManagementExternalSetpoint) GC.getBatteryManagement();
                double currentBatteryPowerElectric = GC.currentAssetFlowsMap_kW.get(
                        OL_AssetFlowCategories.batteriesChargingPower_kW
                ) - GC.currentAssetFlowsMap_kW.get(OL_AssetFlowCategories.batteriesDischargingPower_kW);

                balanceFlowElectricityGC_kW = GC.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY) - currentBatteryPowerElectric;
                calculatedChargeSetpointGC_kW = gridConnectionBatteryAlgorithm.getChargeSetpoint_kW()
                        + remainingSumOfChargeSetpoints_kW * (balanceFlowElectricityGC_kW / totalBalanceFlowRemainingGC_kW);
                // First remove setpoint from previous iteration again
                removedSumOfChargedSetpoints_kW -= gridConnectionBatteryAlgorithm.getChargeSetpoint_kW();
                // Set and get new setpoint
                actualChargeSetpointGC_kW = gridConnectionBatteryAlgorithm.setChargeSetpoint_kW(
                        calculatedChargeSetpointGC_kW
                );
                // Add new setpoint to removed setpiont total for this iteration again (netto this is
                // increased by the additional amount compared to last iteration)
                removedSumOfChargedSetpoints_kW += actualChargeSetpointGC_kW;
                // If the actual setpoint that has been returned by the gc is not equal to the required
                // setpoint, it means the gc cant charge/dis charge any further, so remove it from the pool
                if (calculatedChargeSetpointGC_kW != actualChargeSetpointGC_kW) {
                    memberedGCWithSetpointBatteriesNoCapacity.add(GC);
                }
            }
            // Update the remaining pool of GC and to be distributed setpoint_kW
            memberedGCWithSetpointBatteriesWithFreeCapacity.removeAll(memberedGCWithSetpointBatteriesNoCapacity);
            remainingSumOfChargeSetpoints_kW -= removedSumOfChargedSetpoints_kW;
        }
    }

    public void restoreStates() {
        // Nothing to store/reset
    }

    @Override
    public String toString() {
        return super.toString();
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.energyCoop;
    }

    // Store and reset states
    public void storeStatesAndReset() {
        // Nothing to store/reset
    }
}
