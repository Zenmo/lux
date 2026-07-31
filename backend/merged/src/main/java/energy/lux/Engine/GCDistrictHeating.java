package energy.lux.Engine;

import energy.lux.Engine.EnergyAssets.J_EA;
import energy.lux.Engine.EnergyAssets.J_EAConversionHeatPump;
import energy.lux.Engine.EnergyAssets.J_EAProduction;
import energy.lux.Engine.EnergyAssets.J_EAStorageHeat;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import java.util.*;

public class GCDistrictHeating extends GridConnection {
    // PHASE2B port-gap fix: removed the extractor's shadow of GridConnection.energyModel/connections
    // (kept the subtype-specific fields below).
    public boolean b_incentiveNationalPrice = false;
    public boolean b_incentiveGridNodePrice = false;
    public boolean b_incentiveCoopPrice = false;
    public double v_bufferTemp_degC = 0;
    public boolean b_residualHeatLTSource;
    public double v_chpElectricityPrice;
    public boolean b_validLocalBuffer = false;
    public J_EAProduction p_residualHeatLTSource;
    public J_EAStorageHeat p_DHheatStorage;
    public ArrayList<Double> c_electricityPriceList = new ArrayList<>();

    // ---- AdditionalClassCode ----
    /*
  @Override
  public void f_operateFlexAssets(){
  	f_operateAssetsDistrictHeating();
  }

  @Override
  public void f_connectToJ_EA(J_EA j_ea){
  	f_connectToJ_EA_default(j_ea);
  	f_connectToJ_EA_DistrictHeating(j_ea);
  }
  */
    // ---- Functions ----
    public void f_setConfigurationBooleans() {
        // one time setting of booleans marking system configuration for use in transparant logic
        // switching
        b_residualHeatLTSource = p_residualHeatLTSource instanceof J_EAProduction ? true : false;
        // Check if buffer is present and has physically correct parameters
        if (p_DHheatStorage instanceof J_EAStorageHeat) {
            if (p_DHheatStorage.getCapacityHeat_kW() > 0 & p_DHheatStorage.getCapacityHeat_kW() > 0) {
                b_validLocalBuffer = true;
            }
        }
        /*
    // first update parameters of any heatpumps if present // [GH] This logic should only be run once, not every timestep! updateAmbientTemp should also be triggered from main.
    for(J_EA e : c_energyAssets) {
    	if(e instanceof J_EAConversionHeatPump) {
    		if ( ((J_EAConversionHeatPump)e).getAmbientTempType().equals("WATER") && b_residualHeatLTSource ) {
    			//traceln("water ambientTempType for LTresidual heat with heatpump check!");
    			((J_EAConversionHeatPump)e).f_setLinkedVariable(energyModel, "WATER", ((J_EAConversionHeatPump)e).p_linkedSourceEnergyAsset );
    			e.updateAmbientTemperature( ((J_EAConversionHeatPump)e).p_baseTemperatureReference );
    		}
    	}
    }
    */
    }
}
