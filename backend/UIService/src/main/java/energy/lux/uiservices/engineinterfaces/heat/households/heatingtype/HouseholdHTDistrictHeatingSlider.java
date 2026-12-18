package energy.lux.uiservices.engineinterfaces.heat.households.heatingtype;

import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.heat.HeatingSystemsUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;

public class HouseholdHTDistrictHeatingSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van de huizen verwarmen via een hoog-temperatuur warmtenet. "
                + "Als er geen warmtebron ingesteld is voor het warmtenet dan wordt de warmte als import gerekend. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the homes heats via a high-temperature heat network. "
                + "If no heat source is set for the heat network, the heat is counted as import. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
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
