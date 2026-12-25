package energy.lux.loader.gridconnectionbuilders;
import java.util.ArrayList;
import java.util.List;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.Address;
import energy.lux.engine.gis.GISObject;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.BatteryManagementPeakShaving;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.BatteryManagementPrice;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.BatteryManagementSelfConsumptionGridNode;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_ResultScope;
import energy.lux.engine.utils.NullUtil;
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
                gridbattery = energyModel.addGridBattery();
                gridbattery.energyModel = energyModel;
                gridbattery.onCreate();
                gridbattery.gridConnectionID = dataBattery.gc_id();
                gridbattery.ownerID = dataBattery.owner_id();
                gridbattery.address = new Address(dataBattery.streetname(), dataBattery.house_number(),
                        dataBattery.house_letter(), dataBattery.house_addition(), dataBattery.postalcode(), dataBattery.city());
                double physicalCapacity_kW = dataBattery.connection_capacity_kw();
                double contractedFeedinCapacity_kW = dataBattery.contracted_feed_in_capacity_kw() != null ? dataBattery.contracted_feed_in_capacity_kw() : physicalCapacity_kW;
                double contractedDeliveryCapacity_kW = NullUtil.zeroIfNull(dataBattery.contracted_delivery_capacity_kw());
                gridbattery.liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);
                boolean physicalCapacityKnown = physicalCapacity_kW > 0;
                boolean contractedFeedinCapacityKnown = dataBattery.contracted_feed_in_capacity_kw() != null;
                boolean contractedDeliveryCapacityKnown = dataBattery.contracted_delivery_capacity_kw() != null;
                gridbattery.liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);
                gridbattery.parentNodeElectricID = dataBattery.gridnode_id();

                I_BatteryManagement batteryAlgorithm;
                switch (dataBattery.operation_mode()) {
                    case PRICE:
                        batteryAlgorithm = new BatteryManagementPrice(gridbattery, energyModel.timeParameters);
                        break;
                    case PEAK_SHAVING_PARENT_NODE:
                        batteryAlgorithm = new BatteryManagementPeakShaving(gridbattery, energyModel.timeParameters);
                        GridNode gn = findFirst(energyModel.gridNodes, x -> x.gridNodeID.equals(dataBattery.gridnode_id()));
                        if (gn == null) {
                            throw new RuntimeException("Could not find GridNode with ID: " + gridbattery.parentNodeElectricID + " for GCGridBattery");
                        }
                        ((BatteryManagementPeakShaving) batteryAlgorithm).setTarget(gn);
                        break;
                    case SELF_CONSUMPTION_PARENT_NODE:
                        batteryAlgorithm = new BatteryManagementSelfConsumptionGridNode(gridbattery, energyModel.timeParameters);
                        break;
                    case PEAK_SHAVING_COOP:
                        batteryAlgorithm = new BatteryManagementPeakShaving(gridbattery, energyModel.timeParameters);
                        ((BatteryManagementPeakShaving) batteryAlgorithm).setTargetType(OL_ResultScope.ENERGYCOOP);
                        break;
                    default:
                        throw new RuntimeException("Battery Operation Mode: " + dataBattery.operation_mode() + " is not supported for GCGridBattery.");
                }
                gridbattery.setBatteryManagement(batteryAlgorithm);
                gridbattery.isActive = dataBattery.initially_active();
                energyAssetCreator.f_addStorage(gridbattery, dataBattery.capacity_electric_kw(), dataBattery.storage_capacity_kwh(), OL_EnergyAssetType.STORAGE_ELECTRIC, energyModel);

                ConnectionOwner owner;
                if (!existing_actors.contains(gridbattery.ownerID)) {
                    owner = energyModel.addConnectionOwner();
                    owner.energyModel = energyModel;
                    owner.onCreate();
                    owner.actorID = gridbattery.ownerID;
                    owner.dataSharingAgreed = true;
                    existing_actors.add(gridbattery.ownerID);
                } else {
                    owner = findFirst(energyModel.getConnectionOwners(), p -> p.actorID.equals(dataBattery.owner_id()));
                }
                gridbattery.owner = owner;
                existing_gridbatteries.add(gridbattery.gridConnectionID);
            } else {
                gridbattery = findFirst(energyModel.gridBatteries, p -> p.gridConnectionID.equals(dataBattery.gc_id()));
            }
            
            if (dataBattery.polygon() != null) {
                //Create gis object for the battery
                GISObject gisObject =  gisBuilder.f_createGISObject( dataBattery.gc_name(), dataBattery.latitude(), dataBattery.longitude(), dataBattery.polygon(), OL_GISObjectType.BATTERY, energyModel);

                //Add to collections
                gridbattery.connectedGISObjects.add(gisObject);
                gisObject.containedGridConnections.add(gridbattery);
            }
        }
    }
}
