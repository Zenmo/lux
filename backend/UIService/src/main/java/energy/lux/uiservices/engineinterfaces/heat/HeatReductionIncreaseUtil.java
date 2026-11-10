package energy.lux.uiservices.engineinterfaces.heat;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_ProfileAsset;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.util.List;

public class HeatReductionIncreaseUtil {
    // Reader
    public static double heatDemandReduction_pct(List<? extends GridConnection> gcs) {
        double totalBase_kWh = 0, totalSaved_kWh = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) {
                continue;
            }
            for (I_ProfileAsset p : gc.f_getAllProfileAssets()) {
                if (p.getEnergyCarrier() == OL_EnergyCarriers.HEAT && !(p instanceof J_EAProduction)) {
                    double base = p.getBaseConsumption_kWh();
                    totalBase_kWh += base;
                    totalSaved_kWh += (1 - p.getProfileScaling_fr()) * base;
                }
            }
        }
        return totalBase_kWh > 0 ? totalSaved_kWh / totalBase_kWh * 100 : 0;
    }

    // Effect
    public static void setHeatDemandReduction_pct(
            EnergyModel em,
            double demandReduction_pct,
            List<? extends GridConnection> gcList
    ) {
        double scalingFactor = 1 - demandReduction_pct / 100;
        for (GridConnection gc : gcList) {
            for (I_ProfileAsset j_ea : gc.f_getAllProfileAssets()) {
                if (j_ea.getEnergyCarrier() == OL_EnergyCarriers.HEAT && !(j_ea instanceof J_EAProduction)) {
                    j_ea.setProfileScaling_fr(scalingFactor);
                }
            }
        }
    }

    public static boolean hasHeatDemand(GridConnection gc) {
        for (I_ProfileAsset p : gc.f_getAllProfileAssets()) {
            if (p.getEnergyCarrier() == OL_EnergyCarriers.HEAT && !(p instanceof J_EAProduction)) {
                return true;
            }
        }
        return false;
    }
}
