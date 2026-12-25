package energy.lux.uiservices.engineinterfaces.electricity.collective;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.EAStorageElectric;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getGridBatteries;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSliderBattery;

public class GridBatterySlider implements I_InputDefImplementation {

    // TODO: Check the management choice of these batteries.

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen hoe groot de netbatterij is. "
                + "Deze batterij probeert het profiel van het gehele model vlak te trekken.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set the size of the grid battery. "
                + "This battery tries to flatten the profile of the entire model.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ElectricitySliderIds.GRID_BATTERIES_MWH,
                "Netbatterij capaciteit",
                "Grid battery capacity",
                "el_collective",
                0,
                1000,
                0.1,
                0,
                "MWh",
                InputType.SLIDER,
                (m, gcs) -> capacity_MWh(getSliderBattery(gcs))
                        + nonSliderGridBatteries_MWh(getSliderBattery(gcs), getGridBatteries(gcs)),
                (m, v, gcs) -> setGridBatteries_kWh(
                        m,
                        Math.max(0, v - nonSliderGridBatteries_MWh(getSliderBattery(gcs), getGridBatteries(gcs)))
                                * 1000.0,
                        List.of(getSliderBattery(gcs))
                ),
                (m, gcs) -> range_MWh(m, getSliderBattery(gcs), getGridBatteries(gcs))
        );
    }

    public static double capacity_MWh(GCGridBattery gc) {
        if (gc == null || gc.batteryAsset == null) {
            return 0.0;
        }
        return gc.batteryAsset.getStorageCapacity_kWh() / 1000.0;
    }

    // Range Reader
    public static double[] range_MWh(EnergyModel em, GCGridBattery gc, List<GCGridBattery> gridBatteries) {
        double min = nonSliderGridBatteries_MWh(gc, gridBatteries);
        return new double[] {min, min + 20};
    }

    public static double nonSliderGridBatteries_MWh(
            GCGridBattery sliderGC,
            List<GCGridBattery> gridBatteries
    ) {
        double total_MWh = 0;
        for (GCGridBattery gc : gridBatteries) {
            if (gc != sliderGC && gc.isActive()) {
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
            if (gc.batteryAsset == null) {
                throw new RuntimeException("GCGridBattery found without batteryAsset");
            }
            EAStorageElectric batteryAsset = gc.batteryAsset;
            if (!gc.isActive()) {
                gc.setActive(true, em.timeParameters, em.timeVariables);
            }

            double allocatedElecticCapacity_kW =
                    allocatedStorageCapacity_kWh / em.averageGCData.averageRatioBatteryCapacityVersusPower();
            if (batteryAsset.getCapacityElectric_kW() > 0 && batteryAsset.getStorageCapacity_kWh() > 0) {
                // keep power/storage ratio
                allocatedElecticCapacity_kW = allocatedStorageCapacity_kWh * (batteryAsset.getCapacityElectric_kW() / batteryAsset.getStorageCapacity_kWh());
            }
            batteryAsset.setCapacityElectric_kW(allocatedElecticCapacity_kW);
            batteryAsset.setStorageCapacity_kWh(allocatedStorageCapacity_kWh);
            gc.liveConnectionMetaData.setCapacities_kW(
                    allocatedElecticCapacity_kW,
                    allocatedElecticCapacity_kW,
                    allocatedElecticCapacity_kW
            );

            if (allocatedStorageCapacity_kWh == 0) {
                gc.setActive(false, em.timeParameters, em.timeVariables);
            }
        }
    }
}
