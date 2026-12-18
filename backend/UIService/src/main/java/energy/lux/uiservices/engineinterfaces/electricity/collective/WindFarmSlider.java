package energy.lux.uiservices.engineinterfaces.electricity.collective;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getEnergyProductionSites;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSliderWindFarm;

public class WindFarmSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen hoeveel windmolens er in het model zitten. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set how many wind turbines are in the model. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ElectricitySliderIds.LARGE_SCALE_WIND_MW,
                "Wind op land",
                "Onshore wind",
                "el_collective",
                0,
                20,
                0.1,
                0,
                "MW",
                InputType.SLIDER,
                (m, gcs) -> capacity_MW(getSliderWindFarm(gcs))
                        + nonSliderWindFarms_MW(getSliderWindFarm(gcs), getEnergyProductionSites(gcs)),
                (m, v, gcs) -> setWindTurbines_MW(
                        m,
                        Math.max(0, v - nonSliderWindFarms_MW(getSliderWindFarm(gcs), getEnergyProductionSites(gcs))),
                        List.of(getSliderWindFarm(gcs))
                ),
                (m, gcs) -> range_MWh(m, getSliderWindFarm(gcs), getEnergyProductionSites(gcs))
        );
    }

    public static double capacity_MW(GCEnergyProduction gc) {
        if (gc == null) {
            return 0;
        }
        double capacity_kW = 0;
        for (J_EAProduction ea : gc.c_productionAssets) {
            if (ea.getEAType() == OL_EnergyAssetType.WINDMILL) {
                capacity_kW += ea.getCapacityElectric_kW();
            }
        }
        return capacity_kW / 1000.0;
    }

    // Range Reader
    public static double[] range_MWh(EnergyModel em, GCEnergyProduction gc, List<GCEnergyProduction> productionSites) {
        double min = nonSliderWindFarms_MW(gc, productionSites);
        return new double[] {min, min + 20};
    }

    public static double nonSliderWindFarms_MW(
            GCEnergyProduction sliderGC,
            List<GCEnergyProduction> productionSites
    ) {
        double total_MW = 0;
        for (GCEnergyProduction gc : productionSites) {
            if (gc != sliderGC && gc.f_isActive()) {
                total_MW += capacity_MW(gc);
            }
        }
        return total_MW;
    }

    // Effect
    public static void setWindTurbines_MW(
            EnergyModel em,
            double allocatedWindPower_MW,
            List<GCEnergyProduction> gcListProduction
    ) {
        for (GCEnergyProduction gc : gcListProduction) {
            for (J_EAProduction j_ea : gc.c_productionAssets) {
                if (j_ea.getEAType() == OL_EnergyAssetType.WINDMILL) {
                    if (!gc.f_isActive()) {
                        gc.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
                    }
                    double allocatedWindPower_kW = roundToInt(1000 * allocatedWindPower_MW);
                    j_ea.setCapacityElectric_kW(allocatedWindPower_kW);
                    gc.v_liveConnectionMetaData.setCapacities_kW(
                            gc.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(),
                            allocatedWindPower_kW,
                            allocatedWindPower_kW
                    );

                    if (allocatedWindPower_MW == 0) {
                        gc.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
                    }
                    break;
                }
            }
        }
    }
}
