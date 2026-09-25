package energy.lux.uiservices.inputs.engineinterfaces.heat;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementNeighborhood;
import java.util.List;

public class RegionIndustryHydrogenSlider {
    public static double hydrogenReplacement_pct(List<GCNeighborhood> neighborhoods) {
        double totalIndustry_HydrogenUsedForHeating = 0;
        int totalIndustries = 0;
        for (GCNeighborhood NBH : neighborhoods) {
            if (NBH.f_getHeatingManagement() instanceof J_HeatingManagementNeighborhood heatingManagement) {
                totalIndustry_HydrogenUsedForHeating += heatingManagement.getAmountOfHydrogenUseForHeating_industry_fr() * NBH.p_nbIndustry;
                totalIndustries += NBH.p_nbIndustry;
            }
        }
        return totalIndustry_HydrogenUsedForHeating / totalIndustries * 100.0;
    }

    public static void setHydrogenReplacement_pct(EnergyModel em, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        for (GCNeighborhood NBH : neighborhoods) {
            if (NBH.f_getHeatingManagement() instanceof J_HeatingManagementNeighborhood heatingManagement) {
                heatingManagement.setH2HeatingFr_industry(sliderValue_pct / 100.0);
            }
        }
    }
}
