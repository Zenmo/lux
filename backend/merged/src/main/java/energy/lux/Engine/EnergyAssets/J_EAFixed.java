package energy.lux.Engine.EnergyAssets;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.Engine.DataClasses.*;
import energy.lux.Engine.DataStructures.*;
import energy.lux.Engine.OptionLists.OL_AssetFlowCategories;

/**
 * J_EAFixed
 */
public abstract class J_EAFixed extends J_EA {
    /**
     * Default constructor
     */
    public J_EAFixed() {
    }

    public J_FlowPacket f_updateAllFlows(J_TimeVariables timeVariables) {
        operate(timeVariables);
        J_FlowsMap flowsMapCopy = new J_FlowsMap();
        J_ValueMap assetFlowsMapCopy = new J_ValueMap(OL_AssetFlowCategories.class);
        J_FlowPacket flowPacket = new J_FlowPacket(
                flowsMapCopy.cloneMap(this.flowsMap),
                this.energyUse_kW,
                assetFlowsMapCopy.cloneMap(this.assetFlowsMap)
        );
        this.lastFlowsMap.cloneMap(this.flowsMap);
        this.lastEnergyUse_kW = this.energyUse_kW;
        this.clear();
        return flowPacket;
    }

    public abstract void operate(J_TimeVariables timeVariables);
}
