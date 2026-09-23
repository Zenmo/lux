package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;

public class WindFarmSlider {
    /**
     * Capacity standing on the slider's own connection. {@code null} — the set of connections handed
     * in carries no such connection — reads as nothing standing, which is what lets one slider serve
     * a screen whose connections have no synthetic one to drive.
     */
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

    /**
     * Wind already standing on every production site the slider ADDRESSES, its own synthetic connection
     * excluded. See {@link SolarFieldSlider#nonSliderSolarFields_ha} for why the list is a parameter.
     */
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
                    j_ea.setCapacityElectric_kW(allocatedWindPower_kW, gc);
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
