package energy.lux.loader.gridconnectionbuilders;

import java.util.ArrayList;
import java.util.List;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.Address;
import energy.lux.engine.energyassets.EAConversion;
import energy.lux.engine.gis.GISObject;
import energy.lux.engine.gridconnections.GCEnergyConversion;
import energy.lux.engine.managementclasses.assetmanagements.backupgeneratormanagements.BackupGeneratorManagementGridNodeCongestion;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.utils.NullUtil;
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
                backupGeneratorGC = energyModel.addEnergyConversionSite();
                backupGeneratorGC.energyModel = energyModel;
                backupGeneratorGC.onCreate();

                backupGeneratorGC.gridConnectionID = dataBackupGenerator.gc_id();

                backupGeneratorGC.address = new Address(dataBackupGenerator.streetname(), dataBackupGenerator.house_number(), dataBackupGenerator.house_letter(), dataBackupGenerator.house_addition(), dataBackupGenerator.postalcode(), dataBackupGenerator.city());

                double physicalCapacity_kW = dataBackupGenerator.connection_capacity_kw();
                double contractedFeedinCapacity_kW = dataBackupGenerator.contracted_feedin_capacity_kw() != null ? dataBackupGenerator.contracted_feedin_capacity_kw() : physicalCapacity_kW;
                double contractedDeliveryCapacity_kW = NullUtil.zeroIfNull(dataBackupGenerator.contracted_delivery_capacity_kw());
                backupGeneratorGC.liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);

                boolean physicalCapacityKnown = physicalCapacity_kW > 0;
                boolean contractedFeedinCapacityKnown = dataBackupGenerator.contracted_feedin_capacity_kw() != null;
                boolean contractedDeliveryCapacityKnown = dataBackupGenerator.contracted_delivery_capacity_kw() != null;
                backupGeneratorGC.liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);

                backupGeneratorGC.ownerID = dataBackupGenerator.owner_id();
                backupGeneratorGC.parentNodeElectricID = dataBackupGenerator.gridnode_id();

                backupGeneratorGC.isActive = dataBackupGenerator.initially_active();

                f_addBackupGeneratorAsset(backupGeneratorGC, dataBackupGenerator, energyModel);
                f_setBackupGeneratorManagement(backupGeneratorGC, energyModel);

                ConnectionOwner owner;
                if (!existing_actors.contains(backupGeneratorGC.ownerID)) {
                    owner = energyModel.addConnectionOwner();
                    owner.energyModel = energyModel;
                    owner.onCreate();

                    owner.actorID = dataBackupGenerator.owner_id();
                    owner.dataSharingAgreed = true;
                    existing_actors.add(owner.actorID);
                }
                else {
                    owner = findFirst(energyModel.getConnectionOwners(), p -> p.actorID.equals(dataBackupGenerator.owner_id()));
                }

                backupGeneratorGC.owner = owner;

                existing_backupGenerators.add(backupGeneratorGC.gridConnectionID);
            }
            else {
                backupGeneratorGC = findFirst(energyModel.energyConversionSites, p -> p.gridConnectionID.equals(dataBackupGenerator.gc_id()));
            }

            if (dataBackupGenerator.polygon() != null) {
                GISObject area = gisBuilder.f_createGISObject(dataBackupGenerator.gc_name(), dataBackupGenerator.latitude(), dataBackupGenerator.longitude(), dataBackupGenerator.polygon(), f_getGISObjectType(dataBackupGenerator.energycarrier()), energyModel);

                area.containedGridConnections.add(backupGeneratorGC);
                backupGeneratorGC.connectedGISObjects.add(area);
            }
        }
    }

    protected EAConversion f_addBackupGeneratorAsset(GCEnergyConversion backupGeneratorGC, BackupGeneratorData dataBackupGenerator, EnergyModel energyModel) {
        OL_EnergyCarriers energyCarrier = dataBackupGenerator.energycarrier();
        if (energyCarrier == null) {
            throw new RuntimeException("Backup generator " + dataBackupGenerator.gc_id() + " has no energycarrier.");
        }
        switch (energyCarrier) {
            case PETROLEUM_FUEL:
                return new EAConversion(backupGeneratorGC, OL_EnergyAssetType.DIESEL_GENERATOR, dataBackupGenerator.capacity_electric_kw(), dataBackupGenerator.efficiency(), OL_EnergyCarriers.ELECTRICITY, energyCarrier, null, OL_AssetFlowCategories.dieselGeneratorProductionElectric_kW, energyModel.timeParameters);
            case METHANE:
                return new EAConversion(backupGeneratorGC, OL_EnergyAssetType.METHANE_GENERATOR, dataBackupGenerator.capacity_electric_kw(), dataBackupGenerator.efficiency(), OL_EnergyCarriers.ELECTRICITY, energyCarrier, null, OL_AssetFlowCategories.methaneGeneratorProductionElectric_kW, energyModel.timeParameters);
            case HYDROGEN:
                return new EAConversion(backupGeneratorGC, OL_EnergyAssetType.FUEL_CELL, dataBackupGenerator.capacity_electric_kw(), dataBackupGenerator.efficiency(), OL_EnergyCarriers.ELECTRICITY, energyCarrier, null, OL_AssetFlowCategories.hydrogenFuelCellProductionElectric_kW, energyModel.timeParameters);
            default:
                throw new RuntimeException("Backup generator " + dataBackupGenerator.gc_id() + " has energycarrier " + energyCarrier + ", only PETROLEUM_FUEL, METHANE and HYDROGEN are supported.");
        }
    }

    protected void f_setBackupGeneratorManagement(GCEnergyConversion backupGeneratorGC, EnergyModel energyModel) {
        GridNode targetGridNode = findFirst(energyModel.gridNodes, gn -> gn.gridNodeID.equals(backupGeneratorGC.parentNodeElectricID));
        if (targetGridNode == null) {
            throw new RuntimeException("Backup generator " + backupGeneratorGC.gridConnectionID + " has no existing grid node (gridnode_id = " + backupGeneratorGC.parentNodeElectricID + ") to steer on.");
        }
        backupGeneratorGC.setExternalAssetManagement(new BackupGeneratorManagementGridNodeCongestion(backupGeneratorGC, targetGridNode, energyModel.timeParameters));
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
