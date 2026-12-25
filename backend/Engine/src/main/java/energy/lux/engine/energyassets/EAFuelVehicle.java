package energy.lux.engine.energyassets;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.activitytrackers.ActivityTrackerTrips;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.optionlists.*;

/**
 * EAConversionPetroleumFuelVehicle
 */
public class EAFuelVehicle extends EAFixed implements I_Vehicle {
    private OL_EnergyCarriers energyCarrierConsumed;
    private boolean available = true;
    private boolean availableStored = true;
    private double energyConsumption_kWhpkm;
    private double vehicleScaling;
    private ActivityTrackerTrips tripTracker;
    private OL_VehicleType vehicleType;

    /**
     * Default constructor
     */
    public EAFuelVehicle() {
    }

    /**
     * Constructor initializing the fields
     */
    public EAFuelVehicle(
            I_AssetOwner owner,
            double energyConsumption_kWhpkm,
            TimeParameters timeParameters,
            double vehicleScaling,
            OL_VehicleType vehicleType,
            ActivityTrackerTrips tripTracker,
            OL_EnergyCarriers energyCarrier
    ) {
        this(
                owner,
                energyConsumption_kWhpkm,
                timeParameters,
                vehicleScaling,
                vehicleType,
                tripTracker,
                energyCarrier,
                true,
                null
        );
    }

    public EAFuelVehicle(
            I_AssetOwner owner,
            double energyConsumption_kWhpkm,
            TimeParameters timeParameters,
            double vehicleScaling,
            OL_VehicleType vehicleType,
            ActivityTrackerTrips tripTracker,
            OL_EnergyCarriers energyCarrier,
            boolean available
    ) {
        this(
                owner,
                energyConsumption_kWhpkm,
                timeParameters,
                vehicleScaling,
                vehicleType,
                tripTracker,
                energyCarrier,
                available,
                null
        );
    }

    public EAFuelVehicle(
            I_AssetOwner owner,
            double energyConsumption_kWhpkm,
            TimeParameters timeParameters,
            double vehicleScaling,
            OL_VehicleType vehicleType,
            ActivityTrackerTrips tripTracker,
            OL_EnergyCarriers energyCarrier,
            OL_AssetFlowCategories assetFlowCategory
    ) {
        this(
                owner,
                energyConsumption_kWhpkm,
                timeParameters,
                vehicleScaling,
                vehicleType,
                tripTracker,
                energyCarrier,
                true,
                assetFlowCategory
        );
    }

    public EAFuelVehicle(
            I_AssetOwner owner,
            double energyConsumption_kWhpkm,
            TimeParameters timeParameters,
            double vehicleScaling,
            OL_VehicleType vehicleType,
            ActivityTrackerTrips tripTracker,
            OL_EnergyCarriers energyCarrier,
            boolean available,
            OL_AssetFlowCategories assetFlowCategory
    ) {
        if (energyCarrier == OL_EnergyCarriers.HEAT || energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
            throw new RuntimeException("Invalid choice of energy carrier for EAFuelVehicle");
        }
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.energyConsumption_kWhpkm = energyConsumption_kWhpkm;
        this.vehicleScaling = vehicleScaling;
        this.vehicleType = vehicleType;
        // Temporary, till EA type is removed!
        this.setEnergyAssetType(vehicleType, energyCarrier);
        this.tripTracker = tripTracker;
        this.available = available;

        this.assetFlowCategory = assetFlowCategory;
        this.energyCarrierConsumed = energyCarrier;
        this.activeConsumptionEnergyCarriers.add(this.energyCarrierConsumed);
        registerEnergyAsset(timeParameters);
    }

    @Override
    public FlowPacket updateAllFlows(TimeVariables timeVariables) {
        flowsMap.put(this.energyCarrierConsumed, this.energyUse_kW);
        if (this.assetFlowCategory != null) {
            assetFlowsMap.put(this.assetFlowCategory, this.energyUse_kW);
        }
        FlowsMap flowsMapCopy = new FlowsMap();
        ValueMap assetFlowsMapCopy = new ValueMap(OL_AssetFlowCategories.class);
        FlowPacket flowPacket = new FlowPacket(
                flowsMapCopy.cloneMap(this.flowsMap),
                this.energyUse_kW,
                assetFlowsMapCopy.cloneMap(this.assetFlowsMap)
        );
        this.lastFlowsMap = flowsMap;
        this.lastEnergyUse_kW = this.energyUse_kW;
        clear();
        return flowPacket;
    }

