package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;

import java.util.List;

/**
 * The metadata the frontend needs to render the input field, plus two engine-side function references
 * - a {@link Reader} that reports the slider's CURRENT value from live model state, and
 * - an {@link Effect} that applies a new value by calling the faithful engine-interface mutation.
 *
 * <p>The typed {@code GET /catalog} mapper ({@code energy.lux.mapper.CatalogMapper}) reads the record
 * components directly, so the endpoint call tree stays strongly typed.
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
