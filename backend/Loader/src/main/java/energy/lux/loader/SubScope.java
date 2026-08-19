package energy.lux.loader;

import java.util.List;

import energy.lux.loader.datarecords.BatteryData;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.ChargingstationData;
import energy.lux.loader.datarecords.ElectrolyserData;
import energy.lux.loader.datarecords.GridNodeData;
import energy.lux.loader.datarecords.SolarfarmData;
import energy.lux.loader.datarecords.WindfarmData;

/**
 * Subscope filters: which rows of each input table take part in this run.
 *
 * <p>The source drives these from {@code settings.subscopesToSimulate} — a UI selection used on large models
 * that hit memory/speed limits, where only the picked subscopes are built. That list is EMPTY for both demos
 * (full model), so every filter here is currently a pass-through.
 *
 * <p><b>STUBS — not implemented yet.</b> Each method returns its input unchanged, which is the correct answer
 * for an empty {@code subscopesToSimulate} and therefore keeps both demos bit-identical. Wire them to
 * {@code ProjectSettings.subscopes_to_simulate} (currently commented out on that record) when the subscope feature
 * is ported. Filtering here changes WHICH GridConnections exist, so it moves creation order, the RNG stream and
 * every anchor.
 *
 * <p><i>PORT-DOC (bucket B) — written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class SubScope {

    private SubScope() {}

    public static List<GridNodeData> f_getGridNodesInSubScope(List<GridNodeData> all) { return all; }

    public static List<SolarfarmData> f_getSolarfarmsInSubScope(List<SolarfarmData> all) { return all; }

    public static List<WindfarmData> f_getWindfarmsInSubScope(List<WindfarmData> all) { return all; }

    public static List<ChargingstationData> f_getChargingstationsInSubScope(List<ChargingstationData> all) { return all; }

    public static List<ElectrolyserData> f_getElectrolysersInSubScope(List<ElectrolyserData> all) { return all; }

    public static List<BatteryData> f_getBatteriesInSubScope(List<BatteryData> all) { return all; }

    public static List<BuildingData> f_getBuildingsInSubScope(List<BuildingData> all) { return all; }

    /** Per-row variant used by the grid-node loop, which filters inline rather than over a list. */
    public static boolean f_isGridNodeInSubScope(GridNodeData gnd) { return true; }
}
