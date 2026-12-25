package energy.lux.engine.gridconnections;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.activitytrackers.*;
import energy.lux.engine.actors.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gis.GISBuilding;
import energy.lux.engine.gis.GISObject;
import energy.lux.engine.managementclasses.assetmanagements.I_AssetManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.*;
import energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements.*;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.*;
import energy.lux.engine.managementclasses.energymanagements.*;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.*;
import java.lang.reflect.*;
import java.util.*;
import org.apache.commons.lang3.tuple.Triple;

public class GridConnection extends Agent implements I_AssetOwner, I_EnergyData {

    // PHASE2 port-gap fix (recon: asset-helpers): AnyLogic's AOC.GridConnection.xml declares the
    // agent
    // implements I_AssetOwner; the extract_agents.py codemod dropped the `implements` clause. The
    // three
    // required methods (connectToEA:320, removeTheEA:436, isActive:867) are already present
    // with
    // matching signatures, so declaring it here is faithful and lets the loader do `new
    // EAProduction(gc,...)`.
    public EnergyModel energyModel;
    public AgentLink connections = new AgentLink();
    public double previousPowerElectricity_kW = 0;
    public double currentEnergyCurtailed_kW;
    public double currentPrimaryEnergyProductionHeatpumps_kW;
    // Heat balance of previous timestep
    public double previousPowerHeat_kW = 0;
    public boolean hasQuarterHourlyValues;
    public FlowsMap currentConsumptionFlowsMap_kW = new FlowsMap();
    public FlowsMap currentProductionFlowsMap_kW = new FlowsMap();
    public double currentPrimaryEnergyProduction_kW;
    public double currentFinalEnergyConsumption_kW;
    public FlowsMap currentBalanceFlowsMap_kW = new FlowsMap();
    public double batteryStoredEnergy_kWh;
    public RapidRunData rapidRunData;
    public LiveData liveData;
    public RapidRunData previousRunData = null;
    public AssetsMetaData liveAssetsMetaData = new AssetsMetaData(this);
    public ConnectionScenarioMetaData scenarioMetaData = new ConnectionScenarioMetaData(this);
    public ConnectionMetaData liveConnectionMetaData = new ConnectionMetaData(this);
    public ValueMap currentAssetFlowsMap_kW = new ValueMap(OL_AssetFlowCategories.class);
    public RapidRunData originalRapidRunData;
    public FlowsMap consumptionForHeatingFlowsMap_kW = new FlowsMap();
    public FlowsMap heatFromEnergyCarrierFlowsMap_kW = new FlowsMap();
    public ChargePoint chargePoint;
    // Is variable to be able to make it private, but functions as a parameter -> doesnt change during
    // rapid run.
    public I_EnergyManagement energyManagement;
    public String parentNodeElectricID;
    public String gridConnectionID;
    public String parentNodeHeatID;
    public EABuilding buildingThermalAsset;
    public String ownerID;
    public EAStorageElectric batteryAsset;
    public EAStorageHeat heatBuffer;
    public EAStorageGas gasBuffer;
    public ActivityTrackerCooking cookingTracker;
    public OL_GridConnectionInsulationLabel insulationLabel;
    public EAProfile domesticHotWaterAsset;
    public double longitude;
    public double latitude;
    public double floorSurfaceArea_m2;
    public ConnectionOwner owner;
    public double roofSurfaceArea_m2;
    public String purposeBAG;
    public int buildYear;
    public String annotation;
    // A Java class that contains all the relevant information about the grid connection address. The
    // class
    // contains a method .getAddress() which returns a formatted String of the address.
    public Address address;
    public GridNode parentNodeHeat;
    public GridNode parentNodeElectric;
    public boolean isActive = true;
    // PHASE2B port-gap fix: the AnyLogic GridConnection parameter isActive defaults to true
    // (GridConnection/Variables.xml:1006). The extractor dropped the default -> false, which made
    // initializePause() pause EVERY GC that does not explicitly set isActive (companies +
    // houses),
    // silently removing them from gridConnections and the balance loop. Production/charger/battery/
    // electrolyser creators still override this with isActive = initially_active().
    public OL_GridConnectionEnergyLabel energyLabel;
    public EAConversionAirConditioner airConditioner;
    public ArrayList<EA> energyAssets = new ArrayList<>();
    public ArrayList<EAStorage> storageAssets = new ArrayList<>();
    public ArrayList<EAConsumption> consumptionAssets = new ArrayList<>();
    public ArrayList<EAProduction> productionAssets = new ArrayList<>();
    public ArrayList<EAConversion> conversionAssets = new ArrayList<>();
    public ArrayList<I_Vehicle> vehicleAssets = new ArrayList<>();
    public ArrayList<EAFuelVehicle> petroleumFuelVehicles = new ArrayList<>();
    public ArrayList<ActivityTrackerTrips> tripTrackers = new ArrayList<>();
    public ArrayList<EAProfile> profileAssets = new ArrayList<>();
    public ArrayList<GISObject> connectedGISObjects = new ArrayList<>();
    public ArrayList<EAFuelVehicle> hydrogenVehicles = new ArrayList<>();
    public ArrayList<EnergyCoop> parentCoops = new ArrayList<>();
    public ArrayList<EAChargingSession> chargingSessions = new ArrayList<>();
    // A collection of assets that can deliver heat. This collection does not include the heat buffer
    // or
    // thermal building.
    public ArrayList<EAConversion> heatingAssets = new ArrayList<>();
    public ArrayList<EAElectricVehicle> electricVehicles = new ArrayList<>();
    public ArrayList<EAFlex> flexAssets = new ArrayList<>();
    public ArrayList<EAFixed> fixedAssets = new ArrayList<>();
    public ArrayList<EAFlexProfile> flexProfileAssets = new ArrayList<>();
    // ---- AdditionalClassCode ----
    public final String uid = UUID.randomUUID().toString();

    @Override
    public String toString() {
        String shortToString = super.toString();
        shortToString = shortToString.replace("root.main[0].energyModel.", "");
        return shortToString;
    }

    public OL_ResultScope getScope() {
        return OL_ResultScope.GRIDCONNECTION;
    }

    public RapidRunData getRapidRunData() {
        return rapidRunData;
    }

    public LiveData getLiveData() {
        return liveData;
    }

    public RapidRunData getPreviousRapidRunData() {
        return previousRunData;
    }

    // The name to show for this connection: its company name when it has one, otherwise its address.
    public String getDisplayName() {
        if (annotation != null && !annotation.isBlank()) {
            return annotation;
        }
        // A company that filled in the survey is known by its own name.
        if (owner != null && owner.detailedCompany && ownerID != null && !ownerID.isBlank()) {
            return ownerID;
        }
        String streetAddress = address != null ? address.getStreetAddress() : null;
        if (streetAddress != null) {
            return streetAddress;
        }
        // An asset without an address is known by the name of its own shape on the map.
        for (GISObject gisObject : connectedGISObjects) {
            boolean hasName = gisObject.annotation != null && !gisObject.annotation.isBlank();
            if (hasName && !(gisObject instanceof GISBuilding)) {
                return gisObject.annotation;
            }
        }
        return gridConnectionID;
    }

    public static void forceSetOwner(Agent agent, AgentArrayList population) throws Exception {
        Agent owner = population.getOwner();
        Field f = Agent.class.getDeclaredField("d");
        f.setAccessible(true);
        f.set(agent, owner);
        Field field = Agent.class.getDeclaredField("j");
        field.setAccessible(true);
        field.set(agent, population);
        /*Field c = Agent.class.getDeclaredField("c");
    traceln("Field c: %s", c);
    c.setAccessible(true);
    c.toString();*/
    }

