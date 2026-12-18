package energy.lux.uiservices.engineinterfaces.heat.companyDashboard;

import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.heat.HeatReductionIncreaseUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class DashboardHeatReductionSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je de behoefte aan warmte voor dit bedrijf aanpassen. "
                + "Een positief percentage betekent dat het minder warmte nodig heeft dan in het basisscenario. "
                + "Een negatief percentage betekent dat het meer warmte nodig heeft. "
                + "Dit verandert niet de temperatuur in het gebouw, maar de benodigde hoeveelheid energie om te verwarmen. "
                + "Deze schuif gaat bijvoorbeeld over betere isolatie in de gebouwen.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can adjust the heat demand of this company. "
                + "A positive percentage means it needs less heat than in the base scenario. "
                + "A negative percentage means it needs more heat. "
                + "This does not change the temperature in the building, but the amount of energy needed to heat it. "
                + "This slider is about better insulation of the buildings, for example.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                "sl_heatDemandCompanyReduction",
                "Besparing warmte",
                "Heat savings",
                "heat",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> HeatReductionIncreaseUtil.heatDemandReduction_pct(List.of(getSingle(gcs))),
                (m, v, gcs) -> HeatReductionIncreaseUtil.setHeatDemandReduction_pct(m, v, List.of(getSingle(gcs))),
                null
        ).withShown((m, gcs) -> HeatReductionIncreaseUtil.hasHeatDemand(getSingle(gcs)));
    }
}
