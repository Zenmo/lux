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
    Disabled disabled,
    String disabledReason,
    List<Integer> disabledOptions,
    String optionReason,
    String infoDutch,
    String infoEnglish,
    Shown shown
) {
    /// Constructor for Sliders
    public InputDef(String id, String labelDutch, String labelEnglish, String group, double min, double max, double step,
                    double defaultValue, String unit, InputType kind, Reader reader, Effect effect, RangeReader rangeReader) {
        if (kind != InputType.SLIDER) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.SLIDER));
        }
        this(id, labelDutch, labelEnglish, group, min, max, step, defaultValue, unit, kind, reader, effect, null, rangeReader, null, null, List.of(), null,
                null, null, null);
    }
    /// Constructor for Dropdown Menu's
    public InputDef(String id, String labelDutch, String labelEnglish, String group, double defaultValue, InputType kind, Reader reader, Effect effect,
                     List<String> options) {
        if (kind != InputType.ENUM) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.ENUM));
        }
        this(id, labelDutch, labelEnglish, group, 0, options.size(), 1, defaultValue, null, kind, reader, effect, options, null, null, null, List.of(), null,
                null, null, null);
    }
    /// Constructor for Dropdown Menu's that DISPLAY an option they cannot apply
    public InputDef(String id, String labelDutch, String labelEnglish, String group, double defaultValue, InputType kind, Reader reader, Effect effect,
                     List<String> options, List<Integer> disabledOptions, String optionReason) {
        if (kind != InputType.ENUM) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.ENUM));
        }
        this(id, labelDutch, labelEnglish, group, 0, options.size(), 1, defaultValue, null, kind, reader, effect, options, null, null, null,
                List.copyOf(disabledOptions), optionReason, null, null, null);
    }
    /// Constructor for Checkboxes
    public InputDef(String id, String labelDutch, String labelEnglish, String group, double defaultValue, InputType kind, Reader reader, Effect effect) {
        if (kind != InputType.CHECKBOX) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.CHECKBOX));
        }
        this(id, labelDutch, labelEnglish, group, 0, 1, 1, defaultValue, null, kind, reader, effect, null, null, null, null, List.of(), null, null,
                null, null);
    }
    /// Constructor for Buttons. A button holds no value, so it has no reader. Its effect is what a press does to the drawn assets
    /// it is given.
    public InputDef(String id, String labelDutch, String labelEnglish, String group, InputType kind, Effect effect) {
        if (kind != InputType.BUTTON) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.BUTTON));
        }
        this(id, labelDutch, labelEnglish, group, 0, 0, 0, 0, null, kind, null, effect, null, null, null, null, List.of(), null, null, null, null);
    }
    /// Constructor for Buttons that do their work in their own class, so they have no effect.
    public InputDef(String id, String labelDutch, String labelEnglish, String group, InputType kind) {
        this(id, labelDutch, labelEnglish, group, kind, null);
    }

    public InputDef withInfo(String infoDutch, String infoEnglish) {
        return new InputDef(id, labelDutch, labelEnglish, group, min, max, step, defaultValue, unit, kind, reader, effect, options, range, disabled,
                disabledReason, disabledOptions, optionReason, infoDutch, infoEnglish, shown);
    }

    public InputDef withShown(Shown shown) {
        return new InputDef(id, labelDutch, labelEnglish, group, min, max, step, defaultValue, unit, kind, reader, effect, options, range, disabled,
                disabledReason, disabledOptions, optionReason, infoDutch, infoEnglish, shown);
    }

    public InputDef withDisabled(Disabled disabled) {
        return new InputDef(id, labelDutch, labelEnglish, group, min, max, step, defaultValue, unit, kind, reader, effect, options, range, disabled,
                disabledReason, disabledOptions, optionReason, infoDutch, infoEnglish, shown);
    }

    @FunctionalInterface
    public interface Reader {
        double read(EnergyModel em, List<GridConnection> gridConnections);
    }

    /// Whether the input is shown in this scope. Asked on every catalog read and after every change, because it can
    /// depend on the model (a company dashboard can add vehicles) or on what another input set (a V2G slider only
    /// shows while V2G is on). Null means always shown.
    @FunctionalInterface
    public interface Shown {
        boolean read(EnergyModel em, List<GridConnection> gridConnections);
    }

    /// Whether the input is shown greyed out. Asked on every catalog read and after every change, because it can
    /// depend on what another input set (a V2G switch only works with some charging strategies). Null means never.
    @FunctionalInterface
    public interface Disabled {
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
