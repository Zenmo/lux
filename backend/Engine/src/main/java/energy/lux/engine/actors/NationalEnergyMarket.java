package energy.lux.engine.actors;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;

public class NationalEnergyMarket extends Actor {
    public EnergyModel energyModel;
    public AgentLink connections = new AgentLink();
    public double currentVariableElectricityPrice_eurpMWh;

    public void updateEnergyPrice(TimeParameters timeParameters, TimeVariables timeVariables) {
        // energyModel.gridNodesNotTopLevel.get(0).capacity_kW
        // double localBalanceTerm_eurpMWh = 200 * (energyModel.totalElectricPower_kW /
        // energyModel.gridNodesNotTopLevel.get(0).capacity_kW);
        currentVariableElectricityPrice_eurpMWh = energyModel.dayAheadElectricityPricingProfilePointer_eurpMWh.getValue(
                timeVariables.getTime_h() + timeParameters.getTimeStep_h()
        );
    }

    // ---- AdditionalClassCode ----
    // ---- Functions ----
    public double getNationalElectricityPrice_eurpMWh() {
        return currentVariableElectricityPrice_eurpMWh;
    }
}
