package energy.lux.uiservices.engineinterfaces.heat.region;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementNeighborhood;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;

import java.util.List;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionIndustryHydrogenSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return null;
    }

    @Override
    public String getEnglishDescription() {
        return null;
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                HeatSliderIds.REGION_INDUSTRY_HYDROGEN_PCT,
                "Aardgas vervangen door H2",
                "Replace natural gas with H2",
                "wm_region_industry",
                0,
                90,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> hydrogenReplacement_pct(getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> setHydrogenReplacement_pct(
                        m,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }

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
