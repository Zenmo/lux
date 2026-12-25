package energy.lux.engine.managementclasses.assetmanagements.batterymanagements;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * BatteryManagementPeakShavingForecastGrid
 */
public class BatteryManagementPeakShavingForecast implements I_BatteryManagement {
    /**
     * This number is here for model snapshot storing purpose<br>
     * It needs to be changed when this class gets changed
     */
    private static final long serialVersionUID = 1L;
    private double[] batteryChargingSchedule_kW = new double[96];
    private GridConnection parentGC;
    private Agent target = parentGC;
    private OL_ResultScope targetType = OL_ResultScope.GRIDCONNECTION;
    List<GridConnection> c_targetGridConnections = new ArrayList<GridConnection>();
    Map<String, I_HeatingAsset> heatingAssets = new HashMap<>();
    // Maps GridConnectionID to heatingAsset
    private TimeParameters timeParameters;
    // Stored
    private double[] storedBatteryChargingSchedule_kW;

    public BatteryManagementPeakShavingForecast() {
    }

    public BatteryManagementPeakShavingForecast(GridConnection parentGC, TimeParameters timeParameters) {
        this.parentGC = parentGC;
        this.timeParameters = timeParameters;
        if (parentGC instanceof GCGridBattery) {
            this.setTarget(null);
        } else {
            this.setTarget(parentGC);
        }
        this.initializeAssets();
    }

    public void initializeAssets() {
        // This management is not able to forecast other flex assets. The only exception is a heating
        // asset that follows a profile.
        heatingAssets.clear();
        for (GridConnection gc : c_targetGridConnections) {
            EAFlex heatingAsset = null;
            for (EAFlex flexAsset : gc.c_flexAssets) {
                if (flexAsset == parentGC.p_batteryAsset) {
                    continue;
                } else if (flexAsset instanceof I_HeatingAsset && heatingAsset == null) {
                    heatingAsset = flexAsset;
                    heatingAssets.put(gc.p_gridConnectionID, (I_HeatingAsset) heatingAsset);
                } else {
                    throw new RuntimeException(
                            "BatteryManagementPeakShavingForecast does not support other flex assets, multiple flex assets found in GC: "
                            + gc.p_gridConnectionID
                    );
                }
            }
        }
    }

    public void manageBattery(TimeVariables timeVariables) {
        if (parentGC.p_batteryAsset != null && parentGC.p_batteryAsset.getStorageCapacity_kWh() > 0) {
            if (this.target == null) {
                parentGC.updateFlexAssetFlows(parentGC.p_batteryAsset, 0.0, timeVariables);
                return;
            }
            int index = roundToInt(timeVariables.getTimeOfDay_h() / timeParameters.getTimeStep_h());
            if (index == 0) {
                this.batteryChargingSchedule_kW = this.calculateBatteryChargingSchedule(timeVariables);
            }
            parentGC.updateFlexAssetFlows(
                    parentGC.p_batteryAsset,
                    this.batteryChargingSchedule_kW[index] / parentGC.p_batteryAsset.getCapacityElectric_kW(),
                    timeVariables
            );
        }
    }

    public void setTarget(Agent agent) {
        if (agent == null) {
            target = null;
            this.targetType = null;
        } else if (agent == this.parentGC) {
            target = agent;
            this.targetType = OL_ResultScope.GRIDCONNECTION;
            c_targetGridConnections = new ArrayList<GridConnection>();
            c_targetGridConnections.add((GridConnection) target);
        } else if (agent instanceof GridNode) {
            target = agent;
            this.targetType = OL_ResultScope.GRIDNODE;
            c_targetGridConnections = new ArrayList<GridConnection>(((GridNode) target)
                .getAllLowerLevelConnectedGridConnections()
            );
        } else if (agent instanceof EnergyCoop) {
            target = agent;
            this.targetType = OL_ResultScope.ENERGYCOOP;
            c_targetGridConnections = new ArrayList<GridConnection>(((EnergyCoop) target)
                .getAllChildMemberGridConnections()
            );
        } else {
            throw new RuntimeException("Not able to set " + agent + " as a target for BatteryPeakShaving");
        }
        this.initializeAssets();
    }

    public void restoreStates() {
        this.batteryChargingSchedule_kW = this.storedBatteryChargingSchedule_kW;
    }

    @Override
    public String toString() {
        return "parentGC: "
                + parentGC
                + ", target: "
                + target
                + ", c_targetGridConnections: "
                + c_targetGridConnections;
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.parentGC;
    }

    // Store and reset states
    public void storeStatesAndReset() {
        this.storedBatteryChargingSchedule_kW = batteryChargingSchedule_kW;
        this.batteryChargingSchedule_kW = new double[batteryChargingSchedule_kW.length];
    }

