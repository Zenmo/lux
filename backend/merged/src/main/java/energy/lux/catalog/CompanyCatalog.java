package energy.lux.catalog;

import energy.lux.model.EnergyModel;
import energy.lux.model.GCUtility;
import energy.lux.model.GridConnection;
import energy.lux.model.I_CurtailManagement;
import energy.lux.model.OL_ChargingAttitude;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * G4-4 — the control CATALOGUE of the remake's per-company screen ({@code UI_company}), served as DATA.
 *
 * <p><b>The paradigm.</b> Every other screen addresses the whole area; this one addresses ONE grid connection —
 * "select a connection, then these controls and these results are that connection's" (issue #14, Ate's bullet
 * "sliders specifically for a single (company) GC"). The catalogue is therefore built PER GC and re-read after
 * every mutation, exactly like {@link SliderCatalog#toMap} is per model.
 *
 * <p><b>Registry-driven, and honest about what is not there.</b> The remake's {@code UI_company} presentation
 * carries <b>43 controls</b>: 40 {@code <Control>} elements (the count G2 verified: REMAKE_SPEC §4.1) plus 3
 * hand-drawn composite controls with their own {@code OnClickCode} ({@code gr_simulateYearToCalculateKPIs},
 * {@code gr_GCisPausedScreenText}, {@code button_errorOK}). ALL 43 are emitted here. A control the engine can
 * serve today carries {@code served: true} and its live value; one it cannot carries {@code served: false} plus
 * a {@code reason} the frontend renders next to the disabled control. Nothing is silently missing, and no screen
 * hardcodes this list — flipping a row's {@code served} flag is the whole change when a gap closes.
 *
 * <p><b>Slider ranges.</b> The source computes them in {@code f_setGCCapacitySliderPresets} /
 * {@code f_setPVSliderPresets} / {@code f_setBatSliderPresets} from {@code p_scenarioSettings_Current}, the
 * per-company scenario-settings object the loader fills at load. That class is NOT ported to lux2 (there is no
 * {@code J_CompanyScenarioSettings} in {@code energy.lux.*}), so the "current" values come from a
 * {@link Baseline} snapshot the server takes the first time a connection's catalogue is requested — which is
 * before any company mutation can have happened, so it holds the loaded values. DECLARED, not hidden: if a
 * scenario reload swaps the model, the server drops its baselines with it.
 *
 * <p><b>Provisional (Track K standing constraint).</b> Additive; moves to the middle layer when Erik's API
 * design (issue #2) lands.
 */
public final class CompanyCatalog {

    private CompanyCatalog() {}

    /** Every control of the screen, live or not — the denominator of the coverage statement. */
    public static final int TOTAL_CONTROLS = 43;

    // ------------------------------------------------------------------ blocked-honest reasons (verbatim-sourced)

    private static final String WHY_DEV_NAV =
            "AnyLogic-only: springt naar het agent-venster van de aansluiting/het pand/de eigenaar in de "
                    + "AnyLogic-ontwikkelomgeving. Heeft in een webinterface geen equivalent.";
    private static final String WHY_SCENARIO_RB =
            "Per-bedrijf scenario's (Huidig / Toekomstplannen) komen uit p_scenarioSettings_Current/_Future — "
                    + "die klasse is niet geport. Het gebiedsbrede scenario staat wel live in het linkerpaneel.";
    private static final String WHY_HEATING_RB =
            "De bron heeft hiervoor een EIGEN per-aansluiting functie (f_setHeatingType) die vijf warmte-"
                    + "assets bouwt; die is niet geport. De collectieve f_setHeatingSystems bestaat wel, maar dat "
                    + "is andere code — die hier stilzwijgend gebruiken zou gedrag veranderen.";
    private static final String WHY_VEHICLE_SLIDER =
            "Staande do-not-expose-beslissing: de vervangings-while-loops van f_set*VehicleSliders kunnen "
                    + "oneindig doorlopen. De remake verandert daar niets aan (REMAKE_SPEC - tabMobility, §DE 7 "
                    + "GEBLOKKEERDE). Wordt getoond, niet bedraad, tot dat is opgelost.";
    private static final String WHY_TRIP_CONFIG =
            "De rijtijden-configurator schrijft per voertuig een 7x24-uurspatroon "
                    + "(f_confirmVehicleTripsConfiguration); dat pad is niet geport en heeft geen endpoint.";
    private static final String WHY_PAUSED_SCREEN =
            "Aansluiting activeren/pauzeren vanuit dit scherm: f_setActive bestaat wel in de engine, maar er is "
                    + "geen per-aansluiting activatie-endpoint. Ingepland.";

    // ------------------------------------------------------------------ baseline

    /**
     * The loaded values a company slider's range is measured against — the headless stand-in for
     * {@code p_scenarioSettings_Current} (see the class comment). Taken once per connection per model.
     */
    public record Baseline(double pv_kW, double battery_kWh, double delivery_kW, double feedin_kW,
                           double physical_kW) {}

    /** Snapshot the current live values of one connection as its baseline. */
    public static Baseline snapshot(GridConnection gc) {
        return new Baseline(
                CompanyEffects.installedPV_kW(gc),
                CompanyEffects.installedBattery_kWh(gc),
                gc.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(),
                gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(),
                gc.v_liveConnectionMetaData.getPhysicalCapacity_kW());
    }

    // ------------------------------------------------------------------ the document

    /**
     * The {@code GET /company} document for one connection: identity, the owner's other connections
     * ({@code cb_selectGC}), all 43 controls grouped as the screen groups them, and the coverage counters.
     */
    public static Map<String, Object> toMap(EnergyModel em, GridConnection gc, Baseline base) {
        LinkedHashMap<String, Object> root = new LinkedHashMap<>();
        root.put("id", gc.p_gridConnectionID);
        root.put("type", gc.getClass().getSimpleName());
        root.put("active", gc.v_isActive);
        root.put("address", gc.p_address != null ? gc.p_address.getAddress() : null);
        // t_companyName's TextCode is p_companyName, and f_setCompanyUI fills it with GC.p_ownerID (UI_company
        // Functions.java:1338) — so the screen's "company name" IS the owner id, verbatim.
        root.put("owner", gc.p_ownerID);
        root.put("physicalCapacity_kW", base.physical_kW());
        root.put("contractedDelivery_kW", gc.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW());
        root.put("contractedFeedin_kW", gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW());
        root.put("ownedConnections", ownedConnections(gc));

        List<Object> groups = new ArrayList<>();
        groups.add(group("identity", "Geselecteerde Aansluiting", identityControls(gc)));
        groups.add(group("scenario", "Scenario", scenarioControls()));
        groups.add(group("grid", "Aansluiting", gridControls(gc, base)));
        groups.add(group("electricity", "Elektriciteit", electricityControls(em, gc, base)));
        groups.add(group("heat", "Warmte", heatControls(gc)));
        groups.add(group("mobility", "Transport", mobilityControls(gc)));
        groups.add(group("tripconfig", "Rijtijden configureren", tripConfigControls()));
        groups.add(group("run", "Doorrekenen", runControls(gc)));
        root.put("groups", groups);

        int live = 0, total = 0;
        for (Object g : groups) {
            @SuppressWarnings("unchecked")
            List<Object> cs = (List<Object>) ((Map<String, Object>) g).get("controls");
            for (Object c : cs) {
                total++;
                @SuppressWarnings("unchecked")
                Map<String, Object> cm = (Map<String, Object>) c;
                if (Boolean.TRUE.equals(cm.get("served"))) live++;
            }
        }
        LinkedHashMap<String, Object> coverage = new LinkedHashMap<>();
        coverage.put("total", TOTAL_CONTROLS);
        coverage.put("emitted", total);   // must equal total; a mismatch is a bug, and it is visible
        coverage.put("live", live);
        coverage.put("blocked", total - live);
        root.put("coverage", coverage);
        return root;
    }

    /**
     * {@code f_setComboBoxOwnedGC} (UI_company, ALCODESTART::1713961813474) — the owner's other UTILITY
     * connections in the source's own order and display form ({@code "Aansluiting i: <adres>"}). Empty when the
     * connection has no owner (production/battery slider GCs), which is what disables the combo.
     */
    private static List<Object> ownedConnections(GridConnection gc) {
        List<Object> out = new ArrayList<>();
        if (gc.p_owner == null) return out;
        int i = 1;
        for (GridConnection owned : gc.p_owner.f_getOwnedGridConnections()) {
            if (owned instanceof GCUtility) {
                LinkedHashMap<String, Object> m = new LinkedHashMap<>();
                m.put("id", owned.p_gridConnectionID);
                m.put("label", "Aansluiting " + i + ": "
                        + (owned.p_address != null ? owned.p_address.getAddress() : owned.p_gridConnectionID));
                m.put("selected", owned == gc);
                out.add(m);
                i++;
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ the 43 rows

    private static List<Object> identityControls(GridConnection gc) {
        List<Object> out = new ArrayList<>();
        out.add(combo("cb_selectGC", "Geselecteerde Aansluiting:", true, null,
                "f_selectDifferentOwnedGC(index)"));
        out.add(button("button_returnToMainUI", "Terug naar hoofdscherm", true, null,
                "zero_Interface.va_Interface.navigateTo()"));
        out.add(button("button1", "Go to GC in engine", false, WHY_DEV_NAV, "p_gridConnection.va_gridConnection.navigateTo()"));
        out.add(button("button2", "Go to Building in engine", false, WHY_DEV_NAV, "GIS_Building.va_building.navigateTo()"));
        out.add(button("button3", "Go to Owner in engine", false, WHY_DEV_NAV, "p_owner.va_ConnectionOwner.navigateTo()"));
        return out;
    }

    private static List<Object> scenarioControls() {
        List<Object> out = new ArrayList<>();
        out.add(radio("rb_scenariosPrivateUI", "Selecteer een scenario",
                List.of("Huidige situatie", "Toekomstplannen", "Custom"), 2, false, WHY_SCENARIO_RB,
                "f_setScenario(rb_scenariosPrivateUI.getValue())"));
        return out;
    }

    private static List<Object> gridControls(GridConnection gc, Baseline base) {
        List<Object> out = new ArrayList<>();
        // f_setGCCapacitySliderPresets: min 0, max = the connection's PHYSICAL capacity, step 1 (kW).
        out.add(slider("sl_GCCapacityCompany", "Contr. capaciteit (af.)", "kW",
                0, base.physical_kW(), 1, gc.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(),
                true, null, "f_setGCCapacity(GC, v, \"DELIVERY\")"));
        out.add(slider("sl_GCCapacityCompany_Feedin", "Contr. capaciteit (te.)", "kW",
                0, base.physical_kW(), 1, gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(),
                true, null, "f_setGCCapacity(GC, v, \"FEEDIN\")"));
        out.add(checkbox("cb_curtailmentCompany", "Curtailment opwek",
                gc.f_isAssetManagementActive(I_CurtailManagement.class), true, null,
                "f_setExternalAssetManagement(new J_CurtailManagementContractCapacity(...))"));
        return out;
    }

    private static List<Object> electricityControls(EnergyModel em, GridConnection gc, Baseline base) {
        List<Object> out = new ArrayList<>();
        // f_setPVSliderPresets: min = baseline PV, max = roof potential, with the source's own flat-roof guard.
        double pvMin = Math.round(base.pv_kW());
        double pvMax = Math.round(CompanyEffects.roofPVPotential_kW(em, gc));
        if (pvMax <= pvMin) pvMax = pvMin + 1000;
        out.add(slider("sl_rooftopPVCompany", "PV vermogen", "kW", pvMin, pvMax, 1,
                CompanyEffects.installedPV_kW(gc), true, null, "f_setPVSystem(GC, v)"));
        // f_setBatSliderPresets: min = baseline battery, max = max(2*min, 1000 + 1000*ceil(currentPV/1000)).
        double batMin = Math.round(base.battery_kWh());
        double batMax = Math.max(batMin * 2, 1000 + 1000 * Math.ceil(base.pv_kW() / 1000.0));
        out.add(slider("sl_batteryCompany", "Batterij capaciteit", "kWh", batMin, batMax, 1,
                CompanyEffects.installedBattery_kWh(gc), true, null, "f_setBattery(GC, v)"));
        // f_setDemandReductionSliderPresets: the three savings sliders share p_min/maxSavingsSliders_default.
        out.add(slider("sl_electricityDemandCompanyReduction", "Besparing elektriciteit", "%",
                SAVINGS_MIN, SAVINGS_MAX, 1, CompanyEffects.electricitySavingsPct(gc), true, null,
                "SliderEffects.setDemandReduction(em, v, [GC])"));
        return out;
    }

    private static List<Object> heatControls(GridConnection gc) {
        List<Object> out = new ArrayList<>();
        out.add(radio("rb_heatingTypePrivateUI", "Warmte",
                List.of("HR ketel aardgas", "Hybride warmtepomp", "Elek. warmtepomp", "Warmtenet", "Custom"),
                heatingRadioIndex(gc), false, WHY_HEATING_RB, "f_setHeatingType(GC, type)"));
        out.add(slider("sl_heatDemandCompanyReduction", "Besparing warmte", "%",
                SAVINGS_MIN, SAVINGS_MAX, 1, CompanyEffects.heatSavingsPct(gc), true, null,
                "SliderEffects.setHeatDemandReduction(em, v, [GC])"));
        return out;
    }

    private static List<Object> mobilityControls(GridConnection gc) {
        List<Object> out = new ArrayList<>();
        out.add(slider("sl_mobilityDemandCompanyReduction", "Besparing transport", "%",
                SAVINGS_MIN, SAVINGS_MAX, 1, CompanyEffects.transportSavingsPct(gc), true, null,
                "SliderEffects.setMobilityDemandReduction(em, v, [GC])"));
        out.add(checkbox("cb_smartChargingCompany", "Slim laden", smartChargingOn(gc), true, null,
                "f_addChargingManagement(MAX_POWER | SIMPLE)"));
        // The 9 per-company vehicle sliders (3 fuels x car/van/truck) — rendered, deliberately not wired.
        String[][] veh = {
            {"sl_electricCarsCompany", "Auto's — Elektrisch"},
            {"sl_hydrogenCarsCompany", "Auto's — Waterstof"},
            {"sl_petroleumFuelCarsCompany", "Auto's — Fossiele brandstof"},
            {"sl_electricVansCompany", "Busjes — Elektrisch"},
            {"sl_hydrogenVansCompany", "Busjes — Waterstof"},
            {"sl_petroleumFuelVansCompany", "Busjes — Fossiele brandstof"},
            {"sl_electricTrucksCompany", "Trucks — Elektrisch"},
            {"sl_hydrogenTrucksCompany", "Trucks — Waterstof"},
            {"sl_petroleumFuelTrucksCompany", "Trucks — Fossiele brandstof"},
        };
        for (String[] v : veh) {
            out.add(slider(v[0], v[1], "", 0, 500, 1, Double.NaN, false, WHY_VEHICLE_SLIDER,
                    "f_set*VehicleSliders(GC, type, n)"));
        }
        out.add(button("button_openVehicleTripsConfigurationMenu_car", "Configureer rijtijden (auto's)",
                false, WHY_TRIP_CONFIG, "f_openVehicleTripsConfigurationMenu(CAR)"));
        out.add(button("button_openVehicleTripsConfigurationMenu_van", "Configureer rijtijden (busjes)",
                false, WHY_TRIP_CONFIG, "f_openVehicleTripsConfigurationMenu(VAN)"));
        out.add(button("button_openVehicleTripsConfigurationMenu_truck", "Configureer rijtijden (trucks)",
                false, WHY_TRIP_CONFIG, "f_openVehicleTripsConfigurationMenu(TRUCK)"));
        return out;
    }

    private static List<Object> tripConfigControls() {
        List<Object> out = new ArrayList<>();
        out.add(checkbox("cb_configureVehicleTrips_dailyDistinction", "Verschil per dag", false, false,
                WHY_TRIP_CONFIG, "f_activateDailyDifferenceButtons(b)"));
        String[][] days = {
            {"cb_configureVehicleTripsMonday", "Maandag"},
            {"cb_configureVehicleTripsTuesday", "Dinsdag"},
            {"cb_configureVehicleTripsWednesday", "Woensdag"},
            {"cb_configureVehicleTripsThursday", "Donderdag"},
            {"cb_configureVehicleTripsFriday", "Vrijdag"},
            {"cb_configureVehicleTripsSaturday", "Zaterdag"},
            {"cb_configureVehicleTripsSunday", "Zondag"},
        };
        for (String[] d : days) {
            out.add(checkbox(d[0], d[1], true, false, WHY_TRIP_CONFIG, "f_enableSingleDay(b, day)"));
        }
        out.add(button("button_confirm_configureVehicleTrips", "Voltooi voertuig rijtijden configuratie",
                false, WHY_TRIP_CONFIG, "f_confirmVehicleTripsConfiguration(type)"));
        out.add(button("button_cancel_configureVehicleTrips", "Annuleren", false, WHY_TRIP_CONFIG,
                "f_closeVehicleTripsConfigurationMenu()"));
        out.add(button("button_configureVehicleTrips_reset", "reset values", false, WHY_TRIP_CONFIG,
                "map_storedCustomTripButtonConfiguration.remove(...)"));
        out.add(editbox("eb_configureVehicleTrips_weeklyDistance_km", "Weekafstand", "km", false, WHY_TRIP_CONFIG,
                "eb_configureVehicleTrips_weeklyDistance_km.getDoubleValue()"));
        return out;
    }

    private static List<Object> runControls(GridConnection gc) {
        List<Object> out = new ArrayList<>();
        out.add(composite("gr_simulateYearToCalculateKPIs", "Simuleer jaar voor KPI's", true, null,
                "f_rapidRunFromCompanyUI()"));
        out.add(composite("button_errorOK", "OK", true, null, "gr_errorScreen.setVisible(false)"));
        out.add(composite("gr_GCisPausedScreenText", "Aansluiting activeren", false, WHY_PAUSED_SCREEN,
                "f_setActive(true, ...)"));
        return out;
    }

    /** {@code p_min/maxSavingsSliders_default} — the shared range of the three company savings sliders. */
    private static final double SAVINGS_MIN = -50;
    private static final double SAVINGS_MAX = 50;

    /**
     * {@code f_setSelectedGCSliders} heating-radio reader (ALCODESTART::1725439625846), verbatim mapping:
     * GAS_BURNER 0, HYBRID_HEATPUMP 1, ELECTRIC_HEATPUMP 2, DISTRICTHEAT/LT_DISTRICTHEAT 3, else 4 (Custom).
     */
    private static int heatingRadioIndex(GridConnection gc) {
        return switch (gc.f_getCurrentHeatingType()) {
            case GAS_BURNER -> 0;
            case HYBRID_HEATPUMP -> 1;
            case ELECTRIC_HEATPUMP -> 2;
            case DISTRICTHEAT, LT_DISTRICTHEAT -> 3;
            default -> 4;
        };
    }

    /**
     * {@code f_setSelectedGCSliders} smart-charging reader (REMAKE_SPEC §4.3): the checkbox is on when the
     * connection's charging management is the max-available-power one.
     */
    private static boolean smartChargingOn(GridConnection gc) {
        if (!gc.f_isAssetManagementActive(energy.lux.model.I_ChargingManagement.class)) return false;
        return gc.f_getExternalAssetManagement(energy.lux.model.I_ChargingManagement.class)
                instanceof energy.lux.model.J_ChargingManagementMaxAvailablePower;
    }

    // ------------------------------------------------------------------ apply

    /**
     * Apply a batch of company-control values to ONE connection. Unknown ids and ids whose control is
     * blocked-honest are IGNORED (the frontend never sends them; a hand-crafted request cannot reach unported
     * physics through this door). Does NOT recompute — the server batches one {@code f_runRapidSimulation},
     * exactly like {@link SliderCatalog#applyValues}.
     *
     * @return the ids that were actually applied, in application order (echoed to the caller so the UI can tell
     *         an ignored id from an applied one instead of guessing)
     */
    public static List<String> applyValues(EnergyModel em, GridConnection gc, Map<String, Double> values) {
        rejectImpossibleCapacities(gc, values);
        List<String> applied = new ArrayList<>();
        List<GridConnection> one = List.of(gc);
        // Fixed order = the screen's group order, so a multi-control batch is reproducible.
        for (String id : List.of("sl_GCCapacityCompany", "sl_GCCapacityCompany_Feedin", "cb_curtailmentCompany",
                "sl_rooftopPVCompany", "sl_batteryCompany", "sl_electricityDemandCompanyReduction",
                "sl_heatDemandCompanyReduction", "sl_mobilityDemandCompanyReduction", "cb_smartChargingCompany")) {
            Double v = values.get(id);
            if (v == null) continue;
            switch (id) {
                case "sl_GCCapacityCompany" -> CompanyEffects.setGCCapacity(gc, v, CompanyEffects.DELIVERY);
                case "sl_GCCapacityCompany_Feedin" -> CompanyEffects.setGCCapacity(gc, v, CompanyEffects.FEEDIN);
                case "cb_curtailmentCompany" -> SliderEffects.setCurtailment(em, v != 0, one);
                case "sl_rooftopPVCompany" -> CompanyEffects.setPVSystem(em, gc, v);
                case "sl_batteryCompany" -> CompanyEffects.setBattery(em, gc, v);
                case "sl_electricityDemandCompanyReduction" -> SliderEffects.setDemandReduction(em, v, one);
                case "sl_heatDemandCompanyReduction" -> SliderEffects.setHeatDemandReduction(em, v, one);
                case "sl_mobilityDemandCompanyReduction" -> SliderEffects.setMobilityDemandReduction(em, v, one);
                case "cb_smartChargingCompany" -> SliderEffects.setChargingAttitude(em, one,
                        v != 0 ? OL_ChargingAttitude.MAX_POWER : OL_ChargingAttitude.SIMPLE);
                default -> throw new IllegalStateException("unreachable: " + id);
            }
            em.f_updateActiveAssetsMetaData(); // faithful: f_resetSettings refreshes activeAssetFlows per effect
            applied.add(id);
        }
        return applied;
    }

    /**
     * Refuse a whole batch BEFORE touching the model when it asks for a contracted capacity above the physical
     * one.
     *
     * <p><b>Why this guard is here and not left to the engine.</b> {@code J_ConnectionMetaData.setCapacities_kW}
     * writes its three fields FIRST and throws its "can never be higher than physical" check AFTERWARDS (line
     * 63), so a rejected write leaves the connection carrying the impossible capacity and skips the parent-coop
     * propagation. That is a real wart in engine code we port verbatim and do not fix. This layer therefore
     * never hands the setter a value it will reject: the same bound the source's own slider enforces
     * ({@code f_setGCCapacitySliderPresets}: max = the physical capacity), applied before any mutation so a
     * multi-control batch is all-or-nothing.
     */
    private static void rejectImpossibleCapacities(GridConnection gc, Map<String, Double> values) {
        double physical = gc.v_liveConnectionMetaData.getPhysicalCapacity_kW();
        for (String id : List.of("sl_GCCapacityCompany", "sl_GCCapacityCompany_Feedin")) {
            Double v = values.get(id);
            if (v == null) continue;
            if (v < 0 || v > physical) {
                throw new IllegalArgumentException(id + " = " + v + " kW is outside [0, " + physical
                        + "] — a contracted capacity can never exceed the physical capacity of the connection");
            }
        }
    }

    // ------------------------------------------------------------------ row builders

    private static Map<String, Object> group(String id, String label, List<Object> controls) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("label", label);
        m.put("controls", controls);
        return m;
    }

    private static Map<String, Object> base(String id, String kind, String label, boolean served, String reason,
                                            String source) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("kind", kind);
        m.put("label", label);
        m.put("served", served);
        if (!served) m.put("reason", reason);
        m.put("source", source); // the source function/ActionCode this row stands for — auditable by name
        return m;
    }

    private static Map<String, Object> slider(String id, String label, String unit, double min, double max,
                                              double step, double value, boolean served, String reason,
                                              String source) {
        Map<String, Object> m = base(id, "slider", label, served, reason, source);
        m.put("unit", unit);
        m.put("min", min);
        m.put("max", max);
        m.put("step", step);
        m.put("value", Double.isNaN(value) ? null : value);
        return m;
    }

    private static Map<String, Object> checkbox(String id, String label, boolean value, boolean served,
                                                String reason, String source) {
        Map<String, Object> m = base(id, "checkbox", label, served, reason, source);
        m.put("value", value ? 1 : 0);
        return m;
    }

    private static Map<String, Object> radio(String id, String label, List<String> options, int value,
                                             boolean served, String reason, String source) {
        Map<String, Object> m = base(id, "radio", label, served, reason, source);
        m.put("options", options);
        m.put("value", value);
        return m;
    }

    private static Map<String, Object> combo(String id, String label, boolean served, String reason, String source) {
        return base(id, "combo", label, served, reason, source);
    }

    private static Map<String, Object> button(String id, String label, boolean served, String reason, String source) {
        return base(id, "button", label, served, reason, source);
    }

    private static Map<String, Object> composite(String id, String label, boolean served, String reason,
                                                 String source) {
        return base(id, "composite", label, served, reason, source);
    }

    private static Map<String, Object> editbox(String id, String label, String unit, boolean served, String reason,
                                               String source) {
        Map<String, Object> m = base(id, "editbox", label, served, reason, source);
        m.put("unit", unit);
        return m;
    }
}
