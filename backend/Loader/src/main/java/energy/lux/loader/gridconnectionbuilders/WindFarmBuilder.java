package energy.lux.loader.gridconnectionbuilders;

import java.util.ArrayList;
import java.util.List;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.J_Address;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.utils.GISUtil;
import energy.lux.loader.EnergyAssetCreator;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.datarecords.WindfarmData;

public class WindFarmBuilder {

    public WindFarmBuilder() {
    }

    public void f_createWindFarms(List<WindfarmData> c_windfarm_data, EnergyAssetCreator energyAssetCreator, GISBuilder gisBuilder, EnergyModel energyModel) {
        GCEnergyProduction windfarm;

        List<String> existing_actors = new ArrayList<>();
        List<String> existing_windFarms = new ArrayList<>();

        for (WindfarmData dataWindfarm : c_windfarm_data) {
            if (!existing_windFarms.contains( dataWindfarm.gc_id() )) { // Check if windfarm exists already, if not, create new windfarm GC + turbine
                windfarm = energyModel.add_EnergyProductionSites();
                windfarm.energyModel = energyModel;
                windfarm.onCreate();

                windfarm.p_gridConnectionID = dataWindfarm.gc_id();

                //Set Address
                windfarm.p_address = new J_Address(dataWindfarm.streetname(),
                                                   dataWindfarm.house_number(),
                                                   dataWindfarm.house_letter(),
                                                   dataWindfarm.house_addition(),
                                                   dataWindfarm.postalcode(),
                                                   dataWindfarm.city());

                //Check wether it can be changed using sliders
                windfarm.p_isSliderGC = dataWindfarm.isSliderGC();

                //Grid capacity
                double physicalCapacity_kW = dataWindfarm.connection_capacity_kw();
                double contractedFeedinCapacity_kW = dataWindfarm.contracted_feed_in_capacity_kw() != null ? dataWindfarm.contracted_feed_in_capacity_kw() : physicalCapacity_kW;
                double contractedDeliveryCapacity_kW = dataWindfarm.contracted_delivery_capacity_kw() != null ? dataWindfarm.contracted_delivery_capacity_kw() : 0;
                windfarm.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);

                boolean physicalCapacityKnown = physicalCapacity_kW > 0;
                boolean contractedFeedinCapacityKnown = dataWindfarm.contracted_feed_in_capacity_kw() != null;
                boolean contractedDeliveryCapacityKnown = dataWindfarm.contracted_delivery_capacity_kw() != null;
                windfarm.v_liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);


                //Connections
                windfarm.p_ownerID = dataWindfarm.owner_id();
                windfarm.p_parentNodeElectricID = dataWindfarm.gridnode_id();

                //Get initial state
                windfarm.v_isActive = dataWindfarm.initially_active();

                //Create EA for the windturbine GC
                energyAssetCreator.f_addWindProductionAsset(windfarm, "Windmill onshore", dataWindfarm.capacity_electric_kw(), energyModel);

                //Set owner
                ConnectionOwner owner;
                if (!existing_actors.contains(windfarm.p_ownerID)){ // check if owner exists already, if not, create new owner.
                    owner = energyModel.add_pop_connectionOwners();
                    owner.energyModel = energyModel;
                    owner.onCreate();

                    owner.p_actorID = dataWindfarm.owner_id();
                    owner.b_dataSharingAgreed = true;
                    existing_actors.add(owner.p_actorID);
                }
                else { // Owner exists already: add new GC to existing owner
                    owner = findFirst(energyModel.f_getConnectionOwners(), p -> p.p_actorID.equals(dataWindfarm.owner_id()));
                }

                windfarm.p_owner = owner;

                existing_windFarms.add(windfarm.p_gridConnectionID);
            }
            else { // windfarm and its owner exist already, only create new gis building which is added to the farm
                windfarm = findFirst(energyModel.EnergyProductionSites, p -> p.p_gridConnectionID.equals(dataWindfarm.gc_id()) );
            }

            //Create GIS object for the windfarm
            String polygon = f_getPolygonString(dataWindfarm);
            if (polygon != null) {
                GIS_Object area = gisBuilder.f_createGISObject( dataWindfarm.gc_name(), dataWindfarm.latitude(), dataWindfarm.longitude(), polygon, OL_GISObjectType.WINDFARM, energyModel );

                //Add to collections
                area.c_containedGridConnections.add(windfarm);
                windfarm.c_connectedGISObjects.add(area);
            }
        }
    }

    /** The turbine's shape from its data, or a default one when the data has none. Null when it gets no shape: a slider wind farm, or a turbine without coordinates. */
    private String f_getPolygonString(WindfarmData dataWindfarm) {
        if (dataWindfarm.polygon() != null && !dataWindfarm.polygon().isBlank()) {
            return dataWindfarm.polygon();
        }
        if (dataWindfarm.isSliderGC() || (dataWindfarm.latitude() == 0 && dataWindfarm.longitude() == 0)) {
            return null;
        }
        return f_createDefaultPolygonString(dataWindfarm);
    }

    /** Default shape of a turbine whose data has none: a circle the size of a wind park drawn in the model, centred on the turbine. Override for another shape. */
    protected String f_createDefaultPolygonString(WindfarmData dataWindfarm) {
        double[] circle = GISUtil.calculateCircleCoordinates(dataWindfarm.latitude(), dataWindfarm.longitude(), GISUtil.WIND_TURBINE_AREA_M2);
        return GISUtil.toPolygonString(circle);
    }
}
