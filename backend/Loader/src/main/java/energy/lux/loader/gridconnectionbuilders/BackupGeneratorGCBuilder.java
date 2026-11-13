package energy.lux.loader.gridconnectionbuilders;

import java.util.ArrayList;
import java.util.List;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.J_Address;
import energy.lux.engine.energyassets.J_EAConversion;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyConversion;
import energy.lux.engine.managementclasses.assetmanagements.backupgeneratormanagements.J_BackupGeneratorManagementGridNodeCongestion;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.datarecords.BackupGeneratorData;

public class BackupGeneratorGCBuilder {

    public BackupGeneratorGCBuilder() {
    }

    public void f_createBackupGenerators(List<BackupGeneratorData> c_backupGenerators, GISBuilder gisBuilder, EnergyModel energyModel) {
        GCEnergyConversion backupGeneratorGC;

        List<String> existing_actors = new ArrayList<>();
        List<String> existing_backupGenerators = new ArrayList<>();

        for (BackupGeneratorData dataBackupGenerator : c_backupGenerators) {
            if (!existing_backupGenerators.contains(dataBackupGenerator.gc_id())) {
                backupGeneratorGC = energyModel.add_EnergyConversionSites();
                backupGeneratorGC.energyModel = energyModel;
                backupGeneratorGC.onCreate();

                backupGeneratorGC.p_gridConnectionID = dataBackupGenerator.gc_id();

                backupGeneratorGC.p_address = new J_Address(dataBackupGenerator.streetname(), dataBackupGenerator.house_number(), dataBackupGenerator.house_letter(), dataBackupGenerator.house_addition(), dataBackupGenerator.postalcode(), dataBackupGenerator.city());

                backupGeneratorGC.p_isSliderGC = dataBackupGenerator.isSliderGC();

                double physicalCapacity_kW = dataBackupGenerator.connection_capacity_kw();
                double contractedFeedinCapacity_kW = dataBackupGenerator.contracted_feedin_capacity_kw() != null ? dataBackupGenerator.contracted_feedin_capacity_kw() : physicalCapacity_kW;
                double contractedDeliveryCapacity_kW = dataBackupGenerator.contracted_delivery_capacity_kw() != null ? dataBackupGenerator.contracted_delivery_capacity_kw() : 0;
                backupGeneratorGC.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);

                boolean physicalCapacityKnown = physicalCapacity_kW > 0;
                boolean contractedFeedinCapacityKnown = dataBackupGenerator.contracted_feedin_capacity_kw() != null;
                boolean contractedDeliveryCapacityKnown = dataBackupGenerator.contracted_delivery_capacity_kw() != null;
                backupGeneratorGC.v_liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);

                backupGeneratorGC.p_ownerID = dataBackupGenerator.owner_id();
                backupGeneratorGC.p_parentNodeElectricID = dataBackupGenerator.gridnode_id();

                backupGeneratorGC.v_isActive = dataBackupGenerator.initially_active();

                f_addBackupGeneratorAsset(backupGeneratorGC, dataBackupGenerator, energyModel);
                f_setBackupGeneratorManagement(backupGeneratorGC, energyModel);

                ConnectionOwner owner;
                if (!existing_actors.contains(backupGeneratorGC.p_ownerID)) {
                    owner = energyModel.add_pop_connectionOwners();
                    owner.energyModel = energyModel;
                    owner.onCreate();

                    owner.p_actorID = dataBackupGenerator.owner_id();
                    owner.b_dataSharingAgreed = true;
                    existing_actors.add(owner.p_actorID);
                }
                else {
                    owner = findFirst(energyModel.f_getConnectionOwners(), p -> p.p_actorID.equals(dataBackupGenerator.owner_id()));
                }

                backupGeneratorGC.p_owner = owner;

                existing_backupGenerators.add(backupGeneratorGC.p_gridConnectionID);
            }
            else {
                backupGeneratorGC = findFirst(energyModel.EnergyConversionSites, p -> p.p_gridConnectionID.equals(dataBackupGenerator.gc_id()));
            }

