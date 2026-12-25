package energy.lux.engine.energyassets;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.energyassets.I_ProfileAsset;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.LUXMath;

/**
 * EAProfile
 */
public class EAProfile extends EAFixed implements I_ProfileAsset {
    protected ProfilePointer profilePointer;
    protected double profileUnitScaler_r = 4.0;
    // This factor translates tablefunction data in kWh/qh, normalized power or
    // consumption-fraction into power [kW]. To go from kWh/qh to kW, that is a factor 4.
    protected OL_EnergyCarriers energyCarrier;
    // = OL_EnergyCarriers.ELECTRICITY;
    protected double lostLoad_kWh = 0;
    protected double profileScaling_fr = 1.0;
    // This factor can be used to change the magnitude of the profile in this asset, for
    // example when an energy-saving slider is operated.
    protected double signScaler_r = 1.0;

    /**
     * Default constructor
     */
    public EAProfile() {
    }

    /**
     * Constructor initializing the fields
     */
    public EAProfile(
            I_AssetOwner owner,
            OL_EnergyCarriers energyCarrier,
            ProfilePointer profile,
            OL_AssetFlowCategories assetCategory,
            TimeParameters timeParameters
    ) {
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.energyCarrier = energyCarrier;
        if (profile == null) {
            throw new RuntimeException("Cannot create EAProfile without a valid ProfilePointer!");
        } else {
            profilePointer = profile;
            if (profilePointer.getProfileUnits() == OL_ProfileUnits.KWHPQUARTERHOUR) {
                profileUnitScaler_r = 4.0;
            } else if (profilePointer.getProfileUnits() == OL_ProfileUnits.KW) {
                profileUnitScaler_r = 1.0;
            } else {
                throw new RuntimeException(
                        "Unsupported ProfileUnit " + profilePointer.getProfileUnits() + " of profilePointer for EAProfile!"
                );
            }
        }
        this.assetFlowCategory = assetCategory;

        this.activeConsumptionEnergyCarriers.add(this.energyCarrier);

        registerEnergyAsset(timeParameters);
    }

    public FlowPacket updateAllFlows(TimeVariables timeVariables) {
        double profileValue = profilePointer.getCurrentValue();
        double currentPower_kW = profileValue * this.profileUnitScaler_r * this.profileScaling_fr * this.signScaler_r;

        this.energyUse_kW = currentPower_kW;
        this.energyUsed_kWh += this.energyUse_kW * this.timeParameters.getTimeStep_h();

        flowsMap.put(this.energyCarrier, currentPower_kW);
        if (this.assetFlowCategory != null) {
            assetFlowsMap.put(this.assetFlowCategory, Math.abs(currentPower_kW));
        }
        FlowsMap flowsMapCopy = new FlowsMap();
        ValueMap assetFlowsMapCopy = new ValueMap(OL_AssetFlowCategories.class);
        FlowPacket flowPacket = new FlowPacket(
                flowsMapCopy.cloneMap(this.flowsMap),
                this.energyUse_kW,
                assetFlowsMapCopy.cloneMap(this.assetFlowsMap)
        );
        this.lastFlowsMap.cloneMap(this.flowsMap);
        this.lastEnergyUse_kW = this.energyUse_kW;
        this.clear();
        return flowPacket;
    }

    @Override
    public void operate(TimeVariables timeVariables) {
        throw new RuntimeException("EAProfile method operate() is not used!");
    }

    public FlowPacket curtailElectricityConsumption(double curtailmentSetpoint_kW) {
        double currentElectricityConsumption_kW = max(0, this.lastFlowsMap.get(OL_EnergyCarriers.ELECTRICITY));
        double curtailmentPower_kW = max(0, min(currentElectricityConsumption_kW, curtailmentSetpoint_kW));
        energyUsed_kWh -= curtailmentPower_kW * this.timeParameters.getTimeStep_h();
        lostLoad_kWh += curtailmentPower_kW * this.timeParameters.getTimeStep_h();
        FlowsMap flowsMap = new FlowsMap();
        flowsMap.put(OL_EnergyCarriers.ELECTRICITY, curtailmentPower_kW);
        ValueMap<OL_AssetFlowCategories> assetFlows_kW = new ValueMap(OL_AssetFlowCategories.class);
        assetFlows_kW.put(this.assetFlowCategory, curtailmentPower_kW);

        this.lastFlowsMap.addFlow(OL_EnergyCarriers.ELECTRICITY, -curtailmentPower_kW);
        this.lastEnergyUse_kW -= curtailmentPower_kW;
        // gc.removeFlows(flowsMap, this.energyUse_kW, assetFlows_kW, this);
        FlowPacket flowPacket = new FlowPacket(flowsMap, curtailmentPower_kW, assetFlows_kW);
        return flowPacket;
    }

    public void setProfilePointer(ProfilePointer profile) {
        if (profile == null) {
            throw new RuntimeException("Cannot set EAProfile profilePointer to null!");
        }
        this.profilePointer = profile;
    }

    public double getProfileUnitScaler_fr() {
        return this.profileUnitScaler_r;
    }

    public double getProfileScaling_fr() {
        return this.profileScaling_fr;
    }

    public double getPeakConsumptionPower_kW() {
        if (this.signScaler_r < 0) {
            return 0.0;
        } else {
            return max(profilePointer.getAllValues()) * this.profileUnitScaler_r * this.profileScaling_fr;
        }
    }

    public double getPeakProductionPower_kW() {
        if (this.signScaler_r > 0) {
            return 0.0;
        } else {
            return max(profilePointer.getAllValues()) * this.profileUnitScaler_r * this.profileScaling_fr;
        }
    }

    public double getBaseConsumption_kWh() {
        if (this.signScaler_r < 0) {
            return 0.0;
        } else {
            double[] values = profilePointer.getAllValues();
            double dataTimeStep_h = profilePointer.getDataTimeStep_h();
            double baseConsumption_kWh = LUXMath.sumArrayPositive(values) * dataTimeStep_h * this.profileUnitScaler_r;
            return baseConsumption_kWh;
        }
    }

    public double getTotalConsumption_kWh() {
        return this.getBaseConsumption_kWh() * this.profileScaling_fr;
    }

    public OL_EnergyCarriers getEnergyCarrier() {
        return this.energyCarrier;
    }

    public double[] getForecast_kW(double forecastStartTime_h, double forecastEndTime_h) {
        double timeWindow_h = forecastEndTime_h - forecastStartTime_h;
        int numberOfTimeSteps = roundToInt(timeWindow_h / timeParameters.getTimeStep_h());
        double[] forecast_kW = new double[numberOfTimeSteps];
        double scalar = this.signScaler_r * getProfileUnitScaler_fr() * getProfileScaling_fr();
        for (int i = 0; i < numberOfTimeSteps; i++) {
            forecast_kW[i] += scalar * profilePointer.getValue(forecastStartTime_h
                    + i * timeParameters.getTimeStep_h());
        }
        return forecast_kW;
    }

    @Override
    public String toString() {
        return "EAProfile: "
                + "Owner: "
                + this.getOwner()
                + ", "
                + "EC: "
                + this.energyCarrier
                + ", "
                + "AFC: "
                + this.assetFlowCategory
                + ", "
                + "CurrentPower_kW: "
                + this.lastEnergyUse_kW
                + ", "
                + "ProfScaling_fr: "
                + this.profileScaling_fr;
    }

    // Setters
    public void setProfileScaling_fr(double scaling_fr) {
        this.profileScaling_fr = scaling_fr;
    }

    // Getters
    public ProfilePointer getProfilePointer() {
        return this.profilePointer;
    }
}
