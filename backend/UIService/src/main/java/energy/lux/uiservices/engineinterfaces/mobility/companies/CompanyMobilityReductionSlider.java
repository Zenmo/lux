package energy.lux.uiservices.engineinterfaces.mobility.companies;

import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import energy.lux.uiservices.engineinterfaces.mobility.MobilityReductionIncreaseUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveCompanies;

public class CompanyMobilityReductionSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je de hoeveelheid transportbewegingen van wagens van bedrijven aanpassen. "
                + "Een positief percentage betekent dat ze minder kilometers per jaar rijden dan in het basisscenario. "
                + "Een negatief percentage betekent dat ze meer kilometers gaan rijden. "
                + "Deze schuif verandert niet het aantal voertuigen.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can adjust the amount of transport movements of vehicles from companies. "
                + "A positive percentage means they drive fewer kilometres per year than in the base scenario. "
                + "A negative percentage means they will drive more kilometres. "
                + "This slider does not change the number of vehicles.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.COMPANY_MOBILITY_DEMAND_REDUCTION_PCT,
                "Besparing transport",
                "Transport savings",
                "mob_companies1",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> MobilityReductionIncreaseUtil.transportSavings_pct(getActiveCompanies(gcs)),
                (m, v, gcs) -> MobilityReductionIncreaseUtil.setMobilityDemandReduction_pct(
                        m,
                        v,
                        getActiveCompanies(gcs)
                ),
                null
        );
    }
}
