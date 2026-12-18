package energy.lux.uiservices.engineinterfaces.electricity.companydashboard;

import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.ElectricityReductionIncreaseUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class DashboardElectricityReductionSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je het basisverbruik van stroom voor dit bedrijf aanpassen. "
                + "Een positief percentage betekent dat het minder verbruikt dan in het basisscenario. "
                + "Een negatief percentage betekent dat het verbruik is toegenomen. "
                + "Dit past niet de hoeveelheid stroombehoefte aan voor specifieke apparaten die apart in het model zitten "
                + "zoals warmtepompen en elektrische auto's. "
                + "Zie hiervoor de besparingsschuif voor warmte of transport.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can adjust the base electricity consumption of this company. "
                + "A positive percentage means it consumes less than in the base scenario. "
                + "A negative percentage means its consumption has increased. "
                + "This does not adjust the electricity demand of specific appliances that are modelled separately, "
                + "such as heat pumps and electric cars. "
                + "For those, see the savings slider for heat or transport.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                "sl_electricityDemandCompanyReduction",
                "Besparing elektriciteit",
                "Electricity savings",
                "electricity",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> ElectricityReductionIncreaseUtil.demandSavings_pct(List.of(getSingle(gcs))),
                (m, v, gcs) -> ElectricityReductionIncreaseUtil.setElectricityDemandReduction_pct(m, v, List.of(getSingle(gcs))),
                null
        );
    }
}
