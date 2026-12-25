package energy.lux.engine.energyassets;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.activitytrackers.ActivityTrackerTrips;
import energy.lux.engine.activitytrackers.ActivityTrackerTrips.TripRecord;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingRequest;
import energy.lux.engine.optionlists.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * EAElectricVehicle
 */
public class EAElectricVehicle extends EAFlex implements I_Vehicle, I_ChargingRequest {
    private boolean available = true;
    private boolean availableStored = true;
    private double energyConsumption_kWhpkm;
    private double vehicleScaling;
    private ActivityTrackerTrips tripTracker;
    private OL_VehicleType vehicleType;
    private OL_EnergyCarriers storageMedium = OL_EnergyCarriers.ELECTRICITY;
    private double stateOfCharge_fr;
    private double initialStateOfCharge_fr;
    private double stateOfChargeStored_r;
    private double capacityElectric_kW;
    private double storageCapacity_kWh;
    private boolean v2gCapable = true;
    // For now default true: Add to constructor, where constructor calls:
    // setV2GCapable(boolean isV2GCapable) to adjust min rato of capacity accordingly
    private boolean v2gActive = false;
    // Should this be in here?
    private double energyNeedForNextTrip_kWh;
    private double energyNeedForNextTripStored_kWh;
    private double energyChargedOutsideModelArea_kWh = 0;
    private double energyChargedOutsideModelAreaStored_kWh;
    private double charged_kWh = 0;
    private double discharged_kWh = 0;

    /**
     * Empty constructor for serialization
     */
    public EAElectricVehicle() {
    }

    /**
     * Constructor initializing the fields
     */
    public EAElectricVehicle(
            I_AssetOwner owner,
            double capacityElectricity_kW,
            double storageCapacity_kWh,
            double stateOfCharge_fr,
            TimeParameters timeParameters,
            double energyConsumption_kWhpkm,
            double vehicleScaling,
            OL_VehicleType vehicleType,
            ActivityTrackerTrips tripTracker
    ) {
        this(
                owner,
                capacityElectricity_kW,
                storageCapacity_kWh,
                stateOfCharge_fr,
                timeParameters,
                energyConsumption_kWhpkm,
                vehicleScaling,
                vehicleType,
                tripTracker,
                true
        );
    }

    public EAElectricVehicle(
            I_AssetOwner owner,
            double capacityElectricity_kW,
            double storageCapacity_kWh,
            double stateOfCharge_fr,
            TimeParameters timeParameters,
            double energyConsumption_kWhpkm,
            double vehicleScaling,
            OL_VehicleType vehicleType,
            ActivityTrackerTrips tripTracker,
            boolean available
    ) {
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        // for EV, this is max charging power.
        this.capacityElectric_kW = capacityElectricity_kW;
        this.storageCapacity_kWh = storageCapacity_kWh;
        this.initialStateOfCharge_fr = stateOfCharge_fr;
        this.stateOfCharge_fr = initialStateOfCharge_fr;
        this.energyConsumption_kWhpkm = energyConsumption_kWhpkm;
        this.vehicleScaling = vehicleScaling;
        this.vehicleType = vehicleType;
        // Temporary, till EA type is removed!
        this.setEnergyAssetType(vehicleType);
        this.tripTracker = tripTracker;
        this.available = available;
        // Validation checks
        if (capacityElectric_kW <= 0 || storageCapacity_kWh <= 0 || energyConsumption_kWhpkm <= 0) {
            throw new RuntimeException(String.format(
                    "Exception: EAElectricVehicle in invalid state! Energy Asset: %s, capacityElectric_kW: %s, "
                    + "storageCapacity_kWh: %s, energyConsumption_kWhpkm %s",
                    this,
                    capacityElectric_kW,
                    storageCapacity_kWh,
                    energyConsumption_kWhpkm
            ));
        }
        this.activeProductionEnergyCarriers.add(this.storageMedium);
        this.activeConsumptionEnergyCarriers.add(this.storageMedium);

        if (v2gCapable && this.v2gActive) {
            this.assetFlowCategory = OL_AssetFlowCategories.V2GPower_kW;
        } else {
            this.assetFlowCategory = OL_AssetFlowCategories.evChargingPower_kW;
        }

        registerEnergyAsset(timeParameters);
    }

