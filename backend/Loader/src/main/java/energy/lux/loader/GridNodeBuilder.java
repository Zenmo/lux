package energy.lux.loader;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.actors.GridOperator;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_GridNodeProfileLoaderType;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.engine.optionlists.OL_ProfileUnits;
import energy.lux.engine.utils.GISUtil;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.DistrictHeatingNodeData;
import energy.lux.loader.datarecords.GridNodeData;
import energy.lux.loader.datarecords.SolarfarmData;
import energy.lux.loader.datarecords.WindfarmData;
import energy.lux.loader.datareader.DataReader;
public class GridNodeBuilder {

    public GridNodeBuilder() {
    }

    public void createGridOperator(LoaderProjectSettings project, EnergyModel energyModel) {
        GridOperator go = energyModel.add_pop_gridOperators();
        go.energyModel = energyModel;
        go.onCreate();
        go.p_actorID = project.grid_operator().toString();
        go.p_hasCongestionPricing = project.has_congestion_pricing();
    }

    public Set<String> f_createGridNodes(DataReader dataReader, LoaderProjectSettings projectSettings, EnergyAssetCreator energyAssetCreator, GISBuilder gisBuilder, EnergyModel energyModel) {
        Set<String> gridNodeIDsInScope = new HashSet<>();
        // Grid operator (for now only one in the area)
        GridOperator Grid_Operator = findFirst(energyModel.pop_gridOperators, p -> p.p_actorID.equals(projectSettings.grid_operator().toString()));
        f_createElectricityGridNodes(dataReader, projectSettings, energyAssetCreator, gisBuilder, energyModel, Grid_Operator, gridNodeIDsInScope);
        f_createHeatGridNodes(dataReader, gisBuilder, energyModel, Grid_Operator, gridNodeIDsInScope);
        return gridNodeIDsInScope;
    }

    protected void f_createElectricityGridNodes(DataReader dataReader, LoaderProjectSettings projectSettings, EnergyAssetCreator energyAssetCreator, GISBuilder gisBuilder, EnergyModel energyModel, GridOperator Grid_Operator, Set<String> gridNodeIDsInScope) {
        for (GridNodeData GN_data : dataReader.c_gridNode_data) {
            //    if no scope selected, or if node has 'all scopes' in input file or if the node specific scope is selected (exists in the arrayList)       
            if(f_isGridNodeInSubScope(GN_data, projectSettings)){ 
                if (GN_data.status()) {
                    // Same id as a grid node already loaded: only an extra location (GIS object) of that grid node
                    GridNode loadedGN = findFirst(energyModel.pop_gridNodes, GN -> GN_data.gridnode_id().equals(GN.p_gridNodeID));
                    if (loadedGN != null) {
                        f_createGridNodeGISObject(loadedGN, GN_data.latitude(), GN_data.longitude(), f_overrideGridNodePolygonString(loadedGN, GN_data.latitude(), GN_data.longitude()), GN_data.show_on_map(), gisBuilder, energyModel);
                        continue;
                    }

                    GridNode GN = energyModel.add_pop_gridNodes();
                    GN.energyModel = energyModel;
                    GN.onCreate();
                    GN.p_gridNodeID = GN_data.gridnode_id();
                    gridNodeIDsInScope.add(GN.p_gridNodeID);
                    
                    // Check whether transformer capacity is known or estimated
                    GN.p_capacity_kW = GN_data.capacity_kw();
                    GN.p_originalCapacity_kW = GN.p_capacity_kW;	
                    GN.p_realCapacityAvailable = GN_data.is_capacity_available();

                    // Basic GN information
                    //GN.p_nodeStatus = GN_data.status();
                    GN.p_description = GN_data.description();
                    
                    // Connect
                    GN.p_parentNodeID = GN_data.parent_node_id(); // Needs to be manually defined in the excel file of the nodes!
                    GN.p_ownerGridOperator = Grid_Operator;
                    
                    //Define node type
                    GN.p_nodeType = GN_data.type();
                    switch (GN_data.type()) {
                        case LVLV:
                        case MVLV:
                        case SUBMV:
                        case MVMV:
                        case HVMV:
                        case HVHV:
                            GN.p_energyCarrier = OL_EnergyCarriers.ELECTRICITY;
                            break;
                        default:
                            throw new RuntimeException("There is a GridNode in your input file with an incorrect node type");
                    }
                    
                    //Define GN location and optional map marker
                    f_placeGridNode(GN, GN_data.latitude(), GN_data.longitude(), GN_data.show_on_map(), gisBuilder, energyModel);

                    //Grid operator nodes
                    Grid_Operator.c_electricityGridNodes.add(GN);
                    
                    //GridNode service area
                    GN.p_serviceAreaGisRegionString = GN_data.service_area_polygon();
                    
                    //GridNode profile
                    if(GN_data.profile_data_kWh() != null && GN_data.gridNodeProfileLoaderType() != OL_GridNodeProfileLoaderType.NO_PROFILE){
                        f_addGridNodeProfile(GN, GN_data, energyAssetCreator, dataReader, energyModel);
                    }
                }
            }
        }
    }

