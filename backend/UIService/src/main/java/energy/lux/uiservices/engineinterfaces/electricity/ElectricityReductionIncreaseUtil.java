package energy.lux.uiservices.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.I_ProfileAsset;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import java.util.List;

public class ElectricityReductionIncreaseUtil {
    // Reader
    public static double demandSavings_pct(List<? extends GridConnection> gcs) {
        double totalBase_kWh = 0, totalSaved_kWh = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) {
                continue;
            }
            for (I_ProfileAsset p : gc.f_getAllProfileAssets()) {
                if (p.getAssetFlowCategory() == OL_AssetFlowCategories.fixedConsumptionElectric_kW) {
                    double base = p.getBaseConsumption_kWh();
                    totalBase_kWh += base;
                    totalSaved_kWh += (1 - p.getProfileScaling_fr()) * base;
                }
            }
        }
        return totalBase_kWh > 0 ? totalSaved_kWh / totalBase_kWh * 100 : 0;
    }

    // Effect
    public static void setElectricityDemandReduction_pct(
            EnergyModel em,
            double demandReduction_pct,
            List<? extends GridConnection> gcList
    ) {
        double scalingFactor = 1 - demandReduction_pct / 100;

        for (GridConnection gc : gcList) {
            // Set Profile Assets
            for (I_ProfileAsset j_ea : gc.f_getAllProfileAssets()) {
                if (j_ea.getAssetFlowCategory() == OL_AssetFlowCategories.fixedConsumptionElectric_kW) {
                    j_ea.setProfileScaling_fr(scalingFactor);
                }
            }
        }
    }
}
