package energy.lux.uiservices.server;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.*;
import energy.lux.engine.*;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.*;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.catalog.*;
import energy.lux.uiservices.results.RapidRunSerializer;
import energy.lux.uiservices.scenario.*;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.engine.utils.GISUtil;
import energy.lux.service.SessionRegistry;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/**
 * Dependency-free JSON API over the headless engine (docs/ui/ARCHITECTURE.md §2b), built on the JDK's
 * {@link com.sun.net.httpserver.HttpServer} — no web framework. It keeps a loaded {@link EnergyModel} in
 * memory per dataset and exposes the slider catalog + a recompute loop:
 *
 * <ul>
 *   <li>{@code GET  /catalog?dataset=businesspark|woonwijk} — slider metadata + current values + scenario list</li>
 *   <li>{@code POST /values?dataset=...} — body {@code {scenario?, values?}}; applies a whole batch, runs ONE
 *       {@code f_runRapidSimulation}, returns the {@code toUiJson} payload + {@code appliedValues}.
 *       {@code &recompute=false} makes it an APPLY-AND-REPORT instead: the batch lands, the year run does not,
 *       and the answer is {@code {scenario, values, ranges}} — the engine's own standings, so the interface can
 *       move its controls before it asks for the run. {@code &recompute=ifneeded} is the other half of that
 *       pair: it runs only if the session still owes one, so the two calls together cost exactly one run</li>
 *   <li>{@code GET/POST /capacity-sharing?dataset=...} — the hub configurator's control metadata + contract
 *       state (GET) and its one mutating action, create/clear a capacity-sharing contract (POST)</li>
 * </ul>
 *
 * This is a legacy class. New endpoints should be added through the http4k server.
 */
public final class CatalogServer {

    private final RapidRunSerializer serializer = new RapidRunSerializer();
    private final ObjectMapper mapper = new ObjectMapper();
    private final SessionRegistry sessions;
    private final int port;

    /** Seed for the BP scenario reload's RNG (threaded through BusinessparkScenario; vehicle-draws only, stable per apply). */
    private static final long BP_SCENARIO_SEED = 20240714L;

    public CatalogServer(int port, SessionRegistry sessions) {
        this.port = port;
        this.sessions = sessions;
    }

    /** Eagerly load + rapid-run a dataset so its first request is instant (default dataset pre-warm). */
    public void warm(String dataset) {
        sessions.warm(dataset);
    }

