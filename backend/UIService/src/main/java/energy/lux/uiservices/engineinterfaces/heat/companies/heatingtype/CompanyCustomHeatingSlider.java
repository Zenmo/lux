package energy.lux.uiservices.engineinterfaces.heat.companies.heatingtype;

import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.heat.HeatingSystemsUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveCompanies;
import java.util.List;

public class CompanyCustomHeatingSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Deze schuif is puur visueel. "
                + "In deze schuif is weergegeven welk aandeel van de bedrijven verwarmen met een speciaal warmtesysteem. "
                + "Een Custom systeem betekent hier een systeem dat bestaat uit meerdere verschillende warmteproducerende "
                + "apparaten of andere complexe situaties. "
                + "Omdat deze systemen zo complex zijn, zijn ze niet simpelweg te vervangen door een enkel ander systeem. "
                + "Daarom kan je deze schuif ook niet aanpassen.";
    }

    @Override
    public String getEnglishDescription() {
        return "This slider is purely visual. "
                + "It shows what share of the companies heats with a custom heating system. "
                + "A Custom system here means a system that consists of several different heat-producing devices, "
                + "or other complex situations. "
                + "Because these systems are so complex, they cannot simply be replaced by a single other system. "
                + "That is why you cannot adjust this slider.";
    }

    @Override
    public InputDefDefault getInputDef() {
        // Read-only: no effect, and disabled so the frontend shows it greyed out instead of letting it be dragged.
        // No disabledReason, so the info button shows the description above, which already says why.
        return new InputDefDefault(
                HeatSliderIds.COMPANY_CUSTOM_HEATING_PCT,
                "Bedrijven met custom verwarmingssysteem",
                "Companies with custom heating system",
                "wm_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> HeatingSystemsUtil.heatingType_pct(
                        getActiveCompanies(gcs),
                        OL_GridConnectionHeatingType.CUSTOM
                ),
                null,
                null,
                (m, gcs) -> HeatingSystemsUtil.heatingTypeRange(
                        getActiveCompanies(gcs),
                        OL_GridConnectionHeatingType.CUSTOM
                ),
                (m, gcs) -> true,
                null,
                List.of(),
                null,
                null,
                null,
                null
        );
    }
}
