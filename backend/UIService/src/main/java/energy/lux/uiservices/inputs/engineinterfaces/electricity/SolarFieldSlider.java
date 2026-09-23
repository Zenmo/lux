package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import java.util.List;

public class SolarFieldSlider {
    /**
     * Capacity standing on the slider's own connection. {@code null} — the set of connections handed
     * in carries no such connection — reads as nothing standing, which is what lets one slider serve
     * a screen whose connections have no synthetic one to drive.
     */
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

    /**
     * Solar already standing on every production site the slider ADDRESSES, its own synthetic connection
     * excluded — the floor this slider adds on top of.
     *
     * <p>{@code productionSites} is {@code f_getAllSliderGridConnections_production()}: the model's sites for
     * the main screen, an energy hub's own for the hub dashboard. Counting the model's here for a hub would
     * put the area's solar farms in the hub's floor, and the first tens of hectares of the hub's slider would
     * then move nothing at all.
     */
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
