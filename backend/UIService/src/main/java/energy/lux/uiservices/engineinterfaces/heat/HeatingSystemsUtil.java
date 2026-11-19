package energy.lux.uiservices.engineinterfaces.heat;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_GridNodeType;
import java.util.ArrayList;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static java.lang.Math.max;

public class HeatingSystemsUtil {
    // TODO: Checking and Cleanup of this class
    // Reader
    public static double heatingType_pct(List<? extends GridConnection> gcs, OL_GridConnectionHeatingType type) {
        int nbGCsWithHeating = 0;
        int nbGCsWithThisHeatingType = 0;
        for (GridConnection gc : gcs) {
            if (gc.v_isActive && gc.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                nbGCsWithHeating++;
                if (gc.f_getCurrentHeatingType() == type) {
                    nbGCsWithThisHeatingType++;
                }
            }
        }
        return nbGCsWithHeating == 0 ? 0 : 100.0 * nbGCsWithThisHeatingType / nbGCsWithHeating;
    }

    // Range Reader
    public static double[] heatingTypeRange(List<? extends GridConnection> gcList, OL_GridConnectionHeatingType type) {
        // Het BEREIK dat f_setHeatingSystems voor dit type kan halen, uit dezelfde tellingen die de bron zelf
        // maakt (setHeatingSystems hieronder, r.492-505 in de bron). Twee dingen zitten wel in de NOEMER maar kunnen
        // nooit omgezet worden, en die maken 0..100 tot een leugen:
        //   - SPOOK-installaties (f_getHeatingTypeIsGhost) tellen mee als warmte-installatie maar staan in geen
        //     enkele pool, dus ze kunnen niet naar een ander type en niet weg van hun eigen type;
        //   - CUSTOM wordt geteld maar krijgt in de bron helemaal geen pool - f_addHeatAsset kan het niet bouwen.
        // Vraag je meer dan bereikbaar is, dan gooit de bron "No more GC left to change into raised slider type!"
        // en bij verlagen onder het spook-aantal loopt hij op een null. Dit bereik is precies de rand daarvoor.
        int total = 0, ownAll = 0, ownGhost = 0, othersConvertible = 0;
        for (GridConnection gc : gcList) {
            if (!gc.v_isActive || gc.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.NONE) {
                continue;
            }
            total++;
            OL_GridConnectionHeatingType heating = gc.f_getCurrentHeatingType();
            boolean ghost = gc.f_getHeatingTypeIsGhost();
            if (heating == type) {
                ownAll++;
                if (ghost) {
                    ownGhost++;
                }
            } else if (!ghost && heating != OL_GridConnectionHeatingType.CUSTOM) {
                othersConvertible++;
            }
        }
        if (total == 0) {
            return new double[] {0, 0};
        }
        return new double[] {
                reachablePct(ownGhost, total, true),
                reachablePct(ownAll + othersConvertible, total, false)
        };
    }

    // Effect
    public static void setHeatingClamped(
            EnergyModel em,
            List<? extends GridConnection> gcList,
            List<GridConnection> ordered,
            OL_GridConnectionHeatingType type,
            double pct
    ) {
        // De interface kent het bereik hierboven en laat de knop er niet voorbij, maar een verzoek kan ook uit
        // een oud tabblad of met de hand komen. Klemmen in DEZE laag houdt setHeatingSystems verbatim en zorgt dat
        // een onbereikbaar percentage het dichtstbijzijnde bereikbare doet in plaats van de server op te blazen.
        double[] range = heatingTypeRange(gcList, type);
        setHeatingSystems(
                em,
                new ArrayList<GridConnection>(gcList),
                ordered,
                type,
                Math.min(range[1], Math.max(range[0], pct))
        );
    }

