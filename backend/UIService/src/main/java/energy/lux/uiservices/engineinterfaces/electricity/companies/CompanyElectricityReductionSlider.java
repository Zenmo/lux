package energy.lux.uiservices.engineinterfaces.electricity.companies;

import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.ElectricityReductionIncreaseUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveCompanies;

public class CompanyElectricityReductionSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je het basisverbruik van stroom voor bedrijven aanpassen. "
                + "Een positief percentage betekent dat ze minder verbruiken dan in het basisscenario. "
                + "Een negatief percentage betekent dat het verbruik is toegenomen. "
                + "Dit past niet de hoeveelheid stroombehoefte aan voor specifieke apparaten die apart in het model zitten "
                + "zoals warmtepompen en elektrische auto's. "
                + "Zie hiervoor de besparingsschuif in de tabjes warmte of transport.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can adjust the base electricity consumption of companies. "
                + "A positive percentage means they consume less than in the base scenario. "
                + "A negative percentage means their consumption has increased. "
                + "This does not adjust the electricity demand of specific appliances that are modelled separately, "
                + "such as heat pumps and electric cars. "
                + "For those, see the savings slider in the heat or transport tabs.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ElectricitySliderIds.COMPANY_DEMAND_REDUCTION_PCT,
                "Besparing elektriciteitsverbruik",
                "Electricity consumption savings",
                "el_companies",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> ElectricityReductionIncreaseUtil.demandSavings_pct(getActiveCompanies(gcs)),
                (m, v, gcs) -> ElectricityReductionIncreaseUtil.setElectricityDemandReduction_pct(
                        m,
                        v,
                        getActiveCompanies(gcs)
                ),
                null
        );
    }
}
