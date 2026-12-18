package energy.lux.uiservices.engineinterfaces.mobility.region;

import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionHouseholdElectricCarsSlider implements I_InputDefImplementation {

    @Override
    public String getDutchDescription() {
        return null;
    }

    @Override
    public String getEnglishDescription() {
        return null;
    }

    @Override
    public InputDefDefault getInputDef() {
        String id = MobilitySliderIds.REGION_HOUSEHOLD_CARS_ELECTRIC_PCT;
        String labelDutch = "Elektrisch";
        String labelEnglish = "Electric";
        return new InputDefDefault(
                id,
                labelDutch,
                labelEnglish,
                "mob_region_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> RegionPersonalCarsUtil.electricCars_pct(getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> RegionPersonalCarsUtil.setVehiclesPersonalCars(
                        m,
                        RegionPersonalCarsUtil.ELECTRIC_SLIDER_INDEX,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }
}
