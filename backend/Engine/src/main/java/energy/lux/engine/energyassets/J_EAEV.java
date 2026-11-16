package energy.lux.engine.energyassets;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips.TripRecord;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingRequest;
import energy.lux.engine.optionlists.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * J_EAEV
 */
public class J_EAEV extends J_EAFlex implements I_Vehicle, I_ChargingRequest {
    private boolean available = true;
    private boolean availableStored = true;
    private double energyConsumption_kWhpkm;
    private double vehicleScaling;
    private J_ActivityTrackerTrips tripTracker;
    private OL_VehicleType vehicleType;
    private OL_EnergyCarriers storageMedium = OL_EnergyCarriers.ELECTRICITY;
    private double stateOfCharge_fr;
    private double initialstateOfCharge_fr;
    private double stateOfChargeStored_r;
    private double capacityElectric_kW;
    private double storageCapacity_kWh;
    private boolean V2GCapable = true;
    // For now default true: Add to constructor, where constructor calls:
    // setV2GCapable(boolean isV2GCapable) to adjust min rato of capacity accordingly
    private boolean V2GActive = false;
    // Should this be in here?
    private double energyNeedForNextTrip_kWh;
    private double energyNeedForNextTripStored_kWh;
    private double energyChargedOutsideModelArea_kWh = 0;
    private double energyChargedOutsideModelAreaStored_kWh;
    private double charged_kWh = 0;
    private double discharged_kWh = 0;
    // Of the charge point and the vehicle together, per direction, between the grid and the battery. Lossless unless
    // set, so that projects without an efficiency give the same results as before.
    private double etaCharge_r = 1.0;
    private double etaDischarge_r = 1.0;

    /**
     * Empty constructor for serialization
     */
    public J_EAEV() {
    }

