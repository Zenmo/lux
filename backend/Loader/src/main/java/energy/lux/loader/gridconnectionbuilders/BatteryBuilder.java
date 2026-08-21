package energy.lux.loader.gridconnectionbuilders;
import java.util.ArrayList;
import java.util.List;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.J_Address;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPeakShaving;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPrice;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumptionGridNode;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_ResultScope;
import energy.lux.loader.EnergyAssetCreator;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.datarecords.BatteryData;

/**
 * The grid-battery GridConnection branch of the loader: one {@link GCGridBattery} per BATTERIES row
 * (deduped by gc_id) with its operation-mode management and storage asset.
 *
 * <p><i>PORT-DOC (bucket B) — written for the lux2 port, not AnyLogic-era text.</i>
 */
public class BatteryBuilder {

    public BatteryBuilder() {
    }

    /** f_createBatteries (Functions.java:347). GB1 is initially_active=false (paused at init); dedupe by gc_id.
     *  GIS stripped. */
    public void f_createBatteries(List<BatteryData> c_battery_data, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, GISBuilder gisBuilder) {
        List<String> existing_actors = new ArrayList<>();
        List<String> existing_gridbatteries = new ArrayList<>();
        for (BatteryData dataBattery : c_battery_data) {
            GCGridBattery gridbattery;
            if (!existing_gridbatteries.contains(dataBattery.gc_id())) {
                gridbattery = energyModel.add_GridBatteries();
                gridbattery.energyModel = energyModel;
                gridbattery.onCreate();
                gridbattery.p_gridConnectionID = dataBattery.gc_id();
                gridbattery.p_ownerID = dataBattery.owner_id();
                gridbattery.p_address = new J_Address(dataBattery.streetname(), dataBattery.house_number(),
                        dataBattery.house_letter(), dataBattery.house_addition(), dataBattery.postalcode(), dataBattery.city());
                gridbattery.p_isSliderGC = dataBattery.isSliderGC();
                double physicalCapacity_kW = dataBattery.connection_capacity_kw();
                double contractedFeedinCapacity_kW = dataBattery.contracted_feed_in_capacity_kw() != null ? dataBattery.contracted_feed_in_capacity_kw() : physicalCapacity_kW;
                double contractedDeliveryCapacity_kW = dataBattery.contracted_delivery_capacity_kw() != null ? dataBattery.contracted_delivery_capacity_kw() : 0;
                gridbattery.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);
                boolean physicalCapacityKnown = physicalCapacity_kW > 0;
                boolean contractedFeedinCapacityKnown = dataBattery.contracted_feed_in_capacity_kw() != null;
                boolean contractedDeliveryCapacityKnown = dataBattery.contracted_delivery_capacity_kw() != null;
                gridbattery.v_liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);
                gridbattery.p_parentNodeElectricID = dataBattery.gridnode_id();

                I_BatteryManagement batteryAlgorithm;
                switch (dataBattery.operation_mode()) {
                    case PRICE:
                        batteryAlgorithm = new J_BatteryManagementPrice(gridbattery, energyModel.p_timeParameters);
                        break;
                    case PEAK_SHAVING_PARENT_NODE:
                        batteryAlgorithm = new J_BatteryManagementPeakShaving(gridbattery, energyModel.p_timeParameters);
                        GridNode gn = findFirst(energyModel.pop_gridNodes, x -> x.p_gridNodeID.equals(dataBattery.gridnode_id()));
                        if (gn == null) {
                            throw new RuntimeException("Could not find GridNode with ID: " + gridbattery.p_parentNodeElectricID + " for GCGridBattery");
                        }
                        ((J_BatteryManagementPeakShaving) batteryAlgorithm).setTarget(gn);
                        break;
                    case SELF_CONSUMPTION_PARENT_NODE:
                        batteryAlgorithm = new J_BatteryManagementSelfConsumptionGridNode(gridbattery, energyModel.p_timeParameters);
                        break;
                    case PEAK_SHAVING_COOP:
                        batteryAlgorithm = new J_BatteryManagementPeakShaving(gridbattery, energyModel.p_timeParameters);
                        ((J_BatteryManagementPeakShaving) batteryAlgorithm).setTargetType(OL_ResultScope.ENERGYCOOP);
                        break;
                    default:
                        throw new RuntimeException("Battery Operation Mode: " + dataBattery.operation_mode() + " is not supported for GCGridBattery.");
                }
                gridbattery.f_setBatteryManagement(batteryAlgorithm);
                gridbattery.v_isActive = dataBattery.initially_active();
                energyAssetCreator.f_addStorage(gridbattery, dataBattery.capacity_electric_kw(), dataBattery.storage_capacity_kwh(), OL_EnergyAssetType.STORAGE_ELECTRIC, energyModel);

                ConnectionOwner owner;
                if (!existing_actors.contains(gridbattery.p_ownerID)) {
                    owner = energyModel.add_pop_connectionOwners();
                    owner.energyModel = energyModel;
                    owner.onCreate();
                    owner.p_actorID = gridbattery.p_ownerID;
                    owner.b_dataSharingAgreed = true;
                    existing_actors.add(gridbattery.p_ownerID);
                } else {
                    owner = findFirst(energyModel.f_getConnectionOwners(), p -> p.p_actorID.equals(dataBattery.owner_id()));
                }
                gridbattery.p_owner = owner;
                existing_gridbatteries.add(gridbattery.p_gridConnectionID);
            } else {
                gridbattery = findFirst(energyModel.GridBatteries, p -> p.p_gridConnectionID.equals(dataBattery.gc_id()));
            }
            
            if (dataBattery.polygon() != null) {
                //Create gis object for the battery
                GIS_Object gisObject =  gisBuilder.f_createGISObject( dataBattery.gc_name(), dataBattery.latitude(), dataBattery.longitude(), dataBattery.polygon(), OL_GISObjectType.BATTERY, energyModel);

                //Add to collections
                gridbattery.c_connectedGISObjects.add(gisObject);
                gisObject.c_containedGridConnections.add(gridbattery);
                    
                //Style GIS object (to be removed)
                gisObject.p_defaultFillColor = null;
                gisObject.p_defaultLineColor = null;
                gisObject.p_defaultLineWidth = 1.0;
            }
        }
    }
}
