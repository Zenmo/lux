package energy.lux.engine.managementclasses.assetmanagements.electrolysermanagements;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.J_FlowsMap;
import energy.lux.engine.energyassets.J_EAConversionElectrolyser;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.LUXMath;
import java.util.*;

/**
 * J_ElectrolyserManagementPowerSurplus
 */
public class J_ElectrolyserManagementPowerSurplus implements I_ElectrolyserManagement {
    private GridConnection gc;
    private J_TimeParameters timeParameters;
    // Management specific
    private Agent target;
    private List<Double> forecastFixed_kW = new ArrayList<>();
    private List<Double> forecastTargetPowerFlows_kW = new ArrayList<>();
    private DataSet lastWeekTargetPowerFlows_kW = new DataSet(672);
    private boolean b_forecast_lastWeekBased = false;
    // EMS functionality option: Determine forcast based on last weeks power.
    // Storing
    private List<Double> storedForecastFixed_kW = new ArrayList<>();
    private List<Double> storedForecastTargetPowerFlows_kW = new ArrayList<>();
    private DataSet storedLastWeekTargetPowerFlows_kW;

    /**
     * Empty constructor for serialization
     */
    public J_ElectrolyserManagementPowerSurplus() {
    }

    /**
     * Default constructor
     */
    public J_ElectrolyserManagementPowerSurplus(GridConnection gc, J_TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.setTarget(gc);
    }

    /**
     * Default constructor setting target
     */
    public J_ElectrolyserManagementPowerSurplus(GridConnection gc, Agent target, J_TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        setTarget(target);
    }

    public void manageElectrolyser(J_TimeVariables timeVariables) {
        J_EAConversionElectrolyser electrolyserAsset = (J_EAConversionElectrolyser) findFirst(gc.c_conversionAssets, asset -> asset.getEAType() == OL_EnergyAssetType.ELECTROLYSER);
        // Consider GC its own limits
        double allowedDeliveryCapacity_kW = gc.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();
        double availableElectricPower_kW =
                max(0, allowedDeliveryCapacity_kW - gc.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY));
        // Define forecast time
        double forecast_time_h = electrolyserAsset.getStartUpTimeStandby_h() + 2 * timeParameters.getTimeStep_h();
        // Get current target values
        J_FlowsMap flowsMap = electrolyserAsset.getLastFlows();
        double previousElectrolyserConsumption_kW = max(0, flowsMap.get(OL_EnergyCarriers.ELECTRICITY));
        double currentTargetPowerFlow_kW = getTargetCurrentPowerFlow_kW() - previousElectrolyserConsumption_kW;
        lastWeekTargetPowerFlows_kW.add(timeVariables.getT_h(), currentTargetPowerFlow_kW);
        // Set the electrolyser state
        if (electrolyserAsset.usesElectrolyserStates()) {
            electrolyserStateControl_Surplus(
                    electrolyserAsset,
                    currentTargetPowerFlow_kW,
                    forecast_time_h,
                    timeParameters,
                    timeVariables
            );
        }
        // Determine electrolyser setpoint based on electrolyser state
        double electrolyserSetpointElectric_kW = 0;
        if (electrolyserAsset.usesElectrolyserStates()) {
            switch (electrolyserAsset.getState()) {
                case SHUTDOWN:
                case STANDBY:
                    electrolyserSetpointElectric_kW = 0;
                    break;
                case POWER_UP:
                case IDLE:
                    electrolyserSetpointElectric_kW = electrolyserAsset.getIdlePowerLoadRatio_r() * electrolyserAsset.getInputCapacity_kW();
                    break;
                case FUNCTIONAL:
                    electrolyserSetpointElectric_kW = electrolyserAsset.getInputCapacity_kW() * electrolyserAsset.getMininumProductionRatio_r();
                    break;
                case FULLCAPACITY:
                    electrolyserSetpointElectric_kW = min(
                            electrolyserAsset.getInputCapacity_kW(),
                            abs(-currentTargetPowerFlow_kW)
                    );
                    break;
            }
        } else {
            electrolyserSetpointElectric_kW = min(
                    electrolyserAsset.getInputCapacity_kW(),
                    abs(-currentTargetPowerFlow_kW)
            );
        }
        // Limit the electrolyser setpoint
        electrolyserSetpointElectric_kW = min(availableElectricPower_kW, electrolyserSetpointElectric_kW);

