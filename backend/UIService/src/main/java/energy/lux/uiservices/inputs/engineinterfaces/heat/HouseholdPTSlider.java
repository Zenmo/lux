package energy.lux.uiservices.inputs.engineinterfaces.heat;

import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;

import java.util.List;

public class HouseholdPTSlider {
    // Reader
    private static double housePtPct(List<GCHouse> houses) {
        int nb = houses.size();
        if (nb == 0) return 0;
        long withPT = houses.stream()
                .filter(x -> x.v_liveAssetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.ptProductionHeat_kW)).count();
        return 100.0 * withPT / nb;
    }

    // Effect
}
