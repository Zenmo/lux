package energy.lux.uiservices.engineinterfaces.mobility.companydashboard;

import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingManagement;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.ChargingManagementMaximumAvailablePower;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import energy.lux.uiservices.engineinterfaces.mobility.SmartChargingUtil;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class DashboardSmartChargingCheckbox implements I_InputDefImplementation {
    @Override
    public String getDutchDescription() {
        return "Standaard laden wagens gewoon met een maximaal vermogen. "
                + "Vink je deze knop aan, dan gaan de wagens van dit bedrijf slim laden: "
                + "Voertuigen laden op met een zo vlak mogelijk profiel, "
                + "waardoor ze vervolgens wel hun geplande rit kunnen maken, zonder voor grote pieken te zorgen.";
    }

    @Override
    public String getEnglishDescription() {
        return "By default, vehicles simply charge at maximum power. "
                + "If you tick this box, the vehicles of this company charge smartly: "
                + "vehicles charge with a profile that is as flat as possible, "
                + "so that they can still make their planned trip without causing large peaks.";
    }
    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                "cb_smartChargingCompany",
                "Slim laden",
                "Smart charging",
                "mobility",
                0,
                InputType.CHECKBOX,
                (m, gcs) -> smartChargingOn(getSingle(gcs)) ? 1 : 0,
                (m, v, gcs) -> SmartChargingUtil.setChargingAttitude(
                        m,
                        v != 0 ? OL_ChargingAttitude.MAX_POWER : OL_ChargingAttitude.SIMPLE,
                        List.of(getSingle(gcs))
                )
        );
    }

    /**
     * {@code f_setSelectedGCSliders} smart-charging reader (REMAKE_SPEC §4.3): the checkbox is on when the
     * connection's charging management is the max-available-power one.
     */
    private static boolean smartChargingOn(GridConnection gc) {
        if (!gc.f_isAssetManagementActive(I_ChargingManagement.class)) {
            return false;
        }
        return gc.f_getExternalAssetManagement(I_ChargingManagement.class) instanceof ChargingManagementMaximumAvailablePower;
    }
}
