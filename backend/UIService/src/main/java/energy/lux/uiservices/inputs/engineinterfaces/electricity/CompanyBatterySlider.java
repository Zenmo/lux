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

    // Effect
    /**
     * {@code f_setBattery(GridConnection, double)} (UI_company/Functions.java, ALCODESTART::1713537591121) —
     * VERBATIM. 0 kWh removes the battery asset; otherwise it resizes (or creates) the electric storage asset,
     * keeping the asset's own C-rate when it already has one and falling back to the AVGC default
     * ({@code 1 / p_avgRatioBatteryCapacity_v_Power}) for a fresh battery, and installs
     * {@code J_BatteryManagementSelfConsumption} when the connection has no battery algorithm yet.
     *
     * <p>The only edit vs the source is the two {@code zero_Interface.energyModel.*} qualifiers, which become the
     * {@code em} parameter — the standard headless requalification declared throughout the collection-wide input effects.
     */
    public static void setBattery(EnergyModel em, GridConnection GC, double setBatteryCapacity_kWh) {
        J_EAStorage batteryAsset =
                findFirst(GC.c_storageAssets, p -> p.getEAType() == OL_EnergyAssetType.STORAGE_ELECTRIC);

        if (setBatteryCapacity_kWh == 0) {
            if (batteryAsset != null) {
                batteryAsset.removeEnergyAsset();
            }
        } else {
            double c_rate = 1.0 / em.avgc_data.avgRatioBatteryCapacity_v_Power();
            if (batteryAsset == null) {
                batteryAsset = new J_EAStorageElectric(
                        GC,
                        setBatteryCapacity_kWh * c_rate,
                        setBatteryCapacity_kWh,
                        0.5,
                        em.p_timeParameters
                );
            } else {
                if (batteryAsset.getStorageCapacity_kWh() != 0) {
                    c_rate = ((J_EAStorageElectric) batteryAsset).getCapacityElectric_kW() / ((J_EAStorageElectric) batteryAsset)
                            .getStorageCapacity_kWh();
                }
                ((J_EAStorageElectric) batteryAsset).setStorageCapacity_kWh(setBatteryCapacity_kWh, GC);
                ((J_EAStorageElectric) batteryAsset).setCapacityElectric_kW(c_rate * setBatteryCapacity_kWh);
            }
            // Add battery algorithm if it is not present
            if (GC.f_getBatteryManagement() == null) {
                GC.f_setBatteryManagement(new J_BatteryManagementSelfConsumption(GC, em.p_timeParameters));
            }
        }
    }
}
