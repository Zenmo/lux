package energy.lux.uiservices.catalog;

import static com.anylogic.engine.UtilitiesCollection.findFirst;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_scenario_Current;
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
 * {@link energy.lux.uiservices.inputs.CompanyInputs} therefore builds those effects with a single-element list rather than
 * duplicating them here: same code path, same anchors.
 *
 * <p><b>Provisional (Track K standing constraint).</b> Additive only — nothing existing changes shape. This
 * whole layer moves to the middle layer when Erik's API design (issue #2) lands.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class CompanyEffects {
    private CompanyEffects() {
    }

    // ------------------------------------------------------------------ baseline
    /**
     * The loaded values a company slider's RANGE is measured against — {@code p_scenarioSettings_Current} in the
     * source, where {@code f_setGCCapacitySliderPresets} / {@code f_setPVSliderPresets} /
     * {@code f_setBatSliderPresets} read their bounds.
     *
     * <p>Read from {@link J_scenario_Current}, not snapshotted. See {@link #baseline}.
     */
    public record Baseline(double pv_kW, double battery_kWh, double delivery_kW, double feedin_kW, double physical_kW) {}

    /**
     * One connection's baseline, off the model's own per-company record.
     *
     * <p><b>Why the record and not a live snapshot.</b> {@link J_scenario_Current} is
     * {@code p_scenarioSettings_Current} ported — the loaders fill it at load
     * ({@code GenericCompanyBuilder}, {@code ZormCompanyBuilder}) and nothing writes it afterwards, so it is
     * the loaded state by construction. The catalogue used to take its own snapshot on the FIRST
     * {@code GET /company} instead, which is not the same instant: the main interface's company-PV slider
     * ({@code CompanyPVSlider}) mutates these very connections, so a snapshot taken after the user moved it
     * captured the MOVED value as the floor and the company screen could not be lowered back. That slider
     * already reads {@code getCurrentPV_kW()} for exactly this reason; this makes both screens agree.
     *
     * <p><b>The fallback.</b> Every {@code GCUtility} gets a record from the loaders, but
     * {@code GET /company} resolves an id against ALL grid connections and does not filter by type, so a
     * request naming a house or a battery lands here with nothing to read. Those connections fall back to
     * their live values — precisely what the old snapshot did, so nothing about that path changes. The boxed
     * getters are guarded rather than unboxed blind: a null deep inside a slider range would surface as an
     * NPE with no clue attached.
     */
    public static Baseline baseline(EnergyModel em, GridConnection GC) {
        J_scenario_Current current = em.c_scenarioMap_Current.get(GC.p_uid);
        if (current == null) {
            return new Baseline(
                    installedPV_kW(GC),
                    installedBattery_kWh(GC),
                    GC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(),
                    GC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(),
                    GC.v_liveConnectionMetaData.getPhysicalCapacity_kW()
            );
        }
        return new Baseline(
                orZero(current.getCurrentPV_kW()),
                orZero(current.getCurrentBatteryCapacity_kWh()),
                orZero(current.getCurrentContractDeliveryCapacity_kW()),
                orZero(current.getCurrentContractFeedinCapacity_kW()),
                orZero(current.getCurrentPhysicalConnectionCapacity_kW())
        );
    }

    private static double orZero(Number n) {
        return n == null ? 0.0 : n.doubleValue();
    }

    /**
     * {@code f_setGCCapacity} type argument, verbatim from the ActionCode strings.
     */
    public static final String DELIVERY = "DELIVERY";
    /**
     * {@code f_setGCCapacity} type argument, verbatim from the ActionCode strings.
     */
    public static final String FEEDIN = "FEEDIN";
    /**
     * {@code f_setGCCapacity} type argument, verbatim (no company control sends it; kept for completeness).
     */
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
                throw new IllegalArgumentException("unknown capacity type: "
                        + type
                        + " (use DELIVERY|FEEDIN|PHYSICAL)");
        }

        GC.v_liveConnectionMetaData.setCapacities_kW(
                contractedDeliveryCapacity_kW,
                contractedFeedinCapacity_kW,
                physicalCapacity_kW
        );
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
    public static void addPVAsset(
            EnergyModel em,
            GridConnection parentGC,
            OL_EnergyAssetType asset_type,
            double installedPower_kW
    ) {
        String asset_name = "Solar Panels";
        double capacityElectric_kW = installedPower_kW;
        J_TimeParameters timeParameters = em.p_timeParameters;

        new J_EAProduction(
                parentGC,
                asset_type,
                asset_name,
                OL_EnergyCarriers.ELECTRICITY,
                capacityElectric_kW,
                timeParameters,
                em.pp_PVProduction35DegSouth_fr
        );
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

    /**
     * Installed electric storage of one connection, in kWh — the value {@code sl_batteryCompany} shows.
     */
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

    /**
     * Heat-savings percentage of ONE connection ({@code sl_heatDemandCompanyReduction}); HEAT non-production profiles.
     */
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
}