        gc.f_updateFlexAssetFlows(
                electrolyserAsset,
                electrolyserSetpointElectric_kW / electrolyserAsset.getInputCapacity_kW(),
                timeVariables
        );
    }

    public void setTarget(Agent target) {
        this.target = target;
    }

    private List<GridConnection> getTargetGridConnections() {
        if (this.target == null) {
            return List.of();
        } else if (this.target == this.gc) {
            return List.of(gc);
        } else if (this.target instanceof GridNode targetGN) {
            return targetGN.f_getAllLowerLVLConnectedGridConnections();
        } else if (this.target instanceof EnergyCoop targetCoop) {
            return targetCoop.f_getAllChildMemberGridConnections();
        } else {
            throw new RuntimeException(
                    "Target found for J_ElectrolyserManagementPowerSurplus that is not supported ( " + this.target + " )!"
            );
        }
    }

    private double[] getTargetFixedForecast_kW(double forecastStartTime_h, double forecastEndTime_h) {
        double[] forecast_kW = new double[roundToInt((forecastEndTime_h - forecastStartTime_h) / timeParameters.getTimeStep_h())];
        for (GridConnection targetGC : getTargetGridConnections()) {
            forecast_kW = LUXMath.addArrays(
                    forecast_kW,
                    targetGC.f_getFixedAssetForecast(forecastStartTime_h, forecastEndTime_h, OL_EnergyCarriers.ELECTRICITY, timeParameters)
            );
        }
        return forecast_kW;
    }

    private double getTargetFixedForecastAt_kW(double time_h) {
        return getTargetFixedForecast_kW(time_h, time_h + timeParameters.getTimeStep_h())[0];
    }

    public double getTargetCurrentPowerFlow_kW() {
        if (this.target == null) {
            return 0;
        } else if (this.target == this.gc) {
            return gc.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY);
        } else if (this.target instanceof GridNode targetGN) {
            return targetGN.v_currentLoad_kW;
        } else if (this.target instanceof EnergyCoop targetCoop) {
            return targetCoop.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY);
        } else {
            throw new RuntimeException(
                    "Target found for J_ElectrolyserManagementPowerSurplus that is not supported ( " + this.target + " )!"
            );
        }
    }

    public void restoreStates() {
        this.forecastFixed_kW = storedForecastFixed_kW;
        this.forecastTargetPowerFlows_kW = this.storedForecastTargetPowerFlows_kW;
        this.lastWeekTargetPowerFlows_kW = this.storedLastWeekTargetPowerFlows_kW;
    }

    @Override
    public String toString() {
        return "J_ElectrolyserManagementPowerSurplus: \n"
                + "Target: "
                + this.target
                + "\n"
                + "b_forecast_lastWeekBased: "
                + this.b_forecast_lastWeekBased;
    }

    //// Store and reset states
    public void storeStatesAndReset() {
        this.storedForecastFixed_kW = this.forecastFixed_kW;
        this.storedForecastTargetPowerFlows_kW = this.forecastTargetPowerFlows_kW;
        this.storedLastWeekTargetPowerFlows_kW = this.lastWeekTargetPowerFlows_kW;
        this.forecastFixed_kW = new ArrayList<>();
        this.forecastTargetPowerFlows_kW = new ArrayList<>();
        this.lastWeekTargetPowerFlows_kW = new DataSet(672);
    }

    private void electrolyserStateControl_Surplus(
            J_EAConversionElectrolyser electrolyserAsset,
            double currentTargetPowerFlow_kW,
            double forecast_time_h,
            J_TimeParameters timeParameters,
            J_TimeVariables timeVariables
    ) {
        double t_h = timeVariables.getT_h();
        if (forecastFixed_kW.size() == 0) {
            for (double fixed_kW : getTargetFixedForecast_kW(t_h, t_h + forecast_time_h)) {
                forecastFixed_kW.add(fixed_kW);
                forecastTargetPowerFlows_kW.add(currentTargetPowerFlow_kW - forecastFixed_kW.get(0) + fixed_kW);
            }
        } else if (timeVariables.getTimeStepsElapsed() < (8760 - forecast_time_h) / timeParameters.getTimeStep_h()) {
            double forecastEndTime_h = t_h + forecast_time_h - timeParameters.getTimeStep_h();
            double futureFixed_kW = getTargetFixedForecastAt_kW(forecastEndTime_h);
            forecastFixed_kW.remove(0);
            forecastFixed_kW.add(futureFixed_kW);
            double currentFixed_kW = forecastFixed_kW.get(0);

            forecastTargetPowerFlows_kW.remove(0);
            int lastWeekIndex = lastWeekTargetPowerFlows_kW.size() - 1 - roundToInt((t_h - (forecastEndTime_h - 168)) / timeParameters.getTimeStep_h());
            if (b_forecast_lastWeekBased && lastWeekIndex >= 0) {
                double lastWeekTargetPowerFlow_kW = lastWeekTargetPowerFlows_kW.getY(lastWeekIndex);
                double lastWeekFixed_kW = getTargetFixedForecastAt_kW(forecastEndTime_h - 168);
                forecastTargetPowerFlows_kW.add(lastWeekTargetPowerFlow_kW - lastWeekFixed_kW + futureFixed_kW);
            } else {
                forecastTargetPowerFlows_kW.add(currentTargetPowerFlow_kW - currentFixed_kW + futureFixed_kW);
            }
        }
        // Set state based on current state and forecast.
        switch (electrolyserAsset.getState()) {
            case 
                    // Not ready to be powerd up and complete shut down (when broken, maintenance,
            SHUTDOWN:
                // etc.)
                break;
            case 
                    // Ready to be powered on, but no electricity consumption.
            STANDBY:
                // Check if electrolyser will be able to be functional at least two time steps when powering
                // up, if so: power_up = true.
                if (forecastTargetPowerFlows_kW.get(roundToInt(forecast_time_h / timeParameters.getTimeStep_h()) - 2) < 0
                        && forecastTargetPowerFlows_kW.get(
                                roundToInt(forecast_time_h / timeParameters.getTimeStep_h()) - 1
                ) < 0) {
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.POWER_UP);
                    electrolyserAsset.setRemainingPowerUpDuration_timesteps(
                            roundToInt(electrolyserAsset.getStartUpTimeStandby_h() / timeParameters.getTimeStep_h())
                    );
                }
                break;
            case POWER_UP:
                if (electrolyserAsset.getRemainingPowerUpDuration_timesteps() == 0) {
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.IDLE);
                }
                break;
            case 
                    // Ready to start producing hydrogen, heated up, so consuming electricity, but not
            IDLE:
                // producing hydrogen yet.
                if (currentTargetPowerFlow_kW < 0) {
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.FUNCTIONAL);
                } else {
                    boolean power_down = true;
                    for (int i = 0; i < forecastTargetPowerFlows_kW.size() - 2; i++) {
                        if (forecastTargetPowerFlows_kW.get(i) < 0) {
                            power_down = false;
                        }
                    }
                    // Set mode based on power down or not.
                    if (power_down) {
                        electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.STANDBY);
                    }
                }
                break;
            case 
                    // Producing hydrogen at minimum possible amount (to make sure system is
            FUNCTIONAL:
                // working correctly, no leaks).
                if (currentTargetPowerFlow_kW < 0) {
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.FULLCAPACITY);
                } else {
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.IDLE);
                }
                break;
            case 
                    // Producing hydrogen as much as possible.
            FULLCAPACITY:
                if (currentTargetPowerFlow_kW < 0) {
                    // Stay at full capacity
                } else {
                    // Skip FUNCTIONAL — go directly to IDLE when surplus is gone
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.IDLE);
                }
                break;
        }
    }
}
