package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;

import java.util.List;

public record InputDef(
    String id,
    String labelDutch,
    String labelEnglish,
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
    String disabledReason,
    List<Integer> disabledOptions,
    String optionReason,
    String infoDutch,
    String infoEnglish,
    Shown shown,
    EnabledWhen enabledWhen
) {
    /// Constructor for Sliders
    public InputDef(String id, String labelDutch, String labelEnglish, String group, double min, double max, double step,
                    double defaultValue, String unit, InputType kind, Reader reader, Effect effect, RangeReader rangeReader) {
        if (kind != InputType.SLIDER) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.SLIDER));
        }
        this(id, labelDutch, labelEnglish, group, min, max, step, defaultValue, unit, kind, reader, effect, null, rangeReader, false, null, List.of(), null,
                null, null, null, null);
    }
    /// Constructor for Dropdown Menu's
    public InputDef(String id, String labelDutch, String labelEnglish, String group, double defaultValue, InputType kind, Reader reader, Effect effect,
                     List<String> options) {
        if (kind != InputType.ENUM) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.ENUM));
        }
        this(id, labelDutch, labelEnglish, group, 0, options.size(), 1, defaultValue, null, kind, reader, effect, options, null, false, null, List.of(), null,
                null, null, null, null);
    }
    /// Constructor for Dropdown Menu's that DISPLAY an option they cannot apply
    public InputDef(String id, String labelDutch, String labelEnglish, String group, double defaultValue, InputType kind, Reader reader, Effect effect,
                     List<String> options, List<Integer> disabledOptions, String optionReason) {
        if (kind != InputType.ENUM) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.ENUM));
        }
        this(id, labelDutch, labelEnglish, group, 0, options.size(), 1, defaultValue, null, kind, reader, effect, options, null, false, null,
                List.copyOf(disabledOptions), optionReason, null, null, null, null);
    }
    /// Constructor for Checkboxes
    public InputDef(String id, String labelDutch, String labelEnglish, String group, double defaultValue, InputType kind, Reader reader, Effect effect) {
        if (kind != InputType.CHECKBOX) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.CHECKBOX));
        }
        this(id, labelDutch, labelEnglish, group, 0, 1, 1, defaultValue, null, kind, reader, effect, null, null, false, null, List.of(), null, null,
                null, null, null);
    }

    public InputDef withInfo(String infoDutch, String infoEnglish) {
        return new InputDef(id, labelDutch, labelEnglish, group, min, max, step, defaultValue, unit, kind, reader, effect, options, range, disabled,
                disabledReason, disabledOptions, optionReason, infoDutch, infoEnglish, shown, enabledWhen);
    }

    public InputDef withShown(Shown shown) {
        return new InputDef(id, labelDutch, labelEnglish, group, min, max, step, defaultValue, unit, kind, reader, effect, options, range, disabled,
                disabledReason, disabledOptions, optionReason, infoDutch, infoEnglish, shown, enabledWhen);
    }

    public InputDef withEnabledWhen(EnabledWhen enabledWhen) {
        return new InputDef(id, labelDutch, labelEnglish, group, min, max, step, defaultValue, unit, kind, reader, effect, options, range, disabled,
                disabledReason, disabledOptions, optionReason, infoDutch, infoEnglish, shown, enabledWhen);
    }

    /// The input only works while the input `inputId` has one of the `options`. Otherwise the screen greys it out and
    /// shows the reason behind its info button. The screen checks this against the values it shows, so it follows a
    /// change straight away, without reading the catalog again.
    public record EnabledWhen(String inputId, List<Integer> options, String reasonDutch, String reasonEnglish) {
    }

    @FunctionalInterface
    public interface Reader {
        double read(EnergyModel em, List<GridConnection> gridConnections);
    }

    /// Whether the input has anything to act on in this scope. Asked on every catalog read, because the model can
    /// change after startup (a company dashboard can add vehicles). Null means always shown.
    @FunctionalInterface
    public interface Shown {
        boolean read(EnergyModel em, List<GridConnection> gridConnections);
    }

    @FunctionalInterface
    public interface Effect {
        void apply(EnergyModel em, double value, List<GridConnection> gridConnections);
    }

    @FunctionalInterface
    public interface RangeReader {
        double[] read(EnergyModel em, List<GridConnection> gridConnections);
    }
}
