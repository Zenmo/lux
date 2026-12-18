package energy.lux.uiservices.engineinterfaces.mobility.households;

import energy.lux.engine.gridconnections.GCPublicCharger;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import energy.lux.uiservices.engineinterfaces.mobility.SmartChargingUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getPublicChargers;

public class PublicChargerChargingAttitudeDropdown implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met dit dropdownmenu kun je uitkiezen welke laadstrategie je wilt toepassen op alle actieve publieke "
                + "laadpalen.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this drop-down menu you can choose which charging strategy to apply to all active public charging "
                + "points.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.HOUSEHOLD_PUBLIC_CHARGING_STRATEGY,
                "Laad strategie",
                "Charging strategy",
                "mob_households2",
                0,
                InputType.ENUM,
                (m, gcs) -> chargingStrategyIndexPublicChargers(
                        getPublicChargers(gcs),
                        SmartChargingUtil.CHARGING_OPTIONS
                ),
                (m, v, gcs) -> {
                    // The reader reports the sentinel index for "Gevarieerd", a state you can read but not set;
                    // attitudeForIndex maps it to null and f_addChargingManagement would throw on it.
                    OL_ChargingAttitude attitude = SmartChargingUtil.attitudeForIndex((int) v, true);
                    if (attitude != null) {
                        SmartChargingUtil.setChargingAttitude(m, attitude, getPublicChargers(gcs));
                    }
                },
                SmartChargingUtil.CHARGING_OPTIONS
        );
    }

    // Reader
    /**
     * Current charging-strategy index of the public chargers (f_updateMobilitySliders_households:1485): the
     * first ACTIVE charger sets the attitude; any active charger that differs makes it CUSTOM (Gevarieerd).
     */
    public static double chargingStrategyIndexPublicChargers(
            List<GCPublicCharger> chargers,
            List<String> CHARGING_OPTIONS
    ) {
        List<GCPublicCharger> active = PublicChargerSlider.activeChargers(chargers);
        OL_ChargingAttitude cur =
                active.isEmpty() ? OL_ChargingAttitude.SIMPLE : active.get(0).f_getCurrentChargingType();
        for (GCPublicCharger c : active) {
            if (cur != OL_ChargingAttitude.CUSTOM && c.f_getCurrentChargingType() != cur) {
                cur = OL_ChargingAttitude.CUSTOM;
            }
        }
        return SmartChargingUtil.chargingAttitudeToIndex(cur, true, CHARGING_OPTIONS);
    }
}
