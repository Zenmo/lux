package energy.lux.catalog;

import energy.lux.Engine.EnergyModel;
import energy.lux.Engine.GridConnection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    private static Map<String, Object> slider(String id, String column, String sourceLabel,
                                              double min, double max, double step, double def, String unit) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("kind", "slider");
        m.put("column", column);
        m.put("sourceLabel", sourceLabel);
        m.put("min", min);
        m.put("max", max);
        m.put("step", step);
        m.put("default", def);
        m.put("unit", unit);
        return m;
    }

    /** The 8 live controls in the source's own top-to-bottom / left-to-right order. */
    public static List<Object> controls() {
        List<Object> out = new ArrayList<>();

        LinkedHashMap<String, Object> cb = new LinkedHashMap<>();
        cb.put("id", "cb_capacitySharingWeekendDistinction");
        cb.put("kind", "checkbox");
        cb.put("column", COLUMN_NONE);
        cb.put("sourceLabel", CapacitySharingEffects.WEEKEND_DISTINCTION_LABEL);
        cb.put("default", Boolean.FALSE);
        out.add(cb);

        LinkedHashMap<String, Object> rb = new LinkedHashMap<>();
        rb.put("id", "rb_capacitySharingDeliveryOrFeedin");
        rb.put("kind", "radio");
        rb.put("column", COLUMN_NONE);
        rb.put("options", CapacitySharingEffects.DELIVERY_OR_FEEDIN_OPTIONS);
        rb.put("default", CapacitySharingEffects.BOTH);
        out.add(rb);

        out.add(slider("sl_capacitySharingWeekStartTime", COLUMN_WEEK, "Start tijd (uur)", 0, 24, 1, 8, "uur"));
        out.add(slider("sl_capacitySharingWeekEndTime", COLUMN_WEEK, "Eind tijd (uur)", 0, 24, 1, 20, "uur"));
        out.add(slider("sl_capacitySharingWeekCapacity", COLUMN_WEEK, "Capaciteit (kW)", 0, 2000, 10, 100, "kW"));
        out.add(slider("sl_capacitySharingWeekendStartTime", COLUMN_WEEKEND, "Start tijd (uur)", 0, 24, 1, 8, "uur"));
        out.add(slider("sl_capacitySharingWeekendEndTime", COLUMN_WEEKEND, "Eind tijd (uur)", 0, 24, 1, 20, "uur"));
        out.add(slider("sl_capacitySharingWeekendCapacity", COLUMN_WEEKEND, "Capaciteit (kW)", 0, 2000, 10, 100, "kW"));
        return out;
    }

    /**
     * The capacity picture of one connection, before and after sharing. {@code defaultContracted*} is the
     * connection's OWN capacity ({@code getDefaultContracted*}); {@code contracted*} is what the rest of the
     * engine now sees ({@code getContracted*}, which adds the shared capacity of the current hour); the
     * difference is exactly what the contract moved. The 24-hour arrays are the contract's own week/weekend
     * profiles as the receiving side sees them.
     */
    public static Map<String, Object> capacityPicture(GridConnection gc) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("id", gc.p_gridConnectionID);
        m.put("ownerID", gc.p_ownerID);
        m.put("defaultContractedDelivery_kW", gc.v_liveConnectionMetaData.getDefaultContractedDeliveryCapacity_kW());
        m.put("defaultContractedFeedin_kW", gc.v_liveConnectionMetaData.getDefaultContractedFeedinCapacity_kW());
        m.put("contractedDelivery_kW", gc.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW());
        m.put("contractedFeedin_kW", gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW());
        m.put("currentSharedDelivery_kW", gc.v_liveConnectionMetaData.getCurrentSharedDeliveryCapacity_kW());
        m.put("currentSharedFeedin_kW", gc.v_liveConnectionMetaData.getCurrentSharedFeedinCapacity_kW());
        m.put("hasContract", gc.v_liveConnectionMetaData.hasCapacitySharingContract());
        m.put("sharedDeliveryWeek_kW", hours(gc, true, true));
        m.put("sharedDeliveryWeekend_kW", hours(gc, true, false));
        m.put("sharedFeedinWeek_kW", hours(gc, false, true));
        m.put("sharedFeedinWeekend_kW", hours(gc, false, false));
        return m;
    }

    /** The 24 hourly values of one direction/day-kind, summed over every contract this connection carries. */
    private static double[] hours(GridConnection gc, boolean delivery, boolean weekDay) {
        double[] out = new double[24];
        for (int h = 0; h < 24; h++) {
            out[h] = delivery
                    ? (weekDay
                            ? gc.v_liveConnectionMetaData.getSharedDeliveryCapacityAtHourOfWeekDay_kW(h)
                            : gc.v_liveConnectionMetaData.getSharedDeliveryCapacityAtHourOfWeekendDay_kW(h))
                    : (weekDay
                            ? gc.v_liveConnectionMetaData.getSharedFeedinCapacityAtHourOfWeekDay_kW(h)
                            : gc.v_liveConnectionMetaData.getSharedFeedinCapacityAtHourOfWeekendDay_kW(h));
        }
        return out;
    }

    /** Resolve a connection id against the model, with the same "unknown id" contract as {@code /scope}. */
    public static GridConnection requireGc(EnergyModel em, String id) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("missing gridConnection id");
        for (GridConnection gc : em.c_gridConnections) {
            if (gc.p_gridConnectionID.equals(id)) return gc;
        }
        throw new IllegalArgumentException("unknown gridConnection: " + id);
    }
}
