package energy.lux.engine.dataclasses;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;

/**
 * ChargingSessionData
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class ChargingSessionData {
    private double startTime_h;
    private double endTime_h;
    private double timeStep_h;
    private double chargingDemand_kWh;
    private double batterySize_kWh;
    private double initialStateOfCharge_kWh;
    private double vehicleMaximumChargingPower_kW;
    private int socketNumber;
    private boolean v2gCapable = true;
    private boolean v2gCapabilityIsOverridden = false;
    private boolean v2gCapableOverride = true;

    /**
     * Constructor for (de-)serialisation
     */
    public ChargingSessionData() {
    }

    /**
     * Default constructor initializing the fields
     */
    public ChargingSessionData(
            double startTime_quarterhours,
            double endTime_quarterhours,
            double chargingDemand_kWh,
            double batterySize_kWh,
            double chargingPower_kW,
            int socketNumber,
            boolean v2gCapable,
            double timeStep_h
    ) {
        this.startTime_h = 0.25 * startTime_quarterhours;
        this.endTime_h = 0.25 * endTime_quarterhours;
        this.chargingDemand_kWh = chargingDemand_kWh;
        this.batterySize_kWh = batterySize_kWh;
        this.vehicleMaximumChargingPower_kW = chargingPower_kW;
        // Required to be 0, to prevent jumps in energy in the model
        this.initialStateOfCharge_kWh = 0;
        this.socketNumber = socketNumber - 1;
        this.v2gCapable = v2gCapable;
        this.timeStep_h = timeStep_h;
        if (this.startTime_h > this.endTime_h) {
            new RuntimeException("StartTime is later then the endtime for ChargingSession");
        }
        // Override to get continious energy balance!
        if (true) {
            // Required to be 0, to prevent jumps in energy in the model
            this.initialStateOfCharge_kWh = 0;
            // -> Equal to charging demand, as initial SOC starts
            this.batterySize_kWh = chargingDemand_kWh;
        }
    }

    public double getStartTime_h() {
        return this.startTime_h;
    }

    public double getLeaveTime_h() {
        return this.endTime_h;
    }

    public double getChargingCapacity_kW() {
        return this.vehicleMaximumChargingPower_kW;
    }

    public double getStorageCapacity_kWh() {
        return this.batterySize_kWh;
    }

    public double getInitialStateOfCharge_kWh() {
        return this.initialStateOfCharge_kWh;
    }

    public double getEnergyNeededForNextTrip_kWh() {
        return this.chargingDemand_kWh + this.initialStateOfCharge_kWh;
    }

    public ChargingSessionData getClone() {
        return new ChargingSessionData(
                (this.startTime_h * 4),
                (this.endTime_h * 4),
                this.chargingDemand_kWh,
                this.batterySize_kWh,
                this.vehicleMaximumChargingPower_kW,
                this.socketNumber,
                this.v2gCapable,
                this.timeStep_h
        );
    }

    public double getVehicleScaling_fr() {
        return 1.0;
    }

    public boolean getV2GCapable() {
        if (this.v2gCapabilityIsOverridden) {
            return this.v2gCapableOverride;
        } else {
            return this.v2gCapable;
        }
    }

    public int getSocketNumber() {
        return this.socketNumber;
    }

    public boolean getAvailability(double time_h) {
        return this.startTime_h < time_h && time_h < this.endTime_h;
    }

    public void overrideV2GCapability(boolean v2gCapabilityIsOverridden, boolean v2gCapableOverride) {
        this.v2gCapabilityIsOverridden = v2gCapabilityIsOverridden;
        if (this.v2gCapabilityIsOverridden) {
            this.v2gCapableOverride = v2gCapableOverride;
        }
    }

    @Override
    public String toString() {
        return "StartTime_h: "
                + startTime_h
                + ", endTime_h: "
                + endTime_h
                + ", Pmax: "
                + vehicleMaximumChargingPower_kW
                + "kW, demand: "
                + chargingDemand_kWh
                + "kWh";
    }
}
