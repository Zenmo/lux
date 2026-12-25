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
 * CurtailManagementContractCapacity
 */
public class CurtailManagementContractCapacity implements I_CurtailManagement {
    GridConnection gc;
    TimeParameters timeParameters;

    /**
     * Empty constructor for serialization
     */
    public CurtailManagementContractCapacity() {
    }

    /**
     * Default constructor
     */
    public CurtailManagementContractCapacity(GridConnection gc, TimeParameters timeParameters) {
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
        // Keep feedin power within contract capacity
        if (gc.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY) < -gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW()) {
            // overproduction!
            for (EAProduction j_ea : gc.c_productionAssets) {
                FlowPacket flowPacket = j_ea.curtailEnergyCarrierProduction(
                        OL_EnergyCarriers.ELECTRICITY,
                        -gc.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY) - gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW()
                );
                gc.f_removeFlows(flowPacket, j_ea);
                if (!(gc.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY) < -gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW())) {
                    break;
                }
            }
        }
    }

    //// Store and reset states
    public void storeStatesAndReset() {
        // Nothing to store and reset
    }
}
