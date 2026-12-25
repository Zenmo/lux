package energy.lux.engine.dataclasses;

import com.anylogic.engine.Agent;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_PVOrientation;

/**
 * Scenario-related initial and potential metadata for a {@code GridConnection}.
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class ConnectionScenarioMetaData {
    public Agent parentAgent;
    public Double initialPV_kW;
    public Double initialBatteryStorageCapacity_MWh = 0.0;
    public OL_GridConnectionHeatingType initialHeatingType = OL_GridConnectionHeatingType.NONE;
    public String heatNodeID;
    public Double pvPotential_kW;
    public OL_PVOrientation pvOrientation;
    public Double windPotential_kW;

    /**
     * Default constructor for serialization.
     */
    public ConnectionScenarioMetaData() {
    }

    public ConnectionScenarioMetaData(Agent parentAgent) {
        this.parentAgent = parentAgent;
    }

    public ConnectionScenarioMetaData getClone() {
        ConnectionScenarioMetaData clone = new ConnectionScenarioMetaData(this.parentAgent);
        clone.initialPV_kW = this.initialPV_kW != null ? this.initialPV_kW.doubleValue() : null;
        clone.initialBatteryStorageCapacity_MWh = this.initialBatteryStorageCapacity_MWh != null
                ? this.initialBatteryStorageCapacity_MWh.doubleValue()
                : null;
        clone.initialHeatingType = this.initialHeatingType;
        clone.heatNodeID = this.heatNodeID;
        clone.pvPotential_kW = this.pvPotential_kW != null ? this.pvPotential_kW.doubleValue() : null;
        clone.pvOrientation = this.pvOrientation;
        clone.windPotential_kW = this.windPotential_kW != null ? this.windPotential_kW.doubleValue() : null;
        return clone;
    }
}
