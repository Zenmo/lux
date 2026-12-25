package energy.lux.engine.gridconnections;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.energyassets.*;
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
    public EAProduction p_residualHeatLTSource;
    public EAStorageHeat p_DHheatStorage;
    public ArrayList<Double> c_electricityPriceList = new ArrayList<>();

    // ---- AdditionalClassCode ----
    /*
  @Override
  public void f_operateFlexAssets(){
  	f_operateAssetsDistrictHeating();
  }

  @Override
  public void f_connectToJ_EA(EA j_ea){
  	f_connectToJ_EA_default(j_ea);
  	f_connectToJ_EA_DistrictHeating(j_ea);
  }
  */
    // ---- Functions ----
    public void f_setConfigurationBooleans() {
        // one time setting of booleans marking system configuration for use in transparant logic
        // switching
        b_residualHeatLTSource = p_residualHeatLTSource instanceof EAProduction ? true : false;
        // Check if buffer is present and has physically correct parameters
        if (p_DHheatStorage instanceof EAStorageHeat) {
            if (p_DHheatStorage.getCapacityHeat_kW() > 0 & p_DHheatStorage.getCapacityHeat_kW() > 0) {
                b_validLocalBuffer = true;
            }
        }
        /*
    // first update parameters of any heatpumps if present // [GH] This logic should only be run once, not every timestep! updateAmbientTemp should also be triggered from main.
    for(EA e : c_energyAssets) {
    	if(e instanceof EAConversionHeatPump) {
    		if ( ((EAConversionHeatPump)e).getAmbientTempType().equals("WATER") && b_residualHeatLTSource ) {
    			//traceln("water ambientTempType for LTresidual heat with heatpump check!");
    			((EAConversionHeatPump)e).f_setLinkedVariable(energyModel, "WATER", ((EAConversionHeatPump)e).p_linkedSourceEnergyAsset );
    			e.updateAmbientTemperature( ((EAConversionHeatPump)e).p_baseTemperatureReference );
    		}
    	}
    }
    */
    }
}
