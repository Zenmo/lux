package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.J_CurtailManagementContractCapacity;
import java.util.List;

public class CurtailmentCheckbox {
    // Reader
    public static double curtailmentActive(List<? extends GridConnection> gcs) {
        for (GridConnection gc : gcs) {
            if (!gc.f_isAssetManagementActive(I_CurtailManagement.class)) {
                return 0.0;
            }
        }
        return 1.0;
    }

    // Effect
    public static void setCurtailment(
            EnergyModel em,
            boolean activateCurtailment,
            List<? extends GridConnection> gcList
    ) {
        for (GridConnection GC : gcList) {
            if (activateCurtailment) {
                GC.f_setExternalAssetManagement(new J_CurtailManagementContractCapacity(GC, em.p_timeParameters));
            } else {
                GC.f_removeExternalAssetManagement(I_CurtailManagement.class);
            }
        }
    }
}
