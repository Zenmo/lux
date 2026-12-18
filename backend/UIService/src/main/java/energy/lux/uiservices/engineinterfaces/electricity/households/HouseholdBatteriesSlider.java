package energy.lux.uiservices.engineinterfaces.electricity.households;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumption;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.inputs.ElectricitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;

public class HouseholdBatteriesSlider implements I_InputDefImplementation {

    // TODO: Check the implementation of this slider. In AnyLogic this slider used to be "share of homes with pv ..."

    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van de huizen die zonnepanelen op hun dak hebben liggen "
                + "een batterij hebben. "
                + "De thuisbatterijen sturen op zoveel mogelijk zelfconsumptie van zonne-energie. "
                + "De minimumwaarde van de schuif is gezet op de hoeveelheid die al in het huidige scenario aanwezig is.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the homes with solar panels on their roof has a battery. "
                + "The home batteries aim for as much self-consumption of solar energy as possible. "
                + "The minimum value of the slider is set to the amount already present in the current scenario.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ElectricitySliderIds.HOUSEHOLD_BATTERIES_PCT,
                "Welke een batterij hebben",
                "Of which have a battery",
                "el_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> houseBattery_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> setHouseholdBatteries(m, v, getActiveHouses(gcs)),
                null
        );
    }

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

                double batteryStorageCapacity_kWh = em.avgc_data.avgRatioHouseBatteryStorageCapacity_v_PVPower() * house.f_getInstalledPVPower_kW();
                double batteryCapacity_kW = batteryStorageCapacity_kWh / em.avgc_data.avgRatioBatteryCapacity_v_Power();
                double batteryStateOfCharge = 0.5;

                new J_EAStorageElectric(
                        house,
                        batteryCapacity_kW,
                        batteryStorageCapacity_kWh,
                        em.avgc_data.avgRoundTripEfficiencyBattery_fr(),
                        batteryStateOfCharge,
                        em.p_timeParameters
                );
                house.f_setBatteryManagement(new J_BatteryManagementSelfConsumption(house, em.p_timeParameters));
                nbHouseBatteries++;
            }
        }
    }
}
