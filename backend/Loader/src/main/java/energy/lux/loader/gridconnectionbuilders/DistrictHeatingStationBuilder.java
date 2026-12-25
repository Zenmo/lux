package energy.lux.loader.gridconnectionbuilders;

import java.util.ArrayList;
import java.util.List;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.AverageGCData;
import energy.lux.engine.energyassets.EAConversionGasBurner;
import energy.lux.engine.energyassets.EAConversionHeatPump;
import energy.lux.engine.energyassets.EAConversionHydrogenBurner;
import energy.lux.engine.energyassets.EAConversionIronPowderBurner;
import energy.lux.engine.energyassets.EAStorageHeat;
import energy.lux.engine.energyassets.EAStorageHeatATES;
import energy.lux.engine.gis.GISObject;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementDistrictHeating;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementDistrictHeatingHybridHeatPump;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementDistrictHeatingATES;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.utils.NullUtil;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.datarecords.DistrictHeatingStationData;

public class DistrictHeatingStationBuilder {

    public DistrictHeatingStationBuilder() {
    }

    public void f_createDistrictHeatingStations(List<DistrictHeatingStationData> c_districtHeatingStations, GISBuilder gisBuilder, AverageGCData avgcData, EnergyModel energyModel) {
        GCDistrictHeating districtHeatingGC;

        List<String> existing_actors = new ArrayList<>();
        List<String> existing_stations = new ArrayList<>();

        for (DistrictHeatingStationData dataStation : c_districtHeatingStations) {
            if (!existing_stations.contains(dataStation.gc_id())) {
                districtHeatingGC = energyModel.addDistrictHeatingSystem();
                districtHeatingGC.energyModel = energyModel;
                districtHeatingGC.onCreate();

                districtHeatingGC.gridConnectionID = dataStation.gc_id();

                double physicalCapacity_kW = dataStation.connection_capacity_electricity_kw() != null
                        ? dataStation.connection_capacity_electricity_kw()
                        : NullUtil.zeroIfNull(dataStation.capacity_electricity_kw());
                double contractedDeliveryCapacity_kW = dataStation.contracted_delivery_capacity_electricity_kw() != null
                        ? dataStation.contracted_delivery_capacity_electricity_kw()
                        : physicalCapacity_kW;
                double contractedFeedinCapacity_kW = dataStation.contracted_feed_in_capacity_electricity_kw() != null
                        ? dataStation.contracted_feed_in_capacity_electricity_kw()
                        : physicalCapacity_kW;
                districtHeatingGC.liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);

                boolean physicalCapacityKnown = dataStation.connection_capacity_electricity_kw() != null && dataStation.connection_capacity_electricity_kw() > 0;
                boolean contractedDeliveryCapacityKnown = dataStation.contracted_delivery_capacity_electricity_kw() != null;
                boolean contractedFeedinCapacityKnown = dataStation.contracted_feed_in_capacity_electricity_kw() != null;
                districtHeatingGC.liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);

                districtHeatingGC.ownerID = dataStation.owner_id();
                districtHeatingGC.parentNodeElectricID = dataStation.gridnode_id();
                districtHeatingGC.scenarioMetaData.heatNodeID = dataStation.heatnode_id();
                districtHeatingGC.parentNodeHeatID = dataStation.heatnode_id();

                districtHeatingGC.latitude = dataStation.latitude();
                districtHeatingGC.longitude = dataStation.longitude();
                districtHeatingGC.setLatLon(districtHeatingGC.latitude, districtHeatingGC.longitude);

                districtHeatingGC.isActive = dataStation.initially_active();

                f_addDistrictHeatingAssetAndManagement(districtHeatingGC, dataStation, avgcData, energyModel);

                ConnectionOwner owner;
                if (!existing_actors.contains(districtHeatingGC.ownerID)) {
                    owner = energyModel.addConnectionOwner();
                    owner.energyModel = energyModel;
                    owner.onCreate();

                    owner.actorID = dataStation.owner_id();
                    owner.dataSharingAgreed = true;
                    existing_actors.add(owner.actorID);
                }
                else {
                    owner = findFirst(energyModel.getConnectionOwners(), p -> p.actorID.equals(dataStation.owner_id()));
                }

                districtHeatingGC.owner = owner;

                existing_stations.add(districtHeatingGC.gridConnectionID);
            }
            else {
                districtHeatingGC = findFirst(energyModel.districtHeatingSystems, p -> p.gridConnectionID.equals(dataStation.gc_id()));
            }

