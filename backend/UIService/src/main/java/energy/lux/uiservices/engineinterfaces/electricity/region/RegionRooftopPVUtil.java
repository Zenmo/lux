package energy.lux.uiservices.engineinterfaces.electricity.region;

import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GCNeighborhood;
import java.util.List;
import java.util.function.ToDoubleFunction;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class RegionRooftopPVUtil {
    public static double rooftopPV_pct(List<GCNeighborhood> neighborhoods, String assetName, ToDoubleFunction<GCNeighborhood> potential_kW) {
        double totalPotential_kW = 0;
        double totalInstalled_kW = 0;
        for (GCNeighborhood NBH : neighborhoods) {
            totalPotential_kW += potential_kW.applyAsDouble(NBH);
            totalInstalled_kW += findRooftopPV(NBH, assetName).getCapacityElectric_kW();
        }
        return totalInstalled_kW / totalPotential_kW * 100.0;
    }

    public static void setRooftopPV_pct(double sliderValue_pct, List<GCNeighborhood> neighborhoods, String assetName, ToDoubleFunction<GCNeighborhood> potential_kW) {
        for (GCNeighborhood NBH : neighborhoods) {
            J_EAProduction PV_EA = findRooftopPV(NBH, assetName);
            PV_EA.setCapacityElectric_kW(potential_kW.applyAsDouble(NBH) * sliderValue_pct / 100.0, NBH);
        }
    }

    private static J_EAProduction findRooftopPV(GCNeighborhood NBH, String assetName) {
        J_EAProduction PV_EA = findFirst(NBH.c_productionAssets, EA -> EA.getName().equals(assetName));
        if (PV_EA == null) {
            throw new IllegalStateException("No production asset '" + assetName + "' in neighborhood " + NBH.p_gridConnectionID);
        }
        return PV_EA;
    }
}
