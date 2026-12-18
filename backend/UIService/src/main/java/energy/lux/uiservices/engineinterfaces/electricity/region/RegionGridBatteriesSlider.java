package energy.lux.uiservices.engineinterfaces.electricity.region;

import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import java.util.List;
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
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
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
                null,
                null,
                null,
                (m, gcs) -> true,
                null,
                List.of(),
                null,
                null,
                null,
                null
        );
    }

    public static double gridBatteries_MWh(List<GCNeighborhood> neighborhoods) {
        double totalGridBatteryCapacity_kWh = 0.0;
        for (GCNeighborhood NBH : neighborhoods) {
            totalGridBatteryCapacity_kWh += gridBatteryCapacity_kWh(NBH);
        }
        return totalGridBatteryCapacity_kWh / 1000.0;
    }

    public static double gridBatteryCapacity_kWh(GCNeighborhood NBH) {
        J_EAStorageElectric GridBattery = (J_EAStorageElectric) findFirst(NBH.c_storageAssets, EA -> EA instanceof J_EAStorageElectric);
        if (GridBattery == null) {
            return 0.0;
        }
        return Math.max(0.0, GridBattery.getStorageCapacity_kWh() - RegionHouseholdBatteriesSlider.householdBatteryCapacity_kWh(NBH));
    }
}
