package energy.lux.uiservices.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.CurtailManagementContractCapacity;
import java.util.List;

public class CurtailmentUtil {
    // Reader
    public static double curtailmentActive(List<? extends GridConnection> gcs) {
        for (GridConnection gc : gcs) {
            if (!gc.isAssetManagementActive(I_CurtailManagement.class)) {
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
                GC.setExternalAssetManagement(new CurtailManagementContractCapacity(GC, em.p_timeParameters));
            } else {
                GC.removeExternalAssetManagement(I_CurtailManagement.class);
            }
        }
    }
}
