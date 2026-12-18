package energy.lux.uiservices.engineinterfaces.heat.households;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EA;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAStorageHeat;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.inputs.HeatSliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.ArrayList;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;
import static java.lang.Math.max;
import static java.lang.Math.min;

public class HouseholdPTSlider implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze schuif kun je instellen welk aandeel van de huizen fotothermische (PT) panelen op hun dak heeft "
                + "liggen. "
                + "Maar let op: Als er PT op het dak ligt, is er minder ruimte voor PV-panelen, en zal de maximale "
                + "potentiële opbrengst van PV voor die huizen dus verminderen.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this slider you can set what share of the homes has photothermal (PT) panels on their roof. "
                + "But note: if there is PT on the roof, there is less room for PV panels, so the maximum potential "
                + "PV yield of those homes decreases.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                HeatSliderIds.HOUSEHOLD_ROOFTOP_PT_PCT,
                "Woningen met zonnecollector (PT)",
                "Homes with solar collector (PT)",
                "wm_households",
                0,
                100,
                1,
                0,
                "%",
                InputType.SLIDER,
                (m, gcs) -> housePT_pct(getActiveHouses(gcs)),
                (m, v, gcs) -> setPTSystemHouses(
                        m,
                        v,
                        getActiveHouses(gcs),
                        m.orderedCollections.orderedPTHouses
                ),
                null
        );
    }

    // Reader
    public static double housePT_pct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) {
            return 0;
        }
        long withPT = houses
            .stream()
            .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW))
            .count();
        return 100.0 * withPT / nb;
    }

    // Effect
    public static void setPTSystemHouses(
            EnergyModel em,
            double PT_pct,
            List<GCHouse> gcList,
            List<GCHouse> orderedPTSystemsHouses
    ) {
        ArrayList<GCHouse> houses =
                new ArrayList<GCHouse>(orderedPTSystemsHouses.stream().filter(gcList::contains).toList());
        int nbHouses = houses.size();
        int nbHousesWithPT = (int) houses
            .stream()
            .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW))
            .count();
        int nbHousesWithPTGoal = roundToInt(PT_pct / 100.0 * nbHouses);
        while (nbHousesWithPTGoal < nbHousesWithPT) {
            // remove excess PT systems
            GCHouse house = findFirst(houses, x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.ptProductionHeat_kW
            ));
            J_EA ptAsset = findFirst(house.c_productionAssets, p -> p.getEAType() == OL_EnergyAssetType.PHOTOTHERMAL);
            if (ptAsset != null) {
                ptAsset.removeEnergyAsset();
                houses.remove(house);
                orderedPTSystemsHouses.remove(house);
                orderedPTSystemsHouses.add(0, house);

                if (house.p_heatBuffer != null) {
                    house.p_heatBuffer.removeEnergyAsset();
                }
                if (house.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)) {
                    J_EAProduction pvAsset =
                            findFirst(house.c_productionAssets, ea -> ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
                    if (pvAsset != null) {
                        double newInstalledPVCapacity = min(
                                house.v_scenarioMetaData.PVPotential_kW,
                                pvAsset.getCapacityElectric_kW() + em.avgc_data.avgPTPanelSize_m2() * em.avgc_data.avgPVPower_kWpm2()
                        );
                        pvAsset.setCapacityElectric_kW(newInstalledPVCapacity);
                    }
                }
                nbHousesWithPT--;
            }
            // (stripped traceln: cant find PV asset in house that should have PV asset)
        }
        while (nbHousesWithPTGoal > nbHousesWithPT) {
            GCHouse house = findFirst(houses, x -> !x.v_liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.ptProductionHeat_kW
            ));
            if (house == null) {
                // (stripped traceln: No gridconnection without PT panels found)
                break;
            } else {
                String assetName = "Rooftop PT";
                double installedPTCapacity_kW = em.avgc_data.avgPTPanelSize_m2() * em.avgc_data.avgPTPower_kWpm2();
                // Compensate for pt if it is present (PT verdringt 1 PV-paneel-equivalent)
                if (house.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)) {
                    J_EAProduction pvAsset =
                            findFirst(house.c_productionAssets, ea -> ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
                    if (pvAsset != null) {
                        double newInstalledPVCapacity = max(
                                0,
                                pvAsset.getCapacityElectric_kW() - em.avgc_data.avgPTPanelSize_m2() * em.avgc_data.avgPVPower_kWpm2()
                        );
                        pvAsset.setCapacityElectric_kW(newInstalledPVCapacity);
                    }
                }
                new J_EAProduction(
                        house,
                        OL_EnergyAssetType.PHOTOTHERMAL,
                        assetName,
                        OL_EnergyCarriers.HEAT,
                        installedPTCapacity_kW,
                        em.p_timeParameters,
                        em.pp_PVProduction35DegSouth_fr
                );
                // Warmtebuffer-parameters
                // For now no loss factor
                double lossFactor_WpK = 0;
                double minTemperature_degC = em.avgc_data.avgMinHeatBufferTemperature_degC();
                double maxTemperature_degC = em.avgc_data.avgMaxHeatBufferTemperature_degC();
                double initialTemperature_degC = (minTemperature_degC + maxTemperature_degC) / 2;
                double setTemperature_degC = initialTemperature_degC;
                double heatBufferStorageCapacity_m3 = em.avgc_data.avgHeatBufferWaterVolumePerPTSurface_m3pm2() * installedPTCapacity_kW / em.avgc_data.avgPTPower_kWpm2();
                double heatCapacity_JpK =
                        em.avgc_data.waterHeatCapacity_JpkgK() * (heatBufferStorageCapacity_m3 * em.avgc_data.waterDensity_kgpm3());

                new J_EAStorageHeat(
                        house,
                        OL_EnergyAssetType.STORAGE_HEAT,
                        installedPTCapacity_kW,
                        lossFactor_WpK,
                        em.p_timeParameters,
                        initialTemperature_degC,
                        minTemperature_degC,
                        maxTemperature_degC,
                        setTemperature_degC,
                        heatCapacity_JpK,
                        OL_AmbientTempType.FIXED
                );

                houses.remove(house);
                orderedPTSystemsHouses.remove(house);
                orderedPTSystemsHouses.add(0, house);
                nbHousesWithPT++;
            }
        }
        // (stripped UI staart: f_setScenarioToCustom + f_resetSettings)
        em.f_updateActiveAssetsMetaData();
    }
}
