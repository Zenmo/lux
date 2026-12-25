package energy.lux.engine.energyassets;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;

/**
 * EAFixed
 */
public abstract class EAFixed extends EA {
    /**
     * Default constructor
     */
    public EAFixed() {
    }

    public FlowPacket f_updateAllFlows(TimeVariables timeVariables) {
        operate(timeVariables);
        FlowsMap flowsMapCopy = new FlowsMap();
        ValueMap assetFlowsMapCopy = new ValueMap(OL_AssetFlowCategories.class);
        FlowPacket flowPacket = new FlowPacket(
                flowsMapCopy.cloneMap(this.flowsMap),
                this.energyUse_kW,
                assetFlowsMapCopy.cloneMap(this.assetFlowsMap)
        );
        this.lastFlowsMap.cloneMap(this.flowsMap);
        this.lastEnergyUse_kW = this.energyUse_kW;
        this.clear();
        return flowPacket;
    }

    public abstract void operate(TimeVariables timeVariables);
}
