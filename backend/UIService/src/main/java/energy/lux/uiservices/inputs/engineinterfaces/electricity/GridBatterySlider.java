package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GCGridBattery;
import java.util.List;

public class GridBatterySlider {
    /**
     * Capacity standing on the slider's own connection. {@code null} — the set of connections handed
     * in carries no such connection — reads as nothing standing, which is what lets one slider serve
     * a screen whose connections have no synthetic one to drive.
     */
    public static double capacity_MWh(GCGridBattery gc) {
        if (gc == null || gc.p_batteryAsset == null) {
            return 0.0;
        }
        return gc.p_batteryAsset.getStorageCapacity_kWh() / 1000.0;
    }

    // Range Reader
    public static double[] range_MWh(EnergyModel em, GCGridBattery gc, List<GCGridBattery> gridBatteries) {
        double min = nonSliderGridBatteries_MWh(gc, gridBatteries);
        return new double[] {min, min + 20};
    }

    /**
     * Storage already standing on every grid battery the slider ADDRESSES, its own synthetic connection
     * excluded. See {@code SolarFieldSlider.nonSliderSolarFields_ha} for why the list is a parameter.
     */
    public static double nonSliderGridBatteries_MWh(
            GCGridBattery sliderGC,
            List<GCGridBattery> gridBatteries
    ) {
        double total_MWh = 0;
        for (GCGridBattery gc : gridBatteries) {
            if (gc != sliderGC && gc.f_isActive()) {
                total_MWh += capacity_MWh(gc);
            }
        }
        return total_MWh;
    }

    // Effect
    public static void setGridBatteries_kWh(
            EnergyModel em,
            double allocatedStorageCapacity_kWh,
            List<GCGridBattery> gcListGridBatteries
    ) {
        for (GCGridBattery gc : gcListGridBatteries) {
            if (gc.p_batteryAsset == null) {
                throw new RuntimeException("GCGridBattery found without p_batteryAsset");
            }
            J_EAStorageElectric batteryAsset = gc.p_batteryAsset;
            if (!gc.f_isActive()) {
                gc.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
            }

            double allocatedElecticCapacity_kW =
                    allocatedStorageCapacity_kWh / em.avgc_data.avgRatioBatteryCapacity_v_Power();
            if (batteryAsset.getCapacityElectric_kW() > 0 && batteryAsset.getStorageCapacity_kWh() > 0) {
                // keep power/storage ratio
                allocatedElecticCapacity_kW = allocatedStorageCapacity_kWh * (batteryAsset.getStorageCapacity_kWh() / batteryAsset.getCapacityElectric_kW());
            }
            batteryAsset.setCapacityElectric_kW(allocatedElecticCapacity_kW);
            batteryAsset.setStorageCapacity_kWh(allocatedStorageCapacity_kWh, gc);
            gc.v_liveConnectionMetaData.setCapacities_kW(
                    allocatedElecticCapacity_kW,
                    allocatedElecticCapacity_kW,
                    allocatedElecticCapacity_kW
            );

            if (allocatedStorageCapacity_kWh == 0) {
                gc.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
            }
        }
    }
}
