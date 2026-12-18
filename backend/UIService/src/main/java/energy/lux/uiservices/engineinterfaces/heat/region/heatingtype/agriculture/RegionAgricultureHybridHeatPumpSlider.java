package energy.lux.uiservices.engineinterfaces.heat.region.heatingtype.agriculture;

import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_Sectors;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.heat.region.heatingtype.RegionHeatingTypeUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionAgricultureHybridHeatPumpSlider implements I_InputDefImplementation {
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
        String id = HeatSliderIds.REGION_AGRICULTURE_HYBRID_HEATPUMP_PCT;
        String labelDutch = "Hybride warmtepomp";
        String labelEnglish = "Hybrid heat pump";
        String group = "wm_region_agriculture";
        OL_Sectors sector = OL_Sectors.AGRICULTURE;
        OL_GridConnectionHeatingType heatingType = OL_GridConnectionHeatingType.HYBRID_HEATPUMP;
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
