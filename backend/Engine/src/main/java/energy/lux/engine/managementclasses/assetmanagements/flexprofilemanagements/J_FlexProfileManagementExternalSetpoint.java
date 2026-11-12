package energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.DoubleCompare;
import java.util.*;

/**
 * J_FlexProfileManagementExternalSetpoint: Plays the J_EAFlexProfiles of the GC with a power fraction that is set
 * from outside (e.g. by an aggregator energy management), one setpoint per energy carrier.
 *
 * The setpoint holds for one timestep: after the flex profiles are operated, it is reset. Without a setpoint, a flex
 * profile is played unshifted (power fraction 1.0), just like J_FlexProfileManagementDefault.
 * Whoever sets the setpoints is responsible for forecasting the resulting flows: GridConnection.f_getFixedAssetForecast
 * does not include flex profiles of this management.
 */
public class J_FlexProfileManagementExternalSetpoint implements I_FlexProfileManagement {
    private GridConnection gc;
    private J_TimeParameters timeParameters;
    private Map<OL_EnergyCarriers, Double> currentSetpoints_fr = new HashMap<>();
    private Map<OL_EnergyCarriers, Double> storedCurrentSetpoints_fr = new HashMap<>();

    /**
     * Empty constructor for serialization
     */
    public J_FlexProfileManagementExternalSetpoint() {
    }

    /**
     * Default constructor
     */
    public J_FlexProfileManagementExternalSetpoint(GridConnection gc, J_TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    /**
     * Sets the power fraction for the next timestep of all flex profiles of the given energy carrier. Not allowed to
     * be negative (a flex profile can not change the direction of its flow).
     */
    public void setFlexProfileSetpoint_fr(OL_EnergyCarriers energyCarrier, double setpoint_fr) {
        if (DoubleCompare.lessThanZero(setpoint_fr)) {
            throw new RuntimeException(
                    "Trying to set a negative flex profile setpoint in J_FlexProfileManagementExternalSetpoint, not allowed!"
            );
        }
        // Tiny negative rounding errors (allowed by DoubleCompare) are set to 0
        this.currentSetpoints_fr.put(energyCarrier, Math.max(0.0, setpoint_fr));
    }

    public double getFlexProfileSetpoint_fr(OL_EnergyCarriers energyCarrier) {
        return this.currentSetpoints_fr.getOrDefault(energyCarrier, 1.0);
    }

    public void manageFlexProfiles(J_TimeVariables timeVariables) {
        for (J_EAFlexProfile flexProfile : gc.c_flexProfileAssets) {
            gc.f_updateFlexAssetFlows(flexProfile, getFlexProfileSetpoint_fr(flexProfile.getEnergyCarrier()), timeVariables);
        }
        // Reset the setpoints again.
        this.currentSetpoints_fr.clear();
    }

    public void restoreStates() {
        this.currentSetpoints_fr = new HashMap<>(this.storedCurrentSetpoints_fr);
    }

    // Store and reset states
    public void storeStatesAndReset() {
        this.storedCurrentSetpoints_fr = new HashMap<>(this.currentSetpoints_fr);
        this.currentSetpoints_fr.clear();
    }

    @Override
    public String toString() {
        return "J_FlexProfileManagementExternalSetpoint with current setpoints: " + this.currentSetpoints_fr;
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.gc;
    }
}