    @Override
    public void onCreate() {
        super.onCreate();

        energyModel.gridConnections.add(this);

        liveData = new LiveData();
        liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.connectionMetaData = liveConnectionMetaData;
        liveData.assetsMetaData = liveAssetsMetaData;
    }

    // ---- Functions ----
    void connectToParents() {
        GridNode myParentNodeElectric =
                findFirst(energyModel.gridNodes, p -> p.gridNodeID.equals(parentNodeElectricID));
        if (myParentNodeElectric != null) {
            parentNodeElectric = myParentNodeElectric;
            myParentNodeElectric.connectToChild(this);
        }

        if (parentNodeHeatID != null) {
            connectToHeatGridNode();
        }

        if (owner == null) {
            owner = findFirst(energyModel.addedConnectionOwners, p -> p.actorID.equals(ownerID));
        }

        if (owner != null) {
            owner.connectToChild(this);
        }
    }

    void connectionMetering(TimeVariables timeVariables, boolean isRapidRun) {
        if (DoubleCompare.greaterThanZero(abs(currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.HEAT)))
                && parentNodeHeat == null) {
            // if (buildingThermalAsset == null || !buildingThermalAsset.hasHeatBuffer()) {
            traceln("heat consumption: %s kW", currentConsumptionFlowsMap_kW.get(OL_EnergyCarriers.HEAT));
            traceln("heat production: %s kW", currentProductionFlowsMap_kW.get(OL_EnergyCarriers.HEAT));
            traceln("Heat unbalance in gridConnection: " + gridConnectionID);
            // }
        }

