package energy.lux.uiservices.engineinterfaces.mobility.region;

import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionCompanyFossilVehiclesSlider implements I_InputDefImplementation {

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
        String id = MobilitySliderIds.REGION_COMPANY_VEHICLES_FOSSIL_PCT;
        String labelDutch = "Fossiele brandstof";
        String labelEnglish = "Fossil fuel";
        return new InputDefDefault(
                id,
                labelDutch,
                labelEnglish,
                "mob_region_companies",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> RegionCompanyVehiclesUtil.companyVehicles_pct(
                        OL_EnergyCarriers.PETROLEUM_FUEL,
                        getActiveNeighborhoods(gcs)
                ),
                (m, v, gcs) -> RegionCompanyVehiclesUtil.setVehiclesCompanies(
                        m,
                        RegionCompanyVehiclesUtil.FOSSIL_FUEL_SLIDER_INDEX,
                        v,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }
}
