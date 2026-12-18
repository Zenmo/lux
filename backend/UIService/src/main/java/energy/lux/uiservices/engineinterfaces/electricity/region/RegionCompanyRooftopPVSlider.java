package energy.lux.uiservices.engineinterfaces.electricity.region;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import java.util.List;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionCompanyRooftopPVSlider implements I_InputDefImplementation {
    public static final String COMPANY_PV_NAME = "large scale rooftop PV";

    @Override
    public String getDutchDescription() {
        return null;
    }

    @Override
    public String getEnglishDescription() {
        return null;
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ElectricitySliderIds.REGION_COMPANY_ROOFTOP_PV_PCT,
                "Zon op dak bedrijven",
                "Rooftop PV companies",
                "el_region_production",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> companyRooftopPV_pct(getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> setCompanyRooftopPV_pct(
                        m,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }



    public static double companyRooftopPV_pct(List<GCNeighborhood> neighborhoods) {
        return RegionRooftopPVUtil.rooftopPV_pct(neighborhoods, COMPANY_PV_NAME, nbh -> nbh.rooftopPVPotentialCompanies_kW);
    }

    public static void setCompanyRooftopPV_pct(EnergyModel em, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        RegionRooftopPVUtil.setRooftopPV_pct(sliderValue_pct, neighborhoods, COMPANY_PV_NAME, nbh -> nbh.rooftopPVPotentialCompanies_kW);
    }

}
