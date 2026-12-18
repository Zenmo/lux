package energy.lux.uiservices.engineinterfaces.mobility.companies;

import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import energy.lux.uiservices.engineinterfaces.mobility.VehicleMixUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveCompanies;

public class CompanyElectricVanSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van alle bedrijfsbusjes elektrisch is. "
                + "Als je deze schuif verhoogt dan worden busjes die rijden op fossiele brandstof vervangen door "
                + "elektrische busjes. "
                + "Als je deze schuif verlaagt dan worden elektrische busjes omgezet naar busjes die rijden op "
                + "fossiele brandstof. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of all company vans is electric. "
                + "If you raise this slider, vans running on fossil fuel are replaced by electric vans. "
                + "If you lower this slider, electric vans are converted into vans running on fossil fuel. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.COMPANY_VANS_ELECTRIC_PCT,
                "Busjes - Elektrisch",
                "Vans - Electric",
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
                        OL_VehicleType.VAN,
                        OL_EnergyCarriers.ELECTRICITY
                ),
                (m, v, gcs) -> VehicleMixUtil.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
                        OL_VehicleType.VAN,
                        OL_EnergyCarriers.ELECTRICITY
                ),
                null
        );
    }
}
