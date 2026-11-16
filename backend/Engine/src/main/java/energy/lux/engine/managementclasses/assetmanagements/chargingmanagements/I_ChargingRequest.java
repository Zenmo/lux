package energy.lux.engine.managementclasses.assetmanagements.chargingmanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.dataclasses.*;

/**
 * I_ChargingRequest
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
@JsonTypeInfo(
        use = JsonTypeInfo.Id.CLASS,
        include = JsonTypeInfo.As.PROPERTY,
        // 👈 this will be the field name in your JSON
property = "type"
        )
public interface I_ChargingRequest {
    // The maximal capacity for the vehicle
    public double getVehicleChargingCapacity_kW();

    public double getCurrentSOC_kWh();

    public double getStorageCapacity_kWh();

    public double getLeaveTime_h();

    public boolean getV2GCapable();

    // The total energy needed in the battery (SOC) before the leave time
    public double getEnergyNeedForNextTrip_kWh();

    // The remaining energy needed before the leave time
    public double getRemainingChargeDemand_kWh();

    // The remaining average charging needed before the leave time
    public double getRemainingAverageChargingDemand_kW(double t_h);

    public double getVehicleScaling_fr();

    // The share of the grid energy that ends up in the battery. A charging session has no losses.
    public default double getChargingEfficiency_r() {
        return 1.0;
    }

    // Sends the power into the EV/ChargingSession to update the SOC, ChargeDeadline etc...
    public J_FlowPacket f_updateAllFlows(double powerFraction_fr, J_TimeVariables timeVariables);
}
