package energy.lux.loader.gridconnectionbuilders;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.*;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.loader.EnergyAssetCreator;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.datarecords.*;
import java.util.*;

public class ChargingStationBuilder {

    public ChargingStationBuilder() {
    }

    /** f_createChargingStations (Functions.java:1645). CS1 is the single active charger; GIS stripped. */
    public void f_createChargingStations(List<ChargingstationData> c_chargingstation_data, List<ChargerProfileData> c_chargerProfiles_data, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, GISBuilder gisBuilder, LoaderRandom random, J_AVGC_data avgc_data) {
        int laadpaal_nr = 1;
        for (ChargingstationData dataChargingStation : c_chargingstation_data) {
            GCPublicCharger chargingStation = energyModel.add_PublicChargers();
            chargingStation.energyModel = energyModel;
            chargingStation.onCreate();
            chargingStation.p_gridConnectionID = dataChargingStation.gc_id();
            chargingStation.p_ownerID = dataChargingStation.owner_id();
            if (dataChargingStation.owner_id() == null) {
                chargingStation.p_ownerID = "Publiek laadpunt " + laadpaal_nr;
                laadpaal_nr++;
            }
            ConnectionOwner owner = energyModel.add_pop_connectionOwners();
            owner.energyModel = energyModel;
            owner.onCreate();
            owner.p_actorID = chargingStation.p_ownerID;
            owner.b_dataSharingAgreed = true;
            chargingStation.p_owner = owner;
            chargingStation.p_address = new J_Address(dataChargingStation.streetname(), dataChargingStation.house_number(),
                    dataChargingStation.house_letter(), dataChargingStation.house_addition(),
                    dataChargingStation.postalcode(), dataChargingStation.city());
            if (dataChargingStation.connection_capacity_kw() != null) {
                double connectionCapacity_kW = dataChargingStation.connection_capacity_kw();
                chargingStation.v_liveConnectionMetaData.setCapacities_kW(connectionCapacity_kW, connectionCapacity_kW, connectionCapacity_kW);
                chargingStation.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);
            }
            chargingStation.p_parentNodeElectricID = dataChargingStation.gridnode_id();
            chargingStation.v_isActive = dataChargingStation.initially_active();

            chargingStation.p_latitude = dataChargingStation.latitude();
            chargingStation.p_longitude = dataChargingStation.longitude();
            chargingStation.setLatLon(chargingStation.p_latitude, chargingStation.p_longitude);

            double numberOfSockets = dataChargingStation.number_of_sockets() != null ? dataChargingStation.number_of_sockets() : avgc_data.defaultNrOfSocketsPerCharger();
            double maxPowerPerSocket_kW = dataChargingStation.power_per_socket_kw() != null ? dataChargingStation.power_per_socket_kw() : avgc_data.avgEVMaxChargePowerCar_kW();

            // V1G/V2G capability is hardcoded true in the source (the randomTrue draws are commented out).
            boolean V1GCapable = true;
            boolean V2GCapable = true;
            chargingStation.f_setChargePoint(new J_ChargePoint(V1GCapable, V2GCapable, maxPowerPerSocket_kW));
            chargingStation.f_setChargingManagement(new J_ChargingManagementSimple(chargingStation, energyModel.p_timeParameters));

            if (dataChargingStation.uses_charging_sessions()) {
                if (!c_chargerProfiles_data.isEmpty() || !energyModel.c_chargerProfiles.isEmpty()) {
                    int sessionSocketNr = 0;
                    List<J_ChargingSessionData> chargerProfile = f_getChargerProfile(c_chargerProfiles_data, energyModel, random, avgc_data);
                    for (int i = 0; i < numberOfSockets; i++) {
                        if (i != 0 && numberOfSockets % i == 0) {      // double-modulo re-draw quirk (bug-for-bug)
                            chargerProfile = f_getChargerProfile(c_chargerProfiles_data, energyModel, random, avgc_data);
                            sessionSocketNr = 0;
                        }
                        new J_EAChargingSession(chargingStation, chargerProfile, sessionSocketNr, energyModel.p_timeParameters);
                        sessionSocketNr++;
                    }
                } 
                else {
                    throw new RuntimeException("Trying to loadin charging stations that use charging sessions, without loading in the charging session profiles.");
                }
            } else {
                for (int k = 0; k < numberOfSockets * avgc_data.defaultNrOfVehiclesPerChargerSocket(); k++) {
                    energyAssetCreator.f_addElectricVehicle(chargingStation, dataChargingStation.vehicle_type(), true, 0, maxPowerPerSocket_kW, energyModel, avgc_data);
                }
            }
            //Get polygonString for GIS object: the shape from the data, else the one the project gives (by default none)	
            String polygonString = dataChargingStation.polygon();
            if (polygonString == null || polygonString.equals("")) {
                polygonString = f_overrideChargerPolygonString(dataChargingStation);	
            }

            //Create EA GIS object (building) for the charging centre
            GIS_Object gisObject = gisBuilder.f_createGISObject( dataChargingStation.gc_name(), dataChargingStation.latitude(), dataChargingStation.longitude(), polygonString, OL_GISObjectType.CHARGER, energyModel);
            
            //Add to collections
            gisObject.c_containedGridConnections.add(chargingStation);
            chargingStation.c_connectedGISObjects.add(gisObject);
            
            //Style GIS object (to be removed)
            gisObject.p_defaultFillColor = null;
            gisObject.p_defaultLineColor = null;
            gisObject.p_defaultLineWidth = 1.0;
        }
    }

    /** f_getChargerProfile (Functions.java:3232). uniform_discr pool pick WITH removal (branch A) or shared
     *  reference (branch B). The pool {@code db.c_chargerProfiles_data} is mutated by removal. */
    public List<J_ChargingSessionData> f_getChargerProfile(List<ChargerProfileData> c_chargerProfiles_data, EnergyModel energyModel, LoaderRandom random, J_AVGC_data avgc_data) {
        List<J_ChargingSessionData> chargerProfile;
        if (c_chargerProfiles_data.size() > 0) {
            chargerProfile = f_createNewChargerProfile(random.removeRandom(c_chargerProfiles_data), random, avgc_data);
            energyModel.c_chargerProfiles.add(chargerProfile);
        } else {
            chargerProfile = random.getRandom(energyModel.c_chargerProfiles);
        }
        return chargerProfile;
    }

    /** f_createNewChargerProfile (Functions.java:3219): one J_ChargingSessionData per session-string. */
    public List<J_ChargingSessionData> f_createNewChargerProfile(ChargerProfileData chargerProfileData, LoaderRandom random, J_AVGC_data avgc_data) {
        List<String> chargerProfileDataValues = chargerProfileData.valuesList();
        List<J_ChargingSessionData> chargerProfile = new ArrayList<>();
        for (int i = 0; i < chargerProfileDataValues.size(); i++) {
            chargerProfile.add(f_createChargingSession(chargerProfileDataValues.get(i), random, avgc_data));
        }
        return chargerProfile;
    }

    /** f_createChargingSession (Functions.java:3200): decode 7 slash fields (field[4] unused), cap the demand,
     *  and draw the per-session V2G capability. */
    public J_ChargingSessionData f_createChargingSession(String chargingSessionData, LoaderRandom random, J_AVGC_data avgc_data) {
        String[] chargingSessionInfo = chargingSessionData.split("/");
        double startIndex = Double.parseDouble(chargingSessionInfo[0]);
        double endIndex = Double.parseDouble(chargingSessionInfo[1]);
        double chargingDemand_kWh = Double.parseDouble(chargingSessionInfo[2]);
        double batteryCap_kWh = Double.parseDouble(chargingSessionInfo[3]);
        double chargingPower_kW = Double.parseDouble(chargingSessionInfo[5]);
        int socket = Integer.parseInt(chargingSessionInfo[6]);
        boolean isV2GCapable = random.randomTrue(avgc_data.v2gProbability());
        double timeStep_h = 0.25;
        // Cap charging demand to what is actually possible: power * (charge interval in quarter-hours) * 0.25 h.
        chargingDemand_kWh = Math.min(chargingPower_kW * (endIndex - startIndex) * 0.25, chargingDemand_kWh);
        return new J_ChargingSessionData(startIndex, endIndex, chargingDemand_kWh, batteryCap_kWh, chargingPower_kW, socket, isV2GCapable, timeStep_h);
    }

    /**
     * The shape a project gives a charging station that has none in its data. By default there is none, and
     * the map draws the charging station itself around its position. A project that wants its own shapes
     * passes its own charging station builder to the loader and overrides this function, for example by
     * returning f_createChargerPolygon(latitude, longitude).
     */
    protected String f_overrideChargerPolygonString(ChargingstationData dataChargingStation){
        return null;
    }

    protected String f_createChargerPolygon(double lat, double lon){
        //Create shape coords and polygon string, that matches output of QGIS: Polygon(lon,lat,lon,lat, etc.)
        int nb_points = 6;
        String chargerPolygon = "POLYGON ((";

        for (int i=0; i < nb_points ; i++){
            if(i > 0){
                chargerPolygon += ",";
            }
            double size = 0.00004;
            chargerPolygon += 1.64 * size * Math.sin( i * ( 2 * Math.PI ) / nb_points) + lon;
            chargerPolygon += ",";
            chargerPolygon += size * Math.cos( i * ( 2 * Math.PI ) / nb_points) + lat;
        }

        return chargerPolygon;
    }


}