    public void start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/catalog", this::handleCatalog);
        server.createContext("/values", this::handleValues);
        server.createContext("/company", this::handleCompany);
        server.createContext("/capacity-sharing", this::handleCapacitySharing);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        System.out.println("[CatalogServer] listening on http://localhost:" + port
                + "  (endpoints: /catalog /values /company /capacity-sharing"
                + " ; ?dataset=businesspark|woonwijk)");
    }

    // ------------------------------------------------------------------ handlers

    private void handleCatalog(HttpExchange ex) throws IOException {
        if (preflight(ex)) return;
        try {
            SimulationSession s = sessions.getSession(datasetParam(ex));
            synchronized (s) {
                sendJson(ex, 200, mapper.writeValueAsString(s.catalog.toMap(s.em, s.scenario)));
            }
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    /**
     * G4-4 — {@code GET /company?dataset=...&id=...} and {@code POST /company?dataset=...} with body
     * {@code {id, values:{controlId: number}}}: the per-connection control CATALOGUE of the remake's
     * {@code UI_company} screen, and the GC-ADDRESSED mutation that goes with it.
     *
     * <p>This is the first endpoint in the server that addresses ONE grid connection for a WRITE. Everything
     * before it either reads per scope ({@code /scope}, {@code /coop}) or writes per collection
     * ({@code /values}). That asymmetry is exactly what the company screen needs and what issue #14's
     * "sliders specifically for a single (company) GC" asks for.
     *
     * <p>Shape and discipline are deliberately the same as {@code /values}: the POST applies a whole batch,
     * runs ONE {@code f_runRapidSimulation}, and answers with the normal {@code toUiJson} payload so every
     * open panel updates from one response — plus a {@code company} block (the re-read catalogue, values and
     * ranges refreshed) and {@code appliedCompanyValues} (the ids that were actually applied, so an ignored id
     * is visible instead of silently swallowed). A company edit flips the session scenario to {@code Custom},
     * for the same reason a slider edit does: the model no longer matches a named preset.
     *
     * <p>Unknown id answers 404; a body id that is not a connection of this dataset answers 404 as well. Ids in
     * the body come from the user's own screen, never from observed content.
     *
     * <p><b>PROVISIONAL</b> under Erik's API design (issue #2), like {@code /geo} — additive, nothing existing
     * moves, and it moves to the middle layer when the design lands (Track K standing constraint).
     */
    @SuppressWarnings("unchecked")
    private void handleCompany(HttpExchange ex) throws IOException {
        if (preflight(ex)) return;
        try {
            boolean post = "POST".equalsIgnoreCase(ex.getRequestMethod());
            Map<String, Object> body = post ? readJsonBody(ex) : Map.of();
            String id = post ? String.valueOf(body.getOrDefault("id", ""))
                    : queryParams(ex.getRequestURI()).getOrDefault("id", "");
            if (id == null || id.isBlank()) {
                sendJson(ex, 400, "{\"error\":\"missing id parameter\"}");
                return;
            }
            SimulationSession s = sessions.getSession(datasetParam(ex));
            synchronized (s) {
                GridConnection gc = findConnection(s.em, id);
                if (gc == null) {
                    sendJson(ex, 404, "{\"error\":" + mapper.writeValueAsString("unknown gridConnection: " + id) + "}");
                    return;
                }
                // The baseline is the slider ranges' anchor; taken on first sight of a connection, i.e. before any
                // company mutation can have happened. Dropped with the model on a BP scenario reload.
                CompanyCatalog.Baseline baseline =
                        s.companyBaselines.computeIfAbsent(id, k -> CompanyCatalog.snapshot(gc));

                if (!post) {
                    sendJson(ex, 200, mapper.writeValueAsString(CompanyCatalog.toMap(s.em, gc, baseline, s.scenario)));
                    return;
                }

                // G5-B5 — the trip configurator's own write, additive next to `values` (which is Number-only, so a
                // 7x24 grid could never have travelled through it). PROVISIONAL under Erik's #2, like the rest of
                // this endpoint. Shape: {tripConfig: {vehicleType, matrix[7][24], weeklyTravelDistance_km,
                // dailyDistinction?, activeDays?[]}} to set one, or {tripConfig: {reset: true}} to put every
                // vehicle of this connection back on its original trip tracker.
                Map<String, Object> tripResult = null;
                if (body.get("tripConfig") instanceof Map<?, ?> tc && !tc.isEmpty()) {
                    tripResult = applyTripConfig(s, gc, tc);
                }

                List<String> applied = List.of();
                Object valuesObj = body.get("values");
                if (valuesObj instanceof Map<?, ?> raw && !raw.isEmpty()) {
                    Map<String, Double> values = new LinkedHashMap<>();
                    for (Map.Entry<?, ?> e : raw.entrySet()) {
                        if (e.getValue() instanceof Number n) values.put(String.valueOf(e.getKey()), n.doubleValue());
                    }
                    applied = CompanyCatalog.applyValues(s.em, gc, values);
                    if (!applied.isEmpty()) s.scenario = "Custom";
                }
                s.runRapidRun(); // ONE batched recompute, exactly like /values
                Map<String, Object> payload = resultsPayload(s);
                payload.put("company", CompanyCatalog.toMap(s.em, gc, baseline, s.scenario));
                payload.put("appliedCompanyValues", applied);
                if (tripResult != null) payload.put("appliedTripConfig", tripResult); // G5-B5
                sendJson(ex, 200, serializer.toJson(payload));
            }
        } catch (IllegalArgumentException e) {
            sendJson(ex, 400, "{\"error\":" + mapper.writeValueAsString(e.getMessage()) + "}");
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    /**
     * G5-B5 — one trip-configurator write. Either {@code reset: true} (put every vehicle of this connection back
     * on the trip tracker it had before any custom configuration) or a full grid for one vehicle class. A grid
     * that is not 7&times;24, or a weekly distance that is not above zero, is refused by
     * {@link TripConfiguration#confirm} with the source's own message — the caller sees the refusal instead of a
     * silently ignored request. Marks the scenario Custom for the same reason every other company write does.
     */
    private static Map<String, Object> applyTripConfig(SimulationSession s, GridConnection gc, Map<?, ?> tc) {
        LinkedHashMap<String, Object> out = new LinkedHashMap<>();
        if (Boolean.TRUE.equals(tc.get("reset"))) {
            int n = TripConfiguration.resetToOriginal(s.em, gc);
            out.put("action", "reset");
            out.put("vehiclesChanged", n);
            if (n > 0) s.scenario = "Custom";
            return out;
        }
        OL_VehicleType type = OL_VehicleType.valueOf(String.valueOf(tc.get("vehicleType")).toUpperCase());
        boolean[][] matrix = new boolean[TripConfiguration.DAYS][TripConfiguration.HOURS];
        if (!(tc.get("matrix") instanceof List<?> rows) || rows.size() != TripConfiguration.DAYS) {
            throw new IllegalArgumentException("tripConfig.matrix must be a 7 x 24 array of booleans");
        }
        for (int d = 0; d < TripConfiguration.DAYS; d++) {
            if (!(rows.get(d) instanceof List<?> cols) || cols.size() != TripConfiguration.HOURS) {
                throw new IllegalArgumentException("tripConfig.matrix row " + d + " must have 24 entries");
            }
            for (int h = 0; h < TripConfiguration.HOURS; h++) {
                Object cell = cols.get(h);
                matrix[d][h] = Boolean.TRUE.equals(cell) || (cell instanceof Number n && n.intValue() != 0);
            }
        }
        double km = num(tc.get("weeklyTravelDistance_km"), 0);
        boolean dailyDistinction = Boolean.TRUE.equals(tc.get("dailyDistinction"));
        Set<OL_Days> activeDays = new LinkedHashSet<>();
        if (tc.get("activeDays") instanceof List<?> days) {
            for (Object d : days) {
                if (d != null) activeDays.add(OL_Days.valueOf(String.valueOf(d).toUpperCase()));
            }
        }
        if (activeDays.isEmpty()) activeDays.addAll(List.of(OL_Days.values()));

        int n = TripConfiguration.confirm(s.em, gc, type, matrix, km, dailyDistinction, activeDays);
        s.scenario = "Custom";
        out.put("action", "confirm");
        out.put("vehicleType", type.toString());
        out.put("vehiclesChanged", n);
        out.put("weeklyTravelDistance_km", km);
        return out;
    }

    /** The dataset's connection with this id, or {@code null}. */
    private static GridConnection findConnection(EnergyModel em, String id) {
        for (GridConnection gc : em.c_gridConnections) {
            if (gc.p_gridConnectionID.equals(id)) return gc;
        }
        return null;
    }

    /**
     * {@code GET  /capacity-sharing?dataset=...} — the 8 live {@code gr_nfatoSettings} controls as data
     * ({@link CapacitySharingCatalog#controls()}) plus the contracts this session created and the engine's own
     * "any contract at all?" flag.
     * <br>{@code POST /capacity-sharing?dataset=...} — the hub configurator's ONE mutating action, the headless
     * equivalent of {@code button_confirmCapacitySharingContract} / {@code gr_removeCapacitySharingContracts}:
     *
     * <ul>
     *   <li>{@code {action:"create", receivingId, sendingId, deliveryOrFeedin, weekStart_h, weekEnd_h,
     *       weekCapacity_kW, weekendDistinction, weekendStart_h, weekendEnd_h, weekendCapacity_kW}} — runs the
     *       ported wizard verbatim ({@link CapacitySharingEffects#constructCapacitySharingArrays} →
     *       {@code checkCapacitySharingContract} → {@code setCapacitySharingContract}), then ONE
     *       {@code f_runRapidSimulation}, then returns the fresh payload.</li>
     *   <li>{@code {action:"clear"}} — {@link CapacitySharingEffects#removeAllCapacitySharingContracts} + one
     *       recompute.</li>
     * </ul>
     *
     * <p><b>The validation minefield, made answerable instead of fatal.</b> The source's own idiom is mixed:
     * {@code f_checkCapacitySharingContract} THROWS {@code IllegalStateException} when the two GCs are null or
     * identical, but shows an error screen when the capacity does not fit. Both are preserved — the throw is
     * caught here and returned as {@code 400 {"error": <verbatim message>, "kind":"guard"}}, the check failure as
     * {@code 422 {"error": <verbatim message>, "kind":"capacity"}}. Nothing is reworded: the frontend shows the
     * engine's own sentence. Callers that never pick two buildings therefore get a friendly refusal, not a 500.
     *
     * <p><b>This mutation is not undone.</b> Unlike {@code /coop} (add-read-remove), a contract is real state on
     * both connections and it stays until {@code action:"clear"}. That is the source's behaviour too, including
     * the remake's flagged regression that a global reset no longer clears contracts (spec §Behavioral changes 1).
     *
     * <p><b>PROVISIONAL</b>, like {@code /geo}: the shape moves under Erik's API design (issue #2) and to the
     * middle layer when Track K lands. Additive — no existing endpoint changed.
     */
    @SuppressWarnings("unchecked")
    private void handleCapacitySharing(HttpExchange ex) throws IOException {
        if (preflight(ex)) return;
        try {
            SimulationSession s = sessions.getSession(datasetParam(ex));
            if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
                synchronized (s) {
                    sendJson(ex, 200, mapper.writeValueAsString(capacitySharingState(s)));
                }
                return;
            }
            Map<String, Object> body = readJsonBody(ex);
            String action = body.get("action") instanceof String a ? a : "create";
            synchronized (s) {
                if ("clear".equals(action)) {
                    CapacitySharingEffects.removeAllCapacitySharingContracts(s.em);
                    s.capacitySharingContracts.clear();
                    // Both ActionCodes end in f_setScenarioToCustom; the server marks the same thing the manual
                    // slider path marks (handleValues step 2) — the model no longer matches the named scenario.
                    s.scenario = "Custom";
                    s.runRapidRun();
                    Map<String, Object> out = new LinkedHashMap<>(capacitySharingState(s));
                    out.put("results", resultsPayload(s));
                    sendJson(ex, 200, serializer.toJson(out));
                    return;
                }
                if (!"create".equals(action)) {
                    sendJson(ex, 400, "{\"error\":\"unknown action: " + action + " (use create|clear)\"}");
                    return;
                }

                GridConnection receiving = CapacitySharingCatalog.requireGc(s.em, str(body.get("receivingId")));
                GridConnection sending = CapacitySharingCatalog.requireGc(s.em, str(body.get("sendingId")));
                int mode = (int) num(body.get("deliveryOrFeedin"), CapacitySharingEffects.BOTH);
                boolean weekendDistinction = Boolean.TRUE.equals(body.get("weekendDistinction"));
                // The source truncates the raw slider values with (int); the same cast happens here.
                int weekStart = (int) num(body.get("weekStart_h"), 8);
                int weekEnd = (int) num(body.get("weekEnd_h"), 20);
                int weekCap = (int) num(body.get("weekCapacity_kW"), 100);
                int weekendStart = (int) num(body.get("weekendStart_h"), 8);
                int weekendEnd = (int) num(body.get("weekendEnd_h"), 20);
                int weekendCap = (int) num(body.get("weekendCapacity_kW"), 100);

                double[][] arrays = CapacitySharingEffects.constructCapacitySharingArrays(
                        weekStart, weekEnd, weekCap, weekendDistinction, weekendStart, weekendEnd, weekendCap);
                CapacitySharingEffects.CheckResult check = CapacitySharingEffects.checkCapacitySharingContract(
                        receiving, sending, mode, arrays[0], arrays[1]);
                if (!check.ok()) {
                    sendJson(ex, 422, "{\"kind\":\"capacity\",\"error\":"
                            + mapper.writeValueAsString(check.message()) + "}");
                    return;
                }
                CapacitySharingEffects.setCapacitySharingContract(s.em, receiving, sending, mode, arrays[0], arrays[1]);

                LinkedHashMap<String, Object> contract = new LinkedHashMap<>();
                contract.put("receivingId", receiving.p_gridConnectionID);
                contract.put("sendingId", sending.p_gridConnectionID);
                contract.put("deliveryOrFeedin", mode);
                contract.put("mode", CapacitySharingEffects.DELIVERY_OR_FEEDIN_OPTIONS.get(mode));
                contract.put("weekendDistinction", weekendDistinction);
                contract.put("weekCapacities_kW", arrays[0]);
                contract.put("weekendCapacities_kW", arrays[1]);
                s.capacitySharingContracts.add(contract);
                s.scenario = "Custom"; // f_setScenarioToCustom, same convention as the manual slider path

                s.runRapidRun();

                Map<String, Object> out = new LinkedHashMap<>(capacitySharingState(s));
                out.put("contract", contract);
                out.put("results", resultsPayload(s));
                sendJson(ex, 200, serializer.toJson(out));
            }
        } catch (IllegalStateException e) {
            // The source's OWN guard (r.76-78): null or identical GCs. Verbatim message, friendly status.
            sendJson(ex, 400, "{\"kind\":\"guard\",\"error\":" + mapper.writeValueAsString(e.getMessage()) + "}");
        } catch (IllegalArgumentException e) {
            sendJson(ex, 400, "{\"kind\":\"input\",\"error\":" + mapper.writeValueAsString(e.getMessage()) + "}");
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    /** Control metadata + the contracts this session created + the engine's own has-any-contract flag. */
    private Map<String, Object> capacitySharingState(SimulationSession s) {
        LinkedHashMap<String, Object> out = new LinkedHashMap<>();
        out.put("controls", CapacitySharingCatalog.controls());
        out.put("receivingPrompt", CapacitySharingEffects.RECEIVING_GC_PROMPT);
        out.put("contracts", new ArrayList<>(s.capacitySharingContracts));
        // Engine-derived, not session-derived — deliberately better than the remake, which shows/hides the
        // "Verwijder alles" chip from a session flag and so hides it after a reload even when contracts exist.
        out.put("hasContracts", CapacitySharingEffects.hasAnyCapacitySharingContract(s.em));
        List<Object> parties = new ArrayList<>();
        for (Map<String, Object> c : s.capacitySharingContracts) {
            LinkedHashMap<String, Object> pair = new LinkedHashMap<>();
            pair.put("receiving", CapacitySharingCatalog.capacityPicture(
                    CapacitySharingCatalog.requireGc(s.em, String.valueOf(c.get("receivingId")))));
            pair.put("sending", CapacitySharingCatalog.capacityPicture(
                    CapacitySharingCatalog.requireGc(s.em, String.valueOf(c.get("sendingId")))));
            parties.add(pair);
        }
        out.put("flows", parties);
        return out;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static double num(Object o, double fallback) {
        return o instanceof Number n ? n.doubleValue() : fallback;
    }

    @SuppressWarnings("unchecked")
    private void handleValues(HttpExchange ex) throws IOException {
        if (preflight(ex)) return;
        try {
            if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
                sendJson(ex, 405, "{\"error\":\"POST only\"}");
                return;
            }
            SimulationSession s = sessions.getSession(datasetParam(ex));
            Map<String, Object> body = readJsonBody(ex);
            boolean scenarioWasApplied = false;

            synchronized (s) {
                // 1. scenario select (applies that scenario's presets), if present
                Object scenarioObj = body.get("scenario");
                if (scenarioObj instanceof String scenario && !scenario.isBlank()) {
                    s.scenario = scenario;
                    scenarioWasApplied = true;
                    if (!"Custom".equals(scenario)) {
                        if (s.residential) {
                            s.customGcs.removeAll(s.em);
                            // Woonwijk: household presets apply in place on the live model (set-to-target effects).
                            s.catalog.applyScenario(s.em, scenario);
                        } else {
                            // Bedrijventerrein: the BP scenario physics is delta-based and f_setActive tail-appends, so it is
                            // ONLY faithful on a FRESH load (BusinessparkScenario:23-25). Reload the dataset, apply the scenario
                            // BEFORE the batched rapid run, then swap the session's model + rebuild its catalog against it.
                            EnergyModel fresh = sessions.createEnergyModel(s.dataset);
                            BusinessparkScenario.applyScenario(fresh, scenario, new LoaderRandom.Seeded(BP_SCENARIO_SEED));
                            s.em = fresh;
                            s.catalog = SliderCatalog.forProject(fresh, sessions.getDatasetSpec(s.dataset).getConfig());
                            s.appliedValues.clear(); // manual edits do not survive a fresh reload
                            s.companyBaselines.clear(); // G4-4: baselines belong to the model that was swapped out
                            // …and neither do capacity-sharing contracts: they lived on the OLD model's
                            // connections, which this fresh load just replaced. Dropping the list keeps
                            // /capacity-sharing honest instead of listing contracts nothing carries any more.
                            s.capacitySharingContracts.clear();
                            s.customGcs.forget();
                        }
                    }
                }

                // 2. explicit slider values (a manual edit flips the scenario to Custom, per ARCHITECTURE §1d)
                Object valuesObj = body.get("values");
                if (valuesObj instanceof Map<?, ?> raw && !raw.isEmpty()) {
                    Map<String, Double> values = new LinkedHashMap<>();
                    for (Map.Entry<?, ?> e : raw.entrySet()) {
                        if (e.getValue() instanceof Number n) {
                            values.put(String.valueOf(e.getKey()), n.doubleValue());
                        }
                    }
                    s.catalog.applyValues(s.em, values);
                    s.appliedValues.putAll(values);
                    s.scenario = "Custom";
                }

                // 3. ONE batched recompute (headless f_resetSettings -> runSimulation), then return the payload.
                //    ?recompute=false slaat die stap over: dan is dit een APPLY-EN-MELD. De interface gebruikt
                //    dat zodra een schuif wordt losgelaten - de bron bouwt dan al voertuigen om, en de andere
                //    schuiven van diezelfde klasse moeten meteen de ECHTE motorstaat tonen in plaats van de
                //    stand waar de knop is losgelaten. Het jaar doorrekenen is de dure helft en blijft aan de
                //    knop hangen; tot dan toont de resultatenkolom het laatst doorgerekende beeld, zoals hij
                //    zelf ook zegt. Antwoord is alleen {scenario, values} - geen KPI's, want die zijn nog oud.
                // OOK EEN SCENARIO mag hier overslaan, en daar hangt de volgorde in de interface aan: een
                // gekozen scenario zet EERST de schuiven (dit antwoord draagt de nieuwe standen) en pas daarna
                // stuurt de interface zijn ene doorrekening. Zonder deze overslag stond het omgekeerd - eerst
                // een rekenslag van seconden, dan pas schuiven die verspringen (issue #158).
                // Bedrijventerrein laadt bij een scenario een VERS model en dat heeft nog geen enkele
                // doorrekening achter de rug; /results liep daar vroeger op stuk (HTTP 500, leeg scherm) en dat
                // is waarom deze tak toen NOOIT mocht overslaan. Nu schrijft de sessie die schuld op:
                // pendingRapidRun laat de eerstvolgende resultaat-lezing hem alsnog inlossen
                // (SimulationSession.ensureRapidRun), dus een lezing die ertussen landt WACHT in plaats van te
                // breken. Een kale schuif-batch schrijft niets op - die bewerkingen wachten met opzet op
                // "Jaar doorrekenen".
                String recompute = queryParams(ex.getRequestURI()).get("recompute");
                if ("false".equals(recompute)) {
                    if (scenarioWasApplied) s.pendingRapidRun = true;
                    Map<String, Object> applied = new LinkedHashMap<>();
                    applied.put("scenario", s.scenario);
                    applied.put("values", s.catalog.currentValues(s.em));
                    applied.put("ranges", s.catalog.currentRanges(s.em));
                    sendJson(ex, 200, mapper.writeValueAsString(applied));
                    return;
                }
                // ?recompute=ifneeded — de tweede helft van diezelfde scenario-keuze: reken door ALS de sessie
                // nog een doorrekening schuldig is, en lever hoe dan ook het verse resultaat. Precies EEN rapid
                // run per scenario-keuze, ook als er tussen de twee helften een resultaat-lezing landde die de
                // schuld al had ingelost (een kaartklik tijdens het wachten). Zonder dit onderscheid zou deze
                // tweede aanroep er onvoorwaardelijk nog een bovenop doen.
                if ("ifneeded".equals(recompute)) s.ensureRapidRun();
                else s.runRapidRun();
                sendJson(ex, 200, serializer.toJson(resultsPayload(s)));
            }
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    // ------------------------------------------------------------------ payload / session

    /** The {@code toUiJson} map + the echoed applied values + the live scenario/catalog values. */
    @SuppressWarnings("unchecked")
    private Map<String, Object> resultsPayload(SimulationSession s) {
        try {
            return mapper.readValue(s.getResults().toJsonString(), Map.class);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // ------------------------------------------------------------------ http helpers

    private String datasetParam(HttpExchange ex) {
        Map<String, String> q = queryParams(ex.getRequestURI());
        return q.getOrDefault("dataset", "businesspark");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readJsonBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            byte[] bytes = in.readAllBytes();
            if (bytes.length == 0) return new LinkedHashMap<>();
            return mapper.readValue(bytes, Map.class);
        }
    }

    private static Map<String, String> queryParams(URI uri) {
        Map<String, String> out = new LinkedHashMap<>();
        String raw = uri.getRawQuery();
        if (raw == null || raw.isBlank()) return out;
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                out.put(pair.substring(0, eq), java.net.URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8));
            }
        }
        return out;
    }

    /** Answer a CORS preflight (OPTIONS) with 204 and the allow headers. Returns true if it handled the request. */
    private boolean preflight(HttpExchange ex) throws IOException {
        cors(ex);
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(204, -1);
            ex.close();
            return true;
        }
        return false;
    }

    private void cors(HttpExchange ex) {
        ex.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        ex.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
    }

    private void sendError(HttpExchange ex, Exception e) throws IOException {
        String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
        System.err.println("[CatalogServer] error: " + msg);
        sendJson(ex, 500, "{\"error\":" + mapper.writeValueAsString(msg) + "}");
    }

    private void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
