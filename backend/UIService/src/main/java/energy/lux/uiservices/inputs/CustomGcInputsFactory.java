package energy.lux.uiservices.inputs;

import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcRemoveAllButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcRemoveButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.CustomBatteryAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.settings.CustomBatteryOperationModeDropdown;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.settings.CustomBatteryPowerSlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.settings.CustomBatteryStorageSlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.CustomSolarfarmAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.settings.CustomSolarfarmCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.settings.CustomSolarfarmCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.settings.CustomSolarfarmFeedinCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.settings.CustomSolarfarmOrientationDropdown;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.CustomWindfarmAddButton;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.settings.CustomWindfarmCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.settings.CustomWindfarmCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.settings.CustomWindfarmFeedinCapacitySlider;
import java.util.List;

/**
 * The buttons and settings of the solar parks, wind parks and batteries a user draws on the map. Each method gives
 * what lux uses. A project changes one by overriding its method and handing its own factory to
 * {@link InputCatalogFactory}.
 */
public class CustomGcInputsFactory {

    public CustomGcInputs create() {
        return new CustomGcInputs(
                solarfarmAddButton(),
                windfarmAddButton(),
                batteryAddButton(),
                removeButton(),
                removeAllButton(),
                solarfarmInputs(),
                windfarmInputs(),
                batteryInputs()
        );
    }

    protected CustomSolarfarmAddButton solarfarmAddButton() {
        return new CustomSolarfarmAddButton();
    }

    protected CustomWindfarmAddButton windfarmAddButton() {
        return new CustomWindfarmAddButton();
    }

    protected CustomBatteryAddButton batteryAddButton() {
        return new CustomBatteryAddButton();
    }

    protected CustomGcRemoveButton removeButton() {
        return new CustomGcRemoveButton();
    }

    protected CustomGcRemoveAllButton removeAllButton() {
        return new CustomGcRemoveAllButton();
    }

    protected List<InputDef> solarfarmInputs() {
        return List.of(
                new CustomSolarfarmCapacitySlider().getInputDefWithDescriptions(),
                new CustomSolarfarmOrientationDropdown().getInputDefWithDescriptions(),
                new CustomSolarfarmCurtailmentCheckbox().getInputDefWithDescriptions(),
                new CustomSolarfarmFeedinCapacitySlider().getInputDefWithDescriptions()
        );
    }

    protected List<InputDef> windfarmInputs() {
        return List.of(
                new CustomWindfarmCapacitySlider().getInputDefWithDescriptions(),
                new CustomWindfarmCurtailmentCheckbox().getInputDefWithDescriptions(),
                new CustomWindfarmFeedinCapacitySlider().getInputDefWithDescriptions()
        );
    }

    protected List<InputDef> batteryInputs() {
        return List.of(
                new CustomBatteryStorageSlider().getInputDefWithDescriptions(),
                new CustomBatteryPowerSlider().getInputDefWithDescriptions(),
                new CustomBatteryOperationModeDropdown().getInputDefWithDescriptions()
        );
    }
}
