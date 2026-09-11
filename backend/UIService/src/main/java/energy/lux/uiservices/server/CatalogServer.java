package energy.lux.uiservices.server;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.*;
import energy.lux.engine.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.catalog.*;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.results.RapidRunSerializer;
import energy.lux.uiservices.scenarios.*;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.service.SessionRegistry;
import energy.lux.uiservices.scenarios.temporary.BusinessparkScenario;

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
        server.createContext("/capacity-sharing", this::handleCapacitySharing);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        System.out.println("[CatalogServer] listening on http://localhost:" + port
                + "  (endpoints: /catalog /values /capacity-sharing"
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
                            modelWasReloaded = true;
                            s.catalog = InputCatalog.forProject(fresh, sessions.getDatasetSpec(s.dataset).getConfig());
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
