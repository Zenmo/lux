package energy.lux.uiservices.server;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.*;
import energy.lux.engine.*;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.gis.*;
import energy.lux.engine.gridconnections.GCPublicCharger;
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
 *       {@code f_runRapidSimulation}, returns the {@code toUiJson} payload + {@code appliedValues}</li>
 *   <li>{@code GET  /results?dataset=...} — the current {@code toUiJson} payload (no recompute)</li>
 *   <li>{@code GET  /scope?dataset=...&type=gc|node&id=...} — on-demand per-scope detail (L4.4): one
 *       GridConnection's or GridNode's KPI scalars + week slices + load-duration curves, for the
 *       map-click detail charts (no recompute; the bulk payload stays small)</li>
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
        server.createContext("/results", this::handleResults);
        server.createContext("/scope", this::handleScope);
        server.createContext("/coop", this::handleCoop);
        server.createContext("/geo", this::handleGeo);
        server.createContext("/company", this::handleCompany);
        server.createContext("/capacity-sharing", this::handleCapacitySharing);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        System.out.println("[CatalogServer] listening on http://localhost:" + port
                + "  (endpoints: /catalog /values /results /scope /coop /geo /company /capacity-sharing"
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

    private void handleResults(HttpExchange ex) throws IOException {
        if (preflight(ex)) return;
        try {
            SimulationSession s = sessions.getSession(datasetParam(ex));
            synchronized (s) {
                sendJson(ex, 200, serializer.toJson(resultsPayload(s)));
            }
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    /**
     * {@code GET /scope?dataset=...&type=gc|node&id=...} — on-demand per-scope detail (L4.4, map click ->
     * detail charts): {@code type=gc} serves one GridConnection ({@link RapidRunSerializer#gcDetailMap}),
     * {@code type=node} one GridNode/trafo ({@link RapidRunSerializer#nodeDetailMap}). Reads the accumulators
     * of the LAST rapid run — no recompute — so the bulk {@code /results} payload can stay scalar-only per
     * scope. Unknown id or type answers 404.
     */
    private void handleScope(HttpExchange ex) throws IOException {
        if (preflight(ex)) return;
        try {
            Map<String, String> q = queryParams(ex.getRequestURI());
            String type = q.getOrDefault("type", "gc");
            String id = q.get("id");
            if (id == null || id.isBlank()) {
                sendJson(ex, 400, "{\"error\":\"missing id parameter\"}");
                return;
            }
            SimulationSession s = sessions.getSession(datasetParam(ex));
            synchronized (s) {
                Map<String, Object> payload = switch (type) {
                    case "gc" -> serializer.gcDetailMap(s.em, id);
                    case "node" -> serializer.nodeDetailMap(s.em, id);
                    default -> throw new IllegalArgumentException("unknown scope type: " + type + " (use gc|node)");
                };
                sendJson(ex, 200, serializer.toJson(payload));
            }
        } catch (IllegalArgumentException e) {
            sendJson(ex, 404, "{\"error\":" + mapper.writeValueAsString(e.getMessage()) + "}");
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    /**
     * {@code GET /coop?dataset=...&ids=id1,id2,...} or {@code POST /coop?dataset=...} with body {@code {ids:[...]}}
     * — on-demand EnergyCoop-aggregatie (L4.5, GTO- + gelijktijdigheid-grafieken). Bouwt een TIJDELIJKE
     * {@link EnergyCoop} over de opgegeven GridConnections (het headless-equivalent van de
     * UI-route "selecteer gebouwen -> synthetische coop"), leest de geaggregeerde payload
     * ({@link RapidRunSerializer#coopDetailMap}) en verwijdert de coop weer — de Huidige-baseline verandert niet
     * en er wordt niets herrekend. Draait onder de sessie-lock zodat het add/read/remove nooit een recompute of
     * lees kruist. Minstens 2 bekende id's nodig; een onbekend id of minder dan 2 antwoordt 400. Body/query-ids
     * komen van de gebruiker (kaartselectie), niet uit waargenomen content.
     */
    @SuppressWarnings("unchecked")
    private void handleCoop(HttpExchange ex) throws IOException {
        if (preflight(ex)) return;
        try {
            List<String> ids = new ArrayList<>();
            if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
                Map<String, Object> body = readJsonBody(ex);
                if (body.get("ids") instanceof List<?> list) {
                    for (Object o : list) if (o != null) ids.add(String.valueOf(o));
                }
            } else {
                String idsParam = queryParams(ex.getRequestURI()).get("ids");
                if (idsParam != null && !idsParam.isBlank()) {
                    for (String id : idsParam.split(",")) {
                        String trimmed = id.trim();
                        if (!trimmed.isEmpty()) ids.add(trimmed);
                    }
                }
            }
            if (ids.isEmpty()) {
                sendJson(ex, 400, "{\"error\":\"missing ids (query ?ids=a,b or POST body {\\\"ids\\\":[...]})\"}");
                return;
            }
            SimulationSession s = sessions.getSession(datasetParam(ex));
            synchronized (s) {
                sendJson(ex, 200, serializer.toJson(serializer.coopDetailMap(s.em, ids)));
            }
        } catch (IllegalArgumentException e) {
            sendJson(ex, 400, "{\"error\":" + mapper.writeValueAsString(e.getMessage()) + "}");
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
                s.em.f_runRapidSimulation(); // ONE batched recompute, exactly like /values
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
                    s.em.f_runRapidSimulation();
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

                s.em.f_runRapidSimulation();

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

    /**
     * {@code GET /geo?dataset=...} — the geographic topology for the map layer: grid nodes (with lat/lon +
     * electric parent), active grid connections (with lat/lon + parent node), and — since G3-U5 — the
     * ENGINE-PROVIDED building outlines with the grid-connection ids they contain. The frontend derives the grid
     * LINES from each node/connection to its parent. Static per dataset (topology does not change with sliders),
     * so no recompute. Elements without coordinates (0,0) are skipped.
     *
     * <p><b>v2 (G3-U5), issue #14's hard rule — the map uses ONLY engine-provided GIS.</b> The {@code buildings}
     * array is built from {@code em.pop_GIS_Buildings}: each entry carries the polygon the loader read from the
     * project database, parsed with the loader's own verbatim {@code f_createGISObjectTokens}, plus
     * {@code gridConnectionIds} from {@code c_containedGridConnections} — which is exactly the multi-GC picker's
     * data path (one click on a pand can select several connections). No static file, no re-derived geometry.
     *
     * <p><b>PROVISIONAL.</b> This endpoint's SHAPE will be reshaped under Erik's API design (issue #2); it is
     * additive here (the pre-existing {@code gridNodes} and {@code connections} keys are untouched) so nothing
     * that already consumes it breaks. Like every G3 addition, it moves to the middle layer when the design lands.
     */
    private void handleGeo(HttpExchange ex) throws IOException {
        if (preflight(ex)) return;
        try {
            String dataset = datasetParam(ex);
            SimulationSession s = sessions.getSession(dataset);
            synchronized (s) {
                sendJson(ex, 200, mapper.writeValueAsString(geoPayload(s.em, dataset)));
            }
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    private Map<String, Object> geoPayload(EnergyModel em, String dataset) {
        // G5-B1: which region/neighbourhood each connection sits in, so the SELECTED_NEIGHBORHOOD filter has a
        // real membership test instead of a guess. Built once, read below per connection.
        Map<String, String> regionOfGc = new LinkedHashMap<>();
        List<Object> regions = regionObjects(em, regionOfGc);
        List<Object> nodes = new ArrayList<>();
        for (GridNode n : em.pop_gridNodes) {
            if (n.p_latitude == 0 && n.p_longitude == 0) continue;
            LinkedHashMap<String, Object> m = new LinkedHashMap<>();
            m.put("id", n.p_gridNodeID);
            m.put("type", n.p_nodeType != null ? n.p_nodeType.toString() : null);
            m.put("lat", n.p_latitude);
            m.put("lon", n.p_longitude);
            m.put("parentId", n.p_parentNodeID);
            nodes.add(m);
        }
        List<Object> conns = new ArrayList<>();
        for (GridConnection gc : em.c_gridConnections) {
            if (gc.p_latitude == 0 && gc.p_longitude == 0) continue;
            LinkedHashMap<String, Object> m = new LinkedHashMap<>();
            m.put("id", gc.p_gridConnectionID);
            m.put("scope", gc.getScope() != null ? gc.getScope().toString() : null);
            m.put("lat", gc.p_latitude);
            m.put("lon", gc.p_longitude);
            m.put("parentId", gc.p_parentNodeElectricID);
            m.put("regionId", regionOfGc.get(gc.p_gridConnectionID)); // G5-B1, appended; null = in no region
            // Publieke laadpalen dragen sinds vandaag hun eigen coordinaat (ChargingStationBuilder las die niet,
            // dus stonden ze allemaal op (0,0) en vielen ze weg tegen de lat/lon-controle hierboven). Ze krijgen
            // een eigen merk mee, hun AAN/UIT-stand - die de schuif "Actieve laadpalen in gebied" verzet - en de
            // WKT van de rij als die er een heeft. Alleen dat laatste is optioneel: Woonwijk vult de kolom niet,
            // Bedrijventerrein wel (CS1), dus de kaart moet met allebei overweg kunnen.
            // De losse ASSETS met een eigen vorm: laadpaal, zonnepark, windpark en netbatterij. Hun bouwers
            // hangen er allemaal een GIS_Object aan (OL_GISObjectType CHARGER / SOLARFARM / WINDFARM / BATTERY),
            // dus het type van DAT object is meteen de soort - de aansluiting hoeft er niet op te worden
            // uitgevraagd. Panden blijven hier expres buiten: die hebben ook een GIS-object, maar hun omtrekken
            // staan al in `buildings` en zouden dit antwoord verdubbelen.
            List<GIS_Object> shapes = assetShapes(gc);
            if (!shapes.isEmpty()) {
                // MEERVOUD, niet enkelvoud: een aansluiting kan er meerdere dragen. Het windpark van
                // Bedrijventerrein is het geval dat dat aantoont - vier rijen in Windfarms_*.xlsx met DEZELFDE
                // gc_id (WF1), elk met een eigen polygon, dus vier molens aan een aansluiting. De bouwer hangt
                // ze alle vier aan c_connectedGISObjects; hier kwam er tot nu toe maar een van door.
                List<Object> rings = new ArrayList<>();
                for (GIS_Object shape : shapes) rings.add(polygonRing(shape.p_GISRegion_coords, shape.p_GISObjectType));
                m.put("gisType", shapes.get(0).p_GISObjectType.toString());
                m.put("active", gc.v_isActive);
                m.put("polygons", rings);
            }
            conns.add(m);
        }
        LinkedHashMap<String, Object> root = new LinkedHashMap<>();
        root.put("gridNodes", nodes);
        root.put("connections", conns);
        root.put("buildings", buildingPolygons(em)); // G3-U5, appended: engine-provided outlines + GC ids
        root.put("regions", regions);                // G5-B1, appended: REGION/NEIGHBOURHOOD GIS objects
        return root;
    }

    /**
     * G5-B1 — the neighbourhood/region polygons the "geselecteerde buurt" filter tests membership against,
     * with the grid connections each one contains.
     *
     * <p><b>Where the data comes from.</b> {@code f_createGISRegions} builds one {@code GIS_Object} per
     * {@code NEIGHBOURHOODS} row, carrying the row's id, name, centroid and WKT polygon, so the regions are
     * read straight off {@code em.pop_GIS_Objects}. The WKT is parsed with the loader's own verbatim
     * {@code f_createGISObjectTokens}, so there is exactly one parser and one coordinate convention.
     *
     * <p><b>Membership.</b> AnyLogic fills {@code c_containedGridConnections} with its GIS runtime's containment
     * test; there is no such runtime headless, so containment is an even-odd ray cast over the same ring
     * ({@link GISUtil#isPointInPolygon}). Stated, not hidden: {@code membership: "point-in-polygon"} rides
     * along on every region so the frontend can say so on screen.
     *
     * <p><b>Declared fallback.</b> A project whose rows carry no usable polygon yields {@code polygon: null} and
     * an empty membership list — the filter then stays visibly blocked with its true reason instead of being fed
     * an invented boundary. Nothing here invents geometry.
     *
     * <p>Fills {@code regionOfGc} as a side effect (gcId &rarr; region id) so {@code /geo.connections[]} can
     * carry the membership straight on the connection.
     */
    private List<Object> regionObjects(EnergyModel em, Map<String, String> regionOfGc) {
        List<Object> out = new ArrayList<>();
        for (GIS_Object region : em.pop_GIS_Objects) {
            // pop_GIS_Objects holds every GIS object the loader makes - cables, chargers, batteries, solar- and
            // windfarms, parking spaces - and the NEIGHBOURHOODS table's ANTI_LAYER drawing mask on top of that.
            // Only the two neighbourhood area types are selectable areas, so this is an allowlist, not a skip.
            if (region.p_GISObjectType != OL_GISObjectType.REGION && region.p_GISObjectType != OL_GISObjectType.NEIGHBOURHOOD) continue;
            String id = region.p_id;
            if (id == null || id.isBlank()) continue;
            double[] points = regionRing(region);
            LinkedHashMap<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("name", region.p_annotation);
            m.put("type", region.p_GISObjectType != null ? region.p_GISObjectType.toString() : null);
            m.put("lat", region.p_latitude);
            m.put("lon", region.p_longitude);
            List<Object> ring = null;
            if (points != null) {
                ring = new ArrayList<>(points.length / 2);
                for (int i = 0; i + 1 < points.length; i += 2) {
                    ring.add(new double[] {points[i], points[i + 1]});
                }
            }
            m.put("polygon", ring);
            m.put("membership", "point-in-polygon");
            List<String> gcIds = new ArrayList<>();
            if (points != null) {
                for (GridConnection gc : em.c_gridConnections) {
                    if (gc.p_latitude == 0 && gc.p_longitude == 0) continue;
                    if (regionOfGc.containsKey(gc.p_gridConnectionID)) continue; // first region wins, stable order
                    if (GISUtil.isPointInPolygon(points, gc.p_latitude, gc.p_longitude)) {
                        gcIds.add(gc.p_gridConnectionID);
                        regionOfGc.put(gc.p_gridConnectionID, id);
                    }
                }
            }
            m.put("gridConnectionIds", gcIds);
            m.put("connectionCount", gcIds.size());
            out.add(m);
        }
        return out;
    }

    // Flat lat-first ring for a region, or null when the row carries no polygon or an unparseable one
    private static double[] regionRing(GIS_Object region) {
        if (region.p_GISRegion_coords == null || region.p_GISRegion_coords.isBlank()) { return null; }
        try {
            return GISBuilder.f_createGISObjectTokens(region.p_GISRegion_coords, region.p_GISObjectType);
        } catch (RuntimeException e) {
            return null; // malformed WKT: honest null for this one region
        }
    }

    /**
     * G3-U5 — the engine's own building outlines. Every {@link GIS_Building} carries the WKT the loader read
     * from the project database ({@code p_GISRegion_coords}); it is parsed here with the loader's OWN verbatim
     * {@code f_createGISObjectTokens}, so there is exactly one parser and one coordinate convention in the
     * codebase. That parser returns AnyLogic's flat lat-first array {@code [lat1, lon1, lat2, lon2, …]} — the
     * literal value {@code gisRegion.getPoints()} returns; the only thing done here is regrouping it into
     * {@code [[lat, lon], …]} pairs, which is presentation packaging, not a transform.
     *
     * <p>Buildings without a polygon are emitted with {@code polygon: null} rather than dropped: they still
     * carry their id, centroid and grid-connection ids, and silently losing a clickable object would be worse
     * than an honest null. A malformed WKT is reported the same way instead of taking the whole endpoint down.
     */
    /** De GIS-objecttypes die als LOSSE asset op de kaart horen - panden niet, die gaan via `buildings`. */
    private static final Set<OL_GISObjectType> ASSET_SHAPES = EnumSet.of(
            OL_GISObjectType.CHARGER, OL_GISObjectType.SOLARFARM, OL_GISObjectType.WINDFARM, OL_GISObjectType.BATTERY);

    private static List<GIS_Object> assetShapes(GridConnection gc) {
        // ELK aangehaakt GIS-object van een asset-soort met een leesbare omtrek, in de volgorde waarin de loader
        // ze aanhaakte (= de rijvolgorde van het databestand).
        List<GIS_Object> out = new ArrayList<>();
        for (GIS_Object obj : gc.c_connectedGISObjects) {
            if (obj.p_GISObjectType == null || !ASSET_SHAPES.contains(obj.p_GISObjectType)) continue;
            if (polygonRing(obj.p_GISRegion_coords, obj.p_GISObjectType) != null) out.add(obj);
        }
        return out;
    }

    private static List<Object> polygonRing(String wkt, OL_GISObjectType type) {
        // Dezelfde verbatim loader-parser als de pand-omtrekken hierboven, met dezelfde hergroepering naar
        // [[lat, lon], ...]. Het TYPE gaat mee omdat de parser er zelf op splitst (ANTI_LAYER voegt ringen samen,
        // de rest neemt de eerste). Geen WKT (of onleesbare WKT) levert null op - eerlijk leeg, niet verzonnen.
        if (wkt == null || wkt.isBlank()) return null;
        try {
            double[] pts = GISBuilder.f_createGISObjectTokens(wkt, type != null ? type : OL_GISObjectType.BUILDING);
            List<Object> ring = new ArrayList<>(pts.length / 2);
            for (int i = 0; i + 1 < pts.length; i += 2) ring.add(new double[] {pts[i], pts[i + 1]});
            return ring;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static List<Object> buildingPolygons(EnergyModel em) {
        List<Object> out = new ArrayList<>();
        for (GIS_Building b : em.pop_GIS_Buildings) {
            LinkedHashMap<String, Object> m = new LinkedHashMap<>();
            m.put("id", b.p_id);
            m.put("annotation", b.p_annotation);
            m.put("type", b.p_GISObjectType != null ? b.p_GISObjectType.toString() : null);
            m.put("lat", b.p_latitude);
            m.put("lon", b.p_longitude);
            m.put("roofSurfaceArea_m2", b.p_roofSurfaceArea_m2);
            List<Object> ring = null;
            if (b.p_GISRegion_coords != null && !b.p_GISRegion_coords.isBlank()) {
                try {
                    double[] pts = GISBuilder.f_createGISObjectTokens(b.p_GISRegion_coords, b.p_GISObjectType);
                    ring = new ArrayList<>(pts.length / 2);
                    for (int i = 0; i + 1 < pts.length; i += 2) {
                        ring.add(new double[] {pts[i], pts[i + 1]});
                    }
                } catch (RuntimeException e) {
                    ring = null; // malformed WKT: honest null for this one building, endpoint stays up
                }
            }
            m.put("polygon", ring);
            List<String> gcIds = new ArrayList<>();
            for (GridConnection gc : b.c_containedGridConnections) gcIds.add(gc.p_gridConnectionID);
            m.put("gridConnectionIds", gcIds); // the multi-GC picker's data path
            out.add(m);
        }
        return out;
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
            boolean modelWasReloaded = false;

            synchronized (s) {
                // 1. scenario select (applies that scenario's presets), if present
                Object scenarioObj = body.get("scenario");
                if (scenarioObj instanceof String scenario && !scenario.isBlank()) {
                    s.scenario = scenario;
                    if (!"Custom".equals(scenario)) {
                        if (s.residential) {
                            // Woonwijk: household presets apply in place on the live model (set-to-target effects).
                            s.catalog.applyScenario(s.em, scenario);
                        } else {
                            // Bedrijventerrein: the BP scenario physics is delta-based and f_setActive tail-appends, so it is
                            // ONLY faithful on a FRESH load (BusinessparkScenario:23-25). Reload the dataset, apply the scenario
                            // BEFORE the batched rapid run, then swap the session's model + rebuild its catalog against it.
                            EnergyModel fresh = sessions.createEnergyModel(s.dataset);
                            BusinessparkScenario.applyScenario(fresh, scenario, new LoaderRandom.Seeded(BP_SCENARIO_SEED));
                            s.em = fresh;
                            modelWasReloaded = true;   // een VERS model heeft nog geen doorrekening: zie stap 3
                            s.catalog = SliderCatalog.forProject(fresh, sessions.getDatasetSpec(s.dataset).getConfig());
                            s.appliedValues.clear(); // manual edits do not survive a fresh reload
                            s.companyBaselines.clear(); // G4-4: baselines belong to the model that was swapped out
                            // …and neither do capacity-sharing contracts: they lived on the OLD model's
                            // connections, which this fresh load just replaced. Dropping the list keeps
                            // /capacity-sharing honest instead of listing contracts nothing carries any more.
                            s.capacitySharingContracts.clear();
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
                // ...maar NOOIT overslaan als het model zojuist is vervangen. De scenario-tak van
                // Bedrijventerrein laadt een VERS model en dat heeft nog geen enkele doorrekening achter de rug;
                // /results zou er dan op stuk lopen (waargenomen: HTTP 500 en een leeg scherm). Woonwijk past
                // zijn scenario in het bestaande, al doorgerekende model toe en mag wel overslaan.
                if ("false".equals(queryParams(ex.getRequestURI()).get("recompute")) && !modelWasReloaded) {
                    Map<String, Object> applied = new LinkedHashMap<>();
                    applied.put("scenario", s.scenario);
                    applied.put("values", s.catalog.currentValues(s.em));
                    applied.put("ranges", s.catalog.currentRanges(s.em));
                    sendJson(ex, 200, mapper.writeValueAsString(applied));
                    return;
                }
                s.em.f_runRapidSimulation();
                sendJson(ex, 200, serializer.toJson(resultsPayload(s)));
            }
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    // ------------------------------------------------------------------ payload / session

    /** The {@code toUiJson} map + the echoed applied values + the live scenario/catalog values. */
    private Map<String, Object> resultsPayload(SimulationSession s) {
        Map<String, Object> payload = serializer.toUiMap(s.em, s.scenarioLabel());
        payload.put("scenario", s.scenario);
        payload.put("appliedValues", s.appliedValues);
        return payload;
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