    private static double reachablePct(int count, int total, boolean floorSide) {
        // De bron rekent het doel om met roundToInt(total * pct / 100), dus het grootste TOONBARE percentage is
        // het grootste hele getal waarvan dat doel nog binnen `count` valt (en omgekeerd voor de ondergrens).
        for (int pct = 0; pct <= 100; pct++) {
            int goal = (int) Math.floor(total * (floorSide ? pct : 100 - pct) / 100.0 + 0.5);
            if (floorSide ? goal >= count : goal <= count) {
                return floorSide ? pct : 100 - pct;
            }
        }
        return floorSide ? 0 : 100;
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
    public static void setHeatingSystems(
            EnergyModel em,
            List<GridConnection> gcList,
            List<GridConnection> orderedHeatingSystemGCList,
            OL_GridConnectionHeatingType changedSliderHeatingType,
            double sliderGoal_pct
    ) {
        int totalNrOfHeatingSystems = 0;
        int nbGasBurners = 0, nbHybridHeatpumps = 0, nbElectricHeatpumps = 0, nbHTHeatGrid = 0, nbLTHeatGrid = 0, nbCustomHeating =
                0;
        List<GridConnection> gasBurnerGCs = new ArrayList<>(), hybridHeatpumpGCs = new ArrayList<>(), electricHeatpumpGCs =
                new ArrayList<>(), HTHeatGridGCs = new ArrayList<>(), LTHeatGridGCs = new ArrayList<>();
        for (GridConnection GC : gcList) {
            if (GC.v_isActive && GC.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                totalNrOfHeatingSystems++;
                switch (GC.f_getCurrentHeatingType()) {
                    case GAS_BURNER:
                        nbGasBurners++;
                        if (!GC.f_getHeatingTypeIsGhost()) {
                            gasBurnerGCs.add(GC);
                        }
                        break;
                    case HYBRID_HEATPUMP:
                        nbHybridHeatpumps++;
                        if (!GC.f_getHeatingTypeIsGhost()) {
                            hybridHeatpumpGCs.add(GC);
                        }
                        break;
                    case ELECTRIC_HEATPUMP:
                        nbElectricHeatpumps++;
                        if (!GC.f_getHeatingTypeIsGhost()) {
                            electricHeatpumpGCs.add(GC);
                        }
                        break;
                    case DISTRICTHEAT:
                        nbHTHeatGrid++;
                        if (!GC.f_getHeatingTypeIsGhost()) {
                            HTHeatGridGCs.add(GC);
                        }
                        break;
                    case LT_DISTRICTHEAT:
                        nbLTHeatGrid++;
                        if (!GC.f_getHeatingTypeIsGhost()) {
                            LTHeatGridGCs.add(GC);
                        }
                        break;
                    case CUSTOM:
                        nbCustomHeating++;
                        break;
                }
            }
        }
        int nbChangedHeatingTypeGoal = roundToInt(totalNrOfHeatingSystems * sliderGoal_pct / 100.0);
        int currentNumberOfChangedHeatingType = 0;
        switch (changedSliderHeatingType) {
            case GAS_BURNER:
                currentNumberOfChangedHeatingType = nbGasBurners;
                break;
            case HYBRID_HEATPUMP:
                currentNumberOfChangedHeatingType = nbHybridHeatpumps;
                break;
            case ELECTRIC_HEATPUMP:
                currentNumberOfChangedHeatingType = nbElectricHeatpumps;
                break;
            case DISTRICTHEAT:
                currentNumberOfChangedHeatingType = nbHTHeatGrid;
                break;
            case LT_DISTRICTHEAT:
                currentNumberOfChangedHeatingType = nbLTHeatGrid;
                break;
        }
        if (currentNumberOfChangedHeatingType < nbChangedHeatingTypeGoal) {
            while (currentNumberOfChangedHeatingType < nbChangedHeatingTypeGoal) {
                GridConnection changingGC = null;
                if (changedSliderHeatingType != OL_GridConnectionHeatingType.GAS_BURNER && gasBurnerGCs.size() > 0) {
                    changingGC = findFirst(orderedHeatingSystemGCList, gc -> gasBurnerGCs.contains(gc));
                    gasBurnerGCs.remove(changingGC);
                } else if (changedSliderHeatingType != OL_GridConnectionHeatingType.HYBRID_HEATPUMP
                        && hybridHeatpumpGCs.size() > 0) {
                    changingGC = findFirst(orderedHeatingSystemGCList, gc -> hybridHeatpumpGCs.contains(gc));
                    hybridHeatpumpGCs.remove(changingGC);
                } else if (changedSliderHeatingType != OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
                        && electricHeatpumpGCs.size() > 0) {
                    changingGC = findFirst(orderedHeatingSystemGCList, gc -> electricHeatpumpGCs.contains(gc));
                    electricHeatpumpGCs.remove(changingGC);
                } else if (changedSliderHeatingType != OL_GridConnectionHeatingType.DISTRICTHEAT
                        && HTHeatGridGCs.size() > 0) {
                    changingGC = findFirst(orderedHeatingSystemGCList, gc -> HTHeatGridGCs.contains(gc));
                    HTHeatGridGCs.remove(changingGC);
                } else if (changedSliderHeatingType != OL_GridConnectionHeatingType.LT_DISTRICTHEAT
                        && LTHeatGridGCs.size() > 0) {
                    changingGC = findFirst(orderedHeatingSystemGCList, gc -> LTHeatGridGCs.contains(gc));
                    LTHeatGridGCs.remove(changingGC);
                } else {
                    throw new RuntimeException("No more GC left to change into raised slider type!");
                }
                if (changingGC == null) {
                    throw new RuntimeException(
                            "orderedHeatingSystemGClist does not contain a GC found by this function!"
                    );
                }
                changingGC.f_disconnectFromHeatGridNode();
                changingGC.f_removeAllHeatingAssets();
                addHeatAsset(em, changingGC, changedSliderHeatingType, calculatePeakHeatDemand_kW(changingGC));
                changingGC.f_addHeatManagement(changedSliderHeatingType, false);
                currentNumberOfChangedHeatingType++;
            }
        } else {
            while (currentNumberOfChangedHeatingType > nbChangedHeatingTypeGoal) {
                GridConnection changingGC = null;
                OL_GridConnectionHeatingType newHeatingType = OL_GridConnectionHeatingType.GAS_BURNER;
                if (changedSliderHeatingType == OL_GridConnectionHeatingType.GAS_BURNER) {
                    changingGC = findFirst(orderedHeatingSystemGCList, gc -> gasBurnerGCs.contains(gc));
                    gasBurnerGCs.remove(changingGC);
                    newHeatingType = OL_GridConnectionHeatingType.HYBRID_HEATPUMP;
                } else if (changedSliderHeatingType == OL_GridConnectionHeatingType.HYBRID_HEATPUMP) {
                    changingGC = findFirst(orderedHeatingSystemGCList, gc -> hybridHeatpumpGCs.contains(gc));
                    hybridHeatpumpGCs.remove(changingGC);
                } else if (changedSliderHeatingType == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP) {
                    changingGC = findFirst(orderedHeatingSystemGCList, gc -> electricHeatpumpGCs.contains(gc));
                    electricHeatpumpGCs.remove(changingGC);
                } else if (changedSliderHeatingType == OL_GridConnectionHeatingType.DISTRICTHEAT) {
                    changingGC = findFirst(orderedHeatingSystemGCList, gc -> HTHeatGridGCs.contains(gc));
                    HTHeatGridGCs.remove(changingGC);
                    newHeatingType = initialRestoreHeatingType(changingGC);
                } else if (changedSliderHeatingType == OL_GridConnectionHeatingType.LT_DISTRICTHEAT) {
                    changingGC = findFirst(orderedHeatingSystemGCList, gc -> LTHeatGridGCs.contains(gc));
                    LTHeatGridGCs.remove(changingGC);
                    newHeatingType = initialRestoreHeatingType(changingGC);
                }
                changingGC.f_disconnectFromHeatGridNode();
                changingGC.f_removeAllHeatingAssets();
                addHeatAsset(em, changingGC, newHeatingType, calculatePeakHeatDemand_kW(changingGC));
                changingGC.f_addHeatManagement(newHeatingType, false);
                currentNumberOfChangedHeatingType--;
            }
        }
        // (stripped UI staart: f_setScenarioToCustom + f_resetSettings)
        em.f_updateActiveAssetsMetaData();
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
    private static void addHeatAsset(
            EnergyModel em,
            GridConnection parentGC,
            OL_GridConnectionHeatingType heatAssetType,
            double maxHeatOutputPower_kW
    ) {
        // ONVOORWAARDELIJK (tabHeating-variant, bron r.1021)
        maxHeatOutputPower_kW = maxHeatOutputPower_kW * 2;
        J_AVGC_data avgc_data = em.avgc_data;
        J_TimeParameters timeParameters = em.p_timeParameters;
        switch (heatAssetType) {
            case GAS_BURNER:
                {
                    double heatOutputCapacityGasBurner_kW =
                            max(avgc_data.minGasBurnerOutputCapacity_kW(), maxHeatOutputPower_kW);
                    new J_EAConversionGasBurner(
                            parentGC,
                            heatOutputCapacityGasBurner_kW,
                            avgc_data.avgEfficiencyGasBurner_fr(),
                            timeParameters,
                            90
                    );
                    break;
                }
            case HYBRID_HEATPUMP:
                {
                    // Primary heatpump (/3 want hybride: gasbrander springt bij) — ambient-dependent registratie
                    // gebeurt in de engine (GridConnection.f_connectToJ_EAFlex, :1027), niet hier.
                    double inputCapacityElectric_kW =
                            max(avgc_data.minHeatpumpElectricCapacity_kW(), maxHeatOutputPower_kW / 3);
                    double efficiency = avgc_data.avgEfficiencyHeatpump_fr();
                    double baseTemperature_degC = em.pp_ambientTemperature_degC.getCurrentValue();
                    double outputTemperature_degC = avgc_data.avgOutputTemperatureHybridHeatpump_degC();
                    OL_AmbientTempType ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                    double sourceAssetHeatPower_kW = 0;
                    double belowZeroHeatpumpEtaReductionFactor = 1;
                    new J_EAConversionHeatPump(
                            parentGC,
                            inputCapacityElectric_kW,
                            efficiency,
                            timeParameters,
                            outputTemperature_degC,
                            baseTemperature_degC,
                            sourceAssetHeatPower_kW,
                            belowZeroHeatpumpEtaReductionFactor,
                            ambientTempType
                    );
                    // Secondary gasburner
                    double heatOutputCapacityGasBurner_kW =
                            max(avgc_data.minGasBurnerOutputCapacity_kW(), maxHeatOutputPower_kW);
                    double gbEfficiency = avgc_data.avgEfficiencyGasBurner_fr();
                    double gbOutputTemperature_degC = avgc_data.avgOutputTemperatureGasBurner_degC();
                    new J_EAConversionGasBurner(
                            parentGC,
                            heatOutputCapacityGasBurner_kW,
                            gbEfficiency,
                            timeParameters,
                            gbOutputTemperature_degC
                    );
                    break;
                }
            case ELECTRIC_HEATPUMP:
                {
                    double inputCapacityElectric_kW =
                            max(avgc_data.minHeatpumpElectricCapacity_kW(), maxHeatOutputPower_kW);
                    double efficiency = avgc_data.avgEfficiencyHeatpump_fr();
                    double baseTemperature_degC = em.pp_ambientTemperature_degC.getCurrentValue();
                    // let op: Electric-variant
                    double outputTemperature_degC = avgc_data.avgOutputTemperatureElectricHeatpump_degC();
                    OL_AmbientTempType ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                    new J_EAConversionHeatPump(
                            parentGC,
                            inputCapacityElectric_kW,
                            efficiency,
                            timeParameters,
                            outputTemperature_degC,
                            baseTemperature_degC,
                            0,
                            1,
                            ambientTempType
                    );
                    break;
                }
            case GAS_CHP:
                {
                    double outputCapacityElectric_kW =
                            (maxHeatOutputPower_kW / avgc_data.avgEfficiencyCHP_thermal_fr()) * avgc_data.avgEfficiencyCHP_electric_fr();
                    double outputTemperature_degC = avgc_data.avgOutputTemperatureCHP_degC();
                    double efficiency =
                            avgc_data.avgEfficiencyCHP_thermal_fr() + avgc_data.avgEfficiencyCHP_electric_fr();
                    new J_EAConversionGasCHP(
                            parentGC,
                            outputCapacityElectric_kW,
                            maxHeatOutputPower_kW,
                            efficiency,
                            timeParameters,
                            outputTemperature_degC
                    );
                    break;
                }
            case DISTRICTHEAT:
                {
                    double heatOutputCapacityDeliverySet_kW =
                            max(avgc_data.minDistrictHeatingDeliverySetOutputCapacity_kW(), maxHeatOutputPower_kW);
                    double outputTemperature_degC = avgc_data.avgOutputTemperatureDistrictHeatingDeliverySet_degC();
                    double efficiency = avgc_data.avgEfficiencyDistrictHeatingDeliverySet_fr();
                    new J_EAConversionHeatDeliverySet(
                            parentGC,
                            heatOutputCapacityDeliverySet_kW,
                            efficiency,
                            timeParameters,
                            outputTemperature_degC
                    );
                    connectToDesignatedOrDefaultHeatGrid(em, parentGC);
                    break;
                }
        }
    }

    /**
     * Connects {@code gc} to its designated {@code v_scenarioMetaData.heatNodeID}, or falls back to
     * an existing HEAT {@link GridNode} (creating {@code "Heatgrid"} if none exists).
     */
    public static void connectToDesignatedOrDefaultHeatGrid(EnergyModel em, GridConnection gc) {
        String heatNodeId = gc.v_scenarioMetaData != null ? gc.v_scenarioMetaData.heatNodeID : null;
        if (heatNodeId == null) {
            GridNode heatgrid =
                    findFirst(em.pop_gridNodes, node -> node.p_energyCarrier == OL_EnergyCarriers.HEAT);
            if (heatgrid == null) {
                heatgrid = createNewHeatGrid(em);
            }
            heatNodeId = heatgrid.p_gridNodeID;
        }
        gc.f_connectToHeatGridNode(heatNodeId);
    }

    /**
     * f_createNewHeatGrid (tabHeating/Functions.java:1098-1123) — VERBATIM. Adds a synthetic "Heatgrid" HT heat
     * {@link GridNode} (capacity 1e6 kW, {@code realCapacityAvailable=false}) at (0,0). The source's UI-only
     * {@code zero_Interface.f_setErrorScreen(...)} warning ("geen warmtebron -> warmte verschijnt als import") is
     * rendered as a {@link com.anylogic.engine.Utilities#traceln} (no physics), matching the CompanyScenarioRadioButton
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
        com.anylogic.engine.Utilities.traceln(
                "LET OP: Er is nu een 'warmtenet' gecreeerd. Maar er is geen warmtebron aanwezig in het "
                + "model. Daarom zal de benodigde warmte voor het warmtenet in de resultaten te zien zijn "
                + "als warmte import."
        );
        return GN_heat;
    }

    private static double calculatePeakHeatDemand_kW(GridConnection gc) {
        double peakHeatDemand_kW = 0.0;
        for (I_ProfileAsset j_ea : gc.getAllProfileAssets()) {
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

    private static OL_GridConnectionHeatingType initialRestoreHeatingType(GridConnection gc) {
        if (gc != null && gc.v_scenarioMetaData != null) {
            OL_GridConnectionHeatingType initialType = gc.v_scenarioMetaData.initialHeatingType;
            if (initialType == OL_GridConnectionHeatingType.GAS_BURNER
                    || initialType == OL_GridConnectionHeatingType.HYBRID_HEATPUMP
                    || initialType == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
                    || initialType == OL_GridConnectionHeatingType.GAS_CHP) {
                return initialType;
            }
        }
        return OL_GridConnectionHeatingType.GAS_BURNER;
    }
}
