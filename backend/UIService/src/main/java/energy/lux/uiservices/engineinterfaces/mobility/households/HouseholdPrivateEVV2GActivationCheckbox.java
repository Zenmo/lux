package energy.lux.uiservices.engineinterfaces.mobility.households;

import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.energyassets.EAElectricVehicle;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.inputs.MobilitySliderIds;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.ArrayList;
import java.util.List;
import energy.lux.uiservices.engineinterfaces.mobility.V2GUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getActiveHouses;

public class HouseholdPrivateEVV2GActivationCheckbox implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Met deze knop kun je V2G activeren voor privé geparkeerde EV's. "
                + "Hierbij zullen alle EV's die het ondersteunen V2G toepassen wanneer het volgens de geselecteerde "
                + "laadstrategie gewenst is. "
                + "V2G werkt alleen met de laadstrategie 'Slim laden: Prijs gestuurd' of 'Slim laden: Netbewust'.";
    }

    @Override
    public String getEnglishDescription() {
        return "With this button you can activate V2G for privately parked EVs. "
                + "All EVs that support it will then apply V2G whenever the selected charging strategy calls for it. "
                + "V2G only works with the charging strategy 'Slim laden: Prijs gestuurd' or 'Slim laden: Netbewust'.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                MobilitySliderIds.HOUSEHOLD_V2G_PRIVATE_ACTIVE,
                "Activeer V2G",
                "Activate V2G",
                "mob_households1",
                0,
                InputType.CHECKBOX,
                (m, gcs) -> v2gActivePrivateParking(getActiveHouses(gcs)),
                (m, v, gcs) -> V2GUtil.activateV2G(m, v != 0, getActiveHouses(gcs))
        ).withDisabled((m, gcs) -> V2GUtil.v2gUnavailable(privatelyParkedEVHouses(getActiveHouses(gcs))));
    }

    /// The active driveway houses with an EV: the ones this checkbox reads.
    static List<GCHouse> privatelyParkedEVHouses(List<GCHouse> houses) {
        List<GCHouse> out = new ArrayList<>();
        for (GCHouse h : houses) {
            if (h.v_isActive && h.p_eigenOprit && !h.c_electricVehicles.isEmpty()) {
                out.add(h);
            }
        }
        return out;
    }

    // Reader
    /**
     * Ticked iff at least one active driveway house owns an EV and EVERY such house has V2G active.
     */
    public static double v2gActivePrivateParking(List<GCHouse> houses) {
        boolean anyEv = false;
        for (GCHouse h : houses) {
            if (h.v_isActive && h.p_eigenOprit) {
                boolean hasEv = false;
                for (I_Vehicle v : h.c_vehicleAssets) {
                    if (v instanceof EAElectricVehicle) {
                        hasEv = true;
                        break;
                    }
                }
                if (hasEv) {
                    anyEv = true;
                    if (!h.f_getV2GActive()) {
                        return 0.0;
                    }
                }
            }
        }
        return anyEv ? 1.0 : 0.0;
    }
}
