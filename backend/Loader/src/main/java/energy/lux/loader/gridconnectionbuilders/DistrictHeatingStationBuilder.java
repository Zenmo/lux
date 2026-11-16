package energy.lux.loader.gridconnectionbuilders;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.energyassets.I_ProfileAsset;
import energy.lux.engine.energyassets.J_EAConversion;
import energy.lux.engine.energyassets.J_EAConversionGasBurner;
import energy.lux.engine.energyassets.J_EAConversionHeatPump;
import energy.lux.engine.energyassets.J_EAConversionHydrogenBurner;
import energy.lux.engine.energyassets.J_EAStorageHeat;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementDistrictHeating;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementDistrictHeatingHybridHeatPump;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.datarecords.DistrictHeatingStationData;

public class DistrictHeatingStationBuilder {

    public DistrictHeatingStationBuilder() {
    }

    public void f_createDistrictHeatingStations(List<DistrictHeatingStationData> c_districtHeatingStations, GISBuilder gisBuilder, J_AVGC_data avgcData, EnergyModel energyModel) {
        GCDistrictHeating districtHeatingGC;

        List<String> existing_actors = new ArrayList<>();
        List<String> existing_stations = new ArrayList<>();

        for (DistrictHeatingStationData dataStation : c_districtHeatingStations) {
            if (!existing_stations.contains(dataStation.gc_id())) {
                districtHeatingGC = energyModel.add_DistrictHeatingSystems();
                districtHeatingGC.energyModel = energyModel;
                districtHeatingGC.onCreate();

                districtHeatingGC.p_gridConnectionID = dataStation.gc_id();

                double physicalCapacity_kW = dataStation.connection_capacity_electricity_kw() != null
                        ? dataStation.connection_capacity_electricity_kw()
                        : (dataStation.capacity_electricity_kw() != null ? dataStation.capacity_electricity_kw() : 0);
                double contractedDeliveryCapacity_kW = dataStation.contracted_delivery_capacity_electricity_kw() != null
                        ? dataStation.contracted_delivery_capacity_electricity_kw()
                        : physicalCapacity_kW;
                double contractedFeedinCapacity_kW = dataStation.contracted_feed_in_capacity_electricity_kw() != null
                        ? dataStation.contracted_feed_in_capacity_electricity_kw()
                        : physicalCapacity_kW;
                districtHeatingGC.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);

                boolean physicalCapacityKnown = dataStation.connection_capacity_electricity_kw() != null && dataStation.connection_capacity_electricity_kw() > 0;
                boolean contractedDeliveryCapacityKnown = dataStation.contracted_delivery_capacity_electricity_kw() != null;
                boolean contractedFeedinCapacityKnown = dataStation.contracted_feed_in_capacity_electricity_kw() != null;
                districtHeatingGC.v_liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);

                districtHeatingGC.p_ownerID = dataStation.owner_id();
                districtHeatingGC.p_parentNodeElectricID = dataStation.gridnode_id();
                districtHeatingGC.p_parentNodeHeatID = dataStation.heatnode_id();

                districtHeatingGC.p_latitude = dataStation.latitude();
                districtHeatingGC.p_longitude = dataStation.longitude();
                districtHeatingGC.setLatLon(districtHeatingGC.p_latitude, districtHeatingGC.p_longitude);

                districtHeatingGC.v_isActive = dataStation.initially_active();

                f_addDistrictHeatingAssetAndManagement(districtHeatingGC, dataStation, avgcData, energyModel);

                ConnectionOwner owner;
                if (!existing_actors.contains(districtHeatingGC.p_ownerID)) {
                    owner = energyModel.add_pop_connectionOwners();
                    owner.energyModel = energyModel;
                    owner.onCreate();

                    owner.p_actorID = dataStation.owner_id();
                    owner.b_dataSharingAgreed = true;
                    existing_actors.add(owner.p_actorID);
                }
                else {
                    owner = findFirst(energyModel.f_getConnectionOwners(), p -> p.p_actorID.equals(dataStation.owner_id()));
                }

                districtHeatingGC.p_owner = owner;

                existing_stations.add(districtHeatingGC.p_gridConnectionID);
            }
            else {
                districtHeatingGC = findFirst(energyModel.DistrictHeatingSystems, p -> p.p_gridConnectionID.equals(dataStation.gc_id()));
            }

