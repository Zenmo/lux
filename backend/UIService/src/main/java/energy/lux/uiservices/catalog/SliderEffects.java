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

    /** f_setDemandIncrease (tabElectricity/Functions.java:417): demand reduction with the sign flipped. */



    /**
     * f_setPVSystemHouses (tabElectricity/Functions.java:33). Adds/removes rooftop-PV on houses to hit
     * {@code roundToInt(PV_pct/100 * nbHouses)}, using {@code orderedPVSystemsHouses} for a deterministic,
     * monotone selection (each mutated house is moved to the FRONT of the ordered list). Removing a house's PV
     * also removes its home battery (faithful). {@code orderedPVSystemsHouses} is mutated in place and is the
     * headless stand-in for {@code zero_Interface.c_orderedPVSystemsHouses}.
     */
    /**
     * f_getPVSystemPercentage (tabElectricity/Functions.java:161) — VERBATIM. Returns {@code (installedPV_kWp,
     * PVPotential_kWp)} summed over {@code gcList}: installed = som van de PHOTOVOLTAIC-capaciteiten op GC's
     * waarvan de actieve flows PV bevatten; potentieel = per GC {@code max(installed, max(0.1, roofArea *
     * avgRatioRoofPotentialPV * avgPVPower))}. Package-visible zodat de company-PV-reader in SliderCatalog 'm hergebruikt.
     */

    /**
     * f_setPVSystemCompanies (tabElectricity/Functions.java:183) — VERBATIM (UI-staart gestript). Greedy en
     * DETERMINISTIC (geen RNG): spreidt PV over de actieve bedrijfs-GC's tot {@code target_pct} van hun totale
     * dak-POTENTIEEL gevuld is (capaciteit-gebaseerd, niet count-gebaseerd zoals bij woningen). ADD-pad vult elke
     * company tot zijn dakpotentieel; REMOVE-pad haalt PV weg maar herstelt de startup-PV ({@code getCurrentPV_kW}
     * uit {@code c_scenarioMap_Current}) en stopt zodra het doel bereikt is. Gebruikt de MRU-lijst
     * {@code orderedPVSystemsCompanies} (in-place gemuteerd, headless stand-in voor c_orderedPVSystemsCompanies).
     * Bewust NIET tussentijds {@code v_liveAssetsMetaData} verversen (bron leest 'm stale — faithful).
     */
    /**
     * f_addPVSystem (tabElectricity/Functions.java:249) — VERBATIM, GCUtility-scoped (de %-bedrijfsslider geeft
     * alleen utilities door; de woning-PV-slider is inline geport in {@link #setPVSystemHouses}). Resizet een
     * bestaand PV-asset (difference-based) of maakt een nieuw "Rooftop PV"-{@link J_EAProduction} op de ECHTE
     * oriëntatie van de GC ({@link #getPVTProfilePointer}) — NIET het scenario-pad met vaste 35°-Zuid "Solar
     * Panels". Zet de GC vooraan in de MRU {@code orderedPVSystemsCompanies}.
     */


    /**
     * f_removePVSystem (tabElectricity/Functions.java:278) — VERBATIM, GCUtility-scoped. Verwijdert het PV-asset
     * (indien aanwezig) en zet de GC vooraan in de MRU {@code orderedPVSystemsCompanies}.
     */


    /**
     * f_setCurtailment (tabElectricity/Functions.java:538). Toggles contract-capacity curtailment management
     * on/off across a GC collection: activate -&gt; {@code f_setExternalAssetManagement(new
     * J_CurtailManagementContractCapacity(GC, tp))}, deactivate -&gt; {@code f_removeExternalAssetManagement(
     * I_CurtailManagement.class)}. Verbatim mutation body; only the trailing UI staart is stripped.
     */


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

    /**
     * f_setAircos (tabHeating/Functions.java:321) — VERBATIM body; UI-staart vervangen. Brengt het aandeel
     * woningen met airco naar {@code roundToInt(nbHouses * airco_pct/100)} door {@link J_EAConversionAirConditioner}s
     * bij/af te bouwen. <b>RNG (aggregate-faithful, NIET AnyLogic-bit-identiek</b>, zoals {@link #setElectricCooking}):
     * de huiskeuze ({@code randomWhere}) én het aircovermogen ({@code uniform(3,6)}) lopen door de geïnjecteerde
     * seeded {@link LoaderRandom} — de COUNT klopt, maar WELKE huizen + welk kW-vermogen verschillen van AnyLogic's
     * stream (bit-parity vergt de draw-manifest). De {@code /100.0} zit in AnyLogic op de call-site (Level.level.xml)
     * en staat hier als eerste regel. Draw-VOLGORDE (selectie vóór vermogen) verbatim voor manifest-replay.
     */
    /**
     * f_setPTSystemHouses (tabHeating/Functions.java:470) — VERBATIM, DETERMINISTIC (order-stabiel, GEEN RNG: de
     * bron-{@code uniform(3,6)} is uitgecommentarieerd, capaciteit = {@code p_avgPTPanelSize_m2 * p_avgPTPower_kWpm2}).
     * Brengt het aandeel woningen met zonnecollector (photothermal/PT) naar {@code roundToInt(PT_pct/100 * nbHouses)}
     * via de geordende {@code orderedPTSystemsHouses} (elke gemuteerde woning naar index 0). Voegt per PT-woning een
     * PHOTOTHERMAL-{@link J_EAProduction} + warmtebuffer ({@link J_EAStorageHeat}) toe en compenseert de PV-capaciteit
     * (PT verdringt 1 PV-paneel); verwijderen doet het omgekeerd. UI-staart vervangen door f_updateActiveAssetsMetaData.
     */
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

}
