package energy.lux.uiservices.engineinterfaces.mobility;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import java.util.List;

/**
 * Capability and activation are separate on purpose, exactly as in the source: making a charge point capable
 * does nothing until {@link #activateV2G} turns the mode on, and activation only reaches assets that are capable.
 */
public class V2GUtil {
    /**
     * f_activateV2G (tabMobility/Functions.java:1765) — VERBATIM body, with one MARKED robustness deviation.
     * Switches V2G charging mode on or off on every GC in {@code gcList}. Drives both checkboxes: the private one
     * passes the houses, the public one passes the chargers.
     *
     * <p>Skips the GCs whose charging strategy can't do V2G, both ways: they never have V2G on, and asking their
     * strategy to switch can throw. The checkboxes are greyed out for these strategies, but a click can still
     * arrive just after the strategy changed, before the screen has heard about it.
     */
    public static void activateV2G(EnergyModel em, boolean activateV2G, List<? extends GridConnection> gcList) {
        for (GridConnection GC : gcList) {
            if (!canDoV2G(GC)) {
                continue;
            }
            GC.f_activateV2GChargingMode(activateV2G, em.p_timeParameters, em.p_timeVariables);
        }
        // (stripped UI staart)
        em.f_updateActiveAssetsMetaData();
    }

    /// Whether the GC's charging strategy can do V2G: simple charging and market-feedback pricing can't send
    /// power back, and without a strategy there is nothing to switch.
    public static boolean canDoV2G(GridConnection gc) {
        OL_ChargingAttitude t = gc.f_getCurrentChargingType();
        return t != OL_ChargingAttitude.SIMPLE && t != OL_ChargingAttitude.PRICE_MARKET_FEEDBACK
                && t != OL_ChargingAttitude.NONE;
    }

    /// A V2G checkbox is greyed out while any of its GCs has a charging strategy that can't do V2G, or while it has
    /// none: switching it on would then do nothing.
    public static boolean v2gUnavailable(List<? extends GridConnection> gcs) {
        return gcs.isEmpty() || !gcs.stream().allMatch(V2GUtil::canDoV2G);
    }
}
