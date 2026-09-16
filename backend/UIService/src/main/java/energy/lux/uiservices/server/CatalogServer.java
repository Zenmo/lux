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
import energy.lux.service.SessionRegistry;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/**
 * Dependency-free JSON API over the headless engine (docs/ui/ARCHITECTURE.md §2b), built on the JDK's
 * {@link com.sun.net.httpserver.HttpServer} — no web framework. It keeps a loaded {@link EnergyModel} in
 * memory per dataset and exposes a recompute loop:
 *
 * <ul>
 *   <li>{@code POST /values?dataset=...} — body {@code {scenarioUUID?, values?}}; applies a whole batch, runs ONE
 *       {@code f_runRapidSimulation}, returns the {@code toUiJson} payload + {@code appliedValues}</li>
 * </ul>
 *
 * <p>This is a legacy class. New endpoints should be added through the http4k server
 * ({@code energy.lux.server.ApiServer}).
 */
public final class CatalogServer {

    private final RapidRunSerializer serializer = new RapidRunSerializer();
    private final ObjectMapper mapper = new ObjectMapper();
    private final SessionRegistry sessions;
    private final int port;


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
        server.createContext("/values", this::handleValues);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        System.out.println("[CatalogServer] listening on http://localhost:" + port
                + "  (endpoints: /values"
                + " ; ?dataset=businesspark|woonwijk)");
    }

    // ------------------------------------------------------------------ handlers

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
                // 1. scenario select (applies that scenario's presets), if present. The interface picks a
                //    scenario by UUID; "Custom" is a pure interface state and is never posted, so there is no
                //    Custom branch here — a manual edit is what flips the session to Custom, in step 2.
                Object scenarioObj = body.get("scenarioUUID");
                if (scenarioObj instanceof String scenarioUUID && !scenarioUUID.isBlank()) {
                    I_Scenario selected = s.catalog.setScenarioManager().getScenarioByUUID(UUID.fromString(scenarioUUID));
                    if (selected == null) {
                        throw new IllegalArgumentException("Unknown scenarioUUID: " + scenarioUUID);
                    }
                    // The NAME still travels onwards: chart labels, the results deltas and the company radio all
                    // compare against it (CompanyMapper.scenarioRadioIndex), so the session keeps holding one.
                    s.scenario = selected.getScenarioNameDutch();
                    if (s.residential) {
                        s.customGcs.removeAll(s.em);
                        // Woonwijk: household presets apply in place on the live model (set-to-target effects).
                        s.catalog.applyScenarioByUUID(UUID.fromString(scenarioUUID), s.em);
                    } else {
                        // Bedrijventerrein: the scenario physics is delta-based and f_setActive tail-appends, so it is
                        // ONLY faithful on a FRESH load (chaining scenarios in one loaded model is not). Reload the
                        // dataset, apply the scenario BEFORE the batched rapid run, then swap the session's model +
                        // rebuild its catalog against it. The scenario is applied through the CURRENT catalog's
                        // manager onto the fresh model: a scenario reads the model it is handed, so it does not
                        // belong to either one, and the incoming UUID is the one THIS catalog handed out.
                        EnergyModel fresh = sessions.createEnergyModel(s.dataset);
                        s.catalog.applyScenarioByUUID(UUID.fromString(scenarioUUID), fresh);
                        s.em = fresh;
                        modelWasReloaded = true;
                        s.catalog = InputCatalog.forProject(fresh, sessions.getDatasetSpec(s.dataset).getConfig(), sessions.getDatasetSpec(s.dataset).getUserScenarioRepository());
                        s.appliedValues.clear(); // manual edits do not survive a fresh reload
                        s.companyBaselines.clear(); // G4-4: baselines belong to the model that was swapped out
                        // …and neither do capacity-sharing contracts: they lived on the OLD model's
                        // connections, which this fresh load just replaced. Dropping the list keeps
                        // /capacity-sharing honest instead of listing contracts nothing carries any more.
                        s.capacitySharingContracts.clear();
                        s.customGcs.forget();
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
