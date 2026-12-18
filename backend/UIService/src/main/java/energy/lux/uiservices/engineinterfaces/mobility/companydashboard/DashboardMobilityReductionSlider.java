package energy.lux.uiservices.engineinterfaces.mobility.companydashboard;

import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import energy.lux.uiservices.engineinterfaces.mobility.MobilityReductionIncreaseUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class DashboardMobilityReductionSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je de hoeveelheid transportbewegingen van wagens van dit bedrijf aanpassen. "
                + "Een positief percentage betekent dat ze minder kilometers per jaar rijden dan in het basisscenario. "
                + "Een negatief percentage betekent dat ze meer kilometers gaan rijden. "
                + "Deze schuif verandert niet het aantal voertuigen.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can adjust the amount of transport movements of vehicles of this company. "
                + "A positive percentage means they drive fewer kilometres per year than in the base scenario. "
                + "A negative percentage means they will drive more kilometres. "
                + "This slider does not change the number of vehicles.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                "sl_mobilityDemandCompanyReduction",
                "Besparing transport",
                "Transport savings",
                "mobility",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> MobilityReductionIncreaseUtil.transportSavings_pct(List.of(getSingle(gcs))),
                (m, v, gcs) -> MobilityReductionIncreaseUtil.setMobilityDemandReduction_pct(m, v, List.of(getSingle(gcs))),
                null
        );
    }
}
