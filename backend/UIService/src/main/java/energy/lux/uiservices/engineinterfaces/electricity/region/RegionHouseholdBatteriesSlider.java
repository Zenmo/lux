package energy.lux.uiservices.engineinterfaces.electricity.region;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDef;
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
    public InputDef getInputDef() {
        return new InputDef(ElectricitySliderIds.REGION_HOUSEHOLD_BATTERIES_PCT, "Huizen met batterij", "Houses with a battery", "el_region_flex", 0, 100, 1, 0, "%", InputType.SLIDER, (m, gcs) -> householdBatteries_pct(getActiveNeighborhoods(gcs)), (m, v, gcs) -> setHouseholdBatteries_pct(m, v, getActiveNeighborhoods(gcs)), null);
    }

    // Reader
    public static double householdBatteries_pct(List<GCNeighborhood> neighborhoods) {
        double totalHouseholds = 0.0;
        double totalHouseholdsWithBattery = 0.0;
        for (GCNeighborhood NBH : neighborhoods) {
            totalHouseholds += NBH.p_nbHouseholds;
            totalHouseholdsWithBattery += NBH.p_nbHouseholds * NBH.householdsWithBattery_pct / 100.0;
        }
        if (totalHouseholds == 0) {
            return 0.0;
        }
        return 100.0 * totalHouseholdsWithBattery / totalHouseholds;
    }

    public static double householdBatteryCapacity_kWh(EnergyModel em, GCNeighborhood NBH) {
        return NBH.p_nbHouseholds * NBH.householdsWithBattery_pct / 100.0 * em.avgc_data.averageHouseholdBatteryStorageCapacity_kWh();
    }

    public static double householdsWithBattery_pct(EnergyModel em, GCNeighborhood NBH, double householdBatteryCapacity_kWh) {
        double fullHouseholdBatteryCapacity_kWh = NBH.p_nbHouseholds * em.avgc_data.averageHouseholdBatteryStorageCapacity_kWh();
        if (fullHouseholdBatteryCapacity_kWh == 0) {
            return 0.0;
        }
        return 100.0 * householdBatteryCapacity_kWh / fullHouseholdBatteryCapacity_kWh;
    }

    // Effect
    public static void setHouseholdBatteries_pct(EnergyModel em, double sliderValue_pct, List<GCNeighborhood> neighborhoods) {
        for (GCNeighborhood NBH : neighborhoods) {
            double gridBatteryCapacity_kWh = RegionGridBatteriesSlider.gridBatteryCapacity_kWh(em, NBH);
            NBH.householdsWithBattery_pct = sliderValue_pct;
            double storageCapacity_kWh = gridBatteryCapacity_kWh + householdBatteryCapacity_kWh(em, NBH);
            J_EAStorageElectric GridBattery = (J_EAStorageElectric) findFirst(NBH.c_storageAssets, EA -> EA instanceof J_EAStorageElectric);
            GridBattery.setStorageCapacity_kWh(storageCapacity_kWh, NBH);
            GridBattery.setCapacityElectric_kW(storageCapacity_kWh / em.avgc_data.avgRatioBatteryCapacity_v_Power());
        }
    }
}
