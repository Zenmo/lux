package energy.lux.loader.gridconnectionbuilders;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.*;
import energy.lux.engine.actors.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.managementclasses.assetmanagements.electrolysermanagements.*;
import energy.lux.engine.managementclasses.energymanagements.*;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.HeadlessLoader;
import energy.lux.loader.SubScope;
import energy.lux.loader.datarecords.*;
import java.util.*;

/**
 * The electrolyser GridConnection branch of the loader, extracted from {@link HeadlessLoader}: one
 * {@link GCEnergyConversion} per ELECTROLYSERS row with its EMS, operation-mode management and conversion
 * asset.
 *
 * <p>The subscope filter and the loader-wide state ({@code db}, {@code energyModel}) are reached through the
 * {@link #loader} back-reference, so the ported body keeps its original semantics and its AnyLogic line
 * references.
 *
 * <p><i>PORT-DOC (bucket B) — written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class ElectrolyserBuilder {

    private final HeadlessLoader loader;

    public ElectrolyserBuilder(HeadlessLoader loader) {
        this.loader = loader;
    }

    /** f_createElectrolysers (Functions.java:465). Electrolyser1 is initially_active=false (paused at init);
     *  NO dedupe by gc_id (only owner is deduped). GIS stripped. */
    public void f_createElectrolysers() {
        List<String> existing_actors = new ArrayList<>();
        for (ElectrolyserData dataElectrolyser : SubScope.f_getElectrolysersInSubScope(loader.db.c_electrolyser_data)) {
            GCEnergyConversion H2Electrolyser = loader.energyModel.add_EnergyConversionSites();
            H2Electrolyser.energyModel = loader.energyModel;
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
            H2Electrolyser.f_setEnergyManagement(new J_EnergyManagementElectrolyser(H2Electrolyser, loader.energyModel.p_timeParameters));
            I_ElectrolyserManagement electrolyserManagement;
            switch (dataElectrolyser.default_operation_mode()) {
                case PRICE:
                    double maxElectricityPriceForProfit_eurp_kWh = dataElectrolyser.conversion_efficiency()
                            * loader.energyModel.avgc_data.economicAVGC.getAvgCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers.HYDROGEN);
                    electrolyserManagement = new J_ElectrolyserManagementPrice(H2Electrolyser, maxElectricityPriceForProfit_eurp_kWh, loader.energyModel.p_timeParameters);
                    break;
                case POWER_SURPLUS:
                    GridNode targetGN = findFirst(loader.energyModel.pop_gridNodes, gn -> gn.p_gridNodeID.equals(H2Electrolyser.p_parentNodeElectricID));
                    electrolyserManagement = new J_ElectrolyserManagementPowerSurplus(H2Electrolyser, targetGN, loader.energyModel.p_timeParameters);
                    break;
                default:
                    electrolyserManagement = new J_ElectrolyserManagementPowerSurplus(H2Electrolyser, loader.energyModel.p_timeParameters);
            }
            H2Electrolyser.f_setExternalAssetManagement(electrolyserManagement);

            if (dataElectrolyser.detailedElectrolyserModel()) {
                new J_EAConversionElectrolyser(H2Electrolyser, dataElectrolyser.capacity_electric_kw(), dataElectrolyser.conversion_efficiency(),
                        loader.energyModel.p_timeParameters, OL_ElectrolyserState.STANDBY, dataElectrolyser.idle_consumption_power_ratio(),
                        dataElectrolyser.min_production_ratio(), dataElectrolyser.load_change_time_h(), dataElectrolyser.start_up_time_shutdown_h(),
                        dataElectrolyser.start_up_time_standby_h(), dataElectrolyser.start_up_time_idle_h());
            } else {
                new J_EAConversionElectrolyser(H2Electrolyser, dataElectrolyser.capacity_electric_kw(), dataElectrolyser.conversion_efficiency(), loader.energyModel.p_timeParameters);
            }

            ConnectionOwner owner;
            if (!existing_actors.contains(H2Electrolyser.p_ownerID)) {
                owner = loader.energyModel.add_pop_connectionOwners();
                owner.energyModel = loader.energyModel;
                owner.onCreate();
                owner.p_actorID = H2Electrolyser.p_ownerID;
                owner.b_dataSharingAgreed = true;
                existing_actors.add(H2Electrolyser.p_ownerID);
            } else {
                owner = findFirst(loader.energyModel.f_getConnectionOwners(), p -> p.p_actorID.equals(dataElectrolyser.owner_id()));
            }
            H2Electrolyser.p_owner = owner;
            // GIS object (polygon/styling) stripped.
        }
    }
}
