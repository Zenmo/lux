package energy.lux.uiservices.catalog;

import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.inputs.SliderKind;

import java.util.*;

/**
 * One catalog entry (docs/ui/ARCHITECTURE.md §2a): the metadata a generic frontend needs to render a slider
 * ({@code min/max/step/unit/label/kind}), plus two engine-side function references — a {@link Reader} that
 * reports the slider's CURRENT value from live model state, and an {@link Effect} that applies a new value by
 * calling the faithful {@link SliderEffects} mutation. The frontend never sees the effect; it only renders the
 * metadata and POSTs new values back. This is the "logica naar Java" boundary: config + transport here, the
 * physics in {@link SliderEffects}.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public record SliderDef(
        String id,
        String label,
        String group,
        double min,
        double max,
        double step,
        double defaultValue,
        String unit,
        SliderKind kind,
        String boundGcId,
        LinkedHashMap<String, Double> presets,
        Reader reader,
        Effect effect,
        List<String> options,  // non-null alleen voor kind==ENUM: de geordende, selecteerbare optielabels
        RangeReader range,     // non-null wanneer min/max uit LIVE modelstaat komen (remake setRange-sliders)
        /**
         * G5-E3: een rij die WEL bestaat in de bron maar die je niet mag bedienen. Twee soorten, allebei met de
         * eigen waarheid van de bron als reden: (a) de ActionCode van de bron doet zelf niets
         * ({@code traceln("Slider doet nog niets!!")}), (b) het type dat de slider zou zetten heeft in
         * {@code f_addHeatAsset} geen case, dus zetten zou de warmte-installatie verwijderen zonder er een terug
         * te zetten. De rij wordt getoond met {@code disabled: true} en {@code disabledReason} op het scherm —
         * weglaten zou het gat onzichtbaar maken, en 'm bedienbaar maken zou de modelstaat slopen.
         */
        boolean disabled,
        String disabledReason
) {
    /**
     * Convenience-constructor voor niet-ENUM sliders (geen optielijst). Houdt alle bestaande 13-arg call-sites
     * ongewijzigd; alleen ENUM-defs gebruiken de 14-arg canonieke constructor met {@code options}.
     */
    public SliderDef(String id, String label, String group, double min, double max, double step,
                     double defaultValue, String unit, SliderKind kind, String boundGcId,
                     LinkedHashMap<String, Double> presets, Reader reader, Effect effect) {
        this(id, label, group, min, max, step, defaultValue, unit, kind, boundGcId, presets, reader, effect, null, null, false, null);
    }

    /** ENUM-defs: vaste min/max (0..n-1) + de optielabels. */
    public SliderDef(String id, String label, String group, double min, double max, double step,
                     double defaultValue, String unit, SliderKind kind, String boundGcId,
                     LinkedHashMap<String, Double> presets, Reader reader, Effect effect,
                     List<String> options) {
        this(id, label, group, min, max, step, defaultValue, unit, kind, boundGcId, presets, reader, effect, options, null, false, null);
    }

    /**
     * G3-U3: sliders waarvan het BEREIK uit de live modelstaat komt. Het remake-origineel doet dit met
     * {@code sl_*.setRange(min, max)} in {@code f_updateElectricitySliders_collective} (tabElectricity/
     * Functions.java r.642-720): de drie collectieve sliders krijgen als ondergrens de NIET-verstelbare
     * (reeds geïnstalleerde) opwek/opslag en tonen daarboven 50 ha / 20 MW / 20 MWh speelruimte. De declaratieve
     * {@code min}/{@code max} van deze record blijven de fallback (en de bron van waarheid voor alle andere
     * sliders); is {@code range} gezet, dan wint die in {@link #toMap}. Additief: geen bestaande call-site wijzigt.
     * <p>Deze uitbreiding hoort in de middenlaag zodra Erik's ontwerp landt (Track K, staande G3-randvoorwaarde).
     */
    @FunctionalInterface
    public interface RangeReader {
        /** @return {@code {min, max}} berekend uit live modelstaat. */
        double[] read(EnergyModel em);
    }

    /** G3-U3 range-sliders: alle 15 velden behalve de twee G5-E3 blocked-honest velden. */
    public SliderDef(String id, String label, String group, double min, double max, double step,
                     double defaultValue, String unit, SliderKind kind, String boundGcId,
                     LinkedHashMap<String, Double> presets, Reader reader, Effect effect,
                     List<String> options, RangeReader range) {
        this(id, label, group, min, max, step, defaultValue, unit, kind, boundGcId, presets, reader, effect,
                options, range, false, null);
    }

    /**
     * G5-E3 — een blocked-honest rij: zichtbaar, niet bedienbaar, met de reden van de bron zelf. De
     * {@link Effect} is bewust een no-op; ook een handgemaakt verzoek kan hier dus niets kapotmaken.
     */
    public static SliderDef blocked(String id, String label, String group, double min, double max, double step,
                                    String unit, SliderKind kind, Reader reader, String reason) {
        return new SliderDef(id, label, group, min, max, step, 0, unit, kind, null, new LinkedHashMap<>(),
                reader, (m, v) -> { }, null, null, true, reason);
    }

    /** Reads the slider's current value out of live {@link EnergyModel} state (e.g. slider-GC capacity -> ha). */
    @FunctionalInterface
    public interface Reader {
        double read(EnergyModel em);
    }

    /** Applies a new slider value by mutating the model (delegates to the faithful {@link SliderEffects}). */
    @FunctionalInterface
    public interface Effect {
        void apply(EnergyModel em, double value);
    }

    /** The metadata + current value the {@code GET /catalog} endpoint serializes for this slider. */
    public Map<String, Object> toMap(EnergyModel em) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("label", label);
        m.put("group", group);
        double[] r = range != null ? range.read(em) : null;   // G3-U3: live setRange, else the declared bounds
        m.put("min", r != null ? r[0] : min);
        m.put("max", r != null ? r[1] : max);
        m.put("step", step);
        m.put("unit", unit);
        m.put("kind", kind.toString());
        if (options != null) m.put("options", options); // ENUM: de selecteerbare labels; value = huidige index
        if (boundGcId != null) m.put("boundGcId", boundGcId);
        double v = reader.read(em);
        m.put("value", Double.isFinite(v) ? v : defaultValue);
        m.put("presets", presets);
        if (disabled) {                        // G5-E3: zichtbaar, niet bedienbaar, met de reden op het scherm
            m.put("disabled", true);
            m.put("disabledReason", disabledReason);
        }
        return m;
    }
}
