package energy.lux.uiservices.catalog;
import energy.lux.engine.*;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.*;

/**
 * The 8 live {@code gr_nfatoSettings} controls AS DATA, so the hub configurator renders itself from the engine
 * instead of hardcoding a form (marathon plan, Track G standing constraint: "screens stay registry/catalog-driven
 * — slider sets, tab sets, chart sets from data, never hardcoded markup"; issue #5's future kept open for free).
 *
 * <p><b>Where every number comes from.</b> `REMAKE_SPEC - tabMobility + tabEHub.md` §gr_nfatoSettings, the table
 * that was re-derived from {@code Agents/tabEHub/Levels/Level.level.xml} by a reader≠writer verifier and
 * spot-checked end-to-end:
 *
 * <pre>
 *   cb_capacitySharingWeekendDistinction  CheckBox     "Verschil week &amp; weekend"   init false
 *   rb_capacitySharingDeliveryOrFeedin    RadioButtons Afname / Teruglevering / Beide  default 2
 *   sl_capacitySharingWeekStartTime       Slider       "Start tijd (uur)"    0/24/1/8    uur
 *   sl_capacitySharingWeekendStartTime    Slider       "Start tijd (uur)"    0/24/1/8    uur
 *   sl_capacitySharingWeekEndTime         Slider       "Eind tijd (uur)"     0/24/1/20   uur
 *   sl_capacitySharingWeekendEndTime      Slider       "Eind tijd (uur)"     0/24/1/20   uur
 *   sl_capacitySharingWeekCapacity        Slider       "Capaciteit (kW)"     0/2000/10/100  kW
 *   sl_capacitySharingWeekendCapacity     Slider       "Capaciteit (kW)"     0/2000/10/100  kW
 * </pre>
 *
 * <p><b>No ActionCode, by design.</b> The G2 verification pass measured that the six capacity/time sliders carry
 * no ActionCode at all — they are READ at confirm time by {@code f_constructCapacitySharingArrays}. So this
 * catalog deliberately exposes no per-slider setter; a frontend that expected change-callbacks here would be
 * inventing behaviour. The whole panel is one batched submit.
 *
 * <p><b>The {@code sourceLabel} is provenance, not the shipped string.</b> The frontend renders every visible
 * word through its own string-extraction table (labels.ts); the verbatim Dutch travels along so a divergence
 * between the two is auditable instead of invisible.
 *
 * <p>Governance: thin, additive and swappable per the marathon plan's standing Track K constraint — this whole
 * class moves to the middle layer when Erik's design lands.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class CapacitySharingCatalog {

    private CapacitySharingCatalog() {}

    /** Which column of the modal a control belongs to: the week column, the weekend column, or neither. */
    public static final String COLUMN_WEEK = "week";
    public static final String COLUMN_WEEKEND = "weekend";
    public static final String COLUMN_NONE = "none";

    /** Resolve a connection id against the model, with the same "unknown id" contract as {@code /scope}. */
    public static GridConnection requireGc(EnergyModel em, String id) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("missing gridConnection id");
        for (GridConnection gc : em.c_gridConnections) {
            if (gc.p_gridConnectionID.equals(id)) return gc;
        }
        throw new IllegalArgumentException("unknown gridConnection: " + id);
    }
}