    protected void f_createHeatGridNodes(DataReader dataReader, GISBuilder gisBuilder, EnergyModel energyModel, GridOperator Grid_Operator, Set<String> gridNodeIDsInScope) {
        for (DistrictHeatingNodeData DHN_data : dataReader.c_districtHeatingNode_data) {
            if (DHN_data.status()) {
                // Same id as a grid node already loaded: only an extra location (GIS object) of that grid node
                GridNode loadedGN = findFirst(energyModel.pop_gridNodes, GN -> DHN_data.gridnode_id().equals(GN.p_gridNodeID));
                if (loadedGN != null) {
                    f_createGridNodeGISObject(loadedGN, DHN_data.latitude(), DHN_data.longitude(), f_overrideGridNodePolygonString(loadedGN, DHN_data.latitude(), DHN_data.longitude()), DHN_data.show_on_map(), gisBuilder, energyModel);
                    continue;
                }

                GridNode GN = energyModel.add_pop_gridNodes();
                GN.energyModel = energyModel;
                GN.onCreate();
                GN.p_gridNodeID = DHN_data.gridnode_id();
                gridNodeIDsInScope.add(GN.p_gridNodeID);

                // Check whether capacity is known or estimated
                GN.p_capacity_kW = DHN_data.capacity_kw();
                GN.p_originalCapacity_kW = GN.p_capacity_kW;
                GN.p_realCapacityAvailable = false;

                // Basic GN information
                GN.p_description = DHN_data.description();

                // Connect
                GN.p_parentNodeID = DHN_data.parent_node_id();
                GN.p_ownerGridOperator = Grid_Operator;

                // Define node type
                if (DHN_data.type() == null) {
                    throw new RuntimeException("There is a DistrictHeatingNode in your input file with an incorrect node type");
                }
                GN.p_heatNodeType = DHN_data.type();
                GN.p_energyCarrier = OL_EnergyCarriers.HEAT;
                if (GN.p_heatNodeType == OL_HeatNodeType.DISTRIBUTION) {
                    GN.p_heatLossFactorDistribution_kW =
                            energyModel.avgc_data != null
                                    ? energyModel.avgc_data.heatLossFactorDistribution_kW()
                                    : 0.0;
                } else if (GN.p_heatNodeType == OL_HeatNodeType.TRANSPORT) {
                    GN.p_heatLossFactorTransport_kWpm =
                            energyModel.avgc_data != null
                                    ? energyModel.avgc_data.heatLossFactorTransport_kWpm()
                                    : 0.0;
                }

                // Define GN location and optional map marker
                f_placeGridNode(GN, DHN_data.latitude(), DHN_data.longitude(), DHN_data.show_on_map(), gisBuilder, energyModel);

                // Grid operator nodes
                Grid_Operator.c_heatGridNodes.add(GN);
            }
        }
    }