            if (dataStation.polygon() != null) {
                GIS_Object area = gisBuilder.f_createGISObject(dataStation.gc_name(), dataStation.latitude(), dataStation.longitude(), dataStation.polygon(), OL_GISObjectType.DISTRICTHEATING, energyModel);

                area.c_containedGridConnections.add(districtHeatingGC);
                districtHeatingGC.c_connectedGISObjects.add(area);
            }
        }
    }

    protected void f_addDistrictHeatingAssetAndManagement(GCDistrictHeating districtHeatingGC, DistrictHeatingStationData dataStation, J_AVGC_data avgcData, EnergyModel energyModel) {
        OL_GridConnectionHeatingType heatingType = dataStation.heating_type();
        if (heatingType == null) {
            throw new RuntimeException("District heating station " + dataStation.gc_id() + " has no heating_type.");
        }
        f_validateDistrictHeatingStorageConfig(dataStation);
        switch (heatingType) {
            case GAS_BURNER:
                f_rejectUnsupportedHeatStorage(dataStation, heatingType);
                double gasBurnerCapacity_kW = dataStation.capacity_heat_kw() != null ? dataStation.capacity_heat_kw() : 0;
                new J_EAConversionGasBurner(districtHeatingGC, gasBurnerCapacity_kW, avgcData.avgEfficiencyGasBurner_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureGasBurner_degC());
                districtHeatingGC.f_setHeatingManagement(new J_HeatingManagementDistrictHeating(districtHeatingGC, energyModel.p_timeParameters, heatingType));
                break;
            case ELECTRIC_HEATPUMP:
                f_rejectUnsupportedHeatStorage(dataStation, heatingType);
                double heatPumpElectricCapacity_kW = dataStation.capacity_electricity_kw() != null && dataStation.capacity_electricity_kw() > 0
                        ? dataStation.capacity_electricity_kw()
                        : (dataStation.capacity_heat_kw() != null ? dataStation.capacity_heat_kw() : 0);
                double baseTemperature_degC = energyModel.pp_ambientTemperature_degC.getCurrentValue();
                new J_EAConversionHeatPump(districtHeatingGC, heatPumpElectricCapacity_kW, avgcData.avgEfficiencyHeatpump_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureElectricHeatpump_degC(), baseTemperature_degC, 0, 1, OL_AmbientTempType.AMBIENT_AIR);
                districtHeatingGC.f_setHeatingManagement(new J_HeatingManagementDistrictHeating(districtHeatingGC, energyModel.p_timeParameters, heatingType));
                break;
            case HYBRID_HEATPUMP:
                f_rejectUnsupportedHeatStorage(dataStation, heatingType);
                double initialHeatPumpElectricCapacity_kW = dataStation.capacity_electricity_kw() != null && dataStation.capacity_electricity_kw() > 0
                        ? dataStation.capacity_electricity_kw()
                        : (dataStation.capacity_heat_kw() != null && dataStation.capacity_heat_kw() > 0
                                ? dataStation.capacity_heat_kw() / 3.0
                                : avgcData.minHeatpumpElectricCapacity_kW());
                double initialGasBurnerCapacity_kW = dataStation.capacity_heat_kw() != null && dataStation.capacity_heat_kw() > 0
                        ? dataStation.capacity_heat_kw()
                        : avgcData.minGasBurnerOutputCapacity_kW();
                double hybridBaseTemperature_degC = energyModel.pp_ambientTemperature_degC.getCurrentValue();
                new J_EAConversionHeatPump(districtHeatingGC, initialHeatPumpElectricCapacity_kW, avgcData.avgEfficiencyHeatpump_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureHybridHeatpump_degC(), hybridBaseTemperature_degC, 0, 1, OL_AmbientTempType.AMBIENT_AIR);
                new J_EAConversionGasBurner(districtHeatingGC, initialGasBurnerCapacity_kW, avgcData.avgEfficiencyGasBurner_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureGasBurner_degC());
                districtHeatingGC.f_setHeatingManagement(new J_HeatingManagementDistrictHeatingHybridHeatPump(districtHeatingGC, energyModel.p_timeParameters, heatingType));
                break;
            case HYDROGENBURNER:
                f_rejectUnsupportedHeatStorage(dataStation, heatingType);
                double hydrogenBurnerCapacity_kW = dataStation.capacity_heat_kw() != null ? dataStation.capacity_heat_kw() : 0;
                new J_EAConversionHydrogenBurner(districtHeatingGC, hydrogenBurnerCapacity_kW, avgcData.avgEfficiencyHydrogenBurner_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureHydrogenBurner_degC());
                districtHeatingGC.f_setHeatingManagement(new J_HeatingManagementDistrictHeating(districtHeatingGC, energyModel.p_timeParameters, heatingType));
                break;
            case CUSTOM:
                f_addCustomHeatingAssetsAndManagement(districtHeatingGC, dataStation, avgcData, energyModel);
                break;
            default:
                throw new RuntimeException("District heating station " + dataStation.gc_id() + " has unsupported heating_type " + heatingType + ".");
        }
    }

    /**
     * Override in project subclasses to configure assets and heating management for CUSTOM district heating stations.
     */
    protected void f_addCustomHeatingAssetsAndManagement(GCDistrictHeating districtHeatingGC, DistrictHeatingStationData dataStation, J_AVGC_data avgcData, EnergyModel energyModel) {
    }

    /**
     * Sizes HYBRID_HEATPUMP district heating stations whose heat or electric capacities were omitted in input data
     * to match the peak heat demand and losses of their downstream heat grid connections.
     */
    public void f_autoScaleHybridDistrictHeatingStations(List<DistrictHeatingStationData> stationsData, EnergyModel energyModel, J_AVGC_data avgcData) {
        if (stationsData == null || stationsData.isEmpty()) {
            return;
        }
        for (DistrictHeatingStationData dataStation : stationsData) {
            if (dataStation.heating_type() != OL_GridConnectionHeatingType.HYBRID_HEATPUMP) {
                continue;
            }
            boolean autoScaleHP = dataStation.capacity_electricity_kw() == null || dataStation.capacity_electricity_kw() <= 0;
            boolean autoScaleGB = dataStation.capacity_heat_kw() == null || dataStation.capacity_heat_kw() <= 0;
            if (!autoScaleHP && !autoScaleGB) {
                continue;
            }
            GCDistrictHeating station = findFirst(
                    energyModel.DistrictHeatingSystems,
                    s -> Objects.equals(s.p_gridConnectionID, dataStation.gc_id())
            );
            if (station == null) {
                continue;
            }
            double requiredHeatCapacity_kW = f_estimateHeatGridPeakDemand_kW(station, energyModel, avgcData);
            if (requiredHeatCapacity_kW <= 0) {
                continue;
            }
            for (J_EAConversion asset : station.c_heatingAssets) {
                if (autoScaleHP && autoScaleGB && asset instanceof J_EAConversionHeatPump hp) {
                    hp.setInputCapacity_kW(Math.max(avgcData.minHeatpumpElectricCapacity_kW(), requiredHeatCapacity_kW / 3.0));
                } else if (autoScaleGB && asset instanceof J_EAConversionGasBurner gb) {
                    gb.setOutputCapacity_kW(Math.max(avgcData.minGasBurnerOutputCapacity_kW(), requiredHeatCapacity_kW));
                }
            }
        }
    }

    protected double f_estimateHeatGridPeakDemand_kW(GCDistrictHeating station, EnergyModel energyModel) {
        return f_estimateHeatGridPeakDemand_kW(station, energyModel, energyModel.avgc_data);
    }

    protected double f_estimateHeatGridPeakDemand_kW(
            GCDistrictHeating station,
            EnergyModel energyModel,
            J_AVGC_data avgcData
    ) {
        if (station.p_parentNodeHeat == null) {
            return 0.0;
        }
        Map<String, GridNode> heatNodesById = new HashMap<>();
        heatNodesById.put(station.p_parentNodeHeat.p_gridNodeID, station.p_parentNodeHeat);
        for (GridNode lowerNode : station.p_parentNodeHeat.f_getLowerLVLConnectedGridNodes()) {
            heatNodesById.put(lowerNode.p_gridNodeID, lowerNode);
        }

        double peakHeatDemand_kW = 0.0;
        Set<String> nodesWithConsumers = new HashSet<>();
        for (GridConnection consumer : energyModel.f_getAllGridConnections()) {
            if (consumer instanceof GCDistrictHeating
                    || (consumer.p_parentNodeHeat == null
                            && consumer.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.NONE)) {
                continue;
            }
            String nodeId = consumer.p_parentNodeHeat != null
                    ? consumer.p_parentNodeHeat.p_gridNodeID
                    : consumer.p_parentNodeHeatID;
            if (nodeId == null || !heatNodesById.containsKey(nodeId)) {
                continue;
            }
            nodesWithConsumers.add(nodeId);
            GridNode distributionNode = heatNodesById.get(nodeId);
            peakHeatDemand_kW += f_estimateConsumerPeakHeatDemand_kW(consumer, avgcData)
                    + distributionNode.p_heatLossFactorDistribution_kW;
        }

        for (GridNode node : heatNodesById.values()) {
            if (node.p_heatNodeType != OL_HeatNodeType.TRANSPORT) {
                continue;
            }
            for (GridNode childNode : node.f_getConnectedGridNodes()) {
                boolean hasConsumers = nodesWithConsumers.contains(childNode.p_gridNodeID)
                        || childNode.f_getLowerLVLConnectedGridNodes().stream().anyMatch(n -> nodesWithConsumers.contains(n.p_gridNodeID));
                if (hasConsumers) {
                    peakHeatDemand_kW += node.f_calculateHeatNodeTransportLoss_kW(childNode.p_latitude, childNode.p_longitude);
                }
            }
        }
        return peakHeatDemand_kW;
    }

    private double f_estimateConsumerPeakHeatDemand_kW(GridConnection gc, J_AVGC_data avgcData) {
        double basePeakHeatDemand_kW = 0.0;
        for (I_ProfileAsset profile : gc.getAllProfileAssets()) {
            if (profile.getEnergyCarrier() == OL_EnergyCarriers.HEAT) {
                basePeakHeatDemand_kW += profile.getPeakConsumptionPower_kW();
            }
        }
        if (gc.p_BuildingThermalAsset != null) {
            basePeakHeatDemand_kW += gc.p_BuildingThermalAsset.getLossFactor_WpK() * 30.0 / 1000.0;
        }
        if (basePeakHeatDemand_kW <= 0.0) {
            for (J_EAConversion asset : gc.c_heatingAssets) {
                basePeakHeatDemand_kW = Math.max(basePeakHeatDemand_kW, asset.getOutputCapacity_kW());
            }
        }
        if (basePeakHeatDemand_kW <= 0.0) {
            return 0.0;
        }
        // Match the 2x delivery set sizing and efficiency applied when connecting buildings to district heat.
        double deliverySetOutput_kW = 2.0 * basePeakHeatDemand_kW;
        double deliverySetEfficiency = 1.0;
        if (avgcData != null) {
            deliverySetOutput_kW = Math.max(avgcData.minDistrictHeatingDeliverySetOutputCapacity_kW(), deliverySetOutput_kW);
            if (avgcData.avgEfficiencyDistrictHeatingDeliverySet_fr() > 0.0) {
                deliverySetEfficiency = avgcData.avgEfficiencyDistrictHeatingDeliverySet_fr();
            }
        }
        double peakHeatInput_kW = deliverySetOutput_kW / deliverySetEfficiency;
        if (gc.f_getCurrentHeatingType() == OL_GridConnectionHeatingType.DISTRICTHEAT) {
            for (J_EAConversion asset : gc.c_heatingAssets) {
                peakHeatInput_kW = Math.max(peakHeatInput_kW, asset.getInputCapacity_kW());
            }
        }
        return peakHeatInput_kW;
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
     * Standard district heating managements ({@link J_HeatingManagementDistrictHeating}) do not support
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
     * Attaches a {@link J_EAStorageHeat} thermal buffer to {@code districtHeatingGC} when both
     * {@code storage_power_kw} and {@code storage_capacity_kwh} are positive, initialized at the
     * 50% temperature midpoint. Intended for {@code CUSTOM} builders that attach a storage-aware management.
     */
    protected J_EAStorageHeat f_addDistrictHeatingHeatStorage(
            GCDistrictHeating districtHeatingGC,
            DistrictHeatingStationData dataStation,
            J_AVGC_data avgcData,
            EnergyModel energyModel
    ) {
        f_validateDistrictHeatingStorageConfig(dataStation);
        if (!f_hasHeatStorage(dataStation)) {
            return null;
        }
        double minTemp_degC = avgcData.avgMinHeatBufferTemperature_degC();
        double maxTemp_degC = avgcData.avgMaxHeatBufferTemperature_degC();
        double deltaT_degC = maxTemp_degC - minTemp_degC;
        if (deltaT_degC <= 0) {
            throw new RuntimeException(
                    "Invalid AVGC heat buffer temperature range for station " + dataStation.gc_id()
                    + ": min=" + minTemp_degC + ", max=" + maxTemp_degC
            );
        }
        double initialTemp_degC = 0.5 * (minTemp_degC + maxTemp_degC);
        double heatCapacity_JpK = dataStation.storage_capacity_kwh() * 3.6e6 / deltaT_degC;
        return new J_EAStorageHeat(
                districtHeatingGC,
                OL_EnergyAssetType.STORAGE_HEAT,
                dataStation.storage_power_kw(),
                0.0,
                energyModel.p_timeParameters,
                initialTemp_degC,
                minTemp_degC,
                maxTemp_degC,
                minTemp_degC,
                heatCapacity_JpK,
                OL_AmbientTempType.FIXED
        );
    }
}
