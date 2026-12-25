package energy.lux.engine.dataclasses;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.datastructures.*;
import java.io.*;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * FlowPacket
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class FlowPacket implements Serializable {
    public FlowsMap flowsMap;
    public double energyUse_kW;
    public ValueMap assetFlowsMap;

    /**
     * Default constructor
     */
    public FlowPacket(FlowsMap flowsMap, double energyUse_kW, ValueMap assetFlowsMap) {
        this.flowsMap = flowsMap;
        this.energyUse_kW = energyUse_kW;
        this.assetFlowsMap = assetFlowsMap;
    }

    @Override
    public String toString() {
        return super.toString();
    }
}
