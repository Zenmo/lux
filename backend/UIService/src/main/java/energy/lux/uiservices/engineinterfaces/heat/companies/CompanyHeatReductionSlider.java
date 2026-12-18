package energy.lux.uiservices.engineinterfaces.heat.companies;

import energy.lux.inputs.HeatSliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.heat.HeatReductionIncreaseUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveCompanies;

public class CompanyHeatReductionSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je de behoefte aan warmte voor bedrijven aanpassen. "
                + "Een positief percentage betekent dat ze minder warmte nodig hebben dan in het basisscenario. "
                + "Een negatief percentage betekent dat ze meer warmte nodig hebben. "
                + "Dit verandert niet de temperatuur in het gebouw, maar de benodigde hoeveelheid energie om te verwarmen. "
                + "Deze schuif gaat bijvoorbeeld over betere isolatie in de gebouwen.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can adjust the heat demand of companies. "
                + "A positive percentage means they need less heat than in the base scenario. "
                + "A negative percentage means they need more heat. "
                + "This does not change the temperature in the building, but the amount of energy needed to heat it. "
                + "This slider is about better insulation of the buildings, for example.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                HeatSliderIds.COMPANY_HEAT_DEMAND_REDUCTION_PCT,
                "Besparing warmte (bedrijven)",
                "Heat savings (companies)",
                "wm_companies",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> HeatReductionIncreaseUtil.heatDemandReduction_pct(getActiveCompanies(gcs)),
                (m, v, gcs) -> HeatReductionIncreaseUtil.setHeatDemandReduction_pct(m, v, getActiveCompanies(gcs)),
                null
        );
    }
}
