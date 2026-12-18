package energy.lux.uiservices.engineinterfaces.electricity.region;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import java.util.List;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionHouseholdRooftopPVSlider implements I_InputDefImplementation {
    public static final String HOUSEHOLD_PV_NAME = "Household PV";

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
                ElectricitySliderIds.REGION_HOUSEHOLD_ROOFTOP_PV_PCT,
                "Zon op dak huishoudens",
                "Rooftop solar households",
                "el_region_production",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> householdRooftopPV_pct(getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> setHouseholdRooftopPV_pct(
                        m,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }

    // Reader
    public static double householdRooftopPV_pct(List<GCNeighborhood> neighborhoods) {
        return RegionRooftopPVUtil.rooftopPV_pct(neighborhoods, HOUSEHOLD_PV_NAME, nbh -> nbh.rooftopPVPotentialHouseholds_kW);
    }

    // Effect
    public static void setHouseholdRooftopPV_pct(EnergyModel em, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        RegionRooftopPVUtil.setRooftopPV_pct(sliderValue_pct, neighborhoods, HOUSEHOLD_PV_NAME, nbh -> nbh.rooftopPVPotentialHouseholds_kW);
    }

}
