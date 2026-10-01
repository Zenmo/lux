package energy.lux.uiservices.engineinterfaces.heat.region.heatreduction;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_ProfileAsset;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementNeighborhood;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_Sectors;

import java.util.List;

public class RegionHeatSavingsUtil {

    public static double heatSavings_pct(OL_Sectors sector, List<GCNeighborhood> neighborhoods) {
        double totalBaseHeat_kWh = 0;
        double totalSavedHeat_kWh = 0;
        for (GCNeighborhood NBH : neighborhoods) {
            if (NBH.f_getHeatingManagement() instanceof J_HeatingManagementNeighborhood heatingManagement) {
                I_ProfileAsset heatBase = heatingManagement.getHeatDemandProfile(sector, OL_GridConnectionHeatingType.GAS_BURNER);
                if (heatBase != null) {
                    double base_kWh = heatBase.getBaseConsumption_kWh();
                    totalBaseHeat_kWh += base_kWh;
                    totalSavedHeat_kWh += base_kWh * heatingManagement.getHeatSavings_fr(sector);
                }
            }
        }
        return totalBaseHeat_kWh > 0 ? totalSavedHeat_kWh / totalBaseHeat_kWh * 100.0 : 0;
    }

    public static void setHeatSavings_pct(EnergyModel em, OL_Sectors sector, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        for (GCNeighborhood NBH : neighborhoods) {
            if (NBH.f_getHeatingManagement() instanceof J_HeatingManagementNeighborhood heatingManagement) {
                heatingManagement.setHeatSavings_fr(sector, sliderValue_pct / 100.0);
            }
        }
    }
}
