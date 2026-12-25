package energy.lux.engine.managementclasses.assetmanagements.chargingmanagements;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.EA;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.utils.DoubleCompare;
import java.util.*;

/**
 * ChargePoint
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class ChargePoint implements I_ChargePointRegistration {
    private boolean hasSocketRestrictions;
    private Integer numberOfSockets;
    private double maximumChargeCapacityPerSocket_kW;
    private List<Double> socketCapacitiesList_kW;
    private boolean v1gCapable;
    private boolean v2gCapable;
    private List<I_ChargingRequest> currentActiveChargingRequests = new ArrayList<>();
    private List<I_ChargingRequest> storedActiveChargingRequests = null;

    /**
     * Constructor for (de-)serialisation
     */
    public ChargePoint() {
    }

    /**
     * Default constructor No restrictions on sockets
     */
    public ChargePoint(boolean v1gCapable, boolean v2gCapable) {
        this.v1gCapable = v1gCapable;
        this.v2gCapable = v2gCapable;
        this.hasSocketRestrictions = false;
    }

    /**
     * With equal restrictions on sockets
     */
    public ChargePoint(boolean v1gCapable, boolean v2gCapable, int numberOfSockets, double maximumChargeCapacityPerSocket_kW) {
        this.v1gCapable = v1gCapable;
        this.v2gCapable = v2gCapable;
        this.numberOfSockets = numberOfSockets;
        this.addSocketRestrictions(maximumChargeCapacityPerSocket_kW);
    }

    /**
     * With various restrictions on sockets
     */
    public ChargePoint(boolean v1gCapable, boolean v2gCapable, List<Double> socketCapacitiesList_kW) {
        this.v1gCapable = v1gCapable;
        this.v2gCapable = v2gCapable;
        this.numberOfSockets = socketCapacitiesList_kW.size();
        this.addSocketRestrictions(socketCapacitiesList_kW);
    }

    public void deregisterChargingRequest(I_ChargingRequest chargingRequest) {
        if (isRegistered(chargingRequest)) {
            this.currentActiveChargingRequests.remove(chargingRequest);
        } else {
            traceln("Trying to Deregister a chargingrequest that is not registered!");
        }
    }

    public boolean isRegistered(I_ChargingRequest chargingRequest) {
        return this.currentActiveChargingRequests.contains(chargingRequest);
    }

    public double getMaximumChargingCapacity_kW(I_ChargingRequest chargingRequest) {
        if (hasSocketRestrictions) {
            return min(
                    chargingRequest.getVehicleChargingCapacity_kW(),
                    this.getSocketChargingCapacity_kW(chargingRequest)
            );
        } else {
            return chargingRequest.getVehicleChargingCapacity_kW();
        }
    }

    public double getChargeDeadline_h(I_ChargingRequest chargingRequest) {
        //
        double chargeNeedForNextTrip_kWh = chargingRequest.getRemainingChargeDemand_kWh();
        // Margin to be ready with charging before start of next trip
        double chargeTimeMargin_h = 0.25;
        double nextTripStartTime_h = chargingRequest.getLeaveTime_h();
        double chargeDeadline_h = nextTripStartTime_h - (chargeNeedForNextTrip_kWh / this.getMaximumChargingCapacity_kW(
                chargingRequest
        )) - chargeTimeMargin_h;
        return chargeDeadline_h;
    }

    public void addSocketRestrictions(double maximumChargeCapacityPerSocket_kW) {
        if (maximumChargeCapacityPerSocket_kW <= 0) {
            throw new RuntimeException(
                    "Trying to add socket restrictions to a ChargePoint with maximumChargeCapacityPerSocket_kW = "
                    + maximumChargeCapacityPerSocket_kW
            );
        }
        this.hasSocketRestrictions = true;
        this.maximumChargeCapacityPerSocket_kW = maximumChargeCapacityPerSocket_kW;
    }

    public void addSocketRestrictions(List<Double> socketCapacitiesList_kW) {
        for (Double socketCapacity_kW : socketCapacitiesList_kW) {
            if (socketCapacity_kW <= 0) {
                throw new RuntimeException(
                        "Trying to add a socket restrictionsList to a ChargePoint that contains a socketCapacity_kW of "
                        + socketCapacity_kW
                );
            }
        }
        this.hasSocketRestrictions = true;
        this.socketCapacitiesList_kW = socketCapacitiesList_kW;
    }

    public void setV2GCapability(boolean v2gCapable) {
        this.v2gCapable = v2gCapable;
    }

    public boolean getV1GCapable() {
        return this.v1gCapable;
    }

    public boolean getV2GCapable() {
        return this.v2gCapable;
    }

    public Integer getNumberOfSockets() {
        return this.numberOfSockets;
    }

    public int getCurrentNumberOfChargeRequests() {
        return this.currentActiveChargingRequests.size();
    }

    public List<I_ChargingRequest> getCurrentActiveChargingRequests() {
        return this.currentActiveChargingRequests;
    }

    public void storeStatesAndReset() {
        this.storedActiveChargingRequests = new ArrayList<>(this.currentActiveChargingRequests);
        this.currentActiveChargingRequests.clear();
        // traceln("ChargePoint sessions cleared!");
    }

    public void restoreStates() {
        this.currentActiveChargingRequests = new ArrayList<>(this.storedActiveChargingRequests);
        this.storedActiveChargingRequests.clear();
    }

    @Override
    public String toString() {
        return "ChargePoint: hasSocketRestrictions: "
                + this.hasSocketRestrictions
                + ", V1G: "
                + this.v1gCapable
                + ", V2G: "
                + this.v2gCapable
                + ", ChargingCapacityPerSocket_kW: "
                + this.maximumChargeCapacityPerSocket_kW
                + ", currentNumberOfChargeRequests: "
                + this.currentActiveChargingRequests.size();
    }

    // Charge chargingRequest trough socket
    public void charge(
            I_ChargingRequest chargingRequest,
            double charge_kW,
            TimeVariables timeVariables,
            GridConnection parentGC
    ) {
        // GC is TEMPORARY FIX
        if (charge_kW < 0 && !this.v2gCapable) {
            throw new RuntimeException("Trying to do V2G trough a ChargePoint that is not v2gCapable");
        }
        double powerFraction_fr = DoubleCompare.equalsZero(chargingRequest.getVehicleChargingCapacity_kW())
                ? 0.0
                : charge_kW / chargingRequest.getVehicleChargingCapacity_kW();
        FlowPacket flowPacket = chargingRequest.updateAllFlows(powerFraction_fr, timeVariables);
        parentGC.addFlows(flowPacket, (EA) chargingRequest);
    }

    // Functions used by trip/charging session managers to (de)register at the ChargePoint
    public void registerChargingRequest(I_ChargingRequest chargingRequest) {
        // TODO: (Longterm) Make this more complex when we need to take socket restrictions into
        // account.
        if (!isRegistered(chargingRequest)) {
            this.currentActiveChargingRequests.add(chargingRequest);
        } else {
            traceln("Trying to register a chargingrequest that is already registered!");
        }
    }

    // V1G and V2G capabilities setters/getters
    public void setV1GCapability(boolean v1gCapable) {
        this.v1gCapable = v1gCapable;
    }

    protected void performCheck() {
        // This call will check if all chargingrequest have been charged in a
        // timestep.
        boolean check = true;
        if (!check) {
            throw new RuntimeException("Not all active charging requests where charged.");
        }
    }

    private double getSocketChargingCapacity_kW(I_ChargingRequest chargingRequest) {
        if (hasSocketRestrictions) {
            if (socketCapacitiesList_kW == null) {
                return maximumChargeCapacityPerSocket_kW;
            } else {
                return this.socketCapacitiesList_kW.get(getSocketIndexNumber(chargingRequest));
            }
        } else {
            return chargingRequest.getVehicleChargingCapacity_kW();
        }
    }

    private int getSocketIndexNumber(I_ChargingRequest chargingRequest) {
        return this.currentActiveChargingRequests.indexOf(chargingRequest);
    }
}
