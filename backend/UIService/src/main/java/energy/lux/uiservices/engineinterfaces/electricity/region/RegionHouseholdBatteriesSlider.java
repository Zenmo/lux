package energy.lux.uiservices.engineinterfaces.electricity.region;

import energy.lux.engine.energyassets.EAStorageElectric;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;

import java.util.List;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveNeighborhoods;

public class RegionHouseholdBatteriesSlider implements I_InputDefImplementation {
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
        return new InputDefDefault(ElectricitySliderIds.REGION_HOUSEHOLD_BATTERIES_PCT, "Huizen met batterij", "Houses with a battery", "el_region_flex", 0, 100, 1, 0, "%", InputType.SLIDER, (m, gcs) -> householdBatteries_pct(getActiveNeighborhoods(gcs)), (m, v, gcs) -> setHouseholdBatteries_pct(v, getActiveNeighborhoods(gcs)), null);
    }

    // Reader
    public static double householdBatteries_pct(List<GCNeighborhood> neighborhoods) {
        double totalHouseholds = 0.0;
        double totalHouseholdsWithBattery = 0.0;
        for (GCNeighborhood NBH : neighborhoods) {
            totalHouseholds += NBH.numberOfHouseholds;
            totalHouseholdsWithBattery += NBH.numberOfHouseholds * NBH.householdsWithBattery_pct / 100.0;
        }
        if (totalHouseholds == 0) {
            return 0.0;
        }
        return 100.0 * totalHouseholdsWithBattery / totalHouseholds;
    }

    // Home batteries are sized per neighbourhood: AVGC by default, the ETM's size in ETM scenarios.
    public static double householdBatteryCapacity_kWh(GCNeighborhood NBH) {
        return householdsWithBattery(NBH) * NBH.batteryStoragePerHousehold_kWh;
    }

    public static double householdBatteryPower_kW(GCNeighborhood NBH) {
        return householdsWithBattery(NBH) * NBH.batteryPowerPerHousehold_kW;
    }

    private static double householdsWithBattery(GCNeighborhood NBH) {
        return NBH.numberOfHouseholds * NBH.householdsWithBattery_pct / 100.0;
    }

    public static double householdsWithBattery_pct(GCNeighborhood NBH, double householdBatteryCapacity_kWh) {
        if (NBH.numberOfHouseholds == 0) {
            return 0.0;
        }
        if (!(NBH.batteryStoragePerHousehold_kWh > 0)) {
            throw new IllegalStateException("Neighbourhood " + NBH.gridConnectionID + " has no home battery size");
        }
        return 100.0 * householdBatteryCapacity_kWh / (NBH.numberOfHouseholds * NBH.batteryStoragePerHousehold_kWh);
    }

    // Effect
    public static void setHouseholdBatteries_pct(double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        for (GCNeighborhood NBH : neighborhoods) {
            EAStorageElectric GridBattery = (EAStorageElectric) findFirst(NBH.storageAssets, EA -> EA instanceof EAStorageElectric);
            // The grid battery part keeps its storage and power; only the home batteries change.
            double gridBatteryCapacity_kWh = RegionGridBatteriesSlider.gridBatteryCapacity_kWh(NBH);
            double gridBatteryPower_kW = Math.max(0.0, GridBattery.getCapacityElectric_kW() - householdBatteryPower_kW(NBH));
            NBH.householdsWithBattery_pct = sliderValue_pct;
            GridBattery.setStorageCapacity_kWh(gridBatteryCapacity_kWh + householdBatteryCapacity_kWh(NBH));
            GridBattery.setCapacityElectric_kW(gridBatteryPower_kW + householdBatteryPower_kW(NBH));
        }
    }
}
