package energy.lux.uiservices.engineinterfaces.heat.region.heatreduction;

import energy.lux.engine.optionlists.OL_Sectors;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionAgricultureHeatReductionSlider implements I_InputDefImplementation {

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
        String id = HeatSliderIds.REGION_AGRICULTURE_HEAT_SAVINGS_PCT;
        String group = "wm_region_agriculture";
        OL_Sectors sector = OL_Sectors.AGRICULTURE;
        return new InputDefDefault(
                id,
                "Warmtevraag",
                "Heat demand",
                group,
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> RegionHeatSavingsUtil.heatSavings_pct(sector, getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> RegionHeatSavingsUtil.setHeatSavings_pct(
                        m,
                        sector,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }
}