    /**
     * Stores coordinates on {@code GN} for engine physics and heat-loss distance calculations,
     * creates its {@code GIS_Object}, and records whether it should be shown on the map.
     */
    protected void f_placeGridNode(
            GridNode GN,
            double latitude,
            double longitude,
            Boolean showOnMap,
            GISBuilder gisBuilder,
            EnergyModel energyModel) {
        GN.p_latitude = latitude;
        GN.p_longitude = longitude;
        GN.setLatLon(latitude, longitude);
        GN.gisObject = f_createGridNodeGISObject(GN, latitude, longitude, f_overrideGridNodePolygonString(GN), showOnMap, gisBuilder, energyModel);
    }

    protected GIS_Object f_createGridNodeGISObject(
            GridNode GN,
            double latitude,
            double longitude,
            String polygonString,
            Boolean showOnMap,
            GISBuilder gisBuilder,
            EnergyModel energyModel) {
        GIS_Object gisObject = gisBuilder.f_createGISObject(
                GN.p_gridNodeID, latitude, longitude, polygonString, OL_GISObjectType.GRIDNODE, energyModel);
        if (showOnMap != null) {
            gisObject.p_showOnMap = showOnMap;
        }
        gisObject.containedGridNodes.add(GN);
        return gisObject;
    }

    protected GridOperator findGridOperator(LoaderProjectSettings project, EnergyModel energyModel) {
        return energyModel.pop_gridOperators.stream()
                .filter(p -> p.p_actorID.equals(project.grid_operator().toString()))
                .findFirst().orElse(null);
    }

    public static boolean f_isGridNodeInSubScope(GridNodeData GNdata, LoaderProjectSettings projectSettings){ 
        return  projectSettings.subscopesToSimulate() == null || 
                projectSettings.subscopesToSimulate().isEmpty() || 
                GNdata.subscope() == null || 
                projectSettings.subscopesToSimulate().indexOf(GNdata.subscope()) > -1 ; 
    }

    private String f_overrideGridNodePolygonString(GridNode GN){
        return f_overrideGridNodePolygonString(GN, GN.p_latitude, GN.p_longitude);
    }

    /** Map shape of a grid node at this position. Default none; override for custom shapes, e.g. with f_createGridNodePolygonString. */
    protected String f_overrideGridNodePolygonString(GridNode GN, double latitude, double longitude){
        return null;
    }

    protected String f_createGridNodePolygonString(GridNode GN){
        return f_createGridNodePolygonString(GN, GN.p_latitude, GN.p_longitude);
    }

    /** The shape of grid node GN (by its type) around the given position. */
    protected String f_createGridNodePolygonString(GridNode GN, double latitude, double longitude){
        double[] GNPolygonTokens;
        if (GN.p_heatNodeType != null) {
            switch (GN.p_heatNodeType) {
                case DISTRIBUTION:
                    GNPolygonTokens = GISUtil.calculateCircleCoordinates(latitude, longitude, 250.0);
                    break;
                case TRANSPORT:
                    GNPolygonTokens = GISUtil.calculateCircleCoordinates(latitude, longitude, 500.0);
                    break;
                case ROOT:
                    GNPolygonTokens = GISUtil.calculateCircleCoordinates(latitude, longitude, 1000.0);
                    break;
                default:
                    throw new RuntimeException("Unnsupported heat GRIDNODE found for creating a polygon.");
            }
        } else {
            switch( GN.p_nodeType ) {
                case LVLV:
                    GNPolygonTokens = GISUtil.calculateTriangleCoordinates(latitude, longitude, 150.0);
                    break;
                case MVLV:
                    GNPolygonTokens = GISUtil.calculateTriangleCoordinates(latitude, longitude, 250.0);
                    break;
                case SUBMV:
                    GNPolygonTokens = GISUtil.calculateTriangleCoordinates(latitude, longitude, 1.0);
                    break;
                case MVMV:
                    GNPolygonTokens = GISUtil.calculateDiamondCoordinates(latitude, longitude, 400.0);
                    break;
                case HVMV:
                    GNPolygonTokens = GISUtil.calculateDiamondCoordinates(latitude, longitude, 900.0);
                    break;
                case HVHV:
                    GNPolygonTokens = GISUtil.calculateDiamondCoordinates(latitude, longitude, 1600.0);
                    break;
                default:
                    throw new RuntimeException("Unnsupported GRIDNODE found for creating a polygon.");
            }
        }

        String GNPolygonString = "POLYGON ((";

        for (int i=0; i < GNPolygonTokens.length ; i+=2){
            if(i > 0){
                GNPolygonString += ",";
            }
            GNPolygonString += GNPolygonTokens[i+1];
            GNPolygonString += ",";
            GNPolygonString += GNPolygonTokens[i];
        }

        return GNPolygonString;
    }


