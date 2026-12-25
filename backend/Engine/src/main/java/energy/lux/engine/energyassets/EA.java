package energy.lux.engine.energyassets;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.optionlists.*;
import java.util.EnumSet;

/**
 * EA
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, include = JsonTypeInfo.As.PROPERTY, property = "type")
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public abstract class EA implements Cloneable, I_StoreStatesAndReset {
    protected TimeParameters timeParameters;
    private I_AssetOwner owner;
    // This is private because it is not allowed for the children to access this.
    protected OL_EnergyAssetType energyAssetType;
    protected OL_AssetFlowCategories assetFlowCategory;
    protected String energyAssetName;
    protected FlowsMap flowsMap = new FlowsMap();
    protected FlowsMap lastFlowsMap = new FlowsMap();
    protected ValueMap assetFlowsMap = new ValueMap(OL_AssetFlowCategories.class);
    protected double lastEnergyUse_kW = 0.0;
    protected EnumSet<OL_EnergyCarriers> activeProductionEnergyCarriers = EnumSet.noneOf(OL_EnergyCarriers.class);
    // To fill activeProductionEnergyCarriers in GridConnections and EnergyModel
    protected EnumSet<OL_EnergyCarriers> activeConsumptionEnergyCarriers = EnumSet.noneOf(OL_EnergyCarriers.class);
    // To fill activeConsumptionEnergyCarriers in GridConnections and EnergyModel
    protected double energyUsed_kWh = 0.0;
    protected double energyUse_kW = 0.0;
    protected double energyUsedStored_kWh = 0.0;
    protected boolean isRemoved = false;

    /**
     * Default constructor
     */
    public EA() {
    }

    public void registerEnergyAsset(TimeParameters timeParameters) {
        this.owner.f_connectToJ_EA(this, timeParameters);
    }

    public void reRegisterEnergyAsset(TimeParameters timeParameters) {
        if (!this.isRemoved) {
            throw new RuntimeException("Can not register energy asset that was not removed.");
        } else {
            this.isRemoved = false;
            this.registerEnergyAsset(timeParameters);
        }
    }

    public void removeEnergyAsset() {
        this.isRemoved = true;
        this.owner.f_removeTheJ_EA(this);
    }

    public void clear() {
        flowsMap.clear();
        assetFlowsMap.clear();
        energyUse_kW = 0;
    }

    public void storeStatesAndReset() {
        // Each energy asset that has some states should overwrite this function!
        energyUsedStored_kWh = energyUsed_kWh;
        energyUsed_kWh = 0.0;
        clear();
    }

    public void restoreStates() {
        // Each energy asset that has some states should overwrite this function!
        energyUsed_kWh = energyUsedStored_kWh;
    }

    public I_AssetOwner getOwner() {
        return this.owner;
    }

    public double getEnergyUsed_kWh() {
        return energyUsed_kWh;
    }

    public EnumSet<OL_EnergyCarriers> getActiveProductionEnergyCarriers() {
        return this.activeProductionEnergyCarriers;
    }

    public EnumSet<OL_EnergyCarriers> getActiveConsumptionEnergyCarriers() {
        return this.activeConsumptionEnergyCarriers;
    }

    public EnumSet<OL_EnergyCarriers> getActiveEnergyCarriers() {
        EnumSet<OL_EnergyCarriers> allActiveEnergyCarriers = EnumSet.copyOf(this.activeProductionEnergyCarriers);
        allActiveEnergyCarriers.addAll(this.activeConsumptionEnergyCarriers);
        return allActiveEnergyCarriers;
    }

    public FlowsMap getLastFlows() {
        return this.lastFlowsMap;
    }

    public OL_EnergyAssetType getEAType() {
        return energyAssetType;
    }

    public OL_AssetFlowCategories getAssetFlowCategory() {
        return this.assetFlowCategory;
    }

    public void setEnergyAssetName(String name) {
        this.energyAssetName = name;
    }

    public void setEnergyAssetType(OL_EnergyAssetType assetType) {
        this.energyAssetType = assetType;
    }

    public void setAssetFlowCategory(OL_AssetFlowCategories assetFlowCat) {
        this.assetFlowCategory = assetFlowCat;
    }

    protected void setOwner(I_AssetOwner owner) {
        this.owner = owner;
    }

    public boolean ownerIsActive() {
        return this.owner.f_isActive();
    }
}
