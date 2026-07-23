package energy.lux.catalog;

import energy.lux.model.EnergyModel;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One catalog entry (docs/ui/ARCHITECTURE.md §2a): the metadata a generic frontend needs to render a slider
 * ({@code min/max/step/unit/label/kind}), plus two engine-side function references — a {@link Reader} that
 * reports the slider's CURRENT value from live model state, and an {@link Effect} that applies a new value by
 * calling the faithful {@link SliderEffects} mutation. The frontend never sees the effect; it only renders the
 * metadata and POSTs new values back. This is the "logica naar Java" boundary: config + transport here, the
 * physics in {@link SliderEffects}.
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
        List<String> options   // non-null alleen voor kind==ENUM: de geordende, selecteerbare optielabels
) {
    /**
     * Convenience-constructor voor niet-ENUM sliders (geen optielijst). Houdt alle bestaande 13-arg call-sites
     * ongewijzigd; alleen ENUM-defs gebruiken de 14-arg canonieke constructor met {@code options}.
     */
    public SliderDef(String id, String label, String group, double min, double max, double step,
                     double defaultValue, String unit, SliderKind kind, String boundGcId,
                     LinkedHashMap<String, Double> presets, Reader reader, Effect effect) {
        this(id, label, group, min, max, step, defaultValue, unit, kind, boundGcId, presets, reader, effect, null);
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
        m.put("min", min);
        m.put("max", max);
        m.put("step", step);
        m.put("unit", unit);
        m.put("kind", kind.toString());
        if (options != null) m.put("options", options); // ENUM: de selecteerbare labels; value = huidige index
        if (boundGcId != null) m.put("boundGcId", boundGcId);
        double v = reader.read(em);
        m.put("value", Double.isFinite(v) ? v : defaultValue);
        m.put("presets", presets);
        return m;
    }
}
