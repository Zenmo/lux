package energy.lux.uiservices.inputs.engineinterfaces.electricity;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAProfile;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import java.util.List;

public class ElectricityReductionIncreaseSlider {
    // Reader
    public static double demandSavings_pct(List<? extends GridConnection> gcs) {
        double totalBase_kWh = 0, totalSaved_kWh = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) {
                continue;
            }
            for (J_EAProfile p : gc.c_profileAssets) {
                if (p.getAssetFlowCategory() == OL_AssetFlowCategories.fixedConsumptionElectric_kW) {
                    double base = p.getBaseConsumption_kWh();
                    totalBase_kWh += base;
                    totalSaved_kWh += (1 - p.getProfileScaling_fr()) * base;
                }
            }
        }
        return totalBase_kWh > 0 ? totalSaved_kWh / totalBase_kWh * 100 : 0;
    }

    public static double demandIncrease_pct(List<? extends GridConnection> gcs) {
        return -demandSavings_pct(gcs);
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
            for (J_EAProfile j_ea : gc.c_profileAssets) {
                if (j_ea.getAssetFlowCategory() == OL_AssetFlowCategories.fixedConsumptionElectric_kW) {
                    j_ea.setProfileScaling_fr(scalingFactor);
                }
            }
        }
    }

    public static void setElectricityDemandIncrease_pct(
            EnergyModel em,
            double demandReduction_pct,
            List<? extends GridConnection> gcList
    ) {
        setElectricityDemandReduction_pct(em, -demandReduction_pct, gcList);
    }
}
