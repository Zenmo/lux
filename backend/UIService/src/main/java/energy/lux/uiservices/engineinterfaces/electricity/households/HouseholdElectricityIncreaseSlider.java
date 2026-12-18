package energy.lux.uiservices.engineinterfaces.electricity.households;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.engineinterfaces.electricity.ElectricityReductionIncreaseUtil;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;

public class HouseholdElectricityIncreaseSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je het basisverbruik van stroom voor huizen aanpassen. "
                + "Een positief percentage betekent dat ze meer verbruiken dan in het basisscenario. "
                + "Een negatief percentage betekent dat het verbruik is afgenomen. "
                + "Dit past niet de hoeveelheid stroombehoefte aan voor specifieke apparaten die apart in het model zitten "
                + "zoals warmtepompen en elektrische auto's. "
                + "Zie hiervoor de besparingsschuif in de tabjes warmte of transport.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can adjust the base electricity consumption of homes. "
                + "A positive percentage means they consume more than in the base scenario. "
                + "A negative percentage means their consumption has decreased. "
                + "This does not adjust the electricity demand of specific appliances that are modelled separately, "
                + "such as heat pumps and electric cars. "
                + "For those, see the savings slider in the heat or transport tabs.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ElectricitySliderIds.HOUSEHOLD_DEMAND_INCREASE_PCT,
                "Groei elektriciteitsverbruik",
                "Electricity consumption growth",
                "el_households",
                -50,
                50,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> demandIncrease_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> setElectricityDemandIncrease_pct(
                        m,
                        v,
                        getActiveHouses(gcs)
                ),
                null
        );
    }

    // Reader
    public static double demandIncrease_pct(List<? extends GridConnection> gcs) {
        return -ElectricityReductionIncreaseUtil.demandSavings_pct(gcs);
    }

    // Effect
    public static void setElectricityDemandIncrease_pct(
            EnergyModel em,
            double demandReduction_pct,
            List<? extends GridConnection> gcList
    ) {
        ElectricityReductionIncreaseUtil.setElectricityDemandReduction_pct(em, -demandReduction_pct, gcList);
    }
}
