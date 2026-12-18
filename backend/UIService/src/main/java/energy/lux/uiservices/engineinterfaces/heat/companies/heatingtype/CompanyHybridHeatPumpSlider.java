package energy.lux.uiservices.engineinterfaces.heat.companies.heatingtype;

import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.heat.HeatingSystemsUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveCompanies;

public class CompanyHybridHeatPumpSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van de bedrijven verwarmen met een hybride warmtepomp. "
                + "Dit heeft betrekking op het verwarmen van de ruimtes, de vraag naar warm water en eventuele "
                + "bedrijfsprocessen. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the companies heats with a hybrid heat pump. "
                + "This covers space heating, the demand for hot water and any business processes. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                HeatSliderIds.COMPANY_HYBRID_HEATPUMP_PCT,
                "Bedrijven met hybride warmtepomp",
                "Companies with hybrid heat pump",
                "wm_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> HeatingSystemsUtil.heatingType_pct(
                        getActiveCompanies(gcs),
                        OL_GridConnectionHeatingType.HYBRID_HEATPUMP
                ),
                (m, v, gcs) -> HeatingSystemsUtil.setHeatingClamped(
                        m,
                        getActiveCompanies(gcs),
                        m.orderedCollections.orderedHeatingCompanies,
                        OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                        v
                ),
                (m, gcs) -> HeatingSystemsUtil.heatingTypeRange(
                        getActiveCompanies(gcs),
                        OL_GridConnectionHeatingType.HYBRID_HEATPUMP
                )
        );
    }
}
