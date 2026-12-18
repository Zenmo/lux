package energy.lux.uiservices.engineinterfaces.mobility.companies;

import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import energy.lux.uiservices.engineinterfaces.mobility.VehicleMixUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveCompanies;

public class CompanyPetroleumVanSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van alle bedrijfsbusjes op fossiele brandstof rijdt. "
                + "Als je deze schuif verhoogt dan worden elektrische busjes vervangen door busjes die rijden op "
                + "fossiele brandstof. "
                + "Als je deze schuif verlaagt dan worden busjes die rijden op fossiele brandstof omgezet naar "
                + "elektrische busjes. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of all company vans runs on fossil fuel. "
                + "If you raise this slider, electric vans are replaced by vans running on fossil fuel. "
                + "If you lower this slider, vans running on fossil fuel are converted into electric vans. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.COMPANY_VANS_PETROLEUM_PCT,
                "Busjes - Fossiele brandstof",
                "Vans - Fossil fuel",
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
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                (m, v, gcs) -> VehicleMixUtil.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
                        OL_VehicleType.VAN,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                null
        );
    }
}
