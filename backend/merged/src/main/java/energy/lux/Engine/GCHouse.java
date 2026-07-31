package energy.lux.Engine;

import energy.lux.Engine.DataClasses.J_PBLParameters;
import energy.lux.Engine.DataClasses.J_TimeVariables;

import energy.lux.Engine.OptionLists.OL_EnergyCarriers;
import energy.lux.Engine.OptionLists.OL_HouseholdCookingMethod;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

public class GCHouse extends GridConnection {
    // PHASE2B port-gap fix: removed the extractor's shadow of GridConnection.energyModel/connections
    // (kept the subtype-specific fields below).
    public int p_buildYear;
    public boolean p_eigenOprit;
    public OL_HouseholdCookingMethod p_cookingMethod;
    public J_PBLParameters p_PBLParameters;

    // ---- AdditionalClassCode ----
    @Override
    public void f_operateFlexAssets(J_TimeVariables timeVariables) {
        f_operateFlexAssets_overwrite(timeVariables);
    }

    // ---- Functions ----
    public void f_operateFlexAssets_overwrite(J_TimeVariables timeVariables) {
        f_manageCookingTracker(timeVariables);
        // f_manageAirco(timeVariables);
        super.f_operateFlexAssets(timeVariables);
    }

    protected void f_manageCookingTracker(J_TimeVariables timeVariables) {
        // Add heat from cooking assets to house
        if (p_cookingTracker != null) {
            // check for presence of cooking asset
            // also calls f_updateAllFlows in HOB asset
            p_cookingTracker.manageActivities(timeVariables);

            double residualHeatGasPit_kW = -p_cookingTracker.getHob().getLastFlows().get(OL_EnergyCarriers.HEAT);
            throw new RuntimeException(
                    "Cooking trackers and HOBs are not properly integrated with current heating management!"
            );
            /*if (p_BuildingThermalAsset != null) {
      	p_BuildingThermalAsset.v_powerFraction_fr += residualHeatGasPit_kW / p_BuildingThermalAsset.getCapacityHeat_kW(); // Does this work out correctly with new heatingManagement structure??
      }*/
        }
    }
}
