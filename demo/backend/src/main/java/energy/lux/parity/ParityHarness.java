package energy.lux.parity;
import tools.jackson.databind.*;
import tools.jackson.databind.node.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.*;
import energy.lux.LUX_Demo_Model.businesspark.ProjectSettingsBuilder;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import energy.lux.uiservices.scenarios.I_Scenario;
import energy.lux.uiservices.scenarios.ScenarioManager;
import energy.lux.uiservices.engineinterfaces.electricity.households.HouseholdCookingSlider;
import energy.lux.uiservices.engineinterfaces.electricity.households.HouseholdPVSlider;
import energy.lux.uiservices.engineinterfaces.heat.HeatingSystemsUtil;
import energy.lux.loader.temporary.LoaderRandom;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * PHASE 2 parity harness (FABLE §6). Diffs a golden master (captured from AnyLogic by
 * {@code goldenmaster/DumpGoldenMaster.java}) against a headless run on the same config, across four levels:
 *
 * <ol>
 *   <li><b>Config parity</b> — GC count + creation order (id/class/active/parent) and grid-node tree, before the run.</li>
 *   <li><b>Trace parity</b> — per-scope full-sim ELECTRICITY balance series, {@code Double.doubleToLongBits}
 *       equality (bit-identical). Reports the FIRST divergent timestep with a drill-down (scope -> index -> values).</li>
 *   <li><b>Aggregate parity</b> — every KPI per scope, bit-identical (fall back to ulp only with a documented grant).</li>
 *   <li><b>Balance integrity</b> — recompute the 1e-6 MWh closure ourselves and FAIL on it (the engine only warns).</li>
 * </ol>
 *
 * <p><b>Schema self-containment (2026-07-09).</b> The harness builds its OWN headless document in the exact
 * golden schema ({@link #buildHeadlessDoc}: {@code {config, results:{model, gridConnections[]}}}) — a 1:1 mirror
 * of {@code DumpGoldenMaster.appendScope}. It deliberately does NOT route through
 * {@code RapidRunSerializer.toJson}, whose top-level shape ({@code {model, gridConnections}} with no {@code
 * config}/{@code results} envelope) is a UI/API concern that diverged from the golden schema — diffing against it
 * silently skipped every scope and made the self-diff a hollow PASS. Keeping the parity document here also
 * decouples parity from the (UI-session-owned) serializer.
 *
 * <p><b>{@code --anchors-only}.</b> For the merge gate the only outputs that matter are the totals and the
 * balance closure; the ~500 MB parity document is what makes a run expensive in MEMORY. The flag prints the
 * totals and stops — same loader, same scenario apply, same {@code f_runRapidSimulation}, so the numbers are
 * bit-identical to a full run (verified on both projects). Measured 2026-07-25, JDK 25, one run each:
 *
 * <table>
 *   <caption>full run vs --anchors-only, scenario "Huidige situatie"</caption>
 *   <tr><th></th><th>wall clock</th><th>heap floor</th><th>artifact written</th></tr>
 *   <tr><td>BUSINESSPARK, full</td><td>15.1 s</td><td>—</td><td>158 280 629 B</td></tr>
 *   <tr><td>BUSINESSPARK, --anchors-only</td><td>13.4 s</td><td>fits 3 GB (0.52 GB in use)</td><td>none</td></tr>
 *   <tr><td>WOONWIJK, full</td><td>46.3 s</td><td>6 GB — OOM at 4 GB</td><td>524 356 944 B</td></tr>
 *   <tr><td>WOONWIJK, --anchors-only</td><td>41.6 s</td><td>fits 2 GB (1.84 GB in use)</td><td>none</td></tr>
 * </table>
 *
 * <p><b>Read that honestly: the flag buys memory, not time.</b> Both projects together go 61.4 s → 55.0 s,
 * about 10 % — the cost is the model build and the simulated year, not the document. What does change is the
 * heap floor: 6 GB → 2 GB, which is what lifts the marathon's RAM mutex from 2 concurrent anchor-gated
 * sessions to 4+. The flag also writes nothing at all, so a gate run no longer touches {@code spike/}.
 *
 * <p>The golden master and the pinned-randomness manifest do not exist until Gate G0.3; until then {@code main}
 * runs a self-diff (headless vs its own document) that now walks the REAL config + result scopes (see the
 * coverage counters in the report summary — a 0 there flags a hollow pass). Serial mode only (parity requires
 * serial — FABLE §4 capacity-sharing race).
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class ParityHarness {

    private static final double BALANCE_TOLERANCE_MWh = 1e-6;
    private final ObjectMapper mapper = new ObjectMapper();

    public static final class Report {
        public final List<String> configDiffs = new ArrayList<>();
        public final List<String> traceDiffs = new ArrayList<>();
        public final List<String> aggregateDiffs = new ArrayList<>();
        public String balanceIntegrity = "not-checked";
        // Coverage counters: how much was actually diffed. A PASS with scopesCompared==0 is a hollow pass
        // (schema mismatch) — surfaced in the summary so it can never masquerade as a real green.
        public int scopesCompared = 0;
        public int kpiFieldsCompared = 0;
        public int seriesCompared = 0;
        public long seriesSamplesCompared = 0;

        public boolean pass() { return configDiffs.isEmpty() && traceDiffs.isEmpty() && aggregateDiffs.isEmpty(); }

        public String summary() {
            return String.format("config: %s | trace: %s | aggregate: %s | balance: %s | coverage: %d scopes, %d kpis, %d series (%d samples)",
                    configDiffs.isEmpty() ? "OK" : configDiffs.size() + " diffs",
                    traceDiffs.isEmpty() ? "OK" : traceDiffs.size() + " diffs",
                    aggregateDiffs.isEmpty() ? "OK" : aggregateDiffs.size() + " diffs",
                    balanceIntegrity, scopesCompared, kpiFieldsCompared, seriesCompared, seriesSamplesCompared);
        }
    }

    // ================================================================ headless document (golden schema)

    /**
     * Build the headless run as a document in the EXACT schema {@code DumpGoldenMaster} emits, so the diff is
     * 1:1: {@code {config:{gridConnections[],gridNodes[]}, results:{model, gridConnections[]}}}. Iterates
     * {@code em.c_gridConnections} (active GCs, creation order) — identical to both the golden dump and the
     * serializer, so counts + order line up.
     */
    public ObjectNode buildHeadlessDoc(EnergyModel em) {
        ObjectNode root = mapper.createObjectNode();
        root.put("engineVersion", "zero-headless-phase2");

        // ---- config parity: GC creation order + assets, grid-node tree ----
        ObjectNode config = root.putObject("config");
        ArrayNode gcCfg = config.putArray("gridConnections");
        for (GridConnection gc : em.c_gridConnections) {
            ObjectNode c = gcCfg.addObject();
            c.put("id", gc.p_gridConnectionID);
            c.put("class", gc.getClass().getSimpleName());
            c.put("active", gc.v_isActive);
            c.put("parentNodeElectricID", gc.p_parentNodeElectricID);
            c.put("ownerID", gc.p_ownerID);
            c.put("nAssets", gc.c_energyAssets.size());
        }
        ArrayNode gnCfg = config.putArray("gridNodes");
        for (GridNode gn : em.pop_gridNodes) {
            ObjectNode c = gnCfg.addObject();
            c.put("id", gn.p_gridNodeID);
            c.put("type", String.valueOf(gn.p_nodeType));
            c.put("parent", gn.p_parentNodeID);
            putNum(c, "capacity_kW", gn.p_capacity_kW);
        }

        // ---- results: model scope + every GC (energyCoops are 0 for the demos; add here if needed) ----
        ObjectNode results = root.putObject("results");
        results.set("model", scopeNode("ENERGYMODEL", null, em.getRapidRunData()));
        ArrayNode gcRes = results.putArray("gridConnections");
        for (GridConnection gc : em.c_gridConnections) {
            gcRes.add(scopeNode("GRIDCONNECTION", gc.p_gridConnectionID, gc.getRapidRunData()));
        }
        return root;
    }

    /** One results scope {scope,id?,kpis{11},electricityBalance{...}} — mirrors DumpGoldenMaster.appendScope 1:1. */
    private ObjectNode scopeNode(String scope, String id, J_RapidRunData r) {
        ObjectNode s = mapper.createObjectNode();
        s.put("scope", scope);
        if (id != null) s.put("id", id);
        if (r == null) { s.putNull("rapidRunData"); return s; }
        ObjectNode k = s.putObject("kpis");
        putNum(k, "totalEnergyProduced_MWh", r.getTotalEnergyProduced_MWh());
        putNum(k, "totalEnergyConsumed_MWh", r.getTotalEnergyConsumed_MWh());
        putNum(k, "totalEnergyImport_MWh", r.getTotalEnergyImport_MWh());
        putNum(k, "totalEnergyExport_MWh", r.getTotalEnergyExport_MWh());
        putNum(k, "totalEnergyCurtailed_MWh", r.getTotalEnergyCurtailed_MWh());
        putNum(k, "totalEnergySelfConsumed_MWh", r.getTotalEnergySelfConsumed_MWh());
        putNum(k, "totalElectricityProduced_MWh", r.getTotalElectricityProduced_MWh());
        putNum(k, "totalElectricityConsumed_MWh", r.getTotalElectricityConsumed_MWh());
        putNum(k, "totalElectricitySelfConsumed_MWh", r.getTotalElectricitySelfConsumed_MWh());
        putNum(k, "peakDelivery_kW", r.getPeakDelivery_kW());
        putNum(k, "peakFeedin_kW", r.getPeakFeedin_kW());
        // Per-carrier balance series: ELECTRICITY today, plus HEAT/METHANE/HYDROGEN once the heat/gas path is
        // active. RAW values for bit-identical diffing. Iterates the active carriers (J_AccumulatorMap.keySet()
        // = EnumSet -> deterministic ordinal order); the harness matches carriers by name so order is not load-
        // bearing. 1:1 with DumpGoldenMaster.appendScope.
        ObjectNode cb = s.putObject("carrierBalances");
        for (OL_EnergyCarriers carrier : r.am_totalBalanceAccumulators_kW.keySet()) {
            ZeroAccumulator bal = r.am_totalBalanceAccumulators_kW.get(carrier);
            if (bal == null) continue;
            ObjectNode cbn = cb.putObject(carrier.name());
            putNum(cbn, "signalResolution_h", bal.getSignalResolution_h());
            double[] ts = bal.getTimeSeries_kW();
            cbn.put("length", ts == null ? 0 : ts.length);
            putNum(cbn, "integral_MWh", bal.getIntegral_MWh());
            ArrayNode vals = cbn.putArray("values_kW");
            if (ts != null) for (double v : ts) { if (Double.isFinite(v)) vals.add(v); else vals.addNull(); }
        }
        return s;
    }

    /** RAW double, but non-finite (NaN/Infinity) -> JSON null — the same rule both golden and serializer apply. */
    private static void putNum(ObjectNode o, String key, double v) {
        if (Double.isFinite(v)) o.put(key, v); else o.putNull(key);
    }

    // ================================================================ diff (levels 1-3)

    /** Levels 1-3: diff two documents sharing the {config, results} schema. */
    public Report compare(JsonNode golden, JsonNode headless) {
        Report r = new Report();
        compareConfig(golden.path("config"), headless.path("config"), r);
        // model scope
        compareScope(golden.at("/results/model"), headless.at("/results/model"), "model", r);
        // GC scopes matched by id
        compareScopeArray(golden.at("/results/gridConnections"), headless.at("/results/gridConnections"), r);
        return r;
    }

    private void compareConfig(JsonNode g, JsonNode h, Report r) {
        // gridConnections: count + creation order (id/class/active/parent) — order is load-bearing.
        JsonNode gcg = g.path("gridConnections"), gch = h.path("gridConnections");
        if (gcg.size() != gch.size()) {
            r.configDiffs.add("gridConnection count: golden=" + gcg.size() + " headless=" + gch.size());
        }
        int n = Math.min(gcg.size(), gch.size());
        for (int i = 0; i < n; i++) {
            JsonNode a = gcg.get(i), b = gch.get(i);
            for (String f : new String[]{"id", "class", "active", "parentNodeElectricID"}) {
                if (!a.path(f).asText("").equals(b.path(f).asText(""))) {
                    r.configDiffs.add("gridConnection[" + i + "]." + f + ": golden=" + a.path(f) + " headless=" + b.path(f)
                            + " (creation-order mismatch is load-bearing!)");
                }
            }
        }
        // gridNodes: count + tree shape (id/type/parent/capacity). Present in the schema; diffed for node-tree parity.
        JsonNode gng = g.path("gridNodes"), gnh = h.path("gridNodes");
        if (gng.isArray() && gnh.isArray()) {
            if (gng.size() != gnh.size()) {
                r.configDiffs.add("gridNode count: golden=" + gng.size() + " headless=" + gnh.size());
            }
            int m = Math.min(gng.size(), gnh.size());
            for (int i = 0; i < m; i++) {
                JsonNode a = gng.get(i), b = gnh.get(i);
                for (String f : new String[]{"id", "type", "parent", "capacity_kW"}) {
                    if (!a.path(f).asText("").equals(b.path(f).asText(""))) {
                        r.configDiffs.add("gridNode[" + i + "]." + f + ": golden=" + a.path(f) + " headless=" + b.path(f));
                    }
                }
            }
        }
    }

    private void compareScopeArray(JsonNode g, JsonNode h, Report r) {
        // match by id (creation order should already agree via config parity)
        for (JsonNode gs : g) {
            String id = gs.path("id").asText();
            JsonNode hs = null;
            for (JsonNode c : h) if (c.path("id").asText().equals(id)) { hs = c; break; }
            if (hs == null) { r.aggregateDiffs.add("GC " + id + " missing in headless"); continue; }
            compareScope(gs, hs, "GC[" + id + "]", r);
        }
    }

    private void compareScope(JsonNode g, JsonNode h, String label, Report r) {
        if (g.isMissingNode() || h.isMissingNode()) return;
        r.scopesCompared++;
        // aggregate: KPIs, bit-identical. Iterate GOLDEN's field names (headless must be a superset).
        JsonNode gk = g.path("kpis"), hk = h.path("kpis");
        gk.propertyNames().forEach(k -> {
            r.kpiFieldsCompared++;
            double gv = gk.path(k).asDouble(Double.NaN), hv = hk.path(k).asDouble(Double.NaN);
            if (!bitsEqual(gv, hv)) {
                r.aggregateDiffs.add(label + ".kpis." + k + ": golden=" + gv + " headless=" + hv
                        + " (Δ=" + (hv - gv) + ")");
            }
        });
        // trace: per-carrier balance series, bit-identical, report FIRST divergence per carrier. Iterate golden's
        // carriers (headless must be a superset); a carrier present in golden but missing headless is a diff.
        JsonNode gcb = g.path("carrierBalances"), hcb = h.path("carrierBalances");
        if (gcb.isObject()) {
            List<String> carriers = new ArrayList<>();
            carriers.addAll(gcb.propertyNames());
            for (String carrier : carriers) {
                JsonNode ga = gcb.path(carrier).path("values_kW");
                JsonNode ha = hcb.path(carrier).path("values_kW");
                if (!ha.isArray()) { r.traceDiffs.add(label + "." + carrier + ": carrier missing in headless"); continue; }
                if (!ga.isArray()) continue;
                if (ga.size() != ha.size()) {
                    r.traceDiffs.add(label + "." + carrier + " length: golden=" + ga.size() + " headless=" + ha.size());
                    continue;
                }
                r.seriesCompared++;
                r.seriesSamplesCompared += ga.size();
                for (int i = 0; i < ga.size(); i++) {
                    if (!bitsEqual(ga.get(i).asDouble(), ha.get(i).asDouble())) {
                        double step_h = hcb.path(carrier).path("signalResolution_h").asDouble(0.25);
                        r.traceDiffs.add(label + "." + carrier + ": FIRST divergent step " + i + " (t=" + (i * step_h)
                                + " h): golden=" + ga.get(i).asDouble() + " headless=" + ha.get(i).asDouble());
                        break; // one divergence is enough — bisect from here
                    }
                }
            }
        }
    }

    /** Level 4: recompute the balance closure and FAIL on it (engine only warns). Mirrors the engine's own
     *  {@code f_performEnergyBalanceCheck} (EnergyModel:1207): closure = import + produced -
     *  (export + consumed + total-delta-stored), where total-delta-stored = battery + thermal. The thermal term
     *  (heat held in J_EAStorageHeat assets, which J_EABuilding extends) is 0 for electricity-only runs but
     *  non-zero once houses have heat (end-of-year building thermal mass, ~11 MWh for Woonwijk). We assert the
     *  engine's OWN {@code v_totalDeltaStoredEnergy_MWh} (exposed as a field) so the harness and the engine
     *  check the identical number. */
    public String checkBalanceIntegrity(EnergyModel em) {
        double closure = em.v_totalEnergyImport_MWh + em.v_totalEnergyProduced_MWh
                - (em.v_totalEnergyExport_MWh + em.v_totalEnergyConsumed_MWh + em.v_totalDeltaStoredEnergy_MWh);
        boolean ok = Math.abs(closure) <= BALANCE_TOLERANCE_MWh;
        return (ok ? "OK" : "FAIL") + String.format(" (closure=%.3e MWh, tol=%.0e)", closure, BALANCE_TOLERANCE_MWh);
    }

    private static boolean bitsEqual(double a, double b) {
        if (Double.isNaN(a) && Double.isNaN(b)) return true;
        return Double.doubleToLongBits(a) == Double.doubleToLongBits(b);
    }

    /**
     * Apply a scenario by its canonical UI NAME. The harness is name-keyed (goldens carry a name tag) while the
     * scenario manager is UUID-keyed, so the project's scenario list is what bridges the two. An unknown name THROWS for
     * the same reason {@link #normalizeScenario} does: a silent no-op turns this into a wrong-measurement machine.
     */
    private static EnergyModel applyNamedScenario(EnergyModel em, ProjectSettings projectData, String scenario) {
        InputCatalog catalog = InputCatalogFactory.builder().project(projectData).build().createInputCatalog(em);
        ScenarioManager scenarioManager = catalog.scenarios();
        I_Scenario picked = null;
        for (I_Scenario candidate : scenarioManager.getScenarios()) {
            if (candidate.getScenarioNameDutch().equals(scenario)) {
                picked = candidate;
                break;
            }
        }
        if (picked == null) throw new IllegalArgumentException("Project serves no scenario named: " + scenario);
        return scenarioManager.applyScenarioByUUID(picked.getScenarioUUID(), em);
    }

    /** Canonical scenario names as the UI radio (and the project's scenario classes) know them. */
    private static final java.util.Set<String> CANONICAL_SCENARIOS = java.util.Set.of(
            "Huidige situatie", "2030: Netcongestie", "2030: Oplossing",
            "Toekomstplannen", "Buurtbatterij", "Waterstof", "Custom");

    /**
     * Map a golden's {@code inputs.scenario} (the capture file tag, e.g. "RESIDENTIAL_2030_Netcongestie" —
     * see CaptureAllScenarios.f_scenarioFileTag: "Huidige situatie"->"Huidige", ": "/" "->"_") back to the
     * canonical UI radio name the scenario appliers key on. Already-canonical names pass through unchanged.
     * Unknown names THROW: a silent no-op turns the harness into a wrong-measurement machine.
     */
    static String normalizeScenario(String raw) {
        if (raw == null || raw.isBlank()) return "Huidige situatie";
        String s = raw.trim();
        if (CANONICAL_SCENARIOS.contains(s)) return s;
        // strip the project label prefix the dump name carries
        String tag = s.replaceFirst("^(RESIDENTIAL|BUSINESSPARK)_", "");
        switch (tag) {
            case "Huidige":            return "Huidige situatie";
            case "2030_Netcongestie":  return "2030: Netcongestie";
            case "2030_Oplossing":     return "2030: Oplossing";
            case "Toekomstplannen":    return "Toekomstplannen";
            case "Buurtbatterij":      return "Buurtbatterij";
            case "Waterstof":          return "Waterstof";
            case "Custom":             return "Custom";
            default:
                throw new IllegalArgumentException("Unknown scenario name '" + raw
                        + "' (not a canonical UI name and not a recognized capture file tag). "
                        + "Refusing to run: an unrecognized scenario would silently measure the wrong baseline.");
        }
    }

    /**
     * Build the model for {@code config}, apply the scenario presets, and run the full year — the exact code path
     * the anchors are measured on. Lifted verbatim out of {@link #main} (2026-07-25, marathon plan 0.2) so the
     * JUnit anchor gate ({@code energy.lux.parity.AnchorTest}) measures the SAME path as the CLI instead of a
     * look-alike copy. No line of the body changed; only the trailing {@code return em;} is new.
     *
     * <p>The dataset comes from {@code config.dataPath()}. To replay a golden against a different snapshot,
     * hand in a config with that path set.
     *
     * @param poolOverride company-electricity pool from a golden's inputs block, or {@code null} for the
     *                     committed demo default
     */
    public static EnergyModel buildAndRun(ProjectSettings config, boolean isResidential, String scenario, Double poolOverride) {
        var projectBuilder = config.toBuilder();
        if (poolOverride != null) {
            projectBuilder.total_electricity_consumption_companies_kWh_p_yr(poolOverride);
        }
        ProjectSettings projectData = projectBuilder.build();
        Loader loader = Loader.builder().project(projectData).user(User.builder().build())
                .db(isResidential ? new energy.lux.LUX_Demo_Model.woonwijk.DataReaderWoonwijk() : new energy.lux.LUX_Demo_Model.businesspark.DataReaderBusinesspark())
                .zormCompanyBuilder(new energy.lux.LUX_Demo_Model.businesspark.ZormCompanyBuilderBusinesspark())
                .build();
        EnergyModel em = loader.loadAndBuild();

        // --- RESIDENTIAL "Huidige situatie" scenario presets (f_setSliderPresets_Demo_Woonwijk order:
        // dakzon/PV 20% -> elektrisch koken 30% -> elektrische warmtepomp 20%). Applied AFTER loadAndBuild and
        // BEFORE the run, only for the woonwijk project, so the headless base matches the AnyLogic
        // RESIDENTIAL_Huidige golden. The cooking preset draws from a fixed-seed LoaderRandom: the COUNT of
        // electric-cooking houses is aggregate-faithful, but WHICH houses flip is NOT AnyLogic-bit-identical
        // (LoaderRandom parity note) — for bit-exact cooking parity the captured RNG manifest must be replayed.
        // Only "Huidige situatie" runs this proven byte-identical inline path (RESIDENTIAL_Huidige = 17251.44);
        // the 2030 scenarios route through the shared InputCatalog below.
        if (isResidential && scenario.equals("Huidige situatie")) {
            LoaderRandom presetRng = new LoaderRandom.Seeded(20240701L);
            List<GCHouse> houses = new ArrayList<>(em.Houses);

            // 1) dakzon 20% — geordende PV-huizen (zonder-PV eerst, dan met-PV), net als ElectricityInputs.buildOrderedPVHouses.
            List<GCHouse> housesWithoutPV = houses.stream()
                    .filter(gc -> !gc.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.pvProductionElectric_kW))
                    .collect(Collectors.toList());
            List<GCHouse> orderedPVHouses = new ArrayList<>(housesWithoutPV);
            List<GCHouse> housesWithPV = new ArrayList<>(houses);
            housesWithPV.removeAll(housesWithoutPV);
            orderedPVHouses.addAll(housesWithPV);
            HouseholdPVSlider.setPVSystemHouses(em, 20, houses, orderedPVHouses);
            em.f_updateActiveAssetsMetaData();

            // 2) elektrisch koken 30% (RNG-selectie, aggregaat-faithful).
            HouseholdCookingSlider.setElectricCooking(em, 30, houses, presetRng);
            em.f_updateActiveAssetsMetaData();

            // 3) elektrische warmtepomp 20% — geordende warmte-huizen (zonder-HP eerst, dan met-HP) per
            // f_initialHeatingSystemsOrder (Zero_Interface:526).
            List<GCHouse> housesWithoutHP = houses.stream()
                    .filter(gc -> gc.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP)
                    .collect(Collectors.toList());
            List<GridConnection> orderedHeatingHouses = new ArrayList<GridConnection>(housesWithoutHP);
            List<GCHouse> housesWithHP = new ArrayList<>(houses);
            housesWithHP.removeAll(housesWithoutHP);
            orderedHeatingHouses.addAll(housesWithHP);
            HeatingSystemsUtil.setHeatingSystems(em, new ArrayList<GridConnection>(houses), orderedHeatingHouses, OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, 20);
            em.f_updateActiveAssetsMetaData();
        } else if (isResidential) {
            // RESIDENTIAL 2030 scenarios ("2030: Netcongestie" / "2030: Oplossing") through the shared catalog —
            // the same source of truth RunWoonwijkScenarios uses.
            //
            // ==> THESE TWO SCENARIOS ARE CURRENTLY INCOMPLETE. <==
            // A scenario is two things: preset percentages pushed into the inputs (dakzon 50 % / thuisbatterij
            // 0|100 % / e-koken 40 % / warmtepomp 60 % / prive-EV 30 %) and the buurtbatterij B1/B2/B3 activation.
            // InputCatalog.applyScenario does only the SECOND — the preset half hung off the old per-slider
            // definitions and has not been rebuilt yet. So a 2030 run here currently measures the LOADER BASELINE
            // plus the battery activation, NOT the 2030 slider mix, and its numbers are not comparable with the
            // 07-14 goldens. "Huidige situatie" (the branch above) is unaffected and stays the anchor path.
            // (Pre-existing on top of that, and unrelated: cooking/EV house-selection is aggregate-faithful, not
            // AnyLogic-bit-identical — LoaderRandom != AnyLogic stream.)
            em = applyNamedScenario(em, projectData, scenario);
            em.f_updateActiveAssetsMetaData();
        } else {
            // BUSINESSPARK Current<->Future scenario apply (Milestone A). Runs on the freshly-loaded model, before
            // the run, through the SAME ScenarioManager the server uses — the project's own scenario classes are
            // the one definition of what a scenario does. Default "Huidige situatie" re-applies Current (a faithful
            // idempotent no-op) and leaves GB1 + Electrolyser1 paused as loaded, so this stays byte-identical to
            // the pre-scenario BP baseline.
            em = applyNamedScenario(em, projectData, scenario);
        }

        em.f_runRapidSimulation();
        return em;
    }

    // ------------------------------------------------------------------ CLI

    public static void main(String[] args) throws Exception {
        // --anchors-only: print the anchor totals + the balance closure and STOP, skipping the headless
        // parity document (buildHeadlessDoc + the pretty-printed write, ~500 MB of JSON for a full year of
        // per-GC series). Nothing else changes: same loader, same scenario apply, same run — so the totals
        // are the same numbers, they just cost a fraction of the heap and the time. Measured 2026-07-25 —
        // see the flag's effect table in the class javadoc. The flag may sit anywhere among the arguments;
        // it is peeled off here so the positional arguments below keep their meaning.
        boolean anchorsOnly = false;
        {
            List<String> positional = new ArrayList<>();
            for (String a : args) {
                if (a.equals("--anchors-only")) anchorsOnly = true;
                else positional.add(a);
            }
            args = positional.toArray(new String[0]);
        }

        // optional: golden/<scenario>.json. "-"/""/"NONE" mean "no golden" (a sentinel the runner passes so the
        // trailing project/outDir args keep their positions regardless of PowerShell's empty-arg handling).
        String goldenArg = args.length > 0 ? args[0].trim() : "";
        String goldenPath = (goldenArg.isBlank() || goldenArg.equals("-") || goldenArg.equalsIgnoreCase("NONE")) ? null : goldenArg;
        // args[1] selects the project (default businesspark); "residential"/"woonwijk" -> Demo_Woonwijk.
        // This is what makes the harness ready to diff the RESIDENTIAL_Huidige golden master once captured.
        String project = args.length > 1 ? args[1] : "businesspark";
        String outDir = args.length > 2 ? args[2] : "demo/backend/out";
        // args[3] selects the BUSINESSPARK scenario (ignored for residential). Default "Huidige situatie" so the
        // captured BUSINESSPARK_Huidige golden keeps matching: Huidige -> applyCurrent (idempotent no-op on a
        // Current-loaded model) + GB1/Electrolyser1 stay paused == today's baseline. Others:
        // "Toekomstplannen" / "Buurtbatterij" / "Waterstof".
        String scenarioArg = (args.length > 3 && !args[3].isBlank()) ? args[3] : "Huidige situatie";
        boolean isResidential = project.equalsIgnoreCase("residential") || project.equalsIgnoreCase("woonwijk");
        ProjectSettings config = isResidential
                ? energy.lux.LUX_Demo_Model.woonwijk.ProjectSettingsBuilder.getProjectSettings()
                : ProjectSettingsBuilder.getProjectSettings();
        ParityHarness harness = new ParityHarness();

        // Read the golden EARLY (before building the loader) so its self-documenting "inputs" block can DRIVE the
        // headless run: (a) the company-electricity pool becomes a faithful data-read instead of the committed
        // demo-fit; (b) the scenario is taken from the golden itself when it records one. Pre-self-documenting
        // goldens (BUSINESSPARK_Huidige / RESIDENTIAL_Huidige, captured before the inputs block) carry neither, so
        // poolOverride stays null (committed default -> byte-identical) and the scenario falls back to args/default.
        JsonNode golden = null;
        Double poolOverride = null;
        String goldenScenario = null;
        if (goldenPath != null && Files.exists(Path.of(goldenPath))) {
            golden = harness.mapper.readTree(Files.readString(Path.of(goldenPath)));
            JsonNode poolNode = golden.at("/inputs/projectData/total_electricity_consumption_companies_kWh_p_yr");
            if (poolNode.isNumber()) poolOverride = poolNode.asDouble();
            JsonNode scNode = golden.at("/inputs/scenario");
            if (scNode.isTextual() && !scNode.asText().isBlank()) goldenScenario = scNode.asText();
        }
        // BUSINESSPARK inputs-recording quirk (proven 2026-07-14): the capture instrumentation records the RAW
        // .alp DefaultValue (1.0E7) for the company-electricity pool, NOT the live value of the manual UI
        // override the demo actually runs with (17_023_789 — the committed demo-baseline, recovered 07-11).
        // Proof: the 14-07 BP goldens record 1.0E7 yet their results are bit-identical to the 07-10 capture
        // (consumed 47874.66960310918) — using the recorded value made headless consumed drop 47786.55 -> 40763.97,
        // measuring the wrong baseline. A recorded value EXACTLY equal to the raw default carries no information
        // -> treat as unrecorded (fall back to the committed fit) and say so out loud.
        // TODO(capture-instrumentation): make the inputs recorder read the LIVE param, then delete this guard.
        boolean isResidentialEarly = (args.length > 1 ? args[1] : "businesspark").equalsIgnoreCase("residential")
                || (args.length > 1 ? args[1] : "businesspark").equalsIgnoreCase("woonwijk");
        if (poolOverride != null && poolOverride == 1.0E7 && !isResidentialEarly) {
            System.out.println("WARNING: golden records company-pool 1.0E7 = the raw .alp default (the recorder "
                    + "reads the static default, not the live UI override) -> IGNORED; using the committed "
                    + "demo-baseline 17_023_789. Fix the capture instrumentation's inputs recording.");
            poolOverride = null;
        }
        // A golden that records its own scenario overrides the CLI arg (self-documenting golden is authoritative).
        // The golden records the capture FILE TAG (CaptureAllScenarios.f_scenarioFileTag: "RESIDENTIAL_2030_Netcongestie");
        // the catalog keys on the UI radio name ("2030: Netcongestie") — normalize, and FAIL FAST on an unknown name.
        // (Before this normalization applyScenario silently no-opped on tag names: both 2030 goldens measured the
        // bare no-preset baseline — consumed 17380.15595438114 twice, bit-identical. A harness must never do that.)
        String scenario = normalizeScenario(goldenScenario != null ? goldenScenario : scenarioArg);

        EnergyModel em = buildAndRun(config, isResidential, scenario, poolOverride);

        if (anchorsOnly) {
            if (golden != null) {
                System.out.println("WARNING: a golden master was supplied but --anchors-only skips the diff. "
                        + "Only the totals and the balance closure below are checked.");
            }
            System.out.println("=== ANCHORS ONLY (parity document NOT built) ===");
            System.out.println("project: " + project + "   scenario applied: " + scenario
                    + (goldenScenario != null ? " (from golden inputs.scenario)" : " (from CLI arg / default)"));
            System.out.println("gridConnections = " + em.c_gridConnections.size()
                    + "   energyAssets = " + em.c_energyAssets.size());
            System.out.println("totalEnergyConsumed_MWh    = " + em.v_totalEnergyConsumed_MWh);
            System.out.println("totalEnergyProduced_MWh    = " + em.v_totalEnergyProduced_MWh);
            System.out.println("totalEnergyImport_MWh      = " + em.v_totalEnergyImport_MWh);
            System.out.println("totalEnergyExport_MWh      = " + em.v_totalEnergyExport_MWh);
            System.out.println("totalDeltaStoredEnergy_MWh = " + em.v_totalDeltaStoredEnergy_MWh);
            String balance = harness.checkBalanceIntegrity(em);
            System.out.println("balance: " + balance);
            System.out.printf("heap in use at exit: %.2f GB (max %.2f GB)%n",
                    (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1073741824.0,
                    Runtime.getRuntime().maxMemory() / 1073741824.0);
            boolean anchorsPass = balance.startsWith("OK");
            System.out.println(anchorsPass ? "PARITY: PASS (anchors only)" : "PARITY: FAIL (anchors only)");
            if (!anchorsPass) System.exit(1);
            return;
        }

        ObjectNode headless = harness.buildHeadlessDoc(em);

        // Always write the headless doc in golden schema — this is EXACTLY what golden/<scenario>.json must match,
        // so it doubles as the reference schema for the AnyLogic-side capture and as an offline-diff artifact.
        try {
            Files.createDirectories(Path.of(outDir));
            Path headlessOut = Path.of(outDir, "parity_headless_" + project + ".json");
            Files.writeString(headlessOut, harness.mapper.writerWithDefaultPrettyPrinter().writeValueAsString(headless));
            System.out.println("Wrote headless golden-schema doc: " + headlessOut.toAbsolutePath());
        } catch (Exception e) {
            System.out.println("(could not write headless doc: " + e + ")"); // non-fatal — it's a debug artifact
        }

        Report report;
        if (golden != null) {
            System.out.println("Diffing headless vs golden master: " + goldenPath);
            report = harness.compare(golden, headless);
        } else {
            System.out.println("No golden master supplied — running SELF-DIFF (now NON-vacuous: real config + result scopes).");
            report = harness.compare(headless, headless);
        }
        report.balanceIntegrity = harness.checkBalanceIntegrity(em);

        System.out.println("=== PARITY REPORT ===");
        // Provenance (cijfers-eerst honesty): which scenario was applied, and whether the company-electricity
        // pool was a faithful data-read from the golden or the committed demo default.
        System.out.println("scenario applied: " + scenario
                + (goldenScenario != null ? " (from golden inputs.scenario)" : " (from CLI arg / default)"));
        System.out.println("company-electricity pool: " + (poolOverride != null
                ? poolOverride + " kWh (DATA-READ from golden inputs.projectData)"
                : "committed demo default (golden has no inputs block, or no golden supplied)"));
        System.out.println(report.summary());
        report.configDiffs.forEach(d -> System.out.println("  [config]    " + d));
        report.traceDiffs.stream().limit(20).forEach(d -> System.out.println("  [trace]     " + d));
        report.aggregateDiffs.stream().limit(40).forEach(d -> System.out.println("  [aggregate] " + d));
        // A hollow pass guard: self/golden diff that compared nothing is not a real green.
        boolean covered = report.scopesCompared > 0;
        boolean pass = report.pass() && report.balanceIntegrity.startsWith("OK") && covered;
        if (!covered) System.out.println("WARNING: 0 scopes compared — schema mismatch (hollow pass). Not green.");
        System.out.println(pass ? "PARITY: PASS" : "PARITY: FAIL");
        if (!pass) System.exit(1);
    }
}
