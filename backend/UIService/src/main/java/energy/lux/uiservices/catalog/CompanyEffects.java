package energy.lux.uiservices.catalog;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

import com.anylogic.engine.Utilities;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.*;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * G4-4 — the PER-GRID-CONNECTION mutation bodies of the remake's {@code UI_company} screen
 * ({@code Agents/UI_company/Code/Functions.java}), ported verbatim.
 *
 * <p><b>Why this file exists.</b> Every effect in the collection-wide input effects addresses a COLLECTION (all houses, all
 * companies, the three slider grid-connections). The company screen is the one screen in the model whose
 * controls address exactly ONE {@code GridConnection} — Ate's issue-#14 bullet "sliders specifically for a
 * single (company) GC". Three of its slider bodies have no collection-level twin at all
 * ({@code f_setGCCapacity}, {@code f_setBattery}, {@code f_setPVSystem}); they live here, verbatim, with only
 * the AnyLogic UI tail stripped (the {@code f_setScenario(2)} + {@code f_setSimulateYearScreen()} pair that
 * every company ActionCode ends with — the server does one batched {@code f_runRapidSimulation} instead, exactly
 * as the collection-wide input effects declares for its own stripped tails).
 *
 * <p><b>The other five live company controls need nothing new.</b> {@code sl_electricityDemandCompanyReduction},
 * {@code sl_heatDemandCompanyReduction}, {@code sl_mobilityDemandCompanyReduction}, {@code cb_curtailmentCompany}
 * and {@code cb_smartChargingCompany} run the SAME statements as their collection-level siblings — the company
 * ActionCode is literally the loop body of {@code f_setDemandReduction} / {@code f_setHeatDemandReduction} /
 * {@code f_setMobilityDemandReduction} / {@code f_setCurtailment} / {@code f_setChargingAttitude} over one GC.
 * {@link CompanyCatalog} therefore calls those ported functions with a single-element list rather than
 * duplicating them here: same code path, same anchors.
 *
 * <p><b>Provisional (Track K standing constraint).</b> Additive only — nothing existing changes shape. This
 * whole layer moves to the middle layer when Erik's API design (issue #2) lands.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class CompanyEffects {

    private CompanyEffects() {}

    /** {@code f_setGCCapacity} type argument, verbatim from the ActionCode strings. */
    public static final String DELIVERY = "DELIVERY";
    /** {@code f_setGCCapacity} type argument, verbatim from the ActionCode strings. */
    public static final String FEEDIN = "FEEDIN";
    /** {@code f_setGCCapacity} type argument, verbatim (no company control sends it; kept for completeness). */
    public static final String PHYSICAL = "PHYSICAL";

    /**
     * {@code f_setGCCapacity(GridConnection, double, String)} (UI_company/Functions.java, ALCODESTART
     * ::1713537591117) — VERBATIM. Reads the three live capacities, replaces the one the {@code type} names and
     * writes all three back through {@code setCapacities_kW}. Bound to {@code sl_GCCapacityCompany} (DELIVERY)
     * and {@code sl_GCCapacityCompany_Feedin} (FEEDIN).
     *
     * <p>NB the getters are the SHARED-capacity-inclusive ones
     * ({@code getContractedDeliveryCapacity_kW() = own + currently shared}), exactly as in the source: with no
     * capacity-sharing contract in play the shared term is 0, so this round-trips.
     */
    public static void setGCCapacity(GridConnection GC, double setGridConnectionCapacity_kW, String type) {
        double contractedDeliveryCapacity_kW = GC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();
        double contractedFeedinCapacity_kW = GC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW();
        double physicalCapacity_kW = GC.v_liveConnectionMetaData.getPhysicalCapacity_kW();

        switch (type) {
            case DELIVERY:
                contractedDeliveryCapacity_kW = setGridConnectionCapacity_kW;
                break;
            case FEEDIN:
                contractedFeedinCapacity_kW = setGridConnectionCapacity_kW;
                break;
            case PHYSICAL:
                physicalCapacity_kW = setGridConnectionCapacity_kW;
                break;
            default:
                throw new IllegalArgumentException("unknown capacity type: " + type + " (use DELIVERY|FEEDIN|PHYSICAL)");
        }

        GC.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW,
                physicalCapacity_kW);
    }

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
        J_EAStorage batteryAsset = findFirst(GC.c_storageAssets, p -> p.getEAType() == OL_EnergyAssetType.STORAGE_ELECTRIC);

        if (setBatteryCapacity_kWh == 0) {
            if (batteryAsset != null) {
                batteryAsset.removeEnergyAsset();
            }
        } else {
            double c_rate = 1.0 / em.avgc_data.avgRatioBatteryCapacity_v_Power();
            if (batteryAsset == null) {
                batteryAsset = new J_EAStorageElectric(GC, setBatteryCapacity_kWh * c_rate, setBatteryCapacity_kWh,
                        0.5, em.p_timeParameters);
            } else {
                if (batteryAsset.getStorageCapacity_kWh() != 0) {
                    c_rate = ((J_EAStorageElectric) batteryAsset).getCapacityElectric_kW()
                            / ((J_EAStorageElectric) batteryAsset).getStorageCapacity_kWh();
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

    /**
     * {@code f_setPVSystem(GridConnection, double)} (UI_company/Functions.java, ALCODESTART::1713954180112) —
     * VERBATIM. Resizes the existing rooftop-PV asset, removes it at 0 kWp, or creates one through
     * {@link #addPVAsset}.
     */
    public static void setPVSystem(EnergyModel em, GridConnection GC, double v_rooftopPV_kWp) {
        J_EAProduction pvAsset = findFirst(GC.c_productionAssets, p -> p.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pvAsset != null) {
            if (v_rooftopPV_kWp == 0) {
                pvAsset.removeEnergyAsset();
            } else {
                pvAsset.setCapacityElectric_kW(v_rooftopPV_kWp, GC);
            }
        } else {
            if (v_rooftopPV_kWp != 0) {
                addPVAsset(em, GC, OL_EnergyAssetType.PHOTOVOLTAIC, v_rooftopPV_kWp);
            }
        }
    }

    /**
     * {@code f_addPVAsset(GridConnection, OL_EnergyAssetType, double)} (UI_company/Functions.java, ALCODESTART
     * ::1715952034311) — VERBATIM, including the {@code "Solar Panels"} asset name and the
     * {@code pp_PVProduction35DegSouth_fr} profile pointer.
     */
    public static void addPVAsset(EnergyModel em, GridConnection parentGC, OL_EnergyAssetType asset_type,
                                  double installedPower_kW) {
        String asset_name = "Solar Panels";
        double capacityElectric_kW = installedPower_kW;
        J_TimeParameters timeParameters = em.p_timeParameters;

        new J_EAProduction(parentGC, asset_type, asset_name, OL_EnergyCarriers.ELECTRICITY, capacityElectric_kW,
                timeParameters, em.pp_PVProduction35DegSouth_fr);
        parentGC.v_liveAssetsMetaData.updateActiveAssetData(new ArrayList<GridConnection>(List.of(parentGC)));
    }

    // ------------------------------------------------------------------ readers (the slider knob positions)

    /**
     * Installed rooftop PV of one connection, in kWp — the value {@code sl_rooftopPVCompany} shows. Same
     * summation as {@code SolarFieldSlider.capacity_ha}, but over one GC and any owner class.
     */
    public static double installedPV_kW(GridConnection gc) {
        double sum = 0;
        for (J_EAProduction ea : gc.c_productionAssets) {
            if (ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC) {
                sum += ea.getCapacityElectric_kW();
            }
        }
        return sum;
    }

    /** Installed electric storage of one connection, in kWh — the value {@code sl_batteryCompany} shows. */
    public static double installedBattery_kWh(GridConnection gc) {
        J_EAStorage battery = findFirst(gc.c_storageAssets, p -> p.getEAType() == OL_EnergyAssetType.STORAGE_ELECTRIC);
        return battery != null ? battery.getStorageCapacity_kWh() : 0;
    }

    /**
     * The PV ceiling of {@code f_setPVSliderPresets} (UI_company, ALCODESTART::1714139629738):
     * {@code p_avgRatioRoofPotentialPV * p_roofSurfaceArea_m2 * p_avgPVPower_kWpm2}, with the source's own
     * "flat roof" guard ({@code max <= min -> min + 1000}) applied by the caller against the baseline min.
     */
    public static double roofPVPotential_kW(EnergyModel em, GridConnection gc) {
        return em.avgc_data.avgRatioRoofPotentialPV() * gc.p_roofSurfaceArea_m2 * em.avgc_data.avgPVPower_kWpm2();
    }

    /**
     * Electricity-savings percentage of ONE connection — the knob position of
     * {@code sl_electricityDemandCompanyReduction}. Mirrors {@code ElectricityReductionIncreaseSlider.demandSavings_pct} (base-weighted
     * mean of {@code 1 - profileScaling}) restricted to this GC's {@code fixedConsumptionElectric_kW} profiles.
     */
    public static double electricitySavingsPct(GridConnection gc) {
        double base = 0, saved = 0;
        for (J_EAProfile p : gc.c_profileAssets) {
            if (p.getAssetFlowCategory() == energy.lux.engine.optionlists.OL_AssetFlowCategories.fixedConsumptionElectric_kW) {
                double b = p.getBaseConsumption_kWh();
                base += b;
                saved += (1 - p.getProfileScaling_fr()) * b;
            }
        }
        return base > 0 ? saved / base * 100 : 0;
    }

    /** Heat-savings percentage of ONE connection ({@code sl_heatDemandCompanyReduction}); HEAT non-production profiles. */
    public static double heatSavingsPct(GridConnection gc) {
        double base = 0, saved = 0;
        for (J_EAProfile p : gc.c_profileAssets) {
            if (p.getEnergyCarrier() == OL_EnergyCarriers.HEAT && !(p instanceof J_EAProduction)) {
                double b = p.getBaseConsumption_kWh();
                base += b;
                saved += (1 - p.getProfileScaling_fr()) * b;
            }
        }
        return base > 0 ? saved / base * 100 : 0;
    }

    /**
     * Transport-savings percentage of ONE connection ({@code sl_mobilityDemandCompanyReduction}). The source's
     * own reader ({@code f_setSelectedGCSliders}:1506-1509) takes trip-tracker [0]; the mean is identical because
     * the slider writes them all equal, and it degrades gracefully when a tracker is missing.
     */
    public static double transportSavingsPct(GridConnection gc) {
        double sum = 0;
        int n = 0;
        for (var tt : gc.c_tripTrackers) {
            sum += (1 - tt.getDistanceScaling_fr()) * 100;
            n++;
        }
        return n > 0 ? sum / n : 0;
    }

    /**
     * True when this connection has a battery-management algorithm — used only to explain the battery slider in
     * the UI; kept next to {@link #setBattery}, which is what installs one.
     */
    public static boolean hasBatteryManagement(GridConnection gc) {
        I_BatteryManagement bm = gc.f_getBatteryManagement();
        return bm != null;
    }

    /** True when this connection carries at least one asset of the given type (presence gate for a control). */
    public static boolean hasAsset(GridConnection gc, OL_EnergyAssetType type) {
        for (J_EA ea : gc.c_productionAssets) if (ea.getEAType() == type) return true;
        for (J_EA ea : gc.c_storageAssets) if (ea.getEAType() == type) return true;
        return false;
    }

    /**
     * f_setHeatingType (UI_company Functions.java:234-400) — VERBATIM, with two headless adaptations in the
     * UNREACHABLE-for-BP {@code DISTRICTHEAT} branch: the UI-only {@code f_setErrorScreen(...)} banner is rendered
     * as {@link Utilities#traceln} (no physics), and {@code setLatLon} is the Agent-shim method (GridNode extends
     * Agent) so it ports as-is. The :237 early-return (quirk 4) ALWAYS fires for BP because the loader sets
     * {@code plannedHeatingType == currentHeatingType} and {@code GC.f_getCurrentHeatingType()} returns exactly
     * that stored type &rarr; heating apply is a guaranteed no-op. Body ported for faithfulness / later milestones.
     */
    public static void setHeatingType(EnergyModel em, GridConnection GC, OL_GridConnectionHeatingType selectedHeatingType) {
        // Check if selected is not the same as previous, if not: continue with the setting of new heating type
        if (GC.f_getCurrentHeatingType() == selectedHeatingType) {
            //traceln("Selected heating type is the same as previous heating type");
            return;
        }

        // Remove from heat grid if it was connected to one.
        GC.p_parentNodeHeat = null;
        GC.p_parentNodeHeatID = null;

        // Remove primary heating asset
        GC.f_removeAllHeatingAssets();

        // Get needed cacacity
        double capacityThermal_kW;

        // Select heat demand consumption asset
        J_EAConsumption heatDemandAsset = findFirst(GC.c_consumptionAssets, j_ea -> j_ea.getEAType() == OL_EnergyAssetType.HEAT_DEMAND);

        // Check heating demand asset is null (shouldnt be possible)
        if (heatDemandAsset != null) {
            capacityThermal_kW = heatDemandAsset.getBaseConsumption_kWh() / 8760 * 10; // --> average hourly consumption * 10 --> to always have enough capacity
        } else {
            // Select profile heat demand asset
            J_EAProfile heatDemandAsset_Profile = findFirst(GC.c_profileAssets, j_ea -> j_ea.getEnergyCarrier() == OL_EnergyCarriers.HEAT);

            if (heatDemandAsset_Profile != null) {
                capacityThermal_kW = heatDemandAsset_Profile.getPeakConsumptionPower_kW();//heatDemandAsset_Profile.getProfileScaling_fr() * max(heatDemandAsset_Profile.a_energyProfile_kWh)*4;
            } else {
                Utilities.traceln("No heating demand asset found for GC:" + GC.p_gridConnectionID);
                Utilities.traceln("--> No heating asset created");
                return;
            }
        }

        capacityThermal_kW = capacityThermal_kW * 2;//For now just make it always twice as high, to be able to support savings/additional consumption slider settings.

        // Algemeen
        J_TimeParameters timeParameters = em.p_timeParameters;
        double efficiency;
        double outputTemperature_degC;

        // Heatpump specifieke parameters
        double baseTemperature_degC = em.pp_ambientTemperature_degC.getCurrentValue();
        double capacityElectric_kW;
        OL_AmbientTempType ambientTempType;
        double sourceAssetHeatPower_kW;
        double belowZeroHeatpumpEtaReductionFactor;

        // Create selected heating type
        switch (selectedHeatingType) {
            case GAS_BURNER:

                // Add primary heating asset (gasburner)
                efficiency = em.avgc_data.avgEfficiencyGasBurner_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureGasBurner_degC();

                new J_EAConversionGasBurner(GC, capacityThermal_kW, efficiency, timeParameters, outputTemperature_degC);

                break;

            case HYBRID_HEATPUMP:

                // Add primary heating asset (heatpump)
                capacityElectric_kW = capacityThermal_kW / 3; //-- /3, want is hybride, dus kleiner
                efficiency = em.avgc_data.avgEfficiencyHeatpump_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureHybridHeatpump_degC();
                ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                sourceAssetHeatPower_kW = 0;
                belowZeroHeatpumpEtaReductionFactor = 1;

                // c_ambientDependentAssets registration happens in the engine (GridConnection
                // .f_connectToJ_EAFlex, :1027) when the J_EA ctor self-attaches — not here.
                new J_EAConversionHeatPump(GC, capacityElectric_kW, efficiency, timeParameters, outputTemperature_degC, baseTemperature_degC, sourceAssetHeatPower_kW, belowZeroHeatpumpEtaReductionFactor, ambientTempType);

                // Add secondary heating asset (gasburner)
                efficiency = em.avgc_data.avgEfficiencyGasBurner_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureGasBurner_degC();

                J_EAConversionGasBurner gasBurnerHybrid = new J_EAConversionGasBurner(GC, capacityThermal_kW, efficiency, timeParameters, outputTemperature_degC);
                //GC.p_secondaryHeatingAsset = gasBurnerHybrid;

                break;

            case ELECTRIC_HEATPUMP:

                // Add primary heating asset (heatpump)
                capacityElectric_kW = capacityThermal_kW;
                efficiency = em.avgc_data.avgEfficiencyHeatpump_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureElectricHeatpump_degC();
                ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                sourceAssetHeatPower_kW = 0;
                belowZeroHeatpumpEtaReductionFactor = 1;

                new J_EAConversionHeatPump(GC, capacityElectric_kW, efficiency, timeParameters, outputTemperature_degC, baseTemperature_degC, sourceAssetHeatPower_kW, belowZeroHeatpumpEtaReductionFactor, ambientTempType);

                // Add secondary heating asset (if needed??)		//E-boiler!!??
                break;

            case HYDROGENBURNER:

                efficiency = em.avgc_data.avgEfficiencyHydrogenBurner_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureHydrogenBurner_degC();

                // Add primary heating asset (hydrogenburner)
                new J_EAConversionHydrogenBurner(GC, capacityThermal_kW, efficiency, timeParameters, outputTemperature_degC);

                break;

            case DISTRICTHEAT:

                efficiency = em.avgc_data.avgEfficiencyDistrictHeatingDeliverySet_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureDistrictHeatingDeliverySet_degC();

                new J_EAConversionHeatDeliverySet(GC, capacityThermal_kW, efficiency, timeParameters, outputTemperature_degC);

                // Add GC to heat grid if it exists, else create new one
                GC.p_parentNodeHeat = findFirst(em.f_getRootGridNodes(), node -> node.p_energyCarrier == OL_EnergyCarriers.HEAT);
                if (GC.p_parentNodeHeat == null) {
                    GridNode GN_heat = em.add_pop_gridNodes();
                    GN_heat.p_gridNodeID = "Heatgrid";

                    // Check wether transformer capacity is known or estimated
                    GN_heat.p_capacity_kW = 1000000;
                    GN_heat.p_realCapacityAvailable = false;

                    // Basic GN information
                    GN_heat.p_description = "Warmtenet";

                    // Define node type
                    GN_heat.p_nodeType = OL_GridNodeType.HT;
                    GN_heat.p_energyCarrier = OL_EnergyCarriers.HEAT;

                    // Define GN location
                    GN_heat.p_latitude = 0;
                    GN_heat.p_longitude = 0;
                    GN_heat.setLatLon(GN_heat.p_latitude, GN_heat.p_longitude);

                    // Connect
                    GC.p_parentNodeHeat = GN_heat;

                    // Show warning that heat grid is not a simple solution
                    // HEADLESS ADAPTATION: source calls the UI-only f_setErrorScreen(...) error banner (absent
                    // headless, no physics) — rendered as traceln. Unreachable for BP (DISTRICTHEAT never planned).
                    Utilities.traceln("LET OP: Er is nu een 'warmtenet' gecreeerd. Maar er is geen warmtebron aanwezig in het model. Daarom zal de benodigde warmte voor het warmtenet in de resultaten te zien zijn als warmte import.");
                }
                GC.p_parentNodeHeatID = GC.p_parentNodeHeat.p_gridNodeID;
                break;

            case GAS_CHP:

                efficiency = em.avgc_data.avgEfficiencyCHP_thermal_fr() + em.avgc_data.avgEfficiencyCHP_electric_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureCHP_degC();
                double outputCapacityElectric_kW = (capacityThermal_kW / em.avgc_data.avgEfficiencyCHP_thermal_fr()) * em.avgc_data.avgEfficiencyCHP_electric_fr();

                new J_EAConversionGasCHP(GC, outputCapacityElectric_kW, capacityThermal_kW, efficiency, timeParameters, outputTemperature_degC);

                break;
        }

        // Add a management for the chosen heating type
        GC.f_addHeatManagement(selectedHeatingType, false);
    }
}
