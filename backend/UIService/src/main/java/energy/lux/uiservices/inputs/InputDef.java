package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;

import java.util.List;

/// What every input on the screen has: its id, its label and help text in Dutch and English, and whether it is shown
/// and whether it is greyed out. An InputDefDefault is a slider, checkbox, dropdown or button; an InputDefDrawOnMap is a
/// button that adds a solar park, wind park or battery the user draws on the map.
public abstract class InputDef {
    private final String id;
    private final String labelDutch;
    private final String labelEnglish;
    private final Disabled disabled;
    private final String disabledReason;
    private final String infoDutch;
    private final String infoEnglish;
    private final Shown shown;

    protected InputDef(String id, String labelDutch, String labelEnglish, Disabled disabled, String disabledReason,
                       String infoDutch, String infoEnglish, Shown shown) {
        this.id = id;
        this.labelDutch = labelDutch;
        this.labelEnglish = labelEnglish;
        this.disabled = disabled;
        this.disabledReason = disabledReason;
        this.infoDutch = infoDutch;
        this.infoEnglish = infoEnglish;
        this.shown = shown;
    }

    public String id() {
        return this.id;
    }

    public String labelDutch() {
        return this.labelDutch;
    }

    public String labelEnglish() {
        return this.labelEnglish;
    }

    public Disabled disabled() {
        return this.disabled;
    }

    public String disabledReason() {
        return this.disabledReason;
    }

    public String infoDutch() {
        return this.infoDutch;
    }

    public String infoEnglish() {
        return this.infoEnglish;
    }

    public Shown shown() {
        return this.shown;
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
}
