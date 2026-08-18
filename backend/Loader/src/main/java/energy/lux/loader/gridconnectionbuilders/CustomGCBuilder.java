package energy.lux.loader.gridconnectionbuilders;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.energyassets.J_EAProfile;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.EnergyAssetCreator;
import energy.lux.loader.GISBuilder;
/**
 * Here it is possible to add custom gcs or adjust existing gcs that are created in the default loader. 
 */
public final class CustomGCBuilder { // Will become abstract class.

    public CustomGCBuilder() {
    }

    /**
     * Builds custom GridConnections, or adjusts existing ones.
     */
    public void buildCustomGC(EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, GISBuilder gisBuilder, J_AVGC_data avgc_data) {
        GridConnection parentGC = findFirst(energyModel.UtilityConnections, company -> company.p_gridConnectionID.contains("school"));
        if (parentGC != null) { // Temporary, till loader is extended in demo project.
            //Delete previous profile
            findFirst(parentGC.c_profileAssets, profile -> profile.getAssetFlowCategory() == OL_AssetFlowCategories.fixedConsumptionElectric_kW).removeEnergyAsset();
            
            //Create new profile
            new J_EAProfile(parentGC, OL_EnergyCarriers.ELECTRICITY, energyModel.f_findProfile("school"), OL_AssetFlowCategories.fixedConsumptionElectric_kW, energyModel.p_timeParameters);
            return;
        }
    }
}