            if (dataBackupGenerator.polygon() != null) {
                GIS_Object area = gisBuilder.f_createGISObject(dataBackupGenerator.gc_name(), dataBackupGenerator.latitude(), dataBackupGenerator.longitude(), dataBackupGenerator.polygon(), f_getGISObjectType(dataBackupGenerator.energycarrier()), energyModel);

                area.c_containedGridConnections.add(backupGeneratorGC);
                backupGeneratorGC.c_connectedGISObjects.add(area);
            }
        }
    }

    protected J_EAConversion f_addBackupGeneratorAsset(GCEnergyConversion backupGeneratorGC, BackupGeneratorData dataBackupGenerator, EnergyModel energyModel) {
        OL_EnergyCarriers energyCarrier = dataBackupGenerator.energycarrier();
        if (energyCarrier == null) {
            throw new RuntimeException("Backup generator " + dataBackupGenerator.gc_id() + " has no energycarrier.");
        }
        switch (energyCarrier) {
            case PETROLEUM_FUEL:
                return new J_EAConversion(backupGeneratorGC, OL_EnergyAssetType.DIESEL_GENERATOR, dataBackupGenerator.capacity_electric_kw(), dataBackupGenerator.efficiency(), OL_EnergyCarriers.ELECTRICITY, energyCarrier, null, OL_AssetFlowCategories.dieselGeneratorProductionElectric_kW, energyModel.p_timeParameters);
            case METHANE:
                return new J_EAConversion(backupGeneratorGC, OL_EnergyAssetType.METHANE_GENERATOR, dataBackupGenerator.capacity_electric_kw(), dataBackupGenerator.efficiency(), OL_EnergyCarriers.ELECTRICITY, energyCarrier, null, OL_AssetFlowCategories.methaneGeneratorProductionElectric_kW, energyModel.p_timeParameters);
            case HYDROGEN:
                return new J_EAConversion(backupGeneratorGC, OL_EnergyAssetType.FUEL_CELL, dataBackupGenerator.capacity_electric_kw(), dataBackupGenerator.efficiency(), OL_EnergyCarriers.ELECTRICITY, energyCarrier, null, OL_AssetFlowCategories.hydrogenFuelCellProductionElectric_kW, energyModel.p_timeParameters);
            default:
                throw new RuntimeException("Backup generator " + dataBackupGenerator.gc_id() + " has energycarrier " + energyCarrier + ", only PETROLEUM_FUEL, METHANE and HYDROGEN are supported.");
        }
    }

    protected void f_setBackupGeneratorManagement(GCEnergyConversion backupGeneratorGC, EnergyModel energyModel) {
        GridNode targetGridNode = findFirst(energyModel.pop_gridNodes, gn -> gn.p_gridNodeID.equals(backupGeneratorGC.p_parentNodeElectricID));
        if (targetGridNode == null) {
            throw new RuntimeException("Backup generator " + backupGeneratorGC.p_gridConnectionID + " has no existing grid node (gridnode_id = " + backupGeneratorGC.p_parentNodeElectricID + ") to steer on.");
        }
        backupGeneratorGC.f_setExternalAssetManagement(new J_BackupGeneratorManagementGridNodeCongestion(backupGeneratorGC, targetGridNode, energyModel.p_timeParameters));
    }

    protected OL_GISObjectType f_getGISObjectType(OL_EnergyCarriers energyCarrier) {
        switch (energyCarrier) {
            case PETROLEUM_FUEL:
                return OL_GISObjectType.DIESEL_GEN;
            case METHANE:
                return OL_GISObjectType.METHANE_GEN;
            case HYDROGEN:
                return OL_GISObjectType.FUEL_CELL;
            default:
                throw new RuntimeException("No GIS object type for backup generator energycarrier " + energyCarrier + ".");
        }
    }
}
