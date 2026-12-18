package energy.lux.uiservices.engineinterfaces.electricity.region;

import energy.lux.engine.optionlists.OL_Sectors;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionAgricultureElectricityReduction implements I_InputDefImplementation {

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
        String id = ElectricitySliderIds.REGION_AGRICULTURE_ELECTRICITY_SAVINGS_PCT;
        String labelDutch = "Agricultuur";
        String labelEnglish = "Agriculture";
        OL_Sectors sector = OL_Sectors.AGRICULTURE;
        return new InputDefDefault(
                id,
                labelDutch,
                labelEnglish,
                "el_region_savings",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> RegionElectricitySavingsUtil.electricitySavings_pct(
                        sector,
                        getActiveNeighborhoods(gcs)
                ),
                (m, v, gcs) -> RegionElectricitySavingsUtil.setElectricitySavings_pct(
                        m,
                        sector,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }
}