    /*
   * This method creates a 24 hour electricity load forecast based on all fixed profiles, including possible heating demand
   */
    private double[] getNettoBalanceForecast_kW(TimeVariables timeVariables) {
        double[] nettoBalanceTotal_kW = new double[roundToInt(24 / timeParameters.getTimeStep_h())];
        double timeAtStartForecast_h = timeVariables.getT_h();
        int indexAtStartForecast = roundToInt(timeAtStartForecast_h / timeParameters.getTimeStep_h());

        List<EAProfile> electricityProfiles = new ArrayList<>();
        // Key = GC ID. Because the heating asset is relevant this is stored
        Map<String, List<EAProfile>> // Key = GC ID. Because the heating asset is relevant this is stored
        heatProfiles = new HashMap<>();
        // seperately for each GC
        for (GridConnection gc : c_targetGridConnections) {
            electricityProfiles.addAll(
                    findAll(gc.c_profileAssets, j_ea -> j_ea.getEnergyCarrier() == OL_EnergyCarriers.ELECTRICITY)
            );
            List<EAProfile> heatDemandProfiles = new ArrayList<>();
            heatDemandProfiles.addAll(findAll(gc.c_profileAssets, j_ea -> j_ea.getEnergyCarrier() == OL_EnergyCarriers.HEAT));
            heatProfiles.put(gc.p_gridConnectionID, heatDemandProfiles);
        }

        for (EAProfile profile : electricityProfiles) {
            double scalar = profile.getProfileScaling_fr() * profile.getProfileUnitScaler_fr();
            if (profile instanceof EAProduction) {
                scalar *= -1;
            }
            for (int i = 0; i < nettoBalanceTotal_kW.length; i++) {
                nettoBalanceTotal_kW[i] += scalar * profile.getProfilePointer().getValue(
                        (i + indexAtStartForecast) * timeParameters.getTimeStep_h()
                );
            }
        }

        ProfilePointer ambientTemperatures = this.parentGC.energyModel.pp_ambientTemperature_degC;

        for (GridConnection gc : c_targetGridConnections) {
            I_HeatingAsset heatingAsset = this.heatingAssets.get(gc.p_gridConnectionID);
            if (heatingAsset != null
                    && ((EA) heatingAsset).getActiveConsumptionEnergyCarriers().contains(OL_EnergyCarriers.ELECTRICITY)) {
                for (EAProfile profile : heatProfiles.get(gc.p_gridConnectionID)) {
                    for (int i = 0; i < nettoBalanceTotal_kW.length; i++) {
                        double t = timeAtStartForecast_h + i * timeParameters.getTimeStep_h();
                        double efficiency = 1.0;
                        if (heatingAsset instanceof EAConversionElectricHeater electricHeater) {
                            efficiency = electricHeater.getEta_r();
                        } else if (heatingAsset instanceof EAConversionHeatPump heatPump) {
                            // TODO: Fix this for other ambientTempTypes
                            efficiency = heatPump.calculateCoefficientOfPerformance(
                                    heatPump.getOutputTemperature_degC(),
                                    ambientTemperatures.getValue(t)
                            );
                        } else {
                            throw new RuntimeException(
                                    "Unknown heating asset type in BatteryManagementPeakShavingForecast, GC with ID: "
                                    + gc.p_gridConnectionID
                                    + " has a heating asset of type: "
                                    + heatingAsset.getClass()
                            );
                        }
                        nettoBalanceTotal_kW[i] += profile.getProfilePointer().getValue(
                                (i + indexAtStartForecast) * timeParameters.getTimeStep_h()
                        ) / efficiency;
                    }
                }
            }
        }
        return nettoBalanceTotal_kW;
    }

    private double[] calculateBatteryChargingSchedule(TimeVariables timeVariables) {
        double[] nettoBalanceTotal_kW = getNettoBalanceForecast_kW(timeVariables);
        double amountOfHoursInADay = 24;
        // Initialize chargepoint array
        double[] newBatteryChargingSchedule_kW = new double[96];
        // Calculate the total export over the day that can be collected by the battery
        double totalExport_kWh = 0;
        for (int i = 0; i < nettoBalanceTotal_kW.length; i++) {
            if (nettoBalanceTotal_kW[i] < 0) {
                totalExport_kWh += min(parentGC.p_batteryAsset.getCapacityElectric_kW(), -nettoBalanceTotal_kW[i]) * timeParameters.getTimeStep_h();
            }
        }
        // Flatten the morning net balance while charging
        double totalDailyImport_kWh = 0;
        for (int i = 0; i < nettoBalanceTotal_kW.length; i++) {
            if (i < amountOfHoursInADay / timeParameters.getTimeStep_h()) {
                totalDailyImport_kWh += max(0, nettoBalanceTotal_kW[i] * timeParameters.getTimeStep_h());
            }
        }

        double batteryEnergyNeeded_kWh = max(
                0,
                (parentGC.p_batteryAsset.getStorageCapacity_kWh() * (1 - parentGC.p_batteryAsset.getCurrentStateOfCharge_fr())) / parentGC.p_batteryAsset.getChargingEfficiency_r() - totalExport_kWh
        );
        double averageDailyConsumption_kW = (totalDailyImport_kWh + batteryEnergyNeeded_kWh) / amountOfHoursInADay;
        // If 24 hours
        for (int i = 0; i < nettoBalanceTotal_kW.length; i++) {
            newBatteryChargingSchedule_kW[i] += averageDailyConsumption_kW - nettoBalanceTotal_kW[i];
        }

        return newBatteryChargingSchedule_kW;
    }
}
