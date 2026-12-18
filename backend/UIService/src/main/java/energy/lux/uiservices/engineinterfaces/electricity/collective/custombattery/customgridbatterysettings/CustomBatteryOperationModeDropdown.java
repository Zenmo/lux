package energy.lux.uiservices.engineinterfaces.electricity.collective.custombattery.customgridbatterysettings;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPeakShaving;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPrice;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumptionGridNode;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.uiservices.engineinterfaces.I_InputDefImplementation;
import energy.lux.uiservices.inputs.InputDefDefault;
import energy.lux.uiservices.inputs.InputType;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

public class CustomBatteryOperationModeDropdown implements I_InputDefImplementation {
    public static final String ID = "customGCGridBatteryAlgorithm";

    private static final List<String> OPTIONS = List.of("Zelfverbruik", "Peak shaving", "Prijssturing");

    @Override
    public String getDutchDescription() {
        return "Hiermee kies je hoe deze batterij wordt aangestuurd. "
                + "Zelfverbruik: de batterij laadt bij een overschot en ontlaadt bij vraag op het trafostation "
                + "waar hij op is aangesloten. "
                + "Peak shaving: de batterij houdt de belasting van dat trafostation binnen de capaciteit van het station. "
                + "Prijssturing: de batterij laadt bij lage en ontlaadt bij hoge stroomprijzen.";
    }

    @Override
    public String getEnglishDescription() {
        return "Here you choose how this battery is operated. "
                + "'Zelfverbruik' (self-consumption): the battery charges on a surplus and discharges on demand "
                + "at the transformer it is connected to. "
                + "'Peak shaving': the battery keeps the load of that transformer within the transformer's capacity. "
                + "'Prijssturing' (price steering): the battery charges at low and discharges at high electricity prices.";
    }

    @Override
    public InputDefDefault getInputDef() {
        return new InputDefDefault(
                ID,
                "Aansturing",
                "Operating mode",
                OL_GISObjectType.BATTERY.toString(),
                0,
                InputType.ENUM,
                (m, gcs) -> operationModeIndex(getSingle(gcs)),
                (m, v, gcs) -> setOperationMode(m, getSingle(gcs), (int) v),
                OPTIONS
        );
    }

    public static int operationModeIndex(GridConnection gc) {
        I_BatteryManagement current = gc.f_getBatteryManagement();
        if (current instanceof J_BatteryManagementPeakShaving) {
            return 1;
        }
        if (current instanceof J_BatteryManagementPrice) {
            return 2;
        }
        return 0; // "Zelfverbruik", also for any other mode
    }

    // Effect
    public static void setOperationMode(EnergyModel em, GridConnection gc, int index) {
        if (index < 0 || index >= OPTIONS.size()) {
            return;
        }
        I_BatteryManagement operationMode;
        if (index == 1) {
            J_BatteryManagementPeakShaving peakShaving = new J_BatteryManagementPeakShaving(gc, em.p_timeParameters);
            peakShaving.setTarget(gc.p_parentNodeElectric);
            operationMode = peakShaving;
        } else if (index == 2) {
            operationMode = new J_BatteryManagementPrice(gc, em.p_timeParameters);
        } else {
            operationMode = new J_BatteryManagementSelfConsumptionGridNode(gc, em.p_timeParameters);
        }
        gc.f_setBatteryManagement(operationMode);
    }
}
