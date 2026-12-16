package energy.lux.loader.gridconnectionbuilders;

import java.util.ArrayList;
import java.util.List;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.energyassets.J_EAConversionGasBurner;
import energy.lux.engine.energyassets.J_EAConversionHeatPump;
import energy.lux.engine.energyassets.J_EAConversionHydrogenBurner;
import energy.lux.engine.energyassets.J_EAConversionIronPowderBurner;
import energy.lux.engine.energyassets.J_EAStorageHeat;
import energy.lux.engine.energyassets.J_EAStorageHeatATES;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementDistrictHeating;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementDistrictHeatingHybridHeatPump;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementDistrictHeatingATES;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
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
                districtHeatingGC.v_scenarioMetaData.heatNodeID = dataStation.heatnode_id();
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
        districtHeatingGC.v_scenarioMetaData.initialHeatingType = heatingType;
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
                double hybridHeatPumpElectricCapacity_kW = dataStation.capacity_electricity_kw() != null ? dataStation.capacity_electricity_kw() : 0;
                double gasBurnerOutputCapacity_kW = dataStation.capacity_heat_kw() != null ? dataStation.capacity_heat_kw() : 0;
                double hybridBaseTemperature_degC = energyModel.pp_ambientTemperature_degC.getCurrentValue();
                new J_EAConversionHeatPump(districtHeatingGC, hybridHeatPumpElectricCapacity_kW, avgcData.avgEfficiencyHeatpump_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureHybridHeatpump_degC(), hybridBaseTemperature_degC, 0, 1, OL_AmbientTempType.AMBIENT_AIR);
                new J_EAConversionGasBurner(districtHeatingGC, gasBurnerOutputCapacity_kW, avgcData.avgEfficiencyGasBurner_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureGasBurner_degC());
                districtHeatingGC.f_setHeatingManagement(new J_HeatingManagementDistrictHeatingHybridHeatPump(districtHeatingGC, energyModel.p_timeParameters, heatingType));
                break;
            case HYDROGENBURNER:
                f_rejectUnsupportedHeatStorage(dataStation, heatingType);
                double hydrogenBurnerCapacity_kW = dataStation.capacity_heat_kw() != null ? dataStation.capacity_heat_kw() : 0;
                new J_EAConversionHydrogenBurner(districtHeatingGC, hydrogenBurnerCapacity_kW, avgcData.avgEfficiencyHydrogenBurner_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureHydrogenBurner_degC());
                districtHeatingGC.f_setHeatingManagement(new J_HeatingManagementDistrictHeating(districtHeatingGC, energyModel.p_timeParameters, heatingType));
                break;
            case IRON_POWDER_BURNER:
                f_rejectUnsupportedHeatStorage(dataStation, heatingType);
                double ironPowderBurnerCapacity_kW = dataStation.capacity_heat_kw() != null ? dataStation.capacity_heat_kw() : 0;
                new J_EAConversionIronPowderBurner(districtHeatingGC, ironPowderBurnerCapacity_kW, avgcData.avgEfficiencyIronPowderBurner_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureIronPowderBurner_degC());
                districtHeatingGC.f_setHeatingManagement(new J_HeatingManagementDistrictHeating(districtHeatingGC, energyModel.p_timeParameters, heatingType));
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
     * A heat plant fed by an ATES (WKO in Dutch): a J_EAStorageHeatATES of storage_power_kw and
     * storage_capacity_kwh, full at the start, run by J_HeatingManagementDistrictHeatingATES.
     */
    private void f_addATESAssetAndManagement(GCDistrictHeating districtHeatingGC, DistrictHeatingStationData dataStation, J_AVGC_data avgcData, EnergyModel energyModel) {
        if (!f_hasHeatStorage(dataStation)) {
            throw new RuntimeException(
                    "District heating station " + dataStation.gc_id()
                    + " has heating_type ATES, which needs storage_power_kw and storage_capacity_kwh (> 0)."
            );
        }
        // An ATES station starts full: until it is charged in summer it is the network's source of heat.
        double initialStateOfCharge_fr = 1.0;
        new J_EAStorageHeatATES(
                districtHeatingGC,
                dataStation.storage_power_kw(),
                dataStation.storage_capacity_kwh(),
                avgcData.defaultATESTemperature_degC(),
                initialStateOfCharge_fr,
                energyModel.p_timeParameters
        );
        districtHeatingGC.f_setHeatingManagement(new J_HeatingManagementDistrictHeatingATES(districtHeatingGC, energyModel.p_timeParameters, OL_GridConnectionHeatingType.ATES));
    }

    /**
     * Override in project subclasses to configure assets and heating management for CUSTOM district heating stations.
     */
    protected void f_addCustomHeatingAssetsAndManagement(GCDistrictHeating districtHeatingGC, DistrictHeatingStationData dataStation, J_AVGC_data avgcData, EnergyModel energyModel) {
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