    @Override
    public void operate(double ratioOfChargeCapacity_r, TimeVariables timeVariables) {
        if (!available) {
            throw new RuntimeException("Trying to charge EV that is not available for charging!");
        }
        // capped between -1 and 1. (does already happen in
        double // capped between -1 and 1. (does already happen in
        chargeSetpoint_kW = ratioOfChargeCapacity_r * this.capacityElectric_kW * vehicleScaling;
        // updateAllFlows()!)
        double boundedStateOfCharge_fr = min(1, max(0, stateOfCharge_fr));
        double chargePower_kW = max(
                min(
                        chargeSetpoint_kW,
                        (1 - boundedStateOfCharge_fr) * storageCapacity_kWh * vehicleScaling / this.timeParameters.getTimeStep_h()
                ),
                -boundedStateOfCharge_fr * storageCapacity_kWh * vehicleScaling / this.timeParameters
                    // Limit charge power to stay within SoC 0-100
                    .getTimeStep_h()
        );
        // traceln("state of charge: " + stateOfCharge_fr * storageCapacity_kWh + ", charged: " +
        // discharge_kW / 4+ " kWh, charging power kW: " + discharge_kW);
        double electricityProduction_kW = max(-chargePower_kW, 0);
        double electricityConsumption_kW = max(chargePower_kW, 0);
        updateStateOfCharge(chargePower_kW);

        updateChargingHistory(electricityProduction_kW, electricityConsumption_kW);

        flowsMap.put(OL_EnergyCarriers.ELECTRICITY, electricityConsumption_kW - electricityProduction_kW);
        // Split charging and discharing power 'at the source'!
        if (chargePower_kW > 0) {
            // charging
            assetFlowsMap.put(OL_AssetFlowCategories.evChargingPower_kW, electricityConsumption_kW);
        } else if (chargePower_kW < 0) {
            if (this.v2gCapable && this.v2gActive) {
                assetFlowsMap.put(OL_AssetFlowCategories.V2GPower_kW, electricityProduction_kW);
            } else {
                throw new RuntimeException(
                        "Trying to discharge an EV, that does not have the capability or where v2g is not activated!"
                );
            }
        }
    }

    public void updateStateOfCharge(double power_kW) {
        if (vehicleScaling > 0) {
            stateOfCharge_fr += (power_kW * this.timeParameters.getTimeStep_h()) / (storageCapacity_kWh * vehicleScaling);
        } else {
            stateOfCharge_fr = 0;
        }
    }

    public void updateChargingHistory(double electricityProduced_kW, double electricityConsumed_kW) {
        discharged_kWh += electricityProduced_kW * this.timeParameters.getTimeStep_h();
        charged_kWh += electricityConsumed_kW * this.timeParameters.getTimeStep_h();
    }

    public boolean startTrip(TimeVariables timeVariables) {
        if (available) {
            ((GridConnection) this.getOwner()).updateFlexAssetFlows(this, 0.0, timeVariables);
            this.available = false;
            // Update (charging) flows to zero, because vehicle is away.
            return true;
        } else {
            traceln("Trip not started because EV not available!");
            // Trip not started because EV not available!
            return false;
        }
    }

