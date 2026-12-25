package energy.lux.engine.energyassets;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.optionlists.*;

/**
 * EAConsumption
 */
public class EAConsumption extends EAProfile {
    private double yearlyDemand_kWh;

    /**
     * Empty constructor for serialization
     */
    public EAConsumption() {
    }

    /**
     * Constructor initializing the fields
     */
    public EAConsumption(
            I_AssetOwner owner,
            OL_EnergyAssetType type,
            String name,
            double yearlyDemand_kWh,
            OL_EnergyCarriers energyCarrier,
            TimeParameters timeParameters,
            ProfilePointer profile
    ) {
        /*if (yearlyDemand_kWh == 0.0) {
    	throw new RuntimeException("Unable to construct EAConsumption: " + name + " because consumption is zero." );
    }*/
        this.setOwner(owner);
        this.timeParameters = timeParameters;

        this.energyAssetName = name;
        this.energyAssetType = type;

        this.yearlyDemand_kWh = yearlyDemand_kWh;
        if (profile.getProfileUnits() == OL_ProfileUnits.YEARLYTOTALFRACTION) {
            this.profileUnitScaler_r = yearlyDemand_kWh;
            this.profilePointer = profile;
        } else {
            throw new RuntimeException("Invalid OL_ProfileUnits type for EAConsumption!");
        }
        this.energyCarrier = energyCarrier;

        this.activeConsumptionEnergyCarriers.add(this.energyCarrier);

        if (this.energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
            if (this.energyAssetType == OL_EnergyAssetType.ELECTRIC_HOB) {
                //
                this.assetFlowCategory = OL_AssetFlowCategories.electricHobConsumption_kW;
            } else {
                //
                this.assetFlowCategory = OL_AssetFlowCategories.fixedConsumptionElectric_kW;
            }
        } else if (this.energyCarrier == OL_EnergyCarriers.HEAT) {
            if (this.energyAssetType == OL_EnergyAssetType.HOT_WATER_CONSUMPTION) {
                this.assetFlowCategory = OL_AssetFlowCategories.hotWaterConsumption_kW;
            } else {
                this.assetFlowCategory = OL_AssetFlowCategories.spaceHeating_kW;
            }
        }

        registerEnergyAsset(timeParameters);
    }

    /**
     * Constructor with the asset-flow category given, instead of derived from the carrier and the asset type.
     * Used for the base load per sector ({@code baseloadHouseholds_kW} etc.), so each sector's demand gets its own
     * flow in the results (zero_engine ca8b71b).
     */
    public EAConsumption(
            I_AssetOwner owner,
            OL_EnergyAssetType type,
            String name,
            double yearlyDemand_kWh,
            OL_EnergyCarriers energyCarrier,
            TimeParameters timeParameters,
            ProfilePointer profile,
            OL_AssetFlowCategories assetFlowCategory
    ) {
        this.setOwner(owner);
        this.timeParameters = timeParameters;

        this.energyAssetName = name;
        this.energyAssetType = type;

        this.yearlyDemand_kWh = yearlyDemand_kWh;
        if (profile.getProfileUnits() == OL_ProfileUnits.YEARLYTOTALFRACTION) {
            this.profileUnitScaler_r = yearlyDemand_kWh;
            this.profilePointer = profile;
        } else {
            throw new RuntimeException("Invalid OL_ProfileUnits type for EAConsumption!");
        }
        this.energyCarrier = energyCarrier;

        this.activeConsumptionEnergyCarriers.add(this.energyCarrier);
        this.assetFlowCategory = assetFlowCategory;

        registerEnergyAsset(timeParameters);
    }

    public ProfilePointer getProfilePointer() {
        return this.profilePointer;
    }

    @Override
    public double getBaseConsumption_kWh() {
        return yearlyDemand_kWh;
    }

    @Override
    public String toString() {
        return "EAConsumption: "
                + "Owner: "
                + this.getOwner()
                + ", "
                + "EC: "
                + this.energyCarrier
                + ", "
                + "AFC: "
                + this.assetFlowCategory
                + ", "
                + "YearlyDemand_kWh: "
                + this.yearlyDemand_kWh
                + ", "
                + "CurrentPower_kW: "
                + this.lastEnergyUse_kW
                + ", "
                + "ProfScaling_fr = "
                + this.profileScaling_fr;
    }

    // Getters
    public String getAssetName() {
        return this.energyAssetName;
    }
}
