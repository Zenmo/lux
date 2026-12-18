package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;

import java.util.List;

/// The definition of a slider, checkbox, dropdown or button. A slider, checkbox or dropdown reads its value from the
/// model and sets it there; a button holds no value and acts on the drawn assets it is given.
public final class InputDefDefault extends InputDef {
    private final String group;
    private final double min;
    private final double max;
    private final double step;
    private final double defaultValue;
    private final String unit;
    private final InputType kind;
    private final Reader reader;
    private final Effect effect;
    private final List<String> options;
    private final RangeReader range;
    private final List<Integer> disabledOptions;
    private final String optionReason;

    public InputDefDefault(String id, String labelDutch, String labelEnglish, String group, double min, double max,
                           double step, double defaultValue, String unit, InputType kind, Reader reader, Effect effect,
                           List<String> options, RangeReader range, Disabled disabled, String disabledReason,
                           List<Integer> disabledOptions, String optionReason, String infoDutch, String infoEnglish,
                           Shown shown) {
        super(id, labelDutch, labelEnglish, disabled, disabledReason, infoDutch, infoEnglish, shown);
        this.group = group;
        this.min = min;
        this.max = max;
        this.step = step;
        this.defaultValue = defaultValue;
        this.unit = unit;
        this.kind = kind;
        this.reader = reader;
        this.effect = effect;
        this.options = options;
        this.range = range;
        this.disabledOptions = disabledOptions;
        this.optionReason = optionReason;
    }

    /// Constructor for Sliders
    public InputDefDefault(String id, String labelDutch, String labelEnglish, String group, double min, double max, double step,
                    double defaultValue, String unit, InputType kind, Reader reader, Effect effect, RangeReader rangeReader) {
        if (kind != InputType.SLIDER) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.SLIDER));
        }
        this(id, labelDutch, labelEnglish, group, min, max, step, defaultValue, unit, kind, reader, effect, null, rangeReader, null, null, List.of(), null,
                null, null, null);
    }
    /// Constructor for Dropdown Menu's
    public InputDefDefault(String id, String labelDutch, String labelEnglish, String group, double defaultValue, InputType kind, Reader reader, Effect effect,
                     List<String> options) {
        if (kind != InputType.ENUM) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.ENUM));
        }
        this(id, labelDutch, labelEnglish, group, 0, options.size(), 1, defaultValue, null, kind, reader, effect, options, null, null, null, List.of(), null,
                null, null, null);
    }
    /// Constructor for Dropdown Menu's that DISPLAY an option they cannot apply
    public InputDefDefault(String id, String labelDutch, String labelEnglish, String group, double defaultValue, InputType kind, Reader reader, Effect effect,
                     List<String> options, List<Integer> disabledOptions, String optionReason) {
        if (kind != InputType.ENUM) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.ENUM));
        }
        this(id, labelDutch, labelEnglish, group, 0, options.size(), 1, defaultValue, null, kind, reader, effect, options, null, null, null,
                List.copyOf(disabledOptions), optionReason, null, null, null);
    }
    /// Constructor for Checkboxes
    public InputDefDefault(String id, String labelDutch, String labelEnglish, String group, double defaultValue, InputType kind, Reader reader, Effect effect) {
        if (kind != InputType.CHECKBOX) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.CHECKBOX));
        }
        this(id, labelDutch, labelEnglish, group, 0, 1, 1, defaultValue, null, kind, reader, effect, null, null, null, null, List.of(), null, null,
                null, null);
    }
    /// Constructor for Buttons. A button holds no value, so it has no reader. Its effect is what a press does to the drawn assets
    /// it is given.
    public InputDefDefault(String id, String labelDutch, String labelEnglish, String group, InputType kind, Effect effect) {
        if (kind != InputType.BUTTON) {
            throw new RuntimeException(String.format("Wrong Constructor for InputType: %s. This Constructor is for %s", kind, InputType.BUTTON));
        }
        this(id, labelDutch, labelEnglish, group, 0, 0, 0, 0, null, kind, null, effect, null, null, null, null, List.of(), null, null, null, null);
    }

    public String group() {
        return this.group;
    }

    public double min() {
        return this.min;
    }

    public double max() {
        return this.max;
    }

    public double step() {
        return this.step;
    }

    public double defaultValue() {
        return this.defaultValue;
    }

    public String unit() {
        return this.unit;
    }

    public InputType kind() {
        return this.kind;
    }

    public Reader reader() {
        return this.reader;
    }

    public Effect effect() {
        return this.effect;
    }

    public List<String> options() {
        return this.options;
    }

    public RangeReader range() {
        return this.range;
    }

    public List<Integer> disabledOptions() {
        return this.disabledOptions;
    }

    public String optionReason() {
        return this.optionReason;
    }

    public InputDefDefault withInfo(String infoDutch, String infoEnglish) {
        return new InputDefDefault(id(), labelDutch(), labelEnglish(), group, min, max, step, defaultValue, unit, kind, reader, effect, options,
                range, disabled(), disabledReason(), disabledOptions, optionReason, infoDutch, infoEnglish, shown());
    }

    public InputDefDefault withShown(Shown shown) {
        return new InputDefDefault(id(), labelDutch(), labelEnglish(), group, min, max, step, defaultValue, unit, kind, reader, effect, options,
                range, disabled(), disabledReason(), disabledOptions, optionReason, infoDutch(), infoEnglish(), shown);
    }

    public InputDefDefault withDisabled(Disabled disabled) {
        return new InputDefDefault(id(), labelDutch(), labelEnglish(), group, min, max, step, defaultValue, unit, kind, reader, effect, options,
                range, disabled, disabledReason(), disabledOptions, optionReason, infoDutch(), infoEnglish(), shown());
    }

    @FunctionalInterface
    public interface Reader {
        double read(EnergyModel em, List<GridConnection> gridConnections);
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
