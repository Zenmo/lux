package energy.lux.uiservices.engineinterfaces.mobility.households;

import energy.lux.engine.gridconnections.GCPublicCharger;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import energy.lux.uiservices.engineinterfaces.mobility.V2GUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getPublicChargers;

public class PublicChargerV2GActivationCheckbox implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze knop kun je V2G activeren voor publieke laadpalen. "
                + "Hierbij zullen alle laadpalen die het ondersteunen V2G toepassen wanneer het volgens de geselecteerde "
                + "laadstrategie gewenst is. "
                + "V2G werkt alleen met de laadstrategie 'Slim laden: Prijs gestuurd' of 'Slim laden: Netbewust'.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this button you can activate V2G for public charging points. "
                + "All charging points that support it will then apply V2G whenever the selected charging strategy "
                + "calls for it. "
                + "V2G only works with the charging strategy 'Slim laden: Prijs gestuurd' or 'Slim laden: Netbewust'.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.HOUSEHOLD_V2G_CHARGERS_ACTIVE,
                "Activeer V2G",
                "Activate V2G",
                "mob_households2",
                0,
                InputType.CHECKBOX,
                (m, gcs) -> v2gActiveChargers(getPublicChargers(gcs)),
                // Over ALL chargers, not just the active ones: the source reads f_getAll... here where the V1G/V2G
                // capability sliders read f_getActive...
                (m, v, gcs) -> V2GUtil.activateV2G(m, v != 0, getPublicChargers(gcs))
        ).withDisabled((m, gcs) -> V2GUtil.v2gUnavailable(PublicChargerSlider.activeChargers(getPublicChargers(gcs))));
    }

    // Reader
    /**
     * Ticked iff active chargers exist and ALL of them have V2G active on their charging management.
     */
    public static double v2gActiveChargers(List<GCPublicCharger> chargers) {
        List<GCPublicCharger> active = PublicChargerSlider.activeChargers(chargers);
        if (active.isEmpty()) {
            return 0;
        }
        for (GCPublicCharger c : active) {
            if (c.f_getChargingManagement() == null || !c.f_getChargingManagement().getV2GActive()) {
                return 0.0;
            }
        }
        return 1.0;
    }
}
