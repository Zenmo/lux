package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.server.ApiServerKt;
import energy.lux.service.SessionRegistry;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.inputs.InputCatalogFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * `GET /live/data` on a REAL model, over a real socket.
 *
 * <p>The reader and the stream have their own tests in {@code UIService} on hand-filled models. This test
 * proves what only a real model can: that ticks of the businesspark model come out of the SSE endpoint
 * with the values the engine wrote, and that the stream is gapless — the next event starts where the
 * previous one stopped.
 */
public class LiveDataStreamTest {

    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final ObjectMapper JSON = new ObjectMapper();

    private static EnergyModel energyModel;

    @BeforeAll
    static void loadAndRunBusinesspark() {
        SurveyProvider.assertFixture();
        energyModel = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
        energyModel.f_runRapidSimulation();
    }

    @Test
    void ticksStreamGaplesslyWithTheEngineValues() throws Exception {
        SimulationSession session = session();
        var server = ApiServerKt.createServer(
                new SessionRegistry(Collections.emptyList(), java.util.Map.of("businesspark", session)),
                0, ApiServerKt.getDefaultFallback());
        server.start();
        try {
            int port = server.port();
            put(port, "/live/start?dataset=businesspark", "");

            // At the default pace (5 s per simulated day) a day is 96 ticks; the ring buffer holds 672.
            List<String> payloads = readPayloads(port,
                    "scope=ENERGY_MODEL&direction=DELIVERY&direction=CONSUMPTION&direction=PRODUCTION&groupByEnergyCarrier=true",
                    96);
            put(port, "/live/pause?dataset=businesspark", "");

            List<Event> events = new ArrayList<>();
            for (String payload : payloads) {
                events.add(Event.parse(payload));
            }

            for (Event event : events) {
                assertEquals("ENERGY_MODEL", event.scope);
                assertEquals("PT15M", event.timeStep);
                assertTrue(event.series.size() >= 3, "delivery, consumption and production per carrier");
            }
            // Gapless: the next event starts one step after the previous one's last value.
            for (int i = 0; i + 1 < events.size(); i++) {
                Duration gap = Duration.between(events.get(i).timeStamp, events.get(i + 1).timeStamp);
                assertEquals(Duration.ofMinutes(15).multipliedBy(events.get(i).length()), gap);
            }

            // The streamed values are the engine's own datasets, newest first aligned at the end.
            assertSeriesEquals(events, "ELECTRICITY", "DELIVERY",
                    tail(energyModel.v_liveData.data_liveElectricityBalance_kW));
            assertSeriesEquals(events, "ELECTRICITY", "CONSUMPTION",
                    tail(energyModel.v_liveData.dsm_liveDemand_kW.get(OL_EnergyCarriers.ELECTRICITY)));
            assertSeriesEquals(events, "ELECTRICITY", "PRODUCTION",
                    tail(energyModel.v_liveData.dsm_liveSupply_kW.get(OL_EnergyCarriers.ELECTRICITY)));
        } finally {
            session.getLiveSimulation().pause();
            server.stop();
        }
    }

    private static void assertSeriesEquals(
            List<Event> events, String carrier, String direction, double[] engine) {
        List<Double> streamed = new ArrayList<>();
        for (Event event : events) {
            streamed.addAll(event.valuesOf(carrier, direction));
        }
        assertTrue(streamed.size() >= 96, "a day of ticks");
        List<Double> tail = new ArrayList<>();
        for (int i = engine.length - streamed.size(); i < engine.length; i++) {
            tail.add(engine[i]);
        }
        assertEquals(tail, streamed);
    }

    private static double[] tail(com.anylogic.engine.analysis.DataSet dataSet) {
        double[] out = new double[dataSet.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = dataSet.getY(i);
        }
        return out;
    }

    private static String put(int port, String path, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .PUT(HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json")
                .build();
        var response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());
        return response.body();
    }

    private static List<String> readPayloads(int port, String query, int wantValues) throws Exception {
        var collector = new SseCollector(wantValues);
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/live/data?dataset=businesspark&" + query))
                .header("Accept", "text/event-stream")
                .GET()
                .build();
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.fromLineSubscriber(collector));
        assertTrue(collector.done.await(5, TimeUnit.MINUTES), "timed out waiting for live data");
        return collector.payloads;
    }

    private static final class SseCollector implements Flow.Subscriber<String> {
        final List<String> payloads = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicInteger values = new AtomicInteger();
        final int wantValues;
        Flow.Subscription subscription;
        String event = "";

        SseCollector(int wantValues) {
            this.wantValues = wantValues;
        }

        @Override
        public void onSubscribe(Flow.Subscription subscription) {
            this.subscription = subscription;
            subscription.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(String line) {
            if (line.startsWith("event:")) {
                event = line.substring(6).trim();
            } else if (line.startsWith("data:") && event.equals("live-data")) {
                String payload = line.substring(5).trim();
                payloads.add(payload);
                try {
                    int n = 0;
                    for (JsonNode series : JSON.readTree(payload).get("timeSeries")) {
                        n += series.get("values_kW").size();
                    }
                    // Every series spans the same points; count the points, not the values.
                    int points = n / JSON.readTree(payload).get("timeSeries").size();
                    if (values.addAndGet(points) >= wantValues) {
                        subscription.cancel();
                        done.countDown();
                    }
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            } else if (line.isEmpty()) {
                event = "";
            }
        }

        @Override
        public void onError(Throwable throwable) {
            done.countDown();
        }

        @Override
        public void onComplete() {
            done.countDown();
        }
    }

    private record Event(String scope, Instant timeStamp, String timeStep, List<Series> series) {
        static Event parse(String payload) throws Exception {
            JsonNode node = JSON.readTree(payload);
            List<Series> series = new ArrayList<>();
            for (JsonNode s : node.get("timeSeries")) {
                List<Double> values = new ArrayList<>();
                for (JsonNode v : s.get("values_kW")) {
                    values.add(v.doubleValue());
                }
                series.add(new Series(
                        s.has("energyCarrier") && !s.get("energyCarrier").isNull()
                                ? s.get("energyCarrier").asString() : null,
                        s.has("direction") && !s.get("direction").isNull()
                                ? s.get("direction").asString() : null,
                        values));
            }
            return new Event(
                    node.get("scope").asString(),
                    Instant.parse(node.get("timeStamp").asString()),
                    node.get("timeStep").asString(),
                    series);
        }

        int length() {
            return series.get(0).values.size();
        }

        List<Double> valuesOf(String carrier, String direction) {
            return series.stream()
                    .filter(s -> carrier.equals(s.energyCarrier) && direction.equals(s.direction))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("no " + carrier + "/" + direction + " series"))
                    .values;
        }
    }

    private record Series(String energyCarrier, String direction, List<Double> values) {
    }

    private static SimulationSession session() {
        return new SimulationSession(
                energyModel,
                InputCatalogFactory.builder().project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(energyModel),
                "businesspark", "Bedrijventerrein");
    }
}
