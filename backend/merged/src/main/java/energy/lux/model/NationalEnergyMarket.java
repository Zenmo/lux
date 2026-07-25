package energy.lux.model;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import org.apache.commons.lang3.tuple.Triple;
import com.fasterxml.jackson.databind.JsonNode;

public class NationalEnergyMarket extends Actor {

  public EnergyModel energyModel;
  public ZLink connections = new ZLink();
  public double v_currentVariableElectricityPrice_eurpMWh;

  // ---- AdditionalClassCode ----

  // ---- Functions ----
  public double f_getNationalElectricityPrice_eurpMWh() {
    return v_currentVariableElectricityPrice_eurpMWh;
  }

  public void f_updateEnergyPrice(J_TimeParameters timeParameters, J_TimeVariables timeVariables) {
    // energyModel.c_gridNodesNotTopLevel.get(0).p_capacity_kW
    // double localBalanceTerm_eurpMWh = 200 * (energyModel.v_totalElectricPower_kW /
    // energyModel.c_gridNodesNotTopLevel.get(0).p_capacity_kW);

    v_currentVariableElectricityPrice_eurpMWh =
        energyModel.pp_dayAheadElectricityPricing_eurpMWh.getValue(
            timeVariables.getT_h() + timeParameters.getTimeStep_h());
  }
}
