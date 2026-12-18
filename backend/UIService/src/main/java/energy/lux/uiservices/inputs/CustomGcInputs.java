package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import java.util.List;

/**
 * Every button and control of a solar park, wind park or battery the user draws on the map: the buttons that add them
 * (InputDefDrawOnMap) and remove them (InputDefDefault), and the settings of each kind (InputDefDefault). Part of
 * {@link ElectricityInputs}, made by {@link ElectricityInputsFactory}.
 *
 * The settings hold no connection: the caller passes the drawn asset whose settings are open.
 */
public class CustomGcInputs {
    protected final InputDefDrawOnMap solarfarmAddButton;
    protected final InputDefDrawOnMap windfarmAddButton;
    protected final InputDefDrawOnMap batteryAddButton;
    protected final InputDefDefault removeButton;
    protected final InputDefDefault removeAllButton;
    protected final List<InputDefDefault> solarfarmInputs;
    protected final List<InputDefDefault> windfarmInputs;
    protected final List<InputDefDefault> batteryInputs;

    public CustomGcInputs(InputDefDrawOnMap solarfarmAddButton, InputDefDrawOnMap windfarmAddButton,
                          InputDefDrawOnMap batteryAddButton, InputDefDefault removeButton,
                          InputDefDefault removeAllButton, List<InputDefDefault> solarfarmInputs,
                          List<InputDefDefault> windfarmInputs, List<InputDefDefault> batteryInputs) {
        this.solarfarmAddButton = solarfarmAddButton;
        this.windfarmAddButton = windfarmAddButton;
        this.batteryAddButton = batteryAddButton;
        this.removeButton = removeButton;
        this.removeAllButton = removeAllButton;
        this.solarfarmInputs = List.copyOf(solarfarmInputs);
        this.windfarmInputs = List.copyOf(windfarmInputs);
        this.batteryInputs = List.copyOf(batteryInputs);
    }

    public InputDefDrawOnMap solarfarmAddButton() {
        return this.solarfarmAddButton;
    }

    public InputDefDrawOnMap windfarmAddButton() {
        return this.windfarmAddButton;
    }

    public InputDefDrawOnMap batteryAddButton() {
        return this.batteryAddButton;
    }

    public InputDefDefault removeButton() {
        return this.removeButton;
    }

    public InputDefDefault removeAllButton() {
        return this.removeAllButton;
    }

    /** The three add buttons, in the order the screen shows them. */
    public List<InputDefDrawOnMap> addButtons() {
        return List.of(this.solarfarmAddButton, this.windfarmAddButton, this.batteryAddButton);
    }

    /** The two remove buttons, which the screen shows after the add buttons. */
    public List<InputDefDefault> removeButtons() {
        return List.of(this.removeButton, this.removeAllButton);
    }

    /** The controls of one kind of drawn asset, in the order they are shown. A kind that cannot be drawn has none. */
    public List<InputDefDefault> inputsOf(OL_GISObjectType kind) {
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
        for (InputDefDefault d : inputsOf(CustomGcUtil.kindOf(gc))) {
            if (d.id().equals(inputId)) {
                d.effect().apply(em, value, List.of(gc));
                return true;
            }
        }
        return false;
    }
}
