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
     * <p>GERECONSTRUEERD: AnyLogic only shows the activation checkbox when the charging strategy is V2G-capable
     * ({@code J_ChargingManagementSimple.setV2GActive(true)} THROWS, and NONE would NPE). Headless we SKIP the
     * SIMPLE/NONE-managed GCs when activating instead of crashing — the same outcome as the UI gate. Deactivating
     * is always allowed (Simple only throws on {@code true}).
     */
    public static void activateV2G(EnergyModel em, boolean activateV2G, List<? extends GridConnection> gcList) {
        for (GridConnection GC : gcList) {
            if (activateV2G) {
                OL_ChargingAttitude t = GC.f_getCurrentChargingType();
                if (t == OL_ChargingAttitude.SIMPLE || t == OL_ChargingAttitude.NONE) {
                    // GERECONSTRUEERD: niet-V2G-capabele strategie -> overslaan i.p.v. bron-throw/NPE
                    continue;
                }
            }
            GC.f_activateV2GChargingMode(activateV2G, em.p_timeParameters, em.p_timeVariables);
        }
        // (stripped UI staart)
        em.f_updateActiveAssetsMetaData();
    }
}
