package energy.lux.uiservices.engineinterfaces.mobility.region;

import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionHouseholdMobilitySavingsSlider implements I_InputDefImplementation {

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
        String id = MobilitySliderIds.REGION_HOUSEHOLD_MOBILITY_SAVINGS_PCT;
        String labelDutch = "Mobiliteitskilometers";
        String labelEnglish = "Mobility kilometres";
        return new InputDefDefault(
                id,
                labelDutch,
                labelEnglish,
                "mob_region_households",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> RegionMobilitySavingsUtil.householdMobilitySavings_pct(getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> RegionMobilitySavingsUtil.setHouseholdMobilitySavings_pct(
                        m,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }
}
