package energy.lux.Engine.EnergyAssets;

import energy.lux.Engine.DataClasses.J_FlowPacket;
import energy.lux.Engine.DataStructures.J_FlowsMap;
import energy.lux.Engine.DataClasses.J_TimeVariables;
import energy.lux.Engine.DataStructures.J_ValueMap;
import energy.lux.Engine.OptionLists.OL_AssetFlowCategories;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;

/**
 * J_EAFlex
 */
public abstract class J_EAFlex extends J_EA {
    /**
     * Default constructor
     */
    public J_EAFlex() {
    }

    public J_FlowPacket f_updateAllFlows(double powerFraction_fr, J_TimeVariables timeVariables) {
        powerFraction_fr = min(1, max(-1, powerFraction_fr));
        operate(powerFraction_fr, timeVariables);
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

    public abstract void operate(double powerFraction_fr, J_TimeVariables timeVariables);
}
