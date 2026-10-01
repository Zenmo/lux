package energy.lux.uiservices.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getEnergyProductionSites;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSliderSolarFarm;

public class SolarFieldSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen hoeveel zonneparken er in het model zitten. "
                + "1 hectare zonnepark heeft een piekopwek van 1 MW. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set how many solar farms are in the model. "
                + "1 hectare of solar farm has a peak output of 1 MW. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                ElectricitySliderIds.LARGE_SCALE_PV_HA,
                "Zon op land",
                "Ground-mounted solar",
                "el_collective",
                0,
                50,
                0.1,
                0,
                "ha",
                InputType.SLIDER,
                (m, gcs) -> capacity_ha(m, getSliderSolarFarm(gcs))
                        + nonSliderSolarFields_ha(m, getSliderSolarFarm(gcs), getEnergyProductionSites(gcs)),
                (m, v, gcs) -> setSolarField_ha(
                        m,
                        Math.max(0, v - nonSliderSolarFields_ha(m, getSliderSolarFarm(gcs), getEnergyProductionSites(gcs))),
                        List.of(getSliderSolarFarm(gcs))
                ),
                (m, gcs) -> range_MWh(m, getSliderSolarFarm(gcs), getEnergyProductionSites(gcs))
        );
    }

    public static double capacity_ha(EnergyModel em, GCEnergyProduction gc) {
        if (gc == null) {
            return 0;
        }
        double capacity_kWp = 0;
        for (J_EAProduction ea : gc.c_productionAssets) {
            if (ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC) {
                capacity_kWp += ea.getCapacityElectric_kW();
            }
        }
        return capacity_kWp / em.avgc_data.avgSolarFieldPower_kWppha();
    }

    // Range Reader
    public static double[] range_MWh(EnergyModel em, GCEnergyProduction gc, List<GCEnergyProduction> productionSites) {
        double min = nonSliderSolarFields_ha(em, gc, productionSites);
        return new double[] {min, min + 50};
    }

    public static double nonSliderSolarFields_ha(
            EnergyModel em,
            GCEnergyProduction sliderGC,
            List<GCEnergyProduction> productionSites
    ) {
        double total_ha = 0;
        for (GCEnergyProduction gc : productionSites) {
            if (gc != sliderGC && gc.f_isActive()) {
                total_ha += capacity_ha(em, gc);
            }
        }
        return total_ha;
    }

    // Effect
    public static void setSolarField_ha(
            EnergyModel em,
            double allocatedSolarField_ha,
            List<GCEnergyProduction> gcListProduction
    ) {
        for (GCEnergyProduction gc : gcListProduction) {
            for (J_EAProduction j_ea : gc.c_productionAssets) {
                if (j_ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC) {
                    if (!gc.f_isActive()) {
                        gc.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
                    }
                    double allocatedSolarField_kW = allocatedSolarField_ha * em.avgc_data.avgSolarFieldPower_kWppha();
                    j_ea.setCapacityElectric_kW(allocatedSolarField_kW, gc);
                    gc.v_liveConnectionMetaData.setCapacities_kW(
                            gc.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(),
                            allocatedSolarField_kW,
                            allocatedSolarField_kW
                    );
                    if (allocatedSolarField_ha == 0) {
                        gc.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
                    }
                    break;
                }
            }
        }
    }
}
