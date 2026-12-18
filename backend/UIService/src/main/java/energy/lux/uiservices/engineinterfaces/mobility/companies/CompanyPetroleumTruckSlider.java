package energy.lux.uiservices.engineinterfaces.mobility.companies;

import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import energy.lux.uiservices.engineinterfaces.mobility.VehicleMixUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveCompanies;

public class CompanyPetroleumTruckSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van alle vrachtwagens op fossiele brandstof rijdt. "
                + "Als je deze schuif verhoogt dan wordt eerst geprobeerd elektrische vrachtwagens te vervangen door "
                + "vrachtwagens die rijden op fossiele brandstof. "
                + "Eventueel daarna worden vrachtwagens die rijden op waterstof omgezet in vrachtwagens die rijden op "
                + "fossiele brandstof. "
                + "Als je deze schuif verlaagt dan worden vrachtwagens die rijden op fossiele brandstof omgezet naar "
                + "elektrische vrachtwagens. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of all trucks runs on fossil fuel. "
                + "If you raise this slider, the model first tries to replace electric trucks with trucks running on "
                + "fossil fuel. "
                + "After that, if needed, trucks running on hydrogen are converted into trucks running on fossil fuel. "
                + "If you lower this slider, trucks running on fossil fuel are converted into electric trucks. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.COMPANY_TRUCKS_PETROLEUM_PCT,
                "Vrachtwagens - Fossiele brandstof",
                "Trucks - Fossil fuel",
                "mob_companies3",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> VehicleMixUtil.vehicleMix_pct(
                        m,
                        getActiveCompanies(gcs),
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                (m, v, gcs) -> VehicleMixUtil.setVehicleMix_pct(
                        m,
                        v,
                        getActiveCompanies(gcs),
                        OL_VehicleType.TRUCK,
                        OL_EnergyCarriers.PETROLEUM_FUEL
                ),
                null
        );
    }
}
