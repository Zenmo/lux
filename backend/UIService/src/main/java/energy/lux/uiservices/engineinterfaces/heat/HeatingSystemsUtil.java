package energy.lux.uiservices.engineinterfaces.heat;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.AverageGCData;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import energy.lux.loader.SliderGCBuilder;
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
            if (gc.isActive && gc.getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                nbGCsWithHeating++;
                if (gc.getCurrentHeatingType() == type) {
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
        //   - SPOOK-installaties (getHeatingTypeIsGhost) tellen mee als warmte-installatie maar staan in geen
        //     enkele pool, dus ze kunnen niet naar een ander type en niet weg van hun eigen type;
        //   - CUSTOM wordt geteld maar krijgt in de bron helemaal geen pool - f_addHeatAsset kan het niet bouwen.
        // Vraag je meer dan bereikbaar is, dan gooit de bron "No more GC left to change into raised slider type!"
        // en bij verlagen onder het spook-aantal loopt hij op een null. Dit bereik is precies de rand daarvoor.
        int total = 0, ownAll = 0, ownGhost = 0, othersConvertible = 0;
        for (GridConnection gc : gcList) {
            if (!gc.isActive || gc.getCurrentHeatingType() == OL_GridConnectionHeatingType.NONE) {
                continue;
            }
            total++;
            OL_GridConnectionHeatingType heating = gc.getCurrentHeatingType();
            boolean ghost = gc.getHeatingTypeIsGhost();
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
     * trailing UI staart is replaced by {@link EnergyModel#updateActiveAssetsMetaData()}.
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
            if (GC.isActive && GC.getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                totalNrOfHeatingSystems++;
                switch (GC.getCurrentHeatingType()) {
                    case GAS_BURNER:
                        nbGasBurners++;
                        if (!GC.getHeatingTypeIsGhost()) {
                            gasBurnerGCs.add(GC);
                        }
                        break;
                    case HYBRID_HEATPUMP:
                        nbHybridHeatpumps++;
                        if (!GC.getHeatingTypeIsGhost()) {
                            hybridHeatpumpGCs.add(GC);
                        }
                        break;
                    case ELECTRIC_HEATPUMP:
                        nbElectricHeatpumps++;
                        if (!GC.getHeatingTypeIsGhost()) {
                            electricHeatpumpGCs.add(GC);
                        }
                        break;
                    case DISTRICTHEAT:
                        nbHTHeatGrid++;
                        if (!GC.getHeatingTypeIsGhost()) {
                            HTHeatGridGCs.add(GC);
                        }
                        break;
                    case LT_DISTRICTHEAT:
                        nbLTHeatGrid++;
                        if (!GC.getHeatingTypeIsGhost()) {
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
                changingGC.disconnectFromHeatGridNode();
                changingGC.removeAllHeatingAssets();
                addHeatAsset(em, changingGC, changedSliderHeatingType, calculatePeakHeatDemand_kW(changingGC));
                changingGC.addHeatManagement(changedSliderHeatingType, false);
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
                } else if (changedSliderHeatingType == OL_GridConnectionHeatingType.LT_DISTRICTHEAT) {
                    changingGC = findFirst(orderedHeatingSystemGCList, gc -> LTHeatGridGCs.contains(gc));
                    LTHeatGridGCs.remove(changingGC);
                }
                changingGC.disconnectFromHeatGridNode();
                changingGC.removeAllHeatingAssets();
                addHeatAsset(em, changingGC, newHeatingType, calculatePeakHeatDemand_kW(changingGC));
                changingGC.addHeatManagement(newHeatingType, false);
                currentNumberOfChangedHeatingType--;
            }
        }
        // (stripped UI staart: f_setScenarioToCustom + f_resetSettings)
        em.updateActiveAssetsMetaData();
    }

    /**
     * Constructs and attaches the heating conversion assets for the target heating type based on peak heat demand.
     */
    private static void addHeatAsset(
            EnergyModel em,
            GridConnection parentGC,
            OL_GridConnectionHeatingType heatAssetType,
            double maxHeatOutputPower_kW
    ) {
        maxHeatOutputPower_kW = maxHeatOutputPower_kW * 2;
        AverageGCData avgc_data = em.averageGCData;
        TimeParameters timeParameters = em.timeParameters;
        switch (heatAssetType) {
            case GAS_BURNER:
                {
                    double heatOutputCapacityGasBurner_kW =
                            max(avgc_data.minimumGasBurnerOutputCapacity_kW(), maxHeatOutputPower_kW);
                    new EAConversionGasBurner(
                            parentGC,
                            heatOutputCapacityGasBurner_kW,
                            avgc_data.averageEfficiencyGasBurner_fr(),
                            timeParameters,
                            90
                    );
                    break;
                }
            case HYBRID_HEATPUMP:
                {
                    double inputCapacityElectric_kW =
                            max(avgc_data.minimumHeatpumpElectricCapacity_kW(), maxHeatOutputPower_kW / 3);
                    addHeatPump(
                            parentGC,
                            timeParameters,
                            inputCapacityElectric_kW,
                            avgc_data.averageEfficiencyHeatpump_fr(),
                            avgc_data.averageOutputTemperatureHybridHeatpump_degC(),
                            em.ambientTemperatureProfilePointer_degC.getCurrentValue(),
                            OL_AmbientTempType.AMBIENT_AIR
                    );
                    double heatOutputCapacityGasBurner_kW =
                            max(avgc_data.minimumGasBurnerOutputCapacity_kW(), maxHeatOutputPower_kW);
                    new EAConversionGasBurner(
                            parentGC,
                            heatOutputCapacityGasBurner_kW,
                            avgc_data.averageEfficiencyGasBurner_fr(),
                            timeParameters,
                            avgc_data.averageOutputTemperatureGasBurner_degC()
                    );
                    break;
                }
            case ELECTRIC_HEATPUMP:
                {
                    double inputCapacityElectric_kW =
                            max(avgc_data.minimumHeatpumpElectricCapacity_kW(), maxHeatOutputPower_kW);
                    addHeatPump(
                            parentGC,
                            timeParameters,
                            inputCapacityElectric_kW,
                            avgc_data.averageEfficiencyHeatpump_fr(),
                            avgc_data.averageOutputTemperatureElectricHeatpump_degC(),
                            em.ambientTemperatureProfilePointer_degC.getCurrentValue(),
                            OL_AmbientTempType.AMBIENT_AIR
                    );
                    break;
                }
            case GAS_CHP:
                {
                    double outputCapacityElectric_kW =
                            (maxHeatOutputPower_kW / avgc_data.averageEfficiencyCHPThermal_fr()) * avgc_data.averageEfficiencyCHPElectric_fr();
                    double outputTemperature_degC = avgc_data.averageOutputTemperatureCHP_degC();
                    double efficiency =
                            avgc_data.averageEfficiencyCHPThermal_fr() + avgc_data.averageEfficiencyCHPElectric_fr();
                    new EAConversionGasCHP(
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
                            max(avgc_data.minimumDistrictHeatingDeliverySetOutputCapacity_kW(), maxHeatOutputPower_kW);
                    double outputTemperature_degC = avgc_data.averageOutputTemperatureDistrictHeatingDeliverySet_degC();
                    double efficiency = avgc_data.averageEfficiencyDistrictHeatingDeliverySet_fr();
                    new EAConversionHeatDeliverySet(
                            parentGC,
                            heatOutputCapacityDeliverySet_kW,
                            efficiency,
                            timeParameters,
                            outputTemperature_degC
                    );
                    connectToSliderHeatGrid(em, parentGC);
                    break;
                }
            case LT_DISTRICTHEAT:
                {
                    double cop = avgc_data.averageLowTemperatureHeatGridHeatpumpCoefficientOfPerformance();
                    if (cop <= 0) {
                        throw new IllegalStateException("Low-temperature heat grid COP must be positive.");
                    }
                    double inputCapacityElectric_kW =
                            max(avgc_data.minimumHeatpumpElectricCapacity_kW(), maxHeatOutputPower_kW / cop);
                    EAConversionHeatPump heatPump = addHeatPump(
                            parentGC,
                            timeParameters,
                            inputCapacityElectric_kW,
                            avgc_data.averageEfficiencyHeatpump_fr(),
                            avgc_data.averageOutputTemperatureElectricHeatpump_degC(),
                            em.ambientTemperatureProfilePointer_degC.getCurrentValue(),
                            OL_AmbientTempType.HEAT_GRID
                    );
                    // Heat-grid heat pumps keep a fixed configured COP because ambient temperature updates skip them.
                    heatPump.setCoefficientOfPerformance(cop);
                    connectToSliderHeatGrid(em, parentGC);
                    break;
                }
        }
    }

    private static EAConversionHeatPump addHeatPump(
            GridConnection parentGC,
            TimeParameters timeParameters,
            double inputCapacityElectric_kW,
            double efficiency,
            double outputTemperature_degC,
            double baseTemperature_degC,
            OL_AmbientTempType ambientTempType
    ) {
        return new EAConversionHeatPump(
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
    }

    /**
     * Connects {@code gc} to the dedicated ROOT HEAT {@link GridNode} pre-created at startup for
     * district-heating sliders ({@link SliderGCBuilder#SLIDER_HEAT_GRID_ID}). Never connects to Excel heat nodes.
     */
    public static void connectToSliderHeatGrid(EnergyModel em, GridConnection gc) {
        GridNode sliderHeatGrid = findFirst(
                em.gridNodes,
                node -> node.energyCarrier == OL_EnergyCarriers.HEAT
                        && node.heatNodeType == OL_HeatNodeType.ROOT
                        && SliderGCBuilder.SLIDER_HEAT_GRID_ID.equals(node.gridNodeID)
        );
        if (sliderHeatGrid == null) {
            throw new IllegalStateException(
                    "No slider heat grid node found among grid nodes - expected " + SliderGCBuilder.SLIDER_HEAT_GRID_ID
            );
        }
        gc.connectToHeatGridNode(sliderHeatGrid);
    }

    private static double calculatePeakHeatDemand_kW(GridConnection gc) {
        double peakHeatDemand_kW = 0.0;
        for (I_ProfileAsset j_ea : gc.getAllProfileAssets()) {
            if (j_ea.getEnergyCarrier() == OL_EnergyCarriers.HEAT) {
                peakHeatDemand_kW += j_ea.getPeakConsumptionPower_kW();
            }
        }
        if (gc.buildingThermalAsset != null) {
            double maximalTemperatureDifference_K = 30.0;
            peakHeatDemand_kW += gc.buildingThermalAsset.getLossFactor_WpK() * maximalTemperatureDifference_K / 1000;
        }
        return peakHeatDemand_kW;
    }
}
