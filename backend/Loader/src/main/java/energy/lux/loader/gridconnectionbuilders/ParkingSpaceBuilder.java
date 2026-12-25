package energy.lux.loader.gridconnectionbuilders;


import java.util.ArrayList;
import java.util.List;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.Address;
import energy.lux.engine.gis.GISObject;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.utils.NullUtil;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.datarecords.ParkingSpaceData;

public class ParkingSpaceBuilder {

    public ParkingSpaceBuilder() {
    }

    public void f_createParkingSpaces(List<ParkingSpaceData> c_parkingSpace_data, GISBuilder gisBuilder, EnergyModel energyModel){
        List<GCEnergyProduction> carportGCList = new ArrayList<>();

        for (ParkingSpaceData dataParkingSpace : c_parkingSpace_data){
            double pvPotential_kW = NullUtil.zeroIfNull(dataParkingSpace.pv_potential_kwp());

            //Create parking gis object	
            GISObject parkingSpace = gisBuilder.f_createGISObject(dataParkingSpace.parking_id(), dataParkingSpace.latitude(), dataParkingSpace.longitude(), dataParkingSpace.polygon(), OL_GISObjectType.PARKING, energyModel);
            parkingSpace.parkingSpaceType = dataParkingSpace.type();
            String parkingSpaceType = dataParkingSpace.type() == null
                    ? "Onbekend"
                    : dataParkingSpace.type().toString().substring(0, 1).toUpperCase() + dataParkingSpace.type().toString().substring(1).toLowerCase();
            parkingSpace.annotation = "Parkeerplek: " + parkingSpaceType + ", " + dataParkingSpace.additional_info();
            
            //Get energyProduction GC	
            GCEnergyProduction carportGC = findFirst(carportGCList, gc -> gc.parentNodeElectricID.equals(dataParkingSpace.gridnode_id()));
            
            if(carportGC == null){ // If non existend -> Create one.
                carportGC = energyModel.addEnergyProductionSite();
                carportGC.energyModel = energyModel;
                carportGC.onCreate();
                
                carportGC.gridConnectionID = "Parking space gridconnection: " + dataParkingSpace.parking_id();
                double physicalCapacity_kW = pvPotential_kW;
                double contractedFeedinCapacity_kW = pvPotential_kW;
                carportGC.liveConnectionMetaData.setCapacities_kW(0, contractedFeedinCapacity_kW, physicalCapacity_kW);
                carportGC.liveConnectionMetaData.setCapacitiesKnown(false, false, false);
                
                carportGC.parentNodeElectricID = dataParkingSpace.gridnode_id();

                carportGC.latitude = dataParkingSpace.latitude();		
                carportGC.longitude = dataParkingSpace.longitude();
                
                //Address
                carportGC.address = new Address();
                carportGC.address.setStreetName(dataParkingSpace.street());
                
                //CO
                ConnectionOwner COC = energyModel.addConnectionOwner(); // Create Connection owner company
                COC.energyModel = energyModel;
                COC.onCreate();
                    
                COC.actorID = "Parking space connection owner: " + dataParkingSpace.parking_id();
                COC.detailedCompany = false;
                COC.dataSharingAgreed = true;
                
                carportGC.owner = COC;
                carportGC.ownerID = COC.actorID;
                
                //Add to collections
                parkingSpace.containedGridConnections.add(carportGC);
                carportGC.connectedGISObjects.add(parkingSpace);
                carportGCList.add(carportGC);
                
                //Initialize pv potential
                carportGC.scenarioMetaData.pvPotential_kW = 0.0;
            }
            else{
                double physicalCapacity_kW = carportGC.liveConnectionMetaData.getPhysicalCapacity_kW() + pvPotential_kW;
                double contractedFeedinCapacity_kW = carportGC.liveConnectionMetaData.getContractedFeedinCapacity_kW() + pvPotential_kW;
                carportGC.liveConnectionMetaData.setCapacities_kW(0, contractedFeedinCapacity_kW, physicalCapacity_kW);
                
                        
                //Add to collections
                parkingSpace.containedGridConnections.add(carportGC);
                carportGC.connectedGISObjects.add(parkingSpace);
            }
            
            //Update pv potential of carport energy production site
            carportGC.scenarioMetaData.pvPotential_kW += pvPotential_kW;
        }
    }
}