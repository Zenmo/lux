package energy.lux.uiservices.engineinterfaces.mobility.companies;

import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import energy.lux.uiservices.engineinterfaces.mobility.VehicleMixUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveCompanies;

public class CompanyHydrogenCarSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van alle bedrijfsauto's op waterstof rijdt. "
                + "Als je deze schuif verhoogt dan wordt eerst geprobeerd auto's die rijden op fossiele brandstof "
                + "te vervangen door auto's die rijden op waterstof. "
                + "Eventueel daarna worden elektrische auto's omgezet in auto's die rijden op waterstof. "
                + "Als je deze schuif verlaagt dan worden auto's die rijden op waterstof omgezet naar auto's "
                + "die rijden op fossiele brandstof. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of all company cars runs on hydrogen. "
                + "If you raise this slider, the model first tries to replace cars running on fossil fuel with cars "
                + "running on hydrogen. "
                + "After that, if needed, electric cars are converted into cars running on hydrogen. "
                + "If you lower this slider, cars running on hydrogen are converted into cars running on fossil fuel. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }
    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.COMPANY_CARS_HYDROGEN_PCT,
                "Auto's - Waterstof",
                "Cars - Hydrogen",
                "mob_companies2",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> VehicleMixUtil.vehicleMix_pct(
                        m,
                        getActiveCompanies(gcs),
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.HYDROGEN
                ),
                (m, v, gcs) -> VehicleMixUtil.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.HYDROGEN
                ),
                null
        );
    }
}