    public boolean endTrip(double tripDistance_km) {
        if (available) {
            traceln("Trip not ended because EV never left!");
            return false;
        } else if (this.vehicleScaling == 0) {
            this.available = true;
            return true;
        } else {
            // mileage_km += tripDistance_km;
            double consumption_fr = (tripDistance_km * energyConsumption_kWhpkm) / (storageCapacity_kWh);
            // traceln("EAElectricVehicle.endTrip(), trip consumption: %s [pct of SoC], specific consumption kWh/km:
            // %s", 100*consumption_fr, energyConsumption_kWhpkm);
            stateOfCharge_fr -= (tripDistance_km * vehicleScaling * energyConsumption_kWhpkm) / (storageCapacity_kWh * vehicleScaling);

            energyUsed_kWh += tripDistance_km * vehicleScaling * energyConsumption_kWhpkm;
            energyUse_kW += tripDistance_km * vehicleScaling * energyConsumption_kWhpkm / this.timeParameters.getTimeStep_h();
            if (stateOfCharge_fr < 0) {
                traceln(
                        "EV of type: "
                        + this.energyAssetType
                        + " arrived home with negative SOC: "
                        + roundToDecimal(100 * stateOfCharge_fr, 2)
                        + "%"
                );
            }
            this.available = true;
            return true;
        }
    }

    public void setTripTracker(ActivityTrackerTrips tracker) {
        this.tripTracker = tracker;
    }

    public void setEnergyNeedForNextTrip_kWh(double energyNeedForNextTrip_kWh) {
        this.energyNeedForNextTrip_kWh = energyNeedForNextTrip_kWh;
    }

    public ActivityTrackerTrips getTripTracker() {
        return this.tripTracker;
    }

    /**
     * The trips that start at or after from_h and before to_h, in hours since the start of the simulation, as this
     * EV drives them. A schedule made ahead of time plans with the same energy need that the EV gets when it leaves.
     */
    public List<ElectricVehicleTrip> getElectricVehicleTripsStartingBetween(double from_h, double to_h) {
        assertHasTripTracker();
        double distanceScaling_fr = this.tripTracker.getDistanceScaling_fr();
        List<TripRecord> trips = this.tripTracker.getTripsStartingBetween_h(from_h, to_h);
        Optional<TripRecord> tripAfterTheLast = this.tripTracker.getFirstTripStartingAtOrAfter_h(to_h);
        List<ElectricVehicleTrip> electricVehicleTrips = new ArrayList<>();
        for (int i = 0; i < trips.size(); i++) {
            Optional<TripRecord> followingTrip = i + 1 < trips.size() ? Optional.of(trips.get(i + 1)) : tripAfterTheLast;
            electricVehicleTrips.add(createElectricVehicleTrip(trips.get(i), followingTrip, distanceScaling_fr));
        }
        return electricVehicleTrips;
    }

    /**
     * The energy this EV needs in its battery when it leaves for the trip: the trip itself, what the following trip
     * needs beyond what the time in between can charge at full power, and a buffer of 10 kWh, at most the whole
     * battery. The buffer is fixed, not scaled with the vehicle.
     *
     * @param trip               a trip on the timeline of a trip tracker, with its distance as given
     * @param followingTrip      the trip after it on that timeline, if there is one
     * @param distanceScaling_fr the trip tracker's scaling of the distances
     */
    public double getEnergyNeedAtDeparture_kWh(
            TripRecord trip,
            Optional<TripRecord> followingTrip,
            double distanceScaling_fr
    ) {
        double tripDistance_km = distanceScaling_fr * trip.distance_km();
        double energyNeed_kWh = getEnergyConsumption_kWhpkm() * tripDistance_km;

        double endTime_h = trip.endTime_h();
        double followingTripDistance_km = 0;
        double followingTripStartTime_h = endTime_h;
        if (followingTrip.isPresent()) {
            followingTripDistance_km = distanceScaling_fr * followingTrip.get().distance_km();
            followingTripStartTime_h = followingTrip.get().startTime_h();
        }
        double additionalChargingNeededForNextTrip_kWh = max(
                0,
                followingTripDistance_km * getEnergyConsumption_kWhpkm()
                - (followingTripStartTime_h - endTime_h) * getVehicleChargingCapacity_kW()
        );

        energyNeed_kWh += additionalChargingNeededForNextTrip_kWh;
        return min(energyNeed_kWh + 10, getStorageCapacity_kWh());
    }