        if (isRapidRun) {
            rapidRunDataLogging(timeVariables);
        } else {
            fillLiveDataSets(timeVariables);
        }
    }

    void operateFlexAssets(TimeVariables timeVariables) {
        if (energyManagement != null) {
            energyManagement.manageFlexAssets(timeVariables);
        }
    }

    public void calculateEnergyBalance(TimeVariables timeVariables, boolean isRapidRun) {
        previousPowerElectricity_kW = currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY);
        previousPowerHeat_kW = currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.HEAT);

        currentProductionFlowsMap_kW.clear();
        currentConsumptionFlowsMap_kW.clear();
        currentBalanceFlowsMap_kW.clear();
        currentAssetFlowsMap_kW.clear();

        heatFromEnergyCarrierFlowsMap_kW.clear();
        consumptionForHeatingFlowsMap_kW.clear();

        currentPrimaryEnergyProduction_kW = 0;
        currentFinalEnergyConsumption_kW = 0;

        currentEnergyCurtailed_kW = 0;
        currentPrimaryEnergyProductionHeatpumps_kW = 0;
        batteryStoredEnergy_kWh = 0;

        liveConnectionMetaData.updateGridCapacitySharingManager(timeVariables);

        vehicleAssets.forEach(vehicle -> getTripTracker(vehicle).manageActivities(vehicle, timeVariables, chargePoint));
        chargingSessions.forEach(chargingSession -> chargingSession.manageCurrentChargingSession(timeVariables, chargePoint, this));

        operateFixedAssets(timeVariables);
        operateFlexAssets(timeVariables);

        connectionMetering(timeVariables, isRapidRun);
    }

    void operateFixedAssets(TimeVariables timeVariables) {
        for (EAFixed ea : fixedAssets) {
            FlowPacket flowPacket = ea.updateAllFlows(timeVariables);
            addFlows(flowPacket, ea);
        }
    }

    public void resetStates(TimeVariables timeVariables) {
        currentProductionFlowsMap_kW.clear();
        currentConsumptionFlowsMap_kW.clear();
        currentBalanceFlowsMap_kW.clear();
        heatFromEnergyCarrierFlowsMap_kW.clear();
        consumptionForHeatingFlowsMap_kW.clear();
        // currentAssetFlowsMap_kW.clear(); // Why not this one?? (I'd have to check, but all these fm's
        // are reset at calculateEnergyBalance, so they possibly could all be removed, ~Luc 20/03/26)
        previousPowerElectricity_kW = 0;
        previousPowerHeat_kW = 0;

        rapidRunData.resetAccumulators(
                liveData.activeEnergyCarriers,
                liveData.activeConsumptionEnergyCarriers,
                // initializeAccumulators();
                liveData.activeProductionEnergyCarriers
        );
        // Reset specific variables/collections in specific GC types (GCProduction, GConversion, etc.)
        resetSpecificGCStates();
        // Reset other classes
        if (energyManagement != null) {
            energyManagement.storeStatesAndReset();
        }

        if (chargePoint != null) {
            chargePoint.storeStatesAndReset();
        }

        energyAssets.forEach(ea -> ea.storeStatesAndReset());

        vehicleAssets.forEach(vehicle -> {
            ActivityTrackerTrips tripTracker = getTripTracker(vehicle);
            tripTracker.storeStatesAndReset();
            tripTracker.setStartIndex(vehicle, timeVariables, getChargePoint());
        });

        if (cookingTracker != null) {
            cookingTracker.storeStatesAndReset();
        }
    }

    void setOperatingSwitches() {
        if (this instanceof GCDistrictHeating gc) {
            // Temporarily disabled while transfering to class-based energy assets!
            gc.setConfigurationBooleans();
        }
    }

    public void connectToEA(EA ea, TimeParameters timeParameters) {
        addEnergyCarriersAndAssetCategoriesFromEA(ea, timeParameters, energyModel.timeVariables);

        energyModel.energyAssets.add(ea);
        energyAssets.add(ea);
        // If EMS is present: set checked boolean to false. Also for fixed assets: (heating management
        // looks at those as well).
        if (energyManagement != null) {
            energyManagement.setChecked(false);
        }

        if (ea instanceof EAFixed eaFixed) {
            connectToEAFixed(eaFixed, timeParameters);
        } else if (ea instanceof EAFlex eaFlex) {
            connectToEAFlex(eaFlex, timeParameters);
        } else {
            throw new RuntimeException("Trying to connect an EA to a GC that is neither EAFixed or EAFlex!");
        }
    }

    public void initialize(TimeParameters timeParameters, TimeVariables timeVariables) {
        if (liveConnectionMetaData.getPhysicalCapacity_kW() < 0) {
            throw new RuntimeException(
                    "Exception: GridConnection " + gridConnectionID + " has negative physical connection capacity!"
            );
        } else if (liveConnectionMetaData.getContractedDeliveryCapacity_kW() < 0) {
            throw new RuntimeException(
                    "Exception: GridConnection " + gridConnectionID + " has negative contracted delivery capacity!"
            );
        } else if (liveConnectionMetaData.getContractedFeedinCapacity_kW() < 0) {
            throw new RuntimeException(
                    "Exception: GridConnection " + gridConnectionID + " has negative contracted feed in capacity!"
            );
        }
        if (isActive && liveConnectionMetaData.getPhysicalCapacity_kW() == 0) {
            traceln("Warning: GridConnection %s has a physical connection capacity of 0 kW.", gridConnectionID);
        }

        if (connectedGISObjects.size() > 0) {
            if (longitude == 0) {
                longitude = connectedGISObjects.get(0).longitude;
            }
            // Get longitude of first building (only used to get nearest trafo)
            ;
            if (latitude == 0) {
                latitude = connectedGISObjects.get(0).latitude;
            }
            // Get latitude of first building (only used to get nearest trafo)
            ;
            setLatLon(latitude, longitude);
            // If GC has no assigned trafo_id --> Assign to nearest trafo
            if (parentNodeElectricID == null) {
                // Set nearest agent as trafo (electricity nodes only: heat nodes with a parent are non-root too)
                GridNode nearestLowVoltageStation = getNearestAgent(findAll(energyModel.getNonRootGridNodes(),
                        GN -> GN.energyCarrier == OL_EnergyCarriers.ELECTRICITY));
                if (nearestLowVoltageStation != null) {
                    parentNodeElectricID = nearestLowVoltageStation.gridNodeID;
                }
            }
        }

        if (parentNodeElectricID == null) {
            parentNodeElectricID = findFirst(energyModel.gridNodes, GN -> GN.energyCarrier.equals(
                    OL_EnergyCarriers.ELECTRICITY
            )).gridNodeID;
            traceln(
                    "GridConnection %s wasn't assigned a GridNodeElectric! Using first gridNode Electric in gridNodes",
                    this
            );
        }

        connectToParents();
        if (parentNodeElectric == null) {
            traceln("GC: %s with id %s", this, gridConnectionID);
            traceln("GN id %s", parentNodeElectricID);
            throw new RuntimeException("Exception: GridConnection not connected to GridNodeElectric!");
        }

        setOperatingSwitches();
        // Initializing Live Data Class
        liveAssetsMetaData.updateActiveAssetData(new ArrayList<>(List.of(this)));
        liveData.createNewLiveDataSets(timeParameters, timeVariables);
    }

    public void addFlows(FlowPacket flowPacket, EA caller) {
        if (caller instanceof EAStorageElectric) {
            currentBalanceFlowsMap_kW.addFlow(
                    OL_EnergyCarriers.ELECTRICITY,
                    flowPacket.flowsMap.get(OL_EnergyCarriers.ELECTRICITY)
            );
            // Only allocate battery losses as consumption. Charging/discharging is neither production nor
            // consumption. Do we need an element in flowsmap indicating power into storage??
            currentConsumptionFlowsMap_kW.addFlow(OL_EnergyCarriers.ELECTRICITY, max(0, flowPacket.energyUse_kW));
            currentFinalEnergyConsumption_kW += max(0, flowPacket.energyUse_kW);
            batteryStoredEnergy_kWh += ((EAStorageElectric) caller).getCurrentStateOfCharge_kWh();
        } else {
            currentBalanceFlowsMap_kW.addFlows(flowPacket.flowsMap);
            for (OL_EnergyCarriers energyCarrier : flowPacket.flowsMap.keySet()) {
                double flow_kW = flowPacket.flowsMap.get(energyCarrier);
                if (flow_kW < 0) {
                    currentProductionFlowsMap_kW.addFlow(energyCarrier, -flow_kW);
                } else {
                    currentConsumptionFlowsMap_kW.addFlow(energyCarrier, flow_kW);
                }
            }
            currentPrimaryEnergyProduction_kW += max(0, -flowPacket.energyUse_kW);
            currentFinalEnergyConsumption_kW += max(0, flowPacket.energyUse_kW);
        }

        if (caller instanceof I_HeatingAsset heatingAsset) {
            heatFromEnergyCarrierFlowsMap_kW.addFlows(heatingAsset.getHeatFromEnergyCarrier_kW());
            consumptionForHeatingFlowsMap_kW.addFlows(heatingAsset.getConsumptionForHeating_kW());
        }

        if (caller instanceof EAConversionHeatPump) {
            currentPrimaryEnergyProductionHeatpumps_kW -= flowPacket.energyUse_kW;
        }

        currentAssetFlowsMap_kW.addFlows(flowPacket.assetFlowsMap);
    }

    public void removeTheEA(EA ea) {
        energyAssets.remove(ea);
        energyModel.energyAssets.remove(ea);
        // If EMS is present: set checked boolean to false. Also for fixed assets: (heating management
        // looks at those as well).
        if (energyManagement != null) {
            energyManagement.setChecked(false);
        }

        if (ea instanceof EAFixed eaFixed) {
            removeTheEAFixed(eaFixed);
        } else if (ea instanceof EAFlex eaFlex) {
            removeTheEAFlex(eaFlex);
        } else {
            throw new RuntimeException("Trying to remove an EA from a GC that is neither EAFixed or EAFlex!");
        }
    }

    void resetSpecificGCStates() {
        // to be overwritten by child GCs!
    }

    public void resetStatesAfterRapidRun() {
        // Reset specificGC states after rapid run
        resetSpecificGCStatesAfterRapidRun();
        // Restore other classes
        if (energyManagement != null) {
            energyManagement.restoreStates();
        }

        if (chargePoint != null) {
            chargePoint.restoreStates();
        }

        energyAssets.forEach(ea -> ea.restoreStates());

        tripTrackers.forEach(tripTracker -> tripTracker.restoreStates());

        if (cookingTracker != null) {
            cookingTracker.restoreStates();
        }
    }

    void resetSpecificGCStatesAfterRapidRun() {
        // to be overwritten by child GCs!
    }

    public void removeFlows(FlowPacket flowPacket, EA caller) {
        for (OL_EnergyCarriers energyCarrier : flowPacket.flowsMap.keySet()) {
            currentBalanceFlowsMap_kW.addFlow(energyCarrier, -flowPacket.flowsMap.get(energyCarrier));

            if (flowPacket.flowsMap.get(energyCarrier) < 0) {
                currentProductionFlowsMap_kW.addFlow(energyCarrier, flowPacket.flowsMap.get(energyCarrier));
            } else if (flowPacket.flowsMap.get(energyCarrier) > 0) {
                currentConsumptionFlowsMap_kW.addFlow(energyCarrier, -flowPacket.flowsMap.get(energyCarrier));
            }
        }

        if (caller instanceof EAStorageElectric) {
            // Only allocate battery losses as consumption. Charging/discharging is neither production nor
            // consumption. Do we need an element in flowsmap indicating power into storage??
            currentConsumptionFlowsMap_kW.addFlow(OL_EnergyCarriers.ELECTRICITY, max(0, flowPacket.energyUse_kW));
            currentFinalEnergyConsumption_kW += max(0, flowPacket.energyUse_kW);
        } else {
            double curtailment_kW = max(0, -flowPacket.energyUse_kW);
            double lostLoad_kW = max(0, flowPacket.energyUse_kW);
            currentEnergyCurtailed_kW += curtailment_kW;
            currentPrimaryEnergyProduction_kW -= curtailment_kW;
            currentFinalEnergyConsumption_kW -= lostLoad_kW;
        }

        if (caller instanceof EAConversionHeatPump) {
            currentPrimaryEnergyProductionHeatpumps_kW += flowPacket.energyUse_kW;
        }
        currentAssetFlowsMap_kW.removeFlows(flowPacket.assetFlowsMap);
        /*for(var assetFlowCategory : flowPacket.assetFlowsMap.keySet()) {
    	currentAssetFlowsMap_kW.addFlow(assetFlowCategory, -flowPacket.assetFlowsMap.get(assetFlowCategory));
    }*/
    }

    void fillLiveDataSets(TimeVariables timeVariables) {
        liveData.addTimeStep(
                timeVariables.getSimulationTime_h(),
                currentBalanceFlowsMap_kW,
                currentConsumptionFlowsMap_kW,
                currentProductionFlowsMap_kW,
                currentAssetFlowsMap_kW,
                currentPrimaryEnergyProduction_kW,
                currentFinalEnergyConsumption_kW,
                currentPrimaryEnergyProductionHeatpumps_kW,
                currentEnergyCurtailed_kW,
                batteryStoredEnergy_kWh,
                getCurrentInstalledBatteryCapacity_kWh()
        );
    }

    void rapidRunDataLogging(TimeVariables timeVariables) {
        rapidRunData.addTimeStep(
                currentBalanceFlowsMap_kW,
                currentConsumptionFlowsMap_kW,
                currentProductionFlowsMap_kW,
                heatFromEnergyCarrierFlowsMap_kW,
                consumptionForHeatingFlowsMap_kW,
                currentAssetFlowsMap_kW,
                currentPrimaryEnergyProduction_kW,
                currentFinalEnergyConsumption_kW,
                currentPrimaryEnergyProductionHeatpumps_kW,
                currentEnergyCurtailed_kW,
                batteryStoredEnergy_kWh / 1000,
                timeVariables
        );
    }

    public void setActive(boolean setActive, TimeParameters timeParameters, TimeVariables timeVariables) {
        if ((energyModel.pausedGridConnections.contains(this) && !setActive)
                || (!energyModel.pausedGridConnections.contains(this) && setActive)) {
            return;
        }

        if (!setActive) {
            energyModel.gridConnections.remove(this);
            energyModel.pausedGridConnections.add(this);
            // Set GIS Region visibility
            for (GISObject object : connectedGISObjects) {
                // gisRegion is the AnyLogic client-side drawing object; headless never creates one
                // (GIS geometry is served to the frontend from gisRegionCoordinates instead), so
                // visibility is a no-op here rather than an NPE.
                if (object.gisRegion != null) {
                    object.gisRegion.setVisible(false);
                }
            }

            for (EnergyCoop coop : parentCoops) {
                double coopContractDeliveryCapacity_kW =
                        coop.liveConnectionMetaData.getContractedDeliveryCapacity_kW();
                double coopContractFeedinCapacity_kW = coop.liveConnectionMetaData.getContractedFeedinCapacity_kW();
                coopContractDeliveryCapacity_kW -= liveConnectionMetaData.getContractedDeliveryCapacity_kW();
                coopContractFeedinCapacity_kW -= liveConnectionMetaData.getContractedFeedinCapacity_kW();
                double coopPhysicalCapacity_kW = max(coopContractDeliveryCapacity_kW, coopContractFeedinCapacity_kW);
                coop.liveConnectionMetaData.setCapacities_kW(
                        coopContractDeliveryCapacity_kW,
                        coopContractFeedinCapacity_kW,
                        coopPhysicalCapacity_kW
                );
            }
            // Is setting all of these to zero overkill?
            currentProductionFlowsMap_kW.clear();
            currentConsumptionFlowsMap_kW.clear();
            currentBalanceFlowsMap_kW.clear();
            currentAssetFlowsMap_kW.clear();
            heatFromEnergyCarrierFlowsMap_kW.clear();
            consumptionForHeatingFlowsMap_kW.clear();

            previousPowerElectricity_kW = 0;
            previousPowerHeat_kW = 0;

            currentEnergyCurtailed_kW = 0;
            currentPrimaryEnergyProductionHeatpumps_kW = 0;
            batteryStoredEnergy_kWh = 0;

            isActive = setActive;
        } else {
            // traceln("Activating gridConnection");
            energyModel.gridConnections.add(this);
            energyModel.pausedGridConnections.remove(this);
            // Set GIS Region visibility
            for (GISObject object : connectedGISObjects) {
                // gisRegion is the AnyLogic client-side drawing object; headless never creates one
                // (GIS geometry is served to the frontend from gisRegionCoordinates instead), so
                // visibility is a no-op here rather than an NPE.
                if (object.gisRegion != null) {
                    object.gisRegion.setVisible(true);
                }
            }
            // isActive must be true before calling updateActiveAssetData!
            isActive = setActive;
            liveAssetsMetaData.updateActiveAssetData(new ArrayList<>(List.of(this)));
            liveAssetsMetaData.activeAssetFlows.forEach(assetFlowCategory -> energyModel
                .getLiveData()
                .addAssetFlowCategory(assetFlowCategory, energyModel.isInitialized, timeParameters, timeVariables));
            liveAssetsMetaData.activeAssetFlows.forEach(assetFlowCategory -> parentCoops.forEach(coop -> coop
                .getLiveData()
                .addAssetFlowCategory(assetFlowCategory, energyModel.isInitialized, timeParameters, timeVariables)));

            for (EnergyCoop coop : parentCoops) {
                double coopContractDeliveryCapacity_kW =
                        coop.liveConnectionMetaData.getContractedDeliveryCapacity_kW();
                double coopContractFeedinCapacity_kW = coop.liveConnectionMetaData.getContractedFeedinCapacity_kW();
                coopContractDeliveryCapacity_kW += liveConnectionMetaData.getContractedDeliveryCapacity_kW();
                coopContractFeedinCapacity_kW += liveConnectionMetaData.getContractedFeedinCapacity_kW();
                double coopPhysicalCapacity_kW = max(coopContractDeliveryCapacity_kW, coopContractFeedinCapacity_kW);
                coop.liveConnectionMetaData.setCapacities_kW(
                        coopContractDeliveryCapacity_kW,
                        coopContractFeedinCapacity_kW,
                        coopPhysicalCapacity_kW
                );

                if (!liveConnectionMetaData.getContractedDeliveryCapacityKnown()) {
                    coop.liveConnectionMetaData.setContractedDeliveryCapacityKnown(false);
                }
                if (!liveConnectionMetaData.getContractedFeedinCapacityKnown()) {
                    coop.liveConnectionMetaData.setContractedFeedinCapacityKnown(false);
                }
            }
            // Fast forward time dependent energy assets (if present)
            chargingSessions.forEach(chargingSession -> chargingSession.fastForwardChargingSessions(timeVariables.getTime_h(), chargePoint));
            vehicleAssets.forEach(vehicle -> vehicle.setAvailability(true));
            restartTripTrackers(timeVariables);
            // Initialize datasets for all energy carriers and asset flow categories and clear all.
            liveData.createNewLiveDataSets(timeParameters, timeVariables);
        }
    }

    public void restartTripTrackers(TimeVariables timeVariables) {
        vehicleAssets.forEach(vehicle -> getTripTracker(vehicle).restartAt(vehicle, timeVariables, chargePoint));
    }

    // Every vehicle connected here has one: connectTripTracker gives a vehicle without a tracker a new one.
    private ActivityTrackerTrips getTripTracker(I_Vehicle vehicle) {
        ActivityTrackerTrips tripTracker = vehicle.getTripTracker();
        if (tripTracker == null) {
            throw new IllegalStateException(String.format(
                    "Vehicle %s of grid connection %s has no trip tracker",
                    vehicle,
                    gridConnectionID
            ));
        }
        return tripTracker;
    }

    public void startAfterDeserialisation(TimeParameters timeParameters, TimeVariables timeVariables) {
        currentProductionFlowsMap_kW = new FlowsMap();
        currentConsumptionFlowsMap_kW = new FlowsMap();
        currentBalanceFlowsMap_kW = new FlowsMap();
        currentAssetFlowsMap_kW = new ValueMap(OL_AssetFlowCategories.class);
        heatFromEnergyCarrierFlowsMap_kW = new FlowsMap();
        consumptionForHeatingFlowsMap_kW = new FlowsMap();

        liveData = new LiveData();
        liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);

        liveData.connectionMetaData = liveConnectionMetaData;
        liveData.assetsMetaData = liveAssetsMetaData;

        liveData.liveDemandDataSetMap_kW.createEmptyDataSets(
                liveData.activeConsumptionEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        liveData.liveSupplyDataSetMap_kW.createEmptyDataSets(
                liveData.activeProductionEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        liveData.liveAssetFlowsDataSetMap_kW.createEmptyDataSets(
                liveData.assetsMetaData.activeAssetFlows,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );

        for (EA ea : energyAssets) {
            addEnergyCarriersAndAssetCategoriesFromEA(ea, timeParameters, timeVariables);
        }
    }

    public void connectToHeatGridNode() {
        if (parentNodeHeatID == null) {
            throw new RuntimeException(
                    "Cannot connect GridConnection " + gridConnectionID
                            + " to a heat grid node: parentNodeHeatID is null."
            );
        }
        connectToHeatGridNode(resolveHeatGridNode(parentNodeHeatID));
    }

    public void connectToHeatGridNode(String heatNodeID) {
        if (heatNodeID == null) {
            throw new RuntimeException(
                    "Cannot connect GridConnection " + gridConnectionID + " to a null heatNodeID."
            );
        }
        connectToHeatGridNode(resolveHeatGridNode(heatNodeID));
    }

    private GridNode resolveHeatGridNode(String heatNodeID) {
        GridNode heatNode = findFirst(
                energyModel.gridNodes,
                p -> heatNodeID.equals(p.gridNodeID) && p.energyCarrier == OL_EnergyCarriers.HEAT
        );
        if (heatNode == null) {
            GridNode nonHeatNode = findFirst(
                    energyModel.gridNodes,
                    p -> heatNodeID.equals(p.gridNodeID)
            );
            if (nonHeatNode != null) {
                throw new RuntimeException(
                        "Cannot connect GridConnection " + gridConnectionID
                                + " to non-HEAT GridNode: " + heatNodeID
                );
            }
            throw new RuntimeException(
                    "GridConnection " + gridConnectionID
                            + " references unknown heat grid node: " + heatNodeID
            );
        }
        return heatNode;
    }

    public void connectToHeatGridNode(GridNode heatNode) {
        if (heatNode == null) {
            throw new RuntimeException(
                    "Cannot connect GridConnection " + gridConnectionID + " to a null heat GridNode."
            );
        }
        if (heatNode.energyCarrier != OL_EnergyCarriers.HEAT) {
            throw new RuntimeException(
                    "Cannot connect GridConnection " + gridConnectionID
                            + " to non-HEAT GridNode: " + heatNode.gridNodeID
            );
        }
        if (parentNodeHeat != null && parentNodeHeat != heatNode) {
            disconnectFromHeatGridNode();
        }
        parentNodeHeatID = heatNode.gridNodeID;
        parentNodeHeat = heatNode;
        if (!heatNode.connectedGridConnections.contains(this)) {
            heatNode.connectToChild(this);
        }
    }

    public void disconnectFromHeatGridNode() {
        if (parentNodeHeat != null) {
            parentNodeHeat.connectedGridConnections.remove(this);
            parentNodeHeat = null;
        }
        parentNodeHeatID = null;
    }

    public void removeAllHeatingAssets() {
        while (heatingAssets.size() > 0) {
            heatingAssets.get(0).removeEnergyAsset();
        }
    }

    public OL_GridConnectionHeatingType getCurrentHeatingType() {
        if (energyManagement != null) {
            return energyManagement.getCurrentHeatingType();
        } else {
            return OL_GridConnectionHeatingType.NONE;
        }
    }

    /** Keeps the heating preferences of the current heating management. */
    public void addHeatManagement(OL_GridConnectionHeatingType heatingType, boolean isGhost) {
        addHeatManagement(heatingType, isGhost, getHeatingPreferences());
    }

    public void addHeatManagement(
            OL_GridConnectionHeatingType heatingType,
            boolean isGhost,
            HeatingPreferences heatingPreferences
    ) {
        if (heatingType == OL_GridConnectionHeatingType.NONE) {
            return;
        }
        if (isGhost) {
            setExternalAssetManagement(new HeatingManagementGhost(this, energyModel.timeParameters, heatingType));
            return;
        }
        if (heatingType == OL_GridConnectionHeatingType.CUSTOM) {
            throw new RuntimeException("addHeatManagementToGC called with heating type CUSTOM");
        }

        boolean hasThermalBuilding = this.buildingThermalAsset != null;
        boolean hasHeatBuffer = this.heatBuffer != null;
        Triple<OL_GridConnectionHeatingType, Boolean, Boolean> triple =
                Triple.of(heatingType, hasThermalBuilding, hasHeatBuffer);
        Class<? extends I_HeatingManagement> managementClass = energyModel.defaultHeatingStrategies.get(triple);

        if (managementClass == null) {
            throw new RuntimeException(
                    "No heating strategy available for heatingType: "
                    + heatingType
                    + " with hasThermalBuilding: "
                    + hasThermalBuilding
                    + " and hasHeatBuffer: "
                    + hasHeatBuffer
            );
        }

        I_HeatingManagement heatingManagement = null;
        try {
            heatingManagement = managementClass
                .getDeclaredConstructor(
                        GridConnection.class,
                        TimeParameters.class,
                        OL_GridConnectionHeatingType.class
                )
                .newInstance(this, energyModel.timeParameters, heatingType);
        } catch (Exception e) {
            e.printStackTrace();
        }

        heatingManagement.setHeatingPreferences(heatingPreferences);
        setExternalAssetManagement(heatingManagement);
    }

    public void activateV2GChargingMode(
            boolean enableV2G,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        energyManagement.setV2GActive(enableV2G);
        if (enableV2G) {
            liveData.addAssetFlowCategory(
                    OL_AssetFlowCategories.V2GPower_kW,
                    energyModel.isInitialized,
                    timeParameters,
                    timeVariables
            );
            energyModel
                .getLiveData()
                .addAssetFlowCategory(
                        OL_AssetFlowCategories.V2GPower_kW,
                        energyModel.isInitialized,
                        timeParameters,
                        timeVariables
                );
            parentCoops.forEach(coop -> coop
                .getLiveData()
                .addAssetFlowCategory(
                        OL_AssetFlowCategories.V2GPower_kW,
                        energyModel.isInitialized,
                        timeParameters,
                        timeVariables
                ));
        }
    }

    public void addChargingManagement(OL_ChargingAttitude chargingType) {
        if (chargingType == null) {
            if (electricVehicles.size() > 0) {
                throw new RuntimeException("Charging strategy needed when electric vehicles are present!");
            }
        }

        if (chargingType == OL_ChargingAttitude.CUSTOM) {
            throw new RuntimeException("addChargingManagementToGC called with charging type CUSTOM");
        }

        Class<? extends I_ChargingManagement> managementClass;
        switch (chargingType) {
            case SIMPLE:
                managementClass = ChargingManagementSimple.class;
                break;
            case PRICE:
                managementClass = ChargingManagementPrice.class;
                break;
            case PRICE_MARKET_FEEDBACK:
                managementClass = ChargingManagementPriceScheduled.class;
                break;
            case BALANCE_LOCAL:
                managementClass = ChargingManagementLocalBalancing.class;
                break;
            case BALANCE_GRID:
                managementClass = ChargingManagementGridBalancing.class;
                break;
            case MAX_POWER:
                managementClass = ChargingManagementMaximumAvailablePower.class;
                break;
            default:
                throw new RuntimeException("No matching charging strategy available for chargingType: "
                        + chargingType);
        }

        I_ChargingManagement chargingManagement = null;
        try {
            chargingManagement = managementClass
                .getDeclaredConstructor(GridConnection.class, TimeParameters.class)
                .newInstance(this, energyModel.timeParameters);
        } catch (Exception e) {
            e.printStackTrace();
        }

        setExternalAssetManagement(chargingManagement);

        if (chargePoint == null) {
            chargePoint = new ChargePoint(true, true);
        }
    }

    void addEnergyCarriersAndAssetCategoriesFromEA(
            EA ea,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        liveData.addEnergyCarriersAndAssetFlowCategoriesFromEA(
                ea,
                energyModel.isInitialized,
                timeParameters,
                timeVariables
        );
        // Add energy carrier/afc also to coops/aggregators & energymodel
        energyModel
            .getLiveData()
            .addEnergyCarriersAndAssetFlowCategoriesFromEA(
                    ea,
                    energyModel.isInitialized,
                    timeParameters,
                    timeVariables
            );
        parentCoops.forEach(coop -> coop
            .getLiveData()
            .addEnergyCarriersAndAssetFlowCategoriesFromEA(
                    ea,
                    energyModel.isInitialized,
                    timeParameters,
                    timeVariables
            ));
    }

    public void setChargingManagement(I_ChargingManagement chargingManagement) {
        setExternalAssetManagement(chargingManagement);

        if (chargePoint == null) {
            chargePoint = new ChargePoint(true, true);
        }
    }

    public boolean getHeatingTypeIsGhost() {
        return getHeatingManagement() instanceof HeatingManagementGhost;
    }

    public void setHeatingPreferences(HeatingPreferences heatingPreferences) {
        getHeatingManagement().setHeatingPreferences(heatingPreferences);
    }

    public HeatingPreferences getHeatingPreferences() {
        if (getHeatingManagement() != null) {
            return getHeatingManagement().getHeatingPreferences();
        }
        return null;
    }

    public OL_ChargingAttitude getCurrentChargingType() {
        if (energyManagement != null) {
            return energyManagement.getCurrentChargingType();
        } else {
            return OL_ChargingAttitude.NONE;
        }
    }

    public boolean getV2GActive() {
        if (energyManagement != null) {
            return this.energyManagement.getV2GActive();
        } else {
            return false;
        }
    }

    public I_BatteryManagement getBatteryManagement() {
        return getExternalAssetManagement(I_BatteryManagement.class);
    }

    public void setHeatingManagement(I_HeatingManagement heatingManagement) {
        setExternalAssetManagement(heatingManagement);
    }

    public void setBatteryManagement(I_BatteryManagement batteryManagement) {
        setExternalAssetManagement(batteryManagement);
    }

    public I_ChargingManagement getChargingManagement() {
        return getExternalAssetManagement(I_ChargingManagement.class);
    }

    public I_HeatingManagement getHeatingManagement() {
        return getExternalAssetManagement(I_HeatingManagement.class);
    }

    public ChargePoint getChargePoint() {
        return chargePoint;
    }

    public void setChargePoint(ChargePoint chargePoint) {
        this.chargePoint = chargePoint;
    }

    public boolean isActive() {
        return isActive;
    }

    public double getInstalledPVPower_kW() {
        double installedPV_kW = getPVInsideMeasuredLoad_kW();
        for (EAProduction ea : productionAssets) {
            if (ea.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC) {
                installedPV_kW += ea.getCapacityElectric_kW();
            }
        }
        return installedPV_kW;
    }

    public double getPVInsideMeasuredLoad_kW() {
        Double initialPV_kW = scenarioMetaData.initialPV_kW;
        if (initialPV_kW == null || parentNodeElectric == null) {
            return 0.0;
        }
        if (parentNodeElectric.profileType == OL_GridNodeProfileLoaderType.NET_LOAD_ON_VIRTUAL_GC
                || parentNodeElectric.profileType == OL_GridNodeProfileLoaderType.PREPROCESSED_LOAD_ON_VIRTUAL_GC) {
            return initialPV_kW;
        }
        return 0.0;
    }

    public double getCurrentInstalledBatteryCapacity_kWh() {
        if (batteryAsset != null) {
            return batteryAsset.getStorageCapacity_kWh();
        }
        else {
            return 0.0;
        }
    }

    public void updateFlexAssetFlows(EAFlex ea, double powerFraction_fr, TimeVariables timeVariables) {
        FlowPacket flowPacket = ea.updateAllFlows(powerFraction_fr, timeVariables);
        addFlows(flowPacket, ea);
    }

    public void setEnergyManagement(I_EnergyManagement energyManagement) {
        this.energyManagement = energyManagement;
    }

    public I_EnergyManagement getEnergyManagement() {
        return this.energyManagement;
    }

    public void setExternalAssetManagement(I_AssetManagement externalAssetManagement) {
        if (energyManagement == null) {
            energyManagement = new EnergyManagementDefault(this, energyModel.timeParameters);
        }
        this.energyManagement.setExternalAssetManagement(externalAssetManagement);
    }

    public <T extends I_AssetManagement> T getExternalAssetManagement(Class<T> assetManagementInterfaceType) {
        if (this.energyManagement != null) {
            return this.energyManagement.getExternalAssetManagement(assetManagementInterfaceType);
        } else {
            return null;
        }
    }

    public List<I_ProfileAsset> getAllProfileAssets() {
        List<I_ProfileAsset> allProfileAssets = new ArrayList<>(profileAssets);
        allProfileAssets.addAll(flexProfileAssets);
        return allProfileAssets;
    }

    void connectToEAFlex(EAFlex ea, TimeParameters timeParameters) {
        flexAssets.add(ea);

        if (ea instanceof EAElectricVehicle electricVehicle) {
            if (chargePoint == null) {
                chargePoint = new ChargePoint(true, true);
            }
            vehicleAssets.add(electricVehicle);
            electricVehicles.add(electricVehicle);
            energyModel.electricVehicles.add(electricVehicle);
            electricVehicle.setV2GActive(getV2GActive());
            // Connect triptracker that belongs to the EV
            connectTripTracker(electricVehicle, timeParameters);
        } else if (ea instanceof EAChargingSession chargingSession) {
            if (chargePoint == null) {
                chargePoint = new ChargePoint(true, true);
            }
            chargingSessions.add(chargingSession);
            chargingSession.setV2GActive(getV2GActive());
        } else if (ea instanceof EAConversion conversionAsset) {
            conversionAssets.add(conversionAsset);
            // Check if heating asset
            if (conversionAsset instanceof I_HeatingAsset) {
                heatingAssets.add(conversionAsset);
                if (conversionAsset instanceof EAConversionHeatPump) {
                    energyModel.ambientDependentAssets.add(conversionAsset);
                }
            } else if (conversionAsset instanceof EAConversionHob hob) {
                if (cookingTracker == null) {
                    int rowIndex = uniform_discr(2, 300);
                    cookingTracker = new ActivityTrackerCooking(
                            energyModel.cookingPatternCsv,
                            rowIndex,
                            hob,
                            timeParameters,
                            energyModel.timeVariables
                    );
                } else {
                    cookingTracker.setHob(hob);
                }
            } else if (conversionAsset instanceof EAConversionAirConditioner airConditionerAsset) {
                airConditioner = airConditionerAsset;
                energyModel.ambientDependentAssets.add(airConditionerAsset);
            }
        } else if (ea instanceof EAStorage storageAsset) {
            storageAssets.add(storageAsset);
            energyModel.storageAssets.add(storageAsset);
            if (storageAsset instanceof EAStorageHeat heatStorage) {
                energyModel.ambientDependentAssets.add(heatStorage);
                if (heatStorage instanceof EABuilding buildingAsset) {
                    buildingThermalAsset = buildingAsset;
                } else {
                    heatBuffer = heatStorage;
                }
            } else if (storageAsset instanceof EAStorageGas gasStorage) {
                gasBuffer = gasStorage;
            } else if (storageAsset instanceof EAStorageElectric battery) {
                batteryAsset = battery;
            }
        } else if (ea instanceof EAFlexProfile flexProfileAsset) {
            flexProfileAssets.add(flexProfileAsset);
        } else {
            throw new RuntimeException("Trying to connect GC with unrecognized EAFlex asset!");
        }
    }

    ActivityTrackerTrips getNewTripTracker(OL_EnergyAssetType assetType, TimeParameters timeParameters) {
        ActivityTrackerTrips tripTracker;
        if (assetType == OL_EnergyAssetType.ELECTRIC_TRUCK
                || assetType == OL_EnergyAssetType.PETROLEUM_FUEL_TRUCK
                || assetType == OL_EnergyAssetType.HYDROGEN_TRUCK) {
            // Truck trip CSV has 7 valid rows.
            int rowIndex = uniform_discr(1, 7);
            tripTracker = new ActivityTrackerTrips(
                    energyModel.truckTripsCsv,
                    rowIndex,
                    timeParameters,
                    energyModel.timeVariables
            );
        } else if (assetType == OL_EnergyAssetType.PETROLEUM_FUEL_VAN
                || assetType == OL_EnergyAssetType.ELECTRIC_VAN
                || assetType == OL_EnergyAssetType.HYDROGEN_VAN) {
            // No mobility pattern for business vans available yet!! Falling
            // back to truck mobility pattern
            // Truck trip CSV (used for vans) has 7 valid rows.
            int rowIndex = uniform_discr(1, 7);
            tripTracker = new ActivityTrackerTrips(
                    energyModel.truckTripsCsv,
                    rowIndex,
                    timeParameters,
                    energyModel.timeVariables
            );
            // Wat gebeurt hier???
            tripTracker.setAnnualDistance_km(30_000);
        } else if (assetType == OL_EnergyAssetType.PETROLEUM_FUEL_VEHICLE
                || assetType == OL_EnergyAssetType.ELECTRIC_VEHICLE
                || assetType == OL_EnergyAssetType.HYDROGEN_VEHICLE) {
            // Car trip CSV has 200+ valid rows.
            int rowIndex = uniform_discr(0, 200);
            while (rowIndex == 28 || rowIndex == 42 || rowIndex == 150) {
                // 28, 42, 150, 445, 457, 483, 540, 563 all impossible triptrackers for
                // vehicles with 116 kWh and 0.16 kWhpkm
                rowIndex = uniform_discr(0, 200);
            }
            tripTracker = new ActivityTrackerTrips(
                    energyModel.householdTripsCsv,
                    rowIndex,
                    timeParameters,
                    energyModel.timeVariables
            );
        } else {
            throw new RuntimeException("Trying to get a new trip tracker for an unsupported vehicle type");
        }

        return tripTracker;
    }

    void connectToEAFixed(EAFixed ea, TimeParameters timeParameters) {
        fixedAssets.add(ea);

        if (ea instanceof EAFuelVehicle fuelVehicle) {
            vehicleAssets.add(fuelVehicle);

            if (fuelVehicle.getEnergyCarrierConsumed() == OL_EnergyCarriers.PETROLEUM_FUEL) {
                petroleumFuelVehicles.add(fuelVehicle);
            } else if (fuelVehicle.getEnergyCarrierConsumed() == OL_EnergyCarriers.HYDROGEN) {
                hydrogenVehicles.add(fuelVehicle);
            } else {
                traceln("Warning! connectToEAFixed found a fuelVehicle with unknown energy carrier.");
            }
            // Connect triptracker that belongs to the vehicle
            connectTripTracker(fuelVehicle, timeParameters);
        } else if (ea instanceof EAProfile profileAsset) {
            profileAssets.add(profileAsset);
            if (profileAsset.getAssetFlowCategory() == OL_AssetFlowCategories.hotWaterConsumption_kW) {
                domesticHotWaterAsset = profileAsset;
            }
            if (profileAsset instanceof EAConsumption consumptionAsset) {
                consumptionAssets.add(consumptionAsset);
            } else if (profileAsset instanceof EAProduction productionAsset) {
                productionAssets.add(productionAsset);
            } else if (profileAsset instanceof EAPetroleumFuelTractor tractor) {
            }
        } else {
            throw new RuntimeException("Trying to connect GC with unrecognized EAFixed asset!");
        }
    }

    public void checkConfiguration() {
        if (flexAssets.size() > 0) {
            if (energyManagement != null) {
                energyManagement.checkConfiguration(flexAssets);
            } else {
                throw new RuntimeException("GC: " + gridConnectionID + " has flex assets, without an EMS");
            }
        }
    }

    void removeTheEAFixed(EAFixed ea) {
        fixedAssets.remove(ea);

        if (ea instanceof EAFuelVehicle fuelVehicle) {
            vehicleAssets.remove(fuelVehicle);

            if (fuelVehicle.getEnergyCarrierConsumed() == OL_EnergyCarriers.PETROLEUM_FUEL) {
                petroleumFuelVehicles.remove(fuelVehicle);
            } else if (fuelVehicle.getEnergyCarrierConsumed() == OL_EnergyCarriers.HYDROGEN) {
                hydrogenVehicles.remove(fuelVehicle);
            } else {
                traceln("Warning! removeTheEAFixed found a fuelVehicle with unknown energy carrier.");
            }

            ActivityTrackerTrips tripTracker = fuelVehicle.getTripTracker();
            tripTrackers.remove(tripTracker);
            fuelVehicle.setTripTracker(null);
        } else if (ea instanceof EAProfile profileAsset) {
            profileAssets.remove(profileAsset);
            if (profileAsset.getAssetFlowCategory() == OL_AssetFlowCategories.hotWaterConsumption_kW) {
                domesticHotWaterAsset = null;
            }
            if (profileAsset instanceof EAConsumption consumptionAsset) {
                consumptionAssets.remove(consumptionAsset);
            } else if (profileAsset instanceof EAProduction productionAsset) {
                productionAssets.remove(productionAsset);
            }
        }
    }

    void removeTheEAFlex(EAFlex ea) {
        flexAssets.remove(ea);

        if (ea instanceof EAElectricVehicle electricVehicle) {
            vehicleAssets.remove(electricVehicle);
            electricVehicles.remove(electricVehicle);
            energyModel.electricVehicles.remove(electricVehicle);
            if (chargePoint.isRegistered(electricVehicle)) {
                chargePoint.deregisterChargingRequest(electricVehicle);
            }
            ActivityTrackerTrips tripTracker = electricVehicle.getTripTracker();
            tripTrackers.remove(tripTracker);
            electricVehicle.setTripTracker(null);
        } else if (ea instanceof EAChargingSession chargeSession) {
            chargingSessions.remove(chargeSession);
            if (chargePoint.isRegistered(chargeSession)) {
                chargePoint.deregisterChargingRequest(chargeSession);
            }
        } else if (ea instanceof EAConversion) {
            conversionAssets.remove((EAConversion) ea);
            // Check if heating asset
            if (ea instanceof I_HeatingAsset) {
                heatingAssets.remove(ea);
                // Special Heating Assets
                if (ea instanceof EAConversionHeatPump) {
                    energyModel.ambientDependentAssets.remove(ea);
                } else if (ea instanceof EAConversionGasCHP) {
                }
            } else if (ea.getEAType() == OL_EnergyAssetType.GAS_HOB
                    || ea.getEAType() == OL_EnergyAssetType.ELECTRIC_HOB) {
                cookingTracker = null;
            } else if (ea instanceof EAConversionElectrolyser) {
            } else if (ea instanceof EAConversionAirConditioner) {
                airConditioner = null;
                energyModel.ambientDependentAssets.remove(ea);
            }
        } else if (ea instanceof EAStorage) {
            storageAssets.remove((EAStorage) ea);
            energyModel.storageAssets.remove((EAStorage) ea);
            if (ea instanceof EAStorageHeat) {
                energyModel.ambientDependentAssets.remove(ea);
                if (ea.getEAType() == OL_EnergyAssetType.BUILDINGTHERMALS) {
                    buildingThermalAsset = null;
                } else {
                    heatBuffer = null;
                }
            } else if (ea instanceof EAStorageGas) {
                gasBuffer = null;
            } else if (ea instanceof EAStorageElectric) {
                batteryAsset = null;
            }
        } else if (ea instanceof EAFlexProfile flexProfileAsset) {
            flexProfileAssets.remove(flexProfileAsset);
        }
    }

    void connectTripTracker(I_Vehicle vehicle, TimeParameters timeParameters) {
        ActivityTrackerTrips tripTracker = vehicle.getTripTracker();
        // TODO: Needs a refactor, this code that creates a triptracker is very different from the rest
        // of the functionality of connect to ea. However the trip CSVs make it awkward to place it in
        // the constructor of the asset.
        if (tripTracker == null) {
            // Only provide new tripTracker when vehicle doesn't have it yet!
            OL_EnergyAssetType assetType = ((EA) vehicle).getEAType();
            tripTracker = getNewTripTracker(assetType, timeParameters);
            vehicle.setTripTracker(tripTracker);
            tripTracker.prepareNextActivity(vehicle, energyModel.timeVariables, chargePoint);
        } else if (vehicle.getAvailability() && vehicle instanceof EAElectricVehicle electricVehicle) {
            // EAElectricVehicle that already has triptracker, but still needs to prepare next trip
            // to determine chargedeadline.
            tripTracker.prepareNextActivity(vehicle, energyModel.timeVariables, chargePoint);
        }
        tripTrackers.add(tripTracker);
    }

    public void removeExternalAssetManagement(Class<? extends I_AssetManagement> assetManagementInterfaceType) {
        if (this.energyManagement != null) {
            this.energyManagement.removeExternalAssetManagement(assetManagementInterfaceType);
        }
    }

    public boolean isAssetManagementActive(Class<? extends I_AssetManagement> assetManagementInterfaceType) {
        if (this.energyManagement != null) {
            return this.energyManagement.isAssetManagementActive(assetManagementInterfaceType);
        } else {
            return false;
        }
    }

    public double[] getFixedAssetForecast(
            double timeOfIntervalStart,
            double timeOfIntervalEnd,
            OL_EnergyCarriers energyCarrier,
            TimeParameters timeParameters
    ) {
        switch (energyCarrier) {
            case ELECTRICITY:
                return getFixedAssetForecastElectricity(timeOfIntervalStart, timeOfIntervalEnd, timeParameters);
            case HEAT:
                return getFixedAssetForecastHeat(timeOfIntervalStart, timeOfIntervalEnd, timeParameters);
            default:
                throw new RuntimeException(
                        "Trying to get the fixed asset balance interval for an unsupported energy carrier!"
                );
        }
    }

    private double[] getFixedAssetForecastElectricity(
            double forecastStartTime_h,
            double forecastEndTime_h,
            TimeParameters timeParameters
    ) {
        double timeWindow_h = forecastEndTime_h - forecastStartTime_h;
        int numberOfTimeSteps = roundToInt(timeWindow_h / timeParameters.getTimeStep_h());
        double[] nettoBalance_kW = new double[numberOfTimeSteps];

        if (!isActive) {
            return nettoBalance_kW;
        }
        // Default profiles
        for (EAProfile electricityProfile :
                findAll(profileAssets, profile -> profile.getEnergyCarrier() == OL_EnergyCarriers.ELECTRICITY)) {
            nettoBalance_kW = LUXMath.addArrays(
                    nettoBalance_kW,
                    electricityProfile.getForecast_kW(forecastStartTime_h, forecastEndTime_h)
            );
        }
        if (getExternalAssetManagement(I_FlexProfileManagement.class) instanceof FlexProfileManagementDefault) {
            for (EAFlexProfile electricityFlexProfile : findAll(flexProfileAssets, flexProfile -> flexProfile.getEnergyCarrier() == OL_EnergyCarriers.ELECTRICITY)) {
                nettoBalance_kW = LUXMath.addArrays(nettoBalance_kW, electricityFlexProfile.getForecast_kW(forecastStartTime_h, forecastEndTime_h));
            }
        }

        List<I_ProfileAsset> heatProfiles = new ArrayList<>(findAll(profileAssets, profile -> profile.getEnergyCarrier() == OL_EnergyCarriers.HEAT
                && profile.getEAType() != OL_EnergyAssetType.PHOTOTHERMAL));
        // Default controlled flexprofiles are played unshifted, so they are as fixed as the default profiles.
        if (getExternalAssetManagement(I_FlexProfileManagement.class) instanceof FlexProfileManagementDefault) {
            heatProfiles.addAll(findAll(flexProfileAssets, flexProfile -> flexProfile.getEnergyCarrier() == OL_EnergyCarriers.HEAT));
        }
        // -> Need to subtract photo thermal from hot water demand and throw away the remaining pt (?),
        // and what about a (hot water) buffer ?
        // -> May need a seperate 'hotwater' electricity consumption forecaster, that keeps buffer and
        // pt in mind.
        // if(heatProfiles.size() > 0 && (getCurrentHeatingType() ==
        // OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP || getCurrentHeatingType() ==
        // OL_GridConnectionHeatingType.ELECTRIC_HEATER) && !getHeatingTypeIsGhost()) {
        if (heatProfiles.size() > 0
                && (getCurrentHeatingType() == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP
                || heatingAssets.get(0) instanceof EAConversionElectricHeater)
                && !getHeatingTypeIsGhost()) {
            double[] heatPower_kW = new double[numberOfTimeSteps];
            // Calculate heat profile
            for (I_ProfileAsset heatProfile : heatProfiles) {
                heatPower_kW = LUXMath.addArrays(
                        heatPower_kW,
                        heatProfile.getForecast_kW(forecastStartTime_h, forecastEndTime_h)
                );
            }
            // Calculate the actual power the heating asset would use (by calculating the efficiency) and
            // add to nettoBalance_kW
            EAConversion heatingAsset = heatingAssets.get(0);
            double[] inverseEfficiency = new double[numberOfTimeSteps];
            if (heatingAsset instanceof EAConversionElectricHeater electricHeater) {
                Arrays.fill(inverseEfficiency, 1.0 / electricHeater.getEta_r());
            } else if (heatingAsset instanceof EAConversionHeatPump heatPump) {
                // Todo -> Make work for other ambient temp types!
                ProfilePointer ambientTemperatures = this.energyModel.ambientTemperatureProfilePointer_degC;
                for (int i = 0; i < numberOfTimeSteps; i++) {
                    inverseEfficiency[i] = 1.0 / heatPump.calculateCoefficientOfPerformance(
                            heatPump.getOutputTemperature_degC(),
                            ambientTemperatures.getValue(forecastStartTime_h + i * timeParameters.getTimeStep_h())
                    );
                }
            }
            nettoBalance_kW = LUXMath.addArrays(nettoBalance_kW, LUXMath.multiplyArrays(heatPower_kW, inverseEfficiency));
        }
        return nettoBalance_kW;
    }

    private double[] getFixedAssetForecastHeat(
            double forecastStartTime_h,
            double forecastEndTime_h,
            TimeParameters timeParameters
    ) {
        double timeWindow_h = forecastEndTime_h - forecastStartTime_h;
        int numberOfTimeSteps = roundToInt(timeWindow_h / timeParameters.getTimeStep_h());
        double[] nettoBalance_kW = new double[numberOfTimeSteps];

        if (!isActive) {
            return nettoBalance_kW;
        }
        // Default profiles
        for (EAProfile heatProfile :
                findAll(profileAssets, profile -> profile.getEnergyCarrier() == OL_EnergyCarriers.HEAT)) {
            nettoBalance_kW = LUXMath.addArrays(
                    nettoBalance_kW,
                    heatProfile.getForecast_kW(forecastStartTime_h, forecastEndTime_h)
            );
        }
        // Default controlled flexprofiles
        if (getExternalAssetManagement(I_FlexProfileManagement.class) instanceof FlexProfileManagementDefault) {
            for (EAFlexProfile heatFlexProfile :
                    findAll(flexProfileAssets, flexProfile -> flexProfile.getEnergyCarrier() == OL_EnergyCarriers.HEAT)) {
                nettoBalance_kW = LUXMath.addArrays(
                        nettoBalance_kW,
                        heatFlexProfile.getForecast_kW(forecastStartTime_h, forecastEndTime_h)
                );
            }
        }

        return nettoBalance_kW;
    }
}
