package energy.lux.uiservices.customgc;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.J_EA;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPeakShaving;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPrice;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumptionGridNode;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.J_CurtailManagementContractCapacity;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.engine.utils.GISUtil;
import energy.lux.loader.GISBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Issue #156 — the custom energy assets a user draws onto the map: the ported {@code tabElectricity}
 * custom-GC family ({@code f_addCustomSolarfarmGC} / {@code f_addCustomWindfarmGC} /
 * {@code f_addCustomGridBatteryGC}, {@code f_createAndLinkGISObjectCustomGC}, {@code f_removeCustomGC},
 * {@code f_deleteAllCustomGCs}, {@code f_updateCustomGC*Settings} and the six settings {@code ActionCode}s).
 *
 * <p>In the AnyLogic model this state hangs off the {@code tabElectricity} agent, because that is where the
 * buttons are drawn. There is no such agent here, so the three collections and their counters live on the
 * session instead ({@code SimulationSession.customGcs}) and every method takes the model it works on. That
 * matters on a Bedrijventerrein scenario switch, which swaps the whole {@link EnergyModel}: the registry is
 * dropped there rather than left pointing at connections of a model nobody holds any more.
 *
 * <p><b>Why a registry at all</b> — these are ordinary {@code GCEnergyProduction} / {@code GCGridBattery}
 * connections once created, indistinguishable from the ones the loader built. The lists are what makes
 * "custom" a fact rather than a guess: only a connection in one of them may be removed from the map or opened
 * on a settings page. The source does exactly this and for exactly this reason
 * ({@code f_removeCustomGCSelection}: <i>"Only allow deletion of custom created GCs"</i>).
 *
 * <p><b>Threading</b> — every caller holds the session monitor, as the other endpoints do.
 *
 * <p><i>PORT-DOC (bucket B) — written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class CustomGcService {

    // ---- The owner each custom connection is hung under -------------------------------------------------
    // The source passes p_defaultMainSliderGCName_solarfarm here — the string "Main solarfarm slider", which is
    // a GRID CONNECTION id, not an actor id. So f_connectToParents finds no ConnectionOwner for it and the
    // custom park is left with p_owner == null. That is a bug in the source, and one lux2 cannot import:
    // GridNode.f_setCongestionTariff dereferences gc.p_owner without a guard, so a null owner is an NPE
    // waiting on the congestion-tariff path. These are the actor ids the loader gives the three main slider
    // GCs (SliderGCBuilder), so a custom asset ends up under the same owner as the slider asset of its kind —
    // which is evidently what the source meant to write.
    private static final String OWNER_SOLARFARM = "Slider solarfarm owner";
    private static final String OWNER_WINDFARM = "Slider windfarm owner";
    private static final String OWNER_BATTERY = "Slider battery owner";

    /** Rule-of-thumb footprint of a custom wind park (f_createAndLinkGISObjectCustomGC): 1000 m2, circular. */
    private static final double WINDFARM_AREA_M2 = 1000;
    /** Rule-of-thumb footprint of a custom grid battery (same function): 400 m2, square. */
    private static final double BATTERY_AREA_M2 = 400;
    /** Both non-drawn kinds start at 1 MW (f_addCustomWindfarmGC / f_addCustomGridBatteryGC). */
    private static final double DEFAULT_CAPACITY_KW = 1000;
    /** A custom solar park needs at least this many corners before it is a shape (f_addCustomGCLocationSelection). */
    public static final int MIN_POLYGON_VERTICES = 3;

    // Slider bounds the source states inline in f_updateCustomGCGridBatterySettings, with its own reasons.
    private static final double MIN_BATTERY_STORAGE_MWH = 0.2;
    private static final double MAX_BATTERY_STORAGE_MWH = 20;
    /**
     * "Anylogic sliders dont round to int, but floor the numbers" — the source adds this to a computed slider
     * maximum so the bound it asked for is the bound it gets. Kept so a value read back from the engine still
     * validates against the range served with it: without it, setting a contracted capacity to exactly the
     * installed capacity can land a hair above its own max after the double round-trip.
     */
    private static final double SLIDER_FP_EPSILON = 1E-10;

    // The two label sets the source's combo boxes carry, verbatim, in their own order. They are the wire
    // contract of the two ENUM controls (value = index), so they may not be reordered without moving the UI.
    private static final List<String> PV_ORIENTATION_OPTIONS = List.of("Zuid (15°)", "Oost/West (35°)");
    private static final List<String> BATTERY_ALGORITHM_OPTIONS =
            List.of("Zelfverbruik", "Peak shaving", "Prijssturing");

    // ---- Control ids. The source's shape names minus their sl_/cb_ prefix, so every row is auditable. -----
    public static final String SOLAR_CAPACITY_KWPHA = "customGCSolarfarmInstalledCapacity_kWpha";
    public static final String SOLAR_CONTRACTED_KW = "customGCSolarfarmContractedCapacity_kW";
    public static final String SOLAR_CURTAILMENT = "customGCSolarfarmCurtailment";
    public static final String SOLAR_ORIENTATION = "customGCSolarfarmPVOrientation";
    public static final String WIND_CAPACITY_MW = "customGCWindfarmInstalledCapacity_MW";
    public static final String WIND_CONTRACTED_MW = "customGCWindfarmContractedCapacity_MW";
    public static final String WIND_CURTAILMENT = "customGCWindfarmCurtailment";
    public static final String BATTERY_STORAGE_MWH = "customGCGridBatteryInstalledCapacity_MWh";
    public static final String BATTERY_POWER_MW = "customGCGridBatteryInstalledCapacity_MW";
    public static final String BATTERY_ALGORITHM = "customGCGridBatteryAlgorithm";

    private final List<GCEnergyProduction> solarfarms = new ArrayList<>();
    private final List<GCEnergyProduction> windfarms = new ArrayList<>();
    private final List<GCGridBattery> batteries = new ArrayList<>();

    // v_customSolarfarmGCCounter and friends: they only ever go up, so a name is never reused inside a session
    // even after a delete. Same as the source.
    private int solarfarmCounter = 0;
    private int windfarmCounter = 0;
    private int batteryCounter = 0;

    // ------------------------------------------------------------------ queries

    /** Which kind this connection is, or null when it is not a custom asset at all. */
    public CustomGcKind kindOf(String gcId) {
        if (gcId == null) return null;
        if (contains(solarfarms, gcId)) return CustomGcKind.SOLARFARM;
        if (contains(windfarms, gcId)) return CustomGcKind.WINDFARM;
        if (contains(batteries, gcId)) return CustomGcKind.BATTERY;
        return null;
    }

    public boolean isEmpty() {
        return solarfarms.isEmpty() && windfarms.isEmpty() && batteries.isEmpty();
    }

    /** Every custom connection, as {@code {id, kind, name}} — the button block's "is there anything to delete". */
    public List<Map<String, Object>> list() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (GCEnergyProduction gc : solarfarms) out.add(entry(gc, CustomGcKind.SOLARFARM));
        for (GCEnergyProduction gc : windfarms) out.add(entry(gc, CustomGcKind.WINDFARM));
        for (GCGridBattery gc : batteries) out.add(entry(gc, CustomGcKind.BATTERY));
        return out;
    }

    // ------------------------------------------------------------------ create

    /**
     * f_addCustomSolarfarmGC — the drawn one. [ring] is the polygon the user clicked out, as a flat
     * {@code [lat, lon, lat, lon, ...]} array in click order, already validated as non-self-intersecting.
     *
     * <p>Installed capacity follows the shape: area in hectares times the project's own
     * {@code p_avgSolarFieldPower_kWppha}. The connection is contracted at the next whole 10 kW above that,
     * feed-in and physical alike, and delivery at 0 — a park takes nothing off the grid.
     */
    public GridConnection addSolarfarm(EnergyModel em, double[] ring, String gridNodeId) {
        GridNode gn = requireGridNode(em, gridNodeId);
        requireRing(ring);

        solarfarmCounter++;
        String id = "Custom_Solarfarm_" + solarfarmCounter;

        GridConnection solarpark = em.f_createGridConnectionDuringRuntime(
                GCEnergyProduction.class, id, OWNER_SOLARFARM, gn.p_gridNodeID, null);

        GIS_Object area = createAndLinkGisObject(em, solarpark, id, OL_GISObjectType.SOLARFARM, ring,
                "Zonnepark " + solarfarmCounter);

        double area_ha = GISUtil.polygonArea_m2(ring) / 10000.0;
        double installedCapacity_kW = area_ha * em.avgc_data.p_avgSolarFieldPower_kWppha;
        double maxContractedCapacity_kW = Math.ceil(installedCapacity_kW / 10.0) * 10.0;

        solarpark.v_liveConnectionMetaData.setCapacities_kW(0.0, maxContractedCapacity_kW, maxContractedCapacity_kW);
        solarpark.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);
        solarpark.v_liveAssetsMetaData.PVOrientation = OL_PVOrientation.SOUTH;

        new J_EAProduction(solarpark, OL_EnergyAssetType.PHOTOVOLTAIC, "Custom PV", OL_EnergyCarriers.ELECTRICITY,
                installedCapacity_kW, em.p_timeParameters, em.pp_PVProduction35DegSouth_fr);

        solarfarms.add((GCEnergyProduction) solarpark);
        placeOnMap(solarpark, area);
        return solarpark;
    }

    /** f_addCustomWindfarmGC — one click, one turbine of 1 MW, on a circular 1000 m2 footprint. */
    public GridConnection addWindfarm(EnergyModel em, double lat, double lon, String gridNodeId) {
        GridNode gn = requireGridNode(em, gridNodeId);

        windfarmCounter++;
        String id = "Custom_Windfarm_" + windfarmCounter;

        GridConnection windpark = em.f_createGridConnectionDuringRuntime(
                GCEnergyProduction.class, id, OWNER_WINDFARM, gn.p_gridNodeID, null);

        windpark.v_liveConnectionMetaData.setCapacities_kW(0.0, DEFAULT_CAPACITY_KW, DEFAULT_CAPACITY_KW);
        windpark.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);

        new J_EAProduction(windpark, OL_EnergyAssetType.WINDMILL, "Custom Windpark", OL_EnergyCarriers.ELECTRICITY,
                DEFAULT_CAPACITY_KW, em.p_timeParameters, em.pp_windProduction_fr);

        GIS_Object area = createAndLinkGisObject(em, windpark, id, OL_GISObjectType.WINDFARM,
                GISUtil.calculateCircleCoordinates(lat, lon, WINDFARM_AREA_M2), "Windpark " + windfarmCounter);

        windfarms.add((GCEnergyProduction) windpark);
        placeOnMap(windpark, area);
        return windpark;
    }

    /** f_addCustomGridBatteryGC — one click, 1 MW / (ratio x 1 MW) kWh, self-consumption, square 400 m2. */
    public GridConnection addBattery(EnergyModel em, double lat, double lon, String gridNodeId) {
        GridNode gn = requireGridNode(em, gridNodeId);

        batteryCounter++;
        String id = "Custom_Grid_Battery_" + batteryCounter;

        GridConnection battery = em.f_createGridConnectionDuringRuntime(
                GCGridBattery.class, id, OWNER_BATTERY, gn.p_gridNodeID, null);

        double storageCapacity_kWh = em.avgc_data.p_avgRatioBatteryCapacity_v_Power * DEFAULT_CAPACITY_KW;
        battery.v_liveConnectionMetaData.setCapacities_kW(
                DEFAULT_CAPACITY_KW, DEFAULT_CAPACITY_KW, DEFAULT_CAPACITY_KW);
        battery.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);

        new J_EAStorageElectric(battery, DEFAULT_CAPACITY_KW, storageCapacity_kWh, 0.5, em.p_timeParameters);
        battery.f_setBatteryManagement(new J_BatteryManagementSelfConsumptionGridNode(battery, em.p_timeParameters));

        GIS_Object area = createAndLinkGisObject(em, battery, id, OL_GISObjectType.BATTERY,
                GISUtil.calculateSquareCoordinates(lat, lon, BATTERY_AREA_M2), "Buurtbatterij " + batteryCounter);

        batteries.add((GCGridBattery) battery);
        placeOnMap(battery, area);
        return battery;
    }

    // ------------------------------------------------------------------ remove

    /** f_removeCustomGC. Returns false when the id is not one of ours — the source's "only custom" guard. */
    public boolean remove(EnergyModel em, String gcId) {
        GridConnection gc = find(gcId);
        if (gc == null) return false;

        gc.f_setActive(false, em.p_timeParameters, em.p_timeVariables);

        for (J_EA ea : new ArrayList<>(gc.c_energyAssets)) {
            ea.removeEnergyAsset();
        }

        for (GIS_Object obj : new ArrayList<>(gc.c_connectedGISObjects)) {
            obj.c_containedGridConnections.remove(gc);
            em.remove_pop_GIS_Objects(obj);
        }
        gc.c_connectedGISObjects.clear();

        // f_setActive(false) moved it into the paused pool; both lists are cleared so no collection the
        // engine walks still holds a connection the user just deleted.
        em.c_pausedGridConnections.remove(gc);
        em.c_gridConnections.remove(gc);
        if (gc instanceof GCEnergyProduction production) {
            em.remove_EnergyProductionSites(production);
            solarfarms.remove(production);
            windfarms.remove(production);
        } else if (gc instanceof GCGridBattery gridBattery) {
            em.remove_GridBatteries(gridBattery);
            batteries.remove(gridBattery);
        }
        return true;
    }

    /** f_deleteAllCustomGCs — also what a named scenario does to them before applying its own presets. */
    public void removeAll(EnergyModel em) {
        while (!solarfarms.isEmpty()) remove(em, solarfarms.get(0).p_gridConnectionID);
        while (!windfarms.isEmpty()) remove(em, windfarms.get(0).p_gridConnectionID);
        while (!batteries.isEmpty()) remove(em, batteries.get(0).p_gridConnectionID);
    }

    /**
     * Drop the registry WITHOUT touching a model — for the Bedrijventerrein scenario branch, which throws the
     * whole {@link EnergyModel} away and loads a fresh one. The connections these lists point at went with it;
     * calling {@link #removeAll} instead would walk a model nobody holds any more.
     */
    public void forget() {
        solarfarms.clear();
        windfarms.clear();
        batteries.clear();
    }

    // ------------------------------------------------------------------ settings page

    /**
     * f_updateCustomGCSolarfarmSettings / ...Windfarm... / ...GridBattery... — the settings page of ONE custom
     * asset: its read-outs and its controls, each with the range the source computes for it at that moment.
     *
     * <p>Controls travel in the same shape {@code GET /catalog} uses for a slider ({@code id, label, kind,
     * unit, min, max, step, value}, and {@code options} + an index {@code value} for an ENUM), so the settings
     * page renders with the same three primitives as every other row in the left rail.
     *
     * @return null when [gcId] is not a custom asset — the caller answers 404
     */
    public Map<String, Object> settings(EnergyModel em, String gcId) {
        CustomGcKind kind = kindOf(gcId);
        if (kind == null) return null;
        GridConnection gc = find(gcId);

        LinkedHashMap<String, Object> out = new LinkedHashMap<>();
        out.put("id", gc.p_gridConnectionID);
        out.put("kind", kind.toString());
        out.put("name", annotationOf(gc));
        out.put("gridNodeId", gc.p_parentNodeElectricID);

        LinkedHashMap<String, Object> readouts = new LinkedHashMap<>();
        List<Object> controls = new ArrayList<>();

        switch (kind) {
            case SOLARFARM -> {
                J_EAProduction pv = productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
                double capacity_kW = pv != null ? pv.getCapacityElectric_kW() : 0.0;
                double area_ha = solarfarmArea_ha(gc);
                double capacity_kWpha = area_ha > 0 ? capacity_kW / area_ha : 0.0;
                double avg_kWppha = em.avgc_data.p_avgSolarFieldPower_kWppha;

                readouts.put("area_ha", area_ha);
                readouts.put("installedCapacity_kW", capacity_kW);

                controls.add(slider(SOLAR_CAPACITY_KWPHA, "Vermogen per hectare", "kW/ha",
                        (int) (0.8 * avg_kWppha), (int) (1.2 * avg_kWppha), 10, capacity_kWpha));
                controls.add(enumControl(SOLAR_ORIENTATION, "Oriëntatie", PV_ORIENTATION_OPTIONS,
                        pvOrientationIndex(em, pv)));
                controls.add(checkbox(SOLAR_CURTAILMENT, "Curtailment opwek",
                        gc.f_isAssetManagementActive(I_CurtailManagement.class)));
                controls.add(slider(SOLAR_CONTRACTED_KW, "Gecontracteerd vermogen", "kW",
                        0, Math.ceil(capacity_kW / 10.0) * 10.0, 10,
                        gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW()));
            }
            case WINDFARM -> {
                J_EAProduction turbine = productionAsset(gc, OL_EnergyAssetType.WINDMILL);
                double capacity_MW = (turbine != null ? turbine.getCapacityElectric_kW() : 0.0) / 1000.0;

                controls.add(slider(WIND_CAPACITY_MW, "Geïnstalleerd vermogen", "MW",
                        0.1, em.avgc_data.p_largestWindTurbine_land_MW, 0.1, capacity_MW));
                controls.add(checkbox(WIND_CURTAILMENT, "Curtailment opwek",
                        gc.f_isAssetManagementActive(I_CurtailManagement.class)));
                controls.add(slider(WIND_CONTRACTED_MW, "Gecontracteerd vermogen", "MW",
                        0, capacity_MW + SLIDER_FP_EPSILON, 0.1,
                        gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW() / 1000.0));
            }
            case BATTERY -> {
                J_EAStorageElectric asset = gc.p_batteryAsset;
                double storage_MWh = asset != null ? asset.getStorageCapacity_kWh() / 1000.0 : 0.0;
                double power_MW = asset != null ? asset.getCapacityElectric_kW() / 1000.0 : 0.0;
                double ratio = em.avgc_data.p_avgRatioBatteryCapacity_v_Power;
                // "Divided by two, cause otherwise, at storage capacity minimum, the charge slider can not
                // slide -> anylogic error." — the source's own reason, kept because the bound is the contract.
                double minPower_MW = MIN_BATTERY_STORAGE_MWH / ratio / 2;

                controls.add(slider(BATTERY_STORAGE_MWH, "Opslagcapaciteit", "MWh",
                        MIN_BATTERY_STORAGE_MWH, MAX_BATTERY_STORAGE_MWH, 0.1, storage_MWh));
                controls.add(slider(BATTERY_POWER_MW, "Laadvermogen", "MW",
                        minPower_MW, storage_MWh / ratio + SLIDER_FP_EPSILON, 0.05, power_MW));
                controls.add(enumControl(BATTERY_ALGORITHM, "Aansturing", BATTERY_ALGORITHM_OPTIONS,
                        batteryAlgorithmIndex(gc)));
            }
        }

        out.put("readouts", readouts);
        out.put("controls", controls);
        return out;
    }

    /**
     * The six settings {@code ActionCode}s, applied as one batch. Returns the ids that actually landed, so an
     * id this page does not serve is visible in the response instead of silently swallowed — the same
     * discipline as {@code POST /company}'s {@code appliedCompanyValues}.
     *
     * <p>Two of these controls move ANOTHER control's range, exactly as in the source: raising a solar park's
     * power per hectare re-contracts it at the new maximum, and a battery's storage capacity drags its charge
     * power along. So the caller re-reads {@link #settings} afterwards rather than trusting what it sent.
     */
    public List<String> apply(EnergyModel em, String gcId, Map<String, Double> values) {
        CustomGcKind kind = kindOf(gcId);
        List<String> applied = new ArrayList<>();
        if (kind == null || values == null || values.isEmpty()) return applied;
        GridConnection gc = find(gcId);

        for (Map.Entry<String, Double> e : values.entrySet()) {
            String id = e.getKey();
            double v = e.getValue();
            boolean ok = switch (id) {
                case SOLAR_CAPACITY_KWPHA -> kind == CustomGcKind.SOLARFARM && setSolarCapacity_kWpha(em, gc, v);
                case SOLAR_CONTRACTED_KW -> kind == CustomGcKind.SOLARFARM && setContractedFeedin_kW(gc, v);
                case SOLAR_CURTAILMENT -> kind == CustomGcKind.SOLARFARM && setCurtailment(em, gc, v != 0);
                case SOLAR_ORIENTATION -> kind == CustomGcKind.SOLARFARM && setPvOrientation(em, gc, (int) v);
                case WIND_CAPACITY_MW -> kind == CustomGcKind.WINDFARM && setWindCapacity_MW(gc, v);
                case WIND_CONTRACTED_MW -> kind == CustomGcKind.WINDFARM && setContractedFeedin_kW(gc, v * 1000.0);
                case WIND_CURTAILMENT -> kind == CustomGcKind.WINDFARM && setCurtailment(em, gc, v != 0);
                case BATTERY_STORAGE_MWH -> kind == CustomGcKind.BATTERY && setBatteryStorage_MWh(em, gc, v);
                case BATTERY_POWER_MW -> kind == CustomGcKind.BATTERY && setBatteryPower_MW(gc, v);
                case BATTERY_ALGORITHM -> kind == CustomGcKind.BATTERY && setBatteryAlgorithm(em, gc, (int) v);
                default -> false;
            };
            if (ok) applied.add(id);
        }
        return applied;
    }

    // ------------------------------------------------------------------ the individual effects

    /**
     * sl_customGCSolarfarmInstalledCapacity_kWpha's ActionCode. The park's area is fixed by the shape the user
     * drew, so this slider is the only thing that can change its power — and the contract follows the power up
     * or down with it, re-set to the next whole 10 kW above the new installed capacity.
     */
    private boolean setSolarCapacity_kWpha(EnergyModel em, GridConnection gc, double capacity_kWpha) {
        J_EAProduction pv = productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv == null) return false;
        double installedCapacity_kW = capacity_kWpha * solarfarmArea_ha(gc);
        double maxContractedCapacity_kW = Math.ceil(installedCapacity_kW / 10.0) * 10.0;
        pv.setCapacityElectric_kW(installedCapacity_kW, gc);
        gc.v_liveConnectionMetaData.setCapacities_kW(0, maxContractedCapacity_kW, maxContractedCapacity_kW);
        return true;
    }

    /** sl_customGCWindfarmInstalledCapacity_MW's ActionCode: capacity and contract move together. */
    private boolean setWindCapacity_MW(GridConnection gc, double capacity_MW) {
        J_EAProduction turbine = productionAsset(gc, OL_EnergyAssetType.WINDMILL);
        if (turbine == null) return false;
        double capacity_kW = capacity_MW * 1000.0;
        turbine.setCapacityElectric_kW(capacity_kW, gc);
        gc.v_liveConnectionMetaData.setCapacities_kW(0, capacity_kW, capacity_kW);
        return true;
    }

    /** The two contracted-capacity ActionCodes: the contract moves, physical capacity stays where it is. */
    private boolean setContractedFeedin_kW(GridConnection gc, double contracted_kW) {
        double physicalCapacity_kW = gc.v_liveConnectionMetaData.getPhysicalCapacity_kW();
        gc.v_liveConnectionMetaData.setCapacities_kW(0, contracted_kW, physicalCapacity_kW);
        return true;
    }

    /** cb_customGCSolarfarmCurtailment / cb_customGCWindfarmCurtailment. */
    private boolean setCurtailment(EnergyModel em, GridConnection gc, boolean on) {
        if (on) {
            gc.f_setExternalAssetManagement(new J_CurtailManagementContractCapacity(gc, em.p_timeParameters));
        } else {
            gc.f_removeExternalAssetManagement(I_CurtailManagement.class);
        }
        return true;
    }

    /**
     * cb_customGCSolarfarmPVOrientation's ActionCode. A production asset's profile is fixed at construction,
     * so the source turns a park south by DESTROYING its panel and building a new one at the same capacity on
     * the other profile. Kept: the alternative is a setter the engine does not have.
     */
    private boolean setPvOrientation(EnergyModel em, GridConnection gc, int index) {
        if (index < 0 || index >= PV_ORIENTATION_OPTIONS.size()) return false;
        J_EAProduction pv = productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv == null) return false;
        // The source's switch reads "Zuid (15 deg)" -> pp_PVProduction35DegSouth_fr and "Oost/West (35 deg)" ->
        // pp_PVProduction15DegEastWest_fr. The degrees in the two LABELS are swapped relative to the two
        // PROFILE names; the pairing itself (south / east-west) is what matters and is reproduced as written.
        boolean south = index == 0;
        double installedCapacity_kW = pv.getCapacityElectric_kW();
        pv.removeEnergyAsset();
        new J_EAProduction(gc, OL_EnergyAssetType.PHOTOVOLTAIC, "Custom PV", OL_EnergyCarriers.ELECTRICITY,
                installedCapacity_kW, em.p_timeParameters,
                south ? em.pp_PVProduction35DegSouth_fr : em.pp_PVProduction15DegEastWest_fr);
        gc.v_liveAssetsMetaData.PVOrientation = south ? OL_PVOrientation.SOUTH : OL_PVOrientation.EASTWEST;
        return true;
    }

    /** sl_customGCGridBatteryInstalledCapacity_MWh: storage moves, and charge power follows it at the ratio. */
    private boolean setBatteryStorage_MWh(EnergyModel em, GridConnection gc, double storage_MWh) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        if (asset == null) return false;
        double power_MW = storage_MWh / em.avgc_data.p_avgRatioBatteryCapacity_v_Power;
        double power_kW = power_MW * 1000.0;
        asset.setStorageCapacity_kWh(storage_MWh * 1000.0, gc);
        asset.setCapacityElectric_kW(power_kW);
        gc.v_liveConnectionMetaData.setCapacities_kW(power_kW, power_kW, power_kW);
        return true;
    }

    /** sl_customGCGridBatteryInstalledCapacity_MW: charge power alone, storage untouched. */
    private boolean setBatteryPower_MW(GridConnection gc, double power_MW) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        if (asset == null) return false;
        double power_kW = power_MW * 1000.0;
        asset.setCapacityElectric_kW(power_kW);
        gc.v_liveConnectionMetaData.setCapacities_kW(power_kW, power_kW, power_kW);
        return true;
    }

    /** cb_customGCGridBatteryAlgorithm's ActionCode: swap the management class behind the battery. */
    private boolean setBatteryAlgorithm(EnergyModel em, GridConnection gc, int index) {
        if (index < 0 || index >= BATTERY_ALGORITHM_OPTIONS.size()) return false;
        I_BatteryManagement algorithm = switch (index) {
            case 1 -> {
                J_BatteryManagementPeakShaving peakShaving =
                        new J_BatteryManagementPeakShaving(gc, em.p_timeParameters);
                peakShaving.setTarget(gc.p_parentNodeElectric);
                yield peakShaving;
            }
            case 2 -> new J_BatteryManagementPrice(gc, em.p_timeParameters);
            default -> new J_BatteryManagementSelfConsumptionGridNode(gc, em.p_timeParameters);
        };
        gc.f_setBatteryManagement(algorithm);
        return true;
    }

    // ------------------------------------------------------------------ helpers

    /**
     * f_createAndLinkGISObjectCustomGC. The one place this port diverges in mechanism rather than behaviour:
     * AnyLogic hands the vertex array to {@code f_createGISObject} and gets a drawable {@code GISRegion} back,
     * while headless lux2 stores geometry as the WKT string {@code p_GISRegion_coords} and serves it to the
     * frontend through {@code /geo}. So the array is written out as WKT here, in the same
     * {@code "POLYGON ((lon,lat,..."} form the loader's own builders write
     * ({@code GridNodeBuilder.f_createGridNodePolygon}), and read back by the same parser.
     *
     * <p>Styling is dropped with the same reasoning: {@code p_defaultFillColor} and friends are AnyLogic
     * client-side drawing state, and the loader's asset builders already leave them null — the frontend colours
     * a shape by its {@code gisType}.
     */
    private GIS_Object createAndLinkGisObject(EnergyModel em, GridConnection gc, String id,
                                              OL_GISObjectType gisType, double[] ring, String annotation) {
        GIS_Object area = em.add_pop_GIS_Objects();
        area.energyModel = em;
        area.p_id = id;
        area.p_GISObjectType = gisType;
        area.p_annotation = annotation;
        // The source takes the FIRST drawn vertex as the object's position (getX() is the latitude in its Point
        // convention); a generated circle or square is centred on the click, so its first vertex serves as well.
        area.p_latitude = ring[0];
        area.p_longitude = ring[1];
        area.setLatLon(area.p_latitude, area.p_longitude);
        area.p_GISRegion_coords = toWkt(ring);

        area.c_containedGridConnections.add(gc);
        gc.c_connectedGISObjects.add(area);
        return area;
    }

    /**
     * Give the connection the coordinates of its own shape.
     *
     * <p>{@code f_initialize} does this itself — but only for a connection that ALREADY has a GIS object, and
     * {@code f_createGridConnectionDuringRuntime} runs before the shape exists, so its {@code lat/lon} are
     * still 0. That is harmless in AnyLogic, where the map draws {@code GISRegion}s directly. Here it is not:
     * {@code /geo} skips every connection sitting at (0, 0), so without this the asset would exist in the
     * model and be invisible on the map that just placed it.
     */
    private static void placeOnMap(GridConnection gc, GIS_Object area) {
        gc.p_latitude = area.p_latitude;
        gc.p_longitude = area.p_longitude;
        gc.setLatLon(gc.p_latitude, gc.p_longitude);
    }

    /** {@code [lat, lon, ...]} -> {@code "POLYGON ((lon,lat,..."}, the form GISBuilder parses back. */
    private static String toWkt(double[] ring) {
        StringBuilder wkt = new StringBuilder("POLYGON ((");
        for (int i = 0; i < ring.length; i += 2) {
            if (i > 0) wkt.append(',');
            wkt.append(ring[i + 1]).append(',').append(ring[i]);
        }
        return wkt.append("))").toString();
    }

    /** The park's own area, measured back off the shape that was stored for it. */
    private static double solarfarmArea_ha(GridConnection gc) {
        if (gc.c_connectedGISObjects.isEmpty()) return 0.0;
        GIS_Object area = gc.c_connectedGISObjects.get(0);
        double[] ring = GISBuilder.f_createGISObjectTokens(area.p_GISRegion_coords, area.p_GISObjectType);
        return GISUtil.polygonArea_m2(ring) / 10000.0;
    }

    private static J_EAProduction productionAsset(GridConnection gc, OL_EnergyAssetType type) {
        for (J_EAProduction ea : gc.c_productionAssets) {
            if (ea.getEAType() == type) return ea;
        }
        return null;
    }

    private static int pvOrientationIndex(EnergyModel em, J_EAProduction pv) {
        if (pv != null && pv.getProfilePointer() == em.pp_PVProduction15DegEastWest_fr) return 1;
        return 0; // the source's own default when the profile matches neither
    }

    private static int batteryAlgorithmIndex(GridConnection gc) {
        I_BatteryManagement current = gc.f_getBatteryManagement();
        if (current instanceof J_BatteryManagementPeakShaving) return 1;
        if (current instanceof J_BatteryManagementPrice) return 2;
        return 0; // "Zelfverbruik" — the source's Default fallback
    }

    private static String annotationOf(GridConnection gc) {
        if (gc.c_connectedGISObjects.isEmpty()) return gc.p_gridConnectionID;
        String annotation = gc.c_connectedGISObjects.get(0).p_annotation;
        return annotation != null ? annotation : gc.p_gridConnectionID;
    }

    private GridConnection find(String gcId) {
        for (GCEnergyProduction gc : solarfarms) if (gc.p_gridConnectionID.equals(gcId)) return gc;
        for (GCEnergyProduction gc : windfarms) if (gc.p_gridConnectionID.equals(gcId)) return gc;
        for (GCGridBattery gc : batteries) if (gc.p_gridConnectionID.equals(gcId)) return gc;
        return null;
    }

    private static boolean contains(List<? extends GridConnection> list, String gcId) {
        for (GridConnection gc : list) if (gcId.equals(gc.p_gridConnectionID)) return true;
        return false;
    }

    private static Map<String, Object> entry(GridConnection gc, CustomGcKind kind) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("id", gc.p_gridConnectionID);
        m.put("kind", kind.toString());
        m.put("name", annotationOf(gc));
        return m;
    }

    /**
     * f_addCustomGCTransformerSelection's hit test, done the other way round. The source walks every grid node
     * asking which polygon contains the click; the frontend map has already answered that with the node it
     * drew, so the id travels instead of the coordinate — and a click on nothing is simply never sent.
     */
    private static GridNode requireGridNode(EnergyModel em, String gridNodeId) {
        for (GridNode gn : em.pop_gridNodes) {
            if (gn.p_gridNodeID != null && gn.p_gridNodeID.equals(gridNodeId)) return gn;
        }
        throw new IllegalArgumentException("unknown gridNode: " + gridNodeId);
    }

    /**
     * The two things a drawn shape has to be before it can become a park: enough corners, and not tied in a
     * knot. Both are the source's own guards — {@code f_addCustomGCLocationSelection} counts the corners and
     * the 'Voltooien' button runs {@code GISUtil.arePolygonEdgesSelfIntersecting} — and the frontend applies
     * them at the moment the user can still fix the shape. They are repeated here because the endpoint is
     * reachable without that frontend, and a self-intersecting ring measures an area no map would draw.
     */
    private static void requireRing(double[] ring) {
        if (ring == null || ring.length < MIN_POLYGON_VERTICES * 2 || ring.length % 2 != 0) {
            throw new IllegalArgumentException(
                    "a custom solar park needs at least " + MIN_POLYGON_VERTICES + " corners");
        }
        List<GISUtil.GISPoint> vertices = new ArrayList<>(ring.length / 2);
        for (int i = 0; i < ring.length; i += 2) {
            vertices.add(new GISUtil.GISPoint(ring[i], ring[i + 1], 0));
        }
        if (GISUtil.arePolygonEdgesSelfIntersecting(vertices)) {
            throw new IllegalArgumentException("the drawn lines may not cross each other");
        }
    }

    // ---- control rows, in the wire shape SliderDef.toMap uses ------------------------------------------

    private static Map<String, Object> slider(String id, String label, String unit,
                                              double min, double max, double step, double value) {
        LinkedHashMap<String, Object> m = row(id, label, "SLIDER");
        m.put("unit", unit);
        m.put("min", min);
        m.put("max", max);
        m.put("step", step);
        m.put("value", Double.isFinite(value) ? value : min);
        return m;
    }

    private static Map<String, Object> checkbox(String id, String label, boolean value) {
        LinkedHashMap<String, Object> m = row(id, label, "CHECKBOX");
        m.put("unit", "");
        m.put("min", 0);
        m.put("max", 1);
        m.put("step", 1);
        m.put("value", value ? 1 : 0);
        return m;
    }

    private static Map<String, Object> enumControl(String id, String label, List<String> options, int index) {
        LinkedHashMap<String, Object> m = row(id, label, "ENUM");
        m.put("unit", "");
        m.put("min", 0);
        m.put("max", options.size() - 1);
        m.put("step", 1);
        m.put("options", options);
        m.put("value", index);
        return m;
    }

    private static LinkedHashMap<String, Object> row(String id, String label, String kind) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("label", label);
        m.put("kind", kind);
        return m;
    }
}