    /**
     * Constructor initializing the fields
     */
    public J_EAEV(
            I_AssetOwner owner,
            double capacityElectricity_kW,
            double storageCapacity_kWh,
            double stateOfCharge_fr,
            J_TimeParameters timeParameters,
            double energyConsumption_kWhpkm,
            double vehicleScaling,
            OL_VehicleType vehicleType,
            J_ActivityTrackerTrips tripTracker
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

    public J_EAEV(
            I_AssetOwner owner,
            double capacityElectricity_kW,
            double storageCapacity_kWh,
            double stateOfCharge_fr,
            J_TimeParameters timeParameters,
            double energyConsumption_kWhpkm,
            double vehicleScaling,
            OL_VehicleType vehicleType,
            J_ActivityTrackerTrips tripTracker,
            boolean available
    ) {
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        // for EV, this is max charging power.
        this.capacityElectric_kW = capacityElectricity_kW;
        this.storageCapacity_kWh = storageCapacity_kWh;
        this.initialstateOfCharge_fr = stateOfCharge_fr;
        this.stateOfCharge_fr = initialstateOfCharge_fr;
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
                    "Exception: J_EAEV in invalid state! Energy Asset: %s, capacityElectric_kW: %s, "
                    + "storageCapacity_kWh: %s, energyConsumption_kWhpkm %s",
                    this,
                    capacityElectric_kW,
                    storageCapacity_kWh,
                    energyConsumption_kWhpkm
            ));
        }
        this.activeProductionEnergyCarriers.add(this.storageMedium);
        this.activeConsumptionEnergyCarriers.add(this.storageMedium);

        if (V2GCapable && this.V2GActive) {
            this.assetFlowCategory = OL_AssetFlowCategories.V2GPower_kW;
        } else {
            this.assetFlowCategory = OL_AssetFlowCategories.evChargingPower_kW;
        }

        registerEnergyAsset(timeParameters);
    }

    /**
     * The setpoint, the flows and charged_kWh / discharged_kWh are what the meter sees; only the state of charge is
     * on the battery side of the losses. The losses are booked as energy use, as J_EAStorageElectric does.
     */
    @Override
    public void operate(double ratioOfChargeCapacity_r, J_TimeVariables timeVariables) {
        if (!available) {
            throw new RuntimeException("Trying to charge EV that is not available for charging!");
        }
        // ratioOfChargeCapacity_r is already capped between -1 and 1 in f_updateAllFlows().
        double chargeSetpoint_kW = ratioOfChargeCapacity_r * this.capacityElectric_kW * vehicleScaling;
        double batteryPower_kW = limitToRoomInBattery(getBatteryPower_kW(chargeSetpoint_kW));
        double chargePower_kW = getGridPower_kW(batteryPower_kW);
        double electricityProduction_kW = max(-chargePower_kW, 0);
        double electricityConsumption_kW = max(chargePower_kW, 0);
        updateStateOfCharge(batteryPower_kW);
        bookLosses(chargePower_kW - batteryPower_kW);

        updateChargingHistory(electricityProduction_kW, electricityConsumption_kW);

        flowsMap.put(OL_EnergyCarriers.ELECTRICITY, electricityConsumption_kW - electricityProduction_kW);
        // Split charging and discharing power 'at the source'!
        if (chargePower_kW > 0) {
            // charging
            assetFlowsMap.put(OL_AssetFlowCategories.evChargingPower_kW, electricityConsumption_kW);
        } else if (chargePower_kW < 0) {
            if (this.V2GCapable && this.V2GActive) {
                assetFlowsMap.put(OL_AssetFlowCategories.V2GPower_kW, electricityProduction_kW);
            } else {
                throw new RuntimeException(
                        "Trying to discharge an EV, that does not have the capability or where v2g is not activated!"
                );
            }
        }
    }

    // The power that changes the energy in the battery: less than the grid power when charging, more when discharging.
    private double getBatteryPower_kW(double gridPower_kW) {
        if (gridPower_kW > 0) {
            return gridPower_kW * etaCharge_r;
        }
        return gridPower_kW / etaDischarge_r;
    }

    private double getGridPower_kW(double batteryPower_kW) {
        if (batteryPower_kW > 0) {
            return batteryPower_kW / etaCharge_r;
        }
        return batteryPower_kW * etaDischarge_r;
    }

    // Keeps the state of charge between 0 and 1. Written as before the losses, so that lossless EVs give the same
    // results to the last bit.
    private double limitToRoomInBattery(double batteryPower_kW) {
        double boundedSOC_fr = min(1, max(0, stateOfCharge_fr));
        return max(
                min(
                        batteryPower_kW,
                        (1 - boundedSOC_fr) * storageCapacity_kWh * vehicleScaling / this.timeParameters.getTimeStep_h()
                ),
                -boundedSOC_fr * storageCapacity_kWh * vehicleScaling / this.timeParameters.getTimeStep_h()
        );
    }

    /**
     * Adds to energyUse_kW rather than overwriting it, unlike J_EAStorageElectric: endTrip has already put the energy
     * of a trip in it, and it is only emitted and cleared in f_updateAllFlows.
     */
    private void bookLosses(double losses_kW) {
        energyUse_kW += losses_kW;
        energyUsed_kWh += losses_kW * this.timeParameters.getTimeStep_h();
    }

    /**
     * The efficiency of charging and of discharging separately, each between the grid and the battery; their product
     * is the round trip efficiency. A charge point states one value that holds for each direction, so it is not the
     * square root of a round trip efficiency, as J_EAStorageElectric.setBatteryEfficiency_r takes it.
     */
    public void setChargingEfficiencies(double etaCharge_r, double etaDischarge_r) {
        assertIsEfficiency(etaCharge_r, "charging");
        assertIsEfficiency(etaDischarge_r, "discharging");
        this.etaCharge_r = etaCharge_r;
        this.etaDischarge_r = etaDischarge_r;
    }

    private void assertIsEfficiency(double efficiency_r, String direction) {
        if (!(efficiency_r > 0 && efficiency_r <= 1)) {
            throw new IllegalArgumentException(String.format(
                    "The %s efficiency of an EV must be above 0 and at most 1, got %s",
                    direction,
                    efficiency_r
            ));
        }
    }

    @Override
    public double getChargingEfficiency_r() {
        return this.etaCharge_r;
    }

    public double getDischargingEfficiency_r() {
        return this.etaDischarge_r;
    }

    // batteryPower_kW is the change in the battery, after the losses.
    public void updateStateOfCharge(double batteryPower_kW) {
        if (vehicleScaling > 0) {
            stateOfCharge_fr += (batteryPower_kW * this.timeParameters.getTimeStep_h()) / (storageCapacity_kWh * vehicleScaling);
        } else {
            stateOfCharge_fr = 0;
        }
    }

    public void updateChargingHistory(double electricityProduced_kW, double electricityConsumed_kW) {
        discharged_kWh += electricityProduced_kW * this.timeParameters.getTimeStep_h();
        charged_kWh += electricityConsumed_kW * this.timeParameters.getTimeStep_h();
    }

    public boolean startTrip(J_TimeVariables timeVariables) {
        if (available) {
            ((GridConnection) this.getOwner()).f_updateFlexAssetFlows(this, 0.0, timeVariables);
            this.available = false;
            // Update (charging) flows to zero, because vehicle is away.
            return true;
        } else {
            traceln("Trip not started because EV not available!");
            // Trip not started because EV not available!
            return false;
        }
    }

    public boolean endTrip(double tripDist_km) {
        if (available) {
            traceln("Trip not ended because EV never left!");
            return false;
        } else if (this.vehicleScaling == 0) {
            this.available = true;
            return true;
        } else {
            // mileage_km += tripDist_km;
            double consumption_fr = (tripDist_km * energyConsumption_kWhpkm) / (storageCapacity_kWh);
            // traceln("J_EAEV.endTrip(), trip consumption: %s [pct of SoC], specific consumption kWh/km:
            // %s", 100*consumption_fr, energyConsumption_kWhpkm);
            stateOfCharge_fr -= (tripDist_km * vehicleScaling * energyConsumption_kWhpkm) / (storageCapacity_kWh * vehicleScaling);

            energyUsed_kWh += tripDist_km * vehicleScaling * energyConsumption_kWhpkm;
            energyUse_kW += tripDist_km * vehicleScaling * energyConsumption_kWhpkm / this.timeParameters.getTimeStep_h();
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

    public void setTripTracker(J_ActivityTrackerTrips tracker) {
        this.tripTracker = tracker;
    }

    public void setEnergyNeedForNextTrip_kWh(double energyNeedForNextTrip_kWh) {
        this.energyNeedForNextTrip_kWh = energyNeedForNextTrip_kWh;
    }

    public J_ActivityTrackerTrips getTripTracker() {
        return this.tripTracker;
    }

    /**
     * The trips that start at or after from_h and before to_h, in hours since the start of the simulation, as this
     * EV drives them. A schedule made ahead of time plans with the same energy need that the EV gets when it leaves.
     */
    public List<EVTrip> getEVTripsStartingBetween(double from_h, double to_h) {
        assertHasTripTracker();
        double distanceScaling_fr = this.tripTracker.getDistanceScaling_fr();
        List<TripRecord> trips = this.tripTracker.getTripsStartingBetween_h(from_h, to_h);
        Optional<TripRecord> tripAfterTheLast = this.tripTracker.getFirstTripStartingAtOrAfter_h(to_h);
        List<EVTrip> evTrips = new ArrayList<>();
        for (int i = 0; i < trips.size(); i++) {
            Optional<TripRecord> followingTrip = i + 1 < trips.size() ? Optional.of(trips.get(i + 1)) : tripAfterTheLast;
            evTrips.add(createEVTrip(trips.get(i), followingTrip, distanceScaling_fr));
        }
        return evTrips;
    }

    /**
     * The energy this EV needs in its battery when it leaves for the trip: the trip itself, what the following trip
     * needs beyond what the time in between can charge at full power, and a buffer of 10 kWh, at most the whole
     * battery. The buffer is fixed, not scaled with the vehicle. The need is energy in the battery, so full power
     * counts after the charging losses.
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
                - (followingTripStartTime_h - endTime_h) * getMaxBatteryChargePower_kW()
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
                && (tripEnergy_kWh - getCurrentSOC_kWh()) > timeUntilDeparture_h * getMaxBatteryChargePower_kW()) {
            traceln(
                    "TripTracker reports: charging need for next trip is not feasible! Time till next trip: %s hours, chargeNeed_kWh: %s",
                    roundToDecimal(timeUntilDeparture_h, 2),
                    roundToDecimal(tripEnergy_kWh - getCurrentSOC_kWh(), 2)
            );
        }
    }

    private EVTrip createEVTrip(TripRecord trip, Optional<TripRecord> followingTrip, double distanceScaling_fr) {
        return new EVTrip(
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

    public double getCurrentSOC_kWh() {
        return this.stateOfCharge_fr * this.getStorageCapacity_kWh();
    }

    // What every run starts from, see storeStatesAndReset.
    public double getInitialStateOfCharge_kWh() {
        return this.initialstateOfCharge_fr * this.getStorageCapacity_kWh();
    }

    public double getVehicleChargingCapacity_kW() {
        return this.capacityElectric_kW * this.vehicleScaling;
    }

    public double getEnergyNeedForNextTrip_kWh() {
        return this.energyNeedForNextTrip_kWh;
    }

    public double getRemainingChargeDemand_kWh() {
        return max(0, this.getEnergyNeedForNextTrip_kWh() - this.getCurrentSOC_kWh());
    }

    public double getRemainingAverageChargingDemand_kW(double t_h) {
        return getLeaveTime_h() > t_h ? getRemainingChargeDemand_kWh() / (getLeaveTime_h() - t_h) : 0;
    }

    public double getChargingTimeToFull_MIN() {
        double chargingTime_min = ceil(
                60 * ((storageCapacity_kWh * vehicleScaling) - (storageCapacity_kWh * vehicleScaling) * stateOfCharge_fr) / getMaxBatteryChargePower_kW()
        );
        return chargingTime_min;
    }

    // What full power adds to the battery, after the charging losses.
    private double getMaxBatteryChargePower_kW() {
        return getVehicleChargingCapacity_kW() * etaCharge_r;
    }

    public double getTotalDischargeAmount_kWh() {
        return this.discharged_kWh;
    }

    public double getEnergyChargedOutsideModelArea_kWh() {
        return energyChargedOutsideModelArea_kWh;
    }

    public boolean getV2GCapable() {
        return this.V2GCapable;
    }

    public boolean getV2GActive() {
        return this.V2GActive;
    }

    @Override
    public void storeStatesAndReset() {
        // traceln("EV reset!");
        energyUsedStored_kWh = energyUsed_kWh;
        energyUsed_kWh = 0.0;
        stateOfChargeStored_r = stateOfCharge_fr;
        stateOfCharge_fr = initialstateOfCharge_fr;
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
        StringBuilder sb = new StringBuilder();
        sb.append("SOC = " + roundToDecimal(this.stateOfCharge_fr, 2));
        sb.append(", ");
        sb.append("storageCapacity_kWh = " + this.storageCapacity_kWh);
        sb.append(", ");
        sb.append("chargingCapacity_kW = " + this.capacityElectric_kW);
        sb.append(", ");
        sb.append("charged_kWh = " + roundToDecimal(this.charged_kWh, 2));
        sb.append(", ");
        sb.append("vehicleScaling = " + this.vehicleScaling);
        return sb.toString();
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
        this.V2GCapable = isV2GCapable;
        setV2GActive(getV2GActive());
    }

    public void setV2GActive(boolean activateV2G) {
        // Should only be called by the chargingManagement class or J_EAEV during
        // initialization itself. (No such thing as friend class in java, so only
        // can put on protected).
        this.V2GActive = activateV2G;
        if (this.V2GCapable && activateV2G) {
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
    public static record EVTrip(
            double startTime_h,
            double endTime_h,
            double drivenDistance_km,
            double energyNeedAtDeparture_kWh
    ) {}
}
