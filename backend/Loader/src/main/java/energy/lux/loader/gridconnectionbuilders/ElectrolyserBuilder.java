package energy.lux.loader.gridconnectionbuilders;
import java.util.ArrayList;
import java.util.List;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.J_Address;
import energy.lux.engine.energyassets.J_EAConversionElectrolyser;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyConversion;
import energy.lux.engine.managementclasses.assetmanagements.electrolysermanagements.I_ElectrolyserManagement;
import energy.lux.engine.managementclasses.assetmanagements.electrolysermanagements.J_ElectrolyserManagementPowerSurplus;
import energy.lux.engine.managementclasses.assetmanagements.electrolysermanagements.J_ElectrolyserManagementPrice;
import energy.lux.engine.managementclasses.energymanagements.J_EnergyManagementElectrolyser;
import energy.lux.engine.optionlists.OL_ElectrolyserState;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.datarecords.ElectrolyserData;

public class ElectrolyserBuilder {

    public ElectrolyserBuilder() {
    }

    /** f_createElectrolysers (Functions.java:465). Electrolyser1 is initially_active=false (paused at init);
     *  NO dedupe by gc_id (only owner is deduped). */
    public void f_createElectrolysers(List<ElectrolyserData> c_electrolyser_data, GISBuilder gisBuilder, EnergyModel energyModel) {
        List<String> existing_actors = new ArrayList<>();
        for (ElectrolyserData dataElectrolyser : c_electrolyser_data) {
            GCEnergyConversion H2Electrolyser = energyModel.add_EnergyConversionSites();
            H2Electrolyser.energyModel = energyModel;
            H2Electrolyser.onCreate();
            H2Electrolyser.p_gridConnectionID = dataElectrolyser.gc_id();
            H2Electrolyser.p_ownerID = dataElectrolyser.owner_id();
            H2Electrolyser.p_parentNodeElectricID = dataElectrolyser.gridnode_id();
            H2Electrolyser.p_address = new J_Address(dataElectrolyser.streetname(), dataElectrolyser.house_number(),
                    dataElectrolyser.house_letter(), dataElectrolyser.house_addition(),
                    dataElectrolyser.postalcode(), dataElectrolyser.city());
            double physicalCapacity_kW = dataElectrolyser.connection_capacity_kw();
            double contractedFeedinCapacity_kW = dataElectrolyser.contracted_feed_in_capacity_kw() != null ? dataElectrolyser.contracted_feed_in_capacity_kw() : physicalCapacity_kW;
            double contractedDeliveryCapacity_kW = dataElectrolyser.contracted_delivery_capacity_kw() != null ? dataElectrolyser.contracted_delivery_capacity_kw() : 0;
            H2Electrolyser.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);
            boolean physicalCapacityKnown = physicalCapacity_kW > 0;
            boolean contractedFeedinCapacityKnown = dataElectrolyser.contracted_feed_in_capacity_kw() != null;
            boolean contractedDeliveryCapacityKnown = dataElectrolyser.contracted_delivery_capacity_kw() != null;
            H2Electrolyser.v_liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);

            H2Electrolyser.v_isActive = dataElectrolyser.initially_active();

            // EMS wiring order is load-bearing: set the electrolyser EMS FIRST so f_setExternalAssetManagement
            // delegates to it (rather than lazily creating a J_EnergyManagementDefault).
            H2Electrolyser.f_setEnergyManagement(new J_EnergyManagementElectrolyser(H2Electrolyser, energyModel.p_timeParameters));
            I_ElectrolyserManagement electrolyserManagement;
            switch (dataElectrolyser.default_operation_mode()) {
                case PRICE:
                    double maxElectricityPriceForProfit_eurp_kWh = dataElectrolyser.conversion_efficiency()
                            * energyModel.avgc_data.economicAVGC().getAvgCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers.HYDROGEN);
                    electrolyserManagement = new J_ElectrolyserManagementPrice(H2Electrolyser, maxElectricityPriceForProfit_eurp_kWh, energyModel.p_timeParameters);
                    break;
                case POWER_SURPLUS:
                    GridNode targetGN = findFirst(energyModel.pop_gridNodes, gn -> gn.p_gridNodeID.equals(H2Electrolyser.p_parentNodeElectricID));
                    electrolyserManagement = new J_ElectrolyserManagementPowerSurplus(H2Electrolyser, targetGN, energyModel.p_timeParameters);
                    break;
                default:
                    electrolyserManagement = new J_ElectrolyserManagementPowerSurplus(H2Electrolyser, energyModel.p_timeParameters);
            }
            H2Electrolyser.f_setExternalAssetManagement(electrolyserManagement);

            if (dataElectrolyser.detailedElectrolyserModel()) {
                new J_EAConversionElectrolyser(H2Electrolyser, dataElectrolyser.capacity_electric_kw(), dataElectrolyser.conversion_efficiency(),
                        energyModel.p_timeParameters, OL_ElectrolyserState.STANDBY, dataElectrolyser.idle_consumption_power_ratio(),
                        dataElectrolyser.min_production_ratio(), dataElectrolyser.load_change_time_h(), dataElectrolyser.start_up_time_shutdown_h(),
                        dataElectrolyser.start_up_time_standby_h(), dataElectrolyser.start_up_time_idle_h());
            } else {
                new J_EAConversionElectrolyser(H2Electrolyser, dataElectrolyser.capacity_electric_kw(), dataElectrolyser.conversion_efficiency(), energyModel.p_timeParameters);
            }

            ConnectionOwner owner;
            if (!existing_actors.contains(H2Electrolyser.p_ownerID)) {
                owner = energyModel.add_pop_connectionOwners();
                owner.energyModel = energyModel;
                owner.onCreate();
                owner.p_actorID = H2Electrolyser.p_ownerID;
                owner.b_dataSharingAgreed = true;
                existing_actors.add(H2Electrolyser.p_ownerID);
            } else {
                owner = findFirst(energyModel.f_getConnectionOwners(), p -> p.p_actorID.equals(dataElectrolyser.owner_id()));
            }
            H2Electrolyser.p_owner = owner;

            if (dataElectrolyser.polygon() != null) {
                GIS_Object area = gisBuilder.f_createGISObject(dataElectrolyser.gc_name(), dataElectrolyser.latitude(), dataElectrolyser.longitude(), dataElectrolyser.polygon(), OL_GISObjectType.ELECTROLYSER, energyModel);

                area.c_containedGridConnections.add(H2Electrolyser);
                H2Electrolyser.c_connectedGISObjects.add(area);
            }
        }
    }
}
