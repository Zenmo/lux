package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import java.util.List;

/**
 * Every button and control of a solar park, wind park or battery the user draws on the map: the buttons that add them
 * (CustomInputDef) and remove them (InputDef), and the settings of each kind (InputDef). Part of
 * {@link ElectricityInputs}, made by {@link ElectricityInputsFactory}.
 *
 * The settings hold no connection: the caller passes the drawn asset whose settings are open.
 */
public class CustomGcInputs {
    protected final CustomInputDef solarfarmAddButton;
    protected final CustomInputDef windfarmAddButton;
    protected final CustomInputDef batteryAddButton;
    protected final InputDef removeButton;
    protected final InputDef removeAllButton;
    protected final List<InputDef> solarfarmInputs;
    protected final List<InputDef> windfarmInputs;
    protected final List<InputDef> batteryInputs;

    public CustomGcInputs(CustomInputDef solarfarmAddButton, CustomInputDef windfarmAddButton,
                          CustomInputDef batteryAddButton, InputDef removeButton,
                          InputDef removeAllButton, List<InputDef> solarfarmInputs,
                          List<InputDef> windfarmInputs, List<InputDef> batteryInputs) {
        this.solarfarmAddButton = solarfarmAddButton;
        this.windfarmAddButton = windfarmAddButton;
        this.batteryAddButton = batteryAddButton;
        this.removeButton = removeButton;
        this.removeAllButton = removeAllButton;
        this.solarfarmInputs = List.copyOf(solarfarmInputs);
        this.windfarmInputs = List.copyOf(windfarmInputs);
        this.batteryInputs = List.copyOf(batteryInputs);
    }

    public CustomInputDef solarfarmAddButton() {
        return this.solarfarmAddButton;
    }

    public CustomInputDef windfarmAddButton() {
        return this.windfarmAddButton;
    }

    public CustomInputDef batteryAddButton() {
        return this.batteryAddButton;
    }

    public InputDef removeButton() {
        return this.removeButton;
    }

    public InputDef removeAllButton() {
        return this.removeAllButton;
    }

    /** The three add buttons, in the order the screen shows them. */
    public List<CustomInputDef> addButtons() {
        return List.of(this.solarfarmAddButton, this.windfarmAddButton, this.batteryAddButton);
    }

    /** The two remove buttons, which the screen shows after the add buttons. */
    public List<InputDef> removeButtons() {
        return List.of(this.removeButton, this.removeAllButton);
    }

    /** The controls of one kind of drawn asset, in the order they are shown. A kind that cannot be drawn has none. */
    public List<InputDef> inputsOf(OL_GISObjectType kind) {
        return switch (kind) {
            case SOLARFARM -> this.solarfarmInputs;
            case WINDFARM -> this.windfarmInputs;
            case BATTERY -> this.batteryInputs;
            default -> List.of();
        };
    }

    /**
     * Apply one control value to one drawn asset. A control of another kind of asset is ignored.
     *
     * @return whether anything was applied
     */
    public boolean applyValue(EnergyModel em, GridConnection gc, String inputId, double value) {
        for (InputDef d : inputsOf(CustomGcUtil.kindOf(gc))) {
            if (d.id().equals(inputId)) {
                d.effect().apply(em, value, List.of(gc));
                return true;
            }
        }
        return false;
    }
}