    protected void f_addGridNodeProfile(GridNode GN, GridNodeData GNData, EnergyAssetCreator energyAssetCreator, DataReader dataReader, EnergyModel energyModel){
        if(GNData.gridnode_profile_timestep_hr() == null){
            throw new RuntimeException("Trying to load in a gridnode profile, without specifying the timestep of the data");
        }
        else if(GNData.gridnode_profile_timestep_hr() < energyModel.p_timeParameters.getTimeStep_h()){
            throw new RuntimeException("Trying to loadin gridnode profile timestep data with smaller resolution (" + GNData.gridnode_profile_timestep_hr() + ") than simulation model time steps (" + energyModel.p_timeParameters.getTimeStep_h() + "): This is not supported by the preprocessing yet!");
        }

        double profileTimestep_hr = GNData.gridnode_profile_timestep_hr();
        double modelToProfileStepsRatio = profileTimestep_hr / energyModel.p_timeParameters.getTimeStep_h();

        int roundedModelToProfileStepsRatio = (int) Math.round(modelToProfileStepsRatio);

        // Check: ratio must be integer
        if (Math.abs(modelToProfileStepsRatio - roundedModelToProfileStepsRatio) > 1e-9) {
            throw new RuntimeException("Profile timestep (" + profileTimestep_hr + ") is not an integer multiple of model timestep (" + energyModel.p_timeParameters.getTimeStep_h() + ")");
        }

        double[] profile_data_kWh = GNData.profile_data_kWh();
        double[] a_yearlyElectricityDelivery_kWh = new double[profile_data_kWh.length * roundedModelToProfileStepsRatio];
        double[] a_yearlyElectricityFeedin_kWh = new double[profile_data_kWh.length * roundedModelToProfileStepsRatio];

        double maxFeedin_kWh = 0;
        int idx = 0;
        for (double dataStep_kWh : profile_data_kWh) {

            // Energy per model timestep
            double stepEnergy_kWh = dataStep_kWh * (energyModel.p_timeParameters.getTimeStep_h() / profileTimestep_hr);

            for (int i = 0; i < roundedModelToProfileStepsRatio; i++) {
                double currentFeedin_kWh;
                double currentDelivery_kWh;

                if (stepEnergy_kWh >= 0) {
                    currentDelivery_kWh = stepEnergy_kWh;
                    currentFeedin_kWh = 0;
                }
                else {
                    currentDelivery_kWh = 0;
                    currentFeedin_kWh = -stepEnergy_kWh;
                    if (currentFeedin_kWh > maxFeedin_kWh) {
                        maxFeedin_kWh = currentFeedin_kWh;
                    }
                }
                a_yearlyElectricityDelivery_kWh[idx] = currentDelivery_kWh;
                a_yearlyElectricityFeedin_kWh[idx]   = currentFeedin_kWh;

                idx++;
            }
        }

        GN.p_profileType = GNData.gridNodeProfileLoaderType();

        switch (GN.p_profileType) {
            case NET_LOAD_ON_VIRTUAL_GC -> {
                GridConnection GC_GridNode_profile = f_createGridNodeProfileGC(GN, energyModel);
                energyAssetCreator.f_createPreprocessedElectricityProfile_PV(GC_GridNode_profile, a_yearlyElectricityDelivery_kWh, a_yearlyElectricityFeedin_kWh, a_yearlyElectricityFeedin_kWh, null, null, energyModel);
                if (maxFeedin_kWh > 0){
                    double pvPower_kW = 2.5 * (maxFeedin_kWh/energyModel.p_timeParameters.getTimeStep_h()); // Estimation needed for pv power
                    energyAssetCreator.f_createCustomPVAsset(GC_GridNode_profile, a_yearlyElectricityFeedin_kWh, pvPower_kW, energyModel);
                }
            }
            case PREPROCESSED_LOAD_ON_VIRTUAL_GC -> {
                GridConnection GC_GridNode_profile = f_createGridNodeProfileGC(GN, energyModel);
                Double pvPower_kW = f_getGNTotalPV_kWp(GN, dataReader);
                boolean isPvPowerKnownAndPositive = pvPower_kW != null && pvPower_kW != 0;
                if (!isPvPowerKnownAndPositive && maxFeedin_kWh <= 0) {
                    energyAssetCreator.f_createPreprocessedElectricityProfile_PV(GC_GridNode_profile, a_yearlyElectricityDelivery_kWh, null, null, null, null, energyModel);
                }
                else {
                    if (!isPvPowerKnownAndPositive) {
                        pvPower_kW = 2.5 * (maxFeedin_kWh/energyModel.p_timeParameters.getTimeStep_h()); // Estimation needed for pv power
                        System.out.println("PV Power has been estimated!");
                    }
                    else if (maxFeedin_kWh > 4*pvPower_kW){
                        throw new RuntimeException("Max feed-in of grid node profile is higher than Excel building/solarfarm data!");
                    }
                    energyAssetCreator.f_createPreprocessedElectricityProfile_PV(GC_GridNode_profile, a_yearlyElectricityDelivery_kWh, a_yearlyElectricityFeedin_kWh, null, pvPower_kW, null, energyModel);
                    energyAssetCreator.f_addPVProductionAsset(GC_GridNode_profile, "Total current Solar on GridNode", pvPower_kW, OL_PVOrientation.SOUTH, energyModel);
                }
            }
            case PREPROCESSED_LOAD_DISTRIBUTED_OVER_GCS -> {
                Double pvPower_kW = f_getGNTotalPV_kWp(GN, dataReader);
                boolean isPvPowerKnownAndPositive = pvPower_kW != null && pvPower_kW != 0;
                if (!isPvPowerKnownAndPositive && maxFeedin_kWh > 0) {
                    throw new RuntimeException("Grid node profile contains feed-in but no PV power is found in Building_data for PREPROCESSED_LOAD_DISTRIBUTED_OVER_GCS. This is not allowed.");
                }
                if (isPvPowerKnownAndPositive && maxFeedin_kWh > 4*pvPower_kW){
                    throw new RuntimeException("Max feed-in of grid node profile is higher than Excel building/solarfarm data!");
                }
                boolean hasBuildingsBelow = findFirst(dataReader.c_houseBuilding_data, house -> GN.p_gridNodeID.equals(house.gridnode_id())) != null
                        || findFirst(dataReader.c_companyBuilding_data, company -> GN.p_gridNodeID.equals(company.gridnode_id())) != null;
                if (hasBuildingsBelow) {
                    double[] a_yearlyElectricityConsumption_kWh = energyAssetCreator.f_getPreprocessedElectricityConsumption_kWh(a_yearlyElectricityDelivery_kWh, a_yearlyElectricityFeedin_kWh, null, pvPower_kW, energyModel);
                    f_distributeGridNodeProfile(GN, a_yearlyElectricityConsumption_kWh, dataReader, energyModel);
                }
                else {
                    GridConnection GC_GridNode_profile = f_createGridNodeProfileGC(GN, energyModel);
                    energyAssetCreator.f_createPreprocessedElectricityProfile_PV(GC_GridNode_profile, a_yearlyElectricityDelivery_kWh, a_yearlyElectricityFeedin_kWh, null, pvPower_kW, null, energyModel);
                }
            }
        }
    }

