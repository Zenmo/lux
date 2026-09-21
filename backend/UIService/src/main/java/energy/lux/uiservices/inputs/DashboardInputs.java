package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The main dashboard's three tabs — ELECTRICITY, HEAT and MOBILITY — as one category of the
 * {@link InputCatalog}, and the reads and writes that go through them.
 *
 * <p>This is {@code UI_Tabs}: the object the source hands a collection of grid connections and which then
 * builds {@code tabElectricity}, {@code tabHeating} and {@code tabMobility} over it. The energy hub embeds
 * a SECOND {@code UI_Tabs} in exactly the same way ({@code f_initializeEnergyHubTabs}), which is why this
 * class holds no connections of its own: every method takes the ones it is asked about, so one set of
 * {@link InputDef}s answers for the whole area and for a hub alike.
 *
 * <p><b>Ids in, connections inside.</b> A scope arrives as connection IDS — that is what survives
 * {@code SimulationSession.em} being replaced by a scenario press, and what the wire already speaks — and
 * {@link GridConnectionScopes#resolve} turns them into connections once per call, in the order given.
 *
 * <p><b>The order of {@link #getInputObjects()} is load-bearing</b> wherever one input's reader counts
 * over what another has just changed: rooftop PV must land before the home batteries whose denominator is
 * houses-with-PV. Both sit inside {@link ElectricityInputs} in that order, and the domains do not
 * interleave, so appending them is enough. This is NOT display order — the tabs and groups of the
 * {@code GET /catalog} document are laid out by {@code energy.lux.mapper.CatalogMapper}. A caller applying
 * a BATCH of values walks this list rather than its own request, or that ordering is lost.
 *
 * <p>The three domain instances are held rather than discarded. They own the seeded RNGs the cooking, airco
 * and private-EV effects draw from — session streams, not model state — and it keeps them reachable for
 * tests and gives the pending vehicles-per-charger handover somewhere to be passed in
 * ({@code new MobilityInputs(em, vehiclesPerCharger)}).
 */
public final class DashboardInputs {
    private final ElectricityInputs electricity;
    private final HeatInputs heat;
    private final MobilityInputs mobility;
    private final List<InputDef> inputObjects;

    DashboardInputs(EnergyModel em) {
        this.electricity = new ElectricityInputs(em);
        this.heat = new HeatInputs(em);
        this.mobility = new MobilityInputs(em);
        List<InputDef> all = new ArrayList<>();
        all.addAll(this.electricity.getInputObjects());
        all.addAll(this.heat.getInputObjects());
        all.addAll(this.mobility.getInputObjects());
        this.inputObjects = List.copyOf(all);
    }

    /**
     * Every input the dashboard defines, in APPLY order: electricity first, then heat, then mobility.
     *
     * <p>All of them, whichever connections are asked about: whether a given one is SERVED is
     * {@link InputDef#isPresent}'s answer, asked per request.
     */
    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    public ElectricityInputs electricity() {
        return this.electricity;
    }

    public HeatInputs heat() {
        return this.heat;
    }

    public MobilityInputs mobility() {
        return this.mobility;
    }

    // ------------------------------------------------------------------ reads
    /**
     * Just the VALUES, without the rest of the document: the interface reads them back after every edit,
     * and by then the metadata (labels, ranges, groups) is already known. A reader that cannot produce a
     * finite number falls back to {@link InputDef#defaultValue()} so this and the catalog document name
     * the same number.
     *
     * <p>An input these connections are not served is absent here too, for the same reason it is absent
     * from the document: reading it would answer about connections the screen is not showing.
     */
    public Map<String, Double> currentValues(EnergyModel em, List<String> gridConnectionIds) {
        List<GridConnection> gcs = GridConnectionScopes.resolve(em, gridConnectionIds);
        LinkedHashMap<String, Double> out = new LinkedHashMap<>();
        for (InputDef d : this.inputObjects) {
            if (!d.isPresent(em, gcs)) {
                continue;
            }
            double v = d.reader() != null ? d.reader().read(em, gcs) : Double.NaN;
            out.put(d.id(), Double.isFinite(v) ? v : d.defaultValue());
        }
        return out;
    }

    /**
     * Only the inputs whose RANGE comes from model state. That range moves: convert more companies to a
     * heat pump and there is less left to convert, so the ceiling of the other heat rows drops. The
     * interface reads them back after every edit, so a control can never be pushed past where the source
     * can still go.
     */
    public Map<String, double[]> currentRanges(EnergyModel em, List<String> gridConnectionIds) {
        List<GridConnection> gcs = GridConnectionScopes.resolve(em, gridConnectionIds);
        LinkedHashMap<String, double[]> out = new LinkedHashMap<>();
        for (InputDef d : this.inputObjects) {
            if (d.range() != null && d.isPresent(em, gcs)) {
                out.put(d.id(), d.range().read(em, gcs));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ the write
    /**
     * Move ONE input, over one set of connections.
     *
     * <p>Nothing happens for an id this dashboard does not serve, for an input with no effect (a
     * read-only row like "Bedrijven met overige warmte"), or for one these connections are not served —
     * that last check is what makes a single set of inputs safe to show on two screens: a value the hub's
     * rail could never have displayed cannot move anything from the hub, however it got into the request.
     *
     * <p>Does NOT recompute the year. One input is one edit; whether a batch of them is worth a run is
     * the caller's decision, and the caller is also what keeps them in {@link #getInputObjects()} order.
     */
    public void applyValue(EnergyModel em, String inputId, double value, List<String> gridConnectionIds) {
        InputDef def = byId(inputId);
        if (def == null || def.effect() == null) {
            return;
        }
        List<GridConnection> gcs = GridConnectionScopes.resolve(em, gridConnectionIds);
        if (!def.isPresent(em, gcs)) {
            return;
        }
        def.effect().apply(em, value, gcs);
        // faithful: f_resetSettings refreshes activeAssetFlows per effect
        em.f_updateActiveAssetsMetaData();
    }

    /** The definition this id names, or {@code null}. */
    public InputDef byId(String inputId) {
        for (InputDef d : this.inputObjects) {
            if (d.id().equals(inputId)) {
                return d;
            }
        }
        return null;
    }
}
