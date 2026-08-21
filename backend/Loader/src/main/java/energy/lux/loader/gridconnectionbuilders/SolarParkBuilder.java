package energy.lux.loader.gridconnectionbuilders;

import java.util.ArrayList;
import java.util.List;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.dataclasses.J_Address;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_GridNodeProfileLoaderType;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.loader.EnergyAssetCreator;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.datarecords.SolarfarmData;

public class SolarParkBuilder {

    public SolarParkBuilder() {
    }

    public void f_createSolarParks(List<SolarfarmData> c_solarfarm_data, EnergyAssetCreator energyAssetCreator, GISBuilder gisBuilder, J_AVGC_data avgc_data, EnergyModel energyModel){
        GCEnergyProduction solarpark;

        List<String> existing_actors = new ArrayList<>();
        List<String> existing_solarFields = new ArrayList<>();

        for (SolarfarmData dataSolarfarm : c_solarfarm_data) {
            if (!existing_solarFields.contains( dataSolarfarm.gc_id() )) {
                solarpark = energyModel.add_EnergyProductionSites();
                solarpark.energyModel = energyModel;
                solarpark.onCreate();

                solarpark.p_gridConnectionID = dataSolarfarm.gc_id();

                //Set Address
                solarpark.p_address = new J_Address(dataSolarfarm.streetname(), 
                                                    dataSolarfarm.house_number(), 
                                                    dataSolarfarm.house_letter(), 
                                                    dataSolarfarm.house_addition(), 
                                                    dataSolarfarm.postalcode(), 
                                                    dataSolarfarm.city());
                

                //Check wether it can be changed using sliders
                solarpark.p_isSliderGC = dataSolarfarm.isSliderGC();
                
                //Grid Capacity
                double physicalCapacity_kW = dataSolarfarm.connection_capacity_kw();
                double contractedFeedinCapacity_kW = dataSolarfarm.contracted_feed_in_capacity_kw() != null ? dataSolarfarm.contracted_feed_in_capacity_kw() : physicalCapacity_kW; 
                double contractedDeliveryCapacity_kW = dataSolarfarm.contracted_delivery_capacity_kw() != null ? dataSolarfarm.contracted_delivery_capacity_kw() : 0; 
                solarpark.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);
                
                boolean physicalCapacityKnown = physicalCapacity_kW > 0;
                boolean contractedFeedinCapacityKnown = dataSolarfarm.contracted_feed_in_capacity_kw() != null;
                boolean contractedDeliveryCapacityKnown = dataSolarfarm.contracted_delivery_capacity_kw() != null;
                solarpark.v_liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);		
                
                
                
                //solarpark.set_p_heatingType( OL_GridConnectionHeatingType.NONE );	
                solarpark.p_ownerID = dataSolarfarm.owner_id();	
                solarpark.p_parentNodeElectricID = dataSolarfarm.gridnode_id();
                
                solarpark.v_isActive = dataSolarfarm.initially_active() ;
                
                //Add EA
                //Get GridNode to know if it has a GridNode profile
                OL_GridNodeProfileLoaderType gridNodeProfileLoaderType = OL_GridNodeProfileLoaderType.NO_PROFILE;
                if (solarpark.p_parentNodeElectricID != null){
                    GridNode gn = findFirst(energyModel.pop_gridNodes, GN -> GN.p_gridNodeID.equals(dataSolarfarm.gridnode_id()));
                    if (gn != null) {
                        gridNodeProfileLoaderType = gn.p_profileType;
                    } 
                }
                if(gridNodeProfileLoaderType != OL_GridNodeProfileLoaderType.INCLUDE_PV && gridNodeProfileLoaderType != OL_GridNodeProfileLoaderType.NET_LOAD){
                    OL_PVOrientation pvOrientation = dataSolarfarm.orientation() != null ? dataSolarfarm.orientation() : avgc_data.p_defaultPVOrientation;
                    energyAssetCreator.f_addPVProductionAsset(solarpark, "Solar farm" , dataSolarfarm.capacity_electric_kw(), pvOrientation, energyModel);
                }
                
                //Set owner
                ConnectionOwner owner;
                if (!existing_actors.contains(solarpark.p_ownerID)){ // check if owner exists already, if not, create new owner.
                    owner = energyModel.add_pop_connectionOwners();
                    owner.energyModel = energyModel;
                    owner.onCreate();   // registers into c_actors + c_connectionOwners; without it f_initialize NPEs

                    owner.p_actorID = dataSolarfarm.owner_id();
                    owner.b_dataSharingAgreed = true;
                    existing_actors.add(owner.p_actorID);
                }
                else { // Owner exists already: add new GC to existing owner
                    owner = findFirst(energyModel.f_getConnectionOwners(), p -> p.p_actorID.equals(dataSolarfarm.owner_id()));
                }
                
                solarpark.p_owner = owner;
                
                existing_solarFields.add(solarpark.p_gridConnectionID);		
            }
            else { // solarpark and its owner exist already, only create new gis building which is added to the park
                solarpark = findFirst(energyModel.EnergyProductionSites, p -> p.p_gridConnectionID.equals(dataSolarfarm.gc_id()) );
            }
            
            if (dataSolarfarm.polygon() != null) {
                //Create GIS object for the solar park
                GIS_Object area = gisBuilder.f_createGISObject( dataSolarfarm.gc_name(), dataSolarfarm.latitude(), dataSolarfarm.longitude(), dataSolarfarm.polygon(), OL_GISObjectType.SOLARFARM, energyModel);
                
                //Add to collections
                area.c_containedGridConnections.add(solarpark);
                solarpark.c_connectedGISObjects.add(area);
                
                //Style building (to be removed)
                area.p_defaultFillColor = null; //v_solarParkColor;
                area.p_defaultLineColor = null; //v_solarParkLineColor ;
                area.p_defaultLineWidth = 1.0; //v_energyAssetLineWidth;
            }
        }
    }
}