    //Create gridconnection where the profile is attached to
    protected GridConnection f_createGridNodeProfileGC(GridNode GN, EnergyModel energyModel){
        GridConnection GC_GridNode_profile = energyModel.add_pop_gridConnections();
        GC_GridNode_profile.energyModel = energyModel;
        GC_GridNode_profile.onCreate();   // registers into c_gridConnections; without it attaching the profile fails

        //Set GC id
        GC_GridNode_profile.p_gridConnectionID = "GridNode " + GN.p_gridNodeID + " profile GC";

        //Set gridnode as parent
        GC_GridNode_profile.p_parentNodeElectricID = GN.p_gridNodeID;

        //Set capacity same as gridnode
        GC_GridNode_profile.v_liveConnectionMetaData.setCapacities_kW(GN.p_capacity_kW, GN.p_capacity_kW, GN.p_capacity_kW);
        GC_GridNode_profile.v_liveConnectionMetaData.setCapacitiesKnown(false, false, false);

        //Set lat lon same as gridnode
        GC_GridNode_profile.p_latitude = GN.p_latitude; // Get latitude of first building (only used to get nearest trafo)
        GC_GridNode_profile.p_longitude = GN.p_longitude; // Get longitude of first building (only used to get nearest trafo)

        return GC_GridNode_profile;
    }

