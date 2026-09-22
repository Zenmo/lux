package energy.lux.uiservices.inputs.engineinterfaces.heat;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAProfile;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.util.List;

public class HeatReductionIncreaseSlider {
    // Reader
    /// Heat
    public static double heatDemandReduction_pct(List<? extends GridConnection> gcs) {
        double totalBase_kWh = 0, totalSaved_kWh = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) {
                continue;
            }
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
    /**
     * Bedrijfs-besparing WARMTE (UI_company Level.level.xml:635 / tabHeating sl_companiesHeatDemandReduction) —
     * VERBATIM. Schaalt elk HEAT-carrier VERBRUIKS-profiel (géén productie) met {@code (1 - pct/100)}. Onderscheidt
     * zich van {@link #setDemandReduction} (die alleen {@code fixedConsumptionElectric_kW} schaalt) door de
     * HEAT-carrier + niet-productie-filter. Positieve pct = besparing.
     */
    public static void setHeatDemandReduction_pct(
            EnergyModel em,
            double demandReduction_pct,
            List<? extends GridConnection> gcList
    ) {
        double scalingFactor = 1 - demandReduction_pct / 100;
        for (GridConnection gc : gcList) {
            for (J_EAProfile j_ea : gc.c_profileAssets) {
                if (j_ea.getEnergyCarrier() == OL_EnergyCarriers.HEAT && !(j_ea instanceof J_EAProduction)) {
                    j_ea.setProfileScaling_fr(scalingFactor);
                }
            }
        }
        // (stripped: f_setScenarioToCustom + f_resetSettings)
    }
}
