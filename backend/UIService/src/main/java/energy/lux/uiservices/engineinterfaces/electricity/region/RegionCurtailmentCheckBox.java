package energy.lux.uiservices.engineinterfaces.electricity.region;

import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.CurtailmentUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionCurtailmentCheckBox implements I_InputDefImplementation {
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
                ElectricitySliderIds.REGION_CURTAILMENT,
                "Curtailment opwek",
                "Generation curtailment",
                "el_region_flex",
                0,
                InputType.CHECKBOX,
                (m, gcs) ->  CurtailmentUtil.curtailmentActive(getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> CurtailmentUtil.setCurtailment(
                        m,
                        v != 0,
                        getActiveNeighborhoods(gcs)
                )
        );
    }
}
