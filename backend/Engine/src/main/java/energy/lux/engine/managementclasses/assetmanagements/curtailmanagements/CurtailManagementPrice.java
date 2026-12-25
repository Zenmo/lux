package energy.lux.engine.managementclasses.assetmanagements.curtailmanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.EAProduction;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

/**
 * CurtailManagementPrice
 */
public class CurtailManagementPrice implements I_CurtailManagement {
    GridConnection gc;
    TimeParameters timeParameters;
    double curtailPrice_eurpMWh = 0;

    /**
     * Empty constructor for serialization
     */
    public CurtailManagementPrice() {
    }

    /**
     * Default constructor
     */
    public CurtailManagementPrice(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    public void restoreStates() {
        // Nothing to restore
    }

    @Override
    public String toString() {
        return super.toString();
    }

    // Manage curtailment
    public void manageCurtailment(TimeVariables timeVariables) {
        if (gc.energyModel.dayAheadElectricityPricingProfilePointer_eurpMWh.getCurrentValue() < this.curtailPrice_eurpMWh) {
            if (gc.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY) < 0.0) {
                // Feedin, bring to zero!
                for (EAProduction j_ea : gc.productionAssets) {
                    FlowPacket flowPacket = j_ea.curtailEnergyCarrierProduction(
                            OL_EnergyCarriers.ELECTRICITY,
                            -gc.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY)
                    );
                    gc.removeFlows(flowPacket, j_ea);
                    if (!(gc.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY) < 0.0)) {
                        break;
                    }
                }
            }
        }
    }

    //// Store and reset states
    public void storeStatesAndReset() {
        // Nothing to store and reset
    }
}
