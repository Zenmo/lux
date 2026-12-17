package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcRemoveAllButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcRemoveButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcUtil;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.CustomBatteryAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.CustomSolarfarmAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.CustomWindfarmAddButton;
import java.util.List;

/**
 * Every button and control (InputDef) of a solar park, wind park or battery the user draws on the map: the buttons
 * that add and remove them, and the settings of each kind. Analogue of ElectricityInputs and CompanyInputs, made by
 * {@link CustomGcInputsFactory}.
 *
 * The settings hold no connection: the caller passes the drawn asset whose settings are open.
 */
public class CustomGcInputs {
    protected final CustomSolarfarmAddButton solarfarmAddButton;
    protected final CustomWindfarmAddButton windfarmAddButton;
    protected final CustomBatteryAddButton batteryAddButton;
    protected final CustomGcRemoveButton removeButton;
    protected final CustomGcRemoveAllButton removeAllButton;
    protected final List<InputDef> buttons;
    protected final List<InputDef> solarfarmInputs;
    protected final List<InputDef> windfarmInputs;
    protected final List<InputDef> batteryInputs;

    public CustomGcInputs(CustomSolarfarmAddButton solarfarmAddButton, CustomWindfarmAddButton windfarmAddButton,
                          CustomBatteryAddButton batteryAddButton, CustomGcRemoveButton removeButton,
                          CustomGcRemoveAllButton removeAllButton, List<InputDef> solarfarmInputs,
                          List<InputDef> windfarmInputs, List<InputDef> batteryInputs) {
        this.solarfarmAddButton = solarfarmAddButton;
        this.windfarmAddButton = windfarmAddButton;
        this.batteryAddButton = batteryAddButton;
        this.removeButton = removeButton;
        this.removeAllButton = removeAllButton;
        this.buttons = List.of(
                solarfarmAddButton.getInputDefWithDescriptions(),
                windfarmAddButton.getInputDefWithDescriptions(),
                batteryAddButton.getInputDefWithDescriptions(),
                removeButton.getInputDefWithDescriptions(),
                removeAllButton.getInputDefWithDescriptions()
        );
        this.solarfarmInputs = List.copyOf(solarfarmInputs);
        this.windfarmInputs = List.copyOf(windfarmInputs);
        this.batteryInputs = List.copyOf(batteryInputs);
    }

    public CustomSolarfarmAddButton solarfarmAddButton() {
        return this.solarfarmAddButton;
    }

    public CustomWindfarmAddButton windfarmAddButton() {
        return this.windfarmAddButton;
    }

    public CustomBatteryAddButton batteryAddButton() {
        return this.batteryAddButton;
    }

    public CustomGcRemoveButton removeButton() {
        return this.removeButton;
    }

    public CustomGcRemoveAllButton removeAllButton() {
        return this.removeAllButton;
    }

    /** The definitions of the five buttons, in the order the screen shows them. */
    public List<InputDef> buttons() {
        return this.buttons;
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
