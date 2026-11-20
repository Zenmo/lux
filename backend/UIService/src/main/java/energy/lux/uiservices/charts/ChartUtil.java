package energy.lux.uiservices.charts;

import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

public final class ChartUtil {

    static final double HEAT_BALANCE_EPSILON_KWH = 1e-6;

    private ChartUtil() {
    }

    /**
     * The value, or null when it is not a number: the results carry no infinite or undefined amounts.
     */
    public static Double finiteOrNull(Double value) {
        return value != null && Double.isFinite(value) ? value : null;
    }

    /**
     * Whether external district heat flows exist in this run, from delivery sets or net external heat exchange.
     */
    public static boolean hasHeatNetwork(J_RapidRunData data) {
        if (data == null) {
            return false;
        }
        if (data.assetsMetaData != null
                && data.assetsMetaData.activeAssetFlows != null
                && data.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) {
            return true;
        }
        ZeroAccumulator heatBalance = data.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.HEAT);
        return heatBalance != null
                && (heatBalance.getIntegralPos_kWh() > HEAT_BALANCE_EPSILON_KWH
                        || heatBalance.getIntegralNeg_kWh() < -HEAT_BALANCE_EPSILON_KWH);
    }
}
