package energy.lux.uiservices.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.J_CurtailManagementContractCapacity;
import java.util.List;

public class RegionCurtailmentCheckBox {
    public static double curtailmentActive(List<GCNeighborhood> neighborhoods) {
        for (GCNeighborhood NBH : neighborhoods) {
            if (NBH.f_getExternalAssetManagement(I_CurtailManagement.class) == null) {
                return 0.0;
            }
        }
        return 1.0;
    }

    public static void setCurtailment(EnergyModel em, boolean activateCurtailment, List<GCNeighborhood> neighborhoods) {
        for (GCNeighborhood NBH : neighborhoods) {
            if (activateCurtailment) {
                NBH.f_setExternalAssetManagement(new J_CurtailManagementContractCapacity(NBH, em.p_timeParameters));
            } else {
                NBH.f_removeExternalAssetManagement(I_CurtailManagement.class);
            }
        }
    }
}
