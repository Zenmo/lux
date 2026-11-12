package energy.lux.uiservices.engineinterfaces.heat.households.heatingtype;

import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.heat.HeatingSystemsUtil;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;

public class HouseholdHTDistrictHeatingSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze knop kun je alle huizen aansluiten op een hoog-temperatuur warmtenet. "
                + "Als er geen warmtebron ingesteld is voor het warmtenet dan wordt de warmte als import gerekend.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this button you can connect all homes to a high-temperature heat network. "
                + "If no heat source is set for the heat network, the heat is counted as import.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                HeatSliderIds.HOUSEHOLD_HT_DISTRICT_HEATING,
                "Woningen op warmtenet (HT)",
                "Homes on heat network (HT)",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> HeatingSystemsUtil.heatingType_pct(
                        getActiveHouses(gcs),
                        OL_GridConnectionHeatingType.DISTRICTHEAT
                ),
                (m, v, gcs) -> HeatingSystemsUtil.setHeatingClamped(
                        m,
                        getActiveHouses(gcs),
                        m.orderedCollections.orderedHeatingHouses,
                        OL_GridConnectionHeatingType.DISTRICTHEAT,
                        v
                ),
                (m, gcs) -> HeatingSystemsUtil.heatingTypeRange(
                        getActiveHouses(gcs),
                        OL_GridConnectionHeatingType.DISTRICTHEAT
                )
        );
    }
}
