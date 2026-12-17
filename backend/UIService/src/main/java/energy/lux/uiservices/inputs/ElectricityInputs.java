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

public class ElectricityInputs {
    protected final List<InputDef> inputObjects;
    /// The buttons and settings of the solar parks, wind parks and batteries a user draws on the map. They stay out of
    /// the input list, which is read over the whole area: a setting acts on one drawn asset, and a button holds no value.
    protected final CustomSolarfarmAddButton customSolarfarmAddButton;
    protected final CustomWindfarmAddButton customWindfarmAddButton;
    protected final CustomBatteryAddButton customBatteryAddButton;
    protected final CustomGcRemoveButton customGcRemoveButton;
    protected final CustomGcRemoveAllButton customGcRemoveAllButton;
    protected final List<InputDef> customGcButtons;
    protected final List<InputDef> customSolarfarmInputObjects;
    protected final List<InputDef> customWindfarmInputObjects;
    protected final List<InputDef> customBatteryInputObjects;

    public ElectricityInputs(List<InputDef> inputObjects, CustomSolarfarmAddButton customSolarfarmAddButton,
                             CustomWindfarmAddButton customWindfarmAddButton, CustomBatteryAddButton customBatteryAddButton,
                             CustomGcRemoveButton customGcRemoveButton, CustomGcRemoveAllButton customGcRemoveAllButton,
                             List<InputDef> customSolarfarmInputObjects, List<InputDef> customWindfarmInputObjects,
                             List<InputDef> customBatteryInputObjects) {
        this.inputObjects = List.copyOf(inputObjects);
        this.customSolarfarmAddButton = customSolarfarmAddButton;
        this.customWindfarmAddButton = customWindfarmAddButton;
        this.customBatteryAddButton = customBatteryAddButton;
        this.customGcRemoveButton = customGcRemoveButton;
        this.customGcRemoveAllButton = customGcRemoveAllButton;
        this.customGcButtons = List.of(
                customSolarfarmAddButton.getInputDefWithDescriptions(),
                customWindfarmAddButton.getInputDefWithDescriptions(),
                customBatteryAddButton.getInputDefWithDescriptions(),
                customGcRemoveButton.getInputDefWithDescriptions(),
                customGcRemoveAllButton.getInputDefWithDescriptions()
        );
        this.customSolarfarmInputObjects = List.copyOf(customSolarfarmInputObjects);
        this.customWindfarmInputObjects = List.copyOf(customWindfarmInputObjects);
        this.customBatteryInputObjects = List.copyOf(customBatteryInputObjects);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    public CustomSolarfarmAddButton customSolarfarmAddButton() {
        return this.customSolarfarmAddButton;
    }

    public CustomWindfarmAddButton customWindfarmAddButton() {
        return this.customWindfarmAddButton;
    }

    public CustomBatteryAddButton customBatteryAddButton() {
        return this.customBatteryAddButton;
    }

    public CustomGcRemoveButton customGcRemoveButton() {
        return this.customGcRemoveButton;
    }

    public CustomGcRemoveAllButton customGcRemoveAllButton() {
        return this.customGcRemoveAllButton;
    }

    /** The definitions of the five buttons for drawn assets, in the order the screen shows them. */
    public List<InputDef> customGcButtons() {
        return this.customGcButtons;
    }

    /** The settings of one kind of drawn asset, in the order they are shown. A kind that cannot be drawn has none. */
    public List<InputDef> customGcInputsOf(OL_GISObjectType kind) {
        return switch (kind) {
            case SOLARFARM -> this.customSolarfarmInputObjects;
            case WINDFARM -> this.customWindfarmInputObjects;
            case BATTERY -> this.customBatteryInputObjects;
            default -> List.of();
        };
    }

    /**
     * Apply one setting to one drawn asset. A setting of another kind of asset is ignored.
     *
     * @return whether anything was applied
     */
    public boolean applyCustomGcValue(EnergyModel em, GridConnection gc, String inputId, double value) {
        for (InputDef d : customGcInputsOf(CustomGcUtil.kindOf(gc))) {
            if (d.id().equals(inputId)) {
                d.effect().apply(em, value, List.of(gc));
                return true;
            }
        }
        return false;
    }
}
