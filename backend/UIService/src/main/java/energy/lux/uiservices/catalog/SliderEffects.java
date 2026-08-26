package energy.lux.uiservices.catalog;
import static com.anylogic.engine.Utilities.roundToDecimal;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findAll;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static java.lang.Math.max;
import static java.lang.Math.min;

import com.anylogic.engine.Pair;
import energy.lux.engine.*;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.*;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.*;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.*;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.uiservices.scenario.VehicleScenario;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * FAITHFUL port of the slider EFFECT bodies from the AnyLogic tab-agents, stripped of UI plumbing
 * (docs/ui/ARCHITECTURE.md §3). STAGE 1 covers the three {@code SLIDER_GC_CAPACITY} effects — grootschalig
 * zon ({@code f_setPVOnLand}), wind ({@code f_setWindTurbines}) and netbatterij ({@code f_setGridBatteries})
 * from {@code Agents/tabElectricity/Code/Functions.java} (r.1 / r.91 / r.330).
 *
 * <p><b>What is faithful vs. stripped.</b> The physical mutation is verbatim: iterate the GC's production/
 * storage assets, activate the GC when needed, {@code setCapacityElectric_kW} / {@code setStorageCapacity_kWh}
 * with the exact {@code roundToInt(...)} rounding and the exact battery power/storage ratio branch, mirror the
 * capacities into {@code v_liveConnectionMetaData}, and deactivate at value 0. What is removed are the two
 * trailing UI lines every source effect ends with — {@code zero_Interface.f_setScenarioToCustom()} and
 * {@code zero_Interface.f_resetSettings()} (the per-slider recompute). The server applies a whole POST batch
 * and then runs {@code em.f_runRapidSimulation()} ONCE, which is the headless equivalent of the
 * {@code b_runningMainInterfaceScenarios} batch-guard in the source (ARCHITECTURE §3).
 *
 * <p>Governance: this is engine physics — faithful, bug-for-bug, not autonomously "improved" (CLAUDE.md).
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class SliderEffects {

    private SliderEffects() {}

    /**
     * f_setPVOnLand (tabElectricity/Functions.java:1). {@code hectare} is the target large-scale-solar area of
     * the slider-GC(s); its capacity becomes {@code roundToInt(hectare * p_avgSolarFieldPower_kWppha)} kW.
     */
    public static void setPVOnLand(EnergyModel em, double hectare, List<GCEnergyProduction> gcListProduction) {
        for (GCEnergyProduction GCEP : gcListProduction) {
            for (J_EAProduction j_ea : GCEP.c_productionAssets) {
                if (j_ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC) {
                    if (!GCEP.v_isActive) {
                        GCEP.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
                    }

                    double solarFieldPower_kW = (double) roundToInt(hectare * em.avgc_data.p_avgSolarFieldPower_kWppha);
                    j_ea.setCapacityElectric_kW(solarFieldPower_kW, GCEP);
                    GCEP.v_liveConnectionMetaData.setCapacities_kW(GCEP.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), solarFieldPower_kW, solarFieldPower_kW);

                    if (hectare == 0) {
                        GCEP.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
                    }

                    break;
                }
            }
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings — server does one batched f_runRapidSimulation)
    }

    /**
     * f_setWindTurbines (tabElectricity/Functions.java:91). {@code allocatedWindPower_MW} target; capacity
     * becomes {@code roundToInt(1000 * MW)} kW.
     */
    public static void setWindTurbines(EnergyModel em, double allocatedWindPower_MW, List<GCEnergyProduction> gcListProduction) {
        for (GCEnergyProduction GCEP : gcListProduction) {
            for (J_EAProduction j_ea : GCEP.c_productionAssets) {
                if (j_ea.getEAType() == OL_EnergyAssetType.WINDMILL) {
                    if (!GCEP.v_isActive) {
                        GCEP.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
                    }
                    double setCapacity_kW = roundToInt(1000 * allocatedWindPower_MW);
                    j_ea.setCapacityElectric_kW(setCapacity_kW, GCEP);
                    GCEP.v_liveConnectionMetaData.setCapacities_kW(GCEP.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(), setCapacity_kW, setCapacity_kW);

                    if (allocatedWindPower_MW == 0) {
                        GCEP.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
                    }
                    break;
                }
            }
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings)
    }

    /**
     * f_setGridBatteries (tabElectricity/Functions.java:330). {@code storageCapacity_kWh} target; power is
     * {@code kWh / p_avgRatioBatteryCapacity_v_Power}, or the existing power/storage ratio when both are &gt;0.
     */
    public static void setGridBatteries(EnergyModel em, double storageCapacity_kWh, List<GCGridBattery> gcListGridBatteries) {
        for (GCGridBattery battery : gcListGridBatteries) {
            if (battery.p_batteryAsset == null) {
                throw new RuntimeException("GCGridBattery found without p_batteryAsset");
            }

            J_EAStorageElectric batteryAsset = battery.p_batteryAsset;
            if (!battery.v_isActive) {
                battery.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
            }

            double capacity_kW = storageCapacity_kWh / em.avgc_data.p_avgRatioBatteryCapacity_v_Power;
            if (batteryAsset.getCapacityElectric_kW() > 0 && batteryAsset.getStorageCapacity_kWh() > 0) { // keep power/storage ratio
                capacity_kW = storageCapacity_kWh * (batteryAsset.getStorageCapacity_kWh() / batteryAsset.getCapacityElectric_kW());
            }
            batteryAsset.setCapacityElectric_kW(capacity_kW);
            batteryAsset.setStorageCapacity_kWh(storageCapacity_kWh, battery);
            battery.v_liveConnectionMetaData.setCapacities_kW(capacity_kW, capacity_kW, capacity_kW);

            if (storageCapacity_kWh == 0) {
                battery.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
            }
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings)
    }

    /**
     * f_setDemandReduction (tabElectricity/Functions.java:122). Scales every {@code fixedConsumptionElectric_kW}
     * profile asset of each GC by {@code (1 - pct/100)}. Positive pct = reduction, negative = growth.
     */
    public static void setDemandReduction(EnergyModel em, double demandReduction_pct, List<GridConnection> gcList) {
        double scalingFactor = 1 - demandReduction_pct / 100;

        for (GridConnection gc : gcList) {
            // Set Profile Assets
            for (J_EAProfile j_ea : gc.c_profileAssets) {
                if (j_ea.getAssetFlowCategory() == OL_AssetFlowCategories.fixedConsumptionElectric_kW) {
                    j_ea.setProfileScaling_fr(scalingFactor);
                }
            }
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings)
    }

    /** f_setDemandIncrease (tabElectricity/Functions.java:417): demand reduction with the sign flipped. */
    public static void setDemandIncrease(EnergyModel em, double demandReduction_pct, List<GridConnection> gcList) {
        setDemandReduction(em, -demandReduction_pct, gcList);
    }

    /**
     * Bedrijfs-besparing WARMTE (UI_company Level.level.xml:635 / tabHeating sl_companiesHeatDemandReduction) —
     * VERBATIM. Schaalt elk HEAT-carrier VERBRUIKS-profiel (géén productie) met {@code (1 - pct/100)}. Onderscheidt
     * zich van {@link #setDemandReduction} (die alleen {@code fixedConsumptionElectric_kW} schaalt) door de
     * HEAT-carrier + niet-productie-filter. Positieve pct = besparing.
     */
    public static void setHeatDemandReduction(EnergyModel em, double demandReduction_pct, List<GridConnection> gcList) {
        double scalingFactor = 1 - demandReduction_pct / 100;
        for (GridConnection gc : gcList) {
            for (J_EAProfile j_ea : gc.c_profileAssets) {
                if (j_ea.getEnergyCarrier() == OL_EnergyCarriers.HEAT && !(j_ea instanceof J_EAProduction)) {
                    j_ea.setProfileScaling_fr(scalingFactor);
                }
            }
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings)
    }

    /**
     * Bedrijfs-besparing TRANSPORT (UI_company Level.level.xml:1694 / tabMobility) — VERBATIM. Schaalt de
     * {@code distanceScaling_fr} van elke trip-tracker met {@code (1 - pct/100)} — minder gereden km's = minder
     * mobiliteitsvraag. NB: {@code applyFutureVehicles} hardcodet mobilityReduction_pct=0 (quirk 3), dus deze
     * slider is het ENIGE pad dat de transportvraag daadwerkelijk verlaagt.
     */
    public static void setMobilityDemandReduction(EnergyModel em, double demandReduction_pct, List<GridConnection> gcList) {
        double scalingFactor = 1 - demandReduction_pct / 100;
        for (GridConnection gc : gcList) {
            gc.c_tripTrackers.forEach(tt -> tt.setDistanceScaling_fr(scalingFactor));
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings)
    }

    public static void setCompanyVehicleMix(EnergyModel em, List<? extends GridConnection> gcList, OL_VehicleType type, OL_EnergyCarriers fuel, double share_pct) {
        // De gebiedsbrede "Verhouding - Auto's / VrachtWagens / Busjes" schuif van tabMobility. De bron heeft
        // GEEN eigen gebiedsbrede setter: elke schuif zet per aansluiting hetzelfde f_set*VehicleSliders dat het
        // bedrijfsscherm al gebruikt (VehicleScenario.applyCompanySlider). Het percentage wordt daarom PER
        // AANSLUITING omgerekend naar een absoluut aantal over het wagenpark van DIE klasse op DIE aansluiting,
        // met de bron zijn eigen roundToInt en de bron zijn eigen [min, max] uit f_set*SliderPresets.
        double share = max(0, min(100, share_pct)) / 100;
        for (GridConnection gc : gcList) {
            int fleet = 0;
            VehicleScenario.VehicleSlider row = null;
            for (VehicleScenario.VehicleSlider r : VehicleScenario.companySliders(em, gc)) {
                if (r.type() != type) continue;
                fleet += r.value();
                if (r.fuel() == fuel) row = r;
            }
            if (row == null || fleet == 0) continue;
            int target = min(row.max(), max(row.min(), roundToInt(share * fleet)));
            if ("live-fleet".equals(row.boundsSource())) target = min(target, row.value()); // zonder scenario-record heeft f_createVehicle geen voertuiggegevens om een NIEUW voertuig mee te bouwen; omzetten naar beneden kan wel
            if (target == row.value()) continue;
            if (!VehicleScenario.applyCompanySlider(em, gc, row.id(), target)) com.anylogic.engine.Utilities.traceln("VEHICLE MIX: " + row.id() + " op " + gc.p_gridConnectionID + " is niet afgemaakt; de guard van G5-B4 stopte de vervangingslus.");
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings)
    }

    /**
     * f_setPVSystemHouses (tabElectricity/Functions.java:33). Adds/removes rooftop-PV on houses to hit
     * {@code roundToInt(PV_pct/100 * nbHouses)}, using {@code orderedPVSystemsHouses} for a deterministic,
     * monotone selection (each mutated house is moved to the FRONT of the ordered list). Removing a house's PV
     * also removes its home battery (faithful). {@code orderedPVSystemsHouses} is mutated in place and is the
     * headless stand-in for {@code zero_Interface.c_orderedPVSystemsHouses}.
     */
    public static void setPVSystemHouses(EnergyModel em, List<GCHouse> orderedPVSystemsHouses,
                                         List<GCHouse> gcList, double PV_pct) {
        ArrayList<GCHouse> houses = new ArrayList<GCHouse>(orderedPVSystemsHouses.stream().filter(gcList::contains).toList());
        int nbHouses = houses.size();
        // AnyLogic count(coll, pred) -> stream count (identical semantics; count() is not in the compat shim).
        int nbHousesWithPV = (int) houses.stream().filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)).count();
        int nbHousesWithPVGoal = roundToInt(PV_pct / 100.0 * nbHouses);

        while (nbHousesWithPVGoal < nbHousesWithPV) { // remove excess PV systems
            GCHouse house = findFirst(houses, x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW));
            J_EA pvAsset = findFirst(house.c_productionAssets, p -> p.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
            if (pvAsset != null) {
                pvAsset.removeEnergyAsset();
                houses.remove(house);
                orderedPVSystemsHouses.remove(house);
                orderedPVSystemsHouses.add(0, house);
                nbHousesWithPV--;

                if (house.p_batteryAsset != null) {
                    house.p_batteryAsset.removeEnergyAsset();
                    house.f_removeExternalAssetManagement(I_BatteryManagement.class);
                }
            }
            // (stripped traceln: "cant find PV asset in house that should have PV asset")
        }

        while (nbHousesWithPVGoal > nbHousesWithPV) {
            GCHouse house = findFirst(houses, x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW) == false);
            if (house == null) {
                // (stripped traceln: "No gridconnection without PV panels found")
                break;
            } else {
                String assetName = "Rooftop PV";
                double installedPVCapacity_kW = house.v_liveAssetsMetaData.PVPotential_kW;

                // Compensate for pt if it is present
                if (house.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW)) {
                    installedPVCapacity_kW = max(0, installedPVCapacity_kW - em.avgc_data.p_avgPTPanelSize_m2 * em.avgc_data.p_avgPVPower_kWpm2); // For now just 1 panel
                }
                J_ProfilePointer profilePointer = getPVTProfilePointer(em, house.v_liveAssetsMetaData.PVOrientation, house.p_gridConnectionID);
                new J_EAProduction(house, OL_EnergyAssetType.PHOTOVOLTAIC, assetName, OL_EnergyCarriers.ELECTRICITY, installedPVCapacity_kW, em.p_timeParameters, profilePointer);
                houses.remove(house);
                orderedPVSystemsHouses.remove(house);
                orderedPVSystemsHouses.add(0, house);
                nbHousesWithPV++;
            }
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings)
    }

    /**
     * f_setHouseholdBatteries (tabElectricity/Functions.java:295). Adds/removes home batteries so that
     * {@code roundToInt(nbHousesWithPV * pct/100)} PV-houses have a self-consumption battery. New batteries are
     * sized from the house's installed PV via the AVGC ratios. Only runs when at least one house has PV.
     */
    public static void setHouseholdBatteries(EnergyModel em, double homeBatteries_pct, List<GCHouse> gcListHouses) {
        double nbHouseBatteries = gcListHouses.stream().filter(h -> h.p_batteryAsset != null).count();
        double nbHousesWithPV = gcListHouses.stream().filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)).count();
        double nbHousesWithBatteryGoal = roundToInt(nbHousesWithPV * homeBatteries_pct / 100);

        if (nbHousesWithPV > 0) {
            while (nbHouseBatteries > nbHousesWithBatteryGoal) {
                GCHouse house = findFirst(gcListHouses, p -> p.p_batteryAsset != null);
                house.p_batteryAsset.removeEnergyAsset();
                house.f_removeExternalAssetManagement(I_BatteryManagement.class);
                nbHouseBatteries--;
            }
            while (nbHouseBatteries < nbHousesWithBatteryGoal) {
                GCHouse house = findFirst(gcListHouses, p -> p.p_batteryAsset == null && p.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW));

                double batteryStorageCapacity_kWh = em.avgc_data.p_avgRatioHouseBatteryStorageCapacity_v_PVPower * house.v_liveAssetsMetaData.totalInstalledPVPower_kW;
                double batteryCapacity_kW = batteryStorageCapacity_kWh / em.avgc_data.p_avgRatioBatteryCapacity_v_Power;
                double batteryStateOfCharge = 0.5;

                new J_EAStorageElectric(house, batteryCapacity_kW, batteryStorageCapacity_kWh, batteryStateOfCharge, em.p_timeParameters);
                house.f_setBatteryManagement(new J_BatteryManagementSelfConsumption(house, em.p_timeParameters));
                nbHouseBatteries++;
            }
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings)
    }

    /**
     * f_getPVSystemPercentage (tabElectricity/Functions.java:161) — VERBATIM. Returns {@code (installedPV_kWp,
     * PVPotential_kWp)} summed over {@code gcList}: installed = som van de PHOTOVOLTAIC-capaciteiten op GC's
     * waarvan de actieve flows PV bevatten; potentieel = per GC {@code max(installed, max(0.1, roofArea *
     * avgRatioRoofPotentialPV * avgPVPower))}. Package-visible zodat de company-PV-reader in SliderCatalog 'm hergebruikt.
     */
    static Pair<Double, Double> getPVSystemPercentage(EnergyModel em, List<GridConnection> gcList) {
        double installedPV_kWp = 0.0;
        double PVPotential_kWp = 0.0;
        double averageEffectivePV_kWppm2 = em.avgc_data.p_avgRatioRoofPotentialPV * em.avgc_data.p_avgPVPower_kWpm2;
        for (GridConnection gc : gcList) {
            double gcInstalledPV_kWp = 0.0;
            if (gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)) {
                for (J_EAProduction j_ea : gc.c_productionAssets) {
                    if (j_ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC) {
                        gcInstalledPV_kWp += j_ea.getCapacityElectric_kW();
                    }
                }
            }
            installedPV_kWp += gcInstalledPV_kWp;
            PVPotential_kWp += max(gcInstalledPV_kWp, max(0.1, gc.p_roofSurfaceArea_m2 * averageEffectivePV_kWppm2));
        }
        return new Pair<Double, Double>(installedPV_kWp, PVPotential_kWp);
    }

    /**
     * f_setPVSystemCompanies (tabElectricity/Functions.java:183) — VERBATIM (UI-staart gestript). Greedy en
     * DETERMINISTIC (geen RNG): spreidt PV over de actieve bedrijfs-GC's tot {@code target_pct} van hun totale
     * dak-POTENTIEEL gevuld is (capaciteit-gebaseerd, niet count-gebaseerd zoals bij woningen). ADD-pad vult elke
     * company tot zijn dakpotentieel; REMOVE-pad haalt PV weg maar herstelt de startup-PV ({@code getCurrentPV_kW}
     * uit {@code c_scenarioMap_Current}) en stopt zodra het doel bereikt is. Gebruikt de MRU-lijst
     * {@code orderedPVSystemsCompanies} (in-place gemuteerd, headless stand-in voor c_orderedPVSystemsCompanies).
     * Bewust NIET tussentijds {@code v_liveAssetsMetaData} verversen (bron leest 'm stale — faithful).
     */
    public static void setPVSystemCompanies(EnergyModel em, List<GCUtility> orderedPVSystemsCompanies,
                                            List<GCUtility> gcList, double target_pct) {
        List<GCUtility> activeGCs = new ArrayList<>(orderedPVSystemsCompanies.stream()
                .filter(x -> x.v_isActive).filter(gcList::contains).toList());
        Pair<Double, Double> pair = getPVSystemPercentage(em, new ArrayList<GridConnection>(activeGCs));
        double remaining_kWp = target_pct / 100 * pair.getSecond() - pair.getFirst();
        double averageEffectivePV_kWppm2 = em.avgc_data.p_avgRatioRoofPotentialPV * em.avgc_data.p_avgPVPower_kWpm2;
        if (remaining_kWp > 0) {
            // add more PV
            for (GCUtility company : new ArrayList<>(activeGCs)) {
                double remainingPotential_kWp = min(remaining_kWp, company.p_roofSurfaceArea_m2 * averageEffectivePV_kWppm2 - company.v_liveAssetsMetaData.totalInstalledPVPower_kW);
                if (remainingPotential_kWp > 0) {
                    remaining_kWp -= remainingPotential_kWp;
                    addPVSystem(em, company, remainingPotential_kWp, orderedPVSystemsCompanies);
                }
                if (remaining_kWp <= 0) {
                    return;
                }
            }
        } else {
            // remove pv
            for (GCUtility company : new ArrayList<>(activeGCs)) {
                if (company.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)) {
                    remaining_kWp += company.v_liveAssetsMetaData.totalInstalledPVPower_kW;
                    removePVSystem(em, company, orderedPVSystemsCompanies);
                    double PVAtStartup_kWp = em.c_scenarioMap_Current.get(company.p_uid).getCurrentPV_kW();
                    if (PVAtStartup_kWp != 0) {
                        addPVSystem(em, company, PVAtStartup_kWp, orderedPVSystemsCompanies);
                        remaining_kWp -= PVAtStartup_kWp;
                    }
                }
                if (remaining_kWp >= 0) {
                    // removed slightly too much pv
                    addPVSystem(em, company, remaining_kWp, orderedPVSystemsCompanies);
                    return;
                }
            }
            // (stripped: all-companies-at-startup pair-recompute + slider.setValue snap — no widget headless)
        }
        // (stripped UI staart: f_setScenarioToCustom + f_resetSettings — catalog refreshes once + server batches one rapid run)
    }

    /**
     * f_addPVSystem (tabElectricity/Functions.java:249) — VERBATIM, GCUtility-scoped (de %-bedrijfsslider geeft
     * alleen utilities door; de woning-PV-slider is inline geport in {@link #setPVSystemHouses}). Resizet een
     * bestaand PV-asset (difference-based) of maakt een nieuw "Rooftop PV"-{@link J_EAProduction} op de ECHTE
     * oriëntatie van de GC ({@link #getPVTProfilePointer}) — NIET het scenario-pad met vaste 35°-Zuid "Solar
     * Panels". Zet de GC vooraan in de MRU {@code orderedPVSystemsCompanies}.
     */
    private static void addPVSystem(EnergyModel em, GridConnection gc, double capacity_kWp, List<GCUtility> orderedPVSystemsCompanies) {
        J_EAProduction pvAsset = findFirst(gc.c_productionAssets, p -> p.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pvAsset != null) {
            capacity_kWp += pvAsset.getCapacityElectric_kW();
            pvAsset.setCapacityElectric_kW(capacity_kWp, gc);
        } else {
            J_ProfilePointer profilePointer = getPVTProfilePointer(em, gc.v_liveAssetsMetaData.PVOrientation, gc.p_gridConnectionID);
            new J_EAProduction(gc, OL_EnergyAssetType.PHOTOVOLTAIC, "Rooftop PV", OL_EnergyCarriers.ELECTRICITY, capacity_kWp, em.p_timeParameters, profilePointer);
        }
        if (gc instanceof GCUtility) {
            orderedPVSystemsCompanies.remove(gc);
            orderedPVSystemsCompanies.add(0, (GCUtility) gc);
        } else {
            throw new RuntimeException("Unknown GridConnection type passed to addPVSystem.");
        }
    }

    /**
     * f_removePVSystem (tabElectricity/Functions.java:278) — VERBATIM, GCUtility-scoped. Verwijdert het PV-asset
     * (indien aanwezig) en zet de GC vooraan in de MRU {@code orderedPVSystemsCompanies}.
     */
    private static void removePVSystem(EnergyModel em, GridConnection gc, List<GCUtility> orderedPVSystemsCompanies) {
        J_EAProduction pvAsset = findFirst(gc.c_productionAssets, p -> p.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pvAsset != null) {
            pvAsset.removeEnergyAsset();
            if (gc instanceof GCUtility) {
                orderedPVSystemsCompanies.remove(gc);
                orderedPVSystemsCompanies.add(0, (GCUtility) gc);
            }
        }
    }

    /**
     * f_setCurtailment (tabElectricity/Functions.java:538). Toggles contract-capacity curtailment management
     * on/off across a GC collection: activate -&gt; {@code f_setExternalAssetManagement(new
     * J_CurtailManagementContractCapacity(GC, tp))}, deactivate -&gt; {@code f_removeExternalAssetManagement(
     * I_CurtailManagement.class)}. Verbatim mutation body; only the trailing UI staart is stripped.
     */
    public static void setCurtailment(EnergyModel em, boolean activateCurtailment, List<GridConnection> gcList) {
        for (GridConnection GC : gcList) {
            if (activateCurtailment) {
                GC.f_setExternalAssetManagement(new J_CurtailManagementContractCapacity(GC, em.p_timeParameters));
            } else {
                GC.f_removeExternalAssetManagement(I_CurtailManagement.class);
            }
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings — server does one batched f_runRapidSimulation)
    }

    /**
     * f_setElectricCooking (tabElectricity/Functions.java:364). Moves houses between GAS and ELECTRIC cooking so
     * that {@code roundToInt(pct/100 * nbHouses)} houses cook electric. Each flip removes the existing cooking
     * consumption asset and constructs the opposite one on the same yearly demand + profile ({@code
     * default_house_cooking_demand_fr}). Verbatim body; only the trailing UI staart is replaced by {@link
     * EnergyModel#f_updateActiveAssetsMetaData()}.
     *
     * <p><b>Randomness (faithful-with-caveat).</b> The source picks the house to flip with {@code randomWhere}
     * (a uniform draw over the matching houses). The headless port routes that draw through the injected
     * {@link LoaderRandom}, so the RESULT is aggregate-faithful (the correct COUNT of houses ends up electric)
     * but NOT AnyLogic-bit-identical (which house flips depends on the RNG stream — see LoaderRandom's parity
     * note). This is the single RNG consumer among the three residential presets.
     */
    public static void setElectricCooking(EnergyModel em, List<GCHouse> gcListHouses, double electricCookingGoal_pct, LoaderRandom rng) {
        int nbHousesWithElectricCooking = findAll(gcListHouses, x -> x.p_cookingMethod == OL_HouseholdCookingMethod.ELECTRIC).size();
        int nbHousesWithElectricCookingGoal = roundToInt(electricCookingGoal_pct / 100 * gcListHouses.size());

        while (nbHousesWithElectricCooking > nbHousesWithElectricCookingGoal) { // remove excess
            GCHouse house = randomWhere(gcListHouses, x -> x.p_cookingMethod == OL_HouseholdCookingMethod.ELECTRIC, rng);
            J_EAConsumption cookingAsset = findFirst(house.c_consumptionAssets, p -> p.getEAType() == OL_EnergyAssetType.ELECTRIC_HOB);
            if (cookingAsset != null) {
                double yearlyCookingDemand_kWh = cookingAsset.getBaseConsumption_kWh();
                cookingAsset.removeEnergyAsset();
                J_ProfilePointer pp = em.f_findProfile("default_house_cooking_demand_fr");
                new J_EAConsumption(house, OL_EnergyAssetType.GAS_HOB, "default_house_cooking_demand_fr", yearlyCookingDemand_kWh, OL_EnergyCarriers.METHANE, em.p_timeParameters, pp);
                house.p_cookingMethod = OL_HouseholdCookingMethod.GAS;
                nbHousesWithElectricCooking--;
            } else {
                throw new RuntimeException("Cant find cooking asset ... f_ElectricCooking");
            }
        }
        while (nbHousesWithElectricCooking < nbHousesWithElectricCookingGoal) {
            GCHouse house = randomWhere(gcListHouses, x -> x.p_cookingMethod == OL_HouseholdCookingMethod.GAS, rng);
            if (house == null) {
                throw new RuntimeException("No gridconnection without GAS cooking asset found! ...");
            } else {
                J_EAConsumption cookingAsset = findFirst(house.c_consumptionAssets, p -> p.getEAType() == OL_EnergyAssetType.GAS_HOB);
                if (cookingAsset != null) {
                    double yearlyCookingDemand_kWh = cookingAsset.getBaseConsumption_kWh();
                    cookingAsset.removeEnergyAsset();
                    J_ProfilePointer pp = em.f_findProfile("default_house_cooking_demand_fr");
                    new J_EAConsumption(house, OL_EnergyAssetType.ELECTRIC_HOB, "default_house_cooking_demand_fr", yearlyCookingDemand_kWh, OL_EnergyCarriers.ELECTRICITY, em.p_timeParameters, pp);
                    house.p_cookingMethod = OL_HouseholdCookingMethod.ELECTRIC;
                    nbHousesWithElectricCooking++;
                } else {
                    throw new RuntimeException("Cant find cooking asset ... f_ElectricCooking");
                }
            }
        }
        em.f_updateActiveAssetsMetaData(); // (stripped UI staart: f_setScenarioToCustom + f_resetSettings)
    }

    /**
     * f_setHeatingSystems (tabHeating/Functions.java:846). Deterministically converts grid connections to (or
     * away from) {@code changedSliderHeatingType} until {@code roundToInt(totalHeatingSystems*pct/100)} have it,
     * always picking the next GC from {@code orderedHeatingSystemGCList} (so the selection is order-stable, no
     * RNG). Ghost heating systems are counted but never mutated (kept in the counts, excluded from the pools).
     * When RAISING it converts other (non-ghost) types into the target; when LOWERING it converts the target
     * back (gas-burner -&gt; hybrid-heatpump, every other type -&gt; gas-burner). Verbatim body; only the
     * trailing UI staart is replaced by {@link EnergyModel#f_updateActiveAssetsMetaData()}.
     */
    public static void setHeatingSystems(EnergyModel em, List<GridConnection> gcList, List<GridConnection> orderedHeatingSystemGCList, OL_GridConnectionHeatingType changedSliderHeatingType, double sliderGoal_pct) {
        int totalNrOfHeatingSystems = 0;
        int nbGasBurners = 0, nbHybridHeatpumps = 0, nbElectricHeatpumps = 0, nbHTHeatGrid = 0, nbLTHeatGrid = 0, nbCustomHeating = 0;
        List<GridConnection> gasBurnerGCs = new ArrayList<>(), hybridHeatpumpGCs = new ArrayList<>(), electricHeatpumpGCs = new ArrayList<>(), HTHeatGridGCs = new ArrayList<>(), LTHeatGridGCs = new ArrayList<>();
        for (GridConnection GC : gcList) {
            if (GC.v_isActive && GC.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                totalNrOfHeatingSystems++;
                switch (GC.f_getCurrentHeatingType()) {
                    case GAS_BURNER: nbGasBurners++; if (!GC.f_getHeatingTypeIsGhost()) gasBurnerGCs.add(GC); break;
                    case HYBRID_HEATPUMP: nbHybridHeatpumps++; if (!GC.f_getHeatingTypeIsGhost()) hybridHeatpumpGCs.add(GC); break;
                    case ELECTRIC_HEATPUMP: nbElectricHeatpumps++; if (!GC.f_getHeatingTypeIsGhost()) electricHeatpumpGCs.add(GC); break;
                    case DISTRICTHEAT: nbHTHeatGrid++; if (!GC.f_getHeatingTypeIsGhost()) HTHeatGridGCs.add(GC); break;
                    case LT_DISTRICTHEAT: nbLTHeatGrid++; if (!GC.f_getHeatingTypeIsGhost()) LTHeatGridGCs.add(GC); break;
                    case CUSTOM: nbCustomHeating++; break;
                }
            }
        }
        int nbChangedHeatingTypeGoal = roundToInt(totalNrOfHeatingSystems * sliderGoal_pct / 100.0);
        int currentNumberOfChangedHeatingType = 0;
        switch (changedSliderHeatingType) {
            case GAS_BURNER: currentNumberOfChangedHeatingType = nbGasBurners; break;
            case HYBRID_HEATPUMP: currentNumberOfChangedHeatingType = nbHybridHeatpumps; break;
            case ELECTRIC_HEATPUMP: currentNumberOfChangedHeatingType = nbElectricHeatpumps; break;
            case DISTRICTHEAT: currentNumberOfChangedHeatingType = nbHTHeatGrid; break;
            case LT_DISTRICTHEAT: currentNumberOfChangedHeatingType = nbLTHeatGrid; break;
        }
        if (currentNumberOfChangedHeatingType < nbChangedHeatingTypeGoal) {
            while (currentNumberOfChangedHeatingType < nbChangedHeatingTypeGoal) {
                GridConnection changingGC = null;
                if (changedSliderHeatingType != OL_GridConnectionHeatingType.GAS_BURNER && gasBurnerGCs.size() > 0) { changingGC = findFirst(orderedHeatingSystemGCList, gc -> gasBurnerGCs.contains(gc)); gasBurnerGCs.remove(changingGC); }
                else if (changedSliderHeatingType != OL_GridConnectionHeatingType.HYBRID_HEATPUMP && hybridHeatpumpGCs.size() > 0) { changingGC = findFirst(orderedHeatingSystemGCList, gc -> hybridHeatpumpGCs.contains(gc)); hybridHeatpumpGCs.remove(changingGC); }
                else if (changedSliderHeatingType != OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP && electricHeatpumpGCs.size() > 0) { changingGC = findFirst(orderedHeatingSystemGCList, gc -> electricHeatpumpGCs.contains(gc)); electricHeatpumpGCs.remove(changingGC); }
                else if (changedSliderHeatingType != OL_GridConnectionHeatingType.DISTRICTHEAT && HTHeatGridGCs.size() > 0) { changingGC = findFirst(orderedHeatingSystemGCList, gc -> HTHeatGridGCs.contains(gc)); HTHeatGridGCs.remove(changingGC); }
                else if (changedSliderHeatingType != OL_GridConnectionHeatingType.LT_DISTRICTHEAT && LTHeatGridGCs.size() > 0) { changingGC = findFirst(orderedHeatingSystemGCList, gc -> LTHeatGridGCs.contains(gc)); LTHeatGridGCs.remove(changingGC); }
                else { throw new RuntimeException("No more GC left to change into raised slider type!"); }
                if (changingGC == null) { throw new RuntimeException("orderedHeatingSystemGClist does not contain a GC found by this function!"); }
                changingGC.f_removeAllHeatingAssets();
                addHeatAsset(em, changingGC, changedSliderHeatingType, calculatePeakHeatDemand_kW(changingGC));
                changingGC.f_addHeatManagement(changedSliderHeatingType, false);
                currentNumberOfChangedHeatingType++;
            }
        } else {
            while (currentNumberOfChangedHeatingType > nbChangedHeatingTypeGoal) {
                GridConnection changingGC = null;
                OL_GridConnectionHeatingType newHeatingType = OL_GridConnectionHeatingType.GAS_BURNER;
                if (changedSliderHeatingType == OL_GridConnectionHeatingType.GAS_BURNER) { changingGC = findFirst(orderedHeatingSystemGCList, gc -> gasBurnerGCs.contains(gc)); gasBurnerGCs.remove(changingGC); newHeatingType = OL_GridConnectionHeatingType.HYBRID_HEATPUMP; }
                else if (changedSliderHeatingType == OL_GridConnectionHeatingType.HYBRID_HEATPUMP) { changingGC = findFirst(orderedHeatingSystemGCList, gc -> hybridHeatpumpGCs.contains(gc)); hybridHeatpumpGCs.remove(changingGC); }
                else if (changedSliderHeatingType == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP) { changingGC = findFirst(orderedHeatingSystemGCList, gc -> electricHeatpumpGCs.contains(gc)); electricHeatpumpGCs.remove(changingGC); }
                else if (changedSliderHeatingType == OL_GridConnectionHeatingType.DISTRICTHEAT) { changingGC = findFirst(orderedHeatingSystemGCList, gc -> HTHeatGridGCs.contains(gc)); HTHeatGridGCs.remove(changingGC); }
                else if (changedSliderHeatingType == OL_GridConnectionHeatingType.LT_DISTRICTHEAT) { changingGC = findFirst(orderedHeatingSystemGCList, gc -> LTHeatGridGCs.contains(gc)); LTHeatGridGCs.remove(changingGC); }
                changingGC.f_removeAllHeatingAssets();
                addHeatAsset(em, changingGC, newHeatingType, calculatePeakHeatDemand_kW(changingGC));
                changingGC.f_addHeatManagement(newHeatingType, false);
                currentNumberOfChangedHeatingType--;
            }
        }
        em.f_updateActiveAssetsMetaData(); // (stripped UI staart: f_setScenarioToCustom + f_resetSettings)
    }

    /**
     * f_addHeatAsset (tabHeating/Functions.java:1010-1096) — VERBATIM. Constructs the heat-conversion asset(s) for
     * a GC's new heating type, sized at {@code max(minCapacity, 2 * peakHeatDemand_kW)} — the {@code ×2} at source
     * r.1021 is UNCONDITIONAL (tabHeating variant). All five source cases are now ported: GAS_BURNER (output temp
     * literal 90 °C), HYBRID_HEATPUMP (heatpump at {@code maxHeatOutputPower/3} + a secondary gas burner;
     * {@code c_ambientDependentAssets} registration is the engine's, see below), ELECTRIC_HEATPUMP, GAS_CHP, and DISTRICTHEAT (a
     * delivery set attached to the model's HEAT grid node, created via {@link #createNewHeatGrid} if absent).
     * Faithful to the source there is NO default case: an unmatched type (HYDROGENBURNER / LT_DISTRICTHEAT) creates
     * no asset (bug-compat — the caller still adds heat management). Unstubbed 2026-07-14 (T2.1; was
     * UnsupportedOperationException for HYBRID/CHP/DISTRICT).
     */
    private static void addHeatAsset(EnergyModel em, GridConnection parentGC, OL_GridConnectionHeatingType heatAssetType, double maxHeatOutputPower_kW) {
        maxHeatOutputPower_kW = maxHeatOutputPower_kW * 2; // ONVOORWAARDELIJK (tabHeating-variant, bron r.1021)
        J_AVGC_data avgc_data = em.avgc_data;
        J_TimeParameters timeParameters = em.p_timeParameters;
        switch (heatAssetType) {
            case GAS_BURNER: {
                double heatOutputCapacityGasBurner_kW = max(avgc_data.p_minGasBurnerOutputCapacity_kW, maxHeatOutputPower_kW);
                new J_EAConversionGasBurner(parentGC, heatOutputCapacityGasBurner_kW, avgc_data.p_avgEfficiencyGasBurner_fr, timeParameters, 90);
                break;
            }
            case HYBRID_HEATPUMP: {
                // Primary heatpump (/3 want hybride: gasbrander springt bij) — ambient-dependent registratie
                // gebeurt in de engine (GridConnection.f_connectToJ_EAFlex, :1027), niet hier.
                double inputCapacityElectric_kW = max(avgc_data.p_minHeatpumpElectricCapacity_kW, maxHeatOutputPower_kW / 3);
                double efficiency = avgc_data.p_avgEfficiencyHeatpump_fr;
                double baseTemperature_degC = em.pp_ambientTemperature_degC.getCurrentValue();
                double outputTemperature_degC = avgc_data.p_avgOutputTemperatureHybridHeatpump_degC;
                OL_AmbientTempType ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                double sourceAssetHeatPower_kW = 0;
                double belowZeroHeatpumpEtaReductionFactor = 1;
                new J_EAConversionHeatPump(parentGC, inputCapacityElectric_kW, efficiency, timeParameters, outputTemperature_degC, baseTemperature_degC, sourceAssetHeatPower_kW, belowZeroHeatpumpEtaReductionFactor, ambientTempType);
                // Secondary gasburner
                double heatOutputCapacityGasBurner_kW = max(avgc_data.p_minGasBurnerOutputCapacity_kW, maxHeatOutputPower_kW);
                double gbEfficiency = avgc_data.p_avgEfficiencyGasBurner_fr;
                double gbOutputTemperature_degC = avgc_data.p_avgOutputTemperatureGasBurner_degC;
                new J_EAConversionGasBurner(parentGC, heatOutputCapacityGasBurner_kW, gbEfficiency, timeParameters, gbOutputTemperature_degC);
                break;
            }
            case ELECTRIC_HEATPUMP: {
                double inputCapacityElectric_kW = max(avgc_data.p_minHeatpumpElectricCapacity_kW, maxHeatOutputPower_kW);
                double efficiency = avgc_data.p_avgEfficiencyHeatpump_fr;
                double baseTemperature_degC = em.pp_ambientTemperature_degC.getCurrentValue();
                double outputTemperature_degC = avgc_data.p_avgOutputTemperatureElectricHeatpump_degC; // let op: Electric-variant
                OL_AmbientTempType ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                new J_EAConversionHeatPump(parentGC, inputCapacityElectric_kW, efficiency, timeParameters, outputTemperature_degC, baseTemperature_degC, 0, 1, ambientTempType);
                break;
            }
            case GAS_CHP: {
                double outputCapacityElectric_kW = (maxHeatOutputPower_kW / avgc_data.p_avgEfficiencyCHP_thermal_fr) * avgc_data.p_avgEfficiencyCHP_electric_fr;
                double outputTemperature_degC = avgc_data.p_avgOutputTemperatureCHP_degC;
                double efficiency = avgc_data.p_avgEfficiencyCHP_thermal_fr + avgc_data.p_avgEfficiencyCHP_electric_fr;
                new J_EAConversionGasCHP(parentGC, outputCapacityElectric_kW, maxHeatOutputPower_kW, efficiency, timeParameters, outputTemperature_degC);
                break;
            }
            case DISTRICTHEAT: {
                double heatOutputCapacityDeliverySet_kW = max(avgc_data.p_minDistrictHeatingDeliverySetOutputCapacity_kW, maxHeatOutputPower_kW);
                double outputTemperature_degC = avgc_data.p_avgOutputTemperatureDistrictHeatingDeliverySet_degC;
                double efficiency = avgc_data.p_avgEfficiencyDistrictHeatingDeliverySet_fr;
                new J_EAConversionHeatDeliverySet(parentGC, heatOutputCapacityDeliverySet_kW, efficiency, timeParameters, outputTemperature_degC);
                // Add GC to heat grid (search ALL pop_gridNodes — tabHeating variant, not the root-only company variant).
                GridNode heatgrid = findFirst(em.pop_gridNodes, node -> node.p_energyCarrier == OL_EnergyCarriers.HEAT);
                if (heatgrid == null) {
                    heatgrid = createNewHeatGrid(em);
                }
                parentGC.p_parentNodeHeatID = heatgrid.p_gridNodeID;
                parentGC.p_parentNodeHeat = heatgrid;
                break;
            }
        }
    }

    /**
     * f_createNewHeatGrid (tabHeating/Functions.java:1098-1123) — VERBATIM. Adds a synthetic "Heatgrid" HT heat
     * {@link GridNode} (capacity 1e6 kW, {@code realCapacityAvailable=false}) at (0,0). The source's UI-only
     * {@code zero_Interface.f_setErrorScreen(...)} warning ("geen warmtebron -> warmte verschijnt als import") is
     * rendered as a {@link com.anylogic.engine.Utilities#traceln} (no physics), matching the CompanyScenario
     * adaptation. Introducing this HEAT GridNode touches execution order (R2) — verify against the warmte-golden
     * once it exists; the nacht-gate is balans &lt; 1e-6 + de 3 BP/WW-ankers, niet bit-parity.
     */
    private static GridNode createNewHeatGrid(EnergyModel em) {
        GridNode GN_heat = em.add_pop_gridNodes();
        GN_heat.p_gridNodeID = "Heatgrid";
        GN_heat.p_capacity_kW = 1000000;
        GN_heat.p_realCapacityAvailable = false;
        GN_heat.p_description = "Custom toegevoegde Warmtenet";
        GN_heat.p_nodeType = OL_GridNodeType.HT;
        GN_heat.p_energyCarrier = OL_EnergyCarriers.HEAT;
        GN_heat.p_latitude = 0;
        GN_heat.p_longitude = 0;
        GN_heat.setLatLon(GN_heat.p_latitude, GN_heat.p_longitude);
        com.anylogic.engine.Utilities.traceln("LET OP: Er is nu een 'warmtenet' gecreeerd. Maar er is geen warmtebron aanwezig in het model. Daarom zal de benodigde warmte voor het warmtenet in de resultaten te zien zijn als warmte import.");
        return GN_heat;
    }

    /**
     * f_setAircos (tabHeating/Functions.java:321) — VERBATIM body; UI-staart vervangen. Brengt het aandeel
     * woningen met airco naar {@code roundToInt(nbHouses * airco_pct/100)} door {@link J_EAConversionAirConditioner}s
     * bij/af te bouwen. <b>RNG (aggregate-faithful, NIET AnyLogic-bit-identiek</b>, zoals {@link #setElectricCooking}):
     * de huiskeuze ({@code randomWhere}) én het aircovermogen ({@code uniform(3,6)}) lopen door de geïnjecteerde
     * seeded {@link LoaderRandom} — de COUNT klopt, maar WELKE huizen + welk kW-vermogen verschillen van AnyLogic's
     * stream (bit-parity vergt de draw-manifest). De {@code /100.0} zit in AnyLogic op de call-site (Level.level.xml)
     * en staat hier als eerste regel. Draw-VOLGORDE (selectie vóór vermogen) verbatim voor manifest-replay.
     */
    public static void setAircos(EnergyModel em, List<GCHouse> gcListHouses, double airco_pct, LoaderRandom rng) {
        double desiredShare = airco_pct / 100.0; // Level.level.xml:1344 deelt op de call-site door 100
        double nbHousesWithAirco = (double) gcListHouses.stream().filter(x -> x.p_airco != null).count();
        double nbHouses = gcListHouses.size();

        while (roundToInt(nbHouses * desiredShare) > nbHousesWithAirco) {
            GCHouse house = randomWhere(gcListHouses, x -> x.p_airco == null, rng);
            double aircoPower_kW = roundToDecimal(rng.uniform(3, 6), 1);
            new J_EAConversionAirConditioner(house, aircoPower_kW, em.p_timeParameters, house.p_BuildingThermalAsset);
            nbHousesWithAirco++;
        }
        while (roundToInt(nbHouses * desiredShare) < nbHousesWithAirco) {
            GCHouse house = randomWhere(gcListHouses, x -> x.p_airco != null, rng);
            house.p_airco.removeEnergyAsset();
            nbHousesWithAirco--;
        }
        em.f_updateActiveAssetsMetaData(); // (stripped UI staart: f_setScenarioToCustom + f_resetSettings)
    }

    /**
     * f_setPTSystemHouses (tabHeating/Functions.java:470) — VERBATIM, DETERMINISTIC (order-stabiel, GEEN RNG: de
     * bron-{@code uniform(3,6)} is uitgecommentarieerd, capaciteit = {@code p_avgPTPanelSize_m2 * p_avgPTPower_kWpm2}).
     * Brengt het aandeel woningen met zonnecollector (photothermal/PT) naar {@code roundToInt(PT_pct/100 * nbHouses)}
     * via de geordende {@code orderedPTSystemsHouses} (elke gemuteerde woning naar index 0). Voegt per PT-woning een
     * PHOTOTHERMAL-{@link J_EAProduction} + warmtebuffer ({@link J_EAStorageHeat}) toe en compenseert de PV-capaciteit
     * (PT verdringt 1 PV-paneel); verwijderen doet het omgekeerd. UI-staart vervangen door f_updateActiveAssetsMetaData.
     */
    public static void setPTSystemHouses(EnergyModel em, List<GCHouse> orderedPTSystemsHouses,
                                         List<GCHouse> gcList, double PT_pct) {
        ArrayList<GCHouse> houses = new ArrayList<GCHouse>(orderedPTSystemsHouses.stream().filter(gcList::contains).toList());
        int nbHouses = houses.size();
        int nbHousesWithPT = (int) houses.stream().filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW)).count();
        int nbHousesWithPTGoal = roundToInt(PT_pct / 100.0 * nbHouses);

        while (nbHousesWithPTGoal < nbHousesWithPT) { // remove excess PT systems
            GCHouse house = findFirst(houses, x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW));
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
                    J_EAProduction pvAsset = findFirst(house.c_productionAssets, ea -> ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
                    if (pvAsset != null) {
                        double newInstalledPVCapacity = min(house.v_liveAssetsMetaData.PVPotential_kW, pvAsset.getCapacityElectric_kW() + em.avgc_data.p_avgPTPanelSize_m2 * em.avgc_data.p_avgPVPower_kWpm2);
                        pvAsset.setCapacityElectric_kW(newInstalledPVCapacity, house);
                    }
                }
                nbHousesWithPT--;
            }
            // (stripped traceln: cant find PV asset in house that should have PV asset)
        }
        while (nbHousesWithPTGoal > nbHousesWithPT) {
            GCHouse house = findFirst(houses, x -> !x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW));
            if (house == null) {
                break; // (stripped traceln: No gridconnection without PT panels found)
            } else {
                String assetName = "Rooftop PT";
                double installedPTCapacity_kW = em.avgc_data.p_avgPTPanelSize_m2 * em.avgc_data.p_avgPTPower_kWpm2;

                // Compensate for pt if it is present (PT verdringt 1 PV-paneel-equivalent)
                if (house.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW)) {
                    J_EAProduction pvAsset = findFirst(house.c_productionAssets, ea -> ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
                    if (pvAsset != null) {
                        double newInstalledPVCapacity = max(0, pvAsset.getCapacityElectric_kW() - em.avgc_data.p_avgPTPanelSize_m2 * em.avgc_data.p_avgPVPower_kWpm2);
                        pvAsset.setCapacityElectric_kW(newInstalledPVCapacity, house);
                    }
                }
                new J_EAProduction(house, OL_EnergyAssetType.PHOTOTHERMAL, assetName, OL_EnergyCarriers.HEAT, installedPTCapacity_kW, em.p_timeParameters, em.pp_PVProduction35DegSouth_fr);

                // Warmtebuffer-parameters
                double lossFactor_WpK = 0; // For now no loss factor
                double minTemperature_degC = em.avgc_data.p_avgMinHeatBufferTemperature_degC;
                double maxTemperature_degC = em.avgc_data.p_avgMaxHeatBufferTemperature_degC;
                double initialTemperature_degC = (minTemperature_degC + maxTemperature_degC) / 2;
                double setTemperature_degC = initialTemperature_degC;
                double heatBufferStorageCapacity_m3 = em.avgc_data.p_avgHeatBufferWaterVolumePerPTSurface_m3pm2 * installedPTCapacity_kW / em.avgc_data.p_avgPTPower_kWpm2;
                double heatCapacity_JpK = em.avgc_data.p_waterHeatCapacity_JpkgK * (heatBufferStorageCapacity_m3 * em.avgc_data.p_waterDensity_kgpm3);

                new J_EAStorageHeat(house, OL_EnergyAssetType.STORAGE_HEAT, installedPTCapacity_kW, lossFactor_WpK, em.p_timeParameters, initialTemperature_degC, minTemperature_degC, maxTemperature_degC, setTemperature_degC, heatCapacity_JpK, OL_AmbientTempType.FIXED);

                houses.remove(house);
                orderedPTSystemsHouses.remove(house);
                orderedPTSystemsHouses.add(0, house);
                nbHousesWithPT++;
            }
        }
        em.f_updateActiveAssetsMetaData(); // (stripped UI staart: f_setScenarioToCustom + f_resetSettings)
    }

    /**
     * f_householdInsulation (tabHeating/Functions.java:434) — VERBATIM. Deterministic (order-stable, NO RNG):
     * brings the fraction of NON-A-label houses whose building shell is extra-insulated
     * ({@code lossScalingFactor_fr < 1}) to {@code roundToInt(houses_pct/100 * nbNonAHouses)}, always picking the
     * next house via {@code findFirst} over {@code housesGCList}. Raising sets a not-yet-insulated non-A house's
     * {@code lossScalingFactor_fr} to {@code 0.7} (30% shell-loss reductie); lowering resets an insulated one back
     * to {@code 1}. A-label houses are excluded from numerator and denominator (never touched). No null-guard on
     * {@code p_BuildingThermalAsset} — bug-faithful (source dereferences directly). Only the trailing UI staart
     * (f_setScenarioToCustom + f_resetSettings) is stripped; the server batches one recompute.
     */
    public static void setHouseholdInsulation(EnergyModel em, List<GCHouse> housesGCList, double houses_pct) {
        // AnyLogic count(coll, pred) -> stream count (identical semantics; count() is not in the compat shim).
        int nbHouses = (int) housesGCList.stream().filter(x -> x.p_insulationLabel != OL_GridConnectionInsulationLabel.A).count();
        int nbHousesWithImprovedInsulation = (int) housesGCList.stream().filter(x -> x.p_BuildingThermalAsset.getLossScalingFactor_fr() < 1 && x.p_insulationLabel != OL_GridConnectionInsulationLabel.A).count();
        int targetNbHousesWithImprovedInsulation = roundToInt(houses_pct / 100.0 * nbHouses);

        while (nbHousesWithImprovedInsulation < targetNbHousesWithImprovedInsulation) {
            GCHouse house = findFirst(housesGCList, x -> x.p_BuildingThermalAsset.getLossScalingFactor_fr() >= 1 && x.p_insulationLabel != OL_GridConnectionInsulationLabel.A);
            if (house != null) {
                house.p_BuildingThermalAsset.setLossScalingFactor_fr(0.7);
                nbHousesWithImprovedInsulation++;
            } else {
                throw new RuntimeException("Unable to find house that does not yet have additional insulation");
            }
        }
        while (nbHousesWithImprovedInsulation > targetNbHousesWithImprovedInsulation) {
            GCHouse house = findFirst(housesGCList, x -> x.p_BuildingThermalAsset.getLossScalingFactor_fr() < 1 && x.p_insulationLabel != OL_GridConnectionInsulationLabel.A);
            if (house != null) {
                house.p_BuildingThermalAsset.setLossScalingFactor_fr(1);
                nbHousesWithImprovedInsulation--;
            } else {
                throw new RuntimeException("Unable to find house that has additional insulation");
            }
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings — server does one batched f_runRapidSimulation)
    }

    /**
     * f_calculatePeakHeatDemand_kW (tabHeating/Functions.java:210). Sums the peak consumption of every HEAT
     * profile asset and adds the building-shell loss at a 30 K temperature difference. Verbatim.
     */
    private static double calculatePeakHeatDemand_kW(GridConnection gc) {
        double peakHeatDemand_kW = 0.0;
        for (J_EAProfile j_ea : gc.c_profileAssets) {
            if (j_ea.getEnergyCarrier() == OL_EnergyCarriers.HEAT) {
                peakHeatDemand_kW += j_ea.getPeakConsumptionPower_kW();
            }
        }
        if (gc.p_BuildingThermalAsset != null) {
            double maximalTemperatureDifference_K = 30.0;
            peakHeatDemand_kW += gc.p_BuildingThermalAsset.getLossFactor_WpK() * maximalTemperatureDifference_K / 1000;
        }
        return peakHeatDemand_kW;
    }

    /**
     * Ported helper for the AnyLogic {@code randomWhere(coll, pred)} idiom (a uniform pick over the matching
     * elements, {@code null} when none match). The draw is routed through the injected {@link LoaderRandom}
     * ({@code uniformDiscr(0, n-1)}, inclusive) so cooking selection is reproducible but NOT AnyLogic-bit-equal.
     */
    private static <T> T randomWhere(List<T> list, Predicate<T> pred, LoaderRandom rng) {
        List<T> matches = findAll(list, pred);
        if (matches.isEmpty()) {
            return null;
        }
        return matches.get(rng.uniformDiscr(0, matches.size() - 1));
    }

    /**
     * f_setVehiclesPrivateParking (tabMobility/Functions.java:1662) — the HOUSEHOLD private-parked car slider
     * (bound to {@code sl_householdPrivateEVs_pct} in Level.level.xml, NOT {@code f_setElectricCars} which is the
     * companies effect). Converts petroleum &harr; electric cars among the private-parked (driveway) fleet to hit
     * {@code roundToInt(pct/100 * privateFleet.size())} EVs, using the shuffled {@code orderedVehiclesPrivateParking}
     * (headless stand-in for {@code zero_Interface.c_orderedVehiclesPrivateParking}). Consumption is SCALED by
     * {@code ratioEVToPetroleumFuelConsumption} (not read from AVGC) to preserve the car's "size", verbatim.
     *
     * <p><b>RNG (reconstruction, flagged).</b> petroleum&rarr;EV sizes the new EV with random draws — charge power
     * {@code randomTrue(0.6) ? (randomTrue(0.4) ? 3.2 : 5.6) : 11.0} kW and storage {@code uniform_discr(65,90)} kWh.
     * The AnyLogic source draws from the interface agent's default RNG; the headless catalog layer has no such
     * stream, so {@code rng} is a DEDICATED seeded {@link LoaderRandom} (deterministic per session, NOT
     * AnyLogic-bit-equal — consistent with the deferred pinned-randomness manifest). The balance closes regardless;
     * only which exact EV size each car gets is affected. Because sizing is randomized, the slider is NOT
     * bit-reversible (EV&rarr;petroleum&rarr;EV yields a differently-sized EV) — faithful to the source.
     */
    public static void setVehiclesPrivateParking(EnergyModel em, List<I_Vehicle> orderedVehiclesPrivateParking,
                                                 List<GCHouse> gcListHouses, double privateParkingEV_pct, LoaderRandom rng) {
        List<I_Vehicle> gcListOrderedVehiclesPrivateParking = orderedVehiclesPrivateParking.stream()
                .filter(h -> gcListHouses.contains(h.getOwner()))
                .collect(Collectors.toCollection(ArrayList::new));

        int nbOfPrivateParkedEV = (int) gcListHouses.stream()
                .filter(gc -> gc.p_eigenOprit)
                .mapToLong(x -> x.c_electricVehicles.size()).sum();
        int desiredNbOfPrivateParkedEV = roundToInt(privateParkingEV_pct / 100 * gcListOrderedVehiclesPrivateParking.size());

        // We scale the consumption instead of getting the petroleumFuel/EV parameter from avgc data to represent the 'size' of the car
        double ratioEVToPetroleumFuelConsumption = em.avgc_data.p_avgEVEnergyConsumptionCar_kWhpkm / em.avgc_data.p_avgGasolineConsumptionCar_kWhpkm;

        while (nbOfPrivateParkedEV > desiredNbOfPrivateParkedEV) {
            J_EAEV j_ea = (J_EAEV) findFirst(gcListOrderedVehiclesPrivateParking, h -> h instanceof J_EAEV);
            if (j_ea.getVehicleScaling_fr() != 1) {
                throw new RuntimeException("f_setVehiclesPrivateParking does not work with vehicles that have a vehicleScaling other than 1");
            }
            J_ActivityTrackerTrips triptracker = j_ea.getTripTracker();
            boolean availability = j_ea.getAvailability();
            double energyConsumption_kWhpkm = j_ea.getEnergyConsumption_kWhpkm() / ratioEVToPetroleumFuelConsumption;
            j_ea.removeEnergyAsset();
            gcListOrderedVehiclesPrivateParking.remove(j_ea);
            orderedVehiclesPrivateParking.remove(j_ea);
            J_EAFuelVehicle petroleumFuelCar = new J_EAFuelVehicle(j_ea.getOwner(), energyConsumption_kWhpkm, em.p_timeParameters, 1, OL_VehicleType.CAR, triptracker, OL_EnergyCarriers.PETROLEUM_FUEL, availability);
            gcListOrderedVehiclesPrivateParking.add(petroleumFuelCar);
            orderedVehiclesPrivateParking.add(petroleumFuelCar);
            nbOfPrivateParkedEV--;
        }
        while (nbOfPrivateParkedEV < desiredNbOfPrivateParkedEV) {
            J_EAFuelVehicle petroleumFuelVehicle = (J_EAFuelVehicle) findFirst(gcListOrderedVehiclesPrivateParking, h -> h.getEAType() == OL_EnergyAssetType.PETROLEUM_FUEL_VEHICLE);
            if (petroleumFuelVehicle.getVehicleScaling_fr() != 1) {
                throw new RuntimeException("f_setVehiclesPrivateParking does not work with vehicles that have a vehicleScaling other than 1");
            }
            J_ActivityTrackerTrips triptracker = petroleumFuelVehicle.getTripTracker();
            boolean availability = petroleumFuelVehicle.getAvailability();
            double energyConsumption_kWhpkm = petroleumFuelVehicle.getEnergyConsumption_kWhpkm() * ratioEVToPetroleumFuelConsumption;
            petroleumFuelVehicle.removeEnergyAsset();
            gcListOrderedVehiclesPrivateParking.remove(petroleumFuelVehicle);
            orderedVehiclesPrivateParking.remove(petroleumFuelVehicle);
            double capacityElectricity_kW = rng.randomTrue(0.6) ? (rng.randomTrue(0.4) ? 3.2 : 5.6) : 11.0;
            double storageCapacity_kWh = rng.uniformDiscr(65, 90);
            J_EAEV ev = new J_EAEV(petroleumFuelVehicle.getOwner(), capacityElectricity_kW, storageCapacity_kWh, 1, em.p_timeParameters, energyConsumption_kWhpkm, 1, OL_VehicleType.CAR, triptracker, availability);

            // Check if charging management is present if not: add default management
            if (((GridConnection) petroleumFuelVehicle.getOwner()).f_getCurrentChargingType() == OL_ChargingAttitude.NONE) {
                ((GridConnection) petroleumFuelVehicle.getOwner()).f_addChargingManagement(OL_ChargingAttitude.SIMPLE);
            }

            gcListOrderedVehiclesPrivateParking.add(ev);
            orderedVehiclesPrivateParking.add(ev);
            nbOfPrivateParkedEV++;
        }
        // (stripped: V2G-capable slider update, f_setScenarioToCustom + f_resetSettings)
    }

    /** Set true the first time {@link #setPublicChargers} is asked for a charger count it cannot deliver (see below). */
    private static boolean publicChargersStubDiverged = false;

    /** Whether the public-charger stub was ever invoked with a goal it could not honour (runner reads this to flag). */
    public static boolean publicChargersStubDiverged() {
        return publicChargersStubDiverged;
    }

    /** Reset the stub-divergence flag between fresh loads (the runner loads one em per scenario). */
    public static void resetPublicChargersStubFlag() {
        publicChargersStubDiverged = false;
    }

    /**
     * f_setPublicChargingStations (tabMobility/Functions.java:1532-1600) — VERBATIM port (stub replaced
     * 2026-07-14, unblocked by loader.InterfaceStartup which now builds {@code c_orderedPublicChargers} and
     * {@code c_mappingOfVehiclesPerCharger} exactly like Zero_Interface's UI startup). Semantics: the ordered
     * charger list is MRU (a toggled charger moves to index 0); deactivating a charger re-registers its mapped
     * petrol cars (they park without a charger again), activating removes them (they "become" the charger's
     * default EVs — the 4 default EVs per charger already exist from the loader, also on inactive chargers).
     * The charger default-EV LOAD follows {@code v_isActive} via the normal pause mechanism. 0 RNG draws.
     * DROPPED (display-only): the V1G/V2G ShapeSlider.setValue tail (:1573-1590 — pure UI slider positions) and
     * the f_setScenarioToCustom/f_resetSettings UI bookkeeping (:1593-1598). Both RuntimeExceptions kept.
     */
    public static void setPublicChargers(EnergyModel em, List<GCPublicCharger> gcListChargers, double publicChargers_pct) {
        int totalNbChargers = gcListChargers.size();
        int currentNbChargers = (int) gcListChargers.stream().filter(x -> x.v_isActive).count();
        int nbChargersGoal = roundToInt(publicChargers_pct / 100 * totalNbChargers);

        while (currentNbChargers > nbChargersGoal) {
            GCPublicCharger gc = findFirst(em.c_orderedPublicChargers, x -> x.v_isActive);
            if (gc != null) {
                gc.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
                em.c_orderedPublicChargers.remove(gc);
                em.c_orderedPublicChargers.add(0, gc);
                currentNbChargers--;

                for (J_EAFuelVehicle car : em.c_mappingOfVehiclesPerCharger.get(gc.p_uid)) {
                    car.reRegisterEnergyAsset(em.p_timeParameters);
                }
            } else {
                throw new RuntimeException("Charger slider error: there are not sufficient chargers to remove");
            }
        }
        while (currentNbChargers < nbChargersGoal) {
            GCPublicCharger gc = findFirst(em.c_orderedPublicChargers, x -> !x.v_isActive);
            if (gc != null) {
                gc.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
                em.c_orderedPublicChargers.remove(gc);
                em.c_orderedPublicChargers.add(0, gc);
                currentNbChargers++;

                for (J_EAFuelVehicle car : em.c_mappingOfVehiclesPerCharger.get(gc.p_uid)) {
                    J_ActivityTrackerTrips tripTracker = car.getTripTracker(); //Needed, as triptracker is removed when removeEnergyAsset is called.
                    car.removeEnergyAsset();
                    car.setTripTracker(tripTracker);//Re-set the triptracker again, for storing.
                }
            } else {
                throw new RuntimeException("Charger slider error: there are no more chargers to add");
            }
        }
    }

    /**
     * f_setChargingAttitude (tabMobility/Functions.java:1376) — VERBATIM (UI-staart vervangen). Zet de
     * laadstrategie op elke GC in {@code gcList} via de al-geporte {@link GridConnection#f_addChargingManagement}
     * (attitude -> management-klasse-switch; maakt ook een {@code J_ChargePoint(true,true)} als er geen is).
     * Geen RNG, geen stubs — alle zes J_ChargingManagement*-klassen bestaan. Toegepast op ELKE GC in de lijst,
     * ook zonder EV's (attitude != null -> geen throw). CUSTOM zou in f_addChargingManagement gooien; de
     * catalog-laag stuurt CUSTOM nooit door (dat is de display-only 'Gevarieerd'-staat).
     */
    public static void setChargingAttitude(EnergyModel em, List<GridConnection> gcList, OL_ChargingAttitude attitude) {
        gcList.forEach(x -> x.f_addChargingManagement(attitude));
        em.f_updateActiveAssetsMetaData(); // (stripped UI staart: f_setScenarioToCustom + f_resetSettings)
    }

    /**
     * f_setV1GChargerCapabilities (tabMobility/Functions.java:1602) — VERBATIM. Zet V1G-capable op {@code goal_pct}
     * van de (actieve) laadpalen via de al door InterfaceStartup gebouwde MRU-lijst {@code em.c_orderedV1GChargers}
     * (toggle + naar index 0), precies zoals {@link #setPublicChargers}. Deterministisch, geen RNG.
     */
    public static void setV1GChargerCapabilities(EnergyModel em, List<GCPublicCharger> gcListChargers, double goal_pct) {
        int totalNbChargers = gcListChargers.size();
        int currentNbChargers = (int) gcListChargers.stream().filter(x -> x.f_getChargePoint().getV1GCapable()).count();
        int nbChargersGoal = roundToInt(goal_pct / 100.0 * totalNbChargers);
        while (currentNbChargers < nbChargersGoal) {
            GCPublicCharger charger = findFirst(em.c_orderedV1GChargers, x -> gcListChargers.contains(x) && !x.f_getChargePoint().getV1GCapable());
            charger.f_getChargePoint().setV1GCapability(true);
            currentNbChargers++;
            em.c_orderedV1GChargers.remove(charger);
            em.c_orderedV1GChargers.add(0, charger);
        }
        while (currentNbChargers > nbChargersGoal) {
            GCPublicCharger charger = findFirst(em.c_orderedV1GChargers, x -> gcListChargers.contains(x) && x.f_getChargePoint().getV1GCapable());
            charger.f_getChargePoint().setV1GCapability(false);
            currentNbChargers--;
            em.c_orderedV1GChargers.remove(charger);
            em.c_orderedV1GChargers.add(0, charger);
        }
        em.f_updateActiveAssetsMetaData(); // (stripped UI staart)
    }

    /**
     * f_setV2GChargerCapabilities (tabMobility/Functions.java:1632) — VERBATIM. Als {@link #setV1GChargerCapabilities}
     * maar voor V2G-capability, muterend op {@code em.c_orderedV2GChargers}.
     */
    public static void setV2GChargerCapabilities(EnergyModel em, List<GCPublicCharger> gcListChargers, double goal_pct) {
        int totalNbChargers = gcListChargers.size();
        int currentNbChargers = (int) gcListChargers.stream().filter(x -> x.f_getChargePoint().getV2GCapable()).count();
        int nbChargersGoal = roundToInt(goal_pct / 100.0 * totalNbChargers);
        while (currentNbChargers < nbChargersGoal) {
            GCPublicCharger charger = findFirst(em.c_orderedV2GChargers, x -> gcListChargers.contains(x) && !x.f_getChargePoint().getV2GCapable());
            charger.f_getChargePoint().setV2GCapability(true);
            currentNbChargers++;
            em.c_orderedV2GChargers.remove(charger);
            em.c_orderedV2GChargers.add(0, charger);
        }
        while (currentNbChargers > nbChargersGoal) {
            GCPublicCharger charger = findFirst(em.c_orderedV2GChargers, x -> gcListChargers.contains(x) && x.f_getChargePoint().getV2GCapable());
            charger.f_getChargePoint().setV2GCapability(false);
            currentNbChargers--;
            em.c_orderedV2GChargers.remove(charger);
            em.c_orderedV2GChargers.add(0, charger);
        }
        em.f_updateActiveAssetsMetaData(); // (stripped UI staart)
    }

    /**
     * f_setV2GEVCapabilities (tabMobility/Functions.java:1728) — VERBATIM. Zet V2G-capable op {@code goal_pct} van
     * de privé-geparkeerde EV's (cars). Bouwt per call een VERSE lokale lijst uit {@code em.c_orderedVehiclesPrivateParking}
     * en MRU-reordert ALLEEN die lokale lijst (bron schrijft nooit terug — faithful quirk: de volgorde persisteert niet).
     * Geen RNG.
     */
    public static void setV2GEVCapabilities(EnergyModel em, List<GCHouse> gcListHouses, double goal_pct) {
        List<I_Vehicle> all = findAll(em.c_orderedVehiclesPrivateParking,
                v -> gcListHouses.contains(((J_EA) v).getOwner()) && v instanceof J_EAEV && ((J_EAEV) v).getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE);
        List<J_EAEV> evs = all.stream().map(v -> (J_EAEV) v).collect(Collectors.toList());
        int totalNbEVs = evs.size();
        int currentNbEVsV2GCapable = (int) evs.stream().filter(J_EAEV::getV2GCapable).count();
        int nbEVsV2GCapableGoal = roundToInt(goal_pct / 100.0 * totalNbEVs);
        while (currentNbEVsV2GCapable < nbEVsV2GCapableGoal) {
            J_EAEV j_ea = findFirst(evs, x -> x.getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE && !x.getV2GCapable());
            j_ea.setV2GCapable(true);
            currentNbEVsV2GCapable++;
            evs.remove(j_ea);
            evs.add(0, j_ea);
        }
        while (currentNbEVsV2GCapable > nbEVsV2GCapableGoal) {
            J_EAEV j_ea = findFirst(evs, x -> x.getEAType() == OL_EnergyAssetType.ELECTRIC_VEHICLE && x.getV2GCapable());
            j_ea.setV2GCapable(false);
            currentNbEVsV2GCapable--;
            evs.remove(j_ea);
            evs.add(0, j_ea);
        }
        em.f_updateActiveAssetsMetaData(); // (stripped UI staart)
    }

    /**
     * f_activateV2G (tabMobility/Functions.java:1765) — VERBATIM body, MET GEMARKEERDE robustness-afwijking. Zet
     * V2G-laadmodus aan/uit op elke GC via de al-geporte {@link GridConnection#f_activateV2GChargingMode}.
     * GERECONSTRUEERD: AnyLogic toont de activeer-checkbox alleen bij een V2G-capabele laadstrategie
     * ({@code J_ChargingManagementSimple.setV2GActive(true)} GOOIT, en NONE zou NPE'en). Headless slaan we bij
     * ACTIVEREN de SIMPLE/NONE-beheerde GCs over i.p.v. te crashen — zelfde uitkomst als de UI-gate. Deactiveren
     * mag altijd (Simple gooit alleen op {@code true}).
     */
    public static void activateV2G(EnergyModel em, List<GridConnection> gcList, boolean activateV2G) {
        for (GridConnection GC : gcList) {
            if (activateV2G) {
                OL_ChargingAttitude t = GC.f_getCurrentChargingType();
                if (t == OL_ChargingAttitude.SIMPLE || t == OL_ChargingAttitude.NONE) {
                    continue; // GERECONSTRUEERD: niet-V2G-capabele strategie -> overslaan i.p.v. bron-throw/NPE
                }
            }
            GC.f_activateV2GChargingMode(activateV2G, em.p_timeParameters, em.p_timeVariables);
        }
        em.f_updateActiveAssetsMetaData(); // (stripped UI staart)
    }

    /**
     * f_getPVTProfilePointer (tabElectricity/Functions.java:580). Maps a PV orientation to the engine's
     * pre-built production profile pointer. (The EASTWEST->SOUTH fall-through bug lives in the LOADER's copy,
     * not this one — this switch has explicit breaks; kept verbatim so behaviour matches the tab-agent source.)
     */
    static J_ProfilePointer getPVTProfilePointer(EnergyModel em, OL_PVOrientation pvtOrientation, String gridConnectionID) {
        J_ProfilePointer profilePointer = null;

        switch (pvtOrientation) {
            case EASTWEST:
                profilePointer = em.pp_PVProduction15DegEastWest_fr;
                break;
            case SOUTH:
                profilePointer = em.pp_PVProduction35DegSouth_fr;
                break;
            case CUSTOM:
                profilePointer = em.f_findProfile("GC: " + gridConnectionID + " custom pv profile");
                if (profilePointer == null) {
                    throw new RuntimeException("Can't find custom profile pointer for GC with custom orientation.");
                }
                break;
        }

        return profilePointer;
    }
}
