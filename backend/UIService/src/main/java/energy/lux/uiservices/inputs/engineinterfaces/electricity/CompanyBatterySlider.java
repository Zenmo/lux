package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAStorage;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumption;
import energy.lux.engine.optionlists.OL_EnergyAssetType;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class CompanyBatterySlider {
    // Reader
    public static double installedBattery_kWh(GridConnection gc) {
        return gc.p_batteryAsset != null ? gc.p_batteryAsset.getStorageCapacity_kWh() : 0;
    }

    // RangeReader
    public static double[] batteryRange_kWh(GridConnection gc) {
        double min = Math.round(gc.v_liveAssetsMetaData.totalInstalledBatteryStorageCapacity_MWh * 1000);
        double max = Math.max(min * 2, 1000 + 1000 * Math.ceil(gc.v_liveAssetsMetaData.totalInstalledPVPower_kW / 1000.0));
        return new double[]{min, max};
    }

    // Effect
    public static void setBattery_kWh(EnergyModel em, double setBatteryCapacity_kWh, GridConnection gc) {
        J_EAStorageElectric batteryAsset = gc.p_batteryAsset;
        if (setBatteryCapacity_kWh == 0) {
            if (batteryAsset != null) {
                batteryAsset.removeEnergyAsset();
            }
        } else {
            double c_rate = 1.0 / em.avgc_data.avgRatioBatteryCapacity_v_Power();
            if (batteryAsset == null) {
                batteryAsset = new J_EAStorageElectric(
                        gc,
                        setBatteryCapacity_kWh * c_rate,
                        setBatteryCapacity_kWh,
                        0.5,
                        em.p_timeParameters
                );
            } else {
                if (batteryAsset.getStorageCapacity_kWh() != 0) {
                    c_rate = batteryAsset.getCapacityElectric_kW() / batteryAsset.getStorageCapacity_kWh();
                }
                batteryAsset.setStorageCapacity_kWh(setBatteryCapacity_kWh, gc);
                batteryAsset.setCapacityElectric_kW(c_rate * setBatteryCapacity_kWh);
            }
            // Add battery algorithm if it is not present
            if (gc.f_getBatteryManagement() == null) {
                gc.f_setBatteryManagement(new J_BatteryManagementSelfConsumption(gc, em.p_timeParameters));
            }
        }
    }
}
