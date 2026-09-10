package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

/**
 * The metadata the frontend needs to render the input field, plus two engine-side function references
 * - a {@link Reader} that reports the slider's CURRENT value from live model state, and
 * - an {@link Effect} that applies a new value by calling the faithful engine-interface mutation.
 */
public record InputDef(
    String id,
    String label,
    String group,
    double min,
    double max,
    double step,
    double defaultValue,
    String unit,
    InputType kind,
    Reader reader,
    Effect effect,
    List<String> options,
    RangeReader range,
    boolean disabled,
    String disabledReason
) {
    /// Constructor for Sliders
    public InputDef(String id, String label, String group, double min, double max, double step,
                    double defaultValue, String unit, InputType kind, Reader reader, Effect effect, RangeReader rangeReader) {
        if (kind != InputType.SLIDER) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.SLIDER));
        }
        this(id, label, group, min, max, step, defaultValue, unit, kind, reader, effect, null, rangeReader, false, null);
    }
    /// Constructor for Dropdown Menu's
    public InputDef(String id, String label, String group, double defaultValue, InputType kind, Reader reader, Effect effect,
                     List<String> options) {
        if (kind != InputType.ENUM) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.ENUM));
        }
        this(id, label, group, 0, options.size(), 1, defaultValue, null, kind, reader, effect, options, null, false, null);
    }
    /// Constructor for Checkboxes
    public InputDef(String id, String label, String group, double defaultValue, InputType kind, Reader reader, Effect effect) {
        if (kind != InputType.CHECKBOX) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.CHECKBOX));
        }
        this(id, label, group, 0, 1, 1, defaultValue, null, kind, reader, effect, null, null, false, null);
    }

    /**
     * The metadata + current value {@code GET /catalog} serializes for this input. Deliberately NOT the record's
     * whole state: {@link #reader}/{@link #effect}/{@link #range} are engine-side function references the
     * frontend must never see, it only renders what comes out of here and POSTs new values back.
     *
     * <p>Two things are computed rather than copied. The BOUNDS come from {@link #range} when there is one — a
     * live range moves with the model (convert more houses to a heat pump and there are fewer left to convert),
     * and the declared {@code min}/{@code max} are only the fallback. And a {@link #reader} that cannot produce
     * a finite number falls back to {@link #defaultValue}, so the served value is always a number the frontend
     * can render; {@code InputCatalog.currentValues} makes the same substitution, so both paths agree.
     */
    public Map<String, Object> toMap(EnergyModel em) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("label", label);
        m.put("group", group);
        double[] liveRange = range != null ? range.read(em) : null;
        m.put("min", liveRange != null ? liveRange[0] : min);
        m.put("max", liveRange != null ? liveRange[1] : max);
        m.put("step", step);
        m.put("unit", unit);
        m.put("kind", kind.toString());
        if (options != null) m.put("options", options); // ENUM: the selectable labels; value = current index
        double v = reader != null ? reader.read(em) : Double.NaN;
        m.put("value", Double.isFinite(v) ? v : defaultValue);
        if (disabled) {                        // shown, not operable, with the reason on screen
            m.put("disabled", true);
            m.put("disabledReason", disabledReason);
        }
        return m;
    }

    @FunctionalInterface
    public interface Reader {
        double read(EnergyModel em);
    }

    @FunctionalInterface
    public interface Effect {
        void apply(EnergyModel em, double value);
    }

    @FunctionalInterface
    public interface RangeReader {
        double[] read(EnergyModel em);
    }
}
