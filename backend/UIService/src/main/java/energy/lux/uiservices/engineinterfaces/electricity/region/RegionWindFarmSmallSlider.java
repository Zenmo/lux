package energy.lux.uiservices.engineinterfaces.electricity.region;

import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionWindFarmSmallSlider implements I_InputDefImplementation {
    private final LoaderRandom rng;

    public RegionWindFarmSmallSlider( LoaderRandom rng) {
        this.rng = rng;
    }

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
        String id = ElectricitySliderIds.REGION_WIND_SMALL_NB;
        String labelDutch = "Klein (15m, 5kW)";
        String labelEnglish = "Small (15m, 5kW)";
        double max = 1000;
        double ratedPower_kW = RegionWindfarmUtil.SMALL_SCALE_WIND_POWER_KW;
        return new InputDefDefault(
                id,
                labelDutch,
                labelEnglish,
                "el_region_production",
                0,
                max,
                1,
                0,
                "",
                InputType.SLIDER,
                (m, gcs) -> RegionWindfarmUtil.nbWindturbines(ratedPower_kW, getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> RegionWindfarmUtil.setWindturbines(
                        m,
                        v,
                        ratedPower_kW,
                        getActiveNeighborhoods(gcs),
                        this.rng
                ),
                null
        );
    }
}