    @Override
    public void operate(TimeVariables timeVariables) {
        throw new RuntimeException(
                "Operate was implemented because abstract EAFixed prescribed it, but should not be called."
        );
    }

    public boolean startTrip(TimeVariables timeVariables) {
        if (available) {
            this.available = false;
            // traceln("PetroleumFuel vehicle starting trip!");
            return true;
        } else {
            traceln("Trip not started because vehicle not available!");
            // Trip not started because vehicle not available!
            return false;
        }
    }

    public boolean endTrip(double tripDistance_km) {
        if (available) {
            traceln("Trip not ended because vehicle never left!");
            return false;
        } else {
            this.available = true;
            return true;
        }
    }

    public void setAvailability(boolean available) {
        this.available = available;
    }

    public boolean progressTrip(double marginalTripDistance_km) {
        if (available) {
            traceln("Trip not updated because vehicle never left!");
            return false;
        } else {
            double energyUsedThisTimestep_kWh = marginalTripDistance_km * vehicleScaling * energyConsumption_kWhpkm;
            energyUsed_kWh += energyUsedThisTimestep_kWh;
            energyUse_kW += energyUsedThisTimestep_kWh / timeParameters.getTimeStep_h();
            return true;
        }
    }

    public void setVehicleScaling(double vehicleScaling) {
        this.vehicleScaling = vehicleScaling;
    }

    public void setTripTracker(ActivityTrackerTrips tracker) {
        this.tripTracker = tracker;
    }

    public ActivityTrackerTrips getTripTracker() {
        return this.tripTracker;
    }

    public boolean getAvailability() {
        return this.available;
    }

    public double getVehicleScaling_fr() {
        return this.vehicleScaling;
    }

    public double getEnergyConsumption_kWhpkm() {
        return this.energyConsumption_kWhpkm * this.vehicleScaling;
    }

    public OL_EnergyCarriers getEnergyCarrierConsumed() {
        return this.energyCarrierConsumed;
    }

    public OL_VehicleType getVehicleType() {
        return this.vehicleType;
    }

    public OL_EnergyCarriers getFuelType() {
        return this.energyCarrierConsumed;
    }

    @Override
    public void storeStatesAndReset() {
        // Each energy asset that has some states should overwrite this function!
        energyUsedStored_kWh = energyUsed_kWh;
        energyUsed_kWh = 0.0;
        availableStored = available;
        available = true;
        clear();
    }

    @Override
    public void restoreStates() {
        // Each energy asset that has some states should overwrite this function!
        energyUsed_kWh = energyUsedStored_kWh;
        available = availableStored;
    }

    @Override
    public String toString() {
        return "EAFuelVehicle: "
                + "EC: "
                + energyCarrierConsumed
                + ","
                + "AFC: "
                + this.assetFlowCategory
                + ","
                + "energyConsumption_kWhpkm: "
                + energyConsumption_kWhpkm
                + ","
                + "vehicleScaling = "
                + vehicleScaling;
    }

    // Temporary, till OL_EnergyAssetType is removed!!!!
    private void setEnergyAssetType(OL_VehicleType vehicleType, OL_EnergyCarriers energyCarrier) {
        switch (vehicleType) {
            case CAR:
                switch (energyCarrier) {
                    case PETROLEUM_FUEL:
                        this.energyAssetType = OL_EnergyAssetType.PETROLEUM_FUEL_VEHICLE;
                        break;
                    case HYDROGEN:
                        this.energyAssetType = OL_EnergyAssetType.HYDROGEN_VEHICLE;
                        break;
                }
                break;
            case VAN:
                switch (energyCarrier) {
                    case PETROLEUM_FUEL:
                        this.energyAssetType = OL_EnergyAssetType.PETROLEUM_FUEL_VAN;
                        break;
                    case HYDROGEN:
                        this.energyAssetType = OL_EnergyAssetType.HYDROGEN_VAN;
                        break;
                }
                break;
            case TRUCK:
                switch (energyCarrier) {
                    case PETROLEUM_FUEL:
                        this.energyAssetType = OL_EnergyAssetType.PETROLEUM_FUEL_TRUCK;
                        break;
                    case HYDROGEN:
                        this.energyAssetType = OL_EnergyAssetType.HYDROGEN_TRUCK;
                        break;
                }
                break;
        }
    }
}
