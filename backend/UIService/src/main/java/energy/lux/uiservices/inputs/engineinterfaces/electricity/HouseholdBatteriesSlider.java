package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumption;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class HouseholdBatteriesSlider {
    // Reader
    public static double houseBattery_pct(List<GCHouse> houses) {
        int withPV = (int) houses
            .stream()
            .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.pvProductionElectric_kW
            ))
            .count();
        if (withPV == 0) {
            return 0;
        }
        int withBattery = (int) houses
            .stream()
            .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(
                            OL_AssetFlowCategories.pvProductionElectric_kW
                    )
                    && x.p_batteryAsset != null)
            .count();
        return 100.0 * withBattery / withPV;
    }

    // Effect
    public static void setHouseholdBatteries(EnergyModel em, double homeBatteries_pct, List<GCHouse> gcListHouses) {
        double nbHouseBatteries = gcListHouses
            .stream()
            .filter(h -> h.p_batteryAsset != null)
            .count();
        double nbHousesWithPV = gcListHouses
            .stream()
            .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.pvProductionElectric_kW
            ))
            .count();
        double nbHousesWithBatteryGoal = roundToInt(nbHousesWithPV * homeBatteries_pct / 100);

        if (nbHousesWithPV > 0) {
            while (nbHouseBatteries > nbHousesWithBatteryGoal) {
                GCHouse house = findFirst(gcListHouses, p -> p.p_batteryAsset != null);
                house.p_batteryAsset.removeEnergyAsset();
                house.f_removeExternalAssetManagement(I_BatteryManagement.class);
                nbHouseBatteries--;
            }
            while (nbHouseBatteries < nbHousesWithBatteryGoal) {
                GCHouse house = findFirst(gcListHouses, p -> p.p_batteryAsset == null
                        && p.v_liveAssetsMetaData.activeAssetFlows.contains(
                                OL_AssetFlowCategories.pvProductionElectric_kW
                        ));

                double batteryStorageCapacity_kWh = em.avgc_data.avgRatioHouseBatteryStorageCapacity_v_PVPower() * house.v_liveAssetsMetaData.totalInstalledPVPower_kW;
                double batteryCapacity_kW = batteryStorageCapacity_kWh / em.avgc_data.avgRatioBatteryCapacity_v_Power();
                double batteryStateOfCharge = 0.5;

                new J_EAStorageElectric(
                        house,
                        batteryCapacity_kW,
                        batteryStorageCapacity_kWh,
                        batteryStateOfCharge,
                        em.p_timeParameters
                );
                house.f_setBatteryManagement(new J_BatteryManagementSelfConsumption(house, em.p_timeParameters));
                nbHouseBatteries++;
            }
        }
    }
}
