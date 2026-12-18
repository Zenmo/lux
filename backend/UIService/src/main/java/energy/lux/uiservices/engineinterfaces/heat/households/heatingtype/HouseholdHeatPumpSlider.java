package energy.lux.uiservices.engineinterfaces.heat.households.heatingtype;

import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.heat.HeatingSystemsUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;

public class HouseholdHeatPumpSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van de huizen verwarmen met een elektrische warmtepomp. "
                + "Dit heeft betrekking op het verwarmen van de ruimtes en de vraag naar warm water. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the homes heats with an electric heat pump. "
                + "This covers space heating and the demand for hot water. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                HeatSliderIds.HOUSEHOLD_HEAT_PUMP_PCT,
                "Woningen met warmtepomp (elektrisch)",
                "Homes with heat pump (electric)",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> HeatingSystemsUtil.heatingType_pct(
                        getActiveHouses(gcs),
                        OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
                ),
                (m, v, gcs) -> HeatingSystemsUtil.setHeatingClamped(
                        m,
                        getActiveHouses(gcs),
                        m.orderedCollections.orderedHeatingHouses,
                        OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                        v
                ),
                (m, gcs) -> HeatingSystemsUtil.heatingTypeRange(
                        getActiveHouses(gcs),
                        OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
                )
        );
    }
}
