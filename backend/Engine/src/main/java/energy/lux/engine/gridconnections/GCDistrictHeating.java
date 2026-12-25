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
    public boolean incentiveNationalPrice = false;
    public boolean incentiveGridNodePrice = false;
    public boolean incentiveCoopPrice = false;
    public double bufferTemperature_degC = 0;
    public boolean hasResidualHeatLowTemperatureSource;
    public double chpElectricityPrice;
    public boolean validLocalBuffer = false;
    public EAProduction residualHeatLowTemperatureSource;
    public EAStorageHeat districtHeatingStorage;
    public ArrayList<Double> electricityPriceList = new ArrayList<>();

    // ---- AdditionalClassCode ----
    /*
  @Override
  public void operateFlexAssets(){
  	operateAssetsDistrictHeating();
  }

  @Override
  public void connectToEA(EA ea){
  	connectToEADefault(ea);
  	connectToEADistrictHeating(ea);
  }
  */
    // ---- Functions ----
    public void setConfigurationBooleans() {
        // one time setting of booleans marking system configuration for use in transparant logic
        // switching
        hasResidualHeatLowTemperatureSource = residualHeatLowTemperatureSource instanceof EAProduction ? true : false;
        // Check if buffer is present and has physically correct parameters
        if (districtHeatingStorage instanceof EAStorageHeat) {
            if (districtHeatingStorage.getCapacityHeat_kW() > 0 & districtHeatingStorage.getCapacityHeat_kW() > 0) {
                validLocalBuffer = true;
            }
        }
        /*
    // first update parameters of any heatpumps if present // [GH] This logic should only be run once, not every timestep! updateAmbientTemperature should also be triggered from main.
    for(EA e : energyAssets) {
    	if(e instanceof EAConversionHeatPump) {
    		if ( ((EAConversionHeatPump)e).getAmbientTemperatureType().equals("WATER") && hasResidualHeatLowTemperatureSource ) {
    			//traceln("water ambientTemperatureType for LTresidual heat with heatpump check!");
    			((EAConversionHeatPump)e).setLinkedVariable(energyModel, "WATER", ((EAConversionHeatPump)e).linkedSourceEnergyAsset );
    			e.updateAmbientTemperature( ((EAConversionHeatPump)e).baseTemperatureReference );
    		}
    	}
    }
    */
    }
}