    /**
     * Gives every house and company below the grid node a share of the consumption of its grid node profile, in
     * proportion to its own yearly consumption. Each share follows the pattern of the grid node profile over time.
     */
    protected void f_distributeGridNodeProfile(GridNode GN, double[] a_yearlyElectricityConsumption_kWh, DataReader dataReader, EnergyModel energyModel) {
        //The grid node profile consumption over time as a fraction of its yearly total: one profile for every building below the grid node
        double timeStep_h = energyModel.p_timeParameters.getTimeStep_h();
        double gridNodeProfileConsumption_kWh = Arrays.stream(a_yearlyElectricityConsumption_kWh).sum();
        if (gridNodeProfileConsumption_kWh <= 0) {
            throw new RuntimeException("Grid node " + GN.p_gridNodeID + " has no consumption in its grid node profile to spread over the buildings below it");
        }
        double[] timeAxis_h = new double[a_yearlyElectricityConsumption_kWh.length];
        double[] pattern_fr = new double[a_yearlyElectricityConsumption_kWh.length];
        for (int i = 0; i < a_yearlyElectricityConsumption_kWh.length; i++) {
            timeAxis_h[i] = i * timeStep_h;
            pattern_fr[i] = a_yearlyElectricityConsumption_kWh[i] / timeStep_h / gridNodeProfileConsumption_kWh;
        }
        String profilePointerID = "GridNode " + GN.p_gridNodeID + " measured electricity demand_fr";
        EngineProfileBuilder.f_createEngineProfile(energyModel, profilePointerID, timeAxis_h, pattern_fr, OL_ProfileUnits.YEARLYTOTALFRACTION);

        List<BuildingData> houses = dataReader.c_houseBuilding_data;
        List<BuildingData> companies = dataReader.c_companyBuilding_data;
        double buildingsConsumption_kWh = 0;
        for (BuildingData house : houses) {
            if (GN.p_gridNodeID.equals(house.gridnode_id())) {
                buildingsConsumption_kWh += f_getHouseConsumption_kWh(house, energyModel);
            }
        }
        Set<String> countedCompanies = new HashSet<>();
        for (BuildingData company : companies) {
            //A company can cover several building rows with the same address: it counts once, by its first row
            if (GN.p_gridNodeID.equals(company.gridnode_id()) && countedCompanies.add(company.address_id())) {
                buildingsConsumption_kWh += f_getCompanyConsumption_kWh(company, energyModel);
            }
        }
        if (buildingsConsumption_kWh <= 0) {
            throw new RuntimeException("The buildings below grid node " + GN.p_gridNodeID + " have no yearly electricity consumption to divide its grid node profile consumption by");
        }
        for (int i = 0; i < houses.size(); i++) {
            BuildingData house = houses.get(i);
            if (GN.p_gridNodeID.equals(house.gridnode_id())) {
                double share_kWh = gridNodeProfileConsumption_kWh * f_getHouseConsumption_kWh(house, energyModel) / buildingsConsumption_kWh;
                houses.set(i, house.toBuilder()
                        .electricity_consumption_kwhpa(share_kWh)
                        .consumption_profile_pointer_id(profilePointerID)
                        .build());
            }
        }
        Set<String> sharedCompanies = new HashSet<>();
        for (int i = 0; i < companies.size(); i++) {
            BuildingData company = companies.get(i);
            if (GN.p_gridNodeID.equals(company.gridnode_id()) && sharedCompanies.add(company.address_id())) {
                //Every building row of the company gets the share of the whole company
                double share_kWh = gridNodeProfileConsumption_kWh * f_getCompanyConsumption_kWh(company, energyModel) / buildingsConsumption_kWh;
                for (int j = i; j < companies.size(); j++) {
                    if (Objects.equals(company.address_id(), companies.get(j).address_id())) {
                        companies.set(j, companies.get(j).toBuilder()
                                .electricity_consumption_kwhpa(share_kWh)
                                .consumption_profile_pointer_id(profilePointerID)
                                .build());
                    }
                }
            }
        }
    }

