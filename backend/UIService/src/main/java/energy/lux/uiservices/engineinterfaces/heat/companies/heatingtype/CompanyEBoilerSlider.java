package energy.lux.uiservices.engineinterfaces.heat.companies.heatingtype;

import energy.lux.inputs.HeatSliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;

public class CompanyEBoilerSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van de bedrijven verwarmen met een elektrische boiler. "
                + "Dit heeft betrekking op het verwarmen van de ruimtes, de vraag naar warm water en eventuele "
                + "bedrijfsprocessen. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the companies heats with an electric boiler. "
                + "This covers space heating, the demand for hot water and any business processes. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                HeatSliderIds.COMPANY_EBOILER_PCT,
                "Bedrijven met e-boiler",
                "Companies with e-boiler",
                "wm_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                null,
                null,
                null,
                null,
                (m, gcs) -> true,
                "Not yet implemented.",
                List.of(),
                null,
                null,
                null,
                null
        );
    }
}
