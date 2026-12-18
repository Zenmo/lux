package energy.lux.uiservices.engineinterfaces.mobility.companies;

import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import energy.lux.uiservices.engineinterfaces.mobility.VehicleMixUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveCompanies;

public class CompanyElectricCarSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van alle auto's van bedrijven elektrisch is. "
                + "Als je deze schuif verhoogt dan worden auto's die rijden op fossiele brandstof vervangen door "
                + "elektrische auto's. "
                + "Als je deze schuif verlaagt dan worden elektrische auto's omgezet naar auto's die rijden op fossiele "
                + "brandstof. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of all company cars is electric. "
                + "If you raise this slider, cars running on fossil fuel are replaced by electric cars. "
                + "If you lower this slider, electric cars are converted into cars running on fossil fuel. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.COMPANY_CARS_ELECTRIC_PCT,
                "Auto's - Elektrisch",
                "Cars - Electric",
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
                        OL_EnergyCarriers.ELECTRICITY
                ),
                (m, v, gcs) -> VehicleMixUtil.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
                        OL_VehicleType.CAR,
                        OL_EnergyCarriers.ELECTRICITY
                ),
                null
        );
    }
}
