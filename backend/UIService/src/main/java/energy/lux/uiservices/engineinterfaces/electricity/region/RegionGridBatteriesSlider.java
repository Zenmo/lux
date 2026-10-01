package energy.lux.uiservices.engineinterfaces.electricity.region;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDef;
import energy.lux.uiservices.inputs.InputType;

import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.Utilities.traceln;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionGridBatteriesSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return null;
    }

    @Override
    public String getEnglishDescription() {
        return null;
    }

    @Override
    public InputDef getInputDef() {
        return new InputDef(
                ElectricitySliderIds.REGION_GRID_BATTERIES_MWH,
                "Buurtbatterijen",
                "Neighbourhood batteries",
                "el_region_flex",
                0,
                1000,
                1,
                0,
                "MWh",
                InputType.SLIDER,
                (m, gcs) -> gridBatteries_MWh(getActiveNeighborhoods(gcs)),
                (m, v, gcs) -> f_setNBHGridBatteries(
                        m,
                        v * 1000,
                        getActiveNeighborhoods(gcs)
                ),
                null
        );
    }

    public static double gridBatteries_MWh(List<GCNeighborhood> neighborhoods) {
        double totalBatteryCapacity_kWh = 0.0;
        for (GCNeighborhood NBH : neighborhoods) {
            J_EAStorageElectric GridBattery = (J_EAStorageElectric) findFirst(NBH.c_storageAssets, EA -> EA instanceof J_EAStorageElectric);
            if (GridBattery != null) {
                totalBatteryCapacity_kWh += GridBattery.getStorageCapacity_kWh();
            }
        }
        return totalBatteryCapacity_kWh / 1000.0;
    }

    public static void f_setNBHGridBatteries(EnergyModel em, double storageCapacity_kWh, List<GCNeighborhood> neighborhoods) {
        double storageCapacityPerNbh = storageCapacity_kWh / neighborhoods.size();

        for (GCNeighborhood NBH : neighborhoods) {
            J_EAStorageElectric GridBattery = (J_EAStorageElectric) findFirst(NBH.c_storageAssets, EA -> EA instanceof J_EAStorageElectric);
            GridBattery.setStorageCapacity_kWh(storageCapacityPerNbh, NBH);
            double capacityElectric_kW = storageCapacityPerNbh / em.avgc_data.avgRatioBatteryCapacity_v_Power();
            GridBattery.setCapacityElectric_kW(capacityElectric_kW);
        }

        double totalBatteryCapacity = 0.0;
        double totalBatteryPower = 0.0;
        for (GCNeighborhood NBH : neighborhoods) {
            J_EAStorageElectric GridBattery = (J_EAStorageElectric) findFirst(NBH.c_storageAssets, EA -> EA instanceof J_EAStorageElectric);
            totalBatteryCapacity += GridBattery.getStorageCapacity_kWh();
            totalBatteryPower += GridBattery.getCapacityElectric_kW();
        }
        traceln("Tot battery power MW = " + roundToInt(totalBatteryPower / 1000) + " tot battery cap MWh = " + roundToInt(totalBatteryCapacity / 1000));
    }
}