    //The yearly consumption of a house from its data, or else that of an average house
    protected double f_getHouseConsumption_kWh(BuildingData house, EnergyModel energyModel) {
        return house.electricity_consumption_kwhpa() != null ? house.electricity_consumption_kwhpa() : energyModel.avgc_data.avgHouseElectricityConsumption_kWh_yr();
    }

    //The yearly consumption of a company from its data, or else that of an average company of its floor surface
    protected double f_getCompanyConsumption_kWh(BuildingData company, EnergyModel energyModel) {
        if (company.electricity_consumption_kwhpa() != null) {
            return company.electricity_consumption_kwhpa();
        }
        double floorSurface_m2 = company.address_floor_surface_m2() != null ? company.address_floor_surface_m2() : 0;
        return floorSurface_m2 * energyModel.avgc_data.avgCompanyElectricityConsumption_kWhpm2();
    }

    protected Double f_getGNTotalPV_kWp(GridNode GN, DataReader dataReader){
        //Function to get the total PV nominal power under grid node
        Double totalPVPower_kW = null;

        for (BuildingData house : dataReader.c_houseBuilding_data){
            if(house.pv_installed_kwp() != null && house.gridnode_id() != null && house.gridnode_id().equals(GN.p_gridNodeID)) {
                if (totalPVPower_kW == null){
                    totalPVPower_kW = 0.0;
                }
                totalPVPower_kW += house.pv_installed_kwp();
            }
        }

        for (BuildingData company : dataReader.c_companyBuilding_data){
            if(company.pv_installed_kwp() != null && company.gridnode_id() != null && company.gridnode_id().equals(GN.p_gridNodeID)) {
                if (totalPVPower_kW == null){
                    totalPVPower_kW = 0.0;
                }
                totalPVPower_kW += company.pv_installed_kwp();
            }
        }

        for (SolarfarmData solarfarm : dataReader.c_solarfarm_data){
            if(solarfarm.initially_active() && solarfarm.capacity_electric_kw() > 0 && solarfarm.gridnode_id() != null && solarfarm.gridnode_id().equals(GN.p_gridNodeID)) {
                if (totalPVPower_kW == null){
                    totalPVPower_kW = 0.0;
                }
                totalPVPower_kW += solarfarm.capacity_electric_kw();
            }
        }

        for (WindfarmData windpark : dataReader.c_windfarm_data){
            if(windpark.initially_active() && windpark.capacity_electric_kw() > 0 && windpark.gridnode_id() != null && windpark.gridnode_id().equals(GN.p_gridNodeID)) {
                throw new RuntimeException("Windfarm found for grid node that is going to contain preprocessed profile data -> not allowed/supported yet.");
            }
        }

        return totalPVPower_kW;
    }
}
