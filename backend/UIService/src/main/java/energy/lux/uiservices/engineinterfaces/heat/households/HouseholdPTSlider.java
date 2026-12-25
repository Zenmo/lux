package energy.lux.uiservices.engineinterfaces.heat.households;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.EA;
import energy.lux.engine.energyassets.EAProduction;
import energy.lux.engine.energyassets.EAStorageHeat;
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
            .filter(x -> x.liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW))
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
            .filter(x -> x.liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW))
            .count();
        int nbHousesWithPTGoal = roundToInt(PT_pct / 100.0 * nbHouses);
        while (nbHousesWithPTGoal < nbHousesWithPT) {
            // remove excess PT systems
            GCHouse house = findFirst(houses, x -> x.liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.ptProductionHeat_kW
            ));
            EA ptAsset = findFirst(house.productionAssets, p -> p.getEAType() == OL_EnergyAssetType.PHOTOTHERMAL);
            if (ptAsset != null) {
                ptAsset.removeEnergyAsset();
                houses.remove(house);
                orderedPTSystemsHouses.remove(house);
                orderedPTSystemsHouses.add(0, house);

                if (house.heatBuffer != null) {
                    house.heatBuffer.removeEnergyAsset();
                }
                if (house.liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)) {
                    EAProduction pvAsset =
                            findFirst(house.productionAssets, ea -> ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
                    if (pvAsset != null) {
                        double newInstalledPVCapacity = min(
                                house.scenarioMetaData.pvPotential_kW,
                                pvAsset.getCapacityElectric_kW() + em.averageGCData.averagePTPanelSize_m2() * em.averageGCData.averagePVPower_kWpm2()
                        );
                        pvAsset.setCapacityElectric_kW(newInstalledPVCapacity);
                    }
                }
                nbHousesWithPT--;
            }
            // (stripped traceln: cant find PV asset in house that should have PV asset)
        }
        while (nbHousesWithPTGoal > nbHousesWithPT) {
            GCHouse house = findFirst(houses, x -> !x.liveAssetsMetaData.activeAssetFlows.contains(
                    OL_AssetFlowCategories.ptProductionHeat_kW
            ));
            if (house == null) {
                // (stripped traceln: No gridconnection without PT panels found)
                break;
            } else {
                String assetName = "Rooftop PT";
                double installedPTCapacity_kW = em.averageGCData.averagePTPanelSize_m2() * em.averageGCData.averagePTPower_kWpm2();
                // Compensate for pt if it is present (PT verdringt 1 PV-paneel-equivalent)
                if (house.liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)) {
                    EAProduction pvAsset =
                            findFirst(house.productionAssets, ea -> ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
                    if (pvAsset != null) {
                        double newInstalledPVCapacity = max(
                                0,
                                pvAsset.getCapacityElectric_kW() - em.averageGCData.averagePTPanelSize_m2() * em.averageGCData.averagePVPower_kWpm2()
                        );
                        pvAsset.setCapacityElectric_kW(newInstalledPVCapacity);
                    }
                }
                new EAProduction(
                        house,
                        OL_EnergyAssetType.PHOTOTHERMAL,
                        assetName,
                        OL_EnergyCarriers.HEAT,
                        installedPTCapacity_kW,
                        em.timeParameters,
                        em.pvProduction35DegreesSouthProfilePointer_fr
                );
                // Warmtebuffer-parameters
                // For now no loss factor
                double lossFactor_WpK = 0;
                double minTemperature_degC = em.averageGCData.averageMinimumHeatBufferTemperature_degC();
                double maxTemperature_degC = em.averageGCData.averageMaximumHeatBufferTemperature_degC();
                double initialTemperature_degC = (minTemperature_degC + maxTemperature_degC) / 2;
                double setTemperature_degC = initialTemperature_degC;
                double heatBufferStorageCapacity_m3 = em.averageGCData.averageHeatBufferWaterVolumePerPTSurface_m3pm2() * installedPTCapacity_kW / em.averageGCData.averagePTPower_kWpm2();
                double heatCapacity_JpK =
                        em.averageGCData.waterHeatCapacity_JpkgK() * (heatBufferStorageCapacity_m3 * em.averageGCData.waterDensity_kgpm3());

                new EAStorageHeat(
                        house,
                        OL_EnergyAssetType.STORAGE_HEAT,
                        installedPTCapacity_kW,
                        lossFactor_WpK,
                        em.timeParameters,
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
        em.updateActiveAssetsMetaData();
    }
}
