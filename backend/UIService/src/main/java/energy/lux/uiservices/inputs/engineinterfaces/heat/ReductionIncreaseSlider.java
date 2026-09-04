package energy.lux.uiservices.inputs.engineinterfaces.heat;

import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAProfile;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

import java.util.List;

public class ReductionIncreaseSlider {
    // Reader

    /// Heat
    private static double heatSavingsPct(List<? extends GridConnection> gcs) {
        double totalBase_kWh = 0, totalSaved_kWh = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) continue;
            for (J_EAProfile p : gc.c_profileAssets) {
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
}