    /**
     * Traces a trip that this EV cannot charge for in time: it needs more than the EV holds now plus what full power
     * charges until it leaves.
     *
     * @param tripDistance_km      the distance it will drive, with the trip tracker's distance scaling applied
     * @param timeUntilDeparture_h from now until the trip starts
     */
    public void traceIfTripIsNotFeasible(double tripDistance_km, double timeUntilDeparture_h) {
        double tripEnergy_kWh = getEnergyConsumption_kWhpkm() * tripDistance_km;
        if (timeUntilDeparture_h > 0
                && (tripEnergy_kWh - getCurrentStateOfCharge_kWh()) > timeUntilDeparture_h * getVehicleChargingCapacity_kW()) {
            traceln(
                    "TripTracker reports: charging need for next trip is not feasible! Time till next trip: %s hours, chargeNeed_kWh: %s",
                    roundToDecimal(timeUntilDeparture_h, 2),
                    roundToDecimal(tripEnergy_kWh - getCurrentStateOfCharge_kWh(), 2)
            );
        }
    }

    private ElectricVehicleTrip createElectricVehicleTrip(TripRecord trip, Optional<TripRecord> followingTrip, double distanceScaling_fr) {
        return new ElectricVehicleTrip(
                trip.startTime_h(),
                trip.endTime_h(),
                distanceScaling_fr * trip.distance_km(),
                getEnergyNeedAtDeparture_kWh(trip, followingTrip, distanceScaling_fr)
        );
    }

    private void assertHasTripTracker() {
        if (this.tripTracker == null) {
            throw new IllegalStateException("This EV has no trip tracker, so it has no trips: " + this);
        }
    }

    public boolean getAvailability() {
        return this.available;
    }

    public void setAvailability(boolean available) {
        this.available = available;
    }

    public double getVehicleScaling_fr() {
        return this.vehicleScaling;
    }

    public double getEnergyConsumption_kWhpkm() {
        return this.energyConsumption_kWhpkm * this.vehicleScaling;
    }

    public OL_VehicleType getVehicleType() {
        return this.vehicleType;
    }

    public OL_EnergyCarriers getFuelType() {
        return this.storageMedium;
    }

    public double getNextTripStartTime_h() {
        return this.tripTracker.getNextEventStartTime_h();
    }

    public double getCurrentStateOfCharge_fr() {
        return this.stateOfCharge_fr;
    }

    public double getStorageCapacity_kWh() {
        return this.storageCapacity_kWh * this.vehicleScaling;
    }

    public double getCurrentStateOfCharge_kWh() {
        return this.stateOfCharge_fr * this.getStorageCapacity_kWh();
    }

    public double getVehicleChargingCapacity_kW() {
        return this.capacityElectric_kW * this.vehicleScaling;
    }

    public double getEnergyNeedForNextTrip_kWh() {
        return this.energyNeedForNextTrip_kWh;
    }

    public double getRemainingChargeDemand_kWh() {
        return max(0, this.getEnergyNeedForNextTrip_kWh() - this.getCurrentStateOfCharge_kWh());
    }

    public double getRemainingAverageChargingDemand_kW(double time_h) {
        return getLeaveTime_h() > time_h ? getRemainingChargeDemand_kWh() / (getLeaveTime_h() - time_h) : 0;
    }

    public double getChargingTimeToFull_MIN() {
        double chargingTime_min = ceil(
                60 * ((storageCapacity_kWh * vehicleScaling) - (storageCapacity_kWh * vehicleScaling) * stateOfCharge_fr) / (capacityElectric_kW * vehicleScaling)
        );
        return chargingTime_min;
    }

    public double getTotalDischargeAmount_kWh() {
        return this.discharged_kWh;
    }

    public double getEnergyChargedOutsideModelArea_kWh() {
        return energyChargedOutsideModelArea_kWh;
    }

    public boolean getV2GCapable() {
        return this.v2gCapable;
    }

    public boolean getV2GActive() {
        return this.v2gActive;
    }

