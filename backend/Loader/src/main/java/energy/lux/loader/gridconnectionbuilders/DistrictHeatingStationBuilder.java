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
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementDistrictHeating;
import energy.lux.engine.optionlists.OL_AmbientTempType;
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

                double physicalCapacity_kW = dataStation.connection_capacity_heat_kw() != null
                        ? dataStation.connection_capacity_heat_kw()
                        : (dataStation.capacity_heat_kw() != null ? dataStation.capacity_heat_kw() : 0);
                double contractedFeedinCapacity_kW = dataStation.contracted_feed_in_capacity_heat_kw() != null
                        ? dataStation.contracted_feed_in_capacity_heat_kw()
                        : physicalCapacity_kW;
                double contractedDeliveryCapacity_kW = dataStation.contracted_delivery_capacity_heat_kw() != null
                        ? dataStation.contracted_delivery_capacity_heat_kw()
                        : 0;
                districtHeatingGC.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);

                boolean physicalCapacityKnown = dataStation.connection_capacity_heat_kw() != null && dataStation.connection_capacity_heat_kw() > 0;
                boolean contractedFeedinCapacityKnown = dataStation.contracted_feed_in_capacity_heat_kw() != null;
                boolean contractedDeliveryCapacityKnown = dataStation.contracted_delivery_capacity_heat_kw() != null;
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
                GIS_Object area = gisBuilder.f_createGISObject(dataStation.gc_name(), dataStation.latitude(), dataStation.longitude(), dataStation.polygon(), OL_GISObjectType.GN_SERVICE_AREA, energyModel);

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
        switch (heatingType) {
            case GAS_BURNER:
                double gasBurnerCapacity_kW = dataStation.capacity_heat_kw() != null ? dataStation.capacity_heat_kw() : 0;
                new J_EAConversionGasBurner(districtHeatingGC, gasBurnerCapacity_kW, avgcData.avgEfficiencyGasBurner_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureGasBurner_degC());
                districtHeatingGC.f_setHeatingManagement(new J_HeatingManagementDistrictHeating(districtHeatingGC, energyModel.p_timeParameters, heatingType));
                break;
            case ELECTRIC_HEATPUMP:
                double heatPumpElectricCapacity_kW = dataStation.capacity_electricity_kw() != null && dataStation.capacity_electricity_kw() > 0
                        ? dataStation.capacity_electricity_kw()
                        : (dataStation.capacity_heat_kw() != null ? dataStation.capacity_heat_kw() : 0);
                double baseTemperature_degC = energyModel.pp_ambientTemperature_degC.getCurrentValue();
                new J_EAConversionHeatPump(districtHeatingGC, heatPumpElectricCapacity_kW, avgcData.avgEfficiencyHeatpump_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureElectricHeatpump_degC(), baseTemperature_degC, 0, 1, OL_AmbientTempType.AMBIENT_AIR);
                districtHeatingGC.f_setHeatingManagement(new J_HeatingManagementDistrictHeating(districtHeatingGC, energyModel.p_timeParameters, heatingType));
                break;
            case HYDROGENBURNER:
                double hydrogenBurnerCapacity_kW = dataStation.capacity_heat_kw() != null ? dataStation.capacity_heat_kw() : 0;
                new J_EAConversionHydrogenBurner(districtHeatingGC, hydrogenBurnerCapacity_kW, avgcData.avgEfficiencyHydrogenBurner_fr(), energyModel.p_timeParameters, avgcData.avgOutputTemperatureHydrogenBurner_degC());
                districtHeatingGC.f_setHeatingManagement(new J_HeatingManagementDistrictHeating(districtHeatingGC, energyModel.p_timeParameters, heatingType));
                break;
            case CUSTOM:
                break;
            default:
                throw new RuntimeException("District heating station " + dataStation.gc_id() + " has unsupported heating_type " + heatingType + ".");
        }
    }
}
