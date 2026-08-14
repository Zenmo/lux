package energy.lux.loader.gridconnectionbuilders;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.*;
import energy.lux.engine.actors.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.*;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.HeadlessLoader;
import energy.lux.loader.SubScope;
import energy.lux.loader.datarecords.*;
import java.util.*;

/**
 * The grid-battery GridConnection branch of the loader, extracted from {@link HeadlessLoader}: one
 * {@link GCGridBattery} per BATTERIES row (deduped by gc_id) with its operation-mode management and storage
 * asset.
 *
 * <p>The storage-asset creator and the subscope filter stay on the loader and are reached through the
 * {@link #loader} back-reference, so the ported body keeps its original semantics and its AnyLogic line
 * references.
 *
 * <p><i>PORT-DOC (bucket B) — written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class BatteryBuilder {

    private final HeadlessLoader loader;

    public BatteryBuilder(HeadlessLoader loader) {
        this.loader = loader;
    }

    /** f_createBatteries (Functions.java:347). GB1 is initially_active=false (paused at init); dedupe by gc_id.
     *  GIS stripped. */
    public void f_createBatteries() {
        List<String> existing_actors = new ArrayList<>();
        List<String> existing_gridbatteries = new ArrayList<>();
        for (BatteryData dataBattery : SubScope.f_getBatteriesInSubScope(loader.db.c_battery_data)) {
            GCGridBattery gridbattery;
            if (!existing_gridbatteries.contains(dataBattery.gc_id())) {
                gridbattery = loader.energyModel.add_GridBatteries();
                gridbattery.energyModel = loader.energyModel;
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
                        batteryAlgorithm = new J_BatteryManagementPrice(gridbattery, loader.energyModel.p_timeParameters);
                        break;
                    case PEAK_SHAVING_PARENT_NODE:
                        batteryAlgorithm = new J_BatteryManagementPeakShaving(gridbattery, loader.energyModel.p_timeParameters);
                        GridNode gn = findFirst(loader.energyModel.pop_gridNodes, x -> x.p_gridNodeID.equals(dataBattery.gridnode_id()));
                        if (gn == null) {
                            throw new RuntimeException("Could not find GridNode with ID: " + gridbattery.p_parentNodeElectricID + " for GCGridBattery");
                        }
                        ((J_BatteryManagementPeakShaving) batteryAlgorithm).setTarget(gn);
                        break;
                    case SELF_CONSUMPTION_PARENT_NODE:
                        batteryAlgorithm = new J_BatteryManagementSelfConsumptionGridNode(gridbattery, loader.energyModel.p_timeParameters);
                        break;
                    case PEAK_SHAVING_COOP:
                        batteryAlgorithm = new J_BatteryManagementPeakShaving(gridbattery, loader.energyModel.p_timeParameters);
                        ((J_BatteryManagementPeakShaving) batteryAlgorithm).setTargetType(OL_ResultScope.ENERGYCOOP);
                        break;
                    default:
                        throw new RuntimeException("Battery Operation Mode: " + dataBattery.operation_mode() + " is not supported for GCGridBattery.");
                }
                gridbattery.f_setBatteryManagement(batteryAlgorithm);
                gridbattery.v_isActive = dataBattery.initially_active();
                loader.energyAssetCreator.f_addStorage(gridbattery, dataBattery.capacity_electric_kw(), dataBattery.storage_capacity_kwh(), OL_EnergyAssetType.STORAGE_ELECTRIC);

                ConnectionOwner owner;
                if (!existing_actors.contains(gridbattery.p_ownerID)) {
                    owner = loader.energyModel.add_pop_connectionOwners();
                    owner.energyModel = loader.energyModel;
                    owner.onCreate();
                    owner.p_actorID = gridbattery.p_ownerID;
                    owner.b_dataSharingAgreed = true;
                    existing_actors.add(gridbattery.p_ownerID);
                } else {
                    owner = findFirst(loader.energyModel.f_getConnectionOwners(), p -> p.p_actorID.equals(dataBattery.owner_id()));
                }
                gridbattery.p_owner = owner;
                existing_gridbatteries.add(gridbattery.p_gridConnectionID);
            } else {
                gridbattery = findFirst(loader.energyModel.GridBatteries, p -> p.p_gridConnectionID.equals(dataBattery.gc_id()));
            }
            // GIS object (polygon/styling) stripped.
        }
    }
}
