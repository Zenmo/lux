package energy.lux.uiservices.engineinterfaces.heat.households.heatingtype;

import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.heat.HeatNetworkUtil;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;

public class HouseholdLTDistrictHeatingCheckbox implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze knop kun je alle huizen aansluiten op een laag-temperatuur warmtenet. "
                + "In de huizen wordt een warmtepomp geplaatst om de warmte verder op te waarderen. "
                + "Als er geen warmtebron ingesteld is voor het warmtenet dan wordt de warmte als import gerekend. "
                + "Verschuif je daarna een van de schuiven voor het type verwarming, "
                + "dan gaan alle huizen eerst weer van het warmtenet af.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this button you can connect all homes to a low-temperature heat network. "
                + "A heat pump is placed in the homes to raise the heat to a higher temperature. "
                + "If no heat source is set for the heat network, the heat is counted as import. "
                + "If you then move one of the heating type sliders, all homes first leave the heat network again.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                "household_lt_district_heating",
                "LT-warmtenet",
                "LT heat network",
                "wm_households",
                0,
                InputType.CHECKBOX,
                (m, gcs) -> HeatNetworkUtil.heatNetworkActive(
                        getActiveHouses(gcs),
                        OL_GridConnectionHeatingType.LT_DISTRICTHEAT
                ),
                (m, v, gcs) -> HeatNetworkUtil.setHeatNetwork(
                        m,
                        getActiveHouses(gcs),
                        OL_GridConnectionHeatingType.LT_DISTRICTHEAT,
                        v != 0
                )
        );
    }
}
