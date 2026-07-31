package energy.lux.Engine.ManagementClasses.CurtailManagements;

import energy.lux.Engine.GridConnection;
import energy.lux.Engine.DataClasses.J_FlowPacket;
import energy.lux.Engine.DataClasses.J_TimeParameters;
import energy.lux.Engine.DataClasses.J_TimeVariables;

import energy.lux.Engine.EnergyAssets.J_EAProduction;
import energy.lux.Engine.OptionLists.OL_EnergyCarriers;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

/**
 * J_CurtailManagementNodalPricing
 */
@JsonAutoDetect(
        //
fieldVisibility = Visibility.ANY,
        getterVisibility = Visibility.NONE,
        isGetterVisibility = Visibility.NONE,
        setterVisibility = Visibility.NONE,
        creatorVisibility = Visibility.NONE
        )
public class J_CurtailManagementNodalPricing implements I_CurtailManagement {
    GridConnection gc;
    J_TimeParameters timeParameters;

    /**
     * Empty constructor for serialization
     */
    public J_CurtailManagementNodalPricing() {
    }

    /**
     * Default constructor
     */
    public J_CurtailManagementNodalPricing(GridConnection gc, J_TimeParameters timeParameters) {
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
    public void manageCurtailment(J_TimeVariables timeVariables) {
        // Prevent feedin when nodal price is negative
        double priceTreshold_eur = -0.0;
        if (gc.p_parentNodeElectric.v_currentTotalNodalPrice_eurpkWh < priceTreshold_eur) {
            double v_currentPowerElectricitySetpoint_kW = gc.fm_currentBalanceFlows_kW.get(
                    OL_EnergyCarriers.ELECTRICITY
            ) * max(0, 1 + (gc.p_parentNodeElectric.v_currentTotalNodalPrice_eurpkWh - priceTreshold_eur) * 5);
            for (J_EAProduction j_ea : gc.c_productionAssets) {
                J_FlowPacket flowPacket = j_ea.curtailEnergyCarrierProduction(
                        OL_EnergyCarriers.ELECTRICITY,
                        v_currentPowerElectricitySetpoint_kW - gc.fm_currentBalanceFlows_kW.get(
                                OL_EnergyCarriers.ELECTRICITY
                        )
                );
                gc.f_removeFlows(flowPacket, j_ea);
                if (!(gc.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY) < v_currentPowerElectricitySetpoint_kW)) {
                    break;
                }
            }
        }
        throw new RuntimeException("RECHECK THIS CURTAILMANAGEMENT behaviour BEFORE USING!");
    }

    //// Store and reset states
    public void storeStatesAndReset() {
        // Nothing to store and reset
    }
}
