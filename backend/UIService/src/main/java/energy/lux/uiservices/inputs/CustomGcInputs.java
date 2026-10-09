package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.uiservices.engineinterfaces.electricity.collective.CustomGcService;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.CustomBatteryOperationModeDropdown;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.CustomBatteryPowerSlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.CustomBatteryStorageSlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.CustomSolarfarmCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.CustomSolarfarmCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.CustomSolarfarmFeedinCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customsolarfarm.CustomSolarfarmOrientationDropdown;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.CustomWindfarmCapacitySlider;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.CustomWindfarmCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.collective.customwindfarm.CustomWindfarmFeedinCapacitySlider;
import java.util.List;

/**
 * Every control (InputDef) of a solar park, wind park or battery the user drew on the map.
 * Analogue of ElectricityInputs and CompanyInputs.
 *
 * The definitions hold no connection: the caller passes the drawn asset whose settings are open.
 */
public final class CustomGcInputs {
    private static final List<InputDef> SOLARFARM_INPUTS = List.of(
            new CustomSolarfarmCapacitySlider().getInputDefWithDescriptions(),
            new CustomSolarfarmOrientationDropdown().getInputDefWithDescriptions(),
            new CustomSolarfarmCurtailmentCheckbox().getInputDefWithDescriptions(),
            new CustomSolarfarmFeedinCapacitySlider().getInputDefWithDescriptions()
    );
    private static final List<InputDef> WINDFARM_INPUTS = List.of(
            new CustomWindfarmCapacitySlider().getInputDefWithDescriptions(),
            new CustomWindfarmCurtailmentCheckbox().getInputDefWithDescriptions(),
            new CustomWindfarmFeedinCapacitySlider().getInputDefWithDescriptions()
    );
    private static final List<InputDef> BATTERY_INPUTS = List.of(
            new CustomBatteryStorageSlider().getInputDefWithDescriptions(),
            new CustomBatteryPowerSlider().getInputDefWithDescriptions(),
            new CustomBatteryOperationModeDropdown().getInputDefWithDescriptions()
    );

    private CustomGcInputs() {
    }

    /** The controls of one kind of drawn asset, in the order they are shown. A kind that cannot be drawn has none. */
    public static List<InputDef> inputsOf(OL_GISObjectType kind) {
        return switch (kind) {
            case SOLARFARM -> SOLARFARM_INPUTS;
            case WINDFARM -> WINDFARM_INPUTS;
            case BATTERY -> BATTERY_INPUTS;
            default -> List.of();
        };
    }

    /**
     * Apply one control value to one drawn asset. A control of another kind of asset is ignored.
     *
     * @return whether anything was applied
     */
    public static boolean applyValue(EnergyModel em, GridConnection gc, String inputId, double value) {
        for (InputDef d : inputsOf(CustomGcService.kindOf(gc))) {
            if (d.id().equals(inputId)) {
                d.effect().apply(em, value, List.of(gc));
                return true;
            }
        }
        return false;
    }
}
