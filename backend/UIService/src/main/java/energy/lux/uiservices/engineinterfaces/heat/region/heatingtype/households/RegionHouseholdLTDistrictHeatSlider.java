package energy.lux.uiservices.engineinterfaces.heat.region.heatingtype.households;

import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_Sectors;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.heat.region.heatingtype.RegionHeatingTypeUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionHouseholdLTDistrictHeatSlider implements I_InputDefImplementation {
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
        String id = HeatSliderIds.REGION_HOUSEHOLD_LT_DISTRICT_HEATING_PCT;
        String labelDutch = "L.T. bronnet warmtepomp";
        String labelEnglish = "LT heat grid with HP booster";
        String group = "wm_region_households";
        OL_Sectors sector = OL_Sectors.HOUSEHOLDS;
        OL_GridConnectionHeatingType heatingType = OL_GridConnectionHeatingType.LT_DISTRICTHEAT;
        return new InputDefDefault(
                id,
                labelDutch,
                labelEnglish,
                group,
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> RegionHeatingTypeUtil.heatingType_pct(
                        sector,
                        heatingType,
                        getActiveNeighborhoods(gcs)
                ),
                (m, v, gcs) -> RegionHeatingTypeUtil.setHeatingType_pct(
                        m,
                        sector,
                        heatingType,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }
}