            if (dataStation.polygon() != null) {
                GISObject area = gisBuilder.f_createGISObject(dataStation.gc_name(), dataStation.latitude(), dataStation.longitude(), dataStation.polygon(), OL_GISObjectType.DISTRICTHEATING, energyModel);

                area.containedGridConnections.add(districtHeatingGC);
                districtHeatingGC.connectedGISObjects.add(area);
            }
        }
    }

    protected void f_addDistrictHeatingAssetAndManagement(GCDistrictHeating districtHeatingGC, DistrictHeatingStationData dataStation, AverageGCData avgcData, EnergyModel energyModel) {
        OL_GridConnectionHeatingType heatingType = dataStation.heating_type();
        if (heatingType == null) {
            throw new RuntimeException("District heating station " + dataStation.gc_id() + " has no heating_type.");
        }
        districtHeatingGC.scenarioMetaData.initialHeatingType = heatingType;
        f_validateDistrictHeatingStorageConfig(dataStation);
        switch (heatingType) {
            case GAS_BURNER:
                f_rejectUnsupportedHeatStorage(dataStation, heatingType);
                double gasBurnerCapacity_kW = NullUtil.zeroIfNull(dataStation.capacity_heat_kw());
                new EAConversionGasBurner(districtHeatingGC, gasBurnerCapacity_kW, avgcData.averageEfficiencyGasBurner_fr(), energyModel.timeParameters, avgcData.averageOutputTemperatureGasBurner_degC());
                districtHeatingGC.setHeatingManagement(new HeatingManagementDistrictHeating(districtHeatingGC, energyModel.timeParameters, heatingType));
                break;
            case ELECTRIC_HEATPUMP:
                f_rejectUnsupportedHeatStorage(dataStation, heatingType);
                double heatPumpElectricCapacity_kW = dataStation.capacity_electricity_kw() != null && dataStation.capacity_electricity_kw() > 0
                        ? dataStation.capacity_electricity_kw()
                        : NullUtil.zeroIfNull(dataStation.capacity_heat_kw());
                double baseTemperature_degC = energyModel.ambientTemperatureProfilePointer_degC.getCurrentValue();
                new EAConversionHeatPump(districtHeatingGC, heatPumpElectricCapacity_kW, avgcData.averageEfficiencyHeatpump_fr(), energyModel.timeParameters, avgcData.averageOutputTemperatureElectricHeatpump_degC(), baseTemperature_degC, 0, 1, OL_AmbientTempType.AMBIENT_AIR);
                districtHeatingGC.setHeatingManagement(new HeatingManagementDistrictHeating(districtHeatingGC, energyModel.timeParameters, heatingType));
                break;
            case HYBRID_HEATPUMP:
                f_rejectUnsupportedHeatStorage(dataStation, heatingType);
                double hybridHeatPumpElectricCapacity_kW = NullUtil.zeroIfNull(dataStation.capacity_electricity_kw());
                double gasBurnerOutputCapacity_kW = NullUtil.zeroIfNull(dataStation.capacity_heat_kw());
                double hybridBaseTemperature_degC = energyModel.ambientTemperatureProfilePointer_degC.getCurrentValue();
                new EAConversionHeatPump(districtHeatingGC, hybridHeatPumpElectricCapacity_kW, avgcData.averageEfficiencyHeatpump_fr(), energyModel.timeParameters, avgcData.averageOutputTemperatureHybridHeatpump_degC(), hybridBaseTemperature_degC, 0, 1, OL_AmbientTempType.AMBIENT_AIR);
                new EAConversionGasBurner(districtHeatingGC, gasBurnerOutputCapacity_kW, avgcData.averageEfficiencyGasBurner_fr(), energyModel.timeParameters, avgcData.averageOutputTemperatureGasBurner_degC());
                districtHeatingGC.setHeatingManagement(new HeatingManagementDistrictHeatingHybridHeatPump(districtHeatingGC, energyModel.timeParameters, heatingType));
                break;
            case HYDROGENBURNER:
                f_rejectUnsupportedHeatStorage(dataStation, heatingType);
                double hydrogenBurnerCapacity_kW = NullUtil.zeroIfNull(dataStation.capacity_heat_kw());
                new EAConversionHydrogenBurner(districtHeatingGC, hydrogenBurnerCapacity_kW, avgcData.averageEfficiencyHydrogenBurner_fr(), energyModel.timeParameters, avgcData.averageOutputTemperatureHydrogenBurner_degC());
                districtHeatingGC.setHeatingManagement(new HeatingManagementDistrictHeating(districtHeatingGC, energyModel.timeParameters, heatingType));
                break;
            case IRON_POWDER_BURNER:
                f_rejectUnsupportedHeatStorage(dataStation, heatingType);
                double ironPowderBurnerCapacity_kW = NullUtil.zeroIfNull(dataStation.capacity_heat_kw());
                new EAConversionIronPowderBurner(districtHeatingGC, ironPowderBurnerCapacity_kW, avgcData.averageEfficiencyIronPowderBurner_fr(), energyModel.timeParameters, avgcData.averageOutputTemperatureIronPowderBurner_degC());
                districtHeatingGC.setHeatingManagement(new HeatingManagementDistrictHeating(districtHeatingGC, energyModel.timeParameters, heatingType));
                break;
            case ATES:
                f_addATESAssetAndManagement(districtHeatingGC, dataStation, avgcData, energyModel);
                break;
            case CUSTOM:
                f_addCustomHeatingAssetsAndManagement(districtHeatingGC, dataStation, avgcData, energyModel);
                break;
            default:
                throw new RuntimeException("District heating station " + dataStation.gc_id() + " has unsupported heating_type " + heatingType + ".");
        }
    }

    /**
     * A heat plant fed by an ATES (WKO in Dutch): an EAStorageHeatATES of storage_power_kw and
     * storage_capacity_kwh, full at the start, run by HeatingManagementDistrictHeatingATES.
     */
    private void f_addATESAssetAndManagement(GCDistrictHeating districtHeatingGC, DistrictHeatingStationData dataStation, AverageGCData avgcData, EnergyModel energyModel) {
        if (!f_hasHeatStorage(dataStation)) {
            throw new RuntimeException(
                    "District heating station " + dataStation.gc_id()
                    + " has heating_type ATES, which needs storage_power_kw and storage_capacity_kwh (> 0)."
            );
        }
        // An ATES station starts full: until it is charged in summer it is the network's source of heat.
        double initialStateOfCharge_fr = 1.0;
        new EAStorageHeatATES(
                districtHeatingGC,
                dataStation.storage_power_kw(),
                dataStation.storage_capacity_kwh(),
                avgcData.defaultATESTemperature_degC(),
                initialStateOfCharge_fr,
                energyModel.timeParameters
        );
        districtHeatingGC.setHeatingManagement(new HeatingManagementDistrictHeatingATES(districtHeatingGC, energyModel.timeParameters, OL_GridConnectionHeatingType.ATES));
    }

    /**
     * Override in project subclasses to configure assets and heating management for CUSTOM district heating stations.
     */
    protected void f_addCustomHeatingAssetsAndManagement(GCDistrictHeating districtHeatingGC, DistrictHeatingStationData dataStation, AverageGCData avgcData, EnergyModel energyModel) {
        throw new RuntimeException(
                "District heating station " + dataStation.gc_id()
                        + " has heating_type CUSTOM, which requires overriding f_addCustomHeatingAssetsAndManagement."
        );
    }

    protected void f_validateDistrictHeatingStorageConfig(DistrictHeatingStationData dataStation) {
        Double power_kW = dataStation.storage_power_kw();
        Double capacity_kWh = dataStation.storage_capacity_kwh();
        if ((power_kW != null && (!Double.isFinite(power_kW) || power_kW < 0))
                || (capacity_kWh != null && (!Double.isFinite(capacity_kWh) || capacity_kWh < 0))) {
            throw new RuntimeException(
                    "District heating station " + dataStation.gc_id()
                    + " has invalid storage_power_kw (" + power_kW + ") or storage_capacity_kwh (" + capacity_kWh + ")."
            );
        }
        boolean hasPower = power_kW != null && power_kW > 0;
        boolean hasCapacity = capacity_kWh != null && capacity_kWh > 0;
        if (hasPower != hasCapacity) {
            throw new RuntimeException(
                    "District heating station " + dataStation.gc_id()
                    + " must specify both storage_power_kw and storage_capacity_kwh (> 0) or leave both empty/zero."
            );
        }
    }

    private boolean f_hasHeatStorage(DistrictHeatingStationData dataStation) {
        return dataStation.storage_power_kw() != null && dataStation.storage_power_kw() > 0;
    }

    /**
     * Standard district heating managements ({@link HeatingManagementDistrictHeating}) do not support
     * heat storage buffers yet. Projects that implement a custom buffer-aware management should override
     * the {@code CUSTOM} branch and opt in by calling {@link #f_addDistrictHeatingHeatStorage}.
     */
    private void f_rejectUnsupportedHeatStorage(DistrictHeatingStationData dataStation, OL_GridConnectionHeatingType heatingType) {
        if (f_hasHeatStorage(dataStation)) {
            throw new RuntimeException(
                    "District heating station " + dataStation.gc_id()
                    + " specifies heat storage, which is not supported for standard heating_type " + heatingType
                    + " yet. Use CUSTOM and call f_addDistrictHeatingHeatStorage(...) with a storage-aware management."
            );
        }
    }

    /**
     * Attaches an {@link EAStorageHeat} thermal buffer to {@code districtHeatingGC} when both
     * {@code storage_power_kw} and {@code storage_capacity_kwh} are positive, initialized at the
     * 50% temperature midpoint. Intended for {@code CUSTOM} builders that attach a storage-aware management.
     */
    protected EAStorageHeat f_addDistrictHeatingHeatStorage(
            GCDistrictHeating districtHeatingGC,
            DistrictHeatingStationData dataStation,
            AverageGCData avgcData,
            EnergyModel energyModel
    ) {
        f_validateDistrictHeatingStorageConfig(dataStation);
        if (!f_hasHeatStorage(dataStation)) {
            return null;
        }
        double minTemp_degC = avgcData.averageMinimumHeatBufferTemperature_degC();
        double maxTemp_degC = avgcData.averageMaximumHeatBufferTemperature_degC();
        double deltaT_degC = maxTemp_degC - minTemp_degC;
        if (deltaT_degC <= 0) {
            throw new RuntimeException(
                    "Invalid AVGC heat buffer temperature range for station " + dataStation.gc_id()
                    + ": min=" + minTemp_degC + ", max=" + maxTemp_degC
            );
        }
        double initialTemp_degC = 0.5 * (minTemp_degC + maxTemp_degC);
        double heatCapacity_JpK = dataStation.storage_capacity_kwh() * 3.6e6 / deltaT_degC;
        return new EAStorageHeat(
                districtHeatingGC,
                OL_EnergyAssetType.STORAGE_HEAT,
                dataStation.storage_power_kw(),
                0.0,
                energyModel.timeParameters,
                initialTemp_degC,
                minTemp_degC,
                maxTemp_degC,
                minTemp_degC,
                heatCapacity_JpK,
                OL_AmbientTempType.FIXED
        );
    }
}
