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
import energy.lux.loader.GISBuilder;
import energy.lux.loader.datarecords.ParkingSpaceData;

public class ParkingSpaceBuilder {

    public ParkingSpaceBuilder() {
    }

    public void f_createParkingSpaces(List<ParkingSpaceData> c_parkingSpace_data, GISBuilder gisBuilder, EnergyModel energyModel){
        List<GCEnergyProduction> carportGCList = new ArrayList<>();

        for (ParkingSpaceData dataParkingSpace : c_parkingSpace_data){

            //Create parking gis object	
            GIS_Object parkingSpace = gisBuilder.f_createGISObject(dataParkingSpace.parking_id(), dataParkingSpace.latitude(), dataParkingSpace.longitude(), dataParkingSpace.polygon(), OL_GISObjectType.PARKING, energyModel);
            parkingSpace.p_parkingSpaceType = dataParkingSpace.type();
            // A blank `type` column is a row we cannot classify, not a reason to fail the whole load: it used to
            // NPE here on `type().toString()`. It travels as a null type and the map paints it "onbekend",
            // the same treatment every other unset category gets.
            String parkingSpaceType = dataParkingSpace.type() == null
                    ? "Onbekend"
                    : dataParkingSpace.type().toString().substring(0, 1).toUpperCase() + dataParkingSpace.type().toString().substring(1).toLowerCase();
            parkingSpace.p_annotation = "Parkeerplek: " + parkingSpaceType + ", " + dataParkingSpace.additional_info();
            
            //Style gis object
            parkingSpace.f_style(null, null, null, null);	
            
            //Get energyProduction GC	
            GCEnergyProduction carportGC = findFirst(carportGCList, gc -> gc.p_parentNodeElectricID.equals(dataParkingSpace.gridnode_id()));
            
            if(carportGC == null){ // If non existend -> Create one.
                carportGC = energyModel.add_EnergyProductionSites();
                
                carportGC.p_gridConnectionID = "Parking space gridconnection: " + dataParkingSpace.parking_id();
                double physicalCapacity_kW = 1 + dataParkingSpace.pv_potential_kwp(); // 1 + is fix to prevent errors in engine for 0 capacity (= 0 pv potential for all parking spaces attached to this GC)
                double contractedFeedinCapacity_kW = 1 + dataParkingSpace.pv_potential_kwp(); // 1 + is fix to prevent errors in engine for 0 capacity (= 0 pv potential for all parking spaces attached to this GC)
                carportGC.v_liveConnectionMetaData.setCapacities_kW(0, contractedFeedinCapacity_kW, physicalCapacity_kW);
                carportGC.v_liveConnectionMetaData.setCapacitiesKnown(false, false, false);
                
                carportGC.p_parentNodeElectricID = dataParkingSpace.gridnode_id();

                carportGC.p_latitude = dataParkingSpace.latitude();		
                carportGC.p_longitude = dataParkingSpace.longitude();
                
                //Address
                carportGC.p_address = new J_Address();
                carportGC.p_address.setStreetName(dataParkingSpace.street());
                
                //CO
                ConnectionOwner COC = energyModel.add_pop_connectionOwners(); // Create Connection owner company
                    
                COC.p_actorID = "Parking space connection owner: " + dataParkingSpace.parking_id();
                COC.p_detailedCompany = false;
                COC.b_dataSharingAgreed = true;
                
                carportGC.p_owner = COC;
                carportGC.p_ownerID = COC.p_actorID;
                
                //Add to collections
                parkingSpace.c_containedGridConnections.add(carportGC);
                carportGC.c_connectedGISObjects.add(parkingSpace);
                carportGCList.add(carportGC);
                
                //Initialize pv potential
                carportGC.v_liveAssetsMetaData.PVPotential_kW = 0.0;
            }
            else{
                double physicalCapacity_kW = carportGC.v_liveConnectionMetaData.getPhysicalCapacity_kW() + dataParkingSpace.pv_potential_kwp();
                double contractedFeedinCapacity_kW = carportGC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW() + dataParkingSpace.pv_potential_kwp();
                carportGC.v_liveConnectionMetaData.setCapacities_kW(0, contractedFeedinCapacity_kW, physicalCapacity_kW);
                
                        
                //Add to collections
                parkingSpace.c_containedGridConnections.add(carportGC);
                carportGC.c_connectedGISObjects.add(parkingSpace);
            }
            
            //Update pv potential of carport energy production site
            carportGC.v_liveAssetsMetaData.PVPotential_kW += dataParkingSpace.pv_potential_kwp() != null ? dataParkingSpace.pv_potential_kwp() : 0;
        }
    }
}