    @Override
    public void storeStatesAndReset() {
        // traceln("EV reset!");
        energyUsedStored_kWh = energyUsed_kWh;
        energyUsed_kWh = 0.0;
        stateOfChargeStored_r = stateOfCharge_fr;
        stateOfCharge_fr = initialStateOfCharge_fr;
        availableStored = available;
        available = true;
        energyNeedForNextTripStored_kWh = energyNeedForNextTrip_kWh;
        energyNeedForNextTrip_kWh = 0;
        energyChargedOutsideModelAreaStored_kWh = energyChargedOutsideModelArea_kWh;
        energyChargedOutsideModelArea_kWh = 0;
        charged_kWh = 0;
        discharged_kWh = 0;
        clear();
    }

    @Override
    public void restoreStates() {
        energyUsed_kWh = energyUsedStored_kWh;
        stateOfCharge_fr = stateOfChargeStored_r;
        available = availableStored;
        energyNeedForNextTrip_kWh = energyNeedForNextTripStored_kWh;
        energyChargedOutsideModelArea_kWh = energyChargedOutsideModelAreaStored_kWh;
        charged_kWh = 0;
        discharged_kWh = 0;
    }

    @Override
    public String toString() {
        StringBuilder stringBuilder = new StringBuilder();
        stringBuilder.append("SOC = " + roundToDecimal(this.stateOfCharge_fr, 2));
        stringBuilder.append(", ");
        stringBuilder.append("storageCapacity_kWh = " + this.storageCapacity_kWh);
        stringBuilder.append(", ");
        stringBuilder.append("chargingCapacity_kW = " + this.capacityElectric_kW);
        stringBuilder.append(", ");
        stringBuilder.append("charged_kWh = " + roundToDecimal(this.charged_kWh, 2));
        stringBuilder.append(", ");
        stringBuilder.append("vehicleScaling = " + this.vehicleScaling);
        return stringBuilder.toString();
    }

    // Methods from I_Vehicle
    public void setVehicleScaling(double vehicleScaling) {
        this.vehicleScaling = vehicleScaling;
    }

    // Methods from I_ChargingRequest
    public double getLeaveTime_h() {
        return getNextTripStartTime_h();
    }

    // Other methods
    public double getTotalChargeAmount_kWh() {
        return this.charged_kWh;
    }

    // V2G capabilities
    public void setV2GCapable(boolean isV2GCapable) {
        this.v2gCapable = isV2GCapable;
        setV2GActive(getV2GActive());
    }

    public void setV2GActive(boolean activateV2G) {
        // Should only be called by the chargingManagement class or EAElectricVehicle during
        // initialization itself. (No such thing as friend class in java, so only
        // can put on protected).
        this.v2gActive = activateV2G;
        if (this.v2gCapable && activateV2G) {
            this.assetFlowCategory = OL_AssetFlowCategories.V2GPower_kW;
        } else {
            this.assetFlowCategory = OL_AssetFlowCategories.evChargingPower_kW;
        }
    }

    // Temporary, till OL_EnergyAssetType is removed!!!!
    private void setEnergyAssetType(OL_VehicleType vehicleType) {
        switch (vehicleType) {
            case CAR:
                this.energyAssetType = OL_EnergyAssetType.ELECTRIC_VEHICLE;
                break;
            case VAN:
                this.energyAssetType = OL_EnergyAssetType.ELECTRIC_VAN;
                break;
            case TRUCK:
                this.energyAssetType = OL_EnergyAssetType.ELECTRIC_TRUCK;
                break;
        }
    }

    /**
     * A trip as this EV drives it, in hours since the start of the simulation. Unlike the TripRecord it comes from,
     * it carries the vehicle: the distance has the trip tracker's distance scaling applied, and the energy need
     * follows from this EV's consumption, charging power and battery.
     */
    public static record ElectricVehicleTrip(
            double startTime_h,
            double endTime_h,
            double drivenDistance_km,
            double energyNeedAtDeparture_kWh
    ) {}
}
