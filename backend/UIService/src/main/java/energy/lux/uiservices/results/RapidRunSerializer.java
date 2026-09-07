package energy.lux.uiservices.results;
import static com.anylogic.engine.Utilities.roundToDecimal;
import static com.anylogic.engine.Utilities.roundToInt;

import com.fasterxml.jackson.databind.ObjectMapper;
import energy.lux.dto.*;
import energy.lux.engine.*;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.LUXMath;
import energy.lux.loader.dataclasses.gridoperatortariffs.GridOperatorTariffsEnexis_2025;
import java.util.*;

/**
 * PHASE 2: results serializer for {@link J_RapidRunData}. The results object and all its accumulator
 * containers are {@code @JsonIgnoreType} (FABLE §9 / recon: results-schema), so nothing serializes by
 * default and the UUID {@code @id}s on GridConnection/J_AssetsMetaData are nondeterministic. This serializer
 * therefore builds an explicit, ordered JSON tree from the ~110 public getters + the accumulator arrays,
 * per scope (EnergyModel / GridConnection / EnergyCoop / GridNode). It doubles as the DRAFT API results
 * schema and as the "aggregate + trace" input to the parity harness (FABLE §6). Non-finite scalars
 * (NaN/Infinity, e.g. 0/0 self-consumption when there is no load) are emitted as JSON {@code null}.
 *
 * <p>Values are emitted RAW (unrounded) from {@code getTimeSeries_kW()} — the bit-identical parity target;
 * the 3-decimal {@code getDataSet()} path is deliberately not used here.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class RapidRunSerializer {

    private final ObjectMapper mapper = new ObjectMapper();

    /** Serialize the whole model: model scope + every GridConnection scope. */
    public String toJson(EnergyModel em, boolean includeSeries) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("engineVersion", "zero-headless-phase2");
        root.put("timeParameters", timeParams(em));
        root.put("modelKpis", modelKpis(em));
        root.put("model", scopeDoc(em.getScope().toString(), null, null, em.getRapidRunData(), includeSeries));
        List<Object> gcs = new ArrayList<>();
        for (GridConnection gc : em.c_gridConnections) {
            gcs.add(scopeDoc(gc.getScope().toString(), gc.p_gridConnectionID, gc.v_isActive, gc.getRapidRunData(), includeSeries));
        }
        root.put("gridConnections", gcs);
        try {
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(root);
        } catch (Exception e) {
            throw new RuntimeException("results serialization failed", e);
        }
    }

    /**
     * Compact, browser-loadable UI payload (a few hundred kB): the headline KPIs + the authoritative balance
     * closure + THREE time series (full-year net electricity balance, and the summer/winter typical-week
     * production-vs-consumption slices the AnyLogic UI shows) + a per-GridConnection KPI summary and a
     * per-GridNode (trafo/station) summary (NO giant per-GC/per-node arrays — per-scope series are served
     * on demand by {@link #gcDetailMap}/{@link #nodeDetailMap} via {@code GET /scope}). This is the draft
     * JSON-API contract the web dashboard consumes — the whole point being an end-to-end run
     * (headless engine -> JSON -> web UI) with ZERO AnyLogic.
     */
    public String toUiJson(EnergyModel em, String scenarioLabel) {
        try {
            return mapper.writeValueAsString(toUiMap(em, scenarioLabel)); // compact — it is loaded, not read by hand
        } catch (Exception e) {
            throw new RuntimeException("UI payload serialization failed", e);
        }
    }

    /** Serialize any prebuilt payload (e.g. the UI map + {@code appliedValues}) to compact JSON. */
    public String toJson(Object payload) {
        try {
            return mapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new RuntimeException("payload serialization failed", e);
        }
    }

    /**
     * The same compact UI payload as {@link #toUiJson}, but returned as a mutable {@link Map} so callers (the
     * catalog HTTP server) can graft on {@code scenario}/{@code appliedValues} before serializing — the
     * {@code POST /values} response is exactly this map plus the echoed applied values.
     */
    @Deprecated
    public Map<String, Object> toUiMap(EnergyModel em, String scenarioLabel) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("scenario", scenarioLabel);
        root.put("engineVersion", "zero-headless-phase2");
        root.put("timeParameters", timeParams(em));

        Map<String, Object> kpis = modelKpis(em);
        putD(kpis, "batteryStoredEnergyDelta_MWh", em.v_batteryStoredEnergyDeltaSinceStart_MWh);
        // The authoritative closure the engine itself asserts (EnergyModel:1358 energyBalanceCheck_MWh):
        // import + produced - (export + consumed + v_totalDeltaStoredEnergy_MWh). ~0 (<1e-6) when the balance
        // closes. NB: v_totalDeltaStoredEnergy = batterij-delta + GEBOUW-THERMISCHE-opslagdelta. De eerdere versie
        // trok alleen de batterij-delta af "want thermisch = 0 in de elektriciteits-run" — dat klopt niet meer nu
        // Woonwijk gebouw-thermische assets heeft (thermische delta ~11 MWh), waardoor de UI ~11 MWh niet-sluiting
        // toonde terwijl de echte balans sluit. Nu gelijk aan de engine-check (BP thermisch ~0 -> BP ongewijzigd).
        double closure = em.v_totalEnergyImport_MWh + em.v_totalEnergyProduced_MWh
                - (em.v_totalEnergyExport_MWh + em.v_totalEnergyConsumed_MWh + em.v_totalDeltaStoredEnergy_MWh);
        putD(kpis, "energyBalanceClosure_MWh", closure);
        root.put("kpis", kpis);

        J_RapidRunData r = em.getRapidRunData();
        // The eight scope-agnostic chart blocks. Lifted verbatim into scopeBlocks() so the results column can
        // ask for the SAME eight over a GridConnection's or an EnergyCoop's rapid-run data; this call keeps
        // the model-scope payload built by exactly the code it was built by before. See scopeBlocks().
        root.putAll(scopeBlocks(em, r));
        // G5-B1: ChartGTO + ChartGelijktijdigheid at MODEL scope (the whole area read as one group). The coop
        // scope of both blocks already exists on /coop; these two keys are the same shapes for the area, so the
        // two charts have data the moment the results panel opens, without a selection.
        root.put("gto", modelGtoOf(em, r, em.p_timeParameters));
        root.put("gelijktijdigheid", modelGelijktijdigheidOf(r));

        List<Object> gcs = new ArrayList<>();
        for (GridConnection gc : em.c_gridConnections) {
            J_RapidRunData gr = gc.getRapidRunData();
            Map<String, Object> g = new LinkedHashMap<>();
            g.put("id", gc.p_gridConnectionID);
            g.put("scope", gc.getScope().toString());
            g.put("active", gc.v_isActive);
            // G3-U6: the GC-TYPE, so screen 3 can filter and group. APPENDED after the existing keys; no
            // existing key moves. See gcType() for why this is the class name and not an enum.
            g.put("type", gcType(gc));
            g.put("isSliderGC", gc.p_isSliderGC);
            gcAttributes(g, gc); // G5-B1, appended: the five attribute keys the map/filter screens read
            if (gr != null) {
                putD(g, "produced_MWh", gr.getTotalElectricityProduced_MWh());
                putD(g, "consumed_MWh", gr.getTotalElectricityConsumed_MWh());
                putD(g, "import_MWh", gr.getTotalEnergyImport_MWh());
                putD(g, "export_MWh", gr.getTotalEnergyExport_MWh());
                putD(g, "peakDelivery_kW", gr.getPeakDelivery_kW());
                putD(g, "peakFeedin_kW", gr.getPeakFeedin_kW());
            }
            gcs.add(g);
        }
        root.put("gridConnections", gcs);

        // L4.4 — per-trafo/station (GridNode) summary for the map layer. GridNode has NO J_RapidRunData
        // headless; its rapid-run results are its OWN fields (f_nodeMetering fills the balance accumulator +
        // the v_* period totals, f_calculateKPIs finalizes the derived splits at the end of every rapid run).
        // Compact scalars only (tens of nodes x ~11 fields, a few kB) — the per-node series/duration curves
        // stay on-demand in nodeDetailMap, mirroring the per-GC rule (no giant arrays in the bulk payload).
        List<Object> nodes = new ArrayList<>();
        for (GridNode gn : em.pop_gridNodes) {
            nodes.add(nodeSummary(gn));
        }
        root.put("gridNodes", nodes);
        return root;
    }

    /**
     * THE SCOPE-AGNOSTIC CHART BLOCKS — the eight keys every scope with a {@link J_RapidRunData} can answer.
     *
     * <p>Extracted from {@link #toUiMap} unchanged, because that is the whole point: the results column draws
     * the same charts for the whole area, for one GridConnection and for a building total, and those three
     * differ ONLY in which rapid-run object they read. {@code em} is passed for CATALOGUE constants alone —
     * the time step, the CO2 emission factors, the asset price book, the grid-operator tariffs — never for
     * scope identity. Hand it a different {@code r} and you get the same eight charts for that scope.
     *
     * <p>Not included here, because they are not scope-agnostic:
     * <ul>
     *   <li>{@code kpis} — model scope reads the {@code EnergyModel.v_*} fields; a GridConnection has no such
     *       fields and its equivalents come off {@code r} (see {@link #rapidRunKpis}).</li>
     *   <li>{@code gto} — {@link #modelGtoOf} sums the individual peaks of every GridConnection in the model,
     *       so it is meaningful for the area and for a coop, and degenerate for a single connection.</li>
     *   <li>{@code connection}/{@code total} costs — the original defines those at GRIDCONNECTION scope only
     *       ({@link #gcCostsOf}), which is the mirror image of the same asymmetry.</li>
     * </ul>
     *
     * @param em the model, for catalogue constants only
     * @param r  the rapid-run data of the scope being drawn
     */
    public Map<String, Object> scopeBlocks(EnergyModel em, J_RapidRunData r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("yearBalance_kW", seriesOf(r.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY)));
        m.put("summerWeek", weekSlice(r.am_summerWeekProductionAccumulators_kW, r.am_summerWeekConsumptionAccumulators_kW, r.am_assetFlowsSummerWeek_kW, r));
        m.put("winterWeek", weekSlice(r.am_winterWeekProductionAccumulators_kW, r.am_winterWeekConsumptionAccumulators_kW, r.am_assetFlowsWinterWeek_kW, r));
        // ChartSankey: the per-carrier import/export + self-consumption flow aggregates.
        m.put("sankey", sankeyOf(r));
        // ChartNetbelasting: the net-load duration curves + contracted-capacity envelope + peaks. Per-GC the
        // contract comes from r.connectionMetaData (set on every rapid-run reset, EnergyModel:572), so this
        // works unchanged for the GRIDCONNECTION scope.
        m.put("netLoad", netLoadOf(r, em.p_timeParameters.getTimeStep_h()));
        // ChartBatteries (L5.1): batterij-SOC (jaar + piekweken), cycli en de rainflow-levensduur.
        m.put("batteries", batteriesOf(r, em.p_timeParameters));
        // ChartCO2 (L5.2): maandelijkse CO2-uitstoot per actieve verbruiks-drager (import x emissiefactor).
        m.put("co2", co2Of(em, r));
        // ChartEnergyCosts/ChartCAPEXAndOPEX (L5.3): energie- en CAPEX/OPEX-kosten van deze scope.
        m.put("costs", modelCostsOf(em, r));
        // ChartProfielen (L5.5): per-apparaat-uitsplitsing van de stromen — jaartotaal per actieve asset-flow.
        m.put("assetFlows", assetFlowsOf(r, em.p_timeParameters));
        return m;
    }

    /**
     * The KPI block of a scope that has no {@code EnergyModel.v_*} fields — a GridConnection or an EnergyCoop.
     *
     * <p>Model scope keeps {@link #modelKpis}, which reads those fields directly. The four rows the results
     * column prints are defined here off {@link J_RapidRunData} instead, which is what
     * {@code ChartKPISummary.f_setKPIs} does in the original at every scope
     * ({@code KPIselfsufficiency_pct = getTotalEnergySelfConsumed_MWh() / getTotalEnergyConsumed_MWh() * 100},
     * r.42). The two definitions differ only by a {@code max(0, -deltaStored)} term and were MEASURED
     * bit-identical on BUSINESSPARK "Huidige situatie" — see the note in {@link #modelKpis}.
     *
     * <p>Keys match {@link #modelKpis} so one frontend reader serves both, plus the six per-scope totals
     * {@link #gcDetailMap} already emits, so nothing that reads a GC summary today has to change.
     */
    public Map<String, Object> rapidRunKpis(J_RapidRunData r) {
        Map<String, Object> m = new LinkedHashMap<>();
        double consumedElec = r.getTotalElectricityConsumed_MWh();
        double producedElec = r.getTotalElectricityProduced_MWh();
        double consumedEnergy = r.getTotalEnergyConsumed_MWh();
        double selfConsumedEnergy = r.getTotalEnergySelfConsumed_MWh();
        double selfConsumedElec = r.getTotalElectricitySelfConsumed_MWh();
        putD(m, "totalEnergyProduced_MWh", r.getTotalEnergyProduced_MWh());
        putD(m, "totalEnergyConsumed_MWh", consumedEnergy);
        putD(m, "totalEnergyImport_MWh", r.getTotalEnergyImport_MWh());
        putD(m, "totalEnergyExport_MWh", r.getTotalEnergyExport_MWh());
        putD(m, "totalEnergyCurtailed_MWh", r.getTotalEnergyCurtailed_MWh());
        putD(m, "totalElectricityProduced_MWh", producedElec);
        putD(m, "totalElectricityConsumed_MWh", consumedElec);
        putD(m, "totalElectricitySelfConsumed_MWh", selfConsumedElec);
        putD(m, "totalEnergySelfConsumed_MWh", selfConsumedEnergy);
        // f_setKPIs r.42 — zelfvoorziening = eigen verbruikte opwek / totaal verbruik.
        putD(m, "modelSelfSufficiency_fr", consumedEnergy > 0 ? selfConsumedEnergy / consumedEnergy : Double.NaN);
        // Zelfconsumptie = eigen verbruikte opwek / eigen opwek — de tegenhanger, zelfde bron.
        putD(m, "collectiveSelfConsumption_fr", producedElec > 0 ? selfConsumedElec / producedElec : Double.NaN);
        putD(m, "modelSelfConsumption_fr", producedElec > 0 ? selfConsumedElec / producedElec : Double.NaN);
        // De zes per-scope totalen die gcDetailMap al emitteert, zodat één lezer beide bedient.
        putD(m, "produced_MWh", producedElec);
        putD(m, "consumed_MWh", consumedElec);
        putD(m, "import_MWh", r.getTotalEnergyImport_MWh());
        putD(m, "export_MWh", r.getTotalEnergyExport_MWh());
        putD(m, "peakDelivery_kW", r.getPeakDelivery_kW());
        putD(m, "peakFeedin_kW", r.getPeakFeedin_kW());
        return m;
    }

    /** The GRIDCONNECTION-only cost pair: aansluitkosten + totale kosten. Public for the scoped results read. */
    public Map<String, Object> connectionScopeCosts(EnergyModel em, J_RapidRunData r) {
        return gcCostsOf(em, r);
    }

    /** GTO over the WHOLE AREA — sums the individual peak of every active connection in the model. */
    public Map<String, Object> groupGto(EnergyModel em, J_RapidRunData r) {
        return modelGtoOf(em, r, em.p_timeParameters);
    }

    /**
     * GTO over ONE COOP — a building total or a selection.
     *
     * Not {@link #modelGtoOf}: that one sums the individual peaks of every connection in the MODEL, which for
     * a three-connection building would report the whole area's cumulative peak as "the sum of the individual
     * peaks" and make the saving look enormous. A coop keeps its own cumulative peaks
     * ({@code v_cumulativeIndividualPeakDelivery_kW}, filled by {@code f_getCumulativeIndividualGCValues} over
     * its members), and its group-contract capacity is its own instance method rather than the copy
     * {@code modelGtoOf} uses. Extracted verbatim from {@link #coopDetailMap}, which now calls it.
     */
    public Map<String, Object> coopGto(EnergyCoop coop, J_RapidRunData r, J_TimeParameters tp) {
        Map<String, Object> gto = new LinkedHashMap<>();
        gto.put("hasOriginalRun", coop.v_originalRapidRunData != null);
        putD(gto, "gtoDelivery_kW", coop.f_getGroupContractDeliveryCapacity_kW(r, tp));
        putD(gto, "gtoFeedin_kW", coop.f_getGroupContractFeedinCapacity_kW(r, tp));
        putD(gto, "peakIndividualDelivery_kW", coop.v_cumulativeIndividualPeakDelivery_kW);
        putD(gto, "peakIndividualFeedin_kW", coop.v_cumulativeIndividualPeakFeedin_kW);
        putD(gto, "peakCollectiveDelivery_kW", r.getPeakDelivery_kW());
        putD(gto, "peakCollectiveFeedin_kW", r.getPeakFeedin_kW());
        putD(gto, "contractedDelivery_kW", r.connectionMetaData.getContractedDeliveryCapacity_kW());
        putD(gto, "contractedFeedin_kW", r.connectionMetaData.getContractedFeedinCapacity_kW());
        return gto;
    }

    /** ChartGelijktijdigheid's four totals + the battery flag. Pure {@code r}, so every scope can answer it. */
    public Map<String, Object> simultaneity(J_RapidRunData r) {
        return modelGelijktijdigheidOf(r);
    }

    /** The time-parameter block ({@code timeStep_h}, {@code runStartTime_h}, {@code runEndTime_h}, {@code steps}). */
    public Map<String, Object> timeParameters(EnergyModel em) {
        return timeParams(em);
    }

    /**
     * L4.4 — on-demand per-connection detail (kaartklik -> detailgrafieken): one GridConnection's KPI scalars,
     * sankey flow aggregates, typical-week slices and load-duration curves, all READ from the same
     * J_RapidRunData accumulators the model-scope payload uses (serialization only, no new physics).
     * Deliberately not part of {@link #toUiMap}: 719 GCs x per-scope series would blow up the ~0.8 MB bulk
     * payload; the catalog server serves this per id via {@code GET /scope?type=gc&id=...} (~0.25 MB per call).
     *
     * @throws IllegalArgumentException when no GridConnection has the given id
     */
    @Deprecated
    public Map<String, Object> gcDetailMap(EnergyModel em, String gcId) {
        for (GridConnection gc : em.c_gridConnections) {
            if (gc.p_gridConnectionID.equals(gcId)) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", gc.p_gridConnectionID);
                m.put("scope", gc.getScope().toString());
                m.put("active", gc.v_isActive);
                m.put("type", gcType(gc));            // G3-U6, appended (same key as the /results summary)
                m.put("isSliderGC", gc.p_isSliderGC); // G3-U6, appended
                gcAttributes(m, gc);                  // G5-B1, appended (same five keys as the /results summary)
                m.put("parentId", gc.p_parentNodeElectricID);
                J_RapidRunData r = gc.getRapidRunData();
                if (r == null) { // inactive connection: no rapid-run results (same null contract as toJson)
                    m.put("kpis", null);
                    return m;
                }
                Map<String, Object> kpi = new LinkedHashMap<>();
                // Same six keys/getters as the per-GC summary in toUiMap (the UI joins on them) + extras.
                putD(kpi, "produced_MWh", r.getTotalElectricityProduced_MWh());
                putD(kpi, "consumed_MWh", r.getTotalElectricityConsumed_MWh());
                putD(kpi, "import_MWh", r.getTotalEnergyImport_MWh());
                putD(kpi, "export_MWh", r.getTotalEnergyExport_MWh());
                putD(kpi, "peakDelivery_kW", r.getPeakDelivery_kW());
                putD(kpi, "peakFeedin_kW", r.getPeakFeedin_kW());
                putD(kpi, "selfConsumed_MWh", r.getTotalEnergySelfConsumed_MWh());
                putD(kpi, "curtailed_MWh", r.getTotalEnergyCurtailed_MWh());
                m.put("kpis", kpi);
                m.put("sankey", sankeyOf(r)); // per-carrier guards in sankeyOf work per scope
                m.put("summerWeek", weekSlice(r.am_summerWeekProductionAccumulators_kW, r.am_summerWeekConsumptionAccumulators_kW, r.am_assetFlowsSummerWeek_kW, r));
                m.put("winterWeek", weekSlice(r.am_winterWeekProductionAccumulators_kW, r.am_winterWeekConsumptionAccumulators_kW, r.am_assetFlowsWinterWeek_kW, r));
                // Per-GC contracted capacity comes from r.connectionMetaData (set on every rapid-run reset,
                // EnergyModel:572), so netLoadOf works unchanged for the GRIDCONNECTION scope.
                m.put("netLoad", netLoadOf(r, em.p_timeParameters.getTimeStep_h()));
                // L5.3: per-GC kosten — energie + CAPEX/OPEX (ook model-scope) PLUS aansluit- en totale kosten
                // (in het origineel alleen op GRIDCONNECTION-scope beschikbaar, zie gcCostsOf).
                m.put("costs", gcCostsOf(em, r));
                // L5.5: per-apparaat-uitsplitsing van deze aansluiting (kaartklik -> apparaten-breakdown).
                m.put("assetFlows", assetFlowsOf(r, em.p_timeParameters));
                return m;
            }
        }
        throw new IllegalArgumentException("unknown gridConnection: " + gcId);
    }

    /**
     * L4.5 — on-demand EnergyCoop aggregation (voedt de GTO- en gelijktijdigheid-grafieken). Gegeven een lijst
     * GridConnection-id's bouwt dit een TIJDELIJKE {@link EnergyCoop} over die GC's via het verbatim
     * {@link EnergyModel#f_addEnergyCoop}-pad (het headless-equivalent van de AnyLogic-UI-route "selecteer
     * gebouwen -&gt; synthetische coop", {@code Zero_Interface/Functions.java} f_addEnergyCoop r.765/1086), leest
     * de geaggregeerde KPI-scalars van de coop, en VERWIJDERT de coop weer ({@link EnergyModel#f_removeEnergyCoop})
     * zodat het model exact terugkeert naar de staat van vóór het verzoek — er is geen coop bij load, dus de
     * Huidige-baseline verandert NIET. Er wordt niets herrekend: de coop telt alleen de al bestaande rapid-run-
     * accumulatoren van de leden op ({@code f_collectGridConnectionRapidRunData}).
     *
     * <p>Het {@code "gto"}-blok voedt ChartGTO (results_UI {@code ChartGTO/Functions.java}
     * f_setGTOBarChart_noOriginalRapidRun, r.163-216 — dat is het headless-geval, want een UI-selectie-coop heeft
     * geen {@code v_originalRapidRunData}-baseline): de groepstransportopgave (GTO = gelijktijdige capaciteit uit
     * de duurkromme), de som van de individuele pieken, de collectieve piek en de gesommeerde gecontracteerde
     * capaciteit (GTV), voor afname en teruglevering.
     *
     * <p>Het {@code "gelijktijdigheid"}-blok voedt ChartGelijktijdigheid (f_setElectricityBalanceChartYear,
     * r.487-542): totale opwek/import/export en of er een batterij aanwezig is. {@code totalCustomerDelivery_MWh}
     * wordt RAW meegegeven en is voor een custom coop (alleen leden, geen klanten) getrouw 0 — zie
     * {@code EnergyCoop.java:793} ("we have no customers and only members"): {@code acc_totalCustomerDelivery_kW}
     * wordt alleen in het live-step-pad gevuld, nooit in het rapid-run-pad. Dit is een bug-compatibele eigenschap
     * die bewaard blijft, geen reparatie.
     *
     * @throws IllegalArgumentException bij een onbekend id of minder dan 2 herleide GC's (de coop-route vuurt
     *         alleen bij {@code c_selectedGridConnections.size() > 1}, Zero_Interface/Functions.java r.764)
     */
    @Deprecated
    public Map<String, Object> coopDetailMap(EnergyModel em, List<String> gcIds) {
        // Herleid id's -> GridConnections (onbekend id faalt, net als gcDetailMap).
        LinkedHashMap<String, GridConnection> byId = new LinkedHashMap<>();
        for (GridConnection gc : em.c_gridConnections) byId.put(gc.p_gridConnectionID, gc);
        ArrayList<GridConnection> members = new ArrayList<>();
        for (String id : gcIds) {
            GridConnection gc = byId.get(id);
            if (gc == null) throw new IllegalArgumentException("unknown gridConnection: " + id);
            if (!members.contains(gc)) members.add(gc);
        }
        if (members.size() < 2) {
            throw new IllegalArgumentException(
                    "energy coop needs at least 2 grid connections, got " + members.size());
        }

        // Bouw de tijdelijke coop (verbatim f_addEnergyCoop), lees, verwijder weer -> laat geen spoor na.
        EnergyCoop coop = em.f_addEnergyCoop(members, em.p_timeParameters);
        try {
            J_RapidRunData r = coop.v_rapidRunData;
            J_TimeParameters tp = em.p_timeParameters;

            Map<String, Object> m = new LinkedHashMap<>();
            List<String> ids = new ArrayList<>();
            int active = 0;
            for (GridConnection gc : members) {
                ids.add(gc.p_gridConnectionID);
                if (gc.v_isActive) active++;
            }
            m.put("memberIds", ids);
            m.put("memberCount", members.size());
            m.put("activeMemberCount", active);

            // Dezelfde KPI-sleutels als gcDetailMap zodat de frontend een coop als elke andere scope kan behandelen.
            Map<String, Object> kpi = new LinkedHashMap<>();
            putD(kpi, "produced_MWh", r.getTotalElectricityProduced_MWh());
            putD(kpi, "consumed_MWh", r.getTotalElectricityConsumed_MWh());
            putD(kpi, "import_MWh", r.getTotalEnergyImport_MWh());
            putD(kpi, "export_MWh", r.getTotalEnergyExport_MWh());
            putD(kpi, "peakDelivery_kW", r.getPeakDelivery_kW());
            putD(kpi, "peakFeedin_kW", r.getPeakFeedin_kW());
            putD(kpi, "selfConsumed_MWh", r.getTotalEnergySelfConsumed_MWh());
            putD(kpi, "curtailed_MWh", r.getTotalEnergyCurtailed_MWh());
            m.put("kpis", kpi);

            // GTO-blok (ChartGTO f_setGTOBarChart_noOriginalRapidRun): afname + teruglevering, geen baseline.
            m.put("gto", coopGto(coop, r, tp));

            // Gelijktijdigheid-blok (ChartGelijktijdigheid f_setElectricityBalanceChartYear).
            Map<String, Object> gt = new LinkedHashMap<>();
            putD(gt, "productionTotal_MWh", r.getTotalElectricityProduced_MWh());
            putD(gt, "import_MWh", r.getTotalImport_MWh(OL_EnergyCarriers.ELECTRICITY));
            putD(gt, "export_MWh", r.getTotalExport_MWh(OL_EnergyCarriers.ELECTRICITY));
            putD(gt, "totalCustomerDelivery_MWh", coop.v_totalCustomerDelivery_MWh); // getrouw 0 (alleen leden)
            gt.put("batteryPresent",
                    r.am_assetFlowsAccumulators_kW.keySet().contains(OL_AssetFlowCategories.batteriesChargingPower_kW));
            m.put("gelijktijdigheid", gt);

            // Dezelfde detail-reeksen als gcDetailMap, over de geaggregeerde rapidRunData van de coop.
            m.put("sankey", sankeyOf(r));
            m.put("summerWeek", weekSlice(r.am_summerWeekProductionAccumulators_kW, r.am_summerWeekConsumptionAccumulators_kW, r.am_assetFlowsSummerWeek_kW, r));
            m.put("winterWeek", weekSlice(r.am_winterWeekProductionAccumulators_kW, r.am_winterWeekConsumptionAccumulators_kW, r.am_assetFlowsWinterWeek_kW, r));
            m.put("netLoad", netLoadOf(r, tp.getTimeStep_h()));
            return m;
        } finally {
            // Laat geen spoor na: verwijder de coop uit de populatie (f_removeEnergyCoop reverst ook
            // gc.c_parentCoops) EN uit c_actors (die onCreate vult). c_actors is in de headless-port write-only
            // — nooit gelezen — dus dit raakt geen enkel resultaat/parity; het voorkomt alleen ophoping over
            // herhaalde on-demand /coop-verzoeken op de langlopende server.
            em.f_removeEnergyCoop(coop, em.p_timeParameters, em.p_timeVariables);
            em.c_actors.remove(coop);
        }
    }

    /**
     * L4.4 — on-demand per-trafo/station (GridNode) detail: the node summary + capacity, the period splits
     * (summer/winter week, day/night, weekday/weekend import/export/excess from f_nodeMetering +
     * f_calculateKPIs), the connected child ids (for the map "licht-de-keten-op" highlight; coordinates live
     * in {@code /geo}) and load-duration curves derived from the node's own balance accumulator via the
     * already-ported {@link J_LoadDurationCurves} (presentation-only; the constructor copies before sorting,
     * so the accumulator array is never mutated). Served via {@code GET /scope?type=node&id=...}.
     *
     * @throws IllegalArgumentException when no GridNode has the given id
     */
    @Deprecated
    public Map<String, Object> nodeDetailMap(EnergyModel em, String nodeId) {
        for (GridNode gn : em.pop_gridNodes) {
            if (nodeId.equals(gn.p_gridNodeID)) {
                Map<String, Object> m = nodeSummary(gn);
                putD(m, "originalCapacity_kW", gn.p_originalCapacity_kW);
                Map<String, Object> periods = new LinkedHashMap<>();
                periods.put("summerWeek", periodOf(gn.v_summerWeekImport_MWh, gn.v_summerWeekExport_MWh,
                        gn.v_summerWeekExcessImport_MWh, gn.v_summerWeekExcessExport_MWh));
                periods.put("winterWeek", periodOf(gn.v_winterWeekImport_MWh, gn.v_winterWeekExport_MWh,
                        gn.v_winterWeekExcessImport_MWh, gn.v_winterWeekExcessExport_MWh));
                periods.put("daytime", periodOf(gn.v_daytimeImport_MWh, gn.v_daytimeExport_MWh,
                        gn.v_daytimeExcessImport_MWh, gn.v_daytimeExcessExport_MWh));
                periods.put("nighttime", periodOf(gn.v_nighttimeImport_MWh, gn.v_nighttimeExport_MWh,
                        gn.v_nighttimeExcessImport_MWh, gn.v_nighttimeExcessExport_MWh));
                periods.put("weekday", periodOf(gn.v_weekdayImport_MWh, gn.v_weekdayExport_MWh,
                        gn.v_weekdayExcessImport_MWh, gn.v_weekdayExcessExport_MWh));
                periods.put("weekend", periodOf(gn.v_weekendImport_MWh, gn.v_weekendExport_MWh,
                        gn.v_weekendExcessImport_MWh, gn.v_weekendExcessExport_MWh));
                m.put("periods", periods);
                List<String> gcIds = new ArrayList<>();
                for (GridConnection gc : gn.c_connectedGridConnections) gcIds.add(gc.p_gridConnectionID);
                m.put("gridConnectionIds", gcIds);
                List<String> childNodeIds = new ArrayList<>();
                for (GridNode child : gn.c_connectedGridNodes) childNodeIds.add(child.p_gridNodeID);
                m.put("childNodeIds", childNodeIds);
                m.put("netLoad", nodeLoadOf(gn, em.p_timeParameters));
                return m;
            }
        }
        throw new IllegalArgumentException("unknown gridNode: " + nodeId);
    }

    /**
     * G3-U6 — the grid-connection TYPE, the field screen ③'s filter and groups need. Every {@code getScope()} on
     * a GridConnection returns the same {@code GRIDCONNECTION}, so scope cannot distinguish a house from a wind
     * park; the discriminator in the engine IS the subclass, and the AnyLogic interface asks for it the same way
     * (e.g. {@code UI_Tabs.f_getActiveSliderGridConnections_houses} is an {@code instanceof GCHouse} filter).
     * Hence the class simple name — {@code GCHouse}, {@code GCUtility}, {@code GCEnergyProduction},
     * {@code GCGridBattery}, {@code GCPublicCharger}, {@code GCNeighborhood}, {@code GCDistrictHeating},
     * {@code GCEnergyConversion} — rather than an invented enum that would have to be kept
     * in sync with the class hierarchy by hand.
     *
     * <p>Emitted next to it: {@code isSliderGC}. The loader prepends six synthetic 0-capacity slider connections
     * ("Main solarfarm slider" and friends, {@code p_isSliderGC = true}); they are real GCs in the payload but
     * are model controls, not places, so a filter that groups by type must be able to leave them out.
     *
     * <p>Moves to the middle layer when the design lands (Track K, standing G3 constraint).
     */
    private static String gcType(GridConnection gc) {
        return gc.getClass().getSimpleName();
    }

    /**
     * G5-B1 — the six per-connection ATTRIBUTE keys the map overlays and the selection filters read. All six
     * are fields the engine already carries; nothing is computed, converted or invented here, and every key is
     * APPENDED (no existing key moves):
     *
     * <ul>
     *   <li>{@code energyLabel} — {@code GridConnection.p_energyLabel} (A..G/NONE/UNKNOWN), the loader fills it
     *       from the project database. Emitted as its enum name, {@code null} when the field is unset, so the
     *       ENERGY_LABEL overlay can paint "onbekend" as its own class instead of a bucket.</li>
     *   <li>{@code eigenOprit} — {@code GCHouse.p_eigenOprit} (own driveway). Only houses have the field; every
     *       other class emits {@code null}, which is exactly the PARKING_TYPE overlay's third class.</li>
     *   <li>{@code buildYear} — {@code GridConnection.p_buildYear}, the pand's construction year as BAG
     *       records it. {@code null} rather than {@code 0} when unset, so the CUSTOM overlay can leave that
     *       connection uncoloured instead of bucketing it into its oldest class. A connection spanning
     *       several panden carries the OLDEST of their years (the builders combine it that way, like the
     *       labels above). Feeds the CUSTOM overlay, which read it from a static geojson until WP1.</li>
     *   <li>{@code detailed} — {@code p_owner.p_detailedCompany}, the boolean {@code f_filterDetailed} /
     *       {@code f_filterEstimated} test. {@code null} for a connection without an owner record (slider GCs).</li>
     *   <li>{@code vehicleCount} — {@code c_vehicleAssets.size()}, the {@code f_filterHasTransport} test.</li>
     *   <li>{@code evCount} — {@code c_electricVehicles.size()}, the {@code f_filterHasEV} test. NOTE, declared
     *       and kept: upstream counts only {@code J_EAEV} instances here, so a "ghost EV" (a vehicle whose EV
     *       asset was removed but whose trip tracker survives) is not counted. Bug-compatible on purpose.</li>
     * </ul>
     */
    private static void gcAttributes(Map<String, Object> m, GridConnection gc) {
        m.put("energyLabel", gc.p_energyLabel != null ? gc.p_energyLabel.toString() : null);
        m.put("eigenOprit", gc instanceof GCHouse h ? Boolean.valueOf(h.p_eigenOprit) : null);
        m.put("buildYear", gc.p_buildYear > 0 ? Integer.valueOf(gc.p_buildYear) : null);
        m.put("detailed", gc.p_owner != null ? Boolean.valueOf(gc.p_owner.p_detailedCompany) : null);
        m.put("vehicleCount", gc.c_vehicleAssets.size());
        m.put("evCount", gc.c_electricVehicles.size());
    }

    /**
     * G5-B1 — the MODEL-scope {@code gto} block, the same nine fields {@link #coopDetailMap} emits for a
     * selection coop, computed over the whole area. ChartGTO's headless case
     * ({@code ChartGTO/Functions.java} f_setGTOBarChart_noOriginalRapidRun r.163-216) needs four quantities per
     * direction, and all four are readable from the model's own rapid-run data:
     *
     * <ul>
     *   <li>the GTO itself (group transport requirement) — the load-duration curve read at the source's own
     *       index, VERBATIM from {@code EnergyCoop.f_getGroupContractDeliveryCapacity_kW} (EnergyCoop.java:811)
     *       and {@code f_getGroupContractFeedinCapacity_kW} (:822). Those two are pure functions of
     *       (rapidRunData, timeParameters) — they read no coop state — so reading them over the model's curve is
     *       the same arithmetic on a bigger group, not a new formula. Copied rather than called because they are
     *       instance methods on {@link EnergyCoop} and the frozen-physics rule forbids reshaping ported code;
     *       the copy carries the source lines it came from.</li>
     *   <li>the SUM of the individual peaks — the loop of {@code f_getCumulativeIndividualGCValues}
     *       (EnergyCoop.java:859-860) over the members, here over every ACTIVE connection of the model
     *       (an inactive connection has no {@code v_rapidRunData}).</li>
     *   <li>the COLLECTIVE peak and the contracted capacity — straight off the model's own rapid-run data,
     *       exactly as the coop block reads them off the coop's.</li>
     * </ul>
     *
     * <p>{@code hasOriginalRun} is faithfully {@code false}: the model scope has no
     * {@code v_originalRapidRunData} baseline, which is precisely the "noOriginalRapidRun" case the chart draws.
     */
    private Map<String, Object> modelGtoOf(EnergyModel em, J_RapidRunData r, J_TimeParameters tp) {
        Map<String, Object> gto = new LinkedHashMap<>();
        gto.put("hasOriginalRun", false);
        gto.put("scope", "MODEL");
        putD(gto, "gtoDelivery_kW", groupContractDelivery_kW(r, tp));
        putD(gto, "gtoFeedin_kW", groupContractFeedin_kW(r, tp));
        double sumDelivery = 0, sumFeedin = 0;
        int members = 0;
        for (GridConnection gc : em.c_gridConnections) {
            J_RapidRunData gr = gc.getRapidRunData();
            if (gr == null) continue; // inactive: no rapid-run results, same skip the coop loop makes
            sumDelivery += gr.getPeakDelivery_kW();
            sumFeedin += gr.getPeakFeedin_kW();
            members++;
        }
        gto.put("memberCount", members);
        putD(gto, "peakIndividualDelivery_kW", sumDelivery);
        putD(gto, "peakIndividualFeedin_kW", sumFeedin);
        putD(gto, "peakCollectiveDelivery_kW", r.getPeakDelivery_kW());
        putD(gto, "peakCollectiveFeedin_kW", r.getPeakFeedin_kW());
        putD(gto, "contractedDelivery_kW", r.connectionMetaData.getContractedDeliveryCapacity_kW());
        putD(gto, "contractedFeedin_kW", r.connectionMetaData.getContractedFeedinCapacity_kW());
        return gto;
    }

    /** VERBATIM copy of {@code EnergyCoop.f_getGroupContractDeliveryCapacity_kW} (EnergyCoop.java:811-820). */
    private static double groupContractDelivery_kW(J_RapidRunData r, J_TimeParameters tp) {
        com.anylogic.engine.analysis.DataSet curve = r.getLoadDurationCurves().ds_loadDurationCurveTotal_kW;
        int arraySize = curve.size();
        if (arraySize < 8760 / tp.getTimeStep_h()) {
            return 0.0; // "less than a full year long" — the source traces and returns zero
        }
        return Math.max(0, curve.getY(roundToInt(0.25 * 35 / tp.getTimeStep_h())));
    }

    /** VERBATIM copy of {@code EnergyCoop.f_getGroupContractFeedinCapacity_kW} (EnergyCoop.java:822-831). */
    private static double groupContractFeedin_kW(J_RapidRunData r, J_TimeParameters tp) {
        com.anylogic.engine.analysis.DataSet curve = r.getLoadDurationCurves().ds_loadDurationCurveTotal_kW;
        int arraySize = curve.size();
        if (arraySize < 8760 / tp.getTimeStep_h()) {
            return 0.0;
        }
        return -Math.min(0, curve.getY(arraySize - roundToInt(0.25 * 35 / tp.getTimeStep_h())));
    }

    /**
     * G5-B1 — the MODEL-scope {@code gelijktijdigheid} block: the four totals + the battery flag that
     * ChartGelijktijdigheid's {@code f_setElectricityBalanceChartYear} (r.487-542) plots, read off the model's
     * own rapid-run data. Same keys as the coop block so one frontend builder serves both scopes.
     *
     * <p>{@code totalCustomerDelivery_MWh} is faithfully {@code 0} here for the same reason it is 0 for a
     * selection coop (EnergyCoop.java:793 "we have no customers and only members"): the customer-delivery
     * accumulator is only ever filled on the live-step path, never on the rapid-run path. Preserved, not repaired.
     */
    private Map<String, Object> modelGelijktijdigheidOf(J_RapidRunData r) {
        Map<String, Object> gt = new LinkedHashMap<>();
        putD(gt, "productionTotal_MWh", r.getTotalElectricityProduced_MWh());
        putD(gt, "import_MWh", r.getTotalImport_MWh(OL_EnergyCarriers.ELECTRICITY));
        putD(gt, "export_MWh", r.getTotalExport_MWh(OL_EnergyCarriers.ELECTRICITY));
        putD(gt, "totalCustomerDelivery_MWh", 0.0);
        gt.put("batteryPresent",
                r.am_assetFlowsAccumulators_kW.keySet().contains(OL_AssetFlowCategories.batteriesChargingPower_kW));
        return gt;
    }

    /** L4.4 — compact per-node summary (map coloring): id/topology + the node's own rapid-run scalars. */
    private Map<String, Object> nodeSummary(GridNode gn) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", gn.p_gridNodeID);
        m.put("parentId", gn.p_parentNodeID);
        m.put("type", gn.p_nodeType != null ? gn.p_nodeType.toString() : null);
        m.put("carrier", gn.p_energyCarrier != null ? gn.p_energyCarrier.toString() : null);
        putD(m, "capacity_kW", gn.p_capacity_kW);
        putD(m, "import_MWh", gn.v_totalImport_MWh);
        putD(m, "export_MWh", gn.v_totalExport_MWh);
        putD(m, "excessImport_MWh", gn.v_annualExcessImport_MWh);
        putD(m, "excessExport_MWh", gn.v_annualExcessExport_MWh);
        ZeroAccumulator acc = nodeBalanceAcc(gn);
        putD(m, "peakLoad_kW", acc != null ? acc.getMaxPower_kW() : Double.NaN);
        putD(m, "peakFeedin_kW", acc != null ? acc.getMinPower_kW() : Double.NaN);
        return m;
    }

    /** One period split of the GridNode metering totals (import/export and the over-capacity excess share). */
    private static Map<String, Object> periodOf(double import_MWh, double export_MWh,
                                                double excessImport_MWh, double excessExport_MWh) {
        Map<String, Object> m = new LinkedHashMap<>();
        putD(m, "import_MWh", import_MWh);
        putD(m, "export_MWh", export_MWh);
        putD(m, "excessImport_MWh", excessImport_MWh);
        putD(m, "excessExport_MWh", excessExport_MWh);
        return m;
    }

    /**
     * Node-scope netbelasting: the same seven duration curves as the model-scope {@code netLoad} (built with
     * the same J_LoadDurationCurves + downsampling), with the node's physical capacity as the envelope instead
     * of a contracted capacity (GridNode has no connection contract). Null when the node has no balance
     * accumulator yet (no rapid run).
     */
    private Map<String, Object> nodeLoadOf(GridNode gn, J_TimeParameters tp) {
        ZeroAccumulator acc = nodeBalanceAcc(gn);
        if (acc == null) return null;
        J_LoadDurationCurves ldc = new J_LoadDurationCurves(acc.getTimeSeries_kW(), tp);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", curveOf(ldc.loadDuractionCurveTotal_kW, tp.getTimeStep_h()));
        m.put("summer", curveOf(ldc.ds_loadDurationCurveSummer_kW));
        m.put("winter", curveOf(ldc.ds_loadDurationCurveWinter_kW));
        m.put("daytime", curveOf(ldc.ds_loadDurationCurveDaytime_kW));
        m.put("nighttime", curveOf(ldc.ds_loadDurationCurveNighttime_kW));
        m.put("weekday", curveOf(ldc.ds_loadDurationCurveWeekday_kW));
        m.put("weekend", curveOf(ldc.ds_loadDurationCurveWeekend_kW));
        putD(m, "capacity_kW", gn.p_capacity_kW);
        putD(m, "peakLoad_kW", acc.getMaxPower_kW());
        putD(m, "peakFeedin_kW", acc.getMinPower_kW());
        return m;
    }

    /**
     * The node's own rapid-run balance accumulator for its carrier: HEAT nodes meter into
     * acc_annualHeatBalance_kW, everything else (ELECTRICITY) into acc_annualElectricityBalance_kW
     * (GridNode.f_nodeMetering:297-302). Null before the first rapid run (lazy fields, set in f_resetStates).
     */
    private static ZeroAccumulator nodeBalanceAcc(GridNode gn) {
        if (gn.p_energyCarrier == OL_EnergyCarriers.HEAT) return gn.acc_annualHeatBalance_kW;
        return gn.acc_annualElectricityBalance_kW;
    }

    /** Raw kW time series of an accumulator, or null (JSON null) if the carrier isn't active for this scope. */
    private static double[] seriesOf(ZeroAccumulator acc) {
        return acc != null ? acc.getTimeSeries_kW() : null;
    }

    /**
     * A COPY of a kW series, rounded to 0.001 kW — used for the asset-flow year series only.
     *
     * <p><b>Copy, never in place.</b> {@link ZeroAccumulator#getTimeSeries_kW()} returns the accumulator's OWN
     * array when it has one (ZeroAccumulator:254). Rounding that array would round the ENGINE's live state,
     * and every later read off the same accumulator — the year integral, the KPIs, the week slices — would
     * quietly inherit it. This allocates.
     *
     * <p><b>Why round.</b> Measured on BUSINESSPARK: the five active categories are 175 200 samples, and at
     * full double precision that is 3.11 MB of a 3.30 MB payload — one the results column re-reads after
     * every slider move. Three decimals brings the block to 1.48 MB. 0.001 kW is one watt; in that same
     * measurement the smallest non-zero sample is 0.00067 kW and the 1st percentile is 3.4 kW, so nothing a
     * chart can draw survives at a finer scale than this. {@code integral_MWh} is read off the accumulator
     * and not off this array, so the year totals stay exact regardless.
     *
     * <p>Non-finite samples pass through untouched rather than becoming 0.0, which is what
     * {@code Math.round(NaN)} would give.
     */
    private static double[] roundedSeries(double[] s) {
        if (s == null) return null;
        double[] out = new double[s.length];
        for (int i = 0; i < s.length; i++) {
            out[i] = Double.isFinite(s[i]) ? Math.round(s[i] * 1000.0) / 1000.0 : s[i];
        }
        return out;
    }

    /** A typical-week slice: paired production/consumption ELECTRICITY series (168 h @ 0.25 h = 672 samples). */
    private Map<String, Object> weekSlice(J_AccumulatorMap production, J_AccumulatorMap consumption) {
        Map<String, Object> m = new LinkedHashMap<>();
        Object prod = production == null ? null : production.get(OL_EnergyCarriers.ELECTRICITY);
        Object cons = consumption == null ? null : consumption.get(OL_EnergyCarriers.ELECTRICITY);
        m.put("production_kW", seriesOf((ZeroAccumulator) prod));
        m.put("consumption_kW", seriesOf((ZeroAccumulator) cons));
        return m;
    }

    /**
     * The same week slice, plus the PER-DEVICE breakdown of that week — the week counterpart of the year
     * profile's {@code assetFlows[].series_kW}.
     *
     * <p>The engine keeps these as their own accumulators ({@code am_assetFlowsSummerWeek_kW} /
     * {@code am_assetFlowsWinterWeek_kW}, J_RapidRunData:64/82), metered alongside the year ones (:820/:856).
     * They are read here rather than sliced out of the year series, which would have been the same numbers
     * only if the peak week the engine picked and the window we cut happened to line up — the engine's own
     * accumulator cannot be off by a week.
     *
     * <p><b>These are ALWAYS full resolution.</b> Unlike the year accumulator, the week pair is created at
     * {@code timeStep_h} over 168 h with no {@code storeTotalAssetFlows} branch (J_RapidRunData:251/296), so a
     * week is 672 samples whatever that flag says, and the week charts need no zoom gate of their own.
     *
     * <p>Not rounded, unlike the year series: two weeks x five categories is 6 720 samples against the year's
     * 175 200, so there is no size pressure here to trade precision for — and precision not spent is
     * precision kept.
     */
    private Map<String, Object> weekSlice(J_AccumulatorMap production, J_AccumulatorMap consumption,
                                          J_AccumulatorMap<OL_AssetFlowCategories> flows, J_RapidRunData r) {
        Map<String, Object> m = weekSlice(production, consumption);
        List<Object> out = new ArrayList<>();
        if (flows != null && r != null) {
            for (OL_AssetFlowCategories ac : r.assetsMetaData.activeAssetFlows) {
                ZeroAccumulator acc = flows.get(ac);
                if (acc == null) continue;
                Map<String, Object> f = new LinkedHashMap<>();
                f.put("category", ac.toString());
                f.put("series_kW", seriesOf(acc));
                out.add(f);
            }
        }
        m.put("flows", out);
        return m;
    }

    /**
     * The MEMBERS block of a coop payload — each member's OWN week slices, so the results column can split its
     * profile charts per connection instead of only drawing the aggregate.
     *
     * <p>Why here and not in the session: this reads engine accumulators, and the serializer is the one place
     * that happens (see {@code ResultsDataMapper}'s class note). It is exactly {@link #weekSlice} over each
     * member's own {@code J_RapidRunData} — the same two accumulator maps {@link #scopeBlocks} reads for the
     * scope as a whole, so the members of a coop sum to the coop's own slices by construction rather than by a
     * second calculation. Nothing is recomputed and no member is aggregated.
     *
     * <p>Only the two WEEK slices ride along, deliberately. The full-year balance is 35 040 samples per member
     * against a week slice's 672, and the results column's year-scale panel (netto balans) draws the coop
     * total; carrying a per-member year series would grow the payload ~50x per member to feed a chart nothing
     * splits yet.
     *
     * <p>{@code label} is what the legend prints: the owner's name where the engine has one ({@code p_ownerID},
     * which is the survey company name for a detailed company and the address id for a generic one), else the
     * formatted address, else the connection id. Never null, so the frontend needs no fallback of its own.
     *
     * <p>A member without rapid-run data (inactive: no run has touched it) is emitted with null slices rather
     * than skipped — the legend then still names it, and the chart draws it as the flat zero line it is.
     */
    public List<Object> memberSlices(List<GridConnection> members) {
        List<Object> out = new ArrayList<>();
        for (GridConnection gc : members) {
            J_RapidRunData r = gc.getRapidRunData();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", gc.p_gridConnectionID);
            m.put("label", memberLabel(gc));
            m.put("summerWeek", r == null ? null
                    : weekSlice(r.am_summerWeekProductionAccumulators_kW, r.am_summerWeekConsumptionAccumulators_kW));
            m.put("winterWeek", r == null ? null
                    : weekSlice(r.am_winterWeekProductionAccumulators_kW, r.am_winterWeekConsumptionAccumulators_kW));
            out.add(m);
        }
        return out;
    }

    /**
     * A NAME for the legend: owner name, else address, else the id — see {@link #memberSlices}.
     *
     * <p>The owner is only a name for a SURVEY company, where {@code ConnectionOwner.p_actorID} is the company
     * name ("Demo bedrijf H"). {@code GenericCompanyBuilder} sets that same field to the address id, which is
     * also the connection id — so for every generic company {@code p_ownerID.equals(p_gridConnectionID)}, and
     * taking it would print "addressuid.0505010000092894" in a legend. That equality is the exact test for
     * "this owner is a placeholder, not a name", so the address is preferred whenever it holds.
     */
    private static String memberLabel(GridConnection gc) {
        String owner = gc.p_ownerID;
        boolean ownerIsName = owner != null && !owner.isBlank() && !owner.equals(gc.p_gridConnectionID);
        if (ownerIsName) return owner;
        if (gc.p_address != null) {
            String a = gc.p_address.getAddress();
            if (a != null && !a.isBlank()) return a;
        }
        return owner != null && !owner.isBlank() ? owner : gc.p_gridConnectionID;
    }

    /**
     * ChartSankey (AnyLogic {@code ChartSankey/Functions.java f_addFlows}) — the whole-area energy flow diagram:
     * self-consumption (eigen opwek -> verbruik), per-carrier grid import (import -> verbuik) and the two
     * exportable carriers (eigen opwek -> export). Emitted as MWh scalars; the frontend draws an edge only when a
     * value exceeds the AnyLogic 0.001 MWh threshold. The per-carrier import/export getters THROW when a carrier
     * is not active, so we replicate the chart's exact guards on the {@code activeConsumption/Production} subsets.
     */
    private Map<String, Object> sankeyOf(J_RapidRunData r) {
        Map<String, Object> m = new LinkedHashMap<>();
        putD(m, "selfConsumed_MWh", r.getTotalEnergySelfConsumed_MWh());
        putD(m, "importElectricity_MWh", importMWh(r, OL_EnergyCarriers.ELECTRICITY));
        putD(m, "importMethane_MWh", importMWh(r, OL_EnergyCarriers.METHANE));
        putD(m, "importPetroleum_MWh", importMWh(r, OL_EnergyCarriers.PETROLEUM_FUEL));
        putD(m, "importHeat_MWh", importMWh(r, OL_EnergyCarriers.HEAT));
        putD(m, "importHydrogen_MWh", importMWh(r, OL_EnergyCarriers.HYDROGEN));
        putD(m, "exportElectricity_MWh", exportMWh(r, OL_EnergyCarriers.ELECTRICITY));
        putD(m, "exportHydrogen_MWh", exportMWh(r, OL_EnergyCarriers.HYDROGEN));
        return m;
    }

    /** Import MWh for a carrier, guarded exactly like ChartSankey (0 when the carrier is not a consumption carrier). */
    private static double importMWh(J_RapidRunData r, OL_EnergyCarriers ec) {
        return r.activeConsumptionEnergyCarriers.contains(ec) ? r.getTotalImport_MWh(ec) : 0.0;
    }

    /** Export MWh for a carrier, guarded exactly like ChartSankey (0 when the carrier is not a production carrier). */
    private static double exportMWh(J_RapidRunData r, OL_EnergyCarriers ec) {
        return r.activeProductionEnergyCarriers.contains(ec) ? r.getTotalExport_MWh(ec) : 0.0;
    }

    /**
     * ChartNetbelasting (AnyLogic {@code ChartNetbelasting/Functions.java f_addDataToPlots}) — the net electricity
     * load-duration curves (belastingduurkrommes): the ELECTRICITY balance sorted from peak delivery (+kW) down to
     * peak feed-in (-kW), for the whole year and the four AnyLogic sub-plots (jaar / zomer+winter / dag+nacht /
     * weekdag+weekend). Computed by the ported {@link J_LoadDurationCurves} from the exact same ELECTRICITY balance
     * array already emitted as {@code yearBalance_kW}, so this is a faithful port, not a reconstruction. The sorted
     * curves are monotonic, so for the UI payload they are index-downsampled (endpoints — i.e. the peaks — kept
     * exactly); this is a payload concern only, not a physics change. Also emits the contracted-capacity envelope
     * (+delivery / -feed-in) with its known/estimated flags, the peak KPIs, and the flex/growth potential.
     */
    private Map<String, Object> netLoadOf(J_RapidRunData r, double timeStep_h) {
        Map<String, Object> m = new LinkedHashMap<>();
        J_LoadDurationCurves ldc = r.getLoadDurationCurves();
        // Each curve is emitted as {kW: sorted samples, hours: its duration extent} so the frontend plots on a
        // real hours axis (the AnyLogic x = i*timeStep_h), keeping the different-length sub-curves (e.g. weekday
        // vs the shorter weekend) in faithful proportion instead of stretching each to a shared 0-100%.
        m.put("total", curveOf(ldc.loadDuractionCurveTotal_kW, timeStep_h));
        m.put("summer", curveOf(ldc.ds_loadDurationCurveSummer_kW));
        m.put("winter", curveOf(ldc.ds_loadDurationCurveWinter_kW));
        m.put("daytime", curveOf(ldc.ds_loadDurationCurveDaytime_kW));
        m.put("nighttime", curveOf(ldc.ds_loadDurationCurveNighttime_kW));
        m.put("weekday", curveOf(ldc.ds_loadDurationCurveWeekday_kW));
        m.put("weekend", curveOf(ldc.ds_loadDurationCurveWeekend_kW));

        J_ConnectionMetaData cm = r.connectionMetaData;
        putD(m, "contractedDeliveryCapacity_kW", cm.getContractedDeliveryCapacity_kW());
        putD(m, "contractedFeedinCapacity_kW", cm.getContractedFeedinCapacity_kW());
        m.put("deliveryCapacityKnown", cm.getContractedDeliveryCapacityKnown());
        m.put("feedinCapacityKnown", cm.getContractedFeedinCapacityKnown());
        putD(m, "peakDelivery_kW", r.getPeakDelivery_kW());
        putD(m, "peakFeedin_kW", r.getPeakFeedin_kW());

        // Flex/growth potential: getFirst() is null when the delivery capacity is unknown (emit null then).
        var flex = r.getFlexPotential();
        Double growthFactor = flex.getFirst();
        m.put("growthFactor_fr", growthFactor != null && Double.isFinite(growthFactor) ? growthFactor : null);
        Double batteryCap = flex.getSecond();
        m.put("requiredBatteryCapacity_kWh", batteryCap != null && Double.isFinite(batteryCap) ? batteryCap : null);
        return m;
    }

    /**
     * ChartBatteries (AnyLogic {@code ChartBatteries/Functions.java}) — batterij-laadtoestand + cycli + levensduur:
     * de jaar-SOC-reeks (f_addSOC_total r.4-7: {@code getBatteriesSOCts_fr()}, alleen bij capaciteit &gt; 0), de
     * zomer/winter-weekslices (f_addSOC_Week r.17-69 + f_addElectricityGridLoad_Week r.266-366 — zie
     * {@link #batteryWeekOf}), de cycli-KPI's (f_addBatteryKPIs_total r.195-209 / f_addBatteryKPIs_Week r.175-193)
     * en de rainflow-levensduur (r.368-454, VERBATIM incl. bug-compat — zie {@link BatteryRainflow}).
     * Bij capaciteit &le; 0 (bv. "Huidige situatie"): géén reeksen, cycli 0 en levensduur null — exact de guards +
     * "0"/"-"-teksten van het origineel (r.187-189/203-205/377-379); de lege kaart is dan correct gedrag.
     * Reeksen RAW uit getTimeSeries()/getTimeSeries_kW() (serializer-conventie), niet het 3-decimalen-getDataSet-pad.
     */
    private Map<String, Object> batteriesOf(J_RapidRunData r, J_TimeParameters tp) {
        Map<String, Object> m = new LinkedHashMap<>();
        double capacity_MWh = r.assetsMetaData.totalInstalledBatteryStorageCapacity_MWh;
        putD(m, "capacity_MWh", capacity_MWh);
        if (!(capacity_MWh > 0)) { // f_addSOC_total-guard (r.4): geen batterijen -> lege, eerlijke staat
            m.put("cyclesTotal", 0.0);       // t_batteryCycles.setText("0"), r.188/204
            m.put("cyclesSummerWeek", 0.0);
            m.put("cyclesWinterWeek", 0.0);
            m.put("lifetime_yr", null);      // t_batteryLifetime.setText("-"), r.378
            m.put("socYear_fr", null);
            m.put("socResolution_h", null);
            m.put("summerWeek", null);
            m.put("winterWeek", null);
            return m;
        }
        ZeroTimeSeries socTs = r.getBatteriesSOCts_fr(); // opgeslagen energie / capaciteit, J_RapidRunData:766-775
        m.put("socYear_fr", socTs.getTimeSeries());
        putD(m, "socResolution_h", socTs.getSignalResolution_h());
        putD(m, "cyclesTotal", r.getTotalBatteryCycles());           // f_addBatteryKPIs_total r.201
        putD(m, "cyclesSummerWeek", r.getSummerWeekBatteryCycles()); // f_addBatteryKPIs_Week r.182 (isSummerWeek)
        putD(m, "cyclesWinterWeek", r.getWinterWeekBatteryCycles()); // f_addBatteryKPIs_Week r.184
        // Levensduur ALTIJD op de volledige jaar-SOC-reeks (f_addBatteryLifetime r.374), ook in de week-views.
        putD(m, "lifetime_yr", new BatteryRainflow().f_calculateBatteryLifetime_yr(r, socTs.getTimeSeries()));
        m.put("summerWeek", batteryWeekOf(r, tp, socTs, true));
        m.put("winterWeek", batteryWeekOf(r, tp, socTs, false));
        return m;
    }

    /**
     * Eén batterij-weekslice. Met {@code storeTotalAssetFlows} (headless ALTIJD true, EnergyModel:613) is dit de
     * f_addSOC_Week r.20-49 / f_addElectricityGridLoad_Week r.286-321-tak: de PIEKWEEK rond de laagste (zomer)
     * resp. hoogste (winter) elektriciteitsbalans, met het verbatim datumlabel (r.299-312). De capaciteits-
     * envelopreeksen komen — net als in het origineel (r.315-319) — uit de vaste zomer-/winterweek-accumulatoren;
     * het origineel herlabelt daarvan alleen de x-as naar de piekweek (pure presentatie, hier overbodig).
     * De else-tak (vaste week, r.50-67 / r.322-345) is meegeport voor het geval storeTotalAssetFlows ooit false is.
     */
    private Map<String, Object> batteryWeekOf(J_RapidRunData r, J_TimeParameters tp, ZeroTimeSeries socTs, boolean isSummerWeek) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (r.getStoreTotalAssetFlows()) {
            double peakTime_h;
            double peak_kW;
            if (isSummerWeek) { // r.24-30: zomer = piek-invoeding (laagste balans), winter = piek-afname
                peakTime_h = r.getLowestBalanceTime_h(OL_EnergyCarriers.ELECTRICITY);
                peak_kW = -1 * r.getLowestBalance_kW(OL_EnergyCarriers.ELECTRICITY);
            } else {
                peakTime_h = r.getHighestBalanceTime_h(OL_EnergyCarriers.ELECTRICITY);
                peak_kW = r.getHighestBalance_kW(OL_EnergyCarriers.ELECTRICITY);
            }
            double peakWeekStart_h = r.getPeakWeekStart_h(peakTime_h);
            // Labeltekst verbatim r.299-312 (tekens: zomer kijkt naar invoeding, winter naar afname).
            String dateTimeString = f_getDateTimeFromHour(peakTime_h, tp.getStartYear());
            String label;
            if (isSummerWeek) {
                label = peak_kW > 0 ? "Hoogste invoeding op: " + dateTimeString : "Laagste afname op: " + dateTimeString;
            } else {
                label = peak_kW > 0 ? "Hoogste afname op: " + dateTimeString : "Laagste invoeding op: " + dateTimeString;
            }
            m.put("label", label);
            putD(m, "weekStart_h", peakWeekStart_h);
            m.put("soc_fr", sliceSeries(socTs.getTimeSeries(), socTs.getSignalResolution_h(), socTs.getDuration(),
                    peakWeekStart_h, peakWeekStart_h + 24 * 7)); // r.49: getDataSet(start, peakWeekStart, +24*7)
            ZeroAccumulator bal = r.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
            m.put("balance_kW", bal == null ? null : sliceSeries(bal.getTimeSeries_kW(), bal.getSignalResolution_h(),
                    bal.getDuration(), peakWeekStart_h, peakWeekStart_h + 24 * 7)); // r.321: "Netto vermogen"
        } else {
            // Vaste-week-tak (r.52-66/r.323-343); de start-offset van het origineel is alleen x-aslabel-presentatie.
            double weekStart_h = (isSummerWeek ? tp.getStartOfSummerWeek_h() : tp.getStartOfWinterWeek_h()) - tp.getRunStartTime_h();
            if (weekStart_h < 0) weekStart_h += 8760; // r.53-55/60-62
            m.put("label", null);
            putD(m, "weekStart_h", weekStart_h);
            ZeroTimeSeries weekSoc = isSummerWeek ? r.ts_summerWeekBatteriesSOC_fr : r.ts_winterWeekBatteriesSOC_fr;
            m.put("soc_fr", weekSoc == null ? null : weekSoc.getTimeSeries());
            ZeroAccumulator weekBal = (isSummerWeek ? r.am_summerWeekBalanceAccumulators_kW
                    : r.am_winterWeekBalanceAccumulators_kW).get(OL_EnergyCarriers.ELECTRICITY);
            m.put("balance_kW", seriesOf(weekBal)); // r.337/343
        }
        // Capaciteits-envelop (r.315-319/r.333-340): in BEIDE takken de vaste-week-capaciteitsaccumulatoren.
        m.put("deliveryCapacity_kW", seriesOf(isSummerWeek ? r.acc_summerWeekDeliveryCapacity_kW : r.acc_winterWeekDeliveryCapacity_kW));
        m.put("feedinCapacity_kW", seriesOf(isSummerWeek ? r.acc_summerWeekFeedinCapacity_kW : r.acc_winterWeekFeedinCapacity_kW));
        return m;
    }

    /**
     * ChartCO2 (AnyLogic {@code ChartCO2/Functions.java}) — CO2-uitstoot door energie-import, per drager en per
     * maand. Per actieve verbruiks-drager (f_setChartCO2Values r.176, met de warmtenet-guard r.202) wordt de
     * maandreeks berekend met {@link #monthlyCo2Of} (f_calculateMonthlyECCO2Emission_kg r.86-130 VERBATIM).
     * De dragervolgorde is c_defaultOrderEC (ChartCO2/Variables.xml) — deterministisch; het origineel tekent de
     * pie uit een HashMap-keySet (f_setPieChart r.330, volgorde-onbepaald), dus alleen de VOLGORDE is hier
     * genormaliseerd, de waarden niet. "Totaal" (p_totalName) = de elementgewijze som — dat doet de frontend.
     * NIET meegeport: map_customCO2Additions_kg (f_setCustomCO2Map r.132 heeft geen enkele aanroeper in de
     * demo-repo's -> altijd leeg, en de originele guards slaan een lege map over) en de previous-run-vergelijking
     * (headless bestaat er geen previousRapidRunData; de UI vergelijkt via de scenario-baseline).
     */
    private Map<String, Object> co2Of(EnergyModel em, J_RapidRunData r) {
        Map<String, Object> m = new LinkedHashMap<>();
        // c_defaultOrderEC — de vaste dragervolgorde van het origineel (combobox-init r.303-307).
        OL_EnergyCarriers[] order = {OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE,
                OL_EnergyCarriers.PETROLEUM_FUEL, OL_EnergyCarriers.HEAT,
                OL_EnergyCarriers.HYDROGEN, OL_EnergyCarriers.IRON_POWDER};
        List<Object> carriers = new ArrayList<>();
        for (OL_EnergyCarriers ec : order) {
            if (!r.activeConsumptionEnergyCarriers.contains(ec)) continue; // f_setChartCO2Values r.176
            // r.202-204: HEAT telt alleen mee wanneer er echt warmtenet-levering is (districtHeatDelivery_kW).
            if (ec == OL_EnergyCarriers.HEAT
                    && !r.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) continue;
            ZeroAccumulator acc = r.am_totalBalanceAccumulators_kW.get(ec); // r.205-206
            if (acc == null) continue;
            double[] monthly_kg = monthlyCo2Of(em, acc.getTimeSeries_kW(), acc.getSignalResolution_h(), ec);
            double total_kg = 0;
            for (double v : monthly_kg) total_kg += v; // LUXMath.sumArray (r.222/332)
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("carrier", ec.toString());
            c.put("monthly_kg", monthly_kg);
            putD(c, "total_kg", total_kg);
            carriers.add(c);
        }
        m.put("carriers", carriers);
        return m;
    }

    /**
     * f_calculateMonthlyECCO2Emission_kg (ChartCO2/Functions.java r.86-130) VERBATIM: per tijdstap telt alleen
     * IMPORT (max(0, balans), r.115) mee; factor = de life-cycle-catalogus per drager (r.91) behalve
     * ELECTRICITY, die per tijdstap het NEDU/EnergyOpera-uurprofiel leest (r.120-122,
     * pp_CO2EmissionFactorElectricityImport_kgpkWh — headless gevuld in Loader:285). De maand-bucketing
     * incl. de jaar-wrap op maand 11 (r.98-113) is letterlijk overgenomen. Het origineel leest ook
     * p_timeParameters.getTimeStep_h() (r.89) maar gebruikt die nergens — dode regel, hier weggelaten
     * (geen gedragsverschil). Retour in kg; de frontend deelt door 1000 naar ton (f_setMonthlyChart r.74).
     */
    private static double[] monthlyCo2Of(EnergyModel em, double[] ECBalance_kW, double signalResolution_h,
                                         OL_EnergyCarriers EC) {
        double[] startHourPerMonth = em.p_timeParameters.getMonthStartHours();

        double energyCarrierCO2Emission_kg_p_kWh = em.avgc_data.map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh().get(EC);

        double[] monthlyElectricityImportCO2Emission_kg = new double[12];

        int hoursInYear = 8760;
        double modelStartTime_h = em.p_timeParameters.getRunStartTime_h();
        int currentMonth = 11;
        for (int i = 0; i < 11; i++) {
            if (startHourPerMonth[i + 1] >= modelStartTime_h) {
                currentMonth = i;
                break;
            }
        }
        for (int i = 0; i < ECBalance_kW.length; i++) {
            if (currentMonth == 11) {
                if ((i * signalResolution_h + modelStartTime_h) > hoursInYear) {
                    currentMonth = 0;
                }
            } else if (startHourPerMonth[currentMonth + 1] < (i * signalResolution_h + modelStartTime_h) % hoursInYear) {
                currentMonth += 1;
            }

            double currentECImport_kW = Math.max(0, ECBalance_kW[i]);
            if (currentECImport_kW == 0) {
                continue;
            }

            if (EC == OL_EnergyCarriers.ELECTRICITY) {
                energyCarrierCO2Emission_kg_p_kWh = em.pp_CO2EmissionFactorElectricityImport_kgpkWh
                        .getValue((i * signalResolution_h + modelStartTime_h) % hoursInYear);
            }

            double timestepCO2Emission_kg = energyCarrierCO2Emission_kg_p_kWh * currentECImport_kW * signalResolution_h;

            monthlyElectricityImportCO2Emission_kg[currentMonth] += timestepCO2Emission_kg;
        }

        return monthlyElectricityImportCO2Emission_kg;
    }

    /**
     * ChartProfielen (AnyLogic {@code ChartProfielen/Functions.java f_addElectricityFlows_Year} r.49-57) — de
     * per-apparaat-uitsplitsing van de energiestromen: per ACTIEVE asset-flow-categorie
     * ({@code r.assetsMetaData.activeAssetFlows}, een EnumSet -> deterministische ordinal-volgorde) het
     * jaartotaal ({@code getIntegral_MWh}) EN — sinds de jaar-profielen — de jaarreeks zelf.
     *
     * <p>CORRECTIE op de vorige versie van deze noot: die zei dat de accumulatoren alleen bij
     * {@code storeTotalAssetFlows} gevuld zijn. Dat klopt niet. Beide takken van
     * {@code initializeAccumulators} maken ze aan (J_RapidRunData:199 resp. :207) en de metering vult ze
     * onvoorwaardelijk (:741); de vlag bepaalt alleen de RESOLUTIE — 0.25 h (35 040 samples) als hij aan
     * staat, 24.0 h (365 dagwaarden) als hij uit staat. Headless staat hij overal aan: alle drie de
     * constructie-plekken geven {@code true} mee (EnergyModel:819/852/872) en de AnyLogic-regel die hem uit
     * zou zetten staat uitgecommentarieerd in de constructor. De resolutie reist daarom mee in de payload in
     * plaats van afgeleid te worden uit die vlag alleen. De demand/supply-splitsing
     * ({@code v_consumptionAssetFlows}), het elektrisch-filter ({@code v_electricAssetFlows}), de NL-labels
     * ({@code lm_assetFlowLabels}) en de kleuren ({@code cm_assetFlowColors}) zijn UI_Results-constanten en
     * staan — net als EC_NAME/ASSET_NAME/de co2-kleuren — frontend-zijde; hier alleen de faithful enum-naam +
     * het RAW jaarintegraal (serializer-conventie). Additief: raakt geen bestaande sleutel.
     */
    private List<Object> assetFlowsOf(J_RapidRunData r, J_TimeParameters tp) {
        List<Object> flows = new ArrayList<>();
        if (r == null) return flows;
        // storeTotalAssetFlows does NOT decide whether these accumulators exist — both branches of
        // J_RapidRunData.initializeAccumulators create them and f_rapidRunMetering fills them unconditionally
        // (J_RapidRunData:741). What it decides is their RESOLUTION: 0.25 h (35 040 samples) when true,
        // 24.0 h (365 daily averages) when false. The old early-return here therefore suppressed a chart that
        // did have data, just coarser data — corrected, and the note above rewritten.
        boolean full = r.getStoreTotalAssetFlows();
        double duration_h = tp.getRunEndTime_h() - tp.getRunStartTime_h();
        for (OL_AssetFlowCategories ac : r.assetsMetaData.activeAssetFlows) {
            ZeroAccumulator acc = r.am_assetFlowsAccumulators_kW.get(ac);
            if (acc == null) continue;
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("category", ac.toString());
            putD(f, "integral_MWh", acc.getIntegral_MWh());
            // The YEAR series, at whatever resolution the accumulator was built with. `resolution_h` is
            // MEASURED from the array against the run's own duration rather than read off the accumulator:
            // ZeroAccumulator.signalResolution_h is private and the engine is not ours to change this round,
            // and measuring it also keeps the number honest if the two ever disagree.
            double[] s = roundedSeries(seriesOf(acc));
            f.put("series_kW", s);
            putD(f, "resolution_h", s != null && s.length > 0 ? duration_h / s.length : Double.NaN);
            // The flag itself rides along next to its own consequence: the panel enables zooming on exactly
            // this, and a reader comparing payload to engine should not have to infer which one it was.
            f.put("full", full);
            flows.add(f);
        }
        return flows;
    }

    // ---- L5.3: de 4 kosten-charts (ChartEnergyCosts / ChartCAPEXAndOPEX / ChartConnectionCosts /
    // ChartTotalCosts) — kostenberekening SERVER-side (relocatie-principe), leesbaar uit de al gevulde
    // L4-tariefmotor + econ-catalogus (em.avgc_data.economicAVGC()). ------------------------------------------------

    /** c_defaultOrderEC (UI_Results) — de vaste dragervolgorde van de EC-comboboxen (zelfde array als co2Of). */
    private static final OL_EnergyCarriers[] EC_ORDER = {OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE,
            OL_EnergyCarriers.PETROLEUM_FUEL, OL_EnergyCarriers.HEAT,
            OL_EnergyCarriers.HYDROGEN, OL_EnergyCarriers.IRON_POWDER};

    /**
     * c_defaultOrderAssets == c_includeAssetSelection (ChartCAPEXAndOPEX/Variables.xml: identieke 15-lijsten,
     * alle checkboxen standaard aangevinkt) — dus de doorsnede uit f_setChartCAPEXAndOPEXValues r.146-147 is
     * gewoon deze lijst ∩ activeAssets.
     */
    private static final OL_EnergyAssetType[] ASSET_ORDER = {
            OL_EnergyAssetType.STORAGE_ELECTRIC, OL_EnergyAssetType.PHOTOVOLTAIC, OL_EnergyAssetType.HEAT_PUMP_AIR,
            OL_EnergyAssetType.PHOTOTHERMAL, OL_EnergyAssetType.WINDMILL, OL_EnergyAssetType.ELECTROLYSER,
            OL_EnergyAssetType.HYDROGEN_STORAGE, OL_EnergyAssetType.FUEL_CELL, OL_EnergyAssetType.DIESEL_GENERATOR,
            OL_EnergyAssetType.METHANE_GENERATOR, OL_EnergyAssetType.GAS_BURNER, OL_EnergyAssetType.ELECTRIC_VEHICLE,
            OL_EnergyAssetType.ELECTRIC_VAN, OL_EnergyAssetType.ELECTRIC_TRUCK, OL_EnergyAssetType.HYDROGEN_TRUCK};

    /**
     * Model-scope kostenblok: energiekosten + CAPEX/OPEX (in het origineel op ENERGYMODEL-scope ondersteund;
     * alleen GRIDNODE is daar geblokkeerd, f_setChartEnergyCosts r.6-10 / f_setChartCAPEXAndOPEX r.5-9).
     * {@code tariffsAvailable} meldt of de netbeheerder-tariefmotor bestaat: BUSINESSPARK/ENEXIS wel; WOONWIJK/
     * LIANDER landt in het faithful catch-pad van de loader ("No gridOperatorTariffs sheet found ( LIANDER ) ...
     * -> Connection costs chart won't be supported.", Loader:897 = AVGC_data/Functions.java r.175) en
     * heeft dus GEEN aansluit-/totalekosten — de frontend spiegelt die niet-ondersteund-staat.
     */
    private Map<String, Object> modelCostsOf(EnergyModel em, J_RapidRunData r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("tariffsAvailable", em.avgc_data.economicAVGC().getGridOperatorTariffs() != null);
        m.put("energy", energyCostsOf(em, r));
        m.put("capexOpex", capexOpexOf(em, r));
        return m;
    }

    /** Per-GC kostenblok: model-blok + de twee GRIDCONNECTION-only charts (aansluitkosten, totale kosten). */
    private Map<String, Object> gcCostsOf(EnergyModel em, J_RapidRunData r) {
        Map<String, Object> m = modelCostsOf(em, r);
        Map<String, Object> connection = connectionCostsOf(em, r);
        m.put("connection", connection);
        m.put("total", totalCostsOf(em, r, connection));
        return m;
    }

    /**
     * ChartEnergyCosts (f_setChartEnergyCostsValues r.272-385) — per actieve drager (r.287, met de
     * warmtenet-guard r.313) de maandelijkse importkosten en exportopbrengst. De per-drager-decompositie is
     * verliesvrij: het origineel sommeert de per-EC-maandreeksen voor een selectie (r.325-328), dus "Totaal" of
     * één drager is frontend-zijde exact dezelfde optelling. Jaartotalen per drager = LUXMath.sumArray
     * (r.333-335). De previous-run-vergelijking (r.338-374) bestaat headless niet (scenario-baseline in de UI).
     */
    private Map<String, Object> energyCostsOf(EnergyModel em, J_RapidRunData r) {
        List<Object> carriers = new ArrayList<>();
        for (OL_EnergyCarriers ec : EC_ORDER) {
            if (!r.activeEnergyCarriers.contains(ec)) continue; // r.287 (combobox-set r.428: activeEnergyCarriers)
            // r.313-315: HEAT telt alleen mee bij echte warmtenet-levering (districtHeatDelivery_kW).
            if (ec == OL_EnergyCarriers.HEAT
                    && !r.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) continue;
            ZeroAccumulator acc = r.am_totalBalanceAccumulators_kW.get(ec); // r.316-317
            if (acc == null) continue;
            double[] bal = acc.getTimeSeries_kW();
            double res_h = acc.getSignalResolution_h();
            double[] imp = f_calculateMonthlyEnergyImportCosts_eur(em, bal, res_h, ec);
            double[] exp = f_calculateMonthlyEnergyExportRevenue_eur(em, bal, res_h, ec);
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("carrier", ec.toString());
            c.put("monthlyImport_eur", imp);
            c.put("monthlyExport_eur", exp);
            putD(c, "totalImport_eur", LUXMath.sumArray(imp));
            putD(c, "totalExport_eur", LUXMath.sumArray(exp));
            carriers.add(c);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("carriers", carriers);
        return m;
    }

    /**
     * f_calculateMonthlyEnergyImportCosts_eur (ChartEnergyCosts/Functions.java r.160-208) VERBATIM:
     * de energiebelasting wordt ÉÉN keer per drager bepaald uit de POSITIEVE jaarimport (r.167,
     * sumArrayPos * signalResolution -> de staffel/bracket van L4.2), de dragerprijs is de catalogusprijs
     * behalve ELECTRICITY die per tijdstap de day-ahead-prijs leest (r.199-201, eur/MWh / 1000), en op import
     * komt (1 + BTW) x (prijs + belasting) (r.203). De maand-bucketing incl. jaar-wrap (r.174-191) is identiek
     * aan monthlyCo2Of. Dode regels van het origineel (r.163 timeStep_h, r.166 values_dayAhead...) zijn
     * weggelaten — geen gedragsverschil. reductionInEnergyTaxes_eurpyr wordt door de chart nergens toegepast.
     */
    private static double[] f_calculateMonthlyEnergyImportCosts_eur(EnergyModel em, double[] ECBalance_kW,
                                                                    double signalResolution_h, OL_EnergyCarriers EC) {
        double[] startHourPerMonth = em.p_timeParameters.getMonthStartHours();

        double energyCarrierCost_eur_p_kWh = em.avgc_data.economicAVGC().getAvgCostOfEnergyCarrier_eurpkWh(EC);
        double energyTaxes_eur_p_kwh = em.avgc_data.economicAVGC().getEnergyTaxesECImport_eurpkWh(
                EC, LUXMath.sumArrayPos(ECBalance_kW) * signalResolution_h);
        double VAT_fr = em.avgc_data.economicAVGC().getVAT_energy_fr();

        double[] monthlyECImportCosts_euro = new double[12];

        int hoursInYear = 8760;
        double modelStartTime_h = em.p_timeParameters.getRunStartTime_h();
        int currentMonth = 11;
        for (int i = 0; i < 11; i++) {
            if (startHourPerMonth[i + 1] >= modelStartTime_h) {
                currentMonth = i;
                break;
            }
        }

        for (int i = 0; i < ECBalance_kW.length; i++) {
            if (currentMonth == 11) {
                if ((i * signalResolution_h + modelStartTime_h) > hoursInYear) {
                    currentMonth = 0;
                }
            } else if (startHourPerMonth[currentMonth + 1] < (i * signalResolution_h + modelStartTime_h) % hoursInYear) {
                currentMonth += 1;
            }

            double currentECImport_kW = Math.max(0, ECBalance_kW[i]);
            if (currentECImport_kW == 0) {
                continue;
            }

            if (EC == OL_EnergyCarriers.ELECTRICITY) {
                energyCarrierCost_eur_p_kWh = em.pp_dayAheadElectricityPricing_eurpMWh
                        .getValue((i * signalResolution_h + modelStartTime_h) % hoursInYear) / 1000.0;
            }

            monthlyECImportCosts_euro[currentMonth] +=
                    (1 + VAT_fr) * ((energyCarrierCost_eur_p_kWh + energyTaxes_eur_p_kwh) * currentECImport_kW * signalResolution_h);
        }

        return monthlyECImportCosts_euro;
    }

    /**
     * f_calculateMonthlyEnergyExportRevenue_eur (r.210-254) VERBATIM: export (max(0, -balans)) x dragerprijs
     * (ELECTRICITY: day-ahead per tijdstap) — ZONDER belasting en ZONDER BTW (r.249), exact het origineel.
     */
    private static double[] f_calculateMonthlyEnergyExportRevenue_eur(EnergyModel em, double[] ECBalance_kW,
                                                                      double signalResolution_h, OL_EnergyCarriers EC) {
        double[] startHourPerMonth = em.p_timeParameters.getMonthStartHours();

        double energyCarrierCost_eur_p_kWh = em.avgc_data.economicAVGC().getAvgCostOfEnergyCarrier_eurpkWh(EC);

        double[] monthlyECExportRevenue_euro = new double[12];

        int hoursInYear = 8760;
        double modelStartTime_h = em.p_timeParameters.getRunStartTime_h();
        int currentMonth = 11;
        for (int i = 0; i < 11; i++) {
            if (startHourPerMonth[i + 1] >= modelStartTime_h) {
                currentMonth = i;
                break;
            }
        }
        for (int i = 0; i < ECBalance_kW.length; i++) {
            if (currentMonth == 11) {
                if ((i * signalResolution_h + modelStartTime_h) > hoursInYear) {
                    currentMonth = 0;
                }
            } else if (startHourPerMonth[currentMonth + 1] < (i * signalResolution_h + modelStartTime_h) % hoursInYear) {
                currentMonth += 1;
            }

            double currentECExport_kW = Math.max(0, -ECBalance_kW[i]);
            if (currentECExport_kW == 0) {
                continue;
            }

            if (EC == OL_EnergyCarriers.ELECTRICITY) {
                energyCarrierCost_eur_p_kWh = em.pp_dayAheadElectricityPricing_eurpMWh
                        .getValue((i * signalResolution_h + modelStartTime_h) % hoursInYear) / 1000.0;
            }

            monthlyECExportRevenue_euro[currentMonth] += energyCarrierCost_eur_p_kWh * currentECExport_kW * signalResolution_h;
        }

        return monthlyECExportRevenue_euro;
    }

    /**
     * ChartCAPEXAndOPEX (f_setChartCAPEXAndOPEXValues r.127-202) — per actief asset-type (∩
     * c_includeAssetSelection = de volledige ASSET_ORDER-lijst) de catalogus-levensduur en de jaarlijkse
     * CAPEX/OPEX: CAPEX/jr = (capaciteit x eur/kW + aantal x basisbedrag) / levensduur; OPEX/jr = capaciteit x
     * eur/kW/jr + aantal x basisbedrag/jr (r.166-170, alleen bij aantal > 0). VAT_CAPEXAndOPEX_fr wordt door de
     * chart nergens toegepast — hier dus ook niet. "Totaal" (levensduur vast 20 jaar, r.192-197) en de
     * lifetime-totalen (x levensduur, f_setYearlyKPIs r.209-212) zijn presentatie -> frontend.
     */
    private Map<String, Object> capexOpexOf(EnergyModel em, J_RapidRunData r) {
        List<Object> assets = new ArrayList<>();
        for (OL_EnergyAssetType assetType : ASSET_ORDER) {
            if (!r.assetsMetaData.getActiveAssets().contains(assetType)) continue;
            double numberOfAssets = r.assetsMetaData.getNumberOfActiveAssets(assetType);
            double assetCapacity_kW = r.assetsMetaData.getActiveAssetCapacity_kW(assetType);
            double assetExpectedLifeTime_yr = em.avgc_data.economicAVGC().getAvgAssetLifeTime_yr(assetType);
            double CAPEX_eurpyr = 0;
            double OPEX_eurpyr = 0;
            if (numberOfAssets > 0) { // r.166-170
                CAPEX_eurpyr = (assetCapacity_kW * em.avgc_data.economicAVGC().getAvgAssetSizeDependentCAPEX_eurpkW(assetType)
                        + numberOfAssets * em.avgc_data.economicAVGC().getAvgAssetBaseCAPEX_eur(assetType)) / assetExpectedLifeTime_yr;
                OPEX_eurpyr = assetCapacity_kW * em.avgc_data.economicAVGC().getAvgAssetSizeDependentOPEX_eurpkWpyr(assetType)
                        + numberOfAssets * em.avgc_data.economicAVGC().getAvgAssetBaseOPEX_eurpyr(assetType);
            }
            Map<String, Object> a = new LinkedHashMap<>();
            a.put("asset", assetType.toString());
            putD(a, "count", numberOfAssets);
            putD(a, "capacity_kW", assetCapacity_kW);
            putD(a, "lifetime_yr", assetExpectedLifeTime_yr);
            putD(a, "capex_eurpyr", CAPEX_eurpyr);
            putD(a, "opex_eurpyr", OPEX_eurpyr);
            assets.add(a);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("assets", assets);
        return m;
    }

    /**
     * ChartConnectionCosts (f_setYearlyKPIs r.230-248 + f_setMonthlyChart r.168-228) — de vier
     * jaarcomponenten via de L4.1-tariefmotor (BYTE-identieke GridOperatorTariffsEnexis_2025) op de
     * ELECTRICITY-balans + connectionMetaData van deze scope, plus de maandopbouw van de stapelstaafjes
     * (fysiek/contract = jaarbedrag/12, r.176-177; transport/piek per maand, r.183-186). Transport rekent
     * alleen over LEVERING (f_calculateTotalTransportCosts_eur r.324: MonthlyElectricityDelivery, max(0, .)),
     * piek over de maandelijkse leveringspiek (r.330). Retourneert NULL wanneer de tariefmotor ontbreekt
     * (WOONWIJK/LIANDER-catch-pad) — het origineel zou hier NPE'en; de loader kondigt het faithful gedrag aan:
     * "Connection costs chart won't be supported" (Loader:897).
     */
    private Map<String, Object> connectionCostsOf(EnergyModel em, J_RapidRunData r) {
        I_GridOperatorTariffs tariffs = em.avgc_data.economicAVGC().getGridOperatorTariffs();
        if (tariffs == null) return null;
        ZeroAccumulator acc = r.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY); // r.25
        if (acc == null) return null;
        double[] netLoad_kW = acc.getTimeSeries_kW();
        J_ConnectionMetaData cm = r.connectionMetaData;

        double physical_eurpyr = tariffs.getPhysicalCapacityCost_eurpyr(cm);      // f_calculatePhysicalConnectionCosts_eurpyr r.312-315
        double contract_eurpyr = tariffs.getContractCapacityCost_eurpyr(cm);      // f_calculateContractConnectionCosts_eurpyr r.317-320
        double[] monthlyDelivery_kWh = f_calculateMonthlyElectricityDelivery_kWh(em, netLoad_kW);
        double[] monthlyPeak_kW = f_calculateMonthlyPeakElectricityDelivery_kW(em, netLoad_kW);
        double transport_eur = tariffs.getTransportCost_eur(cm, LUXMath.sumArray(monthlyDelivery_kWh)); // r.322-326
        double peak_eur = tariffs.getMonthlyPeakCost_eur(cm, LUXMath.sumArray(monthlyPeak_kW));         // r.328-332

        double[] monthlyTransport_eur = new double[12];
        double[] monthlyPeak_eur = new double[12];
        for (int i = 0; i < 12; i++) { // f_setMonthlyChart r.183-186
            monthlyTransport_eur[i] = tariffs.getTransportCost_eur(cm, monthlyDelivery_kWh[i]);
            monthlyPeak_eur[i] = tariffs.getMonthlyPeakCost_eur(cm, monthlyPeak_kW[i]);
        }

        Map<String, Object> m = new LinkedHashMap<>();
        putD(m, "physical_eurpyr", physical_eurpyr);
        putD(m, "contract_eurpyr", contract_eurpyr);
        putD(m, "transport_eur", transport_eur);
        putD(m, "peak_eur", peak_eur);
        putD(m, "total_eur", physical_eurpyr + contract_eurpyr + transport_eur + peak_eur); // r.239-240
        putD(m, "monthlyPhysical_eur", physical_eurpyr / 12.0); // r.176
        putD(m, "monthlyContract_eur", contract_eurpyr / 12.0); // r.177
        m.put("monthlyTransport_eur", monthlyTransport_eur);
        m.put("monthlyPeak_eur", monthlyPeak_eur);
        return m;
    }

    /**
     * f_calculateMonthlyElectricityDelivery_kWh (ChartConnectionCosts r.129-147) VERBATIM: maandbuckets op
     * i*timeStep_h ZONDER modelstart-offset of jaar-wrap (bewust anders dan de energie/CO2-bucketing — het
     * origineel gebruikt hier een simpelere klok); som van max(0, balans) x timeStep.
     */
    private static double[] f_calculateMonthlyElectricityDelivery_kWh(EnergyModel em, double[] netLoad_kW) {
        double[] startHourPerMonth = em.p_timeParameters.getMonthStartHours();
        double timeStep_h = em.p_timeParameters.getTimeStep_h();

        double[] monthlyElectricityDelivery_kWh = new double[12];
        int currentMonth = 0;
        for (int i = 0; i < netLoad_kW.length; i++) {
            if (currentMonth != 11 && startHourPerMonth[currentMonth + 1] < i * timeStep_h) {
                currentMonth += 1;
            }
            monthlyElectricityDelivery_kWh[currentMonth] += Math.max(0, netLoad_kW[i]) * timeStep_h;
        }
        return monthlyElectricityDelivery_kWh;
    }

    /** f_calculateMonthlyPeakElectricityDelivery_kW (r.71-89) VERBATIM: maandmaximum van de leverings-balans. */
    private static double[] f_calculateMonthlyPeakElectricityDelivery_kW(EnergyModel em, double[] netLoad_kW) {
        double[] startHourPerMonth = em.p_timeParameters.getMonthStartHours();
        double timeStep_h = em.p_timeParameters.getTimeStep_h();

        double[] monthlyPeakElectricityDelivery_kW = new double[12];
        int currentMonth = 0;
        for (int i = 0; i < netLoad_kW.length; i++) {
            if (currentMonth != 11 && startHourPerMonth[currentMonth + 1] < i * timeStep_h) {
                currentMonth += 1;
            }
            monthlyPeakElectricityDelivery_kW[currentMonth] = Math.max(monthlyPeakElectricityDelivery_kW[currentMonth], netLoad_kW[i]);
        }
        return monthlyPeakElectricityDelivery_kW;
    }

    /**
     * ChartTotalCosts (f_setChartTotalCosts r.19-35) — de drie jaarposten + som: energiekosten
     * (f_getTotalEnergyCosts_eurpyr r.387-418, in exact dezelfde sommatievolgorde herhaald), aansluitkosten
     * (f_calculateTotalConnectionCosts_eurpyr = de total_eur uit het connection-blok) en CAPEX & OPEX
     * (f_getTotalCAPEXAndOPEXCosts_eurpyr r.45-77: som van de jaarbedragen, GEEN levensduur-factor). NULL
     * zonder tariefmotor — de aansluitkosten-post is dan niet berekenbaar (zelfde WW/LIANDER-pad als hierboven).
     */
    private Map<String, Object> totalCostsOf(EnergyModel em, J_RapidRunData r, Map<String, Object> connection) {
        if (connection == null) return null;
        Object connTotal = connection.get("total_eur");
        if (!(connTotal instanceof Double)) return null;

        // f_getTotalEnergyCosts_eurpyr r.389-415: eerst per maand over de dragers sommeren, dan netto per
        // maand (import - export), dan sumArray — die volgorde exact aangehouden.
        double[] monthlyImport_eur = new double[12];
        double[] monthlyExport_eur = new double[12];
        for (OL_EnergyCarriers ec : r.activeEnergyCarriers) {
            if (ec == OL_EnergyCarriers.HEAT
                    && !r.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) continue;
            ZeroAccumulator acc = r.am_totalBalanceAccumulators_kW.get(ec);
            if (acc == null) continue;
            double[] imp = f_calculateMonthlyEnergyImportCosts_eur(em, acc.getTimeSeries_kW(), acc.getSignalResolution_h(), ec);
            double[] exp = f_calculateMonthlyEnergyExportRevenue_eur(em, acc.getTimeSeries_kW(), acc.getSignalResolution_h(), ec);
            for (int i = 0; i < 12; i++) {
                monthlyImport_eur[i] += imp[i];
                monthlyExport_eur[i] += exp[i];
            }
        }
        double energy_eurpyr = 0;
        for (int i = 0; i < 12; i++) energy_eurpyr += monthlyImport_eur[i] - monthlyExport_eur[i];

        // f_getTotalCAPEXAndOPEXCosts_eurpyr r.45-77: dezelfde asset-loop als capexOpexOf, som van de jaarbedragen.
        double capexOpex_eurpyr = 0;
        for (OL_EnergyAssetType assetType : ASSET_ORDER) {
            if (!r.assetsMetaData.getActiveAssets().contains(assetType)) continue;
            double numberOfAssets = r.assetsMetaData.getNumberOfActiveAssets(assetType);
            if (numberOfAssets > 0) {
                double assetCapacity_kW = r.assetsMetaData.getActiveAssetCapacity_kW(assetType);
                capexOpex_eurpyr += (assetCapacity_kW * em.avgc_data.economicAVGC().getAvgAssetSizeDependentCAPEX_eurpkW(assetType)
                        + numberOfAssets * em.avgc_data.economicAVGC().getAvgAssetBaseCAPEX_eur(assetType))
                        / em.avgc_data.economicAVGC().getAvgAssetLifeTime_yr(assetType)
                        + assetCapacity_kW * em.avgc_data.economicAVGC().getAvgAssetSizeDependentOPEX_eurpkWpyr(assetType)
                        + numberOfAssets * em.avgc_data.economicAVGC().getAvgAssetBaseOPEX_eurpyr(assetType);
            }
        }

        double connection_eurpyr = (Double) connTotal;
        Map<String, Object> m = new LinkedHashMap<>();
        putD(m, "energy_eurpyr", energy_eurpyr);
        putD(m, "connection_eurpyr", connection_eurpyr);
        putD(m, "capexOpex_eurpyr", capexOpex_eurpyr);
        putD(m, "total_eurpyr", energy_eurpyr + connection_eurpyr + capexOpex_eurpyr); // r.34
        return m;
    }

    /**
     * Index-slice [accStartTime_h, accEndTime_h) uit een raw reeks — exact de indexrekenkunde van
     * {@code ZeroTimeSeries.getDataSet(start, accStart, accEnd)} (ZeroTimeSeries:212-231: roundToInt + clamps),
     * maar RAW, zonder de 3-decimalen-afronding van dat presentatiepad (serializer-conventie, zie klasse-javadoc).
     */
    private static double[] sliceSeries(double[] src, double resolution_h, double duration_h,
                                        double accStartTime_h, double accEndTime_h) {
        if (src == null) return null;
        int startIdx = Math.max(0, roundToInt(accStartTime_h / resolution_h));
        int endIdx = Math.min(roundToInt(accEndTime_h / resolution_h), roundToInt(duration_h / resolution_h));
        endIdx = Math.min(endIdx, src.length);   // extra array-guard, wijzigt het origineel-gedrag niet
        startIdx = Math.min(startIdx, endIdx);
        return Arrays.copyOfRange(src, startIdx, endIdx);
    }

    /**
     * f_getDateTimeFromHour (ChartBatteries r.254-264) VERBATIM — "dd-MM-yyyy HH:mm" bij een uur-van-het-jaar.
     * Het startjaar komt headless uit J_TimeParameters (het origineel leest het via uI_Results.energyModel).
     */
    private static String f_getDateTimeFromHour(double peakTime_h, int startYear) {
        int dayOfYear = (int) Math.floor(peakTime_h / 24) + 1;
        int hourOfDay = roundToInt(peakTime_h % 24);
        java.time.LocalDate date = java.time.LocalDate.ofYearDay(startYear, dayOfYear);
        java.time.LocalDateTime dateTime = date.atStartOfDay().plusHours(hourOfDay);
        java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
        return dateTime.format(formatter);
    }

    /**
     * De rainflow-levensduurberekening van ChartBatteries (Functions.java r.368-454), VERBATIM geport.
     * {@code v_cycleCount} is in het origineel een agent-variabele die f_calculateAverageDoD_fr schrijft en
     * f_calculateBatteryLifetime_yr daarna leest; hier een instantieveld zodat die koppeling exact behouden
     * blijft (één wegwerp-instantie per aanroep — de HTTP-server kan concurrent serialiseren).
     * BUG-COMPAT (ijzeren regel): r.386 berekent {@code totalYearlyCycles} maar r.395 deelt door
     * {@code v_cycleCount} — de dode variabele blijft staan en de deling blijft door de rainflow-telling gaan.
     * Kan NaN/Infinity opleveren (bv. vlakke SOC: averageDoD = 0/0) — putD maakt daar JSON null van.
     */
    private static final class BatteryRainflow {
        private double v_cycleCount;

        /** f_calculateBatteryLifetime_yr — r.382-398 VERBATIM. */
        double f_calculateBatteryLifetime_yr(J_RapidRunData dataObject, double[] arraySoC_fr) {
            double averageDoD = f_calculateAverageDoD_fr(arraySoC_fr);

            @SuppressWarnings("unused") // dood in het origineel (r.386 vs r.395) — bewust behouden (bug-compat)
            double totalYearlyCycles = dataObject.getTotalBatteryCycles(); // Defined that total annual energy charged/battery capacity

            // function and parameters (li-ion) are extracted from source:
            // https://www.researchgate.net/publication/330142356_Optimal_Operational_Planning_of_Scalable_DC_Microgrid_with_Demand_Response_Islanding_and_Battery_Degradation_Cost_Considerations
            double alpha = -5440.35;
            double beta = 1191.54;

            double batteryCycleLife_cycles = alpha * Math.log(averageDoD) + beta;
            double lifetimeBattery_yr = batteryCycleLife_cycles / v_cycleCount;
            return lifetimeBattery_yr;
        }

        /** f_calculateAverageDoD_fr — r.400-434 VERBATIM (rainflow-paring van keerpunten). */
        double f_calculateAverageDoD_fr(double[] arraySoC_fr) {
            v_cycleCount = 0; // Cycle is NOT defined as amount of chargeEnergy/batteryCapacity; but rather as a count of activities
            double cumulativeDoD = 0;

            ArrayList<Double> localBatteryTurningPoints_fr = f_calculateTurningPoints(arraySoC_fr);

            while (localBatteryTurningPoints_fr.size() > 2) {
                boolean hasFoundCycle = false;
                for (int i = 0; i < localBatteryTurningPoints_fr.size() - 2; i++) {

                    if (Math.abs(localBatteryTurningPoints_fr.get(i + 1) - localBatteryTurningPoints_fr.get(i + 2))
                            <= Math.abs(localBatteryTurningPoints_fr.get(i) - localBatteryTurningPoints_fr.get(i + 1))) { // abs(Y-Z) <= abs(Z-Y)
                        cumulativeDoD += Math.abs(localBatteryTurningPoints_fr.get(i + 1) - localBatteryTurningPoints_fr.get(i + 2));
                        localBatteryTurningPoints_fr.remove(i + 2); // Remove Z first, otherwise order changes
                        localBatteryTurningPoints_fr.remove(i + 1); // Remove Y
                        v_cycleCount += 1; // Remove 2 point-> 2lines -> 2 half cycles -> 1 full cycle
                        hasFoundCycle = true;
                        break;
                        // charge or discharge is or is not included in DoD -> TBD; so amountOfCycles could be 0.5 (if we had additional while loop) or 1
                    }
                }
                if (!hasFoundCycle) {
                    break; // fail safe to prevent stuck in loop
                }
            }

            // Add final residual half-cycle
            if (localBatteryTurningPoints_fr.size() > 1) {
                cumulativeDoD += Math.abs(localBatteryTurningPoints_fr.get(0) - localBatteryTurningPoints_fr.get(1));
                v_cycleCount += 0.5;
            }

            double averageDoD = cumulativeDoD / v_cycleCount;
            return averageDoD;
        }

        /** f_calculateTurningPoints — r.436-454 VERBATIM (lokale extrema van de SOC-reeks, op 8 decimalen). */
        ArrayList<Double> f_calculateTurningPoints(double[] arraySoC_fr) {
            double[] previousTwoBatterySoC_fr = new double[]{0, 0};
            ArrayList<Double> batteryTurningPoints_fr = new ArrayList<>();

            for (double SoC_fr : arraySoC_fr) {
                SoC_fr = roundToDecimal(SoC_fr, 8);

                if (previousTwoBatterySoC_fr[0] >= previousTwoBatterySoC_fr[1] && previousTwoBatterySoC_fr[1] < SoC_fr) {
                    batteryTurningPoints_fr.add(previousTwoBatterySoC_fr[1]);
                } else if (previousTwoBatterySoC_fr[0] <= previousTwoBatterySoC_fr[1] && previousTwoBatterySoC_fr[1] > SoC_fr) {
                    batteryTurningPoints_fr.add(previousTwoBatterySoC_fr[1]);
                }
                previousTwoBatterySoC_fr[0] = previousTwoBatterySoC_fr[1];
                previousTwoBatterySoC_fr[1] = SoC_fr;
            }
            return batteryTurningPoints_fr;
        }
    }

    /** Max points emitted per (monotonic) load-duration curve in the UI payload — the peaks (endpoints) are kept. */
    private static final int CURVE_MAX_POINTS = 2000;

    /** A load-duration curve from the raw total array: {@code {kW: downsampled samples, hours: (len-1)*timeStep}}. */
    private static Map<String, Object> curveOf(double[] raw, double timeStep_h) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kW", downsample(raw, CURVE_MAX_POINTS));
        m.put("hours", raw == null || raw.length == 0 ? 0.0 : (raw.length - 1) * timeStep_h);
        return m;
    }

    /** A load-duration curve from a {@link DataSet}: {@code {kW: downsampled Y samples, hours: last X}}. */
    private static Map<String, Object> curveOf(com.anylogic.engine.analysis.DataSet ds) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (ds == null || ds.size() == 0) {
            m.put("kW", null);
            m.put("hours", 0.0);
            return m;
        }
        int n = ds.size();
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) ys[i] = ds.getY(i);
        m.put("kW", downsample(ys, CURVE_MAX_POINTS));
        m.put("hours", ds.getX(n - 1)); // AnyLogic x = i*timeStep_h, so the last X is the curve's hour extent
        return m;
    }

    /** Evenly index-sample {@code src} to at most {@code max} points, always keeping the first and last (peaks). */
    private static double[] downsample(double[] src, int max) {
        if (src == null || src.length <= max) return src;
        double[] out = new double[max];
        for (int j = 0; j < max; j++) {
            out[j] = src[(int) Math.round((long) j * (src.length - 1) / (double) (max - 1))];
        }
        return out;
    }

    private Map<String, Object> timeParams(EnergyModel em) {
        J_TimeParameters tp = em.p_timeParameters;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("timeStep_h", tp.getTimeStep_h());
        m.put("runStartTime_h", tp.getRunStartTime_h());
        m.put("runEndTime_h", tp.getRunEndTime_h());
        m.put("steps", (int) Math.round((tp.getRunEndTime_h() - tp.getRunStartTime_h()) / tp.getTimeStep_h()));
        return m;
    }

    /** Model-level KPIs computed by f_calculateKPIs (EnergyModel fields) — the headline numbers. */
    private Map<String, Object> modelKpis(EnergyModel em) {
        Map<String, Object> m = new LinkedHashMap<>();
        putD(m, "totalEnergyProduced_MWh", em.v_totalEnergyProduced_MWh);
        putD(m, "totalEnergyConsumed_MWh", em.v_totalEnergyConsumed_MWh);
        putD(m, "totalEnergyImport_MWh", em.v_totalEnergyImport_MWh);
        putD(m, "totalEnergyExport_MWh", em.v_totalEnergyExport_MWh);
        putD(m, "totalEnergyCurtailed_MWh", em.v_totalEnergyCurtailed_MWh);
        putD(m, "totalElectricityProduced_MWh", em.v_totalElectricityProduced_MWh);
        putD(m, "totalElectricityConsumed_MWh", em.v_totalElectricityConsumed_MWh);
        putD(m, "totalElectricitySelfConsumed_MWh", em.v_totalElectricitySelfConsumed_MWh);
        putD(m, "individualSelfConsumption_fr", em.v_individualSelfConsumption_fr);
        putD(m, "collectiveSelfConsumption_fr", em.v_collectiveSelfConsumption_fr);
        putD(m, "individualSelfSufficiency_fr", em.v_individualSelfSufficiency_fr);
        // --- G3-U0: the MODEL-SCOPE self-sufficiency/self-consumption pair. APPENDED at the end; no existing
        // key is moved, renamed or removed. These are the two numbers the engine itself prints
        // (EnergyModel:1289 "Energy selfconsumption" and EnergyModel:1300 "Energy selfsufficiency (via import
        // calc)") and they are what the AnyLogic KPI card "Zelfvoorzienendheid" showed
        // (zero_results_UI ChartKPISummary/Functions.java f_setKPIs r.42:
        //     KPIselfsufficiency_pct = getTotalEnergySelfConsumed_MWh() / getTotalEnergyConsumed_MWh() * 100).
        // UI TAIL STRIPPED AND DECLARED: r.44-83 of that function (DecimalFormat("0.0"), the MWh->GWh switch,
        // every t_*.setText, the previous-run arrows/colours) is presentation and stays frontend-side; only the
        // ratio is served here, RAW (serializer convention).
        // Definition note: the chart divides the J_RapidRunData getter max(0, consumed - import) by consumed,
        // while v_modelSelfSufficiency_fr divides consumed - (import + max(0, -deltaStored)) by consumed
        // (EnergyModel:1277/1297). The two differ ONLY by the max(0, -deltaStored) term and are bit-identical
        // whenever stored energy did not decrease. MEASURED 2026-07-25 on BUSINESSPARK "Huidige situatie":
        // both 0.303996178929886 (deltaStored = +0.1458 MWh, so the term is 0).
        putD(m, "totalEnergySelfConsumed_MWh", em.v_totalEnergySelfConsumed_MWh);
        putD(m, "modelSelfConsumption_fr", em.v_modelSelfConsumption_fr);
        putD(m, "modelSelfSufficiency_fr", em.v_modelSelfSufficiency_fr);
        return m;
    }

    /**
     * One results document per scope, from the J_RapidRunData getters (+ optional series). Scope identity is
     * passed explicitly rather than via I_EnergyData: the ported EnergyModel/GridConnection define the
     * getScope()/getRapidRunData() methods but the extractor dropped the {@code implements I_EnergyData}
     * clause (same omission as I_AssetOwner), so there is no common supertype to accept here.
     */
    private Map<String, Object> scopeDoc(String scope, String id, Boolean active, J_RapidRunData r, boolean includeSeries) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("scope", scope);
        if (id != null) m.put("id", id);
        if (active != null) m.put("active", active);
        if (r == null) {
            m.put("rapidRunData", null);
            return m;
        }
        Map<String, Object> kpi = new LinkedHashMap<>();
        putD(kpi, "totalEnergyProduced_MWh", r.getTotalEnergyProduced_MWh());
        putD(kpi, "totalEnergyConsumed_MWh", r.getTotalEnergyConsumed_MWh());
        putD(kpi, "totalEnergyImport_MWh", r.getTotalEnergyImport_MWh());
        putD(kpi, "totalEnergyExport_MWh", r.getTotalEnergyExport_MWh());
        putD(kpi, "totalEnergyCurtailed_MWh", r.getTotalEnergyCurtailed_MWh());
        putD(kpi, "totalEnergySelfConsumed_MWh", r.getTotalEnergySelfConsumed_MWh());
        putD(kpi, "totalElectricityProduced_MWh", r.getTotalElectricityProduced_MWh());
        putD(kpi, "totalElectricityConsumed_MWh", r.getTotalElectricityConsumed_MWh());
        putD(kpi, "totalElectricitySelfConsumed_MWh", r.getTotalElectricitySelfConsumed_MWh());
        putD(kpi, "peakDelivery_kW", r.getPeakDelivery_kW());
        putD(kpi, "peakFeedin_kW", r.getPeakFeedin_kW());
        putD(kpi, "highestBalanceElectricity_kW", safeBalance(r, true));
        putD(kpi, "lowestBalanceElectricity_kW", safeBalance(r, false));
        m.put("kpis", kpi);

        // Full-sim ELECTRICITY balance series (the sentinel trace the parity harness diffs bit-for-bit).
        ZeroAccumulator bal = r.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
        if (bal != null) {
            Map<String, Object> series = new LinkedHashMap<>();
            series.put("signalResolution_h", bal.getSignalResolution_h());
            double[] ts = bal.getTimeSeries_kW();
            series.put("length", ts.length);
            putD(series, "integral_MWh", bal.getIntegral_MWh());
            if (includeSeries) series.put("values_kW", ts); // RAW (bit-identical parity target)
            m.put("electricityBalance", series);
        }
        return m;
    }

    private static double safeBalance(J_RapidRunData r, boolean highest) {
        try {
            return highest ? r.getHighestBalance_kW(OL_EnergyCarriers.ELECTRICITY)
                           : r.getLowestBalance_kW(OL_EnergyCarriers.ELECTRICITY);
        } catch (RuntimeException e) {
            return Double.NaN; // ELECTRICITY not active for this scope
        }
    }

    /** JSON has no NaN/Infinity — emit non-finite doubles as null. */
    private static void putD(Map<String, Object> m, String key, double v) {
        m.put(key, Double.isFinite(v) ? v : null);
    }

    private static Double finiteOrNull(double v) {
        return Double.isFinite(v) ? v : null;
    }

    private static Double finiteOrNull(Double v) {
        return (v != null && Double.isFinite(v)) ? v : null;
    }

    private static List<Double> toList(double[] arr) {
        if (arr == null) return null;
        List<Double> list = new ArrayList<>(arr.length);
        for (double v : arr) list.add(v);
        return list;
    }

    public TimeParametersDto timeParametersDto(EnergyModel em) {
        J_TimeParameters tp = em.p_timeParameters;
        if (tp == null) return new TimeParametersDto();
        return new TimeParametersDto(
                finiteOrNull(tp.getTimeStep_h()),
                finiteOrNull(tp.getRunStartTime_h()),
                finiteOrNull(tp.getRunEndTime_h()),
                (int) Math.round((tp.getRunEndTime_h() - tp.getRunStartTime_h()) / tp.getTimeStep_h())
        );
    }

    public ResultsKpisDto resultsKpisDto(EnergyModel em) {
        double closure = em.v_totalEnergyImport_MWh + em.v_totalEnergyProduced_MWh
                - (em.v_totalEnergyExport_MWh + em.v_totalEnergyConsumed_MWh + em.v_totalDeltaStoredEnergy_MWh);
        return new ResultsKpisDto(
                finiteOrNull(em.v_totalEnergyProduced_MWh),
                finiteOrNull(em.v_totalEnergyConsumed_MWh),
                finiteOrNull(em.v_totalEnergyImport_MWh),
                finiteOrNull(em.v_totalEnergyExport_MWh),
                finiteOrNull(em.v_totalEnergyCurtailed_MWh),
                finiteOrNull(em.v_totalElectricityProduced_MWh),
                finiteOrNull(em.v_totalElectricityConsumed_MWh),
                finiteOrNull(em.v_totalElectricitySelfConsumed_MWh),
                finiteOrNull(em.v_individualSelfConsumption_fr),
                finiteOrNull(em.v_collectiveSelfConsumption_fr),
                finiteOrNull(em.v_individualSelfSufficiency_fr),
                finiteOrNull(em.v_totalEnergySelfConsumed_MWh),
                finiteOrNull(em.v_modelSelfConsumption_fr),
                finiteOrNull(em.v_modelSelfSufficiency_fr),
                finiteOrNull(em.v_batteryStoredEnergyDeltaSinceStart_MWh),
                finiteOrNull(closure)
        );
    }

    public ResultsKpisDto rapidRunResultsKpisDto(J_RapidRunData r) {
        if (r == null) return null;
        double consumedElec = r.getTotalElectricityConsumed_MWh();
        double producedElec = r.getTotalElectricityProduced_MWh();
        double consumedEnergy = r.getTotalEnergyConsumed_MWh();
        double selfConsumedEnergy = r.getTotalEnergySelfConsumed_MWh();
        double selfConsumedElec = r.getTotalElectricitySelfConsumed_MWh();
        return new ResultsKpisDto(
                finiteOrNull(r.getTotalEnergyProduced_MWh()),
                finiteOrNull(consumedEnergy),
                finiteOrNull(r.getTotalEnergyImport_MWh()),
                finiteOrNull(r.getTotalEnergyExport_MWh()),
                finiteOrNull(r.getTotalEnergyCurtailed_MWh()),
                finiteOrNull(producedElec),
                finiteOrNull(consumedElec),
                finiteOrNull(selfConsumedElec),
                null,
                producedElec > 0 ? finiteOrNull(selfConsumedElec / producedElec) : null,
                null,
                finiteOrNull(selfConsumedEnergy),
                producedElec > 0 ? finiteOrNull(selfConsumedElec / producedElec) : null,
                consumedEnergy > 0 ? finiteOrNull(selfConsumedEnergy / consumedEnergy) : null,
                null,
                null
        );
    }

    public ScopeKpisDto scopeKpisDto(J_RapidRunData r) {
        if (r == null) return null;
        return new ScopeKpisDto(
                finiteOrNull(r.getTotalElectricityProduced_MWh()),
                finiteOrNull(r.getTotalElectricityConsumed_MWh()),
                finiteOrNull(r.getTotalEnergyImport_MWh()),
                finiteOrNull(r.getTotalEnergyExport_MWh()),
                finiteOrNull(r.getPeakDelivery_kW()),
                finiteOrNull(r.getPeakFeedin_kW()),
                finiteOrNull(r.getTotalEnergySelfConsumed_MWh()),
                finiteOrNull(r.getTotalEnergyCurtailed_MWh())
        );
    }

    public WeekSliceDto weekSliceDto(J_AccumulatorMap production, J_AccumulatorMap consumption) {
        return weekSliceDto(production, consumption, null, null);
    }

    public WeekSliceDto weekSliceDto(J_AccumulatorMap production, J_AccumulatorMap consumption,
                                     J_AccumulatorMap<OL_AssetFlowCategories> flows, J_RapidRunData r) {
        Object prod = production == null ? null : production.get(OL_EnergyCarriers.ELECTRICITY);
        Object cons = consumption == null ? null : consumption.get(OL_EnergyCarriers.ELECTRICITY);
        double[] prodSeries = seriesOf((ZeroAccumulator) prod);
        double[] consSeries = seriesOf((ZeroAccumulator) cons);
        List<WeekFlowDto> flowDtos = new ArrayList<>();
        if (flows != null && r != null) {
            for (OL_AssetFlowCategories ac : r.assetsMetaData.activeAssetFlows) {
                ZeroAccumulator acc = flows.get(ac);
                if (acc == null) continue;
                flowDtos.add(new WeekFlowDto(ac.toString(), toList(seriesOf(acc))));
            }
        }
        return new WeekSliceDto(
                prodSeries != null ? toList(prodSeries) : null,
                consSeries != null ? toList(consSeries) : null,
                flowDtos
        );
    }

    public SankeyDto sankeyDto(J_RapidRunData r) {
        if (r == null) return null;
        return new SankeyDto(
                finiteOrNull(r.getTotalEnergySelfConsumed_MWh()),
                finiteOrNull(importMWh(r, OL_EnergyCarriers.ELECTRICITY)),
                finiteOrNull(importMWh(r, OL_EnergyCarriers.METHANE)),
                finiteOrNull(importMWh(r, OL_EnergyCarriers.PETROLEUM_FUEL)),
                finiteOrNull(importMWh(r, OL_EnergyCarriers.HEAT)),
                finiteOrNull(importMWh(r, OL_EnergyCarriers.HYDROGEN)),
                finiteOrNull(exportMWh(r, OL_EnergyCarriers.ELECTRICITY)),
                finiteOrNull(exportMWh(r, OL_EnergyCarriers.HYDROGEN))
        );
    }

    public LoadCurveDto loadCurveDto(double[] raw, double timeStep_h) {
        return new LoadCurveDto(
                toList(downsample(raw, CURVE_MAX_POINTS)),
                raw == null || raw.length == 0 ? 0.0 : (raw.length - 1) * timeStep_h
        );
    }

    public LoadCurveDto loadCurveDto(com.anylogic.engine.analysis.DataSet ds) {
        if (ds == null || ds.size() == 0) {
            return new LoadCurveDto(null, 0.0);
        }
        int n = ds.size();
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) ys[i] = ds.getY(i);
        return new LoadCurveDto(
                toList(downsample(ys, CURVE_MAX_POINTS)),
                ds.getX(n - 1)
        );
    }

    public NetLoadDto netLoadDto(J_RapidRunData r, double timeStep_h) {
        J_LoadDurationCurves ldc = r.getLoadDurationCurves();
        J_ConnectionMetaData cm = r.connectionMetaData;
        var flex = r.getFlexPotential();
        Double growthFactor = flex.getFirst();
        Double batteryCap = flex.getSecond();
        return new NetLoadDto(
                loadCurveDto(ldc.loadDuractionCurveTotal_kW, timeStep_h),
                loadCurveDto(ldc.ds_loadDurationCurveSummer_kW),
                loadCurveDto(ldc.ds_loadDurationCurveWinter_kW),
                loadCurveDto(ldc.ds_loadDurationCurveDaytime_kW),
                loadCurveDto(ldc.ds_loadDurationCurveNighttime_kW),
                loadCurveDto(ldc.ds_loadDurationCurveWeekday_kW),
                loadCurveDto(ldc.ds_loadDurationCurveWeekend_kW),
                cm != null ? finiteOrNull(cm.getContractedDeliveryCapacity_kW()) : null,
                cm != null ? finiteOrNull(cm.getContractedFeedinCapacity_kW()) : null,
                cm != null ? cm.getContractedDeliveryCapacityKnown() : null,
                cm != null ? cm.getContractedFeedinCapacityKnown() : null,
                finiteOrNull(r.getPeakDelivery_kW()),
                finiteOrNull(r.getPeakFeedin_kW()),
                growthFactor != null && Double.isFinite(growthFactor) ? growthFactor : null,
                batteryCap != null && Double.isFinite(batteryCap) ? batteryCap : null,
                null
        );
    }

    public NetLoadDto nodeLoadDto(GridNode gn, J_TimeParameters tp) {
        ZeroAccumulator acc = nodeBalanceAcc(gn);
        if (acc == null) return null;
        J_LoadDurationCurves ldc = new J_LoadDurationCurves(acc.getTimeSeries_kW(), tp);
        return new NetLoadDto(
                loadCurveDto(ldc.loadDuractionCurveTotal_kW, tp.getTimeStep_h()),
                loadCurveDto(ldc.ds_loadDurationCurveSummer_kW),
                loadCurveDto(ldc.ds_loadDurationCurveWinter_kW),
                loadCurveDto(ldc.ds_loadDurationCurveDaytime_kW),
                loadCurveDto(ldc.ds_loadDurationCurveNighttime_kW),
                loadCurveDto(ldc.ds_loadDurationCurveWeekday_kW),
                loadCurveDto(ldc.ds_loadDurationCurveWeekend_kW),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                finiteOrNull(gn.p_capacity_kW)
        );
    }

    public BatteriesDto batteriesDto(J_RapidRunData r, J_TimeParameters tp) {
        double capacity_MWh = r.assetsMetaData.totalInstalledBatteryStorageCapacity_MWh;
        if (!(capacity_MWh > 0)) {
            return new BatteriesDto(
                    finiteOrNull(capacity_MWh),
                    0.0,
                    0.0,
                    0.0,
                    null,
                    null,
                    null,
                    null,
                    null
            );
        }
        ZeroTimeSeries socTs = r.getBatteriesSOCts_fr();
        List<Double> socYear = socTs.getTimeSeries() != null ? toList(socTs.getTimeSeries()) : null;
        Double socRes = finiteOrNull(socTs.getSignalResolution_h());
        Double cyclesTotal = finiteOrNull(r.getTotalBatteryCycles());
        Double cyclesSummer = finiteOrNull(r.getSummerWeekBatteryCycles());
        Double cyclesWinter = finiteOrNull(r.getWinterWeekBatteryCycles());
        Double lifetime = finiteOrNull(new BatteryRainflow().f_calculateBatteryLifetime_yr(r, socTs.getTimeSeries()));
        BatteryWeekDto summerWeek = batteryWeekDto(r, tp, socTs, true);
        BatteryWeekDto winterWeek = batteryWeekDto(r, tp, socTs, false);
        return new BatteriesDto(
                finiteOrNull(capacity_MWh),
                cyclesTotal,
                cyclesSummer,
                cyclesWinter,
                lifetime,
                socYear,
                socRes,
                summerWeek,
                winterWeek
        );
    }

    private static BatteryWeekDto batteryWeekDto(J_RapidRunData r, J_TimeParameters tp, ZeroTimeSeries socTs, boolean isSummerWeek) {
        String label;
        Double weekStart_h;
        List<Double> soc_fr;
        List<Double> balance_kW;
        if (r.getStoreTotalAssetFlows()) {
            double peakTime_h;
            double peak_kW;
            if (isSummerWeek) {
                peakTime_h = r.getLowestBalanceTime_h(OL_EnergyCarriers.ELECTRICITY);
                peak_kW = -1 * r.getLowestBalance_kW(OL_EnergyCarriers.ELECTRICITY);
            } else {
                peakTime_h = r.getHighestBalanceTime_h(OL_EnergyCarriers.ELECTRICITY);
                peak_kW = r.getHighestBalance_kW(OL_EnergyCarriers.ELECTRICITY);
            }
            double peakWeekStart_h = r.getPeakWeekStart_h(peakTime_h);
            String dateTimeString = f_getDateTimeFromHour(peakTime_h, tp.getStartYear());
            if (isSummerWeek) {
                label = peak_kW > 0 ? "Hoogste invoeding op: " + dateTimeString : "Laagste afname op: " + dateTimeString;
            } else {
                label = peak_kW > 0 ? "Hoogste afname op: " + dateTimeString : "Laagste invoeding op: " + dateTimeString;
            }
            weekStart_h = finiteOrNull(peakWeekStart_h);
            double[] socSlice = sliceSeries(socTs.getTimeSeries(), socTs.getSignalResolution_h(), socTs.getDuration(),
                    peakWeekStart_h, peakWeekStart_h + 24 * 7);
            soc_fr = socSlice != null ? toList(socSlice) : null;
            ZeroAccumulator bal = r.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
            double[] balSlice = bal == null ? null : sliceSeries(bal.getTimeSeries_kW(), bal.getSignalResolution_h(),
                    bal.getDuration(), peakWeekStart_h, peakWeekStart_h + 24 * 7);
            balance_kW = balSlice != null ? toList(balSlice) : null;
        } else {
            double start_h = (isSummerWeek ? tp.getStartOfSummerWeek_h() : tp.getStartOfWinterWeek_h()) - tp.getRunStartTime_h();
            if (start_h < 0) start_h += 8760;
            label = null;
            weekStart_h = finiteOrNull(start_h);
            ZeroTimeSeries weekSoc = isSummerWeek ? r.ts_summerWeekBatteriesSOC_fr : r.ts_winterWeekBatteriesSOC_fr;
            soc_fr = weekSoc != null && weekSoc.getTimeSeries() != null ? toList(weekSoc.getTimeSeries()) : null;
            ZeroAccumulator weekBal = (isSummerWeek ? r.am_summerWeekBalanceAccumulators_kW
                    : r.am_winterWeekBalanceAccumulators_kW).get(OL_EnergyCarriers.ELECTRICITY);
            balance_kW = weekBal != null && weekBal.getTimeSeries_kW() != null ? toList(weekBal.getTimeSeries_kW()) : null;
        }
        ZeroAccumulator delAcc = isSummerWeek ? r.acc_summerWeekDeliveryCapacity_kW : r.acc_winterWeekDeliveryCapacity_kW;
        ZeroAccumulator feedAcc = isSummerWeek ? r.acc_summerWeekFeedinCapacity_kW : r.acc_winterWeekFeedinCapacity_kW;
        List<Double> delCap = delAcc != null && delAcc.getTimeSeries_kW() != null ? toList(delAcc.getTimeSeries_kW()) : null;
        List<Double> feedCap = feedAcc != null && feedAcc.getTimeSeries_kW() != null ? toList(feedAcc.getTimeSeries_kW()) : null;
        return new BatteryWeekDto(label, weekStart_h, soc_fr, balance_kW, delCap, feedCap);
    }

    public Co2Dto co2Dto(EnergyModel em, J_RapidRunData r) {
        OL_EnergyCarriers[] order = {OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE,
                OL_EnergyCarriers.PETROLEUM_FUEL, OL_EnergyCarriers.HEAT,
                OL_EnergyCarriers.HYDROGEN, OL_EnergyCarriers.IRON_POWDER};
        List<Co2CarrierDto> carriers = new ArrayList<>();
        for (OL_EnergyCarriers ec : order) {
            if (!r.activeConsumptionEnergyCarriers.contains(ec)) continue;
            if (ec == OL_EnergyCarriers.HEAT
                    && !r.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) continue;
            ZeroAccumulator acc = r.am_totalBalanceAccumulators_kW.get(ec);
            if (acc == null) continue;
            double[] monthly_kg = monthlyCo2Of(em, acc.getTimeSeries_kW(), acc.getSignalResolution_h(), ec);
            double total_kg = 0;
            for (double v : monthly_kg) total_kg += v;
            carriers.add(new Co2CarrierDto(ec.toString(), toList(monthly_kg), finiteOrNull(total_kg)));
        }
        return new Co2Dto(carriers);
    }

    public ModelCostsDto modelCostsDto(EnergyModel em, J_RapidRunData r) {
        boolean tariffsAvailable = em.avgc_data.economicAVGC().getGridOperatorTariffs() != null;
        return new ModelCostsDto(tariffsAvailable, energyCostsDto(em, r), capexOpexDto(em, r), null, null);
    }

    public ModelCostsDto gcCostsDto(EnergyModel em, J_RapidRunData r) {
        boolean tariffsAvailable = em.avgc_data.economicAVGC().getGridOperatorTariffs() != null;
        EnergyCostsDto energy = energyCostsDto(em, r);
        CapexOpexDto capexOpex = capexOpexDto(em, r);
        ConnectionCostsDto connection = connectionCostsDto(em, r);
        TotalCostsDto total = totalCostsDto(em, r, connection);
        return new ModelCostsDto(tariffsAvailable, energy, capexOpex, connection, total);
    }

    public EnergyCostsDto energyCostsDto(EnergyModel em, J_RapidRunData r) {
        List<EnergyCostCarrierDto> carriers = new ArrayList<>();
        for (OL_EnergyCarriers ec : EC_ORDER) {
            if (!r.activeEnergyCarriers.contains(ec)) continue;
            if (ec == OL_EnergyCarriers.HEAT
                    && !r.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) continue;
            ZeroAccumulator acc = r.am_totalBalanceAccumulators_kW.get(ec);
            if (acc == null) continue;
            double[] bal = acc.getTimeSeries_kW();
            double res_h = acc.getSignalResolution_h();
            double[] imp = f_calculateMonthlyEnergyImportCosts_eur(em, bal, res_h, ec);
            double[] exp = f_calculateMonthlyEnergyExportRevenue_eur(em, bal, res_h, ec);
            carriers.add(new EnergyCostCarrierDto(
                    ec.toString(),
                    toList(imp),
                    toList(exp),
                    finiteOrNull(LUXMath.sumArray(imp)),
                    finiteOrNull(LUXMath.sumArray(exp))
            ));
        }
        return new EnergyCostsDto(carriers);
    }

    public CapexOpexDto capexOpexDto(EnergyModel em, J_RapidRunData r) {
        List<CapexOpexAssetDto> assets = new ArrayList<>();
        for (OL_EnergyAssetType assetType : ASSET_ORDER) {
            if (!r.assetsMetaData.getActiveAssets().contains(assetType)) continue;
            double numberOfAssets = r.assetsMetaData.getNumberOfActiveAssets(assetType);
            double assetCapacity_kW = r.assetsMetaData.getActiveAssetCapacity_kW(assetType);
            double assetExpectedLifeTime_yr = em.avgc_data.economicAVGC().getAvgAssetLifeTime_yr(assetType);
            double CAPEX_eurpyr = 0;
            double OPEX_eurpyr = 0;
            if (numberOfAssets > 0) {
                CAPEX_eurpyr = (assetCapacity_kW * em.avgc_data.economicAVGC().getAvgAssetSizeDependentCAPEX_eurpkW(assetType)
                        + numberOfAssets * em.avgc_data.economicAVGC().getAvgAssetBaseCAPEX_eur(assetType)) / assetExpectedLifeTime_yr;
                OPEX_eurpyr = assetCapacity_kW * em.avgc_data.economicAVGC().getAvgAssetSizeDependentOPEX_eurpkWpyr(assetType)
                        + numberOfAssets * em.avgc_data.economicAVGC().getAvgAssetBaseOPEX_eurpyr(assetType);
            }
            assets.add(new CapexOpexAssetDto(
                    assetType.toString(),
                    finiteOrNull(numberOfAssets),
                    finiteOrNull(assetCapacity_kW),
                    finiteOrNull(assetExpectedLifeTime_yr),
                    finiteOrNull(CAPEX_eurpyr),
                    finiteOrNull(OPEX_eurpyr)
            ));
        }
        return new CapexOpexDto(assets);
    }

    public ConnectionCostsDto connectionCostsDto(EnergyModel em, J_RapidRunData r) {
        I_GridOperatorTariffs tariffs = em.avgc_data.economicAVGC().getGridOperatorTariffs();
        if (tariffs == null) return null;
        ZeroAccumulator acc = r.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
        if (acc == null) return null;
        double[] netLoad_kW = acc.getTimeSeries_kW();
        J_ConnectionMetaData cm = r.connectionMetaData;

        double physical_eurpyr = tariffs.getPhysicalCapacityCost_eurpyr(cm);
        double contract_eurpyr = tariffs.getContractCapacityCost_eurpyr(cm);
        double[] monthlyDelivery_kWh = f_calculateMonthlyElectricityDelivery_kWh(em, netLoad_kW);
        double[] monthlyPeak_kW = f_calculateMonthlyPeakElectricityDelivery_kW(em, netLoad_kW);
        double transport_eur = tariffs.getTransportCost_eur(cm, LUXMath.sumArray(monthlyDelivery_kWh));
        double peak_eur = tariffs.getMonthlyPeakCost_eur(cm, LUXMath.sumArray(monthlyPeak_kW));

        double[] monthlyTransport_eur = new double[12];
        double[] monthlyPeak_eur = new double[12];
        for (int i = 0; i < 12; i++) {
            monthlyTransport_eur[i] = tariffs.getTransportCost_eur(cm, monthlyDelivery_kWh[i]);
            monthlyPeak_eur[i] = tariffs.getMonthlyPeakCost_eur(cm, monthlyPeak_kW[i]);
        }

        return new ConnectionCostsDto(
                finiteOrNull(physical_eurpyr),
                finiteOrNull(contract_eurpyr),
                finiteOrNull(transport_eur),
                finiteOrNull(peak_eur),
                finiteOrNull(physical_eurpyr + contract_eurpyr + transport_eur + peak_eur),
                finiteOrNull(physical_eurpyr / 12.0),
                finiteOrNull(contract_eurpyr / 12.0),
                toList(monthlyTransport_eur),
                toList(monthlyPeak_eur)
        );
    }

    public TotalCostsDto totalCostsDto(EnergyModel em, J_RapidRunData r, ConnectionCostsDto connection) {
        if (connection == null || connection.getTotal_eur() == null) return null;
        double[] monthlyImport_eur = new double[12];
        double[] monthlyExport_eur = new double[12];
        for (OL_EnergyCarriers ec : r.activeEnergyCarriers) {
            if (ec == OL_EnergyCarriers.HEAT
                    && !r.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) continue;
            ZeroAccumulator acc = r.am_totalBalanceAccumulators_kW.get(ec);
            if (acc == null) continue;
            double[] imp = f_calculateMonthlyEnergyImportCosts_eur(em, acc.getTimeSeries_kW(), acc.getSignalResolution_h(), ec);
            double[] exp = f_calculateMonthlyEnergyExportRevenue_eur(em, acc.getTimeSeries_kW(), acc.getSignalResolution_h(), ec);
            for (int i = 0; i < 12; i++) {
                monthlyImport_eur[i] += imp[i];
                monthlyExport_eur[i] += exp[i];
            }
        }
        double energy_eurpyr = 0;
        for (int i = 0; i < 12; i++) energy_eurpyr += (monthlyImport_eur[i] - monthlyExport_eur[i]);
        double capexOpex_eurpyr = 0;
        for (OL_EnergyAssetType assetType : ASSET_ORDER) {
            if (!r.assetsMetaData.getActiveAssets().contains(assetType)) continue;
            double count = r.assetsMetaData.getNumberOfActiveAssets(assetType);
            if (count > 0) {
                double cap = r.assetsMetaData.getActiveAssetCapacity_kW(assetType);
                capexOpex_eurpyr += (cap * em.avgc_data.economicAVGC().getAvgAssetSizeDependentCAPEX_eurpkW(assetType)
                        + count * em.avgc_data.economicAVGC().getAvgAssetBaseCAPEX_eur(assetType))
                        / em.avgc_data.economicAVGC().getAvgAssetLifeTime_yr(assetType);
                capexOpex_eurpyr += cap * em.avgc_data.economicAVGC().getAvgAssetSizeDependentOPEX_eurpkWpyr(assetType)
                        + count * em.avgc_data.economicAVGC().getAvgAssetBaseOPEX_eurpyr(assetType);
            }
        }
        double connection_eurpyr = connection.getTotal_eur();
        return new TotalCostsDto(
                finiteOrNull(energy_eurpyr),
                finiteOrNull(connection_eurpyr),
                finiteOrNull(capexOpex_eurpyr),
                finiteOrNull(energy_eurpyr + connection_eurpyr + capexOpex_eurpyr)
        );
    }

    public List<AssetFlowDto> assetFlowsDto(J_RapidRunData r, J_TimeParameters tp) {
        List<AssetFlowDto> flows = new ArrayList<>();
        if (r == null) return flows;
        boolean full = r.getStoreTotalAssetFlows();
        double duration_h = tp != null ? tp.getRunEndTime_h() - tp.getRunStartTime_h() : 0.0;
        for (OL_AssetFlowCategories ac : r.assetsMetaData.activeAssetFlows) {
            ZeroAccumulator acc = r.am_assetFlowsAccumulators_kW.get(ac);
            if (acc == null) continue;
            double[] s = roundedSeries(seriesOf(acc));
            Double res = (s != null && s.length > 0) ? finiteOrNull(duration_h / s.length) : null;
            flows.add(new AssetFlowDto(
                    ac.toString(),
                    finiteOrNull(acc.getIntegral_MWh()),
                    toList(s),
                    res,
                    full
            ));
        }
        return flows;
    }

    public GtoDto modelGtoDto(EnergyModel em, J_RapidRunData r, J_TimeParameters tp) {
        double sumDelivery = 0, sumFeedin = 0;
        int members = 0;
        for (GridConnection gc : em.c_gridConnections) {
            J_RapidRunData gr = gc.getRapidRunData();
            if (gr == null) continue;
            sumDelivery += gr.getPeakDelivery_kW();
            sumFeedin += gr.getPeakFeedin_kW();
            members++;
        }
        return new GtoDto(
                false,
                "MODEL",
                finiteOrNull(groupContractDelivery_kW(r, tp)),
                finiteOrNull(groupContractFeedin_kW(r, tp)),
                members,
                finiteOrNull(sumDelivery),
                finiteOrNull(sumFeedin),
                finiteOrNull(r.getPeakDelivery_kW()),
                finiteOrNull(r.getPeakFeedin_kW()),
                r.connectionMetaData != null ? finiteOrNull(r.connectionMetaData.getContractedDeliveryCapacity_kW()) : null,
                r.connectionMetaData != null ? finiteOrNull(r.connectionMetaData.getContractedFeedinCapacity_kW()) : null
        );
    }

    public GtoDto coopGtoDto(EnergyCoop coop, J_RapidRunData r, J_TimeParameters tp) {
        return new GtoDto(
                coop.v_originalRapidRunData != null,
                "COOP",
                finiteOrNull(coop.f_getGroupContractDeliveryCapacity_kW(r, tp)),
                finiteOrNull(coop.f_getGroupContractFeedinCapacity_kW(r, tp)),
                null,
                finiteOrNull(coop.v_cumulativeIndividualPeakDelivery_kW),
                finiteOrNull(coop.v_cumulativeIndividualPeakFeedin_kW),
                finiteOrNull(r.getPeakDelivery_kW()),
                finiteOrNull(r.getPeakFeedin_kW()),
                r.connectionMetaData != null ? finiteOrNull(r.connectionMetaData.getContractedDeliveryCapacity_kW()) : null,
                r.connectionMetaData != null ? finiteOrNull(r.connectionMetaData.getContractedFeedinCapacity_kW()) : null
        );
    }

    public GelijktijdigheidDto modelGelijktijdigheidDto(J_RapidRunData r) {
        return new GelijktijdigheidDto(
                finiteOrNull(r.getTotalElectricityProduced_MWh()),
                finiteOrNull(r.getTotalImport_MWh(OL_EnergyCarriers.ELECTRICITY)),
                finiteOrNull(r.getTotalExport_MWh(OL_EnergyCarriers.ELECTRICITY)),
                0.0,
                r.am_assetFlowsAccumulators_kW.keySet().contains(OL_AssetFlowCategories.batteriesChargingPower_kW)
        );
    }

    public GelijktijdigheidDto coopGelijktijdigheidDto(EnergyCoop coop, J_RapidRunData r) {
        return new GelijktijdigheidDto(
                finiteOrNull(r.getTotalElectricityProduced_MWh()),
                finiteOrNull(r.getTotalImport_MWh(OL_EnergyCarriers.ELECTRICITY)),
                finiteOrNull(r.getTotalExport_MWh(OL_EnergyCarriers.ELECTRICITY)),
                coop.v_totalCustomerDelivery_MWh,
                r.am_assetFlowsAccumulators_kW.keySet().contains(OL_AssetFlowCategories.batteriesChargingPower_kW)
        );
    }

    public ResultsGridConnectionDto gridConnectionDto(GridConnection gc) {
        J_RapidRunData gr = gc.getRapidRunData();
        return new ResultsGridConnectionDto(
                gc.p_gridConnectionID,
                gc.getScope().toString(),
                gc.v_isActive,
                gcType(gc),
                gc.p_isSliderGC,
                gc.p_energyLabel != null ? gc.p_energyLabel.toString() : null,
                gc instanceof GCHouse h ? Boolean.valueOf(h.p_eigenOprit) : null,
                gc.p_buildYear > 0 ? Integer.valueOf(gc.p_buildYear) : null,
                gc.p_owner != null ? Boolean.valueOf(gc.p_owner.p_detailedCompany) : null,
                gc.c_vehicleAssets.size(),
                gc.c_electricVehicles.size(),
                gr != null ? finiteOrNull(gr.getTotalElectricityProduced_MWh()) : null,
                gr != null ? finiteOrNull(gr.getTotalElectricityConsumed_MWh()) : null,
                gr != null ? finiteOrNull(gr.getTotalEnergyImport_MWh()) : null,
                gr != null ? finiteOrNull(gr.getTotalEnergyExport_MWh()) : null,
                gr != null ? finiteOrNull(gr.getPeakDelivery_kW()) : null,
                gr != null ? finiteOrNull(gr.getPeakFeedin_kW()) : null
        );
    }

    public ResultsGridNodeDto gridNodeDto(GridNode gn) {
        ZeroAccumulator acc = nodeBalanceAcc(gn);
        return new ResultsGridNodeDto(
                gn.p_gridNodeID,
                gn.p_parentNodeID,
                gn.p_nodeType != null ? gn.p_nodeType.toString() : null,
                gn.p_energyCarrier != null ? gn.p_energyCarrier.toString() : null,
                finiteOrNull(gn.p_capacity_kW),
                finiteOrNull(gn.v_totalImport_MWh),
                finiteOrNull(gn.v_totalExport_MWh),
                finiteOrNull(gn.v_annualExcessImport_MWh),
                finiteOrNull(gn.v_annualExcessExport_MWh),
                acc != null ? finiteOrNull(acc.getMaxPower_kW()) : null,
                acc != null ? finiteOrNull(acc.getMinPower_kW()) : null
        );
    }

    public NodePeriodsDto nodePeriodsDto(GridNode gn) {
        return new NodePeriodsDto(
                periodDto(gn.v_summerWeekImport_MWh, gn.v_summerWeekExport_MWh,
                        gn.v_summerWeekExcessImport_MWh, gn.v_summerWeekExcessExport_MWh),
                periodDto(gn.v_winterWeekImport_MWh, gn.v_winterWeekExport_MWh,
                        gn.v_winterWeekExcessImport_MWh, gn.v_winterWeekExcessExport_MWh),
                periodDto(gn.v_daytimeImport_MWh, gn.v_daytimeExport_MWh,
                        gn.v_daytimeExcessImport_MWh, gn.v_daytimeExcessExport_MWh),
                periodDto(gn.v_nighttimeImport_MWh, gn.v_nighttimeExport_MWh,
                        gn.v_nighttimeExcessImport_MWh, gn.v_nighttimeExcessExport_MWh),
                periodDto(gn.v_weekdayImport_MWh, gn.v_weekdayExport_MWh,
                        gn.v_weekdayExcessImport_MWh, gn.v_weekdayExcessExport_MWh),
                periodDto(gn.v_weekendImport_MWh, gn.v_weekendExport_MWh,
                        gn.v_weekendExcessImport_MWh, gn.v_weekendExcessExport_MWh)
        );
    }

    private static NodePeriodDto periodDto(double import_MWh, double export_MWh,
                                           double excessImport_MWh, double excessExport_MWh) {
        return new NodePeriodDto(
                finiteOrNull(import_MWh),
                finiteOrNull(export_MWh),
                finiteOrNull(excessImport_MWh),
                finiteOrNull(excessExport_MWh)
        );
    }
}
