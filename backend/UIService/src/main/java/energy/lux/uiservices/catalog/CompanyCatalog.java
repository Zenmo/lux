package energy.lux.uiservices.catalog;
import energy.lux.engine.*;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.*;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.*;
import energy.lux.engine.optionlists.*;
import energy.lux.uiservices.inputs.engineinterfaces.electricity.CurtailmentCheckbox;
import energy.lux.uiservices.inputs.engineinterfaces.electricity.ElectricityReductionIncreaseSlider;
import energy.lux.uiservices.inputs.engineinterfaces.heat.HeatReductionIncreaseSlider;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.MobilityReductionIncreaseSlider;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.SmartChargingInput;
import energy.lux.uiservices.scenarios.*;
import energy.lux.uiservices.scenarios.VehicleScenario;
import java.util.*;

/**
 * G4-4 — the control CATALOGUE of the remake's per-company screen ({@code UI_company}), served as DATA.
 *
 * <p><b>The paradigm.</b> Every other screen addresses the whole area; this one addresses ONE grid connection —
 * "select a connection, then these controls and these results are that connection's" (issue #14, Ate's bullet
 * "sliders specifically for a single (company) GC"). The catalogue is therefore built PER GC and re-read after
 * every mutation, exactly like {@code InputCatalog.toMap} is per model.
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
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class CompanyCatalog {

    private CompanyCatalog() {}

    /** Every control of the screen, live or not — the denominator of the coverage statement. */
    public static final int TOTAL_CONTROLS = 43;

    // ------------------------------------------------------------------ blocked-honest reasons (verbatim-sourced)

    private static final String WHY_DEV_NAV =
            "AnyLogic-only: springt naar het agent-venster van de aansluiting/het pand/de eigenaar in de "
                    + "AnyLogic-ontwikkelomgeving. Heeft in een webinterface geen equivalent.";
    /**
     * The ONE heating option that is genuinely undefined. The radio's fifth entry is "Custom", and
     * {@code OL_GridConnectionHeatingType} has a {@code CUSTOM} member that {@code f_setHeatingType}'s switch has
     * NO case for — picking it would build no heating asset at all and silently strip the connection's heating.
     * So options 1-4 are live and this one alone is refused, with the reason on screen.
     */
    private static final String WHY_HEATING_CUSTOM =
            "\"Custom\" is in de bron geen warmtetype dat gebouwd kan worden: f_setHeatingType heeft er geen "
                    + "case voor, dus kiezen zou de warmte-installatie verwijderen zonder er een terug te zetten. "
                    + "De vier echte types (HR-ketel, hybride WP, elektrische WP, warmtenet) werken wel.";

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
        return toMap(em, gc, base, null);
    }

    /**
     * As {@link #toMap(EnergyModel, GridConnection, Baseline)}, with the session's current scenario name so the
     * per-company scenario radio (G5-B3) shows which of the three positions the model is actually in instead of
     * always claiming "Custom".
     */
    public static Map<String, Object> toMap(EnergyModel em, GridConnection gc, Baseline base, String areaScenario) {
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
        groups.add(group("scenario", "Scenario", scenarioControls(em, gc, areaScenario)));
        groups.add(group("grid", "Aansluiting", gridControls(gc, base)));
        groups.add(group("electricity", "Elektriciteit", electricityControls(em, gc, base)));
        groups.add(group("heat", "Warmte", heatControls(gc)));
        groups.add(group("mobility", "Transport", mobilityControls(em, gc)));
        groups.add(group("tripconfig", "Rijtijden configureren", tripConfigControls(em, gc)));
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

    /**
     * G5-B3 — the per-company scenario radio, LIVE. The old reason ("p_scenarioSettings_Current/_Future is not
     * ported") was measured stale: the two per-company scenario records ({@code J_scenario_Current} /
     * {@code J_scenario_Future}) live on the model in {@code em.c_scenarioMap_Current/_Future}, keyed by
     * {@code p_uid}, and the driver that reads the future one —
     * {@code CompanyScenarioEffects.applyFutureToCompany} — is a verbatim port of
     * {@code f_setScenarioFuture}.
     *
     * <p>Index 0 ("Huidige situatie") no longer applies anything HERE. The current situation is a whole-model
     * snapshot ({@code ScenarioCurrent} extends {@code SerializedScenario}) and a snapshot cannot be restored for
     * a single connection, so it is the AREA scenario that carries it.
     *
     * <p>Index 2 ("Custom") is what the source's radio shows after any manual edit; selecting it applies nothing,
     * which is also what the source does (its ActionCode has no Custom branch). A connection the loader gave no
     * scenario record ({@code scenarioTracked: false}) can only be Custom — the driver early-returns for it — and
     * that is stated on the row instead of pretending the choice does something.
     */
    private static List<Object> scenarioControls(EnergyModel em, GridConnection gc, String areaScenario) {
        List<Object> out = new ArrayList<>();
        boolean tracked = em.c_scenarioMap_Current.containsKey(gc.p_uid) || em.c_scenarioMap_Future.containsKey(gc.p_uid);
        Map<String, Object> m = radio("rb_scenariosPrivateUI", "Selecteer een scenario",
                List.of("Huidige situatie", "Toekomstplannen", "Custom"), scenarioRadioIndex(areaScenario),
                true, null, "f_setScenario(rb_scenariosPrivateUI.getValue())");
        m.put("scenarioTracked", tracked);
        if (!tracked) {
            m.put("disabledOptions", List.of(0, 1));
            m.put("optionReason", "Deze aansluiting heeft geen eigen scenario-record in het projectbestand "
                    + "(alleen bedrijven met enquete-/toekomstgegevens hebben er een), dus Huidig en "
                    + "Toekomstplannen zijn voor deze aansluiting niet gedefinieerd.");
        }
        out.add(m);
        return out;
    }

    /**
     * The radio index the source's own {@code f_setScenario} leaves behind: 0 for the current situation, 1 for
     * the future plans, 2 (Custom) for anything else — including every named area scenario that is not one of
     * those two, because for a single company those differ from "Huidig" only through manual state.
     */
    private static int scenarioRadioIndex(String areaScenario) {
        if ("Huidige situatie".equals(areaScenario)) return 0;
        if ("Toekomstplannen".equals(areaScenario)) return 1;
        return 2;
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
                "ElectricityReductionIncreaseSlider.setDemandReduction(em, v, [GC])"));
        return out;
    }

    /**
     * G5-B3 — the heating radio, LIVE for its four real options. The old reason ("f_setHeatingType is not
     * ported") was measured stale: {@link CompanyEffects#setHeatingType} is the verbatim
     * per-connection port (UI_company Functions.java:234-400) that removes the old heating assets and builds the
     * new ones, and it is the function the source's own radio action calls. Only the fifth option is refused —
     * see {@link #WHY_HEATING_CUSTOM}.
     */
    private static List<Object> heatControls(GridConnection gc) {
        List<Object> out = new ArrayList<>();
        Map<String, Object> heat = radio("rb_heatingTypePrivateUI", "Warmte",
                List.of("HR ketel aardgas", "Hybride warmtepomp", "Elek. warmtepomp", "Warmtenet", "Custom"),
                heatingRadioIndex(gc), true, null, "f_setHeatingType(GC, type)");
        heat.put("disabledOptions", List.of(4));
        heat.put("optionReason", WHY_HEATING_CUSTOM);
        out.add(heat);
        out.add(slider("sl_heatDemandCompanyReduction", "Besparing warmte", "%",
                SAVINGS_MIN, SAVINGS_MAX, 1, CompanyEffects.heatSavingsPct(gc), true, null,
                "HeatReductionIncreaseSlider.setHeatDemandReduction_pct(em, v, [GC])"));
        return out;
    }

    private static List<Object> mobilityControls(EnergyModel em, GridConnection gc) {
        List<Object> out = new ArrayList<>();
        out.add(slider("sl_mobilityDemandCompanyReduction", "Besparing transport", "%",
                SAVINGS_MIN, SAVINGS_MAX, 1, CompanyEffects.transportSavingsPct(gc), true, null,
                "MobilityReductionIncreaseSlider.setMobilityDemandReduction_pct(em, v, [GC])"));
        out.add(checkbox("cb_smartChargingCompany", "Slim laden", smartChargingOn(gc), true, null,
                "f_addChargingManagement(MAX_POWER | SIMPLE)"));
        // G5-B4 — the 9 per-company vehicle sliders (3 fuels x car/van/truck), LIVE. Values and ranges come from
        // VehicleScenario.companySliders, i.e. from the source's own preset formulas and the connection's actual
        // fleet. The hardcoded 0..500 range this row used to ship — an invented number, unbadged — is gone.
        for (VehicleScenario.VehicleSlider v : VehicleScenario.companySliders(em, gc)) {
            Map<String, Object> m = slider(v.id(), VEHICLE_LABELS.get(v.id()), "voertuigen",
                    v.min(), v.max(), 1, v.value(), true, null,
                    "f_set" + fuelName(v) + "VehicleSliders(GC, " + v.type() + ", n)");
            // Stated on the row: whether the bounds are the project file's scenario record or the live fleet.
            m.put("boundsSource", v.boundsSource());
            out.add(m);
        }
        // G5-B5 — the three "open the configurator" buttons, LIVE. Each carries the stored week grid for its
        // vehicle class (null when none was set), so reopening the dialog shows what was configured — the port
        // of f_initializeVehicleTripsConfigurationMenuButtons.
        for (OL_VehicleType t : List.of(OL_VehicleType.CAR, OL_VehicleType.VAN, OL_VehicleType.TRUCK)) {
            Map<String, Object> m = button("button_openVehicleTripsConfigurationMenu_" + t.toString().toLowerCase(),
                    "Configureer rijtijden (" + TRIP_MENU_LABELS.get(t) + ")", true, null,
                    "f_openVehicleTripsConfigurationMenu(" + t + ")");
            m.put("vehicleType", t.toString());
            m.put("vehicleCount", vehiclesOfType(gc, t));
            m.put("stored", storedTripConfig(em, gc, t));
            out.add(m);
        }
        return out;
    }

    private static final Map<OL_VehicleType, String> TRIP_MENU_LABELS = Map.of(
            OL_VehicleType.CAR, "auto's", OL_VehicleType.VAN, "busjes", OL_VehicleType.TRUCK, "trucks");

    private static int vehiclesOfType(GridConnection gc, OL_VehicleType t) {
        int n = 0;
        for (I_Vehicle v : gc.c_vehicleAssets) if (v.getVehicleType() == t) n++;
        return n;
    }

    /** The stored 7x24 grid + weekly distance for one vehicle class, as data the dialog re-renders from. */
    private static Map<String, Object> storedTripConfig(EnergyModel em, GridConnection gc, OL_VehicleType t) {
        TripConfiguration.Stored s = TripConfiguration.stored(em, gc, t);
        if (s == null) return null;
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("matrix", s.matrix());
        m.put("weeklyTravelDistance_km", s.weeklyTravelDistance_km());
        m.put("dailyDistinctionEnabled", s.dailyDistinctionEnabled());
        List<String> days = new ArrayList<>();
        for (OL_Days d : s.activeDays()) days.add(d.toString());
        m.put("activeDays", days);
        return m;
    }

    /**
     * G5-B5 — the twelve remaining trip-configurator controls, LIVE. The day checkboxes used to be emitted with
     * a HARDCODED {@code true}; they now carry the state of the connection's own stored configuration, and the
     * per-day-distinction checkbox carries its real flag.
     *
     * <p>The confirm button, the cancel button, the reset button and the weekly-distance box are the dialog's
     * own; the engine work behind them is {@link TripConfiguration#confirm} and
     * {@link TripConfiguration#resetToOriginal}, reached through the {@code tripConfig} key of
     * {@code POST /company}. "Annuleren" is deliberately the one row with no engine call: closing the dialog
     * changes nothing, which is exactly what {@code f_closeVehicleTripsConfigurationMenu} does.
     */
    private static List<Object> tripConfigControls(EnergyModel em, GridConnection gc) {
        List<Object> out = new ArrayList<>();
        // The dialog is per vehicle class; the checkbox row shows the CAR configuration when one exists, which is
        // the class the source's menu opens on first. Every class's own grid rides on its open-button above.
        TripConfiguration.Stored s = TripConfiguration.stored(em, gc, OL_VehicleType.CAR);
        out.add(checkbox("cb_configureVehicleTrips_dailyDistinction", "Verschil per dag",
                s != null && s.dailyDistinctionEnabled(), true, null, "f_activateDailyDifferenceButtons(b)"));
        Object[][] days = {
            {"cb_configureVehicleTripsMonday", "Maandag", OL_Days.MONDAY},
            {"cb_configureVehicleTripsTuesday", "Dinsdag", OL_Days.TUESDAY},
            {"cb_configureVehicleTripsWednesday", "Woensdag", OL_Days.WEDNESDAY},
            {"cb_configureVehicleTripsThursday", "Donderdag", OL_Days.THURSDAY},
            {"cb_configureVehicleTripsFriday", "Vrijdag", OL_Days.FRIDAY},
            {"cb_configureVehicleTripsSaturday", "Zaterdag", OL_Days.SATURDAY},
            {"cb_configureVehicleTripsSunday", "Zondag", OL_Days.SUNDAY},
        };
        for (Object[] d : days) {
            // No stored configuration = every day active, which is the source's default grid — not a guess.
            boolean on = s == null || s.activeDays().isEmpty() || s.activeDays().contains(d[2]);
            out.add(checkbox((String) d[0], (String) d[1], on, true, null, "f_enableSingleDay(b, " + d[2] + ")"));
        }
        out.add(button("button_confirm_configureVehicleTrips", "Voltooi voertuig rijtijden configuratie",
                true, null, "f_confirmVehicleTripsConfiguration(type)"));
        out.add(button("button_cancel_configureVehicleTrips", "Annuleren", true, null,
                "f_closeVehicleTripsConfigurationMenu()"));
        Map<String, Object> reset = button("button_configureVehicleTrips_reset", "reset values", true, null,
                "f_resetAllVehiclesToOriginalTripTracker()");
        reset.put("value", TripConfiguration.hasCustom(em, gc) ? 1 : 0); // nothing to reset = nothing stored
        out.add(reset);
        Map<String, Object> km = editbox("eb_configureVehicleTrips_weeklyDistance_km", "Weekafstand", "km",
                true, null, "eb_configureVehicleTrips_weeklyDistance_km.getDoubleValue()");
        km.put("value", s != null ? s.weeklyTravelDistance_km() : null);
        out.add(km);
        return out;
    }

    private static List<Object> runControls(GridConnection gc) {
        List<Object> out = new ArrayList<>();
        out.add(composite("gr_simulateYearToCalculateKPIs", "Simuleer jaar voor KPI's", true, null,
                "f_rapidRunFromCompanyUI()"));
        out.add(composite("button_errorOK", "OK", true, null, "gr_errorScreen.setVisible(false)"));
        // G5-B3 — activate/pause, LIVE. The old reason ("there is no per-connection activation endpoint") was
        // measured stale twice over: GridConnection.f_setActive is ported (GridConnection.java:526) and
        // POST /company IS the per-connection write endpoint. The row carries the state it toggles, so the
        // screen can label itself ("Aansluiting pauzeren" vs "activeren") from data instead of from a guess.
        Map<String, Object> paused = composite("gr_GCisPausedScreenText",
                gc.v_isActive ? "Aansluiting pauzeren" : "Aansluiting activeren", true, null,
                "f_setActive(b, timeParameters, timeVariables)");
        paused.put("value", gc.v_isActive ? 1 : 0);
        out.add(paused);
        return out;
    }

    /** G5-B4 — the nine vehicle rows' screen labels, keyed by the source's own control id. */
    private static final Map<String, String> VEHICLE_LABELS = Map.ofEntries(
            Map.entry("sl_electricCarsCompany", "Auto's — Elektrisch"),
            Map.entry("sl_hydrogenCarsCompany", "Auto's — Waterstof"),
            Map.entry("sl_petroleumFuelCarsCompany", "Auto's — Fossiele brandstof"),
            Map.entry("sl_electricVansCompany", "Busjes — Elektrisch"),
            Map.entry("sl_hydrogenVansCompany", "Busjes — Waterstof"),
            Map.entry("sl_petroleumFuelVansCompany", "Busjes — Fossiele brandstof"),
            Map.entry("sl_electricTrucksCompany", "Trucks — Elektrisch"),
            Map.entry("sl_hydrogenTrucksCompany", "Trucks — Waterstof"),
            Map.entry("sl_petroleumFuelTrucksCompany", "Trucks — Fossiele brandstof"));

    /** Which of the three source setters a vehicle row's {@code source} string names. */
    private static String fuelName(VehicleScenario.VehicleSlider v) {
        return switch (v.fuel()) {
            case ELECTRICITY -> "Electric";
            case HYDROGEN -> "Hydrogen";
            default -> "PetroleumFuel";
        };
    }

    /** {@code p_min/maxSavingsSliders_default} — the shared range of the three company savings sliders. */
    private static final double SAVINGS_MIN = -50;
    private static final double SAVINGS_MAX = 50;

    /**
     * G5-B3 — heating-radio index &rarr; enum, the exact inverse of {@link #heatingRadioIndex}. Index 3
     * ("Warmtenet") maps to {@code DISTRICTHEAT}, the type {@code f_setHeatingType} has a case for; the reader
     * folds {@code LT_DISTRICTHEAT} onto the same index, so a low-temperature connection reads back as index 3
     * and re-selecting it converts to the high-temperature variant — the source's own behaviour, kept.
     * Index 4 ("Custom") is deliberately absent: see {@link #WHY_HEATING_CUSTOM}.
     */
    private static final List<OL_GridConnectionHeatingType> HEATING_OPTIONS = List.of(
            OL_GridConnectionHeatingType.GAS_BURNER,
            OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
            OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
            OL_GridConnectionHeatingType.DISTRICTHEAT);

    /**
     * Refuse the ONE choice the engine has no definition for, before touching the model — the same all-or-nothing
     * discipline {@link #rejectImpossibleCapacities} applies. A heating radio value outside 0..3 is the "Custom"
     * option (or garbage); accepting it would strip the connection's heating and build nothing back.
     */
    private static void rejectUndefinedChoices(Map<String, Double> values) {
        Double heating = values.get("rb_heatingTypePrivateUI");
        if (heating != null) {
            int i = (int) Math.round(heating);
            if (i < 0 || i >= HEATING_OPTIONS.size()) {
                throw new IllegalArgumentException("rb_heatingTypePrivateUI = " + i
                        + " is not a heating type this engine can build — " + WHY_HEATING_CUSTOM);
            }
        }
        Double scenario = values.get("rb_scenariosPrivateUI");
        if (scenario != null) {
            int i = (int) Math.round(scenario);
            if (i < 0 || i > 2) {
                throw new IllegalArgumentException("rb_scenariosPrivateUI = " + i + " is outside [0, 2]");
            }
        }
    }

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
        if (!gc.f_isAssetManagementActive(I_ChargingManagement.class)) return false;
        return gc.f_getExternalAssetManagement(I_ChargingManagement.class)
                instanceof J_ChargingManagementMaxAvailablePower;
    }

    // ------------------------------------------------------------------ apply

    /**
     * Apply a batch of company-control values to ONE connection. Unknown ids and ids whose control is
     * blocked-honest are IGNORED (the frontend never sends them; a hand-crafted request cannot reach unported
     * physics through this door). Does NOT recompute — the server batches one {@code f_runRapidSimulation},
     * exactly like {@code InputCatalog.applyValues}.
     *
     * @return the ids that were actually applied, in application order (echoed to the caller so the UI can tell
     *         an ignored id from an applied one instead of guessing)
     */
    public static List<String> applyValues(EnergyModel em, GridConnection gc, Map<String, Double> values) {
        rejectImpossibleCapacities(gc, values);
        rejectUndefinedChoices(values);
        List<String> applied = new ArrayList<>();
        List<GridConnection> one = List.of(gc);
        // Fixed order = the screen's group order, so a multi-control batch is reproducible. The scenario radio
        // runs FIRST (it re-applies a whole preset over the connection, so a slider sent in the same batch must
        // win over it), and the activate/pause toggle runs LAST — the same position f_setActive has in
        // ScenarioCurrent/ScenarioFuturePlansCompanies, because it rebuilds the connection's active-asset metadata.
        for (String id : List.of("rb_scenariosPrivateUI",
                "sl_GCCapacityCompany", "sl_GCCapacityCompany_Feedin", "cb_curtailmentCompany",
                "sl_rooftopPVCompany", "sl_batteryCompany", "sl_electricityDemandCompanyReduction",
                "rb_heatingTypePrivateUI",
                "sl_heatDemandCompanyReduction", "sl_mobilityDemandCompanyReduction", "cb_smartChargingCompany",
                "gr_GCisPausedScreenText")) {
            Double v = values.get(id);
            if (v == null) continue;
            switch (id) {
                // G5-B3: the three controls whose "not ported" reasons were measured stale.
                case "rb_scenariosPrivateUI" -> {
                    int choice = (int) Math.round(v);
                    if (choice == 1) CompanyScenarioEffects.applyFutureToCompany(em, gc);
                    // choice 0 = Huidige situatie: nothing is applied per connection. The current situation is a
                    // whole-model snapshot now (ScenarioCurrent extends SerializedScenario), and a snapshot cannot
                    // be restored for one connection — it is the area scenario that carries it.
                    // choice 2 = Custom: the source's radio has no Custom branch either — nothing is applied.
                }
                case "rb_heatingTypePrivateUI" -> CompanyEffects.setHeatingType(em, gc, HEATING_OPTIONS.get((int) Math.round(v)));
                case "gr_GCisPausedScreenText" ->
                        gc.f_setActive(v != 0, em.p_timeParameters, em.p_timeVariables);
                case "sl_GCCapacityCompany" -> CompanyEffects.setGCCapacity(gc, v, CompanyEffects.DELIVERY);
                case "sl_GCCapacityCompany_Feedin" -> CompanyEffects.setGCCapacity(gc, v, CompanyEffects.FEEDIN);
                case "cb_curtailmentCompany" -> CurtailmentCheckbox.setCurtailment(em, v != 0, one);
                case "sl_rooftopPVCompany" -> CompanyEffects.setPVSystem(em, gc, v);
                case "sl_batteryCompany" -> CompanyEffects.setBattery(em, gc, v);
                case "sl_electricityDemandCompanyReduction" -> ElectricityReductionIncreaseSlider.setElectricityDemandReduction_pct(em, v, one);
                case "sl_heatDemandCompanyReduction" -> HeatReductionIncreaseSlider.setHeatDemandReduction_pct(em, v, one);
                case "sl_mobilityDemandCompanyReduction" -> MobilityReductionIncreaseSlider.setMobilityDemandReduction_pct(em, v, one);
                case "cb_smartChargingCompany" -> SmartChargingInput.setChargingAttitude(em, v != 0 ? OL_ChargingAttitude.MAX_POWER : OL_ChargingAttitude.SIMPLE, one);
                default -> throw new IllegalStateException("unreachable: " + id);
            }
            em.f_updateActiveAssetsMetaData(); // faithful: f_resetSettings refreshes activeAssetFlows per effect
            applied.add(id);
        }
        // G5-B4 — the nine vehicle sliders, applied in the screen's own order AFTER the rest, so a batch that
        // also changes the fleet's savings/charging settings has them in place first. Each one drives the
        // source's own absolute setter; an apply the loop guard could not finish is reported, not swallowed.
        for (String id : VEHICLE_LABELS.keySet().stream().sorted().toList()) {
            Double v = values.get(id);
            if (v == null) continue;
            boolean complete = VehicleScenario.applyCompanySlider(em, gc, id, (int) Math.round(v));
            em.f_updateActiveAssetsMetaData();
            if (complete) {
                applied.add(id);
            } else {
                throw new IllegalStateException(id + ": de vervangings-loops konden deze wijziging niet afmaken "
                        + "(de tellers van deze aansluiting en haar voertuiglijsten spreken elkaar tegen). "
                        + "Er is niets stilzwijgend half toegepast — zie de engine-log, regel 'VEHICLE SLIDER GUARD'.");
            }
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
